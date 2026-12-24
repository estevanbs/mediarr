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
        assertNull(pickPreferredSubtitleStream(subs, "deu", "en"))

        // Sidecar only for external or HLS transcode; Direct Play embedded uses native MKV demuxer
        assertTrue(shouldUseSidecarSubtitle(subs[0], useTranscode = false))
        assertFalse(shouldUseSidecarSubtitle(subs[1], useTranscode = false))
        assertTrue(shouldUseSidecarSubtitle(subs[1], useTranscode = true))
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
