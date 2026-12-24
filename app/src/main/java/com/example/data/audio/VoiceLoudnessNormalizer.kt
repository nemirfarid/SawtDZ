package com.example.data.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure-Kotlin social-media voiceover loudness normalizer (TikTok / Instagram Reels target: -14 LUFS equivalent).
 *
 * Uses gated active-speech RMS estimation (ignoring silence so noise floor isn't boosted),
 * capped makeup gain, and a gentle tanh soft-knee limiter at -1.0 dBFS so the Darija voice
 * stays loud, clear, punchy, and free of harsh clipping on smartphone speakers.
 */
object VoiceLoudnessNormalizer {
    const val DEFAULT_TARGET_RMS_DB = -14.5
    const val DEFAULT_MAX_GAIN_DB = 12.0
    const val DEFAULT_PEAK_CEILING = 0.891f // ~ -1.0 dBFS
    private const val SILENCE_GATE_SAMPLE = 0.015f

    data class NormalizationStats(
        val inputRmsDb: Double,
        val appliedGainDb: Double,
        val outputRmsDb: Double,
        val outputPeak: Float
    )

    fun measureActiveRmsDb(pcmBytes: ByteArray): Double {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount <= 0) return -96.0
        val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        var sumSq = 0.0
        var activeCount = 0
        for (i in 0 until sampleCount) {
            val s = buf.getShort(i * 2).toFloat() / 32768f
            if (abs(s) >= SILENCE_GATE_SAMPLE) {
                sumSq += (s * s)
                activeCount++
            }
        }
        val denom = if (activeCount >= sampleCount / 20) activeCount else sampleCount
        if (denom <= 0) return -96.0
        if (activeCount < sampleCount / 20) {
            sumSq = 0.0
            for (i in 0 until sampleCount) {
                val s = buf.getShort(i * 2).toFloat() / 32768f
                sumSq += (s * s)
            }
        }
        val rms = sqrt(sumSq / denom.toDouble())
        return if (rms > 1e-6) 20.0 * log10(rms) else -96.0
    }

    fun measurePeak(pcmBytes: ByteArray): Float {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount <= 0) return 0f
        val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        var peak = 0f
        for (i in 0 until sampleCount) {
            val a = abs(buf.getShort(i * 2).toFloat() / 32768f)
            if (a > peak) peak = a
        }
        return peak
    }

    /**
     * Normalizes 16-bit LE PCM voiceover audio to broadcast social loudness.
     */
    fun normalizePcm16(
        voicePcm: ByteArray,
        targetRmsDb: Double = DEFAULT_TARGET_RMS_DB,
        maxGainDb: Double = DEFAULT_MAX_GAIN_DB,
        peakCeiling: Float = DEFAULT_PEAK_CEILING
    ): Pair<ByteArray, NormalizationStats> {
        val sampleCount = voicePcm.size / 2
        if (sampleCount <= 0) {
            return voicePcm to NormalizationStats(-96.0, 0.0, -96.0, 0f)
        }
        val inputRmsDb = measureActiveRmsDb(voicePcm)
        if (inputRmsDb <= -55.0) {
            // Very quiet/empty clip: do not boost background hiss
            return voicePcm to NormalizationStats(inputRmsDb, 0.0, inputRmsDb, measurePeak(voicePcm))
        }

        val desiredGainDb = (targetRmsDb - inputRmsDb).coerceIn(-6.0, maxGainDb)
        val gainLinear = 10.0.pow(desiredGainDb / 20.0).toFloat()
        val kneeStart = peakCeiling * 0.78f
        val kneeRange = (peakCeiling - kneeStart).coerceAtLeast(0.05f)

        val inBuf = ByteBuffer.wrap(voicePcm).order(ByteOrder.LITTLE_ENDIAN)
        val outBytes = ByteArray(voicePcm.size)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until sampleCount) {
            val raw = (inBuf.getShort(i * 2).toFloat() / 32768f) * gainLinear
            val absVal = abs(raw)
            val shaped = if (absVal <= kneeStart) {
                raw
            } else {
                val excess = (absVal - kneeStart) / kneeRange
                val limited = kneeStart + kneeRange * tanh(excess.toDouble()).toFloat()
                if (raw >= 0f) limited else -limited
            }
            val clamped = shaped.coerceIn(-peakCeiling, peakCeiling)
            val pcmShort = (clamped * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            outBuf.putShort(i * 2, pcmShort)
        }

        val outRmsDb = measureActiveRmsDb(outBytes)
        val outPeak = measurePeak(outBytes)
        return outBytes to NormalizationStats(
            inputRmsDb = inputRmsDb,
            appliedGainDb = desiredGainDb,
            outputRmsDb = outRmsDb,
            outputPeak = outPeak
        )
    }
}
