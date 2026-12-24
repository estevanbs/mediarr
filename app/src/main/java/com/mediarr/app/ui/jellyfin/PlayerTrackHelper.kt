package com.mediarr.app.ui.jellyfin

import com.mediarr.app.core.model.JellyfinMediaSegment
import com.mediarr.app.core.model.JellyfinMediaStream
import java.util.Locale

const val SUBTITLE_PREF_OFF = "off"
const val SUBTITLE_STYLE_BOX = "box"
const val SUBTITLE_STYLE_OUTLINE = "outline"
const val SUBTITLE_SIZE_SMALL = 0.9f
const val SUBTITLE_SIZE_MEDIUM = 1.15f
const val SUBTITLE_SIZE_LARGE = 1.45f

private val LANGUAGE_ALIASES = mapOf(
    "pt-br" to "pt-br",
    "pt_br" to "pt-br",
    "pob" to "pt-br",
    "pb" to "pt-br",
    "pt" to "pt",
    "por" to "pt",
    "pt-pt" to "pt",
    "en" to "en",
    "eng" to "en",
    "en-us" to "en",
    "en-gb" to "en",
    "es" to "es",
    "spa" to "es",
    "es-419" to "es",
    "es-es" to "es",
    "fr" to "fr",
    "fre" to "fr",
    "fra" to "fr",
    "de" to "de",
    "ger" to "de",
    "deu" to "de",
    "ja" to "ja",
    "jpn" to "ja",
    "ko" to "ko",
    "kor" to "ko",
    "it" to "it",
    "ita" to "it",
)

fun normalizeLanguageCode(lang: String?): String {
    val clean = lang?.trim()?.lowercase(Locale.ROOT)?.replace('_', '-').orEmpty()
    if (clean.isEmpty() || clean == "und") return ""
    LANGUAGE_ALIASES[clean]?.let { return it }
    val primary = clean.substringBefore('-')
    return LANGUAGE_ALIASES[primary] ?: clean
}

fun baseLanguageCode(normalized: String): String = normalized.substringBefore('-')

fun matchesLanguagePreference(streamLang: String?, preferredLang: String?): Boolean {
    val a = normalizeLanguageCode(streamLang)
    val b = normalizeLanguageCode(preferredLang)
    if (a.isEmpty() || b.isEmpty()) return false
    return a == b || baseLanguageCode(a) == baseLanguageCode(b)
}

fun pickPreferredAudioStream(
    audioStreams: List<JellyfinMediaStream>,
    preferredAudioLang: String,
): JellyfinMediaStream? {
    if (audioStreams.isEmpty()) return null
    val pref = normalizeLanguageCode(preferredAudioLang)
    if (pref.isNotEmpty()) {
        val exact = audioStreams.firstOrNull { normalizeLanguageCode(it.language) == pref }
        if (exact != null) return exact
        val base = audioStreams.firstOrNull { matchesLanguagePreference(it.language, pref) }
        if (base != null) return base
    }
    return audioStreams.firstOrNull { it.isDefault } ?: audioStreams.first()
}

fun isSignsOrSongsTrack(stream: JellyfinMediaStream): Boolean {
    val label = "${stream.displayTitle.orEmpty()} ${stream.title.orEmpty()}".lowercase(Locale.ROOT)
    return label.contains("signs") || label.contains("songs")
}

