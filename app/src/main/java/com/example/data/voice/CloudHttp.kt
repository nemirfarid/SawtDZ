package com.example.data.voice

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Réponse HTTP lue entièrement hors du fil principal. */
class CloudHttpResult(val code: Int, val body: ByteArray, val headers: Map<String, String>) {
    val text: String get() = String(body, Charsets.UTF_8)
}

/** Appels réseau des moteurs de voix en ligne (Gemini, Natiq). */
object CloudHttp {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(150, TimeUnit.SECONDS)
        .build()

    /** Le corps est lu dans le rappel d'OkHttp, jamais sur le fil principal. */
    suspend fun execute(request: Request): CloudHttpResult = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { runCatching { call.cancel() } }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(IOException(networkMessage(e), e))
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use {
                        val bytes = it.body?.bytes() ?: ByteArray(0)
                        val headers = it.headers.toMultimap().mapValues { (_, v) -> v.firstOrNull().orEmpty() }
                            .mapKeys { (k, _) -> k.lowercase() }
                        if (cont.isActive) cont.resume(CloudHttpResult(it.code, bytes, headers))
                    }
                } catch (e: IOException) {
                    if (cont.isActive) cont.resumeWithException(IOException(networkMessage(e), e))
                }
            }
        })
    }

    fun networkMessage(e: Throwable): String = when (e) {
        is UnknownHostException -> "Pas de connexion Internet. Vérifie ton réseau."
        is SocketTimeoutException -> "Le serveur de voix a mis trop de temps à répondre. Réessaie."
        else -> "Connexion impossible au serveur de voix (${e.javaClass.simpleName})."
    }
}
