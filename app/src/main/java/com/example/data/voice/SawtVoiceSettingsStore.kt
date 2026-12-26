package com.example.data.voice

import android.content.Context

/** Réglages des voix SawtDZ, gardés sur le téléphone. */
class SawtVoiceSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sawt_voix", Context.MODE_PRIVATE)

    var pcAddress: String
        get() = prefs.getString("pc_address", "").orEmpty()
        set(value) = prefs.edit().putString("pc_address", value.trim()).apply()

    var lessonLanguage: LessonLanguage
        get() = LessonLanguage.fromId(prefs.getString("lesson_language", null))
        set(value) = prefs.edit().putString("lesson_language", value.id).apply()

    var lessonBackend: VoiceBackend
        get() = VoiceBackend.fromId(prefs.getString("lesson_backend", null))
        set(value) = prefs.edit().putString("lesson_backend", value.id).apply()

    var lessonText: String
        get() = prefs.getString("lesson_text", "").orEmpty()
        set(value) = prefs.edit().putString("lesson_text", value).apply()

    var lessonTitle: String
        get() = prefs.getString("lesson_title", "").orEmpty()
        set(value) = prefs.edit().putString("lesson_title", value).apply()

    var gapMs: Long
        get() = prefs.getLong("gap_ms", 700L)
        set(value) = prefs.edit().putLong("gap_ms", value.coerceIn(200L, 3000L)).apply()

    var fastMode: Boolean
        get() = prefs.getBoolean("fast_mode", false)
        set(value) = prefs.edit().putBoolean("fast_mode", value).apply()

    private fun key(language: LessonLanguage, role: VoiceRole, field: String) = "role_${language.id}_${role.id}_$field"

    fun roleConfig(language: LessonLanguage, role: VoiceRole): RoleVoiceConfig {
        val d = SawtVoiceDefaults.forRole(language, role)
        return RoleVoiceConfig(
            backend = d.backend,
            pcVoiceId = prefs.getString(key(language, role, "voice"), null) ?: d.pcVoiceId,
            pcModel = prefs.getString(key(language, role, "model"), null) ?: d.pcModel,
            speed = prefs.getFloat(key(language, role, "speed"), d.speed),
            pitch = prefs.getFloat(key(language, role, "pitch"), d.pitch)
        )
    }

    fun saveRoleConfig(language: LessonLanguage, role: VoiceRole, config: RoleVoiceConfig) {
        prefs.edit()
            .putString(key(language, role, "voice"), config.pcVoiceId)
            .putString(key(language, role, "model"), config.pcModel)
            .putFloat(key(language, role, "speed"), config.speed)
            .putFloat(key(language, role, "pitch"), config.pitch)
            .apply()
    }

    fun resetRoleConfig(language: LessonLanguage, role: VoiceRole) {
        prefs.edit()
            .remove(key(language, role, "voice"))
            .remove(key(language, role, "model"))
            .remove(key(language, role, "speed"))
            .remove(key(language, role, "pitch"))
            .apply()
    }
}
