package com.example.data.voice

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Parle au moteur « SawtDZ PC » de l'ordinateur, sur le Wi-Fi de la maison.
 * Le texte va du téléphone au PC et le son revient : rien ne passe par Internet.
 */
class SawtPcClient {
    private val quickClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    // Sans carte graphique, une longue phrase peut prendre plusieurs minutes.
    private val slowClient = quickClient.newBuilder()
        .readTimeout(20, TimeUnit.MINUTES)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.MINUTES)
        .build()

    suspend fun fetchState(address: String): PcEngineState {
        val base = normalizeAddress(address)
        val request = Request.Builder().url("$base/sawt/v1/etat").get().build()
        val body = execute(quickClient, request, address).use { resp ->
            if (!resp.isSuccessful) throw IOException(httpError(resp))
            resp.body?.string().orEmpty()
        }
        return withContext(Dispatchers.Default) { parseState(body) }
    }

    /** Fabrique une phrase sur le PC et renvoie le WAV. */
    suspend fun speak(
        address: String,
        text: String,
        config: RoleVoiceConfig,
        stripVowels: Boolean = false
    ): ByteArray {
        val base = normalizeAddress(address)
        val json = JSONObject()
            .put("texte", text)
            .put("voix", config.pcVoiceId)
            .put("modele", config.pcModel)
            .put("vitesse", config.speed.toDouble())
            .put("hauteur", config.pitch.toDouble())
            .put("sans_voyelles", stripVowels)
            .put("qualite", if (config.fast) "rapide" else "normale")
        val request = Request.Builder()
            .url("$base/sawt/v1/parler")
            .post(json.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return execute(slowClient, request, address).use { resp ->
            if (!resp.isSuccessful) throw IOException(httpError(resp))
            val bytes = resp.body?.bytes() ?: ByteArray(0)
            if (bytes.size <= 44) throw IOException("Le PC a renvoyé un son vide.")
            bytes
        }
    }

    private suspend fun execute(client: OkHttpClient, request: Request, address: String): Response =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(IOException(friendlyNetworkError(e, address), e))
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) cont.resume(response) else response.close()
                }
            })
        }

    private fun httpError(resp: Response): String {
        val detail = runCatching {
            JSONObject(resp.body?.string().orEmpty()).optString("detail")
        }.getOrNull().orEmpty()
        return when {
            detail.isNotBlank() -> "SawtDZ PC : $detail"
            resp.code == 404 -> "Ce PC n'a pas encore SawtDZ PC (ancienne version de l'outil). Installe la nouvelle version."
            else -> "SawtDZ PC a répondu une erreur (${resp.code})."
        }
    }

    companion object {
        const val DEFAULT_PORT = 7860

        /** « 192.168.1.20 », « 192.168.1.20:7860 » ou « http://… » -> http://192.168.1.20:7860 */
        fun normalizeAddress(raw: String): String {
            var a = raw.trim().trimEnd('/')
            require(a.isNotEmpty()) { "Écris d'abord l'adresse du PC (elle s'affiche dans la fenêtre de SawtDZ PC)." }
            a = a.removePrefix("http://").removePrefix("https://")
            a = a.substringBefore('/')
            val host = a.substringBefore(':').lowercase()
            require(!(host.startsWith("127.") || host == "localhost" || host == "0.0.0.0")) {
                "$host est l'adresse du PC pour lui-même : le téléphone ne peut pas l'utiliser. " +
                    "Écris l'adresse affichée en grand dans la fenêtre noire de SawtDZ PC (elle commence souvent par 192.168.)."
            }
            if (!a.contains(':')) a = "$a:$DEFAULT_PORT"
            return "http://$a"
        }

        fun friendlyNetworkError(e: Throwable, address: String): String = when (e) {
            is ConnectException, is UnknownHostException ->
                "Le PC ($address) ne répond pas. Vérifie que SawtDZ PC est lancé, que le téléphone est sur le même Wi-Fi, et que Windows a autorisé l'accès au réseau."
            is SocketTimeoutException ->
                "Le PC met trop de temps à répondre. Laisse la fenêtre SawtDZ PC ouverte et réessaie."
            else -> "Connexion au PC impossible : ${e.localizedMessage ?: e.javaClass.simpleName}"
        }

        fun parseState(json: String): PcEngineState {
            val o = JSONObject(json)
            fun strings(arr: JSONArray?): List<String> =
                if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it) }
            val voicesJson = o.optJSONArray("voix") ?: JSONArray()
            val voices = (0 until voicesJson.length()).map { i ->
                val v = voicesJson.getJSONObject(i)
                PcVoiceInfo(
                    id = v.optString("id"),
                    name = v.optString("nom", v.optString("id")),
                    type = v.optString("type", "reference"),
                    languages = strings(v.optJSONArray("langues")).ifEmpty { listOf("ar") },
                    suggestedRole = v.optString("role", "")
                )
            }
            val modelsJson = o.optJSONArray("modeles") ?: JSONArray()
            val models = (0 until modelsJson.length()).map { i ->
                val m = modelsJson.getJSONObject(i)
                PcModelInfo(m.optString("id"), m.optString("nom"), m.optBoolean("pret", false), m.optString("langue", "ar"))
            }
            return PcEngineState(
                engineName = o.optString("moteur", "SawtDZ PC"),
                version = o.optString("version", "?"),
                device = o.optString("appareil", ""),
                busy = o.optBoolean("occupe", false),
                voices = voices,
                models = models
            )
        }
    }
}
