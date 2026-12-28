package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.audio.WavAudioUtils
import com.example.data.model.AudioClipEntity
import com.example.data.voice.LessonLanguage
import com.example.data.voice.PcConnection
import com.example.data.voice.PcEngineState
import com.example.data.voice.RoleVoiceConfig
import com.example.data.voice.SawtVoiceDefaults
import com.example.data.voice.VoiceBackend
import com.example.data.voice.VoiceRole
import com.example.ui.viewmodel.SawtVoixUiState
import com.example.ui.viewmodel.SawtVoixViewModel
import java.util.Locale

/**
 * Écran « Voix SawtDZ » : relier le PC, régler les voix (maîtresse, Amine, Salma, narrateur)
 * pour l'arabe, le français, l'anglais et la darija, puis lire une leçon entière.
 */
@Composable
fun SawtVoixScreen(
    onDismiss: () -> Unit,
    onCreateVideo: (AudioClipEntity) -> Unit
) {
    val vm: SawtVoixViewModel = viewModel()
    val state by vm.state.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(state.toast) {
        state.toast?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            vm.consumeToast()
        }
    }

    Dialog(
        onDismissRequest = { if (!state.isReading) onDismiss() },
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Voix SawtDZ", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "Voix gratuites : darija, arabe d'école, français, anglais, maîtresse et enfants.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDismiss, enabled = !state.isReading) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                        }
                    }

                    state.errorMessage?.let { msg ->
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    msg,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = vm::dismissError) { Text("OK") }
                            }
                        }
                    }

                    PcSection(state, vm)
                    LanguageAndEngineSection(state, vm)
                    VoiceRolesSection(state, vm)
                    LessonSection(state, vm, onCreateVideo = { clip ->
                        onCreateVideo(clip)
                        onDismiss()
                    })
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun PcSection(state: SawtVoixUiState, vm: SawtVoixViewModel) {
    SectionCard("1. Ton PC (voix HD gratuites)") {
        Text(
            "Lance 2-LANCER.bat sur l'ordinateur, puis écris ici l'adresse affichée en grand dans la fenêtre noire (ex. 192.168.1.20:7860), pas 127.0.0.1. Le téléphone et le PC doivent être sur le même Wi-Fi.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.pcAddress,
                onValueChange = vm::onAddressChanged,
                label = { Text("Adresse du PC") },
                placeholder = { Text("192.168.1.20:7860") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier
                    .weight(1f)
                    .testTag("sawt_pc_address")
            )
            Button(onClick = vm::checkConnection, enabled = state.connection !is PcConnection.Checking) {
                Icon(Icons.Rounded.Computer, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tester")
            }
        }
        when (val c = state.connection) {
            PcConnection.Unknown -> Unit
            PcConnection.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Je cherche le PC…", style = MaterialTheme.typography.bodySmall)
            }
            is PcConnection.Connected -> {
                val st = c.state
                Text(
                    "Connecté à ${st.engineName} ${st.version} (${st.device}) : ${st.voices.size} voix.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                val missing = st.models.filter { !it.ready }
                if (missing.isNotEmpty()) {
                    Text(
                        "Pas encore téléchargés sur le PC (ils se téléchargent tout seuls à la 1re utilisation) : " +
                            missing.joinToString { it.name } + ".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (st.busy) {
                    Text("Le PC est en train de fabriquer une voix.", style = MaterialTheme.typography.bodySmall)
                }
            }
            is PcConnection.Failed -> Text(c.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun LanguageAndEngineSection(state: SawtVoixUiState, vm: SawtVoixViewModel) {
    SectionCard("2. Langue et moteur") {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LessonLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = state.language == lang,
                    onClick = { vm.selectLanguage(lang) },
                    label = { Text(lang.labelFr) },
                    enabled = !state.isReading,
                    modifier = Modifier.testTag("sawt_lang_${lang.id}")
                )
            }
        }
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            VoiceBackend.entries.forEachIndexed { index, backend ->
                SegmentedButton(
                    selected = state.backend == backend,
                    onClick = { vm.selectBackend(backend) },
                    enabled = !state.isReading,
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = VoiceBackend.entries.size),
                    label = { Text(backend.labelFr, maxLines = 1) }
                )
            }
        }
        Text(
            if (state.backend == VoiceBackend.PC) {
                "PC : voix réalistes (darija KasbahTTS et EL-HARRACHI, arabe standard avec accent algérien, français et anglais Kokoro). Sans carte graphique, compte 1 à 3 minutes par phrase en arabe. Le français et l'anglais prennent quelques secondes."
            } else {
                "Téléphone : voix du téléphone, immédiate et hors ligne, moins naturelle. Les enfants ont une voix plus aiguë. Installe les voix arabe, français et anglais dans Paramètres > Synthèse vocale."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun modelsFor(language: LessonLanguage): List<Pair<String, String>> = when (language) {
    LessonLanguage.ARABIC -> listOf("msa" to "Arabe d'école", "darija" to "Darija", "harrachi" to "Darija HD", "alg" to "Algérien 2")
    LessonLanguage.DARIJA -> listOf(
        "darija" to "Darija KasbahTTS",
        "harrachi" to "Darija HD EL-HARRACHI",
        "alg" to "Algérien 2",
        "msa" to "Arabe d'école"
    )
    LessonLanguage.FRENCH -> listOf("fr" to "Français")
    LessonLanguage.ENGLISH -> listOf("en" to "Anglais")
}

private fun rolesFor(language: LessonLanguage): List<VoiceRole> =
    if (language == LessonLanguage.DARIJA) listOf(VoiceRole.MAITRESSE, VoiceRole.AMINE, VoiceRole.SALMA) else VoiceRole.entries

private fun roleLabel(language: LessonLanguage, role: VoiceRole): String =
    if (language == LessonLanguage.DARIJA && role == VoiceRole.MAITRESSE) "Voix darija du Studio (Reels)" else role.labelFr

private fun voiceLabel(id: String, pc: PcEngineState?): String =
    pc?.voices?.firstOrNull { it.id == id }?.name ?: id.removePrefix("kokoro:").removePrefix("dz:").substringBeforeLast('.')

private fun fmt(value: Float) = String.format(Locale.FRANCE, "%.2f", value)

@Composable
private fun VoiceRolesSection(state: SawtVoixUiState, vm: SawtVoixViewModel) {
    val pcState = (state.connection as? PcConnection.Connected)?.state
    SectionCard("3. Les voix (${state.language.labelFr})") {
        Text(
            "Les voix d'enfants sont tirées d'une voix d'adulte rendue plus aiguë : aucune voix d'enfant réel.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        rolesFor(state.language).forEach { role ->
            val config = state.roleConfigs[role] ?: return@forEach
            RoleCard(
                title = roleLabel(state.language, role),
                role = role,
                language = state.language,
                config = config,
                backend = state.backend,
                pcState = pcState,
                testing = state.testingRole == role,
                enabled = !state.isReading && state.testingRole == null,
                onChange = { vm.updateRole(role, it) },
                onTest = { vm.testRole(role) },
                onReset = { vm.resetRole(role) }
            )
        }
    }
}

@Composable
private fun RoleCard(
    title: String,
    role: VoiceRole,
    language: LessonLanguage,
    config: RoleVoiceConfig,
    backend: VoiceBackend,
    pcState: PcEngineState?,
    testing: Boolean,
    enabled: Boolean,
    onChange: (RoleVoiceConfig) -> Unit,
    onTest: () -> Unit,
    onReset: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var speed by remember(config.speed) { mutableFloatStateOf(config.speed) }
    var pitch by remember(config.pitch) { mutableFloatStateOf(config.pitch) }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onTest, enabled = enabled) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Écouter")
                }
            }
            if (backend == VoiceBackend.PC) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    modelsFor(language).forEach { (id, label) ->
                        FilterChip(
                            selected = config.pcModel == id,
                            onClick = { onChange(SawtVoiceDefaults.withModel(config, id, language, role)) },
                            label = { Text(label) },
                            enabled = enabled
                        )
                    }
                }
                Box {
                    TextButton(onClick = { menuOpen = true }, enabled = enabled) {
                        Text("Voix du PC : ${voiceLabel(config.pcVoiceId, pcState)}  ▾")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        val choices = pcState?.voicesFor(config.pcModel).orEmpty()
                        if (choices.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Teste d'abord la connexion au PC pour voir ses voix.") },
                                onClick = { menuOpen = false }
                            )
                        }
                        choices.forEach { v ->
                            DropdownMenuItem(
                                text = { Text(v.name) },
                                onClick = {
                                    menuOpen = false
                                    onChange(config.copy(pcVoiceId = v.id))
                                }
                            )
                        }
                    }
                }
            }
            Text("Vitesse : ${fmt(speed)}", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = speed,
                onValueChange = { speed = it },
                onValueChangeFinished = { onChange(config.copy(speed = speed)) },
                valueRange = 0.7f..1.3f,
                steps = 11,
                enabled = enabled
            )
            Text(
                "Hauteur : ${fmt(pitch)}" + if (role == VoiceRole.AMINE || role == VoiceRole.SALMA) "  (enfant : 1,3 à 1,6)" else "",
                style = MaterialTheme.typography.labelMedium
            )
            Slider(
                value = pitch,
                onValueChange = { pitch = it },
                onValueChangeFinished = { onChange(config.copy(pitch = pitch)) },
                valueRange = 0.8f..1.8f,
                steps = 19,
                enabled = enabled
            )
            TextButton(onClick = onReset, enabled = enabled) { Text("Remettre le réglage conseillé") }
        }
    }
}

