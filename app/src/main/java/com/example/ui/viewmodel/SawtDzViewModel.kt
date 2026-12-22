package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.DarijaAiService
import com.example.data.audio.AudioClipPlayer
import com.example.data.audio.AudioExporter
import com.example.data.audio.ExportResult
import com.example.data.audio.PlaybackState
import com.example.data.local.AppDatabase
import com.example.data.local.AudioClipRepository
import com.example.data.model.AudioClipEntity
import com.example.data.model.DarijaCatalog
import com.example.data.model.DarijaVoice
import com.example.data.model.DialectRegion
import com.example.data.model.SpeechTone
import com.example.data.model.StudioPreset
import com.example.ui.state.AppTab
import com.example.ui.state.SawtDzUiState
import com.example.ui.state.StudioPhase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SawtDzViewModel(application: Application) : AndroidViewModel(application) {
    private val aiService = DarijaAiService()
    private val repository = AudioClipRepository(
        context = application.applicationContext,
        dao = AppDatabase.getInstance(application.applicationContext).audioClipDao()
    )
    private val player = AudioClipPlayer()

    private val _uiState = MutableStateFlow(SawtDzUiState())
    val uiState: StateFlow<SawtDzUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = player.state

    init {
        viewModelScope.launch {
            repository.clipsFlow.collect { savedClips ->
                _uiState.update { current ->
                    val refreshedLast = current.lastGeneratedClip?.let { last ->
                        savedClips.firstOrNull { it.id == last.id }
                    }
                    current.copy(
                        clips = savedClips,
                        lastGeneratedClip = refreshedLast
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun toggleTheme() {
        _uiState.update { current ->
            val next = when (current.darkModeOverride) {
                null -> true
                true -> false
                false -> null
            }
            current.copy(darkModeOverride = next)
        }
    }

    fun setDarkTheme(isDark: Boolean) {
        _uiState.update { it.copy(darkModeOverride = isDark) }
    }

    fun onSourceTextChanged(text: String) {
        _uiState.update {
            it.copy(
                sourceText = text,
                phase = if (it.phase is StudioPhase.Error) StudioPhase.Idle else it.phase
            )
        }
    }

    fun onDarijaArabicChanged(text: String) {
        _uiState.update { it.copy(darijaArabic = text) }
    }

    fun onClipTitleChanged(title: String) {
        _uiState.update { it.copy(clipTitle = title) }
    }

    fun clearSourceText() {
        _uiState.update {
            it.copy(
                sourceText = "",
                darijaArabic = "",
                darijaArabizi = "",
                clipTitle = "",
                phase = StudioPhase.Idle
            )
        }
    }

    fun applyPreset(preset: StudioPreset) {
        _uiState.update {
            it.copy(
                sourceText = preset.sourceText,
                clipTitle = preset.label,
                selectedDialect = preset.dialect,
                selectedTone = preset.tone,
                darijaArabic = "",
                darijaArabizi = "",
                phase = StudioPhase.Idle
            )
        }
    }

    fun loadClipIntoStudio(clip: AudioClipEntity) {
        _uiState.update {
            it.copy(
                activeTab = AppTab.STUDIO,
                sourceText = clip.sourceText,
                clipTitle = clip.title,
                darijaArabic = clip.darijaArabic,
                darijaArabizi = clip.darijaArabizi,
                selectedVoice = DarijaCatalog.voiceById(clip.voiceId),
                selectedDialect = DialectRegion.fromId(clip.dialectId),
                selectedTone = SpeechTone.fromId(clip.toneId),
                lastGeneratedClip = clip,
                phase = StudioPhase.Idle
            )
        }
    }

    fun selectVoice(voice: DarijaVoice) {
        _uiState.update { it.copy(selectedVoice = voice) }
    }

    fun selectDialect(dialect: DialectRegion) {
        _uiState.update { it.copy(selectedDialect = dialect) }
    }

    fun selectTone(tone: SpeechTone) {
        _uiState.update { it.copy(selectedTone = tone) }
    }

    fun setVoiceSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showVoiceSheet = visible) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onFilterDialectSelected(dialectId: String?) {
        _uiState.update { it.copy(filterDialectId = dialectId) }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun adaptTextToDarija() {
        val snapshot = _uiState.value
        val input = snapshot.sourceText.trim()
        if (input.isEmpty()) {
            _uiState.update {
                it.copy(phase = StudioPhase.Error("Veuillez saisir un texte avant d’adapter en daridja."))
            }
            return
        }
        if (snapshot.phase is StudioPhase.Adapting || snapshot.phase is StudioPhase.Synthesizing) return

        viewModelScope.launch {
            _uiState.update { it.copy(phase = StudioPhase.Adapting) }
            try {
                val adaptation = aiService.adaptToDarija(
                    inputText = input,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone
                )
                _uiState.update {
                    it.copy(
                        darijaArabic = adaptation.darijaArabic,
                        darijaArabizi = adaptation.darijaArabizi,
                        clipTitle = it.clipTitle.ifBlank { adaptation.suggestedTitle },
                        phase = StudioPhase.Idle,
                        toastMessage = "Texte adapté en daridja (${snapshot.selectedDialect.labelFr})."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Darija adaptation failed", e)
                _uiState.update {
                    it.copy(phase = StudioPhase.Error(aiService.friendlyErrorMessage(e)))
                }
            }
        }
    }

    fun adaptAndGenerateSpeech() {
        val snapshot = _uiState.value
        val input = snapshot.sourceText.trim()
        if (input.isEmpty()) {
            _uiState.update {
                it.copy(phase = StudioPhase.Error("Veuillez saisir un texte avant de lancer la génération."))
            }
            return
        }
        if (snapshot.phase is StudioPhase.Adapting || snapshot.phase is StudioPhase.Synthesizing) return

        viewModelScope.launch {
            try {
                var targetArabic = snapshot.darijaArabic.trim()
                var targetArabizi = snapshot.darijaArabizi.trim()
                var targetTitle = snapshot.clipTitle.trim()

                if (targetArabic.isEmpty()) {
                    _uiState.update { it.copy(phase = StudioPhase.Adapting) }
                    val adaptation = aiService.adaptToDarija(
                        inputText = input,
                        dialect = snapshot.selectedDialect,
                        tone = snapshot.selectedTone
                    )
                    targetArabic = adaptation.darijaArabic
                    targetArabizi = adaptation.darijaArabizi
                    if (targetTitle.isBlank()) targetTitle = adaptation.suggestedTitle
                    _uiState.update {
                        it.copy(
                            darijaArabic = targetArabic,
                            darijaArabizi = targetArabizi,
                            clipTitle = targetTitle
                        )
                    }
                }

                _uiState.update { it.copy(phase = StudioPhase.Synthesizing) }
                val parsedAudio = aiService.synthesizeDarijaSpeech(
                    textToSpeak = targetArabic,
                    voice = snapshot.selectedVoice,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone
                )

                val savedClip = repository.saveGeneratedClip(
                    title = targetTitle.ifBlank { "Extrait ${snapshot.selectedDialect.labelFr}" },
                    sourceText = input,
                    darijaArabic = targetArabic,
                    darijaArabizi = targetArabizi,
                    voiceId = snapshot.selectedVoice.id,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    parsedAudio = parsedAudio
                )

                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Idle,
                        lastGeneratedClip = savedClip,
                        toastMessage = "Extrait audio généré (${snapshot.selectedVoice.displayName})."
                    )
                }
                player.togglePlay(savedClip.id, savedClip.filePath, savedClip.durationMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Adapt + synthesize pipeline failed", e)
                _uiState.update {
                    it.copy(phase = StudioPhase.Error(aiService.friendlyErrorMessage(e)))
                }
            }
        }
    }

    fun generateSpeechDirect() {
        val snapshot = _uiState.value
        val directText = snapshot.darijaArabic.trim().ifBlank { snapshot.sourceText.trim() }
        if (directText.isEmpty()) {
            _uiState.update {
                it.copy(phase = StudioPhase.Error("Veuillez saisir un texte en daridja ou en français."))
            }
            return
        }
        if (snapshot.phase is StudioPhase.Adapting || snapshot.phase is StudioPhase.Synthesizing) return

        viewModelScope.launch {
            _uiState.update { it.copy(phase = StudioPhase.Synthesizing) }
            try {
                val parsedAudio = aiService.synthesizeDarijaSpeech(
                    textToSpeak = directText,
                    voice = snapshot.selectedVoice,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone
                )
                val title = snapshot.clipTitle.trim()
                    .ifBlank { directText.take(28).trim() }
                    .ifBlank { "Extrait Daridja" }

                val savedClip = repository.saveGeneratedClip(
                    title = title,
                    sourceText = snapshot.sourceText.trim().ifBlank { directText },
                    darijaArabic = directText,
                    darijaArabizi = snapshot.darijaArabizi.trim(),
                    voiceId = snapshot.selectedVoice.id,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    parsedAudio = parsedAudio
                )

                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Idle,
                        darijaArabic = directText,
                        clipTitle = title,
                        lastGeneratedClip = savedClip,
                        toastMessage = "Voix générée avec succès !"
                    )
                }
                player.togglePlay(savedClip.id, savedClip.filePath, savedClip.durationMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Direct TTS failed", e)
                _uiState.update {
                    it.copy(phase = StudioPhase.Error(aiService.friendlyErrorMessage(e)))
                }
            }
        }
    }

    fun togglePlayClip(clip: AudioClipEntity) {
        player.togglePlay(clip.id, clip.filePath, clip.durationMs)
    }

    fun seekClip(clip: AudioClipEntity, fraction: Float) {
        player.seekTo(clip.id, fraction)
    }

    fun renameClip(clip: AudioClipEntity, newTitle: String) {
        viewModelScope.launch {
            repository.renameClip(clip.id, newTitle)
            _uiState.update { it.copy(toastMessage = "Titre mis à jour.") }
        }
    }

    fun deleteClip(clip: AudioClipEntity) {
        if (playbackState.value.activeClipId == clip.id) {
            player.stop()
        }
        viewModelScope.launch {
            repository.deleteClip(clip)
            _uiState.update { it.copy(toastMessage = "Extrait supprimé.") }
        }
    }

    fun shareClip(clip: AudioClipEntity) {
        val result = AudioExporter.shareClip(getApplication(), clip)
        if (result is ExportResult.Error) {
            _uiState.update { it.copy(toastMessage = result.message) }
        }
    }

    fun saveClipToMusic(clip: AudioClipEntity) {
        viewModelScope.launch {
            when (val result = AudioExporter.saveToDeviceMusic(getApplication(), clip)) {
                is ExportResult.Success -> _uiState.update { it.copy(toastMessage = result.message) }
                is ExportResult.Error -> _uiState.update { it.copy(toastMessage = result.message) }
            }
        }
    }

    fun exportClipToUri(clip: AudioClipEntity, targetUri: Uri) {
        viewModelScope.launch {
            when (val result = AudioExporter.writeToUri(getApplication(), clip, targetUri)) {
                is ExportResult.Success -> _uiState.update { it.copy(toastMessage = result.message) }
                is ExportResult.Error -> _uiState.update { it.copy(toastMessage = result.message) }
            }
        }
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }

    companion object {
        private const val TAG = "SawtDzViewModel"
    }
}
