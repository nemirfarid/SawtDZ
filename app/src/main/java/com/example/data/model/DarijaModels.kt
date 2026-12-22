package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class VoiceGender(val labelFr: String) {
    FEMALE("Féminine"),
    MALE("Masculine")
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
        labelFr = "Podcast / Pro",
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
            id = "welcome",
            label = "Bienvenue",
            sourceText = "Salut tout le monde ! Bienvenue dans notre nouvelle chaîne. Aujourd'hui on va parler d'un sujet très intéressant.",
            dialect = DialectRegion.ALGIERS,
            tone = SpeechTone.WARM
        ),
        StudioPreset(
            id = "promo",
            label = "Promo Boutique",
            sourceText = "Bonne nouvelle pour vous ! Profitez de moins trente pour cent sur toute la collection cette semaine, livraison disponible dans 58 wilayas.",
            dialect = DialectRegion.STANDARD_DZ,
            tone = SpeechTone.ENERGETIC
        ),
        StudioPreset(
            id = "oran_hello",
            label = "Salut Oranais",
            sourceText = "Salut mon ami, comment vas-tu ? Ça fait longtemps ! On se voit demain autour d'un bon café ?",
            dialect = DialectRegion.ORAN,
            tone = SpeechTone.NATURAL
        ),
        StudioPreset(
            id = "podcast_intro",
            label = "Intro Podcast",
            sourceText = "Bonsoir et bienvenue dans un nouvel épisode. Installez-vous confortablement, on commence tout de suite.",
            dialect = DialectRegion.CONSTANTINE,
            tone = SpeechTone.PODCAST
        )
    )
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
    val createdAt: Long = System.currentTimeMillis()
)
