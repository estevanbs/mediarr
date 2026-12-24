package com.mediarr.app

import com.mediarr.app.core.crash.CrashReporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashReporterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sanitizesUrlsSecretsTailscaleHostsPrivateIpsAndEmails() {
        val raw = """
            Failed calling http://100.94.220.96:8096/Users/abc?api_key=supersecret123
            Host: my-pc.tail9a2b.ts.net and 192.168.1.55:7878 and 10.0.0.4
            Header: Token="jf_tok_999" password=hunter2 X-Api-Key: bazkey77
            User: alice.dev@example.com
        """.trimIndent()

        val cleaned = CrashReporter.sanitizeCrashText(raw)
        assertFalse(cleaned.contains("100.94.220.96"))
        assertFalse(cleaned.contains("supersecret123"))
        assertFalse(cleaned.contains("my-pc.tail9a2b.ts.net"))
        assertFalse(cleaned.contains("192.168.1.55"))
        assertFalse(cleaned.contains("10.0.0.4"))
        assertFalse(cleaned.contains("jf_tok_999"))
        assertFalse(cleaned.contains("hunter2"))
        assertFalse(cleaned.contains("bazkey77"))
        assertFalse(cleaned.contains("alice.dev@example.com"))
        assertTrue(cleaned.contains("<redacted-url>"))
        assertTrue(cleaned.contains("<redacted-host>"))
        assertTrue(cleaned.contains("<redacted-ip>"))
        assertTrue(cleaned.contains("<redacted-email>"))
        assertTrue(cleaned.contains("<redacted>"))
        assertEquals("", CrashReporter.sanitizeCrashText(""))
    }

    @Test
    fun recordsDismissesCapsHistoryAndBuildsGitHubIssueUrl() {
        val dir = tempFolder.newFolder("crashes")
        val reporter = CrashReporter(
            storageDir = dir,
            appVersionProvider = { "1.7.2" },
            versionCodeProvider = { 18 },
            androidVersionProvider = { "Android 14 (API 34)" },
            deviceModelProvider = { "Google Pixel 8" },
        )

        assertNull(reporter.pendingCrash())
        assertTrue(reporter.crashHistory().isEmpty())

        for (i in 1..6) {
            reporter.recordException(
                threadName = "main",
                throwable = IllegalStateException("Boom #$i at http://100.64.0.1:8096?api_key=abc"),
                timestampMs = 1_700_000_000_000L + i * 1_000L,
            )
        }

        val pending = reporter.pendingCrash()
        assertNotNull(pending)
        assertEquals("IllegalStateException", pending?.exceptionType)
        assertFalse(pending!!.message.contains("100.64.0.1"))
        assertFalse(pending.stackTrace.contains("100.64.0.1"))
        assertEquals("1.7.2", pending.appVersion)

        // History capped at 5 newest-first
        val history = reporter.crashHistory()
        assertEquals(5, history.size)
        assertTrue(history.first().message.contains("#6"))
        assertTrue(history.last().message.contains("#2"))

        // Markdown & GitHub URL
        val md = CrashReporter.formatMarkdownReport(pending)
        assertTrue(md.contains("v1.7.2"))
        assertTrue(md.contains("Android 14 (API 34)"))
        assertTrue(md.contains("Google Pixel 8"))
        assertTrue(md.contains("IllegalStateException"))

        val truncated = CrashReporter.formatMarkdownReport(pending.copy(stackTrace = "x".repeat(5_000)), maxTraceChars = 200)
        assertTrue(truncated.contains("(truncated)"))

        val issueUrl = CrashReporter.buildGitHubIssueUrl(pending)
        assertTrue(issueUrl.startsWith("${CrashReporter.GITHUB_NEW_ISSUE_URL}?labels=bug&title="))
        assertFalse(issueUrl.contains(" "))
        assertFalse(issueUrl.contains("100.64.0.1"))

        reporter.dismissPendingCrash()
        assertNull(reporter.pendingCrash())
        assertEquals(5, reporter.crashHistory().size)

        reporter.clearHistory()
        assertTrue(reporter.crashHistory().isEmpty())
    }
}
