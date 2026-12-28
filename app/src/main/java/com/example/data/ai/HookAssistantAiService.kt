package com.example.data.ai

import android.util.Log
import com.example.app.AppCheckRuntime
import com.example.data.model.DialectRegion
import com.example.data.model.HookAngle
import com.example.data.model.HookAssistantResponse
import com.example.data.model.HookGoal
import com.example.data.model.HookPlatform
import com.example.data.model.HookPromptUtils
import com.example.data.model.ReelDuration
import com.example.data.model.ReelFullScriptKit
import com.example.data.model.SmartViralHook
import com.example.data.model.WeeklyReelPlanItem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "HookAssistantAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

/**
 * Dedicated Firebase AI Logic strategist specializing in scroll-stopping
 * 3-second hooks in authentic Algerian Darija for TikTok, Instagram Reels & Shorts.
 */
class HookAssistantAiService {

    private val conversationHistory = mutableListOf<Content>()

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "strategyNoteFr" to Schema.string(
                description = "A concise 1-2 sentence strategic coaching tip in French tailored to the topic, platform, and Algerian audience."
            ),
            "hooks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "triggerLabel" to Schema.string(
                            description = "Short 1-2 word French psychological trigger (e.g., Curiosité, Choc Prix, Erreur DZ, Suspense, Contre-intuitif, Urgence, Humour)."
                        ),
                        "viralScore" to Schema.integer(
                            description = "Realistic estimated hook strength score between 75 and 99."
                        ),
                        "visualHeadlineAr" to Schema.string(
                            description = "Ultra-punchy 3 to 6 word on-screen Algerian Darija hook in Arabic script meant to stop scrolling instantly."
                        ),
                        "spokenOpenerAr" to Schema.string(
                            description = "Exact first 3-second spoken line in authentic Algerian Darija (max 14 words, light tashkeel only on ambiguous words for clear TTS)."
                        ),
                        "arabizi" to Schema.string(
                            description = "Natural Algerian Arabizi transliteration (using 3, 7, 9, ch, kh, gh)."
                        ),
                        "meaningFr" to Schema.string(
                            description = "Short natural French translation of the hook."
                        ),
                        "visualCueFr" to Schema.string(
                            description = "Actionable camera, framing, text animation, or SFX editing tip in French for seconds 0 to 3."
                        ),
                        "whyItWorksFr" to Schema.string(
                            description = "Short 1-sentence retention psychology explanation in French."
                        ),
                        "ctaIdeaFr" to Schema.string(
                            description = "Matching ultra-short Algerian Darija/French call-to-action idea for the end of the video."
                        )
                    )
                ),
                description = "Exactly 5 distinct, high-retention 3-second viral hooks in Algerian Darija."
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@HookAssistantAiService.responseSchema
        maxOutputTokens = 6144
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemInstruction = content {
        text(
            "You are the #1 Algerian viral short-form video strategist and TikTok/Instagram Reels hook coach (Coach Hooks DZ). " +
                "Your ONLY mission is crafting unforgettable, scroll-stopping 3-second hooks in 100% authentic spoken Algerian Darija (اللغة الدارجة الجزائرية).\n" +
                "Rules:\n" +
                "1. NEVER write stiff Modern Standard Arabic (فصحى). Sound like a real top Algerian creator speaking straight to camera (natural words like حبّس، شوف، بزاف، راهي، ما تراطيش، واش صرا، كاين، گاع/ڨاع، ديرها، خويا/أختي).\n" +
                "2. Respect the 3-second law strictly:\n" +
                "   - visualHeadlineAr: 3 to 6 punchy words readable in 1 second on a smartphone screen.\n" +
                "   - spokenOpenerAr: 1 punchy breath (max 14 words) that finishes inside ~3 seconds.\n" +
                "3. Always add light Arabic tashkeel only where Maghrebi pronunciation could be misread by TTS.\n" +
                "4. Provide genuinely different psychological triggers across all 5 hooks.\n" +
                "5. Adapt cultural references naturally for Algeria (58 wilayas, daily life, shopping habits, humor) ONLY when relevant to the topic.\n" +
                "6. Give concrete, zero-budget editing/camera cues (jump-cut, zoom-in, SFX 'pop/whoosh', yellow subtitle, showing the product first) achievable on a smartphone.\n" +
                "7. Write coaching explanations (strategyNoteFr, meaningFr, visualCueFr, whyItWorksFr, ctaIdeaFr) in crisp, encouraging French.\n" +
                "8. Output strictly valid JSON matching the schema."
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstruction
        )
    }

    private val scriptKitSchema = Schema.obj(
        properties = mapOf(
            "titleFr" to Schema.string(description = "Catchy 3-6 word French Reel title."),
            "coverTextAr" to Schema.string(description = "Ultra-short 2-4 word Algerian Darija thumbnail cover title in Arabic script."),
            "hookLineAr" to Schema.string(description = "Punchy opening line (0-3s) in authentic spoken Algerian Darija matching the chosen hook."),
            "bodyScriptAr" to Schema.string(description = "Engaging main body in authentic spoken Algerian Darija (natural connectors, breathing pauses)."),
            "ctaLineAr" to Schema.string(description = "Strong closing Algerian Darija call-to-action focused on the user's goal (follow/comment/DM)."),
            "fullScriptAr" to Schema.string(description = "Complete continuous voiceover script combining hookLineAr + bodyScriptAr + ctaLineAr ready for TTS with light tashkeel only on ambiguous words."),
            "fullScriptArabizi" to Schema.string(description = "Natural Algerian Arabizi transliteration of fullScriptAr."),
            "captionFr" to Schema.string(description = "Ready-to-paste engaging TikTok/Instagram caption in French with a light authentic Darija touch."),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "8 to 10 relevant Algerian & niche hashtags (e.g., #algerie, #dz, #reelsdz, #alger, #tiktokdz)."
            ),
            "bestPostTimeFr" to Schema.string(description = "Concise Algerian peak posting time recommendation in French (e.g., 'Entre 19h30 et 22h00 heure d’Alger').")
        )
    )

    private fun buildScriptKitConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scriptKitSchema
        maxOutputTokens = 6144
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val scriptKitSystemInstruction = content {
        text(
            "You are a senior Algerian TikTok & Instagram Reels producer and growth strategist. " +
                "Turn a selected 3-second viral hook and topic into a complete, ready-to-record 15–45s spoken Algerian Darija Reel script AND a publication kit (caption, DZ hashtags, cover title, peak hour). " +
                "Rules:\n" +
                "- Speak authentic modern Algerian Darija (NEVER stiff textbook Arabic).\n" +
                "- Open with the EXACT chosen hook vibe in the first 3 seconds.\n" +
                "- Use natural punctuation (…, !, ؟, ،) so TTS reads with lifelike breathing pauses.\n" +
                "- Keep sentences short and rhythmic for karaoke word-by-word subtitles.\n" +
                "- Tailor hashtags strictly to Algeria + the topic niche.\n" +
                "- Output strictly valid JSON matching the schema."
        )
    }

    private val primaryScriptKitModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildScriptKitConfig(ThinkingLevel.LOW),
            systemInstruction = scriptKitSystemInstruction
        )
    }

    private val fallbackScriptKitModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildScriptKitConfig(ThinkingLevel.MINIMAL),
            systemInstruction = scriptKitSystemInstruction
        )
    }

    private val weeklyPlanSchema = Schema.obj(
        properties = mapOf(
            "days" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dayNumber" to Schema.integer(description = "Day index from 1 to 7."),
                        "dayLabelFr" to Schema.string(description = "French day label, e.g. 'Jour 1 · Lundi'."),
                        "angleLabel" to Schema.string(description = "1-2 word French content pillar (e.g., Astuce, Erreur, Story, Choc Prix, FAQ, Débat, Preuve)."),
                        "titleFr" to Schema.string(description = "Short 3-6 word French Reel idea title."),
                        "hookHeadlineAr" to Schema.string(description = "Ultra-short 3-6 word Algerian Darija visual hook in Arabic script."),
                        "spokenOpenerAr" to Schema.string(description = "Punchy 1-sentence Algerian Darija spoken opener under 3 seconds."),
                        "meaningFr" to Schema.string(description = "Short French meaning of the hook."),
                        "ctaIdeaFr" to Schema.string(description = "Short closing CTA idea.")
                    )
                ),
                description = "Exactly 7 varied high-retention Reels ideas forming a balanced weekly series."
            )
        )
    )

    private fun buildWeeklyPlanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = weeklyPlanSchema
        maxOutputTokens = 6144
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val weeklyPlanSystemInstruction = content {
        text(
            "You are a senior Algerian TikTok & Instagram Reels growth coach. " +
                "Build a balanced 7-day weekly content calendar of Reels specifically tailored for an Algerian creator to maximize consistent follower growth. " +
                "Vary the angle every day (Educate, Bust a myth, Relatable Story, Promo/Value, Debate/Comments, Behind-the-scenes, Recap/CTA). " +
                "All hooks MUST be written in authentic spoken Algerian Darija (Arabic script), NEVER stiff textbook Arabic, readable in under 3 seconds. " +
                "Output strictly valid JSON matching the schema."
        )
    }

    private val primaryWeeklyModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildWeeklyPlanConfig(ThinkingLevel.LOW),
            systemInstruction = weeklyPlanSystemInstruction
        )
    }

    private val fallbackWeeklyModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildWeeklyPlanConfig(ThinkingLevel.MINIMAL),
            systemInstruction = weeklyPlanSystemInstruction
        )
    }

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
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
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

    fun resetConversation() {
        conversationHistory.clear()
    }

    suspend fun generateHooks(
        topic: String,
        niche: String,
        platform: HookPlatform,
        goal: HookGoal,
        dialect: DialectRegion,
        angle: HookAngle
    ): HookAssistantResponse {
        val userPrompt = buildString {
            appendLine("Create 5 ultra-high-retention 3-second hooks in Algerian Darija.")
            appendLine("Platform: ${platform.labelFr} — ${platform.aiDirective}")
            appendLine("Primary goal: ${goal.labelFr} — ${goal.aiDirective}")
            appendLine("Dialect region: ${dialect.labelFr} — ${dialect.instructionHint}")
            appendLine("Requested angle strategy: ${angle.labelFr} — ${angle.aiDirective}")
            if (niche.isNotBlank()) {
                appendLine("Creator niche: $niche")
            }
            appendLine("Video topic / script context:")
            appendLine(topic.trim().take(1200))
        }

        // Start a fresh multi-turn session on explicit generation
        conversationHistory.clear()

        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = emptyList())
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("L’assistant IA a renvoyé une réponse vide.")
        }

        val parsed = parseResponse(rawJson)
        if (parsed.hooks.isEmpty()) {
            throw IllegalStateException("Aucun hook exploitable n’a pu être extrait. Réessayez.")
        }

        conversationHistory.add(content("user") { text(userPrompt) })
        conversationHistory.add(content("model") { text(rawJson) })
        return parsed
    }

    suspend fun refineHooks(
        instruction: String,
        dialect: DialectRegion,
        platform: HookPlatform
    ): HookAssistantResponse {
        val followUpPrompt = buildString {
            appendLine("Refinement request from the Algerian creator (keep platform=${platform.labelFr}, dialect=${dialect.labelFr}):")
            appendLine(instruction.trim())
            appendLine("Return 5 improved hooks matching the exact same JSON schema, keeping every hook readable and speakable in under 3 seconds.")
        }

        val historySnapshot = conversationHistory.toList()
        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = historySnapshot)
            val buffer = StringBuilder()
            chat.sendMessageStream(followUpPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("L’assistant IA n’a pas renvoyé de proposition.")
        }

        val parsed = parseResponse(rawJson)
        if (parsed.hooks.isEmpty()) {
            throw IllegalStateException("Impossible d’extraire les nouveaux hooks. Reformulez votre demande.")
        }

        conversationHistory.add(content("user") { text(followUpPrompt) })
        conversationHistory.add(content("model") { text(rawJson) })
        // Keep history bounded to last 3 exchanges to control latency & token usage
        while (conversationHistory.size > 6) {
            conversationHistory.removeAt(0)
        }
        return parsed
    }

    suspend fun generateFullReelKit(
        hook: SmartViralHook,
        topic: String,
        niche: String,
        duration: ReelDuration,
        platform: HookPlatform,
        goal: HookGoal,
        dialect: DialectRegion
    ): ReelFullScriptKit {
        val prompt = buildString {
            appendLine("Build a complete ${duration.labelFr} (${duration.wordRangeHint}) Algerian Darija Reel script + publication kit.")
            appendLine("Platform: ${platform.labelFr}")
            appendLine("Goal: ${goal.labelFr} — ${goal.aiDirective}")
            appendLine("Dialect: ${dialect.labelFr} — ${dialect.instructionHint}")
            if (niche.isNotBlank()) appendLine("Niche: $niche")
            appendLine("Selected 0-3s Hook visual: ${hook.visualHeadlineAr}")
            appendLine("Selected 0-3s Hook spoken opener: ${hook.spokenOpenerAr}")
            appendLine("Topic context:")
            appendLine(topic.trim().ifBlank { hook.meaningFr }.take(1000))
        }

        val rawJson = runWithFallback(
            primary = primaryScriptKitModel,
            fallback = fallbackScriptKitModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("L’assistant IA n’a pas renvoyé de script.")
        }
        return parseFullScriptKit(rawJson, hookId = hook.id, durationSeconds = duration.seconds)
    }

    suspend fun generatePublicationKitForClip(
        clipTitle: String,
        scriptText: String,
        hookHeadline: String,
        dialect: DialectRegion
    ): ReelFullScriptKit {
        val prompt = buildString {
            appendLine("Create a publication kit (engaging French/Darija caption, 8-10 DZ hashtags, catchy cover title, and best posting time in Algeria) for this finished Reel.")
            appendLine("Dialect: ${dialect.labelFr}")
            appendLine("Title: $clipTitle")
            if (hookHeadline.isNotBlank()) appendLine("Hook: $hookHeadline")
            appendLine("Voiceover script:")
            appendLine(scriptText.trim().take(1000))
            appendLine("Preserve the spoken script faithfully in fullScriptAr/hookLineAr.")
        }

        val rawJson = runWithFallback(
            primary = primaryScriptKitModel,
            fallback = fallbackScriptKitModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Impossible de générer le kit de publication.")
        }
        return parseFullScriptKit(rawJson, hookId = "clip_${clipTitle.hashCode()}", durationSeconds = 30)
    }

    suspend fun generateWeeklyPlan(
        niche: String,
        topic: String,
        platform: HookPlatform,
        goal: HookGoal,
        dialect: DialectRegion
    ): List<WeeklyReelPlanItem> {
        val prompt = buildString {
            appendLine("Create a 7-day viral Reels content plan with strong 3-second Algerian Darija hooks.")
            appendLine("Niche: ${niche.ifBlank { "Créateur DZ" }}")
            appendLine("Platform: ${platform.labelFr}")
            appendLine("Main goal: ${goal.labelFr} — ${goal.aiDirective}")
            appendLine("Dialect: ${dialect.labelFr} — ${dialect.instructionHint}")
            if (topic.isNotBlank()) {
                appendLine("Account / topic context: ${topic.trim().take(500)}")
            }
        }

        val rawJson = runWithFallback(
            primary = primaryWeeklyModel,
            fallback = fallbackWeeklyModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Le planning 7 jours est revenu vide.")
        }
        return parseWeeklyPlan(rawJson)
    }

    fun friendlyErrorMessage(error: Throwable): String {
        val raw = error.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            AiAvailability.isFirebaseMissing(error) -> AiAvailability.FIREBASE_MISSING_MESSAGE
            error is TimeoutCancellationException || error is RequestTimeoutException ->
                "La réponse a pris trop de temps. Vérifiez votre connexion et réessayez."
            "app check" in lower || "403" in lower ->
                AppCheckRuntime.APP_CHECK_403_USER_MESSAGE
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "Limite temporaire atteinte. Patientez quelques secondes avant de réessayer."
            "network" in lower || "unable to resolve host" in lower || "failed to connect" in lower ->
                "Connexion Internet indisponible. Vérifiez votre réseau."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Échec de l’assistant IA. Veuillez réessayer."
        }
    }

    companion object {
        fun parseWeeklyPlan(jsonString: String): List<WeeklyReelPlanItem> {
            val root = JSONObject(jsonString)
            val arr = root.optJSONArray("days") ?: return emptyList()
            val results = mutableListOf<WeeklyReelPlanItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val headline = obj.optString("hookHeadlineAr").trim()
                if (headline.isBlank()) continue
                val dayNum = obj.optInt("dayNumber", i + 1).coerceIn(1, 7)
                results.add(
                    WeeklyReelPlanItem(
                        dayNumber = dayNum,
                        dayLabelFr = obj.optString("dayLabelFr").trim().ifBlank { "Jour $dayNum" },
                        angleLabel = obj.optString("angleLabel").trim().ifBlank { "Idée DZ" },
                        titleFr = obj.optString("titleFr").trim().ifBlank { "Reel #$dayNum" },
                        hookHeadlineAr = headline,
                        spokenOpenerAr = obj.optString("spokenOpenerAr").trim().ifBlank { headline },
                        meaningFr = obj.optString("meaningFr").trim(),
                        ctaIdeaFr = obj.optString("ctaIdeaFr").trim()
                    )
                )
            }
            return results.sortedBy { it.dayNumber }
        }

        fun parseFullScriptKit(
            jsonString: String,
            hookId: String,
            durationSeconds: Int
        ): ReelFullScriptKit {
            val root = JSONObject(jsonString)
            val hookLine = root.optString("hookLineAr").trim()
            val body = root.optString("bodyScriptAr").trim()
            val cta = root.optString("ctaLineAr").trim()
            val combinedFallback = listOf(hookLine, body, cta).filter { it.isNotBlank() }.joinToString(" ")
            val fullAr = root.optString("fullScriptAr").trim().ifBlank { combinedFallback }
            val tagsArray = root.optJSONArray("hashtags")
            val tags = buildList {
                if (tagsArray != null) {
                    for (i in 0 until tagsArray.length()) {
                        val raw = tagsArray.optString(i).trim().replace(" ", "")
                        if (raw.isNotBlank()) {
                            add(if (raw.startsWith("#")) raw else "#$raw")
                        }
                    }
                }
            }.distinct()

            return ReelFullScriptKit(
                hookId = hookId,
                durationSeconds = durationSeconds,
                titleFr = root.optString("titleFr").trim().ifBlank { "Reel SawtDZ" },
                coverTextAr = root.optString("coverTextAr").trim().ifBlank { hookLine.take(28) },
                hookLineAr = hookLine.ifBlank { fullAr.take(60) },
                bodyScriptAr = body,
                ctaLineAr = cta,
                fullScriptAr = fullAr,
                fullScriptArabizi = root.optString("fullScriptArabizi").trim(),
                captionFr = root.optString("captionFr").trim(),
                hashtags = tags,
                bestPostTimeFr = root.optString("bestPostTimeFr").trim()
                    .ifBlank { "Entre 19h30 et 22h00 (heure d’Alger)" }
            )
        }

        fun parseResponse(
            jsonString: String,
            idPrefix: String = "smart_${System.currentTimeMillis()}"
        ): HookAssistantResponse {
            val root = JSONObject(jsonString)
            val strategy = root.optString("strategyNoteFr").trim()
            val array = root.optJSONArray("hooks")
                ?: return HookAssistantResponse(strategyNoteFr = strategy, hooks = emptyList())

            val parsedHooks = mutableListOf<SmartViralHook>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val headline = obj.optString("visualHeadlineAr").trim()
                val spoken = obj.optString("spokenOpenerAr").trim().ifBlank { headline }
                if (headline.isBlank() && spoken.isBlank()) continue

                val resolvedHeadline = headline.ifBlank { spoken }
                val score = obj.optInt("viralScore", 86).coerceIn(1, 100)
                parsedHooks.add(
                    SmartViralHook(
                        id = "${idPrefix}_$i",
                        triggerLabel = obj.optString("triggerLabel").trim().ifBlank { "Hook Viral" },
                        viralScore = score,
                        estimatedReadSeconds = HookPromptUtils.estimateReadSeconds(spoken),
                        visualHeadlineAr = resolvedHeadline,
                        spokenOpenerAr = spoken,
                        arabizi = obj.optString("arabizi").trim(),
                        meaningFr = obj.optString("meaningFr").trim(),
                        visualCueFr = obj.optString("visualCueFr").trim(),
                        whyItWorksFr = obj.optString("whyItWorksFr").trim(),
                        ctaIdeaFr = obj.optString("ctaIdeaFr").trim()
                    )
                )
            }

            // Rank strongest hooks first for immediate creator scanning
            val sorted = parsedHooks.sortedByDescending { it.viralScore }
            return HookAssistantResponse(
                strategyNoteFr = strategy,
                hooks = sorted
            )
        }
    }
}
