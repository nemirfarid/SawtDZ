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
import com.example.data.model.ExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ExportResult {
    data class Success(val message: String, val uri: Uri? = null) : ExportResult
    data class Error(val message: String) : ExportResult
}

object AudioExporter {
    private const val TAG = "AudioExporter"

    fun buildExportFileName(
        clip: AudioClipEntity,
        format: ExportFormat = ExportFormat.WAV
    ): String {
        val base = WavAudioUtils.sanitizeFileName(clip.title)
        return "${base}_${clip.id}.${format.extension}"
    }

    private suspend fun prepareExportFile(
        context: Context,
        clip: AudioClipEntity,
        format: ExportFormat
    ): File = withContext(Dispatchers.IO) {
        val wavFile = File(clip.filePath)
        if (!wavFile.exists()) {
            throw IllegalStateException("Fichier audio introuvable.")
        }
        if (format == ExportFormat.WAV) {
            return@withContext wavFile
        }
        val exportCacheDir = File(context.filesDir, "clips").apply { if (!exists()) mkdirs() }
        val targetM4a = File(exportCacheDir, "export_${clip.id}.m4a")
        M4aAudioEncoder.encodeWavToM4a(wavFile, targetM4a)
    }

    suspend fun shareClip(
        context: Context,
        clip: AudioClipEntity,
        format: ExportFormat = ExportFormat.M4A
    ): ExportResult {
        return try {
            val file = prepareExportFile(context, clip, format)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, clip.title)
                if (clip.darijaArabic.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, clip.darijaArabic)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Partager l’audio (${format.labelFr})")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            ExportResult.Success(
                "Partage ${format.extension.uppercase()} ouvert (${WavAudioUtils.formatFileSize(file.length())})",
                uri
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share audio clip as $format", e)
            ExportResult.Error(e.localizedMessage ?: "Impossible de partager ce fichier audio.")
        }
    }

    suspend fun saveToDeviceMusic(
        context: Context,
        clip: AudioClipEntity,
        format: ExportFormat = ExportFormat.WAV
    ): ExportResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext ExportResult.Error(
                "Utilisez « Choisir dossier » pour enregistrer sur cette version d’Android."
            )
        }

        val sourceFile = try {
            prepareExportFile(context, clip, format)
        } catch (e: Exception) {
            Log.e(TAG, "Failed preparing $format export", e)
            return@withContext ExportResult.Error(
                e.localizedMessage ?: "Échec de conversion vers ${format.extension.uppercase()}."
            )
        }

        val fileName = buildExportFileName(clip, format)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Audio.Media.MIME_TYPE, format.mimeType)
            put(MediaStore.Audio.Media.TITLE, clip.title)
            put(MediaStore.Audio.Media.ARTIST, "SawtDZ")
            put(MediaStore.Audio.Media.DURATION, clip.durationMs)
            put(
                MediaStore.Audio.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MUSIC}/SawtDZ"
            )
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }

        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        var insertedUri: Uri? = null
        try {
            insertedUri = resolver.insert(collection, values)
                ?: return@withContext ExportResult.Error("Impossible de créer le fichier audio.")

            resolver.openOutputStream(insertedUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: return@withContext ExportResult.Error("Impossible d’écrire dans le dossier Musique.")

            val completeValues = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            resolver.update(insertedUri, completeValues, null, null)
            val sizeLabel = WavAudioUtils.formatFileSize(sourceFile.length())
            ExportResult.Success(
                "Enregistré (${format.extension.uppercase()} · $sizeLabel) dans Musique/SawtDZ",
                insertedUri
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving $format to MediaStore", e)
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            ExportResult.Error("Échec de l’export vers Musique.")
        } finally {
            if (format == ExportFormat.M4A) {
                runCatching { sourceFile.delete() }
            }
        }
    }

    suspend fun writeToUri(
        context: Context,
        clip: AudioClipEntity,
        targetUri: Uri,
        format: ExportFormat = ExportFormat.WAV
    ): ExportResult = withContext(Dispatchers.IO) {
        val sourceFile = try {
            prepareExportFile(context, clip, format)
        } catch (e: Exception) {
            Log.e(TAG, "Failed preparing $format for SAF", e)
            return@withContext ExportResult.Error(
                e.localizedMessage ?: "Échec de conversion ${format.extension.uppercase()}."
            )
        }
        try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: return@withContext ExportResult.Error("Impossible d’ouvrir le fichier de destination.")
            ExportResult.Success(
                "Extrait ${format.extension.uppercase()} exporté (${WavAudioUtils.formatFileSize(sourceFile.length())}) !",
                targetUri
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed writing $format to SAF uri", e)
            ExportResult.Error("Échec de l’exportation du fichier ${format.extension.uppercase()}.")
        } finally {
            if (format == ExportFormat.M4A) {
                runCatching { sourceFile.delete() }
            }
        }
    }
}
