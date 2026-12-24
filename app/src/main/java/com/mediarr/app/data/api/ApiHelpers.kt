package com.mediarr.app.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val latencyMs: Long = 0L) : ApiResult<T>()
    data class Error(
        val message: String,
        val httpCode: Int? = null,
        val isAuthError: Boolean = false,
        val isNetworkError: Boolean = false,
    ) : ApiResult<Nothing>()
}

object ApiJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    val FORM_MEDIA_TYPE = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()
}

suspend fun <T> OkHttpClient.executeApiCall(
    request: Request,
    parse: (Response, String) -> T,
): ApiResult<T> = withContext(Dispatchers.IO) {
    val start = System.currentTimeMillis()
    try {
        newCall(request).execute().use { response ->
            val elapsed = System.currentTimeMillis() - start
            val bodyStr = response.body?.string().orEmpty()
            if (response.isSuccessful) {
                try {
                    ApiResult.Success(parse(response, bodyStr), latencyMs = elapsed)
                } catch (e: Exception) {
                    ApiResult.Error(
                        message = "Failed to parse response: ${e.message ?: "invalid format"}",
                        httpCode = response.code,
                    )
                }
            } else {
                val isAuth = response.code == 401 || response.code == 403
                val detail = bodyStr.take(180).ifBlank { response.message }
                ApiResult.Error(
                    message = if (isAuth) {
                        "Authentication failed (HTTP ${response.code}). Check API key or login."
                    } else {
                        "HTTP ${response.code}: $detail"
                    },
                    httpCode = response.code,
                    isAuthError = isAuth,
                )
            }
        }
    } catch (e: IOException) {
        ApiResult.Error(
            message = "Connection failed: ${e.message ?: "Host unreachable (check Tailscale VPN)"}",
            isNetworkError = true,
        )
    } catch (e: Exception) {
        ApiResult.Error(
            message = e.message ?: "Unexpected error",
        )
    }
}

fun urlEncode(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.name())
        .replace("+", "%20")
        .replace("*", "%2A")

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIdx = 0
    while (value >= 1024.0 && unitIdx < units.lastIndex) {
        value /= 1024.0
        unitIdx++
    }
    return if (unitIdx <= 1) {
        String.format(Locale.US, "%.0f %s", value, units[unitIdx])
    } else {
        String.format(Locale.US, "%.2f %s", value, units[unitIdx])
    }
}

fun formatSpeed(bps: Long): String = "${formatBytes(bps)}/s"

fun formatEta(seconds: Long): String {
    if (seconds < 0 || seconds >= 8_640_000L) return "∞"
    if (seconds == 0L) return "Done"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

fun formatTicksDuration(ticks: Long?): String {
    if (ticks == null || ticks <= 0L) return ""
    val totalMinutes = ticks / 600_000_000L
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
