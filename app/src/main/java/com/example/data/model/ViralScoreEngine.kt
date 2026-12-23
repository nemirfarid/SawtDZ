package com.example.data.model

import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType

enum class ViralFixType {
    ENABLE_HOOK_ZOOM,
    ENABLE_HOOK_SFX,
    ENABLE_VIRAL_PACING,
    SET_DYNAMIC_TRANSITION,
    ENABLE_AMBIENT_MUSIC,
    SET_CINEMA_GRADE,
    SET_VERTICAL_9_16,
    TRIM_SILENCES_HINT
}

data class ViralScorePillar(
    val id: String,
    val labelFr: String,
    val earned: Int,
    val max: Int,
    val statusNoteFr: String
)

data class ViralScoreTip(
    val id: String,
    val titleFr: String,
    val detailFr: String,
    val potentialPoints: Int,
    val fixType: ViralFixType? = null
)

data class ViralScoreReport(
    val totalScore: Int,
    val gradeLabelFr: String,
    val summaryFr: String,
    val pillars: List<ViralScorePillar>,
    val tips: List<ViralScoreTip>
)

/**
 * Deterministic, offline 0–100 viral readiness audit evaluating a Reel's real clip & edit parameters
 * before MP4 export. Zero mocks, instant feedback, and 1-tap actionable fixes.
 */
object ViralScoreEngine {

