package com.example.data.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Zero-dependency on-device WAV -> M4A (AAC-LC in MP4 container) encoder
 * using Android's native MediaCodec and MediaMuxer APIs.
 * Cuts voiceover file sizes by ~4-6x for Reels, TikTok, and WhatsApp sharing.
 */
object M4aAudioEncoder {
    private const val TAG = "M4aAudioEncoder"
    private const val MIME_TYPE = MediaFormat.MIMETYPE_AUDIO_AAC
    private const val DEFAULT_BITRATE = 64_000
    private const val TIMEOUT_US = 10_000L

    data class WavPcmData(
        val pcmBytes: ByteArray,
        val sampleRate: Int,
        val channels: Int
    )

    fun extractWavPcm(wavBytes: ByteArray): WavPcmData? {
        if (wavBytes.size < 44) return null
        val isRiff = wavBytes[0] == 'R'.code.toByte() &&
            wavBytes[1] == 'I'.code.toByte() &&
            wavBytes[2] == 'F'.code.toByte() &&
            wavBytes[3] == 'F'.code.toByte()
        if (!isRiff) return null

        val channels = ByteBuffer.wrap(wavBytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt()
            .coerceIn(1, 2)
        val sampleRate = ByteBuffer.wrap(wavBytes, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
            .takeIf { it in 8000..96000 } ?: WavAudioUtils.DEFAULT_SAMPLE_RATE

        var offset = 12
        while (offset + 8 <= wavBytes.size) {
            val id = String(wavBytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(wavBytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (id == "data" && chunkSize > 0) {
                val end = (offset + 8 + chunkSize).coerceAtMost(wavBytes.size)
                return WavPcmData(
                    pcmBytes = wavBytes.copyOfRange(offset + 8, end),
                    sampleRate = sampleRate,
                    channels = channels
                )
            }
            if (chunkSize < 0) break
            offset += 8 + chunkSize + (chunkSize and 1)
        }
        return WavPcmData(
            pcmBytes = wavBytes.copyOfRange(44, wavBytes.size),
            sampleRate = sampleRate,
            channels = channels
        )
    }

    suspend fun encodeWavToM4a(wavFile: File, outputFile: File): File = withContext(Dispatchers.IO) {
        val wavBytes = wavFile.readBytes()
        val parsed = extractWavPcm(wavBytes)
            ?: throw IllegalStateException("Format WAV invalide pour la conversion M4A.")
        val pcm = parsed.pcmBytes
        val sampleRate = parsed.sampleRate
        val channels = parsed.channels

        if (pcm.isEmpty()) {
            throw IllegalStateException("Piste audio vide.")
        }

        if (outputFile.exists()) outputFile.delete()

        val format = MediaFormat.createAudioFormat(MIME_TYPE, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, if (channels == 2) 128_000 else DEFAULT_BITRATE)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            codec = MediaCodec.createEncoderByType(MIME_TYPE)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()
            val bytesPerFrame = channels * 2
            var inputOffset = 0
            var inputDone = false
            var outputDone = false
            var totalFramesSent = 0L

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val remaining = pcm.size - inputOffset
                            if (remaining <= 0) {
                                val ptsUs = (totalFramesSent * 1_000_000L) / sampleRate
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    ptsUs,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val chunkSize = minOf(remaining, inBuf.capacity())
                                inBuf.put(pcm, inputOffset, chunkSize)
                                val ptsUs = (totalFramesSent * 1_000_000L) / sampleRate
                                codec.queueInputBuffer(inIdx, 0, chunkSize, ptsUs, 0)
                                inputOffset += chunkSize
                                totalFramesSent += (chunkSize / bytesPerFrame)
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        // Retry loop
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (muxerStarted) {
                            throw IllegalStateException("Format de sortie AAC modifié de façon inattendue.")
                        }
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            if (bufferInfo.size > 0 && muxerStarted) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw IllegalStateException("Le fichier M4A généré est vide.")
            }
            Log.d(TAG, "Encoded ${wavFile.length()}B WAV -> ${outputFile.length()}B M4A")
            outputFile
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }
}
