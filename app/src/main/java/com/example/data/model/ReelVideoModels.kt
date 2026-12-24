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

enum class ReelExportQuality(
    val id: String,
    val labelFr: String,
    val shortLabel: String,
    val widthScale: Float,
    val videoBitrate: Int
) {
    FAST_720P(
        id = "720p",
        labelFr = "720p Rapide",
        shortLabel = "720p",
        widthScale = 1.0f,
        videoBitrate = 3_800_000
    ),
    HD_1080P(
        id = "1080p",
        labelFr = "1080p HD",
        shortLabel = "1080p",
        widthScale = 1.5f,
        videoBitrate = 7_200_000
    );

    fun outputWidth(aspect: ReelAspectRatio): Int {
        val raw = (aspect.width * widthScale).toInt()
        return if (raw % 2 == 0) raw else raw + 1
    }

    fun outputHeight(aspect: ReelAspectRatio): Int {
        val raw = (aspect.height * widthScale).toInt()
        return if (raw % 2 == 0) raw else raw + 1
    }

    fun estimatedFileSizeBytes(durationMs: Long, hasStereoMusic: Boolean): Long {
        val sec = (durationMs.coerceAtLeast(1_000L)) / 1000.0
        val audioBitrate = if (hasStereoMusic) 128_000 else 64_000
        // Average VBR encoding is ~0.78x nominal target bitrate + MP4 container overhead
        val totalBitsPerSec = videoBitrate * 0.78 + audioBitrate
        return ((totalBitsPerSec * sec) / 8.0 + 96_000.0).toLong().coerceAtLeast(120_000L)
    }

    companion object {
        fun fromId(id: String): ReelExportQuality = entries.firstOrNull { it.id == id } ?: FAST_720P
    }
}

data class OutroAnimationState(
    val alpha: Float,
    val scale: Float,
    val pulse: Float
)

enum class CaptionPosition(val id: String, val labelFr: String) {
    TOP("top", "Haut"),
    CENTER("center", "Centre"),
    BOTTOM("bottom", "Bas")
}

enum class ReelPhotoPack(val id: String, val labelFr: String) {
    AUTO("auto", "Auto"),
    ALGER("alger", "Alger"),
    COMMERCE("commerce", "Boutique"),
    SAHARA("sahara", "Sahara"),
    STUDIO("studio", "Studio"),
    NONE("none", "Dégradé");

