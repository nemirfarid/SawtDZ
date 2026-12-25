package com.example

import com.example.data.model.ImportedClipItem
import com.example.data.model.ImportedClipKind
import com.example.data.model.PendingReelMediaDraft
import com.example.data.model.ReelMediaMode
import com.example.data.model.ReelMediaWorkflow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelMediaWorkflowTest {

    private val sampleClip = ImportedClipItem(
        id = "clip_1",
        uriString = "content://media/video/1",
        displayName = "intro.mp4",
        kind = ImportedClipKind.VIDEO,
        durationMs = 5_000L,
        width = 1080,
        height = 1920
    )

    @Test
    fun photosMode_neverIncludesImportedVideoClips() {
        val result = ReelMediaWorkflow.resolveEffectiveMedia(
            mode = ReelMediaMode.PHOTOS,
            galleryImageUris = listOf("content://media/img/1", "content://media/img/2"),
            aiSceneUris = listOf("content://media/ai/1"),
            importedClips = listOf(sampleClip)
        )

        assertEquals(listOf("content://media/img/1", "content://media/img/2"), result.backgroundImageUris)
        assertTrue(result.importedClips.isEmpty())
        assertFalse(result.usesBundledPhotoPackFallback)
    }

    @Test
    fun photosMode_fallsBackToAiScenesWhenGalleryIsEmpty() {
        val result = ReelMediaWorkflow.resolveEffectiveMedia(
            mode = ReelMediaMode.PHOTOS,
            galleryImageUris = emptyList(),
            aiSceneUris = listOf("content://media/ai/1", "content://media/ai/2"),
            importedClips = listOf(sampleClip)
        )

        assertEquals(listOf("content://media/ai/1", "content://media/ai/2"), result.backgroundImageUris)
        assertTrue(result.importedClips.isEmpty())
        assertFalse(result.usesBundledPhotoPackFallback)
    }

    @Test
    fun photosMode_usesBundledFallbackWhenNoGalleryOrAiScenes() {
        val result = ReelMediaWorkflow.resolveEffectiveMedia(
            mode = ReelMediaMode.PHOTOS,
            galleryImageUris = emptyList(),
            aiSceneUris = emptyList(),
            importedClips = listOf(sampleClip)
        )

        assertTrue(result.backgroundImageUris.isEmpty())
        assertTrue(result.importedClips.isEmpty())
        assertTrue(result.usesBundledPhotoPackFallback)
    }

    @Test
    fun videoClipsMode_neverIncludesUserPhotosOrAiScenes() {
        val result = ReelMediaWorkflow.resolveEffectiveMedia(
            mode = ReelMediaMode.VIDEO_CLIPS,
            galleryImageUris = listOf("content://media/img/1"),
            aiSceneUris = listOf("content://media/ai/1"),
            importedClips = listOf(sampleClip)
        )

        assertTrue(result.backgroundImageUris.isEmpty())
        assertEquals(listOf(sampleClip), result.importedClips)
        assertFalse(result.usesBundledPhotoPackFallback)
    }

    @Test
    fun togglingMode_preservesBothListsInDraftWithoutDeleting() {
        val draft = PendingReelMediaDraft(
            mediaMode = ReelMediaMode.PHOTOS,
            galleryImageUris = listOf("content://media/img/1"),
            importedClips = listOf(sampleClip)
        )
        val switchedToClips = draft.copy(mediaMode = ReelMediaMode.VIDEO_CLIPS)
        val switchedBackToPhotos = switchedToClips.copy(mediaMode = ReelMediaMode.PHOTOS)

        assertEquals(1, switchedToClips.galleryImageUris.size)
        assertEquals(1, switchedToClips.importedClips.size)
        assertEquals(1, switchedBackToPhotos.galleryImageUris.size)
        assertEquals(1, switchedBackToPhotos.importedClips.size)
    }

    @Test
    fun inferModeFromDraft_selectsVideoClipsWhenOnlyClipsExist() {
        assertEquals(
            ReelMediaMode.VIDEO_CLIPS,
            ReelMediaWorkflow.inferModeFromDraft(
                galleryImageUris = emptyList(),
                importedClips = listOf(sampleClip)
            )
        )
        assertEquals(
            ReelMediaMode.PHOTOS,
            ReelMediaWorkflow.inferModeFromDraft(
                galleryImageUris = listOf("content://media/img/1"),
                importedClips = emptyList()
            )
        )
        assertEquals(
            ReelMediaMode.PHOTOS,
            ReelMediaWorkflow.inferModeFromDraft(
                galleryImageUris = emptyList(),
                importedClips = emptyList()
            )
        )
    }

    @Test
    fun isReadyForExport_enforcesMandatoryVoiceoverRule() {
        assertFalse(ReelMediaWorkflow.isReadyForExport(false, true, 5_000L))
        assertFalse(ReelMediaWorkflow.isReadyForExport(true, false, 5_000L))
        assertFalse(ReelMediaWorkflow.isReadyForExport(true, true, 0L))
        assertTrue(ReelMediaWorkflow.isReadyForExport(true, true, 5_000L))
    }

    @Test
    fun stepSummaries_reflectMediaMusicAndPendingVoiceover() {
        val draft = PendingReelMediaDraft(
            mediaMode = ReelMediaMode.VIDEO_CLIPS,
            importedClips = listOf(sampleClip),
            customMusicUri = "content://media/audio/99",
            customMusicDurationMs = 42_000L
        )

        assertTrue(ReelMediaWorkflow.step1HasUserMedia(draft, aiSceneCount = 0))
        assertEquals("1 clip(s)", ReelMediaWorkflow.step1Summary(draft, 0, "Alger"))
        assertTrue(ReelMediaWorkflow.step2Completed(draft))
        assertEquals("0:42", ReelMediaWorkflow.step2Summary(draft))
        assertEquals("À générer", ReelMediaWorkflow.step3Summary(null, 0L))
        assertEquals("0:18", ReelMediaWorkflow.step3Summary("Promo DZ", 18_000L))
    }

    @Test
    fun effectiveItemCount_prioritizesActiveMediaMode() {
        val photoEffective = ReelMediaWorkflow.resolveEffectiveMedia(
            mode = ReelMediaMode.PHOTOS,
            galleryImageUris = listOf("u1", "u2", "u3"),
            aiSceneUris = emptyList(),
            importedClips = listOf(sampleClip)
        )
        assertEquals(3, ReelMediaWorkflow.effectiveItemCount(photoEffective, bundledResIdsCount = 6))

        val clipEffective = ReelMediaWorkflow.resolveEffectiveMedia(
            mode = ReelMediaMode.VIDEO_CLIPS,
            galleryImageUris = listOf("u1", "u2", "u3"),
            aiSceneUris = emptyList(),
            importedClips = listOf(sampleClip)
        )
        assertEquals(1, ReelMediaWorkflow.effectiveItemCount(clipEffective, bundledResIdsCount = 6))
    }
}
