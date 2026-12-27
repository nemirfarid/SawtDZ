package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.audio.AudioClipPlayer
import com.example.data.audio.LocalTtsEngine
import com.example.data.audio.ReelSubtitleExporter
import com.example.data.audio.WavAudioUtils
import com.example.data.local.AppDatabase
import com.example.data.local.AudioClipRepository
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.ClipSourceKind
import com.example.data.model.DialectRegion
import com.example.data.model.SpeechTone
import com.example.data.voice.LessonLanguage
import com.example.data.voice.LessonProgress
import com.example.data.voice.LessonReader
import com.example.data.voice.LessonScript
import com.example.data.voice.PcConnection
import com.example.data.voice.RoleVoiceConfig
import com.example.data.voice.SawtPcClient
import com.example.data.voice.SawtVoiceSettingsStore
import com.example.data.voice.VoiceBackend
import com.example.data.voice.VoiceRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class SawtVoixUiState(
    val pcAddress: String = "",
    val connection: PcConnection = PcConnection.Unknown,
    val language: LessonLanguage = LessonLanguage.ARABIC,
    val backend: VoiceBackend = VoiceBackend.PC,
    val roleConfigs: Map<VoiceRole, RoleVoiceConfig> = emptyMap(),
    val lessonTitle: String = "",
    val lessonText: String = "",
    val gapMs: Long = 700L,
    val fastMode: Boolean = false,
    val parseWarnings: List<String> = emptyList(),
    val sentenceCount: Int = 0,
    val cachedCount: Int = 0,
    val isReading: Boolean = false,
    val progress: LessonProgress? = null,
    val testingRole: VoiceRole? = null,
    val errorMessage: String? = null,
    val resultClip: AudioClipEntity? = null,
    val resultSrt: File? = null,
    val toast: String? = null
)

/**
 * Voix SawtDZ : connexion au moteur du PC, choix des voix par rôle (maîtresse, Amine, Salma,
 * narrateur) pour chaque langue, et lecture d'une leçon entière.
 */
class SawtVoixViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SawtVoiceSettingsStore(application)
    private val pcClient = SawtPcClient()
    private val phoneEngine = LocalTtsEngine(application.applicationContext)
    private val reader = LessonReader(application, pcClient, phoneEngine)
    private val repository = AudioClipRepository(
        context = application.applicationContext,
        dao = AppDatabase.getInstance(application.applicationContext).audioClipDao()
    )
    private val player = AudioClipPlayer()
    private var readJob: Job? = null

    private val _state = MutableStateFlow(
        SawtVoixUiState(
            pcAddress = store.pcAddress,
            language = store.lessonLanguage,
            backend = store.lessonBackend,
            lessonTitle = store.lessonTitle,
            lessonText = store.lessonText,
            gapMs = store.gapMs,
            fastMode = store.fastMode
        )
    )
    val state: StateFlow<SawtVoixUiState> = _state.asStateFlow()
    val playbackState = player.state

    init {
        refreshRoles()
        refreshScriptInfo()
        if (store.pcAddress.isNotBlank()) checkConnection()
    }

    private fun refreshRoles() {
        val lang = _state.value.language
        _state.update { s -> s.copy(roleConfigs = VoiceRole.entries.associateWith { store.roleConfig(lang, it) }) }
    }

    private fun refreshScriptInfo() {
        val s = _state.value
        val parsed = LessonScript.parse(s.lessonText)
        val cached = runCatching {
            reader.countCached(parsed.lines, s.language, s.backend) { role -> store.roleConfig(s.language, role).copy(fast = s.fastMode) }
        }.getOrDefault(0)
        _state.update {
            it.copy(parseWarnings = parsed.warnings.take(5), sentenceCount = parsed.spokenLines.size, cachedCount = cached)
        }
    }

    fun onAddressChanged(value: String) {
        store.pcAddress = value
        _state.update { it.copy(pcAddress = value, connection = PcConnection.Unknown) }
    }

    fun checkConnection() {
        val address = _state.value.pcAddress
        if (address.isBlank()) {
            _state.update { it.copy(connection = PcConnection.Failed("Écris l'adresse affichée dans la fenêtre de SawtDZ PC.")) }
            return
        }
        _state.update { it.copy(connection = PcConnection.Checking) }
        viewModelScope.launch {
            val result = runCatching { pcClient.fetchState(address) }
            _state.update {
                it.copy(
                    connection = result.fold(
                        onSuccess = { st -> PcConnection.Connected(st) },
                        onFailure = { e -> PcConnection.Failed(e.localizedMessage ?: "Connexion impossible (${e.javaClass.simpleName}).") }
                    )
                )
            }
        }
    }

    fun selectLanguage(language: LessonLanguage) {
        store.lessonLanguage = language
        _state.update { it.copy(language = language) }
        refreshRoles()
        refreshScriptInfo()
    }

    fun selectBackend(backend: VoiceBackend) {
        store.lessonBackend = backend
        _state.update { it.copy(backend = backend) }
        refreshScriptInfo()
    }

    fun updateRole(role: VoiceRole, config: RoleVoiceConfig) {
        store.saveRoleConfig(_state.value.language, role, config)
        refreshRoles()
        refreshScriptInfo()
    }

    fun resetRole(role: VoiceRole) {
        store.resetRoleConfig(_state.value.language, role)
        refreshRoles()
        refreshScriptInfo()
    }

    fun onTitleChanged(value: String) {
        store.lessonTitle = value
        _state.update { it.copy(lessonTitle = value) }
    }

    fun onLessonTextChanged(value: String) {
        store.lessonText = value
        _state.update { it.copy(lessonText = value) }
        refreshScriptInfo()
    }

    fun setFastMode(enabled: Boolean) {
        store.fastMode = enabled
        _state.update { it.copy(fastMode = enabled) }
        refreshScriptInfo()
    }

    fun onGapChanged(ms: Long) {
        store.gapMs = ms
        _state.update { it.copy(gapMs = store.gapMs) }
    }

    /** Charge un exemple de leçon livré avec l'appli (dossier assets/lecons). */
    fun loadExample(assetName: String, title: String, language: LessonLanguage) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().assets.open("lecons/$assetName").bufferedReader(Charsets.UTF_8).readText()
                }.getOrNull()
            }
            if (text == null) {
                _state.update { it.copy(toast = "Exemple introuvable.") }
                return@launch
            }
            selectLanguage(language)
            onTitleChanged(title)
            onLessonTextChanged(text)
        }
    }

    /** Fait dire une phrase d'essai à un rôle, pour écouter la voix avant la leçon. */
    fun testRole(role: VoiceRole) {
        val s = _state.value
        if (s.testingRole != null || s.isReading) return
        val sample = when (s.language) {
            LessonLanguage.ARABIC -> when (role) {
                VoiceRole.AMINE -> "أَنا أَمين، وَأُحِبُّ المَدْرَسَة."
                VoiceRole.SALMA -> "أَنا سَلْمى، هَيّا نَلْعَب!"
                else -> "وَهذا هُوَ العَلَمُ الوَطَنِيّ. قُلْ مَعي: العَلَم."
            }
            LessonLanguage.FRENCH -> when (role) {
                VoiceRole.AMINE -> "Moi, c'est Amine, et j'adore l'école !"
                VoiceRole.SALMA -> "Moi, c'est Salma. On joue ensemble ?"
                else -> "Voici le drapeau national. Répète avec moi : le drapeau."
            }
            LessonLanguage.ENGLISH -> when (role) {
                VoiceRole.AMINE -> "Hi, I'm Amine, and I love school!"
                VoiceRole.SALMA -> "Hello, I'm Salma. Let's play together!"
                else -> "This is the national flag. Say it with me: the flag."
            }
            LessonLanguage.DARIJA -> "صحيت بزاف! جربو بيوتيزي، ساهلة وما تكلفكمش."
        }
        val config = (s.roleConfigs[role] ?: store.roleConfig(s.language, role)).copy(backend = s.backend, fast = s.fastMode)
        _state.update { it.copy(testingRole = role, errorMessage = null) }
        viewModelScope.launch {
            try {
                val bytes = reader.speakOne(
                    com.example.data.voice.LessonLine(1, role, sample),
                    s.language,
                    config,
                    s.pcAddress
                )
                val file = withContext(Dispatchers.IO) {
                    File(getApplication<Application>().cacheDir, "sawt_essai_${role.id}.wav").apply { writeBytes(bytes) }
                }
                val parsed = WavAudioUtils.normalizeToWav(bytes, "audio/wav")
                player.stop()
                player.togglePlay(-1000L - role.ordinal, file.absolutePath, parsed.durationMs)
                _state.update { it.copy(testingRole = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Essai de voix", e)
                _state.update { it.copy(testingRole = null, errorMessage = e.localizedMessage ?: "Essai impossible (${e.javaClass.simpleName}).") }
            }
        }
    }

    fun readLesson() {
        val s = _state.value
        if (s.isReading) return
        val parsed = LessonScript.parse(s.lessonText)
        if (parsed.spokenLines.isEmpty()) {
            _state.update { it.copy(errorMessage = "Colle d'abord le texte de la leçon (une phrase par ligne).") }
            return
        }
        if (s.backend == VoiceBackend.PC && s.pcAddress.isBlank()) {
            _state.update { it.copy(errorMessage = "Écris d'abord l'adresse du PC, ou choisis « Téléphone ».") }
            return
        }
        _state.update { it.copy(isReading = true, errorMessage = null, resultClip = null, resultSrt = null, progress = null) }
        readJob = viewModelScope.launch {
            try {
                val assembled = reader.read(
                    lines = parsed.lines,
                    language = s.language,
                    backend = s.backend,
                    configFor = { role -> store.roleConfig(s.language, role).copy(fast = s.fastMode) },
                    pcAddress = s.pcAddress,
                    gapMs = s.gapMs,
                    onProgress = { p -> _state.update { it.copy(progress = p) } }
                )
                val title = s.lessonTitle.trim().ifBlank { "Leçon ${s.language.labelFr}" }
                val parsedAudio = WavAudioUtils.normalizeToWav(assembled.wavBytes, "audio/wav")
                val clip = repository.saveGeneratedClip(
                    title = title,
                    sourceText = s.lessonText.take(20_000),
                    darijaArabic = assembled.segments.joinToString("\n") { it.text }.take(20_000),
                    darijaArabizi = "",
                    voiceId = "sawt_${s.language.id}",
                    dialect = DialectRegion.STANDARD_DZ,
                    tone = SpeechTone.NATURAL,
                    parsedAudio = parsedAudio,
                    sourceKind = if (s.backend == VoiceBackend.PC) ClipSourceKind.PC_TTS else ClipSourceKind.LOCAL_TTS,
                    category = ClipCategory.LESSONS
                )
                val srt = withContext(Dispatchers.IO) {
                    val dir = File(getApplication<Application>().filesDir, "clips").apply { mkdirs() }
                    File(dir, "${WavAudioUtils.sanitizeFileName(title)}.srt").apply {
                        writeText(ReelSubtitleExporter.buildSrtContent(assembled.segments), Charsets.UTF_8)
                    }
                }
                _state.update {
                    it.copy(
                        isReading = false,
                        resultClip = clip,
                        resultSrt = srt,
                        toast = "Leçon prête : ${WavAudioUtils.formatDuration(assembled.durationMs)}, rangée dans la Bibliothèque (Leçons)."
                    )
                }
                refreshScriptInfo()
            } catch (e: CancellationException) {
                _state.update { it.copy(isReading = false, toast = "Lecture arrêtée. Les phrases déjà faites sont gardées.") }
                refreshScriptInfo()
            } catch (e: Exception) {
                Log.e(TAG, "Lecture de la leçon", e)
                _state.update { it.copy(isReading = false, errorMessage = e.localizedMessage ?: "La lecture a échoué (${e.javaClass.simpleName}).") }
                refreshScriptInfo()
            }
        }
    }

    fun cancelReading() {
        readJob?.cancel()
    }

    fun togglePlayResult() {
        val clip = _state.value.resultClip ?: return
        player.togglePlay(clip.id, clip.filePath, clip.durationMs)
    }

    fun shareSrt() {
        val file = _state.value.resultSrt ?: return
        val ctx = getApplication<Application>()
        runCatching {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = ReelSubtitleExporter.MIME_SRT
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send, "Sous-titres de la leçon").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { e -> _state.update { it.copy(errorMessage = "Partage impossible : ${e.localizedMessage}") } }
    }

    fun clearCache() {
        val freed = reader.clearCache()
        _state.update { it.copy(toast = "Phrases gardées effacées (${WavAudioUtils.formatFileSize(freed)}).") }
        refreshScriptInfo()
    }

    fun consumeToast() = _state.update { it.copy(toast = null) }
    fun dismissError() = _state.update { it.copy(errorMessage = null) }

    override fun onCleared() {
        player.release()
        phoneEngine.release()
        super.onCleared()
    }

    companion object {
        private const val TAG = "SawtVoix"
    }
}
