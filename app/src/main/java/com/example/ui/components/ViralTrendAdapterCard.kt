package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.model.DiscoveredViralTrend
import com.example.data.model.HookPlatform
import com.example.data.model.ViralAdaptationResult
import com.example.data.model.ViralFormatBlueprint
import com.example.data.model.ViralFormatCatalog
import com.example.ui.theme.CairoArabicFamily

/**
 * Collapsible Viral Trend Scanner & Auto-Adapter card for VideoStudioScreen.
 * Lets creators apply researched 2025/2026 short-form viral blueprints in one tap,
 * discover niche-specific trends via Firebase AI Logic, and adapt their Reel script & editing.
 */
@Composable
fun ViralTrendAdapterCard(
    defaultNiche: String,
    defaultPlatform: HookPlatform,
    enableViralPacingReset: Boolean,
    discoveredTrends: List<DiscoveredViralTrend>,
    isDiscoveringTrends: Boolean,
    trendError: String?,
    activeAdaptation: ViralAdaptationResult?,
    isAdaptingToViral: Boolean,
    viralAdaptError: String?,
    expanded: Boolean,
    enabled: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleViralPacingReset: (Boolean) -> Unit,
    onApplyBlueprint: (ViralFormatBlueprint) -> Unit,
    onDiscoverTrends: (String, HookPlatform) -> Unit,
    onAdaptToBlueprint: (ViralFormatBlueprint) -> Unit,
    onApplyAdaptation: (ViralAdaptationResult) -> Unit,
    onDismissAdaptation: () -> Unit,
    onAutoTrimSilences: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allBlueprints = remember(discoveredTrends) {
        discoveredTrends.map { it.toBlueprint() } + ViralFormatCatalog.blueprints
    }
    var selectedBlueprintId by remember(allBlueprints.firstOrNull()?.id) {
        mutableStateOf(activeAdaptation?.blueprintId ?: allBlueprints.first().id)
    }
    val selectedBlueprint = remember(allBlueprints, selectedBlueprintId) {
        allBlueprints.firstOrNull { it.id == selectedBlueprintId } ?: allBlueprints.first()
    }
    val aiIds = remember(discoveredTrends) { discoveredTrends.map { it.id }.toSet() }

    var nicheInput by remember(defaultNiche) { mutableStateOf(defaultNiche) }
    var selectedPlatform by remember(defaultPlatform) { mutableStateOf(defaultPlatform) }

    val badgeText = when {
        activeAdaptation != null -> "IA prêt"
        discoveredTrends.isNotEmpty() -> "${allBlueprints.size} styles"
        else -> "${ViralFormatCatalog.blueprints.size} styles"
    }

    val subtitle = when {
        activeAdaptation != null -> "Adaptation « ${activeAdaptation.triggerLabel} » prête à appliquer"
        enableViralPacingReset -> "Rythme viral 2,6 s actif · ${selectedBlueprint.titleFr}"
        else -> "Formats TikTok, Reels & DZ à forte rétention"
    }

    CollapsibleSectionCard(
        title = "Tendances virales & Adaptation IA",
        subtitle = subtitle,
        expanded = expanded,
        onToggleExpanded = onToggleExpanded,
        testTag = "video_viral_adapter_card",
        leadingIcon = Icons.Rounded.TrendingUp,
        badgeText = badgeText,
        modifier = modifier
    ) {
        // 1. Viral 2.6s micro-zoom pacing switch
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
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Rythme viral (micro-zoom 2,6 s)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Relance visuelle discrète toutes les 2,6 s pour retenir l’attention",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enableViralPacingReset,
                    onCheckedChange = onToggleViralPacingReset,
                    enabled = enabled,
                    modifier = Modifier.testTag("video_viral_pacing_switch")
                )
            }
        }

        // 2. Discover fresh viral trends for user niche (Firebase AI Logic)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Scanner les formats qui percent dans votre niche",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = nicheInput,
                onValueChange = { nicheInput = it },
                enabled = enabled && !isDiscoveringTrends,
                singleLine = true,
                label = { Text("Votre niche (ex : E-commerce DZ, Tech, Cuisine)") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_viral_niche_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HookPlatform.entries.forEach { platform ->
                    FilterChip(
                        selected = selectedPlatform == platform,
                        onClick = { selectedPlatform = platform },
                        enabled = enabled && !isDiscoveringTrends,
                        label = { Text(platform.shortLabel) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            FilledTonalButton(
                onClick = { onDiscoverTrends(nicheInput.trim(), selectedPlatform) },
                enabled = enabled && !isDiscoveringTrends,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("video_discover_trends_button")
            ) {
                if (isDiscoveringTrends) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Analyse des tendances…")
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Chercher tendances IA (niche)")
                }
            }
            if (!trendError.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = trendError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        // 3. Blueprint carousel (AI discovered + 6 researched catalog blueprints)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Formats viraux prêts à appliquer",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "1 tap = réglages complets",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                allBlueprints.forEach { blueprint ->
                    val isSelected = blueprint.id == selectedBlueprint.id
                    val isAiDiscovered = blueprint.id in aiIds
                    ViralBlueprintTile(
                        blueprint = blueprint,
                        isSelected = isSelected,
                        isAiDiscovered = isAiDiscovered,
                        enabled = enabled,
                        onClick = {
                            selectedBlueprintId = blueprint.id
                            onApplyBlueprint(blueprint)
                        }
                    )
                }
            }
        }

        // 4. Adapt current clip to selected viral blueprint via AI
        Button(
            onClick = { onAdaptToBlueprint(selectedBlueprint) },
            enabled = enabled && !isAdaptingToViral,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("video_adapt_viral_button")
        ) {
            if (isAdaptingToViral) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Adaptation en cours…")
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Adapter mon Reel à « ${selectedBlueprint.titleFr} »",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!viralAdaptError.isNullOrBlank()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = viralAdaptError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // 5. Adaptation result box
        AnimatedVisibility(visible = activeAdaptation != null) {
            activeAdaptation?.let { adaptation ->
                ViralAdaptationResultCard(
                    adaptation = adaptation,
                    enabled = enabled,
                    onApplyAdaptation = { onApplyAdaptation(adaptation) },
                    onDismiss = onDismissAdaptation,
                    onAutoTrimSilences = onAutoTrimSilences
                )
            }
        }
    }
}

