package com.mediarr.app.ui.jellyfin

import com.mediarr.app.core.model.JellyfinChapter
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

private const val MIN_CHAPTER_SEGMENT_MS = 5_000L
private const val MAX_CHAPTER_SEGMENT_MS = 600_000L
const val ENDING_FALLBACK_WINDOW_MS = 30_000L
const val ENDING_FALLBACK_MIN_DURATION_MS = 120_000L

private val INTRO_CHAPTER_REGEX = Regex(
    "^(?:intro(?:duction)?|opening(?:\\s+(?:credits?|theme|sequence|song))?|" +
        "op(?:\\s*\\d+)?|title\\s+sequence|main\\s+titles?|theme\\s+song|abertura)(?:\\s*\\d+)?$",
    RegexOption.IGNORE_CASE,
)

private val OUTRO_CHAPTER_REGEX = Regex(
    "^(?:outro|ending(?:\\s+(?:credits?|theme|sequence|song))?|ed(?:\\s*\\d+)?|" +
        "(?:end(?:ing)?|closing)\\s+credits?|credits|closing(?:\\s+(?:theme|sequence|song))?|encerramento)(?:\\s*\\d+)?$",
    RegexOption.IGNORE_CASE,
)

fun classifyChapterSegmentType(chapterName: String?): String? {
    val clean = chapterName?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return when {
        INTRO_CHAPTER_REGEX.matches(clean) -> "Intro"
        OUTRO_CHAPTER_REGEX.matches(clean) -> "Outro"
        else -> null
    }
}

fun deriveSegmentsFromChapters(
    chapters: List<JellyfinChapter>,
    runtimeTicks: Long?,
    itemId: String = "",
): List<JellyfinMediaSegment> {
    if (chapters.isEmpty()) return emptyList()
    val sorted = chapters.sortedBy { it.startPositionTicks }
    val result = mutableListOf<JellyfinMediaSegment>()
    for (i in sorted.indices) {
        val chapter = sorted[i]
        val segType = classifyChapterSegmentType(chapter.name) ?: continue
        val startTicks = chapter.startPositionTicks.coerceAtLeast(0L)
        val nextStart = sorted.getOrNull(i + 1)?.startPositionTicks
        val endTicks = nextStart ?: (runtimeTicks ?: 0L)
        if (endTicks <= startTicks) continue
        val durationMs = (endTicks - startTicks) / 10_000L
        if (durationMs !in MIN_CHAPTER_SEGMENT_MS..MAX_CHAPTER_SEGMENT_MS) continue
        result.add(
            JellyfinMediaSegment(
                id = "chapter_${segType.lowercase()}_$i",
                itemId = itemId,
                type = segType,
                startTicks = startTicks,
                endTicks = endTicks,
            ),
        )
    }
    return result
}

fun mergeMediaSegments(
    serverSegments: List<JellyfinMediaSegment>,
    chapterSegments: List<JellyfinMediaSegment>,
): List<JellyfinMediaSegment> {
    val validServer = serverSegments.filter { it.endMs > it.startMs }
    val serverTypes = validServer.map { it.type.lowercase() }.toSet()
    val fallback = chapterSegments.filter {
        it.endMs > it.startMs && it.type.lowercase() !in serverTypes
    }
    return (validServer + fallback).sortedBy { it.startTicks }
}

fun shouldShowEndingNextEpisodePrompt(
    activeSegment: JellyfinMediaSegment?,
    segments: List<JellyfinMediaSegment>,
    hasNextEpisode: Boolean,
    positionMs: Long,
    durationMs: Long,
): Boolean {
    if (!hasNextEpisode || positionMs < 0L) return false
    if (activeSegment != null && activeSegment.type.equals("Outro", ignoreCase = true)) {
        return true
    }
    val outroSegments = segments.filter {
        it.type.equals("Outro", ignoreCase = true) && it.endMs > it.startMs
    }
    if (outroSegments.isNotEmpty()) {
        val lastOutroEndMs = outroSegments.maxOf { it.endMs }
        val nearEnd = durationMs > 0L && durationMs - positionMs <= ENDING_FALLBACK_WINDOW_MS
        return positionMs >= lastOutroEndMs && nearEnd
    }
    val longEnough = durationMs >= ENDING_FALLBACK_MIN_DURATION_MS
    val inTailWindow = positionMs >= durationMs - ENDING_FALLBACK_WINDOW_MS && positionMs < durationMs
    return longEnough && inTailWindow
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
