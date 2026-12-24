package com.example

import com.example.data.audio.WavAudioUtils
import com.example.data.model.DialogueAudioStitcher
import com.example.data.model.DialoguePresetCatalog
import com.example.data.model.ReelSubtitleEngine
import com.example.data.model.SubtitleSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class DialogueAndKaraokeTest {

    private fun makeSineWav(sampleRate: Int, durationMs: Int): ByteArray {
        val sampleCount = (sampleRate * durationMs) / 1000
        val pcm = ByteArray(sampleCount * 2)
        for (i in 0 until sampleCount) {
            val s = (sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 12000.0).toInt().toShort()
            pcm[i * 2] = (s.toInt() and 0xFF).toByte()
            pcm[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
        }
        return WavAudioUtils.wrapPcmAsWav(pcm, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)
    }

    @Test
    fun karaokeWordPop_peaksAtOnsetAndSettles() {
        val seg = SubtitleSegment("حبّس كلش وشوف هادي اليوم", startMs = 0L, endMs = 2000L)
        val idxStart = ReelSubtitleEngine.activeWordIndexAt(seg, 20L)
        assertEquals(0, idxStart)
        val localOnset = ReelSubtitleEngine.activeWordLocalProgress(seg, idxStart, 70L)
        val scaleOnset = ReelSubtitleEngine.karaokeWordPopScale(localOnset)
        val scaleSettle = ReelSubtitleEngine.karaokeWordPopScale(0.85f)
        assertTrue("Expected onset pop > settle scale, got $scaleOnset vs $scaleSettle", scaleOnset > scaleSettle)
        assertTrue("Settle scale should remain slightly emphasized", scaleSettle >= 1.04f && scaleSettle <= 1.08f)
        assertTrue("Peak pop should never exceed 1.20x", ReelSubtitleEngine.karaokeWordPopScale(0.18f) <= 1.20f)
    }

    @Test
    fun dialogueStitcher_mergesMultipleVoicesWithNaturalPause() {
        val wavA = makeSineWav(sampleRate = 24000, durationMs = 500)
        val wavB = makeSineWav(sampleRate = 16000, durationMs = 600) // mismatched rate exercises resampling
        val merged = DialogueAudioStitcher.mergeDialogueWavTracks(
            wavTracks = listOf(wavA, wavB),
            pauseMs = 260L,
            targetSampleRate = 24000
        )
        assertEquals(24000, merged.sampleRateHz)
        // Expected ~500 + 260 + 600 = 1360ms (+/- 30ms)
        assertTrue("Unexpected merged duration: ${merged.durationMs}", merged.durationMs in 1320L..1400L)
        assertEquals('R'.code.toByte(), merged.wavBytes[0])
        assertEquals('I'.code.toByte(), merged.wavBytes[1])
        assertEquals('F'.code.toByte(), merged.wavBytes[2])
        assertEquals('F'.code.toByte(), merged.wavBytes[3])
    }

    @Test
    fun dialoguePresets_haveValidAlternatingArabicLines() {
        assertTrue(DialoguePresetCatalog.presets.size >= 4)
        for (preset in DialoguePresetCatalog.presets) {
            assertTrue(preset.starterLines.size >= 4)
            val combinedAr = DialogueAudioStitcher.buildCombinedArabicScript(preset.starterLines)
            assertTrue("Preset ${preset.id} should contain Arabic Darija", combinedAr.any { it in '\u0600'..'\u06FF' })
        }
    }
}
