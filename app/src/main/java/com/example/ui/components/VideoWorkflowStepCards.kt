package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.audio.MusicSyncSummary
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelVideoOptions
import com.example.data.model.SlideTransitionStyle

/**
 * Step 1 (Photos mode): Exclusive slideshow card shown only when ReelMediaMode.PHOTOS is active.
 */
@Composable
fun VideoStep1PhotosCard(
    photoPack: ReelPhotoPack,
    galleryImageUris: List<String>,
    aiSceneCount: Int,
    backgroundImageUris: List<String>,
    previewBitmaps: List<ImageBitmap>,
    transitionStyle: SlideTransitionStyle,
    hasSelectedVoiceClip: Boolean,
    isGeneratingScenes: Boolean,
    sceneGenerationStatus: String,
    sceneGenerationProgress: Float,
    sceneGenerationError: String?,
    enabled: Boolean,
    onSelectPhotoPack: (ReelPhotoPack) -> Unit,
    onPickGalleryPhotos: () -> Unit,
    onClearCustomPhotosAndAi: () -> Unit,
    onRemoveGalleryPhoto: (Int) -> Unit,
    onGenerateAiScenes: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_step1_photos_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Étape 1 · Vos photos",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Diaporama Ken Burns hors ligne (jusqu’à ${ReelVideoOptions.MAX_SLIDESHOW_PHOTOS} photos)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (galleryImageUris.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${galleryImageUris.size}/${ReelVideoOptions.MAX_SLIDESHOW_PHOTOS}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Primary action: import gallery photos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPickGalleryPhotos,
                    enabled = enabled && galleryImageUris.size < ReelVideoOptions.MAX_SLIDESHOW_PHOTOS,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("video_pick_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            galleryImageUris.isEmpty() -> "Importer mes photos"
                            galleryImageUris.size >= ReelVideoOptions.MAX_SLIDESHOW_PHOTOS -> "Max ${ReelVideoOptions.MAX_SLIDESHOW_PHOTOS} photos"
                            else -> "Ajouter (${galleryImageUris.size}/${ReelVideoOptions.MAX_SLIDESHOW_PHOTOS})"
                        },
                        maxLines = 1
                    )
                }
                if (backgroundImageUris.isNotEmpty()) {
                    TextButton(
                        onClick = onClearCustomPhotosAndAi,
                        enabled = enabled,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Packs")
                    }
                }
            }

            // Bundled offline photo packs
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Ou choisissez un pack hors ligne (0 DA)",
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
                            enabled = enabled,
                            onClick = { onSelectPhotoPack(pack) },
                            label = { Text(pack.labelFr, maxLines = 1) },
                            modifier = Modifier.testTag("video_photo_pack_${pack.id}")
                        )
                    }
                }
            }

            // Thumbnail strip
            if (previewBitmaps.isNotEmpty()) {
                val usingGallery = galleryImageUris.isNotEmpty()
                val usingAiScenes = !usingGallery && aiSceneCount > 0
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = when {
                            usingAiScenes -> "${previewBitmaps.size} scènes IA sur mesure actives (30 fps + ${transitionStyle.labelFr})"
                            usingGallery && previewBitmaps.size > 1 -> "Diaporama de vos ${previewBitmaps.size} photos (Ken Burns + ${transitionStyle.labelFr})"
                            usingGallery -> "Zoom fluide Ken Burns appliqué à votre photo"
                            else -> "Pack « ${photoPack.labelFr} » actif · ${previewBitmaps.size} photos animées"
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
                                        onClick = { onRemoveGalleryPhoto(idx) },
                                        enabled = enabled,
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

            // Optional AI scenes generation (available once a Daridja voice/script exists)
            if (hasSelectedVoiceClip) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onGenerateAiScenes,
                        enabled = enabled && !isGeneratingScenes,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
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
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (aiSceneCount > 0) {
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
            } else {
                Text(
                    text = "Astuce : vous pourrez aussi générer 3 scènes IA dès que la voix Daridja sera ajoutée à l’étape 3.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Step 2: Prominent MP3 music selection placed right after Step 1 (Photos or Video Clips)
 * and BEFORE Step 3 (Daridja voiceover).
 */
@Composable
fun VideoStep2MusicCard(
    customMusicUri: String?,
    customMusicTitle: String,
    customMusicDurationMs: Long,
    musicStartOffsetMs: Long,
    beatCount: Int,
    isAnalyzingBeats: Boolean,
    matchVideoToMusic: Boolean,
    trimMusicToVoiceEnd: Boolean,
    trimMusicTo90s: Boolean,
    hasSelectedVoiceClip: Boolean,
    syncSummary: MusicSyncSummary,
    isExtendingScript: Boolean,
    extendedScriptSuggestionAr: String?,
    extendedScriptSuggestionFr: String?,
    enabled: Boolean,
    onImportMusicClick: () -> Unit,
    onClearMusicClick: () -> Unit,
    onMusicStartOffsetChanged: (Long) -> Unit,
    onToggleMatchVideoToMusic: (Boolean) -> Unit,
    onTrimMusicToVoiceEnd: () -> Unit,
    onUndoTrimToVoiceEnd: () -> Unit,
    onTrimMusicTo90s: () -> Unit,
    onExtendScriptClicked: (Int) -> Unit,
    onApplyExtendedScript: () -> Unit,
    onDismissExtendedScript: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeSyncSummary = if (hasSelectedVoiceClip) {
        syncSummary
    } else {
        // Never show "La voix s'arrête à 0:00" before the user has generated their voice at Step 3.
        syncSummary.copy(hasSilentTail = false, voiceDurationMs = 0L)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_step2_music_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Étape 2 · Chanson MP3",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Ajoutez votre musique (MP3, M4A, WAV) pour caler les plans avant la voix Daridja.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (customMusicUri != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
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
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = customMusicTitle.ifBlank { "Musique importée" },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onClearMusicClick,
                            enabled = enabled,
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
                    beatCount = beatCount,
                    isAnalyzingBeats = isAnalyzingBeats,
                    matchVideoToMusic = matchVideoToMusic,
                    trimMusicToVoiceEnd = hasSelectedVoiceClip && trimMusicToVoiceEnd,
                    trimMusicTo90s = trimMusicTo90s,
                    syncSummary = safeSyncSummary,
                    isExtendingScript = isExtendingScript,
                    extendedScriptSuggestionAr = extendedScriptSuggestionAr,
                    extendedScriptSuggestionFr = extendedScriptSuggestionFr,
                    enabled = enabled,
                    onMusicStartOffsetChanged = onMusicStartOffsetChanged,
                    onToggleMatchVideoToMusic = onToggleMatchVideoToMusic,
                    onTrimMusicToVoiceEnd = onTrimMusicToVoiceEnd,
                    onUndoTrimToVoiceEnd = onUndoTrimToVoiceEnd,
                    onTrimMusicTo90s = onTrimMusicTo90s,
                    onExtendScriptClicked = onExtendScriptClicked,
                    onApplyExtendedScript = onApplyExtendedScript,
                    onDismissExtendedScript = onDismissExtendedScript
                )

                if (!hasSelectedVoiceClip) {
                    Text(
                        text = "La synchronisation fine entre la voix et le MP3 sera activée dès que la voix Daridja sera ajoutée à l’étape 3.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onImportMusicClick,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("video_import_music_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (customMusicUri != null) "Changer la chanson MP3"
                    else "Importer ma chanson MP3"
                )
            }
        }
    }
}

/**
 * Step 3 prompt card shown when media (+ optional MP3) are prepared
 * and the user still needs to generate or record the Daridja voiceover at the end.
 */
@Composable
fun VideoStep3VoiceMissingCard(
    onGoToStudio: () -> Unit,
    onGoToVocal: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_step3_voice_missing_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Étape 3 · Ajouter votre voix Daridja",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Dernière étape avant l’export MP4",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = "Vos médias et votre musique sont sauvegardés. Générez maintenant la voix en daridja (Studio IA ou Hors-ligne) ou enregistrez votre propre voix pour l’ajouter par-dessus l’ensemble.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onGoToStudio,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("video_empty_go_studio")
                ) {
                    Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Studio Daridja", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = onGoToVocal,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("video_empty_go_vocal")
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Enregistrer", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Export MP4 bloqué tant que la voix Daridja n’est pas ajoutée.",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}
