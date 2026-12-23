package com.example.data.local

import android.content.Context
import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.model.CinemaColorGrade
import com.example.data.model.DarijaCatalog
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelDuration
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelVisualTheme
import com.example.data.model.SlideTransitionStyle

data class CreatorProfile(
    val handleText: String = "",
    val defaultVoiceId: String = DarijaCatalog.voices.first().id,
    val defaultThemeId: String = ReelVisualTheme.ALGER_NUIT.id,
    val defaultCtaText: String = "تابعني للمزيد ✨",
    val defaultHookSfxId: String = HookSfxType.WHOOSH.id,
    val defaultAmbientBedId: String = AmbientBedStyle.ORIENTAL_PULSE.id,
    val defaultDurationSeconds: Int = ReelDuration.MEDIUM_30.seconds,
    val defaultCleanMode: Boolean = true,
    val defaultPhotoPackId: String = ReelPhotoPack.AUTO.id,
    val defaultAspectRatioId: String = ReelAspectRatio.VERTICAL_9_16.id,
    val defaultTransitionStyleId: String = SlideTransitionStyle.SLIDE_LEFT.id,
    val defaultColorGradeId: String = CinemaColorGrade.NATURAL.id,
    val defaultFilmGrainEnabled: Boolean = true
) {
    val defaultTheme: ReelVisualTheme
        get() = ReelVisualTheme.entries.firstOrNull { it.id == defaultThemeId } ?: ReelVisualTheme.ALGER_NUIT

    val defaultHookSfx: HookSfxType
        get() = HookSfxType.fromId(defaultHookSfxId)

    val defaultAmbientBed: AmbientBedStyle
        get() = AmbientBedStyle.fromId(defaultAmbientBedId)

    val defaultDuration: ReelDuration
        get() = ReelDuration.entries.firstOrNull { it.seconds == defaultDurationSeconds } ?: ReelDuration.MEDIUM_30

    val defaultPhotoPack: ReelPhotoPack
        get() = ReelPhotoPack.fromId(defaultPhotoPackId)

    val defaultAspectRatio: ReelAspectRatio
        get() = ReelAspectRatio.entries.firstOrNull { it.id == defaultAspectRatioId } ?: ReelAspectRatio.VERTICAL_9_16

    val defaultTransitionStyle: SlideTransitionStyle
        get() = SlideTransitionStyle.fromId(defaultTransitionStyleId)

    val defaultColorGrade: CinemaColorGrade
        get() = CinemaColorGrade.fromId(defaultColorGradeId)
}

class CreatorProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): CreatorProfile = CreatorProfile(
        handleText = prefs.getString(KEY_HANDLE, "").orEmpty(),
        defaultVoiceId = prefs.getString(KEY_VOICE_ID, DarijaCatalog.voices.first().id).orEmpty()
            .ifBlank { DarijaCatalog.voices.first().id },
        defaultThemeId = prefs.getString(KEY_THEME_ID, ReelVisualTheme.ALGER_NUIT.id).orEmpty()
            .ifBlank { ReelVisualTheme.ALGER_NUIT.id },
        defaultCtaText = prefs.getString(KEY_CTA_TEXT, "تابعني للمزيد ✨").orEmpty()
            .ifBlank { "تابعني للمزيد ✨" },
        defaultHookSfxId = prefs.getString(KEY_HOOK_SFX, HookSfxType.WHOOSH.id).orEmpty()
            .ifBlank { HookSfxType.WHOOSH.id },
        defaultAmbientBedId = prefs.getString(KEY_AMBIENT_BED, AmbientBedStyle.ORIENTAL_PULSE.id).orEmpty()
            .ifBlank { AmbientBedStyle.ORIENTAL_PULSE.id },
        defaultDurationSeconds = prefs.getInt(KEY_DURATION_SEC, ReelDuration.MEDIUM_30.seconds),
        defaultCleanMode = prefs.getBoolean(KEY_CLEAN_MODE, true),
        defaultPhotoPackId = prefs.getString(KEY_PHOTO_PACK, ReelPhotoPack.AUTO.id).orEmpty()
            .ifBlank { ReelPhotoPack.AUTO.id },
        defaultAspectRatioId = prefs.getString(KEY_ASPECT_RATIO, ReelAspectRatio.VERTICAL_9_16.id).orEmpty()
            .ifBlank { ReelAspectRatio.VERTICAL_9_16.id },
        defaultTransitionStyleId = prefs.getString(KEY_TRANSITION_STYLE, SlideTransitionStyle.SLIDE_LEFT.id).orEmpty()
            .ifBlank { SlideTransitionStyle.SLIDE_LEFT.id },
        defaultColorGradeId = prefs.getString(KEY_COLOR_GRADE, CinemaColorGrade.NATURAL.id).orEmpty()
            .ifBlank { CinemaColorGrade.NATURAL.id },
        defaultFilmGrainEnabled = prefs.getBoolean(KEY_FILM_GRAIN_ENABLED, true)
    )

    fun save(profile: CreatorProfile) {
        prefs.edit()
            .putString(KEY_HANDLE, profile.handleText.trim())
            .putString(KEY_VOICE_ID, profile.defaultVoiceId)
            .putString(KEY_THEME_ID, profile.defaultThemeId)
            .putString(KEY_CTA_TEXT, profile.defaultCtaText.trim().ifBlank { "تابعني للمزيد ✨" })
            .putString(KEY_HOOK_SFX, profile.defaultHookSfxId)
            .putString(KEY_AMBIENT_BED, profile.defaultAmbientBedId)
            .putInt(KEY_DURATION_SEC, profile.defaultDurationSeconds)
            .putBoolean(KEY_CLEAN_MODE, profile.defaultCleanMode)
            .putString(KEY_PHOTO_PACK, profile.defaultPhotoPackId)
            .putString(KEY_ASPECT_RATIO, profile.defaultAspectRatioId)
            .putString(KEY_TRANSITION_STYLE, profile.defaultTransitionStyleId)
            .putString(KEY_COLOR_GRADE, profile.defaultColorGradeId)
            .putBoolean(KEY_FILM_GRAIN_ENABLED, profile.defaultFilmGrainEnabled)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "sawtdz_creator_profile"
        private const val KEY_HANDLE = "handle_text"
        private const val KEY_VOICE_ID = "default_voice_id"
        private const val KEY_THEME_ID = "default_theme_id"
        private const val KEY_CTA_TEXT = "default_cta_text"
        private const val KEY_HOOK_SFX = "default_hook_sfx"
        private const val KEY_AMBIENT_BED = "default_ambient_bed"
        private const val KEY_DURATION_SEC = "default_duration_sec"
        private const val KEY_CLEAN_MODE = "default_clean_mode"
        private const val KEY_PHOTO_PACK = "default_photo_pack"
        private const val KEY_ASPECT_RATIO = "default_aspect_ratio"
        private const val KEY_TRANSITION_STYLE = "default_transition_style"
        private const val KEY_COLOR_GRADE = "default_color_grade"
        private const val KEY_FILM_GRAIN_ENABLED = "default_film_grain_enabled"
    }
}
