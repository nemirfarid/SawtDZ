package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlin.math.roundToInt

enum class HookPlatform(
    val id: String,
    val labelFr: String,
    val shortLabel: String,
    val aiDirective: String
) {
    TIKTOK(
        id = "tiktok",
        labelFr = "TikTok",
        shortLabel = "TikTok",
        aiDirective = "TikTok vertical video: rapid jump-cut energy, big bold center-top overlay text, scroll-stopping spoken punch, strong rewatch/comment bait."
    ),
    INSTAGRAM_REELS(
        id = "instagram",
        labelFr = "Instagram Reels",
        shortLabel = "Reels",
        aiDirective = "Instagram Reels: clean high-contrast hook, relatable Algerian lifestyle tone, save-worthy & share-worthy framing."
    ),
    YOUTUBE_SHORTS(
        id = "shorts",
        labelFr = "YouTube Shorts",
        shortLabel = "Shorts",
        aiDirective = "YouTube Shorts: unmistakable instant promise, crisp curiosity loop, crystal-clear topic framing inside 2 seconds."
    );

    companion object {
        fun fromId(id: String): HookPlatform = entries.firstOrNull { it.id == id } ?: TIKTOK
    }
}

enum class HookGoal(
    val id: String,
    val labelFr: String,
    val aiDirective: String
) {
    FOLLOWERS(
        id = "followers",
        labelFr = "Abonnés",
        aiDirective = "Maximize new followers by creating authority, recurring-series curiosity, and high perceived value."
    ),
    COMMENTS(
        id = "comments",
        labelFr = "Commentaires",
        aiDirective = "Spark immediate Algerian comments, friendly debate, or relatable reactions in the first 3 seconds."
    ),
    SALES_DM(
        id = "sales",
        labelFr = "Ventes / DM",
        aiDirective = "Drive product interest, price-value shock, scarcity, and DM/order intent (e.g., 58 wilayas delivery, bon plan DZ)."
    ),
    SHARES(
        id = "shares",
        labelFr = "Partages",
        aiDirective = "Make viewers instantly want to tag a friend or forward on WhatsApp/DM."
    )
}

enum class HookAngle(
    val id: String,
    val labelFr: String,
    val aiDirective: String
) {
    ALL(
        id = "all",
        labelFr = "Tous angles",
        aiDirective = "Diversify all 5 hooks across distinct psychological angles: Curiosity Gap, Bold Contrarian Claim, Common Mistake/Pain, Urgency/Direct Benefit, and Story Suspense."
    ),
    CURIOSITY(
        id = "curiosity",
        labelFr = "Curiosité",
        aiDirective = "Focus on irresistible open curiosity loops viewers must watch to resolve."
    ),
    SHOCK(
        id = "shock",
        labelFr = "Choc / Audace",
        aiDirective = "Focus on bold, surprising, or counter-intuitive openers that disrupt mindless scrolling."
    ),
    ERROR_PAIN(
        id = "error",
        labelFr = "Erreur DZ",
        aiDirective = "Focus on common mistakes, wasted money, or daily frustrations Algerians recognize immediately."
    ),
    PROMO_URGENCY(
        id = "promo",
        labelFr = "Promo / Offre",
        aiDirective = "Focus on high-converting commercial hooks, price shock, limited stock, or 58-wilaya offers."
    ),
    STORY_SUSPENSE(
        id = "story",
        labelFr = "Story / Suspense",
        aiDirective = "Drop viewers directly into the middle of a dramatic or unforgettable Algerian story."
    ),
    HUMOR_DZ(
        id = "humor",
        labelFr = "Humour DZ",
        aiDirective = "Use authentic everyday Algerian humor, punchy exaggeration, and relatable situations."
    )
}

object HookAssistantCatalog {
    val niches: List<String> = listOf(
        "E-commerce DZ",
        "Astuce / Tech",
        "Storytelling",
        "Humour DZ",
        "Cuisine DZ",
        "Beauté / Mode",
        "Motivation",
        "Éducation",
        "Immobilier / Auto",
        "Sport / Santé"
    )

