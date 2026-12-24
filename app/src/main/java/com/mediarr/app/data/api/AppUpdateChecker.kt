package com.mediarr.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class GitHubReleaseAsset(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
)

@Serializable
data class GitHubLatestRelease(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubReleaseAsset> = emptyList(),
)

data class AppUpdateInfo(
    val tagName: String,
    val releaseUrl: String,
    val apkDownloadUrl: String?,
)

class AppUpdateChecker(
    private val clientProvider: () -> OkHttpClient,
    private val latestReleaseUrl: String = DEFAULT_LATEST_RELEASE_URL,
) {
    suspend fun checkForUpdate(currentVersion: String): AppUpdateInfo? {
        val request = Request.Builder()
            .url(latestReleaseUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Mediarr-Android")
            .get()
            .build()
        val result = clientProvider().executeApiCall(request) { _, body ->
            ApiJson.instance.decodeFromString<GitHubLatestRelease>(body)
        }
        val release = (result as? ApiResult.Success)?.data ?: return null
        if (release.tagName.isBlank() || !isNewerVersion(currentVersion, release.tagName)) {
            return null
        }
        val apkAsset = release.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && it.browserDownloadUrl.isNotBlank()
        }
        return AppUpdateInfo(
            tagName = release.tagName,
            releaseUrl = release.htmlUrl,
            apkDownloadUrl = apkAsset?.browserDownloadUrl,
        )
    }

    companion object {
        const val DEFAULT_LATEST_RELEASE_URL = "https://api.github.com/repos/estevanbs/mediarr/releases/latest"

        fun isNewerVersion(currentVersion: String, latestVersion: String): Boolean {
            val current = parseVersionParts(currentVersion)
            val latest = parseVersionParts(latestVersion)
            if (current.isEmpty() || latest.isEmpty()) return false
            val maxLen = maxOf(current.size, latest.size)
            for (i in 0 until maxLen) {
                val c = current.getOrElse(i) { 0 }
                val l = latest.getOrElse(i) { 0 }
                if (l != c) return l > c
            }
            return false
        }

        private fun parseVersionParts(raw: String): List<Int> {
            val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
            if (clean.isEmpty()) return emptyList()
            return clean.split('.').mapNotNull { it.toIntOrNull() }
        }
    }
}
