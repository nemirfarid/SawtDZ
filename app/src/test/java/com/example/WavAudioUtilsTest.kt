package com.example

import com.example.data.audio.WavAudioUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavAudioUtilsTest {

    @Test
    fun normalizeToWav_wrapsRawPcmWithValidRiffHeader() {
        val sampleRate = 24000
        val sampleCount = 24000 // 1 second of 16-bit mono PCM
        val pcm = ByteArray(sampleCount * 2)
        val buffer = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            buffer.putShort(i * 2, (if (i % 40 < 20) 12000 else -12000).toShort())
        }

        val parsed = WavAudioUtils.normalizeToWav(pcm, "audio/L16;rate=24000")
        assertEquals(24000, parsed.sampleRateHz)
        assertEquals(1000L, parsed.durationMs)
        assertEquals(44 + pcm.size, parsed.wavBytes.size)
        assertEquals("RIFF", String(parsed.wavBytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(parsed.wavBytes, 8, 4, Charsets.US_ASCII))
        assertEquals(44, parsed.waveformBars.size)
        assertTrue(parsed.waveformBars.all { it in 0.10f..1.0f })
    }

    @Test
    fun normalizeToWav_preservesExistingWavHeader() {
        val pcm = ByteArray(4800) { 0x10 }
        val existingWav = WavAudioUtils.wrapPcmAsWav(pcm, sampleRate = 16000)

        val parsed = WavAudioUtils.normalizeToWav(existingWav, "audio/wav")
        assertEquals(16000, parsed.sampleRateHz)
        assertEquals(existingWav.size, parsed.wavBytes.size)
        assertEquals(150L, parsed.durationMs)
    }

    @Test
    fun formatDurationAndFileSize_formatsCleanFrenchUnits() {
        assertEquals("0:00", WavAudioUtils.formatDuration(0L))
        assertEquals("0:07", WavAudioUtils.formatDuration(7400L))
        assertEquals("2:05", WavAudioUtils.formatDuration(125_000L))
        assertEquals("512 o", WavAudioUtils.formatFileSize(512L))
        assertEquals("48 Ko", WavAudioUtils.formatFileSize(48 * 1024L))
        assertEquals("1.5 Mo", WavAudioUtils.formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun sanitizeFileName_handlesArabicAndSpecialChars() {
        assertEquals("صباح_الخير", WavAudioUtils.sanitizeFileName("صباح الخير!"))
        assertEquals("Podcast_DZ_1", WavAudioUtils.sanitizeFileName("Podcast DZ #1?"))
        assertEquals("sawtdz_clip", WavAudioUtils.sanitizeFileName("!!!"))
    }
}
