package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CinemaColorGrade

@Composable
fun CinemaGradeAndGrainCard(
    colorGrade: CinemaColorGrade,
    enableFilmGrain: Boolean,
    filmGrainIntensity: Float,
    vignetteIntensity: Float,
    expanded: Boolean,
    enabled: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectGrade: (CinemaColorGrade) -> Unit,
    onToggleFilmGrain: (Boolean) -> Unit,
    onGrainIntensityChange: (Float) -> Unit,
    onVignetteIntensityChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val badge = buildString {
        append(colorGrade.labelFr)
        if (enableFilmGrain) append(" · Grain")
    }

    CollapsibleSectionCard(
        title = "Étalonnage couleur & grain cinéma",
        subtitle = colorGrade.descriptionFr,
        expanded = expanded,
        onToggleExpanded = onToggleExpanded,
        leadingIcon = Icons.Outlined.Tune,
        badgeText = badge,
        testTag = "video_cinema_grade_card",
        modifier = modifier
    ) {
        Text(
            text = "Ambiance couleur (aperçu & export MP4)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CinemaColorGrade.entries.forEach { grade ->
                val isSelected = grade == colorGrade
                Surface(
                    onClick = { if (enabled) onSelectGrade(grade) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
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
                    modifier = Modifier.testTag("video_grade_${grade.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(grade.swatchColor)
                                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                        )
                        Text(
                            text = grade.labelFr,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Grain cinéma subtil",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Texture argentique légère sans ralentir le rendu",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enableFilmGrain,
                onCheckedChange = onToggleFilmGrain,
                enabled = enabled,
                modifier = Modifier.testTag("video_film_grain_switch")
            )
        }

        AnimatedVisibility(visible = enableFilmGrain) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Intensité du grain",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${((filmGrainIntensity / 0.40f) * 100f).toInt().coerceIn(0, 100)} %",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = filmGrainIntensity.coerceIn(0.04f, 0.40f),
                    onValueChange = onGrainIntensityChange,
                    enabled = enabled,
                    valueRange = 0.04f..0.40f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_grain_intensity_slider")
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Vignettage cinéma",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${((vignetteIntensity / 0.55f) * 100f).toInt().coerceIn(0, 100)} %",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = vignetteIntensity.coerceIn(0f, 0.55f),
                onValueChange = onVignetteIntensityChange,
                enabled = enabled,
                valueRange = 0f..0.55f,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_vignette_intensity_slider")
            )
        }
    }
}
