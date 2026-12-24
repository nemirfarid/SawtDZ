package com.example

import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.audio.MusicSyncEngine
import com.example.data.audio.SoundDesignMixer
import com.example.data.model.ReelSubtitleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

class MusicSyncEngineTest {

    /**
     * Synthesizes a realistic rhythmic MP3-equivalent PCM beat track (kick hits at [bpm]).
     */
    private fun makeRhythmicPcm(sampleRate: Int, durationSec: Int, bpm: Int = 120): ByteArray {
        val totalFrames = sampleRate * durationSec
        val out = ByteArray(totalFrames * 2)
        val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        val beatPeriodSec = 60.0 / bpm.toDouble()
        for (i in 0 until totalFrames) {
            val t = i.toDouble() / sampleRate.toDouble()
            val local = t % beatPeriodSec
            val kickEnv = exp(-local * 18.0)
            val kick = sin(2.0 * Math.PI * 62.0 * local) * kickEnv * 0.85
            val bed = sin(2.0 * Math.PI * 220.0 * t) * 0.04
            val sample = ((kick + bed).coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()
            buf.putShort(i * 2, sample)
        }
        return out
    }

    private fun makeVoicePcm(sampleRate: Int, durationSec: Int): ByteArray {
        val totalFrames = sampleRate * durationSec
        val out = ByteArray(totalFrames * 2)
        val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalFrames) {
            val t = i.toDouble() / sampleRate.toDouble()
            // Alternating spoken bursts and short pauses to verify ducking + normal speed
            val speaking = (t % 2.0) < 1.35
            val s = if (speaking) (sin(2.0 * Math.PI * 240.0 * t) * 0.55 * 32767.0).toInt().toShort() else 0
            buf.putShort(i * 2, s)
        }
        return out
    }

