package com.example.data.audio

import com.example.data.model.VocalEffect
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

/**
 * Pure Kotlin 16-bit mono PCM processor for recorded phone vocals.
 * Supports gentle peak normalization and linear-interpolation speed/pitch effects.
 */
object VocalDspProcessor {

    fun processPcm(
        rawPcm: ByteArray,
        sampleRate: Int,
        effect: VocalEffect
    ): ByteArray {
        val alignedLen = rawPcm.size - (rawPcm.size % 2)
        if (alignedLen < 4) return ByteArray(0)

        val resampled = if (abs(effect.speedFactor - 1.0f) < 0.01f) {
            rawPcm.copyOf(alignedLen)
        } else {
            resamplePcm16(rawPcm, alignedLen, effect.speedFactor)
        }

        return normalizeGain(resampled)
    }

    /**
     * Resamples 16-bit little-endian mono PCM using linear interpolation.
     * speedFactor < 1.0 slows down & deepens voice; > 1.0 speeds up & raises pitch.
     */
    fun resamplePcm16(
        pcmBytes: ByteArray,
        alignedLen: Int,
        speedFactor: Float
    ): ByteArray {
        val factor = speedFactor.coerceIn(0.6f, 1.6f)
        val inSamples = alignedLen / 2
        if (inSamples < 2) return pcmBytes.copyOf(alignedLen)

        val outSamples = (inSamples / factor).toInt().coerceAtLeast(1)
        val inBuf = ByteBuffer.wrap(pcmBytes, 0, alignedLen).order(ByteOrder.LITTLE_ENDIAN)
        val outBytes = ByteArray(outSamples * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until outSamples) {
            val srcPos = i * factor
            val idx0 = floor(srcPos.toDouble()).toInt().coerceIn(0, inSamples - 1)
            val idx1 = min(inSamples - 1, idx0 + 1)
            val frac = srcPos - idx0
            val s0 = inBuf.getShort(idx0 * 2).toFloat()
            val s1 = inBuf.getShort(idx1 * 2).toFloat()
            val sample = (s0 + (s1 - s0) * frac).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            outBuf.putShort(i * 2, sample.toShort())
        }
        return outBytes
    }

    /**
     * Gently boosts quiet phone microphone recordings toward ~-1 dBFS without clipping.
     */
    fun normalizeGain(pcmBytes: ByteArray): ByteArray {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount == 0) return pcmBytes
        val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        var peak = 0
        for (i in 0 until sampleCount) {
            val v = abs(buf.getShort(i * 2).toInt())
            if (v > peak) peak = v
        }
        if (peak < 250) return pcmBytes // avoid boosting pure background hiss
        val targetPeak = 28500f
        val gain = (targetPeak / peak.toFloat()).coerceIn(1.0f, 4.0f)
        if (gain <= 1.05f) return pcmBytes

        val out = ByteArray(pcmBytes.size)
        val outBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val scaled = (buf.getShort(i * 2).toFloat() * gain).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            outBuf.putShort(i * 2, scaled.toShort())
        }
        return out
    }
}
