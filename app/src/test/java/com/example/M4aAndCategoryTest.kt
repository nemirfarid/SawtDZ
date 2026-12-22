package com.example

import com.example.data.audio.AudioExporter
import com.example.data.audio.M4aAudioEncoder
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.DeliveryPace
import com.example.data.model.ExportFormat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class M4aAndCategoryTest {

    private fun buildWavBytes(
        pcmData: ByteArray,
        sampleRate: Int = 24000,
        channels: Short = 1
    ): ByteArray {
        val bitsPerSample: Short = 16
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign: Short = (channels * (bitsPerSample / 8)).toShort()
        val buf = ByteBuffer.allocate(44 + pcmData.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + pcmData.size)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16)
        buf.putShort(1) // PCM
        buf.putShort(channels)
        buf.putInt(sampleRate)
        buf.putInt(byteRate)
        buf.putShort(blockAlign)
        buf.putShort(bitsPerSample)
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(pcmData.size)
        buf.put(pcmData)
        return buf.array()
    }

    @Test
    fun extractWavPcm_parsesValidMonoWavHeaderAndData() {
        val pcm = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x05, 0x06)
        val wav = buildWavBytes(pcmData = pcm, sampleRate = 24000, channels = 1)

        val parsed = M4aAudioEncoder.extractWavPcm(wav)

        assertNotNull(parsed)
        assertEquals(24000, parsed!!.sampleRate)
        assertEquals(1, parsed.channels)
        assertArrayEquals(pcm, parsed.pcmBytes)
    }

    @Test
    fun extractWavPcm_parsesValidStereoWavWithNonStandardRate() {
        val pcm = byteArrayOf(0x10, 0x20, 0x30, 0x40, 0x50, 0x60, 0x70, 0x00)
        val wav = buildWavBytes(pcmData = pcm, sampleRate = 44100, channels = 2)

        val parsed = M4aAudioEncoder.extractWavPcm(wav)

        assertNotNull(parsed)
        assertEquals(44100, parsed!!.sampleRate)
        assertEquals(2, parsed.channels)
        assertArrayEquals(pcm, parsed.pcmBytes)
    }

    @Test
    fun extractWavPcm_returnsNullForInvalidOrShortData() {
        assertNull(M4aAudioEncoder.extractWavPcm(ByteArray(10)))
        val notRiff = ByteArray(64) { 0x41 }
        assertNull(M4aAudioEncoder.extractWavPcm(notRiff))
    }

    @Test
    fun buildExportFileName_usesMatchingExtensionForM4aAndWav() {
        val clip = AudioClipEntity(
            id = 42L,
            title = "Hook Reel Alger",
            sourceText = "Salam",
            darijaArabic = "سلام",
            darijaArabizi = "Salam",
            voiceId = "amira",
            dialectId = "algiers",
            toneId = "energetic",
            filePath = "/tmp/fake.wav",
            durationMs = 2500L,
            fileSizeBytes = 12000L,
            sampleRateHz = 24000,
            waveformCsv = "0.2,0.5,0.8"
        )

        val m4aName = AudioExporter.buildExportFileName(clip, ExportFormat.M4A)
        val wavName = AudioExporter.buildExportFileName(clip, ExportFormat.WAV)

        assertTrue(m4aName.endsWith("_42.m4a"))
        assertTrue(wavName.endsWith("_42.wav"))
    }

    @Test
    fun clipCategoryFromId_resolvesKnownAndFallsBackToReels() {
        assertEquals(ClipCategory.PROMO, ClipCategory.fromId("promo"))
        assertEquals(ClipCategory.STORY, ClipCategory.fromId("story"))
        assertEquals(ClipCategory.PODCAST, ClipCategory.fromId("podcast"))
        assertEquals(ClipCategory.REELS, ClipCategory.fromId("unknown_category"))
    }

    @Test
    fun deliveryPaceFromId_resolvesKnownAndFallsBackToNormal() {
        assertEquals(DeliveryPace.RELAXED, DeliveryPace.fromId("relaxed"))
        assertEquals(DeliveryPace.FAST_REEL, DeliveryPace.fromId("fast_reel"))
        assertEquals(DeliveryPace.NORMAL, DeliveryPace.fromId("unknown_pace"))
    }
}
