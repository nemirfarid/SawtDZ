package com.example

import com.example.data.audio.VocalDspProcessor
import com.example.data.model.VocalEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class VocalDspProcessorTest {

    private fun buildQuietPcm(sampleCount: Int, amplitude: Short = 4000): ByteArray {
        val bytes = ByteArray(sampleCount * 2)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val v = if (i % 50 < 25) amplitude else (-amplitude).toShort()
            buf.putShort(i * 2, v)
        }
        return bytes
    }

    @Test
    fun normalizeGain_boostsQuietMicrophoneAudioWithoutClipping() {
        val input = buildQuietPcm(1000, amplitude = 4000)
        val out = VocalDspProcessor.normalizeGain(input)
        val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        var peak = 0
        for (i in 0 until out.size / 2) {
            val v = abs(buf.getShort(i * 2).toInt())
            if (v > peak) peak = v
        }
        assertTrue("Expected boosted peak >= 15000, got $peak", peak >= 15000)
        assertTrue("Expected no clipping <= 32767, got $peak", peak <= 32767)
    }

    @Test
    fun processPcm_deepRadioExtendsDurationAndBrightShortens() {
        val input = buildQuietPcm(2400, amplitude = 8000)
        val normal = VocalDspProcessor.processPcm(input, 24000, VocalEffect.NORMAL)
        val deep = VocalDspProcessor.processPcm(input, 24000, VocalEffect.DEEP_RADIO)
        val bright = VocalDspProcessor.processPcm(input, 24000, VocalEffect.BRIGHT)

        assertEquals(input.size, normal.size)
        assertTrue("Deep radio should be longer than normal", deep.size > normal.size)
        assertTrue("Bright should be shorter than normal", bright.size < normal.size)
    }

    @Test
    fun normalizeGain_skipsVeryQuietBackgroundNoise() {
        val noise = buildQuietPcm(500, amplitude = 100)
        val out = VocalDspProcessor.normalizeGain(noise)
        assertEquals(noise.toList(), out.toList())
    }
}
