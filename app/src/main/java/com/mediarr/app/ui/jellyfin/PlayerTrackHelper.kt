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

private const val EMBEDDED_SIDECAR_MAX_BYTES = 1_500_000_000L

private fun isBrazilianPortugueseLabel(stream: JellyfinMediaStream): Boolean {
    val label = "${stream.displayTitle.orEmpty()} ${stream.title.orEmpty()} ${stream.language.orEmpty()}"
        .lowercase(Locale.ROOT)
    return label.contains("brazil") || label.contains("brasil") || label.contains("pt-br") || label.contains("pt_br")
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
        return pickMatchingSubtitle(external, pref)
            ?: pickMatchingSubtitle(embedded, pref)
            ?: fullSubs.firstOrNull { it.isExternal && !it.isForced }
            ?: fullSubs.firstOrNull { it.isDefault && !it.isForced }
            ?: fullSubs.firstOrNull { !it.isForced }
    }

    val deviceNorm = normalizeLanguageCode(fallbackDeviceLang)
    return (if (deviceNorm.isNotEmpty()) pickMatchingSubtitle(fullSubs.filter { it.isExternal }, deviceNorm) else null)
        ?: fullSubs.firstOrNull { it.isExternal && !it.isForced }
        ?: fullSubs.firstOrNull { it.isDefault && !it.isForced }
        ?: (if (deviceNorm.isNotEmpty()) pickMatchingSubtitle(fullSubs, deviceNorm) else null)
        ?: fullSubs.firstOrNull { it.isDefault }
        ?: fullSubs.firstOrNull { !it.isForced }
}

private fun pickMatchingSubtitle(
    pool: List<JellyfinMediaStream>,
    pref: String,
): JellyfinMediaStream? {
    if (pool.isEmpty()) return null
    if (pref == "pt-br") {
        val br = pool.firstOrNull { isBrazilianPortugueseLabel(it) && !it.isForced }
            ?: pool.firstOrNull { isBrazilianPortugueseLabel(it) }
        if (br != null) return br
    }
    return pool.firstOrNull { normalizeLanguageCode(it.language) == pref && !it.isForced }
        ?: pool.firstOrNull { normalizeLanguageCode(it.language) == pref }
        ?: pool.firstOrNull { matchesLanguagePreference(it.language, pref) && !it.isForced }
        ?: pool.firstOrNull { matchesLanguagePreference(it.language, pref) }
}

fun shouldUseSidecarSubtitle(
    stream: JellyfinMediaStream?,
    useTranscode: Boolean,
    mediaSizeBytes: Long? = null,
): Boolean {
    if (stream == null) return false
    if (stream.isExternal || useTranscode) return true
    return stream.isTextSubtitleStream &&
        mediaSizeBytes != null &&
        mediaSizeBytes in 1L..EMBEDDED_SIDECAR_MAX_BYTES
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
