package com.example.ui.state

import com.example.data.ai.GeneratedSceneAsset
import com.example.data.audio.SilenceCutPreset
import com.example.data.local.BuiltInStylePresets
import com.example.data.local.CreatorProfile
import com.example.data.local.PublishChecklistState
import com.example.data.local.ReelPerformanceEntry
import com.example.data.local.VideoProjectDraft
import com.example.data.local.VideoStylePreset
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.DarijaCatalog
import com.example.data.model.DarijaVoice
import com.example.data.model.DeliveryPace
import com.example.data.model.DialectRegion
import com.example.data.model.DialogueLine
import com.example.data.model.DialoguePresetCatalog
import com.example.data.model.ExpressPipelineState
import com.example.data.model.HookAngle
import com.example.data.model.HookAssistantPhase
import com.example.data.model.HookGoal
import com.example.data.model.HookPlatform
import com.example.data.model.PendingReelMediaDraft
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelDuration
import com.example.data.model.ReelFullScriptKit
import com.example.data.model.SavedHookEntity
import com.example.data.model.SavedVideoItem
import com.example.data.model.SeriesEpisode
import com.example.data.model.SeriesTopicCatalog
import com.example.data.model.SmartViralHook
import com.example.data.model.DiscoveredViralTrend
import com.example.data.model.SpeechTone
import com.example.data.model.ViralAdaptationResult
import com.example.data.model.ViralHook
import com.example.data.model.VocalEffect
import com.example.data.model.VoiceEngineMode
import com.example.data.model.WeeklyReelPlanItem
import java.io.File

enum class AppTab {
    STUDIO,
    HOOKS,
    VOCAL,
    VIDEO,
    LIBRARY
}

sealed interface StudioPhase {
    data object Idle : StudioPhase
    data object Adapting : StudioPhase
    data object Synthesizing : StudioPhase
    data class Error(val message: String) : StudioPhase
}

