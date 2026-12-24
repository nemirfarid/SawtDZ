package com.example.data.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.AudioClipEntity
import com.example.data.model.CaptionPosition
import com.example.data.model.DarijaCatalog
import com.example.data.model.DialectRegion
import com.example.data.model.ImportedClipItem
import com.example.data.model.ImportedClipKind
import com.example.data.model.ImportedClipPlanner
import com.example.data.model.KenBurnsTransform
import com.example.data.model.PlannedClipSlot
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelPhotoPackCatalog
import com.example.data.model.ReelSubtitleEngine
import com.example.data.model.ReelVideoOptions
import com.example.data.model.SlideshowMath
import com.example.data.model.WatermarkCorner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure Android SDK on-device MP4 Reel generator (H.264 + AAC-LC via MediaCodec/MediaMuxer).
 * Produces crisp, perfectly synchronized 9:16 Reels or 1:1 social videos offline at 0 DA cost.
 */
object ReelVideoRenderer {
    private const val TAG = "ReelVideoRenderer"
    private const val VIDEO_MIME = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val AUDIO_MIME = MediaFormat.MIMETYPE_AUDIO_AAC
    private const val FPS = 30
    private const val VIDEO_BITRATE = 3_800_000
    private const val AUDIO_BITRATE_MONO = 64_000
    private const val AUDIO_BITRATE_STEREO = 128_000
    private const val TIMEOUT_US = 10_000L

    private data class EncodedSample(
        val data: ByteArray,
        val size: Int,
        val ptsUs: Long,
        val flags: Int
    )

    private data class EncodedAudioTrack(
        val format: MediaFormat,
        val samples: List<EncodedSample>
    )

    private data class VideoEncoderChoice(
        val name: String,
        val colorFormat: Int,
        val isSemiPlanar: Boolean
    )

    /**
     * Pure JVM BT.601 ARGB -> YUV420 converter supporting NV12 (semi-planar) and I420 (planar).
     */
    internal fun argbToYuv420(
        argb: IntArray,
        yOut: ByteArray,
        width: Int,
        height: Int,
        isSemiPlanar: Boolean,
        stride: Int = width,
        sliceHeight: Int = height
    ) {
        val safeStride = max(stride, width)
        val safeSlice = max(sliceHeight, height)
        val yPlaneSize = safeStride * safeSlice
        var uvIndex = yPlaneSize
        val uOffset = yPlaneSize
        val vOffset = yPlaneSize + (safeStride / 2) * (safeSlice / 2)

        for (y in 0 until height) {
            val rowSrc = y * width
            val rowY = y * safeStride
            val isEvenRow = (y and 1) == 0
            for (x in 0 until width) {
                val pixel = argb[rowSrc + x]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF

                val luma = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(16, 235)
                yOut[rowY + x] = luma.toByte()

                if (isEvenRow && (x and 1) == 0) {
                    val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(16, 240)
                    val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(16, 240)
                    if (isSemiPlanar) {
                        val pos = yPlaneSize + (y / 2) * safeStride + x
                        if (pos + 1 < yOut.size) {
                            yOut[pos] = u.toByte()
                            yOut[pos + 1] = v.toByte()
                        }
                    } else {
                        val chromaIdx = (y / 2) * (safeStride / 2) + (x / 2)
                        if (uOffset + chromaIdx < yOut.size) yOut[uOffset + chromaIdx] = u.toByte()
                        if (vOffset + chromaIdx < yOut.size) yOut[vOffset + chromaIdx] = v.toByte()
                    }
                    uvIndex += 2
                }
            }
        }
    }

    suspend fun renderReelMp4(
        context: Context,
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        outputFile: File,
        onProgress: (Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val wavFile = File(clip.filePath)
        val voiceError = ImportedClipPlanner.validateVoiceoverPresent(clip, wavFile.exists())
        if (voiceError != null) {
            throw IllegalStateException(voiceError)
        }

        val logicalWidth = options.aspectRatio.width
        val logicalHeight = options.aspectRatio.height
        val width = options.exportQuality.outputWidth(options.aspectRatio)
        val height = options.exportQuality.outputHeight(options.aspectRatio)
        val uiScale = width.toFloat() / logicalWidth.toFloat()
        val videoBitrate = options.exportQuality.videoBitrate

        val voiceDurationMs = clip.durationMs.coerceAtLeast(1000L)
        val syncSummary = if (!options.customMusicUri.isNullOrBlank()) {
            MusicSyncEngine.evaluateSync(
                voiceDurationMs = voiceDurationMs,
                musicDurationMs = options.musicDurationMs,
                matchVideoToMusic = options.matchVideoToMusic,
                trimMusicToVoiceEnd = options.trimMusicToVoiceEnd,
                trimMusicTo90s = options.trimMusicTo90s,
                musicStartOffsetMs = options.musicStartOffsetMs
            )
        } else null
        val contentDurationMs = syncSummary?.effectiveVideoDurationMs ?: voiceDurationMs
        val outroDurationMs = if (options.enableOutroCard) {
            options.outroDurationMs.coerceIn(1_200L, 4_000L)
        } else 0L
        val durationMs = contentDurationMs + outroDurationMs
        val fadeOutSec = (options.musicFadeOutMs.takeIf { it > 0L } ?: syncSummary?.fadeOutMs ?: 650L) / 1000.0
        val totalFrames = max(FPS, ((durationMs * FPS) / 1000L).toInt())

        onProgress(0.03f)
        val (audioTrack, detectedBeats) = encodeWavToAacSamples(
            context = context,
            wavFile = wavFile,
            options = options,
            effectiveDurationMs = durationMs,
            musicFadeOutSeconds = fadeOutSec
        )
        currentCoroutineContext().ensureActive()
        onProgress(0.12f)

        val encoderChoice = selectH264Encoder(width, height)
            ?: throw IllegalStateException("Encodeur vidéo H.264 indisponible sur cet appareil.")

        if (outputFile.exists()) outputFile.delete()

        val videoFormat = MediaFormat.createVideoFormat(VIDEO_MIME, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, encoderChoice.colorFormat)
            setInteger(MediaFormat.KEY_BIT_RATE, videoBitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val arabicTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.cairo)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD

        val latinTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD

        val bars = WavAudioUtils.parseWaveform(clip.waveformCsv).ifEmpty {
            List(36) { idx -> 0.25f + 0.45f * sin(idx * 0.4f).toFloat().let { kotlin.math.abs(it) } }
        }
        // Subtitles ALWAYS stay strictly locked to the voice track duration, never stretched to music
        val arabicSegments = if (options.showArabicSubtitle) {
            ReelSubtitleEngine.buildSegments(
                options.subtitleText.ifBlank { clip.darijaArabic },
                voiceDurationMs,
                maxWordsPerChunk = 6
            )
        } else {
            emptyList()
        }
        val secondarySegments = if (options.showSecondarySubtitle) {
            ReelSubtitleEngine.buildSegments(
                options.secondaryText.ifBlank { clip.darijaArabizi },
                voiceDurationMs,
                maxWordsPerChunk = 8
            )
        } else {
            emptyList()
        }

        val overscanW = (width * 1.22f).toInt().coerceAtLeast(width)
        val overscanH = (height * 1.22f).toInt().coerceAtLeast(height)
        val photoUris = options.resolvedBackgroundUris()
        val slideSources: List<() -> Bitmap?> = when {
            photoUris.isNotEmpty() -> photoUris.map { uri -> { loadCenterCropPhoto(context, uri, overscanW, overscanH) } }
            options.backgroundDrawableResIds.isNotEmpty() -> options.backgroundDrawableResIds.map { resId ->
                { loadCenterCropDrawable(context, resId, overscanW, overscanH) }
            }
            else -> {
                val pack = ReelPhotoPack.fromId(options.photoPackId)
                ReelPhotoPackCatalog.resolveFor(pack, clip).map { resId ->
                    { loadCenterCropDrawable(context, resId, overscanW, overscanH) }
                }
            }
        }
        val slideCache = SlideBitmapCache(loaders = slideSources, maxCached = 6)
        val rawBeats = options.beatTimestampsMs.ifEmpty { detectedBeats }
        val effectiveBeats = MusicSyncEngine.shiftBeatsForOffset(rawBeats, options.musicStartOffsetMs)
        val shotPlan = if (options.matchVideoToMusic && !options.customMusicUri.isNullOrBlank() && (slideCache.size > 0 || options.importedClips.isNotEmpty())) {
            MusicSyncEngine.buildShotPlan(
                totalDurationMs = contentDurationMs,
                imageCount = maxOf(slideCache.size, options.importedClips.size),
                beatTimestampsMs = effectiveBeats
            )
        } else {
            emptyList()
        }
        val importedClips = options.importedClips
        val clipSlots: List<PlannedClipSlot> = if (importedClips.isNotEmpty()) {
            val customBounds = if (shotPlan.isNotEmpty()) shotPlan.map { it.startMs to it.endMs } else null
            ImportedClipPlanner.buildClipPlan(
                clips = importedClips,
                totalDurationMs = contentDurationMs,
                scriptText = options.subtitleText.ifBlank { clip.darijaArabic },
                targetWidth = logicalWidth,
                targetHeight = logicalHeight,
                keepBestOnly = options.keepBestClipsOnly,
                customShotBoundsMs = customBounds
            ).slots
        } else {
            emptyList()
        }
        val videoClipCache = if (importedClips.any { it.kind == ImportedClipKind.VIDEO }) {
            VideoClipFrameCache(context, width, height)
        } else {
            null
        }
        val importedImageCache = if (importedClips.any { it.kind == ImportedClipKind.IMAGE }) {
            SlideBitmapCache(
                loaders = importedClips.map { item ->
                    if (item.kind == ImportedClipKind.IMAGE) {
                        { loadCenterCropPhoto(context, item.uriString, overscanW, overscanH) }
                    } else {
                        { null }
                    }
                },
                maxCached = 5
            )
        } else {
            null
        }
        val bgBitmap = createBackgroundBitmap(
            context = context,
            clip = clip,
            options = options,
            width = logicalWidth,
            height = logicalHeight,
            arabicTypeface = arabicTypeface,
            latinTypeface = latinTypeface,
            transparentBaseForSlideshow = slideCache.size > 0 || importedClips.isNotEmpty()
        )
        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)
        val argbPixels = IntArray(width * height)
        val gradeMatrixValues = options.colorGrade.colorMatrixValues()
        val slidePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            if (gradeMatrixValues != null) {
                colorFilter = ColorMatrixColorFilter(ColorMatrix(gradeMatrixValues))
            }
        }
        val grainBitmaps = if (options.enableFilmGrain && options.filmGrainIntensity > 0.01f) {
            createFilmGrainTiles(count = 4, tileSize = 192)
        } else {
            emptyList()
        }
        val grainPaints = grainBitmaps.map { tile ->
            Paint().apply {
                shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                alpha = (options.filmGrainIntensity.coerceIn(0f, 0.5f) * 145f).toInt().coerceIn(4, 72)
            }
        }
        val vignetteBitmap = if (options.vignetteIntensity > 0.02f) {
            createVignetteBitmap(logicalWidth, logicalHeight, options.vignetteIntensity.coerceIn(0f, 0.6f))
        } else {
            null
        }

