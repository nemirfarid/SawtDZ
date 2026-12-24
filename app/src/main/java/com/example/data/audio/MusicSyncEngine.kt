package com.example.data.audio

import com.example.data.model.ReelVideoOptions
import com.example.data.model.SlideFrameState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

data class ShotSegment(
    val imageIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val syncedToBeat: Boolean
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1L)
}

data class MusicSyncSummary(
    val musicDurationMs: Long,
    val effectiveVideoDurationMs: Long,
    val voiceDurationMs: Long,
    val hasSilentTail: Boolean,
    val exceedsInstagramLimit: Boolean,
    val fadeOutMs: Long,
    val recommendedExtraSeconds: Int
)

/**
 * Pure-Kotlin music-sync engine (100% JVM unit-testable, zero paid APIs):
 * - Formats mm:ss durations
 * - Detects musical energy/onset beats directly from decoded 16-bit LE PCM
 *   (native Android equivalent of Web Audio API onset analysis)
 * - Generates 1–2s beat-synced shot plans with non-repeating image reuse
 * - Computes effective MP4 duration, silent-voice-tail warnings, and 90s Reels caps
 */
object MusicSyncEngine {
    const val INSTAGRAM_REELS_MAX_MS = 90_000L
    const val DEFAULT_FADE_OUT_MS = 2_000L
    const val MIN_SHOT_MS = 1_000L
    const val MAX_SHOT_MS = 2_000L
    private const val SILENT_TAIL_TOLERANCE_MS = 500L

    fun formatDurationMmSs(durationMs: Long): String {
        val totalSec = (durationMs.coerceAtLeast(0L) + 500L) / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "$mins:${secs.toString().padStart(2, '0')}"
    }

    fun evaluateSync(
        voiceDurationMs: Long,
        musicDurationMs: Long,
        matchVideoToMusic: Boolean,
        trimMusicToVoiceEnd: Boolean,
        trimMusicTo90s: Boolean,
        musicStartOffsetMs: Long = 0L
    ): MusicSyncSummary {
        val safeVoice = voiceDurationMs.coerceAtLeast(1_000L)
        val rawMusic = musicDurationMs.coerceAtLeast(0L)
        val safeOffset = if (rawMusic > 1_000L) musicStartOffsetMs.coerceIn(0L, rawMusic - 1_000L) else 0L
        val safeMusic = (rawMusic - safeOffset).coerceAtLeast(0L)
        val exceeds90 = safeMusic > INSTAGRAM_REELS_MAX_MS

        val effectiveDuration = when {
            !matchVideoToMusic || safeMusic <= 0L -> safeVoice
            trimMusicToVoiceEnd -> safeVoice
            trimMusicTo90s && exceeds90 -> INSTAGRAM_REELS_MAX_MS
            else -> safeMusic
        }

        val hasTail = matchVideoToMusic &&
            !trimMusicToVoiceEnd &&
            effectiveDuration > safeVoice + SILENT_TAIL_TOLERANCE_MS

        val fadeOutMs = when {
            trimMusicToVoiceEnd -> DEFAULT_FADE_OUT_MS
            trimMusicTo90s && exceeds90 -> DEFAULT_FADE_OUT_MS
            else -> 650L
        }

        val extraSec = if (hasTail) {
            ((effectiveDuration - safeVoice) / 1000L).toInt().coerceAtLeast(1)
        } else 0

        return MusicSyncSummary(
            musicDurationMs = safeMusic,
            effectiveVideoDurationMs = effectiveDuration,
            voiceDurationMs = safeVoice,
            hasSilentTail = hasTail,
            exceedsInstagramLimit = exceeds90 && !trimMusicTo90s && !trimMusicToVoiceEnd,
            fadeOutMs = fadeOutMs,
            recommendedExtraSeconds = extraSec
        )
    }

    fun shiftBeatsForOffset(beatsMs: List<Long>, startOffsetMs: Long): List<Long> {
        if (startOffsetMs <= 0L) return beatsMs
        return beatsMs.mapNotNull { t ->
            val shifted = t - startOffsetMs
            if (shifted >= 0L) shifted else null
        }
    }

