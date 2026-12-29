package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.DarijaAiService
import com.example.data.ai.HookAssistantAiService
import com.example.data.ai.SceneImageAiService
import com.example.data.ai.ViralTrendAiService
import com.example.data.audio.AudioClipPlayer
import com.example.data.audio.AudioExporter
import com.example.data.audio.AudioTrimmerProcessor
import com.example.data.audio.ExportResult
import com.example.data.audio.LocalAudioDecoder
import com.example.data.audio.LocalTtsEngine
import com.example.data.audio.LocalVoiceRecorder
import com.example.data.audio.M4aAudioEncoder
import com.example.data.audio.MusicSyncEngine
import com.example.data.audio.PlaybackState
import com.example.data.audio.RecordingState
import com.example.data.audio.ReelCoverExporter
import com.example.data.audio.ReelSubtitleExporter
import com.example.data.audio.ReelVideoRenderer
import com.example.data.audio.SilenceCutPreset
import com.example.data.audio.SoundDesignMixer
import com.example.data.audio.TrendingAudioPick
import com.example.data.audio.VideoExporter
import com.example.data.audio.WavAudioUtils
import com.example.data.local.AppDatabase
import com.example.data.local.AudioClipRepository
import com.example.data.local.CreatorProfile
import com.example.data.local.CreatorProfileStore
import com.example.data.local.PublishChecklistStore
import com.example.data.local.PublishReminderPreset
import com.example.data.local.PublishReminderScheduler
import com.example.data.local.PublishReminderTimeCalculator
import com.example.data.local.ReelPerformanceEntry
import com.example.data.local.ReelPerformanceStore
import com.example.data.local.SavedWeeklyPlanState
import com.example.data.local.ScheduledPublishReminder
import com.example.data.local.SoundFavoritesStore
import com.example.data.local.VideoProjectDraft
import com.example.data.local.VideoProjectDraftStore
import com.example.data.local.VideoStylePresetStore
import com.example.data.local.WeeklyPlanStore
import com.example.data.local.WeeklyStreakCalculator
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.ClipSourceKind
import com.example.data.model.DarijaCatalog
import com.example.data.model.DarijaVoice
import com.example.data.model.DeliveryPace
import com.example.data.model.DialectRegion
import com.example.data.model.DialogueAudioStitcher
import com.example.data.model.DialogueLine
import com.example.data.model.DialogueSpeaker
import com.example.data.model.ExportFormat
import com.example.data.model.ExpressPipelineState
import com.example.data.model.HookAngle
import com.example.data.model.HookAssistantPhase
import com.example.data.model.HookGoal
import com.example.data.model.HookPlatform
import com.example.data.model.ImportedClipPlanner
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelDuration
import com.example.data.model.ReelFullScriptKit
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelPhotoPackCatalog
import com.example.data.model.ReelVideoOptions
import com.example.data.model.ReelVisualTheme
import com.example.data.model.SavedHookEntity
import com.example.data.model.SavedVideoItem
import com.example.data.model.SeriesEpisode
import com.example.data.model.SlideTransitionStyle
import com.example.data.model.SmartViralHook
import com.example.data.model.SpeechTone
import com.example.data.model.StudioPreset
import com.example.data.model.ViralFormatBlueprint
import com.example.data.model.ViralHook
import com.example.data.model.ViralHookLibrary
import com.example.data.model.VocalEffect
import com.example.data.model.VoiceEngineMode
import com.example.data.model.VoiceGender
import com.example.data.model.WeeklyReelPlanItem
import com.example.ui.state.AppTab
import com.example.ui.state.SawtDzUiState
import com.example.ui.state.StudioPhase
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

class SawtDzViewModel(application: Application) : AndroidViewModel(application) {
    private val cloudKeys = com.example.data.voice.CloudVoiceKeysStore(application.applicationContext)
    private val natiqClient = com.example.data.ai.NatiqClient(application.applicationContext)
    private val aiService = DarijaAiService { cloudKeys.geminiKey }
    private val hookAssistantService = HookAssistantAiService()
    private val sceneImageService = SceneImageAiService()
    private val viralTrendService = ViralTrendAiService()
    private val localTtsEngine = LocalTtsEngine(application.applicationContext)
    private val sawtPcClient = com.example.data.voice.SawtPcClient()
    private val sawtVoiceStore = com.example.data.voice.SawtVoiceSettingsStore(application.applicationContext)
    private val voiceRecorder = LocalVoiceRecorder()
    private val database = AppDatabase.getInstance(application.applicationContext)
    private val creatorProfileStore = CreatorProfileStore(application.applicationContext)
    private val publishChecklistStore = PublishChecklistStore(application.applicationContext)
    private val weeklyPlanStore = WeeklyPlanStore(application.applicationContext)
    private val soundFavoritesStore = SoundFavoritesStore(application.applicationContext)
    private val stylePresetStore = VideoStylePresetStore(application.applicationContext)
    private val projectDraftStore = VideoProjectDraftStore(application.applicationContext)
    private val reelPerformanceStore = ReelPerformanceStore(application.applicationContext)
    private val repository = AudioClipRepository(
        context = application.applicationContext,
        dao = database.audioClipDao()
    )
    private val savedHookDao = database.savedHookDao()
    private val player = AudioClipPlayer()

    private val initialProfile = creatorProfileStore.load()
    private val initialChecklist = publishChecklistStore.load()
    private val initialWeeklyState = weeklyPlanStore.load()
    private val initialFavoriteTracks = soundFavoritesStore.loadFavoriteIds()
    private val initialStylePresets = stylePresetStore.loadAll()
    private val initialProjectDrafts = projectDraftStore.loadAll()
    private val initialReelPerformance = reelPerformanceStore.loadEntries()
    private val _uiState = MutableStateFlow(
        SawtDzUiState(
            creatorProfile = initialProfile,
            publishChecklist = initialChecklist,
            selectedVoice = DarijaCatalog.voiceById(initialProfile.defaultVoiceId),
            selectedReelDuration = initialProfile.defaultDuration,
            weeklyPlan = initialWeeklyState.items,
            weeklyStreakCount = initialWeeklyState.streakCount,
            favoriteTrackIds = initialFavoriteTracks,
            stylePresets = initialStylePresets,
            projectDrafts = initialProjectDrafts,
            reelPerformanceEntries = initialReelPerformance
        )
    )
    val uiState: StateFlow<SawtDzUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = player.state
    val recordingState: StateFlow<RecordingState> = voiceRecorder.state

    private var videoRenderJob: Job? = null
    private var expressJob: Job? = null

    init {
        refreshSavedVideos()
        viewModelScope.launch {
            repository.clipsFlow.collect { savedClips ->
                _uiState.update { current ->
                    val refreshedLast = current.lastGeneratedClip?.let { last ->
                        savedClips.firstOrNull { it.id == last.id }
                    }
                    val refreshedRecorded = current.lastRecordedClip?.let { rec ->
                        savedClips.firstOrNull { it.id == rec.id }
                    }
                    val resolvedReelId = current.reelSelectedClipId?.takeIf { id ->
                        savedClips.any { it.id == id }
                    } ?: savedClips.firstOrNull()?.id
                    current.copy(
                        clips = savedClips,
                        lastGeneratedClip = refreshedLast,
                        lastRecordedClip = refreshedRecorded,
                        reelSelectedClipId = resolvedReelId
                    )
                }
            }
        }
        viewModelScope.launch {
            savedHookDao.observeAll().collect { hooks ->
                _uiState.update { it.copy(savedHooks = hooks) }
            }
        }
    }

    private fun refreshSavedVideos() {
        val list = VideoExporter.listSavedVideos(getApplication())
        _uiState.update { it.copy(savedVideos = list) }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setDarkTheme(isDark: Boolean) {
        _uiState.update { it.copy(darkModeOverride = isDark) }
    }

    fun selectEngineMode(mode: VoiceEngineMode) {
        _uiState.update {
            it.copy(
                engineMode = mode,
                phase = if (it.phase is StudioPhase.Error) StudioPhase.Idle else it.phase
            )
        }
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

    fun appendExpressiveTag(tag: String) {
        _uiState.update { current ->
            if (current.darijaArabic.isNotBlank()) {
                current.copy(darijaArabic = "${current.darijaArabic.trimEnd()}$tag")
            } else {
                current.copy(sourceText = "${current.sourceText.trimEnd()}$tag")
            }
        }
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
                selectedCategory = when (preset.id) {
                    "promo" -> ClipCategory.PROMO
                    "story_dz" -> ClipCategory.STORY
                    "oran_hello" -> ClipCategory.MESSAGE
                    else -> ClipCategory.REELS
                },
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
                selectedCategory = ClipCategory.fromId(clip.category),
                lastGeneratedClip = clip,
                phase = StudioPhase.Idle
            )
        }
    }

    fun selectVoice(voice: DarijaVoice) {
        _uiState.update { it.copy(selectedVoice = voice) }
    }

    fun selectVoiceGender(gender: VoiceGender) {
        _uiState.update { current ->
            if (current.selectedVoice.gender == gender) {
                current
            } else {
                val matching = DarijaCatalog.voices.firstOrNull { it.gender == gender }
                    ?: current.selectedVoice
                current.copy(selectedVoice = matching)
            }
        }
    }

    fun selectDialect(dialect: DialectRegion) {
        _uiState.update { it.copy(selectedDialect = dialect) }
    }

    fun selectTone(tone: SpeechTone) {
        _uiState.update { it.copy(selectedTone = tone) }
    }

    fun selectPace(pace: DeliveryPace) {
        _uiState.update { it.copy(selectedPace = pace) }
    }