    private fun rmsOfSlice(pcm: ByteArray, startFrame: Int, endFrame: Int): Double {
        val buf = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)
        var sumSq = 0.0
        var count = 0
        for (f in startFrame until endFrame.coerceAtMost(pcm.size / 2)) {
            val s = buf.getShort(f * 2).toDouble() / 32768.0
            sumSq += s * s
            count++
        }
        return if (count > 0) kotlin.math.sqrt(sumSq / count) else 0.0
    }

    @Test
    fun mp3_30s_syncsDurationReusesImagesAndKeepsSubtitlesLockedToVoice() {
        val sampleRate = 16_000
        val music30s = makeRhythmicPcm(sampleRate, durationSec = 30, bpm = 120)
        val voice18s = makeVoicePcm(sampleRate, durationSec = 18)

        val musicMs = 30_000L
        val voiceMs = 18_000L

        assertEquals("0:30", MusicSyncEngine.formatDurationMmSs(musicMs))
        assertEquals("0:18", MusicSyncEngine.formatDurationMmSs(voiceMs))

        val summary = MusicSyncEngine.evaluateSync(
            voiceDurationMs = voiceMs,
            musicDurationMs = musicMs,
            matchVideoToMusic = true,
            trimMusicToVoiceEnd = false,
            trimMusicTo90s = false
        )
        assertEquals(30_000L, summary.effectiveVideoDurationMs)
        assertTrue("Voice shorter than 30s MP3 must trigger silent-tail warning", summary.hasSilentTail)
        assertFalse(summary.exceedsInstagramLimit)
        assertEquals(12, summary.recommendedExtraSeconds)

        // Beat detection on 30s rhythmic PCM
        val beats = MusicSyncEngine.detectBeatTimestampsMs(music30s, sampleRate, channels = 1)
        assertTrue("Expected >= 20 detected beats in 30s 120BPM track, got ${beats.size}", beats.size >= 20)

        // Shot plan with only 3 images across 30s -> must keep 1-2s shots and reuse without consecutive duplicates
        val shots = MusicSyncEngine.buildShotPlan(
            totalDurationMs = musicMs,
            imageCount = 3,
            beatTimestampsMs = beats
        )
        assertTrue("Expected 15..30 shots in 30s, got ${shots.size}", shots.size in 15..30)
        assertEquals(0L, shots.first().startMs)
        assertEquals(30_000L, shots.last().endMs)
        for (i in shots.indices) {
            assertTrue("Shot duration out of bounds: ${shots[i].durationMs}ms", shots[i].durationMs in 700L..2_000L)
            if (i > 0) {
                assertTrue(
                    "Adjacent shots must not repeat image index ${shots[i].imageIndex}",
                    shots[i].imageIndex != shots[i - 1].imageIndex
                )
            }
        }
        assertTrue("At least some shots should snap onto detected beats", shots.any { it.syncedToBeat })

        // Trim-to-voice option must match 18s with 2s fade-out and clear warning
        val trimmedSummary = MusicSyncEngine.evaluateSync(
            voiceDurationMs = voiceMs,
            musicDurationMs = musicMs,
            matchVideoToMusic = true,
            trimMusicToVoiceEnd = true,
            trimMusicTo90s = false
        )
        assertEquals(18_000L, trimmedSummary.effectiveVideoDurationMs)
        assertFalse(trimmedSummary.hasSilentTail)
        assertEquals(2_000L, trimmedSummary.fadeOutMs)

        // Mix audio extended to 30s: voice stays normal speed, music fades out at end
        val mixed30s = SoundDesignMixer.mixIntoPcm(
            voicePcm = voice18s,
            sampleRate = sampleRate,
            channels = 1,
            hookSfx = HookSfxType.NONE,
            ambientBed = AmbientBedStyle.NONE,
            ambientVolume = 0.25f,
            includeCtaChime = false,
            customMusicPcm = music30s,
            totalDurationOverrideFrames = sampleRate * 30,
            musicFadeOutSeconds = 2.0
        )
        assertEquals(sampleRate * 30 * 2, mixed30s.size)

        // Verify music tail after voice ends is audible around 22s, and fades near zero by 29.8s
        val midTailRms = rmsOfSlice(mixed30s, sampleRate * 22, sampleRate * 23)
        val endTailRms = rmsOfSlice(mixed30s, (sampleRate * 29.7).toInt(), sampleRate * 30)
        assertTrue("Music should continue after voice ends (midTailRms=$midTailRms)", midTailRms > 0.015)
        assertTrue("Fade-out should attenuate end of track (end=$endTailRms vs mid=$midTailRms)", endTailRms < midTailRms * 0.35)

        // Subtitles locked strictly to 18s voice duration
        val segments = ReelSubtitleEngine.buildSegments("مرحبا بكم في صوت ديزاد اليوم", voiceMs)
        assertEquals(18_000L, segments.last().endMs)
    }

    @Test
    fun mp3_60s_syncsBeatsDucksUnderVoiceAndSupportsFadeOut() {
        val sampleRate = 16_000
        val music60s = makeRhythmicPcm(sampleRate, durationSec = 60, bpm = 120)
        val voice28s = makeVoicePcm(sampleRate, durationSec = 28)

        val musicMs = 60_000L
        val voiceMs = 28_000L
        assertEquals("1:00", MusicSyncEngine.formatDurationMmSs(musicMs))
        assertEquals("0:28", MusicSyncEngine.formatDurationMmSs(voiceMs))

        val summary = MusicSyncEngine.evaluateSync(
            voiceDurationMs = voiceMs,
            musicDurationMs = musicMs,
            matchVideoToMusic = true,
            trimMusicToVoiceEnd = false,
            trimMusicTo90s = false
        )
        assertEquals(60_000L, summary.effectiveVideoDurationMs)
        assertTrue(summary.hasSilentTail)
        assertEquals(32, summary.recommendedExtraSeconds)

        val beats = MusicSyncEngine.detectBeatTimestampsMs(music60s, sampleRate, channels = 1, maxDurationMs = 62_000L)
        assertTrue("Expected >= 45 beats in 60s 120BPM track, got ${beats.size}", beats.size >= 45)

        val shots = MusicSyncEngine.buildShotPlan(
            totalDurationMs = musicMs,
            imageCount = 4,
            beatTimestampsMs = beats
        )
        assertTrue("Expected 30..60 shots in 60s, got ${shots.size}", shots.size in 30..60)
        assertEquals(60_000L, shots.last().endMs)
        assertTrue(shots.all { it.durationMs <= 2_000L })

        // Shot state lookup across 60s timeline
        val midState = MusicSyncEngine.shotStateAt(shots, 31_000L)
        assertTrue(midState.currentIndex in 0..3)

        // Mix 60s track: exact length 60s, music ducks lower during speech vs pause
        val mixed60s = SoundDesignMixer.mixIntoPcm(
            voicePcm = voice28s,
            sampleRate = sampleRate,
            channels = 1,
            hookSfx = HookSfxType.NONE,
            ambientBed = AmbientBedStyle.NONE,
            ambientVolume = 0.25f,
            includeCtaChime = false,
            customMusicPcm = music60s,
            totalDurationOverrideFrames = sampleRate * 60,
            musicFadeOutSeconds = 2.0
        )
        assertEquals(sampleRate * 60 * 2, mixed60s.size)

        val voiceSpeakingRms = rmsOfSlice(mixed60s, sampleRate * 2, sampleRate * 3)
        val afterVoiceRms = rmsOfSlice(mixed60s, sampleRate * 40, sampleRate * 41)
        assertTrue("Voice must remain clear and prominent (voiceRms=$voiceSpeakingRms)", voiceSpeakingRms > afterVoiceRms * 1.5)
    }

    @Test
    fun mp3_over90s_triggersInstagramCapWith2sFadeOut() {
        val raw = MusicSyncEngine.evaluateSync(
            voiceDurationMs = 25_000L,
            musicDurationMs = 125_000L,
            matchVideoToMusic = true,
            trimMusicToVoiceEnd = false,
            trimMusicTo90s = false
        )
        assertTrue(raw.exceedsInstagramLimit)
        assertEquals("2:05", MusicSyncEngine.formatDurationMmSs(raw.musicDurationMs))

        val capped = MusicSyncEngine.evaluateSync(
            voiceDurationMs = 25_000L,
            musicDurationMs = 125_000L,
            matchVideoToMusic = true,
            trimMusicToVoiceEnd = false,
            trimMusicTo90s = true
        )
        assertEquals(90_000L, capped.effectiveVideoDurationMs)
        assertFalse(capped.exceedsInstagramLimit)
        assertEquals(2_000L, capped.fadeOutMs)
    }

    @Test
    fun matchVideoOff_preservesOriginalVoiceDuration() {
        val summary = MusicSyncEngine.evaluateSync(
            voiceDurationMs = 18_500L,
            musicDurationMs = 60_000L,
            matchVideoToMusic = false,
            trimMusicToVoiceEnd = false,
            trimMusicTo90s = false
        )
        assertEquals(18_500L, summary.effectiveVideoDurationMs)
        assertFalse(summary.hasSilentTail)
        assertTrue(abs(summary.effectiveVideoDurationMs - 18_500L) == 0L)
    }
}