    fun computeEffectiveVideoDurationMs(
        voiceDurationMs: Long,
        options: ReelVideoOptions
    ): Long {
        if (options.customMusicUri.isNullOrBlank()) return voiceDurationMs.coerceAtLeast(1_000L)
        return evaluateSync(
            voiceDurationMs = voiceDurationMs,
            musicDurationMs = options.musicDurationMs,
            matchVideoToMusic = options.matchVideoToMusic,
            trimMusicToVoiceEnd = options.trimMusicToVoiceEnd,
            trimMusicTo90s = options.trimMusicTo90s,
            musicStartOffsetMs = options.musicStartOffsetMs
        ).effectiveVideoDurationMs
    }

    /**
     * Detects rhythmic strong beats / onsets from 16-bit LE PCM audio using a sliding
     * spectral-free RMS energy flux detector with adaptive local thresholding.
     */
    fun detectBeatTimestampsMs(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int,
        maxDurationMs: Long = 95_000L
    ): List<Long> {
        val safeChannels = channels.coerceAtLeast(1)
        val safeRate = sampleRate.coerceAtLeast(8_000)
        val bytesPerFrame = safeChannels * 2
        val totalFrames = (pcmBytes.size / bytesPerFrame)
        val hopFrames = (safeRate * 50) / 1000 // 50 ms hops
        if (totalFrames < hopFrames * 8) return emptyList()

        val maxFrames = minOf(totalFrames, ((safeRate.toLong() * maxDurationMs) / 1000L).toInt())
        val numHops = maxFrames / hopFrames
        if (numHops < 6) return emptyList()

        val buf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        val energies = FloatArray(numHops)
        for (h in 0 until numHops) {
            val startFrame = h * hopFrames
            var sumSq = 0.0
            // Subsample slightly for instant execution on long 90s tracks
            val step = maxOf(1, hopFrames / 128)
            var count = 0
            var f = startFrame
            val endFrame = startFrame + hopFrames
            while (f < endFrame) {
                val byteIdx = f * bytesPerFrame
                if (byteIdx + 1 < pcmBytes.size) {
                    val sample = buf.getShort(byteIdx).toFloat() / 32768f
                    sumSq += (sample * sample)
                    count++
                }
                f += step
            }
            energies[h] = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
        }

        // Positive energy onset flux (kick / snare / drop hits)
        val flux = FloatArray(numHops)
        for (h in 1 until numHops) {
            val diff = energies[h] - energies[h - 1]
            flux[h] = if (diff > 0f) diff else 0f
        }

        val windowHalf = 12 // ~1.2 s moving average window
        val minSpacingHops = 8 // 400 ms min between consecutive beats (<= 150 BPM)
        val beats = mutableListOf<Long>()
        var lastBeatHop = -minSpacingHops

        for (h in 1 until numHops - 1) {
            val winStart = maxOf(0, h - windowHalf)
            val winEnd = minOf(numHops - 1, h + windowHalf)
            var avg = 0f
            for (k in winStart..winEnd) avg += flux[k]
            avg /= (winEnd - winStart + 1).toFloat()

            val threshold = maxOf(0.015f, avg * 1.65f)
            val isPeak = flux[h] >= flux[h - 1] && flux[h] >= flux[h + 1]
            if (isPeak && flux[h] > threshold && (h - lastBeatHop) >= minSpacingHops) {
                beats.add((h * 50L))
                lastBeatHop = h
            }
        }
        return beats
    }

