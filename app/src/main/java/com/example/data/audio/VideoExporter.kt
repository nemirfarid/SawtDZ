package com.example.data.audio

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.model.AudioClipEntity
import com.example.data.model.ReelAspectRatio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object VideoExporter {
    private const val TAG = "VideoExporter"
    const val MIME_MP4 = "video/mp4"

    fun buildVideoFileName(
        clip: AudioClipEntity,
        aspectRatio: ReelAspectRatio = ReelAspectRatio.VERTICAL_9_16,
        variantTag: String? = null
    ): String {
        val base = WavAudioUtils.sanitizeFileName(clip.title)
        val cleanTag = variantTag?.trim()?.uppercase()?.filter { it.isLetterOrDigit() }.orEmpty()
        return if (cleanTag.isNotEmpty()) {
            "${base}_${clip.id}_${aspectRatio.id}_var${cleanTag}.mp4"
        } else {
            "${base}_${clip.id}_${aspectRatio.id}.mp4"
        }
    }

    fun getVideosDir(context: Context): File =
        File(context.filesDir, "videos").apply { if (!exists()) mkdirs() }

    fun listSavedVideos(context: Context): List<com.example.data.model.SavedVideoItem> {
        val dir = File(context.filesDir, "videos")
        if (!dir.exists()) return emptyList()
        val variantRegex = Regex("_var([A-Z0-9]+)\\.mp4$", RegexOption.IGNORE_CASE)
        return dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("mp4", ignoreCase = true) && it.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val ratio = when {
                    file.name.contains("_4x5") -> ReelAspectRatio.PORTRAIT_4_5
                    file.name.contains("_1x1") -> ReelAspectRatio.SQUARE_1_1
                    else -> ReelAspectRatio.VERTICAL_9_16
                }
                val varTag = variantRegex.find(file.name)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()
                com.example.data.model.SavedVideoItem(
                    filePath = file.absolutePath,
                    fileName = file.name,
                    fileSizeBytes = file.length(),
                    lastModifiedMs = file.lastModified(),
                    aspectRatio = ratio,
                    variantTag = varTag
                )
            } ?: emptyList()
    }

    fun deleteVideoFile(filePath: String): Boolean {
        val file = File(filePath)
        return if (file.exists()) runCatching { file.delete() }.getOrDefault(false) else false
    }

    fun pruneOldVideos(context: Context, maxCount: Int = 10) {
        val dir = File(context.filesDir, "videos")
        if (!dir.exists()) return
        val files = dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("mp4", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        files.drop(maxCount).forEach { runCatching { it.delete() } }
    }

    fun shareVideo(
        context: Context,
        videoFile: File,
        clip: AudioClipEntity?
    ): ExportResult {
        return try {
            if (!videoFile.exists() || videoFile.length() == 0L) {
                return ExportResult.Error("Vidéo introuvable. Lancez d’abord la création.")
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                videoFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = MIME_MP4
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, clip?.title ?: videoFile.nameWithoutExtension)
                val caption = clip?.darijaArabic.orEmpty()
                if (caption.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, caption)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Publier la vidéo (TikTok, Reels, WhatsApp)")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            ExportResult.Success(
                "Partage vidéo ouvert (${WavAudioUtils.formatFileSize(videoFile.length())})",
                uri
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share MP4 video", e)
            ExportResult.Error(e.localizedMessage ?: "Impossible de partager cette vidéo.")
        }
    }

    suspend fun saveVideoToGallery(
        context: Context,
        videoFile: File,
        clip: AudioClipEntity?,
        aspectRatio: ReelAspectRatio
    ): ExportResult = withContext(Dispatchers.IO) {
        if (!videoFile.exists() || videoFile.length() == 0L) {
            return@withContext ExportResult.Error("Vidéo introuvable.")
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext ExportResult.Error(
                "Utilisez « Dossier… » pour sauvegarder sur cette version d’Android."
            )
        }

        val fileName = if (clip != null) buildVideoFileName(clip, aspectRatio) else videoFile.name
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, MIME_MP4)
            put(MediaStore.Video.Media.TITLE, clip?.title ?: videoFile.nameWithoutExtension)
            if (clip != null) {
                put(MediaStore.Video.Media.DURATION, clip.durationMs)
            }
            put(
                MediaStore.Video.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MOVIES}/SawtDZ"
            )
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }

        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        var insertedUri: Uri? = null
        try {
            insertedUri = resolver.insert(collection, values)
                ?: return@withContext ExportResult.Error("Impossible d’enregistrer dans la galerie.")

            resolver.openOutputStream(insertedUri)?.use { out ->
                videoFile.inputStream().use { input -> input.copyTo(out) }
            } ?: return@withContext ExportResult.Error("Impossible d’écrire la vidéo.")

            val complete = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            resolver.update(insertedUri, complete, null, null)
            ExportResult.Success(
                "Vidéo enregistrée (${WavAudioUtils.formatFileSize(videoFile.length())}) dans Films/SawtDZ",
                insertedUri
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving MP4 to MediaStore", e)
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            ExportResult.Error("Échec de la sauvegarde dans la galerie.")
        }
    }

    suspend fun writeVideoToUri(
        context: Context,
        videoFile: File,
        targetUri: Uri
    ): ExportResult = withContext(Dispatchers.IO) {
        if (!videoFile.exists() || videoFile.length() == 0L) {
            return@withContext ExportResult.Error("Vidéo introuvable.")
        }
        try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                videoFile.inputStream().use { input -> input.copyTo(out) }
            } ?: return@withContext ExportResult.Error("Impossible d’ouvrir le fichier de destination.")
            ExportResult.Success(
                "Vidéo MP4 exportée (${WavAudioUtils.formatFileSize(videoFile.length())}) !",
                targetUri
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed exporting MP4 to SAF uri", e)
            ExportResult.Error("Échec de l’exportation MP4.")
        }
    }
}
