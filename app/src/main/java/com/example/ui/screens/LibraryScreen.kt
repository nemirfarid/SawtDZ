package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.audio.PlaybackState
import com.example.data.audio.WavAudioUtils
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.ClipSourceKind
import com.example.data.model.DarijaCatalog
import com.example.data.model.DialectRegion
import com.example.data.model.SpeechTone
import com.example.data.local.ReelPerformanceEntry
import com.example.ui.components.InteractiveWaveform
import com.example.ui.components.ReelPerformanceCard
import com.example.ui.theme.DarijaPreviewStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    clips: List<AudioClipEntity>,
    searchQuery: String,
    filterDialectId: String?,
    filterCategoryId: String?,
    filterFavoritesOnly: Boolean,
    playbackState: PlaybackState,
    onSearchQueryChanged: (String) -> Unit,
    onFilterDialectSelected: (String?) -> Unit,
    onFilterCategorySelected: (String?) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onToggleFavorite: (AudioClipEntity) -> Unit,
    onMoveToCategory: (AudioClipEntity, ClipCategory) -> Unit,
    onTogglePlay: (AudioClipEntity) -> Unit,
    onSeek: (AudioClipEntity, Float) -> Unit,
    onShareClip: (AudioClipEntity) -> Unit,
    onSaveClipToMusic: (AudioClipEntity) -> Unit,
    onExportClipAs: (AudioClipEntity) -> Unit,
    onCreateVideo: (AudioClipEntity) -> Unit,
    onReuseClip: (AudioClipEntity) -> Unit,
    onRenameClip: (AudioClipEntity, String) -> Unit,
    onDeleteClip: (AudioClipEntity) -> Unit,
    onGoToStudio: () -> Unit,
    reelPerformanceEntries: List<ReelPerformanceEntry> = emptyList(),
    onSaveReelPerformance: (ReelPerformanceEntry) -> Unit = {},
    onDeleteReelPerformance: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var clipToRename by remember { mutableStateOf<AudioClipEntity?>(null) }
    var clipToDelete by remember { mutableStateOf<AudioClipEntity?>(null) }
    var clipToMove by remember { mutableStateOf<AudioClipEntity?>(null) }
    var statsExpanded by remember { mutableStateOf(false) }

    val favoriteCount = remember(clips) { clips.count { it.isFavorite } }
    val categoryCounts = remember(clips) {
        clips.groupingBy { it.category }.eachCount()
    }

    val filteredClips = remember(clips, searchQuery, filterDialectId, filterCategoryId, filterFavoritesOnly) {
        clips.filter { clip ->
            val matchesFav = !filterFavoritesOnly || clip.isFavorite
            val matchesCategory = filterCategoryId == null || clip.category == filterCategoryId
            val matchesDialect = filterDialectId == null || clip.dialectId == filterDialectId
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                clip.title.contains(q, ignoreCase = true) ||
                clip.darijaArabic.contains(q, ignoreCase = true) ||
                clip.darijaArabizi.contains(q, ignoreCase = true) ||
                clip.sourceText.contains(q, ignoreCase = true)
            matchesFav && matchesCategory && matchesDialect && matchesQuery
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.library_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "${filteredClips.size}/${clips.size} clip${if (clips.size > 1) "s" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = { Text(stringResource(R.string.library_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChanged("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_clear)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )

            Spacer(Modifier.height(10.dp))

            // Favorites + Category Folders Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterFavoritesOnly,
                    onClick = onToggleFavoritesFilter,
                    leadingIcon = {
                        Icon(
                            imageVector = if (filterFavoritesOnly) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Favoris ($favoriteCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.tertiary
                    ),
                    modifier = Modifier.testTag("library_filter_favorites")
                )

                FilterChip(
                    selected = filterCategoryId == null && !filterFavoritesOnly,
                    onClick = {
                        onFilterCategorySelected(null)
                        if (filterFavoritesOnly) onToggleFavoritesFilter()
                    },
                    label = { Text(stringResource(R.string.filter_all)) },
                    modifier = Modifier.testTag("library_filter_all")
                )

                ClipCategory.entries.forEach { category ->
                    val count = categoryCounts[category.id] ?: 0
                    FilterChip(
                        selected = filterCategoryId == category.id,
                        onClick = {
                            onFilterCategorySelected(
                                if (filterCategoryId == category.id) null else category.id
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(if (count > 0) "${category.labelFr} ($count)" else category.labelFr)
                        },
                        modifier = Modifier.testTag("library_category_${category.id}")
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Dialect Region Filter Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DialectRegion.entries.forEach { region ->
                    FilterChip(
                        selected = filterDialectId == region.id,
                        onClick = {
                            onFilterDialectSelected(
                                if (filterDialectId == region.id) null else region.id
                            )
                        },
                        label = { Text(region.labelFr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier.testTag("library_filter_${region.id}")
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filteredClips.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LibraryMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                        Text(
                            text = if (clips.isEmpty()) {
                                stringResource(R.string.library_empty_title)
                            } else {
                                "Aucun extrait trouvé"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (clips.isEmpty()) {
                                stringResource(R.string.library_empty_body)
                            } else {
                                "Essayez un autre mot-clé, dossier ou filtre."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (clips.isEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = onGoToStudio,
                                modifier = Modifier.testTag("empty_go_studio_button")
                            ) {
                                Text("Ouvrir le Studio")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item(key = "reel_performance_journal") {
                        ReelPerformanceCard(
                            entries = reelPerformanceEntries,
                            expanded = statsExpanded,
                            onToggleExpanded = { statsExpanded = !statsExpanded },
                            onSaveEntry = onSaveReelPerformance,
                            onDeleteEntry = onDeleteReelPerformance
                        )
                    }
                    items(filteredClips, key = { it.id }) { clip ->
                        LibraryClipCard(
                            clip = clip,
                            playbackState = playbackState,
                            onToggleFavorite = { onToggleFavorite(clip) },
                            onOpenMoveFolder = { clipToMove = clip },
                            onTogglePlay = { onTogglePlay(clip) },
                            onSeek = { fraction -> onSeek(clip, fraction) },
                            onShare = { onShareClip(clip) },
                            onSaveToMusic = { onSaveClipToMusic(clip) },
                            onExportAs = { onExportClipAs(clip) },
                            onCreateVideo = { onCreateVideo(clip) },
                            onReuse = { onReuseClip(clip) },
                            onRename = { clipToRename = clip },
                            onDelete = { clipToDelete = clip }
                        )
                    }
                }
            }
        }
    }

    clipToRename?.let { clip ->
        RenameClipDialog(
            initialTitle = clip.title,
            onConfirm = { newTitle ->
                onRenameClip(clip, newTitle)
                clipToRename = null
            },
            onDismiss = { clipToRename = null }
        )
    }

    clipToMove?.let { clip ->
        MoveCategoryDialog(
            currentCategory = ClipCategory.fromId(clip.category),
            onSelect = { target ->
                onMoveToCategory(clip, target)
                clipToMove = null
            },
            onDismiss = { clipToMove = null }
        )
    }

    clipToDelete?.let { clip ->
        AlertDialog(
            onDismissRequest = { clipToDelete = null },
            title = { Text("Supprimer cet extrait ?") },
            text = {
                Text("L’audio « ${clip.title} » sera définitivement supprimé de l’application.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteClip(clip)
                        clipToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_clip_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { clipToDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun LibraryClipCard(
    clip: AudioClipEntity,
    playbackState: PlaybackState,
    onToggleFavorite: () -> Unit,
    onOpenMoveFolder: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onShare: () -> Unit,
    onSaveToMusic: () -> Unit,
    onExportAs: () -> Unit,
    onCreateVideo: () -> Unit,
    onReuse: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val isActive = playbackState.activeClipId == clip.id
    val isPlaying = isActive && playbackState.isPlaying
    val durationMs = if (isActive && playbackState.durationMs > 0L) playbackState.durationMs else clip.durationMs
    val positionMs = if (isActive) playbackState.positionMs else 0L
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()) else 0f
    val voice = DarijaCatalog.voiceById(clip.voiceId)
    val dialect = DialectRegion.fromId(clip.dialectId)
    val tone = SpeechTone.fromId(clip.toneId)
    val sourceKind = ClipSourceKind.fromId(clip.sourceKind)
    val category = ClipCategory.fromId(clip.category)
    val bars = remember(clip.waveformCsv) { WavAudioUtils.parseWaveform(clip.waveformCsv) }
    val dateLabel = remember(clip.createdAt) {
        SimpleDateFormat("dd MMM · HH:mm", Locale.FRENCH).format(Date(clip.createdAt))
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        tonalElevation = if (isActive) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("clip_card_${clip.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = clip.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = CircleShape,
                            color = when (sourceKind) {
                                ClipSourceKind.MIC_RECORDING -> MaterialTheme.colorScheme.tertiaryContainer
                                ClipSourceKind.LOCAL_TTS, ClipSourceKind.PC_TTS -> MaterialTheme.colorScheme.secondaryContainer
                                ClipSourceKind.AI_TTS -> MaterialTheme.colorScheme.primaryContainer
                            }
                        ) {
                            Text(
                                text = sourceKind.labelFr,
                                style = MaterialTheme.typography.labelSmall,
                                color = when (sourceKind) {
                                    ClipSourceKind.MIC_RECORDING -> MaterialTheme.colorScheme.onTertiaryContainer
                                    ClipSourceKind.LOCAL_TTS, ClipSourceKind.PC_TTS -> MaterialTheme.colorScheme.onSecondaryContainer
                                    ClipSourceKind.AI_TTS -> MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (sourceKind == ClipSourceKind.MIC_RECORDING) {
                            "Micro · ${dialect.labelFr} · $dateLabel"
                        } else {
                            "${voice.displayName} · ${dialect.labelFr} · ${tone.labelFr} · $dateLabel"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("favorite_clip_${clip.id}")
                    ) {
                        Icon(
                            imageVector = if (clip.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (clip.isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
                            tint = if (clip.isFavorite) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onRename,
                        modifier = Modifier.testTag("rename_clip_${clip.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_rename),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Tappable Category Folder Pill
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onOpenMoveFolder,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("move_category_${clip.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = category.labelFr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (clip.darijaArabic.isNotBlank()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(
                        text = clip.darijaArabic,
                        style = DarijaPreviewStyle,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledIconButton(
                    onClick = onTogglePlay,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isPlaying) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (isPlaying) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("play_clip_${clip.id}")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cd_pause_clip else R.string.cd_play_clip
                        )
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    InteractiveWaveform(
                        bars = bars,
                        progress = progress,
                        onSeek = onSeek,
                        height = 36.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = WavAudioUtils.formatDuration(positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${WavAudioUtils.formatDuration(durationMs)} · ${WavAudioUtils.formatFileSize(clip.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onCreateVideo,
                        modifier = Modifier.testTag("video_clip_${clip.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = "Créer vidéo Reel MP4",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("share_clip_${clip.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Partager en M4A compact",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onSaveToMusic,
                        modifier = Modifier.testTag("save_clip_${clip.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SaveAlt,
                            contentDescription = "Sauvegarder en M4A compact",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onExportAs,
                        modifier = Modifier.testTag("export_as_clip_${clip.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = stringResource(R.string.action_save_as),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onReuse,
                        modifier = Modifier.testTag("reuse_clip_${clip.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Replay,
                            contentDescription = stringResource(R.string.action_use_in_studio),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_clip_${clip.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_clip),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RenameClipDialog(
    initialTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Renommer l’extrait") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Titre") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_clip_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("confirm_rename_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun MoveCategoryDialog(
    currentCategory: ClipCategory,
    onSelect: (ClipCategory) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Déplacer vers un dossier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ClipCategory.entries.forEach { category ->
                    val isCurrent = category == currentCategory
                    Surface(
                        onClick = { onSelect(category) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = if (isCurrent) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = category.labelFr,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
