package com.mediarr.app.core.crash

import android.content.Context
import android.os.Build
import com.mediarr.app.BuildConfig
import com.mediarr.app.data.api.ApiJson
import com.mediarr.app.data.api.urlEncode
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Serializable
data class CrashReport(
    val timestampMs: Long,
    val appVersion: String,
    val versionCode: Int,
    val androidVersion: String,
    val deviceModel: String,
    val threadName: String,
    val exceptionType: String,
    val message: String,
    val stackTrace: String,
)

class CrashReporter internal constructor(
    private val storageDir: File,
    private val appVersionProvider: () -> String = { BuildConfig.VERSION_NAME },
    private val versionCodeProvider: () -> Int = { BuildConfig.VERSION_CODE },
    private val androidVersionProvider: () -> String = { "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" },
    private val deviceModelProvider: () -> String = { "${Build.MANUFACTURER} ${Build.MODEL}".trim() },
) {
    constructor(context: Context) : this(storageDir = context.applicationContext.filesDir)

    private val pendingFile = File(storageDir, "mediarr_last_crash.json")
    private val historyFile = File(storageDir, "mediarr_crash_history.json")
    private val lock = Any()

    fun install() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                recordException(thread.name, throwable)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun recordException(threadName: String, throwable: Throwable, timestampMs: Long = System.currentTimeMillis()): CrashReport {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val sanitizedTrace = sanitizeCrashText(sw.toString())
        val sanitizedMsg = sanitizeCrashText(throwable.message.orEmpty())
        val report = CrashReport(
            timestampMs = timestampMs,
            appVersion = appVersionProvider(),
            versionCode = versionCodeProvider(),
            androidVersion = androidVersionProvider(),
            deviceModel = deviceModelProvider(),
            threadName = threadName,
            exceptionType = throwable::class.java.simpleName.ifBlank { throwable::class.java.name },
            message = sanitizedMsg,
            stackTrace = sanitizedTrace,
        )
        synchronized(lock) {
            storageDir.mkdirs()
            val encodedSingle = ApiJson.instance.encodeToString(CrashReport.serializer(), report)
            pendingFile.writeText(encodedSingle)

            val history = (readHistoryLocked() + report).takeLast(MAX_HISTORY)
            historyFile.writeText(
                ApiJson.instance.encodeToString(ListSerializer(CrashReport.serializer()), history)
            )
        }
        return report
    }

    fun pendingCrash(): CrashReport? = synchronized(lock) {
        if (!pendingFile.exists()) return null
        runCatching {
            val raw = pendingFile.readText()
            if (raw.isBlank()) null else ApiJson.instance.decodeFromString(CrashReport.serializer(), raw)
        }.getOrNull()
    }

    fun dismissPendingCrash() {
        synchronized(lock) {
            runCatching { pendingFile.delete() }
        }
    }

    fun crashHistory(): List<CrashReport> = synchronized(lock) {
        readHistoryLocked().reversed()
    }

    fun clearHistory() {
        synchronized(lock) {
            runCatching { pendingFile.delete() }
            runCatching { historyFile.delete() }
        }
    }

    private fun readHistoryLocked(): List<CrashReport> {
        if (!historyFile.exists()) return emptyList()
        return runCatching {
            val raw = historyFile.readText()
            if (raw.isBlank()) {
                emptyList()
            } else {
                ApiJson.instance.decodeFromString(ListSerializer(CrashReport.serializer()), raw)
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        const val GITHUB_NEW_ISSUE_URL = "https://github.com/estevanbs/mediarr/issues/new"
        private const val MAX_HISTORY = 5
        private const val MAX_URL_TRACE_CHARS = 2_800

        private val URL_REGEX = Regex("""https?://[^\s"'<>)\]]+""", RegexOption.IGNORE_CASE)
        private val SECRET_KV_REGEX = Regex(
            """(?i)\b(api[_-]?key|token|password|pw|x-api-key|authorization)\s*[:=]\s*("[^"]*"|'[^']*'|[^\s,&;]+)""",
        )
        private val TS_HOST_REGEX = Regex("""(?i)\b[a-z0-9-]+\.[a-z0-9-]+\.ts\.net\b""")
        private val PRIVATE_IP_REGEX = Regex(
            """\b(?:100\.\d{1,3}|10\.\d{1,3}|192\.168|127\.\d{1,3}|172\.(?:1[6-9]|2\d|3[01]))\.\d{1,3}\.\d{1,3}(?::\d{1,5})?\b""",
        )
        private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")

        fun sanitizeCrashText(raw: String): String {
            if (raw.isEmpty()) return ""
            var cleaned = URL_REGEX.replace(raw, "<redacted-url>")
            cleaned = SECRET_KV_REGEX.replace(cleaned) { match ->
                "${match.groupValues[1]}=<redacted>"
            }
            cleaned = TS_HOST_REGEX.replace(cleaned, "<redacted-host>")
            cleaned = PRIVATE_IP_REGEX.replace(cleaned, "<redacted-ip>")
            cleaned = EMAIL_REGEX.replace(cleaned, "<redacted-email>")
            return cleaned
        }

        fun formatTimestampUtc(timestampMs: Long): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            return fmt.format(Date(timestampMs))
        }

        fun formatMarkdownReport(report: CrashReport, maxTraceChars: Int = Int.MAX_VALUE): String {
            val trace = if (report.stackTrace.length > maxTraceChars) {
                report.stackTrace.take(maxTraceChars) + "\n... (truncated)"
            } else {
                report.stackTrace
            }
            val msgLine = report.message.takeIf { it.isNotBlank() }?.let { "\n- **Message:** `$it`" }.orEmpty()
            return buildString {
                appendLine("### Crash Summary")
                appendLine("- **App Version:** `v${report.appVersion}` (`versionCode=${report.versionCode}`)")
                appendLine("- **OS:** ${report.androidVersion}")
                appendLine("- **Device:** ${report.deviceModel}")
                appendLine("- **Time:** ${formatTimestampUtc(report.timestampMs)}")
                appendLine("- **Thread:** `${report.threadName}`")
                append("- **Exception:** `${report.exceptionType}`")
                appendLine(msgLine)
                appendLine()
                appendLine("### Steps to Reproduce")
                appendLine("1. ")
                appendLine()
                appendLine("### Stack Trace (Sanitized)")
                appendLine("```text")
                appendLine(trace.trimEnd())
                appendLine("```")
            }
        }

        fun buildGitHubIssueUrl(report: CrashReport): String {
            val shortMsg = report.message.lineSequence().firstOrNull()?.take(60)?.trim().orEmpty()
            val title = buildString {
                append("Crash: ${report.exceptionType}")
                if (shortMsg.isNotEmpty()) append(" — $shortMsg")
                append(" (v${report.appVersion})")
            }
            val body = formatMarkdownReport(report, maxTraceChars = MAX_URL_TRACE_CHARS)
            return "$GITHUB_NEW_ISSUE_URL?labels=bug&title=${urlEncode(title)}&body=${urlEncode(body)}"
        }
    }
}