    val quickRefinements: List<Pair<String, String>> = listOf(
        "Plus court" to "Raccourcis chaque hook visuel à 3 ou 4 mots maximum pour un impact instantané.",
        "Plus vendeur" to "Rends ces hooks beaucoup plus orientés vente, urgence et preuve sociale pour le marché algérien.",
        "Plus drôle DZ" to "Réécris avec une touche d'humour algérien naturel et très partageable.",
        "Plus provocant" to "Ose des hooks contre-intuitifs et audacieux qui déclenchent des commentaires.",
        "Plus d’abonnés" to "Optimise les hooks pour donner envie de s’abonner immédiatement à la page.",
        "Plus naturel" to "Utilise une daridja encore plus parlée de tous les jours, sans aucun mot formel."
    )
}

data class SmartViralHook(
    val id: String,
    val triggerLabel: String,
    val viralScore: Int,
    val estimatedReadSeconds: Double,
    val visualHeadlineAr: String,
    val spokenOpenerAr: String,
    val arabizi: String,
    val meaningFr: String,
    val visualCueFr: String,
    val whyItWorksFr: String,
    val ctaIdeaFr: String,
    val isSaved: Boolean = false
) {
    fun toViralHook(): ViralHook = ViralHook(
        id = id,
        triggerLabel = triggerLabel,
        headlineAr = visualHeadlineAr,
        subtitleFr = meaningFr,
        spokenOpenerAr = spokenOpenerAr
    )
}

