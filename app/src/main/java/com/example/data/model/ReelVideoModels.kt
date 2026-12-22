package com.example.data.model

import androidx.compose.ui.graphics.Color

enum class ReelAspectRatio(
    val id: String,
    val labelFr: String,
    val shortLabel: String,
    val width: Int,
    val height: Int
) {
    VERTICAL_9_16(
        id = "9x16",
        labelFr = "Reel 9:16",
        shortLabel = "9:16",
        width = 720,
        height = 1280
    ),
    PORTRAIT_4_5(
        id = "4x5",
        labelFr = "Feed 4:5",
        shortLabel = "4:5",
        width = 720,
        height = 896
    ),
    SQUARE_1_1(
        id = "1x1",
        labelFr = "Carré 1:1",
        shortLabel = "1:1",
        width = 720,
        height = 720
    )
}

enum class CaptionPosition(val id: String, val labelFr: String) {
    TOP("top", "Haut"),
    CENTER("center", "Centre"),
    BOTTOM("bottom", "Bas")
}

data class SavedVideoItem(
    val filePath: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val lastModifiedMs: Long,
    val aspectRatio: ReelAspectRatio
)

enum class ReelVisualTheme(
    val id: String,
    val labelFr: String,
    val bgTopArgb: Int,
    val bgMidArgb: Int,
    val bgBottomArgb: Int,
    val accentArgb: Int,
    val secondaryAccentArgb: Int,
    val textArgb: Int,
    val mutedTextArgb: Int,
    val cardOverlayArgb: Int
) {
    ALGER_NUIT(
        id = "alger_nuit",
        labelFr = "Alger Nuit",
        bgTopArgb = 0xFF0A1619.toInt(),
        bgMidArgb = 0xFF142D33.toInt(),
        bgBottomArgb = 0xFF1E3F45.toInt(),
        accentArgb = 0xFFF26D5B.toInt(),
        secondaryAccentArgb = 0xFFE8B86D.toInt(),
        textArgb = 0xFFFFFFFF.toInt(),
        mutedTextArgb = 0xFFC7DDE0.toInt(),
        cardOverlayArgb = 0x660D1E22.toInt()
    ),
    CASBAH_TERRACOTTA(
        id = "casbah",
        labelFr = "Casbah",
        bgTopArgb = 0xFF281210.toInt(),
        bgMidArgb = 0xFF5C261E.toInt(),
        bgBottomArgb = 0xFF8C3E2D.toInt(),
        accentArgb = 0xFFF3C98B.toInt(),
        secondaryAccentArgb = 0xFFFF9B71.toInt(),
        textArgb = 0xFFFFF8F0.toInt(),
        mutedTextArgb = 0xFFF2D7C7.toInt(),
        cardOverlayArgb = 0x66220E0C.toInt()
    ),
    SAHARA_DORE(
        id = "sahara",
        labelFr = "Sahara Doré",
        bgTopArgb = 0xFF1B140C.toInt(),
        bgMidArgb = 0xFF3E2D17.toInt(),
        bgBottomArgb = 0xFF634620.toInt(),
        accentArgb = 0xFFF2C14E.toInt(),
        secondaryAccentArgb = 0xFF7FD1B9.toInt(),
        textArgb = 0xFFFFF9EC.toInt(),
        mutedTextArgb = 0xFFE6D5B8.toInt(),
        cardOverlayArgb = 0x66181108.toInt()
    ),
    ORAN_AZUR(
        id = "oran_azur",
        labelFr = "Oran Azur",
        bgTopArgb = 0xFF091524.toInt(),
        bgMidArgb = 0xFF10304F.toInt(),
        bgBottomArgb = 0xFF1A4F7A.toInt(),
        accentArgb = 0xFF5BC0EB.toInt(),
        secondaryAccentArgb = 0xFFFFD166.toInt(),
        textArgb = 0xFFF2F8FF.toInt(),
        mutedTextArgb = 0xFFBDD6EE.toInt(),
        cardOverlayArgb = 0x66081422.toInt()
    );

    val bgTopColor: Color get() = Color(bgTopArgb)
    val bgMidColor: Color get() = Color(bgMidArgb)
    val bgBottomColor: Color get() = Color(bgBottomArgb)
    val accentColor: Color get() = Color(accentArgb)
    val secondaryAccentColor: Color get() = Color(secondaryAccentArgb)
    val textColor: Color get() = Color(textArgb)
    val mutedTextColor: Color get() = Color(mutedTextArgb)
    val cardOverlayColor: Color get() = Color(cardOverlayArgb)
}

