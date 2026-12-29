package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class VoiceGender(val labelFr: String) {
    FEMALE("Femme"),
    MALE("Homme")
}

data class DarijaVoice(
    val id: String,
    val prebuiltVoiceName: String,
    val displayName: String,
    val arabicName: String,
    val gender: VoiceGender,
    val styleTag: String,
    val description: String
)

enum class DialectRegion(
    val id: String,
    val labelFr: String,
    val arabicLabel: String,
    val instructionHint: String
) {
    ALGIERS(
        id = "algiers",
        labelFr = "Algérois",
        arabicLabel = "الوسط (الجزائر)",
        instructionHint = "Algerian Darija from Algiers / Center (e.g., wach rak, bezaf, sahit, drwk, khoya/khti, labas, kach ma kayen)."
    ),
    ORAN(
        id = "oran",
        labelFr = "Oranais",
        arabicLabel = "الغرب (وهران)",
        instructionHint = "Western Algerian Darija from Oran / Wahran (e.g., ki rak, ghaaya, bezzaf, saha, nta/nti, rani, kima haka, darwek)."
    ),
    CONSTANTINE(
        id = "constantine",
        labelFr = "Constantinois",
        arabicLabel = "الشرق (قسنطينة)",
        instructionHint = "Eastern Algerian Darija from Constantine / Annaba (e.g., wachbik, labas, rahi, bezaf, sahit, dhorka, mlih)."
    ),
    STANDARD_DZ(
        id = "standard_dz",
        labelFr = "DZ Universel",
        arabicLabel = "دارجة عامة",
        instructionHint = "Widely understood, natural Algerian Darija understandable across all wilayas of Algeria."
    );

    companion object {
        fun fromId(id: String): DialectRegion = entries.firstOrNull { it.id == id } ?: ALGIERS
    }
}

enum class SpeechTone(
    val id: String,
    val labelFr: String,
    val deliveryDirective: String
) {
    NATURAL(
        id = "natural",
        labelFr = "Naturel",
        deliveryDirective = "Speak naturally, authentically, at a conversational Algerian cadence."
    ),
    WARM(
        id = "warm",
        labelFr = "Chaleureux",
        deliveryDirective = "Speak warmly, smilingly, and welcomingly, like greeting a close friend."
    ),
    ENERGETIC(
        id = "energetic",
        labelFr = "Dynamique",
        deliveryDirective = "Speak energetically and enthusiastically, suitable for social media reels and ads."
    ),
    PODCAST(
        id = "podcast",
        labelFr = "Professionnel",
        deliveryDirective = "Speak clearly, smoothly, and confidently with studio broadcast pacing and crisp pauses."
    ),
    CALM(
        id = "calm",
        labelFr = "Calme",
        deliveryDirective = "Speak softly, calmly, and gently with relaxed pauses."
    );

    companion object {
        fun fromId(id: String): SpeechTone = entries.firstOrNull { it.id == id } ?: NATURAL
    }
}

data class StudioPreset(
    val id: String,
    val label: String,
    val sourceText: String,
    val dialect: DialectRegion,
    val tone: SpeechTone
)

object DarijaCatalog {
    val voices: List<DarijaVoice> = listOf(
        DarijaVoice(
            id = "amira",
            prebuiltVoiceName = "Kore",
            displayName = "Amira",
            arabicName = "أميرة",
            gender = VoiceGender.FEMALE,
            styleTag = "Claire & Studio",
            description = "Voix posée et moderne, idéale pour podcasts et tutoriels."
        ),
        DarijaVoice(
            id = "yasmine",
            prebuiltVoiceName = "Aoede",
            displayName = "Yasmine",
            arabicName = "ياسمين",
            gender = VoiceGender.FEMALE,
            styleTag = "Chaleureuse",
            description = "Timbre doux et naturel pour les messages et récits."
        ),
        DarijaVoice(
            id = "lina",
            prebuiltVoiceName = "Leda",
            displayName = "Lina",
            arabicName = "لينة",
            gender = VoiceGender.FEMALE,
            styleTag = "Jeune & Vive",
            description = "Énergique et souriante, parfaite pour Reels et TikTok."
        ),
        DarijaVoice(
            id = "karim",
            prebuiltVoiceName = "Charon",
            displayName = "Karim",
            arabicName = "كريم",
            gender = VoiceGender.MALE,
            styleTag = "Grave & Pro",
            description = "Voix radio chaleureuse pour narration et voix-off."
        ),
        DarijaVoice(
            id = "amine",
            prebuiltVoiceName = "Puck",
            displayName = "Amine",
            arabicName = "أمين",
            gender = VoiceGender.MALE,
            styleTag = "Dynamique",
            description = "Rythmée et spontanée pour les annonces et dialogues."
        ),
        DarijaVoice(
            id = "ryad",
            prebuiltVoiceName = "Orus",
            displayName = "Ryad",
            arabicName = "رياض",
            gender = VoiceGender.MALE,
            styleTag = "Posé",
            description = "Ton calme et rassurant pour les explications et stories."
        )
    )

    fun voiceById(id: String): DarijaVoice = voices.firstOrNull { it.id == id } ?: voices.first()

