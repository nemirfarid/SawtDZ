package com.example.data.local

import android.content.Context
import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.model.CaptionPosition
import com.example.data.model.CinemaColorGrade
import com.example.data.model.ImportedClipItem
import com.example.data.model.ImportedClipKind
import com.example.data.model.KaraokeColorStyle
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelVideoOptions
import com.example.data.model.ReelVisualTheme
import com.example.data.model.SlideTransitionStyle
import com.example.data.model.WatermarkCorner
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full saved Studio Vidéo project draft (100% offline in SharedPreferences JSON).
 * Restores clips, watermark zooms, photos, music URI & chorus offset, overlays, and style in 1 tap.
 */
data class VideoProjectDraft(
    val id: String,
    val name: String,
    val clipId: Long,
    val savedAtMs: Long,
    val aspectRatio: ReelAspectRatio = ReelAspectRatio.VERTICAL_9_16,
    val theme: ReelVisualTheme = ReelVisualTheme.ALGER_NUIT,
    val colorGrade: CinemaColorGrade = CinemaColorGrade.NATURAL,
    val enableFilmGrain: Boolean = true,
    val transitionStyle: SlideTransitionStyle = SlideTransitionStyle.SLIDE_LEFT,
    val photoPackId: String = ReelPhotoPack.AUTO.id,
    val captionPosition: CaptionPosition = CaptionPosition.BOTTOM,
    val showHookOverlay: Boolean = true,
    val showArabicSubtitle: Boolean = true,
    val showSecondarySubtitle: Boolean = false,
    val karaokeSubtitles: Boolean = true,
    val karaokeStyle: KaraokeColorStyle = KaraokeColorStyle.THEME,
    val showProgressBar: Boolean = true,
    val showWaveform: Boolean = false,
    val showFollowCta: Boolean = true,
    val enableKineticCta: Boolean = true,
    val showCommentPrompt: Boolean = false,
    val showSaveBadge: Boolean = false,
    val enableDoubleTapCue: Boolean = false,
    val hookHeadline: String = "",
    val hookTriggerLabel: String = "",
    val subtitleText: String = "",
    val secondaryText: String = "",
    val customMusicUri: String? = null,
    val customMusicTitle: String = "",
    val musicStartOffsetMs: Long = 0L,
    val matchVideoToMusic: Boolean = false,
    val ambientBed: AmbientBedStyle = AmbientBedStyle.NONE,
    val ambientVolume: Float = 0.14f,
    val hookSfx: HookSfxType = HookSfxType.WHOOSH,
    val normalizeVoiceLoudness: Boolean = true,
    val enableClipCutTransitions: Boolean = true,
    val muteImportedClipsAudio: Boolean = true,
    val keepBestClipsOnly: Boolean = false,
    val galleryImageUris: List<String> = emptyList(),
    val importedClips: List<ImportedClipItem> = emptyList()
) {
    companion object {
        fun fromOptions(
            id: String,
            name: String,
            clipId: Long,
            options: ReelVideoOptions,
            galleryImageUris: List<String>
        ): VideoProjectDraft = VideoProjectDraft(
            id = id,
            name = name.trim().ifBlank { "Brouillon SawtDZ" },
            clipId = clipId,
            savedAtMs = System.currentTimeMillis(),
            aspectRatio = options.aspectRatio,
            theme = options.theme,
            colorGrade = options.colorGrade,
            enableFilmGrain = options.enableFilmGrain,
            transitionStyle = options.transitionStyle,
            photoPackId = options.photoPackId,
            captionPosition = options.captionPosition,
            showHookOverlay = options.showHookOverlay,
            showArabicSubtitle = options.showArabicSubtitle,
            showSecondarySubtitle = options.showSecondarySubtitle,
            karaokeSubtitles = options.karaokeSubtitles,
            karaokeStyle = options.karaokeStyle,
            showProgressBar = options.showProgressBar,
            showWaveform = options.showWaveform,
            showFollowCta = options.showFollowCta,
            enableKineticCta = options.enableKineticCta,
            showCommentPrompt = options.showCommentPrompt,
            showSaveBadge = options.showSaveBadge,
            enableDoubleTapCue = options.enableDoubleTapCue,
            hookHeadline = options.hookHeadline,
            hookTriggerLabel = options.hookTriggerLabel,
            subtitleText = options.subtitleText,
            secondaryText = options.secondaryText,
            customMusicUri = options.customMusicUri,
            customMusicTitle = options.customMusicTitle,
            musicStartOffsetMs = options.musicStartOffsetMs,
            matchVideoToMusic = options.matchVideoToMusic,
            ambientBed = options.ambientBed,
            ambientVolume = options.ambientVolume,
            hookSfx = options.hookSfx,
            normalizeVoiceLoudness = options.normalizeVoiceLoudness,
            enableClipCutTransitions = options.enableClipCutTransitions,
            muteImportedClipsAudio = options.muteImportedClipsAudio,
            keepBestClipsOnly = options.keepBestClipsOnly,
            galleryImageUris = galleryImageUris,
            importedClips = options.importedClips
        )
    }
}

