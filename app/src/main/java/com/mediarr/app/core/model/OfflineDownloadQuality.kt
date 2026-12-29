package com.mediarr.app.core.model

enum class OfflineDownloadQuality(
    val key: String,
    val maxBitrateBps: Int?,
    val maxWidth: Int?,
) {
    ORIGINAL(key = "original", maxBitrateBps = null, maxWidth = null),
    Q1080P(key = "1080p", maxBitrateBps = 6_000_000, maxWidth = 1920),
    Q720P(key = "720p", maxBitrateBps = 3_000_000, maxWidth = 1280),
    Q480P(key = "480p", maxBitrateBps = 1_500_000, maxWidth = 854),
    ;

    val isTranscoded: Boolean
        get() = maxBitrateBps != null

    val fileExtension: String
        get() = if (isTranscoded) "mp4" else "mkv"

    companion object {
        fun fromKey(key: String?): OfflineDownloadQuality {
            val normalized = key?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.key == normalized } ?: ORIGINAL
        }
    }
}
