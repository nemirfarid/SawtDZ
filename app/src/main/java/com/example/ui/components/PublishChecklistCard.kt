package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.PublishChecklistItem
import com.example.data.local.PublishChecklistState
import com.example.data.local.PublishReminderPreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PublishChecklistCard(
    checklistState: PublishChecklistState,
    clipTitle: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleItem: (String) -> Unit,
    onResetChecklist: () -> Unit,
    onScheduleReminder: (PublishReminderPreset, String) -> Unit,
    onCancelReminder: () -> Unit,
    onNotificationDenied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingPreset by remember { mutableStateOf<PublishReminderPreset?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val preset = pendingPreset
        pendingPreset = null
        if (granted && preset != null) {
            onScheduleReminder(preset, clipTitle)
        } else if (!granted) {
            onNotificationDenied()
        }
    }

    val requestSchedule: (PublishReminderPreset) -> Unit = { preset ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onScheduleReminder(preset, clipTitle)
            } else {
                pendingPreset = preset
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            onScheduleReminder(preset, clipTitle)
        }
    }

    val activeReminder = checklistState.reminder?.takeIf { it.isActive }
    val badge = buildString {
        append("${checklistState.completedCount}/${checklistState.totalCount}")
        if (activeReminder != null) append(" · Rappel")
    }

    CollapsibleSectionCard(
        title = "Checklist & rappel de publication",
        subtitle = if (activeReminder != null) {
            val fmt = remember(activeReminder.triggerAtMs) {
                SimpleDateFormat("EEE dd MMM · HH:mm", Locale.FRENCH).format(Date(activeReminder.triggerAtMs))
            }
            "Rappel programmé : $fmt"
        } else {
            "Vérifiez avant de poster + rappel heure de pointe DZ"
        },
        expanded = expanded,
        onToggleExpanded = onToggleExpanded,
        leadingIcon = Icons.Outlined.Checklist,
        badgeText = badge,
        testTag = "video_publish_checklist_card",
        modifier = modifier
    ) {
        val progress = if (checklistState.totalCount > 0) {
            checklistState.completedCount.toFloat() / checklistState.totalCount.toFloat()
        } else 0f

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .weight(1f)
                    .height(7.dp)
                    .clip(CircleShape)
            )
            if (checklistState.completedCount > 0) {
                TextButton(
                    onClick = onResetChecklist,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Tout décocher", style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            PublishChecklistItem.entries.forEach { item ->
                val checked = checklistState.checkedItemIds.contains(item.id)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleItem(item.id) }
                        .padding(end = 6.dp)
                        .testTag("publish_check_${item.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleItem(item.id) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.labelFr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (checked) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                        )
                        Text(
                            text = item.hintFr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Programmer un rappel de publication",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PublishReminderPreset.entries.forEach { preset ->
                FilterChip(
                    selected = activeReminder?.presetLabel == preset.labelFr,
                    onClick = { requestSchedule(preset) },
                    label = { Text(preset.labelFr, maxLines = 1) },
                    modifier = Modifier.testTag("publish_reminder_${preset.id}")
                )
            }
        }

        if (activeReminder != null) {
            val formatted = remember(activeReminder.triggerAtMs) {
                SimpleDateFormat("EEEE dd MMM à HH:mm", Locale.FRENCH).format(Date(activeReminder.triggerAtMs))
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Rappel actif : $formatted",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = activeReminder.clipTitle.ifBlank { clipTitle },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = onCancelReminder,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("publish_reminder_cancel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsOff,
                            contentDescription = "Annuler le rappel",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(4.dp))
                        Text("Annuler", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
