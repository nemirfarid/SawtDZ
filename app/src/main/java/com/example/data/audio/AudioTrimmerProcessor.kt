package com.example.data.audio

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

enum class SilenceCutPreset(
    val id: String,
    val labelFr: String,
    val thresholdDb: Float,
    val minSilenceMs: Int,
    val keepPaddingMs: Int
) {
    GENTLE("gentle", "Doux", -38f, 500, 120),
    TIKTOK("tiktok", "TikTok / Reels", -34f, 320, 85),
    TURBO("turbo", "Dynamique", -30f, 220, 60);

    companion object {
        fun fromId(id: String): SilenceCutPreset = entries.firstOrNull { it.id == id } ?: TIKTOK
    }
}

data class SilenceAnalysis(
    val pauseCount: Int,
    val estimatedRemovedMs: Long,
    val originalDurationMs: Long
)

data class AudioTrimResult(
    val parsedAudio: ParsedAudio,
    val originalDurationMs: Long,
    val trimmedDurationMs: Long,
    val removedSilenceMs: Long
)

/**
 * Pure-Kotlin lossless PCM WAV trimmer & automatic silence remover.
 * Works fully offline at 0 DA cost with short linear micro-fades to eliminate audio clicks.
 */
object AudioTrimmerProcessor {

    /**
     * Scans PCM RMS windows offline to count removable pauses and estimate seconds saved
     * before modifying the audio file.
     */
    fun analyzeSilences(
        wavBytes: ByteArray,
        startFraction: Float = 0f,
        endFraction: Float = 1f,
        preset: SilenceCutPreset = SilenceCutPreset.TIKTOK
    ): SilenceAnalysis? {
        val parsed = M4aAudioEncoder.extractWavPcm(wavBytes) ?: return null
        val sampleRate = parsed.sampleRate.coerceIn(8000, 96000)
        val channels = parsed.channels.coerceIn(1, 2)
        val bytesPerFrame = channels * 2
        val totalFrames = parsed.pcmBytes.size / bytesPerFrame
        if (totalFrames <= 0) return null

        val safeStart = startFraction.coerceIn(0f, 0.96f)
        val safeEnd = endFraction.coerceIn(safeStart + 0.04f, 1f)
        val startFrame = (totalFrames * safeStart).toInt().coerceIn(0, totalFrames - 1)
        val endFrame = (totalFrames * safeEnd).toInt().coerceIn(startFrame + 1, totalFrames)
        val slice = parsed.pcmBytes.copyOfRange(startFrame * bytesPerFrame, endFrame * bytesPerFrame)
        val sliceFrames = slice.size / bytesPerFrame
        val sliceDurationMs = (sliceFrames.toLong() * 1000L) / sampleRate
        val windowFrames = max(1, (sampleRate * 20) / 1000)
        val windowCount = (sliceFrames + windowFrames - 1) / windowFrames
        if (windowCount <= 2) return SilenceAnalysis(0, 0L, sliceDurationMs)

        val thresholdLinear = 10.0.pow(preset.thresholdDb / 20.0).toFloat()
        val buf = ByteBuffer.wrap(slice).order(ByteOrder.LITTLE_ENDIAN)
        val isActive = BooleanArray(windowCount)
        for (w in 0 until windowCount) {
            val fStart = w * windowFrames
            val fEnd = min(sliceFrames, fStart + windowFrames)
            var sumSq = 0.0
            var count = 0
            for (f in fStart until fEnd) {
                var sample = 0f
                for (c in 0 until channels) {
                    sample += buf.getShort((f * channels + c) * 2).toFloat() / 32768f
                }
                sample /= channels.toFloat()
                sumSq += sample * sample
                count++
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            isActive[w] = rms >= thresholdLinear
        }
        if (isActive.none { it }) return SilenceAnalysis(0, 0L, sliceDurationMs)

        val padWindows = max(1, (preset.keepPaddingMs + 10) / 20)
        val minSilenceWindows = max(2, preset.minSilenceMs / 20)
        val keep = BooleanArray(windowCount)
        for (w in 0 until windowCount) {
            if (isActive[w]) {
                val pStart = max(0, w - padWindows)
                val pEnd = min(windowCount - 1, w + padWindows)
                for (k in pStart..pEnd) keep[k] = true
            }
        }
        var pauseCount = 0
        var removedWindows = 0
        var i = 0
        while (i < windowCount) {
            if (!keep[i]) {
                var j = i
                while (j < windowCount && !keep[j]) j++
                val isInternal = i > 0 && j < windowCount
                val gap = j - i
                if (!isInternal || gap >= minSilenceWindows) {
                    pauseCount++
                    removedWindows += gap
                }
                i = j
            } else {
                i++
            }
        }
        val estimatedRemovedMs = (removedWindows.toLong() * 20L).coerceAtMost(sliceDurationMs - 100L).coerceAtLeast(0L)
        return SilenceAnalysis(
            pauseCount = pauseCount,
            estimatedRemovedMs = estimatedRemovedMs,
            originalDurationMs = sliceDurationMs
        )
    }

    /**
     * Slices [wavBytes] to [startFraction]..[endFraction] and optionally removes long quiet pauses
     * while preserving short breathing padding around spoken segments.
     */
    fun trimAndCleanWav(
        wavBytes: ByteArray,
        startFraction: Float = 0f,
        endFraction: Float = 1f,
        removeSilences: Boolean = false,
        silenceThresholdDb: Float = -34f,
        minSilenceMs: Int = 350,
        keepPaddingMs: Int = 90
    ): AudioTrimResult? {
        val parsed = M4aAudioEncoder.extractWavPcm(wavBytes) ?: return null
        val sampleRate = parsed.sampleRate.coerceIn(8000, 96000)
        val channels = parsed.channels.coerceIn(1, 2)
        val bytesPerFrame = channels * 2
        val totalFrames = parsed.pcmBytes.size / bytesPerFrame
        if (totalFrames <= 0) return null

        val originalDurationMs = (totalFrames.toLong() * 1000L) / sampleRate
        val safeStart = startFraction.coerceIn(0f, 0.96f)
        val safeEnd = endFraction.coerceIn(safeStart + 0.04f, 1f)
        val startFrame = (totalFrames * safeStart).toInt().coerceIn(0, totalFrames - 1)
        val endFrame = (totalFrames * safeEnd).toInt().coerceIn(startFrame + 1, totalFrames)

        // Extract mono-normalized slice or keep native channel count safely
        val rawSlice = parsed.pcmBytes.copyOfRange(startFrame * bytesPerFrame, endFrame * bytesPerFrame)
        val sliceFrames = rawSlice.size / bytesPerFrame
        val slicedDurationMs = (sliceFrames.toLong() * 1000L) / sampleRate

        val finalPcm = if (removeSilences) {
            stripLongSilences(
                pcmBytes = rawSlice,
                sampleRate = sampleRate,
                channels = channels,
                silenceThresholdDb = silenceThresholdDb,
                minSilenceMs = minSilenceMs,
                keepPaddingMs = keepPaddingMs
            )
        } else {
            applyEdgeFades(rawSlice, sampleRate, channels, fadeMs = 8)
        }

        val finalFrames = finalPcm.size / bytesPerFrame
        if (finalFrames <= 0) return null

        val finalDurationMs = ((finalFrames.toLong() * 1000L) / sampleRate).coerceAtLeast(100L)
        val removedSilenceMs = if (removeSilences) {
            (slicedDurationMs - finalDurationMs).coerceAtLeast(0L)
        } else {
            0L
        }

        // Convert to mono WAV for SawtDZ's uniform clip storage & renderer compatibility if stereo
        val monoPcm = if (channels == 2) downmixStereoToMono(finalPcm) else finalPcm
        val outWav = WavAudioUtils.wrapPcmAsWav(
            pcmBytes = monoPcm,
            sampleRate = sampleRate,
            channels = WavAudioUtils.DEFAULT_CHANNELS,
            bitsPerSample = WavAudioUtils.DEFAULT_BITS_PER_SAMPLE
        )
        val bars = WavAudioUtils.computeWaveformBars(monoPcm, barCount = 44)

        return AudioTrimResult(
            parsedAudio = ParsedAudio(
                wavBytes = outWav,
                sampleRateHz = sampleRate,
                durationMs = finalDurationMs,
                waveformBars = bars
            ),
            originalDurationMs = originalDurationMs,
            trimmedDurationMs = finalDurationMs,
            removedSilenceMs = removedSilenceMs
        )
    }

    internal fun stripLongSilences(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int,
        silenceThresholdDb: Float = -34f,
        minSilenceMs: Int = 350,
        keepPaddingMs: Int = 90
    ): ByteArray {
        val bytesPerFrame = channels * 2
        val totalFrames = pcmBytes.size / bytesPerFrame
        val windowFrames = max(1, (sampleRate * 20) / 1000) // 20 ms analysis windows
        val windowCount = (totalFrames + windowFrames - 1) / windowFrames
        if (windowCount <= 2) return applyEdgeFades(pcmBytes, sampleRate, channels, fadeMs = 8)

        val thresholdLinear = 10.0.pow(silenceThresholdDb / 20.0).toFloat()
        val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        val isActive = BooleanArray(windowCount)

        for (w in 0 until windowCount) {
            val fStart = w * windowFrames
            val fEnd = min(totalFrames, fStart + windowFrames)
            var sumSq = 0.0
            var count = 0
            for (f in fStart until fEnd) {
                var frameSample = 0f
                for (c in 0 until channels) {
                    val byteIdx = (f * channels + c) * 2
                    frameSample += buf.getShort(byteIdx).toFloat() / 32768f
                }
                frameSample /= channels.toFloat()
                sumSq += frameSample * frameSample
                count++
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            isActive[w] = rms >= thresholdLinear
        }

        // If clip is completely quiet, return untouched slice instead of emptying it
        if (isActive.none { it }) return applyEdgeFades(pcmBytes, sampleRate, channels, fadeMs = 8)

        // Bridge short pauses shorter than minSilenceMs and pad around speech boundaries
        val padWindows = max(1, (keepPaddingMs + 10) / 20)
        val minSilenceWindows = max(2, minSilenceMs / 20)
        val keep = BooleanArray(windowCount)

        for (w in 0 until windowCount) {
            if (isActive[w]) {
                val pStart = max(0, w - padWindows)
                val pEnd = min(windowCount - 1, w + padWindows)
                for (k in pStart..pEnd) keep[k] = true
            }
        }

        // Fill remaining silence gaps shorter than minSilenceWindows so cadence stays natural
        var i = 0
        while (i < windowCount) {
            if (!keep[i]) {
                var j = i
                while (j < windowCount && !keep[j]) j++
                val isInternal = i > 0 && j < windowCount
                if (isInternal && (j - i) < minSilenceWindows) {
                    for (k in i until j) keep[k] = true
                }
                i = j
            } else {
                i++
            }
        }

        // Assemble kept contiguous regions with 6 ms micro-fades to avoid splice clicks
        val out = ByteArrayOutputStream(pcmBytes.size)
        var r = 0
        while (r < windowCount) {
            if (!keep[r]) {
                r++
                continue
            }
            var endW = r
            while (endW < windowCount && keep[endW]) endW++
            val byteStart = r * windowFrames * bytesPerFrame
            val byteEnd = min(pcmBytes.size, endW * windowFrames * bytesPerFrame)
            if (byteEnd > byteStart) {
                val chunk = pcmBytes.copyOfRange(byteStart, byteEnd)
                out.write(applyEdgeFades(chunk, sampleRate, channels, fadeMs = 6))
            }
            r = endW
        }

        val assembled = out.toByteArray()
        return if (assembled.size >= bytesPerFrame * (sampleRate / 10)) {
            assembled
        } else {
            applyEdgeFades(pcmBytes, sampleRate, channels, fadeMs = 8)
        }
    }

    internal fun applyEdgeFades(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int,
        fadeMs: Int = 8
    ): ByteArray {
        val bytesPerFrame = channels * 2
        val totalFrames = pcmBytes.size / bytesPerFrame
        if (totalFrames <= 4) return pcmBytes
        val copy = pcmBytes.copyOf()
        val fadeFrames = min(totalFrames / 4, max(1, (sampleRate * fadeMs) / 1000))
        val buf = ByteBuffer.wrap(copy).order(ByteOrder.LITTLE_ENDIAN)
        for (f in 0 until fadeFrames) {
            val gainIn = f.toFloat() / fadeFrames.toFloat()
            val gainOut = (fadeFrames - 1 - f).toFloat() / fadeFrames.toFloat()
            val endF = totalFrames - 1 - f
            for (c in 0 until channels) {
                val inIdx = (f * channels + c) * 2
                val outIdx = (endF * channels + c) * 2
                buf.putShort(inIdx, (buf.getShort(inIdx) * gainIn).toInt().toShort())
                buf.putShort(outIdx, (buf.getShort(outIdx) * gainOut).toInt().toShort())
            }
        }
        return copy
    }

    private fun downmixStereoToMono(stereoPcm: ByteArray): ByteArray {
        val frames = stereoPcm.size / 4
        val mono = ByteArray(frames * 2)
        val inBuf = ByteBuffer.wrap(stereoPcm).order(ByteOrder.LITTLE_ENDIAN)
        val outBuf = ByteBuffer.wrap(mono).order(ByteOrder.LITTLE_ENDIAN)
        for (f in 0 until frames) {
            val l = inBuf.getShort(f * 4).toInt()
            val r = inBuf.getShort(f * 4 + 2).toInt()
            outBuf.putShort(f * 2, ((l + r) / 2).toShort())
        }
        return mono
    }
}
