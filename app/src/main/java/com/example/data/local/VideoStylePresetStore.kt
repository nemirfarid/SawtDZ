package com.example.data.local

import android.content.Context
import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.model.CaptionPosition
import com.example.data.model.CinemaColorGrade
import com.example.data.model.KaraokeColorStyle
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelVideoOptions
import com.example.data.model.ReelVisualTheme
import com.example.data.model.SlideTransitionStyle
import org.json.JSONArray
import org.json.JSONObject

data class VideoStylePreset(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val aspectRatio: ReelAspectRatio = ReelAspectRatio.VERTICAL_9_16,
    val theme: ReelVisualTheme = ReelVisualTheme.ALGER_NUIT,
    val colorGrade: CinemaColorGrade = CinemaColorGrade.NATURAL,
    val enableFilmGrain: Boolean = true,
    val transitionStyle: SlideTransitionStyle = SlideTransitionStyle.SLIDE_LEFT,
    val photoPackId: String = ReelPhotoPack.AUTO.id,
    val captionPosition: CaptionPosition = CaptionPosition.BOTTOM,
    val karaokeSubtitles: Boolean = true,
    val karaokeStyle: KaraokeColorStyle = KaraokeColorStyle.THEME,
    val showProgressBar: Boolean = true,
    val showWaveform: Boolean = false,
    val showFollowCta: Boolean = true,
    val enableKineticCta: Boolean = true,
    val showCommentPrompt: Boolean = false,
    val showSaveBadge: Boolean = false,
    val enableDoubleTapCue: Boolean = false,
    val ambientBed: AmbientBedStyle = AmbientBedStyle.NONE,
    val ambientVolume: Float = 0.15f,
    val hookSfx: HookSfxType = HookSfxType.WHOOSH
)

object BuiltInStylePresets {
    val all: List<VideoStylePreset> = listOf(
        VideoStylePreset(
            id = "builtin_viral_yellow",
            name = "TikTok Jaune Viral",
            isBuiltIn = true,
            theme = ReelVisualTheme.ALGER_NUIT,
            colorGrade = CinemaColorGrade.TEAL_ORANGE,
            transitionStyle = SlideTransitionStyle.ZOOM_PUSH,
            karaokeSubtitles = true,
            karaokeStyle = KaraokeColorStyle.HORMOZI_YELLOW,
            showProgressBar = true,
            showFollowCta = true,
            enableKineticCta = true,
            showCommentPrompt = true,
            showSaveBadge = true,
            enableDoubleTapCue = true,
            ambientBed = AmbientBedStyle.RAI_TRAP_DZ,
            ambientVolume = 0.16f,
            hookSfx = HookSfxType.WHOOSH
        ),
        VideoStylePreset(
            id = "builtin_cinema_dz",
            name = "Cinéma DZ Premium",
            isBuiltIn = true,
            theme = ReelVisualTheme.SAHARA_DORE,
            colorGrade = CinemaColorGrade.GOLDEN_ALGIERS,
            enableFilmGrain = true,
            transitionStyle = SlideTransitionStyle.SLIDE_LEFT,
            karaokeSubtitles = true,
            karaokeStyle = KaraokeColorStyle.DZ_CORAL,
            showProgressBar = true,
            showFollowCta = true,
            enableKineticCta = true,
            ambientBed = AmbientBedStyle.CINE_TENSION,
            ambientVolume = 0.14f,
            hookSfx = HookSfxType.BASS_DROP
        ),
        VideoStylePreset(
            id = "builtin_minimal_neon",
            name = "Néon Clean",
            isBuiltIn = true,
            theme = ReelVisualTheme.ORAN_AZUR,
            colorGrade = CinemaColorGrade.NIGHT_CONTRAST,
            enableFilmGrain = false,
            transitionStyle = SlideTransitionStyle.CROSSFADE,
            karaokeSubtitles = true,
            karaokeStyle = KaraokeColorStyle.NEON_CYAN,
            showProgressBar = true,
            showFollowCta = true,
            enableKineticCta = true,
            ambientBed = AmbientBedStyle.SPEED_HOUSE,
            ambientVolume = 0.14f,
            hookSfx = HookSfxType.POP_DING
        )
    )

    fun fromOptions(id: String, name: String, options: ReelVideoOptions): VideoStylePreset = VideoStylePreset(
        id = id,
        name = name.trim().ifBlank { "Mon style" },
        isBuiltIn = false,
        aspectRatio = options.aspectRatio,
        theme = options.theme,
        colorGrade = options.colorGrade,
        enableFilmGrain = options.enableFilmGrain,
        transitionStyle = options.transitionStyle,
        photoPackId = options.photoPackId,
        captionPosition = options.captionPosition,
        karaokeSubtitles = options.karaokeSubtitles,
        karaokeStyle = options.karaokeStyle,
        showProgressBar = options.showProgressBar,
        showWaveform = options.showWaveform,
        showFollowCta = options.showFollowCta,
        enableKineticCta = options.enableKineticCta,
        showCommentPrompt = options.showCommentPrompt,
        showSaveBadge = options.showSaveBadge,
        enableDoubleTapCue = options.enableDoubleTapCue,
        ambientBed = options.ambientBed,
        ambientVolume = options.ambientVolume,
        hookSfx = options.hookSfx
    )
}

