package com.example.data.voice

/**
 * Voix SawtDZ : toutes les voix gratuites de l'appli, pour les Reels (darija) et les leçons
 * NIBRAS (arabe standard d'école, français, anglais, avec la maîtresse et les enfants).
 *
 * Deux moteurs :
 *  - PC : le moteur « SawtDZ PC » sur l'ordinateur de la maison, piloté en Wi-Fi
 *    (darija KasbahTTS, arabe standard Habibi MSA, français/anglais Kokoro). Meilleure qualité.
 *  - Téléphone : le moteur vocal d'Android, hors ligne, sans rien installer.
 * Les voix d'enfants sont tirées d'une voix adulte (voix plus aiguë), jamais d'un enfant réel.
 */
enum class VoiceBackend(val id: String, val labelFr: String) {
    PC("pc", "PC SawtDZ (qualité HD)"),
    PHONE("phone", "Téléphone (hors ligne)");

    companion object {
        fun fromId(id: String?): VoiceBackend = entries.firstOrNull { it.id == id } ?: PC
    }
}

enum class LessonLanguage(
    val id: String,
    val labelFr: String,
    /** Langues Android essayées dans l'ordre, pour le moteur du téléphone. */
    val phoneLocales: List<String>,
    val rtl: Boolean
) {
    ARABIC("ar", "Arabe", listOf("ar-DZ", "ar-MA", "ar-TN", "ar-SA", "ar"), true),
    FRENCH("fr", "Français", listOf("fr-FR", "fr-DZ", "fr"), false),
    ENGLISH("en", "Anglais", listOf("en-GB", "en-US", "en"), false),
    DARIJA("darija", "Darija (Reels)", listOf("ar-DZ", "ar-MA", "ar"), true);

    companion object {
        fun fromId(id: String?): LessonLanguage = entries.firstOrNull { it.id == id } ?: ARABIC
    }
}

enum class VoiceRole(val id: String, val labelFr: String, val aliases: List<String>) {
    MAITRESSE("maitresse", "Maîtresse", listOf("maitresse", "maîtresse", "maitre", "maître", "prof", "teacher", "enseignante", "المعلمة", "المعلم")),
    AMINE("amine", "Amine (enfant)", listOf("amine", "amin", "أمين")),
    SALMA("salma", "Salma (enfant)", listOf("salma", "سلمى")),
    NARRATEUR("narrateur", "Narrateur", listOf("narrateur", "narrator", "voix", "nouri", "نوري", "الراوي"));

    companion object {
        fun fromId(id: String?): VoiceRole = entries.firstOrNull { it.id == id } ?: MAITRESSE

        /** Retrouve le rôle écrit au début d'une ligne de leçon (« maitresse | … »). */
        fun fromScriptName(raw: String): VoiceRole? {
            val clean = raw.trim().lowercase()
            return entries.firstOrNull { role -> role.aliases.any { it.lowercase() == clean } }
        }
    }
}

/** Réglage d'une voix (une langue + un rôle). */
data class RoleVoiceConfig(
    val backend: VoiceBackend = VoiceBackend.PC,
    /** Voix du PC : nom du fichier de référence (ex. nibras-maitresse.wav) ou kokoro:<id>. */
    val pcVoiceId: String = "",
    /** Modèle du PC : darija, alg, msa, fr ou en. */
    val pcModel: String = "msa",
    /** Vitesse de parole (1 = normale). */
    val speed: Float = 1.0f,
    /** Hauteur de la voix (1 = normale, 1,3 à 1,6 = voix d'enfant). */
    val pitch: Float = 1.0f,
    /** Mode rapide du PC : 2 fois plus vite, un peu moins naturel (arabe et darija). */
    val fast: Boolean = false
)

object SawtVoiceDefaults {
    /** Voix de référence livrées avec SawtDZ PC (dossier voix du PC). */
    const val PC_MAITRESSE = "nibras-maitresse.wav"
    const val PC_SALMA = "nibras-salma.wav"
    const val PC_AMINE = "nibras-amine.wav"
    /** Voix A (« BEAUTIZY Darija femme ») : présente dans SawtDZ PC ; les voix algerienne-N sont en option. */
    const val PC_DARIJA = "nibras-maitresse.wav"