@Composable
private fun ViralBlueprintTile(
    blueprint: ViralFormatBlueprint,
    isSelected: Boolean,
    isAiDiscovered: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isAiDiscovered -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(228.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("viral_blueprint_${blueprint.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isAiDiscovered) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        if (isAiDiscovered) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = blueprint.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isAiDiscovered) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            maxLines = 1
                        )
                    }
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Format sélectionné",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = blueprint.titleFr,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = blueprint.platformHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = blueprint.shortDescriptionFr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = "« ${blueprint.exampleHookAr} »",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = CairoArabicFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = blueprint.retentionRuleFr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ViralAdaptationResultCard(
    adaptation: ViralAdaptationResult,
    enabled: Boolean,
    onApplyAdaptation: () -> Unit,
    onDismiss: () -> Unit,
    onAutoTrimSilences: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("viral_adaptation_result_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = adaptation.triggerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Fermer l’adaptation virale"
                    )
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = adaptation.adaptedHookAr,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = CairoArabicFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = adaptation.whyItConvertsFr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Beat sheet (2-3s visual resets)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Plan de montage (relances 2,5–3 s)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                adaptation.beatPlanFr.forEachIndexed { idx, beat ->
                    Text(
                        text = "${idx + 1}. $beat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (adaptation.seamlessLoopLineAr.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Loop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Boucle replay :",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        Text(
                            text = adaptation.seamlessLoopLineAr,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = CairoArabicFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (adaptation.captionSuggestionFr.isNotBlank()) {
                Text(
                    text = adaptation.captionSuggestionFr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (adaptation.hashtags.isNotEmpty()) {
                Text(
                    text = adaptation.hashtags.joinToString(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = onApplyAdaptation,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("video_apply_viral_adaptation_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Appliquer l’adaptation complète")
            }

            if (adaptation.recommendRemoveSilences) {
                OutlinedButton(
                    onClick = onAutoTrimSilences,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("video_viral_trim_silences_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCut,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Couper les silences (copie propre)")
                }
            }
        }
    }
}