data class HookChatTurn(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val hooks: List<SmartViralHook> = emptyList(),
    val strategyNoteFr: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class HookAssistantResponse(
    val strategyNoteFr: String,
    val hooks: List<SmartViralHook>
)

sealed interface HookAssistantPhase {
    data object Idle : HookAssistantPhase
    data class Generating(val statusMessage: String) : HookAssistantPhase
    data class Error(val message: String) : HookAssistantPhase
}

enum class ReelDuration(
    val seconds: Int,
    val labelFr: String,
    val wordRangeHint: String
) {
    SHORT_15(15, "15 s", "35 to 48 words"),
    MEDIUM_30(30, "30 s", "65 to 85 words"),
    LONG_45(45, "45 s", "95 to 125 words")
}

data class ReelFullScriptKit(
    val hookId: String,
    val durationSeconds: Int,
    val titleFr: String,
    val coverTextAr: String,
    val hookLineAr: String,
    val bodyScriptAr: String,
    val ctaLineAr: String,
    val fullScriptAr: String,
    val fullScriptArabizi: String,
    val captionFr: String,
    val hashtags: List<String>,
    val bestPostTimeFr: String
) {
    fun formattedPublicationText(): String = buildString {
        if (captionFr.isNotBlank()) appendLine(captionFr.trim())
        if (hashtags.isNotEmpty()) {
            appendLine()
            append(hashtags.joinToString(" ") { tag ->
                val cleaned = tag.trim().replace(" ", "")
                if (cleaned.startsWith("#")) cleaned else "#$cleaned"
            })
        }
    }.trim()

    fun formattedScriptText(): String = buildString {
        if (titleFr.isNotBlank()) appendLine("🎬 $titleFr (${durationSeconds}s)")
        appendLine()
        appendLine("🔥 Hook (0–3s) : $hookLineAr")
        if (bodyScriptAr.isNotBlank()) appendLine("📝 Corps : $bodyScriptAr")
        if (ctaLineAr.isNotBlank()) appendLine("✨ CTA : $ctaLineAr")
        if (fullScriptArabizi.isNotBlank()) {
            appendLine()
            append("Arabizi : $fullScriptArabizi")
        }
    }.trim()
}

data class ExpressPipelineState(
    val isRunning: Boolean = false,
    val stepIndex: Int = 0,
    val totalSteps: Int = 3,
    val stepLabel: String = "",
    val progress: Float = 0f,
    val errorMessage: String? = null
)

data class WeeklyReelPlanItem(
    val dayNumber: Int,
    val dayLabelFr: String,
    val angleLabel: String,
    val titleFr: String,
    val hookHeadlineAr: String,
    val spokenOpenerAr: String,
    val meaningFr: String,
    val ctaIdeaFr: String,
    val isCompleted: Boolean = false,
    val completedAtMs: Long = 0L
) {
    fun toSmartViralHook(): SmartViralHook = SmartViralHook(
        id = "week_day_${dayNumber}_${hookHeadlineAr.hashCode()}",
        triggerLabel = angleLabel,
        viralScore = (90 + (dayNumber % 6)).coerceAtMost(98),
        estimatedReadSeconds = HookPromptUtils.estimateReadSeconds(spokenOpenerAr.ifBlank { hookHeadlineAr }),
        visualHeadlineAr = hookHeadlineAr,
        spokenOpenerAr = spokenOpenerAr.ifBlank { hookHeadlineAr },
        arabizi = "",
        meaningFr = meaningFr,
        visualCueFr = "Jour $dayNumber · $titleFr",
        whyItWorksFr = "Variété éditoriale conçue pour garder vos abonnés actifs toute la semaine.",
        ctaIdeaFr = ctaIdeaFr
    )
}

@Entity(tableName = "saved_hooks")
data class SavedHookEntity(
    @PrimaryKey val id: String,
    val triggerLabel: String,
    val viralScore: Int,
    val estimatedReadSeconds: Double,
    val visualHeadlineAr: String,
    val spokenOpenerAr: String,
    val arabizi: String,
    val meaningFr: String,
    val visualCueFr: String,
    val whyItWorksFr: String,
    val ctaIdeaFr: String,
    val topic: String,
    val platformId: String,
    val dialectId: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toSmartViralHook(): SmartViralHook = SmartViralHook(
        id = id,
        triggerLabel = triggerLabel,
        viralScore = viralScore,
        estimatedReadSeconds = estimatedReadSeconds,
        visualHeadlineAr = visualHeadlineAr,
        spokenOpenerAr = spokenOpenerAr,
        arabizi = arabizi,
        meaningFr = meaningFr,
        visualCueFr = visualCueFr,
        whyItWorksFr = whyItWorksFr,
        ctaIdeaFr = ctaIdeaFr,
        isSaved = true
    )

    companion object {
        fun fromSmartHook(
            hook: SmartViralHook,
            topic: String,
            platform: HookPlatform,
            dialect: DialectRegion
        ): SavedHookEntity = SavedHookEntity(
            id = hook.id,
            triggerLabel = hook.triggerLabel,
            viralScore = hook.viralScore.coerceIn(1, 100),
            estimatedReadSeconds = hook.estimatedReadSeconds,
            visualHeadlineAr = hook.visualHeadlineAr,
            spokenOpenerAr = hook.spokenOpenerAr,
            arabizi = hook.arabizi,
            meaningFr = hook.meaningFr,
            visualCueFr = hook.visualCueFr,
            whyItWorksFr = hook.whyItWorksFr,
            ctaIdeaFr = hook.ctaIdeaFr,
            topic = topic,
            platformId = platform.id,
            dialectId = dialect.id
        )
    }
}

object HookPromptUtils {
    /**
     * Estimates spoken duration in seconds for punchy Algerian Reels cadence (~3.2 words/sec).
     */
    fun estimateReadSeconds(spokenText: String): Double {
        val cleaned = spokenText
            .replace(Regex("\\[[^\\]]*]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return 0.0
        val words = cleaned.split(" ").count { it.isNotBlank() }
        val raw = (words / 3.2).coerceIn(0.8, 5.0)
        return (raw * 10.0).roundToInt() / 10.0
    }

    fun formatCopyText(hook: SmartViralHook): String = buildString {
        appendLine("🎯 Hook visuel (0–3s) : ${hook.visualHeadlineAr}")
        if (hook.spokenOpenerAr.isNotBlank()) {
            appendLine("🎙️ Voix-off daridja : ${hook.spokenOpenerAr}")
        }
        if (hook.arabizi.isNotBlank()) {
            appendLine("🔤 Arabizi : ${hook.arabizi}")
        }
        if (hook.meaningFr.isNotBlank()) {
            appendLine("🇫🇷 Sens : ${hook.meaningFr}")
        }
        if (hook.visualCueFr.isNotBlank()) {
            appendLine("🎬 Plan / montage : ${hook.visualCueFr}")
        }
        if (hook.ctaIdeaFr.isNotBlank()) {
            append("✨ CTA fin : ${hook.ctaIdeaFr}")
        }
    }.trim()
}
