package com.example.ui.components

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.audio.PlaybackState
import com.example.data.audio.WavAudioUtils
import com.example.data.model.AudioClipEntity
import com.example.data.model.DarijaCatalog
import com.example.data.model.DialectRegion
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelSubtitleEngine
import com.example.data.model.ReelVideoOptions
import com.example.data.model.ReelVisualTheme
import com.example.ui.theme.CairoArabicFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelVideoCreatorSheet(
    clip: AudioClipEntity,
    playbackState: PlaybackState,
    isRendering: Boolean,
    renderProgress: Float,
    generatedVideoFile: File?,
    videoError: String?,
    onTogglePlayPreview: () -> Unit,
    onGenerateVideo: (ReelVideoOptions) -> Unit,
    onCancelRender: () -> Unit,
    onShareVideo: (File, AudioClipEntity) -> Unit,
    onSaveVideoToGallery: (File, AudioClipEntity, ReelAspectRatio) -> Unit,
    onExportVideoAs: (File, AudioClipEntity, ReelAspectRatio) -> Unit,
    onResetGenerated: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    var aspectRatio by remember(clip.id) { mutableStateOf(ReelAspectRatio.VERTICAL_9_16) }
    var theme by remember(clip.id) { mutableStateOf(ReelVisualTheme.ALGER_NUIT) }
    var subtitleText by remember(clip.id) {
        mutableStateOf(clip.darijaArabic.ifBlank { clip.sourceText })
    }
    var secondaryText by remember(clip.id) { mutableStateOf(clip.darijaArabizi) }
    var showArabic by remember(clip.id) { mutableStateOf(true) }
    var showSecondary by remember(clip.id) { mutableStateOf(clip.darijaArabizi.isNotBlank()) }
    var handleText by remember { mutableStateOf("") }
    var backgroundImageUri by remember(clip.id) { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            backgroundImageUri = uri.toString()
            onResetGenerated()
        }
    }

    val currentOptions = ReelVideoOptions(
        aspectRatio = aspectRatio,
        theme = theme,
        subtitleText = subtitleText,
        secondaryText = secondaryText,
        showArabicSubtitle = showArabic,
        showSecondarySubtitle = showSecondary,
        handleText = handleText,
        backgroundImageUri = backgroundImageUri
    )

    val isActive = playbackState.activeClipId == clip.id
    val isPlaying = isActive && playbackState.isPlaying
    val durationMs = if (isActive && playbackState.durationMs > 0L) playbackState.durationMs else clip.durationMs
    val positionMs = if (isActive) playbackState.positionMs else 0L
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, backgroundImageUri) {
        value = if (backgroundImageUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(backgroundImageUri)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isRendering) onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet Title Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Créer une vidéo Reel",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Format MP4 prêt pour TikTok, Reels & WhatsApp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "MP4 · ${aspectRatio.shortLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Live Interactive Video Preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                ReelLivePreviewCard(
                    clip = clip,
                    options = currentOptions,
                    backgroundBitmap = previewBitmap,
                    progress = progress,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    onTogglePlay = onTogglePlayPreview,
                    modifier = Modifier
                        .width(if (aspectRatio == ReelAspectRatio.VERTICAL_9_16) 224.dp else 252.dp)
                )
            }

            // Aspect Ratio Switch (9:16 Reels vs 1:1 Carré)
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
                        modifier = Modifier.testTag("reel_ratio_${ratio.id}"),
                        label = { Text(ratio.labelFr) }
                    )
                }
            }

            // Visual Theme Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Style visuel",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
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
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier.testTag("reel_theme_${item.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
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
                                    style = MaterialTheme.typography.labelLarge,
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
            }

            // Optional Background Photo Picker (zero storage permission)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isRendering,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reel_pick_bg_button")
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (backgroundImageUri == null) "Ajouter photo de fond" else "Changer la photo",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                if (backgroundImageUri != null) {
                    IconButton(
                        onClick = {
                            backgroundImageUri = null
                            onResetGenerated()
                        },
                        enabled = !isRendering,
                        modifier = Modifier.testTag("reel_remove_bg_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Retirer la photo de fond"
                        )
                    }
                }
            }

            // Subtitles & Handle Customization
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sous-titres daridja / texte",
                            style = MaterialTheme.typography.titleSmall,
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
                                    .testTag("reel_subtitle_input")
                            )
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
                            singleLine = false,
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
                            .testTag("reel_handle_input")
                    )
                }
            }

            // Error notice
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

            // Progress or Action Buttons
            if (isRendering) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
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
                                text = "Création de la vidéo MP4…",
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
                                .height(6.dp)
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
                        .testTag("reel_video_ready_card")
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
                                    contentDescription = "Régénérer la vidéo"
                                )
                            }
                        }

                        Button(
                            onClick = { onShareVideo(generatedVideoFile, clip) },
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("reel_share_video_button")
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
                                onClick = { onSaveVideoToGallery(generatedVideoFile, clip, aspectRatio) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reel_save_gallery_button")
                            ) {
                                Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Galerie")
                            }
                            OutlinedButton(
                                onClick = { onExportVideoAs(generatedVideoFile, clip, aspectRatio) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reel_export_saf_button")
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Dossier…")
                            }
                        }
                    }
                }
            } else {
                Button(
                    onClick = { onGenerateVideo(currentOptions) },
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("reel_generate_video_button")
                ) {
                    Icon(Icons.Rounded.MovieCreation, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Générer la vidéo MP4 (${aspectRatio.shortLabel})")
                }
            }
        }
    }
}

