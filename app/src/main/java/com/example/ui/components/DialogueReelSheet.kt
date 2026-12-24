package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.DarijaCatalog
import com.example.data.model.DarijaVoice
import com.example.data.model.DialogueLine
import com.example.data.model.DialoguePresetCatalog
import com.example.data.model.DialogueSpeaker
import com.example.ui.theme.CairoArabicFamily

/**
 * Interactive 2-voice Algerian Darija dialogue Reel creator sheet.
 * Users select Voice A and Voice B, pick a viral debate/skit format or type any topic,
 * generate or edit alternating lines, and synthesize one seamless stitched WAV clip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogueReelSheet(
    voiceA: DarijaVoice,
    voiceB: DarijaVoice,
    lines: List<DialogueLine>,
    topic: String,
    isGeneratingScript: Boolean,
    isSynthesizing: Boolean,
    synthesisStatus: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSelectVoiceA: (DarijaVoice) -> Unit,
    onSelectVoiceB: (DarijaVoice) -> Unit,
    onTopicChanged: (String) -> Unit,
    onApplyPreset: (String, List<DialogueLine>) -> Unit,
    onGenerateScriptAi: () -> Unit,
    onUpdateLineText: (String, String) -> Unit,
    onSwapLineSpeaker: (String) -> Unit,
    onDeleteLine: (String) -> Unit,
    onAddLine: () -> Unit,
    onSynthesizeDialogue: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showVoiceARow by remember { mutableStateOf(false) }
    var showVoiceBRow by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!isSynthesizing) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reel Dialogue · 2 Voix DZ",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Débat, client/vendeur ou sketch alterné prêt pour TikTok",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    enabled = !isSynthesizing,
                    modifier = Modifier.testTag("dialogue_sheet_close")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Fermer le dialogue")
                }
            }

            // Voice A & B selector pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    onClick = { showVoiceARow = !showVoiceARow; showVoiceBRow = false },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("dialogue_voice_a_button")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = "Voix A",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${voiceA.displayName} (${voiceA.gender.labelFr})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                    onClick = { showVoiceBRow = !showVoiceBRow; showVoiceARow = false },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("dialogue_voice_b_button")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = "Voix B",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${voiceB.displayName} (${voiceB.gender.labelFr})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (showVoiceARow || showVoiceBRow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DarijaCatalog.voices.forEach { candidate ->
                        val selected = if (showVoiceARow) candidate.id == voiceA.id else candidate.id == voiceB.id
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (showVoiceARow) {
                                    onSelectVoiceA(candidate)
                                    showVoiceARow = false
                                } else {
                                    onSelectVoiceB(candidate)
                                    showVoiceBRow = false
                                }
                            },
                            label = { Text("${candidate.displayName} · ${candidate.styleTag}", maxLines = 1) }
                        )
                    }
                }
            }

            // Viral presets row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DialoguePresetCatalog.presets.forEach { preset ->
                    FilterChip(
                        selected = false,
                        enabled = !isGeneratingScript && !isSynthesizing,
                        onClick = { onApplyPreset(preset.topicHint, preset.starterLines) },
                        label = { Text(preset.labelFr, maxLines = 1) },
                        modifier = Modifier.testTag("dialogue_preset_${preset.id}")
                    )
                }
            }

            // Topic input + AI generate button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = topic,
                    onValueChange = onTopicChanged,
                    placeholder = { Text("Sujet du débat ou sketch…") },
                    singleLine = true,
                    enabled = !isGeneratingScript && !isSynthesizing,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dialogue_topic_input")
                )
                FilledTonalButton(
                    onClick = onGenerateScriptAi,
                    enabled = !isGeneratingScript && !isSynthesizing && topic.isNotBlank(),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("dialogue_generate_ai_button")
                ) {
                    if (isGeneratingScript) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Générer script IA", modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("IA")
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Editable dialogue lines list
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                itemsIndexed(lines, key = { _, item -> item.id }) { idx, line ->
                    val isA = line.speaker == DialogueSpeaker.A
                    val accent = if (isA) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    val voiceName = if (isA) voiceA.displayName else voiceB.displayName

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "${idx + 1}. $voiceName (${line.speaker.id})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(
                                        onClick = { onSwapLineSpeaker(line.id) },
                                        enabled = !isSynthesizing
                                    ) {
                                        Icon(
                                            Icons.Outlined.SwapHoriz,
                                            contentDescription = "Changer d'intervenant",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (lines.size > 2) {
                                        IconButton(
                                            onClick = { onDeleteLine(line.id) },
                                            enabled = !isSynthesizing
                                        ) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Supprimer cette réplique",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                OutlinedTextField(
                                    value = line.textAr,
                                    onValueChange = { onUpdateLineText(line.id, it) },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = CairoArabicFamily),
                                    maxLines = 3,
                                    enabled = !isSynthesizing,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onAddLine,
                        enabled = !isSynthesizing && lines.size < 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ajouter une réplique")
                    }
                }
            }

            if (isSynthesizing && synthesisStatus.isNotBlank()) {
                Text(
                    text = synthesisStatus,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(2.dp))

            // Primary action: synthesize stitched 2-voice Reel audio & open Video Studio
            Button(
                onClick = onSynthesizeDialogue,
                enabled = !isSynthesizing && !isGeneratingScript && lines.any { it.textAr.isNotBlank() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("dialogue_synthesize_button")
            ) {
                if (isSynthesizing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Synthèse 2 voix en cours…")
                } else {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Créer l’audio 2 voix & ouvrir Studio Vidéo")
                }
            }
        }
    }
}
