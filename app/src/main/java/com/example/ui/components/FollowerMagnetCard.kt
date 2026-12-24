package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Collapsible "Aimant à abonnés & Interactions" card offering interactive engagement cues
 * baked directly into the 30 fps MP4 and live preview: mid-video comment prompt, save bookmark badge,
 * double-tap heart burst, and animated final +Follow pill.
 */
@Composable
fun FollowerMagnetCard(
    showCommentPrompt: Boolean,
    commentPromptText: String,
    showSaveBadge: Boolean,
    enableDoubleTapCue: Boolean,
    enableKineticCta: Boolean,
    expanded: Boolean,
    enabled: Boolean,
    onToggleExpanded: () -> Unit,
    onActivateViralFollowerPack: () -> Unit,
    onToggleCommentPrompt: (Boolean) -> Unit,
    onCommentPromptTextChange: (String) -> Unit,
    onToggleSaveBadge: (Boolean) -> Unit,
    onToggleDoubleTapCue: (Boolean) -> Unit,
    onToggleKineticCta: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeCount = listOf(showCommentPrompt, showSaveBadge, enableDoubleTapCue, enableKineticCta).count { it }
    val badgeText = if (activeCount == 0) "Off" else "$activeCount actifs"

    CollapsibleSectionCard(
        title = "Aimant à abonnés & Interactions",
        subtitle = "Question commentaires, badge Enregistrer, double-tap et +Suivre animé",
        expanded = expanded,
        onToggleExpanded = onToggleExpanded,
        testTag = "video_follower_magnet_card",
        leadingIcon = Icons.Rounded.PersonAdd,
        badgeText = badgeText,
        modifier = modifier
    ) {
        // 1-tap full Follower-Magnet activation
        Button(
            onClick = onActivateViralFollowerPack,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("video_activate_follower_pack_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Activer le pack Viral +Abonnés (1 tap)")
        }

        MagnetToggleRow(
            title = "Question commentaires (milieu de vidéo)",
            subtitle = "Booste les commentaires pour pousser la vidéo dans le « Pour toi »",
            checked = showCommentPrompt,
            enabled = enabled,
            testTag = "video_comment_prompt_switch",
            onCheckedChange = onToggleCommentPrompt
        )

        AnimatedVisibility(visible = showCommentPrompt) {
            OutlinedTextField(
                value = commentPromptText,
                onValueChange = onCommentPromptTextChange,
                enabled = enabled,
                singleLine = true,
                label = { Text("Question / sondage court") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_comment_prompt_input")
            )
        }

        MagnetToggleRow(
            title = "Badge « Enregistrer » (65–90 %)",
            subtitle = "Encourage les sauvegardes — signal fort d’abonnement sur IG & TikTok",
            checked = showSaveBadge,
            enabled = enabled,
            testTag = "video_save_badge_switch",
            onCheckedChange = onToggleSaveBadge
        )

        MagnetToggleRow(
            title = "Animation Double-Tap (cœur discret)",
            subtitle = "Flash cœur élégant vers 30 % pour déclencher les likes spontanés",
            checked = enableDoubleTapCue,
            enabled = enabled,
            testTag = "video_double_tap_switch",
            onCheckedChange = onToggleDoubleTapCue
        )

        MagnetToggleRow(
            title = "Bouton « + Suivre » animé (fin de vidéo)",
            subtitle = "Effet rebond + anneau lumineux sur les 2,6 dernières secondes",
            checked = enableKineticCta,
            enabled = enabled,
            testTag = "video_kinetic_cta_switch",
            onCheckedChange = onToggleKineticCta
        )
    }
}

@Composable
private fun MagnetToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
