package com.example.data.ai

import android.util.Log
import com.example.app.AppCheckRuntime
import com.example.data.audio.ParsedAudio
import com.example.data.audio.WavAudioUtils
import com.example.data.model.ClipCategory
import com.example.data.model.DarijaVoice
import com.example.data.model.DeliveryPace
import com.example.data.model.DialectRegion
import com.example.data.model.DialogueLine
import com.example.data.model.DialogueSpeaker
import com.example.data.model.SeriesEpisode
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
private const val DIRECT_TTS_TIMEOUT_MS = 150_000L

private const val ADAPTATION_DIRECT_SYSTEM =
    "You are a senior Algerian viral Reels strategist and voiceover director. Convert the user's input into authentic, " +
        "naturally spoken Algerian Darija (الدارجة الجزائرية), never stiff Modern Standard Arabic, never Moroccan or Egyptian words. " +
        "Open with a 3-second hook, keep sentences short and speakable in one breath, use natural punctuation for pauses. " +
        "Answer ONLY with a JSON object with these string fields: " +
        "suggestedTitle (2 to 4 word French title), darijaArabic (Darija in Arabic script, light tashkeel only on ambiguous words), " +
        "darijaArabizi (Latin Arabizi transliteration using 3, 7, 9, ch, kh, gh)."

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

/**
 * [geminiKeyProvider] : clé Gemini gratuite enregistrée sur le téléphone. Si elle existe, la voix et
 * l'adaptation passent directement par Gemini, sans Firebase (l'APK GitHub n'a pas Firebase).
 */
class DarijaAiService(private val geminiKeyProvider: () -> String = { "" }) {

    private val directKey: String get() = runCatching { geminiKeyProvider() }.getOrDefault("").trim()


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

