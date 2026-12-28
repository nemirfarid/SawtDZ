package com.example.data.ai

import android.util.Log
import com.example.app.AppCheckRuntime
import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.model.AudioClipEntity
import com.example.data.model.CinemaColorGrade
import com.example.data.model.ClipCategory
import com.example.data.model.DialectRegion
import com.example.data.model.DiscoveredViralTrend
import com.example.data.model.HookPlatform
import com.example.data.model.ReelPhotoPack
import com.example.data.model.SlideTransitionStyle
import com.example.data.model.ViralAdaptationResult
import com.example.data.model.ViralFormatBlueprint
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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

private const val TAG = "ViralTrendAiService"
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
 * Firebase AI Logic service that analyzes current viral short-form video mechanics (global + DZ)
 * and adapts the user's SawtDZ Reel directly to winning formats (structured JSON, zero mocks).
 */
class ViralTrendAiService {

    private val trendsSchema = Schema.obj(
        properties = mapOf(
            "trends" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "titleFr" to Schema.string(description = "Short catchy French name (2-4 words)."),
                        "badgeLabel" to Schema.string(description = "Short retention metric badge (e.g. 'Rétention 3s', 'Saves IG', 'COD DZ')."),
                        "platform" to Schema.string(description = "Best platform (e.g. 'TikTok DZ', 'Instagram Reels', 'YouTube Shorts')."),
                        "whyTrendingFr" to Schema.string(description = "Why this format currently goes viral (1 concise French sentence)."),
                        "hookIdeaAr" to Schema.string(description = "Punchy opening hook in natural Algerian Darija Arabic script (3-8 words)."),
                        "hookMeaningFr" to Schema.string(description = "French translation of the hook."),
                        "editingTipFr" to Schema.string(description = "Concrete editing instruction (cuts, pacing, 2.6s resets, lighting)."),
                        "colorGradeId" to Schema.enumeration(CinemaColorGrade.entries.map { it.id }),
                        "transitionId" to Schema.enumeration(SlideTransitionStyle.entries.map { it.id }),
                        "hookSfxId" to Schema.enumeration(HookSfxType.entries.map { it.id }),
                        "ambientBedId" to Schema.enumeration(AmbientBedStyle.entries.map { it.id }),
                        "photoPackId" to Schema.enumeration(ReelPhotoPack.entries.map { it.id }),
                        "enableViralPacing" to Schema.boolean(),
                        "enableFilmGrain" to Schema.boolean()
                    )
                ),
                description = "Exactly 4 distinct high-retention viral video trends tailored to the niche."
            )
        )
    )

    private val adaptationSchema = Schema.obj(
        properties = mapOf(
            "adaptedHookAr" to Schema.string(description = "Punchy 0-3s hook in natural Algerian Darija matching the chosen viral blueprint."),
            "triggerLabel" to Schema.string(description = "Short 1-2 word psychological trigger label in French."),
            "whyItConvertsFr" to Schema.string(description = "Concise explanation of why this adaptation improves retention/views."),
            "beatPlanFr" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 timed editing beats (e.g. '0-3s: Zoom hook + preuve', '3-7s: Problème DZ', '7-12s: Solution', 'Fin: Boucle')."
            ),
            "seamlessLoopLineAr" to Schema.string(description = "Short closing Darija phrase that bridges seamlessly back to the opening hook."),
            "colorGradeId" to Schema.enumeration(CinemaColorGrade.entries.map { it.id }),
            "transitionId" to Schema.enumeration(SlideTransitionStyle.entries.map { it.id }),
            "hookSfxId" to Schema.enumeration(HookSfxType.entries.map { it.id }),
            "ambientBedId" to Schema.enumeration(AmbientBedStyle.entries.map { it.id }),
            "recommendRemoveSilences" to Schema.boolean(),
            "recommendViralPacing" to Schema.boolean(),
            "captionSuggestionFr" to Schema.string(description = "Scroll-stopping short caption in French/Darija ready to publish."),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 relevant Algerian & viral hashtags without spaces."
            )
        )
    )

    private val systemInstruction = content {
        text(
            "You are a viral short-form video strategist specializing in 2025/2026 TikTok, Instagram Reels, " +
                "YouTube Shorts, and the Algerian (Darija / 58 wilayas / COD) creator ecosystem. " +
                "Apply proven retention mechanics:\n" +
                "- 3-second hook (open loop, callout, contradiction, or proof-first — never greetings).\n" +
                "- Visual reset every 2.5–3 seconds (punch-in zoom, slide, cutaway) and aggressive dead-air/silence removal.\n" +
                "- Authentic Algerian Darija (natural spoken style, local pain points, Ibn Bladi trust, COD social proof).\n" +
                "- Seamless replay loop endings for 2x watch-through signals.\n" +
                "- Output strictly valid JSON matching the requested schema."
        )
    }

    private fun trendsConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = trendsSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun adaptationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = adaptationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryTrendsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = trendsConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstruction
        )
    }

    private val fallbackTrendsModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = trendsConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstruction
        )
    }

    private val primaryAdaptModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = adaptationConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstruction
        )
    }

    private val fallbackAdaptModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = adaptationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstruction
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

    private suspend fun runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        suspend fun streamFrom(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            return buffer.toString()
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                AppCheckRuntime.withAppCheckRetry(TAG) { streamFrom(primary) }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary viral AI timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary viral AI hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { streamFrom(fallback) }
    }

    suspend fun discoverTrendsForNiche(
        niche: String,
        dialect: DialectRegion,
        platform: HookPlatform
    ): List<DiscoveredViralTrend> {
        val prompt = buildString {
            appendLine("Identify 4 of the most viral short-form video formats working right now on ${platform.labelFr} for creators in Algeria & worldwide.")
            appendLine("Creator niche/topic: ${niche.ifBlank { "Création de contenu / E-commerce DZ" }}")
            appendLine("Dialect style: ${dialect.labelFr} (${dialect.instructionHint})")
            appendLine("Include authentic Algerian Darija hooks and concrete color grade / transition / SFX editing recipes.")
        }
        val json = runWithFallback(primaryTrendsModel, fallbackTrendsModel, prompt)
        if (json.isBlank()) throw IllegalStateException("L’analyse des tendances virales est revenue vide.")
        return parseTrendsJson(json)
    }

    suspend fun adaptClipToBlueprint(
        clip: AudioClipEntity,
        blueprint: ViralFormatBlueprint
    ): ViralAdaptationResult {
        val category = ClipCategory.fromId(clip.category)
        val dialect = DialectRegion.fromId(clip.dialectId)
        val prompt = buildString {
            appendLine("Adapt this SawtDZ audio Reel to match the following viral video format blueprint.")
            appendLine("BLUEPRINT: ${blueprint.titleFr} (${blueprint.badgeLabel} — ${blueprint.platformHint})")
            appendLine("Blueprint strategy: ${blueprint.shortDescriptionFr}")
            appendLine("Retention rule: ${blueprint.retentionRuleFr}")
            appendLine("USER CLIP TITLE: ${clip.title}")
            appendLine("Category: ${category.labelFr}, Dialect: ${dialect.labelFr}, Duration: ${clip.durationMs / 1000}s")
            val script = clip.darijaArabic.ifBlank { clip.sourceText }.trim()
            if (script.isNotBlank()) {
                appendLine("Script/Text:")
                appendLine(script.take(800))
            }
            appendLine("Generate a punchy adapted Darija hook, 3-4 timed editing beats every 2.5-3s, a seamless replay loop closing line, optimal editing settings, caption, and DZ hashtags.")
        }
        val json = runWithFallback(primaryAdaptModel, fallbackAdaptModel, prompt)
        if (json.isBlank()) throw IllegalStateException("L’adaptation virale est revenue vide.")
        return parseAdaptationJson(json, blueprint)
    }

    fun friendlyErrorMessage(error: Throwable): String {
        val lower = error.message.orEmpty().lowercase()
        return when {
            AiAvailability.isFirebaseMissing(error) -> AiAvailability.FIREBASE_MISSING_MESSAGE
            error is TimeoutCancellationException || error is RequestTimeoutException ->
                "L’analyse des tendances virales a expiré. Réessayez."
            "app check" in lower || "403" in lower ->
                AppCheckRuntime.APP_CHECK_403_USER_MESSAGE
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "Quota IA temporairement atteint. Patientez quelques instants."
            "network" in lower || "unable to resolve host" in lower || "failed to connect" in lower ->
                "Connexion Internet requise pour scanner les tendances virales."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Impossible d’adapter la vidéo aux tendances pour le moment."
        }
    }

    companion object {
        fun parseTrendsJson(rawJson: String): List<DiscoveredViralTrend> {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("trends") ?: return emptyList()
            val out = mutableListOf<DiscoveredViralTrend>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("titleFr").trim()
                val hookAr = obj.optString("hookIdeaAr").trim()
                if (title.isBlank() || hookAr.isBlank()) continue
                out.add(
                    DiscoveredViralTrend(
                        id = "ai_trend_${i}_${title.hashCode()}",
                        titleFr = title,
                        badgeLabel = obj.optString("badgeLabel").trim().ifBlank { "Viral" },
                        platform = obj.optString("platform").trim().ifBlank { "TikTok · Reels" },
                        whyTrendingFr = obj.optString("whyTrendingFr").trim(),
                        hookIdeaAr = hookAr,
                        hookMeaningFr = obj.optString("hookMeaningFr").trim(),
                        editingTipFr = obj.optString("editingTipFr").trim(),
                        colorGrade = CinemaColorGrade.fromId(obj.optString("colorGradeId")),
                        transition = SlideTransitionStyle.fromId(obj.optString("transitionId")),
                        hookSfx = HookSfxType.fromId(obj.optString("hookSfxId")),
                        ambientBed = AmbientBedStyle.fromId(obj.optString("ambientBedId")),
                        photoPack = ReelPhotoPack.fromId(obj.optString("photoPackId")),
                        enableViralPacing = obj.optBoolean("enableViralPacing", true),
                        enableFilmGrain = obj.optBoolean("enableFilmGrain", true)
                    )
                )
            }
            return out
        }

        fun parseAdaptationJson(
            rawJson: String,
            fallbackBlueprint: ViralFormatBlueprint
        ): ViralAdaptationResult {
            val obj = JSONObject(rawJson)
            val beatsArr = obj.optJSONArray("beatPlanFr")
            val beats = buildList {
                if (beatsArr != null) {
                    for (i in 0 until beatsArr.length()) {
                        val b = beatsArr.optString(i).trim()
                        if (b.isNotBlank()) add(b)
                    }
                }
            }
            val tagsArr = obj.optJSONArray("hashtags")
            val tags = buildList {
                if (tagsArr != null) {
                    for (i in 0 until tagsArr.length()) {
                        val raw = tagsArr.optString(i).trim().replace(" ", "")
                        if (raw.isNotBlank()) {
                            val normalized = if (raw.startsWith("#")) raw else "#$raw"
                            if (normalized !in this) add(normalized)
                        }
                    }
                }
            }
            return ViralAdaptationResult(
                blueprintId = fallbackBlueprint.id,
                adaptedHookAr = obj.optString("adaptedHookAr").trim().ifBlank { fallbackBlueprint.exampleHookAr },
                triggerLabel = obj.optString("triggerLabel").trim().ifBlank { fallbackBlueprint.badgeLabel },
                whyItConvertsFr = obj.optString("whyItConvertsFr").trim().ifBlank { fallbackBlueprint.shortDescriptionFr },
                beatPlanFr = beats.ifEmpty { listOf(fallbackBlueprint.retentionRuleFr) },
                seamlessLoopLineAr = obj.optString("seamlessLoopLineAr").trim(),
                recommendedColorGrade = CinemaColorGrade.fromId(
                    obj.optString("colorGradeId").ifBlank { fallbackBlueprint.recommendedGrade.id }
                ),
                recommendedTransition = SlideTransitionStyle.fromId(
                    obj.optString("transitionId").ifBlank { fallbackBlueprint.recommendedTransition.id }
                ),
                recommendedSfx = HookSfxType.fromId(
                    obj.optString("hookSfxId").ifBlank { fallbackBlueprint.recommendedSfx.id }
                ),
                recommendedAmbient = AmbientBedStyle.fromId(
                    obj.optString("ambientBedId").ifBlank { fallbackBlueprint.recommendedAmbient.id }
                ),
                recommendRemoveSilences = obj.optBoolean("recommendRemoveSilences", fallbackBlueprint.recommendedRemoveSilences),
                recommendViralPacing = obj.optBoolean("recommendViralPacing", fallbackBlueprint.recommendedViralPacing),
                captionSuggestionFr = obj.optString("captionSuggestionFr").trim(),
                hashtags = tags
            )
        }
    }
}