    fun selectCategory(category: ClipCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun selectVocalCategory(category: ClipCategory) {
        _uiState.update { it.copy(vocalCategory = category) }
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

    fun onFilterCategorySelected(categoryId: String?) {
        _uiState.update { it.copy(filterCategoryId = categoryId) }
    }

    fun toggleFavoritesFilter() {
        _uiState.update { it.copy(filterFavoritesOnly = !it.filterFavoritesOnly) }
    }

    fun onVocalTitleChanged(title: String) {
        _uiState.update { it.copy(vocalTitle = title) }
    }

    fun onVocalNoteChanged(note: String) {
        _uiState.update { it.copy(vocalNote = note) }
    }

    fun selectVocalEffect(effect: VocalEffect) {
        _uiState.update { it.copy(selectedVocalEffect = effect) }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun startVocalRecording() {
        player.stop()
        val started = voiceRecorder.startRecording()
        if (!started) {
            val err = voiceRecorder.state.value.errorMessage
            if (!err.isNullOrBlank()) {
                _uiState.update { it.copy(toastMessage = err) }
            }
        }
    }

    fun cancelVocalRecording() {
        voiceRecorder.cancelRecording()
        _uiState.update { it.copy(toastMessage = "Enregistrement annulé.") }
    }

    fun stopAndSaveVocalRecording() {
        if (!voiceRecorder.state.value.isRecording || _uiState.value.isSavingVocal) return
        val snapshot = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingVocal = true) }
            try {
                val parsed = voiceRecorder.stopAndBuildAudio(snapshot.selectedVocalEffect)
                if (parsed == null) {
                    _uiState.update {
                        it.copy(
                            isSavingVocal = false,
                            toastMessage = "Enregistrement trop court. Maintenez au moins une seconde."
                        )
                    }
                    return@launch
                }

                val defaultTitle = "Vocal ${snapshot.selectedDialect.labelFr}"
                val title = snapshot.vocalTitle.trim().ifBlank { defaultTitle }
                val savedClip = repository.saveGeneratedClip(
                    title = title,
                    sourceText = snapshot.vocalNote.trim().ifBlank { "Enregistré au microphone" },
                    darijaArabic = snapshot.vocalNote.trim(),
                    darijaArabizi = "",
                    voiceId = snapshot.selectedVoice.id,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    parsedAudio = parsed,
                    sourceKind = ClipSourceKind.MIC_RECORDING,
                    category = snapshot.vocalCategory
                )

                _uiState.update {
                    it.copy(
                        isSavingVocal = false,
                        lastRecordedClip = savedClip,
                        lastGeneratedClip = savedClip,
                        vocalTitle = "",
                        toastMessage = "Vocal sauvegardé dans ${snapshot.vocalCategory.labelFr} !"
                    )
                }
                player.togglePlay(savedClip.id, savedClip.filePath, savedClip.durationMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save recorded vocal", e)
                _uiState.update {
                    it.copy(
                        isSavingVocal = false,
                        toastMessage = "Impossible d’enregistrer ce vocal."
                    )
                }
            }
        }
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
                    tone = snapshot.selectedTone,
                    pace = snapshot.selectedPace
                )
                _uiState.update {
                    it.copy(
                        darijaArabic = adaptation.darijaArabic,
                        darijaArabizi = adaptation.darijaArabizi,
                        clipTitle = it.clipTitle.ifBlank { adaptation.suggestedTitle },
                        phase = StudioPhase.Idle,
                        toastMessage = "Script adapté (${snapshot.selectedDialect.labelFr} · ${snapshot.selectedPace.labelFr})."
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
        if (snapshot.engineMode == VoiceEngineMode.LOCAL_DEVICE) {
            generateSpeechLocal()
            return
        }
        if (snapshot.engineMode == VoiceEngineMode.NATIQ) {
            generateSpeechNatiq()
            return
        }
        if (snapshot.engineMode == VoiceEngineMode.PC_SAWT) {
            generateSpeechPc()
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
                        tone = snapshot.selectedTone,
                        pace = snapshot.selectedPace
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
                    tone = snapshot.selectedTone,
                    pace = snapshot.selectedPace
                )

                val savedClip = repository.saveGeneratedClip(
                    title = targetTitle.ifBlank { "Extrait ${snapshot.selectedDialect.labelFr}" },
                    sourceText = input,
                    darijaArabic = targetArabic,
                    darijaArabizi = targetArabizi,
                    voiceId = snapshot.selectedVoice.id,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    parsedAudio = parsedAudio,
                    sourceKind = ClipSourceKind.AI_TTS,
                    category = snapshot.selectedCategory
                )

                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Idle,
                        lastGeneratedClip = savedClip,
                        toastMessage = "Extrait généré (${snapshot.selectedVoice.displayName} · ${snapshot.selectedCategory.labelFr})."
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
        if (snapshot.engineMode == VoiceEngineMode.LOCAL_DEVICE) {
            generateSpeechLocal()
            return
        }
        if (snapshot.engineMode == VoiceEngineMode.NATIQ) {
            generateSpeechNatiq()
            return
        }
        if (snapshot.engineMode == VoiceEngineMode.PC_SAWT) {
            generateSpeechPc()
            return
        }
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
                    tone = snapshot.selectedTone,
                    pace = snapshot.selectedPace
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
                    parsedAudio = parsedAudio,
                    sourceKind = ClipSourceKind.AI_TTS,
                    category = snapshot.selectedCategory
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

    /** Voix darija HD fabriquée par SawtDZ PC (KasbahTTS) sur l'ordinateur, en Wi-Fi. */
    private fun generateSpeechPc() {
        val snapshot = _uiState.value
        val textToSpeak = snapshot.darijaArabic.trim().ifBlank { snapshot.sourceText.trim() }
        if (textToSpeak.isEmpty()) {
            _uiState.update { it.copy(phase = StudioPhase.Error("Écris d'abord le texte darija (en lettres arabes).")) }
            return
        }
        val address = sawtVoiceStore.pcAddress
        if (address.isBlank()) {
            _uiState.update {
                it.copy(phase = StudioPhase.Error("Écris d'abord l'adresse du PC : bouton « Voix SawtDZ » en haut du Studio."))
            }
            return
        }
        if (snapshot.phase is StudioPhase.Adapting || snapshot.phase is StudioPhase.Synthesizing) return
        val config = sawtVoiceStore.roleConfig(
            com.example.data.voice.LessonLanguage.DARIJA,
            com.example.data.voice.VoiceRole.MAITRESSE
        ).let { base -> base.copy(speed = (base.speed * snapshot.selectedPace.localRateMultiplier).coerceIn(0.7f, 1.4f)) }
        viewModelScope.launch {
            _uiState.update { it.copy(phase = StudioPhase.Synthesizing) }
            try {
                val bytes = sawtPcClient.speak(address, textToSpeak, config)
                val parsedAudio = WavAudioUtils.normalizeToWav(bytes, "audio/wav")
                val title = snapshot.clipTitle.trim()
                    .ifBlank { textToSpeak.take(28).trim() }
                    .ifBlank { "Voix darija PC" }
                val savedClip = repository.saveGeneratedClip(
                    title = title,
                    sourceText = snapshot.sourceText.trim().ifBlank { textToSpeak },
                    darijaArabic = textToSpeak,
                    darijaArabizi = snapshot.darijaArabizi.trim(),
                    voiceId = "pc:${config.pcVoiceId}",
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    parsedAudio = parsedAudio,
                    sourceKind = ClipSourceKind.PC_TTS,
                    category = snapshot.selectedCategory
                )
                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Idle,
                        clipTitle = title,
                        lastGeneratedClip = savedClip,
                        toastMessage = "Voix darija fabriquée par le PC !"
                    )
                }
                player.togglePlay(savedClip.id, savedClip.filePath, savedClip.durationMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PC TTS failed", e)
                _uiState.update {
                    it.copy(phase = StudioPhase.Error(e.localizedMessage ?: "Le PC n'a pas pu fabriquer la voix."))
                }
            }
        }
    }

    /** Voix darija native via Natiq Studio : la voix Natiq suit le genre de la voix choisie dans SawtDZ. */
    private suspend fun synthesizeWithNatiq(
        text: String,
        voice: com.example.data.model.DarijaVoice,
        pace: DeliveryPace
    ): com.example.data.audio.ParsedAudio {
        val key = cloudKeys.natiqKey
        if (key.isBlank()) {
            throw com.example.data.ai.NatiqException(
                "Ajoute d'abord ta clé Natiq : bouton « Clés des voix » dans le Studio."
            )
        }
        val natiqVoice = if (voice.gender == com.example.data.model.VoiceGender.MALE) {
            cloudKeys.natiqMaleVoice
        } else {
            cloudKeys.natiqFemaleVoice
        }
        val speed = when (pace) {
            DeliveryPace.RELAXED -> "slow"
            DeliveryPace.NORMAL -> "normal"
            DeliveryPace.FAST_REEL -> "normal"
        }
        return natiqClient.synthesize(
            apiKey = key,
            text = text,
            voiceId = natiqVoice,
            purpose = cloudKeys.natiqPurpose,
            speed = speed,
            onTokens = { cloudKeys.natiqTokensLeft = it }
        )
    }

    private fun generateSpeechNatiq() {
        val snapshot = _uiState.value
        val textToSpeak = snapshot.darijaArabic.trim().ifBlank { snapshot.sourceText.trim() }
        if (textToSpeak.isEmpty()) {
            _uiState.update { it.copy(phase = StudioPhase.Error("Écris d'abord le texte darija.")) }
            return
        }
        if (snapshot.phase is StudioPhase.Adapting || snapshot.phase is StudioPhase.Synthesizing) return
        viewModelScope.launch {
            _uiState.update { it.copy(phase = StudioPhase.Synthesizing) }
            try {
                val parsedAudio = synthesizeWithNatiq(textToSpeak, snapshot.selectedVoice, snapshot.selectedPace)
                val title = snapshot.clipTitle.trim()
                    .ifBlank { textToSpeak.take(28).trim() }
                    .ifBlank { "Voix darija" }
                val savedClip = repository.saveGeneratedClip(
                    title = title,
                    sourceText = snapshot.sourceText.trim().ifBlank { textToSpeak },
                    darijaArabic = textToSpeak,
                    darijaArabizi = snapshot.darijaArabizi.trim(),
                    voiceId = snapshot.selectedVoice.id,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    parsedAudio = parsedAudio,
                    sourceKind = ClipSourceKind.AI_TTS,
                    category = snapshot.selectedCategory
                )
                val tokens = cloudKeys.natiqTokensLeft
                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Idle,
                        clipTitle = title,
                        lastGeneratedClip = savedClip,
                        toastMessage = "Voix darija prête" + if (tokens >= 0) " ($tokens jetons Natiq restants)." else "."
                    )
                }
                player.togglePlay(savedClip.id, savedClip.filePath, savedClip.durationMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Natiq TTS failed", e)
                _uiState.update { it.copy(phase = StudioPhase.Error(aiService.friendlyErrorMessage(e))) }
            }
        }
    }

    private fun generateSpeechLocal() {
        val snapshot = _uiState.value
        val textToSpeak = snapshot.darijaArabic.trim().ifBlank { snapshot.sourceText.trim() }
        if (textToSpeak.isEmpty()) {
            _uiState.update {
                it.copy(phase = StudioPhase.Error("Veuillez saisir un texte à lire hors-ligne."))
            }
            return
        }
        if (snapshot.phase is StudioPhase.Adapting || snapshot.phase is StudioPhase.Synthesizing) return

        val containsArabic = textToSpeak.any { ch -> ch in '\u0600'..'\u06FF' }
        viewModelScope.launch {
            _uiState.update { it.copy(phase = StudioPhase.Synthesizing) }
            try {
                val (parsedAudio, usedLang) = localTtsEngine.synthesizeToWav(
                    text = textToSpeak,
                    voice = snapshot.selectedVoice,
                    tone = snapshot.selectedTone,
                    pace = snapshot.selectedPace,
                    preferArabic = containsArabic
                )
                val title = snapshot.clipTitle.trim()
                    .ifBlank { textToSpeak.take(28).trim() }
                    .ifBlank { "Extrait Hors-ligne" }

                val savedClip = repository.saveGeneratedClip(
                    title = title,
                    sourceText = snapshot.sourceText.trim().ifBlank { textToSpeak },
                    darijaArabic = if (containsArabic) textToSpeak else snapshot.darijaArabic.trim(),
                    darijaArabizi = snapshot.darijaArabizi.trim(),
                    voiceId = snapshot.selectedVoice.id,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    parsedAudio = parsedAudio,
                    sourceKind = ClipSourceKind.LOCAL_TTS,
                    category = snapshot.selectedCategory
                )

                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Idle,
                        clipTitle = title,
                        lastGeneratedClip = savedClip,
                        toastMessage = "Audio généré hors-ligne ($usedLang) !"
                    )
                }
                player.togglePlay(savedClip.id, savedClip.filePath, savedClip.durationMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Local TTS failed", e)
                _uiState.update {
                    it.copy(
                        phase = StudioPhase.Error(
                            e.localizedMessage ?: "Échec de la synthèse hors-ligne sur le téléphone."
                        )
                    )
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

    fun skipActiveClip(deltaMs: Long) {
        player.skipBy(deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
    }

    fun stopPlayback() {
        player.stop()
    }

    fun toggleFavorite(clip: AudioClipEntity) {
        viewModelScope.launch {
            val next = !clip.isFavorite
            repository.setFavorite(clip.id, next)
            _uiState.update {
                it.copy(
                    toastMessage = if (next) "Ajouté aux favoris." else "Retiré des favoris."
                )
            }
        }
    }

    fun moveClipToCategory(clip: AudioClipEntity, category: ClipCategory) {
        viewModelScope.launch {
            repository.updateCategory(clip.id, category)
            _uiState.update { it.copy(toastMessage = "Déplacé vers ${category.labelFr}.") }
        }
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

    fun shareClip(clip: AudioClipEntity, format: ExportFormat = ExportFormat.M4A) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                when (val result = AudioExporter.shareClip(getApplication(), clip, format)) {
                    is ExportResult.Success -> _uiState.update { it.copy(toastMessage = result.message) }
                    is ExportResult.Error -> _uiState.update { it.copy(toastMessage = result.message) }
                }
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun saveClipToMusic(clip: AudioClipEntity, format: ExportFormat = ExportFormat.M4A) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                when (val result = AudioExporter.saveToDeviceMusic(getApplication(), clip, format)) {
                    is ExportResult.Success -> _uiState.update { it.copy(toastMessage = result.message) }
                    is ExportResult.Error -> _uiState.update { it.copy(toastMessage = result.message) }
                }
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun exportClipToUri(clip: AudioClipEntity, targetUri: Uri, format: ExportFormat = ExportFormat.M4A) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                when (val result = AudioExporter.writeToUri(getApplication(), clip, targetUri, format)) {
                    is ExportResult.Success -> _uiState.update { it.copy(toastMessage = result.message) }
                    is ExportResult.Error -> _uiState.update { it.copy(toastMessage = result.message) }
                }
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun openReelCreator(clip: AudioClipEntity) {
        videoRenderJob?.cancel()
        videoRenderJob = null
        _uiState.update {
            it.copy(
                activeTab = AppTab.VIDEO,
                reelSelectedClipId = clip.id,
                reelTargetClip = null,
                isRenderingVideo = false,
                videoRenderProgress = 0f,
                generatedVideoFile = null,
                videoError = null
            )
        }
    }

    fun selectReelClip(clip: AudioClipEntity) {
        _uiState.update {
            it.copy(
                reelSelectedClipId = clip.id,
                generatedVideoFile = null,
                videoRenderProgress = 0f,
                videoError = null
            )
        }
    }

    fun closeReelCreator() {
        videoRenderJob?.cancel()
        videoRenderJob = null
        _uiState.update {
            it.copy(
                reelTargetClip = null,
                isRenderingVideo = false,
                videoRenderProgress = 0f,
                videoError = null
            )
        }
    }

    fun resetGeneratedVideo() {
        _uiState.update {
            it.copy(
                generatedVideoFile = null,
                videoRenderProgress = 0f,
                videoError = null
            )
        }
    }

    fun cancelReelVideoRender() {
        videoRenderJob?.cancel()
        videoRenderJob = null
        _uiState.update {
            it.copy(
                isRenderingVideo = false,
                videoRenderProgress = 0f,
                toastMessage = "Création vidéo annulée."
            )
        }
    }

    fun generateReelVideo(clip: AudioClipEntity, options: ReelVideoOptions) {
        if (_uiState.value.isRenderingVideo) return
        val voiceError = ImportedClipPlanner.validateVoiceoverPresent(
            clip = clip,
            fileExists = File(clip.filePath).exists()
        )
        if (voiceError != null) {
            _uiState.update { it.copy(videoError = voiceError, toastMessage = voiceError) }
            return
        }
        player.stop()

        videoRenderJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    reelSelectedClipId = clip.id,
                    isRenderingVideo = true,
                    videoRenderProgress = 0.02f,
                    generatedVideoFile = null,
                    videoError = null
                )
            }
            try {
                val app = getApplication<Application>()
                val videosDir = VideoExporter.getVideosDir(app)
                val outFile = File(
                    videosDir,
                    VideoExporter.buildVideoFileName(clip, options.aspectRatio, options.variantTag)
                )

                val rendered = ReelVideoRenderer.renderReelMp4(
                    context = app,
                    clip = clip,
                    options = options,
                    outputFile = outFile,
                    onProgress = { progress ->
                        _uiState.update { it.copy(videoRenderProgress = progress) }
                    }
                )
                VideoExporter.pruneOldVideos(app, maxCount = 14)
                val updatedVideos = VideoExporter.listSavedVideos(app)
                _uiState.update {
                    it.copy(
                        isRenderingVideo = false,
                        videoRenderProgress = 1f,
                        generatedVideoFile = rendered,
                        savedVideos = updatedVideos,
                        toastMessage = if (!options.variantTag.isNullOrBlank()) {
                            "Variante ${options.variantTag} prête (30 fps) !"
                        } else {
                            "Vidéo Reel MP4 prête (30 fps) !"
                        }
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isRenderingVideo = false, videoRenderProgress = 0f) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed rendering Reel MP4", e)
                _uiState.update {
                    it.copy(
                        isRenderingVideo = false,
                        videoRenderProgress = 0f,
                        videoError = e.localizedMessage ?: "Impossible de générer la vidéo sur cet appareil."
                    )
                }
            }
        }
    }

    /**
     * Generates a distinct A/B test variant of the current Reel (alternate hook + alternate cinema transition)
     * without overwriting the original MP4 file.
     */
    fun duplicateReelAsVariant(clip: AudioClipEntity, baseOptions: ReelVideoOptions) {
        if (_uiState.value.isRenderingVideo) return
        val aiHooks = _uiState.value.aiHooksByClipId[clip.id].orEmpty()
        val candidates = (aiHooks + ViralHookLibrary.suggestFor(clip)).distinctBy { it.headlineAr.trim() }
        val altHook = candidates.firstOrNull {
            it.headlineAr.trim() != baseOptions.hookHeadline.trim()
        } ?: candidates.firstOrNull()
        val nextTransition = when (baseOptions.transitionStyle) {
            SlideTransitionStyle.SLIDE_LEFT -> SlideTransitionStyle.ZOOM_PUSH
            SlideTransitionStyle.ZOOM_PUSH -> SlideTransitionStyle.SLIDE_LEFT
            SlideTransitionStyle.CROSSFADE -> SlideTransitionStyle.SLIDE_LEFT
        }
        val nextTag = if (baseOptions.variantTag.equals("B", ignoreCase = true)) "A" else "B"
        val variantOptions = baseOptions.copy(
            hookHeadline = altHook?.headlineAr ?: baseOptions.hookHeadline,
            hookTriggerLabel = altHook?.triggerLabel ?: baseOptions.hookTriggerLabel,
            transitionStyle = nextTransition,
            enableHookZoomPunch = true,
            variantTag = nextTag
        )
        _uiState.update {
            it.copy(
                pendingVideoHookOverride = altHook,
                toastMessage = "Création variante $nextTag (${nextTransition.labelFr} + hook alternatif)…"
            )
        }
        generateReelVideo(clip, variantOptions)
    }

    /**
     * Duplicates a clip with a fresh viral hook AND a contrasting Algerian voice,
     * synthesizing a ready-to-export Reel clip directly into Video Studio.
     */
    fun duplicateWithNewHookAndVoice(clip: AudioClipEntity, currentHookHeadline: String) {
        if (_uiState.value.isDuplicatingHookVoice || _uiState.value.isRenderingVideo) return
        val stateSnapshot = _uiState.value
        val currentVoice = DarijaCatalog.voiceById(clip.voiceId)
        val alternateVoice = DarijaCatalog.voices.firstOrNull {
            it.id != currentVoice.id && it.gender != currentVoice.gender
        } ?: DarijaCatalog.voices.firstOrNull { it.id != currentVoice.id } ?: currentVoice

        val aiHooks = stateSnapshot.aiHooksByClipId[clip.id].orEmpty()
        val hookPool = (aiHooks + ViralHookLibrary.suggestFor(clip)).distinctBy { it.headlineAr.trim() }
        val freshHook = hookPool.firstOrNull {
            it.headlineAr.trim() != currentHookHeadline.trim()
        } ?: hookPool.firstOrNull()

        val baseBody = clip.darijaArabic.ifBlank { clip.sourceText }.trim()
        val spokenOpener = freshHook?.spokenOpenerAr?.trim().orEmpty().ifBlank { freshHook?.headlineAr?.trim().orEmpty() }
        val updatedScript = if (spokenOpener.isNotBlank() && !baseBody.startsWith(spokenOpener)) {
            "$spokenOpener … $baseBody"
        } else {
            baseBody
        }
        val dialect = DialectRegion.fromId(clip.dialectId)
        val tone = SpeechTone.fromId(clip.toneId)
        val category = ClipCategory.fromId(clip.category)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDuplicatingHookVoice = true,
                    toastMessage = "Nouveau hook + voix ${alternateVoice.displayName} en cours…"
                )
            }
            try {
                val parsedAudio = if (stateSnapshot.engineMode == VoiceEngineMode.NATIQ) {
                    synthesizeWithNatiq(updatedScript, alternateVoice, stateSnapshot.selectedPace)
                } else if (stateSnapshot.engineMode == VoiceEngineMode.AI_CLOUD) {
                    aiService.synthesizeDarijaSpeech(
                        textToSpeak = updatedScript,
                        voice = alternateVoice,
                        dialect = dialect,
                        tone = tone,
                        pace = stateSnapshot.selectedPace
                    )
                } else {
                    localTtsEngine.synthesizeToWav(
                        text = updatedScript,
                        voice = alternateVoice,
                        tone = tone,
                        pace = stateSnapshot.selectedPace,
                        preferArabic = updatedScript.any { ch -> ch in '\u0600'..'\u06FF' }
                    ).first
                }

                val savedClip = repository.saveGeneratedClip(
                    title = "${clip.title.take(30)} · ${alternateVoice.displayName}",
                    sourceText = clip.sourceText,
                    darijaArabic = updatedScript,
                    darijaArabizi = clip.darijaArabizi,
                    voiceId = alternateVoice.id,
                    dialect = dialect,
                    tone = tone,
                    parsedAudio = parsedAudio,
                    sourceKind = if (stateSnapshot.engineMode == VoiceEngineMode.AI_CLOUD || stateSnapshot.engineMode == VoiceEngineMode.NATIQ) {
                        ClipSourceKind.AI_TTS
                    } else {
                        ClipSourceKind.LOCAL_TTS
                    },
                    category = category
                )
                _uiState.update {
                    it.copy(
                        isDuplicatingHookVoice = false,
                        reelSelectedClipId = savedClip.id,
                        reelTargetClip = savedClip,
                        generatedVideoFile = null,
                        pendingVideoHookOverride = freshHook,
                        activeTab = AppTab.VIDEO,
                        toastMessage = "Variante créée avec ${alternateVoice.displayName} + nouveau hook !"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "duplicateWithNewHookAndVoice failed", e)
                _uiState.update {
                    it.copy(
                        isDuplicatingHookVoice = false,
                        toastMessage = aiService.friendlyErrorMessage(e)
                    )
                }
            }
        }
    }

    // ---- 2-Voice DZ Dialogue Reel Creator ----

    fun setDialogueSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showDialogueSheet = visible, dialogueError = null) }
    }

    fun selectDialogueVoiceA(voice: DarijaVoice) {
        _uiState.update { it.copy(dialogueVoiceA = voice) }
    }

    fun selectDialogueVoiceB(voice: DarijaVoice) {
        _uiState.update { it.copy(dialogueVoiceB = voice) }
    }

    fun onDialogueTopicChanged(topic: String) {
        _uiState.update { it.copy(dialogueTopic = topic, dialogueError = null) }
    }

    fun applyDialoguePreset(topic: String, lines: List<DialogueLine>) {
        _uiState.update {
            it.copy(
                dialogueTopic = topic,
                dialogueLines = lines,
                dialogueError = null
            )
        }
    }

    fun updateDialogueLineText(lineId: String, newTextAr: String) {
        _uiState.update { state ->
            state.copy(
                dialogueLines = state.dialogueLines.map { line ->
                    if (line.id == lineId) line.copy(textAr = newTextAr) else line
                }
            )
        }
    }

    fun swapDialogueLineSpeaker(lineId: String) {
        _uiState.update { state ->
            state.copy(
                dialogueLines = state.dialogueLines.map { line ->
                    if (line.id == lineId) {
                        line.copy(speaker = if (line.speaker == DialogueSpeaker.A) DialogueSpeaker.B else DialogueSpeaker.A)
                    } else line
                }
            )
        }
    }

    fun deleteDialogueLine(lineId: String) {
        _uiState.update { state ->
            if (state.dialogueLines.size <= 2) state
            else state.copy(dialogueLines = state.dialogueLines.filterNot { it.id == lineId })
        }
    }

    fun addDialogueLine() {
        _uiState.update { state ->
            if (state.dialogueLines.size >= 8) state
            else {
                val nextSpeaker = if (state.dialogueLines.lastOrNull()?.speaker == DialogueSpeaker.A) {
                    DialogueSpeaker.B
                } else {
                    DialogueSpeaker.A
                }
                val newLine = DialogueLine(
                    id = "dlg_${System.currentTimeMillis()}",
                    speaker = nextSpeaker,
                    textAr = ""
                )
                state.copy(dialogueLines = state.dialogueLines + newLine)
            }
        }
    }

    fun generateDialogueScriptAi() {
        val snapshot = _uiState.value
        if (snapshot.isGeneratingDialogueScript || snapshot.dialogueTopic.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isGeneratingDialogueScript = true, dialogueError = null)
            }
            try {
                val generated = aiService.generateDialogueScript(
                    topic = snapshot.dialogueTopic,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    voiceAName = snapshot.dialogueVoiceA.displayName,
                    voiceBName = snapshot.dialogueVoiceB.displayName
                )
                if (generated.isEmpty()) {
                    throw IllegalStateException("Aucune réplique générée.")
                }
                _uiState.update {
                    it.copy(
                        isGeneratingDialogueScript = false,
                        dialogueLines = generated,
                        toastMessage = "Script dialogue 2 voix généré (${generated.size} répliques) !"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "generateDialogueScriptAi failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingDialogueScript = false,
                        dialogueError = aiService.friendlyErrorMessage(e)
                    )
                }
            }
        }
    }

    fun synthesizeDialogueReel() {
        val snapshot = _uiState.value
        val validLines = snapshot.dialogueLines.filter { it.textAr.isNotBlank() }
        if (snapshot.isSynthesizingDialogue || validLines.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSynthesizingDialogue = true,
                    dialogueError = null,
                    dialogueSynthesisStatus = "Synthèse de la réplique 1/${validLines.size}…"
                )
            }
            try {
                val wavSegments = mutableListOf<ByteArray>()
                validLines.forEachIndexed { idx, line ->
                    val speakerVoice = if (line.speaker == DialogueSpeaker.A) {
                        snapshot.dialogueVoiceA
                    } else {
                        snapshot.dialogueVoiceB
                    }
                    _uiState.update {
                        it.copy(
                            dialogueSynthesisStatus = "Voix ${speakerVoice.displayName} (${idx + 1}/${validLines.size})…"
                        )
                    }
                    val parsed = if (snapshot.engineMode == VoiceEngineMode.NATIQ) {
                        synthesizeWithNatiq(line.textAr, speakerVoice, snapshot.selectedPace)
                    } else if (snapshot.engineMode == VoiceEngineMode.AI_CLOUD) {
                        aiService.synthesizeDarijaSpeech(
                            textToSpeak = line.textAr,
                            voice = speakerVoice,
                            dialect = snapshot.selectedDialect,
                            tone = snapshot.selectedTone,
                            pace = snapshot.selectedPace
                        )
                    } else {
                        localTtsEngine.synthesizeToWav(
                            text = line.textAr,
                            voice = speakerVoice,
                            tone = snapshot.selectedTone,
                            pace = snapshot.selectedPace,
                            preferArabic = line.textAr.any { ch -> ch in '\u0600'..'\u06FF' }
                        ).first
                    }
                    wavSegments.add(parsed.wavBytes)
                }

                _uiState.update { it.copy(dialogueSynthesisStatus = "Assemblage du dialogue 2 voix…") }
                val mergedAudio = withContext(Dispatchers.Default) {
                    DialogueAudioStitcher.mergeDialogueWavTracks(wavSegments, pauseMs = 260L)
                }
                val combinedArabic = DialogueAudioStitcher.buildCombinedArabicScript(validLines)
                val combinedSummary = DialogueAudioStitcher.buildCombinedFrenchSummary(validLines)
                val clipTitle = "Dialogue ${snapshot.dialogueVoiceA.displayName} × ${snapshot.dialogueVoiceB.displayName}"

                val savedClip = repository.saveGeneratedClip(
                    title = clipTitle,
                    sourceText = combinedSummary,
                    darijaArabic = combinedArabic,
                    darijaArabizi = "",
                    voiceId = snapshot.dialogueVoiceA.id,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone,
                    parsedAudio = mergedAudio,
                    sourceKind = if (snapshot.engineMode == VoiceEngineMode.AI_CLOUD || snapshot.engineMode == VoiceEngineMode.NATIQ) {
                        ClipSourceKind.AI_TTS
                    } else {
                        ClipSourceKind.LOCAL_TTS
                    },
                    category = ClipCategory.REELS
                )

                val firstHook = ViralHook(
                    id = "dialogue_hook_${System.currentTimeMillis()}",
                    triggerLabel = "Dialogue DZ",
                    headlineAr = validLines.first().textAr.take(46),
                    subtitleFr = validLines.first().textFr.ifBlank { snapshot.dialogueTopic.take(48) }
                )

                _uiState.update {
                    it.copy(
                        isSynthesizingDialogue = false,
                        dialogueSynthesisStatus = "",
                        showDialogueSheet = false,
                        lastGeneratedClip = savedClip,
                        reelSelectedClipId = savedClip.id,
                        reelTargetClip = savedClip,
                        generatedVideoFile = null,
                        pendingVideoHookOverride = firstHook,
                        activeTab = AppTab.VIDEO,
                        toastMessage = "Dialogue 2 voix prêt dans Studio Vidéo !"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "synthesizeDialogueReel failed", e)
                _uiState.update {
                    it.copy(
                        isSynthesizingDialogue = false,
                        dialogueSynthesisStatus = "",
                        dialogueError = aiService.friendlyErrorMessage(e)
                    )
                }
            }
        }
    }

    /**
     * Real Firebase AI Logic scene generation (3 photorealistic vertical images per clip).
     * Never falls back to mock assets; real errors are surfaced directly to the UI.
     */
    fun generateAiScenesForClip(clip: AudioClipEntity, aspectRatio: ReelAspectRatio) {
        if (_uiState.value.isGeneratingScenes) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingScenes = true,
                    sceneGenerationStatus = "Préparation des scènes IA…",
                    sceneGenerationProgress = 0.04f,
                    sceneGenerationError = null
                )
            }
            try {
                val scenes = sceneImageService.generateScenesForClip(
                    context = getApplication(),
                    clip = clip,
                    aspectRatio = aspectRatio,
                    sceneCount = 3,
                    onStatus = { label, pct ->
                        _uiState.update {
                            it.copy(
                                sceneGenerationStatus = label,
                                sceneGenerationProgress = pct
                            )
                        }
                    }
                )
                _uiState.update { current ->
                    current.copy(
                        isGeneratingScenes = false,
                        sceneGenerationStatus = "",
                        sceneGenerationProgress = 1f,
                        sceneGenerationError = null,
                        generatedSceneUrisByClipId = current.generatedSceneUrisByClipId + (clip.id to scenes),
                        toastMessage = "${scenes.size} scènes IA générées pour ce Reel !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(
                        isGeneratingScenes = false,
                        sceneGenerationStatus = "",
                        sceneGenerationProgress = 0f
                    )
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI scene generation failed", e)
                val msg = sceneImageService.friendlyErrorMessage(e)
                _uiState.update {
                    it.copy(
                        isGeneratingScenes = false,
                        sceneGenerationStatus = "",
                        sceneGenerationProgress = 0f,
                        sceneGenerationError = msg,
                        toastMessage = msg
                    )
                }
            }
        }
    }

    fun clearAiScenesForClip(clipId: Long) {
        _uiState.update { current ->
            current.copy(
                generatedSceneUrisByClipId = current.generatedSceneUrisByClipId - clipId,
                sceneGenerationError = null
            )
        }
    }

    fun generateAiViralHooks(clip: AudioClipEntity) {
        if (_uiState.value.isGeneratingHooks) return
        val script = clip.darijaArabic.ifBlank { clip.sourceText }.trim()
        if (script.isEmpty()) {
            _uiState.update { it.copy(toastMessage = "Ajoutez du texte au clip pour générer des hooks IA.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingHooks = true) }
            try {
                val hooks = aiService.generateViralHooks(
                    clipTitle = clip.title,
                    scriptText = script,
                    category = ClipCategory.fromId(clip.category),
                    dialect = DialectRegion.fromId(clip.dialectId)
                )
                if (hooks.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isGeneratingHooks = false,
                            toastMessage = "Aucun hook IA trouvé, utilisez les hooks suggérés."
                        )
                    }
                } else {
                    _uiState.update { current ->
                        current.copy(
                            isGeneratingHooks = false,
                            aiHooksByClipId = current.aiHooksByClipId + (clip.id to hooks),
                            toastMessage = "${hooks.size} hooks viraux IA créés pour cette vidéo !"
                        )
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGeneratingHooks = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI viral hook generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingHooks = false,
                        toastMessage = aiService.friendlyErrorMessage(e)
                    )
                }
            }
        }
    }

    fun onHookTopicChanged(topic: String) {
        _uiState.update {
            it.copy(
                hookTopic = topic,
                hookAssistantPhase = if (it.hookAssistantPhase is HookAssistantPhase.Error) {
                    HookAssistantPhase.Idle
                } else {
                    it.hookAssistantPhase
                }
            )
        }
    }

    fun selectHookNiche(niche: String) {
        _uiState.update { it.copy(hookNiche = niche) }
    }

    fun selectHookPlatform(platform: HookPlatform) {
        _uiState.update { it.copy(hookPlatform = platform) }
    }

    fun selectHookGoal(goal: HookGoal) {
        _uiState.update { it.copy(hookGoal = goal) }
    }

    fun selectHookAngle(angle: HookAngle) {
        _uiState.update { it.copy(hookAngle = angle) }
    }

    fun importClipContextToHooks(clip: AudioClipEntity) {
        val contextText = buildString {
            append(clip.title)
            val body = clip.sourceText.ifBlank { clip.darijaArabic }.trim()
            if (body.isNotBlank()) {
                append("\n")
                append(body.take(400))
            }
        }
        _uiState.update {
            it.copy(
                hookTopic = contextText,
                selectedDialect = DialectRegion.fromId(clip.dialectId),
                toastMessage = "Contexte importé depuis « ${clip.title} »."
            )
        }
    }

    fun generateSmartHooks() {
        val snapshot = _uiState.value
        val topic = snapshot.hookTopic.trim()
        if (topic.isEmpty()) {
            _uiState.update {
                it.copy(
                    hookAssistantPhase = HookAssistantPhase.Error(
                        "Décrivez brièvement votre vidéo ou importez un extrait audio."
                    )
                )
            }
            return
        }
        if (snapshot.hookAssistantPhase is HookAssistantPhase.Generating) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(hookAssistantPhase = HookAssistantPhase.Generating("Création des 5 hooks en daridja…"))
            }
            try {
                val result = hookAssistantService.generateHooks(
                    topic = topic,
                    niche = snapshot.hookNiche,
                    platform = snapshot.hookPlatform,
                    goal = snapshot.hookGoal,
                    dialect = snapshot.selectedDialect,
                    angle = snapshot.hookAngle
                )
                _uiState.update {
                    it.copy(
                        hookAssistantPhase = HookAssistantPhase.Idle,
                        hookStrategyNote = result.strategyNoteFr,
                        generatedSmartHooks = result.hooks,
                        hookRefinementCount = 0,
                        toastMessage = "${result.hooks.size} hooks viraux prêts pour vos 3 premières secondes !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(hookAssistantPhase = HookAssistantPhase.Idle) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart hook generation failed", e)
                _uiState.update {
                    it.copy(
                        hookAssistantPhase = HookAssistantPhase.Error(
                            hookAssistantService.friendlyErrorMessage(e)
                        )
                    )
                }
            }
        }
    }

    fun refineSmartHooks(instruction: String) {
        val snapshot = _uiState.value
        val cleaned = instruction.trim()
        if (cleaned.isEmpty() || snapshot.hookAssistantPhase is HookAssistantPhase.Generating) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(hookAssistantPhase = HookAssistantPhase.Generating("Affinement avec le Coach IA…"))
            }
            try {
                val result = hookAssistantService.refineHooks(
                    instruction = cleaned,
                    dialect = snapshot.selectedDialect,
                    platform = snapshot.hookPlatform
                )
                _uiState.update {
                    it.copy(
                        hookAssistantPhase = HookAssistantPhase.Idle,
                        hookStrategyNote = result.strategyNoteFr,
                        generatedSmartHooks = result.hooks,
                        hookRefinementCount = it.hookRefinementCount + 1,
                        toastMessage = "Hooks affinés et reclassés par potentiel viral !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(hookAssistantPhase = HookAssistantPhase.Idle) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart hook refinement failed", e)
                _uiState.update {
                    it.copy(
                        hookAssistantPhase = HookAssistantPhase.Error(
                            hookAssistantService.friendlyErrorMessage(e)
                        )
                    )
                }
            }
        }
    }

    fun resetHookSession() {
        hookAssistantService.resetConversation()
        _uiState.update {
            it.copy(
                hookAssistantPhase = HookAssistantPhase.Idle,
                hookStrategyNote = "",
                generatedSmartHooks = emptyList(),
                hookRefinementCount = 0
            )
        }
    }

    fun toggleSaveSmartHook(hook: SmartViralHook) {
        val snapshot = _uiState.value
        val alreadySaved = snapshot.savedHooks.any { it.id == hook.id }
        viewModelScope.launch {
            if (alreadySaved) {
                savedHookDao.deleteById(hook.id)
                _uiState.update { it.copy(toastMessage = "Hook retiré des favoris.") }
            } else {
                savedHookDao.insert(
                    SavedHookEntity.fromSmartHook(
                        hook = hook,
                        topic = snapshot.hookTopic.trim(),
                        platform = snapshot.hookPlatform,
                        dialect = snapshot.selectedDialect
                    )
                )
                _uiState.update { it.copy(toastMessage = "Hook sauvegardé dans vos favoris !") }
            }
        }
    }

    fun deleteSavedHook(entity: SavedHookEntity) {
        viewModelScope.launch {
            savedHookDao.deleteById(entity.id)
            _uiState.update { it.copy(toastMessage = "Hook supprimé.") }
        }
    }

    fun sendHookToStudio(hook: SmartViralHook) {
        val opener = hook.spokenOpenerAr.ifBlank { hook.visualHeadlineAr }
        _uiState.update {
            it.copy(
                activeTab = AppTab.STUDIO,
                sourceText = hook.meaningFr.ifBlank { opener },
                darijaArabic = opener,
                darijaArabizi = hook.arabizi,
                clipTitle = "Hook ${hook.triggerLabel}",
                selectedTone = SpeechTone.ENERGETIC,
                selectedPace = DeliveryPace.FAST_REEL,
                selectedCategory = ClipCategory.REELS,
                phase = StudioPhase.Idle,
                toastMessage = "Hook chargé dans le Studio vocal !"
            )
        }
    }

    fun sendHookToVideo(hook: SmartViralHook) {
        val viralHook = hook.toViralHook()
        _uiState.update { current ->
            val targetClipId = current.reelSelectedClipId ?: current.clips.firstOrNull()?.id
            val updatedMap = if (targetClipId != null) {
                val existing = current.aiHooksByClipId[targetClipId].orEmpty().filterNot { it.id == viralHook.id }
                current.aiHooksByClipId + (targetClipId to (listOf(viralHook) + existing))
            } else {
                current.aiHooksByClipId
            }
            current.copy(
                activeTab = AppTab.VIDEO,
                reelSelectedClipId = targetClipId,
                aiHooksByClipId = updatedMap,
                pendingVideoHookOverride = viralHook,
                toastMessage = if (targetClipId != null) {
                    "Hook appliqué sur les 3 premières secondes du Reel !"
                } else {
                    "Créez ou enregistrez d’abord une voix pour appliquer ce hook en vidéo."
                }
            )
        }
    }

    fun consumePendingVideoHookOverride() {
        _uiState.update { it.copy(pendingVideoHookOverride = null) }
    }

    fun setCreatorProfileSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCreatorProfileSheet = visible) }
    }

    fun saveCreatorProfile(profile: CreatorProfile) {
        creatorProfileStore.save(profile)
        _uiState.update {
            it.copy(
                creatorProfile = profile,
                selectedVoice = DarijaCatalog.voiceById(profile.defaultVoiceId),
                selectedReelDuration = profile.defaultDuration,
                showCreatorProfileSheet = false,
                toastMessage = "Profil créateur enregistré et appliqué automatiquement !"
            )
        }
    }

    fun togglePreviewMixedAudio(clip: AudioClipEntity, options: ReelVideoOptions) {
        if (playbackState.value.activeClipId == MIX_PREVIEW_CLIP_ID && playbackState.value.isPlaying) {
            player.stop()
            return
        }
        if (_uiState.value.isPreparingMixPreview) return

        viewModelScope.launch {
            _uiState.update { it.copy(isPreparingMixPreview = true) }
            try {
                val previewFile = withContext(Dispatchers.IO) {
                    val wavFile = File(clip.filePath)
                    if (!wavFile.exists()) {
                        throw IllegalStateException("Fichier audio introuvable.")
                    }
                    val parsed = M4aAudioEncoder.extractWavPcm(wavFile.readBytes())
                        ?: throw IllegalStateException("Format audio invalide.")
                    val offsetMs = options.musicStartOffsetMs.coerceAtLeast(0L)
                    val syncSummary = if (!options.customMusicUri.isNullOrBlank()) {
                        MusicSyncEngine.evaluateSync(
                            voiceDurationMs = clip.durationMs,
                            musicDurationMs = options.musicDurationMs,
                            matchVideoToMusic = options.matchVideoToMusic,
                            trimMusicToVoiceEnd = options.trimMusicToVoiceEnd,
                            trimMusicTo90s = options.trimMusicTo90s,
                            musicStartOffsetMs = offsetMs
                        )
                    } else null
                    val effectiveDurationMs = syncSummary?.effectiveVideoDurationMs ?: clip.durationMs
                    val fadeOutSec = (options.musicFadeOutMs.takeIf { it > 0L } ?: syncSummary?.fadeOutMs ?: 650L) / 1000.0
                    val maxDecodeSec = maxOf(
                        90,
                        ((offsetMs + effectiveDurationMs + 2_000L) / 1000L).toInt()
                    ).coerceAtMost(240)
                    val customMusicPcm = options.customMusicUri?.takeIf { it.isNotBlank() }?.let { uriStr ->
                        runCatching {
                            LocalAudioDecoder.decodeUriToPcm(
                                context = getApplication(),
                                uri = Uri.parse(uriStr),
                                targetSampleRate = parsed.sampleRate,
                                targetChannels = parsed.channels,
                                maxDurationSeconds = maxDecodeSec
                            )
                        }.getOrNull()
                    }
                    val targetFrames = if (options.matchVideoToMusic && !options.customMusicUri.isNullOrBlank()) {
                        ((effectiveDurationMs * parsed.sampleRate.toLong()) / 1000L).toInt().coerceAtLeast(1)
                    } else -1
                    val offsetFrames = ((offsetMs * parsed.sampleRate.toLong()) / 1000L).toInt().coerceAtLeast(0)
                    val mixedPcm = SoundDesignMixer.mixIntoPcm(
                        voicePcm = parsed.pcmBytes,
                        sampleRate = parsed.sampleRate,
                        channels = parsed.channels,
                        hookSfx = options.hookSfx,
                        ambientBed = options.ambientBed,
                        ambientVolume = options.ambientVolume,
                        includeCtaChime = options.showFollowCta,
                        customMusicPcm = customMusicPcm,
                        totalDurationOverrideFrames = targetFrames,
                        musicFadeOutSeconds = fadeOutSec,
                        musicStartOffsetFrames = offsetFrames,
                        normalizeVoice = options.normalizeVoiceLoudness
                    )
                    val mixedWav = WavAudioUtils.wrapPcmAsWav(
                        pcmBytes = mixedPcm,
                        sampleRate = parsed.sampleRate,
                        channels = parsed.channels,
                        bitsPerSample = WavAudioUtils.DEFAULT_BITS_PER_SAMPLE
                    )
                    val out = File(getApplication<Application>().cacheDir, "sawtdz_mix_preview.wav")
                    out.writeBytes(mixedWav)
                    out to effectiveDurationMs
                }
                _uiState.update { it.copy(isPreparingMixPreview = false) }
                player.togglePlay(MIX_PREVIEW_CLIP_ID, previewFile.first.absolutePath, previewFile.second)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isPreparingMixPreview = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mix preview failed", e)
                _uiState.update {
                    it.copy(
                        isPreparingMixPreview = false,
                        toastMessage = e.localizedMessage ?: "Impossible de préparer l’aperçu sonore."
                    )
                }
            }
        }
    }

    /**
     * Proposes 1–2 extra Algerian Darija sentences via Gemini when background music
     * lasts longer than the voice clip, avoiding silent gaps.
     */
    fun extendScriptForMusicDuration(clip: AudioClipEntity, extraSeconds: Int) {
        if (_uiState.value.isExtendingScriptForMusic) return
        val baseScript = clip.darijaArabic.ifBlank { clip.sourceText }.trim()
        if (baseScript.isBlank()) {
            _uiState.update { it.copy(toastMessage = "Aucun texte de référence à allonger.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isExtendingScriptForMusic = true,
                    extendedScriptSuggestionAr = null,
                    extendedScriptSuggestionFr = null
                )
            }
            try {
                val ext = aiService.extendDarijaScript(
                    existingDarijaAr = baseScript,
                    extraSeconds = extraSeconds.coerceAtLeast(3),
                    dialect = DialectRegion.fromId(clip.dialectId),
                    tone = SpeechTone.fromId(clip.toneId)
                )
                _uiState.update {
                    it.copy(
                        isExtendingScriptForMusic = false,
                        extendedScriptSuggestionAr = ext.darijaArabic,
                        extendedScriptSuggestionFr = ext.darijaArabizi.ifBlank { null },
                        toastMessage = "Proposition en daridja prête pour remplir les ${extraSeconds}s !"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "extendScriptForMusicDuration failed", e)
                _uiState.update {
                    it.copy(
                        isExtendingScriptForMusic = false,
                        toastMessage = aiService.friendlyErrorMessage(e)
                    )
                }
            }
        }
    }

    fun applyExtendedScriptToStudio(clip: AudioClipEntity) {
        val extraAr = _uiState.value.extendedScriptSuggestionAr?.trim().orEmpty()
        if (extraAr.isBlank()) return
        val mergedAr = "${clip.darijaArabic.ifBlank { clip.sourceText }.trim()} … $extraAr"
        val mergedSource = "${clip.sourceText.trim()} $extraAr".trim()
        _uiState.update {
            it.copy(
                sourceText = mergedSource,
                darijaArabic = mergedAr,
                clipTitle = "${clip.title.take(28)} (long)",
                selectedDialect = DialectRegion.fromId(clip.dialectId),
                selectedTone = SpeechTone.fromId(clip.toneId),
                extendedScriptSuggestionAr = null,
                extendedScriptSuggestionFr = null,
                activeTab = AppTab.STUDIO,
                toastMessage = "Texte allongé chargé dans Studio ! Appuyez sur Générer la voix."
            )
        }
    }

    fun clearExtendedScriptSuggestion() {
        _uiState.update {
            it.copy(
                extendedScriptSuggestionAr = null,
                extendedScriptSuggestionFr = null
            )
        }
    }

    fun generateWeeklyReelPlan() {
        val snapshot = _uiState.value
        if (snapshot.isGeneratingWeeklyPlan) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingWeeklyPlan = true, weeklyPlanError = null) }
            try {
                val items = hookAssistantService.generateWeeklyPlan(
                    niche = snapshot.hookNiche,
                    topic = snapshot.hookTopic,
                    platform = snapshot.hookPlatform,
                    goal = snapshot.hookGoal,
                    dialect = snapshot.selectedDialect
                )
                val existing = weeklyPlanStore.load()
                weeklyPlanStore.save(
                    SavedWeeklyPlanState(
                        items = items,
                        streakCount = existing.streakCount,
                        lastCompletedEpochDay = existing.lastCompletedEpochDay,
                        generatedAtMs = System.currentTimeMillis()
                    )
                )
                _uiState.update {
                    it.copy(
                        isGeneratingWeeklyPlan = false,
                        weeklyPlan = items,
                        toastMessage = "Planning 7 jours sauvegardé pour ${snapshot.hookNiche} !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGeneratingWeeklyPlan = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Weekly plan generation failed", e)
                val msg = hookAssistantService.friendlyErrorMessage(e)
                _uiState.update {
                    it.copy(
                        isGeneratingWeeklyPlan = false,
                        weeklyPlanError = msg,
                        toastMessage = msg
                    )
                }
            }
        }
    }

    fun toggleWeeklyDayCompleted(dayNumber: Int) {
        val currentState = _uiState.value
        val existingStored = weeklyPlanStore.load()
        val nowMs = System.currentTimeMillis()
        val todayEpoch = WeeklyPlanStore.currentEpochDay(nowMs)
        var markedDone = false
        val updatedItems = currentState.weeklyPlan.map { item ->
            if (item.dayNumber == dayNumber) {
                val nextDone = !item.isCompleted
                markedDone = nextDone
                item.copy(
                    isCompleted = nextDone,
                    completedAtMs = if (nextDone) nowMs else 0L
                )
            } else {
                item
            }
        }
        val (nextStreak, nextLastDay) = if (markedDone) {
            WeeklyStreakCalculator.updateOnCompletion(
                currentStreak = existingStored.streakCount,
                lastEpochDay = existingStored.lastCompletedEpochDay,
                todayEpochDay = todayEpoch
            )
        } else {
            existingStored.streakCount to existingStored.lastCompletedEpochDay
        }
        weeklyPlanStore.save(
            SavedWeeklyPlanState(
                items = updatedItems,
                streakCount = nextStreak,
                lastCompletedEpochDay = nextLastDay,
                generatedAtMs = existingStored.generatedAtMs
            )
        )
        val completedCount = updatedItems.count { it.isCompleted }
        _uiState.update {
            it.copy(
                weeklyPlan = updatedItems,
                weeklyStreakCount = nextStreak,
                toastMessage = if (markedDone) {
                    "Jour $dayNumber validé · $completedCount/7 faits · Série $nextStreak j"
                } else {
                    "Jour $dayNumber remis en attente."
                }
            )
        }
    }

    fun selectReelDuration(duration: ReelDuration) {
        _uiState.update { it.copy(selectedReelDuration = duration) }
    }

    fun clearActiveScriptKit() {
        _uiState.update { it.copy(activeScriptKit = null, scriptKitError = null) }
    }

    fun generateScriptKitForHook(hook: SmartViralHook) {
        val snapshot = _uiState.value
        val cacheKey = "${hook.id}_${snapshot.selectedReelDuration.seconds}"
        val cached = snapshot.scriptKitsByHookId[cacheKey]
        if (cached != null) {
            _uiState.update {
                it.copy(
                    activeScriptKit = cached,
                    activePublicationKit = cached,
                    scriptKitError = null
                )
            }
            return
        }
        if (snapshot.isGeneratingScriptKit) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(isGeneratingScriptKit = true, scriptKitError = null, activeScriptKit = null)
            }
            try {
                val kit = hookAssistantService.generateFullReelKit(
                    hook = hook,
                    topic = snapshot.hookTopic,
                    niche = snapshot.hookNiche,
                    duration = snapshot.selectedReelDuration,
                    platform = snapshot.hookPlatform,
                    goal = snapshot.hookGoal,
                    dialect = snapshot.selectedDialect
                )
                _uiState.update { current ->
                    current.copy(
                        isGeneratingScriptKit = false,
                        scriptKitsByHookId = current.scriptKitsByHookId + (cacheKey to kit),
                        activeScriptKit = kit,
                        activePublicationKit = kit,
                        toastMessage = "Script ${kit.durationSeconds}s + kit publication prêts !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGeneratingScriptKit = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Full script kit generation failed", e)
                val msg = hookAssistantService.friendlyErrorMessage(e)
                _uiState.update {
                    it.copy(
                        isGeneratingScriptKit = false,
                        scriptKitError = msg,
                        toastMessage = msg
                    )
                }
            }
        }
    }

    fun sendScriptKitToStudio(kit: ReelFullScriptKit) {
        _uiState.update {
            it.copy(
                activeTab = AppTab.STUDIO,
                sourceText = kit.captionFr.ifBlank { kit.titleFr },
                darijaArabic = kit.fullScriptAr,
                darijaArabizi = kit.fullScriptArabizi,
                clipTitle = kit.titleFr.take(36),
                selectedTone = SpeechTone.ENERGETIC,
                selectedPace = DeliveryPace.FAST_REEL,
                selectedCategory = ClipCategory.REELS,
                activePublicationKit = kit,
                activeScriptKit = null,
                phase = StudioPhase.Idle,
                toastMessage = "Script ${kit.durationSeconds}s chargé dans le Studio vocal !"
            )
        }
    }

    /**
     * Automated 1-tap pipeline: Hook -> Full Darija Script -> AI Voiceover -> 9:16 Karaoke MP4 + Publish Kit.
     */
    fun runExpressHookToReel(hook: SmartViralHook) {
        if (_uiState.value.expressPipeline.isRunning) return
        val snapshot = _uiState.value
        player.stop()
        videoRenderJob?.cancel()

        expressJob = viewModelScope.launch {
            try {
                // Step 1: Script + Publication Kit
                val cacheKey = "${hook.id}_${snapshot.selectedReelDuration.seconds}"
                val kit = snapshot.scriptKitsByHookId[cacheKey] ?: run {
                    _uiState.update {
                        it.copy(
                            activeScriptKit = null,
                            expressPipeline = ExpressPipelineState(
                                isRunning = true,
                                stepIndex = 1,
                                totalSteps = 3,
                                stepLabel = "1/3 · Script daridja ${snapshot.selectedReelDuration.labelFr} & hashtags…",
                                progress = 0.14f
                            )
                        )
                    }
                    val generated = hookAssistantService.generateFullReelKit(
                        hook = hook,
                        topic = snapshot.hookTopic,
                        niche = snapshot.hookNiche,
                        duration = snapshot.selectedReelDuration,
                        platform = snapshot.hookPlatform,
                        goal = snapshot.hookGoal,
                        dialect = snapshot.selectedDialect
                    )
                    _uiState.update { current ->
                        current.copy(
                            scriptKitsByHookId = current.scriptKitsByHookId + (cacheKey to generated),
                            activePublicationKit = generated
                        )
                    }
                    generated
                }

                // Step 2: Synthesize Darija voiceover & save clip to Room
                _uiState.update {
                    it.copy(
                        expressPipeline = ExpressPipelineState(
                            isRunning = true,
                            stepIndex = 2,
                            totalSteps = 3,
                            stepLabel = "2/3 · Création voix daridja (${snapshot.selectedVoice.displayName})…",
                            progress = 0.36f
                        )
                    )
                }
                val parsedAudio = if (snapshot.engineMode == VoiceEngineMode.NATIQ) {
                    synthesizeWithNatiq(kit.fullScriptAr, snapshot.selectedVoice, DeliveryPace.FAST_REEL)
                } else aiService.synthesizeDarijaSpeech(
                    textToSpeak = kit.fullScriptAr,
                    voice = snapshot.selectedVoice,
                    dialect = snapshot.selectedDialect,
                    tone = SpeechTone.ENERGETIC,
                    pace = DeliveryPace.FAST_REEL
                )
                val savedClip = repository.saveGeneratedClip(
                    title = kit.titleFr.ifBlank { "Reel ${hook.triggerLabel}" },
                    sourceText = kit.captionFr.ifBlank { hook.meaningFr },
                    darijaArabic = kit.fullScriptAr,
                    darijaArabizi = kit.fullScriptArabizi,
                    voiceId = snapshot.selectedVoice.id,
                    dialect = snapshot.selectedDialect,
                    tone = SpeechTone.ENERGETIC,
                    parsedAudio = parsedAudio,
                    sourceKind = ClipSourceKind.AI_TTS,
                    category = ClipCategory.REELS
                )

                // Step 3: Render realistic 9:16 animated photo MP4 (clean by default — no text/wave)
                _uiState.update {
                    it.copy(
                        reelSelectedClipId = savedClip.id,
                        expressPipeline = ExpressPipelineState(
                            isRunning = true,
                            stepIndex = 3,
                            totalSteps = 3,
                            stepLabel = "3/3 · Rendu MP4 9:16 photos animées…",
                            progress = 0.56f
                        )
                    )
                }
                val app = getApplication<Application>()
                val profile = snapshot.creatorProfile
                val outFile = File(
                    VideoExporter.getVideosDir(app),
                    VideoExporter.buildVideoFileName(savedClip, profile.defaultAspectRatio)
                )
                val defaultPack = profile.defaultPhotoPack
                val showTexts = !profile.defaultCleanMode
                val options = ReelVideoOptions(
                    aspectRatio = profile.defaultAspectRatio,
                    theme = profile.defaultTheme,
                    hookHeadline = hook.visualHeadlineAr,
                    hookTriggerLabel = hook.triggerLabel,
                    hookDurationMs = 3_000L,
                    showHookAlwaysSmall = true,
                    showBranding = false,
                    showHookOverlay = showTexts,
                    showFollowCta = showTexts,
                    followCtaText = profile.defaultCtaText.ifBlank { kit.ctaLineAr.take(28).ifBlank { "تابعني للمزيد ✨" } },
                    subtitleText = kit.fullScriptAr,
                    secondaryText = kit.fullScriptArabizi,
                    showArabicSubtitle = showTexts,
                    showSecondarySubtitle = showTexts && kit.fullScriptArabizi.isNotBlank(),
                    karaokeSubtitles = true,
                    showWaveform = false,
                    showProgressBar = showTexts,
                    showHandle = showTexts && profile.handleText.isNotBlank(),
                    hookSfx = profile.defaultHookSfx,
                    ambientBed = profile.defaultAmbientBed,
                    handleText = profile.handleText,
                    photoPackId = defaultPack.id,
                    transitionStyle = profile.defaultTransitionStyle,
                    enableHookZoomPunch = true,
                    colorGrade = profile.defaultColorGrade,
                    enableFilmGrain = profile.defaultFilmGrainEnabled,
                    backgroundDrawableResIds = ReelPhotoPackCatalog.resolveFor(defaultPack, savedClip)
                )

                val rendered = ReelVideoRenderer.renderReelMp4(
                    context = app,
                    clip = savedClip,
                    options = options,
                    outputFile = outFile,
                    onProgress = { renderPct ->
                        _uiState.update { current ->
                            current.copy(
                                expressPipeline = current.expressPipeline.copy(
                                    progress = 0.56f + 0.44f * renderPct
                                )
                            )
                        }
                    }
                )
                VideoExporter.pruneOldVideos(app, maxCount = 10)
                val updatedVideos = VideoExporter.listSavedVideos(app)
                val viralHook = hook.toViralHook()
                _uiState.update { current ->
                    current.copy(
                        activeTab = AppTab.VIDEO,
                        reelSelectedClipId = savedClip.id,
                        generatedVideoFile = rendered,
                        savedVideos = updatedVideos,
                        pendingVideoHookOverride = viralHook,
                        activePublicationKit = kit,
                        expressPipeline = ExpressPipelineState(),
                        toastMessage = "Reel Express prêt avec voix, karaoké et hashtags DZ !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update {
                    it.copy(expressPipeline = ExpressPipelineState())
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Express Hook-to-Reel pipeline failed", e)
                val msg = hookAssistantService.friendlyErrorMessage(e)
                _uiState.update {
                    it.copy(
                        expressPipeline = ExpressPipelineState(errorMessage = msg),
                        toastMessage = msg
                    )
                }
            }
        }
    }

    fun cancelExpressPipeline() {
        expressJob?.cancel()
        expressJob = null
        _uiState.update {
            it.copy(
                expressPipeline = ExpressPipelineState(),
                toastMessage = "Création Express annulée."
            )
        }
    }

    fun generatePublicationKitForClip(clip: AudioClipEntity, hookHeadline: String) {
        if (_uiState.value.isGeneratingPublicationKit) return
        val script = clip.darijaArabic.ifBlank { clip.sourceText }.trim()
        if (script.isEmpty()) {
            _uiState.update { it.copy(toastMessage = "Aucun texte disponible pour ce clip.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingPublicationKit = true) }
            try {
                val kit = hookAssistantService.generatePublicationKitForClip(
                    clipTitle = clip.title,
                    scriptText = script,
                    hookHeadline = hookHeadline,
                    dialect = DialectRegion.fromId(clip.dialectId)
                )
                _uiState.update {
                    it.copy(
                        isGeneratingPublicationKit = false,
                        activePublicationKit = kit,
                        toastMessage = "Kit publication DZ prêt (légende & hashtags) !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGeneratingPublicationKit = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Publication kit generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingPublicationKit = false,
                        toastMessage = hookAssistantService.friendlyErrorMessage(e)
                    )
                }
            }
        }
    }

    fun deleteSavedVideo(video: SavedVideoItem) {
        VideoExporter.deleteVideoFile(video.filePath)
        _uiState.update { current ->
            val currentGenerated = current.generatedVideoFile?.takeIf {
                it.absolutePath != video.filePath
            }
            current.copy(
                generatedVideoFile = currentGenerated,
                savedVideos = VideoExporter.listSavedVideos(getApplication()),
                toastMessage = "Vidéo supprimée."
            )
        }
    }

    fun shareGeneratedVideo(videoFile: File, clip: AudioClipEntity?) {
        when (val result = VideoExporter.shareVideo(getApplication(), videoFile, clip)) {
            is ExportResult.Success -> _uiState.update { it.copy(toastMessage = result.message) }
            is ExportResult.Error -> _uiState.update { it.copy(toastMessage = result.message) }
        }
    }

    fun saveGeneratedVideoToGallery(videoFile: File, clip: AudioClipEntity?, aspectRatio: ReelAspectRatio) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                when (val result = VideoExporter.saveVideoToGallery(getApplication(), videoFile, clip, aspectRatio)) {
                    is ExportResult.Success -> _uiState.update { it.copy(toastMessage = result.message) }
                    is ExportResult.Error -> _uiState.update { it.copy(toastMessage = result.message) }
                }
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun exportGeneratedVideoToUri(videoFile: File, targetUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                when (val result = VideoExporter.writeVideoToUri(getApplication(), videoFile, targetUri)) {
                    is ExportResult.Success -> _uiState.update { it.copy(toastMessage = result.message) }
                    is ExportResult.Error -> _uiState.update { it.copy(toastMessage = result.message) }
                }
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    /**
     * Non-destructively trims start/end and optionally removes long silences, saving a clean copy in Room
     * and auto-selecting it for the Reel without overwriting the user's original recording.
     */
    fun trimAndSaveClip(
        clip: AudioClipEntity,
        startFraction: Float,
        endFraction: Float,
        removeSilences: Boolean
    ) {
        if (_uiState.value.isTrimmingAudio) return
        player.stop()
        viewModelScope.launch {
            _uiState.update { it.copy(isTrimmingAudio = true) }
            try {
                val preset = _uiState.value.silencePreset
                val result = withContext(Dispatchers.IO) {
                    val file = File(clip.filePath)
                    if (!file.exists()) return@withContext null
                    AudioTrimmerProcessor.trimAndCleanWav(
                        wavBytes = file.readBytes(),
                        startFraction = startFraction,
                        endFraction = endFraction,
                        removeSilences = removeSilences,
                        silenceThresholdDb = preset.thresholdDb,
                        minSilenceMs = preset.minSilenceMs,
                        keepPaddingMs = preset.keepPaddingMs
                    )
                }
                if (result == null) {
                    _uiState.update {
                        it.copy(
                            isTrimmingAudio = false,
                            toastMessage = "Impossible de couper cet extrait audio."
                        )
                    }
                    return@launch
                }

                val cleanTitle = if (clip.title.endsWith("(Propre)")) clip.title else "${clip.title.take(28).trim()} (Propre)"
                val saved = repository.saveGeneratedClip(
                    title = cleanTitle,
                    sourceText = clip.sourceText,
                    darijaArabic = clip.darijaArabic,
                    darijaArabizi = clip.darijaArabizi,
                    voiceId = clip.voiceId,
                    dialect = DialectRegion.fromId(clip.dialectId),
                    tone = SpeechTone.fromId(clip.toneId),
                    parsedAudio = result.parsedAudio,
                    sourceKind = ClipSourceKind.fromId(clip.sourceKind),
                    category = ClipCategory.fromId(clip.category)
                )

                val summary = if (result.removedSilenceMs > 0L) {
                    "Version propre créée (${WavAudioUtils.formatDuration(result.trimmedDurationMs)} · -${"%.1f".format(result.removedSilenceMs / 1000f)} s de silence)."
                } else {
                    "Version coupée créée (${WavAudioUtils.formatDuration(result.trimmedDurationMs)}) !"
                }
                _uiState.update {
                    it.copy(
                        isTrimmingAudio = false,
                        reelSelectedClipId = saved.id,
                        generatedVideoFile = null,
                        toastMessage = summary
                    )
                }
                player.togglePlay(saved.id, saved.filePath, saved.durationMs)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isTrimmingAudio = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio trim failed", e)
                _uiState.update {
                    it.copy(
                        isTrimmingAudio = false,
                        toastMessage = "Erreur lors du montage audio : ${e.localizedMessage ?: "inconnue"}"
                    )
                }
            }
        }
    }

    fun togglePublishChecklistItem(itemId: String) {
        _uiState.update { current ->
            val nextSet = if (current.publishChecklist.checkedItemIds.contains(itemId)) {
                current.publishChecklist.checkedItemIds - itemId
            } else {
                current.publishChecklist.checkedItemIds + itemId
            }
            publishChecklistStore.saveCheckedIds(nextSet)
            current.copy(
                publishChecklist = current.publishChecklist.copy(checkedItemIds = nextSet)
            )
        }
    }

    fun resetPublishChecklist() {
        publishChecklistStore.saveCheckedIds(emptySet())
        _uiState.update { current ->
            current.copy(
                publishChecklist = current.publishChecklist.copy(checkedItemIds = emptySet()),
                toastMessage = "Checklist réinitialisée."
            )
        }
    }

    fun schedulePublishReminder(preset: PublishReminderPreset, clipTitle: String) {
        val triggerAtMs = PublishReminderTimeCalculator.computeTriggerMillis(preset)
        val ok = PublishReminderScheduler.schedule(
            context = getApplication(),
            triggerAtMs = triggerAtMs,
            clipTitle = clipTitle
        )
        if (!ok) {
            _uiState.update { it.copy(toastMessage = "Impossible de programmer le rappel sur cet appareil.") }
            return
        }
        val reminder = ScheduledPublishReminder(
            triggerAtMs = triggerAtMs,
            clipTitle = clipTitle,
            presetLabel = preset.labelFr
        )
        publishChecklistStore.saveReminder(reminder)
        _uiState.update { current ->
            current.copy(
                publishChecklist = current.publishChecklist.copy(reminder = reminder),
                toastMessage = "Rappel programmé (${preset.labelFr}) !"
            )
        }
    }

    fun cancelPublishReminder() {
        PublishReminderScheduler.cancel(getApplication())
        publishChecklistStore.saveReminder(null)
        _uiState.update { current ->
            current.copy(
                publishChecklist = current.publishChecklist.copy(reminder = null),
                toastMessage = "Rappel de publication annulé."
            )
        }
    }

    fun discoverViralTrends(
        niche: String,
        platform: HookPlatform = _uiState.value.hookPlatform
    ) {
        if (_uiState.value.isDiscoveringTrends) return
        val effectiveNiche = niche.trim().ifBlank { _uiState.value.hookNiche }
        val dialect = _uiState.value.selectedDialect
        viewModelScope.launch {
            _uiState.update { it.copy(isDiscoveringTrends = true, trendError = null) }
            try {
                val trends = viralTrendService.discoverTrendsForNiche(
                    niche = effectiveNiche,
                    dialect = dialect,
                    platform = platform
                )
                _uiState.update {
                    it.copy(
                        isDiscoveringTrends = false,
                        discoveredViralTrends = trends,
                        trendError = if (trends.isEmpty()) "Aucune tendance trouvée pour cette niche. Essayez un autre mot-clé." else null,
                        toastMessage = if (trends.isNotEmpty()) "${trends.size} tendances virales trouvées !" else null
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isDiscoveringTrends = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Viral trend discovery failed", e)
                val msg = viralTrendService.friendlyErrorMessage(e)
                _uiState.update {
                    it.copy(
                        isDiscoveringTrends = false,
                        trendError = msg,
                        toastMessage = msg
                    )
                }
            }
        }
    }

    fun adaptClipToViralBlueprint(
        clip: AudioClipEntity,
        blueprint: ViralFormatBlueprint
    ) {
        if (_uiState.value.isAdaptingToViral) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAdaptingToViral = true, viralAdaptError = null) }
            try {
                val adaptation = viralTrendService.adaptClipToBlueprint(
                    clip = clip,
                    blueprint = blueprint
                )
                _uiState.update {
                    it.copy(
                        isAdaptingToViral = false,
                        activeViralAdaptation = adaptation,
                        viralAdaptError = null,
                        toastMessage = "Reel adapté au style « ${blueprint.titleFr} » !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isAdaptingToViral = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Viral adaptation failed", e)
                val msg = viralTrendService.friendlyErrorMessage(e)
                _uiState.update {
                    it.copy(
                        isAdaptingToViral = false,
                        viralAdaptError = msg,
                        toastMessage = msg
                    )
                }
            }
        }
    }

    fun clearViralAdaptation() {
        _uiState.update { it.copy(activeViralAdaptation = null, viralAdaptError = null) }
    }

    fun generateReelCover(
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        headlineOverride: String,
        badgeOverride: String
    ) {
        if (_uiState.value.isGeneratingCover) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingCover = true) }
            try {
                val file = ReelCoverExporter.renderThumbnailPng(
                    context = getApplication(),
                    clip = clip,
                    options = options,
                    headlineOverride = headlineOverride.ifBlank { null },
                    badgeOverride = badgeOverride.ifBlank { null }
                )
                _uiState.update {
                    it.copy(
                        isGeneratingCover = false,
                        generatedCoverFile = file,
                        toastMessage = "Miniature PNG 9:16 créée !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGeneratingCover = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Cover generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingCover = false,
                        toastMessage = "Erreur miniature : ${e.localizedMessage ?: "inconnue"}"
                    )
                }
            }
        }
    }

    fun saveCoverToGallery(file: File) {
        viewModelScope.launch {
            val res = ReelCoverExporter.saveImagesToGallery(getApplication(), listOf(file))
            when (res) {
                is ExportResult.Success -> _uiState.update { it.copy(toastMessage = res.message) }
                is ExportResult.Error -> _uiState.update { it.copy(toastMessage = res.message) }
            }
        }
    }

    fun shareCoverImage(file: File, clipTitle: String) {
        val res = ReelCoverExporter.shareImages(getApplication(), listOf(file), clipTitle)
        if (res is ExportResult.Error) {
            _uiState.update { it.copy(toastMessage = res.message) }
        }
    }

    fun generateCarouselSlides(
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        usePortrait4x5: Boolean,
        headlineOverride: String,
        badgeOverride: String
    ) {
        if (_uiState.value.isGeneratingCarousel) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingCarousel = true) }
            try {
                val files = ReelCoverExporter.renderCarouselSlidesPng(
                    context = getApplication(),
                    clip = clip,
                    options = options,
                    usePortrait4x5 = usePortrait4x5,
                    headlineOverride = headlineOverride.ifBlank { null },
                    badgeOverride = badgeOverride.ifBlank { null }
                )
                _uiState.update {
                    it.copy(
                        isGeneratingCarousel = false,
                        generatedCarouselFiles = files,
                        toastMessage = "${files.size} slides PNG prêtes pour TikTok/IG !"
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(isGeneratingCarousel = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Carousel generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingCarousel = false,
                        toastMessage = "Erreur carrousel : ${e.localizedMessage ?: "inconnue"}"
                    )
                }
            }
        }
    }

    fun saveCarouselToGallery(files: List<File>) {
        viewModelScope.launch {
            val res = ReelCoverExporter.saveImagesToGallery(getApplication(), files)
            when (res) {
                is ExportResult.Success -> _uiState.update { it.copy(toastMessage = res.message) }
                is ExportResult.Error -> _uiState.update { it.copy(toastMessage = res.message) }
            }
        }
    }

    fun shareCarouselImages(files: List<File>, clipTitle: String) {
        val res = ReelCoverExporter.shareImages(getApplication(), files, clipTitle)
        if (res is ExportResult.Error) {
            _uiState.update { it.copy(toastMessage = res.message) }
        }
    }

    fun toggleFavoriteTrack(trackId: String) {
        val updated = soundFavoritesStore.toggleFavorite(trackId)
        _uiState.update { it.copy(favoriteTrackIds = updated) }
    }

    fun togglePreviewLibraryTrack(pick: TrendingAudioPick) {
        val currentPreview = _uiState.value.previewingTrackId
        if (currentPreview == pick.id && playbackState.value.activeClipId == TRACK_PREVIEW_CLIP_ID && playbackState.value.isPlaying) {
            stopTrackPreview()
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(previewingTrackId = pick.id) }
            try {
                val previewFile = withContext(Dispatchers.IO) {
                    val wavBytes = SoundDesignMixer.synthesizePreviewWav(
                        style = pick.matchingBed,
                        durationSec = 5.0
                    )
                    val out = File(getApplication<Application>().cacheDir, "sawtdz_beat_preview.wav")
                    out.writeBytes(wavBytes)
                    out
                }
                player.togglePlay(TRACK_PREVIEW_CLIP_ID, previewFile.absolutePath, 5_000L)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(previewingTrackId = null) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Beat preview failed", e)
                _uiState.update {
                    it.copy(
                        previewingTrackId = null,
                        toastMessage = "Impossible d’écouter cet aperçu audio."
                    )
                }
            }
        }
    }

    fun stopTrackPreview() {
        if (playbackState.value.activeClipId == TRACK_PREVIEW_CLIP_ID) {
            player.stop()
        }
        _uiState.update { it.copy(previewingTrackId = null) }
    }

    // ---- 1-Tap Video Style Presets ----

    fun saveVideoStylePreset(name: String, options: ReelVideoOptions) {
        val refreshed = stylePresetStore.saveCustom(name = name, options = options)
        val created = refreshed.firstOrNull { !it.isBuiltIn }
        _uiState.update {
            it.copy(
                stylePresets = refreshed,
                activeStylePresetId = created?.id,
                toastMessage = "Preset « ${created?.name ?: name.trim()} » sauvegardé !"
            )
        }
    }

    fun deleteVideoStylePreset(presetId: String) {
        val refreshed = stylePresetStore.deleteCustom(presetId)
        _uiState.update { current ->
            current.copy(
                stylePresets = refreshed,
                activeStylePresetId = current.activeStylePresetId?.takeUnless { it == presetId },
                toastMessage = "Preset supprimé."
            )
        }
    }

    fun markActiveStylePreset(presetId: String?) {
        _uiState.update { it.copy(activeStylePresetId = presetId) }
    }

    // ---- Complete Video Project Drafts ----

    fun saveVideoProjectDraft(
        name: String,
        clipId: Long,
        options: ReelVideoOptions,
        galleryImageUris: List<String>
    ) {
        val draft = VideoProjectDraft.fromOptions(
            id = "draft_${System.currentTimeMillis()}",
            name = name,
            clipId = clipId,
            options = options,
            galleryImageUris = galleryImageUris
        )
        val refreshed = projectDraftStore.saveDraft(draft)
        _uiState.update {
            it.copy(
                projectDrafts = refreshed,
                toastMessage = "Brouillon « ${draft.name} » sauvegardé hors ligne !"
            )
        }
    }

    fun deleteVideoProjectDraft(draftId: String) {
        val refreshed = projectDraftStore.deleteDraft(draftId)
        _uiState.update {
            it.copy(
                projectDrafts = refreshed,
                toastMessage = "Brouillon supprimé."
            )
        }
    }

    // ---- Silence Cut Sensitivity & Published Reel Performance Journal ----

    fun selectSilencePreset(preset: SilenceCutPreset) {
        _uiState.update { it.copy(silencePreset = preset) }
    }

    fun saveReelPerformanceEntry(entry: ReelPerformanceEntry) {
        val refreshed = reelPerformanceStore.upsertEntry(entry)
        _uiState.update {
            it.copy(
                reelPerformanceEntries = refreshed,
                toastMessage = "Stats du Reel enregistrées !"
            )
        }
    }

    fun deleteReelPerformanceEntry(entryId: String) {
        val refreshed = reelPerformanceStore.deleteEntry(entryId)
        _uiState.update {
            it.copy(
                reelPerformanceEntries = refreshed,
                toastMessage = "Entrée supprimée du journal."
            )
        }
    }

    // ---- Subtitles (.SRT) & Plain Script (.TXT) Export ----

    fun exportSubtitlesSrt(clip: AudioClipEntity, options: ReelVideoOptions) {
        val res = ReelSubtitleExporter.exportAndShareSrt(getApplication(), clip, options)
        val msg = when (res) {
            is ExportResult.Success -> "Sous-titres ${res.message} prêts à partager !"
            is ExportResult.Error -> res.message
        }
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun exportPlainScriptTxt(clip: AudioClipEntity, options: ReelVideoOptions) {
        val res = ReelSubtitleExporter.exportAndSharePlainText(getApplication(), clip, options)
        val msg = when (res) {
            is ExportResult.Success -> "Texte ${res.message} prêt à partager !"
            is ExportResult.Error -> res.message
        }
        _uiState.update { it.copy(toastMessage = msg) }
    }

    // ---- 3-Part Cliffhanger Series Creator ----

    fun setSeriesSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showSeriesSheet = visible, seriesError = null) }
    }

    fun onSeriesTopicChanged(topic: String) {
        _uiState.update { it.copy(seriesTopic = topic, seriesError = null) }
    }

    fun generateThreePartSeries() {
        val snapshot = _uiState.value
        if (snapshot.isGeneratingSeries || snapshot.seriesTopic.isBlank()) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isGeneratingSeries = true, seriesError = null)
            }
            try {
                val episodes = aiService.generateThreePartSeries(
                    topic = snapshot.seriesTopic,
                    dialect = snapshot.selectedDialect,
                    tone = snapshot.selectedTone
                )
                _uiState.update {
                    it.copy(
                        isGeneratingSeries = false,
                        seriesEpisodes = episodes,
                        toastMessage = "Série 3 épisodes prête !"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "generateThreePartSeries failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingSeries = false,
                        seriesError = aiService.friendlyErrorMessage(e)
                    )
                }
            }
        }
    }

    fun loadSeriesEpisodeIntoStudio(episode: SeriesEpisode) {
        val hook = ViralHook(
            id = "series_p${episode.partNumber}_${System.currentTimeMillis()}",
            triggerLabel = "Partie ${episode.partNumber}/3",
            headlineAr = episode.hookHeadlineAr.take(46),
            subtitleFr = episode.titleFr.take(48)
        )
        _uiState.update {
            it.copy(
                darijaArabic = episode.scriptAr,
                sourceText = "${episode.titleFr} — ${episode.summaryFr}",
                clipTitle = "Partie ${episode.partNumber}/3 · ${episode.titleFr.take(22)}",
                pendingVideoHookOverride = hook,
                showSeriesSheet = false,
                activeTab = AppTab.STUDIO,
                toastMessage = "Partie ${episode.partNumber}/3 chargée dans Studio !"
            )
        }
    }

    fun updatePendingReelMedia(transform: (com.example.data.model.PendingReelMediaDraft) -> com.example.data.model.PendingReelMediaDraft) {
        _uiState.update { current ->
            current.copy(pendingReelMedia = transform(current.pendingReelMedia))
        }
    }

    override fun onCleared() {
        expressJob?.cancel()
        videoRenderJob?.cancel()
        voiceRecorder.release()
        localTtsEngine.release()
        player.release()
        super.onCleared()
    }

    companion object {
        private const val TAG = "SawtDzViewModel"
        const val MIX_PREVIEW_CLIP_ID = -999_001L
        const val TRACK_PREVIEW_CLIP_ID = -999_002L
    }
}