data class ReelVideoOptions(
    val aspectRatio: ReelAspectRatio = ReelAspectRatio.VERTICAL_9_16,
    val theme: ReelVisualTheme = ReelVisualTheme.ALGER_NUIT,
    val hookHeadline: String = "",
    val hookTriggerLabel: String = "",
    val hookDurationMs: Long = 3_000L,
    val showHookAlwaysSmall: Boolean = true,
    val showFollowCta: Boolean = true,
    val followCtaText: String = "تابعني للمزيد ✨",
    val subtitleText: String = "",
    val secondaryText: String = "",
    val showArabicSubtitle: Boolean = true,
    val showSecondarySubtitle: Boolean = true,
    val karaokeSubtitles: Boolean = true,
    val showWaveform: Boolean = true,
    val hookSfx: com.example.data.audio.HookSfxType = com.example.data.audio.HookSfxType.WHOOSH,
    val ambientBed: com.example.data.audio.AmbientBedStyle = com.example.data.audio.AmbientBedStyle.NONE,
    val ambientVolume: Float = 0.14f,
    val captionPosition: CaptionPosition = CaptionPosition.BOTTOM,
    val handleText: String = "",
    val backgroundImageUri: String? = null,
    val backgroundImageUris: List<String> = emptyList()
) {
    /**
     * Returns up to 6 background photo URIs, seamlessly preserving legacy single-photo options.
     */
    fun resolvedBackgroundUris(): List<String> {
        val multi = backgroundImageUris.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return if (multi.isNotEmpty()) {
            multi.take(MAX_SLIDESHOW_PHOTOS)
        } else {
            listOfNotNull(backgroundImageUri?.trim()?.takeIf { it.isNotEmpty() })
        }
    }

    companion object {
        const val MAX_SLIDESHOW_PHOTOS = 6
    }
}

data class KenBurnsTransform(
    val scale: Float,
    val panXFraction: Float,
    val panYFraction: Float
)

data class SlideFrameState(
    val currentIndex: Int,
    val nextIndex: Int,
    val blendAlpha: Float,
    val slideProgress: Float
)

object SlideshowMath {
    /**
     * Computes active slide index, crossfade alpha, and local Ken Burns progress (0..1)
     * across [slideCount] photos over normalized video [progress] (0..1).
     */
    fun slideStateAt(
        slideCount: Int,
        progress: Float,
        crossfadeFractionOfSlide: Float = 0.14f
    ): SlideFrameState {
        if (slideCount <= 1) {
            return SlideFrameState(
                currentIndex = 0,
                nextIndex = 0,
                blendAlpha = 0f,
                slideProgress = progress.coerceIn(0f, 1f)
            )
        }
        val clamped = progress.coerceIn(0f, 0.9999f)
        val scaled = clamped * slideCount
        val idx = scaled.toInt().coerceIn(0, slideCount - 1)
        val local = (scaled - idx).coerceIn(0f, 1f)
        val fadeStart = (1f - crossfadeFractionOfSlide.coerceIn(0.04f, 0.35f))
        val blend = if (idx < slideCount - 1 && local >= fadeStart) {
            ((local - fadeStart) / (1f - fadeStart)).coerceIn(0f, 1f)
        } else {
            0f
        }
        return SlideFrameState(
            currentIndex = idx,
            nextIndex = (idx + 1).coerceAtMost(slideCount - 1),
            blendAlpha = blend,
            slideProgress = local
        )
    }

    /**
     * Generates smooth alternating zoom-in / zoom-out & pan motion for cinematic Ken Burns slides.
     * Zoom stays in [1.02f, 1.14f] so photos never reveal black borders.
     */
    fun kenBurnsTransform(slideIndex: Int, slideProgress: Float): KenBurnsTransform {
        val t = slideProgress.coerceIn(0f, 1f)
        // Smoothstep easing for natural camera deceleration
        val eased = t * t * (3f - 2f * t)
        val zoomIn = (slideIndex % 2 == 0)
        val scale = if (zoomIn) {
            1.02f + 0.11f * eased
        } else {
            1.13f - 0.11f * eased
        }
        val panSign = if ((slideIndex / 2) % 2 == 0) 1f else -1f
        val panX = (eased - 0.5f) * 0.045f * panSign
        val panY = (0.5f - eased) * 0.032f * (if (zoomIn) 1f else -1f)
        return KenBurnsTransform(
            scale = scale,
            panXFraction = panX,
            panYFraction = panY
        )
    }
}

