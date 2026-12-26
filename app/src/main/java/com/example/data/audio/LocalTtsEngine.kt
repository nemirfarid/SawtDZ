package com.example.data.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.model.SpeechTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device Android TextToSpeech synthesizer exporting real WAV files offline
 * directly on the user's phone (zero internet, zero cloud keys).
 */
class LocalTtsEngine(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var isInitialized = false

    private suspend fun ensureInitialized(): TextToSpeech = withContext(Dispatchers.Main) {
        val existing = tts
        if (existing != null && isInitialized) return@withContext existing

        suspendCancellableCoroutine { cont ->
            var engineRef: TextToSpeech? = null
            engineRef = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isInitialized = true
                    tts = engineRef
                    if (cont.isActive) cont.resume(engineRef!!)
                } else {
                    engineRef?.shutdown()
                    if (cont.isActive) {
                        cont.resumeWithException(
                            IllegalStateException("Moteur vocal du téléphone indisponible.")
                        )
                    }
                }
            }
            cont.invokeOnCancellation {
                if (!isInitialized) {
                    engineRef?.shutdown()
                }
            }
        }
    }

    suspend fun synthesizeToWav(
        text: String,
        voice: com.example.data.model.DarijaVoice,
        tone: SpeechTone,
        pace: com.example.data.model.DeliveryPace = com.example.data.model.DeliveryPace.NORMAL,
        preferArabic: Boolean
    ): Pair<ParsedAudio, String> {
        val engine = withTimeout(10_000L) { ensureInitialized() }
        val chosenLocale = selectBestLocale(engine, preferArabic)
            ?: throw IllegalStateException(
                "Aucune voix arabe ou française n’est installée sur ce téléphone. Installez un pack vocal dans Paramètres > Synthèse vocale."
            )

        withContext(Dispatchers.Main) {
            engine.language = chosenLocale
            val genderPitchOffset = if (voice.gender == com.example.data.model.VoiceGender.MALE) -0.14f else 0.06f
            val (rate, tonePitch) = when (tone) {
                SpeechTone.CALM -> 0.88f to 0.94f
                SpeechTone.ENERGETIC -> 1.12f to 1.08f
                SpeechTone.PODCAST -> 0.95f to 0.97f
                SpeechTone.WARM -> 0.97f to 1.04f
                SpeechTone.NATURAL -> 1.0f to 1.0f
            }
            engine.setSpeechRate((rate * pace.localRateMultiplier).coerceIn(0.6f, 1.5f))
            engine.setPitch((tonePitch + genderPitchOffset).coerceIn(0.65f, 1.35f))
        }

        val tempFile = withContext(Dispatchers.IO) {
            File(context.cacheDir, "local_tts_${UUID.randomUUID()}.wav")
        }

        return try {
            withTimeout(25_000L) {
                suspendCancellableCoroutine<Unit> { cont ->
                    val utteranceId = UUID.randomUUID().toString()
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) {
                            if (id == utteranceId && cont.isActive) cont.resume(Unit)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resumeWithException(
                                    IllegalStateException("Échec de la synthèse vocale locale.")
                                )
                            }
                        }

                        override fun onError(id: String?, errorCode: Int) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resumeWithException(
                                    IllegalStateException("Erreur TTS locale (code $errorCode).")
                                )
                            }
                        }
                    })
                    val params = Bundle()
                    val result = engine.synthesizeToFile(text.trim(), params, tempFile, utteranceId)
                    if (result != TextToSpeech.SUCCESS && cont.isActive) {
                        cont.resumeWithException(
                            IllegalStateException("Impossible de générer le fichier audio sur le téléphone.")
                        )
                    }
                    cont.invokeOnCancellation {
                        runCatching { engine.stop() }
                    }
                }
            }

            val bytes = withContext(Dispatchers.IO) { tempFile.readBytes() }
            if (bytes.size <= 44) {
                throw IllegalStateException("Le fichier généré par le téléphone est vide.")
            }
            val parsed = WavAudioUtils.normalizeToWav(bytes, "audio/wav")
            parsed to chosenLocale.displayLanguage
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    /**
     * Voix SawtDZ sur le téléphone : lit un texte dans la première langue disponible de la liste,
     * avec une hauteur et une vitesse choisies (hauteur 1,4 à 1,7 = voix d'enfant).
     */
    suspend fun synthesizeWithParams(
        text: String,
        localeTags: List<String>,
        pitch: Float,
        rate: Float
    ): ParsedAudio {
        val engine = withTimeout(10_000L) { ensureInitialized() }
        val chosen = localeTags.map { Locale.forLanguageTag(it) }.firstOrNull { locale ->
            engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        } ?: throw IllegalStateException(
            "Le téléphone n'a pas de voix pour cette langue. Installe-la dans Paramètres > Synthèse vocale (Google)."
        )
        withContext(Dispatchers.Main) {
            engine.language = chosen
            engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
            engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        }
        val tempFile = withContext(Dispatchers.IO) {
            File(context.cacheDir, "sawt_tts_${UUID.randomUUID()}.wav")
        }
        return try {
            withTimeout(120_000L) {
                suspendCancellableCoroutine<Unit> { cont ->
                    val utteranceId = UUID.randomUUID().toString()
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) {
                            if (id == utteranceId && cont.isActive) cont.resume(Unit)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resumeWithException(IllegalStateException("Échec de la voix du téléphone."))
                            }
                        }

                        override fun onError(id: String?, errorCode: Int) {
                            if (id == utteranceId && cont.isActive) {
                                cont.resumeWithException(IllegalStateException("Erreur de la voix du téléphone (code $errorCode)."))
                            }
                        }
                    })
                    val result = engine.synthesizeToFile(text.trim(), Bundle(), tempFile, utteranceId)
                    if (result != TextToSpeech.SUCCESS && cont.isActive) {
                        cont.resumeWithException(IllegalStateException("Impossible de générer le son sur le téléphone."))
                    }
                    cont.invokeOnCancellation { runCatching { engine.stop() } }
                }
            }
            val bytes = withContext(Dispatchers.IO) { tempFile.readBytes() }
            if (bytes.size <= 44) throw IllegalStateException("Le son fabriqué par le téléphone est vide.")
            WavAudioUtils.normalizeToWav(bytes, "audio/wav")
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private fun selectBestLocale(engine: TextToSpeech, preferArabic: Boolean): Locale? {
        val candidates = if (preferArabic) {
            listOf(
                Locale.forLanguageTag("ar-DZ"),
                Locale.forLanguageTag("ar-MA"),
                Locale.forLanguageTag("ar-TN"),
                Locale.forLanguageTag("ar"),
                Locale.forLanguageTag("fr-DZ"),
                Locale.FRENCH
            )
        } else {
            listOf(
                Locale.forLanguageTag("fr-DZ"),
                Locale.FRENCH,
                Locale.forLanguageTag("ar-DZ"),
                Locale.forLanguageTag("ar")
            )
        }
        for (locale in candidates) {
            val availability = engine.isLanguageAvailable(locale)
            if (availability >= TextToSpeech.LANG_AVAILABLE) {
                Log.d(TAG, "Selected local TTS locale: ${locale.toLanguageTag()}")
                return locale
            }
        }
        return null
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isInitialized = false
    }

    companion object {
        private const val TAG = "LocalTtsEngine"
    }
}