        var videoCodec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            videoCodec = MediaCodec.createByCodecName(encoderChoice.name)
            videoCodec.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            videoCodec.start()

            val inputFormat = runCatching { videoCodec.inputFormat }.getOrNull()
            val stride = inputFormat?.let {
                if (it.containsKey(MediaFormat.KEY_STRIDE)) it.getInteger(MediaFormat.KEY_STRIDE) else width
            } ?: width
            val sliceHeight = inputFormat?.let {
                if (it.containsKey(MediaFormat.KEY_SLICE_HEIGHT)) it.getInteger(MediaFormat.KEY_SLICE_HEIGHT) else height
            } ?: height
            val safeStride = max(stride, width)
            val safeSlice = max(sliceHeight, height)
            val yuvBuffer = ByteArray(safeStride * safeSlice * 3 / 2 + 64)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var audioCursor = 0
            val bufferInfo = MediaCodec.BufferInfo()
            val audioInfo = MediaCodec.BufferInfo()

            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
            val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
            val arabicPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
                color = options.theme.textArgb
                textSize = if (height > width) 52f else 42f
            }
            val secondaryPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = latinTypeface
                color = options.theme.mutedTextArgb
                textSize = if (height > width) 28f else 24f
            }
            val timerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = latinTypeface
                color = options.theme.mutedTextArgb
                textSize = if (height > width) 26f else 22f
                textAlign = Paint.Align.CENTER
            }
            val hookBurstPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
                color = options.theme.bgTopArgb
                textSize = if (height > width) 42f else 34f
            }
            val hookCompactPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
                color = options.theme.bgTopArgb
                textSize = if (height > width) 26f else 22f
            }
            val hookTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(latinTypeface, Typeface.BOLD)
                color = Color.WHITE
                textSize = if (height > width) 20f else 17f
                textAlign = Paint.Align.CENTER
            }
            val ctaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
                color = Color.WHITE
                textSize = if (height > width) 32f else 26f
            }

            fun drainAudioUpTo(limitPtsUs: Long) {
                if (!muxerStarted || audioTrackIndex < 0) return
                while (audioCursor < audioTrack.samples.size) {
                    val sample = audioTrack.samples[audioCursor]
                    if (sample.ptsUs > limitPtsUs) break
                    audioInfo.set(0, sample.size, sample.ptsUs, sample.flags)
                    muxer.writeSampleData(audioTrackIndex, ByteBuffer.wrap(sample.data), audioInfo)
                    audioCursor++
                }
            }

            fun drainVideoOutput(waitForEos: Boolean): Boolean {
                var sawEos = false
                while (true) {
                    val outIdx = videoCodec.dequeueOutputBuffer(
                        bufferInfo,
                        if (waitForEos) TIMEOUT_US else 0L
                    )
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!waitForEos) break
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                videoTrackIndex = muxer.addTrack(videoCodec.outputFormat)
                                audioTrackIndex = muxer.addTrack(audioTrack.format)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = videoCodec.getOutputBuffer(outIdx)
                            if (outBuf != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                if (bufferInfo.size > 0 && muxerStarted) {
                                    outBuf.position(bufferInfo.offset)
                                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                    muxer.writeSampleData(videoTrackIndex, outBuf, bufferInfo)
                                    drainAudioUpTo(bufferInfo.presentationTimeUs)
                                }
                            }
                            videoCodec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                sawEos = true
                                break
                            }
                        }
                    }
                }
                return sawEos
            }

            for (frameIdx in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                val progress = if (totalFrames > 1) frameIdx.toFloat() / (totalFrames - 1).toFloat() else 0f
                val positionMs = ((frameIdx * 1000L) / FPS).coerceAtMost(durationMs)
                val ptsUs = (frameIdx * 1_000_000L) / FPS

                val inVoiceWindow = positionMs <= voiceDurationMs
                val activeArabicSegment = if (inVoiceWindow) {
                    ReelSubtitleEngine.activeSegmentAt(arabicSegments, positionMs)
                } else null
                val activeWordIdx = if (options.karaokeSubtitles && activeArabicSegment != null) {
                    ReelSubtitleEngine.activeWordIndexAt(activeArabicSegment, positionMs)
                } else -1
                val activeWordPopScale = if (options.karaokeSubtitles && activeArabicSegment != null && activeWordIdx >= 0) {
                    val localProgress = ReelSubtitleEngine.activeWordLocalProgress(activeArabicSegment, activeWordIdx, positionMs)
                    ReelSubtitleEngine.karaokeWordPopScale(localProgress)
                } else 1f
                val activeSecondaryText = if (inVoiceWindow) {
                    ReelSubtitleEngine.activeSegmentAt(secondarySegments, positionMs)?.text.orEmpty()
                } else ""

                val inOutroWindow = options.enableOutroCard && positionMs >= contentDurationMs
                val contentProgress = if (contentDurationMs > 0L) {
                    (positionMs.coerceAtMost(contentDurationMs).toFloat() / contentDurationMs.toFloat()).coerceIn(0f, 1f)
                } else progress

                frameCanvas.save()
                if (uiScale != 1f) {
                    frameCanvas.scale(uiScale, uiScale)
                }
                if (inOutroWindow) {
                    drawReelFrame(
                        canvas = frameCanvas,
                        bgBitmap = bgBitmap,
                        slideCache = slideCache,
                        shotPlan = shotPlan,
                        importedClips = importedClips,
                        clipSlots = clipSlots,
                        videoClipCache = videoClipCache,
                        importedImageCache = importedImageCache,
                        slidePaint = slidePaint,
                        frameIndex = frameIdx,
                        grainPaint = if (grainPaints.isNotEmpty()) grainPaints[frameIdx % grainPaints.size] else null,
                        vignetteBitmap = vignetteBitmap,
                        width = logicalWidth,
                        height = logicalHeight,
                        progress = 1f,
                        positionMs = contentDurationMs,
                        durationMs = contentDurationMs,
                        bars = bars,
                        options = options,
                        activeArabic = "",
                        activeWordIndex = -1,
                        activeWordPopScale = 1f,
                        activeSecondary = "",
                        barPaint = barPaint,
                        ringPaint = ringPaint,
                        progressPaint = progressPaint,
                        cardPaint = cardPaint,
                        borderPaint = borderPaint,
                        arabicPaint = arabicPaint,
                        secondaryPaint = secondaryPaint,
                        timerPaint = timerPaint,
                        hookBurstPaint = hookBurstPaint,
                        hookCompactPaint = hookCompactPaint,
                        hookTagPaint = hookTagPaint,
                        ctaPaint = ctaPaint
                    )
                    drawOutroCardOverlay(
                        canvas = frameCanvas,
                        width = logicalWidth,
                        height = logicalHeight,
                        elapsedMs = (positionMs - contentDurationMs).coerceAtLeast(0L),
                        totalOutroMs = outroDurationMs,
                        options = options,
                        arabicPaint = arabicPaint,
                        secondaryPaint = secondaryPaint,
                        ctaPaint = ctaPaint,
                        grainPaint = if (grainPaints.isNotEmpty()) grainPaints[frameIdx % grainPaints.size] else null
                    )
                } else {
                    drawReelFrame(
                        canvas = frameCanvas,
                        bgBitmap = bgBitmap,
                        slideCache = slideCache,
                        shotPlan = shotPlan,
                        importedClips = importedClips,
                        clipSlots = clipSlots,
                        videoClipCache = videoClipCache,
                        importedImageCache = importedImageCache,
                        slidePaint = slidePaint,
                        frameIndex = frameIdx,
                        grainPaint = if (grainPaints.isNotEmpty()) grainPaints[frameIdx % grainPaints.size] else null,
                        vignetteBitmap = vignetteBitmap,
                        width = logicalWidth,
                        height = logicalHeight,
                        progress = contentProgress,
                        positionMs = positionMs,
                        durationMs = contentDurationMs,
                        bars = bars,
                        options = options,
                        activeArabic = activeArabicSegment?.text.orEmpty(),
                        activeWordIndex = activeWordIdx,
                        activeWordPopScale = activeWordPopScale,
                        activeSecondary = activeSecondaryText,
                        barPaint = barPaint,
                        ringPaint = ringPaint,
                        progressPaint = progressPaint,
                        cardPaint = cardPaint,
                        borderPaint = borderPaint,
                        arabicPaint = arabicPaint,
                        secondaryPaint = secondaryPaint,
                        timerPaint = timerPaint,
                        hookBurstPaint = hookBurstPaint,
                        hookCompactPaint = hookCompactPaint,
                        hookTagPaint = hookTagPaint,
                        ctaPaint = ctaPaint
                    )
                }
                frameCanvas.restore()

                frameBitmap.getPixels(argbPixels, 0, width, 0, 0, width, height)
                argbToYuv420(
                    argb = argbPixels,
                    yOut = yuvBuffer,
                    width = width,
                    height = height,
                    isSemiPlanar = encoderChoice.isSemiPlanar,
                    stride = safeStride,
                    sliceHeight = safeSlice
                )

                var queued = false
                while (!queued) {
                    val inIdx = videoCodec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = videoCodec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val copyLen = minOf(yuvBuffer.size, inBuf.capacity())
                            inBuf.put(yuvBuffer, 0, copyLen)
                            videoCodec.queueInputBuffer(inIdx, 0, copyLen, ptsUs, 0)
                            queued = true
                        }
                    } else {
                        drainVideoOutput(waitForEos = false)
                    }
                }

                drainVideoOutput(waitForEos = false)
                if (frameIdx % 3 == 0 || frameIdx == totalFrames - 1) {
                    onProgress(0.12f + 0.80f * progress)
                }
            }

            // Signal video EOS
            var eosQueued = false
            while (!eosQueued) {
                val inIdx = videoCodec.dequeueInputBuffer(TIMEOUT_US)
                if (inIdx >= 0) {
                    val endPtsUs = (totalFrames * 1_000_000L) / FPS
                    videoCodec.queueInputBuffer(inIdx, 0, 0, endPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    eosQueued = true
                } else {
                    drainVideoOutput(waitForEos = false)
                }
            }
            drainVideoOutput(waitForEos = true)
            drainAudioUpTo(Long.MAX_VALUE)

            if (!outputFile.exists() || outputFile.length() == 0L) {
                throw IllegalStateException("La vidéo MP4 générée est vide.")
            }

            onProgress(1.0f)
            Log.d(TAG, "Rendered MP4 (${width}x$height, $totalFrames frames) -> ${outputFile.length()}B")
            outputFile
        } finally {
            runCatching { videoCodec?.stop() }
            runCatching { videoCodec?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            slideCache.recycleAll()
            importedImageCache?.recycleAll()
            videoClipCache?.releaseAll()
            grainBitmaps.forEach { runCatching { it.recycle() } }
            runCatching { vignetteBitmap?.recycle() }
            bgBitmap.recycle()
            frameBitmap.recycle()
        }
    }

    private fun selectH264Encoder(width: Int, height: Int): VideoEncoderChoice? {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        var fallback: VideoEncoderChoice? = null
        for (info in list.codecInfos) {
            if (!info.isEncoder) continue
            if (!info.supportedTypes.any { it.equals(VIDEO_MIME, ignoreCase = true) }) continue
            val caps = runCatching { info.getCapabilitiesForType(VIDEO_MIME) }.getOrNull() ?: continue
            val videoCaps = caps.videoCapabilities
            if (videoCaps != null && !videoCaps.isSizeSupported(width, height)) continue

            val semi = caps.colorFormats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)
            val planar = caps.colorFormats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar)
            if (semi || planar) {
                val choice = VideoEncoderChoice(
                    name = info.name,
                    colorFormat = if (semi) {
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
                    } else {
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
                    },
                    isSemiPlanar = semi
                )
                // Prefer software Google/Android encoder for consistent stride/color behavior across devices & emulators
                if (info.name.contains("google", ignoreCase = true) ||
                    info.name.contains("android", ignoreCase = true)
                ) {
                    return choice
                }
                if (fallback == null) fallback = choice
            }
        }
        return fallback
    }

    private fun encodeWavToAacSamples(
        context: Context,
        wavFile: File,
        options: ReelVideoOptions,
        effectiveDurationMs: Long,
        musicFadeOutSeconds: Double
    ): Pair<EncodedAudioTrack, List<Long>> {
        val wavBytes = wavFile.readBytes()
        val parsed = M4aAudioEncoder.extractWavPcm(wavBytes)
            ?: throw IllegalStateException("Audio WAV invalide.")
        val maxDecodeSec = max(90, ((effectiveDurationMs + options.musicStartOffsetMs + 2_000L) / 1000L).toInt()).coerceAtMost(240)
        val customMusicPcm = options.customMusicUri?.takeIf { it.isNotBlank() }?.let { uriStr ->
            runCatching {
                LocalAudioDecoder.decodeUriToPcm(
                    context = context,
                    uri = Uri.parse(uriStr),
                    targetSampleRate = parsed.sampleRate,
                    targetChannels = parsed.channels,
                    maxDurationSeconds = maxDecodeSec
                )
            }.getOrNull()
        }
        val detectedBeats = if (options.matchVideoToMusic && options.beatTimestampsMs.isEmpty() && customMusicPcm != null) {
            MusicSyncEngine.detectBeatTimestampsMs(
                pcmBytes = customMusicPcm,
                sampleRate = parsed.sampleRate,
                channels = parsed.channels,
                maxDurationMs = effectiveDurationMs + options.musicStartOffsetMs + 2_000L
            )
        } else emptyList()

        val targetFrames = if (options.matchVideoToMusic && !options.customMusicUri.isNullOrBlank()) {
            ((effectiveDurationMs * parsed.sampleRate.toLong()) / 1000L).toInt().coerceAtLeast(1)
        } else -1
        val offsetFrames = ((options.musicStartOffsetMs.coerceAtLeast(0L) * parsed.sampleRate.toLong()) / 1000L).toInt()

        val pcm = SoundDesignMixer.mixIntoPcm(
            voicePcm = parsed.pcmBytes,
            sampleRate = parsed.sampleRate,
            channels = parsed.channels,
            hookSfx = options.hookSfx,
            ambientBed = options.ambientBed,
            ambientVolume = options.ambientVolume,
            includeCtaChime = options.showFollowCta,
            customMusicPcm = customMusicPcm,
            totalDurationOverrideFrames = targetFrames,
            musicFadeOutSeconds = musicFadeOutSeconds,
            musicStartOffsetFrames = offsetFrames,
            normalizeVoice = options.normalizeVoiceLoudness
        )
        val sampleRate = parsed.sampleRate
        val channels = parsed.channels
        val bytesPerFrame = channels * 2

        val format = MediaFormat.createAudioFormat(AUDIO_MIME, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, if (channels == 2) AUDIO_BITRATE_STEREO else AUDIO_BITRATE_MONO)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }

        val codec = MediaCodec.createEncoderByType(AUDIO_MIME)
        val samples = mutableListOf<EncodedSample>()
        var outputFormat: MediaFormat? = null
        val bufferInfo = MediaCodec.BufferInfo()

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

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
                                codec.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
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
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        outputFormat = codec.outputFormat
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            if (bufferInfo.size > 0) {
                                val bytes = ByteArray(bufferInfo.size)
                                outBuf.position(bufferInfo.offset)
                                outBuf.get(bytes)
                                samples.add(
                                    EncodedSample(
                                        data = bytes,
                                        size = bytes.size,
                                        ptsUs = bufferInfo.presentationTimeUs,
                                        flags = bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM.inv()
                                    )
                                )
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
        }

        val finalFormat = outputFormat
            ?: throw IllegalStateException("Impossible d’initialiser la piste audio AAC.")
        return EncodedAudioTrack(finalFormat, samples) to detectedBeats
    }

    private fun createBackgroundBitmap(
        context: Context,
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        width: Int,
        height: Int,
        arabicTypeface: Typeface,
        latinTypeface: Typeface,
        transparentBaseForSlideshow: Boolean = false
    ): Bitmap {
        val theme = options.theme
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        if (!transparentBaseForSlideshow) {
            // Base multi-stop Algerian palette gradient (only when user explicitly picked Dégradé)
            paint.shader = LinearGradient(
                0f, 0f, width.toFloat() * 0.4f, height.toFloat(),
                intArrayOf(theme.bgTopArgb, theme.bgMidArgb, theme.bgBottomArgb),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
        } else if (options.hasAnyOverlay) {
            // Balanced readability scrim only when text or wave overlays are turned on
            paint.color = Color.argb(108, 8, 12, 16)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        } else {
            // Subtle cinematic top/bottom vignette so real animated photos stay crisp & vibrant
            paint.shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(
                    Color.argb(54, 0, 0, 0),
                    Color.argb(0, 0, 0, 0),
                    Color.argb(0, 0, 0, 0),
                    Color.argb(72, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.22f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
        }

        // Warm ambient radial glow only if waveform or branding is enabled
        if (options.showWaveform || options.showBranding) {
            val glowCenterY = if (height > width) height * 0.34f else height * 0.31f
            paint.shader = RadialGradient(
                width * 0.5f, glowCenterY, width * 0.62f,
                intArrayOf(
                    Color.argb(62, Color.red(theme.accentArgb), Color.green(theme.accentArgb), Color.blue(theme.accentArgb)),
                    Color.argb(0, Color.red(theme.accentArgb), Color.green(theme.accentArgb), Color.blue(theme.accentArgb))
                ),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(width * 0.5f, glowCenterY, width * 0.62f, paint)
            paint.shader = null
        }

        // Subtle framing border only when overlays/branding are enabled (keeps clean photos edge-to-edge)
        if (options.showBranding || !transparentBaseForSlideshow) {
            val inset = 28f
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = Color.argb(46, 255, 255, 255)
            canvas.drawRoundRect(
                RectF(inset, inset, width - inset, height - inset),
                36f,
                36f,
                paint
            )
            paint.style = Paint.Style.FILL
        }

        // Optional Top SawtDZ pill badge + voice/dialect meta
        if (options.showBranding) {
            val topY = if (height > width) 88f else 52f
            val brandText = "صوت ديزاد  ·  SawtDZ"
            paint.typeface = Typeface.create(arabicTypeface, Typeface.BOLD)
            paint.textSize = if (height > width) 28f else 24f
            paint.textAlign = Paint.Align.CENTER
            val pillWidth = paint.measureText(brandText) + 56f
            val pillHeight = 56f
            val pillRect = RectF(
                (width - pillWidth) / 2f,
                topY,
                (width + pillWidth) / 2f,
                topY + pillHeight
            )
            paint.color = theme.cardOverlayArgb
            canvas.drawRoundRect(pillRect, 28f, 28f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = Color.argb(120, Color.red(theme.secondaryAccentArgb), Color.green(theme.secondaryAccentArgb), Color.blue(theme.secondaryAccentArgb))
            canvas.drawRoundRect(pillRect, 28f, 28f, paint)
            paint.style = Paint.Style.FILL
            paint.color = theme.secondaryAccentArgb
            val brandBaseline = pillRect.centerY() - (paint.descent() + paint.ascent()) / 2f
            canvas.drawText(brandText, width / 2f, brandBaseline, paint)

            val voice = DarijaCatalog.voiceById(clip.voiceId)
            val dialect = DialectRegion.fromId(clip.dialectId)
            paint.typeface = latinTypeface
            paint.textSize = if (height > width) 24f else 20f
            paint.color = theme.mutedTextArgb
            val metaLine = "${clip.title.take(32)}  •  ${voice.displayName} (${dialect.labelFr})"
            canvas.drawText(metaLine, width / 2f, pillRect.bottom + 42f, paint)
        }

        // Optional social handle watermark at bottom safe zone
        val handle = options.handleText.trim()
        if (options.showHandle && handle.isNotEmpty()) {
            val formatted = if (handle.startsWith("@")) handle else "@$handle"
            paint.typeface = Typeface.create(latinTypeface, Typeface.BOLD)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = if (height > width) 28f else 22f
            paint.color = Color.argb(230, 255, 255, 255)
            val handleY = if (height > width) height - 118f else height - 56f
            canvas.drawText(formatted, width / 2f, handleY, paint)
        }

        return bitmap
    }

    private fun centerCropScale(raw: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val scale = max(
            targetWidth.toFloat() / raw.width.toFloat(),
            targetHeight.toFloat() / raw.height.toFloat()
        )
        val scaledW = (raw.width * scale).toInt().coerceAtLeast(targetWidth)
        val scaledH = (raw.height * scale).toInt().coerceAtLeast(targetHeight)
        val scaled = Bitmap.createScaledBitmap(raw, scaledW, scaledH, true)
        if (scaled != raw) raw.recycle()
        val cropX = ((scaledW - targetWidth) / 2).coerceAtLeast(0)
        val cropY = ((scaledH - targetHeight) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(scaled, cropX, cropY, targetWidth, targetHeight)
        if (cropped != scaled) scaled.recycle()
        return cropped
    }

    private fun loadCenterCropDrawable(
        context: Context,
        resId: Int,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, resId) ?: return null
            centerCropScale(raw, targetWidth, targetHeight)
        }.getOrNull()
    }

    private fun loadCenterCropPhoto(
        context: Context,
        uriString: String,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        return runCatching {
            val uri = Uri.parse(uriString)
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            centerCropScale(raw, targetWidth, targetHeight)
        }.getOrNull()
    }

    private fun drawKenBurnsBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        width: Int,
        height: Int,
        transform: KenBurnsTransform,
        paint: Paint,
        alpha: Int,
        extraScale: Float = 1f,
        offsetXFraction: Float = 0f
    ) {
        val totalScale = transform.scale * extraScale
        val drawW = width * totalScale
        val drawH = height * totalScale
        val maxPanX = (drawW - width) / 2f
        val maxPanY = (drawH - height) / 2f
        val offsetX = (transform.panXFraction * width).coerceIn(-maxPanX, maxPanX) + offsetXFraction * width
        val offsetY = (transform.panYFraction * height).coerceIn(-maxPanY, maxPanY)
        val left = (width - drawW) / 2f + offsetX
        val top = (height - drawH) / 2f + offsetY
        paint.alpha = alpha.coerceIn(0, 255)
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), paint)
        paint.alpha = 255
    }

    private fun drawReelFrame(
        canvas: Canvas,
        bgBitmap: Bitmap,
        slideCache: SlideBitmapCache,
        shotPlan: List<ShotSegment> = emptyList(),
        importedClips: List<ImportedClipItem> = emptyList(),
        clipSlots: List<PlannedClipSlot> = emptyList(),
        videoClipCache: VideoClipFrameCache? = null,
        importedImageCache: SlideBitmapCache? = null,
        slidePaint: Paint,
        frameIndex: Int,
        grainPaint: Paint?,
        vignetteBitmap: Bitmap?,
        width: Int,
        height: Int,
        progress: Float,
        positionMs: Long,
        durationMs: Long,
        bars: List<Float>,
        options: ReelVideoOptions,
        activeArabic: String,
        activeWordIndex: Int,
        activeWordPopScale: Float = 1f,
        activeSecondary: String,
        barPaint: Paint,
        ringPaint: Paint,
        progressPaint: Paint,
        cardPaint: Paint,
        borderPaint: Paint,
        arabicPaint: TextPaint,
        secondaryPaint: TextPaint,
        timerPaint: Paint,
        hookBurstPaint: TextPaint,
        hookCompactPaint: TextPaint,
        hookTagPaint: Paint,
        ctaPaint: TextPaint
    ) {
        val isVertical = height > width
        val theme = options.theme
        val activeSlot = if (clipSlots.isNotEmpty()) ImportedClipPlanner.slotAt(clipSlots, positionMs) else null
        var drewImportedClip = false
        if (activeSlot != null && activeSlot.clipIndex != null && activeSlot.clipIndex in importedClips.indices) {
            val item = importedClips[activeSlot.clipIndex]
            val localMs = (positionMs - activeSlot.startMs).coerceAtLeast(0L)
            val slotProgress = (localMs.toFloat() / activeSlot.durationMs.toFloat()).coerceIn(0f, 1f)
            val hookPunch = SlideshowMath.hookPunchScale(
                positionMs = positionMs,
                hookDurationMs = options.hookDurationMs,
                enabled = options.enableHookZoomPunch
            )
            canvas.drawColor(theme.bgTopArgb)
            val bmp = when (item.kind) {
                ImportedClipKind.VIDEO -> {
                    val srcTimeMs = if (item.durationMs > 0L) {
                        (localMs * activeSlot.playbackSpeed).toLong().coerceIn(0L, (item.durationMs - 1L).coerceAtLeast(0L))
                    } else {
                        (localMs * activeSlot.playbackSpeed).toLong()
                    }
                    videoClipCache?.frameAt(item.uriString, srcTimeMs)
                }
                ImportedClipKind.IMAGE -> importedImageCache?.get(activeSlot.clipIndex)
            }
            if (bmp != null) {
                val baseTransform = if (item.kind == ImportedClipKind.IMAGE) {
                    SlideshowMath.kenBurnsTransform(activeSlot.slotIndex, slotProgress)
                } else {
                    KenBurnsTransform(scale = 1f, panXFraction = 0f, panYFraction = 0f)
                }
                val cutTransition = ImportedClipPlanner.cutTransitionAt(
                    localSlotMs = localMs,
                    slotIndex = activeSlot.slotIndex,
                    enabled = options.enableClipCutTransitions
                )
                drawClipWithCropAndWatermarkZoom(
                    canvas = canvas,
                    bitmap = bmp,
                    width = width,
                    height = height,
                    baseTransform = baseTransform,
                    cropScale = activeSlot.cropScaleFor916 * hookPunch,
                    watermarkCorner = activeSlot.watermarkCorner,
                    watermarkZoom = activeSlot.watermarkZoom,
                    paint = slidePaint,
                    alpha = (cutTransition.fadeInAlpha * 255f).toInt()
                )
                if (cutTransition.whiteFlashAlpha > 0.01f) {
                    val flashAlpha = (cutTransition.whiteFlashAlpha * 255f).toInt().coerceIn(0, 90)
                    canvas.drawColor(Color.argb(flashAlpha, 255, 255, 255))
                }
                drewImportedClip = true
            }
        }
        if (!drewImportedClip && slideCache.size > 0) {
            canvas.drawColor(theme.bgTopArgb)
            val state = if (shotPlan.isNotEmpty()) {
                MusicSyncEngine.shotStateAt(shotPlan, positionMs)
            } else {
                SlideshowMath.slideStateAt(slideCache.size, progress)
            }
            val hookPunch = SlideshowMath.hookPunchScale(
                positionMs = positionMs,
                hookDurationMs = options.hookDurationMs,
                enabled = options.enableHookZoomPunch
            ) * SlideshowMath.viralPulseScale(
                positionMs = positionMs,
                hookDurationMs = options.hookDurationMs,
                enabled = options.enableViralPacingReset
            )
            val trans = SlideshowMath.transitionState(
                slideIndex = state.currentIndex,
                blendAlpha = state.blendAlpha,
                style = options.transitionStyle
            )
            val curTransform = SlideshowMath.kenBurnsTransform(state.currentIndex, state.slideProgress)
            slideCache.get(state.currentIndex)?.let { curBitmap ->
                drawKenBurnsBitmap(
                    canvas = canvas,
                    bitmap = curBitmap,
                    width = width,
                    height = height,
                    transform = curTransform,
                    paint = slidePaint,
                    alpha = (trans.outgoingAlpha * 255f).toInt(),
                    extraScale = trans.outgoingExtraScale * hookPunch,
                    offsetXFraction = trans.outgoingOffsetX
                )
            }
            if (state.blendAlpha > 0.01f && state.nextIndex != state.currentIndex) {
                val nextTransform = SlideshowMath.kenBurnsTransform(state.nextIndex, 0f)
                slideCache.get(state.nextIndex)?.let { nextBitmap ->
                    drawKenBurnsBitmap(
                        canvas = canvas,
                        bitmap = nextBitmap,
                        width = width,
                        height = height,
                        transform = nextTransform,
                        paint = slidePaint,
                        alpha = (trans.incomingAlpha * 255f).toInt(),
                        extraScale = trans.incomingExtraScale * hookPunch,
                        offsetXFraction = trans.incomingOffsetX
                    )
                }
            }
        }
        // Subtle cinema radial vignette before overlays so text stays crisp
        if (vignetteBitmap != null) {
            canvas.drawBitmap(vignetteBitmap, 0f, 0f, null)
        }
        // Cached film grain tile shifted each frame for organic cinema texture at low CPU cost
        if (grainPaint != null) {
            canvas.save()
            val shiftX = ((frameIndex * 37) % 192).toFloat()
            val shiftY = ((frameIndex * 53) % 192).toFloat()
            canvas.translate(-shiftX, -shiftY)
            canvas.drawRect(shiftX, shiftY, shiftX + width, shiftY + height, grainPaint)
            canvas.restore()
        }
        canvas.drawBitmap(bgBitmap, 0f, 0f, null)

        val currentBarIdx = (progress * (bars.size - 1)).toInt().coerceIn(0, bars.lastIndex)
        val liveEnergy = bars[currentBarIdx].coerceIn(0.1f, 1f)

        val waveCenterY = when (options.captionPosition) {
            CaptionPosition.TOP -> if (isVertical) height * 0.63f else height * 0.64f
            CaptionPosition.CENTER -> if (isVertical) height * 0.30f else height * 0.28f
            CaptionPosition.BOTTOM -> if (isVertical) height * 0.39f else height * 0.36f
        }

        if (options.showWaveform) {
            // Pulsing sound rings behind waveform
            val baseRadius = if (isVertical) 120f else 82f
            val pulse = (sin(progress * 2 * PI * 6.0).toFloat() * 0.5f + 0.5f)
            ringPaint.strokeWidth = 3f
            ringPaint.color = Color.argb((45 + liveEnergy * 55).toInt(), Color.red(theme.accentArgb), Color.green(theme.accentArgb), Color.blue(theme.accentArgb))
            canvas.drawCircle(width / 2f, waveCenterY, baseRadius + liveEnergy * 52f + pulse * 14f, ringPaint)
            ringPaint.strokeWidth = 2f
            ringPaint.color = Color.argb((28 + liveEnergy * 38).toInt(), Color.red(theme.secondaryAccentArgb), Color.green(theme.secondaryAccentArgb), Color.blue(theme.secondaryAccentArgb))
            canvas.drawCircle(width / 2f, waveCenterY, baseRadius + 44f + liveEnergy * 72f, ringPaint)

            // Animated Audio Waveform Bars
            val barCount = 34
            val waveWidth = width * 0.78f
            val startX = (width - waveWidth) / 2f
            val slot = waveWidth / barCount
            val barW = slot * 0.56f
            val maxBarH = if (isVertical) 175f else 112f

            for (i in 0 until barCount) {
                val samplePos = (i.toFloat() / (barCount - 1)) * (bars.size - 1)
                val baseAmp = bars[samplePos.toInt().coerceIn(0, bars.lastIndex)].coerceIn(0.12f, 1f)
                val isPlayed = i.toFloat() / barCount <= progress
                val wobble = 0.72f + 0.28f * kotlin.math.abs(sin(progress * 24.0 + i * 0.55)).toFloat()
                val barH = max(16f, maxBarH * baseAmp * (if (isPlayed) (0.85f + liveEnergy * 0.35f) * wobble else 0.78f))
                val left = startX + i * slot + (slot - barW) / 2f
                val rect = RectF(left, waveCenterY - barH / 2f, left + barW, waveCenterY + barH / 2f)

                barPaint.color = if (isPlayed) {
                    theme.accentArgb
                } else {
                    Color.argb(92, 255, 255, 255)
                }
                canvas.drawRoundRect(rect, barW / 2f, barW / 2f, barPaint)
            }
        }

        // Subtitle Card (RTL Darija Arabic + optional Arabizi)
        val hasCaption = activeArabic.isNotBlank() || activeSecondary.isNotBlank()
        if (hasCaption) {
            val cardMargin = 56f
            val cardWidth = width - cardMargin * 2f
            val innerWidth = (cardWidth - 64f).toInt().coerceAtLeast(100)

            val useKaraoke = options.karaokeSubtitles && activeArabic.isNotBlank() && activeWordIndex >= 0
            val karaokeLines = if (useKaraoke) {
                wrapKaraokeLines(activeArabic, arabicPaint, innerWidth)
            } else emptyList()

            val karaokeLineHeight = if (useKaraoke) {
                (arabicPaint.fontMetrics.descent - arabicPaint.fontMetrics.ascent) + 22f
            } else 0f

            val arabicLayout = if (activeArabic.isNotBlank() && !useKaraoke) {
                StaticLayout.Builder.obtain(activeArabic, 0, activeArabic.length, arabicPaint, innerWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(6f, 1.12f)
                    .setIncludePad(false)
                    .build()
            } else null

            val secondaryLayout = if (activeSecondary.isNotBlank()) {
                StaticLayout.Builder.obtain(activeSecondary, 0, activeSecondary.length, secondaryPaint, innerWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(4f, 1.1f)
                    .setIncludePad(false)
                    .build()
            } else null

            val arabicHeight = if (useKaraoke) {
                (karaokeLines.size * karaokeLineHeight).toInt()
            } else {
                arabicLayout?.height ?: 0
            }

            val totalTextH = arabicHeight +
                (if (arabicHeight > 0 && secondaryLayout != null) 20 else 0) +
                (secondaryLayout?.height ?: 0)
            val cardHeight = totalTextH + 68f
            val cardCenterY = when (options.captionPosition) {
                CaptionPosition.TOP -> if (isVertical) height * 0.38f else height * 0.38f
                CaptionPosition.CENTER -> if (isVertical) height * 0.56f else height * 0.57f
                CaptionPosition.BOTTOM -> if (isVertical) height * 0.67f else height * 0.68f
            }
            val cardRect = RectF(cardMargin, cardCenterY - cardHeight / 2f, width - cardMargin, cardCenterY + cardHeight / 2f)

            cardPaint.color = theme.cardOverlayArgb
            canvas.drawRoundRect(cardRect, 34f, 34f, cardPaint)
            borderPaint.strokeWidth = 2f
            borderPaint.color = Color.argb(66, 255, 255, 255)
            canvas.drawRoundRect(cardRect, 34f, 34f, borderPaint)

            var yCursor = cardRect.top + 34f
            if (useKaraoke) {
                drawKaraokeLines(
                    canvas = canvas,
                    lines = karaokeLines,
                    activeWordIndex = activeWordIndex,
                    activeWordPopScale = activeWordPopScale,
                    centerX = width / 2f,
                    startY = yCursor,
                    lineHeight = karaokeLineHeight,
                    textPaint = arabicPaint,
                    pillPaint = progressPaint,
                    theme = theme,
                    karaokeStyle = options.karaokeStyle,
                    isRtl = activeArabic.any { ch -> ch in '\u0600'..'\u06FF' }
                )
                yCursor += arabicHeight + 20f
            } else if (arabicLayout != null) {
                canvas.save()
                canvas.translate(cardRect.left + 32f, yCursor)
                arabicLayout.draw(canvas)
                canvas.restore()
                yCursor += arabicLayout.height + 20f
            }
            if (secondaryLayout != null) {
                canvas.save()
                canvas.translate(cardRect.left + 32f, yCursor)
                secondaryLayout.draw(canvas)
                canvas.restore()
            }
        }

        // Dynamic 3-Second Viral Hook Overlay (Big Stop-Scroll Burst in 0..3s -> Compact Pill after 3s)
        val hookText = options.hookHeadline.trim()
        if (options.showHookOverlay && hookText.isNotEmpty()) {
            val hookTop = if (isVertical) 210f else 156f
            val inBurst = positionMs <= options.hookDurationMs
            if (inBurst) {
                val burstProgress = (positionMs.toFloat() / options.hookDurationMs.toFloat()).coerceIn(0f, 1f)
                val popScale = when {
                    positionMs < 220L -> 0.86f + 0.18f * (positionMs.toFloat() / 220f)
                    positionMs < 380L -> 1.04f - 0.04f * ((positionMs - 220L).toFloat() / 160f)
                    else -> 1.0f + 0.015f * sin(positionMs * 0.014).toFloat()
                }
                val hookMaxW = (width - 136f).toInt().coerceAtLeast(140)
                val hookLayout = StaticLayout.Builder.obtain(hookText, 0, hookText.length, hookBurstPaint, hookMaxW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(4f, 1.08f)
                    .setIncludePad(false)
                    .setMaxLines(2)
                    .build()

                val cardW = width - 84f
                val cardH = hookLayout.height + (if (isVertical) 84f else 66f)
                val cardRect = RectF((width - cardW) / 2f, hookTop, (width + cardW) / 2f, hookTop + cardH)

                canvas.save()
                canvas.scale(popScale, popScale, cardRect.centerX(), cardRect.centerY())

                // High-contrast gold/secondary card with coral accent border
                cardPaint.color = theme.secondaryAccentArgb
                canvas.drawRoundRect(cardRect, 28f, 28f, cardPaint)
                borderPaint.strokeWidth = 5f
                borderPaint.color = theme.accentArgb
                canvas.drawRoundRect(cardRect, 28f, 28f, borderPaint)

                // Trigger pill tag floating at top edge of hook card
                val tagText = options.hookTriggerLabel.trim().ifBlank { "STOP-SCROLL · 3s" }.uppercase()
                val tagW = hookTagPaint.measureText(tagText) + 34f
                val tagRect = RectF(
                    cardRect.centerX() - tagW / 2f,
                    cardRect.top - 18f,
                    cardRect.centerX() + tagW / 2f,
                    cardRect.top + 20f
                )
                progressPaint.color = theme.accentArgb
                canvas.drawRoundRect(tagRect, 19f, 19f, progressPaint)
                val tagBaseline = tagRect.centerY() - (hookTagPaint.descent() + hookTagPaint.ascent()) / 2f
                canvas.drawText(tagText, tagRect.centerX(), tagBaseline, hookTagPaint)

                // Arabic Darija hook headline
                canvas.save()
                canvas.translate((width - hookMaxW) / 2f, cardRect.top + (if (isVertical) 34f else 26f))
                hookLayout.draw(canvas)
                canvas.restore()

                // 3-second retention countdown bar inside bottom of hook card
                val cdMargin = 32f
                val cdY = cardRect.bottom - 18f
                val cdW = cardRect.width() - cdMargin * 2f
                progressPaint.color = Color.argb(65, 0, 0, 0)
                canvas.drawRoundRect(RectF(cardRect.left + cdMargin, cdY, cardRect.left + cdMargin + cdW, cdY + 8f), 4f, 4f, progressPaint)
                progressPaint.color = theme.accentArgb
                val remainingFraction = (1f - burstProgress).coerceIn(0.02f, 1f)
                canvas.drawRoundRect(
                    RectF(cardRect.left + cdMargin, cdY, cardRect.left + cdMargin + cdW * remainingFraction, cdY + 8f),
                    4f, 4f, progressPaint
                )

                canvas.restore()
            } else if (options.showHookAlwaysSmall) {
                val maxW = (width - 180f).toInt().coerceAtLeast(120)
                val compactLayout = StaticLayout.Builder.obtain(hookText, 0, hookText.length, hookCompactPaint, maxW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .setMaxLines(1)
                    .build()
                val textW = (0 until compactLayout.lineCount).maxOfOrNull { compactLayout.getLineWidth(it) } ?: 100f
                val pillW = (textW + 48f).coerceAtMost(width - 100f)
                val pillRect = RectF(
                    (width - pillW) / 2f,
                    hookTop,
                    (width + pillW) / 2f,
                    hookTop + compactLayout.height + 22f
                )
                cardPaint.color = Color.argb(
                    225,
                    Color.red(theme.secondaryAccentArgb),
                    Color.green(theme.secondaryAccentArgb),
                    Color.blue(theme.secondaryAccentArgb)
                )
                canvas.drawRoundRect(pillRect, 24f, 24f, cardPaint)
                canvas.save()
                canvas.translate((width - maxW) / 2f, pillRect.top + 11f)
                compactLayout.draw(canvas)
                canvas.restore()
            }
        }

        // Interactive Mid-Video Comment Prompt Pill (42%..72%)
        val commentAlpha = SlideshowMath.commentPromptAlpha(progress, options.showCommentPrompt)
        val commentText = options.commentPromptText.trim()
        if (commentAlpha > 0.02f && commentText.isNotEmpty() && durationMs >= 4500L) {
            val promptMaxW = (width - 170f).toInt().coerceAtLeast(140)
            val promptLayout = StaticLayout.Builder.obtain(commentText, 0, commentText.length, ctaPaint, promptMaxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setMaxLines(2)
                .build()
            val promptW = ((0 until promptLayout.lineCount).maxOfOrNull { promptLayout.getLineWidth(it) } ?: 160f) + 64f
            val promptH = promptLayout.height + 34f
            val promptY = if (isVertical) height * 0.46f else height * 0.42f
            val promptRect = RectF((width - promptW) / 2f, promptY, (width + promptW) / 2f, promptY + promptH)
            val pop = 0.88f + 0.12f * commentAlpha
            canvas.save()
            canvas.scale(pop, pop, promptRect.centerX(), promptRect.centerY())
            cardPaint.color = Color.argb((220 * commentAlpha).toInt(), 16, 24, 34)
            canvas.drawRoundRect(promptRect, 28f, 28f, cardPaint)
            borderPaint.strokeWidth = 4f
            borderPaint.color = Color.argb(
                (235 * commentAlpha).toInt(),
                Color.red(theme.secondaryAccentArgb),
                Color.green(theme.secondaryAccentArgb),
                Color.blue(theme.secondaryAccentArgb)
            )
            canvas.drawRoundRect(promptRect, 28f, 28f, borderPaint)
            val prevAlpha = ctaPaint.alpha
            ctaPaint.alpha = (255 * commentAlpha).toInt()
            canvas.save()
            canvas.translate((width - promptMaxW) / 2f, promptRect.top + 17f)
            promptLayout.draw(canvas)
            canvas.restore()
            ctaPaint.alpha = prevAlpha
            canvas.restore()
        }

        // Interactive Save-for-later Bookmark Badge (62%..90%)
        val saveAlpha = SlideshowMath.saveBadgeAlpha(progress, options.showSaveBadge)
        if (saveAlpha > 0.02f && durationMs >= 4500L) {
            val saveLabel = "احفظ الفيديو ⭐"
            val sW = hookTagPaint.measureText(saveLabel) + 46f
            val sH = 54f
            val sRect = RectF(width - 60f - sW, if (isVertical) 340f else 240f, width - 60f, (if (isVertical) 340f else 240f) + sH)
            cardPaint.color = Color.argb((215 * saveAlpha).toInt(), 20, 26, 36)
            canvas.drawRoundRect(sRect, sH / 2f, sH / 2f, cardPaint)
            borderPaint.strokeWidth = 2.5f
            borderPaint.color = Color.argb((220 * saveAlpha).toInt(), 255, 214, 102)
            canvas.drawRoundRect(sRect, sH / 2f, sH / 2f, borderPaint)
            val prevA = hookTagPaint.alpha
            hookTagPaint.alpha = (255 * saveAlpha).toInt()
            val sBase = sRect.centerY() - (hookTagPaint.descent() + hookTagPaint.ascent()) / 2f
            canvas.drawText(saveLabel, sRect.centerX(), sBase, hookTagPaint)
            hookTagPaint.alpha = prevA
        }

        // Interactive Double-Tap Heart Burst (26%..38%)
        val heartAlpha = SlideshowMath.doubleTapBurstAlpha(progress, options.enableDoubleTapCue)
        if (heartAlpha > 0.02f && durationMs >= 4500L) {
            val heartScale = 0.85f + 0.30f * heartAlpha
            val cx = width * 0.5f
            val cy = height * 0.50f
            val prevA = hookTagPaint.alpha
            val oldSize = hookTagPaint.textSize
            canvas.save()
            canvas.scale(heartScale, heartScale, cx, cy)
            hookTagPaint.textSize = if (isVertical) 128f else 98f
            hookTagPaint.alpha = (235 * heartAlpha).toInt()
            val hBase = cy - (hookTagPaint.descent() + hookTagPaint.ascent()) / 2f
            canvas.drawText("❤️", cx, hBase, hookTagPaint)
            canvas.restore()
            hookTagPaint.textSize = oldSize
            hookTagPaint.alpha = prevA
        }

        // End-of-video Animated Follow CTA pill (last 2.6 seconds)
        val ctaText = options.followCtaText.trim()
        if (options.showFollowCta && ctaText.isNotEmpty() && durationMs >= 3500L && positionMs >= durationMs - 2600L) {
            val ctaElapsed = (positionMs - (durationMs - 2600L)).coerceAtLeast(0L)
            val ctaPop = SlideshowMath.kineticCtaScale(ctaElapsed, options.enableKineticCta)
            val ctaMaxW = (width - 160f).toInt().coerceAtLeast(140)
            val ctaLayout = StaticLayout.Builder.obtain(ctaText, 0, ctaText.length, ctaPaint, ctaMaxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setMaxLines(1)
                .build()
            val ctaW = ((0 until ctaLayout.lineCount).maxOfOrNull { ctaLayout.getLineWidth(it) } ?: 140f) + 74f
            val ctaH = ctaLayout.height + 30f
            val ctaBottom = if (isVertical) height - 216f else height - 128f
            val ctaRect = RectF((width - ctaW) / 2f, ctaBottom - ctaH, (width + ctaW) / 2f, ctaBottom)
            canvas.save()
            canvas.scale(ctaPop, ctaPop, ctaRect.centerX(), ctaRect.centerY())
            // Outer pulsing halo ring when kinetic CTA is enabled
            if (options.enableKineticCta) {
                val haloExpand = 8f + 10f * ((sin(ctaElapsed * 0.012).toFloat() + 1f) * 0.5f)
                val haloRect = RectF(
                    ctaRect.left - haloExpand,
                    ctaRect.top - haloExpand,
                    ctaRect.right + haloExpand,
                    ctaRect.bottom + haloExpand
                )
                borderPaint.strokeWidth = 4f
                borderPaint.color = Color.argb(
                    135,
                    Color.red(theme.secondaryAccentArgb),
                    Color.green(theme.secondaryAccentArgb),
                    Color.blue(theme.secondaryAccentArgb)
                )
                canvas.drawRoundRect(haloRect, (ctaH + haloExpand * 2f) / 2f, (ctaH + haloExpand * 2f) / 2f, borderPaint)
            }
            progressPaint.color = theme.accentArgb
            canvas.drawRoundRect(ctaRect, ctaH / 2f, ctaH / 2f, progressPaint)
            borderPaint.strokeWidth = 2.5f
            borderPaint.color = Color.argb(180, 255, 255, 255)
            canvas.drawRoundRect(ctaRect, ctaH / 2f, ctaH / 2f, borderPaint)
            canvas.save()
            canvas.translate((width - ctaMaxW) / 2f, ctaRect.top + 15f)
            ctaLayout.draw(canvas)
            canvas.restore()
            canvas.restore()
        }

        // Optional Bottom Progress Bar + Time Label (inside social safe area)
        if (options.showProgressBar) {
            val barTrackY = if (isVertical) height - 188f else height - 104f
            val trackMargin = 72f
            val trackWidth = width - trackMargin * 2f
            val trackHeight = 10f

            progressPaint.color = Color.argb(68, 255, 255, 255)
            canvas.drawRoundRect(
                RectF(trackMargin, barTrackY, trackMargin + trackWidth, barTrackY + trackHeight),
                trackHeight / 2f,
                trackHeight / 2f,
                progressPaint
            )
            progressPaint.color = theme.accentArgb
            canvas.drawRoundRect(
                RectF(trackMargin, barTrackY, trackMargin + trackWidth * progress.coerceIn(0.02f, 1f), barTrackY + trackHeight),
                trackHeight / 2f,
                trackHeight / 2f,
                progressPaint
            )

            val timeText = "${WavAudioUtils.formatDuration(positionMs)}  /  ${WavAudioUtils.formatDuration(durationMs)}"
            canvas.drawText(timeText, width / 2f, barTrackY + 42f, timerPaint)
        }
    }

    /**
     * Draws a sleek animated 2-second end-screen CTA card after the voice/video ends,
     * with themed gradient backdrop, glowing follow emblem, spring title, subtitle & handle.
     */
    private fun drawOutroCardOverlay(
        canvas: Canvas,
        width: Int,
        height: Int,
        elapsedMs: Long,
        totalOutroMs: Long,
        options: ReelVideoOptions,
        arabicPaint: TextPaint,
        secondaryPaint: TextPaint,
        ctaPaint: TextPaint,
        grainPaint: Paint?
    ) {
        val theme = options.theme
        val anim = SlideshowMath.outroAnimationState(elapsedMs, totalOutroMs)
        val alphaByte = (anim.alpha * 255f).toInt().coerceIn(0, 255)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(theme.bgTopArgb, theme.bgMidArgb, theme.bgBottomArgb),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            alpha = alphaByte
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f, height * 0.42f, width * 0.58f,
                intArrayOf(
                    Color.argb((alphaByte * 0.36f).toInt(), Color.red(theme.accentArgb), Color.green(theme.accentArgb), Color.blue(theme.accentArgb)),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), glowPaint)
        if (grainPaint != null) {
            val prev = grainPaint.alpha
            grainPaint.alpha = (prev * anim.alpha).toInt().coerceIn(0, 72)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), grainPaint)
            grainPaint.alpha = prev
        }

        val cx = width / 2f
        val cy = height * 0.46f
        canvas.save()
        canvas.scale(anim.scale, anim.scale, cx, cy)

        // Pulsing circular brand emblem
        val badgeRadius = 64f
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            color = Color.argb(
                (alphaByte * 0.65f).toInt(),
                Color.red(theme.secondaryAccentArgb),
                Color.green(theme.secondaryAccentArgb),
                Color.blue(theme.secondaryAccentArgb)
            )
        }
        canvas.drawCircle(cx, cy - 120f, badgeRadius + 14f * anim.pulse, haloPaint)

        val emblemFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                alphaByte,
                Color.red(theme.accentArgb),
                Color.green(theme.accentArgb),
                Color.blue(theme.accentArgb)
            )
        }
        canvas.drawCircle(cx, cy - 120f, badgeRadius, emblemFill)

        val plusPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alphaByte, 255, 255, 255)
            textSize = 68f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("+", cx, cy - 96f, plusPaint)

        // Main CTA title
        val title = options.outroTitle.trim().ifBlank { "تابعني للمزيد !" }
        val maxW = (width - 112f).toInt().coerceAtLeast(180)
        val savedTitleAlpha = arabicPaint.alpha
        val savedTitleColor = arabicPaint.color
        arabicPaint.color = theme.textArgb
        arabicPaint.alpha = alphaByte
        val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, arabicPaint, maxW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate((width - maxW) / 2f, cy - 16f)
        titleLayout.draw(canvas)
        canvas.restore()
        arabicPaint.color = savedTitleColor
        arabicPaint.alpha = savedTitleAlpha

        // Subtitle
        val subtitle = options.outroSubtitle.trim()
        val subtitleTop = cy - 16f + titleLayout.height + 24f
        if (subtitle.isNotEmpty()) {
            val savedSubAlpha = secondaryPaint.alpha
            val savedSubColor = secondaryPaint.color
            secondaryPaint.color = theme.mutedTextArgb
            secondaryPaint.alpha = alphaByte
            val subLayout = StaticLayout.Builder.obtain(subtitle, 0, subtitle.length, secondaryPaint, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setIncludePad(false)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate((width - maxW) / 2f, subtitleTop)
            subLayout.draw(canvas)
            canvas.restore()
            secondaryPaint.color = savedSubColor
            secondaryPaint.alpha = savedSubAlpha
        }

        // Handle pill
        val handle = options.handleText.trim().ifBlank { "@SawtDZ" }
        val handleTop = subtitleTop + 94f
        val pillW = (ctaPaint.measureText(handle) + 72f).coerceIn(180f, width - 160f)
        val pillH = 62f
        val pillRect = RectF(cx - pillW / 2f, handleTop, cx + pillW / 2f, handleTop + pillH)
        canvas.save()
        canvas.scale(anim.pulse, anim.pulse, pillRect.centerX(), pillRect.centerY())
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                alphaByte,
                Color.red(theme.secondaryAccentArgb),
                Color.green(theme.secondaryAccentArgb),
                Color.blue(theme.secondaryAccentArgb)
            )
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, pillBg)
        val handleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(
                alphaByte,
                Color.red(theme.bgTopArgb),
                Color.green(theme.bgTopArgb),
                Color.blue(theme.bgTopArgb)
            )
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(handle, cx, pillRect.centerY() + 10f, handleTextPaint)
        canvas.restore()

        canvas.restore()
    }

    private data class KaraokeWord(val text: String, val globalIndex: Int, val width: Float)

    private fun wrapKaraokeLines(
        text: String,
        paint: TextPaint,
        maxWidth: Int
    ): List<List<KaraokeWord>> {
        val rawWords = text.split(" ").filter { it.isNotBlank() }
        if (rawWords.isEmpty()) return emptyList()
        val gap = paint.measureText(" ") + 10f
        val lines = mutableListOf<List<KaraokeWord>>()
        var currentLine = mutableListOf<KaraokeWord>()
        var currentWidth = 0f

        rawWords.forEachIndexed { idx, word ->
            val w = paint.measureText(word) + 14f
            val projected = if (currentLine.isEmpty()) w else currentWidth + gap + w
            if (currentLine.isNotEmpty() && projected > maxWidth) {
                lines.add(currentLine)
                currentLine = mutableListOf(KaraokeWord(word, idx, w))
                currentWidth = w
            } else {
                currentLine.add(KaraokeWord(word, idx, w))
                currentWidth = projected
            }
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine)
        return lines
    }

    private fun drawKaraokeLines(
        canvas: Canvas,
        lines: List<List<KaraokeWord>>,
        activeWordIndex: Int,
        activeWordPopScale: Float,
        centerX: Float,
        startY: Float,
        lineHeight: Float,
        textPaint: TextPaint,
        pillPaint: Paint,
        theme: com.example.data.model.ReelVisualTheme,
        karaokeStyle: com.example.data.model.KaraokeColorStyle = com.example.data.model.KaraokeColorStyle.THEME,
        isRtl: Boolean
    ) {
        val activePillColor = karaokeStyle.resolvedPillArgb(theme)
        val activeWordTextColor = karaokeStyle.resolvedActiveTextArgb(theme)
        val origColor = textPaint.color
        val origAlign = textPaint.textAlign
        val origFakeBold = textPaint.isFakeBoldText
        textPaint.textAlign = Paint.Align.CENTER
        val fm = textPaint.fontMetrics
        val gap = 14f

        lines.forEachIndexed { lineIdx, lineWords ->
            val totalLineW = lineWords.sumOf { it.width.toDouble() }.toFloat() + gap * (lineWords.size - 1).coerceAtLeast(0)
            val lineTop = startY + lineIdx * lineHeight
            val lineCenterY = lineTop + lineHeight / 2f
            val baseline = lineCenterY - (fm.ascent + fm.descent) / 2f

            var cursorX = if (isRtl) centerX + totalLineW / 2f else centerX - totalLineW / 2f
            // Defer drawing active word until last so its pop scale overlays neighbors cleanly
            var activeWordDraw: (() -> Unit)? = null

            for (word in lineWords) {
                val wordCenterX = if (isRtl) cursorX - word.width / 2f else cursorX + word.width / 2f
                val isActive = word.globalIndex == activeWordIndex
                val isPast = word.globalIndex < activeWordIndex

                if (isActive) {
                    val savedCenterX = wordCenterX
                    val savedWidth = word.width
                    val savedText = word.text
                    activeWordDraw = {
                        canvas.save()
                        val pop = activeWordPopScale.coerceIn(0.95f, 1.24f)
                        canvas.scale(pop, pop, savedCenterX, lineCenterY)
                        // Subtle outer vivid glow
                        val glowRect = RectF(
                            savedCenterX - savedWidth / 2f - 10f,
                            lineTop - 1f,
                            savedCenterX + savedWidth / 2f + 10f,
                            lineTop + lineHeight - 1f
                        )
                        pillPaint.color = Color.argb(
                            92,
                            Color.red(activePillColor),
                            Color.green(activePillColor),
                            Color.blue(activePillColor)
                        )
                        canvas.drawRoundRect(glowRect, 20f, 20f, pillPaint)

                        // Solid vivid pill
                        val pillRect = RectF(
                            savedCenterX - savedWidth / 2f - 6f,
                            lineTop + 3f,
                            savedCenterX + savedWidth / 2f + 6f,
                            lineTop + lineHeight - 5f
                        )
                        pillPaint.color = activePillColor
                        canvas.drawRoundRect(pillRect, 16f, 16f, pillPaint)

                        textPaint.isFakeBoldText = true
                        textPaint.color = activeWordTextColor
                        canvas.drawText(savedText, savedCenterX, baseline, textPaint)
                        textPaint.isFakeBoldText = origFakeBold
                        canvas.restore()
                    }
                } else {
                    textPaint.isFakeBoldText = origFakeBold
                    // Crisp dark shadow for legibility on bright video scenes
                    textPaint.color = Color.argb(145, 0, 0, 0)
                    canvas.drawText(word.text, wordCenterX + 1.5f, baseline + 2f, textPaint)
                    textPaint.color = if (isPast) {
                        theme.textArgb
                    } else {
                        Color.argb(148, 255, 255, 255)
                    }
                    canvas.drawText(word.text, wordCenterX, baseline, textPaint)
                }
                cursorX = if (isRtl) cursorX - word.width - gap else cursorX + word.width + gap
            }

            activeWordDraw?.invoke()
        }

        textPaint.color = origColor
        textPaint.textAlign = origAlign
        textPaint.isFakeBoldText = origFakeBold
    }

    private fun createFilmGrainTiles(count: Int, tileSize: Int): List<Bitmap> {
        return List(count) { seedIndex ->
            val tile = Bitmap.createBitmap(tileSize, tileSize, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(tileSize * tileSize)
            val rng = java.util.Random(4099L + seedIndex * 7919L)
            for (i in pixels.indices) {
                val n = rng.nextInt(256)
                val alpha = when {
                    n > 205 -> 165
                    n < 45 -> 125
                    else -> 28
                }
                val luma = if (n > 128) 240 else 18
                pixels[i] = (alpha shl 24) or (luma shl 16) or (luma shl 8) or luma
            }
            tile.setPixels(pixels, 0, tileSize, 0, 0, tileSize, tileSize)
            tile
        }
    }

    private fun createVignetteBitmap(width: Int, height: Int, intensity: Float): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = max(width, height) * 0.72f
        val edgeAlpha = (intensity.coerceIn(0f, 0.6f) * 210f).toInt().coerceIn(0, 150)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.5f,
                height * 0.5f,
                radius,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    Color.argb(edgeAlpha, 0, 0, 0)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        return bmp
    }

    private fun drawClipWithCropAndWatermarkZoom(
        canvas: Canvas,
        bitmap: Bitmap,
        width: Int,
        height: Int,
        baseTransform: KenBurnsTransform,
        cropScale: Float,
        watermarkCorner: WatermarkCorner,
        watermarkZoom: Float,
        paint: Paint,
        alpha: Int = 255
    ) {
        val totalScale = baseTransform.scale * cropScale * watermarkZoom
        val drawW = width * totalScale
        val drawH = height * totalScale
        val anchorX = if (watermarkCorner != WatermarkCorner.NONE) watermarkCorner.pivotX else 0.5f
        val anchorY = if (watermarkCorner != WatermarkCorner.NONE) watermarkCorner.pivotY else 0.5f
        val maxPanX = (drawW - width) / 2f
        val maxPanY = (drawH - height) / 2f
        val panX = (baseTransform.panXFraction * width).coerceIn(-maxPanX, maxPanX)
        val panY = (baseTransform.panYFraction * height).coerceIn(-maxPanY, maxPanY)
        val left = (width - drawW) * anchorX + panX * (if (watermarkCorner == WatermarkCorner.NONE) 1f else 0.25f)
        val top = (height - drawH) * anchorY + panY * (if (watermarkCorner == WatermarkCorner.NONE) 1f else 0.25f)
        val clampedLeft = left.coerceIn(width - drawW, 0f)
        val clampedTop = top.coerceIn(height - drawH, 0f)
        paint.alpha = alpha.coerceIn(0, 255)
        canvas.drawBitmap(bitmap, null, RectF(clampedLeft, clampedTop, clampedLeft + drawW, clampedTop + drawH), paint)
        paint.alpha = 255
    }

    /**
     * Bounded LRU bitmap cache for MP4 slideshow rendering.
     * Supports up to 30+ attached photos while keeping at most [maxCached] decoded bitmaps in RAM.
     */
    private class SlideBitmapCache(
        private val loaders: List<() -> Bitmap?>,
        private val maxCached: Int = 6
    ) {
        val size: Int get() = loaders.size
        private val failedIndices = mutableSetOf<Int>()
        private val cache = object : LinkedHashMap<Int, Bitmap>(maxCached + 2, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Bitmap>?): Boolean {
                if (size > maxCached && eldest != null) {
                    runCatching {
                        if (!eldest.value.isRecycled) eldest.value.recycle()
                    }
                    return true
                }
                return false
            }
        }

        fun get(index: Int): Bitmap? {
            if (index !in loaders.indices || index in failedIndices) return null
            val existing = cache[index]
            if (existing != null && !existing.isRecycled) return existing
            val loaded = runCatching { loaders[index]() }.getOrNull()
            if (loaded != null) {
                cache[index] = loaded
                return loaded
            }
            failedIndices.add(index)
            return null
        }

        fun recycleAll() {
            cache.values.forEach { bmp ->
                runCatching {
                    if (!bmp.isRecycled) bmp.recycle()
                }
            }
            cache.clear()
        }
    }
}