data class ViralHook(
    val id: String,
    val triggerLabel: String,
    val headlineAr: String,
    val subtitleFr: String,
    val spokenOpenerAr: String = ""
)

object ViralHookLibrary {
    private val promoHooks = listOf(
        ViralHook("promo_1", "Choc Prix", "سومة تكسر السوق اليوم!", "Un prix qui casse le marché aujourd’hui !"),
        ViralHook("promo_2", "Urgence", "حبّس! العرض يسالي قريب", "Stop ! L’offre se termine très vite"),
        ViralHook("promo_3", "58 Wilayas", "أحسن أوفر فـ 58 ولاية!", "La meilleure offre dans les 58 wilayas !"),
        ViralHook("promo_4", "Bon plan", "ما تراطيش هاد لافير!", "Ne rate surtout pas ce bon plan !")
    )

    private val storyHooks = listOf(
        ViralHook("story_1", "Suspense", "ما راحش تآمن واش صرالي!", "Tu ne vas pas croire ce qui m’est arrivé !"),
        ViralHook("story_2", "Histoire DZ", "قصة صرات بالصح فـ الدزاير…", "Une histoire vraie arrivée en Algérie…"),
        ViralHook("story_3", "Leçon", "الغلطة لي خلاتني نتعلم…", "L’erreur qui m’a tout appris…"),
        ViralHook("story_4", "Rétention", "كمّل للخر باش تفهم كلش", "Reste jusqu’à la fin pour tout comprendre")
    )

    private val curiosityHooks = listOf(
        ViralHook("cur_1", "Stop-Scroll", "حبّس كلش وشوف هادي!", "Arrête tout et regarde ça !"),
        ViralHook("cur_2", "Secret", "سر ما يقولوهولكش كامل!", "Un secret que personne ne te dit !"),
        ViralHook("cur_3", "Astuce DZ", "حيلة جزائرية تبدّلك حياتك", "Une astuce algérienne qui change tout"),
        ViralHook("cur_4", "Erreur", "بزاف ناس يغلطو فـ هاد الشي!", "Beaucoup font cette erreur sans le savoir !")
    )

    private val podcastHooks = listOf(
        ViralHook("pod_1", "Vérité", "حقيقة لازم تسمعها اليوم", "Une vérité que tu dois entendre aujourd’hui"),
        ViralHook("pod_2", "Déclaration", "كلام مهم ليك أنت بالذات", "Un message important juste pour toi"),
        ViralHook("pod_3", "Réflexion", "علاش 90% يفشلو فـ هادي؟", "Pourquoi 90% échouent là-dessus ?"),
        ViralHook("pod_4", "Focus", "اسمع هاد النصيحة مليح!", "Écoute bien ce conseil !")
    )

    private val messageHooks = listOf(
        ViralHook("msg_1", "Direct", "عندي ليك خبر شباب بزاف!", "J’ai une super nouvelle pour toi !"),
        ViralHook("msg_2", "Chaleureux", "رسالة من القلب ليك خويا/أختي", "Un message du cœur pour toi"),
        ViralHook("msg_3", "Attention", "حاجّة مهمة لازم تعرفها", "Quelque chose d’important à savoir")
    )

    /**
     * Instantly picks the strongest contextual 3-second hooks for any clip
     * using category + keyword analysis across Arabic, French, and Arabizi.
     */
    fun suggestFor(clip: AudioClipEntity): List<ViralHook> {
        val haystack = "${clip.title} ${clip.sourceText} ${clip.darijaArabic} ${clip.darijaArabizi}".lowercase()
        val category = ClipCategory.fromId(clip.category)

        val isPromo = listOf("prix", "promo", "solde", "livraison", "wilaya", "boutique", "offre", "réduction", "تخفيض", "سومة", "برومو", "توصيل", "عرض", "%")
            .any { it in haystack }
        val isStory = listOf("arrivé", "hier", "histoire", "matin", "croire", "raconte", "صرالي", "قصة", "البارح", "حكاية")
            .any { it in haystack }
        val isMistakeOrSecret = listOf("secret", "astuce", "erreur", "jamais", "arrête", "سر", "حيلة", "غلط", "خطأ", "أستيس", "نصيحة")
            .any { it in haystack }
        val isPodcast = listOf("podcast", "vérité", "succès", "vie", "réussir", "conseil", "حقيقة", "نجاح", "حياة")
            .any { it in haystack }

        return when {
            isPromo || category == ClipCategory.PROMO -> promoHooks + curiosityHooks.take(2)
            isStory || category == ClipCategory.STORY -> storyHooks + curiosityHooks.take(2)
            isMistakeOrSecret -> curiosityHooks + storyHooks.take(2)
            isPodcast || category == ClipCategory.PODCAST -> podcastHooks + curiosityHooks.take(2)
            category == ClipCategory.MESSAGE -> messageHooks + curiosityHooks.take(2)
            else -> curiosityHooks + promoHooks.take(1) + storyHooks.take(1)
        }.distinctBy { it.id }
    }

