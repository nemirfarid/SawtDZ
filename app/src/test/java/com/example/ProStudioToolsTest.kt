package com.example

import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.audio.LocalAudioDecoder
import com.example.data.audio.ReelCoverExporter
import com.example.data.audio.SoundDesignMixer
import com.example.data.model.AudioClipEntity
import com.example.data.model.CinemaColorGrade
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelVideoOptions
import com.example.data.model.SlideTransitionStyle
import com.example.data.model.ViralFixType
import com.example.data.model.ViralScoreEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class ProStudioToolsTest {

    private fun sampleClip(title: String = "Mon Reel", durationMs: Long = 22_000L) = AudioClipEntity(
        id = 1L,
        title = title,
        sourceText = "Texte de test pour SawtDZ",
        darijaArabic = "شوف النتيجة. هاد الطريقة سهلة بزاف. جربها اليوم وقولي رايك!",
        darijaArabizi = "Chouf natija",
        voiceId = "dz_male_1",
        dialectId = "algiers",
        toneId = "energetic",
        category = "reels",
        sourceKind = "tts",
        filePath = "/tmp/sample.wav",
        durationMs = durationMs,
        sampleRateHz = 24_000,
        fileSizeBytes = 1024L,
        waveformCsv = "",
        createdAt = 0L
    )

    private fun makePcm16(samples: ShortArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
        return bytes
    }

    private fun readPcm16(bytes: ByteArray): ShortArray {
        val out = ShortArray(bytes.size / 2)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(out)
        return out
    }

    @Test
    fun viralScore_rewardsOptimizedReelAndFlagsMissingFixes() {
        val weakOptions = ReelVideoOptions(
            aspectRatio = ReelAspectRatio.SQUARE_1_1,
            hookHeadline = "",
            enableHookZoomPunch = false,
            enableViralPacingReset = false,
            hookSfx = HookSfxType.NONE,
            ambientBed = AmbientBedStyle.NONE,
            transitionStyle = SlideTransitionStyle.CROSSFADE,
            colorGrade = CinemaColorGrade.NATURAL,
            enableFilmGrain = false,
            vignetteIntensity = 0f
        )
        val weakReport = ViralScoreEngine.evaluate(sampleClip(durationMs = 70_000L), weakOptions, photoCount = 1)
        assertTrue("Expected weak score < 40, got ${weakReport.totalScore}", weakReport.totalScore < 40)
        assertTrue(weakReport.tips.any { it.fixType == ViralFixType.ENABLE_HOOK_ZOOM })

        val proOptions = ReelVideoOptions(
            aspectRatio = ReelAspectRatio.VERTICAL_9_16,
            hookHeadline = "شوف النتيجة قبل ما تحكم!",
            enableHookZoomPunch = true,
            enableViralPacingReset = true,
            hookSfx = HookSfxType.WHOOSH,
            ambientBed = AmbientBedStyle.ORIENTAL_PULSE,
            ambientVolume = 0.14f,
            customMusicUri = "content://media/audio/123",
            transitionStyle = SlideTransitionStyle.ZOOM_PUSH,
            colorGrade = CinemaColorGrade.GOLDEN_ALGIERS,
            enableFilmGrain = true,
            vignetteIntensity = 0.24f,
            showFollowCta = true
        )
        val proReport = ViralScoreEngine.evaluate(
            sampleClip(title = "Mon Reel (Propre)", durationMs = 24_000L),
            proOptions,
            photoCount = 4
        )
        assertTrue("Expected pro score >= 95, got ${proReport.totalScore}", proReport.totalScore >= 95)
        assertTrue("Expected zero tips for maximized Reel, got ${proReport.tips}", proReport.tips.isEmpty())
    }

    @Test
    fun localAudioDecoder_convertPcmFormat_resamplesAndDownmixes() {
        // 100 stereo frames at 48kHz -> expect 50 mono frames at 24kHz
        val stereo = ShortArray(200) { i -> if (i % 2 == 0) 10_000 else -2_000 }
        val converted = LocalAudioDecoder.convertPcmFormat(
            srcPcm = makePcm16(stereo),
            srcRate = 48_000,
            srcChannels = 2,
            dstRate = 24_000,
            dstChannels = 1
        )
        val monoOut = readPcm16(converted)
        assertEquals(50, monoOut.size)
        // Average of 10000 and -2000 is 4000
        assertTrue("Expected downmixed value near 4000, got ${monoOut[10]}", abs(monoOut[10] - 4000) <= 5)

        // Identity pass-through
        val same = LocalAudioDecoder.convertPcmFormat(
            srcPcm = makePcm16(stereo),
            srcRate = 48_000,
            srcChannels = 2,
            dstRate = 48_000,
            dstChannels = 2
        )
        assertEquals(stereo.size * 2, same.size)
    }

    @Test
    fun soundDesignMixer_loopsCustomMusicAndAvoidsClipping() {
        val sampleRate = 24_000
        val voice = ShortArray(sampleRate) { 0 } // 1s silence to verify music comes through clearly
        val shortLoopMusic = ShortArray(1_000) { 12_000 }

        val mixed = SoundDesignMixer.mixIntoPcm(
            voicePcm = makePcm16(voice),
            sampleRate = sampleRate,
            channels = 1,
            hookSfx = HookSfxType.NONE,
            ambientBed = AmbientBedStyle.NONE,
            ambientVolume = 0.25f,
            includeCtaChime = false,
            customMusicPcm = makePcm16(shortLoopMusic)
        )
        val out = readPcm16(mixed)
        assertEquals(voice.size, out.size)
        // Halfway through the 1s clip, fade-in finished and loop should be active & audible
        val midSample = abs(out[sampleRate / 2].toInt())
        assertTrue("Expected audible looped custom music > 1000, got $midSample", midSample > 1000)
        assertTrue("Expected soft-limited peak < 32700", out.all { abs(it.toInt()) < 32_700 })
    }

    @Test
    fun reelCoverExporter_buildCarouselSlides_capsAtMaxAndIncludesCoverAndCta() {
        val slides = ReelCoverExporter.buildCarouselSlides(
            hookHeadline = "سر النجاح فـ Reels",
            badgeLabel = "نصيحة DZ",
            fullScript = "الأولى هي البداية القوية. الثانية هي الصوت الواضح. الثالثة هي الصورة المتحركة. الرابعة هي النهاية الذكية. الخامسة هي الاستمرارية.",
            ctaText = "تابعني للمزيد",
            handleText = "@sawtdz",
            maxSlides = 5
        )
        assertEquals(5, slides.size)
        assertTrue(slides.first().isCover)
        assertTrue(slides.last().isCta)
        assertEquals(1, slides.first().index)
        assertEquals(5, slides.last().index)
        assertTrue(slides.all { it.total == 5 && it.headline.isNotBlank() })

        // Empty script gracefully produces 2 slides (cover + CTA)
        val minimal = ReelCoverExporter.buildCarouselSlides(
            hookHeadline = "Hook",
            badgeLabel = "DZ",
            fullScript = "",
            ctaText = "Abonnez-vous",
            handleText = "",
            maxSlides = 5
        )
        assertEquals(2, minimal.size)
        assertTrue(minimal.first().isCover)
        assertTrue(minimal.last().isCta)
    }

    @Test
    fun viralBeats_synthesizeAudibleNonClippingAudio() {
        val sampleRate = 24_000
        val silentVoice = makePcm16(ShortArray(sampleRate) { 0 })
        val allBeats = AmbientBedStyle.entries.filter { it != AmbientBedStyle.NONE }
        assertEquals("Expected 16 musical beats", 16, allBeats.size)
        allBeats.forEach { bed ->
            val mixed = SoundDesignMixer.mixIntoPcm(
                voicePcm = silentVoice,
                sampleRate = sampleRate,
                channels = 1,
                hookSfx = HookSfxType.NONE,
                ambientBed = bed,
                ambientVolume = 0.16f,
                includeCtaChime = false
            )
            val samples = readPcm16(mixed)
            assertEquals(sampleRate, samples.size)
            val peak = samples.maxOf { abs(it.toInt()) }
            assertTrue("Expected audible peak > 150 for ${bed.id}, got $peak", peak > 150)
            assertTrue("Expected no clipping for ${bed.id}, got $peak", peak < 32_700)
        }
        assertEquals(16, com.example.data.audio.TrendingAudioCatalog.picks.size)
    }

    @Test
    fun soundLibrary_previewWavAndFilteringWork() {
        val wav = SoundDesignMixer.synthesizePreviewWav(AmbientBedStyle.DRILL_DZ, durationSec = 1.0, sampleRate = 24_000)
        assertEquals('R'.code.toByte(), wav[0])
        assertEquals('I'.code.toByte(), wav[1])
        assertEquals('F'.code.toByte(), wav[2])
        assertEquals('F'.code.toByte(), wav[3])
        assertEquals(44 + 24_000 * 2, wav.size)

        val dzTracks = com.example.data.audio.TrendingAudioCatalog.filter(
            query = "",
            category = com.example.data.audio.SoundTrackCategory.DZ_MAGHREB,
            favoriteIds = emptySet()
        )
        assertEquals(5, dzTracks.size)

        val phonkMatch = com.example.data.audio.TrendingAudioCatalog.filter(
            query = "montagem",
            category = com.example.data.audio.SoundTrackCategory.ALL,
            favoriteIds = emptySet()
        )
        assertTrue(phonkMatch.isNotEmpty())

        val favOnly = com.example.data.audio.TrendingAudioCatalog.filter(
            query = "",
            category = com.example.data.audio.SoundTrackCategory.FAVORITES,
            favoriteIds = setOf("trend_rai_gasba", "trend_gnawa_groove")
        )
        assertEquals(2, favOnly.size)
    }

    @Test
    fun followerMagnet_timingMathWorks() {
        assertEquals(0f, com.example.data.model.SlideshowMath.commentPromptAlpha(0.10f, true), 0.001f)
        assertEquals(1f, com.example.data.model.SlideshowMath.commentPromptAlpha(0.55f, true), 0.001f)
        assertEquals(0f, com.example.data.model.SlideshowMath.commentPromptAlpha(0.55f, false), 0.001f)

        assertEquals(0f, com.example.data.model.SlideshowMath.saveBadgeAlpha(0.40f, true), 0.001f)
        assertEquals(1f, com.example.data.model.SlideshowMath.saveBadgeAlpha(0.75f, true), 0.001f)

        assertEquals(0f, com.example.data.model.SlideshowMath.doubleTapBurstAlpha(0.10f, true), 0.001f)
        assertEquals(1f, com.example.data.model.SlideshowMath.doubleTapBurstAlpha(0.32f, true), 0.001f)

        val popScale = com.example.data.model.SlideshowMath.kineticCtaScale(240L, true)
        assertTrue("Expected bounce overshoot >= 1.05, got $popScale", popScale >= 1.05f)
        assertEquals(1f, com.example.data.model.SlideshowMath.kineticCtaScale(240L, false), 0.001f)
    }
}
