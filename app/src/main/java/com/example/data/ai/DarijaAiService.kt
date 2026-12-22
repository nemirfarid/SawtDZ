package com.example.data.ai

import android.util.Log
import com.example.data.audio.ParsedAudio
import com.example.data.audio.WavAudioUtils
import com.example.data.model.DarijaVoice
import com.example.data.model.DialectRegion
import com.example.data.model.SpeechTone
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "DarijaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val TTS_TIMEOUT_MS = 45_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class DarijaAdaptation(
    val suggestedTitle: String,
    val darijaArabic: String,
    val darijaArabizi: String
)

class DarijaAiService {

    private val adaptationSchema = Schema.obj(
        properties = mapOf(
            "suggestedTitle" to Schema.string(
                description = "A short 2 to 4 word French title summarizing the clip"
            ),
            "darijaArabic" to Schema.string(
                description = "Natural Algerian Darija written in Arabic script with helpful light tashkeel for authentic pronunciation (use ڨ/گ or ق naturally, avoid stiff Modern Standard Arabic)."
            ),
            "darijaArabizi" to Schema.string(
                description = "Natural Algerian Darija transliteration in Latin Arabizi (using 3, 7, 9, ch, kh, gh where helpful)."
            )
        )
    )

    private fun adaptationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = adaptationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val adaptationSystemInstruction = content {
        text(
            "You are an expert Algerian linguistic director specializing in authentic Algerian Darija " +
                "(اللغة الدارجة الجزائرية). Convert the user's input (whether in French, English, Modern " +
                "Standard Arabic, Arabizi, or rough Darija) into natural, spoken Algerian Darija tailored " +
                "to the requested region. Never respond with formal Modern Standard Arabic unless a word " +
                "is commonly borrowed in speech. Keep meaning faithful, natural, warm, and ready to be " +
                "spoken aloud by a text-to-speech voice. Output strictly valid JSON matching the schema."
        )
    }

    private val primaryAdapterModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = adaptationConfig(ThinkingLevel.LOW),
            systemInstruction = adaptationSystemInstruction
        )
    }

    private val fallbackAdapterModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = adaptationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = adaptationSystemInstruction
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private fun createTtsModel(voice: DarijaVoice): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(voice.prebuiltVoiceName))
            }
        )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun adaptToDarija(
        inputText: String,
        dialect: DialectRegion,
        tone: SpeechTone
    ): DarijaAdaptation {
        val prompt = buildString {
            appendLine("Target regional dialect: ${dialect.labelFr} — ${dialect.instructionHint}")
            appendLine("Tone / style: ${tone.labelFr} — ${tone.deliveryDirective}")
            appendLine("Convert or polish the following text into spoken Algerian Darija:")
            appendLine(inputText.trim())
        }

        val jsonString = runWithFallback(
            primary = primaryAdapterModel,
            fallback = fallbackAdapterModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Le modèle IA a renvoyé une réponse vide.")
        }

        val json = JSONObject(jsonString)
        val title = json.optString("suggestedTitle").trim().ifBlank { "Extrait Daridja" }
        val arabic = json.optString("darijaArabic").trim()
        val arabizi = json.optString("darijaArabizi").trim()

        if (arabic.isBlank()) {
            throw IllegalStateException("Impossible d’extraire le texte en daridja.")
        }
        return DarijaAdaptation(
            suggestedTitle = title,
            darijaArabic = arabic,
            darijaArabizi = arabizi
        )
    }

    suspend fun synthesizeDarijaSpeech(
        textToSpeak: String,
        voice: DarijaVoice,
        dialect: DialectRegion,
        tone: SpeechTone
    ): ParsedAudio {
        val model = createTtsModel(voice)
        val ttsPrompt = buildString {
            appendLine("Read aloud the following text ONLY, with no preamble, no translation, and no extra commentary.")
            appendLine("Accent: authentic ${dialect.instructionHint}")
            appendLine("Delivery style: ${tone.deliveryDirective}")
            appendLine()
            appendLine(textToSpeak.trim())
        }

        val response = withTimeout(TTS_TIMEOUT_MS) {
            model.generateContent(ttsPrompt)
        }

        val audioPart = response.inlineDataParts.firstOrNull { part ->
            part.mimeType.startsWith("audio/", ignoreCase = true) && part.inlineData.isNotEmpty()
        } ?: response.inlineDataParts.firstOrNull { it.inlineData.isNotEmpty() }

        if (audioPart == null) {
            Log.e(TAG, "TTS returned no inline audio parts; text=${response.text?.take(120)}")
            throw IllegalStateException("Aucune piste audio reçue du modèle vocal.")
        }

        return WavAudioUtils.normalizeToWav(
            rawBytes = audioPart.inlineData,
            mimeType = audioPart.mimeType
        )
    }

    fun friendlyErrorMessage(error: Throwable): String {
        val raw = error.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            error is TimeoutCancellationException || error is RequestTimeoutException ->
                "La génération a pris trop de temps. Vérifiez votre connexion et réessayez."
            "app check" in lower || "403" in lower ->
                "Erreur de vérification Firebase App Check (403). Relancez l’application."
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "Limite temporaire atteinte. Patientez quelques secondes avant de réessayer."
            "network" in lower || "unable to resolve host" in lower || "failed to connect" in lower ->
                "Connexion Internet indisponible. Vérifiez votre réseau."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Échec de la génération IA. Veuillez réessayer."
        }
    }
}
