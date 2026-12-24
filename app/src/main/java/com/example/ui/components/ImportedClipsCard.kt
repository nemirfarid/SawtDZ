package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.audio.LocalVideoClipInspector
import com.example.data.audio.MusicSyncEngine
import com.example.data.model.ClipPlacementSummary
import com.example.data.model.ImportedClipItem
import com.example.data.model.ImportedClipKind
import com.example.data.model.ImportedClipPlanner
import com.example.data.model.PlannedClipSlot
import com.example.data.model.WatermarkCorner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * 100% French, 100% offline clip importer card for SawtDZ:
 * - Multi-select videos (MP4, MOV, WEBM) + images from the device gallery
 * - Drag-and-drop reorderable thumbnails with duration badge & delete action
 * - Automatic script-shot placement summary (Ken Burns filler / keep best clips)
 * - Auto 9:16 vertical crop badge & per-clip watermark zoom with before/after preview
 * - Mute original clip audio switch (ON by default)
 */
@Composable
fun ImportedClipsCard(
    clips: List<ImportedClipItem>,
    placementSummary: ClipPlacementSummary?,
    muteOriginalAudio: Boolean,
    keepBestClipsOnly: Boolean,
    enableCutTransitions: Boolean = true,
    enabled: Boolean,
    onImportClipsClick: () -> Unit,
    onMoveClip: (fromIndex: Int, toIndex: Int) -> Unit,
    onRemoveClip: (clipId: String) -> Unit,
    onUpdateClipWatermark: (clipId: String, corner: WatermarkCorner, zoom: Float) -> Unit,
    onToggleMuteOriginalAudio: (Boolean) -> Unit,
    onToggleKeepBestClipsOnly: (Boolean) -> Unit,
    onToggleCutTransitions: (Boolean) -> Unit = {},
    onClearAllClips: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingClipIndex by remember { mutableStateOf<Int?>(null) }

    val thumbnails by produceState<Map<String, ImageBitmap>>(
        initialValue = emptyMap(),
        clips.map { it.id }
    ) {
        value = withContext(Dispatchers.IO) {
            val map = mutableMapOf<String, ImageBitmap>()
            clips.forEach { item ->
                val bmp = LocalVideoClipInspector.extractThumbnail(context, item, maxSidePx = 280)
                if (bmp != null) {
                    map[item.id] = bmp.asImageBitmap()
                }
            }
            map
        }
    }

    val tileStepPx = with(LocalDensity.current) { 94.dp.toPx() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (clips.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("imported_clips_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mes clips vidéo et images",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "MP4, MOV, WEBM et images · 100 % hors ligne",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (clips.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAllClips,
                        enabled = enabled,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Tout retirer")
                    }
                }
            }

            Button(
                onClick = onImportClipsClick,
                enabled = enabled && clips.size < ImportedClipPlanner.MAX_IMPORTED_CLIPS,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("video_import_clips_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.VideoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        clips.isEmpty() -> "Importer mes clips"
                        clips.size >= ImportedClipPlanner.MAX_IMPORTED_CLIPS -> "Max ${ImportedClipPlanner.MAX_IMPORTED_CLIPS} clips"
                        else -> "Importer mes clips (${clips.size}/${ImportedClipPlanner.MAX_IMPORTED_CLIPS})"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }

            AnimatedVisibility(visible = clips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Appuyez longuement pour glisser-déposer · touchez un clip pour recadrer / masquer un filigrane",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Reorderable horizontal clip strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        clips.forEachIndexed { idx, item ->
                            val isDragging = draggingId == item.id
                            val thumb = thumbnails[item.id]
                            val slotInfo = placementSummary?.slots?.firstOrNull { it.clipIndex == idx }

                            Box(
                                modifier = Modifier
                                    .width(86.dp)
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .graphicsLayer {
                                        if (isDragging) {
                                            translationX = dragOffsetX
                                            scaleX = 1.06f
                                            scaleY = 1.06f
                                        }
                                    }
                                    .pointerInput(item.id, clips.size, enabled) {
                                        if (!enabled) return@pointerInput
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggingId = item.id
                                                dragOffsetX = 0f
                                            },
                                            onDragEnd = {
                                                val currentIndex = clips.indexOfFirst { it.id == item.id }
                                                val deltaSteps = (dragOffsetX / tileStepPx).toInt()
                                                if (currentIndex >= 0 && deltaSteps != 0) {
                                                    val targetIndex = (currentIndex + deltaSteps)
                                                        .coerceIn(0, clips.lastIndex)
                                                    onMoveClip(currentIndex, targetIndex)
                                                }
                                                draggingId = null
                                                dragOffsetX = 0f
                                            },
                                            onDragCancel = {
                                                draggingId = null
                                                dragOffsetX = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetX += dragAmount.x
                                            }
                                        )
                                    }
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isDragging) 2.dp else 1.dp,
                                        color = if (isDragging) MaterialTheme.colorScheme.primary
                                        else if (slotInfo == null && placementSummary?.hasTooManyClips == true) {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                        } else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .clickable(enabled = enabled) { editingClipIndex = idx }
                                    .testTag("imported_clip_item_$idx")
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(112.dp)
                                            .clipToBounds()
                                            .background(Color.Black)
                                    ) {
                                        if (thumb != null) {
                                            val zoom = item.effectiveWatermarkZoom
                                            val origin = if (item.watermarkCorner != WatermarkCorner.NONE) {
                                                TransformOrigin(item.watermarkCorner.pivotX, item.watermarkCorner.pivotY)
                                            } else {
                                                TransformOrigin.Center
                                            }
                                            Image(
                                                bitmap = thumb,
                                                contentDescription = "Clip ${idx + 1} : ${item.displayName}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        scaleX = zoom
                                                        scaleY = zoom
                                                        transformOrigin = origin
                                                    }
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.VideoLibrary,
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.65f)
                                                )
                                            }
                                        }

                                        // Order + drag handle badge
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.Black.copy(alpha = 0.72f),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DragIndicator,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "${idx + 1}",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        // Duration or IMG pill
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.Black.copy(alpha = 0.72f),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(4.dp)
                                        ) {
                                            Text(
                                                text = if (item.kind == ImportedClipKind.VIDEO) {
                                                    MusicSyncEngine.formatDurationMmSs(item.durationMs)
                                                } else "IMG",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }

                                        // Accessible 48dp remove button
                                        IconButton(
                                            onClick = { onRemoveClip(item.id) },
                                            enabled = enabled,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .testTag("imported_clip_remove_$idx")
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.Black.copy(alpha = 0.72f),
                                                modifier = Modifier.size(22.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = "Supprimer le clip ${idx + 1}",
                                                    tint = Color.White,
                                                    modifier = Modifier.padding(3.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Compact bottom status line
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 5.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val statusLabel = when {
                                            item.watermarkCorner != WatermarkCorner.NONE -> "Zoom anti-logo"
                                            item.isHorizontal || item.isSquare -> "Recadré 9:16"
                                            slotInfo?.isSlowed == true -> String.format(Locale.FRANCE, "%.2fx", slotInfo.playbackSpeed)
                                            slotInfo?.isTrimmed == true -> "Coupé"
                                            else -> "Prêt 9:16"
                                        }
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = if (item.watermarkCorner != WatermarkCorner.NONE) {
                                                MaterialTheme.colorScheme.primary
                                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Smart placement summary (Ken Burns filler / Keep best clips)
                    if (placementSummary != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Placement auto : ${placementSummary.usedClipCount} clip(s) répartis sur ${placementSummary.slots.size} plan(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (placementSummary.hasTooFewClips) {
                                    Text(
                                        text = "${placementSummary.missingClipSlots} plan(s) manquant(s) complété(s) automatiquement avec des images Ken Burns.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                if (placementSummary.hasTooManyClips) {
                                    Text(
                                        text = "${placementSummary.unusedClipIndices.size} clip(s) en trop par rapport au script.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    OutlinedButton(
                                        onClick = { onToggleKeepBestClipsOnly(!keepBestClipsOnly) },
                                        enabled = enabled,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("imported_clips_keep_best_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoFixHigh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (keepBestClipsOnly) "Sélection des meilleurs : ACTIVE"
                                            else "Garder les meilleurs automatiquement"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Mute original clip audio switch (default ON)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VolumeOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Couper le son d’origine des clips",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "La voix off darija et la musique passent par-dessus",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = muteOriginalAudio,
                            onCheckedChange = onToggleMuteOriginalAudio,
                            enabled = enabled,
                            modifier = Modifier.testTag("imported_clips_mute_switch")
                        )
                    }

                    // Smooth crossfade + subtle white flash cut transitions switch (default ON)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Fondu doux + flash blanc sur les cuts",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Transitions discrètes et fluides entre vos clips",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enableCutTransitions,
                            onCheckedChange = onToggleCutTransitions,
                            enabled = enabled,
                            modifier = Modifier.testTag("imported_clips_cut_transitions_switch")
                        )
                    }
                }
            }
        }
    }

    val editIdx = editingClipIndex
    if (editIdx != null && editIdx in clips.indices) {
        val item = clips[editIdx]
        val slotInfo = placementSummary?.slots?.firstOrNull { it.clipIndex == editIdx }
        ClipWatermarkAndOrderDialog(
            index = editIdx,
            totalCount = clips.size,
            item = item,
            thumbnail = thumbnails[item.id],
            slotInfo = slotInfo,
            onDismiss = { editingClipIndex = null },
            onMoveLeft = {
                if (editIdx > 0) {
                    onMoveClip(editIdx, editIdx - 1)
                    editingClipIndex = editIdx - 1
                }
            },
            onMoveRight = {
                if (editIdx < clips.lastIndex) {
                    onMoveClip(editIdx, editIdx + 1)
                    editingClipIndex = editIdx + 1
                }
            },
            onSaveWatermark = { corner, zoom ->
                onUpdateClipWatermark(item.id, corner, zoom)
                editingClipIndex = null
            }
        )
    }
}

@Composable
private fun ClipWatermarkAndOrderDialog(
    index: Int,
    totalCount: Int,
    item: ImportedClipItem,
    thumbnail: ImageBitmap?,
    slotInfo: PlannedClipSlot?,
    onDismiss: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onSaveWatermark: (WatermarkCorner, Float) -> Unit
) {
    var selectedCorner by remember(item.id) { mutableStateOf(item.watermarkCorner) }
    var zoomLevel by remember(item.id) {
        mutableFloatStateOf(
            if (item.watermarkCorner == WatermarkCorner.NONE) ImportedClipPlanner.DEFAULT_WATERMARK_ZOOM
            else item.watermarkZoom.coerceIn(1.08f, ImportedClipPlanner.MAX_WATERMARK_ZOOM)
        )
    }
    val effectiveZoom = if (selectedCorner == WatermarkCorner.NONE) 1f else zoomLevel
    val origin = if (selectedCorner != WatermarkCorner.NONE) {
        TransformOrigin(selectedCorner.pivotX, selectedCorner.pivotY)
    } else TransformOrigin.Center

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Clip ${index + 1} · Options 9:16",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = buildString {
                        append(if (item.kind == ImportedClipKind.VIDEO) "Vidéo " else "Image ")
                        if (item.width > 0 && item.height > 0) append("${item.width}×${item.height} · ")
                        if (item.isHorizontal || item.isSquare) {
                            append("Recadrage vertical 9:16 auto sans bandes noires")
                        } else {
                            append("Format vertical 9:16")
                        }
                        if (slotInfo?.isSlowed == true) {
                            append(String.format(Locale.FRANCE, " · Vitesse %.2fx", slotInfo.playbackSpeed))
                        } else if (slotInfo?.isTrimmed == true) {
                            append(" · Coupé à ${MusicSyncEngine.formatDurationMmSs(slotInfo.sourceTrimDurationMs)}")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Before / After vertical preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Avant", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(9f / 16f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black)
                        ) {
                            if (thumbnail != null) {
                                Image(
                                    bitmap = thumbnail,
                                    contentDescription = "Aperçu avant zoom anti-filigrane",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (selectedCorner == WatermarkCorner.NONE) "Après (normal)" else "Après (masqué)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(9f / 16f)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                .background(Color.Black)
                                .clipToBounds()
                        ) {
                            if (thumbnail != null) {
                                val autoCrop = if (item.isHorizontal || item.isSquare) {
                                    ImportedClipPlanner.HORIZONTAL_916_EXTRA_ZOOM
                                } else 1f
                                Image(
                                    bitmap = thumbnail,
                                    contentDescription = "Aperçu après zoom anti-filigrane",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = effectiveZoom * autoCrop
                                            scaleY = effectiveZoom * autoCrop
                                            transformOrigin = origin
                                        }
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Crop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Masquer un filigrane (Dreamina, PixVerse, Qwen)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WatermarkCorner.entries.forEach { corner ->
                        FilterChip(
                            selected = selectedCorner == corner,
                            onClick = { selectedCorner = corner },
                            label = { Text(corner.labelFr, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("watermark_corner_${corner.id}")
                        )
                    }
                }

                AnimatedVisibility(visible = selectedCorner != WatermarkCorner.NONE) {
                    Column {
                        Text(
                            text = String.format(Locale.FRANCE, "Zoom anti-filigrane : %.2fx", zoomLevel),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = zoomLevel,
                            onValueChange = { zoomLevel = it },
                            valueRange = 1.08f..ImportedClipPlanner.MAX_WATERMARK_ZOOM,
                            modifier = Modifier.testTag("watermark_zoom_slider")
                        )
                    }
                }

                // Accessible reorder buttons alongside long-press drag-and-drop
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onMoveLeft,
                        enabled = index > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Avancer", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onMoveRight,
                        enabled = index < totalCount - 1,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Reculer", maxLines = 1)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveWatermark(selectedCorner, zoomLevel) },
                modifier = Modifier.testTag("watermark_apply_button")
            ) {
                Text("Appliquer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
