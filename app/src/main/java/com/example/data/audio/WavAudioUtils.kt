package com.example.data.audio

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ParsedAudio(
    val wavBytes: ByteArray,
    val sampleRateHz: Int,
    val durationMs: Long,
    val waveformBars: List<Float>
)

object WavAudioUtils {
    const val DEFAULT_SAMPLE_RATE = 24000
    const val DEFAULT_CHANNELS = 1
    const val DEFAULT_BITS_PER_SAMPLE = 16

    /**
     * Parses raw PCM or already-wrapped RIFF/WAV bytes returned by Gemini TTS
     * and guarantees a valid standard 16-bit mono RIFF/WAV container ready for
     * MediaPlayer playback and cross-platform export.
     */
    fun normalizeToWav(
        rawBytes: ByteArray,
        mimeType: String? = null
    ): ParsedAudio {
        val sampleRate = parseSampleRate(mimeType) ?: DEFAULT_SAMPLE_RATE
        val hasRiffHeader = rawBytes.size >= 12 &&
            rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte() &&
            rawBytes[8] == 'W'.code.toByte() &&
            rawBytes[9] == 'A'.code.toByte() &&
            rawBytes[10] == 'V'.code.toByte() &&
            rawBytes[11] == 'E'.code.toByte()

        val wavBytes: ByteArray
        val pcmBytes: ByteArray
        val finalSampleRate: Int

        if (hasRiffHeader) {
            wavBytes = rawBytes
            finalSampleRate = readWavSampleRate(rawBytes) ?: sampleRate
            pcmBytes = extractWavPcm(rawBytes)
        } else {
            // Ensure even byte count for 16-bit PCM samples
            pcmBytes = if (rawBytes.size % 2 == 0) rawBytes else rawBytes.copyOf(rawBytes.size - 1)
            finalSampleRate = sampleRate
            wavBytes = wrapPcmAsWav(
                pcmBytes = pcmBytes,
                sampleRate = finalSampleRate,
                channels = DEFAULT_CHANNELS,
                bitsPerSample = DEFAULT_BITS_PER_SAMPLE
            )
        }

        val bytesPerSecond = finalSampleRate * DEFAULT_CHANNELS * (DEFAULT_BITS_PER_SAMPLE / 8)
        val durationMs = if (bytesPerSecond > 0) {
            ((pcmBytes.size.toLong() * 1000L) / bytesPerSecond).coerceAtLeast(100L)
        } else {
            0L
        }

        val bars = computeWaveformBars(pcmBytes, barCount = 44)
        return ParsedAudio(
            wavBytes = wavBytes,
            sampleRateHz = finalSampleRate,
            durationMs = durationMs,
            waveformBars = bars
        )
    }

    fun wrapPcmAsWav(
        pcmBytes: ByteArray,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        channels: Int = DEFAULT_CHANNELS,
        bitsPerSample: Int = DEFAULT_BITS_PER_SAMPLE
    ): ByteArray {
        val dataSize = pcmBytes.size
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)

        header.put('R'.code.toByte()).put('I'.code.toByte()).put('F'.code.toByte()).put('F'.code.toByte())
        header.putInt(36 + dataSize)
        header.put('W'.code.toByte()).put('A'.code.toByte()).put('V'.code.toByte()).put('E'.code.toByte())
        header.put('f'.code.toByte()).put('m'.code.toByte()).put('t'.code.toByte()).put(' '.code.toByte())
        header.putInt(16) // PCM chunk size
        header.putShort(1) // AudioFormat = PCM
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(bitsPerSample.toShort())
        header.put('d'.code.toByte()).put('a'.code.toByte()).put('t'.code.toByte()).put('a'.code.toByte())
        header.putInt(dataSize)

        out.write(header.array())
        out.write(pcmBytes)
        return out.toByteArray()
    }

    private fun parseSampleRate(mimeType: String?): Int? {
        if (mimeType.isNullOrBlank()) return null
        val match = Regex("rate=(\\d+)").find(mimeType.lowercase())
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 8000..96000 }
    }

    private fun readWavSampleRate(wav: ByteArray): Int? {
        if (wav.size < 28) return null
        return ByteBuffer.wrap(wav, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
            .takeIf { it in 8000..96000 }
    }

    private fun extractWavPcm(wav: ByteArray): ByteArray {
        var offset = 12
        while (offset + 8 <= wav.size) {
            val id = String(wav, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(wav, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (id == "data" && chunkSize > 0) {
                val end = min(wav.size, offset + 8 + chunkSize)
                return wav.copyOfRange(offset + 8, end)
            }
            if (chunkSize < 0) break
            offset += 8 + chunkSize + (chunkSize and 1)
        }
        return if (wav.size > 44) wav.copyOfRange(44, wav.size) else ByteArray(0)
    }

    fun computeWaveformBars(pcmBytes: ByteArray, barCount: Int = 44): List<Float> {
        if (pcmBytes.size < 4 || barCount <= 0) {
            return List(max(1, barCount)) { 0.18f }
        }
        val sampleCount = pcmBytes.size / 2
        val samplesPerBar = max(1, sampleCount / barCount)
        val rawLevels = FloatArray(barCount)
        var maxLevel = 0.001f

        val buffer = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until barCount) {
            val start = i * samplesPerBar
            val end = min(sampleCount, start + samplesPerBar)
            if (start >= end) {
                rawLevels[i] = 0f
                continue
            }
            var sumSq = 0.0
            var count = 0
            // Subsample slightly for long clips to stay instant on mobile
            val step = max(1, (end - start) / 256)
            var s = start
            while (s < end) {
                val sample = buffer.getShort(s * 2).toFloat() / 32768f
                sumSq += (sample * sample)
                count++
                s += step
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            rawLevels[i] = rms
            if (rms > maxLevel) maxLevel = rms
        }

        return rawLevels.map { level ->
            ((abs(level) / maxLevel)).coerceIn(0.10f, 1.0f)
        }
    }

    fun serializeWaveform(bars: List<Float>): String =
        bars.joinToString(",") { "%.2f".format(java.util.Locale.US, it.coerceIn(0.08f, 1.0f)) }

    fun parseWaveform(csv: String): List<Float> {
        if (csv.isBlank()) return List(36) { 0.25f }
        return csv.split(",").mapNotNull { it.toFloatOrNull()?.coerceIn(0.08f, 1.0f) }
            .ifEmpty { List(36) { 0.25f } }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(java.util.Locale.US, minutes, seconds)
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes o"
            bytes < 1024L * 1024L -> "%.0f Ko".format(java.util.Locale.US, bytes / 1024.0)
            else -> "%.1f Mo".format(java.util.Locale.US, bytes / (1024.0 * 1024.0))
        }
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF\\s_-]"), "")
            .replace(Regex("\\s+"), "_")
            .take(40)
            .trim('_', '-')
        return if (cleaned.isNotEmpty()) cleaned else "sawtdz_clip"
    }
}
