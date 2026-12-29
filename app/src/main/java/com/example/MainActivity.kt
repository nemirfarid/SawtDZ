package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.app.configureAppCheck
import com.example.data.audio.AudioExporter
import com.example.data.audio.VideoExporter
import com.example.data.model.AudioClipEntity
import com.example.data.model.ExportFormat
import com.example.data.model.VoiceEngineMode
import com.example.ui.components.CreatorProfileSheet
import com.example.ui.components.DialogueReelSheet
import com.example.ui.components.DockedAudioPlayerBar
import com.example.ui.components.ExpandedAudioPlayerSheet
import com.example.ui.components.FirebaseDiagnosticSheet
import com.example.ui.components.SeriesCreatorSheet
import com.example.ui.components.VoiceSelectorSheet
import com.example.ui.screens.HookAssistantScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VideoStudioScreen
import com.example.ui.screens.VocalRecorderScreen
import com.example.ui.state.AppTab
import com.example.ui.theme.SawtDZTheme
import com.example.ui.viewmodel.SawtDzViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before setContent, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val viewModel: SawtDzViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = uiState.darkModeOverride ?: systemDark

            SawtDZTheme(darkTheme = isDark) {
                SawtDzAppRoot(
                    viewModel = viewModel,
                    isDarkTheme = isDark
                )
            }
        }
    }
}

