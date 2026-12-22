package com.example.data.ai

import android.util.Log
import com.example.data.audio.ParsedAudio
import com.example.data.audio.WavAudioUtils
import com.example.data.model.ClipCategory
import com.example.data.model.DarijaVoice
import com.example.data.model.DeliveryPace
import com.example.data.model.DialectRegion
import com.example.data.model.SpeechTone
import com.example.data.model.ViralHook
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
            "You are a senior Algerian viral Reels strategist and voiceover director for TikTok, Instagram Reels, and YouTube Shorts. " +
                "Convert the user's input into authentic, naturally spoken Algerian Darija (اللغة الدارجة الجزائرية) " +
                "tailored to the requested region. Rules for maximum realism and follower growth:\n" +
                "- Sound like a real young Algerian creator speaking directly to camera, NEVER stiff textbook Arabic.\n" +
                "- Open with a scroll-stopping 3-second hook in the very first sentence (curiosity, shock value, pain point, or direct benefit) while staying faithful to the user's message.\n" +
                "- Use natural Algerian connectors, contractions, and punctuation (…, !, ؟, ،) to create lifelike breathing pauses.\n" +
                "- Include light Arabic tashkeel (vowel marks) only on ambiguous words so TTS pronounces Maghrebi vowels accurately.\n" +
                "- Keep phrasing punchy and speakable in one breath per sentence.\n" +
                "- Output strictly valid JSON matching the schema."
        )
    }

    private val viralHooksSchema = Schema.obj(
        properties = mapOf(
            "hooks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "triggerLabel" to Schema.string(
                            description = "Short 1-2 word French psychological trigger (e.g. Curiosité, Choc Prix, Erreur, Suspense, Secret, Urgence)"
                        ),
                        "headlineAr" to Schema.string(
                            description = "Ultra-punchy 3 to 6 word Algerian Darija visual hook in Arabic script for the first 3 seconds of a Reel"
                        ),
                        "subtitleFr" to Schema.string(
                            description = "Short French meaning of the hook (max 10 words)"
                        ),
                        "spokenOpenerAr" to Schema.string(
                            description = "One-sentence natural Algerian Darija spoken opener matching the hook"
                        )
                    )
                ),
                description = "Exactly 4 distinct high-retention viral hooks tailored specifically to the video context."
            )
        )
    )

    private fun hooksConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = viralHooksSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val hooksSystemInstruction = content {
        text(
            "You are an expert Algerian social media growth strategist specializing in TikTok, Instagram Reels, and YouTube Shorts. " +
                "Generate EXACTLY 4 scroll-stopping 3-second visual hooks in authentic Algerian Darija (Arabic script) " +
                "that maximize retention and follower conversion for the specific video topic provided. " +
                "Vary the psychological angles (Curiosité, Choc/Contre-intuitif, Erreur à éviter, Urgence/Bénéfice, Suspense). " +
                "Keep each headlineAr ultra-short (3–6 words) so it reads instantaneously in the first 3 seconds on mobile. " +
                "NEVER use stiff Modern Standard Arabic; write authentic Algerian Darija."
        )
    }

    private val primaryHooksModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = hooksConfig(ThinkingLevel.LOW),
            systemInstruction = hooksSystemInstruction
        )
    }

    private val fallbackHooksModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = hooksConfig(ThinkingLevel.MINIMAL),
            systemInstruction = hooksSystemInstruction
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
        tone: SpeechTone,
        pace: DeliveryPace = DeliveryPace.NORMAL
    ): DarijaAdaptation {
        val prompt = buildString {
            appendLine("Target regional dialect: ${dialect.labelFr} — ${dialect.instructionHint}")
            appendLine("Tone / style: ${tone.labelFr} — ${tone.deliveryDirective}")
            appendLine("Pacing target: ${pace.labelFr} — ${pace.ttsDirective}")
            appendLine("Rewrite or adapt this text into spoken Algerian Darija ready for voiceover:")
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
        tone: SpeechTone,
        pace: DeliveryPace = DeliveryPace.NORMAL
    ): ParsedAudio {
        val model = createTtsModel(voice)
        val ttsPrompt = buildString {
            appendLine("Perform this Algerian Darija voiceover script EXACTLY as written — no intro, no translation, no commentary.")
            appendLine("Voice direction: Native Algerian speaker, ${dialect.instructionHint}")
            appendLine("Emotion & delivery: ${tone.deliveryDirective}")
            appendLine("Pacing: ${pace.ttsDirective}")
            appendLine("Pronunciation realism: Pronounce Maghrebi consonants and dropped short vowels naturally like a real Algiers/Oran/Constantine creator speaking into a studio mic.")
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

    suspend fun generateViralHooks(
        clipTitle: String,
        scriptText: String,
        category: ClipCategory,
        dialect: DialectRegion
    ): List<ViralHook> {
        val prompt = buildString {
            appendLine("Video category: ${category.labelFr}")
            appendLine("Target dialect: ${dialect.labelFr} — ${dialect.instructionHint}")
            appendLine("Title: $clipTitle")
            appendLine("Video script / context:")
            appendLine(scriptText.trim().take(800))
            appendLine()
            appendLine("Generate 4 ultra-short, viral 3-second hooks specifically designed for THIS video to maximize followers and watch time.")
        }

        val jsonString = runWithFallback(
            primary = primaryHooksModel,
            fallback = fallbackHooksModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Aucune suggestion de hook reçue.")
        }

        val root = JSONObject(jsonString)
        val array = root.optJSONArray("hooks") ?: return emptyList()
        val results = mutableListOf<ViralHook>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val headlineAr = item.optString("headlineAr").trim()
            if (headlineAr.isBlank()) continue
            results.add(
                ViralHook(
                    id = "ai_${System.currentTimeMillis()}_$i",
                    triggerLabel = item.optString("triggerLabel").trim().ifBlank { "Hook IA" },
                    headlineAr = headlineAr,
                    subtitleFr = item.optString("subtitleFr").trim(),
                    spokenOpenerAr = item.optString("spokenOpenerAr").trim()
                )
            )
        }
        return results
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