    private val dialogueSchema = Schema.obj(
        properties = mapOf(
            "lines" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "speaker" to Schema.string(description = "Either 'A' or 'B', alternating naturally"),
                        "textAr" to Schema.string(description = "Short punchy spoken Algerian Darija line in Arabic script with light tashkeel"),
                        "textFr" to Schema.string(description = "Natural short French translation of the line")
                    )
                ),
                description = "4 to 6 snappy alternating 2-voice Algerian Darija dialogue turns for a viral Reel."
            )
        )
    )

    private fun dialogueConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dialogueSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val dialogueSystemInstruction = content {
        text(
            "You are an elite Algerian TikTok & Reels scriptwriter specializing in viral 2-voice dialogues (debates, client/seller skits, myth-busting Q&A, comedy). " +
                "Write 4 to 6 ultra-punchy alternating lines between Speaker A and Speaker B in authentic spoken Algerian Darija (Arabic script). " +
                "Rules:\n" +
                "- Line 1 (A) MUST be a scroll-stopping question or bold statement (hook).\n" +
                "- Keep each line short (6–16 words), fast-paced, and natural for voiceover.\n" +
                "- Final line MUST include a subtle natural follow/comment call-to-action.\n" +
                "- Output strictly valid JSON matching the schema."
        )
    }

    private val primaryDialogueModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = dialogueConfig(ThinkingLevel.LOW),
            systemInstruction = dialogueSystemInstruction
        )
    }

    private val fallbackDialogueModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = dialogueConfig(ThinkingLevel.MINIMAL),
            systemInstruction = dialogueSystemInstruction
        )
    }

    private val seriesSchema = Schema.obj(
        properties = mapOf(
            "episodes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "partNumber" to Schema.integer(description = "1, 2, or 3"),
                        "titleFr" to Schema.string(description = "Short punchy French episode title"),
                        "hookHeadlineAr" to Schema.string(description = "Ultra-short 3-6 word Darija opening hook"),
                        "scriptAr" to Schema.string(description = "Natural 25-40 word spoken Algerian Darija script ending with suspense or follow CTA"),
                        "summaryFr" to Schema.string(description = "Short 1-sentence French summary"),
                        "cliffhangerAr" to Schema.string(description = "Short suspenseful Darija ending cue urging viewers to follow for the next part")
                    )
                ),
                description = "EXACTLY 3 connected episodes forming a suspenseful cliffhanger TikTok/Reels series."
            )
        )
    )

    private fun seriesConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = seriesSchema
        maxOutputTokens = 3072
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val seriesSystemInstruction = content {
        text(
            "You are a viral Algerian TikTok & Reels series architect. " +
                "Create EXACTLY 3 connected episodes in authentic spoken Algerian Darija designed to convert viewers into followers:\n" +
                "- Part 1: Shocking hook + tension + cliffhanger urging viewers to follow for Part 2.\n" +
                "- Part 2: Partial payoff + surprising twist + cliffhanger urging viewers to follow for Part 3.\n" +
                "- Part 3: Big reveal/solution + memorable save/follow CTA.\n" +
                "Keep every script concise, punchy, and naturally spoken (25–45 words per episode)."
        )
    }

    private val primarySeriesModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = seriesConfig(ThinkingLevel.LOW),
            systemInstruction = seriesSystemInstruction
        )
    }

    private val fallbackSeriesModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = seriesConfig(ThinkingLevel.MINIMAL),
            systemInstruction = seriesSystemInstruction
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
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                AppCheckRuntime.withAppCheckRetry(TAG) { block(primary) }
            }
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

        val key = directKey
        val jsonString = if (key.isNotEmpty()) {
            GeminiDirectClient.generateText(
                apiKey = key,
                system = ADAPTATION_DIRECT_SYSTEM,
                prompt = prompt,
                jsonOutput = true
            ).trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        } else runWithFallback(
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
        val ttsPrompt = buildString {
            appendLine("Perform this Algerian Darija voiceover script EXACTLY as written — no intro, no translation, no commentary.")
            appendLine("Voice direction: Native Algerian speaker, ${dialect.instructionHint}")
            appendLine("Emotion & delivery: ${tone.deliveryDirective}")
            appendLine("Pacing: ${pace.ttsDirective}")
            appendLine("Pronunciation realism: Pronounce Maghrebi consonants and dropped short vowels naturally like a real Algiers/Oran/Constantine creator speaking into a studio mic.")
            appendLine()
            appendLine(textToSpeak.trim())
        }

        val key = directKey
        if (key.isNotEmpty()) {
            return withTimeout(DIRECT_TTS_TIMEOUT_MS) {
                GeminiDirectClient.synthesize(key, ttsPrompt, voice.prebuiltVoiceName)
            }
        }

        val model = createTtsModel(voice)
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

    suspend fun generateDialogueScript(
        topic: String,
        dialect: DialectRegion,
        tone: SpeechTone,
        voiceAName: String,
        voiceBName: String
    ): List<DialogueLine> {
        val prompt = buildString {
            appendLine("Dialect: ${dialect.labelFr} — ${dialect.instructionHint}")
            appendLine("Tone: ${tone.labelFr} — ${tone.deliveryDirective}")
            appendLine("Speaker A: $voiceAName")
            appendLine("Speaker B: $voiceBName")
            appendLine("Topic / concept:")
            appendLine(topic.trim().take(500))
            appendLine()
            appendLine("Create 4 to 6 snappy alternating Algerian Darija dialogue turns designed to go viral and attract followers.")
        }

        val jsonString = runWithFallback(
            primary = primaryDialogueModel,
            fallback = fallbackDialogueModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Aucun dialogue IA reçu.")
        }

        val root = JSONObject(jsonString)
        val array = root.optJSONArray("lines") ?: return emptyList()
        val lines = mutableListOf<DialogueLine>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val textAr = item.optString("textAr").trim()
            if (textAr.isBlank()) continue
            val speakerRaw = item.optString("speaker").trim().uppercase()
            val speaker = if (speakerRaw == "B" || (speakerRaw != "A" && i % 2 == 1)) {
                DialogueSpeaker.B
            } else {
                DialogueSpeaker.A
            }
            lines.add(
                DialogueLine(
                    id = "dlg_${System.currentTimeMillis()}_$i",
                    speaker = speaker,
                    textAr = textAr,
                    textFr = item.optString("textFr").trim()
                )
            )
        }
        return lines
    }

    /**
     * Proposes 1 to 2 natural extra sentences in Algerian Darija to seamlessly extend
     * a voiceover script so there is no silent gap when adapting video duration to a longer MP3.
     */
    suspend fun extendDarijaScript(
        existingDarijaAr: String,
        extraSeconds: Int,
        dialect: DialectRegion,
        tone: SpeechTone
    ): DarijaAdaptation {
        val sentenceCount = if (extraSeconds >= 10) "2 short natural sentences" else "1 short punchy sentence"
        val prompt = buildString {
            appendLine("Dialect: ${dialect.labelFr} — ${dialect.instructionHint}")
            appendLine("Tone: ${tone.labelFr} — ${tone.deliveryDirective}")
            appendLine("The current voiceover stops $extraSeconds seconds before the background music ends.")
            appendLine("Write ONLY $sentenceCount to APPEND smoothly at the end of this Algerian Darija script (do NOT repeat the existing script, no intro, include a subtle follower/comment CTA):")
            appendLine(existingDarijaAr.trim().take(700))
        }

        val jsonString = runWithFallback(
            primary = primaryAdapterModel,
            fallback = fallbackAdapterModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Aucune phrase supplémentaire reçue.")
        }
        val json = JSONObject(jsonString)
        val arabic = json.optString("darijaArabic").trim()
        if (arabic.isBlank()) {
            throw IllegalStateException("Impossible d’allonger le texte en daridja.")
        }
        return DarijaAdaptation(
            suggestedTitle = json.optString("suggestedTitle").trim().ifBlank { "Suite Daridja" },
            darijaArabic = arabic,
            darijaArabizi = json.optString("darijaArabizi").trim()
        )
    }

    suspend fun generateThreePartSeries(
        topic: String,
        dialect: DialectRegion,
        tone: SpeechTone
    ): List<SeriesEpisode> {
        val prompt = buildString {
            appendLine("Dialect: ${dialect.labelFr} — ${dialect.instructionHint}")
            appendLine("Tone: ${tone.labelFr} — ${tone.deliveryDirective}")
            appendLine("Series topic:")
            appendLine(topic.trim().take(400))
            appendLine()
            appendLine("Generate EXACTLY 3 connected viral Algerian Darija episodes with suspense cliffhangers.")
        }

        val jsonString = runWithFallback(
            primary = primarySeriesModel,
            fallback = fallbackSeriesModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Aucune série IA reçue.")
        }
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("episodes") ?: return emptyList()
        val episodes = mutableListOf<SeriesEpisode>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val scriptAr = o.optString("scriptAr").trim()
            if (scriptAr.isBlank()) continue
            episodes.add(
                SeriesEpisode(
                    partNumber = o.optInt("partNumber", i + 1).coerceIn(1, 3),
                    titleFr = o.optString("titleFr").trim().ifBlank { "Partie ${i + 1}" },
                    hookHeadlineAr = o.optString("hookHeadlineAr").trim(),
                    scriptAr = scriptAr,
                    summaryFr = o.optString("summaryFr").trim(),
                    cliffhangerAr = o.optString("cliffhangerAr").trim()
                )
            )
        }
        return episodes.sortedBy { it.partNumber }.take(3)
    }

    fun friendlyErrorMessage(error: Throwable): String {
        val raw = error.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            error is GeminiKeyException || error is NatiqException ->
                raw.ifBlank { "Le service de voix n'a pas répondu. Réessaie." }
            AiAvailability.isFirebaseMissing(error) -> AiAvailability.FIREBASE_MISSING_MESSAGE
            error is TimeoutCancellationException || error is RequestTimeoutException ->
                "La génération a pris trop de temps. Vérifiez votre connexion et réessayez."
            "app check" in lower || "403" in lower ->
                AppCheckRuntime.APP_CHECK_403_USER_MESSAGE
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "Limite temporaire atteinte. Patientez quelques secondes avant de réessayer."
            "network" in lower || "unable to resolve host" in lower || "failed to connect" in lower ->
                "Connexion Internet indisponible. Vérifiez votre réseau."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Échec de la génération IA. Veuillez réessayer."
        }
    }
}
