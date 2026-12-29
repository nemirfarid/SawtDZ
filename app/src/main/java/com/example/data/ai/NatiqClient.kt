package com.example.data.ai

import android.content.Context
import android.net.Uri
import com.example.data.audio.LocalAudioDecoder
import com.example.data.audio.ParsedAudio
import com.example.data.audio.WavAudioUtils
import com.example.data.voice.CloudHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** Une voix darija proposée par Natiq Studio. */
data class NatiqVoice(
    val id: String,
    val name: String,
    val gender: String,
    val accent: String,
    val previewUrl: String?,
    val requiresPaidAccount: Boolean
) {
    val isFemale: Boolean get() = gender.lowercase().startsWith("f")
}

data class NatiqPurpose(val id: String, val label: String)

data class NatiqAccount(val tokensLeft: Int?)

class NatiqException(message: String, val code: String? = null) : IOException(message)

/**
 * Natiq Studio (natiq.studio) : voix darija algériennes natives, usage en publicité autorisé
 * par ses conditions. 100 jetons offerts à l'inscription, puis packs payés en dinars.
 * Coût d'une voix : 3 jetons + 1 par tranche de 50 caractères (200 caractères = 7 jetons).
 *
 * La génération est asynchrone : on envoie le texte, on interroge l'état toutes les 3 s,
 * puis on télécharge le son et on le convertit en WAV mono 24 kHz comme les autres moteurs.
 */
class NatiqClient(private val context: Context) {