data class SawtDzUiState(
    val activeTab: AppTab = AppTab.STUDIO,
    val sourceText: String = "",
    val clipTitle: String = "",
    val darijaArabic: String = "",
    val darijaArabizi: String = "",
    val selectedVoice: DarijaVoice = DarijaCatalog.voices.first(),
    val selectedDialect: DialectRegion = DialectRegion.ALGIERS,
    val selectedTone: SpeechTone = SpeechTone.ENERGETIC,
    val selectedPace: DeliveryPace = DeliveryPace.FAST_REEL,
    val selectedCategory: ClipCategory = ClipCategory.REELS,
    val engineMode: VoiceEngineMode = VoiceEngineMode.AI_CLOUD,
    val phase: StudioPhase = StudioPhase.Idle,
    val lastGeneratedClip: AudioClipEntity? = null,
    val vocalTitle: String = "",
    val vocalNote: String = "",
    val vocalCategory: ClipCategory = ClipCategory.REELS,
    val selectedVocalEffect: VocalEffect = VocalEffect.NORMAL,
    val isSavingVocal: Boolean = false,
    val isExporting: Boolean = false,
    val reelSelectedClipId: Long? = null,
    val reelTargetClip: AudioClipEntity? = null,
    val isRenderingVideo: Boolean = false,
    val videoRenderProgress: Float = 0f,
    val generatedVideoFile: File? = null,
    val savedVideos: List<SavedVideoItem> = emptyList(),
    val videoError: String? = null,
    val isGeneratingScenes: Boolean = false,
    val sceneGenerationStatus: String = "",
    val sceneGenerationProgress: Float = 0f,
    val sceneGenerationError: String? = null,
    val generatedSceneUrisByClipId: Map<Long, List<GeneratedSceneAsset>> = emptyMap(),
    val aiHooksByClipId: Map<Long, List<ViralHook>> = emptyMap(),
    val isGeneratingHooks: Boolean = false,
    val hookTopic: String = "",
    val hookNiche: String = "E-commerce DZ",
    val hookPlatform: HookPlatform = HookPlatform.TIKTOK,
    val hookGoal: HookGoal = HookGoal.FOLLOWERS,
    val hookAngle: HookAngle = HookAngle.ALL,
    val hookAssistantPhase: HookAssistantPhase = HookAssistantPhase.Idle,
    val hookStrategyNote: String = "",
    val generatedSmartHooks: List<SmartViralHook> = emptyList(),
    val hookRefinementCount: Int = 0,
    val selectedReelDuration: ReelDuration = ReelDuration.MEDIUM_30,
    val scriptKitsByHookId: Map<String, ReelFullScriptKit> = emptyMap(),
    val activeScriptKit: ReelFullScriptKit? = null,
    val isGeneratingScriptKit: Boolean = false,
    val scriptKitError: String? = null,
    val expressPipeline: ExpressPipelineState = ExpressPipelineState(),
    val activePublicationKit: ReelFullScriptKit? = null,
    val isGeneratingPublicationKit: Boolean = false,
    val creatorProfile: CreatorProfile = CreatorProfile(),
    val showCreatorProfileSheet: Boolean = false,
    val weeklyPlan: List<WeeklyReelPlanItem> = emptyList(),
    val weeklyStreakCount: Int = 0,
    val isGeneratingWeeklyPlan: Boolean = false,
    val weeklyPlanError: String? = null,
    val isPreparingMixPreview: Boolean = false,
    val isTrimmingAudio: Boolean = false,
    val publishChecklist: PublishChecklistState = PublishChecklistState(),
    val isDiscoveringTrends: Boolean = false,
    val discoveredViralTrends: List<DiscoveredViralTrend> = emptyList(),
    val trendError: String? = null,
    val isAdaptingToViral: Boolean = false,
    val activeViralAdaptation: ViralAdaptationResult? = null,
    val viralAdaptError: String? = null,
    val isGeneratingCover: Boolean = false,
    val generatedCoverFile: File? = null,
    val isGeneratingCarousel: Boolean = false,
    val generatedCarouselFiles: List<File> = emptyList(),
    val favoriteTrackIds: Set<String> = emptySet(),
    val previewingTrackId: String? = null,
    val showDialogueSheet: Boolean = false,
    val dialogueVoiceA: DarijaVoice = DarijaCatalog.voices.firstOrNull { it.id == "amine" } ?: DarijaCatalog.voices.first(),
    val dialogueVoiceB: DarijaVoice = DarijaCatalog.voices.firstOrNull { it.id == "amira" } ?: DarijaCatalog.voices.last(),
    val dialogueTopic: String = DialoguePresetCatalog.presets.first().topicHint,
    val dialogueLines: List<DialogueLine> = DialoguePresetCatalog.presets.first().starterLines,
    val isGeneratingDialogueScript: Boolean = false,
    val isSynthesizingDialogue: Boolean = false,
    val dialogueSynthesisStatus: String = "",
    val dialogueError: String? = null,
    val isDuplicatingHookVoice: Boolean = false,
    val isExtendingScriptForMusic: Boolean = false,
    val extendedScriptSuggestionAr: String? = null,
    val extendedScriptSuggestionFr: String? = null,
    val stylePresets: List<VideoStylePreset> = BuiltInStylePresets.all,
    val activeStylePresetId: String? = null,
    val projectDrafts: List<VideoProjectDraft> = emptyList(),
    val reelPerformanceEntries: List<ReelPerformanceEntry> = emptyList(),
    val silencePreset: SilenceCutPreset = SilenceCutPreset.TIKTOK,
    val showSeriesSheet: Boolean = false,
    val seriesTopic: String = SeriesTopicCatalog.quickTopics.first(),
    val seriesEpisodes: List<SeriesEpisode> = SeriesTopicCatalog.starterEpisodes,
    val isGeneratingSeries: Boolean = false,
    val seriesError: String? = null,
    val savedHooks: List<SavedHookEntity> = emptyList(),
    val pendingVideoHookOverride: ViralHook? = null,
    val pendingReelMedia: PendingReelMediaDraft = PendingReelMediaDraft(),
    val lastRecordedClip: AudioClipEntity? = null,
    val clips: List<AudioClipEntity> = emptyList(),
    val searchQuery: String = "",
    val filterDialectId: String? = null,
    val filterCategoryId: String? = null,
    val filterFavoritesOnly: Boolean = false,
    val showVoiceSheet: Boolean = false,
    val darkModeOverride: Boolean? = null,
    val toastMessage: String? = null
)
