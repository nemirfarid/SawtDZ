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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ExportResult {
    data class Success(val message: String, val uri: Uri? = null) : ExportResult
    data class Error(val message: String) : ExportResult
}

object AudioExporter {
    private const val TAG = "AudioExporter"

    fun buildExportFileName(clip: AudioClipEntity): String {
        val base = WavAudioUtils.sanitizeFileName(clip.title)
        return "${base}_${clip.id}.wav"
    }

    fun shareClip(context: Context, clip: AudioClipEntity): ExportResult {
        val file = File(clip.filePath)
        if (!file.exists()) {
            return ExportResult.Error("Fichier audio introuvable.")
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/wav"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, clip.title)
                putExtra(Intent.EXTRA_TEXT, clip.darijaArabic)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Partager l’audio Daridja")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            ExportResult.Success("Partage ouvert pour « ${clip.title} »", uri)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share audio clip", e)
            ExportResult.Error("Impossible de partager ce fichier audio.")
        }
    }

    /**
     * Zero-permission export to Music/SawtDZ on Android 10+ (API 29+) via MediaStore.
     * On API 24-28, callers should launch SAF CreateDocument("audio/wav") and use writeToUri().
     */
    suspend fun saveToDeviceMusic(context: Context, clip: AudioClipEntity): ExportResult =
        withContext(Dispatchers.IO) {
            val sourceFile = File(clip.filePath)
            if (!sourceFile.exists()) {
                return@withContext ExportResult.Error("Fichier audio introuvable.")
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return@withContext ExportResult.Error(
                    "Utilisez « Exporter… » pour choisir le dossier de destination."
                )
            }

            val fileName = buildExportFileName(clip)
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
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
                ExportResult.Success("Enregistré dans Musique/SawtDZ/$fileName", insertedUri)
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving WAV to MediaStore", e)
                insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
                ExportResult.Error("Échec de l’export vers Musique.")
            }
        }

    suspend fun writeToUri(context: Context, clip: AudioClipEntity, targetUri: Uri): ExportResult =
        withContext(Dispatchers.IO) {
            val sourceFile = File(clip.filePath)
            if (!sourceFile.exists()) {
                return@withContext ExportResult.Error("Fichier audio introuvable.")
            }
            try {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: return@withContext ExportResult.Error("Impossible d’ouvrir le fichier de destination.")
                ExportResult.Success("Extrait WAV exporté avec succès !", targetUri)
            } catch (e: Exception) {
                Log.e(TAG, "Failed writing WAV to SAF uri", e)
                ExportResult.Error("Échec de l’exportation du fichier WAV.")
            }
        }
}
