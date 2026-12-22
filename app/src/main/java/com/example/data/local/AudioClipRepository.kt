package com.example.data.local

import android.content.Context
import android.util.Log
import com.example.data.audio.ParsedAudio
import com.example.data.audio.WavAudioUtils
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.ClipSourceKind
import com.example.data.model.DialectRegion
import com.example.data.model.SpeechTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class AudioClipRepository(
    private val context: Context,
    private val dao: AudioClipDao
) {
    private val clipsDir: File by lazy {
        File(context.filesDir, "clips").apply { if (!exists()) mkdirs() }
    }

    val clipsFlow: Flow<List<AudioClipEntity>> = dao.observeAll()

    suspend fun saveGeneratedClip(
        title: String,
        sourceText: String,
        darijaArabic: String,
        darijaArabizi: String,
        voiceId: String,
        dialect: DialectRegion,
        tone: SpeechTone,
        parsedAudio: ParsedAudio,
        sourceKind: ClipSourceKind = ClipSourceKind.AI_TTS,
        category: ClipCategory = ClipCategory.REELS
    ): AudioClipEntity = withContext(Dispatchers.IO) {
        val fileName = "${WavAudioUtils.sanitizeFileName(title)}_${UUID.randomUUID().toString().take(8)}.wav"
        val audioFile = File(clipsDir, fileName)
        audioFile.writeBytes(parsedAudio.wavBytes)

        val entity = AudioClipEntity(
            title = title.trim().ifBlank { "Extrait Daridja" },
            sourceText = sourceText.trim(),
            darijaArabic = darijaArabic.trim(),
            darijaArabizi = darijaArabizi.trim(),
            voiceId = voiceId,
            dialectId = dialect.id,
            toneId = tone.id,
            filePath = audioFile.absolutePath,
            durationMs = parsedAudio.durationMs,
            fileSizeBytes = parsedAudio.wavBytes.size.toLong(),
            sampleRateHz = parsedAudio.sampleRateHz,
            waveformCsv = WavAudioUtils.serializeWaveform(parsedAudio.waveformBars),
            sourceKind = sourceKind.id,
            isFavorite = false,
            category = category.id,
            createdAt = System.currentTimeMillis()
        )
        val id = dao.insert(entity)
        entity.copy(id = id)
    }

    suspend fun renameClip(id: Long, newTitle: String) = withContext(Dispatchers.IO) {
        val clean = newTitle.trim()
        if (clean.isNotEmpty()) {
            dao.updateTitle(id, clean)
        }
    }

    suspend fun setFavorite(id: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        dao.updateFavorite(id, isFavorite)
    }

    suspend fun updateCategory(id: Long, category: ClipCategory) = withContext(Dispatchers.IO) {
        dao.updateCategory(id, category.id)
    }

    suspend fun deleteClip(clip: AudioClipEntity) = withContext(Dispatchers.IO) {
        dao.deleteById(clip.id)
        try {
            val file = File(clip.filePath)
            if (file.exists()) file.delete()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete audio file ${clip.filePath}", e)
        }
    }

    companion object {
        private const val TAG = "AudioClipRepository"
    }
}