fun pickPreferredSubtitleStream(
    subtitleStreams: List<JellyfinMediaStream>,
    preferredSubLang: String,
    fallbackDeviceLang: String = "",
): JellyfinMediaStream? {
    if (subtitleStreams.isEmpty()) return null
    if (preferredSubLang.equals(SUBTITLE_PREF_OFF, ignoreCase = true)) return null

    val textSubs = subtitleStreams.filter { it.isTextSubtitleStream }.ifEmpty { subtitleStreams }
    val fullSubs = textSubs.filterNot { isSignsOrSongsTrack(it) }.ifEmpty { textSubs }
    val pref = normalizeLanguageCode(preferredSubLang)
    if (pref.isNotEmpty()) {
        val external = fullSubs.filter { it.isExternal }
        val embedded = fullSubs.filter { !it.isExternal }
        return external.firstOrNull { normalizeLanguageCode(it.language) == pref && !it.isForced }
            ?: external.firstOrNull { normalizeLanguageCode(it.language) == pref }
            ?: external.firstOrNull { matchesLanguagePreference(it.language, pref) && !it.isForced }
            ?: external.firstOrNull { matchesLanguagePreference(it.language, pref) }
            ?: embedded.firstOrNull { normalizeLanguageCode(it.language) == pref && !it.isForced }
            ?: embedded.firstOrNull { normalizeLanguageCode(it.language) == pref }
            ?: embedded.firstOrNull { matchesLanguagePreference(it.language, pref) && !it.isForced }
            ?: embedded.firstOrNull { matchesLanguagePreference(it.language, pref) }
            ?: fullSubs.firstOrNull { it.isExternal && !it.isForced }
            ?: fullSubs.firstOrNull { it.isDefault && !it.isForced }
            ?: fullSubs.firstOrNull { !it.isForced }
    }

    val deviceNorm = normalizeLanguageCode(fallbackDeviceLang)
    return (
        if (deviceNorm.isNotEmpty()) {
            fullSubs.firstOrNull { it.isExternal && matchesLanguagePreference(it.language, deviceNorm) && !it.isForced }
                ?: fullSubs.firstOrNull { it.isExternal && matchesLanguagePreference(it.language, deviceNorm) }
        } else {
            null
        }
        )
        ?: fullSubs.firstOrNull { it.isExternal && !it.isForced }
        ?: fullSubs.firstOrNull { it.isDefault && !it.isForced }
        ?: if (deviceNorm.isNotEmpty()) {
            fullSubs.firstOrNull { matchesLanguagePreference(it.language, deviceNorm) && !it.isForced }
        } else {
            null
        }
        ?: fullSubs.firstOrNull { it.isDefault }
        ?: fullSubs.firstOrNull { !it.isForced }
}

fun shouldUseSidecarSubtitle(
    stream: JellyfinMediaStream?,
    useTranscode: Boolean,
): Boolean {
    if (stream == null) return false
    return stream.isExternal || useTranscode
}

fun sanitizeSubtitleScale(scale: Float): Float = scale.coerceIn(0.75f, 1.8f)

fun normalizeSubtitleStyle(style: String): String =
    if (style.equals(SUBTITLE_STYLE_OUTLINE, ignoreCase = true)) SUBTITLE_STYLE_OUTLINE else SUBTITLE_STYLE_BOX

fun activeIntroSegment(
    segments: List<JellyfinMediaSegment>,
    positionMs: Long,
): JellyfinMediaSegment? {
    if (positionMs < 0L) return null
    return segments.firstOrNull { seg ->
        seg.type.equals("Intro", ignoreCase = true) &&
            seg.endMs > seg.startMs &&
            positionMs in seg.startMs until seg.endMs
    }
}

fun activeMediaSegment(
    segments: List<JellyfinMediaSegment>,
    positionMs: Long,
): JellyfinMediaSegment? {
    if (positionMs < 0L) return null
    return segments.firstOrNull { seg ->
        val supported = seg.type.equals("Intro", ignoreCase = true) || seg.type.equals("Outro", ignoreCase = true)
        supported && seg.endMs > seg.startMs && positionMs in seg.startMs until seg.endMs
    }
}

val STREAMING_BITRATE_OPTIONS: List<Int> = listOf(
    0,
    12_000_000,
    8_000_000,
    4_000_000,
    2_000_000,
)

fun formatBitrateLabel(bps: Int): String = when {
    bps <= 0 -> "Original"
    bps >= 1_000_000 -> "${bps / 1_000_000} Mbps"
    else -> "${bps / 1_000} kbps"
}
