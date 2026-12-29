package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.GeminiDirectClient
import com.example.data.ai.NatiqClient
import com.example.data.ai.NatiqVoice
import com.example.ui.viewmodel.CloudVoiceKeysViewModel

/** Écran « Clés des voix » : tout se règle depuis le téléphone, sans PC. */
@Composable
fun CloudVoiceKeysScreen(onDismiss: () -> Unit) {
    val vm: CloudVoiceKeysViewModel = viewModel()
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Dialog(
        onDismissRequest = { vm.stopPreview(); onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Clés des voix",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { vm.stopPreview(); onDismiss() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                        }
                    }
                    Text(
                        "Tes clés restent sur ce téléphone. Elles ne vont ni sur GitHub ni ailleurs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // ---------- Natiq : darija native ----------
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Darija pro (Natiq Studio)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Vraies voix algériennes, usage en pub autorisé par Natiq. 100 jetons offerts à l'inscription " +
                                    "(environ 14 voix de 200 caractères), puis packs dès 500 DA payés par Edahabia ou CIB.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { open(NatiqClient.SIGNUP_PAGE) }) { Text("1. Créer le compte") }
                                TextButton(onClick = { open(NatiqClient.KEYS_PAGE) }) { Text("2. Copier la clé") }
                            }
                            OutlinedTextField(
                                value = state.natiqKey,
                                onValueChange = vm::onNatiqKeyChanged,
                                label = { Text("Clé Natiq (natiq_live_…)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("natiq_key_input")
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(onClick = vm::saveNatiq, enabled = !state.loadingNatiq) { Text("Enregistrer") }
                                if (state.loadingNatiq) {
                                    CircularProgressIndicator(Modifier.padding(start = 12.dp).size(22.dp), strokeWidth = 2.dp)
                                }
                                if (state.tokensLeft >= 0) {
                                    Text(
                                        "  ${state.tokensLeft} jetons",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            state.natiqStatus?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            if (state.natiqVoices.isNotEmpty()) {
                                VoiceList(
                                    title = "Voix de femme",
                                    voices = state.natiqVoices.filter { it.isFemale },
                                    selectedId = state.femaleVoice,
                                    playingId = state.playingPreviewId,
                                    onSelect = vm::selectFemaleVoice,
                                    onPreview = vm::togglePreview
                                )
                                VoiceList(
                                    title = "Voix d'homme",
                                    voices = state.natiqVoices.filterNot { it.isFemale },
                                    selectedId = state.maleVoice,
                                    playingId = state.playingPreviewId,
                                    onSelect = vm::selectMaleVoice,
                                    onPreview = vm::togglePreview
                                )
                            }
                            if (state.natiqPurposes.isNotEmpty()) {
                                Text("Façon de dire le texte", style = MaterialTheme.typography.labelMedium)
                                Row(
                                    Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.natiqPurposes.forEach { p ->
                                        FilterChip(
                                            selected = state.purpose == p.id,
                                            onClick = { vm.selectPurpose(p.id) },
                                            label = { Text(p.label) }
                                        )
                                    }
                                }
                            }
                            Text(
                                "Dans le Studio, choisis le moteur « Darija pro ». Une voix de femme de SawtDZ prend ta voix Natiq de femme, une voix d'homme ta voix Natiq d'homme.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // ---------- Gemini : gratuit ----------
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Studio IA gratuit (clé Gemini)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Gratuit avec ton compte Google : environ 10 voix par jour, plus l'adaptation de ton texte en darija. " +
                                    "Google ne propose pas officiellement la darija : l'accent peut être moins algérien que Natiq.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            TextButton(onClick = { open(GeminiDirectClient.KEY_PAGE) }) { Text("Créer ma clé gratuite") }
                            OutlinedTextField(
                                value = state.geminiKey,
                                onValueChange = vm::onGeminiKeyChanged,
                                label = { Text("Clé Gemini (AIza…)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth().testTag("gemini_key_input")
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(onClick = vm::saveAndCheckGemini, enabled = !state.checkingGemini) {
                                    Text("Enregistrer et vérifier")
                                }
                                if (state.checkingGemini) {
                                    CircularProgressIndicator(Modifier.padding(start = 12.dp).size(22.dp), strokeWidth = 2.dp)
                                }
                            }
                            state.geminiStatus?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            Text(
                                "Dans le Studio, garde le moteur « Studio IA » : il utilise cette clé à la place de Firebase.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceList(
    title: String,
    voices: List<NatiqVoice>,
    selectedId: String,
    playingId: String?,
    onSelect: (String) -> Unit,
    onPreview: (NatiqVoice) -> Unit
) {
    if (voices.isEmpty()) return
    Text(title, style = MaterialTheme.typography.labelMedium)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        voices.forEach { v ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = v.id == selectedId,
                    onClick = { onSelect(v.id) },
                    label = { Text(v.name + if (v.requiresPaidAccount) " (pack payant)" else "") },
                    modifier = Modifier.weight(1f)
                )
                if (v.previewUrl != null) {
                    IconButton(onClick = { onPreview(v) }) {
                        Icon(
                            if (playingId == v.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = "Écouter ${v.name}"
                        )
                    }
                }
            }
        }
    }
}
