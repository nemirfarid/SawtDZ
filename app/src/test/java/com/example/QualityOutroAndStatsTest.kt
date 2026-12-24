package com.example

import com.example.data.audio.AudioTrimmerProcessor
import com.example.data.audio.SilenceCutPreset
import com.example.data.audio.WavAudioUtils
import com.example.data.local.ReelPerformanceAnalytics
import com.example.data.local.ReelPerformanceCodec
import com.example.data.local.ReelPerformanceEntry
import com.example.data.local.ReelPerformancePlatform
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelExportQuality
import com.example.data.model.SlideshowMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class QualityOutroAndStatsTest {

    @Test
    fun exportQuality_outputsEvenDimensionsAndScalesBitrate() {
        assertEquals(720, ReelExportQuality.FAST_720P.outputWidth(ReelAspectRatio.VERTICAL_9_16))
        assertEquals(1280, ReelExportQuality.FAST_720P.outputHeight(ReelAspectRatio.VERTICAL_9_16))
        assertEquals(1080, ReelExportQuality.HD_1080P.outputWidth(ReelAspectRatio.VERTICAL_9_16))
        assertEquals(1920, ReelExportQuality.HD_1080P.outputHeight(ReelAspectRatio.VERTICAL_9_16))
        assertEquals(0, ReelExportQuality.HD_1080P.outputHeight(ReelAspectRatio.PORTRAIT_4_5) % 2)

        val size720 = ReelExportQuality.FAST_720P.estimatedFileSizeBytes(30_000L, hasStereoMusic = true)
        val size1080 = ReelExportQuality.HD_1080P.estimatedFileSizeBytes(30_000L, hasStereoMusic = true)
        assertTrue("1080p estimate should exceed 720p estimate", size1080 > size720)
    }

    @Test
    fun outroAnimationState_fadesInAndPopsSmoothly() {
        val start = SlideshowMath.outroAnimationState(0L, 2_000L)
        val mid = SlideshowMath.outroAnimationState(320L, 2_000L)
        val settle = SlideshowMath.outroAnimationState(1_200L, 2_000L)

        assertEquals(0f, start.alpha, 0.001f)
        assertEquals(1f, mid.alpha, 0.01f)
        assertTrue("Spring pop should exceed 1.0 at peak", mid.scale >= 1.0f)
        assertEquals(1f, settle.scale, 0.001f)
        assertTrue("Pulse should stay subtle", settle.pulse in 0.94f..1.06f)
    }

    @Test
    fun analyzeSilences_detectsLongPausesAccurately() {
        val sampleRate = 16_000
        val totalSamples = sampleRate * 3 // 1s speech, 1s silence, 1s speech
        val pcm = ByteArray(totalSamples * 2)
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            val isSpeech = i < sampleRate || i >= sampleRate * 2
            val sample = if (isSpeech) {
                (sin(2.0 * PI * 440.0 * i / sampleRate) * 14_000.0).toInt().toShort()
            } else {
                0
            }
            buf.putShort(i * 2, sample)
        }
        val wav = WavAudioUtils.wrapPcmAsWav(pcm, sampleRate = sampleRate, channels = 1)
        val gentle = AudioTrimmerProcessor.analyzeSilences(wav, preset = SilenceCutPreset.GENTLE)
        val turbo = AudioTrimmerProcessor.analyzeSilences(wav, preset = SilenceCutPreset.TURBO)

        assertTrue(gentle != null && gentle.pauseCount >= 1)
        assertTrue(turbo != null && turbo.estimatedRemovedMs >= gentle!!.estimatedRemovedMs)
    }

    @Test
    fun reelPerformanceCodec_roundTripsAndSummarizesBestHook() {
        val entries = listOf(
            ReelPerformanceEntry(
                id = "a",
                title = "Astuce Alger",
                hookHeadline = "غلطتك الكبيرة فالدفع",
                platform = ReelPerformancePlatform.TIKTOK,
                views = 12_000,
                likes = 950,
                comments = 120,
                shares = 210,
                saves = 480,
                postedHour = 21
            ),
            ReelPerformanceEntry(
                id = "b",
                title = "Promo Boutique",
                hookHeadline = "عرض خاص اليوم",
                platform = ReelPerformancePlatform.INSTAGRAM,
                views = 2_000,
                likes = 120,
                comments = 10,
                shares = 8,
                saves = 15,
                postedHour = 14
            )
        )
        val encoded = ReelPerformanceCodec.encode(entries)
        val decoded = ReelPerformanceCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals("a", decoded.first().id)

        val summary = ReelPerformanceAnalytics.summarize(decoded)
        assertEquals(14_000L, summary.totalViews)
        assertEquals("غلطتك الكبيرة فالدفع", summary.bestHook)
        assertEquals(21, summary.bestHour)
        assertEquals(ReelPerformancePlatform.TIKTOK, summary.topPlatform)
    }
}
