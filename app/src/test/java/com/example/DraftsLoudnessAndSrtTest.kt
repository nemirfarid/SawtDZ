package com.example

import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.audio.ReelSubtitleExporter
import com.example.data.audio.VoiceLoudnessNormalizer
import com.example.data.local.VideoProjectDraft
import com.example.data.local.VideoProjectDraftCodec
import com.example.data.model.AudioClipEntity
import com.example.data.model.CaptionPosition
import com.example.data.model.CinemaColorGrade
import com.example.data.model.ImportedClipItem
import com.example.data.model.ImportedClipKind
import com.example.data.model.ImportedClipPlanner
import com.example.data.model.KaraokeColorStyle
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelVideoOptions
import com.example.data.model.ReelVisualTheme
import com.example.data.model.SlideTransitionStyle
import com.example.data.model.SubtitleSegment
import com.example.data.model.WatermarkCorner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class DraftsLoudnessAndSrtTest {

    private fun makeSinePcm(amplitude: Float, frames: Int = 8_000, sampleRate: Int = 16_000): ByteArray {
        val out = ByteArray(frames * 2)
        val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) {
            val s = (sin(2.0 * Math.PI * 300.0 * i / sampleRate) * amplitude * 32767.0)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            buf.putShort(i * 2, s)
        }
        return out
    }

    @Test
    fun loudnessNormalizerBoostsQuietSpeechAndRespectsPeakCeiling() {
        val quiet = makeSinePcm(amplitude = 0.08f)
        val (normQuiet, quietStats) = VoiceLoudnessNormalizer.normalizePcm16(quiet)
        assertTrue("Expected gain boost > 4 dB, got ${quietStats.appliedGainDb}", quietStats.appliedGainDb > 4.0)
        assertTrue("Expected louder output RMS", quietStats.outputRmsDb > quietStats.inputRmsDb + 4.0)
        assertTrue("Peak must respect -1 dBFS ceiling", quietStats.outputPeak <= VoiceLoudnessNormalizer.DEFAULT_PEAK_CEILING + 0.005f)
        assertEquals(quiet.size, normQuiet.size)

        // Loud signal must be softly limited without exceeding ceiling
        val loud = makeSinePcm(amplitude = 0.99f)
        val (_, loudStats) = VoiceLoudnessNormalizer.normalizePcm16(loud)
        assertTrue("Loud peak must be capped", loudStats.outputPeak <= VoiceLoudnessNormalizer.DEFAULT_PEAK_CEILING + 0.005f)

        // Silence stays untouched
        val silence = ByteArray(4_000)
        val (_, silStats) = VoiceLoudnessNormalizer.normalizePcm16(silence)
        assertEquals(0.0, silStats.appliedGainDb, 0.001)
    }

    @Test
    fun cutTransitionsFadeAndFlashSubtlyOnlyAfterFirstSlot() {
        val slotZero = ImportedClipPlanner.cutTransitionAt(localSlotMs = 20L, slotIndex = 0, enabled = true)
        assertEquals(1f, slotZero.fadeInAlpha, 0.001f)
        assertEquals(0f, slotZero.whiteFlashAlpha, 0.001f)

        val disabled = ImportedClipPlanner.cutTransitionAt(localSlotMs = 20L, slotIndex = 2, enabled = false)
        assertEquals(1f, disabled.fadeInAlpha, 0.001f)
        assertEquals(0f, disabled.whiteFlashAlpha, 0.001f)

        val cutStart = ImportedClipPlanner.cutTransitionAt(localSlotMs = 0L, slotIndex = 1, enabled = true)
        assertTrue(cutStart.fadeInAlpha < 0.5f)
        assertTrue(cutStart.whiteFlashAlpha in 0.25f..0.31f)

        val settled = ImportedClipPlanner.cutTransitionAt(localSlotMs = 350L, slotIndex = 1, enabled = true)
        assertEquals(1f, settled.fadeInAlpha, 0.001f)
        assertEquals(0f, settled.whiteFlashAlpha, 0.001f)
    }

    @Test
    fun videoProjectDraftCodecRoundTripsCompleteState() {
        val draft = VideoProjectDraft(
            id = "draft_99",
            name = "Promo Alger Ramadhan",
            clipId = 42L,
            savedAtMs = 1_700_000_000_000L,
            aspectRatio = ReelAspectRatio.VERTICAL_9_16,
            theme = ReelVisualTheme.SAHARA_DORE,
            colorGrade = CinemaColorGrade.GOLDEN_ALGIERS,
            enableFilmGrain = true,
            transitionStyle = SlideTransitionStyle.ZOOM_PUSH,
            photoPackId = "alger",
            captionPosition = CaptionPosition.CENTER,
            karaokeSubtitles = true,
            karaokeStyle = KaraokeColorStyle.HORMOZI_YELLOW,
            hookHeadline = "عرض محدود اليوم!",
            subtitleText = "مرحبا بكم في دزاير",
            secondaryText = "Marhba bikoum fi DZ",
            customMusicUri = "content://media/audio/7",
            customMusicTitle = "rai_mix.mp3",
            musicStartOffsetMs = 15_000L,
            matchVideoToMusic = true,
            ambientBed = AmbientBedStyle.RAI_TRAP_DZ,
            ambientVolume = 0.18f,
            hookSfx = HookSfxType.BASS_DROP,
            normalizeVoiceLoudness = true,
            enableClipCutTransitions = true,
            muteImportedClipsAudio = true,
            keepBestClipsOnly = true,
            galleryImageUris = listOf("content://img/1", "content://img/2"),
            importedClips = listOf(
                ImportedClipItem(
                    id = "c1",
                    uriString = "content://vid/1",
                    displayName = "intro.mp4",
                    kind = ImportedClipKind.VIDEO,
                    durationMs = 4_200L,
                    width = 1920,
                    height = 1080,
                    watermarkCorner = WatermarkCorner.BOTTOM_RIGHT,
                    watermarkZoom = 1.22f
                )
            )
        )

        val encoded = VideoProjectDraftCodec.encode(listOf(draft))
        val decoded = VideoProjectDraftCodec.decode(encoded)
        assertEquals(1, decoded.size)
        val r = decoded.first()
        assertEquals("draft_99", r.id)
        assertEquals("Promo Alger Ramadhan", r.name)
        assertEquals(42L, r.clipId)
        assertEquals(KaraokeColorStyle.HORMOZI_YELLOW, r.karaokeStyle)
        assertEquals("content://media/audio/7", r.customMusicUri)
        assertEquals(15_000L, r.musicStartOffsetMs)
        assertTrue(r.normalizeVoiceLoudness)
        assertTrue(r.enableClipCutTransitions)
        assertTrue(r.keepBestClipsOnly)
        assertEquals(2, r.galleryImageUris.size)
        assertEquals(1, r.importedClips.size)
        assertEquals(WatermarkCorner.BOTTOM_RIGHT, r.importedClips.first().watermarkCorner)
        assertEquals(1.22f, r.importedClips.first().watermarkZoom, 0.001f)
    }

    @Test
    fun subtitleExporterFormatsSrtAndPlainTextScript() {
        assertEquals("00:01:05,250", ReelSubtitleExporter.formatSrtTimestamp(65_250L))
        val srt = ReelSubtitleExporter.buildSrtContent(
            listOf(
                SubtitleSegment("سلام خويا", 0L, 2_000L),
                SubtitleSegment("شوف هاد السر", 2_000L, 4_500L)
            )
        )
        assertTrue(srt.contains("1\n00:00:00,000 --> 00:00:02,000\nسلام خويا"))
        assertTrue(srt.contains("2\n00:00:02,000 --> 00:00:04,500\nشوف هاد السر"))

        val clip = AudioClipEntity(
            id = 5L,
            title = "Test",
            sourceText = "Test",
            darijaArabic = "سلام عليكم",
            darijaArabizi = "Salam alikoum",
            voiceId = "amine",
            dialectId = "algiers",
            toneId = "energetic",
            filePath = "/tmp/a.wav",
            durationMs = 4_000L,
            fileSizeBytes = 64_000L,
            sampleRateHz = 24_000,
            waveformCsv = "0.5"
        )
        val txt = ReelSubtitleExporter.buildPlainTextScript(
            clip = clip,
            options = ReelVideoOptions(hookHeadline = "اسمع هادي!")
        )
        assertTrue(txt.contains("اسمع هادي!"))
        assertTrue(txt.contains("سلام عليكم"))
        assertTrue(txt.contains("Salam alikoum"))
    }
}