    fun evaluate(
        clip: AudioClipEntity,
        options: ReelVideoOptions,
        photoCount: Int
    ): ViralScoreReport {
        val tips = mutableListOf<ViralScoreTip>()
        val durationSec = (clip.durationMs / 1000.0).coerceAtLeast(0.0)
        val hookWords = options.hookHeadline.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size
        val hasCustomMusic = !options.customMusicUri.isNullOrBlank()
        val hasAnyMusic = hasCustomMusic || options.ambientBed != AmbientBedStyle.NONE
        val isTrimmedCopy = clip.title.contains("(Propre)")

        // 1. Hook 0-3s (25 pts)
        var hookPts = 0
        if (hookWords in 3..10) {
            hookPts += 11
        } else if (hookWords > 0) {
            hookPts += 6
            tips.add(
                ViralScoreTip(
                    id = "tip_hook_length",
                    titleFr = "Raccourcir le hook (3 à 9 mots)",
                    detailFr = "Un titre court est lu en moins de 1,5 s pendant le scroll.",
                    potentialPoints = 5,
                    fixType = null
                )
            )
        } else {
            tips.add(
                ViralScoreTip(
                    id = "tip_hook_missing",
                    titleFr = "Définir une accroche forte",
                    detailFr = "Ajoutez un hook ou adaptez votre Reel à un format viral.",
                    potentialPoints = 11,
                    fixType = null
                )
            )
        }

        if (options.enableHookZoomPunch) {
            hookPts += 7
        } else {
            tips.add(
                ViralScoreTip(
                    id = "tip_hook_zoom",
                    titleFr = "Activer le zoom hook 0–3 s",
                    detailFr = "Le mouvement dès la frame 1 stoppe le pouce sur TikTok et Reels.",
                    potentialPoints = 7,
                    fixType = ViralFixType.ENABLE_HOOK_ZOOM
                )
            )
        }

        if (options.hookSfx != HookSfxType.NONE) {
            hookPts += 7
        } else {
            tips.add(
                ViralScoreTip(
                    id = "tip_hook_sfx",
                    titleFr = "Ajouter un bruitage d’ouverture",
                    detailFr = "Un Whoosh, Pop ou Impact grave booste la rétention des 2 premières secondes.",
                    potentialPoints = 7,
                    fixType = ViralFixType.ENABLE_HOOK_SFX
                )
            )
        }

        val hookPillar = ViralScorePillar(
            id = "hook",
            labelFr = "Hook 0–3 s",
            earned = hookPts.coerceAtMost(25),
            max = 25,
            statusNoteFr = if (hookPts >= 20) "Accroche explosive" else "À renforcer"
        )

        // 2. Duration & Silence Hygiene (20 pts)
        var durPts = when {
            durationSec in 10.0..42.0 -> 15
            durationSec in 6.0..10.0 || durationSec in 42.0..60.0 -> 11
            else -> 6
        }
        if (isTrimmedCopy) {
            durPts += 5
        } else if (durationSec >= 8.0) {
            tips.add(
                ViralScoreTip(
                    id = "tip_trim_silences",
                    titleFr = "Supprimer les silences audio",
                    detailFr = "Les temps morts font chuter la courbe de rétention. Créez une copie propre.",
                    potentialPoints = 5,
                    fixType = ViralFixType.TRIM_SILENCES_HINT
                )
            )
        } else {
            durPts += 3
        }
        val durNote = when {
            durationSec in 10.0..42.0 -> "${durationSec.toInt()} s · Durée idéale"
            durationSec < 10.0 -> "${durationSec.toInt()} s · Très court"
            else -> "${durationSec.toInt()} s · Un peu long"
        }
        val durPillar = ViralScorePillar(
            id = "duration",
            labelFr = "Durée & rythme vocal",
            earned = durPts.coerceAtMost(20),
            max = 20,
            statusNoteFr = durNote
        )

        // 3. Visual Pacing (20 pts)
        var visPts = 0
        visPts += when {
            photoCount >= 3 -> 8
            photoCount == 2 -> 5
            else -> 2
        }
        if (options.transitionStyle != SlideTransitionStyle.CROSSFADE) {
            visPts += 5
        } else {
            visPts += 2
            tips.add(
                ViralScoreTip(
                    id = "tip_transition",
                    titleFr = "Passer en transition Slide ou Zoom Pro",
                    detailFr = "Les transitions dynamiques donnent un rendu montage nerveux.",
                    potentialPoints = 3,
                    fixType = ViralFixType.SET_DYNAMIC_TRANSITION
                )
            )
        }
        if (options.enableViralPacingReset) {
            visPts += 7
        } else {
            tips.add(
                ViralScoreTip(
                    id = "tip_viral_pacing",
                    titleFr = "Activer le micro-zoom toutes les 2,6 s",
                    detailFr = "Relance l’attention visuelle régulièrement sur les Reels de plus de 8 s.",
                    potentialPoints = 7,
                    fixType = ViralFixType.ENABLE_VIRAL_PACING
                )
            )
        }
        val visPillar = ViralScorePillar(
            id = "visual",
            labelFr = "Dynamisme visuel",
            earned = visPts.coerceAtMost(20),
            max = 20,
            statusNoteFr = "$photoCount scène${if (photoCount > 1) "s" else ""} · ${options.transitionStyle.labelFr}"
        )

        // 4. Sound Design & Music (15 pts)
        var sndPts = 0
        if (hasAnyMusic) {
            sndPts += if (hasCustomMusic) 10 else 8
            if (options.ambientVolume in 0.08f..0.24f) {
                sndPts += 5
            } else {
                sndPts += 3
            }
        } else {
            tips.add(
                ViralScoreTip(
                    id = "tip_music",
                    titleFr = "Ajouter une musique de fond",
                    detailFr = "Importez votre MP3 ou activez une ambiance DZ avec ducking auto.",
                    potentialPoints = 13,
                    fixType = ViralFixType.ENABLE_AMBIENT_MUSIC
                )
            )
        }
        val sndPillar = ViralScorePillar(
            id = "sound",
            labelFr = "Identité sonore",
            earned = sndPts.coerceAtMost(15),
            max = 15,
            statusNoteFr = when {
                hasCustomMusic -> "Musique perso active"
                options.ambientBed != AmbientBedStyle.NONE -> options.ambientBed.labelFr
                else -> "Voix seule"
            }
        )

        // 5. Cinema Aesthetics (10 pts)
        var lookPts = 0
        if (options.colorGrade != CinemaColorGrade.NATURAL) {
            lookPts += 6
        } else {
            lookPts += 2
            tips.add(
                ViralScoreTip(
                    id = "tip_grade",
                    titleFr = "Appliquer un étalonnage cinéma",
                    detailFr = "Les couleurs Golden Alger ou Ciné Pro ressortent mieux dans le feed.",
                    potentialPoints = 4,
                    fixType = ViralFixType.SET_CINEMA_GRADE
                )
            )
        }
        if (options.enableFilmGrain || options.vignetteIntensity >= 0.14f) {
            lookPts += 4
        }
        val lookPillar = ViralScorePillar(
            id = "aesthetics",
            labelFr = "Rendu cinéma",
            earned = lookPts.coerceAtMost(10),
            max = 10,
            statusNoteFr = options.colorGrade.labelFr
        )

        // 6. Format & Finishing (10 pts)
        var finPts = 0
        if (options.aspectRatio == ReelAspectRatio.VERTICAL_9_16) {
            finPts += 7
        } else {
            finPts += 3
            tips.add(
                ViralScoreTip(
                    id = "tip_ratio",
                    titleFr = "Passer en format 9:16 plein écran",
                    detailFr = "Le 9:16 occupe tout l’écran sur TikTok, Reels et Shorts.",
                    potentialPoints = 4,
                    fixType = ViralFixType.SET_VERTICAL_9_16
                )
            )
        }
        if (!options.hasAnyTextOverlay || options.showFollowCta || options.showHandle) {
            finPts += 3
        }
        val finPillar = ViralScorePillar(
            id = "finish",
            labelFr = "Format & finition",
            earned = finPts.coerceAtMost(10),
            max = 10,
            statusNoteFr = options.aspectRatio.shortLabel
        )

        val pillars = listOf(hookPillar, durPillar, visPillar, sndPillar, lookPillar, finPillar)
        val total = pillars.sumOf { it.earned }.coerceIn(0, 100)

        val (gradeLabel, summary) = when {
            total >= 88 -> "Potentiel Viral Élevé" to "Excellent équilibre hook, rythme et son. Prêt à publier !"
            total >= 72 -> "Très bon Reel" to "Quelques ajustements rapides peuvent encore booster la rétention."
            total >= 50 -> "Base solide" to "Appliquez 1 ou 2 conseils ci-dessous avant de lancer l’export MP4."
            else -> "À optimiser" to "Renforcez le hook, la musique et le rythme pour éviter le swipe."
        }

        return ViralScoreReport(
            totalScore = total,
            gradeLabelFr = gradeLabel,
            summaryFr = summary,
            pillars = pillars,
            tips = tips.sortedByDescending { it.potentialPoints }.take(4)
        )
    }
}
