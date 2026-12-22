package com.example.data.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

enum class HookSfxType(val id: String, val labelFr: String) {
    NONE("none", "Sans effet"),
    WHOOSH("whoosh", "Whoosh ciné"),
    POP_DING("pop_ding", "Pop & Ding"),
    BASS_DROP("bass_drop", "Impact grave");

    companion object {
        fun fromId(id: String): HookSfxType = entries.firstOrNull { it.id == id } ?: WHOOSH
    }
}

enum class AmbientBedStyle(val id: String, val labelFr: String) {
    NONE("none", "Sans musique"),
    ORIENTAL_PULSE("oriental_pulse", "Rythme DZ"),
    LOFI_CHILL("lofi_chill", "Lo-Fi doux"),
    NEWS_DRIVE("news_drive", "Énergie promo");

    companion object {
        fun fromId(id: String): AmbientBedStyle = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/**
 * Pure-Kotlin, zero-cost procedural sound design engine.
 * Synthesizes crisp 0-3s hook SFX (whoosh, pop/ding, bass impact), subtle CTA chime,
 * and gentle royalty-free ambient music beds with automatic speech ducking and soft limiting.
 */
object SoundDesignMixer {

    fun mixIntoPcm(
        voicePcm: ByteArray,
        sampleRate: Int,
        channels: Int,
        hookSfx: HookSfxType,
        ambientBed: AmbientBedStyle,
        ambientVolume: Float = 0.14f,
        includeCtaChime: Boolean = true
    ): ByteArray {
        if (hookSfx == HookSfxType.NONE && ambientBed == AmbientBedStyle.NONE && !includeCtaChime) {
            return voicePcm
        }
        val safeChannels = channels.coerceAtLeast(1)
        val totalSamples = voicePcm.size / 2
        val totalFrames = totalSamples / safeChannels
        if (totalFrames <= 0 || sampleRate <= 0) return voicePcm

        val inBuf = ByteBuffer.wrap(voicePcm).order(ByteOrder.LITTLE_ENDIAN)
        val outBytes = ByteArray(voicePcm.size)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)

        val rng = Random(213_000) // Deterministic DZ seed for pleasant repeatable textures
        val sfxStartFrame = (sampleRate * 0.03).toInt()
        val durationSec = totalFrames.toDouble() / sampleRate.toDouble()
        val ctaChimeFrame = if (includeCtaChime && durationSec >= 3.5) {
            ((durationSec - 2.2) * sampleRate).toInt().coerceAtLeast(0)
        } else -1

        val bedGainBase = ambientVolume.coerceIn(0f, 0.35f)
        var duckEnvelope = 1.0f

        for (frame in 0 until totalFrames) {
            val tSec = frame.toDouble() / sampleRate.toDouble()

            // Measure voice loudness on current frame for smooth auto-ducking
            var voicePeak = 0f
            val voiceSamples = FloatArray(safeChannels)
            for (ch in 0 until safeChannels) {
                val s = inBuf.short.toFloat() / 32768f
                voiceSamples[ch] = s
                val a = abs(s)
                if (a > voicePeak) voicePeak = a
            }
            val targetDuck = if (voicePeak > 0.06f) 0.42f else 1.0f
            val alpha = if (targetDuck < duckEnvelope) 0.02f else 0.002f
            duckEnvelope += (targetDuck - duckEnvelope) * alpha

            // Smooth fade-in (0.35s) and fade-out (0.65s) for music bed
            val fadeIn = (tSec / 0.35).coerceIn(0.0, 1.0).toFloat()
            val fadeOut = ((durationSec - tSec) / 0.65).coerceIn(0.0, 1.0).toFloat()
            val bedSample = if (ambientBed != AmbientBedStyle.NONE && bedGainBase > 0f) {
                synthesizeBedSample(ambientBed, tSec) * bedGainBase * duckEnvelope * fadeIn * fadeOut
            } else 0f

            // Opening scroll-stopping hook SFX
            val hookSample = if (hookSfx != HookSfxType.NONE && frame >= sfxStartFrame) {
                val localT = (frame - sfxStartFrame).toDouble() / sampleRate.toDouble()
                synthesizeHookSfx(hookSfx, localT, rng)
            } else 0f

            // Subtle positive chime when Follow CTA pill enters near end
            val ctaSample = if (ctaChimeFrame >= 0 && frame >= ctaChimeFrame) {
                val localT = (frame - ctaChimeFrame).toDouble() / sampleRate.toDouble()
                synthesizeCtaChime(localT)
            } else 0f

            for (ch in 0 until safeChannels) {
                val summed = voiceSamples[ch] + bedSample + hookSample + ctaSample
                // Gentle tanh soft clipper avoids harsh digital distortion
                val limited = tanh(summed * 1.04f.toDouble()).toFloat().coerceIn(-0.98f, 0.98f)
                outBuf.putShort((limited * 32767f).toInt().toShort())
            }
        }
        return outBytes
    }

    private fun synthesizeHookSfx(type: HookSfxType, t: Double, rng: Random): Float {
        return when (type) {
            HookSfxType.NONE -> 0f
            HookSfxType.WHOOSH -> {
                if (t > 0.42) return 0f
                val env = sin(PI * (t / 0.42)).toFloat()
                val noise = (rng.nextFloat() * 2f - 1f)
                val sweepFreq = 240.0 + 1850.0 * (t / 0.42)
                val tone = sin(2.0 * PI * sweepFreq * t).toFloat()
                ((noise * 0.28f + tone * 0.16f) * env * env * 0.72f)
            }
            HookSfxType.POP_DING -> {
                var s = 0f
                if (t < 0.09) {
                    val f = 190.0 + 520.0 * (t / 0.09)
                    s += sin(2.0 * PI * f * t).toFloat() * exp(-t * 36.0).toFloat() * 0.42f
                }
                if (t in 0.06..0.55) {
                    val dt = t - 0.06
                    s += (sin(2.0 * PI * 1046.5 * dt) + 0.35 * sin(2.0 * PI * 2093.0 * dt)).toFloat() *
                        exp(-dt * 7.5).toFloat() * 0.22f
                }
                s
            }
            HookSfxType.BASS_DROP -> {
                if (t > 0.55) return 0f
                val f = 135.0 * exp(-t * 3.8) + 46.0
                val body = sin(2.0 * PI * f * t).toFloat() * exp(-t * 5.2).toFloat()
                val click = if (t < 0.03) (rng.nextFloat() * 2f - 1f) * exp(-t * 95.0).toFloat() * 0.18f else 0f
                body * 0.46f + click
            }
        }
    }

    private fun synthesizeCtaChime(t: Double): Float {
        if (t > 0.40) return 0f
        val tone1 = sin(2.0 * PI * 784.0 * t).toFloat() * exp(-t * 9.0).toFloat()
        val tone2 = if (t > 0.08) {
            val dt = t - 0.08
            sin(2.0 * PI * 1174.7 * dt).toFloat() * exp(-dt * 9.0).toFloat()
        } else 0f
        return (tone1 * 0.14f + tone2 * 0.15f)
    }

    private fun synthesizeBedSample(style: AmbientBedStyle, t: Double): Float {
        return when (style) {
            AmbientBedStyle.NONE -> 0f
            AmbientBedStyle.ORIENTAL_PULSE -> {
                // Warm Hijaz-inspired soft chordal pulse (A - Bb - C# - D flavor) at ~100 BPM
                val beat = (t * 1.666) % 1.0
                val bar = ((t * 1.666) / 4.0).toInt() % 4
                val rootFreq = when (bar) {
                    0 -> 220.0   // A3
                    1 -> 233.08  // Bb3
                    2 -> 277.18  // C#4
                    else -> 220.0
                }
                val fifth = rootFreq * 1.498
                val pad = (sin(2.0 * PI * rootFreq * t) * 0.55 +
                    sin(2.0 * PI * fifth * t) * 0.30).toFloat()
                val softPulse = exp(-beat * 5.0).toFloat() * sin(2.0 * PI * 82.0 * beat).toFloat() * 0.65f
                val step = ((t * 3.332) % 1.0)
                val pluckEnv = exp(-step * 9.0).toFloat()
                val pluckFreq = when (((t * 3.332).toInt()) % 4) {
                    0 -> rootFreq * 2.0
                    1 -> rootFreq * 2.119
                    2 -> rootFreq * 2.52
                    else -> rootFreq * 2.0
                }
                val pluck = sin(2.0 * PI * pluckFreq * t).toFloat() * pluckEnv * 0.25f
                (pad * 0.28f + softPulse * 0.42f + pluck)
            }
            AmbientBedStyle.LOFI_CHILL -> {
                // Gentle mellow triad progression at ~75 BPM
                val bar = ((t * 1.25) / 4.0).toInt() % 4
                val notes = when (bar) {
                    0 -> doubleArrayOf(261.63, 329.63, 392.00) // C maj
                    1 -> doubleArrayOf(220.00, 261.63, 329.63) // A min
                    2 -> doubleArrayOf(174.61, 220.00, 261.63) // F maj
                    else -> doubleArrayOf(196.00, 246.94, 293.66) // G maj
                }
                val sway = (0.78 + 0.22 * sin(2.0 * PI * 0.4 * t)).toFloat()
                var sum = 0.0
                for (f in notes) sum += sin(2.0 * PI * f * t)
                (sum / 3.0).toFloat() * sway * 0.55f
            }
            AmbientBedStyle.NEWS_DRIVE -> {
                // Crisp upbeat promotional pulse at ~120 BPM
                val beat = (t * 2.0) % 1.0
                val halfBeat = (t * 4.0) % 1.0
                val kick = exp(-beat * 9.0).toFloat() * sin(2.0 * PI * 98.0 * beat).toFloat() * 0.65f
                val sub = sin(2.0 * PI * 146.83 * t).toFloat() * exp(-halfBeat * 7.0).toFloat() * 0.28f
                val sparkle = sin(2.0 * PI * 587.33 * t).toFloat() * exp(-halfBeat * 14.0).toFloat() * 0.14f
                kick + sub + sparkle
            }
        }
    }
}