    companion object {
        fun fromId(id: String): ReelPhotoPack = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class SlideTransitionStyle(val id: String, val labelFr: String) {
    SLIDE_LEFT("slide_left", "Slide"),
    ZOOM_PUSH("zoom_push", "Zoom Pro"),
    CROSSFADE("crossfade", "Fondu");

    companion object {
        fun fromId(id: String): SlideTransitionStyle = entries.firstOrNull { it.id == id } ?: SLIDE_LEFT
    }
}

enum class KaraokeColorStyle(
    val id: String,
    val labelFr: String,
    val pillArgb: Int?,
    val activeTextArgb: Int?
) {
    THEME("theme", "Thème", null, null),
    HORMOZI_YELLOW("yellow", "Jaune Viral", 0xFFFFE135.toInt(), 0xFF0D0E12.toInt()),
    NEON_CYAN("neon", "Néon TikTok", 0xFF00F2EA.toInt(), 0xFF081018.toInt()),
    MINIMAL_WHITE("minimal", "Minimal", 0xFFFFFFFF.toInt(), 0xFF101318.toInt()),
    DZ_CORAL("coral", "Corail DZ", 0xFFFF5A5F.toInt(), 0xFFFFFFFF.toInt());

    fun resolvedPillArgb(theme: ReelVisualTheme): Int = pillArgb ?: theme.secondaryAccentArgb
    fun resolvedActiveTextArgb(theme: ReelVisualTheme): Int = activeTextArgb ?: theme.bgTopArgb
    fun swatchColor(theme: ReelVisualTheme): Color = Color(resolvedPillArgb(theme))

    companion object {
        fun fromId(id: String): KaraokeColorStyle = entries.firstOrNull { it.id == id } ?: THEME
    }
}

enum class CinemaColorGrade(
    val id: String,
    val labelFr: String,
    val descriptionFr: String,
    val swatchArgb: Int
) {
    NATURAL("natural", "Naturel", "Couleurs fidèles d’origine", 0xFF8CA0A8.toInt()),
    GOLDEN_ALGIERS("golden_algiers", "Alger Doré", "Lumière chaude et noirs soyeux", 0xFFE8B86D.toInt()),
    TEAL_ORANGE("teal_orange", "Ciné Pro", "Contraste cinéma teal & ambre", 0xFF3E8E9E.toInt()),
    WARM_SAHARA("warm_sahara", "Sahara", "Ambiance solaire et dorée", 0xFFD98245.toInt()),
    NIGHT_CONTRAST("night_contrast", "Nuit HD", "Contraste profond et éclat net", 0xFF425C7A.toInt()),
    FILM_BW("film_bw", "Noir & Blanc", "Argentique intemporel contrasté", 0xFF5A5D62.toInt());

    /**
     * Pure-JVM 4x5 color matrix shared identically between Compose preview ColorFilter
     * and offscreen Canvas ColorMatrixColorFilter during MP4 rendering.
     */
    fun colorMatrixValues(): FloatArray? = when (this) {
        NATURAL -> null
        GOLDEN_ALGIERS -> floatArrayOf(
            1.10f, 0.04f, 0.00f, 0f, 8f,
            0.02f, 1.04f, 0.00f, 0f, 4f,
            0.00f, 0.00f, 0.90f, 0f, -6f,
            0f,    0f,    0f,    1f, 0f
        )
        TEAL_ORANGE -> floatArrayOf(
            1.12f, 0.03f, -0.04f, 0f, 4f,
            -0.02f, 1.05f, 0.03f, 0f, 0f,
            -0.05f, 0.05f, 1.12f, 0f, 2f,
            0f,     0f,    0f,    1f, 0f
        )
        WARM_SAHARA -> floatArrayOf(
            1.16f, 0.06f, 0.00f, 0f, 10f,
            0.04f, 1.02f, 0.00f, 0f, 2f,
            0.00f, 0.00f, 0.80f, 0f, -10f,
            0f,    0f,    0f,    1f, 0f
        )
        NIGHT_CONTRAST -> floatArrayOf(
            1.12f, 0.00f, 0.00f, 0f, -10f,
            0.00f, 1.14f, 0.02f, 0f, -8f,
            0.02f, 0.04f, 1.20f, 0f, -2f,
            0f,    0f,    0f,    1f, 0f
        )
        FILM_BW -> floatArrayOf(
            0.34f, 0.62f, 0.14f, 0f, -8f,
            0.34f, 0.62f, 0.14f, 0f, -8f,
            0.34f, 0.62f, 0.14f, 0f, -8f,
            0f,    0f,    0f,    1f, 0f
        )
    }

    val swatchColor: Color get() = Color(swatchArgb)

    companion object {
        fun fromId(id: String): CinemaColorGrade = entries.firstOrNull { it.id == id } ?: NATURAL
    }
}

data class SavedVideoItem(
    val filePath: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val lastModifiedMs: Long,
    val aspectRatio: ReelAspectRatio,
    val variantTag: String = ""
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
    val showBranding: Boolean = false,
    val showHookOverlay: Boolean = false,
    val showFollowCta: Boolean = false,
    val followCtaText: String = "تابعني للمزيد ✨",
    val enableKineticCta: Boolean = true,
    val showCommentPrompt: Boolean = false,
    val commentPromptText: String = "واش رايك؟ جاوب فالتعليقات!",
    val showSaveBadge: Boolean = false,
    val enableDoubleTapCue: Boolean = false,
    val subtitleText: String = "",
    val secondaryText: String = "",
    val showArabicSubtitle: Boolean = false,
    val showSecondarySubtitle: Boolean = false,
    val karaokeSubtitles: Boolean = true,
    val karaokeStyle: KaraokeColorStyle = KaraokeColorStyle.THEME,
    val showWaveform: Boolean = false,
    val showProgressBar: Boolean = false,
    val showHandle: Boolean = false,
    val hookSfx: com.example.data.audio.HookSfxType = com.example.data.audio.HookSfxType.WHOOSH,
    val ambientBed: com.example.data.audio.AmbientBedStyle = com.example.data.audio.AmbientBedStyle.NONE,
    val ambientVolume: Float = 0.14f,
    val customMusicUri: String? = null,
    val customMusicTitle: String = "",
    val matchVideoToMusic: Boolean = false,
    val musicDurationMs: Long = 0L,
    val musicStartOffsetMs: Long = 0L,
    val trimMusicToVoiceEnd: Boolean = false,
    val trimMusicTo90s: Boolean = false,
    val musicFadeOutMs: Long = 0L,
    val beatTimestampsMs: List<Long> = emptyList(),
    val captionPosition: CaptionPosition = CaptionPosition.BOTTOM,
    val handleText: String = "",
    val photoPackId: String = ReelPhotoPack.AUTO.id,
    val transitionStyle: SlideTransitionStyle = SlideTransitionStyle.SLIDE_LEFT,
    val enableHookZoomPunch: Boolean = true,
    val enableViralPacingReset: Boolean = false,
    val colorGrade: CinemaColorGrade = CinemaColorGrade.NATURAL,
    val enableFilmGrain: Boolean = true,
    val filmGrainIntensity: Float = 0.16f,
    val vignetteIntensity: Float = 0.24f,
    val variantTag: String? = null,
    val backgroundDrawableResIds: List<Int> = emptyList(),
    val backgroundImageUri: String? = null,
    val backgroundImageUris: List<String> = emptyList(),
    val importedClips: List<ImportedClipItem> = emptyList(),
    val muteImportedClipsAudio: Boolean = true,
    val keepBestClipsOnly: Boolean = false,
    val normalizeVoiceLoudness: Boolean = true,
    val enableClipCutTransitions: Boolean = true,
    val exportQuality: ReelExportQuality = ReelExportQuality.FAST_720P,
    val enableOutroCard: Boolean = false,
    val outroTitle: String = "تابعني للمزيد !",
    val outroSubtitle: String = "بارطاجي الفيديو مع صحابك",
    val outroDurationMs: Long = 2_000L
) {
    val hasAnyTextOverlay: Boolean
        get() = showBranding || showHookOverlay || showArabicSubtitle || showSecondarySubtitle ||
            showFollowCta || showHandle || showCommentPrompt || showSaveBadge

    val hasAnyOverlay: Boolean
        get() = hasAnyTextOverlay || showWaveform || showProgressBar || enableDoubleTapCue

    fun withoutOverlays(): ReelVideoOptions = copy(
        showBranding = false,
        showHookOverlay = false,
        showArabicSubtitle = false,
        showSecondarySubtitle = false,
        showFollowCta = false,
        showCommentPrompt = false,
        showSaveBadge = false,
        enableDoubleTapCue = false,
        showWaveform = false,
        showProgressBar = false,
        showHandle = false
    )

    fun withStandardTextOverlays(): ReelVideoOptions = copy(
        showBranding = false,
        showHookOverlay = true,
        showArabicSubtitle = true,
        showSecondarySubtitle = secondaryText.isNotBlank(),
        showFollowCta = true,
        enableKineticCta = true,
        showWaveform = false,
        showProgressBar = true,
        showHandle = handleText.isNotBlank()
    )

    /**
     * Returns up to 30 background photo URIs, seamlessly preserving legacy single-photo options.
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
        const val MAX_SLIDESHOW_PHOTOS = 30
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
        crossfadeFractionOfSlide: Float = 0.18f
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
        val fadeStart = (1f - crossfadeFractionOfSlide.coerceIn(0.05f, 0.35f))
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
     * Generates vivid, realistic alternating zoom-in / zoom-out & diagonal pan motion
     * for cinematic Ken Burns slides. Scale stays in [1.04f, 1.20f] so photos never show borders.
     */
    fun kenBurnsTransform(slideIndex: Int, slideProgress: Float): KenBurnsTransform {
        val t = slideProgress.coerceIn(0f, 1f)
        // Smoothstep easing for natural camera glide
        val eased = t * t * (3f - 2f * t)
        val zoomIn = (slideIndex % 2 == 0)
        val scale = if (zoomIn) {
            1.04f + 0.15f * eased
        } else {
            1.19f - 0.15f * eased
        }
        val panSign = if ((slideIndex / 2) % 2 == 0) 1f else -1f
        val panX = (eased - 0.5f) * 0.08f * panSign
        val panY = (0.5f - eased) * 0.055f * (if (zoomIn) 1f else -1f)
        return KenBurnsTransform(
            scale = scale,
            panXFraction = panX,
            panYFraction = panY
        )
    }

    /**
     * Dynamic cinema punch-zoom applied during the opening 0–3s hook window
     * to immediately catch viewer attention even in pure-video mode.
     */
    fun hookPunchScale(
        positionMs: Long,
        hookDurationMs: Long = 3_000L,
        enabled: Boolean = true
    ): Float {
        if (!enabled || hookDurationMs <= 0L || positionMs < 0L || positionMs > hookDurationMs) {
            return 1f
        }
        val t = (positionMs.toFloat() / hookDurationMs.toFloat()).coerceIn(0f, 1f)
        return when {
            positionMs <= 260L -> {
                val p = (positionMs.toFloat() / 260f).coerceIn(0f, 1f)
                val easeOut = 1f - (1f - p) * (1f - p)
                1f + 0.085f * easeOut
            }
            positionMs <= 780L -> {
                val p = ((positionMs - 260L).toFloat() / 520f).coerceIn(0f, 1f)
                val smooth = p * p * (3f - 2f * p)
                1.085f - 0.055f * smooth
            }
            else -> {
                val decay = 1f - ((t - 0.26f) / 0.74f).coerceIn(0f, 1f)
                1f + 0.03f * decay * decay
            }
        }
    }

    /**
     * Viral 2.6-second visual reset micro-zoom applied after the opening hook window
     * to match top-performing TikTok / Reels retention pacing.
     */
    fun viralPulseScale(
        positionMs: Long,
        hookDurationMs: Long = 3_000L,
        enabled: Boolean = false,
        intervalMs: Long = 2_600L
    ): Float {
        if (!enabled || intervalMs <= 0L || positionMs <= hookDurationMs) return 1f
        val elapsed = (positionMs - hookDurationMs).coerceAtLeast(0L)
        val local = (elapsed % intervalMs).toFloat() / intervalMs.toFloat()
        // Quick crisp punch-in during first 12% of each 2.6s beat, smoothly relaxing back
        return when {
            local < 0.12f -> {
                val p = local / 0.12f
                1f + 0.048f * (1f - (1f - p) * (1f - p))
            }
            local < 0.55f -> {
                val p = (local - 0.12f) / 0.43f
                val smooth = p * p * (3f - 2f * p)
                1.048f - 0.048f * smooth
            }
            else -> 1f
        }
    }

    /**
     * Mid-video comment prompt pill alpha (visible 42%..72% with smooth fade-in/out).
     */
    fun commentPromptAlpha(progress: Float, enabled: Boolean): Float {
        if (!enabled) return 0f
        val p = progress.coerceIn(0f, 1f)
        return when {
            p < 0.42f || p > 0.72f -> 0f
            p < 0.47f -> (p - 0.42f) / 0.05f
            p > 0.67f -> (0.72f - p) / 0.05f
            else -> 1f
        }
    }

    /**
     * Save-for-later bookmark badge alpha (visible 62%..90% with smooth fade-in/out).
     */
    fun saveBadgeAlpha(progress: Float, enabled: Boolean): Float {
        if (!enabled) return 0f
        val p = progress.coerceIn(0f, 1f)
        return when {
            p < 0.62f || p > 0.90f -> 0f
            p < 0.67f -> (p - 0.62f) / 0.05f
            p > 0.85f -> (0.90f - p) / 0.05f
            else -> 1f
        }
    }

    /**
     * Brief subtle double-tap heart burst scale (26%..38%); returns 0f when hidden.
     */
    fun doubleTapBurstAlpha(progress: Float, enabled: Boolean): Float {
        if (!enabled) return 0f
        val p = progress.coerceIn(0f, 1f)
        return when {
            p < 0.26f || p > 0.38f -> 0f
            p < 0.29f -> (p - 0.26f) / 0.03f
            p > 0.34f -> (0.38f - p) / 0.04f
            else -> 1f
        }
    }

    fun kineticCtaScale(ctaElapsedMs: Long, enabled: Boolean): Float {
        if (!enabled) return 1f
        val t = ctaElapsedMs.coerceAtLeast(0L)
        return when {
            t < 240L -> 0.78f + 0.30f * (t / 240f)
            t < 420L -> 1.08f - 0.08f * ((t - 240L) / 180f)
            else -> 1.0f + 0.045f * kotlin.math.sin((t - 420L) * 0.011).toFloat()
        }
    }

    /**
     * Smooth fade-in, spring pop-in, and gentle pulse for the 2-second animated outro card.
     */
    fun outroAnimationState(elapsedMs: Long, totalOutroMs: Long = 2_000L): OutroAnimationState {
        val safeTotal = totalOutroMs.coerceAtLeast(500L)
        val t = elapsedMs.coerceIn(0L, safeTotal)
        val alpha = (t.toFloat() / 320f).coerceIn(0f, 1f)
        val scale = when {
            t < 260L -> {
                val p = t.toFloat() / 260f
                0.86f + 0.19f * (1f - (1f - p) * (1f - p))
            }
            t < 480L -> {
                val p = (t - 260L).toFloat() / 220f
                1.05f - 0.05f * p
            }
            else -> 1f
        }
        val pulse = 1f + 0.045f * kotlin.math.sin((t.toDouble() / 180.0)).toFloat()
        return OutroAnimationState(alpha = alpha, scale = scale, pulse = pulse)
    }

    /**
     * Computes eased outgoing/incoming transforms for slide, zoom-push, or crossfade transitions.
     */
    fun transitionState(
        slideIndex: Int,
        blendAlpha: Float,
        style: SlideTransitionStyle
    ): SlideTransitionState {
        val raw = blendAlpha.coerceIn(0f, 1f)
        if (raw <= 0.001f) {
            return SlideTransitionState(
                outgoingOffsetX = 0f,
                incomingOffsetX = 0f,
                outgoingExtraScale = 1f,
                incomingExtraScale = 1f,
                outgoingAlpha = 1f,
                incomingAlpha = 0f
            )
        }
        val eased = if (raw < 0.5f) {
            4f * raw * raw * raw
        } else {
            val f = -2f * raw + 2f
            1f - (f * f * f) / 2f
        }
        return when (style) {
            SlideTransitionStyle.CROSSFADE -> SlideTransitionState(
                outgoingOffsetX = 0f,
                incomingOffsetX = 0f,
                outgoingExtraScale = 1f,
                incomingExtraScale = 1f,
                outgoingAlpha = 1f,
                incomingAlpha = eased
            )
            SlideTransitionStyle.SLIDE_LEFT -> {
                val dir = if (slideIndex % 2 == 0) -1f else 1f
                SlideTransitionState(
                    outgoingOffsetX = eased * dir * 0.92f,
                    incomingOffsetX = (eased - 1f) * dir,
                    outgoingExtraScale = 1f + 0.03f * eased,
                    incomingExtraScale = 1.04f - 0.04f * eased,
                    outgoingAlpha = 1f - 0.22f * eased,
                    incomingAlpha = 1f
                )
            }
            SlideTransitionStyle.ZOOM_PUSH -> SlideTransitionState(
                outgoingOffsetX = 0f,
                incomingOffsetX = 0f,
                outgoingExtraScale = 1f + 0.16f * eased,
                incomingExtraScale = 1.14f - 0.14f * eased,
                outgoingAlpha = 1f - eased * 0.35f,
                incomingAlpha = eased
            )
        }
    }
}

data class SlideTransitionState(
    val outgoingOffsetX: Float,
    val incomingOffsetX: Float,
    val outgoingExtraScale: Float,
    val incomingExtraScale: Float,
    val outgoingAlpha: Float,
    val incomingAlpha: Float
)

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

    /**
     * Returns normalized 0..1 progress inside the currently active word window so
     * karaoke pop animations punch cleanly on each spoken word onset.
     */
    fun activeWordLocalProgress(segment: SubtitleSegment, wordIndex: Int, positionMs: Long): Float {
        val words = segment.text.split(" ").filter { it.isNotBlank() }
        if (words.isEmpty() || wordIndex !in words.indices) return 0f
        if (words.size == 1) {
            val dur = (segment.endMs - segment.startMs).coerceAtLeast(1L)
            return ((positionMs - segment.startMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        }
        val segDuration = (segment.endMs - segment.startMs).coerceAtLeast(1L).toFloat()
        val weights = words.map { it.length.coerceAtLeast(2).toFloat() }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        val startOffset = weights.take(wordIndex).sum() / totalWeight * segDuration
        val wordDuration = (weights[wordIndex] / totalWeight * segDuration).coerceAtLeast(60f)
        val localMs = (positionMs - segment.startMs).toFloat() - startOffset
        return (localMs / wordDuration).coerceIn(0f, 1f)
    }

    /**
     * Snappy CapCut / Hormozi word-pop scale curve: quick punch up to 1.18x on word start,
     * settling comfortably at 1.05x while highlighted.
     */
    fun karaokeWordPopScale(wordLocalProgress: Float): Float {
        val t = wordLocalProgress.coerceIn(0f, 1f)
        return when {
            t < 0.18f -> {
                val p = t / 0.18f
                val easeOut = 1f - (1f - p) * (1f - p)
                0.96f + 0.22f * easeOut
            }
            t < 0.42f -> {
                val p = (t - 0.18f) / 0.24f
                val smooth = p * p * (3f - 2f * p)
                1.18f - 0.13f * smooth
            }
            else -> 1.05f
        }
    }
}
