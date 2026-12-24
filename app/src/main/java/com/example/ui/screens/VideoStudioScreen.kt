package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.AudioTrimmerProcessor
import com.example.data.audio.HookSfxType
import com.example.data.audio.LocalVideoClipInspector
import com.example.data.audio.PlaybackState
import com.example.data.audio.SilenceAnalysis
import com.example.data.audio.SilenceCutPreset
import com.example.data.audio.TrendingAudioCatalog
import com.example.data.audio.WavAudioUtils
import com.example.data.local.BuiltInStylePresets
import com.example.data.local.CreatorProfile
import com.example.data.local.PublishChecklistState
import com.example.data.local.PublishReminderPreset
import com.example.data.local.ReelPerformanceEntry
import com.example.data.local.VideoProjectDraft
import com.example.data.local.VideoStylePreset
import com.example.data.model.AudioClipEntity
import com.example.data.model.CaptionPosition
import com.example.data.model.CinemaColorGrade
import com.example.data.model.ClipSourceKind
import com.example.data.model.DarijaCatalog
import com.example.data.model.DialectRegion
import com.example.data.model.ImportedClipItem
import com.example.data.model.ImportedClipPlanner
import com.example.data.model.KaraokeColorStyle
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelExportQuality
import com.example.data.model.ReelFullScriptKit
import com.example.data.ai.GeneratedSceneAsset
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelPhotoPackCatalog
import com.example.data.model.ReelSubtitleEngine
import com.example.data.model.ReelVideoOptions
import com.example.data.model.ReelVisualTheme
import com.example.data.model.SavedVideoItem
import com.example.data.model.SlideTransitionStyle
import com.example.data.model.SlideshowMath
import com.example.data.audio.LocalAudioDecoder
import com.example.data.model.DiscoveredViralTrend
import com.example.data.model.HookPlatform
import com.example.data.model.ViralAdaptationResult
import com.example.data.model.ViralFixType
import com.example.data.model.ViralFormatBlueprint
import com.example.data.model.ViralHook
import com.example.data.model.ViralHookLibrary
import com.example.data.model.ViralScoreEngine
import com.example.ui.components.AudioTrimEditorCard
import com.example.ui.components.CinemaGradeAndGrainCard
import com.example.ui.components.CollapsibleSectionCard
import com.example.data.audio.MusicSyncEngine
import com.example.data.audio.TrendingAudioPick
import com.example.ui.components.CoverAndCarouselCard
import com.example.ui.components.FollowerMagnetCard
import com.example.ui.components.ImportedClipsCard
import com.example.ui.components.MusicSyncControlsCard
import com.example.ui.components.ProjectDraftsBar
import com.example.ui.components.PublicationKitCard
import com.example.ui.components.PublishChecklistCard
import com.example.ui.components.ReelPerformanceDialog
import com.example.ui.components.SafeZoneOverlay
import com.example.ui.components.SoundLibrarySheet
import com.example.ui.components.StylePresetsBar
import com.example.ui.components.VideoPreviewDialog
import com.example.ui.components.ViralScoreAuditCard
import com.example.ui.components.ViralTrendAdapterCard
import com.example.ui.theme.CairoArabicFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun VideoStudioScreen(
    clips: List<AudioClipEntity>,
    selectedClipId: Long?,
    savedVideos: List<SavedVideoItem>,
    playbackState: PlaybackState,
    isRendering: Boolean,
    renderProgress: Float,
    generatedVideoFile: File?,
    videoError: String?,
    aiHooksByClipId: Map<Long, List<ViralHook>>,
    isGeneratingHooks: Boolean,
    onGenerateAiHooks: (AudioClipEntity) -> Unit,
    externalHookOverride: ViralHook? = null,
    onConsumeExternalHookOverride: () -> Unit = {},
    activePublicationKit: ReelFullScriptKit? = null,
    isGeneratingPublicationKit: Boolean = false,
    onGeneratePublicationKit: (AudioClipEntity, String) -> Unit = { _, _ -> },
    onCopiedNotice: (String) -> Unit = {},
    onSelectClip: (AudioClipEntity) -> Unit,
    onTogglePlayClip: (AudioClipEntity) -> Unit,
    onGenerateVideo: (AudioClipEntity, ReelVideoOptions) -> Unit,
    onCancelRender: () -> Unit,
    onResetGenerated: () -> Unit,
    onShareVideo: (File, AudioClipEntity?) -> Unit,
    onSaveVideoToGallery: (File, AudioClipEntity?, ReelAspectRatio) -> Unit,
    onExportVideoAs: (File, AudioClipEntity?, ReelAspectRatio) -> Unit,
    onDeleteSavedVideo: (SavedVideoItem) -> Unit,
    onGoToStudio: () -> Unit,
    onGoToVocal: () -> Unit,
    creatorProfile: CreatorProfile = CreatorProfile(),
    onOpenCreatorProfile: () -> Unit = {},
    isPreparingMixPreview: Boolean = false,
    isMixPreviewPlaying: Boolean = false,
    onTogglePreviewMix: (AudioClipEntity, ReelVideoOptions) -> Unit = { _, _ -> },
    isGeneratingScenes: Boolean = false,
    sceneGenerationStatus: String = "",
    sceneGenerationProgress: Float = 0f,
    sceneGenerationError: String? = null,
    generatedSceneUrisByClipId: Map<Long, List<GeneratedSceneAsset>> = emptyMap(),
    onGenerateAiScenes: (AudioClipEntity, ReelAspectRatio) -> Unit = { _, _ -> },
    onClearAiScenes: (Long) -> Unit = {},
    onDuplicateAsVariant: (AudioClipEntity, ReelVideoOptions) -> Unit = { _, _ -> },
    isTrimmingAudio: Boolean = false,
    onTrimAndSaveClip: (AudioClipEntity, Float, Float, Boolean) -> Unit = { _, _, _, _ -> },
    publishChecklist: PublishChecklistState = PublishChecklistState(),
    onToggleChecklistItem: (String) -> Unit = {},
    onResetChecklist: () -> Unit = {},
    onScheduleReminder: (PublishReminderPreset, String) -> Unit = { _, _ -> },
    onCancelReminder: () -> Unit = {},
    defaultViralNiche: String = "E-commerce DZ",
    defaultViralPlatform: HookPlatform = HookPlatform.TIKTOK,
    isDiscoveringTrends: Boolean = false,
    discoveredViralTrends: List<DiscoveredViralTrend> = emptyList(),
    trendError: String? = null,
    isAdaptingToViral: Boolean = false,
    activeViralAdaptation: ViralAdaptationResult? = null,
    viralAdaptError: String? = null,
    onDiscoverTrends: (String, HookPlatform) -> Unit = { _, _ -> },
    onAdaptToViralBlueprint: (AudioClipEntity, ViralFormatBlueprint) -> Unit = { _, _ -> },
    onClearViralAdaptation: () -> Unit = {},
    isGeneratingCover: Boolean = false,
    generatedCoverFile: File? = null,
    isGeneratingCarousel: Boolean = false,
    generatedCarouselFiles: List<File> = emptyList(),
    onGenerateCover: (AudioClipEntity, ReelVideoOptions, String, String) -> Unit = { _, _, _, _ -> },
    onSaveCover: (File) -> Unit = {},
    onShareCover: (File, String) -> Unit = { _, _ -> },
    onGenerateCarousel: (AudioClipEntity, ReelVideoOptions, Boolean, String, String) -> Unit = { _, _, _, _, _ -> },
    onSaveCarousel: (List<File>) -> Unit = {},
    onShareCarousel: (List<File>, String) -> Unit = { _, _ -> },
    favoriteTrackIds: Set<String> = emptySet(),
    previewingTrackId: String? = null,
    onToggleFavoriteTrack: (String) -> Unit = {},
    onTogglePreviewTrack: (TrendingAudioPick) -> Unit = {},
    onStopTrackPreview: () -> Unit = {},
    isDuplicatingHookVoice: Boolean = false,
    onDuplicateWithNewHookAndVoice: (AudioClipEntity, String) -> Unit = { _, _ -> },
    onOpenDialogueSheet: () -> Unit = {},
    isExtendingScriptForMusic: Boolean = false,
    extendedScriptSuggestionAr: String? = null,
    extendedScriptSuggestionFr: String? = null,
    onExtendScriptForMusic: (AudioClipEntity, Int) -> Unit = { _, _ -> },
    onApplyExtendedScript: (AudioClipEntity) -> Unit = {},
    onDismissExtendedScript: () -> Unit = {},
    stylePresets: List<VideoStylePreset> = BuiltInStylePresets.all,
    activeStylePresetId: String? = null,
    onSaveStylePreset: (String, ReelVideoOptions) -> Unit = { _, _ -> },
    onDeleteStylePreset: (String) -> Unit = {},
    onSelectStylePreset: (String?) -> Unit = {},
    projectDrafts: List<VideoProjectDraft> = emptyList(),
    onSaveProjectDraft: (String, Long, ReelVideoOptions, List<String>) -> Unit = { _, _, _, _ -> },
    onDeleteProjectDraft: (String) -> Unit = {},
    onExportSubtitlesSrt: (AudioClipEntity, ReelVideoOptions) -> Unit = { _, _ -> },
    onExportPlainScriptTxt: (AudioClipEntity, ReelVideoOptions) -> Unit = { _, _ -> },
    silencePreset: SilenceCutPreset = SilenceCutPreset.TIKTOK,
    onSelectSilencePreset: (SilenceCutPreset) -> Unit = {},
    onSaveReelPerformance: (ReelPerformanceEntry) -> Unit = {},
    onOpenSeriesSheet: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val selectedClip = remember(clips, selectedClipId) {
        clips.firstOrNull { it.id == selectedClipId } ?: clips.firstOrNull()
    }

    var videoToDelete by remember { mutableStateOf<SavedVideoItem?>(null) }
    var previewVideoTarget by remember { mutableStateOf<Pair<File, ReelAspectRatio>?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.video_studio_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.video_studio_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (savedVideos.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${savedVideos.size} MP4",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenCreatorProfile,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .testTag("video_open_creator_profile")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = "Profil créateur par défaut",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (selectedClip == null) {
                EmptyVideoStudioState(
                    onGoToStudio = onGoToStudio,
                    onGoToVocal = onGoToVocal
                )
            } else {
                val localHooks = remember(selectedClip.id, selectedClip.category, selectedClip.sourceText, selectedClip.darijaArabic) {
                    ViralHookLibrary.suggestFor(selectedClip)
                }
                val aiHooks = aiHooksByClipId[selectedClip.id].orEmpty()
                val allHooks = remember(aiHooks, localHooks) { aiHooks + localHooks }
                val defaultHook = remember(selectedClip.id, allHooks) { allHooks.first() }

                var aspectRatio by remember(selectedClip.id, creatorProfile.defaultAspectRatioId) {
                    mutableStateOf(creatorProfile.defaultAspectRatio)
                }
                var theme by remember(selectedClip.id, creatorProfile.defaultThemeId) {
                    mutableStateOf(creatorProfile.defaultTheme)
                }
                var transitionStyle by remember(selectedClip.id, creatorProfile.defaultTransitionStyleId) {
                    mutableStateOf(creatorProfile.defaultTransitionStyle)
                }
                var enableHookZoomPunch by remember(selectedClip.id) { mutableStateOf(true) }
                var enableViralPacingReset by remember(selectedClip.id) { mutableStateOf(false) }
                var colorGrade by remember(selectedClip.id, creatorProfile.defaultColorGradeId) {
                    mutableStateOf(creatorProfile.defaultColorGrade)
                }
                var enableFilmGrain by remember(selectedClip.id, creatorProfile.defaultFilmGrainEnabled) {
                    mutableStateOf(creatorProfile.defaultFilmGrainEnabled)
                }
                var filmGrainIntensity by remember(selectedClip.id) { mutableStateOf(0.16f) }
                var vignetteIntensity by remember(selectedClip.id) { mutableStateOf(0.24f) }
                var trimStartFraction by remember(selectedClip.id) { mutableStateOf(0f) }
                var trimEndFraction by remember(selectedClip.id) { mutableStateOf(1f) }
                var trimRemoveSilences by remember(selectedClip.id) { mutableStateOf(false) }

                // Collapsible fast-mode flags (collapsed by default for a clean quick workflow)
                var expandViralScore by remember(selectedClip.id) { mutableStateOf(false) }
                var expandFollowerMagnet by remember(selectedClip.id) { mutableStateOf(false) }
                var expandCoverCarousel by remember(selectedClip.id) { mutableStateOf(false) }
                var expandViralAdapter by remember(selectedClip.id) { mutableStateOf(false) }
                var expandOverlays by remember(selectedClip.id) { mutableStateOf(false) }
                var expandHooks by remember(selectedClip.id) { mutableStateOf(false) }
                var expandCinemaGrade by remember(selectedClip.id) { mutableStateOf(false) }
                var expandAudioTrim by remember(selectedClip.id) { mutableStateOf(false) }
                var expandSoundDesign by remember(selectedClip.id) { mutableStateOf(false) }
                var expandChecklist by remember(selectedClip.id) { mutableStateOf(false) }
                var showSoundLibrarySheet by remember { mutableStateOf(false) }
                var showSafeZoneOverlay by remember { mutableStateOf(false) }
                var showCommentPrompt by remember(selectedClip.id) { mutableStateOf(false) }
                var commentPromptText by remember(selectedClip.id) { mutableStateOf("واش رايك؟ جاوب فالتعليقات!") }
                var showSaveBadge by remember(selectedClip.id) { mutableStateOf(false) }
                var enableDoubleTapCue by remember(selectedClip.id) { mutableStateOf(false) }
                var enableKineticCta by remember(selectedClip.id) { mutableStateOf(true) }
                var customMusicUri by remember(selectedClip.id) { mutableStateOf<String?>(null) }
                var customMusicTitle by remember(selectedClip.id) { mutableStateOf("") }
                var customMusicDurationMs by remember(selectedClip.id) { mutableStateOf(0L) }
                var musicStartOffsetMs by remember(selectedClip.id) { mutableStateOf(0L) }
                var matchVideoToMusic by remember(selectedClip.id) { mutableStateOf(false) }
                var trimMusicToVoiceEnd by remember(selectedClip.id) { mutableStateOf(false) }
                var trimMusicTo90s by remember(selectedClip.id) { mutableStateOf(false) }
                var detectedBeatMs by remember(selectedClip.id) { mutableStateOf<List<Long>>(emptyList()) }
                var isAnalyzingBeats by remember(selectedClip.id) { mutableStateOf(false) }

                // Read exact duration + run native PCM onset beat detection off main thread whenever MP3 changes
                LaunchedEffect(customMusicUri) {
                    val uriStr = customMusicUri
                    if (uriStr.isNullOrBlank()) {
                        customMusicDurationMs = 0L
                        musicStartOffsetMs = 0L
                        detectedBeatMs = emptyList()
                        isAnalyzingBeats = false
                        return@LaunchedEffect
                    }
                    isAnalyzingBeats = true
                    val parsedUri = Uri.parse(uriStr)
                    val duration = withContext(Dispatchers.IO) {
                        LocalAudioDecoder.queryDurationMs(context, parsedUri) ?: 0L
                    }
                    customMusicDurationMs = duration
                    val analyzeSec = ((duration / 1000L).toInt() + 2).coerceIn(95, 240)
                    val beats = withContext(Dispatchers.Default) {
                        val pcm = withContext(Dispatchers.IO) {
                            runCatching {
                                LocalAudioDecoder.decodeUriToPcm(
                                    context = context,
                                    uri = parsedUri,
                                    targetSampleRate = 16_000,
                                    targetChannels = 1,
                                    maxDurationSeconds = analyzeSec
                                )
                            }.getOrNull()
                        }
                        if (pcm != null) {
                            MusicSyncEngine.detectBeatTimestampsMs(
                                pcmBytes = pcm,
                                sampleRate = 16_000,
                                channels = 1,
                                maxDurationMs = analyzeSec * 1000L
                            )
                        } else emptyList()
                    }
                    detectedBeatMs = beats
                    isAnalyzingBeats = false
                }

                val audioPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        runCatching {
                            context.contentResolver.takePersistableUriPermission(
                                uri,
                                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        customMusicUri = uri.toString()
                        customMusicTitle = LocalAudioDecoder.queryDisplayName(context, uri)
                        musicStartOffsetMs = 0L
                        matchVideoToMusic = true
                        trimMusicToVoiceEnd = false
                        trimMusicTo90s = false
                        detectedBeatMs = emptyList()
                        expandSoundDesign = true
                        onDismissExtendedScript()
                        onResetGenerated()
                        onCopiedNotice("Musique importée : $customMusicTitle")
                    }
                }
                var hookHeadline by remember(selectedClip.id) { mutableStateOf(defaultHook.headlineAr) }
                var hookTriggerLabel by remember(selectedClip.id) { mutableStateOf(defaultHook.triggerLabel) }
                LaunchedEffect(externalHookOverride) {
                    val override = externalHookOverride ?: return@LaunchedEffect
                    hookHeadline = override.headlineAr
                    hookTriggerLabel = override.triggerLabel
                    onConsumeExternalHookOverride()
                }
                val startWithText = !creatorProfile.defaultCleanMode
                var showBranding by remember(selectedClip.id, creatorProfile.defaultCleanMode) { mutableStateOf(false) }
                var showHookOverlay by remember(selectedClip.id, creatorProfile.defaultCleanMode) { mutableStateOf(startWithText) }
                var showFollowCta by remember(selectedClip.id, creatorProfile.defaultCleanMode) { mutableStateOf(startWithText) }
                var followCtaText by remember(selectedClip.id, creatorProfile.defaultCtaText) {
                    mutableStateOf(creatorProfile.defaultCtaText)
                }
                var subtitleText by remember(selectedClip.id) {
                    mutableStateOf(selectedClip.darijaArabic.ifBlank { selectedClip.sourceText })
                }
                var secondaryText by remember(selectedClip.id) { mutableStateOf(selectedClip.darijaArabizi) }
                var showArabic by remember(selectedClip.id, creatorProfile.defaultCleanMode) { mutableStateOf(startWithText) }
                var showSecondary by remember(selectedClip.id, creatorProfile.defaultCleanMode) {
                    mutableStateOf(startWithText && selectedClip.darijaArabizi.isNotBlank())
                }
                var karaokeSubtitles by remember(selectedClip.id) { mutableStateOf(true) }
                var karaokeStyle by remember(selectedClip.id) { mutableStateOf(KaraokeColorStyle.THEME) }
                var showWaveform by remember(selectedClip.id) { mutableStateOf(false) }
                var showProgressBar by remember(selectedClip.id, creatorProfile.defaultCleanMode) { mutableStateOf(startWithText) }
                var showHandle by remember(selectedClip.id, creatorProfile.defaultCleanMode, creatorProfile.handleText) {
                    mutableStateOf(startWithText && creatorProfile.handleText.isNotBlank())
                }
                var captionPosition by remember(selectedClip.id) { mutableStateOf(CaptionPosition.BOTTOM) }
                var handleText by remember(creatorProfile.handleText) { mutableStateOf(creatorProfile.handleText) }
                var hookSfx by remember(selectedClip.id, creatorProfile.defaultHookSfxId) {
                    mutableStateOf(creatorProfile.defaultHookSfx)
                }
                var ambientBed by remember(selectedClip.id, creatorProfile.defaultAmbientBedId) {
                    mutableStateOf(creatorProfile.defaultAmbientBed)
                }
                var ambientVolume by remember(selectedClip.id) { mutableStateOf(0.14f) }
                var photoPack by remember(selectedClip.id, creatorProfile.defaultPhotoPackId) {
                    mutableStateOf(creatorProfile.defaultPhotoPack)
                }
                var galleryImageUris by remember(selectedClip.id) { mutableStateOf<List<String>>(emptyList()) }
                val aiScenes = generatedSceneUrisByClipId[selectedClip.id].orEmpty()
                val backgroundImageUris = remember(galleryImageUris, aiScenes) {
                    if (galleryImageUris.isNotEmpty()) galleryImageUris else aiScenes.map { it.uriString }
                }
                // 0 = 0-3s Hook Burst, 1 = Corps, 2 = Fin CTA
                var previewMoment by remember(selectedClip.id) { mutableStateOf(0) }

                val bundledResIds = remember(photoPack, selectedClip.id, selectedClip.category) {
                    ReelPhotoPackCatalog.resolveFor(photoPack, selectedClip)
                }

                val coroutineScope = rememberCoroutineScope()
                var importedClips by remember(selectedClip.id) { mutableStateOf<List<ImportedClipItem>>(emptyList()) }
                var muteImportedClipsAudio by remember(selectedClip.id) { mutableStateOf(true) }
                var keepBestClipsOnly by remember(selectedClip.id) { mutableStateOf(false) }
                var enableClipCutTransitions by remember(selectedClip.id) { mutableStateOf(true) }
                var normalizeVoiceLoudness by remember(selectedClip.id) { mutableStateOf(true) }
                var exportQuality by remember(selectedClip.id) { mutableStateOf(ReelExportQuality.FAST_720P) }
                var enableOutroCard by remember(selectedClip.id) { mutableStateOf(false) }
                var outroTitle by remember(selectedClip.id) { mutableStateOf("تابعني للمزيد !") }
                var outroSubtitle by remember(selectedClip.id) { mutableStateOf("بارطاجي الفيديو مع صحابك") }
                var showStatsDialog by remember { mutableStateOf(false) }
                var silenceAnalysis by remember(selectedClip.id) { mutableStateOf<SilenceAnalysis?>(null) }

                LaunchedEffect(
                    selectedClip.filePath,
                    trimStartFraction,
                    trimEndFraction,
                    trimRemoveSilences,
                    silencePreset
                ) {
                    if (!trimRemoveSilences) {
                        silenceAnalysis = null
                    } else {
                        silenceAnalysis = withContext(Dispatchers.IO) {
                            val file = File(selectedClip.filePath)
                            if (!file.exists()) return@withContext null
                            AudioTrimmerProcessor.analyzeSilences(
                                wavBytes = file.readBytes(),
                                startFraction = trimStartFraction,
                                endFraction = trimEndFraction,
                                preset = silencePreset
                            )
                        }
                    }
                }

                val multiClipPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickMultipleVisualMedia(ImportedClipPlanner.MAX_IMPORTED_CLIPS)
                ) { uris: List<Uri> ->
                    if (uris.isNotEmpty()) {
                        coroutineScope.launch {
                            val existingUris = importedClips.map { it.uriString }.toSet()
                            val remaining = (ImportedClipPlanner.MAX_IMPORTED_CLIPS - importedClips.size).coerceAtLeast(0)
                            val newUris = uris.filterNot { it.toString() in existingUris }.take(remaining)
                            if (newUris.isNotEmpty()) {
                                val inspected = withContext(Dispatchers.IO) {
                                    newUris.map { uri ->
                                        runCatching {
                                            context.contentResolver.takePersistableUriPermission(
                                                uri,
                                                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                            )
                                        }
                                        LocalVideoClipInspector.inspectUri(context, uri)
                                    }
                                }
                                importedClips = (importedClips + inspected).take(ImportedClipPlanner.MAX_IMPORTED_CLIPS)
                                onResetGenerated()
                                onCopiedNotice("${inspected.size} clip(s) importé(s) hors ligne !")
                            }
                        }
                    }
                }

                val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickMultipleVisualMedia(ReelVideoOptions.MAX_SLIDESHOW_PHOTOS)
                ) { uris: List<Uri> ->
                    if (uris.isNotEmpty()) {
                        val added = uris.map { it.toString() }
                        galleryImageUris = (galleryImageUris + added)
                            .distinct()
                            .take(ReelVideoOptions.MAX_SLIDESHOW_PHOTOS)
                        onResetGenerated()
                    }
                }

                val previewBitmaps by produceState<List<ImageBitmap>>(
                    initialValue = emptyList(),
                    backgroundImageUris,
                    bundledResIds
                ) {
                    value = withContext(Dispatchers.IO) {
                        val targetMaxPx = if (backgroundImageUris.size > 10) 360 else 540
                        if (backgroundImageUris.isNotEmpty()) {
                            backgroundImageUris.mapNotNull { uriStr ->
                                runCatching {
                                    val uri = Uri.parse(uriStr)
                                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    context.contentResolver.openInputStream(uri)?.use { stream ->
                                        BitmapFactory.decodeStream(stream, null, bounds)
                                    }
                                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                                    var sample = 1
                                    while (maxDim / sample > targetMaxPx * 2) sample *= 2
                                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                                    context.contentResolver.openInputStream(uri)?.use { stream ->
                                        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                                    }
                                }.getOrNull()
                            }
                        } else {
                            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                            bundledResIds.mapNotNull { resId ->
                                runCatching {
                                    BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
                                }.getOrNull()
                            }
                        }
                    }
                }

                val options = ReelVideoOptions(
                    aspectRatio = aspectRatio,
                    theme = theme,
                    hookHeadline = hookHeadline,
                    hookTriggerLabel = hookTriggerLabel,
                    hookDurationMs = 3_000L,
                    showHookAlwaysSmall = true,
                    showBranding = showBranding,
                    showHookOverlay = showHookOverlay,
                    showFollowCta = showFollowCta,
                    followCtaText = followCtaText,
                    enableKineticCta = enableKineticCta,
                    showCommentPrompt = showCommentPrompt,
                    commentPromptText = commentPromptText,
                    showSaveBadge = showSaveBadge,
                    enableDoubleTapCue = enableDoubleTapCue,
                    subtitleText = subtitleText,
                    secondaryText = secondaryText,
                    showArabicSubtitle = showArabic,
                    showSecondarySubtitle = showSecondary,
                    karaokeSubtitles = karaokeSubtitles,
                    karaokeStyle = karaokeStyle,
                    showWaveform = showWaveform,
                    showProgressBar = showProgressBar,
                    showHandle = showHandle,
                    captionPosition = captionPosition,
                    handleText = handleText,
                    photoPackId = photoPack.id,
                    transitionStyle = transitionStyle,
                    enableHookZoomPunch = enableHookZoomPunch,
                    enableViralPacingReset = enableViralPacingReset,
                    colorGrade = colorGrade,
                    enableFilmGrain = enableFilmGrain,
                    filmGrainIntensity = filmGrainIntensity,
                    vignetteIntensity = vignetteIntensity,
                    backgroundDrawableResIds = if (backgroundImageUris.isEmpty()) bundledResIds else emptyList(),
                    backgroundImageUri = backgroundImageUris.firstOrNull(),
                    backgroundImageUris = backgroundImageUris,
                    importedClips = importedClips,
                    muteImportedClipsAudio = muteImportedClipsAudio,
                    keepBestClipsOnly = keepBestClipsOnly,
                    normalizeVoiceLoudness = normalizeVoiceLoudness,
                    enableClipCutTransitions = enableClipCutTransitions,
                    exportQuality = exportQuality,
                    enableOutroCard = enableOutroCard,
                    outroTitle = outroTitle,
                    outroSubtitle = outroSubtitle,
                    hookSfx = hookSfx,
                    ambientBed = ambientBed,
                    ambientVolume = ambientVolume,
                    customMusicUri = customMusicUri,
                    customMusicTitle = customMusicTitle,
                    musicStartOffsetMs = musicStartOffsetMs,
                    matchVideoToMusic = matchVideoToMusic && customMusicUri != null,
                    musicDurationMs = customMusicDurationMs,
                    trimMusicToVoiceEnd = trimMusicToVoiceEnd,
                    trimMusicTo90s = trimMusicTo90s,
                    musicFadeOutMs = if (trimMusicToVoiceEnd || trimMusicTo90s) MusicSyncEngine.DEFAULT_FADE_OUT_MS else 0L,
                    beatTimestampsMs = detectedBeatMs
                )

                val musicSyncSummary = remember(
                    selectedClip.durationMs,
                    customMusicDurationMs,
                    musicStartOffsetMs,
                    matchVideoToMusic,
                    trimMusicToVoiceEnd,
                    trimMusicTo90s
                ) {
                    MusicSyncEngine.evaluateSync(
                        voiceDurationMs = selectedClip.durationMs,
                        musicDurationMs = customMusicDurationMs,
                        matchVideoToMusic = matchVideoToMusic && customMusicUri != null,
                        trimMusicToVoiceEnd = trimMusicToVoiceEnd,
                        trimMusicTo90s = trimMusicTo90s,
                        musicStartOffsetMs = musicStartOffsetMs
                    )
                }

                val voiceoverGuardError = remember(selectedClip.id, selectedClip.filePath, selectedClip.durationMs) {
                    ImportedClipPlanner.validateVoiceoverPresent(
                        clip = selectedClip,
                        fileExists = File(selectedClip.filePath).exists()
                    )
                }

                val clipPlacementSummary = remember(
                    importedClips,
                    musicSyncSummary.effectiveVideoDurationMs,
                    subtitleText,
                    aspectRatio,
                    keepBestClipsOnly
                ) {
                    if (importedClips.isEmpty()) {
                        null
                    } else {
                        ImportedClipPlanner.buildClipPlan(
                            clips = importedClips,
                            totalDurationMs = musicSyncSummary.effectiveVideoDurationMs,
                            scriptText = subtitleText.ifBlank { selectedClip.darijaArabic },
                            targetWidth = aspectRatio.width,
                            targetHeight = aspectRatio.height,
                            keepBestOnly = keepBestClipsOnly
                        )
                    }
                }

                val effectivePhotoCount = remember(backgroundImageUris, bundledResIds, importedClips) {
                    when {
                        importedClips.isNotEmpty() -> importedClips.size
                        backgroundImageUris.isNotEmpty() -> backgroundImageUris.size
                        else -> bundledResIds.size
                    }
                }
                val viralScoreReport = remember(selectedClip, options, effectivePhotoCount) {
                    ViralScoreEngine.evaluate(selectedClip, options, effectivePhotoCount)
                }

                val isActive = playbackState.activeClipId == selectedClip.id || isMixPreviewPlaying
                val isPlaying = isActive && playbackState.isPlaying
                val durationMs = if (customMusicUri != null && matchVideoToMusic && customMusicDurationMs > 0L) {
                    musicSyncSummary.effectiveVideoDurationMs
                } else if (isActive && playbackState.durationMs > 0L) {
                    playbackState.durationMs
                } else {
                    selectedClip.durationMs.coerceAtLeast(1000L)
                }
                val positionMs = if (isPlaying) {
                    playbackState.positionMs
                } else {
                    when (previewMoment) {
                        0 -> 1_100L.coerceAtMost(durationMs)
                        1 -> (durationMs / 2L).coerceAtLeast(3_100L).coerceAtMost(durationMs)
                        else -> (durationMs - 600L).coerceAtLeast(0L)
                    }
                }
                val progress = if (durationMs > 0L) {
                    (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f

                // 1. Voice Clip Picker
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "1. Voix en daridja source",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        clips.forEach { clip ->
                            val isSelected = clip.id == selectedClip.id
                            val sourceKind = ClipSourceKind.fromId(clip.sourceKind)
                            Surface(
                                onClick = {
                                    if (!isRendering) {
                                        onSelectClip(clip)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .widthIn(min = 148.dp, max = 210.dp)
                                    .testTag("video_pick_clip_${clip.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = clip.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${sourceKind.labelFr} · ${WavAudioUtils.formatDuration(clip.durationMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Live Animated Video Preview + Moment Switcher
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VideoStudioPreviewCard(
                        clip = selectedClip,
                        options = options,
                        backgroundBitmaps = previewBitmaps,
                        progress = progress,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        isPlaying = isPlaying,
                        showSafeZoneOverlay = showSafeZoneOverlay,
                        onTogglePlay = { onTogglePlayClip(selectedClip) },
                        modifier = Modifier.width(
                            when (aspectRatio) {
                                ReelAspectRatio.VERTICAL_9_16 -> 228.dp
                                ReelAspectRatio.PORTRAIT_4_5 -> 248.dp
                                ReelAspectRatio.SQUARE_1_1 -> 260.dp
                            }
                        )
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = showSafeZoneOverlay,
                            onClick = { showSafeZoneOverlay = !showSafeZoneOverlay },
                            label = {
                                Text(
                                    text = if (showSafeZoneOverlay) "Zones sûres : ON" else "Zones sûres TikTok / IG",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("video_safe_zone_toggle")
                        )
                        FilterChip(
                            selected = false,
                            onClick = onOpenDialogueSheet,
                            label = {
                                Text(
                                    text = "Dialogue 2 voix DZ",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("video_open_dialogue_chip")
                        )
                        FilterChip(
                            selected = false,
                            onClick = onOpenSeriesSheet,
                            label = {
                                Text(
                                    text = "Série 3 parties",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("video_open_series_chip")
                        )
                    }
                    if (options.hasAnyOverlay) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("0–3s Hook", "Corps", "Fin CTA").forEachIndexed { idx, label ->
                                FilterChip(
                                    selected = !isPlaying && previewMoment == idx,
                                    onClick = { previewMoment = idx },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("video_preview_moment_$idx")
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = if (previewBitmaps.isNotEmpty()) {
                                    "Vidéo pure · ${previewBitmaps.size} photo(s) animée(s), sans écrit ni wave"
                                } else {
                                    "Vidéo pure · Fond dégradé, sans écrit ni wave"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 1-Tap Style Presets Bar (built-in pro looks + custom saved setups)
                StylePresetsBar(
                    presets = stylePresets,
                    activePresetId = activeStylePresetId,
                    enabled = !isRendering,
                    onApplyPreset = { preset ->
                        aspectRatio = preset.aspectRatio
                        theme = preset.theme
                        colorGrade = preset.colorGrade
                        enableFilmGrain = preset.enableFilmGrain
                        transitionStyle = preset.transitionStyle
                        photoPack = ReelPhotoPack.fromId(preset.photoPackId)
                        captionPosition = preset.captionPosition
                        karaokeSubtitles = preset.karaokeSubtitles
                        karaokeStyle = preset.karaokeStyle
                        showProgressBar = preset.showProgressBar
                        showWaveform = preset.showWaveform
                        showFollowCta = preset.showFollowCta
                        enableKineticCta = preset.enableKineticCta
                        showCommentPrompt = preset.showCommentPrompt
                        showSaveBadge = preset.showSaveBadge
                        enableDoubleTapCue = preset.enableDoubleTapCue
                        if (customMusicUri == null) {
                            ambientBed = preset.ambientBed
                        }
                        ambientVolume = preset.ambientVolume
                        hookSfx = preset.hookSfx
                        if (preset.karaokeSubtitles) showArabic = true
                        onSelectStylePreset(preset.id)
                        onResetGenerated()
                        onCopiedNotice("Style « ${preset.name} » appliqué !")
                    },
                    onSaveCurrentAsPreset = { name ->
                        onSaveStylePreset(name, options)
                    },
                    onDeletePreset = onDeleteStylePreset
                )

                // Complete offline project drafts (save & reopen full setup in 1 tap)
                ProjectDraftsBar(
                    drafts = projectDrafts,
                    enabled = !isRendering,
                    defaultDraftName = selectedClip.title,
                    onSaveDraft = { name ->
                        onSaveProjectDraft(name, selectedClip.id, options, galleryImageUris)
                    },
                    onRestoreDraft = { draft ->
                        aspectRatio = draft.aspectRatio
                        theme = draft.theme
                        colorGrade = draft.colorGrade
                        enableFilmGrain = draft.enableFilmGrain
                        transitionStyle = draft.transitionStyle
                        photoPack = ReelPhotoPack.fromId(draft.photoPackId)
                        captionPosition = draft.captionPosition
                        showHookOverlay = draft.showHookOverlay
                        showArabic = draft.showArabicSubtitle
                        showSecondary = draft.showSecondarySubtitle
                        karaokeSubtitles = draft.karaokeSubtitles
                        karaokeStyle = draft.karaokeStyle
                        showProgressBar = draft.showProgressBar
                        showWaveform = draft.showWaveform
                        showFollowCta = draft.showFollowCta
                        enableKineticCta = draft.enableKineticCta
                        showCommentPrompt = draft.showCommentPrompt
                        showSaveBadge = draft.showSaveBadge
                        enableDoubleTapCue = draft.enableDoubleTapCue
                        if (draft.hookHeadline.isNotBlank()) hookHeadline = draft.hookHeadline
                        if (draft.hookTriggerLabel.isNotBlank()) hookTriggerLabel = draft.hookTriggerLabel
                        if (draft.subtitleText.isNotBlank()) subtitleText = draft.subtitleText
                        secondaryText = draft.secondaryText
                        customMusicUri = draft.customMusicUri
                        customMusicTitle = draft.customMusicTitle
                        musicStartOffsetMs = draft.musicStartOffsetMs
                        matchVideoToMusic = draft.matchVideoToMusic && !draft.customMusicUri.isNullOrBlank()
                        ambientBed = draft.ambientBed
                        ambientVolume = draft.ambientVolume
                        hookSfx = draft.hookSfx
                        normalizeVoiceLoudness = draft.normalizeVoiceLoudness
                        enableClipCutTransitions = draft.enableClipCutTransitions
                        muteImportedClipsAudio = draft.muteImportedClipsAudio
                        keepBestClipsOnly = draft.keepBestClipsOnly
                        galleryImageUris = draft.galleryImageUris
                        importedClips = draft.importedClips
                        if (draft.clipId > 0L && clips.any { it.id == draft.clipId }) {
                            clips.firstOrNull { it.id == draft.clipId }?.let(onSelectClip)
                        }
                        onResetGenerated()
                        onCopiedNotice("Brouillon « ${draft.name} » restauré !")
                    },
                    onDeleteDraft = onDeleteProjectDraft
                )

                // 2a. Collapsible Overlay Controls (Clean Video Mode by default in fast mode)
                CollapsibleSectionCard(
                    title = "Affichage sur la vidéo (écrits & wave)",
                    subtitle = if (!options.hasAnyOverlay) {
                        "Mode propre actif : aucun écrit ni onde sonore"
                    } else {
                        "Personnalisez les éléments affichés dans le MP4"
                    },
                    expanded = expandOverlays,
                    onToggleExpanded = { expandOverlays = !expandOverlays },
                    leadingIcon = if (options.hasAnyOverlay) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    badgeText = if (!options.hasAnyOverlay) "Pure" else "Actifs",
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    testTag = "video_overlay_controls_card"
                ) {

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isClean = !options.hasAnyOverlay
                            if (isClean) {
                                Button(
                                    onClick = {
                                        showBranding = false
                                        showHookOverlay = false
                                        showArabic = false
                                        showSecondary = false
                                        showFollowCta = false
                                        showCommentPrompt = false
                                        showSaveBadge = false
                                        enableDoubleTapCue = false
                                        showWaveform = false
                                        showProgressBar = false
                                        showHandle = false
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("video_clean_mode_button")
                                ) {
                                    Icon(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Vidéo pure", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        showBranding = false
                                        showHookOverlay = false
                                        showArabic = false
                                        showSecondary = false
                                        showFollowCta = false
                                        showCommentPrompt = false
                                        showSaveBadge = false
                                        enableDoubleTapCue = false
                                        showWaveform = false
                                        showProgressBar = false
                                        showHandle = false
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("video_clean_mode_button")
                                ) {
                                    Icon(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Vidéo pure", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    showBranding = false
                                    showHookOverlay = true
                                    showArabic = true
                                    showSecondary = secondaryText.isNotBlank()
                                    showFollowCta = true
                                    showWaveform = false
                                    showProgressBar = true
                                    showHandle = handleText.isNotBlank()
                                    previewMoment = 0
                                    onResetGenerated()
                                },
                                enabled = !isRendering,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("video_show_text_button")
                            ) {
                                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Afficher textes", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        OverlayToggleRow(
                            label = "Badge SawtDZ & titre",
                            checked = showBranding,
                            enabled = !isRendering,
                            testTag = "video_toggle_branding",
                            onCheckedChange = {
                                showBranding = it
                                onResetGenerated()
                            }
                        )
                        OverlayToggleRow(
                            label = "Bandeau Hook (0–3 s)",
                            checked = showHookOverlay,
                            enabled = !isRendering,
                            testTag = "video_toggle_hook",
                            onCheckedChange = {
                                showHookOverlay = it
                                if (it) previewMoment = 0
                                onResetGenerated()
                            }
                        )
                        OverlayToggleRow(
                            label = "Sous-titres daridja",
                            checked = showArabic,
                            enabled = !isRendering,
                            testTag = "video_toggle_arabic_sub",
                            onCheckedChange = {
                                showArabic = it
                                if (it) previewMoment = 1
                                onResetGenerated()
                            }
                        )
                        AnimatedVisibility(visible = showArabic) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Mode karaoké mot par mot",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Switch(
                                    checked = karaokeSubtitles,
                                    onCheckedChange = {
                                        karaokeSubtitles = it
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    modifier = Modifier.testTag("video_karaoke_switch")
                                )
                            }
                        }
                        AnimatedVisibility(visible = showArabic && karaokeSubtitles) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                KaraokeColorStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = karaokeStyle == style,
                                        onClick = {
                                            karaokeStyle = style
                                            onSelectStylePreset(null)
                                            onResetGenerated()
                                        },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(style.swatchColor(theme))
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = style.labelFr,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        enabled = !isRendering,
                                        modifier = Modifier.testTag("video_karaoke_style_${style.id}")
                                    )
                                }
                            }
                        }
                        OverlayToggleRow(
                            label = "Sous-titre Arabizi / traduction",
                            checked = showSecondary,
                            enabled = !isRendering,
                            testTag = "video_toggle_secondary_sub",
                            onCheckedChange = {
                                showSecondary = it
                                if (it) previewMoment = 1
                                onResetGenerated()
                            }
                        )
                        OverlayToggleRow(
                            label = "Appel à s’abonner (2 dernières sec.)",
                            checked = showFollowCta,
                            enabled = !isRendering,
                            testTag = "video_toggle_cta",
                            onCheckedChange = {
                                showFollowCta = it
                                if (it) previewMoment = 2
                                onResetGenerated()
                            }
                        )
                        OverlayToggleRow(
                            label = "Onde sonore animée (wave)",
                            checked = showWaveform,
                            enabled = !isRendering,
                            testTag = "video_toggle_waveform",
                            onCheckedChange = {
                                showWaveform = it
                                onResetGenerated()
                            }
                        )
                        OverlayToggleRow(
                            label = "Barre de progression & chrono",
                            checked = showProgressBar,
                            enabled = !isRendering,
                            testTag = "video_toggle_progress",
                            onCheckedChange = {
                                showProgressBar = it
                                onResetGenerated()
                            }
                        )
                        OverlayToggleRow(
                            label = "Signature réseau (@compte)",
                            checked = showHandle,
                            enabled = !isRendering,
                            testTag = "video_toggle_handle",
                            onCheckedChange = {
                                showHandle = it
                                onResetGenerated()
                            }
                        )
                }

                // 2b. Collapsible Viral 3-Second Hooks Selector (Context-aware + AI Generator)
                CollapsibleSectionCard(
                    title = "Hook viral · 3 premières secondes",
                    subtitle = "Optimisé selon le contexte pour stopper le scroll",
                    expanded = expandHooks,
                    onToggleExpanded = { expandHooks = !expandHooks },
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    badgeText = hookTriggerLabel.take(14).ifBlank { "Hook" },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.24f),
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f),
                    testTag = "video_viral_hooks_card"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Hook viral · 3 premières secondes",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Optimisé selon le contexte pour stopper le scroll",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { onGenerateAiHooks(selectedClip) },
                                enabled = !isRendering && !isGeneratingHooks,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("video_generate_ai_hooks_button")
                            ) {
                                if (isGeneratingHooks) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Hooks IA", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            allHooks.forEach { hook ->
                                val isSelected = hookHeadline.trim() == hook.headlineAr.trim()
                                Surface(
                                    onClick = {
                                        if (!isRendering) {
                                            hookHeadline = hook.headlineAr
                                            hookTriggerLabel = hook.triggerLabel
                                            previewMoment = 0
                                            onResetGenerated()
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .width(216.dp)
                                        .testTag("viral_hook_${hook.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = if (hook.id.startsWith("ai_")) {
                                                MaterialTheme.colorScheme.tertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            }
                                        ) {
                                            Text(
                                                text = if (hook.id.startsWith("ai_")) "IA · ${hook.triggerLabel}" else hook.triggerLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (hook.id.startsWith("ai_")) {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                            Text(
                                                text = hook.headlineAr,
                                                fontFamily = CairoArabicFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        if (hook.subtitleFr.isNotBlank()) {
                                            Text(
                                                text = hook.subtitleFr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!showHookOverlay) {
                            Text(
                                text = "Bandeau Hook masqué sur la vidéo. Activez « Bandeau Hook (0–3 s) » ci-dessus pour l’afficher.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = showFollowCta) {
                            OutlinedTextField(
                                value = followCtaText,
                                onValueChange = {
                                    followCtaText = it
                                    previewMoment = 2
                                    onResetGenerated()
                                },
                                enabled = !isRendering,
                                singleLine = true,
                                label = { Text("Texte du bouton Abonnement") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                }

                // 3. Format & Layout Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "2. Format & Style",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ReelAspectRatio.entries.forEachIndexed { index, ratio ->
                                SegmentedButton(
                                    selected = aspectRatio == ratio,
                                    onClick = {
                                        aspectRatio = ratio
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ReelAspectRatio.entries.size
                                    ),
                                    modifier = Modifier.testTag("video_ratio_${ratio.id}"),
                                    label = {
                                        Text(
                                            text = ratio.labelFr,
                                            maxLines = 1,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReelVisualTheme.entries.forEach { item ->
                                val selected = item == theme
                                Surface(
                                    onClick = {
                                        if (!isRendering) {
                                            theme = item
                                            onResetGenerated()
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier.testTag("video_theme_${item.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(item.bgMidColor, item.accentColor)
                                                    )
                                                )
                                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                        )
                                        Text(
                                            text = item.labelFr,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = showArabic || showSecondary) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Position des sous-titres",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    CaptionPosition.entries.forEachIndexed { index, pos ->
                                        SegmentedButton(
                                            selected = captionPosition == pos,
                                            onClick = {
                                                captionPosition = pos
                                                onResetGenerated()
                                            },
                                            enabled = !isRendering,
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = CaptionPosition.entries.size
                                            ),
                                            modifier = Modifier.testTag("video_caption_pos_${pos.id}"),
                                            label = { Text(pos.labelFr) }
                                        )
                                    }
                                }
                            }
                        }

                        // Cinema transitions & 0-3s Hook Zoom Punch
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Transitions cinéma (30 fps HD)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SlideTransitionStyle.entries.forEachIndexed { index, style ->
                                    SegmentedButton(
                                        selected = transitionStyle == style,
                                        onClick = {
                                            transitionStyle = style
                                            onResetGenerated()
                                        },
                                        enabled = !isRendering,
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = index,
                                            count = SlideTransitionStyle.entries.size
                                        ),
                                        modifier = Modifier.testTag("video_transition_${style.id}"),
                                        label = { Text(style.labelFr, maxLines = 1) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Zoom d’accroche dynamique (0–3 s)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Switch(
                                    checked = enableHookZoomPunch,
                                    onCheckedChange = {
                                        enableHookZoomPunch = it
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    modifier = Modifier.testTag("video_hook_zoom_switch")
                                )
                            }
                        }

                        // Realistic animated photo pack selector (bundled offline photos)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Photos réalistes animées (zoom & fondu)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReelPhotoPack.entries.forEach { pack ->
                                    FilterChip(
                                        selected = backgroundImageUris.isEmpty() && photoPack == pack,
                                        enabled = !isRendering,
                                        onClick = {
                                            galleryImageUris = emptyList()
                                            onClearAiScenes(selectedClip.id)
                                            photoPack = pack
                                            onResetGenerated()
                                        },
                                        label = { Text(pack.labelFr, maxLines = 1) },
                                        modifier = Modifier.testTag("video_photo_pack_${pack.id}")
                                    )
                                }
                            }
                        }

                        // AI scene image generation (Firebase AI Logic)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    galleryImageUris = emptyList()
                                    onGenerateAiScenes(selectedClip, aspectRatio)
                                },
                                enabled = !isRendering && !isGeneratingScenes,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("video_generate_ai_scenes_button")
                            ) {
                                if (isGeneratingScenes) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = sceneGenerationStatus.ifBlank { "Génération des scènes IA…" },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (aiScenes.isNotEmpty()) {
                                            "Régénérer 3 scènes IA pour ce script"
                                        } else {
                                            "Générer 3 scènes IA réalistes"
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                            if (isGeneratingScenes) {
                                LinearProgressIndicator(
                                    progress = { sceneGenerationProgress.coerceIn(0.03f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                            }
                            if (!sceneGenerationError.isNullOrBlank()) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = sceneGenerationError,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        multiPhotoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isRendering && galleryImageUris.size < ReelVideoOptions.MAX_SLIDESHOW_PHOTOS,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("video_pick_photo_button")
                                ) {
                                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            galleryImageUris.isEmpty() -> "Importer mes photos"
                                            galleryImageUris.size >= ReelVideoOptions.MAX_SLIDESHOW_PHOTOS -> "Max ${ReelVideoOptions.MAX_SLIDESHOW_PHOTOS} photos"
                                            else -> "Ajouter (${galleryImageUris.size}/${ReelVideoOptions.MAX_SLIDESHOW_PHOTOS})"
                                        },
                                        maxLines = 1
                                    )
                                }
                                if (backgroundImageUris.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            galleryImageUris = emptyList()
                                            onClearAiScenes(selectedClip.id)
                                            onResetGenerated()
                                        },
                                        enabled = !isRendering,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Revenir aux packs")
                                    }
                                }
                            }
                            if (previewBitmaps.isNotEmpty()) {
                                val usingGallery = galleryImageUris.isNotEmpty()
                                val usingAiScenes = !usingGallery && aiScenes.isNotEmpty()
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = when {
                                            usingAiScenes -> "${previewBitmaps.size} scènes IA sur mesure actives (30 fps + ${transitionStyle.labelFr})"
                                            usingGallery && previewBitmaps.size > 1 -> "Diaporama de vos ${previewBitmaps.size} photos (Ken Burns + ${transitionStyle.labelFr})"
                                            usingGallery -> "Zoom fluide Ken Burns appliqué à votre photo"
                                            else -> "Pack « ${photoPack.labelFr} » actif · ${previewBitmaps.size} vraies photos animées"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        previewBitmaps.forEachIndexed { idx, bmp ->
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 64.dp, height = 84.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .border(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.outlineVariant,
                                                        RoundedCornerShape(10.dp)
                                                    )
                                            ) {
                                                Image(
                                                    bitmap = bmp,
                                                    contentDescription = "Photo ${idx + 1}",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.Black.copy(alpha = 0.65f),
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(4.dp)
                                                ) {
                                                    Text(
                                                        text = if (usingAiScenes) "IA ${idx + 1}" else "${idx + 1}",
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                                if (usingGallery) {
                                                    IconButton(
                                                        onClick = {
                                                            galleryImageUris = galleryImageUris.filterIndexed { i, _ -> i != idx }
                                                            onResetGenerated()
                                                        },
                                                        enabled = !isRendering,
                                                        modifier = Modifier
                                                            .align(Alignment.BottomEnd)
                                                            .size(48.dp)
                                                            .testTag("video_remove_photo_$idx")
                                                    ) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = Color.Black.copy(alpha = 0.65f),
                                                            modifier = Modifier.size(22.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Close,
                                                                contentDescription = "Retirer la photo ${idx + 1}",
                                                                tint = Color.White,
                                                                modifier = Modifier.padding(3.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Offline Multi-Clip Importer (MP4, MOV, WEBM + images)
                ImportedClipsCard(
                    clips = importedClips,
                    placementSummary = clipPlacementSummary,
                    muteOriginalAudio = muteImportedClipsAudio,
                    keepBestClipsOnly = keepBestClipsOnly,
                    enableCutTransitions = enableClipCutTransitions,
                    enabled = !isRendering,
                    onImportClipsClick = {
                        multiClipPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    onMoveClip = { fromIdx, toIdx ->
                        importedClips = ImportedClipPlanner.moveItem(importedClips, fromIdx, toIdx)
                        onResetGenerated()
                    },
                    onRemoveClip = { clipId ->
                        importedClips = importedClips.filterNot { it.id == clipId }
                        onResetGenerated()
                    },
                    onUpdateClipWatermark = { clipId, corner, zoom ->
                        importedClips = importedClips.map { item ->
                            if (item.id == clipId) {
                                item.copy(watermarkCorner = corner, watermarkZoom = zoom)
                            } else item
                        }
                        onResetGenerated()
                    },
                    onToggleMuteOriginalAudio = { muted ->
                        muteImportedClipsAudio = muted
                        onResetGenerated()
                    },
                    onToggleKeepBestClipsOnly = { keepBest ->
                        keepBestClipsOnly = keepBest
                        onResetGenerated()
                    },
                    onToggleCutTransitions = { enabledCut ->
                        enableClipCutTransitions = enabledCut
                        onResetGenerated()
                    },
                    onClearAllClips = {
                        importedClips = emptyList()
                        keepBestClipsOnly = false
                        onResetGenerated()
                    }
                )

                // 4. Optional Text Fields Card (only shown when text overlays are turned on)
                AnimatedVisibility(visible = showHookOverlay || showArabic || showSecondary || showHandle) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "3. Personnaliser les textes affichés",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            AnimatedVisibility(visible = showHookOverlay) {
                                OutlinedTextField(
                                    value = hookHeadline,
                                    onValueChange = {
                                        hookHeadline = it
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    singleLine = true,
                                    label = { Text("Bandeau d’accroche (ex. : برومو 58 ولاية)") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("video_hook_input")
                                )
                            }
                            AnimatedVisibility(visible = showArabic) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    OutlinedTextField(
                                        value = subtitleText,
                                        onValueChange = {
                                            subtitleText = it
                                            onResetGenerated()
                                        },
                                        enabled = !isRendering,
                                        minLines = 2,
                                        maxLines = 4,
                                        label = { Text("Sous-titres synchronisés") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("video_subtitle_input")
                                    )
                                }
                            }
                            AnimatedVisibility(visible = showSecondary) {
                                OutlinedTextField(
                                    value = secondaryText,
                                    onValueChange = {
                                        secondaryText = it
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    maxLines = 2,
                                    label = { Text("Ligne secondaire Arabizi (optionnel)") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            AnimatedVisibility(visible = showHandle) {
                                OutlinedTextField(
                                    value = handleText,
                                    onValueChange = {
                                        handleText = it
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    singleLine = true,
                                    label = { Text("Signature réseau (@votrecompte)") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("video_handle_input")
                                )
                            }
                        }
                    }
                }

                // 4.0 Collapsible Viral Trends & AI Auto-Adapter
                ViralTrendAdapterCard(
                    defaultNiche = defaultViralNiche,
                    defaultPlatform = defaultViralPlatform,
                    enableViralPacingReset = enableViralPacingReset,
                    discoveredTrends = discoveredViralTrends,
                    isDiscoveringTrends = isDiscoveringTrends,
                    trendError = trendError,
                    activeAdaptation = activeViralAdaptation,
                    isAdaptingToViral = isAdaptingToViral,
                    viralAdaptError = viralAdaptError,
                    expanded = expandViralAdapter,
                    enabled = !isRendering,
                    onToggleExpanded = { expandViralAdapter = !expandViralAdapter },
                    onToggleViralPacingReset = {
                        enableViralPacingReset = it
                        onResetGenerated()
                    },
                    onApplyBlueprint = { bp ->
                        aspectRatio = bp.recommendedAspectRatio
                        transitionStyle = bp.recommendedTransition
                        colorGrade = bp.recommendedGrade
                        enableFilmGrain = bp.recommendedFilmGrain
                        filmGrainIntensity = bp.recommendedGrainIntensity
                        vignetteIntensity = bp.recommendedVignette
                        enableHookZoomPunch = bp.recommendedHookZoom
                        enableViralPacingReset = bp.recommendedViralPacing
                        hookSfx = bp.recommendedSfx
                        ambientBed = bp.recommendedAmbient
                        ambientVolume = bp.recommendedAmbientVolume
                        if (galleryImageUris.isEmpty() && aiScenes.isEmpty()) {
                            photoPack = bp.recommendedPhotoPack
                        }
                        hookHeadline = bp.exampleHookAr
                        hookTriggerLabel = bp.badgeLabel
                        onResetGenerated()
                        onCopiedNotice("Style viral « ${bp.titleFr} » appliqué !")
                    },
                    onDiscoverTrends = onDiscoverTrends,
                    onAdaptToBlueprint = { bp -> onAdaptToViralBlueprint(selectedClip, bp) },
                    onApplyAdaptation = { adaptation ->
                        hookHeadline = adaptation.adaptedHookAr
                        hookTriggerLabel = adaptation.triggerLabel
                        colorGrade = adaptation.recommendedColorGrade
                        transitionStyle = adaptation.recommendedTransition
                        hookSfx = adaptation.recommendedSfx
                        ambientBed = adaptation.recommendedAmbient
                        enableViralPacingReset = adaptation.recommendViralPacing
                        enableHookZoomPunch = true
                        onResetGenerated()
                        onCopiedNotice("Adaptation virale appliquée au Reel !")
                    },
                    onDismissAdaptation = onClearViralAdaptation,
                    onAutoTrimSilences = {
                        onTrimAndSaveClip(selectedClip, 0f, 1f, true)
                    }
                )

                // 4.0b Collapsible Pre-Export Viral Score Audit (/100) with 1-tap fixes
                ViralScoreAuditCard(
                    report = viralScoreReport,
                    expanded = expandViralScore,
                    enabled = !isRendering,
                    onToggleExpanded = { expandViralScore = !expandViralScore },
                    onApplyFix = { fix ->
                        when (fix) {
                            ViralFixType.ENABLE_HOOK_ZOOM -> {
                                enableHookZoomPunch = true
                                onResetGenerated()
                                onCopiedNotice("Zoom hook 0–3 s activé !")
                            }
                            ViralFixType.ENABLE_HOOK_SFX -> {
                                hookSfx = HookSfxType.WHOOSH
                                onResetGenerated()
                                onCopiedNotice("Effet Whoosh d’ouverture activé !")
                            }
                            ViralFixType.ENABLE_VIRAL_PACING -> {
                                enableViralPacingReset = true
                                onResetGenerated()
                                onCopiedNotice("Micro-zoom viral 2,6 s activé !")
                            }
                            ViralFixType.SET_DYNAMIC_TRANSITION -> {
                                transitionStyle = SlideTransitionStyle.ZOOM_PUSH
                                onResetGenerated()
                                onCopiedNotice("Transition Zoom Pro activée !")
                            }
                            ViralFixType.ENABLE_AMBIENT_MUSIC -> {
                                ambientBed = AmbientBedStyle.ORIENTAL_PULSE
                                ambientVolume = 0.14f
                                onResetGenerated()
                                onCopiedNotice("Ambiance Rythme DZ activée !")
                            }
                            ViralFixType.SET_CINEMA_GRADE -> {
                                colorGrade = CinemaColorGrade.GOLDEN_ALGIERS
                                onResetGenerated()
                                onCopiedNotice("Étalonnage Golden Alger activé !")
                            }
                            ViralFixType.SET_VERTICAL_9_16 -> {
                                aspectRatio = ReelAspectRatio.VERTICAL_9_16
                                onResetGenerated()
                                onCopiedNotice("Format 9:16 plein écran activé !")
                            }
                            ViralFixType.TRIM_SILENCES_HINT -> {
                                onTrimAndSaveClip(selectedClip, 0f, 1f, true)
                            }
                        }
                    }
                )

                // 4.0c Collapsible PNG Cover Thumbnail (9:16) & 5-Slide Carousel Exporter
                CoverAndCarouselCard(
                    defaultHeadline = hookHeadline.ifBlank { selectedClip.title },
                    defaultBadge = hookTriggerLabel.ifBlank { "صوت ديزاد" },
                    isGeneratingCover = isGeneratingCover,
                    coverFile = generatedCoverFile,
                    isGeneratingCarousel = isGeneratingCarousel,
                    carouselFiles = generatedCarouselFiles,
                    expanded = expandCoverCarousel,
                    enabled = !isRendering,
                    onToggleExpanded = { expandCoverCarousel = !expandCoverCarousel },
                    onGenerateCover = { headline, badge ->
                        onGenerateCover(selectedClip, options, headline, badge)
                    },
                    onSaveCover = onSaveCover,
                    onShareCover = { file -> onShareCover(file, selectedClip.title) },
                    onGenerateCarousel = { use4x5, headline, badge ->
                        onGenerateCarousel(selectedClip, options, use4x5, headline, badge)
                    },
                    onSaveCarousel = onSaveCarousel,
                    onShareCarousel = { files -> onShareCarousel(files, selectedClip.title) }
                )

                // 4.0d Collapsible Follower Magnet & Interactive Engagement Pack
                FollowerMagnetCard(
                    showCommentPrompt = showCommentPrompt,
                    commentPromptText = commentPromptText,
                    showSaveBadge = showSaveBadge,
                    enableDoubleTapCue = enableDoubleTapCue,
                    enableKineticCta = enableKineticCta,
                    expanded = expandFollowerMagnet,
                    enabled = !isRendering,
                    onToggleExpanded = { expandFollowerMagnet = !expandFollowerMagnet },
                    onActivateViralFollowerPack = {
                        aspectRatio = ReelAspectRatio.VERTICAL_9_16
                        showHookOverlay = true
                        showArabic = true
                        showFollowCta = true
                        showProgressBar = true
                        enableHookZoomPunch = true
                        enableViralPacingReset = true
                        transitionStyle = SlideTransitionStyle.ZOOM_PUSH
                        showCommentPrompt = true
                        showSaveBadge = true
                        enableDoubleTapCue = true
                        enableKineticCta = true
                        if (hookSfx == HookSfxType.NONE) hookSfx = HookSfxType.WHOOSH
                        if (customMusicUri == null && ambientBed == AmbientBedStyle.NONE) {
                            ambientBed = AmbientBedStyle.RAI_TRAP_DZ
                            ambientVolume = 0.16f
                        }
                        if (colorGrade == CinemaColorGrade.NATURAL) {
                            colorGrade = CinemaColorGrade.GOLDEN_ALGIERS
                        }
                        onResetGenerated()
                        onCopiedNotice("Pack Viral +Abonnés activé ! Prêt à attirer des followers.")
                    },
                    onToggleCommentPrompt = {
                        showCommentPrompt = it
                        onResetGenerated()
                    },
                    onCommentPromptTextChange = {
                        commentPromptText = it
                        onResetGenerated()
                    },
                    onToggleSaveBadge = {
                        showSaveBadge = it
                        onResetGenerated()
                    },
                    onToggleDoubleTapCue = {
                        enableDoubleTapCue = it
                        onResetGenerated()
                    },
                    onToggleKineticCta = {
                        enableKineticCta = it
                        onResetGenerated()
                    }
                )

                // 4a. Collapsible Cinema Color Grading & Subtle Film Grain
                CinemaGradeAndGrainCard(
                    colorGrade = colorGrade,
                    enableFilmGrain = enableFilmGrain,
                    filmGrainIntensity = filmGrainIntensity,
                    vignetteIntensity = vignetteIntensity,
                    expanded = expandCinemaGrade,
                    enabled = !isRendering,
                    onToggleExpanded = { expandCinemaGrade = !expandCinemaGrade },
                    onSelectGrade = {
                        colorGrade = it
                        onResetGenerated()
                    },
                    onToggleFilmGrain = {
                        enableFilmGrain = it
                        onResetGenerated()
                    },
                    onGrainIntensityChange = {
                        filmGrainIntensity = it
                        onResetGenerated()
                    },
                    onVignetteIntensityChange = {
                        vignetteIntensity = it
                        onResetGenerated()
                    }
                )

                // 4b. Collapsible Audio Trim & Silence Removal
                AudioTrimEditorCard(
                    clip = selectedClip,
                    startFraction = trimStartFraction,
                    endFraction = trimEndFraction,
                    removeSilences = trimRemoveSilences,
                    isProcessing = isTrimmingAudio,
                    expanded = expandAudioTrim,
                    enabled = !isRendering,
                    onToggleExpanded = { expandAudioTrim = !expandAudioTrim },
                    onRangeChange = { s, e ->
                        trimStartFraction = s
                        trimEndFraction = e
                    },
                    onToggleRemoveSilences = { trimRemoveSilences = it },
                    onApplyTrim = {
                        onTrimAndSaveClip(selectedClip, trimStartFraction, trimEndFraction, trimRemoveSilences)
                        trimStartFraction = 0f
                        trimEndFraction = 1f
                        trimRemoveSilences = false
                    },
                    onResetTrim = {
                        trimStartFraction = 0f
                        trimEndFraction = 1f
                        trimRemoveSilences = false
                    },
                    silencePreset = silencePreset,
                    silenceAnalysis = silenceAnalysis,
                    onSelectSilencePreset = onSelectSilencePreset
                )

                // 4c. Collapsible Sound Design (Hook SFX + Ambient Music Bed with auto-ducking)
                CollapsibleSectionCard(
                    title = "Design sonore (SFX & ambiance)",
                    subtitle = "100 % local et sans droits · ducking auto sous la voix",
                    expanded = expandSoundDesign,
                    onToggleExpanded = { expandSoundDesign = !expandSoundDesign },
                    leadingIcon = Icons.Outlined.MusicNote,
                    badgeText = when {
                        customMusicUri != null -> "Musique perso"
                        ambientBed != AmbientBedStyle.NONE -> ambientBed.labelFr
                        else -> hookSfx.labelFr
                    },
                    testTag = "video_sound_design_card"
                ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Normaliser la voix off (TikTok / Reels)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Volume fort et équilibré sans saturation (-14 LUFS)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = normalizeVoiceLoudness,
                                onCheckedChange = {
                                    normalizeVoiceLoudness = it
                                    onResetGenerated()
                                },
                                enabled = !isRendering,
                                modifier = Modifier.testTag("video_normalize_voice_switch")
                            )
                        }

                        FilledTonalButton(
                            onClick = { onTogglePreviewMix(selectedClip, options) },
                            enabled = !isRendering && !isPreparingMixPreview,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("video_preview_mix_button")
                        ) {
                            when {
                                isPreparingMixPreview -> {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Préparation du mix sonore…")
                                }
                                isMixPreviewPlaying -> {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Arrêter l’aperçu sonore")
                                }
                                else -> {
                                    Icon(Icons.Outlined.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Tester le mix (voix + SFX + ambiance)")
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Effet sonore du Hook (0–3 s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HookSfxType.entries.forEach { sfx ->
                                    FilterChip(
                                        selected = hookSfx == sfx,
                                        enabled = !isRendering,
                                        onClick = {
                                            hookSfx = sfx
                                            onResetGenerated()
                                        },
                                        label = { Text(sfx.labelFr, maxLines = 1) },
                                        modifier = Modifier.testTag("video_sfx_${sfx.id}")
                                    )
                                }
                            }
                        }

                        // 2025/2026 Viral Audio Trends Strip + Full 16-Track TikTok-Style Sound Library Button
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showSoundLibrarySheet = true },
                                enabled = !isRendering,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("video_open_sound_library_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Parcourir la bibliothèque (${TrendingAudioCatalog.picks.size} beats viraux)")
                            }

                            Text(
                                text = "Sélection HOT (0 strike — écoute complète dans la bibliothèque)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Beats originaux SawtDZ intégrés. Pour les chansons sous licence, copiez le mot-clé dans TikTok/IG avant publication.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TrendingAudioCatalog.picks.filter { it.isHot }.forEach { pick ->
                                    val isSelected = customMusicUri == null && ambientBed == pick.matchingBed
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .width(204.dp)
                                            .clickable(enabled = !isRendering) {
                                                customMusicUri = null
                                                customMusicTitle = ""
                                                ambientBed = pick.matchingBed
                                                ambientVolume = pick.recommendedVolume
                                                onResetGenerated()
                                                onCopiedNotice("Beat viral « ${pick.matchingBed.labelFr} » activé !")
                                            }
                                            .testTag("video_trending_audio_${pick.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = pick.bpmLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Beat actif",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = pick.titleFr,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = pick.vibeFr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "« ${pick.platformSearchQuery} »",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                                            as? android.content.ClipboardManager
                                                        clipboard?.setPrimaryClip(
                                                            android.content.ClipData.newPlainText(
                                                                "Son viral",
                                                                pick.platformSearchQuery
                                                            )
                                                        )
                                                        onCopiedNotice("Mot-clé copié : ${pick.platformSearchQuery}")
                                                    },
                                                    modifier = Modifier.testTag("copy_trending_query_${pick.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.ContentCopy,
                                                        contentDescription = "Copier ${pick.platformSearchQuery}",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Musique d’ambiance légère",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AmbientBedStyle.entries.forEach { bed ->
                                    FilterChip(
                                        selected = customMusicUri == null && ambientBed == bed,
                                        enabled = !isRendering,
                                        onClick = {
                                            customMusicUri = null
                                            customMusicTitle = ""
                                            ambientBed = bed
                                            onResetGenerated()
                                        },
                                        label = { Text(bed.labelFr, maxLines = 1) },
                                        modifier = Modifier.testTag("video_ambient_${bed.id}")
                                    )
                                }
                            }
                        }

                        // Custom local audio import (zero permissions, SAF OpenDocument)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Votre musique (MP3, M4A, WAV)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (customMusicUri != null) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = customMusicTitle.ifBlank { "Musique importée" },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                customMusicUri = null
                                                customMusicTitle = ""
                                                customMusicDurationMs = 0L
                                                musicStartOffsetMs = 0L
                                                matchVideoToMusic = false
                                                trimMusicToVoiceEnd = false
                                                trimMusicTo90s = false
                                                detectedBeatMs = emptyList()
                                                onDismissExtendedScript()
                                                onResetGenerated()
                                            },
                                            modifier = Modifier.testTag("video_clear_custom_music_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Retirer la musique importée"
                                            )
                                        }
                                    }
                                }
                                MusicSyncControlsCard(
                                    musicDurationMs = customMusicDurationMs,
                                    musicStartOffsetMs = musicStartOffsetMs,
                                    beatCount = detectedBeatMs.size,
                                    isAnalyzingBeats = isAnalyzingBeats,
                                    matchVideoToMusic = matchVideoToMusic,
                                    trimMusicToVoiceEnd = trimMusicToVoiceEnd,
                                    trimMusicTo90s = trimMusicTo90s,
                                    syncSummary = musicSyncSummary,
                                    isExtendingScript = isExtendingScriptForMusic,
                                    extendedScriptSuggestionAr = extendedScriptSuggestionAr,
                                    extendedScriptSuggestionFr = extendedScriptSuggestionFr,
                                    enabled = !isRendering,
                                    onMusicStartOffsetChanged = { newOffset ->
                                        musicStartOffsetMs = newOffset
                                        trimMusicTo90s = false
                                        onResetGenerated()
                                    },
                                    onToggleMatchVideoToMusic = { enabled ->
                                        matchVideoToMusic = enabled
                                        if (!enabled) {
                                            trimMusicToVoiceEnd = false
                                            trimMusicTo90s = false
                                        }
                                        onResetGenerated()
                                    },
                                    onTrimMusicToVoiceEnd = {
                                        trimMusicToVoiceEnd = true
                                        trimMusicTo90s = false
                                        onResetGenerated()
                                        onCopiedNotice("Musique coupée à la fin de la voix avec fondu de 2 s !")
                                    },
                                    onUndoTrimToVoiceEnd = {
                                        trimMusicToVoiceEnd = false
                                        onResetGenerated()
                                    },
                                    onTrimMusicTo90s = {
                                        trimMusicTo90s = true
                                        trimMusicToVoiceEnd = false
                                        onResetGenerated()
                                        onCopiedNotice("Musique coupée à 1:30 pour Instagram Reels (fondu 2 s).")
                                    },
                                    onExtendScriptClicked = { extraSec ->
                                        onExtendScriptForMusic(selectedClip, extraSec)
                                    },
                                    onApplyExtendedScript = {
                                        onApplyExtendedScript(selectedClip)
                                    },
                                    onDismissExtendedScript = onDismissExtendedScript
                                )
                            }
                            OutlinedButton(
                                onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                enabled = !isRendering,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("video_import_music_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (customMusicUri != null) "Changer de musique audio"
                                    else "Importer ma musique du téléphone"
                                )
                            }
                        }

                        AnimatedVisibility(visible = ambientBed != AmbientBedStyle.NONE || customMusicUri != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (customMusicUri != null) "Volume de votre musique (ducking auto)" else "Volume de l’ambiance",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${(ambientVolume * 100 / 0.35f).toInt().coerceIn(0, 100)} %",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = ambientVolume,
                                    onValueChange = {
                                        ambientVolume = it
                                        onResetGenerated()
                                    },
                                    enabled = !isRendering,
                                    valueRange = 0.05f..0.35f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("video_ambient_volume_slider")
                                )
                            }
                        }
                }

                // Error Banner
                if (!videoError.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = videoError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // TikTok-style 16-track Sound Library Sheet
                if (showSoundLibrarySheet) {
                    SoundLibrarySheet(
                        selectedBed = ambientBed,
                        usingCustomMusic = customMusicUri != null,
                        previewingTrackId = previewingTrackId,
                        favoriteTrackIds = favoriteTrackIds,
                        onDismiss = {
                            onStopTrackPreview()
                            showSoundLibrarySheet = false
                        },
                        onTogglePreview = onTogglePreviewTrack,
                        onToggleFavorite = onToggleFavoriteTrack,
                        onSelectTrack = { pick ->
                            onStopTrackPreview()
                            customMusicUri = null
                            customMusicTitle = ""
                            ambientBed = pick.matchingBed
                            ambientVolume = pick.recommendedVolume
                            onResetGenerated()
                            showSoundLibrarySheet = false
                            onCopiedNotice("Beat viral « ${pick.titleFr} » activé !")
                        },
                        onCopySearchQuery = { query ->
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as? android.content.ClipboardManager
                            clipboard?.setPrimaryClip(
                                android.content.ClipData.newPlainText("Son viral", query)
                            )
                            onCopiedNotice("Mot-clé copié : $query")
                        },
                        onImportCustomMusic = {
                            onStopTrackPreview()
                            showSoundLibrarySheet = false
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        }
                    )
                }

                // Render Action / Progress / Ready Card
                if (isRendering) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.48f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Génération vidéo MP4 en cours…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = "${(renderProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { renderProgress.coerceIn(0.02f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                            TextButton(
                                onClick = onCancelRender,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Annuler")
                            }
                        }
                    }
                } else if (generatedVideoFile != null && generatedVideoFile.exists()) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("video_studio_ready_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Vidéo prête à publier !",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "MP4 ${exportQuality.outputWidth(aspectRatio)}×${exportQuality.outputHeight(aspectRatio)} · ${WavAudioUtils.formatFileSize(generatedVideoFile.length())}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = onResetGenerated) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Modifier et régénérer"
                                    )
                                }
                            }

                            Button(
                                onClick = { onShareVideo(generatedVideoFile, selectedClip) },
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("video_studio_share_button")
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Publier (TikTok, Reels, WhatsApp)")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { previewVideoTarget = generatedVideoFile to aspectRatio },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("video_studio_preview_mp4_button")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Regarder", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { onSaveVideoToGallery(generatedVideoFile, selectedClip, aspectRatio) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("video_studio_save_gallery_button")
                                ) {
                                    Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Galerie", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onExportVideoAs(generatedVideoFile, selectedClip, aspectRatio) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("video_studio_export_saf_button")
                                ) {
                                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Dossier", maxLines = 1)
                                }
                            }
                            FilledTonalButton(
                                onClick = { onDuplicateAsVariant(selectedClip, options) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("video_studio_ab_variant_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Dupliquer en variante A/B (hook & transition alt.)", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onDuplicateWithNewHookAndVoice(selectedClip, options.hookHeadline) },
                                enabled = !isDuplicatingHookVoice && !isRendering,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("video_studio_duplicate_hook_voice_button")
                            ) {
                                if (isDuplicatingHookVoice) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isDuplicatingHookVoice) {
                                        "Création nouveau hook + voix…"
                                    } else {
                                        "Dupliquer : nouveau hook + autre voix"
                                    },
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { showStatsDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("video_studio_log_stats_button")
                            ) {
                                Text("Suivre les stats de ce Reel", maxLines = 1)
                            }
                        }
                    }
                } else {
                    if (voiceoverGuardError != null) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("video_voiceover_guard_banner")
                        ) {
                            Text(
                                text = voiceoverGuardError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    // 720p / 1080p HD Export Quality + 2s Animated Outro Card
                    val totalEstimatedMs = (musicSyncSummary?.effectiveVideoDurationMs ?: selectedClip.durationMs) +
                        if (enableOutroCard) 2_000L else 0L
                    val estimatedBytes = exportQuality.estimatedFileSizeBytes(
                        durationMs = totalEstimatedMs,
                        hasStereoMusic = customMusicUri != null || ambientBed != AmbientBedStyle.NONE
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Qualité d’export MP4",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "~${WavAudioUtils.formatFileSize(estimatedBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReelExportQuality.entries.forEach { q ->
                                    FilterChip(
                                        selected = exportQuality == q,
                                        onClick = {
                                            exportQuality = q
                                            onResetGenerated()
                                        },
                                        label = {
                                            Text(
                                                "${q.labelFr} (${q.outputWidth(aspectRatio)}×${q.outputHeight(aspectRatio)})",
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("video_quality_${q.id}")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Écran de fin animé (+2 s)",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Ajoute une carte Abonne-toi avec votre @pseudo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = enableOutroCard,
                                    onCheckedChange = {
                                        enableOutroCard = it
                                        onResetGenerated()
                                    },
                                    modifier = Modifier.testTag("video_outro_card_switch")
                                )
                            }
                            if (enableOutroCard) {
                                OutlinedTextField(
                                    value = outroTitle,
                                    onValueChange = { outroTitle = it },
                                    label = { Text("Titre de fin") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = outroSubtitle,
                                    onValueChange = { outroSubtitle = it },
                                    label = { Text("Sous-titre / appel à l’action") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { onGenerateVideo(selectedClip, options) },
                        enabled = voiceoverGuardError == null,
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("video_studio_generate_button")
                    ) {
                        Icon(Icons.Rounded.MovieCreation, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (voiceoverGuardError != null) "Voix off requise pour exporter"
                            else "Générer MP4 ${exportQuality.shortLabel} (${aspectRatio.labelFr})"
                        )
                    }
                    OutlinedButton(
                        onClick = { onDuplicateWithNewHookAndVoice(selectedClip, options.hookHeadline) },
                        enabled = !isDuplicatingHookVoice && !isRendering,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("video_studio_quick_hook_voice_button")
                    ) {
                        if (isDuplicatingHookVoice) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isDuplicatingHookVoice) {
                                "Création nouveau hook + voix…"
                            } else {
                                "Variante rapide : nouveau hook + autre voix"
                            },
                            maxLines = 1
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportSubtitlesSrt(selectedClip, options) },
                            enabled = !isRendering,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("video_export_srt_button")
                        ) {
                            Text("Exporter .SRT", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onExportPlainScriptTxt(selectedClip, options) },
                            enabled = !isRendering,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("video_export_txt_button")
                        ) {
                            Text("Exporter texte", maxLines = 1)
                        }
                    }
                }

                if (showStatsDialog) {
                    ReelPerformanceDialog(
                        initial = null,
                        prefillTitle = selectedClip.title,
                        prefillHook = hookHeadline,
                        onDismiss = { showStatsDialog = false },
                        onConfirm = { entry ->
                            onSaveReelPerformance(entry)
                            showStatsDialog = false
                        }
                    )
                }

                // Publication Kit IA (Caption, DZ Hashtags, Title & Peak Hour)
                if (activePublicationKit != null) {
                    PublicationKitCard(
                        kit = activePublicationKit,
                        onCopiedNotice = onCopiedNotice
                    )
                } else {
                    FilledTonalButton(
                        onClick = { onGeneratePublicationKit(selectedClip, hookHeadline) },
                        enabled = !isGeneratingPublicationKit && !isRendering,
                        contentPadding = PaddingValues(vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("video_generate_pub_kit_button")
                    ) {
                        if (isGeneratingPublicationKit) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Générer légende, titre & hashtags DZ (IA)")
                    }
                }

                // Pre-Publication Checklist & Local Peak-Time Reminder Notification
                PublishChecklistCard(
                    checklistState = publishChecklist,
                    clipTitle = selectedClip.title,
                    expanded = expandChecklist,
                    onToggleExpanded = { expandChecklist = !expandChecklist },
                    onToggleItem = onToggleChecklistItem,
                    onResetChecklist = onResetChecklist,
                    onScheduleReminder = onScheduleReminder,
                    onCancelReminder = onCancelReminder,
                    onNotificationDenied = {
                        onCopiedNotice("Activez les notifications pour recevoir vos rappels de publication.")
                    }
                )
            }

            // Saved Videos History Section
            if (savedVideos.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VideoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Mes vidéos créées (${savedVideos.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    savedVideos.forEach { video ->
                        val dateLabel = remember(video.lastModifiedMs) {
                            SimpleDateFormat("dd MMM · HH:mm", Locale.FRENCH).format(Date(video.lastModifiedMs))
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("saved_video_${video.fileName}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = video.aspectRatio.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = video.fileName.removeSuffix(".mp4"),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (video.variantTag.isNotBlank()) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.tertiaryContainer
                                            ) {
                                                Text(
                                                    text = "VAR ${video.variantTag}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${WavAudioUtils.formatFileSize(video.fileSizeBytes)} · $dateLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val file = File(video.filePath)
                                        if (file.exists()) {
                                            previewVideoTarget = file to video.aspectRatio
                                        }
                                    },
                                    modifier = Modifier.testTag("saved_video_play_${video.fileName}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Regarder cette vidéo",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onShareVideo(File(video.filePath), selectedClip) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Partager cette vidéo",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onSaveVideoToGallery(File(video.filePath), selectedClip, video.aspectRatio) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SaveAlt,
                                        contentDescription = "Sauvegarder dans la galerie",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { videoToDelete = video }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = "Supprimer cette vidéo",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    videoToDelete?.let { video ->
        AlertDialog(
            onDismissRequest = { videoToDelete = null },
            title = { Text("Supprimer cette vidéo ?") },
            text = { Text("Le fichier « ${video.fileName} » sera supprimé de l’application.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSavedVideo(video)
                        videoToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { videoToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    previewVideoTarget?.let { (file, ratio) ->
        VideoPreviewDialog(
            videoFile = file,
            aspectRatio = ratio,
            onDismiss = { previewVideoTarget = null },
            onShare = {
                onShareVideo(file, selectedClip)
            },
            onSaveToGallery = {
                onSaveVideoToGallery(file, selectedClip, ratio)
            }
        )
    }
}

@Composable
private fun OverlayToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun EmptyVideoStudioState(
    onGoToStudio: () -> Unit,
    onGoToVocal: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.size(72.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(18.dp)
                )
            }
            Text(
                text = "Aucune voix à transformer",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Créez d’abord une voix en daridja dans le Studio ou enregistrez un vocal micro, puis transformez-le ici en vidéo MP4 pour vos réseaux sociaux.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onGoToStudio,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("video_empty_go_studio")
                ) {
                    Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Studio")
                }
                FilledTonalButton(
                    onClick = onGoToVocal,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("video_empty_go_vocal")
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Vocal")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoStudioPreviewCard(
    clip: AudioClipEntity,
    options: ReelVideoOptions,
    backgroundBitmaps: List<ImageBitmap>,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    showSafeZoneOverlay: Boolean = false,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = options.theme
    val isTall = options.aspectRatio.height > options.aspectRatio.width
    val ratio = options.aspectRatio.width.toFloat() / options.aspectRatio.height.toFloat()
    val voice = DarijaCatalog.voiceById(clip.voiceId)
    val dialect = DialectRegion.fromId(clip.dialectId)
    val bars = remember(clip.waveformCsv) { WavAudioUtils.parseWaveform(clip.waveformCsv) }

    val voiceDurationMs = clip.durationMs.coerceAtLeast(1000L)
    val inVoiceWindow = positionMs <= voiceDurationMs
    val arabicSegment = remember(options.subtitleText, options.showArabicSubtitle, voiceDurationMs, positionMs, inVoiceWindow) {
        if (!options.showArabicSubtitle || options.subtitleText.isBlank() || !inVoiceWindow) {
            null
        } else {
            val segments = ReelSubtitleEngine.buildSegments(options.subtitleText, voiceDurationMs, 6)
            ReelSubtitleEngine.activeSegmentAt(segments, positionMs)
        }
    }
    val arabicPreview = arabicSegment?.text.orEmpty()
    val activeWordIdx = remember(arabicSegment, options.karaokeSubtitles, positionMs) {
        if (options.karaokeSubtitles && arabicSegment != null) {
            ReelSubtitleEngine.activeWordIndexAt(arabicSegment, positionMs)
        } else -1
    }
    val secondaryPreview = remember(options.secondaryText, options.showSecondarySubtitle, voiceDurationMs, positionMs, inVoiceWindow) {
        if (!options.showSecondarySubtitle || options.secondaryText.isBlank() || !inVoiceWindow) {
            ""
        } else {
            val segments = ReelSubtitleEngine.buildSegments(options.secondaryText, voiceDurationMs, 8)
            ReelSubtitleEngine.activeSegmentAt(segments, positionMs)?.text.orEmpty()
        }
    }

    val captionBlock: @Composable () -> Unit = {
        if (arabicPreview.isNotBlank() || secondaryPreview.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = theme.cardOverlayColor,
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.24f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (arabicPreview.isNotBlank()) {
                        val previewWords = remember(arabicPreview) {
                            arabicPreview.split(" ").filter { it.isNotBlank() }
                        }
                        val wordPopScale = remember(arabicSegment, activeWordIdx, options.karaokeSubtitles, positionMs) {
                            if (options.karaokeSubtitles && arabicSegment != null && activeWordIdx >= 0) {
                                val local = ReelSubtitleEngine.activeWordLocalProgress(arabicSegment, activeWordIdx, positionMs)
                                ReelSubtitleEngine.karaokeWordPopScale(local)
                            } else 1f
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            if (options.karaokeSubtitles && activeWordIdx >= 0) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    previewWords.forEachIndexed { idx, word ->
                                        val isActive = idx == activeWordIdx
                                        val isPast = idx < activeWordIdx
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isActive) options.karaokeStyle.swatchColor(theme) else Color.Transparent,
                                            modifier = Modifier.graphicsLayer {
                                                if (isActive) {
                                                    scaleX = wordPopScale
                                                    scaleY = wordPopScale
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = word,
                                                fontFamily = CairoArabicFamily,
                                                fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                                fontSize = if (isTall) 11.5.sp else 10.5.sp,
                                                color = when {
                                                    isActive -> Color(options.karaokeStyle.resolvedActiveTextArgb(theme))
                                                    isPast -> theme.textColor
                                                    else -> theme.textColor.copy(alpha = 0.58f)
                                                },
                                                modifier = Modifier.padding(
                                                    horizontal = if (isActive) 4.dp else 1.dp,
                                                    vertical = if (isActive) 1.dp else 0.dp
                                                )
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = arabicPreview,
                                    fontFamily = CairoArabicFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isTall) 12.sp else 11.sp,
                                    lineHeight = 16.sp,
                                    color = theme.textColor,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (secondaryPreview.isNotBlank()) {
                        Text(
                            text = secondaryPreview,
                            fontSize = 8.5.sp,
                            color = theme.mutedTextColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    val waveformBlock: @Composable () -> Unit = {
        if (options.showWaveform) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isTall) 56.dp else 40.dp)
            ) {
                val count = 28
                val slot = size.width / count
                val barW = slot * 0.55f
                val midY = size.height / 2f
                for (i in 0 until count) {
                    val sampleIdx = ((i.toFloat() / (count - 1)) * (bars.size - 1)).toInt()
                        .coerceIn(0, (bars.size - 1).coerceAtLeast(0))
                    val amp = bars.getOrElse(sampleIdx) { 0.4f }.coerceIn(0.14f, 1f)
                    val isPlayed = i.toFloat() / count <= progress
                    val wobble = if (isPlaying) {
                        0.72f + 0.28f * abs(sin(progress * 24.0 + i * 0.55)).toFloat()
                    } else 1f
                    val barH = (size.height * amp * wobble).coerceAtLeast(6f)
                    drawRoundRect(
                        color = if (isPlayed) theme.accentColor else Color.White.copy(alpha = 0.36f),
                        topLeft = Offset(i * slot + (slot - barW) / 2f, midY - barH / 2f),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "preview_ken_burns")
    val idleSlideProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "idle_slide_progress"
    )
    val effectiveVisualProgress = if (isPlaying) progress else idleSlideProgress

    Box(
        modifier = modifier
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(theme.bgTopColor, theme.bgMidColor, theme.bgBottomColor)
                )
            )
            .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .clickable(onClick = onTogglePlay)
            .testTag("video_studio_preview_card")
    ) {
        if (backgroundBitmaps.isNotEmpty()) {
            val effectivePosMs = if (isPlaying) positionMs else (effectiveVisualProgress * durationMs).toLong()
            val previewShotPlan = remember(
                backgroundBitmaps.size,
                durationMs,
                options.matchVideoToMusic,
                options.customMusicUri,
                options.beatTimestampsMs,
                options.musicStartOffsetMs
            ) {
                if (options.matchVideoToMusic && !options.customMusicUri.isNullOrBlank()) {
                    val shiftedBeats = MusicSyncEngine.shiftBeatsForOffset(
                        beatsMs = options.beatTimestampsMs,
                        startOffsetMs = options.musicStartOffsetMs
                    )
                    MusicSyncEngine.buildShotPlan(
                        totalDurationMs = durationMs,
                        imageCount = backgroundBitmaps.size,
                        beatTimestampsMs = shiftedBeats
                    )
                } else emptyList()
            }
            val slideState = remember(previewShotPlan, backgroundBitmaps.size, effectiveVisualProgress, effectivePosMs) {
                if (previewShotPlan.isNotEmpty()) {
                    MusicSyncEngine.shotStateAt(previewShotPlan, effectivePosMs)
                } else {
                    SlideshowMath.slideStateAt(backgroundBitmaps.size, effectiveVisualProgress)
                }
            }
            val hookPunch = remember(
                effectivePosMs,
                options.hookDurationMs,
                options.enableHookZoomPunch,
                options.enableViralPacingReset
            ) {
                SlideshowMath.hookPunchScale(
                    positionMs = effectivePosMs,
                    hookDurationMs = options.hookDurationMs,
                    enabled = options.enableHookZoomPunch
                ) * SlideshowMath.viralPulseScale(
                    positionMs = effectivePosMs,
                    hookDurationMs = options.hookDurationMs,
                    enabled = options.enableViralPacingReset
                )
            }
            val trans = remember(slideState.currentIndex, slideState.blendAlpha, options.transitionStyle) {
                SlideshowMath.transitionState(
                    slideIndex = slideState.currentIndex,
                    blendAlpha = slideState.blendAlpha,
                    style = options.transitionStyle
                )
            }
            val currentTransform = remember(slideState.currentIndex, slideState.slideProgress) {
                SlideshowMath.kenBurnsTransform(slideState.currentIndex, slideState.slideProgress)
            }
            val gradeColorFilter = remember(options.colorGrade) {
                options.colorGrade.colorMatrixValues()?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
            }
            val currentBmp = backgroundBitmaps[slideState.currentIndex.coerceIn(0, backgroundBitmaps.lastIndex)]
            Image(
                bitmap = currentBmp,
                contentDescription = "Aperçu diaporama animé",
                contentScale = ContentScale.Crop,
                colorFilter = gradeColorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = trans.outgoingAlpha
                        scaleX = currentTransform.scale * trans.outgoingExtraScale * hookPunch
                        scaleY = currentTransform.scale * trans.outgoingExtraScale * hookPunch
                        translationX = (currentTransform.panXFraction + trans.outgoingOffsetX) * size.width
                        translationY = currentTransform.panYFraction * size.height
                    }
            )
            if (slideState.blendAlpha > 0.01f && slideState.nextIndex != slideState.currentIndex) {
                val nextTransform = remember(slideState.nextIndex) {
                    SlideshowMath.kenBurnsTransform(slideState.nextIndex, 0f)
                }
                val nextBmp = backgroundBitmaps[slideState.nextIndex.coerceIn(0, backgroundBitmaps.lastIndex)]
                Image(
                    bitmap = nextBmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = gradeColorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = trans.incomingAlpha
                            scaleX = nextTransform.scale * trans.incomingExtraScale * hookPunch
                            scaleY = nextTransform.scale * trans.incomingExtraScale * hookPunch
                            translationX = (nextTransform.panXFraction + trans.incomingOffsetX) * size.width
                            translationY = nextTransform.panYFraction * size.height
                        }
                )
            }
            // Live subtle radial cinema vignette matching the MP4 renderer
            if (options.vignetteIntensity > 0.02f) {
                val edgeAlpha = (options.vignetteIntensity.coerceIn(0f, 0.55f) * 0.72f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            0.0f to Color.Transparent,
                            0.48f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = edgeAlpha),
                            center = center,
                            radius = size.maxDimension * 0.72f
                        )
                    )
                }
            }
            // Live subtle film grain dots overlay matching the MP4 renderer aesthetic
            if (options.enableFilmGrain && options.filmGrainIntensity > 0.01f) {
                val grainSeed = (effectiveVisualProgress * 24f).toInt()
                val grainAlpha = (options.filmGrainIntensity.coerceIn(0f, 0.45f) * 0.38f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val rng = java.util.Random(4099L + (grainSeed % 4) * 7919L)
                    repeat(180) {
                        val gx = rng.nextFloat() * size.width
                        val gy = rng.nextFloat() * size.height
                        val dotColor = if (rng.nextBoolean()) {
                            Color.White.copy(alpha = grainAlpha)
                        } else {
                            Color.Black.copy(alpha = grainAlpha * 0.85f)
                        }
                        drawCircle(
                            color = dotColor,
                            radius = 1.2f,
                            center = Offset(gx, gy)
                        )
                    }
                }
            }
            if (options.hasAnyOverlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                )
            } else {
                // Light cinematic vignette keeping real animated photos vibrant & unobstructed
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.21f),
                                0.22f to Color.Transparent,
                                0.78f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.28f)
                            )
                        )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = if (isTall) 16.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Optional top branding + meta + hook banner
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (options.showBranding) {
                    Surface(
                        shape = CircleShape,
                        color = theme.cardOverlayColor,
                        border = BorderStroke(1.dp, theme.secondaryAccentColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "صوت ديزاد · SawtDZ",
                            fontFamily = CairoArabicFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = theme.secondaryAccentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${clip.title} • ${voice.displayName} (${dialect.labelFr})",
                        fontSize = 7.5.sp,
                        color = theme.mutedTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (options.showHookOverlay && options.hookHeadline.isNotBlank()) {
                    val inBurst = positionMs <= options.hookDurationMs
                    if (inBurst) {
                        val burstFrac = (1f - (positionMs.toFloat() / options.hookDurationMs.toFloat())).coerceIn(0.05f, 1f)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = theme.accentColor
                            ) {
                                Text(
                                    text = options.hookTriggerLabel.ifBlank { "STOP-SCROLL · 3s" }.uppercase(),
                                    fontSize = 7.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = theme.secondaryAccentColor,
                                border = BorderStroke(1.5.dp, theme.accentColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                        Text(
                                            text = options.hookHeadline,
                                            fontFamily = CairoArabicFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            color = theme.bgTopColor,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { burstFrac },
                                        color = theme.accentColor,
                                        trackColor = Color.Black.copy(alpha = 0.22f),
                                        modifier = Modifier
                                            .fillMaxWidth(0.85f)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    } else if (options.showHookAlwaysSmall) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = theme.secondaryAccentColor.copy(alpha = 0.88f)
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = options.hookHeadline,
                                    fontFamily = CairoArabicFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = theme.bgTopColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Middle content ordered by CaptionPosition
            when (options.captionPosition) {
                CaptionPosition.TOP -> {
                    if (options.showArabicSubtitle || options.showSecondarySubtitle) captionBlock()
                    waveformBlock()
                }
                CaptionPosition.CENTER -> {
                    waveformBlock()
                    if (options.showArabicSubtitle || options.showSecondarySubtitle) captionBlock()
                }
                CaptionPosition.BOTTOM -> {
                    waveformBlock()
                    if (options.showArabicSubtitle || options.showSecondarySubtitle) captionBlock()
                }
            }

            // Optional Bottom Follow CTA (last 2.2s) + progress + handle
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val previewCommentAlpha = SlideshowMath.commentPromptAlpha(progress, options.showCommentPrompt)
                if (previewCommentAlpha > 0.05f && options.commentPromptText.isNotBlank() && durationMs >= 4500L) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xDD101822),
                        border = BorderStroke(1.dp, theme.secondaryAccentColor.copy(alpha = previewCommentAlpha))
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = options.commentPromptText,
                                fontFamily = CairoArabicFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                color = Color.White.copy(alpha = previewCommentAlpha),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                val previewSaveAlpha = SlideshowMath.saveBadgeAlpha(progress, options.showSaveBadge)
                if (previewSaveAlpha > 0.05f && durationMs >= 4500L) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xD8141A24),
                        border = BorderStroke(1.dp, Color(0xFFFFD666).copy(alpha = previewSaveAlpha))
                    ) {
                        Text(
                            text = "احفظ الفيديو ⭐",
                            fontFamily = CairoArabicFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = Color.White.copy(alpha = previewSaveAlpha),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                val previewHeartAlpha = SlideshowMath.doubleTapBurstAlpha(progress, options.enableDoubleTapCue)
                if (previewHeartAlpha > 0.05f && durationMs >= 4500L) {
                    Text(
                        text = "❤️",
                        fontSize = 24.sp,
                        modifier = Modifier.graphicsLayer {
                            alpha = previewHeartAlpha
                            val s = 0.85f + 0.30f * previewHeartAlpha
                            scaleX = s
                            scaleY = s
                        }
                    )
                }
                if (options.showFollowCta && options.followCtaText.isNotBlank() && durationMs >= 3500L && positionMs >= durationMs - 2600L) {
                    val ctaElapsed = (positionMs - (durationMs - 2600L)).coerceAtLeast(0L)
                    val ctaScale = SlideshowMath.kineticCtaScale(ctaElapsed, options.enableKineticCta)
                    Surface(
                        shape = CircleShape,
                        color = theme.accentColor,
                        border = if (options.enableKineticCta) BorderStroke(1.5.dp, theme.secondaryAccentColor) else null,
                        modifier = Modifier.graphicsLayer {
                            scaleX = ctaScale
                            scaleY = ctaScale
                        }
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = options.followCtaText,
                                fontFamily = CairoArabicFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (options.showProgressBar) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0.03f, 1f) },
                        color = theme.accentColor,
                        trackColor = Color.White.copy(alpha = 0.28f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                    )
                }
                if (options.showHandle && options.handleText.isNotBlank()) {
                    val h = options.handleText.trim()
                    Text(
                        text = if (h.startsWith("@")) h else "@$h",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Preview-only TikTok / Instagram Reels safe-zone guide overlay (never exported)
        if (showSafeZoneOverlay) {
            SafeZoneOverlay(modifier = Modifier.matchParentSize())
        }

        // Play / Pause overlay
        FilledIconButton(
            onClick = onTogglePlay,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.42f),
                contentColor = Color.White
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .size(48.dp)
                .testTag("video_studio_play_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause aperçu" else "Lire l’aperçu",
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
