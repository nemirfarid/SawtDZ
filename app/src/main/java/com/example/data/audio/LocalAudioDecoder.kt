package com.example.data.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Decodes user-selected local audio tracks (MP3, M4A, AAC, OGG, WAV) via Android MediaExtractor + MediaCodec
 * into 16-bit little-endian PCM resampled to match the voice clip's sample rate and channel count.
 * Zero storage permissions required (uses SAF content:// URIs from OpenDocument).
 */
object LocalAudioDecoder {
    private const val TAG = "LocalAudioDecoder"
    private const val DEFAULT_MAX_SECONDS = 90
    private const val TIMEOUT_US = 10_000L

    fun queryDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Musique importée"
    }

    /**
     * Reads exact track duration in milliseconds using MediaMetadataRetriever
     * with a MediaExtractor fallback (instant, zero full decoding, zero storage permissions).
     */
    fun queryDurationMs(context: Context, uri: Uri): Long? {
        val mmrDuration = runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?.takeIf { it > 0L }
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
        if (mmrDuration != null) return mmrDuration

        return runCatching {
            val extractor = MediaExtractor()
            try {
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/") && fmt.containsKey(MediaFormat.KEY_DURATION)) {
                        val us = fmt.getLong(MediaFormat.KEY_DURATION)
                        if (us > 0L) return@runCatching us / 1000L
                    }
                }
                null
            } finally {
                runCatching { extractor.release() }
            }
        }.getOrNull()
    }

    fun decodeUriToPcm(
        context: Context,
        uri: Uri,
        targetSampleRate: Int,
        targetChannels: Int,
        maxDurationSeconds: Int = DEFAULT_MAX_SECONDS
    ): ByteArray? {
        if (targetSampleRate <= 0 || targetChannels <= 0) return null
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || trackFormat == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME) ?: return null
            var srcSampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else targetSampleRate
            var srcChannels = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            val maxSrcBytes = srcSampleRate.toLong() * srcChannels.coerceAtLeast(1) * 2L * maxDurationSeconds
            val rawOut = ByteArrayOutputStream()
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone && rawOut.size() < maxSrcBytes) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val fmt = codec.outputFormat
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            val chunk = ByteArray(bufferInfo.size)
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            outBuf.get(chunk)
                            val remaining = (maxSrcBytes - rawOut.size()).toInt().coerceAtLeast(0)
                            if (remaining > 0) {
                                rawOut.write(chunk, 0, minOf(chunk.size, remaining))
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val rawPcm = rawOut.toByteArray()
            if (rawPcm.size < 4) return null
            return convertPcmFormat(
                srcPcm = rawPcm,
                srcRate = srcSampleRate,
                srcChannels = srcChannels.coerceAtLeast(1),
                dstRate = targetSampleRate,
                dstChannels = targetChannels.coerceAtLeast(1)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed decoding local audio URI: $uri", e)
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Pure-Kotlin linear resampler & channel mixer for 16-bit LE PCM (testable on JVM).
     */
    internal fun convertPcmFormat(
        srcPcm: ByteArray,
        srcRate: Int,
        srcChannels: Int,
        dstRate: Int,
        dstChannels: Int
    ): ByteArray {
        val safeSrcCh = srcChannels.coerceAtLeast(1)
        val safeDstCh = dstChannels.coerceAtLeast(1)
        val safeSrcRate = srcRate.coerceAtLeast(1)
        val safeDstRate = dstRate.coerceAtLeast(1)

        val srcFrames = (srcPcm.size / 2) / safeSrcCh
        if (srcFrames <= 0) return ByteArray(0)
        if (safeSrcRate == safeDstRate && safeSrcCh == safeDstCh) return srcPcm

        val srcShorts = ShortArray(srcFrames * safeSrcCh)
        ByteBuffer.wrap(srcPcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(srcShorts)

        val dstFrames = ((srcFrames.toLong() * safeDstRate) / safeSrcRate).toInt().coerceAtLeast(1)
        val outBytes = ByteArray(dstFrames * safeDstCh * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until dstFrames) {
            val srcPos = (i.toDouble() * safeSrcRate) / safeDstRate
            val idx0 = srcPos.toInt().coerceIn(0, srcFrames - 1)
            val idx1 = (idx0 + 1).coerceIn(0, srcFrames - 1)
            val frac = (srcPos - idx0).toFloat()

            val left0 = srcShorts[idx0 * safeSrcCh].toFloat()
            val left1 = srcShorts[idx1 * safeSrcCh].toFloat()
            val sampleL = left0 + (left1 - left0) * frac

            if (safeDstCh == 1) {
                val mono = if (safeSrcCh >= 2) {
                    val right0 = srcShorts[idx0 * safeSrcCh + 1].toFloat()
                    val right1 = srcShorts[idx1 * safeSrcCh + 1].toFloat()
                    val sampleR = right0 + (right1 - right0) * frac
                    (sampleL + sampleR) * 0.5f
                } else sampleL
                outBuf.putShort(mono.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            } else {
                val sampleR = if (safeSrcCh >= 2) {
                    val right0 = srcShorts[idx0 * safeSrcCh + 1].toFloat()
                    val right1 = srcShorts[idx1 * safeSrcCh + 1].toFloat()
                    right0 + (right1 - right0) * frac
                } else sampleL
                outBuf.putShort(sampleL.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                outBuf.putShort(sampleR.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                for (ch in 2 until safeDstCh) {
                    outBuf.putShort(((sampleL + sampleR) * 0.5f).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                }
            }
        }
        return outBytes
    }
}