@Composable
private fun LessonSection(
    state: SawtVoixUiState,
    vm: SawtVoixViewModel,
    onCreateVideo: (AudioClipEntity) -> Unit
) {
    SectionCard("4. Lire une leçon entière") {
        Text(
            "Une phrase par ligne : « maitresse | texte », « amine | texte », « salma | texte », « narrateur | texte ». « pause | 3 » ajoute 3 secondes de silence. Pour l'arabe, écris le texte avec les voyelles (tachkil) : c'est ce qui donne la bonne prononciation.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TextButton(
                onClick = { vm.loadExample("nibras-cours1-ar.txt", "NIBRAS cours 1 · في ساحة المدرسة", LessonLanguage.ARABIC) },
                enabled = !state.isReading
            ) { Text("Exemple : NIBRAS arabe") }
            TextButton(
                onClick = { vm.loadExample("nibras-cours1-fr.txt", "NIBRAS cours 1 · Dans la cour de l'école", LessonLanguage.FRENCH) },
                enabled = !state.isReading
            ) { Text("français") }
            TextButton(
                onClick = { vm.loadExample("nibras-cours1-en.txt", "NIBRAS lesson 1 · In the school playground", LessonLanguage.ENGLISH) },
                enabled = !state.isReading
            ) { Text("anglais") }
        }
        OutlinedTextField(
            value = state.lessonTitle,
            onValueChange = vm::onTitleChanged,
            label = { Text("Titre (pour la Bibliothèque)") },
            singleLine = true,
            enabled = !state.isReading,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = state.lessonText,
            onValueChange = vm::onLessonTextChanged,
            label = { Text("Texte de la leçon") },
            minLines = 6,
            maxLines = 14,
            enabled = !state.isReading,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp)
                .testTag("sawt_lesson_text")
        )
        Text(
            "${state.sentenceCount} phrases" + if (state.cachedCount > 0) " · ${state.cachedCount} déjà faites (gardées)" else "",
            style = MaterialTheme.typography.labelMedium
        )
        state.parseWarnings.forEach { w ->
            Text(w, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        }
        if (state.backend == VoiceBackend.PC) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Mode rapide", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Arabe et darija 2 fois plus vite sur le PC, un peu moins naturel. Utile pour une leçon de 10 minutes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = state.fastMode, onCheckedChange = vm::setFastMode, enabled = !state.isReading)
            }
        }
        var gap by remember(state.gapMs) { mutableFloatStateOf(state.gapMs / 1000f) }
        Text("Silence entre les phrases : ${fmt(gap)} s", style = MaterialTheme.typography.labelMedium)
        Slider(
            value = gap,
            onValueChange = { gap = it },
            onValueChangeFinished = { vm.onGapChanged((gap * 1000).toLong()) },
            valueRange = 0.3f..2.5f,
            enabled = !state.isReading
        )

        if (state.isReading) {
            val p = state.progress
            val fraction = if (p != null && p.total > 0) p.done.toFloat() / p.total else 0f
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
            Text(
                if (p == null) "Je prépare la leçon…" else "Phrase ${minOf(p.done + 1, p.total)} / ${p.total}" +
                    (p.currentRole?.let { " · ${it.labelFr}" } ?: "") + "\n" + p.currentText,
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = vm::cancelReading, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Arrêter (les phrases faites sont gardées)")
            }
        } else {
            Button(
                onClick = vm::readLesson,
                enabled = state.sentenceCount > 0 && state.testingRole == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sawt_read_lesson")
            ) {
                Text(
                    if (state.cachedCount in 1 until state.sentenceCount) "Continuer la lecture" else "Lire toute la leçon",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        state.resultClip?.let { clip ->
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "« ${clip.title} » est prête : ${WavAudioUtils.formatDuration(clip.durationMs)}. Elle est rangée dans la Bibliothèque, dossier Leçons.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = vm::togglePlayResult) { Text("Écouter") }
                        Button(onClick = { onCreateVideo(clip) }) { Text("Créer la vidéo") }
                    }
                    TextButton(onClick = vm::shareSrt) { Text("Partager les sous-titres (.srt)") }
                }
            }
        }
        TextButton(onClick = vm::clearCache, enabled = !state.isReading) {
            Text("Effacer les phrases gardées sur le téléphone")
        }
    }
}
