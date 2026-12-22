package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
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
import com.example.data.model.AudioClipEntity
import com.example.ui.components.VoiceSelectorSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.state.AppTab
import com.example.ui.theme.SawtDZTheme
import com.example.ui.viewmodel.SawtDzViewModel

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
    val snackbarHostState = remember { SnackbarHostState() }

    var pendingExportClip by remember { mutableStateOf<AudioClipEntity?>(null) }
    val createWavLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { targetUri ->
        val clip = pendingExportClip
        pendingExportClip = null
        if (targetUri != null && clip != null) {
            viewModel.exportClipToUri(clip, targetUri)
        }
    }

    val launchExportAs: (AudioClipEntity) -> Unit = { clip ->
        pendingExportClip = clip
        createWavLauncher.launch(AudioExporter.buildExportFileName(clip))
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

    BackHandler(enabled = uiState.activeTab == AppTab.LIBRARY) {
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
                        onAdaptClicked = viewModel::adaptTextToDarija,
                        onAdaptAndSpeakClicked = viewModel::adaptAndGenerateSpeech,
                        onSpeakDirectClicked = viewModel::generateSpeechDirect,
                        onTogglePlay = viewModel::togglePlayClip,
                        onSeek = viewModel::seekClip,
                        onShareClip = viewModel::shareClip,
                        onSaveClipToMusic = viewModel::saveClipToMusic,
                        onExportClipAs = launchExportAs,
                        onCopiedNotice = viewModel::showMessage,
                        modifier = Modifier.weight(1f)
                    )

                    AppTab.LIBRARY -> LibraryScreen(
                        clips = uiState.clips,
                        searchQuery = uiState.searchQuery,
                        filterDialectId = uiState.filterDialectId,
                        playbackState = playbackState,
                        onSearchQueryChanged = viewModel::onSearchQueryChanged,
                        onFilterDialectSelected = viewModel::onFilterDialectSelected,
                        onTogglePlay = viewModel::togglePlayClip,
                        onSeek = viewModel::seekClip,
                        onShareClip = viewModel::shareClip,
                        onSaveClipToMusic = viewModel::saveClipToMusic,
                        onExportClipAs = launchExportAs,
                        onReuseClip = viewModel::loadClipIntoStudio,
                        onRenameClip = viewModel::renameClip,
                        onDeleteClip = viewModel::deleteClip,
                        onGoToStudio = { viewModel.selectTab(AppTab.STUDIO) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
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
}