@Composable
private fun ReelLivePreviewCard(
    clip: AudioClipEntity,
    options: ReelVideoOptions,
    backgroundBitmap: ImageBitmap?,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = options.theme
    val isVertical = options.aspectRatio == ReelAspectRatio.VERTICAL_9_16
    val ratio = if (isVertical) 9f / 16f else 1f
    val voice = DarijaCatalog.voiceById(clip.voiceId)
    val dialect = DialectRegion.fromId(clip.dialectId)
    val bars = remember(clip.waveformCsv) { WavAudioUtils.parseWaveform(clip.waveformCsv) }

    val arabicPreview = remember(options.subtitleText, options.showArabicSubtitle, durationMs, positionMs) {
        if (!options.showArabicSubtitle || options.subtitleText.isBlank()) {
            ""
        } else {
            val segments = ReelSubtitleEngine.buildSegments(options.subtitleText, durationMs.coerceAtLeast(1000L), 6)
            ReelSubtitleEngine.activeSegmentAt(segments, positionMs)?.text ?: options.subtitleText
        }
    }
    val secondaryPreview = remember(options.secondaryText, options.showSecondarySubtitle, durationMs, positionMs) {
        if (!options.showSecondarySubtitle || options.secondaryText.isBlank()) {
            ""
        } else {
            val segments = ReelSubtitleEngine.buildSegments(options.secondaryText, durationMs.coerceAtLeast(1000L), 8)
            ReelSubtitleEngine.activeSegmentAt(segments, positionMs)?.text ?: options.secondaryText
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
            .testTag("reel_preview_card")
    ) {
        if (backgroundBitmap != null) {
            Image(
                bitmap = backgroundBitmap,
                contentDescription = "Aperçu de fond",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = if (isVertical) 18.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Branding Badge + Metadata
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
                        fontSize = 10.sp,
                        color = theme.secondaryAccentColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "${clip.title} • ${voice.displayName} (${dialect.labelFr})",
                    fontSize = 8.sp,
                    color = theme.mutedTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Animated Waveform Preview
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isVertical) 64.dp else 44.dp)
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

            // Subtitle Preview Card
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
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                Text(
                                    text = arabicPreview,
                                    fontFamily = CairoArabicFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isVertical) 12.sp else 11.sp,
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

            // Bottom progress + optional handle
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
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

        // Play / Pause Preview Overlay Button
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
                .testTag("reel_preview_play_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause aperçu" else "Lire l’aperçu",
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
