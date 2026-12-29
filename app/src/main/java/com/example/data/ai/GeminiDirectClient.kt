package com.example.data.ai

import android.util.Base64
import com.example.data.audio.ParsedAudio
import com.example.data.audio.WavAudioUtils
import com.example.data.voice.CloudHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

class GeminiKeyException(message: String, val httpCode: Int = 0) : IOException(message) {
    val isKeyProblem: Boolean get() = message.orEmpty().startsWith("Clé Gemini")
}

/**
 * Gemini appelé directement avec une clé gratuite de Google AI Studio, sans Firebase.
 * C'est ce qui fait marcher le Studio IA dans l'APK compilé sur GitHub.
 *
 * L'offre gratuite de Google limite le nombre de voix par jour (une dizaine en décembre 2026) :
 * on envoie donc tout le texte en une seule demande.
 */
object GeminiDirectClient {
    private const val BASE = "https://generativelanguage.googleapis.com/v1beta/models"
    const val KEY_PAGE = "https://aistudio.google.com/apikey"

    /** Du plus récent au plus ancien : on passe au suivant si Google ne connaît pas le modèle. */
    val TTS_MODELS = listOf("gemini-3.8-flash-tts", "gemini-3.1-flash-tts-preview", "gemini-2.5-flash-preview-tts")
    val TEXT_MODELS = listOf("gemini-flash-latest", "gemini-2.5-flash", "gemini-flash-lite-latest")

    suspend fun synthesize(apiKey: String, prompt: String, prebuiltVoice: String): ParsedAudio {
        var lastError: GeminiKeyException? = null
        for (model in TTS_MODELS) {
            // Les modèles 3.8 nomment la voix « voice », les anciens « prebuiltVoiceConfig » : on essaie les deux.
            val variants = if (model.startsWith("gemini-3.8")) listOf(true, false) else listOf(false, true)
            for (newStyle in variants) {
                val voiceConfig = if (newStyle) {
                    JSONObject().put("voice", prebuiltVoice)
                } else {
                    JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", prebuiltVoice))
                }
                val body = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                    .put("generationConfig", JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject().put("voiceConfig", voiceConfig)))
                try {
                    val json = post(apiKey, model, body)
                    val part = firstInlinePart(json)
                        ?: throw GeminiKeyException("Gemini n'a renvoyé aucun son. Réessaie avec un texte un peu plus long.")
                    val data = part.optString("data")
                    val mime = part.optString("mimeType").ifBlank { part.optString("mime_type") }
                    val bytes = withContext(Dispatchers.Default) { Base64.decode(data, Base64.DEFAULT) }
                    return WavAudioUtils.normalizeToWav(bytes, mime.ifBlank { "audio/L16;rate=24000" })
                } catch (e: GeminiKeyException) {
                    if ((e.httpCode == 400 || e.httpCode == 404) && !e.isKeyProblem) {
                        lastError = e
                        continue
                    }
                    throw e
                }
            }
        }
        throw lastError ?: GeminiKeyException("Aucun modèle de voix Gemini disponible avec cette clé.")
    }

    /** Génère un texte (JSON si [jsonOutput]) avec la clé gratuite. */
    suspend fun generateText(apiKey: String, system: String, prompt: String, jsonOutput: Boolean): String {
        var lastError: GeminiKeyException? = null
        for (model in TEXT_MODELS) {
            val config = JSONObject().put("maxOutputTokens", 4096)
            if (jsonOutput) config.put("responseMimeType", "application/json")
            val body = JSONObject()
                .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                .put("contents", JSONArray().put(JSONObject().put("role", "user")
                    .put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                .put("generationConfig", config)
            try {
                val json = post(apiKey, model, body)
                val parts = json.optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
                val text = (0 until parts.length()).joinToString("") { i ->
                    val p = parts.optJSONObject(i)
                    if (p?.optBoolean("thought", false) == true) "" else p?.optString("text").orEmpty()
                }
                if (text.isNotBlank()) return text
                lastError = GeminiKeyException("Gemini n'a renvoyé aucun texte.")
            } catch (e: GeminiKeyException) {
                if ((e.httpCode == 404 || (e.httpCode == 400 && "model" in e.message.orEmpty().lowercase())) && !e.isKeyProblem) {
                    lastError = e
                    continue
                }
                throw e
            }
        }
        throw lastError ?: GeminiKeyException("Aucun modèle de texte Gemini disponible avec cette clé.")
    }

    private suspend fun post(apiKey: String, model: String, body: JSONObject): JSONObject {
        val request = Request.Builder()
            .url("$BASE/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val result = CloudHttp.execute(request)
        if (result.code !in 200..299) throw errorFrom(result.code, result.text)
        return withContext(Dispatchers.Default) { JSONObject(result.text) }
    }

    private fun firstInlinePart(json: JSONObject): JSONObject? {
        val candidates = json.optJSONArray("candidates") ?: return null
        for (c in 0 until candidates.length()) {
            val parts = candidates.optJSONObject(c)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
            for (i in 0 until parts.length()) {
                val p = parts.optJSONObject(i) ?: continue
                val inline = p.optJSONObject("inlineData") ?: p.optJSONObject("inline_data") ?: continue
                if (inline.optString("data").isNotBlank()) return inline
            }
        }
        return null
    }

    fun errorFrom(code: Int, body: String): GeminiKeyException {
        val err = runCatching { JSONObject(body).optJSONObject("error") }.getOrNull()
        val status = err?.optString("status").orEmpty()
        val raw = err?.optString("message").orEmpty()
        val lower = raw.lowercase()
        val msg = when {
            code == 429 || status == "RESOURCE_EXHAUSTED" ->
                "Quota gratuit Gemini atteint pour le moment (environ 10 voix par jour). Réessaie demain, ou utilise le moteur « Darija pro »."
            "api key not valid" in lower || "api_key_invalid" in lower || code == 401 ->
                "Clé Gemini refusée. Recopie-la depuis aistudio.google.com (page « Get API key »)."
            code == 403 && "location" in lower ->
                "Google refuse cette clé depuis ton pays pour ce modèle."
            code == 403 -> "Gemini a refusé la demande (accès non autorisé pour cette clé)."
            code == 404 -> "Modèle Gemini introuvable : $raw"
            code in 500..599 -> "Gemini est surchargé en ce moment. Réessaie dans une minute."
            else -> "Gemini a répondu avec une erreur $code" + (if (raw.isNotBlank()) " : $raw" else ".")
        }
        return GeminiKeyException(msg, code)
    }
}

/** Vérifie une clé Gemini sans consommer de voix : liste les modèles de voix accessibles. */
suspend fun GeminiDirectClient.checkKey(apiKey: String): List<String> {
    val request = okhttp3.Request.Builder()
        .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000")
        .header("x-goog-api-key", apiKey)
        .get()
        .build()
    val result = CloudHttp.execute(request)
    if (result.code !in 200..299) throw errorFrom(result.code, result.text)
    val models = org.json.JSONObject(result.text).optJSONArray("models") ?: org.json.JSONArray()
    return (0 until models.length())
        .mapNotNull { models.optJSONObject(it)?.optString("name")?.removePrefix("models/") }
        .filter { "tts" in it }
}
