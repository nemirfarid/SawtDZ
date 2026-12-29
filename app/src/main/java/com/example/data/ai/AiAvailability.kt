package com.example.data.ai

/**
 * Le Studio IA (Gemini via Firebase) n'existe que si l'APK a été compilé avec google-services.json.
 * Sans lui, Firebase lève « Default FirebaseApp is not initialized » : on le traduit en message clair
 * qui propose les moteurs de voix qui marchent sans Firebase.
 */
object AiAvailability {
    const val FIREBASE_MISSING_MESSAGE =
        "Cette fonction IA a besoin de Firebase, pas encore activé dans cette version. " +
            "Pour fabriquer la voix, colle ta clé Gemini gratuite dans « Clés des voix » du Studio, " +
            "ou choisis le moteur « Darija pro » (Natiq)."

    fun isFirebaseMissing(error: Throwable?): Boolean {
        var e = error
        while (e != null) {
            val m = e.message.orEmpty().lowercase()
            if ("firebaseapp is not initialized" in m || "default firebaseapp" in m ||
                "initializeapp" in m
            ) return true
            e = e.cause
        }
        return false
    }
}
