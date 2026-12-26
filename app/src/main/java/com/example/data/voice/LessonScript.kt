package com.example.data.voice

import com.example.data.model.SubtitleSegment
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

/**
 * Une ligne d'un script de leçon. Format accepté (une phrase par ligne) :
 *   maitresse | السَّلامُ عَلَيْكُمْ يا أَصْدِقائي الصِّغار!
 *   salma | أَنا سَلْمى.
 *   maitresse-sansvoyelles | texte lu sans tachkil
 *   pause | 3            (3 secondes de silence)
 *   # commentaire        (ignoré)
 * Une ligne sans « | » est lue par la maîtresse.
 */
data class LessonLine(
    val number: Int,
    val role: VoiceRole,
    val text: String,
    val stripVowels: Boolean = false,
    val pauseMs: Long = 0L
) {
    val isPause: Boolean get() = pauseMs > 0L && text.isEmpty()

    /** Texte réellement lu (sans tachkil si demandé). */
    val spokenText: String get() = if (stripVowels) LessonScript.stripTashkeel(text) else text
}

data class LessonParseResult(val lines: List<LessonLine>, val warnings: List<String>) {
    val spokenLines: List<LessonLine> get() = lines.filter { !it.isPause }
}

object LessonScript {
    private val TASHKEEL = Regex("[\\u064B-\\u0652\\u0670]")
    const val SUFFIX_NO_VOWELS = "-sansvoyelles"

    fun stripTashkeel(text: String): String = TASHKEEL.replace(text, "")

    fun parse(script: String): LessonParseResult {
        val lines = mutableListOf<LessonLine>()
        val warnings = mutableListOf<String>()
        var number = 0
        script.lines().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val sep = line.indexOf('|')
            if (sep < 0) {
                number++
                lines += LessonLine(number, VoiceRole.MAITRESSE, line)
                return@forEachIndexed
            }
            val head = line.substring(0, sep).trim()
            val body = line.substring(sep + 1).trim()
            if (head.equals("pause", ignoreCase = true) || head == "توقف") {
                val seconds = body.replace(',', '.').toFloatOrNull()
                if (seconds == null || seconds <= 0f) {
                    warnings += "Ligne ${index + 1} : durée de pause illisible (« $body »)."
                } else {
                    lines += LessonLine(0, VoiceRole.NARRATEUR, "", pauseMs = (seconds.coerceAtMost(30f) * 1000).toLong())
                }
                return@forEachIndexed
            }
            if (body.isEmpty()) {
                warnings += "Ligne ${index + 1} : pas de texte après « | »."
                return@forEachIndexed
            }
            val noVowels = head.lowercase().endsWith(SUFFIX_NO_VOWELS)
            val roleName = if (noVowels) head.dropLast(SUFFIX_NO_VOWELS.length) else head
            val role = VoiceRole.fromScriptName(roleName)
            if (role == null) {
                warnings += "Ligne ${index + 1} : voix « $roleName » inconnue, lue par la maîtresse."
            }
            number++
            lines += LessonLine(number, role ?: VoiceRole.MAITRESSE, body, stripVowels = noVowels)
        }
        return LessonParseResult(lines, warnings)
    }

    /** Clé d'une phrase déjà fabriquée : même texte, même langue, même réglage de voix = même son. */
    fun cacheKey(line: LessonLine, language: LessonLanguage, config: RoleVoiceConfig): String {
        val raw = listOf(
            line.spokenText, line.role.id, language.id, config.backend.id, config.pcVoiceId,
            config.pcModel, "%.2f".format(java.util.Locale.US, config.speed), "%.2f".format(java.util.Locale.US, config.pitch),
            if (config.fast) "rapide" else "normale"
        ).joinToString("\u0001")
        val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(20)
    }
}

/** Morceau de son mono 16 bits, ou silence. */
data class PcmChunk(val pcm: ShortArray, val sampleRate: Int) {
    val durationMs: Long get() = if (sampleRate > 0) pcm.size * 1000L / sampleRate else 0L
}

