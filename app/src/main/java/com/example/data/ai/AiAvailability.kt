package com.example.data.ai

/**
 * Le Studio IA (Gemini via Firebase) n'existe que si l'APK a été compilé avec google-services.json.
 * Sans lui, Firebase lève « Default FirebaseApp is not initialized » : on le traduit en message clair
 * qui propose les moteurs de voix qui marchent sans Firebase.
 */
object AiAvailability {
    const val FIREBASE_MISSING_MESSAGE =
        "Le Studio IA n'est pas activé dans cette version de l'appli (clés Firebase pas encore ajoutées). " +
            "Écris ton texte en darija et choisis le moteur « Hors-ligne » pour fabriquer la voix."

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
