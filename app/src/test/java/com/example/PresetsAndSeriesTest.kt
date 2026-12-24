package com.example

import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.audio.MusicSyncEngine
import com.example.data.local.BuiltInStylePresets
import com.example.data.local.VideoStylePreset
import com.example.data.local.VideoStylePresetCodec
import com.example.data.model.CaptionPosition
import com.example.data.model.CinemaColorGrade
import com.example.data.model.KaraokeColorStyle
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelVisualTheme
import com.example.data.model.SeriesTopicCatalog
import com.example.data.model.SlideTransitionStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PresetsAndSeriesTest {

    @Test
    fun karaokeColorStylesResolveExpectedPillAndTextColors() {
        val theme = ReelVisualTheme.ALGER_NUIT
        assertEquals(5, KaraokeColorStyle.entries.size)

        // THEME delegates dynamically to the active ReelVisualTheme
        assertEquals(theme.secondaryAccentArgb, KaraokeColorStyle.THEME.resolvedPillArgb(theme))
        assertEquals(theme.bgTopArgb, KaraokeColorStyle.THEME.resolvedActiveTextArgb(theme))

        // Fixed pro palettes override theme colors deterministically
        assertEquals(0xFFFFE135.toInt(), KaraokeColorStyle.HORMOZI_YELLOW.resolvedPillArgb(theme))
        assertEquals(0xFF00F2EA.toInt(), KaraokeColorStyle.NEON_CYAN.resolvedPillArgb(theme))
        assertEquals(0xFFFFFFFF.toInt(), KaraokeColorStyle.MINIMAL_WHITE.resolvedPillArgb(theme))
        assertEquals(0xFFFF5A5F.toInt(), KaraokeColorStyle.DZ_CORAL.resolvedPillArgb(theme))

        // Fallback on unknown id
        assertEquals(KaraokeColorStyle.THEME, KaraokeColorStyle.fromId("unknown_style"))
        assertEquals(KaraokeColorStyle.NEON_CYAN, KaraokeColorStyle.fromId("neon"))
    }

    @Test
    fun evaluateSyncAppliesChorusStartOffsetCorrectly() {
        // 60s MP3 started at 0:20 -> 0:40 remaining
        val summary60 = MusicSyncEngine.evaluateSync(
            voiceDurationMs = 25_000L,
            musicDurationMs = 60_000L,
            matchVideoToMusic = true,
            trimMusicToVoiceEnd = false,
            trimMusicTo90s = false,
            musicStartOffsetMs = 20_000L
        )
        assertEquals(40_000L, summary60.musicDurationMs)
        assertEquals(40_000L, summary60.effectiveVideoDurationMs)
        assertTrue(summary60.hasSilentTail)
        assertEquals(15, summary60.recommendedExtraSeconds)
        assertFalse(summary60.exceedsInstagramLimit)

        // 115s MP3 started at 0:45 -> 0:70 remaining (no longer exceeds 90s Reels cap!)
        val summaryLong = MusicSyncEngine.evaluateSync(
            voiceDurationMs = 30_000L,
            musicDurationMs = 115_000L,
            matchVideoToMusic = true,
            trimMusicToVoiceEnd = false,
            trimMusicTo90s = false,
            musicStartOffsetMs = 45_000L
        )
        assertEquals(70_000L, summaryLong.musicDurationMs)
        assertEquals(70_000L, summaryLong.effectiveVideoDurationMs)
        assertFalse(summaryLong.exceedsInstagramLimit)
    }

    @Test
    fun shiftBeatsForOffsetDropsEarlierBeatsAndShiftsRemaining() {
        val rawBeats = listOf(500L, 12_000L, 15_000L, 16_400L, 20_000L)
        val shifted = MusicSyncEngine.shiftBeatsForOffset(rawBeats, startOffsetMs = 15_000L)
        assertEquals(listOf(0L, 1_400L, 5_000L), shifted)

        // Zero or negative offset leaves list unchanged
        assertEquals(rawBeats, MusicSyncEngine.shiftBeatsForOffset(rawBeats, startOffsetMs = 0L))
    }

    @Test
    fun videoStylePresetCodecRoundTripsCustomPresetsAndIgnoresBuiltIns() {
        val custom = VideoStylePreset(
            id = "custom_101",
            name = "Mon Look Viral DZ",
            isBuiltIn = false,
            aspectRatio = ReelAspectRatio.PORTRAIT_4_5,
            theme = ReelVisualTheme.SAHARA_DORE,
            colorGrade = CinemaColorGrade.GOLDEN_ALGIERS,
            enableFilmGrain = false,
            transitionStyle = SlideTransitionStyle.ZOOM_PUSH,
            photoPackId = "alger",
            captionPosition = CaptionPosition.CENTER,
            karaokeSubtitles = true,
            karaokeStyle = KaraokeColorStyle.HORMOZI_YELLOW,
            showProgressBar = true,
            showWaveform = true,
            showFollowCta = true,
            enableKineticCta = false,
            showCommentPrompt = true,
            showSaveBadge = true,
            enableDoubleTapCue = true,
            ambientBed = AmbientBedStyle.RAI_TRAP_DZ,
            ambientVolume = 0.22f,
            hookSfx = HookSfxType.BASS_DROP
        )

        val encoded = VideoStylePresetCodec.encode(BuiltInStylePresets.all + custom)
        val decoded = VideoStylePresetCodec.decode(encoded)

        assertEquals(1, decoded.size)
        val restored = decoded.first()
        assertEquals(custom.id, restored.id)
        assertEquals(custom.name, restored.name)
        assertEquals(custom.aspectRatio, restored.aspectRatio)
        assertEquals(custom.theme, restored.theme)
        assertEquals(custom.colorGrade, restored.colorGrade)
        assertEquals(custom.enableFilmGrain, restored.enableFilmGrain)
        assertEquals(custom.transitionStyle, restored.transitionStyle)
        assertEquals(custom.photoPackId, restored.photoPackId)
        assertEquals(custom.captionPosition, restored.captionPosition)
        assertEquals(custom.karaokeStyle, restored.karaokeStyle)
        assertEquals(custom.showWaveform, restored.showWaveform)
        assertEquals(custom.showCommentPrompt, restored.showCommentPrompt)
        assertEquals(custom.ambientBed, restored.ambientBed)
        assertEquals(custom.ambientVolume, restored.ambientVolume, 0.001f)
        assertEquals(custom.hookSfx, restored.hookSfx)
    }

    @Test
    fun starterSeriesHasThreeConnectedArabicEpisodesWithCliffhangers() {
        val episodes = SeriesTopicCatalog.starterEpisodes
        assertEquals(3, episodes.size)
        assertEquals(listOf(1, 2, 3), episodes.map { it.partNumber })
        episodes.forEach { ep ->
            assertTrue("Title FR missing", ep.titleFr.isNotBlank())
            assertTrue("Hook AR missing", ep.hookHeadlineAr.isNotBlank())
            assertTrue("Script AR missing", ep.scriptAr.isNotBlank())
            assertTrue("Cliffhanger AR missing", ep.cliffhangerAr.isNotBlank())
        }
    }
}
