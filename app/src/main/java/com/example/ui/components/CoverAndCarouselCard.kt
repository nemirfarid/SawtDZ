package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Collapsible PNG Cover Thumbnail (9:16) & 5-Slide TikTok/Instagram Carousel generator card.
 */
@Composable
fun CoverAndCarouselCard(
    defaultHeadline: String,
    defaultBadge: String,
    isGeneratingCover: Boolean,
    coverFile: File?,
    isGeneratingCarousel: Boolean,
    carouselFiles: List<File>,
    expanded: Boolean,
    enabled: Boolean,
    onToggleExpanded: () -> Unit,
    onGenerateCover: (String, String) -> Unit,
    onSaveCover: (File) -> Unit,
    onShareCover: (File) -> Unit,
    onGenerateCarousel: (Boolean, String, String) -> Unit,
    onSaveCarousel: (List<File>) -> Unit,
    onShareCarousel: (List<File>) -> Unit,
    modifier: Modifier = Modifier
) {
    var headlineInput by remember(defaultHeadline) { mutableStateOf(defaultHeadline) }
    var badgeInput by remember(defaultBadge) { mutableStateOf(defaultBadge) }
    var usePortrait4x5 by remember { mutableStateOf(true) }

    val coverBitmap by produceState<ImageBitmap?>(initialValue = null, coverFile?.absolutePath, coverFile?.lastModified()) {
        value = withContext(Dispatchers.IO) {
            val f = coverFile ?: return@withContext null
            if (!f.exists()) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }

    val carouselBitmaps by produceState<List<ImageBitmap>>(
        initialValue = emptyList(),
        carouselFiles.map { "${it.absolutePath}:${it.lastModified()}" }
    ) {
        value = withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 3 }
            carouselFiles.mapNotNull { file ->
                if (!file.exists()) null
                else runCatching { BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap() }.getOrNull()
            }
        }
    }

    val badge = when {
        carouselFiles.isNotEmpty() -> "${carouselFiles.size} slides"
        coverFile != null -> "PNG prêt"
        else -> "PNG 9:16"
    }

    CollapsibleSectionCard(
        title = "Miniature & Carrousel PNG",
        subtitle = "Couverture 9:16 avec titre pro ou carrousel 5 slides TikTok/IG",
        expanded = expanded,
        onToggleExpanded = onToggleExpanded,
        testTag = "video_cover_carousel_card",
        leadingIcon = Icons.Rounded.Image,
        badgeText = badge,
        modifier = modifier
    ) {
        OutlinedTextField(
            value = headlineInput,
            onValueChange = { headlineInput = it },
            enabled = enabled && !isGeneratingCover && !isGeneratingCarousel,
            maxLines = 2,
            label = { Text("Titre de la couverture (Darija / FR)") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("video_cover_headline_input")
        )
        OutlinedTextField(
            value = badgeInput,
            onValueChange = { badgeInput = it },
            enabled = enabled && !isGeneratingCover && !isGeneratingCarousel,
            singleLine = true,
            label = { Text("Badge court (ex : ASTUCE DZ, PROMO, RÉSULTAT)") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("video_cover_badge_input")
        )

        // Generate 9:16 PNG thumbnail
        Button(
            onClick = { onGenerateCover(headlineInput.trim(), badgeInput.trim()) },
            enabled = enabled && !isGeneratingCover && !isGeneratingCarousel,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("video_generate_cover_button")
        ) {
            if (isGeneratingCover) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Création de la miniature…")
            } else {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Générer miniature PNG 9:16")
            }
        }

        // Cover preview & export buttons
        AnimatedVisibility(visible = coverFile != null && coverBitmap != null) {
            val file = coverFile
            val bmp = coverBitmap
            if (file != null && bmp != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Aperçu miniature 9:16",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(86.dp)
                                .aspectRatio(9f / 16f)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Miniature 1080×1920 prête !",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FilledTonalButton(
                                onClick = { onSaveCover(file) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("video_save_cover_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SaveAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Sauver PNG")
                            }
                            OutlinedButton(
                                onClick = { onShareCover(file) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("video_share_cover_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Partager")
                            }
                        }
                    }
                }
            }
        }

        // Carousel section
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Format carrousel :",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FilterChip(
                    selected = usePortrait4x5,
                    onClick = { usePortrait4x5 = true },
                    enabled = enabled && !isGeneratingCarousel,
                    label = { Text("4:5 IG") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = !usePortrait4x5,
                    onClick = { usePortrait4x5 = false },
                    enabled = enabled && !isGeneratingCarousel,
                    label = { Text("9:16 TikTok") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }

            FilledTonalButton(
                onClick = { onGenerateCarousel(usePortrait4x5, headlineInput.trim(), badgeInput.trim()) },
                enabled = enabled && !isGeneratingCover && !isGeneratingCarousel,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("video_generate_carousel_button")
            ) {
                if (isGeneratingCarousel) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Génération du carrousel…")
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Collections,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Générer carrousel (5 slides PNG)")
                }
            }
        }

        AnimatedVisibility(visible = carouselFiles.isNotEmpty() && carouselBitmaps.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    carouselBitmaps.forEachIndexed { idx, bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = "Slide carrousel ${idx + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(104.dp)
                                .aspectRatio(if (usePortrait4x5) 4f / 5f else 9f / 16f)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onSaveCarousel(carouselFiles) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("video_save_carousel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SaveAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Sauver")
                    }
                    OutlinedButton(
                        onClick = { onShareCarousel(carouselFiles) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("video_share_carousel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Partager")
                    }
                }
            }
        }
    }
}
