package com.example

import com.example.data.audio.AudioTrimmerProcessor
import com.example.data.audio.WavAudioUtils
import com.example.data.local.PublishChecklistItem
import com.example.data.local.PublishChecklistState
import com.example.data.local.PublishReminderPreset
import com.example.data.local.PublishReminderTimeCalculator
import com.example.data.model.CinemaColorGrade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.sin

class CinemaAndPublishTest {

    @Test
    fun cinemaColorGrade_matricesHaveValidDimensionsAndFallbackSafely() {
        assertNull(CinemaColorGrade.NATURAL.colorMatrixValues())
        CinemaColorGrade.entries.filter { it != CinemaColorGrade.NATURAL }.forEach { grade ->
            val matrix = grade.colorMatrixValues()
            assertNotNull("Expected matrix for ${grade.id}", matrix)
            assertEquals("4x5 matrix must have 20 floats for ${grade.id}", 20, matrix!!.size)
        }
        assertEquals(CinemaColorGrade.NATURAL, CinemaColorGrade.fromId("unknown_grade"))
        assertEquals(CinemaColorGrade.GOLDEN_ALGIERS, CinemaColorGrade.fromId("golden_algiers"))
    }

    @Test
    fun audioTrimmerProcessor_trimsRangeAndAppliesSmoothEdgeFades() {
        val sampleRate = 16000
        val totalFrames = sampleRate * 2 // 2.0s
        val pcm = ByteArray(totalFrames * 2)
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalFrames) {
            val s = (sin(i * 0.08) * 18000).toInt().toShort()
            buf.putShort(s)
        }
        val wav = WavAudioUtils.wrapPcmAsWav(pcm, sampleRate = sampleRate, channels = 1)

        val result = AudioTrimmerProcessor.trimAndCleanWav(
            wavBytes = wav,
            startFraction = 0.25f,
            endFraction = 0.75f,
            removeSilences = false
        )
        assertNotNull(result)
        assertEquals(2000L, result!!.originalDurationMs)
        assertTrue("Expected ~1000ms trimmed clip, got ${result.trimmedDurationMs}", result.trimmedDurationMs in 950L..1050L)

        // First sample after linear fade-in must be zero to prevent clicks
        val outBuf = ByteBuffer.wrap(result.parsedAudio.wavBytes, 44, 4).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0, abs(outBuf.short.toInt()))
    }

    @Test
    fun audioTrimmerProcessor_removesLongInternalSilenceWhilePreservingSpeech() {
        val sampleRate = 16000
        // 0.6s speech + 1.0s silence + 0.6s speech = 2.2s total
        val speechFrames = (sampleRate * 0.6).toInt()
        val silenceFrames = sampleRate
        val totalFrames = speechFrames + silenceFrames + speechFrames
        val pcm = ByteArray(totalFrames * 2)
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalFrames) {
            val isSpeech = i < speechFrames || i >= speechFrames + silenceFrames
            val sample = if (isSpeech) (sin(i * 0.1) * 16000).toInt().toShort() else 0
            buf.putShort(sample)
        }
        val wav = WavAudioUtils.wrapPcmAsWav(pcm, sampleRate = sampleRate, channels = 1)

        val result = AudioTrimmerProcessor.trimAndCleanWav(
            wavBytes = wav,
            startFraction = 0f,
            endFraction = 1f,
            removeSilences = true,
            minSilenceMs = 350,
            keepPaddingMs = 80
        )
        assertNotNull(result)
        assertTrue("Expected silence removed > 500ms, got ${result!!.removedSilenceMs}", result.removedSilenceMs > 500L)
        assertTrue("Expected speech kept > 1100ms, got ${result.trimmedDurationMs}", result.trimmedDurationMs >= 1100L)
    }

    @Test
    fun publishReminderTimeCalculator_schedulesFuturePeakHoursProperly() {
        val morning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val in1h = PublishReminderTimeCalculator.computeTriggerMillis(PublishReminderPreset.IN_1_HOUR, morning)
        assertEquals(morning + 3_600_000L, in1h)

        val tonight20h = PublishReminderTimeCalculator.computeTriggerMillis(PublishReminderPreset.TONIGHT_20H, morning)
        val tonightCal = Calendar.getInstance().apply { timeInMillis = tonight20h }
        assertEquals(23, tonightCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(20, tonightCal.get(Calendar.HOUR_OF_DAY))

        // At 21:00, "20h00" must roll over to the next day
        val lateNight = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 21, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val next20h = PublishReminderTimeCalculator.computeTriggerMillis(PublishReminderPreset.TONIGHT_20H, lateNight)
        val nextCal = Calendar.getInstance().apply { timeInMillis = next20h }
        assertEquals(24, nextCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(20, nextCal.get(Calendar.HOUR_OF_DAY))

        val tomorrowNoon = PublishReminderTimeCalculator.computeTriggerMillis(PublishReminderPreset.TOMORROW_12H30, morning)
        val noonCal = Calendar.getInstance().apply { timeInMillis = tomorrowNoon }
        assertEquals(24, noonCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(12, noonCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, noonCal.get(Calendar.MINUTE))
    }

    @Test
    fun publishChecklistState_tracksCompletionProgress() {
        val partial = PublishChecklistState(
            checkedItemIds = setOf(PublishChecklistItem.VIDEO_WATCHED.id, PublishChecklistItem.HOOK_CHECKED.id)
        )
        assertEquals(2, partial.completedCount)
        assertEquals(5, partial.totalCount)
        assertFalse(partial.allCompleted)

        val complete = PublishChecklistState(
            checkedItemIds = PublishChecklistItem.entries.map { it.id }.toSet()
        )
        assertTrue(complete.allCompleted)
    }
}
