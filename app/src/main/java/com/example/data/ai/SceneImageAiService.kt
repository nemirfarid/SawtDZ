package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import com.example.app.AppCheckRuntime
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.ReelAspectRatio
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

private const val TAG = "SceneImageAiService"
private const val PROMPT_PRIMARY_TIMEOUT_MS = 25_000L
private const val PROMPT_FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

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

data class GeneratedSceneAsset(
    val uriString: String,
    val sceneLabelFr: String,
    val promptEn: String
)

/**
 * Generates bespoke photorealistic scene backgrounds per Reel via Firebase AI Logic:
 * 1) Plans 3 distinct cinematic scenes matching the Algerian Darija script (gemini-4-hydrogen -> flash-lite failover).
 * 2) Synthesizes each scene photograph via gemini-nano-banana-2.1 (strictly no mocks; surfaces real errors).
 */
class SceneImageAiService {

    private val scenePlanSchema = Schema.obj(
        properties = mapOf(
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "labelFr" to Schema.string(
                            description = "Short 2 to 4 word French label describing the visual scene (e.g., 'Rue d’Alger dorée', 'Produit en studio')."
                        ),
                        "promptEn" to Schema.string(
                            description = "Detailed photorealistic photography prompt in English depicting the scene. Vertical cinematic framing, authentic North African / Algerian aesthetic when relevant, rich natural lighting, NO text, NO words, NO logos, NO watermarks."
                        )
                    )
                ),
                description = "Exactly 3 cohesive but distinct cinematic scenes progressing from Hook (0-3s) to Body to Ending."
            )
        )
    )

    private fun scenePlanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = scenePlanSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val scenePlanSystemInstruction = content {
        text(
            "You are a cinematographer and art director for high-retention Algerian TikTok and Instagram Reels. " +
                "Given a voiceover script and title, design EXACTLY 3 photorealistic, emotionally vivid visual scenes " +
                "that match the story arc (1: scroll-stopping opening shot, 2: informative middle shot, 3: memorable closing shot). " +
                "CRITICAL RULES:\n" +
                "- Write every promptEn as a crisp editorial photograph description (lens, golden-hour or studio light, depth of field, authentic atmosphere).\n" +
                "- NEVER include any text, letters, numbers, captions, UI elements, logos, or watermarks in the image prompt.\n" +
                "- Keep authentic Algerian/Mediterranean warmth where appropriate to the topic.\n" +
                "- Output strictly valid JSON matching the schema."
        )
    }

    private val primaryPlanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = scenePlanConfig(ThinkingLevel.LOW),
            systemInstruction = scenePlanSystemInstruction
        )
    }

    private val fallbackPlanModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = scenePlanConfig(ThinkingLevel.MINIMAL),
            systemInstruction = scenePlanSystemInstruction
        )
    }

    private fun createImageModel(ratio: ReelAspectRatio): GenerativeModel {
        val sdkRatio = when (ratio) {
            ReelAspectRatio.VERTICAL_9_16 -> AspectRatio.PORTRAIT_9x16
            ReelAspectRatio.PORTRAIT_4_5 -> AspectRatio.PORTRAIT_3x4
            ReelAspectRatio.SQUARE_1_1 -> AspectRatio.SQUARE_1x1
        }
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(sdkRatio)
                .setImageSize(ImageSize.SIZE_1K)
                .build()
        }
        return Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config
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

    private suspend fun <T> runWithPlanFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PROMPT_PRIMARY_TIMEOUT_MS) {
                AppCheckRuntime.withAppCheckRetry(TAG) { block(primaryPlanModel) }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary scene planner timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary scene planner hit transient error; falling back", e)
        }
        return withTimeout(PROMPT_FALLBACK_TIMEOUT_MS) { block(fallbackPlanModel) }
    }

    suspend fun generateScenesForClip(
        context: Context,
        clip: AudioClipEntity,
        aspectRatio: ReelAspectRatio,
        sceneCount: Int = 3,
        onStatus: (String, Float) -> Unit
    ): List<GeneratedSceneAsset> {
        val category = ClipCategory.fromId(clip.category)
        val scriptContext = buildString {
            appendLine("Clip title: ${clip.title}")
            appendLine("Category: ${category.labelFr}")
            val script = clip.darijaArabic.ifBlank { clip.sourceText }.trim()
            if (script.isNotBlank()) {
                appendLine("Script / topic:")
                appendLine(script.take(700))
            }
            if (clip.sourceText.isNotBlank() && clip.sourceText != script) {
                appendLine("French summary:")
                appendLine(clip.sourceText.trim().take(350))
            }
            appendLine("Target aspect ratio: ${aspectRatio.shortLabel}")
        }

        onStatus("Scénarisation des $sceneCount plans visuels…", 0.08f)
        val planJson = runWithPlanFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(scriptContext).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (planJson.isBlank()) {
            throw IllegalStateException("Le plan des scènes IA est revenu vide.")
        }

        val planned = parseScenePlan(planJson).take(sceneCount.coerceIn(1, 3))
        if (planned.isEmpty()) {
            throw IllegalStateException("Aucune scène exploitable n’a été générée.")
        }

        val imageModel = createImageModel(aspectRatio)
        val outDir = File(context.filesDir, "ai_scenes").apply { if (!exists()) mkdirs() }
        val results = mutableListOf<GeneratedSceneAsset>()
        val ts = System.currentTimeMillis()

        planned.forEachIndexed { idx, (labelFr, promptEn) ->
            currentCoroutineContext().ensureActive()
            val progressStart = 0.16f + (idx.toFloat() / planned.size.toFloat()) * 0.80f
            onStatus("Image ${idx + 1}/${planned.size} · $labelFr…", progressStart)

            val safePrompt = "$promptEn Ultra-realistic editorial photography, natural cinematic lighting, shallow depth of field, high detail, absolutely no text, no words, no letters, no watermark, no logos."
            val bitmap = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
                AppCheckRuntime.withAppCheckRetry(TAG) {
                    val response = imageModel.generateContent(safePrompt)
                    response.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()?.image
                }
            } ?: throw IllegalStateException("Aucune image renvoyée par le modèle pour la scène ${idx + 1}.")

            val file = File(outDir, "scene_${clip.id}_${ts}_$idx.jpg")
            withContext(Dispatchers.IO) {
                FileOutputStream(file).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
                }
            }
            results.add(
                GeneratedSceneAsset(
                    uriString = Uri.fromFile(file).toString(),
                    sceneLabelFr = labelFr,
                    promptEn = promptEn
                )
            )
        }

        onStatus("${results.size} scènes IA prêtes !", 1f)
        return results
    }

    fun friendlyErrorMessage(error: Throwable): String {
        val raw = error.message.orEmpty()
        val lower = raw.lowercase()
        return when {
            AiAvailability.isFirebaseMissing(error) -> AiAvailability.FIREBASE_MISSING_MESSAGE
            error is TimeoutCancellationException || error is RequestTimeoutException ->
                "La génération d’image IA a expiré (60 s). Réessayez."
            "app check" in lower || "403" in lower ->
                AppCheckRuntime.APP_CHECK_403_USER_MESSAGE
            "billing" in lower || "blaze" in lower ->
                "La génération d’images IA nécessite l’activation du forfait Firebase Blaze sur le projet."
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "Quota d’images IA temporairement atteint. Patientez quelques instants."
            "network" in lower || "unable to resolve host" in lower || "failed to connect" in lower ->
                "Connexion Internet indisponible pour générer les scènes IA."
            else -> error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Échec de la génération des images IA."
        }
    }

    companion object {
        fun parseScenePlan(jsonString: String): List<Pair<String, String>> {
            val root = JSONObject(jsonString)
            val arr = root.optJSONArray("scenes") ?: return emptyList()
            val out = mutableListOf<Pair<String, String>>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val prompt = obj.optString("promptEn").trim()
                if (prompt.isBlank()) continue
                val label = obj.optString("labelFr").trim().ifBlank { "Scène ${i + 1}" }
                out.add(label to prompt)
            }
            return out
        }
    }
}
