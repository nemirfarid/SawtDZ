package com.example.data.model

import com.example.data.audio.ParsedAudio
import com.example.data.audio.WavAudioUtils
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

enum class DialogueSpeaker(val id: String, val labelFr: String) {
    A("A", "Voix A"),
    B("B", "Voix B")
}

data class DialogueLine(
    val id: String,
    val speaker: DialogueSpeaker,
    val textAr: String,
    val textFr: String = ""
)

data class DialoguePreset(
    val id: String,
    val labelFr: String,
    val topicHint: String,
    val starterLines: List<DialogueLine>
)

object DialoguePresetCatalog {
    val presets: List<DialoguePreset> = listOf(
        DialoguePreset(
            id = "debat_dz",
            labelFr = "Débat DZ",
            topicHint = "Est-ce qu'il vaut mieux lancer un projet en Algérie ou partir ?",
            starterLines = listOf(
                DialogueLine("d1", DialogueSpeaker.A, "خويا بالصح… تفتح مشروع فـ الدزاير ولا تسافر خير؟", "Franchement… ouvrir un projet en Algérie ou partir ?"),
                DialogueLine("d2", DialogueSpeaker.B, "حبّس! الناس تغلط كي تشوف غير لبرا، السوق هنا فيه فرص ما تتخيّلهاش.", "Stop ! Les gens se trompent, le marché ici regorge d'opportunités."),
                DialogueLine("d3", DialogueSpeaker.A, "صح؟ بصح وين تلقى الفكرة لي تمشي بالصح؟", "Ah bon ? Mais où trouver une idée qui marche vraiment ?"),
                DialogueLine("d4", DialogueSpeaker.B, "ابدأ بمشكل يومي تاع الناس. إذا عجبك الرأي، تابعنا وقولنا رايك فالتعليقات!", "Pars d'un problème quotidien. Abonne-toi et donne ton avis !")
            )
        ),
        DialoguePreset(
            id = "client_vendeur",
            labelFr = "Client vs Vendeur",
            topicHint = "Un client négociant le prix et un vendeur qui prouve la qualité",
            starterLines = listOf(
                DialogueLine("c1", DialogueSpeaker.A, "خويا، السومة هادي غالية بزاف! ما تنقصليش؟", "Frère, ce prix est trop élevé ! Tu ne fais pas un rabais ?"),
                DialogueLine("c2", DialogueSpeaker.B, "اسمعني مليح، هادي ماشي سلعة عادية — جودة أوريجينال وضمان عام كامل!", "Écoute bien, qualité originale avec garantie d'un an !"),
                DialogueLine("c3", DialogueSpeaker.A, "والتوصيل للولاية تاعي كيفاش؟", "Et la livraison vers ma wilaya, ça se passe comment ?"),
                DialogueLine("c4", DialogueSpeaker.B, "توصيل 58 ولاية والدفع عند الاستلام. احفظ الفيديو وتابعنا للمزيد!", "58 wilayas, paiement à la livraison. Enregistre et abonne-toi !")
            )
        ),
        DialoguePreset(
            id = "conseil_choc",
            labelFr = "Conseil choc",
            topicHint = "Pourquoi la plupart des créateurs TikTok DZ stagnent à 200 vues",
            starterLines = listOf(
                DialogueLine("s1", DialogueSpeaker.A, "علاش فيديوهاتك تحبس دايما فـ 200 مشاهدة؟", "Pourquoi tes vidéos bloquent toujours à 200 vues ?"),
                DialogueLine("s2", DialogueSpeaker.B, "على خاطر أوّل 3 ثواني مافيهاش هوك يخلي المشاهد يحبّس!", "Parce que les 3 premières secondes manquent d'accroche !"),
                DialogueLine("s3", DialogueSpeaker.A, "وشنو هي الحيلة السهلة باش تزيد المتابعين؟", "Quelle est l'astuce simple pour gagner des abonnés ?"),
                DialogueLine("s4", DialogueSpeaker.B, "دير سؤال فالنص وزيد CTA فالخر. جرّبها اليوم وتابعنا!", "Pose une question au milieu et un appel à suivre à la fin !")
            )
        ),
        DialoguePreset(
            id = "humour_dz",
            labelFr = "Sketch DZ",
            topicHint = "Deux amis qui planifient de se réveiller tôt pour aller à la salle",
            starterLines = listOf(
                DialogueLine("h1", DialogueSpeaker.A, "غدوة على 6 تاع الصباح لاصال، متفاهمين؟", "Demain 6h du mat à la salle, d'accord ?"),
                DialogueLine("h2", DialogueSpeaker.B, "أكيد خويا! أنا نكون أوّل واحد تماك.", "Évidemment frère ! Je serai le premier là-bas."),
                DialogueLine("h3", DialogueSpeaker.A, "تليفونك طافي… علاش؟", "Ton téléphone est éteint… pourquoi ?"),
                DialogueLine("h4", DialogueSpeaker.B, "لاوالو، باش نخليك تاخد راحتك فالتمرين وحدك! تابعنا للمزيد.", "Rien, juste pour te laisser t'entraîner tranquille ! Abonne-toi.")
            )
        )
    )
}

