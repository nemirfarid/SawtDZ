package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.app.AppCheckRuntime
import com.example.data.model.AudioClipEntity
import com.example.data.model.DialectRegion
import com.example.data.model.ExpressPipelineState
import com.example.data.model.HookAngle
import com.example.data.model.HookAssistantCatalog
import com.example.data.model.HookAssistantPhase
import com.example.data.model.HookGoal
import com.example.data.model.HookPlatform
import com.example.data.model.HookPromptUtils
import com.example.data.model.ReelDuration
import com.example.data.model.ReelFullScriptKit
import com.example.data.model.SavedHookEntity
import com.example.data.model.SmartViralHook
import com.example.data.model.WeeklyReelPlanItem
import com.example.ui.components.PublicationKitCard
import com.example.ui.components.SmartViralHookCard
import com.example.ui.theme.CairoArabicFamily
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.GraphicEq

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HookAssistantScreen(
    topic: String,
    selectedNiche: String,
    selectedPlatform: HookPlatform,
    selectedGoal: HookGoal,
    selectedDialect: DialectRegion,
    selectedAngle: HookAngle,
    selectedDuration: ReelDuration,
    phase: HookAssistantPhase,
    strategyNoteFr: String,
    generatedHooks: List<SmartViralHook>,
    refinementCount: Int,
    activeScriptKit: ReelFullScriptKit?,
    isGeneratingScriptKit: Boolean,
    expressPipeline: ExpressPipelineState,
    savedHooks: List<SavedHookEntity>,
    clips: List<AudioClipEntity>,
    weeklyPlan: List<WeeklyReelPlanItem>,
    weeklyStreakCount: Int = 0,
    isGeneratingWeeklyPlan: Boolean,
    weeklyPlanError: String?,
    onTopicChanged: (String) -> Unit,
    onSelectNiche: (String) -> Unit,
    onSelectPlatform: (HookPlatform) -> Unit,
    onSelectGoal: (HookGoal) -> Unit,
    onSelectDialect: (DialectRegion) -> Unit,
    onSelectAngle: (HookAngle) -> Unit,
    onSelectDuration: (ReelDuration) -> Unit,
    onImportClipContext: (AudioClipEntity) -> Unit,
    onGenerateHooks: () -> Unit,
    onRefineHooks: (String) -> Unit,
    onResetSession: () -> Unit,
    onToggleSaveHook: (SmartViralHook) -> Unit,
    onDeleteSavedHook: (SavedHookEntity) -> Unit,
    onUseHookInStudio: (SmartViralHook) -> Unit,
    onUseHookInVideo: (SmartViralHook) -> Unit,
    onGenerateFullScript: (SmartViralHook) -> Unit,
    onExpressCreateReel: (SmartViralHook) -> Unit,
    onCancelExpressPipeline: () -> Unit,
    onDismissScriptKit: () -> Unit,
    onSendScriptKitToStudio: (ReelFullScriptKit) -> Unit,
    onGenerateWeeklyPlan: () -> Unit,
    onToggleWeeklyDayCompleted: (Int) -> Unit = {},
    onOpenCreatorProfile: () -> Unit,
    onCopiedNotice: (String) -> Unit,
    onSwitchToOffline: () -> Unit = {},
    onOpenFirebaseDiagnostic: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeSection by remember { mutableIntStateOf(0) } // 0 = Assistant IA, 1 = 7 Jours, 2 = Favoris
    var refineInput by remember { mutableStateOf("") }
    val savedIds = remember(savedHooks) { savedHooks.map { it.id }.toSet() }
    val isGenerating = phase is HookAssistantPhase.Generating
    val isBusy = isGenerating || isGeneratingScriptKit || expressPipeline.isRunning || isGeneratingWeeklyPlan

    val copyHookToClipboard: (SmartViralHook) -> Unit = { hook ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Hook SawtDZ", HookPromptUtils.formatCopyText(hook)))
        onCopiedNotice("Hook copié dans le presse-papiers !")
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Atmospheric Hero Banner
            HookAssistantHeroBanner(
                savedCount = savedHooks.size,
                platformLabel = selectedPlatform.labelFr,
                onOpenCreatorProfile = onOpenCreatorProfile
            )

            // Live Express Hook -> Voice -> Reel Pipeline Progress Banner
            AnimatedVisibility(visible = expressPipeline.isRunning || isGeneratingScriptKit) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("express_pipeline_banner"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = if (expressPipeline.isRunning) {
                                        expressPipeline.stepLabel
                                    } else {
                                        "Rédaction du script ${selectedDuration.labelFr} & kit hashtags DZ…"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (expressPipeline.isRunning) {
                                TextButton(onClick = onCancelExpressPipeline) {
                                    Text("Annuler")
                                }
                            }
                        }
                        if (expressPipeline.isRunning) {
                            LinearProgressIndicator(
                                progress = { expressPipeline.progress.coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }
            }

            // Section switcher: AI Coach vs 7-Day Planner vs Saved Favorites
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeSection == 0,
                    onClick = { activeSection = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                    icon = {
                        Icon(
                            imageVector = if (activeSection == 0) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    label = { Text("IA", maxLines = 1) },
                    modifier = Modifier.testTag("hook_tab_generator")
                )
                SegmentedButton(
                    selected = activeSection == 1,
                    onClick = { activeSection = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                    icon = {
                        Icon(
                            imageVector = if (activeSection == 1) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    label = { Text("7 Jours", maxLines = 1) },
                    modifier = Modifier.testTag("hook_tab_weekly")
                )
                SegmentedButton(
                    selected = activeSection == 2,
                    onClick = { activeSection = 2 },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                    icon = {
                        Icon(
                            imageVector = if (activeSection == 2) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    label = { Text("Favoris (${savedHooks.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("hook_tab_saved")
                )
            }

            if (activeSection == 0) {
                // 1. Video topic & clip import composer
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "1. Sujet de votre vidéo",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (topic.isNotBlank()) {
                                TextButton(
                                    onClick = { onTopicChanged("") },
                                    modifier = Modifier.testTag("hook_clear_topic")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Clear,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Effacer")
                                }
                            }
                        }

                        OutlinedTextField(
                            value = topic,
                            onValueChange = onTopicChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hook_topic_input"),
                            placeholder = {
                                Text(
                                    "Ex. : Je vends des baskets livrées en 58 wilayas à 4500 DA, ou j’explique comment économiser à Alger…"
                                )
                            },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(16.dp)
                        )

                        // Quick import from saved clips
                        if (clips.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LibraryMusic,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = "Importer le contexte d’un extrait",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    clips.take(8).forEach { clip ->
                                        FilterChip(
                                            selected = false,
                                            onClick = { onImportClipContext(clip) },
                                            label = {
                                                Text(
                                                    text = clip.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Niche chips
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Niche / Thématique",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HookAssistantCatalog.niches.forEach { niche ->
                                    FilterChip(
                                        selected = selectedNiche == niche,
                                        onClick = { onSelectNiche(niche) },
                                        label = { Text(niche, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Targeting controls
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "2. Cible & stratégie virale",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        ChipSelectorGroup(
                            label = "Plateforme",
                            items = HookPlatform.entries,
                            selected = selectedPlatform,
                            itemLabel = { it.labelFr },
                            onSelect = onSelectPlatform
                        )

                        ChipSelectorGroup(
                            label = "Objectif principal",
                            items = HookGoal.entries,
                            selected = selectedGoal,
                            itemLabel = { it.labelFr },
                            onSelect = onSelectGoal
                        )

                        ChipSelectorGroup(
                            label = "Accent / Daridja",
                            items = DialectRegion.entries,
                            selected = selectedDialect,
                            itemLabel = { it.labelFr },
                            onSelect = onSelectDialect
                        )

                        ChipSelectorGroup(
                            label = "Angle psychologique (0–3 s)",
                            items = HookAngle.entries,
                            selected = selectedAngle,
                            itemLabel = { it.labelFr },
                            onSelect = onSelectAngle
                        )

                        ChipSelectorGroup(
                            label = "Durée du script complet (Mode Express)",
                            items = ReelDuration.entries,
                            selected = selectedDuration,
                            itemLabel = { it.labelFr },
                            onSelect = onSelectDuration
                        )
                    }
                }

                // Primary CTA
                Button(
                    onClick = onGenerateHooks,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("hook_generate_button")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = phase.statusMessage,
                            style = MaterialTheme.typography.titleSmall
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.hook_action_generate),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                // Transparent Error State
                AnimatedVisibility(
                    visible = phase is HookAssistantPhase.Error,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val errorMsg = (phase as? HookAssistantPhase.Error)?.message.orEmpty()
                    val isAppCheck403 = AppCheckRuntime.isAppCheck403Message(errorMsg)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = errorMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                TextButton(onClick = onGenerateHooks) {
                                    Text(
                                        text = stringResource(R.string.action_retry),
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                            if (isAppCheck403) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onSwitchToOffline,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("hooks_error_switch_offline_button")
                                    ) {
                                        Text("Passer en Hors-ligne", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = onOpenFirebaseDiagnostic,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("hooks_error_diagnostic_button")
                                    ) {
                                        Text("Diagnostic", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // Strategy Note + Generated Hook Cards
                if (generatedHooks.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Meilleurs hooks générés (${generatedHooks.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (refinementCount > 0) {
                                Text(
                                    text = "Version affinée #$refinementCount · classés par score viral",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        TextButton(
                            onClick = onResetSession,
                            modifier = Modifier.testTag("hook_reset_session")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nouveau")
                        }
                    }

                    if (strategyNoteFr.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Conseil du Coach Hooks DZ",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = strategyNoteFr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    generatedHooks.forEachIndexed { index, hook ->
                        SmartViralHookCard(
                            hook = hook,
                            rank = index + 1,
                            isSaved = hook.id in savedIds,
                            scriptDurationLabel = selectedDuration.labelFr,
                            isBusy = isBusy,
                            onToggleSave = { onToggleSaveHook(hook) },
                            onCopy = { copyHookToClipboard(hook) },
                            onUseInStudio = { onUseHookInStudio(hook) },
                            onUseInVideo = { onUseHookInVideo(hook) },
                            onGenerateFullScript = { onGenerateFullScript(hook) },
                            onExpressCreateReel = { onExpressCreateReel(hook) }
                        )
                    }

                    // Multi-turn Coaching Refinement Card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Affiner avec le coach IA",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HookAssistantCatalog.quickRefinements.forEach { (label, prompt) ->
                                    FilterChip(
                                        selected = false,
                                        enabled = !isGenerating,
                                        onClick = { onRefineHooks(prompt) },
                                        label = { Text(label, maxLines = 1) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = refineInput,
                                    onValueChange = { refineInput = it },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hook_refine_input"),
                                    placeholder = { Text("Ex. : plus direct, style jeune Alger…") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                IconButton(
                                    enabled = !isGenerating && refineInput.isNotBlank(),
                                    onClick = {
                                        val msg = refineInput.trim()
                                        if (msg.isNotEmpty()) {
                                            refineInput = ""
                                            onRefineHooks(msg)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (refineInput.isNotBlank() && !isGenerating) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .testTag("hook_refine_send")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Envoyer la demande d’affinement",
                                        tint = if (refineInput.isNotBlank() && !isGenerating) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else if (!isGenerating) {
                    // Friendly first-launch guidance card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Prêt à stopper le scroll dès la 1ʳᵉ seconde",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Décrivez votre sujet ou importez un extrait audio : l’assistant génère 5 accroches virales en daridja algérien avec score, timing < 3 s, plan caméra et bouton direct vers votre Reel.",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (activeSection == 1) {
                // 7-Day DZ Reels Planner section
                WeeklyReelsPlanSection(
                    selectedNiche = selectedNiche,
                    selectedPlatform = selectedPlatform,
                    weeklyPlan = weeklyPlan,
                    streakCount = weeklyStreakCount,
                    isGenerating = isGeneratingWeeklyPlan,
                    errorMessage = weeklyPlanError,
                    isBusy = isBusy,
                    scriptDurationLabel = selectedDuration.labelFr,
                    onGeneratePlan = onGenerateWeeklyPlan,
                    onToggleDayCompleted = onToggleWeeklyDayCompleted,
                    onGenerateFullScript = { day -> onGenerateFullScript(day.toSmartViralHook()) },
                    onExpressCreateReel = { day -> onExpressCreateReel(day.toSmartViralHook()) },
                    onToggleSaveHook = { day -> onToggleSaveHook(day.toSmartViralHook()) },
                    savedIds = savedIds
                )
            } else {
                // Saved Favorites section
                if (savedHooks.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Aucun hook favori enregistré",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Appuyez sur l’icône marque-page d’un hook généré pour le garder ici et le réutiliser dans vos prochains Reels.",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = { activeSection = 0 }) {
                                Text("Générer des hooks")
                            }
                        }
                    }
                } else {
                    savedHooks.forEach { entity ->
                        val smartHook = entity.toSmartViralHook()
                        SmartViralHookCard(
                            hook = smartHook,
                            rank = null,
                            isSaved = true,
                            showDelete = true,
                            scriptDurationLabel = selectedDuration.labelFr,
                            isBusy = isBusy,
                            onToggleSave = { onDeleteSavedHook(entity) },
                            onDelete = { onDeleteSavedHook(entity) },
                            onCopy = { copyHookToClipboard(smartHook) },
                            onUseInStudio = { onUseHookInStudio(smartHook) },
                            onUseInVideo = { onUseHookInVideo(smartHook) },
                            onGenerateFullScript = { onGenerateFullScript(smartHook) },
                            onExpressCreateReel = { onExpressCreateReel(smartHook) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Full 15–45s Script & Publication Kit Bottom Sheet
    if (activeScriptKit != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissScriptKit,
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Script complet (${activeScriptKit.durationSeconds} s) · ${activeScriptKit.titleFr}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ScriptSectionBlock(label = "Hook (0–3 s)", textAr = activeScriptKit.hookLineAr)
                        if (activeScriptKit.bodyScriptAr.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ScriptSectionBlock(label = "Développement", textAr = activeScriptKit.bodyScriptAr)
                        }
                        if (activeScriptKit.ctaLineAr.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ScriptSectionBlock(label = "Appel à s’abonner (CTA)", textAr = activeScriptKit.ctaLineAr)
                        }
                        if (activeScriptKit.fullScriptArabizi.isNotBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Text(
                                text = activeScriptKit.fullScriptArabizi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                PublicationKitCard(
                    kit = activeScriptKit,
                    onCopiedNotice = onCopiedNotice
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Script SawtDZ", activeScriptKit.formattedScriptText()))
                            onCopiedNotice("Script complet copié !")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copier script")
                    }
                    Button(
                        onClick = { onSendScriptKitToStudio(activeScriptKit) },
                        modifier = Modifier
                            .weight(1.25f)
                            .height(48.dp)
                            .testTag("script_kit_to_studio_button")
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Voix Studio")
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ScriptSectionBlock(
    label: String,
    textAr: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Text(
                text = textAr,
                fontFamily = CairoArabicFamily,
                fontSize = 15.sp,
                lineHeight = 24.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun HookAssistantHeroBanner(
    savedCount: Int,
    platformLabel: String,
    onOpenCreatorProfile: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
                    )
                )
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = "Coach 3 secondes · IA",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "$platformLabel · $savedCount ★",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = onOpenCreatorProfile,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                            .testTag("hook_open_creator_profile")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = "Profil créateur par défaut",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.hook_assistant_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = stringResource(R.string.hook_assistant_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun WeeklyReelsPlanSection(
    selectedNiche: String,
    selectedPlatform: HookPlatform,
    weeklyPlan: List<WeeklyReelPlanItem>,
    streakCount: Int,
    isGenerating: Boolean,
    errorMessage: String?,
    isBusy: Boolean,
    scriptDurationLabel: String,
    onGeneratePlan: () -> Unit,
    onToggleDayCompleted: (Int) -> Unit,
    onGenerateFullScript: (WeeklyReelPlanItem) -> Unit,
    onExpressCreateReel: (WeeklyReelPlanItem) -> Unit,
    onToggleSaveHook: (WeeklyReelPlanItem) -> Unit,
    savedIds: Set<String>
) {
    val completedCount = remember(weeklyPlan) { weeklyPlan.count { it.isCompleted } }
    val completionFraction = if (weeklyPlan.isNotEmpty()) {
        completedCount.toFloat() / weeklyPlan.size.toFloat()
    } else 0f

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mini-calendrier · 7 Reels DZ",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$selectedNiche · ${selectedPlatform.labelFr} · Sauvegardé automatiquement",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (streakCount > 0 || weeklyPlan.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = if (streakCount > 0) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.testTag("weekly_streak_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = if (streakCount > 0) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = "$streakCount j",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (streakCount > 0) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                if (weeklyPlan.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Progression de la semaine",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$completedCount / ${weeklyPlan.size} faits",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("weekly_progress_label")
                            )
                        }
                        LinearProgressIndicator(
                            progress = { completionFraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                Button(
                    onClick = onGeneratePlan,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("weekly_plan_generate_button")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Création de votre planning 7 jours…")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (weeklyPlan.isEmpty()) "Générer mon planning 7 jours" else "Régénérer le planning 7 jours")
                    }
                }
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onGeneratePlan) {
                        Text("Réessayer", color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }

        if (weeklyPlan.isEmpty() && !isGenerating) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "Une semaine complète d’idées virales DZ",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Obtenez 7 jours prêts à tourner avec un hook daridja unique, un angle différent et un lancement direct en Reel Express.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            weeklyPlan.forEach { day ->
                val isSaved = day.toSmartViralHook().id in savedIds
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weekly_plan_day_${day.dayNumber}"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (day.isCompleted) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    border = BorderStroke(
                        width = if (day.isCompleted) 1.4.dp else 1.dp,
                        color = if (day.isCompleted) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (day.isCompleted) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                ) {
                                    Text(
                                        text = if (day.isCompleted) "✓" else "J${day.dayNumber}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (day.isCompleted) "${day.dayLabelFr} · Fait" else day.dayLabelFr,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = day.angleLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onToggleDayCompleted(day.dayNumber) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("weekly_day_done_${day.dayNumber}")
                                ) {
                                    Icon(
                                        imageVector = if (day.isCompleted) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Outlined.RadioButtonUnchecked
                                        },
                                        contentDescription = if (day.isCompleted) {
                                            "Marquer ce jour comme à faire"
                                        } else {
                                            "Marquer ce jour comme fait"
                                        },
                                        tint = if (day.isCompleted) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleSaveHook(day) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = if (isSaved) "Retirer des favoris" else "Sauvegarder ce hook",
                                        tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Text(
                            text = day.titleFr,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text(
                                        text = day.hookHeadlineAr,
                                        fontFamily = CairoArabicFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        lineHeight = 22.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (day.spokenOpenerAr.isNotBlank() && day.spokenOpenerAr != day.hookHeadlineAr) {
                                        Text(
                                            text = day.spokenOpenerAr,
                                            fontFamily = CairoArabicFamily,
                                            fontSize = 13.5.sp,
                                            lineHeight = 20.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                                if (day.meaningFr.isNotBlank()) {
                                    Text(
                                        text = day.meaningFr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (day.ctaIdeaFr.isNotBlank()) {
                            Text(
                                text = "CTA : ${day.ctaIdeaFr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onGenerateFullScript(day) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("weekly_day_script_${day.dayNumber}")
                            ) {
                                Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Script $scriptDurationLabel", maxLines = 1)
                            }
                            Button(
                                onClick = { onExpressCreateReel(day) },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("weekly_day_express_${day.dayNumber}")
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Reel Express", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> ChipSelectorGroup(
    label: String,
    items: List<T>,
    selected: T,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { item ->
                FilterChip(
                    selected = item == selected,
                    onClick = { onSelect(item) },
                    label = { Text(itemLabel(item), maxLines = 1) }
                )
            }
        }
    }
}