data class AssembledLesson(
    val wavBytes: ByteArray,
    val sampleRate: Int,
    val durationMs: Long,
    val segments: List<SubtitleSegment>
)

object LessonAudioAssembler {
    const val TARGET_RATE = 24_000

    /** Lit un WAV PCM 16 bits (mono ou stéréo, n'importe quel débit) en mono. */
    fun decodeWav(bytes: ByteArray): PcmChunk {
        require(bytes.size >= 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF") { "Fichier son illisible (pas un WAV)." }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var channels = 1
        var rate = TARGET_RATE
        var bits = 16
        var dataStart = -1
        var dataLen = 0
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val len = buf.getInt(pos + 4)
            val body = pos + 8
            if (id == "fmt ") {
                channels = buf.getShort(body + 2).toInt().coerceAtLeast(1)
                rate = buf.getInt(body + 4)
                bits = buf.getShort(body + 14).toInt()
            } else if (id == "data") {
                dataStart = body
                dataLen = if (len < 0 || body + len > bytes.size) bytes.size - body else len
                break
            }
            pos = body + len + (len and 1)
        }
        require(dataStart >= 0) { "Fichier son sans données." }
        require(bits == 16) { "Son en $bits bits non pris en charge (16 bits attendus)." }
        val frames = dataLen / (2 * channels)
        val out = ShortArray(frames)
        for (i in 0 until frames) {
            var sum = 0
            for (c in 0 until channels) sum += buf.getShort(dataStart + (i * channels + c) * 2).toInt()
            out[i] = (sum / channels).toShort()
        }
        return PcmChunk(out, rate)
    }

    fun resample(chunk: PcmChunk, targetRate: Int = TARGET_RATE): ShortArray {
        if (chunk.sampleRate == targetRate || chunk.pcm.isEmpty()) return chunk.pcm
        val ratio = chunk.sampleRate.toDouble() / targetRate
        val outLen = Math.round(chunk.pcm.size / ratio).toInt().coerceAtLeast(1)
        val src = chunk.pcm
        return ShortArray(outLen) { i ->
            val x = i * ratio
            val i0 = x.toInt().coerceAtMost(src.size - 1)
            val i1 = (i0 + 1).coerceAtMost(src.size - 1)
            val f = x - i0
            (src[i0] * (1 - f) + src[i1] * f).toInt().toShort()
        }
    }

    /**
     * Met les phrases bout à bout avec un silence entre elles (ou la pause écrite dans le script),
     * et note quand chaque phrase commence et finit (pour les sous-titres de la vidéo).
     */
    fun assemble(
        items: List<Pair<LessonLine, PcmChunk?>>,
        gapMs: Long = 700L,
        leadInMs: Long = 400L
    ): AssembledLesson {
        val rate = TARGET_RATE
        fun silence(ms: Long) = ShortArray((ms * rate / 1000).toInt())
        val parts = mutableListOf<ShortArray>()
        val segments = mutableListOf<SubtitleSegment>()
        var cursor = 0L
        parts += silence(leadInMs).also { cursor += it.size }
        var previousWasSpeech = false
        for ((line, chunk) in items) {
            if (line.isPause) {
                parts += silence(line.pauseMs).also { cursor += it.size }
                previousWasSpeech = false
                continue
            }
            if (chunk == null) continue
            if (previousWasSpeech) parts += silence(gapMs).also { cursor += it.size }
            val pcm = resample(chunk, rate)
            val start = cursor * 1000 / rate
            parts += pcm
            cursor += pcm.size
            segments += SubtitleSegment(text = line.spokenText, startMs = start, endMs = cursor * 1000 / rate)
            previousWasSpeech = true
        }
        parts += silence(600L).also { cursor += it.size }
        val pcmBytes = ByteBuffer.allocate((cursor * 2).toInt()).order(ByteOrder.LITTLE_ENDIAN)
        parts.forEach { arr -> arr.forEach { pcmBytes.putShort(it) } }
        val wav = com.example.data.audio.WavAudioUtils.wrapPcmAsWav(pcmBytes.array(), rate, 1, 16)
        return AssembledLesson(wav, rate, cursor * 1000 / rate, segments)
    }
}