/**
 * Pure-Kotlin JSON serializer for video style presets (100% JVM unit-testable).
 */
object VideoStylePresetCodec {
    fun encode(presets: List<VideoStylePreset>): String {
        val arr = JSONArray()
        presets.filter { !it.isBuiltIn }.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("aspect", p.aspectRatio.id)
                    put("theme", p.theme.id)
                    put("grade", p.colorGrade.id)
                    put("grain", p.enableFilmGrain)
                    put("trans", p.transitionStyle.id)
                    put("pack", p.photoPackId)
                    put("pos", p.captionPosition.id)
                    put("karaoke", p.karaokeSubtitles)
                    put("kStyle", p.karaokeStyle.id)
                    put("prog", p.showProgressBar)
                    put("wave", p.showWaveform)
                    put("cta", p.showFollowCta)
                    put("kCta", p.enableKineticCta)
                    put("comment", p.showCommentPrompt)
                    put("save", p.showSaveBadge)
                    put("heart", p.enableDoubleTapCue)
                    put("bed", p.ambientBed.id)
                    put("bedVol", p.ambientVolume.toDouble())
                    put("sfx", p.hookSfx.id)
                }
            )
        }
        return arr.toString()
    }

    fun decode(json: String): List<VideoStylePreset> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val list = mutableListOf<VideoStylePreset>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val name = o.optString("name").trim()
                if (id.isEmpty() || name.isEmpty()) continue
                list.add(
                    VideoStylePreset(
                        id = id,
                        name = name,
                        isBuiltIn = false,
                        aspectRatio = ReelAspectRatio.entries.firstOrNull { it.id == o.optString("aspect") }
                            ?: ReelAspectRatio.VERTICAL_9_16,
                        theme = ReelVisualTheme.entries.firstOrNull { it.id == o.optString("theme") }
                            ?: ReelVisualTheme.ALGER_NUIT,
                        colorGrade = CinemaColorGrade.fromId(o.optString("grade")),
                        enableFilmGrain = o.optBoolean("grain", true),
                        transitionStyle = SlideTransitionStyle.fromId(o.optString("trans")),
                        photoPackId = o.optString("pack", ReelPhotoPack.AUTO.id),
                        captionPosition = CaptionPosition.entries.firstOrNull { it.id == o.optString("pos") }
                            ?: CaptionPosition.BOTTOM,
                        karaokeSubtitles = o.optBoolean("karaoke", true),
                        karaokeStyle = KaraokeColorStyle.fromId(o.optString("kStyle")),
                        showProgressBar = o.optBoolean("prog", true),
                        showWaveform = o.optBoolean("wave", false),
                        showFollowCta = o.optBoolean("cta", true),
                        enableKineticCta = o.optBoolean("kCta", true),
                        showCommentPrompt = o.optBoolean("comment", false),
                        showSaveBadge = o.optBoolean("save", false),
                        enableDoubleTapCue = o.optBoolean("heart", false),
                        ambientBed = AmbientBedStyle.fromId(o.optString("bed")),
                        ambientVolume = o.optDouble("bedVol", 0.15).toFloat().coerceIn(0.05f, 0.35f),
                        hookSfx = HookSfxType.fromId(o.optString("sfx"))
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

class VideoStylePresetStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<VideoStylePreset> {
        val raw = prefs.getString(KEY_CUSTOM_PRESETS, "").orEmpty()
        return BuiltInStylePresets.all + VideoStylePresetCodec.decode(raw)
    }

    fun saveCustom(name: String, options: ReelVideoOptions): List<VideoStylePreset> {
        val existingCustom = VideoStylePresetCodec.decode(prefs.getString(KEY_CUSTOM_PRESETS, "").orEmpty())
        val created = BuiltInStylePresets.fromOptions(
            id = "custom_${System.currentTimeMillis()}",
            name = name,
            options = options
        )
        val updated = (listOf(created) + existingCustom).take(12)
        prefs.edit().putString(KEY_CUSTOM_PRESETS, VideoStylePresetCodec.encode(updated)).apply()
        return BuiltInStylePresets.all + updated
    }

    fun deleteCustom(presetId: String): List<VideoStylePreset> {
        val existingCustom = VideoStylePresetCodec.decode(prefs.getString(KEY_CUSTOM_PRESETS, "").orEmpty())
        val updated = existingCustom.filterNot { it.id == presetId }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, VideoStylePresetCodec.encode(updated)).apply()
        return BuiltInStylePresets.all + updated
    }

    companion object {
        private const val PREFS_NAME = "sawtdz_style_presets"
        private const val KEY_CUSTOM_PRESETS = "custom_presets_json"
    }
}
