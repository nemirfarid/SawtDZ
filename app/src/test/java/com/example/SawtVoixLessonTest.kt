package com.example

import com.example.data.audio.WavAudioUtils
import com.example.data.voice.LessonAudioAssembler
import com.example.data.voice.LessonLanguage
import com.example.data.voice.LessonScript
import com.example.data.voice.PcmChunk
import com.example.data.voice.RoleVoiceConfig
import com.example.data.voice.SawtPcClient
import com.example.data.voice.SawtVoiceDefaults
import com.example.data.voice.VoiceRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SawtVoixLessonTest {

    @Test
    fun parse_roles_pauses_comments_and_vowels() {
        val script = """
            # titre
            maitresse | السَّلامُ عَلَيْكُمْ
            salma | أَنا سَلْمى.
            Amine | Hi, I'm Amine!
            pause | 2,5
            maitresse-sansvoyelles | العَلَمُ
            une ligne sans barre
            inconnu | texte
            amine |
        """.trimIndent()
        val r = LessonScript.parse(script)
        val spoken = r.spokenLines
        assertEquals(6, spoken.size)
        assertEquals(VoiceRole.MAITRESSE, spoken[0].role)
        assertEquals(VoiceRole.SALMA, spoken[1].role)
        assertEquals(VoiceRole.AMINE, spoken[2].role)
        assertEquals("العلم", spoken[3].spokenText)
        assertTrue(spoken[3].stripVowels)
        assertEquals(VoiceRole.MAITRESSE, spoken[4].role)
        assertEquals(VoiceRole.MAITRESSE, spoken[5].role) // voix inconnue -> maîtresse
        assertEquals(2500L, r.lines.first { it.isPause }.pauseMs)
        assertEquals(2, r.warnings.size)
        assertEquals((1..6).toList(), spoken.map { it.number })
    }

    @Test
    fun cache_key_changes_with_voice_settings() {
        val line = LessonScript.parse("maitresse | مرحبا").spokenLines.first()
        val a = RoleVoiceConfig(pcVoiceId = "nibras-maitresse.wav", pcModel = "msa")
        val k1 = LessonScript.cacheKey(line, LessonLanguage.ARABIC, a)
        assertEquals(k1, LessonScript.cacheKey(line, LessonLanguage.ARABIC, a.copy()))
        assertNotEquals(k1, LessonScript.cacheKey(line, LessonLanguage.ARABIC, a.copy(pitch = 1.4f)))
        assertNotEquals(k1, LessonScript.cacheKey(line, LessonLanguage.FRENCH, a))
    }

    private fun wav(samples: Int, rate: Int, channels: Int = 1): ByteArray {
        val bb = ByteBuffer.allocate(samples * 2 * channels).order(ByteOrder.LITTLE_ENDIAN)
        repeat(samples * channels) { bb.putShort(1000) }
        return WavAudioUtils.wrapPcmAsWav(bb.array(), rate, channels, 16)
    }

    @Test
    fun decode_resample_and_assemble_with_subtitles() {
        val stereo = LessonAudioAssembler.decodeWav(wav(22050, 22050, channels = 2))
        assertEquals(22050, stereo.sampleRate)
        assertEquals(22050, stereo.pcm.size)
        assertEquals(24000, LessonAudioAssembler.resample(stereo).size)

        val lines = LessonScript.parse("maitresse | أ\npause | 1\nsalma | ب").lines
        val items = lines.map { l -> l to (if (l.isPause) null else PcmChunk(ShortArray(24000) { 500 }, 24000)) }
        val out = LessonAudioAssembler.assemble(items, gapMs = 700L, leadInMs = 400L)
        // 0,4 s + 1 s + pause 1 s + 1 s + fin 0,6 s = 4 s
        assertEquals(4000L, out.durationMs)
        assertEquals(2, out.segments.size)
        assertEquals(400L, out.segments[0].startMs)
        assertEquals(1400L, out.segments[0].endMs)
        assertEquals(2400L, out.segments[1].startMs)
        assertEquals(44 + 4 * 24000 * 2, out.wavBytes.size)
    }

    @Test
    fun pc_address_and_state_parsing() {
        assertEquals("http://192.168.1.20:7860", SawtPcClient.normalizeAddress(" 192.168.1.20 "))
        assertEquals("http://192.168.1.20:8000", SawtPcClient.normalizeAddress("http://192.168.1.20:8000/"))
        listOf("127.0.0.1:7860", "http://localhost:7860", "0.0.0.0").forEach { bad ->
            val msg = runCatching { SawtPcClient.normalizeAddress(bad) }.exceptionOrNull()?.message.orEmpty()
            assertTrue("refusé : $bad", msg.contains("192.168."))
        }
    }

    @Test
    fun children_voices_are_higher_on_phone() {
        val c = SawtVoiceDefaults.forRole(LessonLanguage.ARABIC, VoiceRole.SALMA)
        assertTrue(SawtVoiceDefaults.phonePitch(VoiceRole.SALMA, c) >= 1.6f)
        assertTrue(SawtVoiceDefaults.phonePitch(VoiceRole.AMINE, c) >= 1.4f)
        assertEquals(1.0f, SawtVoiceDefaults.phonePitch(VoiceRole.MAITRESSE, c.copy(pitch = 1.0f)))
        assertEquals("fr", SawtVoiceDefaults.forRole(LessonLanguage.FRENCH, VoiceRole.AMINE).pcModel)
        assertTrue(SawtVoiceDefaults.forRole(LessonLanguage.ENGLISH, VoiceRole.SALMA).pitch > 1.2f)
    }

    @Test
    fun bundled_lessons_parse_in_three_languages() {
        val dir = listOf(File("src/main/assets/lecons"), File("app/src/main/assets/lecons")).first { it.exists() }
        listOf("ar", "fr", "en").forEach { lang ->
            val r = LessonScript.parse(File(dir, "nibras-cours1-$lang.txt").readText())
            assertEquals("leçon $lang", 106, r.spokenLines.size)
            assertTrue("leçon $lang : ${r.warnings}", r.warnings.isEmpty())
            assertFalse(r.spokenLines.any { it.text.isBlank() })
        }
    }

    @Test
    fun switching_to_fast_darija_picks_a_fixed_voice_and_back() {
        val base = SawtVoiceDefaults.forRole(LessonLanguage.DARIJA, VoiceRole.MAITRESSE)
        val rapide = SawtVoiceDefaults.withModel(base, "rapide", LessonLanguage.DARIJA, VoiceRole.MAITRESSE)
        assertEquals("rapide", rapide.pcModel)
        assertEquals("dz:loubna", rapide.pcVoiceId)
        val hd = SawtVoiceDefaults.withModel(rapide, "harrachi", LessonLanguage.DARIJA, VoiceRole.MAITRESSE)
        assertEquals("harrachi", hd.pcModel)
        assertFalse(hd.pcVoiceId.startsWith("dz:"))
        val kept = SawtVoiceDefaults.withModel(rapide.copy(pcVoiceId = "dz:rawi"), "rapide", LessonLanguage.DARIJA, VoiceRole.MAITRESSE)
        assertEquals("dz:rawi", kept.pcVoiceId)
    }
}
