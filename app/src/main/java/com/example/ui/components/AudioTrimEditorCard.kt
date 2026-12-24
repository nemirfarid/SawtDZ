package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.audio.SilenceAnalysis
import com.example.data.audio.SilenceCutPreset
import com.example.data.audio.WavAudioUtils
import com.example.data.model.AudioClipEntity

@Composable
fun AudioTrimEditorCard(
    clip: AudioClipEntity,
    startFraction: Float,
    endFraction: Float,
    removeSilences: Boolean,
    isProcessing: Boolean,
    expanded: Boolean,
    enabled: Boolean,
    onToggleExpanded: () -> Unit,
    onRangeChange: (Float, Float) -> Unit,
    onToggleRemoveSilences: (Boolean) -> Unit,
    onApplyTrim: () -> Unit,
    onResetTrim: () -> Unit,
    modifier: Modifier = Modifier,
    silencePreset: SilenceCutPreset = SilenceCutPreset.TIKTOK,
    silenceAnalysis: SilenceAnalysis? = null,
    onSelectSilencePreset: (SilenceCutPreset) -> Unit = {}
) {
    val bars = remember(clip.waveformCsv) { WavAudioUtils.parseWaveform(clip.waveformCsv) }
    val safeDuration = clip.durationMs.coerceAtLeast(1000L)
    val startMs = (safeDuration * startFraction).toLong()
    val endMs = (safeDuration * endFraction).toLong().coerceAtLeast(startMs + 200L)
    val keptMs = (endMs - startMs).coerceAtLeast(100L)
    val hasChanges = startFraction > 0.01f || endFraction < 0.99f || removeSilences

    val activeColor = MaterialTheme.colorScheme.primary
    val cutColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val shadeColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f)

    CollapsibleSectionCard(
        title = "Montage vocal (couper & silences)",
        subtitle = "Crée une copie propre sans modifier l’original",
        expanded = expanded,
        onToggleExpanded = onToggleExpanded,
        leadingIcon = Icons.Outlined.ContentCut,
        badgeText = WavAudioUtils.formatDuration(keptMs),
        testTag = "video_audio_trim_card",
        modifier = modifier
    ) {
        // Mini visual waveform showing kept vs trimmed segments
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val count = bars.size.coerceAtLeast(1)
            val slot = size.width / count
            val barW = (slot * 0.62f).coerceAtLeast(2f)
            val midY = size.height / 2f

            // Shade cut start/end zones
            if (startFraction > 0f) {
                drawRect(
                    color = shadeColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width * startFraction, size.height)
                )
            }
            if (endFraction < 1f) {
                val x = size.width * endFraction
                drawRect(
                    color = shadeColor,
                    topLeft = Offset(x, 0f),
                    size = Size(size.width - x, size.height)
                )
            }

            bars.forEachIndexed { idx, amp ->
                val frac = idx.toFloat() / (count - 1).coerceAtLeast(1)
                val inRange = frac in startFraction..endFraction
                val h = (size.height * amp.coerceIn(0.14f, 1f)).coerceAtLeast(4f)
                drawRoundRect(
                    color = if (inRange) activeColor else cutColor,
                    topLeft = Offset(idx * slot + (slot - barW) / 2f, midY - h / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Début : ${WavAudioUtils.formatDuration(startMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Gardé : ${WavAudioUtils.formatDuration(keptMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Fin : ${WavAudioUtils.formatDuration(endMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RangeSlider(
                value = startFraction.coerceIn(0f, 0.96f)..endFraction.coerceIn(0.04f, 1f),
                onValueChange = { range ->
                    val s = range.start.coerceIn(0f, 0.94f)
                    val e = range.endInclusive.coerceIn(s + 0.06f, 1f)
                    onRangeChange(s, e)
                },
                enabled = enabled && !isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_audio_trim_slider")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Supprimer les silences (> 0,35 s)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Rend le débit plus dynamique pour TikTok & Reels",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = removeSilences,
                onCheckedChange = onToggleRemoveSilences,
                enabled = enabled && !isProcessing,
                modifier = Modifier.testTag("video_remove_silences_switch")
            )
        }

        if (removeSilences) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SilenceCutPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = silencePreset == preset,
                        onClick = { onSelectSilencePreset(preset) },
                        enabled = enabled && !isProcessing,
                        label = { Text(preset.labelFr, maxLines = 1) },
                        modifier = Modifier.testTag("video_silence_preset_${preset.id}")
                    )
                }
            }
            if (silenceAnalysis != null) {
                val secSaved = silenceAnalysis.estimatedRemovedMs / 1000f
                Text(
                    text = if (silenceAnalysis.pauseCount > 0 && silenceAnalysis.estimatedRemovedMs >= 150L) {
                        "${silenceAnalysis.pauseCount} pause${if (silenceAnalysis.pauseCount > 1) "s" else ""} détectée${if (silenceAnalysis.pauseCount > 1) "s" else ""} · ~${"%.1f".format(secSaved)} s gagnées"
                    } else {
                        "Voix déjà fluide : aucune longue pause à couper"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onApplyTrim,
                enabled = enabled && !isProcessing && hasChanges,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("video_apply_trim_button")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Traitement audio…", maxLines = 1)
                } else {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Appliquer & créer version propre", maxLines = 1)
                }
            }
            if (hasChanges) {
                TextButton(
                    onClick = onResetTrim,
                    enabled = enabled && !isProcessing,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Réinitialiser")
                }
            }
        }
    }
}
