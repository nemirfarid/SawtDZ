package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PendingReelMediaDraft
import com.example.data.model.ReelMediaMode
import com.example.data.model.ReelMediaWorkflow

/**
 * Top 3-step creation header for VideoStudioScreen:
 * 1. Médias (exclusive choice: Photos OR Clips vidéo)
 * 2. Chanson MP3 (duration, chorus offset, beat detection)
 * 3. Voix Daridja (generated or recorded last, layered over everything)
 */
@Composable
fun VideoWorkflowHeaderCard(
    draft: PendingReelMediaDraft,
    aiSceneCount: Int,
    photoPackLabelFr: String,
    selectedVoiceTitle: String?,
    selectedVoiceDurationMs: Long,
    enabled: Boolean,
    onSelectMediaMode: (ReelMediaMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val step1Done = ReelMediaWorkflow.step1HasUserMedia(draft, aiSceneCount)
    val step2Done = ReelMediaWorkflow.step2Completed(draft)
    val step3Done = !selectedVoiceTitle.isNullOrBlank() && selectedVoiceDurationMs > 0L

    val step1Subtitle = ReelMediaWorkflow.step1Summary(draft, aiSceneCount, photoPackLabelFr)
    val step2Subtitle = ReelMediaWorkflow.step2Summary(draft)
    val step3Subtitle = ReelMediaWorkflow.step3Summary(selectedVoiceTitle, selectedVoiceDurationMs)

    val otherModeSavedLabel = when (draft.mediaMode) {
        ReelMediaMode.PHOTOS -> if (draft.importedClips.isNotEmpty()) {
            "Vos ${draft.importedClips.size} clip(s) vidéo restent sauvegardés si vous revenez dessus."
        } else null
        ReelMediaMode.VIDEO_CLIPS -> if (draft.galleryImageUris.isNotEmpty()) {
            "Vos ${draft.galleryImageUris.size} photo(s) restent sauvegardées si vous revenez dessus."
        } else null
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_workflow_header_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 3-step visual tracker
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WorkflowStepPill(
                    number = 1,
                    title = "Médias",
                    subtitle = step1Subtitle,
                    done = step1Done,
                    active = true,
                    modifier = Modifier.weight(1f)
                )
                WorkflowStepConnector(
                    completed = step1Done,
                    modifier = Modifier.padding(top = 13.dp)
                )
                WorkflowStepPill(
                    number = 2,
                    title = "MP3",
                    subtitle = step2Subtitle,
                    done = step2Done,
                    active = step1Done || step2Done,
                    modifier = Modifier.weight(1f)
                )
                WorkflowStepConnector(
                    completed = step2Done,
                    modifier = Modifier.padding(top = 13.dp)
                )
                WorkflowStepPill(
                    number = 3,
                    title = "Voix Daridja",
                    subtitle = step3Subtitle,
                    done = step3Done,
                    active = step3Done || (step1Done && step2Done),
                    modifier = Modifier.weight(1f)
                )
            }

            // Exclusive choice: Photos vs Clips vidéo
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Choisissez votre type de média (exclusif)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ReelMediaMode.entries.forEachIndexed { index, mode ->
                        val isSelected = draft.mediaMode == mode
                        SegmentedButton(
                            selected = isSelected,
                            onClick = { onSelectMediaMode(mode) },
                            enabled = enabled,
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ReelMediaMode.entries.size
                            ),
                            icon = {
                                Icon(
                                    imageVector = when (mode) {
                                        ReelMediaMode.PHOTOS -> Icons.Outlined.AddPhotoAlternate
                                        ReelMediaMode.VIDEO_CLIPS -> Icons.Outlined.VideoLibrary
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("video_media_mode_${mode.id}"),
                            label = {
                                Text(
                                    text = mode.shortLabelFr,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        )
                    }
                }
                Text(
                    text = draft.mediaMode.descriptionFr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (otherModeSavedLabel != null) {
                    Text(
                        text = otherModeSavedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowStepPill(
    number: Int,
    title: String,
    subtitle: String,
    done: Boolean,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val circleColor = when {
        done -> MaterialTheme.colorScheme.primary
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        done -> MaterialTheme.colorScheme.onPrimary
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(circleColor),
            contentAlignment = Alignment.Center
        ) {
            if (done) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Étape $number prête",
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "$number",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (active || done) FontWeight.Bold else FontWeight.Medium,
            color = if (active || done) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = if (done) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun WorkflowStepConnector(
    completed: Boolean,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier
            .width(14.dp)
            .height(2.dp)
            .clip(CircleShape)
            .background(
                if (completed) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant
            )
    )
}
