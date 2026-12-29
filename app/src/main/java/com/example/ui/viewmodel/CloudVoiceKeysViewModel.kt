package com.example.ui.viewmodel

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiDirectClient
import com.example.data.ai.NatiqClient
import com.example.data.ai.NatiqPurpose
import com.example.data.ai.NatiqVoice
import com.example.data.ai.checkKey
import com.example.data.voice.CloudVoiceKeysStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CloudVoiceKeysState(
    val geminiKey: String = "",
    val natiqKey: String = "",
    val geminiStatus: String? = null,
    val natiqStatus: String? = null,
    val checkingGemini: Boolean = false,
    val loadingNatiq: Boolean = false,
    val natiqVoices: List<NatiqVoice> = emptyList(),
    val natiqPurposes: List<NatiqPurpose> = emptyList(),
    val femaleVoice: String = CloudVoiceKeysStore.DEFAULT_FEMALE,
    val maleVoice: String = CloudVoiceKeysStore.DEFAULT_MALE,
    val purpose: String = CloudVoiceKeysStore.DEFAULT_PURPOSE,
    val tokensLeft: Int = -1,
    val playingPreviewId: String? = null
)

/** Écran « Clés des voix » : clé Gemini gratuite et compte Natiq (voix darija natives). */
class CloudVoiceKeysViewModel(application: Application) : AndroidViewModel(application) {
    private val store = CloudVoiceKeysStore(application.applicationContext)
    private val natiq = NatiqClient(application.applicationContext)
    private var player: MediaPlayer? = null

    private val _state = MutableStateFlow(
        CloudVoiceKeysState(
            geminiKey = store.geminiKey,
            natiqKey = store.natiqKey,
            femaleVoice = store.natiqFemaleVoice,
            maleVoice = store.natiqMaleVoice,
            purpose = store.natiqPurpose,
            tokensLeft = store.natiqTokensLeft
        )
    )
    val state: StateFlow<CloudVoiceKeysState> = _state.asStateFlow()

    init {
        if (store.hasNatiq) refreshNatiq()
    }

    fun onGeminiKeyChanged(value: String) = _state.update { it.copy(geminiKey = value.trim(), geminiStatus = null) }
    fun onNatiqKeyChanged(value: String) = _state.update { it.copy(natiqKey = value.trim(), natiqStatus = null) }

    fun saveAndCheckGemini() {
        val key = _state.value.geminiKey
        store.geminiKey = key
        if (key.isBlank()) {
            _state.update { it.copy(geminiStatus = "Clé Gemini retirée.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(checkingGemini = true, geminiStatus = null) }
            val status = try {
                val tts = GeminiDirectClient.checkKey(key)
                if (tts.isEmpty()) {
                    "Clé valide, mais Google ne propose aucun modèle de voix à cette clé."
                } else {
                    "Clé valide. Modèles de voix : ${tts.take(3).joinToString()}. Environ 10 voix gratuites par jour."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Vérification impossible."
            }
            _state.update { it.copy(checkingGemini = false, geminiStatus = status) }
        }
    }

    fun saveNatiq() {
        store.natiqKey = _state.value.natiqKey
        if (_state.value.natiqKey.isBlank()) {
            _state.update { it.copy(natiqStatus = "Clé Natiq retirée.", natiqVoices = emptyList()) }
            return
        }
        refreshNatiq()
    }

    fun refreshNatiq() {
        val key = store.natiqKey
        if (key.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(loadingNatiq = true, natiqStatus = null) }
            try {
                val voices = natiq.listVoices(key)
                val purposes = runCatching { natiq.listPurposes(key) }.getOrDefault(emptyList())
                val tokens = runCatching { natiq.account(key).tokensLeft }.getOrNull()
                if (tokens != null) store.natiqTokensLeft = tokens
                // Si les voix par défaut n'existent pas, on prend la première de chaque genre.
                val female = store.natiqFemaleVoice.takeIf { id -> voices.any { it.id == id } }
                    ?: voices.firstOrNull { it.isFemale && !it.requiresPaidAccount }?.id ?: store.natiqFemaleVoice
                val male = store.natiqMaleVoice.takeIf { id -> voices.any { it.id == id } }
                    ?: voices.firstOrNull { !it.isFemale && !it.requiresPaidAccount }?.id ?: store.natiqMaleVoice
                store.natiqFemaleVoice = female
                store.natiqMaleVoice = male
                _state.update {
                    it.copy(
                        loadingNatiq = false,
                        natiqVoices = voices,
                        natiqPurposes = purposes,
                        femaleVoice = female,
                        maleVoice = male,
                        tokensLeft = tokens ?: it.tokensLeft,
                        natiqStatus = "Compte Natiq relié : ${voices.size} voix darija" +
                            (tokens?.let { t -> ", $t jetons restants." } ?: ".")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loadingNatiq = false, natiqStatus = e.message ?: "Natiq ne répond pas.") }
            }
        }
    }

    fun selectFemaleVoice(id: String) {
        store.natiqFemaleVoice = id
        _state.update { it.copy(femaleVoice = id) }
    }

    fun selectMaleVoice(id: String) {
        store.natiqMaleVoice = id
        _state.update { it.copy(maleVoice = id) }
    }

    fun selectPurpose(id: String) {
        store.natiqPurpose = id
        _state.update { it.copy(purpose = id) }
    }

    /** Écoute l'extrait de présentation d'une voix (gratuit, fourni par Natiq). */
    fun togglePreview(voice: NatiqVoice) {
        val url = voice.previewUrl ?: return
        if (_state.value.playingPreviewId == voice.id) {
            stopPreview()
            return
        }
        stopPreview()
        val mp = MediaPlayer()
        player = mp
        _state.update { it.copy(playingPreviewId = voice.id) }
        runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
            )
            mp.setDataSource(url)
            mp.setOnPreparedListener { it.start() }
            mp.setOnCompletionListener { stopPreview() }
            mp.setOnErrorListener { _, _, _ ->
                stopPreview()
                _state.update { s -> s.copy(natiqStatus = "Extrait de ${voice.name} impossible à lire.") }
                true
            }
            mp.prepareAsync()
        }.onFailure { stopPreview() }
    }

    fun stopPreview() {
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
        _state.update { it.copy(playingPreviewId = null) }
    }

    override fun onCleared() {
        stopPreview()
        super.onCleared()
    }
}