    fun forRole(language: LessonLanguage, role: VoiceRole): RoleVoiceConfig = when (language) {
        LessonLanguage.ARABIC -> when (role) {
            VoiceRole.MAITRESSE, VoiceRole.NARRATEUR -> RoleVoiceConfig(VoiceBackend.PC, PC_MAITRESSE, "msa", 0.9f, 1.0f)
            VoiceRole.AMINE -> RoleVoiceConfig(VoiceBackend.PC, PC_AMINE, "msa", 1.0f, 1.0f)
            VoiceRole.SALMA -> RoleVoiceConfig(VoiceBackend.PC, PC_SALMA, "msa", 1.0f, 1.0f)
        }
        LessonLanguage.FRENCH -> when (role) {
            VoiceRole.MAITRESSE, VoiceRole.NARRATEUR -> RoleVoiceConfig(VoiceBackend.PC, "kokoro:ff_siwis", "fr", 0.95f, 1.0f)
            VoiceRole.AMINE -> RoleVoiceConfig(VoiceBackend.PC, "kokoro:ff_siwis", "fr", 1.05f, 1.35f)
            VoiceRole.SALMA -> RoleVoiceConfig(VoiceBackend.PC, "kokoro:ff_siwis", "fr", 1.05f, 1.5f)
        }
        LessonLanguage.ENGLISH -> when (role) {
            VoiceRole.MAITRESSE, VoiceRole.NARRATEUR -> RoleVoiceConfig(VoiceBackend.PC, "kokoro:bf_emma", "en", 0.95f, 1.0f)
            VoiceRole.AMINE -> RoleVoiceConfig(VoiceBackend.PC, "kokoro:am_michael", "en", 1.05f, 1.45f)
            VoiceRole.SALMA -> RoleVoiceConfig(VoiceBackend.PC, "kokoro:af_bella", "en", 1.05f, 1.4f)
        }
        LessonLanguage.DARIJA -> when (role) {
            VoiceRole.AMINE -> RoleVoiceConfig(VoiceBackend.PC, PC_AMINE, "darija", 1.0f, 1.0f)
            VoiceRole.SALMA -> RoleVoiceConfig(VoiceBackend.PC, PC_SALMA, "darija", 1.0f, 1.0f)
            else -> RoleVoiceConfig(VoiceBackend.PC, PC_DARIJA, "darija", 1.0f, 1.0f)
        }
    }

    /** Voix rapides du PC (EL-HARRACHI-Lite) : pas de voix de référence, 3 voix fixes. */
    const val PC_RAPIDE_FEMME = "dz:loubna"

    /** Change de modèle en gardant une voix qui va avec (voix fixe pour « rapide », voix de référence sinon). */
    fun withModel(config: RoleVoiceConfig, model: String, language: LessonLanguage, role: VoiceRole): RoleVoiceConfig {
        val rapideVoice = config.pcVoiceId.startsWith("dz:")
        val voice = when {
            model == "rapide" && !rapideVoice -> PC_RAPIDE_FEMME
            model != "rapide" && rapideVoice -> forRole(language, role).pcVoiceId.takeUnless { it.startsWith("dz:") }
                ?: PC_DARIJA
            else -> config.pcVoiceId
        }
        return config.copy(pcModel = model, pcVoiceId = voice)
    }

    /** Hauteur et vitesse du moteur du téléphone pour chaque rôle (voix d'enfant = plus aiguë). */
    fun phonePitch(role: VoiceRole, config: RoleVoiceConfig): Float = when (role) {
        VoiceRole.AMINE -> maxOf(config.pitch, 1.45f)
        VoiceRole.SALMA -> maxOf(config.pitch, 1.65f)
        else -> config.pitch
    }.coerceIn(0.5f, 2.0f)
}

/** Ce que le moteur du PC annonce (réponse de /sawt/v1/etat). */
data class PcVoiceInfo(
    val id: String,
    val name: String,
    val type: String,
    val languages: List<String>,
    val suggestedRole: String
)

data class PcModelInfo(val id: String, val name: String, val ready: Boolean, val language: String)

data class PcEngineState(
    val engineName: String,
    val version: String,
    val device: String,
    val busy: Boolean,
    val voices: List<PcVoiceInfo>,
    val models: List<PcModelInfo>
) {
    fun voicesFor(model: String): List<PcVoiceInfo> = when (model) {
        "fr", "en" -> voices.filter { it.type == "kokoro" }
        "rapide" -> voices.filter { it.type == "darija-rapide" }
        else -> voices.filter { it.type != "kokoro" && it.type != "darija-rapide" }
    }
}

sealed interface PcConnection {
    data object Unknown : PcConnection
    data object Checking : PcConnection
    data class Connected(val state: PcEngineState) : PcConnection
    data class Failed(val message: String) : PcConnection
}