object DialogueAudioStitcher {
    /**
     * Concatenates multiple RIFF/WAV dialogue turn byte arrays into a single seamless
     * 16-bit mono WAV track with natural [pauseMs] breathing silence between speakers.
     * Automatically resamples mismatched sample rates using linear interpolation.
     */
    fun mergeDialogueWavTracks(
        wavTracks: List<ByteArray>,
        pauseMs: Long = 260L,
        targetSampleRate: Int = WavAudioUtils.DEFAULT_SAMPLE_RATE
    ): ParsedAudio {
        require(wavTracks.isNotEmpty()) { "Aucune piste audio à assembler." }
        val pcmOut = ByteArrayOutputStream()
        val pauseSamples = ((targetSampleRate * pauseMs.coerceIn(0L, 1200L)) / 1000L).toInt()
        val pauseBytes = ByteArray(pauseSamples * 2)

        wavTracks.forEachIndexed { idx, wav ->
            val srcRate = readSampleRate(wav) ?: targetSampleRate
            val srcPcm = extractPcm(wav)
            val normalizedPcm = if (srcRate == targetSampleRate) {
                if (srcPcm.size % 2 == 0) srcPcm else srcPcm.copyOf(srcPcm.size - 1)
            } else {
                resamplePcm16Mono(srcPcm, srcRate, targetSampleRate)
            }
            pcmOut.write(normalizedPcm)
            if (idx < wavTracks.lastIndex && pauseBytes.isNotEmpty()) {
                pcmOut.write(pauseBytes)
            }
        }

        val finalPcm = pcmOut.toByteArray()
        val finalWav = WavAudioUtils.wrapPcmAsWav(
            pcmBytes = finalPcm,
            sampleRate = targetSampleRate,
            channels = WavAudioUtils.DEFAULT_CHANNELS,
            bitsPerSample = WavAudioUtils.DEFAULT_BITS_PER_SAMPLE
        )
        return WavAudioUtils.normalizeToWav(finalWav, "audio/wav; rate=$targetSampleRate")
    }

    fun buildCombinedArabicScript(lines: List<DialogueLine>): String =
        lines.map { it.textAr.trim() }.filter { it.isNotEmpty() }.joinToString(" ")

    fun buildCombinedFrenchSummary(lines: List<DialogueLine>): String =
        lines.map { "${it.speaker.id}: ${it.textFr.ifBlank { it.textAr }.trim()}" }
            .filter { it.isNotBlank() }
            .joinToString("\n")

    private fun readSampleRate(wav: ByteArray): Int? {
        if (wav.size < 28) return null
        val hasRiff = wav[0] == 'R'.code.toByte() && wav[1] == 'I'.code.toByte() &&
            wav[2] == 'F'.code.toByte() && wav[3] == 'F'.code.toByte()
        if (!hasRiff) return null
        return ByteBuffer.wrap(wav, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
            .takeIf { it in 8000..96000 }
    }

    private fun extractPcm(wav: ByteArray): ByteArray {
        val hasRiff = wav.size >= 12 &&
            wav[0] == 'R'.code.toByte() && wav[1] == 'I'.code.toByte() &&
            wav[2] == 'F'.code.toByte() && wav[3] == 'F'.code.toByte()
        if (!hasRiff) return if (wav.size % 2 == 0) wav else wav.copyOf(wav.size - 1)
        var offset = 12
        while (offset + 8 <= wav.size) {
            val id = String(wav, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(wav, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (id == "data" && chunkSize > 0) {
                val end = min(wav.size, offset + 8 + chunkSize)
                return wav.copyOfRange(offset + 8, end)
            }
            if (chunkSize < 0) break
            offset += 8 + chunkSize + (chunkSize and 1)
        }
        return if (wav.size > 44) wav.copyOfRange(44, wav.size) else ByteArray(0)
    }

    private fun resamplePcm16Mono(srcPcm: ByteArray, srcRate: Int, dstRate: Int): ByteArray {
        val srcSamples = srcPcm.size / 2
        if (srcSamples <= 1 || srcRate <= 0 || dstRate <= 0) return srcPcm
        val dstSamples = ((srcSamples.toLong() * dstRate.toLong()) / srcRate.toLong()).toInt().coerceAtLeast(1)
        val srcBuf = ByteBuffer.wrap(srcPcm).order(ByteOrder.LITTLE_ENDIAN)
        val outBytes = ByteArray(dstSamples * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        for (i in 0 until dstSamples) {
            val srcPos = i * ratio
            val i0 = srcPos.toInt().coerceIn(0, srcSamples - 1)
            val i1 = (i0 + 1).coerceAtMost(srcSamples - 1)
            val frac = (srcPos - i0).toFloat()
            val s0 = srcBuf.getShort(i0 * 2).toFloat()
            val s1 = srcBuf.getShort(i1 * 2).toFloat()
            val interp = (s0 + (s1 - s0) * frac).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            outBuf.putShort(i * 2, interp.toShort())
        }
        return outBytes
    }
}
