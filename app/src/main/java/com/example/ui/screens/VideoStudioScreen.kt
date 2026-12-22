package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoLibrary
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.audio.HookSfxType
import com.example.data.audio.PlaybackState
import com.example.data.audio.WavAudioUtils
import com.example.data.local.CreatorProfile
import com.example.data.model.AudioClipEntity
import com.example.data.model.CaptionPosition
import com.example.data.model.ClipSourceKind
import com.example.data.model.DarijaCatalog
import com.example.data.model.DialectRegion
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelFullScriptKit
import com.example.data.model.ReelSubtitleEngine
import com.example.data.model.ReelVideoOptions
import com.example.data.model.ReelVisualTheme
import com.example.data.model.SavedVideoItem
import com.example.data.model.SlideshowMath
import com.example.data.model.ViralHook
import com.example.data.model.ViralHookLibrary
import com.example.ui.components.PublicationKitCard
import com.example.ui.components.VideoPreviewDialog
import com.example.ui.theme.CairoArabicFamily
import kotlinx.coroutines.Dispatchers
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

                var aspectRatio by remember(selectedClip.id) { mutableStateOf(ReelAspectRatio.VERTICAL_9_16) }
                var theme by remember(selectedClip.id, creatorProfile.defaultThemeId) {
                    mutableStateOf(creatorProfile.defaultTheme)
                }
                var hookHeadline by remember(selectedClip.id) { mutableStateOf(defaultHook.headlineAr) }
                var hookTriggerLabel by remember(selectedClip.id) { mutableStateOf(defaultHook.triggerLabel) }
                LaunchedEffect(externalHookOverride) {
                    val override = externalHookOverride ?: return@LaunchedEffect
                    hookHeadline = override.headlineAr
                    hookTriggerLabel = override.triggerLabel
                    onConsumeExternalHookOverride()
                }
                var showFollowCta by remember(selectedClip.id) { mutableStateOf(true) }
                var followCtaText by remember(selectedClip.id, creatorProfile.defaultCtaText) {
                    mutableStateOf(creatorProfile.defaultCtaText)
                }
                var subtitleText by remember(selectedClip.id) {
                    mutableStateOf(selectedClip.darijaArabic.ifBlank { selectedClip.sourceText })
                }
                var secondaryText by remember(selectedClip.id) { mutableStateOf(selectedClip.darijaArabizi) }
                var showArabic by remember(selectedClip.id) { mutableStateOf(true) }
                var showSecondary by remember(selectedClip.id) {
                    mutableStateOf(selectedClip.darijaArabizi.isNotBlank())
                }
                var karaokeSubtitles by remember(selectedClip.id) { mutableStateOf(true) }
                var showWaveform by remember(selectedClip.id) { mutableStateOf(true) }
                var captionPosition by remember(selectedClip.id) { mutableStateOf(CaptionPosition.BOTTOM) }
                var handleText by remember(creatorProfile.handleText) { mutableStateOf(creatorProfile.handleText) }
                var hookSfx by remember(selectedClip.id, creatorProfile.defaultHookSfxId) {
                    mutableStateOf(creatorProfile.defaultHookSfx)
                }
                var ambientBed by remember(selectedClip.id, creatorProfile.defaultAmbientBedId) {
                    mutableStateOf(creatorProfile.defaultAmbientBed)
                }
                var ambientVolume by remember(selectedClip.id) { mutableStateOf(0.14f) }
                var backgroundImageUris by remember(selectedClip.id) { mutableStateOf<List<String>>(emptyList()) }
                // 0 = 0-3s Hook Burst, 1 = Corps, 2 = Fin CTA
                var previewMoment by remember(selectedClip.id) { mutableStateOf(0) }

                val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickMultipleVisualMedia(ReelVideoOptions.MAX_SLIDESHOW_PHOTOS)
                ) { uris: List<Uri> ->
                    if (uris.isNotEmpty()) {
                        val added = uris.map { it.toString() }
                        backgroundImageUris = (backgroundImageUris + added)
                            .distinct()
                            .take(ReelVideoOptions.MAX_SLIDESHOW_PHOTOS)
                        onResetGenerated()
                    }
                }

                val previewBitmaps by produceState<List<ImageBitmap>>(
                    initialValue = emptyList(),
                    backgroundImageUris
                ) {
                    value = if (backgroundImageUris.isEmpty()) {
                        emptyList()
                    } else {
                        withContext(Dispatchers.IO) {
                            backgroundImageUris.mapNotNull { uriStr ->
                                runCatching {
                                    val uri = Uri.parse(uriStr)
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                    context.contentResolver.openInputStream(uri)?.use { stream ->
                                        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                                    }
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
                    showFollowCta = showFollowCta,
                    followCtaText = followCtaText,
                    subtitleText = subtitleText,
                    secondaryText = secondaryText,
                    showArabicSubtitle = showArabic,
                    showSecondarySubtitle = showSecondary,
                    karaokeSubtitles = karaokeSubtitles,
                    showWaveform = showWaveform,
                    captionPosition = captionPosition,
                    handleText = handleText,
                    backgroundImageUri = backgroundImageUris.firstOrNull(),
                    backgroundImageUris = backgroundImageUris,
                    hookSfx = hookSfx,
                    ambientBed = ambientBed,
                    ambientVolume = ambientVolume
                )

                val isActive = playbackState.activeClipId == selectedClip.id || isMixPreviewPlaying
                val isPlaying = isActive && playbackState.isPlaying
                val durationMs = if (isActive && playbackState.durationMs > 0L) {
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
                }

                // 2b. Viral 3-Second Hooks Selector (Context-aware + AI Generator)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_viral_hooks_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Appel à s’abonner (2 dernières sec.)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = showFollowCta,
                                onCheckedChange = {
                                    showFollowCta = it
                                    if (it) previewMoment = 2
                                    onResetGenerated()
                                },
                                enabled = !isRendering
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Afficher l’onde sonore animée",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = showWaveform,
                                onCheckedChange = {
                                    showWaveform = it
                                    onResetGenerated()
                                },
                                enabled = !isRendering
                            )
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
                                    enabled = !isRendering && backgroundImageUris.size < ReelVideoOptions.MAX_SLIDESHOW_PHOTOS,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("video_pick_photo_button")
                                ) {
                                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        when {
                                            backgroundImageUris.isEmpty() -> "Ajouter des photos (diaporama)"
                                            backgroundImageUris.size >= ReelVideoOptions.MAX_SLIDESHOW_PHOTOS -> "Max ${ReelVideoOptions.MAX_SLIDESHOW_PHOTOS} photos"
                                            else -> "Ajouter (${backgroundImageUris.size}/${ReelVideoOptions.MAX_SLIDESHOW_PHOTOS})"
                                        },
                                        maxLines = 1
                                    )
                                }
                                if (backgroundImageUris.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            backgroundImageUris = emptyList()
                                            onResetGenerated()
                                        },
                                        enabled = !isRendering,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Tout retirer")
                                    }
                                }
                            }
                            if (previewBitmaps.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = if (previewBitmaps.size > 1) {
                                            "Diaporama fluide avec zoom Ken Burns et fondu entre ${previewBitmaps.size} photos"
                                        } else {
                                            "Zoom fluide Ken Burns appliqué à votre photo"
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
                                                        text = "${idx + 1}",
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        backgroundImageUris = backgroundImageUris.filterIndexed { i, _ -> i != idx }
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

                // 4. Text Overlays Card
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
                            text = "3. Titre accrocheur & Sous-titres",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sous-titres daridja / texte",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = showArabic,
                                onCheckedChange = {
                                    showArabic = it
                                    onResetGenerated()
                                },
                                enabled = !isRendering
                            )
                        }
                        AnimatedVisibility(visible = showArabic) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Karaoké mot par mot animé",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Met chaque mot parlé en surbrillance comme sur TikTok",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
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
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sous-titre Arabizi / traduction",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Switch(
                                checked = showSecondary,
                                onCheckedChange = {
                                    showSecondary = it
                                    onResetGenerated()
                                },
                                enabled = !isRendering
                            )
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
                                label = { Text("Ligne secondaire (optionnel)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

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

                // 4b. Sound Design (Hook SFX + Ambient Music Bed with auto-ducking)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_sound_design_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MusicNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "4. Design sonore (SFX & ambiance)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "100 % local et sans droits · ducking auto sous la voix",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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
                                        selected = ambientBed == bed,
                                        enabled = !isRendering,
                                        onClick = {
                                            ambientBed = bed
                                            onResetGenerated()
                                        },
                                        label = { Text(bed.labelFr, maxLines = 1) },
                                        modifier = Modifier.testTag("video_ambient_${bed.id}")
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = ambientBed != AmbientBedStyle.NONE) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Volume de l’ambiance",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${(ambientVolume * 100 / 0.30f).toInt().coerceIn(0, 100)} %",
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
                                    valueRange = 0.05f..0.30f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("video_ambient_volume_slider")
                                )
                            }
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
                                        text = "MP4 ${aspectRatio.width}×${aspectRatio.height} · ${WavAudioUtils.formatFileSize(generatedVideoFile.length())}",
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
                        }
                    }
                } else {
                    Button(
                        onClick = { onGenerateVideo(selectedClip, options) },
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("video_studio_generate_button")
                    ) {
                        Icon(Icons.Rounded.MovieCreation, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Générer la vidéo MP4 (${aspectRatio.labelFr})")
                    }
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
                                    Text(
                                        text = video.fileName.removeSuffix(".mp4"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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

@Composable
private fun VideoStudioPreviewCard(
    clip: AudioClipEntity,
    options: ReelVideoOptions,
    backgroundBitmaps: List<ImageBitmap>,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = options.theme
    val isTall = options.aspectRatio.height > options.aspectRatio.width
    val ratio = options.aspectRatio.width.toFloat() / options.aspectRatio.height.toFloat()
    val voice = DarijaCatalog.voiceById(clip.voiceId)
    val dialect = DialectRegion.fromId(clip.dialectId)
    val bars = remember(clip.waveformCsv) { WavAudioUtils.parseWaveform(clip.waveformCsv) }

    val arabicSegment = remember(options.subtitleText, options.showArabicSubtitle, durationMs, positionMs) {
        if (!options.showArabicSubtitle || options.subtitleText.isBlank()) {
            null
        } else {
            val segments = ReelSubtitleEngine.buildSegments(options.subtitleText, durationMs.coerceAtLeast(1000L), 6)
            ReelSubtitleEngine.activeSegmentAt(segments, positionMs)
        }
    }
    val arabicPreview = arabicSegment?.text ?: if (options.showArabicSubtitle) options.subtitleText else ""
    val activeWordIdx = remember(arabicSegment, options.karaokeSubtitles, positionMs) {
        if (options.karaokeSubtitles && arabicSegment != null) {
            ReelSubtitleEngine.activeWordIndexAt(arabicSegment, positionMs)
        } else -1
    }
    val secondaryPreview = remember(options.secondaryText, options.showSecondarySubtitle, durationMs, positionMs) {
        if (!options.showSecondarySubtitle || options.secondaryText.isBlank()) {
            ""
        } else {
            val segments = ReelSubtitleEngine.buildSegments(options.secondaryText, durationMs.coerceAtLeast(1000L), 8)
            ReelSubtitleEngine.activeSegmentAt(segments, positionMs)?.text ?: options.secondaryText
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
                        val annotated = remember(previewWords, activeWordIdx, options.karaokeSubtitles, theme) {
                            buildAnnotatedString {
                                previewWords.forEachIndexed { idx, word ->
                                    if (idx > 0) append(" ")
                                    val start = length
                                    append(word)
                                    val end = length
                                    if (options.karaokeSubtitles && activeWordIdx >= 0) {
                                        val style = when {
                                            idx == activeWordIdx -> SpanStyle(
                                                color = theme.bgTopColor,
                                                background = theme.secondaryAccentColor,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            idx < activeWordIdx -> SpanStyle(color = theme.textColor)
                                            else -> SpanStyle(color = theme.textColor.copy(alpha = 0.62f))
                                        }
                                        addStyle(style, start, end)
                                    }
                                }
                            }
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = annotated,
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
            val slideState = remember(backgroundBitmaps.size, progress) {
                SlideshowMath.slideStateAt(backgroundBitmaps.size, progress)
            }
            val currentTransform = remember(slideState.currentIndex, slideState.slideProgress) {
                SlideshowMath.kenBurnsTransform(slideState.currentIndex, slideState.slideProgress)
            }
            val currentBmp = backgroundBitmaps[slideState.currentIndex.coerceIn(0, backgroundBitmaps.lastIndex)]
            Image(
                bitmap = currentBmp,
                contentDescription = "Aperçu diaporama",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = currentTransform.scale
                        scaleY = currentTransform.scale
                        translationX = currentTransform.panXFraction * size.width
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
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = slideState.blendAlpha
                            scaleX = nextTransform.scale
                            scaleY = nextTransform.scale
                            translationX = nextTransform.panXFraction * size.width
                            translationY = nextTransform.panYFraction * size.height
                        }
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.54f))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = if (isTall) 16.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top branding + meta + optional hook banner
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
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
                if (options.hookHeadline.isNotBlank()) {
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
                    } else {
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
                    captionBlock()
                    waveformBlock()
                }
                CaptionPosition.CENTER -> {
                    waveformBlock()
                    captionBlock()
                }
                CaptionPosition.BOTTOM -> {
                    waveformBlock()
                    captionBlock()
                }
            }

            // Bottom Follow CTA (last 2.2s) + progress + optional handle
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (options.showFollowCta && options.followCtaText.isNotBlank() && durationMs >= 3500L && positionMs >= durationMs - 2200L) {
                    Surface(
                        shape = CircleShape,
                        color = theme.accentColor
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
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0.03f, 1f) },
                    color = theme.accentColor,
                    trackColor = Color.White.copy(alpha = 0.28f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                )
                if (options.handleText.isNotBlank()) {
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
