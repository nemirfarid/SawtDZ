package com.example.data.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.data.model.ImportedClipItem
import com.example.data.model.ImportedClipKind
import java.util.UUID

/**
 * 100% offline local media inspector & video frame reader using Android MediaMetadataRetriever.
 * Zero network calls, zero server uploads, zero broad storage permissions required.
 */
object LocalVideoClipInspector {

    fun inspectUri(context: Context, uri: Uri): ImportedClipItem {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        val displayName = queryDisplayName(context, uri)
        val isVideo = mime.startsWith("video/", ignoreCase = true) ||
            displayName.endsWith(".mp4", ignoreCase = true) ||
            displayName.endsWith(".mov", ignoreCase = true) ||
            displayName.endsWith(".webm", ignoreCase = true) ||
            displayName.endsWith(".m4v", ignoreCase = true)

        return if (isVideo) {
            inspectVideo(context, uri, displayName)
        } else {
            inspectImage(context, uri, displayName)
        }
    }

    private fun inspectVideo(context: Context, uri: Uri, displayName: String): ImportedClipItem {
        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 0
        var height = 0
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                width = rawH
                height = rawW
            } else {
                width = rawW
                height = rawH
            }
        } catch (_: Exception) {
            // Keep safe defaults so UI stays responsive if a codec is unsupported
        } finally {
            runCatching { retriever.release() }
        }
        return ImportedClipItem(
            id = UUID.randomUUID().toString(),
            uriString = uri.toString(),
            displayName = displayName.ifBlank { "Clip vidéo" },
            kind = ImportedClipKind.VIDEO,
            durationMs = durationMs,
            width = width,
            height = height,
            muteOriginalAudio = true
        )
    }

    private fun inspectImage(context: Context, uri: Uri, displayName: String): ImportedClipItem {
        var width = 0
        var height = 0
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            width = bounds.outWidth.coerceAtLeast(0)
            height = bounds.outHeight.coerceAtLeast(0)
        }
        return ImportedClipItem(
            id = UUID.randomUUID().toString(),
            uriString = uri.toString(),
            displayName = displayName.ifBlank { "Image" },
            kind = ImportedClipKind.IMAGE,
            durationMs = 0L,
            width = width,
            height = height,
            muteOriginalAudio = true
        )
    }

    fun extractThumbnail(context: Context, item: ImportedClipItem, maxSidePx: Int = 260): Bitmap? {
        val uri = runCatching { Uri.parse(item.uriString) }.getOrNull() ?: return null
        return if (item.kind == ImportedClipKind.VIDEO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val targetTimeUs = minOf(300_000L, (item.durationMs * 500L).coerceAtLeast(0L))
                val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && item.width > 0 && item.height > 0) {
                    val scale = maxSidePx.toFloat() / maxOf(item.width, item.height).toFloat()
                    val dstW = (item.width * scale).toInt().coerceAtLeast(64)
                    val dstH = (item.height * scale).toInt().coerceAtLeast(64)
                    retriever.getScaledFrameAtTime(
                        targetTimeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        dstW,
                        dstH
                    )
                } else {
                    retriever.getFrameAtTime(targetTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } ?: return null
                downscaleIfNeeded(raw, maxSidePx)
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxDim / sample > maxSidePx * 2) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }.getOrNull()
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
                }.orEmpty()
        }.getOrDefault("")
    }

    private fun downscaleIfNeeded(src: Bitmap, maxSidePx: Int): Bitmap {
        val largest = maxOf(src.width, src.height)
        if (largest <= maxSidePx) return src
        val ratio = maxSidePx.toFloat() / largest.toFloat()
        val dstW = (src.width * ratio).toInt().coerceAtLeast(1)
        val dstH = (src.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, dstW, dstH, true)
        if (scaled != src) src.recycle()
        return scaled
    }
}

/**
 * Memory-bounded offline video frame extractor for MP4 rendering.
 * Keeps a single active MediaMetadataRetriever and quantizes seeks (~66 ms) for fast, stable export.
 */
class VideoClipFrameCache(
    private val context: Context,
    private val targetWidth: Int,
    private val targetHeight: Int
) {
    private var activeUri: String? = null
    private var retriever: MediaMetadataRetriever? = null
    private var lastBucket: Long = -1L
    private var cachedBitmap: Bitmap? = null

    fun frameAt(uriString: String, sourceTimeMs: Long): Bitmap? {
        val bucket = (sourceTimeMs.coerceAtLeast(0L)) / FRAME_QUANTIZE_MS
        if (activeUri == uriString && lastBucket == bucket && cachedBitmap != null && !cachedBitmap!!.isRecycled) {
            return cachedBitmap
        }
        if (activeUri != uriString) {
            releaseRetrieverOnly()
            activeUri = uriString
            retriever = runCatching {
                MediaMetadataRetriever().apply {
                    setDataSource(context, Uri.parse(uriString))
                }
            }.getOrNull()
        }
        val r = retriever ?: return null
        val timeUs = (bucket * FRAME_QUANTIZE_MS) * 1000L
        val raw = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                val maxBox = (maxOf(targetWidth, targetHeight) * 1.25f).toInt()
                r.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST,
                    maxBox,
                    maxBox
                ) ?: r.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } else {
                r.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        }.getOrNull() ?: return cachedBitmap?.takeIf { !it.isRecycled && activeUri == uriString }

        val cropped = centerCropBitmap(raw, targetWidth, targetHeight)
        if (cropped !== raw) runCatching { raw.recycle() }
        val prev = cachedBitmap
        cachedBitmap = cropped
        lastBucket = bucket
        if (prev != null && prev !== cropped && !prev.isRecycled) {
            runCatching { prev.recycle() }
        }
        return cropped
    }

    private fun centerCropBitmap(src: Bitmap, dstW: Int, dstH: Int): Bitmap {
        val srcRatio = src.width.toFloat() / src.height.coerceAtLeast(1).toFloat()
        val dstRatio = dstW.toFloat() / dstH.coerceAtLeast(1).toFloat()
        val cropW: Int
        val cropH: Int
        val cropX: Int
        val cropY: Int
        if (srcRatio > dstRatio) {
            cropH = src.height
            cropW = (src.height * dstRatio).toInt().coerceIn(1, src.width)
            cropX = (src.width - cropW) / 2
            cropY = 0
        } else {
            cropW = src.width
            cropH = (src.width / dstRatio).toInt().coerceIn(1, src.height)
            cropX = 0
            cropY = (src.height - cropH) / 2
        }
        val cropped = Bitmap.createBitmap(src, cropX, cropY, cropW, cropH)
        val scaled = if (cropped.width != dstW || cropped.height != dstH) {
            Bitmap.createScaledBitmap(cropped, dstW, dstH, true).also {
                if (it !== cropped) cropped.recycle()
            }
        } else {
            cropped
        }
        return scaled
    }

    private fun releaseRetrieverOnly() {
        runCatching { retriever?.release() }
        retriever = null
        lastBucket = -1L
        runCatching {
            val prev = cachedBitmap
            if (prev != null && !prev.isRecycled) prev.recycle()
        }
        cachedBitmap = null
    }

    fun releaseAll() {
        releaseRetrieverOnly()
        activeUri = null
    }

    companion object {
        private const val FRAME_QUANTIZE_MS = 66L
    }
}
