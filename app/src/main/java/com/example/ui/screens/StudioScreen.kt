package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.app.AppCheckRuntime
import com.example.data.audio.PlaybackState
import com.example.data.audio.WavAudioUtils
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.DarijaCatalog
import com.example.data.model.DarijaVoice
import com.example.data.model.DeliveryPace
import com.example.data.model.DialectRegion
import com.example.data.model.SpeechTone
import com.example.data.model.StudioPreset
import com.example.data.model.VoiceEngineMode
import com.example.data.model.VoiceGender
import com.example.ui.components.AnimatedGeneratingWaveform
import com.example.ui.components.InteractiveWaveform
import com.example.ui.state.SawtDzUiState
import com.example.ui.state.StudioPhase
import com.example.ui.theme.CairoArabicFamily
import com.example.ui.theme.DarijaScriptStyle
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioGold
import com.example.ui.theme.StudioSlate

@Composable
fun StudioScreen(
    uiState: SawtDzUiState,
    playbackState: PlaybackState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSourceTextChanged: (String) -> Unit,
    onDarijaArabicChanged: (String) -> Unit,
    onClipTitleChanged: (String) -> Unit,
    onClearText: () -> Unit,
    onApplyPreset: (StudioPreset) -> Unit,
    onOpenVoiceSheet: () -> Unit,
    onSelectVoiceGender: (VoiceGender) -> Unit,
    onSelectVoice: (DarijaVoice) -> Unit,
    onSelectTone: (SpeechTone) -> Unit,
    onSelectPace: (DeliveryPace) -> Unit,
    onSelectCategory: (ClipCategory) -> Unit,
    onAppendTag: (String) -> Unit,
    onSelectEngineMode: (VoiceEngineMode) -> Unit,
    onAdaptClicked: () -> Unit,
    onAdaptAndSpeakClicked: () -> Unit,
    onSpeakDirectClicked: () -> Unit,
    onTogglePlay: (AudioClipEntity) -> Unit,
    onSeek: (AudioClipEntity, Float) -> Unit,
    onShareClip: (AudioClipEntity) -> Unit,
    onSaveClipToMusic: (AudioClipEntity) -> Unit,
    onExportClipAs: (AudioClipEntity) -> Unit,
    onCreateVideo: (AudioClipEntity) -> Unit,
    onCopiedNotice: (String) -> Unit,
    onOpenDialogueSheet: () -> Unit = {},
    onOpenSeriesSheet: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenFirebaseDiagnostic: () -> Unit = {},
    onOpenSawtVoix: () -> Unit = {},
    onOpenCloudKeys: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isBusy = uiState.phase is StudioPhase.Adapting || uiState.phase is StudioPhase.Synthesizing

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Studio Hero Banner
            HeroStudioBanner(
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onOpenSettings = onOpenSettings
            )

            // Quick Presets Row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.presets_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DarijaCatalog.presets.forEach { preset ->
                        SuggestionChip(
                            onClick = { onApplyPreset(preset) },
                            label = {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            modifier = Modifier.testTag("preset_chip_${preset.id}")
                        )
                    }
                }
                Button(
                    onClick = onOpenSawtVoix,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("studio_open_sawt_voix_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Voix SawtDZ · Leçons AR / FR / EN", fontWeight = FontWeight.SemiBold)
                }
                FilledTonalButton(
                    onClick = onOpenDialogueSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("studio_open_dialogue_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Créer un Reel Dialogue · 2 Voix DZ", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onOpenSeriesSheet,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("studio_open_series_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Série 3 épisodes (Suspense)", fontWeight = FontWeight.SemiBold)
                }
            }

            // Voice, Gender & Tone Inline Selector Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_selector_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header row (tap to open full regional accent sheet)
                    Surface(
                        onClick = onOpenVoiceSheet,
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_selector_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = uiState.selectedVoice.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = uiState.selectedVoice.arabicName,
                                        fontFamily = CairoArabicFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = "${uiState.selectedVoice.gender.labelFr} · ${uiState.selectedDialect.labelFr} · ${uiState.selectedTone.labelFr}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Région",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = stringResource(R.string.cd_voice_settings),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Gender segmented switch (Femme / Homme)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        VoiceGender.entries.forEachIndexed { index, gender ->
                            SegmentedButton(
                                selected = uiState.selectedVoice.gender == gender,
                                onClick = { onSelectVoiceGender(gender) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = VoiceGender.entries.size
                                ),
                                modifier = Modifier.testTag("studio_gender_${gender.name.lowercase()}"),
                                label = {
                                    Text(
                                        text = gender.labelFr,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            )
                        }
                    }

                    // Filtered Voice Chips for the chosen gender
                    val genderVoices = DarijaCatalog.voices.filter {
                        it.gender == uiState.selectedVoice.gender
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        genderVoices.forEach { voice ->
                            val isSelected = voice.id == uiState.selectedVoice.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectVoice(voice) },
                                label = { Text("${voice.displayName} · ${voice.styleTag}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("studio_voice_${voice.id}")
                            )
                        }
                    }

                    // Tone Selector Chips (Naturel, Chaleureux, Professionnel, Dynamique, Calme)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Ton de la voix",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpeechTone.entries.forEach { tone ->
                                val isSelected = tone == uiState.selectedTone
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectTone(tone) },
                                    label = { Text(tone.labelFr) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    ),
                                    modifier = Modifier.testTag("studio_tone_${tone.id}")
                                )
                            }
                        }
                    }

                    // Delivery Pacing Selector (Posé / Naturel / Reel vif)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Rythme",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DeliveryPace.entries.forEach { pace ->
                                val isSelected = pace == uiState.selectedPace
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectPace(pace) },
                                    label = { Text(pace.labelFr) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    modifier = Modifier.testTag("studio_pace_${pace.id}")
                                )
                            }
                        }
                    }
                }
            }

            // Source Text Input Card
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.input_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (uiState.sourceText.isNotEmpty()) {
                            IconButton(
                                onClick = onClearText,
                                modifier = Modifier.testTag("clear_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_text),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = uiState.sourceText,
                        onValueChange = onSourceTextChanged,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.input_placeholder),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("source_text_input")
                    )

                    // Optional Clip Title field
                    OutlinedTextField(
                        value = uiState.clipTitle,
                        onValueChange = onClipTitleChanged,
                        label = { Text("Nom du clip (optionnel)") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clip_title_input")
                    )

                    // Category folder selector
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Dossier de rangement",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClipCategory.entries.forEach { category ->
                                FilterChip(
                                    selected = uiState.selectedCategory == category,
                                    onClick = { onSelectCategory(category) },
                                    label = { Text(category.labelFr) },
                                    modifier = Modifier.testTag("studio_category_${category.id}")
                                )
                            }
                        }
                    }

                    // Engine Mode Toggle (Cloud AI vs Local Offline Phone TTS)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            VoiceEngineMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = uiState.engineMode == mode,
                                    onClick = { onSelectEngineMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = VoiceEngineMode.entries.size
                                    ),
                                    modifier = Modifier.testTag("engine_mode_${mode.id}"),
                                    label = {
                                        Text(
                                            text = mode.labelFr,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                )
                            }
                        }
                        if (uiState.engineMode == VoiceEngineMode.LOCAL_DEVICE) {
                            Text(
                                text = stringResource(R.string.engine_local_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (uiState.engineMode == VoiceEngineMode.NATIQ) {
                            Text(
                                text = "Vraies voix algériennes (Natiq Studio), utilisables en pub. Écris ton texte en darija, en lettres arabes. " +
                                    "Coût : 3 jetons + 1 par 50 caractères (100 jetons offerts, puis packs dès 500 DA).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (uiState.engineMode == VoiceEngineMode.AI_CLOUD) {
                            Text(
                                text = "Gratuit avec ta clé Gemini (environ 10 voix par jour), sans Firebase.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (uiState.engineMode == VoiceEngineMode.NATIQ || uiState.engineMode == VoiceEngineMode.AI_CLOUD) {
                            TextButton(
                                onClick = onOpenCloudKeys,
                                modifier = Modifier.testTag("studio_open_cloud_keys")
                            ) {
                                Text("Clés des voix (Natiq, Gemini)")
                            }
                        }
                        if (uiState.engineMode == VoiceEngineMode.PC_SAWT) {
                            Text(
                                text = "Voix darija algérienne gratuite, fabriquée par SawtDZ PC sur ton ordinateur (même Wi-Fi). Écris ton texte en arabe, sans chiffres ni lettres latines.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            TextButton(onClick = onOpenSawtVoix) {
                                Text("Adresse du PC et choix de la voix")
                            }
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.engineMode == VoiceEngineMode.AI_CLOUD) {
                            OutlinedButton(
                                onClick = onAdaptClicked,
                                enabled = !isBusy && uiState.sourceText.isNotBlank(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("adapt_darija_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Adapter",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (uiState.engineMode != VoiceEngineMode.AI_CLOUD || uiState.darijaArabic.isNotBlank()) {
                                    onSpeakDirectClicked()
                                } else {
                                    onAdaptAndSpeakClicked()
                                }
                            },
                            enabled = !isBusy && (uiState.sourceText.isNotBlank() || uiState.darijaArabic.isNotBlank()),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.engineMode == VoiceEngineMode.LOCAL_DEVICE) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = if (uiState.engineMode == VoiceEngineMode.LOCAL_DEVICE) {
                                    MaterialTheme.colorScheme.onSecondary
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                }
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1.45f)
                                .height(50.dp)
                                .testTag("generate_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    uiState.engineMode == VoiceEngineMode.LOCAL_DEVICE -> "Générer hors-ligne"
                                    uiState.engineMode == VoiceEngineMode.PC_SAWT -> "Générer avec le PC"
                                    uiState.engineMode == VoiceEngineMode.NATIQ -> "Générer la voix darija"
                                    uiState.darijaArabic.isNotBlank() -> stringResource(R.string.action_generate)
                                    else -> stringResource(R.string.action_adapt_and_speak)
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Live Processing Card
            AnimatedVisibility(
                visible = isBusy,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedGeneratingWaveform()
                        Text(
                            text = when (uiState.phase) {
                                StudioPhase.Adapting -> "Adaptation en daridja (${uiState.selectedDialect.labelFr})…"
                                StudioPhase.Synthesizing -> "Synthèse de la voix ${uiState.selectedVoice.displayName}…"
                                else -> ""
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Error Banner
            AnimatedVisibility(
                visible = uiState.phase is StudioPhase.Error,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val errorMsg = (uiState.phase as? StudioPhase.Error)?.message.orEmpty()
                val isAppCheck403 = AppCheckRuntime.isAppCheck403Message(errorMsg)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_error_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (isAppCheck403) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSelectEngineMode(VoiceEngineMode.LOCAL_DEVICE) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("studio_error_switch_offline_button")
                                ) {
                                    Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Passer en Hors-ligne", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenFirebaseDiagnostic,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("studio_error_diagnostic_button")
                                ) {
                                    Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Diagnostic", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Editable Darija Script Preview Card
            AnimatedVisibility(
                visible = uiState.darijaArabic.isNotBlank() || uiState.darijaArabizi.isNotBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.darija_script_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, uiState.darijaArabic)
                                    onCopiedNotice("Texte en daridja copié !")
                                },
                                modifier = Modifier.testTag("copy_darija_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_darija),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            OutlinedTextField(
                                value = uiState.darijaArabic,
                                onValueChange = onDarijaArabicChanged,
                                textStyle = DarijaScriptStyle.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                minLines = 2,
                                maxLines = 6,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("darija_arabic_output")
                            )
                        }

                        if (uiState.darijaArabizi.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = stringResource(R.string.arabizi_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = uiState.darijaArabizi,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // Expressive Voiceover Tags for natural delivery
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Nuances d’expression (ajout rapide)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DarijaCatalog.expressiveTags.forEach { (label, tagValue) ->
                                    SuggestionChip(
                                        onClick = { onAppendTag(tagValue) },
                                        label = {
                                            Text(
                                                text = "+ $label",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Latest Generated Audio Clip Player & Export Card
            uiState.lastGeneratedClip?.let { clip ->
                LatestClipResultCard(
                    clip = clip,
                    playbackState = playbackState,
                    onTogglePlay = { onTogglePlay(clip) },
                    onSeek = { fraction -> onSeek(clip, fraction) },
                    onShare = { onShareClip(clip) },
                    onSaveToMusic = { onSaveClipToMusic(clip) },
                    onExportAs = { onExportClipAs(clip) },
                    onCreateVideo = { onCreateVideo(clip) }
                )
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun HeroStudioBanner(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(StudioSlate)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_banner_1797948457005),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            StudioSlate.copy(alpha = 0.94f),
                            StudioSlate.copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = StudioCoral.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = "صوت ديزاد",
                            fontFamily = CairoArabicFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.studio_hero_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.studio_hero_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 2
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = onOpenSettings,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("open_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Réglages et Diagnostic Firebase"
                    )
                }
                IconButton(
                    onClick = onToggleTheme,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("toggle_theme_button")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.cd_swap_theme)
                    )
                }
            }
        }
    }
}

@Composable
private fun LatestClipResultCard(
    clip: AudioClipEntity,
    playbackState: PlaybackState,
    onTogglePlay: () -> Unit,
    onSeek: (Float) -> Unit,
    onShare: () -> Unit,
    onSaveToMusic: () -> Unit,
    onExportAs: () -> Unit,
    onCreateVideo: () -> Unit
) {
    val isActive = playbackState.activeClipId == clip.id
    val isPlaying = isActive && playbackState.isPlaying
    val durationMs = if (isActive && playbackState.durationMs > 0L) playbackState.durationMs else clip.durationMs
    val positionMs = if (isActive) playbackState.positionMs else 0L
    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()) else 0f
    val voice = DarijaCatalog.voiceById(clip.voiceId)
    val dialect = DialectRegion.fromId(clip.dialectId)
    val tone = SpeechTone.fromId(clip.toneId)
    val bars = WavAudioUtils.parseWaveform(clip.waveformCsv)

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("latest_clip_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = clip.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${voice.displayName} · ${dialect.labelFr} · ${tone.labelFr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "WAV ${clip.sampleRateHz / 1000} kHz",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledIconButton(
                    onClick = onTogglePlay,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("latest_clip_play_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cd_pause_clip else R.string.cd_play_clip
                        )
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    InteractiveWaveform(
                        bars = bars,
                        progress = progress,
                        onSeek = onSeek,
                        height = 42.dp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = WavAudioUtils.formatDuration(positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${WavAudioUtils.formatDuration(durationMs)} · ${WavAudioUtils.formatFileSize(clip.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onShare,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("latest_clip_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share), style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = onSaveToMusic,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("latest_clip_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SaveAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_save_downloads), style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onExportAs,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("latest_clip_export_as_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileDownload,
                        contentDescription = stringResource(R.string.cd_export_clip),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Button(
                onClick = onCreateVideo,
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("latest_clip_create_video_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MovieCreation,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Créer vidéo Reel (TikTok / IG / WhatsApp)")
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Daridja", text))
}