object VideoProjectDraftCodec {
    fun encode(drafts: List<VideoProjectDraft>): String {
        val arr = JSONArray()
        drafts.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("clipId", d.clipId)
                    put("savedAt", d.savedAtMs)
                    put("aspect", d.aspectRatio.id)
                    put("theme", d.theme.id)
                    put("grade", d.colorGrade.id)
                    put("grain", d.enableFilmGrain)
                    put("trans", d.transitionStyle.id)
                    put("pack", d.photoPackId)
                    put("pos", d.captionPosition.id)
                    put("sHook", d.showHookOverlay)
                    put("sAr", d.showArabicSubtitle)
                    put("sSec", d.showSecondarySubtitle)
                    put("karaoke", d.karaokeSubtitles)
                    put("kStyle", d.karaokeStyle.id)
                    put("prog", d.showProgressBar)
                    put("wave", d.showWaveform)
                    put("cta", d.showFollowCta)
                    put("kCta", d.enableKineticCta)
                    put("comment", d.showCommentPrompt)
                    put("save", d.showSaveBadge)
                    put("heart", d.enableDoubleTapCue)
                    put("hook", d.hookHeadline)
                    put("hookTag", d.hookTriggerLabel)
                    put("sub", d.subtitleText)
                    put("sec", d.secondaryText)
                    put("mUri", d.customMusicUri ?: "")
                    put("mTitle", d.customMusicTitle)
                    put("mOff", d.musicStartOffsetMs)
                    put("mMatch", d.matchVideoToMusic)
                    put("bed", d.ambientBed.id)
                    put("bedVol", d.ambientVolume.toDouble())
                    put("sfx", d.hookSfx.id)
                    put("norm", d.normalizeVoiceLoudness)
                    put("cutTx", d.enableClipCutTransitions)
                    put("muteC", d.muteImportedClipsAudio)
                    put("bestC", d.keepBestClipsOnly)
                    put("photos", JSONArray(d.galleryImageUris))
                    put("clips", JSONArray().apply {
                        d.importedClips.forEach { c ->
                            put(
                                JSONObject().apply {
                                    put("id", c.id)
                                    put("uri", c.uriString)
                                    put("name", c.displayName)
                                    put("kind", c.kind.name)
                                    put("dur", c.durationMs)
                                    put("w", c.width)
                                    put("h", c.height)
                                    put("wmC", c.watermarkCorner.id)
                                    put("wmZ", c.watermarkZoom.toDouble())
                                }
                            )
                        }
                    })
                }
            )
        }
        return arr.toString()
    }

    fun decode(json: String): List<VideoProjectDraft> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val result = mutableListOf<VideoProjectDraft>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").trim()
                val name = o.optString("name").trim()
                if (id.isEmpty() || name.isEmpty()) continue
                val photosArr = o.optJSONArray("photos")
                val photos = buildList {
                    if (photosArr != null) {
                        for (p in 0 until photosArr.length()) {
                            val u = photosArr.optString(p).trim()
                            if (u.isNotEmpty()) add(u)
                        }
                    }
                }
                val clipsArr = o.optJSONArray("clips")
                val clips = buildList {
                    if (clipsArr != null) {
                        for (c in 0 until clipsArr.length()) {
                            val co = clipsArr.optJSONObject(c) ?: continue
                            val cUri = co.optString("uri").trim()
                            if (cUri.isEmpty()) continue
                            val kind = runCatching { ImportedClipKind.valueOf(co.optString("kind")) }
                                .getOrDefault(ImportedClipKind.VIDEO)
                            add(
                                ImportedClipItem(
                                    id = co.optString("id").ifBlank { "clip_$c" },
                                    uriString = cUri,
                                    displayName = co.optString("name"),
                                    kind = kind,
                                    durationMs = co.optLong("dur", 0L),
                                    width = co.optInt("w", 0),
                                    height = co.optInt("h", 0),
                                    watermarkCorner = WatermarkCorner.fromId(co.optString("wmC")),
                                    watermarkZoom = co.optDouble("wmZ", 1.0).toFloat()
                                )
                            )
                        }
                    }
                }
                val rawMusicUri = o.optString("mUri").trim().takeIf { it.isNotEmpty() }
                result.add(
                    VideoProjectDraft(
                        id = id,
                        name = name,
                        clipId = o.optLong("clipId", -1L),
                        savedAtMs = o.optLong("savedAt", 0L),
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
                        showHookOverlay = o.optBoolean("sHook", true),
                        showArabicSubtitle = o.optBoolean("sAr", true),
                        showSecondarySubtitle = o.optBoolean("sSec", false),
                        karaokeSubtitles = o.optBoolean("karaoke", true),
                        karaokeStyle = KaraokeColorStyle.fromId(o.optString("kStyle")),
                        showProgressBar = o.optBoolean("prog", true),
                        showWaveform = o.optBoolean("wave", false),
                        showFollowCta = o.optBoolean("cta", true),
                        enableKineticCta = o.optBoolean("kCta", true),
                        showCommentPrompt = o.optBoolean("comment", false),
                        showSaveBadge = o.optBoolean("save", false),
                        enableDoubleTapCue = o.optBoolean("heart", false),
                        hookHeadline = o.optString("hook"),
                        hookTriggerLabel = o.optString("hookTag"),
                        subtitleText = o.optString("sub"),
                        secondaryText = o.optString("sec"),
                        customMusicUri = rawMusicUri,
                        customMusicTitle = o.optString("mTitle"),
                        musicStartOffsetMs = o.optLong("mOff", 0L),
                        matchVideoToMusic = o.optBoolean("mMatch", false),
                        ambientBed = AmbientBedStyle.fromId(o.optString("bed")),
                        ambientVolume = o.optDouble("bedVol", 0.14).toFloat().coerceIn(0.05f, 0.35f),
                        hookSfx = HookSfxType.fromId(o.optString("sfx")),
                        normalizeVoiceLoudness = o.optBoolean("norm", true),
                        enableClipCutTransitions = o.optBoolean("cutTx", true),
                        muteImportedClipsAudio = o.optBoolean("muteC", true),
                        keepBestClipsOnly = o.optBoolean("bestC", false),
                        galleryImageUris = photos,
                        importedClips = clips
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }
}

class VideoProjectDraftStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<VideoProjectDraft> {
        val raw = prefs.getString(KEY_DRAFTS, "").orEmpty()
        return VideoProjectDraftCodec.decode(raw)
    }

    fun saveDraft(draft: VideoProjectDraft): List<VideoProjectDraft> {
        val existing = loadAll().filterNot { it.id == draft.id }
        val updated = (listOf(draft) + existing).take(MAX_DRAFTS)
        prefs.edit().putString(KEY_DRAFTS, VideoProjectDraftCodec.encode(updated)).apply()
        return updated
    }

    fun deleteDraft(draftId: String): List<VideoProjectDraft> {
        val updated = loadAll().filterNot { it.id == draftId }
        prefs.edit().putString(KEY_DRAFTS, VideoProjectDraftCodec.encode(updated)).apply()
        return updated
    }

    companion object {
        private const val PREFS_NAME = "sawtdz_project_drafts"
        private const val KEY_DRAFTS = "drafts_json"
        private const val MAX_DRAFTS = 16
    }
}
