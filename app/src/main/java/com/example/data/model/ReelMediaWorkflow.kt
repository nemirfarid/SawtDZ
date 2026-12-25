package com.example.data.model

import com.example.data.audio.MusicSyncEngine

/**
 * Exclusive media source choice for Step 1 of the Video Studio workflow.
 * Photos (Ken Burns slideshow / AI scenes) and imported video clips are
 * strictly separated so the user never mixes or gets errors from conflicting media types.
 */
enum class ReelMediaMode(
    val id: String,
    val labelFr: String,
    val shortLabelFr: String,
    val descriptionFr: String
) {
    PHOTOS(
        id = "photos",
        labelFr = "Photos (Diaporama)",
        shortLabelFr = "Photos",
        descriptionFr = "Jusqu’à 30 photos, packs hors ligne ou scènes IA avec effet Ken Burns"
    ),
    VIDEO_CLIPS(
        id = "video_clips",
        labelFr = "Clips vidéo",
        shortLabelFr = "Clips vidéo",
        descriptionFr = "Vidéos MP4, MOV ou WEBM importées du téléphone et recadrées en 9:16"
    );

    companion object {
        fun fromId(id: String?): ReelMediaMode =
            entries.firstOrNull { it.id == id } ?: PHOTOS
    }
}

/**
 * Shared draft holding Step 1 (Photos OR Video Clips) and Step 2 (MP3 music)
 * so the user's preparation persists across tab navigation (e.g. going to Studio IA
 * or Enregistreur Vocal at Step 3 to generate the Daridja voiceover).
 *
 * Switching [mediaMode] never deletes the other mode's imported items; instead
 * [ReelMediaWorkflow.resolveEffectiveMedia] activates only the selected mode.
 */
data class PendingReelMediaDraft(
    val mediaMode: ReelMediaMode = ReelMediaMode.PHOTOS,
    val galleryImageUris: List<String> = emptyList(),
    val importedClips: List<ImportedClipItem> = emptyList(),
    val customMusicUri: String? = null,
    val customMusicTitle: String = "",
    val customMusicDurationMs: Long = 0L,
    val musicStartOffsetMs: Long = 0L,
    val matchVideoToMusic: Boolean = false,
    val trimMusicToVoiceEnd: Boolean = false,
    val trimMusicTo90s: Boolean = false,
    val detectedBeatMs: List<Long> = emptyList(),
    val muteImportedClipsAudio: Boolean = true,
    val keepBestClipsOnly: Boolean = false,
    val enableClipCutTransitions: Boolean = true,
    val photoPackId: String? = null
)

/**
 * Active, non-conflicting media payload passed into preview, audit, and export.
 */
data class EffectiveReelMedia(
    val backgroundImageUris: List<String>,
    val importedClips: List<ImportedClipItem>,
    val usesBundledPhotoPackFallback: Boolean
)

object ReelMediaWorkflow {

    /**
     * Resolves the effective media strictly according to [mode]:
     * - [ReelMediaMode.PHOTOS]: returns photo URIs (gallery over AI scenes), never imported clips.
     * - [ReelMediaMode.VIDEO_CLIPS]: returns imported clips, never user photo URIs.
     */
    fun resolveEffectiveMedia(
        mode: ReelMediaMode,
        galleryImageUris: List<String>,
        aiSceneUris: List<String>,
        importedClips: List<ImportedClipItem>
    ): EffectiveReelMedia = when (mode) {
        ReelMediaMode.PHOTOS -> {
            val activePhotos = if (galleryImageUris.isNotEmpty()) galleryImageUris else aiSceneUris
            EffectiveReelMedia(
                backgroundImageUris = activePhotos,
                importedClips = emptyList(),
                usesBundledPhotoPackFallback = activePhotos.isEmpty()
            )
        }
        ReelMediaMode.VIDEO_CLIPS -> EffectiveReelMedia(
            backgroundImageUris = emptyList(),
            importedClips = importedClips,
            usesBundledPhotoPackFallback = importedClips.isEmpty()
        )
    }

    /**
     * Infers the exclusive media mode when restoring a saved project draft.
     */
    fun inferModeFromDraft(
        galleryImageUris: List<String>,
        importedClips: List<ImportedClipItem>
    ): ReelMediaMode = if (importedClips.isNotEmpty() && galleryImageUris.isEmpty()) {
        ReelMediaMode.VIDEO_CLIPS
    } else {
        ReelMediaMode.PHOTOS
    }

    /**
     * Mandatory rule: final MP4 export is blocked unless a valid Daridja voiceover is present.
     */
    fun isReadyForExport(
        voiceClipPresent: Boolean,
        voiceFileExists: Boolean,
        voiceDurationMs: Long
    ): Boolean = voiceClipPresent && voiceFileExists && voiceDurationMs > 0L

    fun step1HasUserMedia(draft: PendingReelMediaDraft, aiSceneCount: Int): Boolean = when (draft.mediaMode) {
        ReelMediaMode.PHOTOS -> draft.galleryImageUris.isNotEmpty() || aiSceneCount > 0
        ReelMediaMode.VIDEO_CLIPS -> draft.importedClips.isNotEmpty()
    }

    fun step1Summary(
        draft: PendingReelMediaDraft,
        aiSceneCount: Int,
        photoPackLabelFr: String
    ): String = when (draft.mediaMode) {
        ReelMediaMode.PHOTOS -> when {
            draft.galleryImageUris.isNotEmpty() -> "${draft.galleryImageUris.size} photo(s)"
            aiSceneCount > 0 -> "$aiSceneCount scènes IA"
            else -> photoPackLabelFr
        }
        ReelMediaMode.VIDEO_CLIPS -> when {
            draft.importedClips.isNotEmpty() -> "${draft.importedClips.size} clip(s)"
            else -> "À importer"
        }
    }

    fun step2Completed(draft: PendingReelMediaDraft): Boolean =
        !draft.customMusicUri.isNullOrBlank()

    fun step2Summary(draft: PendingReelMediaDraft): String {
        if (draft.customMusicUri.isNullOrBlank()) return "Optionnel"
        return if (draft.customMusicDurationMs > 0L) {
            MusicSyncEngine.formatDurationMmSs(draft.customMusicDurationMs)
        } else {
            "Importé"
        }
    }

    fun step3Summary(
        selectedClipTitle: String?,
        selectedClipDurationMs: Long
    ): String {
        if (selectedClipTitle.isNullOrBlank() || selectedClipDurationMs <= 0L) {
            return "À générer"
        }
        return MusicSyncEngine.formatDurationMmSs(selectedClipDurationMs)
    }

    fun effectiveItemCount(
        effectiveMedia: EffectiveReelMedia,
        bundledResIdsCount: Int
    ): Int = when {
        effectiveMedia.importedClips.isNotEmpty() -> effectiveMedia.importedClips.size
        effectiveMedia.backgroundImageUris.isNotEmpty() -> effectiveMedia.backgroundImageUris.size
        else -> bundledResIdsCount
    }
}
