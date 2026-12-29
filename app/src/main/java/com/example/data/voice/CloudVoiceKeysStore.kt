package com.example.data.voice

import android.content.Context

/**
 * Clés des moteurs de voix en ligne, gardées seulement sur le téléphone (jamais dans le code ni sur GitHub).
 *
 * - Gemini : clé gratuite créée sur Google AI Studio. Elle fait marcher le Studio IA sans Firebase.
 * - Natiq Studio : voix darija algériennes natives (100 jetons offerts à l'inscription, puis packs en dinars).
 */
class CloudVoiceKeysStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sawt_cles_voix", Context.MODE_PRIVATE)

    var geminiKey: String
        get() = prefs.getString("gemini_key", "").orEmpty()
        set(value) = prefs.edit().putString("gemini_key", value.trim()).apply()

    var natiqKey: String
        get() = prefs.getString("natiq_key", "").orEmpty()
        set(value) = prefs.edit().putString("natiq_key", value.trim()).apply()

    /** Voix Natiq utilisée quand la voix choisie dans SawtDZ est une voix de femme. */
    var natiqFemaleVoice: String
        get() = prefs.getString("natiq_voice_f", DEFAULT_FEMALE).orEmpty().ifBlank { DEFAULT_FEMALE }
        set(value) = prefs.edit().putString("natiq_voice_f", value.trim()).apply()

    /** Voix Natiq utilisée quand la voix choisie dans SawtDZ est une voix d'homme. */
    var natiqMaleVoice: String
        get() = prefs.getString("natiq_voice_m", DEFAULT_MALE).orEmpty().ifBlank { DEFAULT_MALE }
        set(value) = prefs.edit().putString("natiq_voice_m", value.trim()).apply()

    /** Façon de jouer le texte : pub, reel, histoire… (liste donnée par Natiq). */
    var natiqPurpose: String
        get() = prefs.getString("natiq_purpose", DEFAULT_PURPOSE).orEmpty().ifBlank { DEFAULT_PURPOSE }
        set(value) = prefs.edit().putString("natiq_purpose", value.trim()).apply()

    /** Derniers jetons Natiq restants connus (-1 = inconnu). */
    var natiqTokensLeft: Int
        get() = prefs.getInt("natiq_tokens_left", -1)
        set(value) = prefs.edit().putInt("natiq_tokens_left", value).apply()

    val hasGemini: Boolean get() = geminiKey.isNotBlank()
    val hasNatiq: Boolean get() = natiqKey.isNotBlank()

    companion object {
        const val DEFAULT_FEMALE = "salma"
        const val DEFAULT_MALE = "anis"
        const val DEFAULT_PURPOSE = "social_reel"
    }
}