    val presets: List<StudioPreset> = listOf(
        StudioPreset(
            id = "reel_hook",
            label = "Hook Reel",
            sourceText = "Arrête tout et écoute bien ça ! Je vais te partager une astuce algérienne qui va vraiment te changer la vie aujourd'hui.",
            dialect = DialectRegion.ALGIERS,
            tone = SpeechTone.ENERGETIC
        ),
        StudioPreset(
            id = "promo",
            label = "Pub Boutique",
            sourceText = "Bonne nouvelle pour vous ! Profitez de moins trente pour cent sur toute la collection cette semaine, livraison disponible dans 58 wilayas.",
            dialect = DialectRegion.STANDARD_DZ,
            tone = SpeechTone.ENERGETIC
        ),
        StudioPreset(
            id = "story_dz",
            label = "Story DZ",
            sourceText = "Tu ne vas pas croire ce qui m'est arrivé hier matin à Alger… Reste jusqu'à la fin de la vidéo pour comprendre.",
            dialect = DialectRegion.ALGIERS,
            tone = SpeechTone.WARM
        ),
        StudioPreset(
            id = "oran_hello",
            label = "Salut Oranais",
            sourceText = "Salut mon ami, comment vas-tu ? Ça fait longtemps ! On se voit demain autour d'un bon café ?",
            dialect = DialectRegion.ORAN,
            tone = SpeechTone.NATURAL
        ),
        StudioPreset(
            id = "cta_follow",
            label = "Appel à l’action",
            sourceText = "Si cette vidéo t'a plu, abonne-toi, laisse un petit cœur et dis-moi en commentaire ce que tu veux voir prochainement.",
            dialect = DialectRegion.CONSTANTINE,
            tone = SpeechTone.PODCAST
        )
    )

    val expressiveTags: List<Pair<String, String>> = listOf(
        "Pause courte" to " … ",
        "Accent chaleureux" to " [warmly] ",
        "Ton dynamique" to " [excitedly] ",
        "Souriant" to " [smiling] ",
        "Voix posée" to " [calmly] "
    )
}

enum class ClipCategory(val id: String, val labelFr: String) {
    REELS("reels", "Reels & TikTok"),
    PROMO("promo", "Pub & Promo"),
    STORY("story", "Storytelling"),
    MESSAGE("message", "Messages"),
    PODCAST("podcast", "Podcast"),
    LESSONS("lecons", "Leçons"),
    GENERAL("general", "Général");

    companion object {
        fun fromId(id: String): ClipCategory = entries.firstOrNull { it.id == id } ?: REELS
    }
}

enum class DeliveryPace(
    val id: String,
    val labelFr: String,
    val ttsDirective: String,
    val localRateMultiplier: Float
) {
    RELAXED("relaxed", "Posé", "Unrush the delivery slightly with clear breathing pauses.", 0.90f),
    NORMAL("normal", "Naturel", "Deliver at an authentic, natural Algerian conversational pace.", 1.0f),
    FAST_REEL("fast_reel", "Reel vif", "Keep the pacing punchy, tight, and engaging for short-form Reels/TikTok voiceovers with minimal dead air.", 1.14f);

    companion object {
        fun fromId(id: String): DeliveryPace = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val labelFr: String
) {
    M4A("m4a", "audio/mp4", "M4A compact"),
    WAV("wav", "audio/wav", "WAV studio")
}

enum class ClipSourceKind(val id: String, val labelFr: String) {
    AI_TTS("ai_tts", "IA"),
    LOCAL_TTS("local_tts", "Hors-ligne"),
    PC_TTS("pc_tts", "PC SawtDZ"),
    MIC_RECORDING("mic_recording", "Vocal");

    companion object {
        fun fromId(id: String): ClipSourceKind = entries.firstOrNull { it.id == id } ?: AI_TTS
    }
}

enum class VoiceEngineMode(val id: String, val labelFr: String) {
    AI_CLOUD("ai_cloud", "Studio IA"),
    NATIQ("natiq", "Darija pro"),
    PC_SAWT("pc_sawt", "PC"),
    LOCAL_DEVICE("local_device", "Hors-ligne")
}

enum class VocalEffect(
    val id: String,
    val labelFr: String,
    val description: String,
    val speedFactor: Float
) {
    NORMAL("normal", "Naturel", "Voix originale fidèle", 1.0f),
    DEEP_RADIO("deep_radio", "Radio grave", "Timbre plus profond & posé", 0.86f),
    DYNAMIC("dynamic", "Dynamique", "Rythme vif pour Reels", 1.12f),
    BRIGHT("bright", "Aigu / Fun", "Voix légère et enjouée", 1.24f)
}

@Entity(tableName = "audio_clips")
data class AudioClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val sourceText: String,
    val darijaArabic: String,
    val darijaArabizi: String,
    val voiceId: String,
    val dialectId: String,
    val toneId: String,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val sampleRateHz: Int,
    val waveformCsv: String,
    val sourceKind: String = ClipSourceKind.AI_TTS.id,
    val isFavorite: Boolean = false,
    val category: String = ClipCategory.REELS.id,
    val createdAt: Long = System.currentTimeMillis()
)