    /**
     * Generates a 1–2 second dynamic shot schedule across [totalDurationMs].
     * - Snaps cuts to detected musical beats inside [minShotMs, maxShotMs] when available.
     * - Never stretches a shot past [maxShotMs]; when fewer images are supplied, reuses them
     *   in a shuffled/shifted pass order avoiding identical consecutive images.
     */
    fun buildShotPlan(
        totalDurationMs: Long,
        imageCount: Int,
        beatTimestampsMs: List<Long> = emptyList(),
        minShotMs: Long = MIN_SHOT_MS,
        maxShotMs: Long = MAX_SHOT_MS
    ): List<ShotSegment> {
        val safeDuration = totalDurationMs.coerceAtLeast(1_000L)
        val safeImages = imageCount.coerceAtLeast(1)
        val sortedBeats = beatTimestampsMs.filter { it in 1 until safeDuration }.distinct().sorted()

        val cuts = mutableListOf<Pair<Long, Boolean>>() // (cutEndMs, syncedToBeat)
        var cursor = 0L

        while (cursor < safeDuration) {
            val remaining = safeDuration - cursor
            if (remaining <= maxShotMs) {
                cuts.add(safeDuration to false)
                break
            }
            val windowMin = cursor + minShotMs
            val windowMax = cursor + maxShotMs
            // Prefer beat nearest the energetic sweet spot (1.5s) within [1s, 2s]
            val targetMs = cursor + (minShotMs + maxShotMs) / 2L
            val candidateBeats = sortedBeats.filter { it in windowMin..windowMax }
            val chosenBeat = candidateBeats.minByOrNull { kotlin.math.abs(it - targetMs) }

            val nextCut = if (chosenBeat != null && (safeDuration - chosenBeat) >= 700L) {
                chosenBeat to true
            } else {
                val balanced = if (remaining < maxShotMs + minShotMs) {
                    cursor + (remaining / 2L).coerceIn(minShotMs, maxShotMs)
                } else {
                    targetMs
                }
                balanced.coerceAtMost(safeDuration) to false
            }
            cuts.add(nextCut)
            cursor = nextCut.first
        }

        val imageOrder = buildNonRepeatingOrder(safeImages, cuts.size)
        var start = 0L
        return cuts.mapIndexed { idx, (end, onBeat) ->
            val seg = ShotSegment(
                imageIndex = imageOrder[idx],
                startMs = start,
                endMs = end.coerceAtLeast(start + 1L),
                syncedToBeat = onBeat
            )
            start = end
            seg
        }
    }

    /**
     * Reuses images across passes in an alternate order so no two adjacent shots
     * repeat the same image when [imageCount] >= 2.
     */
    private fun buildNonRepeatingOrder(imageCount: Int, shotCount: Int): List<Int> {
        if (imageCount <= 1) return List(shotCount) { 0 }
        val result = mutableListOf<Int>()
        var pass = 0
        while (result.size < shotCount) {
            val passOrder = when (pass % 3) {
                0 -> (0 until imageCount).toList()
                1 -> (0 until imageCount).reversed()
                else -> (0 until imageCount).map { (it * 2 + 1) % imageCount }.distinct().let { base ->
                    if (base.size == imageCount) base else (0 until imageCount).map { (it + 1) % imageCount }
                }
            }
            val ordered = if (result.isNotEmpty() && passOrder.first() == result.last()) {
                passOrder.drop(1) + passOrder.first()
            } else {
                passOrder
            }
            result.addAll(ordered)
            pass++
        }
        return result.take(shotCount)
    }

    /**
     * Resolves the active shot (mapped to actual image indices), crossfade alpha, and local
     * Ken Burns progress at [positionMs].
     */
    fun shotStateAt(
        shots: List<ShotSegment>,
        positionMs: Long,
        crossfadeFractionOfShot: Float = 0.22f
    ): SlideFrameState {
        if (shots.isEmpty()) {
            return SlideFrameState(0, 0, 0f, 0f)
        }
        val clampedPos = positionMs.coerceIn(0L, shots.last().endMs)
        val shotIdx = shots.indexOfFirst { clampedPos in it.startMs..it.endMs }
            .takeIf { it >= 0 } ?: shots.lastIndex
        val shot = shots[shotIdx]
        val localProgress = ((clampedPos - shot.startMs).toFloat() / shot.durationMs.toFloat()).coerceIn(0f, 1f)
        val fadeStart = 1f - crossfadeFractionOfShot.coerceIn(0.08f, 0.35f)
        val nextShot = shots.getOrNull(shotIdx + 1)
        val blend = if (nextShot != null && localProgress >= fadeStart) {
            ((localProgress - fadeStart) / (1f - fadeStart)).coerceIn(0f, 1f)
        } else 0f

        return SlideFrameState(
            currentIndex = shot.imageIndex,
            nextIndex = nextShot?.imageIndex ?: shot.imageIndex,
            blendAlpha = blend,
            slideProgress = localProgress
        )
    }
}
