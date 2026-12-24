package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ReelPerformanceAnalytics
import com.example.data.local.ReelPerformanceEntry
import com.example.data.local.ReelPerformancePlatform
import java.util.UUID

@Composable
fun ReelPerformanceCard(
    entries: List<ReelPerformanceEntry>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSaveEntry: (ReelPerformanceEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    prefillTitle: String = "",
    prefillHook: String = "",
    modifier: Modifier = Modifier
) {
    var editingEntry by remember { mutableStateOf<ReelPerformanceEntry?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    val summary = remember(entries) { ReelPerformanceAnalytics.summarize(entries) }

    CollapsibleSectionCard(
        title = "Journal des stats Reels",
        subtitle = if (summary.totalEntries == 0) {
            "Suivez vues, likes, partages et meilleurs hooks hors ligne"
        } else {
            "${formatCompactViews(summary.totalViews)} vues · ${summary.avgEngagementRate}% engagement"
        },
        expanded = expanded,
        onToggleExpanded = onToggleExpanded,
        leadingIcon = Icons.Outlined.BarChart,
        badgeText = "${summary.totalEntries}",
        testTag = "reel_performance_card",
        modifier = modifier
    ) {
        if (summary.totalEntries > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatKpiBox(
                    label = "Vues",
                    value = formatCompactViews(summary.totalViews),
                    modifier = Modifier.weight(1f)
                )
                StatKpiBox(
                    label = "Engag.",
                    value = "${summary.avgEngagementRate}%",
                    modifier = Modifier.weight(1f)
                )
                StatKpiBox(
                    label = "Meilleur h",
                    value = summary.bestHour?.let { "${it}h" } ?: "-",
                    modifier = Modifier.weight(1f)
                )
            }
            if (!summary.bestHook.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Top hook (${summary.topPlatform?.labelFr ?: "TikTok"})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = summary.bestHook,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                editingEntry = null
                showDialog = true
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("reel_stats_add_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Enregistrer les stats d’un Reel")
        }

        entries.take(8).forEach { entry ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title.ifBlank { entry.hookHeadline.ifBlank { "Reel publié" } },
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entry.hookHeadline.isNotBlank()) {
                            Text(
                                text = entry.hookHeadline,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${entry.platform.labelFr} · ${entry.postedHour}h · ${formatCompactViews(entry.views.toLong())} vues · ${entry.likes} ♥ · ${entry.saves} ★ · ${"%.1f".format(entry.engagementRatePercent)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            editingEntry = entry
                            showDialog = true
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "Modifier les stats",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDeleteEntry(entry.id) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Supprimer cette entrée",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        ReelPerformanceDialog(
            initial = editingEntry,
            prefillTitle = prefillTitle,
            prefillHook = prefillHook,
            onDismiss = { showDialog = false },
            onConfirm = { entry ->
                onSaveEntry(entry)
                showDialog = false
            }
        )
    }
}

@Composable
private fun StatKpiBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ReelPerformanceDialog(
    initial: ReelPerformanceEntry?,
    prefillTitle: String,
    prefillHook: String,
    onDismiss: () -> Unit,
    onConfirm: (ReelPerformanceEntry) -> Unit
) {
    var title by remember(initial, prefillTitle) { mutableStateOf(initial?.title ?: prefillTitle) }
    var hook by remember(initial, prefillHook) { mutableStateOf(initial?.hookHeadline ?: prefillHook) }
    var platform by remember(initial) { mutableStateOf(initial?.platform ?: ReelPerformancePlatform.TIKTOK) }
    var viewsText by remember(initial) { mutableStateOf(initial?.views?.toString().orEmpty()) }
    var likesText by remember(initial) { mutableStateOf(initial?.likes?.toString().orEmpty()) }
    var commentsText by remember(initial) { mutableStateOf(initial?.comments?.toString().orEmpty()) }
    var sharesText by remember(initial) { mutableStateOf(initial?.shares?.toString().orEmpty()) }
    var savesText by remember(initial) { mutableStateOf(initial?.saves?.toString().orEmpty()) }
    var hourText by remember(initial) { mutableStateOf((initial?.postedHour ?: 20).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null) "Suivre un Reel publié" else "Mettre à jour les stats")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titre du Reel") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hook,
                    onValueChange = { hook = it },
                    label = { Text("Hook utilisé") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReelPerformancePlatform.entries.forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = { platform = p },
                            label = { Text(p.labelFr) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = viewsText,
                        onValueChange = { viewsText = it.filter(Char::isDigit) },
                        label = { Text("Vues") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Heure (0-23)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = likesText,
                        onValueChange = { likesText = it.filter(Char::isDigit) },
                        label = { Text("Likes") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = commentsText,
                        onValueChange = { commentsText = it.filter(Char::isDigit) },
                        label = { Text("Comms") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sharesText,
                        onValueChange = { sharesText = it.filter(Char::isDigit) },
                        label = { Text("Partages") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = savesText,
                        onValueChange = { savesText = it.filter(Char::isDigit) },
                        label = { Text("Enreg.") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entry = ReelPerformanceEntry(
                        id = initial?.id ?: UUID.randomUUID().toString(),
                        title = title.trim().ifBlank { "Reel ${platform.labelFr}" },
                        hookHeadline = hook.trim(),
                        platform = platform,
                        views = viewsText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        likes = likesText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        comments = commentsText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        shares = sharesText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        saves = savesText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                        postedHour = (hourText.toIntOrNull() ?: 20).coerceIn(0, 23),
                        createdAtMs = initial?.createdAtMs ?: System.currentTimeMillis()
                    )
                    onConfirm(entry)
                },
                modifier = Modifier.testTag("reel_stats_save_button")
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

private fun formatCompactViews(views: Long): String = when {
    views >= 1_000_000L -> "${"%.1f".format(views / 1_000_000f)}M"
    views >= 1_000L -> "${"%.1f".format(views / 1_000f)}k"
    else -> views.toString()
}