    /**
     * Returns the single best default hook for a clip so no Reel is ever exported without one.
     */
    fun defaultHookFor(clip: AudioClipEntity): ViralHook = suggestFor(clip).first()
}

data class SubtitleSegment(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

object ReelSubtitleEngine {
    /**
     * Splits voiceover text into balanced short caption chunks synchronized
     * across the clip duration so Reels/TikTok viewers can follow effortlessly.
     */
    fun buildSegments(
        rawText: String,
        durationMs: Long,
        maxWordsPerChunk: Int = 6
    ): List<SubtitleSegment> {
        val cleaned = rawText
            .replace(Regex("\\[[^\\]]*]"), " ") // strip expressive tags like [warmly], [smiling]
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty() || durationMs <= 0L) return emptyList()

        // Prefer natural clause breaks first
        val clauses = cleaned
            .split(Regex("(?<=[.!?…،؛])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val chunks = mutableListOf<String>()
        for (clause in clauses) {
            val words = clause.split(" ").filter { it.isNotBlank() }
            if (words.size <= maxWordsPerChunk) {
                chunks.add(clause)
            } else {
                var i = 0
                while (i < words.size) {
                    val remaining = words.size - i
                    val takeCount = if (remaining in (maxWordsPerChunk + 1)..(maxWordsPerChunk + 2)) {
                        (remaining + 1) / 2
                    } else {
                        minOf(maxWordsPerChunk, remaining)
                    }
                    chunks.add(words.subList(i, i + takeCount).joinToString(" "))
                    i += takeCount
                }
            }
        }

        if (chunks.isEmpty()) return emptyList()
        val weights = chunks.map { it.length.coerceAtLeast(4).toLong() }
        val totalWeight = weights.sum().coerceAtLeast(1L)

        var cursorMs = 0L
        return chunks.mapIndexed { index, chunk ->
            val segmentDuration = if (index == chunks.lastIndex) {
                (durationMs - cursorMs).coerceAtLeast(1L)
            } else {
                ((durationMs * weights[index]) / totalWeight).coerceAtLeast(350L)
            }
            val start = cursorMs
            val end = if (index == chunks.lastIndex) durationMs else (start + segmentDuration).coerceAtMost(durationMs)
            cursorMs = end
            SubtitleSegment(text = chunk, startMs = start, endMs = end)
        }
    }

    fun activeSegmentAt(segments: List<SubtitleSegment>, positionMs: Long): SubtitleSegment? {
        if (segments.isEmpty()) return null
        return segments.firstOrNull { positionMs in it.startMs..it.endMs }
            ?: segments.lastOrNull()
    }

    /**
     * Returns the 0-based active word index inside [segment] at [positionMs],
     * weighted by word length so karaoke highlighting tracks natural speech rhythm.
     */
    fun activeWordIndexAt(segment: SubtitleSegment, positionMs: Long): Int {
        val words = segment.text.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty()) return -1
        if (words.size == 1) return 0
        val segDuration = (segment.endMs - segment.startMs).coerceAtLeast(1L)
        val elapsed = (positionMs - segment.startMs).coerceIn(0L, segDuration)
        val weights = words.map { it.length.coerceAtLeast(2).toLong() }
        val totalWeight = weights.sum().coerceAtLeast(1L)
        var cursorWeight = 0L
        val targetWeight = (elapsed * totalWeight) / segDuration
        for (index in words.indices) {
            cursorWeight += weights[index]
            if (targetWeight < cursorWeight) return index
        }
        return words.lastIndex
    }
}