@Composable
private fun SawtDzAppRoot(
    viewModel: SawtDzViewModel,
    isDarkTheme: Boolean
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val recordingState by viewModel.recordingState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingExportClip by remember { mutableStateOf<Pair<AudioClipEntity, ExportFormat>?>(null) }
    var pendingExportVideo by remember { mutableStateOf<File?>(null) }
    var showPlayerSheet by remember { mutableStateOf(false) }
    var showFirebaseDiagnosticSheet by remember { mutableStateOf(false) }
    var showSawtVoix by remember { mutableStateOf(false) }
    var showCloudKeys by remember { mutableStateOf(false) }

    val activeClip = remember(playbackState.activeClipId, uiState.clips) {
        playbackState.activeClipId?.let { id ->
            uiState.clips.firstOrNull { it.id == id }
        }
    }

    val createM4aLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.M4A.mimeType)
    ) { targetUri ->
        val pending = pendingExportClip
        pendingExportClip = null
        if (targetUri != null && pending != null) {
            viewModel.exportClipToUri(pending.first, targetUri, pending.second)
        }
    }

    val createWavLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.WAV.mimeType)
    ) { targetUri ->
        val pending = pendingExportClip
        pendingExportClip = null
        if (targetUri != null && pending != null) {
            viewModel.exportClipToUri(pending.first, targetUri, pending.second)
        }
    }

    val launchExportAs: (AudioClipEntity, ExportFormat) -> Unit = { clip, format ->
        pendingExportClip = clip to format
        val fileName = AudioExporter.buildExportFileName(clip, format)
        if (format == ExportFormat.M4A) {
            createM4aLauncher.launch(fileName)
        } else {
            createWavLauncher.launch(fileName)
        }
    }

    val createMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(VideoExporter.MIME_MP4)
    ) { targetUri ->
        val videoFile = pendingExportVideo
        pendingExportVideo = null
        if (targetUri != null && videoFile != null) {
            viewModel.exportGeneratedVideoToUri(videoFile, targetUri)
        }
    }

    val saveSmart: (AudioClipEntity, ExportFormat) -> Unit = { clip, format ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            viewModel.saveClipToMusic(clip, format)
        } else {
            launchExportAs(clip, format)
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        val message = uiState.toastMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeToast()
        }
    }

    LaunchedEffect(playbackState.errorMessage) {
        val err = playbackState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
        }
    }

    BackHandler(enabled = uiState.activeTab != AppTab.STUDIO) {
        viewModel.selectTab(AppTab.STUDIO)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    Column {
                        DockedAudioPlayerBar(
                            clip = activeClip,
                            playbackState = playbackState,
                            onExpand = { showPlayerSheet = true },
                            onTogglePlayPause = { activeClip?.let { viewModel.togglePlayClip(it) } },
                            onSaveWav = { clip -> saveSmart(clip, ExportFormat.M4A) },
                            onClose = {
                                showPlayerSheet = false
                                viewModel.stopPlayback()
                            }
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            NavigationBarItem(
                                selected = uiState.activeTab == AppTab.STUDIO,
                                onClick = { viewModel.selectTab(AppTab.STUDIO) },
                                icon = {
                                    Icon(
                                        imageVector = if (uiState.activeTab == AppTab.STUDIO) {
                                            Icons.Rounded.GraphicEq
                                        } else {
                                            Icons.Outlined.GraphicEq
                                        },
                                        contentDescription = stringResource(R.string.nav_studio)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_studio)) },
                                modifier = Modifier.testTag("nav_studio_tab")
                            )
                            NavigationBarItem(
                                selected = uiState.activeTab == AppTab.HOOKS,
                                onClick = { viewModel.selectTab(AppTab.HOOKS) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (uiState.savedHooks.isNotEmpty()) {
                                                Badge { Text("${uiState.savedHooks.size}") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.HOOKS) {
                                                Icons.Rounded.AutoAwesome
                                            } else {
                                                Icons.Outlined.AutoAwesome
                                            },
                                            contentDescription = stringResource(R.string.nav_hooks)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_hooks)) },
                                modifier = Modifier.testTag("nav_hooks_tab")
                            )
                            NavigationBarItem(
                                selected = uiState.activeTab == AppTab.VOCAL,
                                onClick = { viewModel.selectTab(AppTab.VOCAL) },
                                icon = {
                                    Icon(
                                        imageVector = if (uiState.activeTab == AppTab.VOCAL) {
                                            Icons.Rounded.Mic
                                        } else {
                                            Icons.Outlined.Mic
                                        },
                                        contentDescription = stringResource(R.string.nav_vocal)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_vocal)) },
                                modifier = Modifier.testTag("nav_vocal_tab")
                            )
                            NavigationBarItem(
                                selected = uiState.activeTab == AppTab.VIDEO,
                                onClick = { viewModel.selectTab(AppTab.VIDEO) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (uiState.savedVideos.isNotEmpty()) {
                                                Badge { Text("${uiState.savedVideos.size}") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.VIDEO) {
                                                Icons.Rounded.MovieCreation
                                            } else {
                                                Icons.Outlined.MovieCreation
                                            },
                                            contentDescription = stringResource(R.string.nav_video)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_video)) },
                                modifier = Modifier.testTag("nav_video_tab")
                            )
                            NavigationBarItem(
                                selected = uiState.activeTab == AppTab.LIBRARY,
                                onClick = { viewModel.selectTab(AppTab.LIBRARY) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (uiState.clips.isNotEmpty()) {
                                                Badge { Text("${uiState.clips.size}") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.LIBRARY) {
                                                Icons.Rounded.LibraryMusic
                                            } else {
                                                Icons.Outlined.LibraryMusic
                                            },
                                            contentDescription = stringResource(R.string.nav_library)
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_library)) },
                                modifier = Modifier.testTag("nav_library_tab")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.STUDIO,
                            onClick = { viewModel.selectTab(AppTab.STUDIO) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.activeTab == AppTab.STUDIO) {
                                        Icons.Rounded.GraphicEq
                                    } else {
                                        Icons.Outlined.GraphicEq
                                    },
                                    contentDescription = stringResource(R.string.nav_studio)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            modifier = Modifier.testTag("nav_studio_rail")
                        )
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.HOOKS,
                            onClick = { viewModel.selectTab(AppTab.HOOKS) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (uiState.savedHooks.isNotEmpty()) {
                                            Badge { Text("${uiState.savedHooks.size}") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (uiState.activeTab == AppTab.HOOKS) {
                                            Icons.Rounded.AutoAwesome
                                        } else {
                                            Icons.Outlined.AutoAwesome
                                        },
                                        contentDescription = stringResource(R.string.nav_hooks)
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.nav_hooks)) },
                            modifier = Modifier.testTag("nav_hooks_rail")
                        )
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.VOCAL,
                            onClick = { viewModel.selectTab(AppTab.VOCAL) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.activeTab == AppTab.VOCAL) {
                                        Icons.Rounded.Mic
                                    } else {
                                        Icons.Outlined.Mic
                                    },
                                    contentDescription = stringResource(R.string.nav_vocal)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_vocal)) },
                            modifier = Modifier.testTag("nav_vocal_rail")
                        )
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.VIDEO,
                            onClick = { viewModel.selectTab(AppTab.VIDEO) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (uiState.savedVideos.isNotEmpty()) {
                                            Badge { Text("${uiState.savedVideos.size}") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (uiState.activeTab == AppTab.VIDEO) {
                                            Icons.Rounded.MovieCreation
                                        } else {
                                            Icons.Outlined.MovieCreation
                                        },
                                        contentDescription = stringResource(R.string.nav_video)
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.nav_video)) },
                            modifier = Modifier.testTag("nav_video_rail")
                        )
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.LIBRARY,
                            onClick = { viewModel.selectTab(AppTab.LIBRARY) },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (uiState.clips.isNotEmpty()) {
                                            Badge { Text("${uiState.clips.size}") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (uiState.activeTab == AppTab.LIBRARY) {
                                            Icons.Rounded.LibraryMusic
                                        } else {
                                            Icons.Outlined.LibraryMusic
                                        },
                                        contentDescription = stringResource(R.string.nav_library)
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.nav_library)) },
                            modifier = Modifier.testTag("nav_library_rail")
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    when (uiState.activeTab) {
                        AppTab.STUDIO -> StudioScreen(
                            uiState = uiState,
                            playbackState = playbackState,
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = { viewModel.setDarkTheme(!isDarkTheme) },
                            onSourceTextChanged = viewModel::onSourceTextChanged,
                            onDarijaArabicChanged = viewModel::onDarijaArabicChanged,
                            onClipTitleChanged = viewModel::onClipTitleChanged,
                            onClearText = viewModel::clearSourceText,
                            onApplyPreset = viewModel::applyPreset,
                            onOpenVoiceSheet = { viewModel.setVoiceSheetVisible(true) },
                            onSelectVoiceGender = viewModel::selectVoiceGender,
                            onSelectVoice = viewModel::selectVoice,
                            onSelectTone = viewModel::selectTone,
                            onSelectPace = viewModel::selectPace,
                            onSelectCategory = viewModel::selectCategory,
                            onAppendTag = viewModel::appendExpressiveTag,
                            onSelectEngineMode = viewModel::selectEngineMode,
                            onAdaptClicked = viewModel::adaptTextToDarija,
                            onAdaptAndSpeakClicked = viewModel::adaptAndGenerateSpeech,
                            onSpeakDirectClicked = viewModel::generateSpeechDirect,
                            onTogglePlay = viewModel::togglePlayClip,
                            onSeek = viewModel::seekClip,
                            onShareClip = { clip -> viewModel.shareClip(clip, ExportFormat.M4A) },
                            onSaveClipToMusic = { clip -> saveSmart(clip, ExportFormat.M4A) },
                            onExportClipAs = { clip -> launchExportAs(clip, ExportFormat.M4A) },
                            onCreateVideo = viewModel::openReelCreator,
                            onCopiedNotice = viewModel::showMessage,
                            onOpenDialogueSheet = { viewModel.setDialogueSheetVisible(true) },
                            onOpenSeriesSheet = { viewModel.setSeriesSheetVisible(true) },
                            onOpenSettings = { viewModel.setCreatorProfileSheetVisible(true) },
                            onOpenFirebaseDiagnostic = { showFirebaseDiagnosticSheet = true },
                            onOpenSawtVoix = { showSawtVoix = true },
                            onOpenCloudKeys = { showCloudKeys = true },
                            modifier = Modifier.weight(1f)
                        )

                        AppTab.HOOKS -> HookAssistantScreen(
                            topic = uiState.hookTopic,
                            selectedNiche = uiState.hookNiche,
                            selectedPlatform = uiState.hookPlatform,
                            selectedGoal = uiState.hookGoal,
                            selectedDialect = uiState.selectedDialect,
                            selectedAngle = uiState.hookAngle,
                            selectedDuration = uiState.selectedReelDuration,
                            phase = uiState.hookAssistantPhase,
                            strategyNoteFr = uiState.hookStrategyNote,
                            generatedHooks = uiState.generatedSmartHooks,
                            refinementCount = uiState.hookRefinementCount,
                            activeScriptKit = uiState.activeScriptKit,
                            isGeneratingScriptKit = uiState.isGeneratingScriptKit,
                            expressPipeline = uiState.expressPipeline,
                            savedHooks = uiState.savedHooks,
                            clips = uiState.clips,
                            weeklyPlan = uiState.weeklyPlan,
                            weeklyStreakCount = uiState.weeklyStreakCount,
                            isGeneratingWeeklyPlan = uiState.isGeneratingWeeklyPlan,
                            weeklyPlanError = uiState.weeklyPlanError,
                            onTopicChanged = viewModel::onHookTopicChanged,
                            onSelectNiche = viewModel::selectHookNiche,
                            onSelectPlatform = viewModel::selectHookPlatform,
                            onSelectGoal = viewModel::selectHookGoal,
                            onSelectDialect = viewModel::selectDialect,
                            onSelectAngle = viewModel::selectHookAngle,
                            onSelectDuration = viewModel::selectReelDuration,
                            onImportClipContext = viewModel::importClipContextToHooks,
                            onGenerateHooks = viewModel::generateSmartHooks,
                            onRefineHooks = viewModel::refineSmartHooks,
                            onResetSession = viewModel::resetHookSession,
                            onToggleSaveHook = viewModel::toggleSaveSmartHook,
                            onDeleteSavedHook = viewModel::deleteSavedHook,
                            onUseHookInStudio = viewModel::sendHookToStudio,
                            onUseHookInVideo = viewModel::sendHookToVideo,
                            onGenerateFullScript = viewModel::generateScriptKitForHook,
                            onExpressCreateReel = viewModel::runExpressHookToReel,
                            onCancelExpressPipeline = viewModel::cancelExpressPipeline,
                            onDismissScriptKit = viewModel::clearActiveScriptKit,
                            onSendScriptKitToStudio = viewModel::sendScriptKitToStudio,
                            onGenerateWeeklyPlan = viewModel::generateWeeklyReelPlan,
                            onToggleWeeklyDayCompleted = viewModel::toggleWeeklyDayCompleted,
                            onOpenCreatorProfile = { viewModel.setCreatorProfileSheetVisible(true) },
                            onCopiedNotice = viewModel::showMessage,
                            onSwitchToOffline = {
                                viewModel.selectEngineMode(VoiceEngineMode.LOCAL_DEVICE)
                                viewModel.selectTab(AppTab.STUDIO)
                                viewModel.showMessage("Mode Hors-ligne activé.")
                            },
                            onOpenFirebaseDiagnostic = { showFirebaseDiagnosticSheet = true },
                            modifier = Modifier.weight(1f)
                        )

                        AppTab.VOCAL -> VocalRecorderScreen(
                            uiState = uiState,
                            recordingState = recordingState,
                            playbackState = playbackState,
                            onVocalTitleChanged = viewModel::onVocalTitleChanged,
                            onVocalNoteChanged = viewModel::onVocalNoteChanged,
                            onSelectEffect = viewModel::selectVocalEffect,
                            onSelectCategory = viewModel::selectVocalCategory,
                            onStartRecording = viewModel::startVocalRecording,
                            onStopAndSave = viewModel::stopAndSaveVocalRecording,
                            onCancelRecording = viewModel::cancelVocalRecording,
                            onTogglePlay = viewModel::togglePlayClip,
                            onSeek = viewModel::seekClip,
                            onShareClip = { clip -> viewModel.shareClip(clip, ExportFormat.M4A) },
                            onSaveClipToMusic = { clip -> saveSmart(clip, ExportFormat.M4A) },
                            onExportClipAs = { clip -> launchExportAs(clip, ExportFormat.M4A) },
                            onCreateVideo = viewModel::openReelCreator,
                            modifier = Modifier.weight(1f)
                        )

                        AppTab.VIDEO -> VideoStudioScreen(
                            clips = uiState.clips,
                            selectedClipId = uiState.reelSelectedClipId,
                            savedVideos = uiState.savedVideos,
                            playbackState = playbackState,
                            isRendering = uiState.isRenderingVideo,
                            renderProgress = uiState.videoRenderProgress,
                            generatedVideoFile = uiState.generatedVideoFile,
                            videoError = uiState.videoError,
                            aiHooksByClipId = uiState.aiHooksByClipId,
                            isGeneratingHooks = uiState.isGeneratingHooks,
                            onGenerateAiHooks = viewModel::generateAiViralHooks,
                            externalHookOverride = uiState.pendingVideoHookOverride,
                            onConsumeExternalHookOverride = viewModel::consumePendingVideoHookOverride,
                            activePublicationKit = uiState.activePublicationKit,
                            isGeneratingPublicationKit = uiState.isGeneratingPublicationKit,
                            onGeneratePublicationKit = viewModel::generatePublicationKitForClip,
                            onCopiedNotice = viewModel::showMessage,
                            onSelectClip = viewModel::selectReelClip,
                            onTogglePlayClip = viewModel::togglePlayClip,
                            onGenerateVideo = viewModel::generateReelVideo,
                            onCancelRender = viewModel::cancelReelVideoRender,
                            onResetGenerated = viewModel::resetGeneratedVideo,
                            onShareVideo = viewModel::shareGeneratedVideo,
                            onSaveVideoToGallery = { file, clip, ratio ->
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    viewModel.saveGeneratedVideoToGallery(file, clip, ratio)
                                } else {
                                    pendingExportVideo = file
                                    val name = if (clip != null) VideoExporter.buildVideoFileName(clip, ratio) else file.name
                                    createMp4Launcher.launch(name)
                                }
                            },
                            onExportVideoAs = { file, clip, ratio ->
                                pendingExportVideo = file
                                val name = if (clip != null) VideoExporter.buildVideoFileName(clip, ratio) else file.name
                                createMp4Launcher.launch(name)
                            },
                            onDeleteSavedVideo = viewModel::deleteSavedVideo,
                            onGoToStudio = { viewModel.selectTab(AppTab.STUDIO) },
                            onGoToVocal = { viewModel.selectTab(AppTab.VOCAL) },
                            creatorProfile = uiState.creatorProfile,
                            onOpenCreatorProfile = { viewModel.setCreatorProfileSheetVisible(true) },
                            isPreparingMixPreview = uiState.isPreparingMixPreview,
                            isMixPreviewPlaying = playbackState.activeClipId == SawtDzViewModel.MIX_PREVIEW_CLIP_ID && playbackState.isPlaying,
                            onTogglePreviewMix = viewModel::togglePreviewMixedAudio,
                            isGeneratingScenes = uiState.isGeneratingScenes,
                            sceneGenerationStatus = uiState.sceneGenerationStatus,
                            sceneGenerationProgress = uiState.sceneGenerationProgress,
                            sceneGenerationError = uiState.sceneGenerationError,
                            generatedSceneUrisByClipId = uiState.generatedSceneUrisByClipId,
                            onGenerateAiScenes = viewModel::generateAiScenesForClip,
                            onClearAiScenes = viewModel::clearAiScenesForClip,
                            onDuplicateAsVariant = viewModel::duplicateReelAsVariant,
                            isTrimmingAudio = uiState.isTrimmingAudio,
                            onTrimAndSaveClip = viewModel::trimAndSaveClip,
                            publishChecklist = uiState.publishChecklist,
                            onToggleChecklistItem = viewModel::togglePublishChecklistItem,
                            onResetChecklist = viewModel::resetPublishChecklist,
                            onScheduleReminder = viewModel::schedulePublishReminder,
                            onCancelReminder = viewModel::cancelPublishReminder,
                            defaultViralNiche = uiState.hookNiche,
                            defaultViralPlatform = uiState.hookPlatform,
                            isDiscoveringTrends = uiState.isDiscoveringTrends,
                            discoveredViralTrends = uiState.discoveredViralTrends,
                            trendError = uiState.trendError,
                            isAdaptingToViral = uiState.isAdaptingToViral,
                            activeViralAdaptation = uiState.activeViralAdaptation,
                            viralAdaptError = uiState.viralAdaptError,
                            onDiscoverTrends = viewModel::discoverViralTrends,
                            onAdaptToViralBlueprint = viewModel::adaptClipToViralBlueprint,
                            onClearViralAdaptation = viewModel::clearViralAdaptation,
                            isGeneratingCover = uiState.isGeneratingCover,
                            generatedCoverFile = uiState.generatedCoverFile,
                            isGeneratingCarousel = uiState.isGeneratingCarousel,
                            generatedCarouselFiles = uiState.generatedCarouselFiles,
                            onGenerateCover = viewModel::generateReelCover,
                            onSaveCover = viewModel::saveCoverToGallery,
                            onShareCover = viewModel::shareCoverImage,
                            onGenerateCarousel = viewModel::generateCarouselSlides,
                            onSaveCarousel = viewModel::saveCarouselToGallery,
                            onShareCarousel = viewModel::shareCarouselImages,
                            favoriteTrackIds = uiState.favoriteTrackIds,
                            previewingTrackId = if (playbackState.activeClipId == SawtDzViewModel.TRACK_PREVIEW_CLIP_ID && playbackState.isPlaying) {
                                uiState.previewingTrackId
                            } else null,
                            onToggleFavoriteTrack = viewModel::toggleFavoriteTrack,
                            onTogglePreviewTrack = viewModel::togglePreviewLibraryTrack,
                            onStopTrackPreview = viewModel::stopTrackPreview,
                            isDuplicatingHookVoice = uiState.isDuplicatingHookVoice,
                            onDuplicateWithNewHookAndVoice = viewModel::duplicateWithNewHookAndVoice,
                            onOpenDialogueSheet = { viewModel.setDialogueSheetVisible(true) },
                            isExtendingScriptForMusic = uiState.isExtendingScriptForMusic,
                            extendedScriptSuggestionAr = uiState.extendedScriptSuggestionAr,
                            extendedScriptSuggestionFr = uiState.extendedScriptSuggestionFr,
                            onExtendScriptForMusic = viewModel::extendScriptForMusicDuration,
                            onApplyExtendedScript = viewModel::applyExtendedScriptToStudio,
                            onDismissExtendedScript = viewModel::clearExtendedScriptSuggestion,
                            stylePresets = uiState.stylePresets,
                            activeStylePresetId = uiState.activeStylePresetId,
                            onSaveStylePreset = viewModel::saveVideoStylePreset,
                            onDeleteStylePreset = viewModel::deleteVideoStylePreset,
                            onSelectStylePreset = viewModel::markActiveStylePreset,
                            projectDrafts = uiState.projectDrafts,
                            onSaveProjectDraft = viewModel::saveVideoProjectDraft,
                            onDeleteProjectDraft = viewModel::deleteVideoProjectDraft,
                            onExportSubtitlesSrt = viewModel::exportSubtitlesSrt,
                            onExportPlainScriptTxt = viewModel::exportPlainScriptTxt,
                            silencePreset = uiState.silencePreset,
                            onSelectSilencePreset = viewModel::selectSilencePreset,
                            onSaveReelPerformance = viewModel::saveReelPerformanceEntry,
                            onOpenSeriesSheet = { viewModel.setSeriesSheetVisible(true) },
                            pendingReelMedia = uiState.pendingReelMedia,
                            onUpdatePendingReelMedia = viewModel::updatePendingReelMedia,
                            modifier = Modifier.weight(1f)
                        )

                        AppTab.LIBRARY -> LibraryScreen(
                            clips = uiState.clips,
                            searchQuery = uiState.searchQuery,
                            filterDialectId = uiState.filterDialectId,
                            filterCategoryId = uiState.filterCategoryId,
                            filterFavoritesOnly = uiState.filterFavoritesOnly,
                            playbackState = playbackState,
                            onSearchQueryChanged = viewModel::onSearchQueryChanged,
                            onFilterDialectSelected = viewModel::onFilterDialectSelected,
                            onFilterCategorySelected = viewModel::onFilterCategorySelected,
                            onToggleFavoritesFilter = viewModel::toggleFavoritesFilter,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onMoveToCategory = viewModel::moveClipToCategory,
                            onTogglePlay = viewModel::togglePlayClip,
                            onSeek = viewModel::seekClip,
                            onShareClip = { clip -> viewModel.shareClip(clip, ExportFormat.M4A) },
                            onSaveClipToMusic = { clip -> saveSmart(clip, ExportFormat.M4A) },
                            onExportClipAs = { clip -> launchExportAs(clip, ExportFormat.M4A) },
                            onCreateVideo = viewModel::openReelCreator,
                            onReuseClip = viewModel::loadClipIntoStudio,
                            onRenameClip = viewModel::renameClip,
                            onDeleteClip = viewModel::deleteClip,
                            onGoToStudio = { viewModel.selectTab(AppTab.STUDIO) },
                            reelPerformanceEntries = uiState.reelPerformanceEntries,
                            onSaveReelPerformance = viewModel::saveReelPerformanceEntry,
                            onDeleteReelPerformance = viewModel::deleteReelPerformanceEntry,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (useNavRail) {
                        DockedAudioPlayerBar(
                            clip = activeClip,
                            playbackState = playbackState,
                            onExpand = { showPlayerSheet = true },
                            onTogglePlayPause = { activeClip?.let { viewModel.togglePlayClip(it) } },
                            onSaveWav = { clip -> saveSmart(clip, ExportFormat.M4A) },
                            onClose = {
                                showPlayerSheet = false
                                viewModel.stopPlayback()
                            }
                        )
                    }
                }
            }
        }
    }

    if (showPlayerSheet && activeClip != null) {
        ExpandedAudioPlayerSheet(
            clip = activeClip,
            playbackState = playbackState,
            onTogglePlayPause = { viewModel.togglePlayClip(activeClip) },
            onSkipBy = viewModel::skipActiveClip,
            onSeek = { fraction -> viewModel.seekClip(activeClip, fraction) },
            onSpeedSelected = viewModel::setPlaybackSpeed,
            onSaveToMusic = saveSmart,
            onExportAs = launchExportAs,
            onShare = viewModel::shareClip,
            onCreateVideo = viewModel::openReelCreator,
            onDismiss = { showPlayerSheet = false }
        )
    }

    if (uiState.showVoiceSheet) {
        VoiceSelectorSheet(
            selectedVoice = uiState.selectedVoice,
            selectedDialect = uiState.selectedDialect,
            selectedTone = uiState.selectedTone,
            onSelectVoice = viewModel::selectVoice,
            onSelectDialect = viewModel::selectDialect,
            onSelectTone = viewModel::selectTone,
            onDismiss = { viewModel.setVoiceSheetVisible(false) }
        )
    }

    if (uiState.showCreatorProfileSheet) {
        CreatorProfileSheet(
            profile = uiState.creatorProfile,
            onSave = viewModel::saveCreatorProfile,
            onDismiss = { viewModel.setCreatorProfileSheetVisible(false) },
            onOpenFirebaseDiagnostic = {
                viewModel.setCreatorProfileSheetVisible(false)
                showFirebaseDiagnosticSheet = true
            }
        )
    }

    if (showCloudKeys) {
        com.example.ui.screens.CloudVoiceKeysScreen(onDismiss = { showCloudKeys = false })
    }

    if (showSawtVoix) {
        com.example.ui.screens.SawtVoixScreen(
            onDismiss = { showSawtVoix = false },
            onCreateVideo = { clip -> viewModel.openReelCreator(clip) }
        )
    }

    if (showFirebaseDiagnosticSheet) {
        FirebaseDiagnosticSheet(
            onSwitchToOffline = {
                viewModel.selectEngineMode(VoiceEngineMode.LOCAL_DEVICE)
                viewModel.selectTab(AppTab.STUDIO)
                viewModel.showMessage("Mode Hors-ligne activé.")
            },
            onNotice = viewModel::showMessage,
            onDismiss = { showFirebaseDiagnosticSheet = false }
        )
    }

    if (uiState.showDialogueSheet) {
        DialogueReelSheet(
            voiceA = uiState.dialogueVoiceA,
            voiceB = uiState.dialogueVoiceB,
            lines = uiState.dialogueLines,
            topic = uiState.dialogueTopic,
            isGeneratingScript = uiState.isGeneratingDialogueScript,
            isSynthesizing = uiState.isSynthesizingDialogue,
            synthesisStatus = uiState.dialogueSynthesisStatus,
            errorMessage = uiState.dialogueError,
            onDismiss = { viewModel.setDialogueSheetVisible(false) },
            onSelectVoiceA = viewModel::selectDialogueVoiceA,
            onSelectVoiceB = viewModel::selectDialogueVoiceB,
            onTopicChanged = viewModel::onDialogueTopicChanged,
            onApplyPreset = viewModel::applyDialoguePreset,
            onGenerateScriptAi = viewModel::generateDialogueScriptAi,
            onUpdateLineText = viewModel::updateDialogueLineText,
            onSwapLineSpeaker = viewModel::swapDialogueLineSpeaker,
            onDeleteLine = viewModel::deleteDialogueLine,
            onAddLine = viewModel::addDialogueLine,
            onSynthesizeDialogue = viewModel::synthesizeDialogueReel
        )
    }

    if (uiState.showSeriesSheet) {
        SeriesCreatorSheet(
            topic = uiState.seriesTopic,
            episodes = uiState.seriesEpisodes,
            isGenerating = uiState.isGeneratingSeries,
            errorMessage = uiState.seriesError,
            onDismiss = { viewModel.setSeriesSheetVisible(false) },
            onTopicChanged = viewModel::onSeriesTopicChanged,
            onGenerateSeries = viewModel::generateThreePartSeries,
            onLoadEpisodeIntoStudio = viewModel::loadSeriesEpisodeIntoStudio
        )
    }
}
