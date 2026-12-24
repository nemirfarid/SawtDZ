package com.example

import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.ClipSourceKind
import com.example.data.model.ImportedClipItem
import com.example.data.model.ImportedClipKind
import com.example.data.model.ImportedClipPlanner
import com.example.data.model.WatermarkCorner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportedClipPlannerTest {

    private fun sampleVoiceClip(
        filePath: String = "/tmp/voice.wav",
        durationMs: Long = 12_000L
    ): AudioClipEntity = AudioClipEntity(
        id = 1L,
        title = "Voix DZ",
        sourceText = "Salam",
        darijaArabic = "سلام خويا! شوف هاد الفكرة. بزاف شابة!",
        darijaArabizi = "Salam khouya",
        voiceId = "amine",
        dialectId = "algiers",
        toneId = "energetic",
        filePath = filePath,
        durationMs = durationMs,
        fileSizeBytes = 128_000L,
        sampleRateHz = 24_000,
        waveformCsv = "0.2,0.5,0.8",
        sourceKind = ClipSourceKind.AI_TTS.id,
        category = ClipCategory.REELS.id,
        createdAt = 0L
    )

    @Test
    fun playbackFitTrimsLongerClipsAndNeverSlowsBelowZeroPointEight() {
        // Clip longer than slot -> trimmed at 1.0x
        val trimmed = ImportedClipPlanner.computePlaybackFit(sourceDurationMs = 6_000L, slotDurationMs = 3_000L)
        assertEquals(1f, trimmed.playbackSpeed, 0.001f)
        assertEquals(3_000L, trimmed.sourceTrimDurationMs)
        assertTrue(trimmed.isTrimmed)
        assertFalse(trimmed.isSlowed)

        // Clip slightly shorter than slot -> gently slowed (0.85x)
        val slowed = ImportedClipPlanner.computePlaybackFit(sourceDurationMs = 3_400L, slotDurationMs = 4_000L)
        assertEquals(0.85f, slowed.playbackSpeed, 0.005f)
        assertTrue(slowed.isSlowed)
        assertFalse(slowed.isTrimmed)

        // Very short clip -> clamped strictly at 0.8x minimum!
        val clamped = ImportedClipPlanner.computePlaybackFit(sourceDurationMs = 1_000L, slotDurationMs = 4_000L)
        assertEquals(0.8f, clamped.playbackSpeed, 0.001f)
        assertTrue(clamped.isSlowed)
    }

    @Test
    fun verticalCropScaleAddsGentleZoomForHorizontalAndSquareClips() {
        val horizontalZoom = ImportedClipPlanner.computeVerticalCropScale(
            srcWidth = 1920,
            srcHeight = 1080,
            targetWidth = 720,
            targetHeight = 1280
        )
        assertTrue("Horizontal clip should get gentle auto zoom > 1.0", horizontalZoom > 1.0f)

        val squareZoom = ImportedClipPlanner.computeVerticalCropScale(
            srcWidth = 1080,
            srcHeight = 1080,
            targetWidth = 720,
            targetHeight = 1280
        )
        assertTrue("Square clip should get gentle auto zoom > 1.0", squareZoom > 1.0f)

        val verticalZoom = ImportedClipPlanner.computeVerticalCropScale(
            srcWidth = 720,
            srcHeight = 1280,
            targetWidth = 720,
            targetHeight = 1280
        )
        assertEquals(1f, verticalZoom, 0.001f)
    }

    @Test
    fun buildClipPlanFillsMissingShotsWithKenBurnsNullSlots() {
        val oneClip = listOf(
            ImportedClipItem(
                id = "c1",
                uriString = "content://video/1",
                kind = ImportedClipKind.VIDEO,
                durationMs = 4_000L,
                width = 1920,
                height = 1080,
                watermarkCorner = WatermarkCorner.BOTTOM_RIGHT,
                watermarkZoom = 1.20f
            )
        )
        val summary = ImportedClipPlanner.buildClipPlan(
            clips = oneClip,
            totalDurationMs = 12_000L,
            scriptText = "جملة أولى طويلة! جملة ثانية مفيدة! جملة ثالثة رائعة! جملة رابعة للختام!",
            targetWidth = 720,
            targetHeight = 1280
        )
        assertEquals(4, summary.slots.size)
        assertTrue(summary.hasTooFewClips)
        assertEquals(3, summary.missingClipSlots)
        assertEquals(0, summary.slots.first().clipIndex)
        assertNull(summary.slots.last().clipIndex)
        assertEquals(WatermarkCorner.BOTTOM_RIGHT, summary.slots.first().watermarkCorner)
        assertEquals(1.20f, summary.slots.first().watermarkZoom, 0.001f)
    }

    @Test
    fun buildClipPlanReportsUnusedClipsAndKeepsBestWhenEnabled() {
        val manyClips = (1..6).map { idx ->
            ImportedClipItem(
                id = "c$idx",
                uriString = "content://media/$idx",
                kind = if (idx % 2 == 0) ImportedClipKind.VIDEO else ImportedClipKind.IMAGE,
                durationMs = if (idx % 2 == 0) 4_000L else 0L,
                width = if (idx == 2) 1080 else 1920,
                height = if (idx == 2) 1920 else 1080,
                watermarkCorner = if (idx == 1) WatermarkCorner.BOTTOM_RIGHT else WatermarkCorner.NONE
            )
        }
        val fixedBounds = listOf(0L to 3_000L, 3_000L to 6_000L, 6_000L to 9_000L)

        val defaultSummary = ImportedClipPlanner.buildClipPlan(
            clips = manyClips,
            totalDurationMs = 9_000L,
            scriptText = "",
            targetWidth = 720,
            targetHeight = 1280,
            keepBestOnly = false,
            customShotBoundsMs = fixedBounds
        )
        assertTrue(defaultSummary.hasTooManyClips)
        assertEquals(3, defaultSummary.unusedClipIndices.size)

        val bestSummary = ImportedClipPlanner.buildClipPlan(
            clips = manyClips,
            totalDurationMs = 9_000L,
            scriptText = "",
            targetWidth = 720,
            targetHeight = 1280,
            keepBestOnly = true,
            customShotBoundsMs = fixedBounds
        )
        // Best 3 clips should pick the 3 VIDEO items (indices 1, 3, 5) in original order
        assertEquals(listOf(1, 3, 5), bestSummary.slots.map { it.clipIndex })
    }

    @Test
    fun moveItemReordersClipsSafely() {
        val list = listOf("A", "B", "C", "D")
        assertEquals(listOf("B", "C", "A", "D"), ImportedClipPlanner.moveItem(list, 0, 2))
        assertEquals(listOf("A", "D", "B", "C"), ImportedClipPlanner.moveItem(list, 3, 1))
        assertEquals(list, ImportedClipPlanner.moveItem(list, 1, 1))
    }

    @Test
    fun watermarkCornerPivotsPushOppositeCornerOutOfFrame() {
        assertEquals(0f, WatermarkCorner.BOTTOM_RIGHT.pivotX, 0.001f)
        assertEquals(0f, WatermarkCorner.BOTTOM_RIGHT.pivotY, 0.001f)
        assertEquals(1f, WatermarkCorner.TOP_LEFT.pivotX, 0.001f)
        assertEquals(1f, WatermarkCorner.TOP_LEFT.pivotY, 0.001f)
        assertEquals(0f, WatermarkCorner.TOP_RIGHT.pivotX, 0.001f)
        assertEquals(1f, WatermarkCorner.TOP_RIGHT.pivotY, 0.001f)
        assertEquals(1f, WatermarkCorner.BOTTOM_LEFT.pivotX, 0.001f)
        assertEquals(0f, WatermarkCorner.BOTTOM_LEFT.pivotY, 0.001f)
    }

    @Test
    fun voiceoverGuardBlocksExportWhenMissingOrTooShort() {
        assertNotNull(ImportedClipPlanner.validateVoiceoverPresent(null, false))
        assertNotNull(ImportedClipPlanner.validateVoiceoverPresent(sampleVoiceClip(), fileExists = false))
        assertNotNull(ImportedClipPlanner.validateVoiceoverPresent(sampleVoiceClip(durationMs = 200L), fileExists = true))
        assertNull(ImportedClipPlanner.validateVoiceoverPresent(sampleVoiceClip(durationMs = 4_000L), fileExists = true))
    }
}