    suspend fun listVoices(apiKey: String): List<NatiqVoice> {
        val json = getJson(apiKey, "$BASE/voices")
        val array = json.optJSONArray("data") ?: json.optJSONArray("voices") ?: JSONArray()
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").ifBlank { return@mapNotNull null }
            NatiqVoice(
                id = id,
                name = o.optString("name").ifBlank { o.optString("display_name").ifBlank { id } },
                gender = o.optString("gender"),
                accent = o.optString("accent"),
                previewUrl = o.optString("preview_url").ifBlank { o.optString("preview") }.ifBlank { null },
                requiresPaidAccount = o.optBoolean("requires_paid_account", false)
            )
        }
    }

    suspend fun listPurposes(apiKey: String): List<NatiqPurpose> {
        val json = getJson(apiKey, "$BASE/purposes")
        val array = json.optJSONArray("data") ?: json.optJSONArray("purposes") ?: JSONArray()
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id").ifBlank { return@mapNotNull null }
            NatiqPurpose(id, o.optString("label").ifBlank { id })
        }
    }

    suspend fun account(apiKey: String): NatiqAccount {
        val json = getJson(apiKey, "$BASE/account")
        return NatiqAccount(findTokens(json))
    }

    /**
     * Fabrique la voix. [onTokens] reçoit les jetons restants annoncés par Natiq.
     */
    suspend fun synthesize(
        apiKey: String,
        text: String,
        voiceId: String,
        purpose: String,
        speed: String,
        onTokens: (Int) -> Unit = {}
    ): ParsedAudio {
        val clean = text.trim()
        if (clean.isEmpty()) throw NatiqException("Le texte est vide.")
        val body = JSONObject()
            .put("text", clean)
            .put("voice", voiceId)
            .put("country", "dz")
            .put("purpose", purpose)
            .put("speed", speed)
            .toString()
            .toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("$BASE/speech")
            .header("Authorization", "Bearer $apiKey")
            .post(body)
            .build()
        val created = CloudHttp.execute(request)
        if (created.code !in 200..299) throw errorFrom(created.code, created.text)
        var job = JSONObject(created.text)
        findTokens(job)?.let(onTokens)

        val statusUrl = job.optString("status_url").ifBlank { "$BASE/speech/${job.optString("id")}" }
        var waited = 0L
        while (job.optString("status") != "success" || job.optString("audio_url").isBlank()) {
            if (job.optString("status") == "failed") {
                throw NatiqException("Natiq n'a pas pu fabriquer cette voix (jetons rendus). Réessaie ou change de voix.")
            }
            if (waited > MAX_WAIT_MS) {
                throw NatiqException("Natiq met trop de temps. La voix apparaîtra peut-être dans ton compte Natiq : réessaie dans un moment.")
            }
            delay(POLL_MS)
            waited += POLL_MS
            job = getJson(apiKey, statusUrl)
        }
        findTokens(job)?.let(onTokens)
        return download(job.optString("audio_url"), apiKey)
    }

    private suspend fun download(url: String, apiKey: String): ParsedAudio {
        // Le lien peut être public ou demander la clé : on envoie la clé seulement au domaine de Natiq.
        val builder = Request.Builder().url(url).get()
        if (Uri.parse(url).host?.endsWith("natiq.studio") == true) builder.header("Authorization", "Bearer $apiKey")
        val result = CloudHttp.execute(builder.build())
        if (result.code !in 200..299 || result.body.isEmpty()) {
            throw NatiqException("Le son fabriqué par Natiq n'a pas pu être téléchargé (erreur ${result.code}).")
        }
        return withContext(Dispatchers.IO) { toMonoWav(result.body) }
    }

    /** Convertit n'importe quel son reçu (WAV, MP3…) en WAV 16 bits mono 24 kHz. */
    private fun toMonoWav(bytes: ByteArray): ParsedAudio {
        val file = File(context.cacheDir, "natiq_${System.currentTimeMillis()}.audio")
        try {
            file.writeBytes(bytes)
            val pcm = LocalAudioDecoder.decodeUriToPcm(
                context = context,
                uri = Uri.fromFile(file),
                targetSampleRate = WavAudioUtils.DEFAULT_SAMPLE_RATE,
                targetChannels = 1,
                maxDurationSeconds = 600
            )
            if (pcm != null && pcm.size > 2000) {
                return WavAudioUtils.normalizeToWav(WavAudioUtils.wrapPcmAsWav(pcm), "audio/wav")
            }
            return WavAudioUtils.normalizeToWav(bytes, "audio/wav")
        } finally {
            file.delete()
        }
    }

    private suspend fun getJson(apiKey: String, url: String): JSONObject {
        val request = Request.Builder().url(url).header("Authorization", "Bearer $apiKey").get().build()
        val result = CloudHttp.execute(request)
        if (result.code !in 200..299) throw errorFrom(result.code, result.text)
        return runCatching { JSONObject(result.text) }.getOrElse {
            // Certaines listes arrivent directement en tableau.
            runCatching { JSONObject().put("data", JSONArray(result.text)) }.getOrElse { JSONObject() }
        }
    }

    private fun findTokens(json: JSONObject): Int? {
        for (key in listOf("tokens_remaining", "balance", "tokens", "token_balance")) {
            if (json.has(key) && !json.isNull(key)) {
                val v = json.opt(key)
                if (v is Number) return v.toInt()
                if (v is JSONObject) findTokens(v)?.let { return it }
            }
        }
        json.optJSONObject("account")?.let { return findTokens(it) }
        json.optJSONObject("data")?.let { return findTokens(it) }
        return null
    }

    companion object {
        const val BASE = "https://natiq.studio/api/v1"
        const val KEYS_PAGE = "https://natiq.studio/api/keys/"
        const val SIGNUP_PAGE = "https://natiq.studio/"
        private const val POLL_MS = 3_000L
        private const val MAX_WAIT_MS = 4 * 60_000L

        /** Coût annoncé par Natiq : 3 jetons + 1 par tranche de 50 caractères. */
        fun estimateTokens(text: String): Int = 3 + (text.trim().length + 49) / 50

        fun errorFrom(code: Int, body: String): NatiqException {
            val err = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()
            val apiCode = err?.optString("code").orEmpty()
            val msg = when (apiCode) {
                "missing_credentials", "invalid_api_key" ->
                    "Clé Natiq refusée. Recopie-la depuis natiq.studio (page « API keys »)."
                "insufficient_tokens" ->
                    "Plus assez de jetons Natiq pour ce texte. Rien n'a été débité. Achète un pack sur natiq.studio (Edahabia ou CIB), ou raccourcis le texte."
                "insufficient_scope" -> "Cette clé Natiq est en lecture seule : crée une clé qui peut générer."
                "email_unverified" -> "Confirme d'abord ton adresse e-mail Natiq (lien reçu par mail)."
                "paid_account_required" -> "Cette voix Natiq est réservée aux packs payants. Choisis une autre voix."
                "account_blocked" -> "Ton compte Natiq est bloqué : contacte leur support."
                "not_found" -> "Voix Natiq introuvable. Ouvre « Clés des voix » et choisis une voix dans la liste."
                "rate_limit_exceeded" -> "Trop de demandes à Natiq. Attends une minute et réessaie."
                "engine_error" -> "Le service de voix Natiq est indisponible pour le moment (rien débité). Réessaie plus tard."
                "invalid_request" -> {
                    val detail = err?.optString("message").orEmpty()
                    "Natiq a refusé le texte" + (if (detail.isNotBlank()) " : $detail" else ".") +
                        " Sans pack payant, un texte fait 600 caractères au plus."
                }
                else -> "Natiq a répondu avec une erreur $code" +
                    (err?.optString("message")?.takeIf { it.isNotBlank() }?.let { " : $it" } ?: ".")
            }
            return NatiqException(msg, apiCode.ifBlank { null })
        }
    }
}
