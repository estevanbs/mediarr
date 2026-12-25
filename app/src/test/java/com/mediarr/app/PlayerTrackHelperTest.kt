package com.mediarr.app

import com.mediarr.app.core.model.JellyfinItem
import com.mediarr.app.core.model.JellyfinMediaSegment
import com.mediarr.app.core.model.JellyfinMediaSource
import com.mediarr.app.core.model.JellyfinMediaStream
import com.mediarr.app.ui.jellyfin.SUBTITLE_PREF_OFF
import com.mediarr.app.ui.jellyfin.SUBTITLE_SIZE_LARGE
import com.mediarr.app.ui.jellyfin.SUBTITLE_STYLE_BOX
import com.mediarr.app.ui.jellyfin.SUBTITLE_STYLE_OUTLINE
import com.mediarr.app.ui.jellyfin.activeIntroSegment
import com.mediarr.app.ui.jellyfin.isSignsOrSongsTrack
import com.mediarr.app.ui.jellyfin.matchesLanguagePreference
import com.mediarr.app.ui.jellyfin.normalizeLanguageCode
import com.mediarr.app.ui.jellyfin.normalizeSubtitleStyle
import com.mediarr.app.ui.jellyfin.pickPreferredAudioStream
import com.mediarr.app.ui.jellyfin.pickPreferredSubtitleStream
import com.mediarr.app.ui.jellyfin.sanitizeSubtitleScale
import com.mediarr.app.ui.jellyfin.shouldUseSidecarSubtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerTrackHelperTest {

    @Test
    fun normalizesAndMatchesLanguageCodes() {
        assertEquals("pt-br", normalizeLanguageCode("pt-BR"))
        assertEquals("pt-br", normalizeLanguageCode("pob"))
        assertEquals("pt", normalizeLanguageCode("por"))
        assertEquals("en", normalizeLanguageCode("eng"))
        assertEquals("", normalizeLanguageCode(null))
        assertEquals("", normalizeLanguageCode("und"))
        assertEquals("", normalizeLanguageCode("   "))
        assertEquals("nl", normalizeLanguageCode("nl"))
        assertTrue(matchesLanguagePreference("pt-br", "por"))
        assertTrue(matchesLanguagePreference("eng", "en-US"))
        assertFalse(matchesLanguagePreference("deu", "pt-br"))
        assertFalse(matchesLanguagePreference(null, "en"))
        assertFalse(matchesLanguagePreference("en", null))
        assertFalse(matchesLanguagePreference("und", "en"))
    }

    @Test
    fun picksLastUsedAudioOrFallsBackToDefault() {
        val audioTracks = listOf(
            JellyfinMediaStream(index = 1, type = "Audio", language = "eng", isDefault = true),
            JellyfinMediaStream(index = 2, type = "Audio", language = "por", isDefault = false),
            JellyfinMediaStream(index = 3, type = "Audio", language = "jpn", isDefault = false),
        )
        assertEquals(2, pickPreferredAudioStream(audioTracks, "pt-br")?.index)
        assertEquals(3, pickPreferredAudioStream(audioTracks, "ja")?.index)
        assertEquals(1, pickPreferredAudioStream(audioTracks, "")?.index)
        assertEquals(1, pickPreferredAudioStream(audioTracks, "spa")?.index)
    }

    @Test
    fun picksLastUsedSubtitlePrefersExternalAndHonorsOff() {
        val subs = listOf(
            JellyfinMediaStream(
                index = 0,
                type = "Subtitle",
                language = "pt-br",
                isExternal = true,
                isDefault = false,
            ),
            JellyfinMediaStream(
                index = 3,
                type = "Subtitle",
                language = "eng",
                isExternal = false,
                isDefault = true,
                isForced = true,
            ),
            JellyfinMediaStream(
                index = 4,
                type = "Subtitle",
                language = "por",
                isExternal = false,
                isDefault = false,
            ),
        )

        assertNull(pickPreferredSubtitleStream(subs, SUBTITLE_PREF_OFF, "pt"))
        assertEquals(0, pickPreferredSubtitleStream(subs, "pt-br", "en")?.index)
        assertEquals(0, pickPreferredSubtitleStream(subs, "por", "en")?.index)
        assertEquals(0, pickPreferredSubtitleStream(subs, "", "pt")?.index)
        // Missing preferred language falls back to best available non-forced external track
        assertEquals(0, pickPreferredSubtitleStream(subs, "deu", "en")?.index)

        // Sidecar for external, HLS transcode, or compact embedded MKVs (<= 1.5 GB) to prevent MKV sparse-sub stalls
        assertTrue(shouldUseSidecarSubtitle(subs[0], useTranscode = false))
        assertFalse(shouldUseSidecarSubtitle(subs[1], useTranscode = false))
        assertFalse(shouldUseSidecarSubtitle(subs[1], useTranscode = false, mediaSizeBytes = 4_000_000_000L))
        assertTrue(shouldUseSidecarSubtitle(subs[1], useTranscode = false, mediaSizeBytes = 177_265_113L))
        assertTrue(shouldUseSidecarSubtitle(subs[1], useTranscode = true))

        // Prefer Brazilian Portuguese label over generic Portuguese when pt-br is preferred
        val ldrSubs = listOf(
            JellyfinMediaStream(index = 21, type = "Subtitle", language = "por", displayTitle = "Portuguese - SUBRIP"),
            JellyfinMediaStream(index = 22, type = "Subtitle", language = "por", displayTitle = "Brazilian - Portuguese - SUBRIP"),
        )
        assertEquals(22, pickPreferredSubtitleStream(ldrSubs, "pt-br")?.index)
    }

    @Test
    fun skipsAnimeSignsAndSongsTracksInFavorOfFullDialogue() {
        val aotSubs = listOf(
            JellyfinMediaStream(
                index = 0,
                type = "Subtitle",
                language = "pt-br",
                displayTitle = "Portuguese (Brazil) - SUBRIP - External",
                isExternal = true,
                isDefault = false,
            ),
            JellyfinMediaStream(
                index = 4,
                type = "Subtitle",
                language = "eng",
                displayTitle = "English [Signs-Songs] - Default - ASS",
                isExternal = false,
                isDefault = true,
                isForced = false,
            ),
            JellyfinMediaStream(
                index = 5,
                type = "Subtitle",
                language = "eng",
                displayTitle = "English [Full] - ASS",
                isExternal = false,
                isDefault = false,
                isForced = false,
            ),
        )
        assertTrue(isSignsOrSongsTrack(aotSubs[1]))
        assertFalse(isSignsOrSongsTrack(aotSubs[2]))
        // No saved preference: picks external pt-BR instead of default Signs-Songs
        assertEquals(0, pickPreferredSubtitleStream(aotSubs, "", "en")?.index)
        // Saved English preference: picks English [Full], NOT Signs-Songs
        assertEquals(5, pickPreferredSubtitleStream(aotSubs, "en", "en")?.index)
        // Season 4 style (no external pt-BR): falls back to English [Full], not Signs-Songs or Off
        val s4Subs = listOf(aotSubs[1], aotSubs[2])
        assertEquals(5, pickPreferredSubtitleStream(s4Subs, "pt-br", "pt")?.index)
    }

    @Test
    fun resolvesPrimaryFileSizeBytesFromMediaSources() {
        val movie = JellyfinItem(
            id = "m1",
            name = "AlphaGo",
            type = "Movie",
            mediaSources = listOf(JellyfinMediaSource(id = "s1", size = 3_556_454_946L)),
        )
        assertEquals(3_556_454_946L, movie.primaryFileSizeBytes)
        assertNull(JellyfinItem(id = "m2", name = "Unknown", type = "Movie").primaryFileSizeBytes)
    }

    @Test
    fun sanitizesSubtitleAppearanceAndDetectsActiveIntroSegment() {
        assertEquals(0.75f, sanitizeSubtitleScale(0.2f), 0.001f)
        assertEquals(1.8f, sanitizeSubtitleScale(3.0f), 0.001f)
        assertEquals(SUBTITLE_SIZE_LARGE, sanitizeSubtitleScale(SUBTITLE_SIZE_LARGE), 0.001f)

        assertEquals(SUBTITLE_STYLE_OUTLINE, normalizeSubtitleStyle("outline"))
        assertEquals(SUBTITLE_STYLE_OUTLINE, normalizeSubtitleStyle("OUTLINE"))
        assertEquals(SUBTITLE_STYLE_BOX, normalizeSubtitleStyle("box"))
        assertEquals(SUBTITLE_STYLE_BOX, normalizeSubtitleStyle("unknown"))

        val intro = JellyfinMediaSegment(
            id = "seg1",
            itemId = "ep1",
            type = "Intro",
            startTicks = 100_000_000L, // 10_000 ms
            endTicks = 450_000_000L,   // 45_000 ms
        )
        val outro = JellyfinMediaSegment(
            id = "seg2",
            itemId = "ep1",
            type = "Outro",
            startTicks = 900_000_000L,
            endTicks = 1_000_000_000L,
        )
        val invalid = JellyfinMediaSegment(id = "seg3", type = "Intro", startTicks = 500_000_000L, endTicks = 500_000_000L)
        val segs = listOf(outro, invalid, intro)

        assertNull(activeIntroSegment(segs, -1L))
        assertNull(activeIntroSegment(segs, 9_999L))
        assertEquals("seg1", activeIntroSegment(segs, 10_000L)?.id)
        assertEquals("seg1", activeIntroSegment(segs, 25_000L)?.id)
        assertNull(activeIntroSegment(segs, 45_000L))
        assertNull(activeIntroSegment(segs, 95_000L))
    }
}
