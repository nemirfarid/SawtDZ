package com.example.ui.state

import com.example.data.model.AudioClipEntity
import com.example.data.model.DarijaCatalog
import com.example.data.model.DarijaVoice
import com.example.data.model.DialectRegion
import com.example.data.model.SpeechTone

enum class AppTab {
    STUDIO,
    LIBRARY
}

sealed interface StudioPhase {
    data object Idle : StudioPhase
    data object Adapting : StudioPhase
    data object Synthesizing : StudioPhase
    data class Error(val message: String) : StudioPhase
}

data class SawtDzUiState(
    val activeTab: AppTab = AppTab.STUDIO,
    val sourceText: String = "",
    val clipTitle: String = "",
    val darijaArabic: String = "",
    val darijaArabizi: String = "",
    val selectedVoice: DarijaVoice = DarijaCatalog.voices.first(),
    val selectedDialect: DialectRegion = DialectRegion.ALGIERS,
    val selectedTone: SpeechTone = SpeechTone.NATURAL,
    val phase: StudioPhase = StudioPhase.Idle,
    val lastGeneratedClip: AudioClipEntity? = null,
    val clips: List<AudioClipEntity> = emptyList(),
    val searchQuery: String = "",
    val filterDialectId: String? = null,
    val showVoiceSheet: Boolean = false,
    val darkModeOverride: Boolean? = null,
    val toastMessage: String? = null
)
