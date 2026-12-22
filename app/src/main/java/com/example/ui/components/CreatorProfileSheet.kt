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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.local.CreatorProfile
import com.example.data.model.DarijaCatalog
import com.example.data.model.ReelDuration
import com.example.data.model.ReelVisualTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorProfileSheet(
    profile: CreatorProfile,
    onSave: (CreatorProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var handle by remember(profile) { mutableStateOf(profile.handleText) }
    var voiceId by remember(profile) { mutableStateOf(profile.defaultVoiceId) }
    var themeId by remember(profile) { mutableStateOf(profile.defaultThemeId) }
    var ctaText by remember(profile) { mutableStateOf(profile.defaultCtaText) }
    var hookSfxId by remember(profile) { mutableStateOf(profile.defaultHookSfxId) }
    var ambientBedId by remember(profile) { mutableStateOf(profile.defaultAmbientBedId) }
    var durationSec by remember(profile) { mutableStateOf(profile.defaultDurationSeconds) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Profil créateur par défaut",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Appliqué automatiquement à chaque Reel Express et vidéo",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = handle,
                onValueChange = { handle = it },
                singleLine = true,
                label = { Text("Nom de compte (@votrecompte.dz)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_handle_input")
            )

            OutlinedTextField(
                value = ctaText,
                onValueChange = { ctaText = it },
                singleLine = true,
                label = { Text("Appel à s’abonner (fin de Reel)") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_cta_input")
            )

            ProfileChipRow(
                label = "Voix favorite",
                items = DarijaCatalog.voices,
                selectedPredicate = { it.id == voiceId },
                itemLabel = { "${it.displayName} (${if (it.gender.name == "FEMALE") "F" else "H"})" },
                onSelect = { voiceId = it.id }
            )

            ProfileChipRow(
                label = "Thème visuel favori",
                items = ReelVisualTheme.entries,
                selectedPredicate = { it.id == themeId },
                itemLabel = { it.labelFr },
                onSelect = { themeId = it.id }
            )

            ProfileChipRow(
                label = "Effet sonore Hook (0–3 s)",
                items = HookSfxType.entries,
                selectedPredicate = { it.id == hookSfxId },
                itemLabel = { it.labelFr },
                onSelect = { hookSfxId = it.id }
            )

            ProfileChipRow(
                label = "Ambiance musicale de fond",
                items = AmbientBedStyle.entries,
                selectedPredicate = { it.id == ambientBedId },
                itemLabel = { it.labelFr },
                onSelect = { ambientBedId = it.id }
            )

            ProfileChipRow(
                label = "Durée par défaut (Reel Express)",
                items = ReelDuration.entries,
                selectedPredicate = { it.seconds == durationSec },
                itemLabel = { it.labelFr },
                onSelect = { durationSec = it.seconds }
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    onSave(
                        CreatorProfile(
                            handleText = handle.trim(),
                            defaultVoiceId = voiceId,
                            defaultThemeId = themeId,
                            defaultCtaText = ctaText.trim().ifBlank { "تابعني للمزيد ✨" },
                            defaultHookSfxId = hookSfxId,
                            defaultAmbientBedId = ambientBedId,
                            defaultDurationSeconds = durationSec
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("profile_save_button")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("Enregistrer mon profil")
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun <T> ProfileChipRow(
    label: String,
    items: List<T>,
    selectedPredicate: (T) -> Boolean,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                    selected = selectedPredicate(item),
                    onClick = { onSelect(item) },
                    label = { Text(itemLabel(item), maxLines = 1) }
                )
            }
        }
    }
}
