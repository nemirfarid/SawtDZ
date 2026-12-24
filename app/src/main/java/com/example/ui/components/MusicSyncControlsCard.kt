package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.audio.MusicSyncEngine
import com.example.data.audio.MusicSyncSummary
import com.example.ui.theme.CairoArabicFamily

/**
 * Controls for "Adapter la vidéo à la musique":
 * - Exact MP3 duration readout ("Musique : 0:42")
 * - Master toggle enabled by default on MP3 import
 * - Beat-sync status pill (native PCM onset detection)
 * - 90s Instagram Reels cap action with 2s fade-out
 * - Silent-voice-tail warning ("La voix s'arrête à 0:28, la musique dure 0:42")
 *   with two choices: trim music with 2s fade OR extend Darija script via AI
 */
@Composable
fun MusicSyncControlsCard(
    musicDurationMs: Long,
    musicStartOffsetMs: Long,
    beatCount: Int,
    isAnalyzingBeats: Boolean,
    matchVideoToMusic: Boolean,
    trimMusicToVoiceEnd: Boolean,
    trimMusicTo90s: Boolean,
    syncSummary: MusicSyncSummary,
    isExtendingScript: Boolean,
    extendedScriptSuggestionAr: String?,
    extendedScriptSuggestionFr: String?,
    enabled: Boolean,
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
    val musicLabel = MusicSyncEngine.formatDurationMmSs(musicDurationMs)
    val startOffsetLabel = MusicSyncEngine.formatDurationMmSs(musicStartOffsetMs)
    val maxOffsetMs = (musicDurationMs - 3_000L).coerceAtLeast(0L)
    val voiceLabel = MusicSyncEngine.formatDurationMmSs(syncSummary.voiceDurationMs)
    val effectiveLabel = MusicSyncEngine.formatDurationMmSs(syncSummary.effectiveVideoDurationMs)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("music_sync_controls_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Exact duration & beat sync readout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (musicDurationMs > 0L) "Musique : $musicLabel" else "Lecture de la durée…",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("music_exact_duration_label")
                    )
                }
                Text(
                    text = "Vidéo : $effectiveLabel",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Master switch: Adapter la vidéo à la musique
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Adapter la vidéo à la musique",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Plans 1–2 s + Ken Burns calés sur la durée du MP3 (voix à vitesse normale).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = matchVideoToMusic,
                    enabled = enabled && musicDurationMs > 0L,
                    onCheckedChange = onToggleMatchVideoToMusic,
                    modifier = Modifier.testTag("music_sync_master_switch")
                )
            }

            // Chorus / Drop start offset selector
            if (maxOffsetMs > 0L) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Début de la musique (refrain) : $startOffsetLabel",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(
                                onClick = { onMusicStartOffsetChanged(0L) },
                                enabled = enabled && musicStartOffsetMs > 0L,
                                modifier = Modifier.testTag("music_offset_reset_button")
                            ) {
                                Text("0:00", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(
                                onClick = {
                                    val next = (musicStartOffsetMs + 15_000L).coerceAtMost(maxOffsetMs)
                                    onMusicStartOffsetChanged(next)
                                },
                                enabled = enabled && musicStartOffsetMs < maxOffsetMs,
                                modifier = Modifier.testTag("music_offset_plus15_button")
                            ) {
                                Text("+15 s", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Slider(
                        value = musicStartOffsetMs.coerceIn(0L, maxOffsetMs).toFloat(),
                        onValueChange = { onMusicStartOffsetChanged(it.toLong()) },
                        valueRange = 0f..maxOffsetMs.toFloat(),
                        enabled = enabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("music_start_offset_slider")
                    )
                }
            }

            // Beat detection pill
            if (matchVideoToMusic) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isAnalyzingBeats) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Détection des temps forts…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (beatCount > 0) {
                                "$beatCount temps forts détectés · coupes synchronisées"
                            } else {
                                "Rythme dynamique automatique 1–2 s"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // > 90s Instagram Reels warning
            AnimatedVisibility(visible = syncSummary.exceedsInstagramLimit) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Cette musique dépasse 90 s ($musicLabel). Pour Instagram Reels, coupez-la à 1:30 avec un fondu de sortie de 2 s.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        FilledTonalButton(
                            onClick = onTrimMusicTo90s,
                            enabled = enabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("music_trim_90s_button")
                        ) {
                            Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Couper à 90 s pour Reels (fondu 2 s)")
                        }
                    }
                }
            }

            // Trimmed-to-90s confirmation pill
            if (trimMusicTo90s && musicDurationMs > MusicSyncEngine.INSTAGRAM_REELS_MAX_MS && !trimMusicToVoiceEnd) {
                Text(
                    text = "Coupée à 1:30 avec fondu de sortie de 2 s (compatible Instagram Reels).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Trimmed-to-voice confirmation
            if (trimMusicToVoiceEnd) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Musique coupée à la fin de la voix ($voiceLabel) · fondu 2 s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onUndoTrimToVoiceEnd) {
                            Icon(Icons.Outlined.Close, contentDescription = "Annuler la coupe", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Crucial warning: no silent gap after voice ends!
            AnimatedVisibility(visible = syncSummary.hasSilentTail) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("music_silent_tail_warning")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "La voix s'arrête à $voiceLabel, la musique dure $effectiveLabel",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = onTrimMusicToVoiceEnd,
                                enabled = enabled,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("music_trim_to_voice_button")
                            ) {
                                Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Couper la musique à la fin de la voix")
                            }
                            OutlinedButton(
                                onClick = { onExtendScriptClicked(syncSummary.recommendedExtraSeconds) },
                                enabled = enabled && !isExtendingScript,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("music_extend_text_button")
                            ) {
                                if (isExtendingScript) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isExtendingScript) "Rédaction en daridja…" else "Allonger le texte"
                                )
                            }
                        }
                    }
                }
            }

            // Inline AI extension suggestion card
            if (!extendedScriptSuggestionAr.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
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
                            Text(
                                text = "Suite proposée en daridja",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = onDismissExtendedScript) {
                                Icon(Icons.Outlined.Close, contentDescription = "Fermer", modifier = Modifier.size(16.dp))
                            }
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = extendedScriptSuggestionAr,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = CairoArabicFamily),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (!extendedScriptSuggestionFr.isNullOrBlank()) {
                            Text(
                                text = extendedScriptSuggestionFr,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onApplyExtendedScript,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("music_apply_extended_script_button")
                        ) {
                            Text("Ajouter au script & ouvrir Studio")
                        }
                    }
                }
            }
        }
    }
}
