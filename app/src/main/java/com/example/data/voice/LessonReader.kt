package com.example.data.voice

import android.content.Context
import com.example.data.audio.LocalTtsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

data class LessonProgress(
    val done: Int,
    val total: Int,
    val currentText: String,
    val currentRole: VoiceRole?,
    val reused: Int
)

/**
 * Lit une leçon entière phrase par phrase, avec la voix de chaque rôle.
 * Chaque phrase finie est gardée sur le téléphone : si on arrête ou si le Wi-Fi coupe,
 * on relance et seules les phrases manquantes sont refaites.
 */
class LessonReader(
    context: Context,
    private val pcClient: SawtPcClient,
    private val phoneEngine: LocalTtsEngine
) {
    private val cacheDir = File(context.filesDir, "sawt_lecons_cache").apply { mkdirs() }

    suspend fun speakOne(
        line: LessonLine,
        language: LessonLanguage,
        config: RoleVoiceConfig,
        pcAddress: String
    ): ByteArray = when (config.backend) {
        VoiceBackend.PC -> pcClient.speak(pcAddress, line.text, config, stripVowels = line.stripVowels)
        VoiceBackend.PHONE -> phoneEngine.synthesizeWithParams(
            text = line.spokenText,
            localeTags = language.phoneLocales,
            pitch = SawtVoiceDefaults.phonePitch(line.role, config),
            rate = config.speed
        ).wavBytes
    }

    suspend fun read(
        lines: List<LessonLine>,
        language: LessonLanguage,
        backend: VoiceBackend,
        configFor: (VoiceRole) -> RoleVoiceConfig,
        pcAddress: String,
        gapMs: Long,
        onProgress: (LessonProgress) -> Unit
    ): AssembledLesson {
        val spoken = lines.filter { !it.isPause }
        val chunks = mutableMapOf<Int, PcmChunk>()
        var done = 0
        var reused = 0
        for (line in spoken) {
            coroutineContext.ensureActive()
            val config = configFor(line.role).copy(backend = backend)
            val file = File(cacheDir, LessonScript.cacheKey(line, language, config) + ".wav")
            onProgress(LessonProgress(done, spoken.size, line.spokenText, line.role, reused))
            val bytes = if (file.exists() && file.length() > 44) {
                reused++
                withContext(Dispatchers.IO) { file.readBytes() }
            } else {
                val fresh = try {
                    speakOne(line, language, config, pcAddress)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    throw IllegalStateException(
                        "Phrase ${line.number} (${line.role.labelFr}) : ${e.localizedMessage ?: e.javaClass.simpleName}" +
                            if (done > 0) " Les $done phrases déjà faites sont gardées : relance pour continuer." else "",
                        e
                    )
                }
                withContext(Dispatchers.IO) {
                    val tmp = File(file.path + ".part")
                    tmp.writeBytes(fresh)
                    tmp.renameTo(file)
                }
                fresh
            }
            chunks[line.number] = withContext(Dispatchers.Default) { LessonAudioAssembler.decodeWav(bytes) }
            done++
            onProgress(LessonProgress(done, spoken.size, line.spokenText, line.role, reused))
        }
        return withContext(Dispatchers.Default) {
            LessonAudioAssembler.assemble(
                lines.map { it to (if (it.isPause) null else chunks[it.number]) },
                gapMs = gapMs
            )
        }
    }

    fun countCached(lines: List<LessonLine>, language: LessonLanguage, backend: VoiceBackend, configFor: (VoiceRole) -> RoleVoiceConfig): Int =
        lines.count { line ->
            !line.isPause && File(cacheDir, LessonScript.cacheKey(line, language, configFor(line.role).copy(backend = backend)) + ".wav").exists()
        }

    fun clearCache(): Long {
        var freed = 0L
        cacheDir.listFiles()?.forEach { freed += it.length(); it.delete() }
        return freed
    }
}
