package com.example.data.model

import kotlin.math.abs
import kotlin.math.roundToInt

enum class ImportedClipKind {
    VIDEO,
    IMAGE
}

/**
 * Corner anchor used when applying a subtle zoom to crop out generator watermarks
 * (e.g., Dreamina, PixVerse, Qwen) in the 9:16 output frame.
 *
 * The pivot lies on the OPPOSITE side of the watermark corner so zooming pushes
 * the watermark outside the visible frame.
 */
enum class WatermarkCorner(
    val id: String,
    val labelFr: String,
    val pivotX: Float,
    val pivotY: Float
) {
    NONE("none", "Aucun", 0.5f, 0.5f),
    TOP_LEFT("top_left", "Haut gauche", 1f, 1f),
    TOP_RIGHT("top_right", "Haut droite", 0f, 1f),
    BOTTOM_LEFT("bottom_left", "Bas gauche", 1f, 0f),
    BOTTOM_RIGHT("bottom_right", "Bas droite", 0f, 0f);

    companion object {
        fun fromId(id: String): WatermarkCorner = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * Local video or image clip picked from the device gallery (100% offline, never uploaded).
 */
data class ImportedClipItem(
    val id: String,
    val uriString: String,
    val displayName: String = "",
    val kind: ImportedClipKind = ImportedClipKind.VIDEO,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val watermarkCorner: WatermarkCorner = WatermarkCorner.NONE,
    val watermarkZoom: Float = 1f,
    val muteOriginalAudio: Boolean = true
) {
    val isHorizontal: Boolean
        get() = width > 0 && height > 0 && width > height

    val isSquare: Boolean
        get() = width > 0 && height > 0 && abs(width - height) <= (maxOf(width, height) * 0.12f)

    val effectiveWatermarkZoom: Float
        get() = if (watermarkCorner == WatermarkCorner.NONE) {
            1f
        } else {
            watermarkZoom.coerceIn(1.08f, ImportedClipPlanner.MAX_WATERMARK_ZOOM)
        }
}

data class ClipPlaybackFit(
    val playbackSpeed: Float,
    val sourceTrimDurationMs: Long,
    val isTrimmed: Boolean,
    val isSlowed: Boolean
)

data class PlannedClipSlot(
    val slotIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val clipIndex: Int?,
    val clipKind: ImportedClipKind?,
    val playbackSpeed: Float,
    val sourceTrimDurationMs: Long,
    val isTrimmed: Boolean,
    val isSlowed: Boolean,
    val cropScaleFor916: Float,
    val watermarkCorner: WatermarkCorner,
    val watermarkZoom: Float
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1L)
}

data class ClipPlacementSummary(
    val slots: List<PlannedClipSlot>,
    val missingClipSlots: Int,
    val unusedClipIndices: List<Int>,
    val totalTargetDurationMs: Long
) {
    val hasTooFewClips: Boolean get() = missingClipSlots > 0
    val hasTooManyClips: Boolean get() = unusedClipIndices.isNotEmpty()
    val usedClipCount: Int get() = slots.mapNotNull { it.clipIndex }.distinct().size
}

/**
 * Pure-Kotlin clip placement, speed-fit, 9:16 crop, watermark zoom, and voiceover guard engine.
 * Zero Android framework dependencies — 100% JVM unit-testable.
 */
object ImportedClipPlanner {
    const val MAX_IMPORTED_CLIPS = 30
    const val MIN_PLAYBACK_SPEED = 0.8f
    const val DEFAULT_WATERMARK_ZOOM = 1.18f
    const val MAX_WATERMARK_ZOOM = 1.38f
    const val HORIZONTAL_916_EXTRA_ZOOM = 1.06f
    const val MIN_VALID_VOICEOVER_MS = 500L

    /**
     * Mandatory rule: no exported MP4 without a valid voiceover track.
     * Returns null when valid, or a clear French error message otherwise.
     */
    fun validateVoiceoverPresent(clip: AudioClipEntity?, fileExists: Boolean): String? {
        if (clip == null) {
            return "Export bloqué : aucune voix off sélectionnée. Enregistrez ou générez une voix off en darija avant d’exporter."
        }
        if (clip.filePath.isBlank() || !fileExists) {
            return "Export bloqué : le fichier audio de la voix off est introuvable."
        }
        if (clip.durationMs < MIN_VALID_VOICEOVER_MS) {
            return "Export bloqué : la voix off est vide ou trop courte."
        }
        return null
    }

    /**
     * Computes playback speed & trim duration so the clip fills [slotDurationMs].
     * Never slows a video below [MIN_PLAYBACK_SPEED] (0.8x).
     */
    fun computePlaybackFit(sourceDurationMs: Long, slotDurationMs: Long): ClipPlaybackFit {
        val safeSlot = slotDurationMs.coerceAtLeast(1L)
        val safeSrc = sourceDurationMs.coerceAtLeast(0L)
        if (safeSrc <= 0L) {
            return ClipPlaybackFit(
                playbackSpeed = 1f,
                sourceTrimDurationMs = safeSlot,
                isTrimmed = false,
                isSlowed = false
            )
        }
        return if (safeSrc >= safeSlot) {
            ClipPlaybackFit(
                playbackSpeed = 1f,
                sourceTrimDurationMs = safeSlot,
                isTrimmed = safeSrc > safeSlot + 100L,
                isSlowed = false
            )
        } else {
            val rawSpeed = safeSrc.toFloat() / safeSlot.toFloat()
            val clampedSpeed = rawSpeed.coerceAtLeast(MIN_PLAYBACK_SPEED)
            ClipPlaybackFit(
                playbackSpeed = clampedSpeed,
                sourceTrimDurationMs = safeSrc,
                isTrimmed = false,
                isSlowed = clampedSpeed < 0.995f
            )
        }
    }

    /**
     * Computes an automatic slight zoom when center-cropping horizontal or square clips
     * into a vertical 9:16 frame so there are never black bars.
     */
    fun computeVerticalCropScale(
        srcWidth: Int,
        srcHeight: Int,
        targetWidth: Int,
        targetHeight: Int
    ): Float {
        if (srcWidth <= 0 || srcHeight <= 0 || targetWidth <= 0 || targetHeight <= 0) return 1f
        val targetIsVertical = targetHeight > targetWidth
        if (!targetIsVertical) return 1f
        val srcRatio = srcWidth.toFloat() / srcHeight.toFloat()
        return if (srcRatio >= 0.88f) HORIZONTAL_916_EXTRA_ZOOM else 1f
    }

    /**
     * Estimates a natural number of visual script shots across [totalDurationMs].
     */
    fun computeScriptShotCount(totalDurationMs: Long, scriptText: String): Int {
        val safeDuration = totalDurationMs.coerceAtLeast(1_000L)
        val minByDuration = (safeDuration / 4_000L).toInt().coerceAtLeast(1)
        val maxByDuration = (safeDuration / 1_500L).toInt().coerceAtLeast(minByDuration)
        val sentenceUnits = scriptText
            .split(Regex("[.!?؟،,…\\n]+"))
            .map { it.trim() }
            .count { it.length >= 4 }
        val base = if (sentenceUnits >= 2) {
            sentenceUnits.coerceIn(minByDuration, maxByDuration)
        } else {
            (safeDuration.toDouble() / 2_800.0).roundToInt()
        }
        return base.coerceIn(1, MAX_IMPORTED_CLIPS)
    }

    /**
     * Selects up to [keepCount] best clip indices while preserving the user's chosen order.
     * Scores prefer vertical/9:16 videos, valid duration, and non-watermarked footage.
     */
    fun selectBestClipIndices(
        clips: List<ImportedClipItem>,
        keepCount: Int
    ): List<Int> {
        if (keepCount >= clips.size) return clips.indices.toList()
        if (keepCount <= 0) return emptyList()
        val scored = clips.mapIndexed { idx, clip ->
            var score = 0
            if (clip.kind == ImportedClipKind.VIDEO) score += 30
            if (clip.durationMs in 2_000L..12_000L) score += 20
            else if (clip.durationMs > 1_000L) score += 10
            if (clip.height > clip.width && clip.width > 0) score += 15
            if (clip.watermarkCorner == WatermarkCorner.NONE) score += 10
            if (clip.width >= 720 || clip.height >= 720) score += 8
            idx to score
        }
        return scored
            .sortedWith(compareByDescending<Pair<Int, Int>> { it.second }.thenBy { it.first })
            .take(keepCount)
            .map { it.first }
            .sorted()
    }

    /**
     * Distributes imported clips across script shots in user order.
     * - If there are fewer clips than shots, remaining slots use null clipIndex (Ken Burns image filler).
     * - If there are more clips than shots, reports unused indices (or auto-picks best when [keepBestOnly] is true).
     */
    fun buildClipPlan(
        clips: List<ImportedClipItem>,
        totalDurationMs: Long,
        scriptText: String,
        targetWidth: Int,
        targetHeight: Int,
        keepBestOnly: Boolean = false,
        customShotBoundsMs: List<Pair<Long, Long>>? = null
    ): ClipPlacementSummary {
        val safeDuration = totalDurationMs.coerceAtLeast(1_000L)
        val shotBounds: List<Pair<Long, Long>> = if (!customShotBoundsMs.isNullOrEmpty()) {
            customShotBoundsMs
        } else {
            val count = computeScriptShotCount(safeDuration, scriptText)
            val baseLen = safeDuration / count
            List(count) { idx ->
                val start = idx * baseLen
                val end = if (idx == count - 1) safeDuration else (idx + 1) * baseLen
                start to end.coerceAtLeast(start + 1L)
            }
        }

        val activeIndices = if (keepBestOnly && clips.size > shotBounds.size) {
            selectBestClipIndices(clips, shotBounds.size)
        } else {
            clips.indices.toList()
        }

        val usedSet = mutableSetOf<Int>()
        val slots = shotBounds.mapIndexed { slotIdx, (startMs, endMs) ->
            val slotDuration = (endMs - startMs).coerceAtLeast(1L)
            val clipIdx = activeIndices.getOrNull(slotIdx)
            if (clipIdx != null) {
                usedSet.add(clipIdx)
                val item = clips[clipIdx]
                val fit = if (item.kind == ImportedClipKind.VIDEO) {
                    computePlaybackFit(item.durationMs, slotDuration)
                } else {
                    ClipPlaybackFit(1f, slotDuration, isTrimmed = false, isSlowed = false)
                }
                val cropScale = computeVerticalCropScale(item.width, item.height, targetWidth, targetHeight)
                PlannedClipSlot(
                    slotIndex = slotIdx,
                    startMs = startMs,
                    endMs = endMs,
                    clipIndex = clipIdx,
                    clipKind = item.kind,
                    playbackSpeed = fit.playbackSpeed,
                    sourceTrimDurationMs = fit.sourceTrimDurationMs,
                    isTrimmed = fit.isTrimmed,
                    isSlowed = fit.isSlowed,
                    cropScaleFor916 = cropScale,
                    watermarkCorner = item.watermarkCorner,
                    watermarkZoom = item.effectiveWatermarkZoom
                )
            } else {
                PlannedClipSlot(
                    slotIndex = slotIdx,
                    startMs = startMs,
                    endMs = endMs,
                    clipIndex = null,
                    clipKind = null,
                    playbackSpeed = 1f,
                    sourceTrimDurationMs = slotDuration,
                    isTrimmed = false,
                    isSlowed = false,
                    cropScaleFor916 = 1f,
                    watermarkCorner = WatermarkCorner.NONE,
                    watermarkZoom = 1f
                )
            }
        }

        val unused = clips.indices.filterNot { it in usedSet }
        val missing = slots.count { it.clipIndex == null }
        return ClipPlacementSummary(
            slots = slots,
            missingClipSlots = missing,
            unusedClipIndices = unused,
            totalTargetDurationMs = safeDuration
        )
    }

    fun slotAt(slots: List<PlannedClipSlot>, positionMs: Long): PlannedClipSlot? {
        if (slots.isEmpty()) return null
        val clamped = positionMs.coerceAtLeast(0L)
        return slots.firstOrNull { clamped in it.startMs until it.endMs } ?: slots.last()
    }

    /**
     * Computes smooth crossfade + subtle cinematic white flash alpha for cuts between imported clips.
     * Peak flash stays restrained (30% max) so videos look premium without harsh strobing.
     */
    fun cutTransitionAt(
        localSlotMs: Long,
        slotIndex: Int,
        enabled: Boolean
    ): CutTransitionState {
        if (!enabled || slotIndex <= 0 || localSlotMs < 0L) {
            return CutTransitionState(fadeInAlpha = 1f, whiteFlashAlpha = 0f)
        }
        val fadeDurationMs = 240f
        val flashDurationMs = 170f
        val fadeIn = (localSlotMs.toFloat() / fadeDurationMs).coerceIn(0.22f, 1f)
        val flash = if (localSlotMs <= flashDurationMs.toLong()) {
            val remaining = 1f - (localSlotMs.toFloat() / flashDurationMs)
            (remaining * remaining) * 0.30f
        } else {
            0f
        }
        return CutTransitionState(fadeInAlpha = fadeIn, whiteFlashAlpha = flash)
    }

    /**
     * Reorders a list of clips by moving the item at [fromIndex] to [toIndex].
     */
    fun <T> moveItem(items: List<T>, fromIndex: Int, toIndex: Int): List<T> {
        if (fromIndex == toIndex || fromIndex !in items.indices || toIndex !in items.indices) {
            return items
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }
}

data class CutTransitionState(
    val fadeInAlpha: Float,
    val whiteFlashAlpha: Float
)
