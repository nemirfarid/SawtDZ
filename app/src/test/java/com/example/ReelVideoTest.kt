package com.example

import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.audio.ReelVideoRenderer
import com.example.data.audio.SoundDesignMixer
import com.example.data.audio.VideoExporter
import com.example.data.model.AudioClipEntity
import com.example.data.model.ClipCategory
import com.example.data.model.ReelAspectRatio
import com.example.data.model.ReelPhotoPack
import com.example.data.model.ReelPhotoPackCatalog
import com.example.data.model.ReelSubtitleEngine
import com.example.data.model.ReelVideoOptions
import com.example.data.model.SlideTransitionStyle
import com.example.data.model.SlideshowMath
import com.example.data.model.ViralHookLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelVideoTest {

    @Test
    fun buildSegments_stripsExpressiveTagsAndCoversDuration() {
        val text = "[warmly] السلام عليكم خويا! واش راك اليوم؟ عندي ليك أستيس شابة بزاف راح تبدلك حياتك [smiling]"
        val durationMs = 6000L

        val segments = ReelSubtitleEngine.buildSegments(text, durationMs, maxWordsPerChunk = 6)

        assertTrue(segments.isNotEmpty())
        assertTrue(segments.none { it.text.contains("[warmly]") || it.text.contains("[smiling]") })
        assertEquals(0L, segments.first().startMs)
        assertEquals(durationMs, segments.last().endMs)
        for (i in 1 until segments.size) {
            assertEquals(segments[i - 1].endMs, segments[i].startMs)
        }
    }

    @Test
    fun activeSegmentAt_returnsMatchingCaptionForPlaybackPosition() {
        val segments = ReelSubtitleEngine.buildSegments(
            "مرحبا بيك في صوت ديزاد. اليوم راح نشوفو حيلة جديدة.",
            durationMs = 4000L,
            maxWordsPerChunk = 5
        )
        assertTrue(segments.size >= 2)

        val first = ReelSubtitleEngine.activeSegmentAt(segments, 100L)
        val last = ReelSubtitleEngine.activeSegmentAt(segments, 3900L)

        assertNotNull(first)
        assertNotNull(last)
        assertEquals(segments.first().text, first!!.text)
        assertEquals(segments.last().text, last!!.text)
    }

    @Test
    fun argbToYuv420_producesValidLimitedRangeBytesForSemiPlanarAndPlanar() {
        val width = 16
        val height = 16
        val argb = IntArray(width * height) { 0xFFF26D5B.toInt() } // Coral accent
        val yuvSemi = ByteArray(width * height * 3 / 2)
        val yuvPlanar = ByteArray(width * height * 3 / 2)

        ReelVideoRenderer.argbToYuv420(argb, yuvSemi, width, height, isSemiPlanar = true)
        ReelVideoRenderer.argbToYuv420(argb, yuvPlanar, width, height, isSemiPlanar = false)

        // Check luma values are within BT.601 limited range [16..235]
        for (i in 0 until width * height) {
            val y = yuvSemi[i].toInt() and 0xFF
            assertTrue("Expected limited-range luma, got $y", y in 16..235)
            assertEquals(yuvSemi[i], yuvPlanar[i])
        }
        // Check first chroma pair bounds [16..240]
        val uSemi = yuvSemi[width * height].toInt() and 0xFF
        val vSemi = yuvSemi[width * height + 1].toInt() and 0xFF
        assertTrue(uSemi in 16..240)
        assertTrue(vSemi in 16..240)
    }

    @Test
    fun buildVideoFileName_includesRatioAndMp4Extension() {
        val clip = AudioClipEntity(
            id = 7L,
            title = "Promo Boutique Alger",
            sourceText = "Promo",
            darijaArabic = "برومو",
            darijaArabizi = "Promo",
            voiceId = "amira",
            dialectId = "algiers",
            toneId = "energetic",
            filePath = "/tmp/clip.wav",
            durationMs = 3000L,
            fileSizeBytes = 10000L,
            sampleRateHz = 24000,
            waveformCsv = "0.4,0.7"
        )

        val vertical = VideoExporter.buildVideoFileName(clip, ReelAspectRatio.VERTICAL_9_16)
        val feed = VideoExporter.buildVideoFileName(clip, ReelAspectRatio.PORTRAIT_4_5)
        val square = VideoExporter.buildVideoFileName(clip, ReelAspectRatio.SQUARE_1_1)

        assertTrue(vertical.endsWith("_7_9x16.mp4"))
        assertTrue(feed.endsWith("_7_4x5.mp4"))
        assertTrue(square.endsWith("_7_1x1.mp4"))

        // Every H.264 preset must stay aligned to 16px macroblocks for device encoder compatibility
        for (ratio in ReelAspectRatio.entries) {
            assertEquals("Width must be divisible by 16 for ${ratio.id}", 0, ratio.width % 16)
            assertEquals("Height must be divisible by 16 for ${ratio.id}", 0, ratio.height % 16)
        }
    }

    private fun sampleClip(
        title: String,
        sourceText: String,
        darijaArabic: String = "",
        category: String = ClipCategory.GENERAL.id
    ): AudioClipEntity = AudioClipEntity(
        id = 1L,
        title = title,
        sourceText = sourceText,
        darijaArabic = darijaArabic,
        darijaArabizi = "",
        voiceId = "amira",
        dialectId = "algiers",
        toneId = "energetic",
        category = category,
        filePath = "/tmp/clip.wav",
        durationMs = 5000L,
        fileSizeBytes = 20000L,
        sampleRateHz = 24000,
        waveformCsv = "0.5,0.8"
    )

    @Test
    fun viralHookLibrary_suggestsPromoHooksForPromoKeywordsAndCategory() {
        val clip = sampleClip(
            title = "Offre spéciale 58 wilayas",
            sourceText = "Livraison rapide et prix réduit aujourd'hui",
            darijaArabic = "سومة هايلة مع التوصيل لـ 58 ولاية"
        )
        val hooks = ViralHookLibrary.suggestFor(clip)

        assertTrue(hooks.isNotEmpty())
        assertTrue(hooks.first().id.startsWith("promo_"))
        assertEquals(hooks.size, hooks.map { it.id }.toSet().size)
    }

    @Test
    fun viralHookLibrary_suggestsStoryHooksForStoryContext() {
        val clip = sampleClip(
            title = "Anecdote d'hier",
            sourceText = "Tu ne vas pas croire ce qui m'est arrivé hier matin",
            darijaArabic = "البارح صرالي موقف غريب"
        )
        val hooks = ViralHookLibrary.suggestFor(clip)

        assertTrue(hooks.isNotEmpty())
        assertTrue(hooks.first().id.startsWith("story_"))
    }

    @Test
    fun viralHookLibrary_suggestsCuriosityHooksForSecretOrMistakeContext() {
        val clip = sampleClip(
            title = "Astuce rapide",
            sourceText = "Le secret et l'erreur que tout le monde fait"
        )
        val hooks = ViralHookLibrary.suggestFor(clip)

        assertTrue(hooks.isNotEmpty())
        assertTrue(hooks.first().id.startsWith("cur_"))
    }

    @Test
    fun viralHookLibrary_defaultHookAndCleanVideoOptionsWithToggleHelpers() {
        val clip = sampleClip(
            title = "Clip neutre",
            sourceText = "Bonjour tout le monde",
            category = ClipCategory.PODCAST.id
        )
        val defaultHook = ViralHookLibrary.defaultHookFor(clip)
        val options = ReelVideoOptions(secondaryText = "Salam khoya", handleText = "@sawtdz")

        assertTrue(defaultHook.headlineAr.isNotBlank())
        assertTrue(defaultHook.triggerLabel.isNotBlank())
        assertTrue(defaultHook.id.startsWith("pod_"))
        assertEquals(3_000L, options.hookDurationMs)
        assertTrue(options.showHookAlwaysSmall)
        assertTrue(options.followCtaText.isNotBlank())
        assertTrue(options.karaokeSubtitles)

        // Default video must be clean: no text overlays and no waveform
        assertFalse(options.hasAnyOverlay)
        assertFalse(options.hasAnyTextOverlay)
        assertFalse(options.showBranding)
        assertFalse(options.showHookOverlay)
        assertFalse(options.showArabicSubtitle)
        assertFalse(options.showSecondarySubtitle)
        assertFalse(options.showFollowCta)
        assertFalse(options.showWaveform)
        assertFalse(options.showProgressBar)
        assertFalse(options.showHandle)

        // Preset helpers toggle overlays cleanly
        val withText = options.withStandardTextOverlays()
        assertTrue(withText.hasAnyTextOverlay)
        assertTrue(withText.showHookOverlay)
        assertTrue(withText.showArabicSubtitle)
        assertTrue(withText.showSecondarySubtitle)
        assertTrue(withText.showFollowCta)
        assertTrue(withText.showProgressBar)
        assertTrue(withText.showHandle)
        assertFalse(withText.showWaveform)
        assertFalse(withText.showBranding)

        val cleaned = withText.copy(showWaveform = true, showBranding = true).withoutOverlays()
        assertFalse(cleaned.hasAnyOverlay)
        assertFalse(cleaned.showWaveform)
        assertFalse(cleaned.showBranding)

        // Default photo pack resolves real bundled Algerian photos
        val autoPhotos = ReelPhotoPackCatalog.resolveFor(ReelPhotoPack.AUTO, clip)
        assertTrue(autoPhotos.size >= 3)
        assertTrue(ReelPhotoPackCatalog.resolveFor(ReelPhotoPack.NONE, clip).isEmpty())
    }

    @Test
    fun activeWordIndexAt_tracksWordProgressProportionally() {
        val segment = com.example.data.model.SubtitleSegment(
            text = "حبس شوف هاد الاستيس شابة بزاف",
            startMs = 1000L,
            endMs = 4000L
        )
        val first = ReelSubtitleEngine.activeWordIndexAt(segment, 1000L)
        val middle = ReelSubtitleEngine.activeWordIndexAt(segment, 2500L)
        val last = ReelSubtitleEngine.activeWordIndexAt(segment, 4000L)

        assertEquals(0, first)
        assertTrue("Expected middle word index in 1..4, got $middle", middle in 1..4)
        assertEquals(5, last)
    }

    @Test
    fun soundDesignMixer_returnsIdenticalBytesWhenDisabledAndSynthesizesAudioWhenEnabled() {
        val sampleRate = 24000
        val frames = sampleRate * 4 // 4 seconds to also exercise CTA chime
        val silentPcm = ByteArray(frames * 2) // mono 16-bit LE

        val untouched = SoundDesignMixer.mixIntoPcm(
            voicePcm = silentPcm,
            sampleRate = sampleRate,
            channels = 1,
            hookSfx = HookSfxType.NONE,
            ambientBed = AmbientBedStyle.NONE,
            includeCtaChime = false
        )
        assertTrue(silentPcm.contentEquals(untouched))

        val mixed = SoundDesignMixer.mixIntoPcm(
            voicePcm = silentPcm,
            sampleRate = sampleRate,
            channels = 1,
            hookSfx = HookSfxType.WHOOSH,
            ambientBed = AmbientBedStyle.ORIENTAL_PULSE,
            ambientVolume = 0.14f,
            includeCtaChime = true
        )
        assertEquals(silentPcm.size, mixed.size)

        val buf = java.nio.ByteBuffer.wrap(mixed).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        var nonZeroCount = 0
        var peakAbs = 0
        repeat(frames) {
            val sample = buf.short.toInt()
            val absVal = kotlin.math.abs(sample)
            if (absVal > 50) nonZeroCount++
            if (absVal > peakAbs) peakAbs = absVal
        }
        assertTrue("Expected audible synthesized energy, got $nonZeroCount non-zero samples", nonZeroCount > 1000)
        assertTrue("Expected safe soft-limited peak, got $peakAbs", peakAbs < 32767)
    }

    @Test
    fun soundDesignMixer_handlesLoudVoiceWithoutDigitalOverflow() {
        val sampleRate = 24000
        val frames = 12000
        val loudPcm = ByteArray(frames * 2)
        val outBuf = java.nio.ByteBuffer.wrap(loudPcm).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        repeat(frames) { outBuf.putShort(32000) }

        val mixed = SoundDesignMixer.mixIntoPcm(
            voicePcm = loudPcm,
            sampleRate = sampleRate,
            channels = 1,
            hookSfx = HookSfxType.BASS_DROP,
            ambientBed = AmbientBedStyle.NEWS_DRIVE,
            ambientVolume = 0.30f,
            includeCtaChime = true
        )
        val inBuf = java.nio.ByteBuffer.wrap(mixed).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        repeat(frames) {
            val v = inBuf.short.toInt()
            assertTrue("Sample out of safe soft-clipping range: $v", v in -32200..32200)
        }
    }

    @Test
    fun slideshowMath_handlesCrossfadeAndAlternatingKenBurnsSafely() {
        val single = SlideshowMath.slideStateAt(slideCount = 1, progress = 0.6f)
        assertEquals(0, single.currentIndex)
        assertEquals(0f, single.blendAlpha, 0.0001f)

        val midFirst = SlideshowMath.slideStateAt(slideCount = 3, progress = 0.15f)
        assertEquals(0, midFirst.currentIndex)
        assertEquals(0f, midFirst.blendAlpha, 0.0001f)

        val transitioning = SlideshowMath.slideStateAt(slideCount = 3, progress = 0.32f)
        assertEquals(0, transitioning.currentIndex)
        assertEquals(1, transitioning.nextIndex)
        assertTrue("Expected crossfade blend > 0, got ${transitioning.blendAlpha}", transitioning.blendAlpha > 0f)

        val zoomInStart = SlideshowMath.kenBurnsTransform(slideIndex = 0, slideProgress = 0f)
        val zoomInEnd = SlideshowMath.kenBurnsTransform(slideIndex = 0, slideProgress = 1f)
        assertTrue(zoomInEnd.scale > zoomInStart.scale)
        assertTrue(zoomInStart.scale >= 1.04f && zoomInEnd.scale <= 1.20f)

        val zoomOutStart = SlideshowMath.kenBurnsTransform(slideIndex = 1, slideProgress = 0f)
        val zoomOutEnd = SlideshowMath.kenBurnsTransform(slideIndex = 1, slideProgress = 1f)
        assertTrue(zoomOutEnd.scale < zoomOutStart.scale)
        assertTrue(zoomOutEnd.scale >= 1.04f && zoomOutStart.scale <= 1.20f)
    }

    @Test
    fun resolvedBackgroundUris_fallsBackToLegacyDedupsAndCapsAtMax() {
        val legacyOnly = ReelVideoOptions(backgroundImageUri = "content://media/1")
        assertEquals(listOf("content://media/1"), legacyOnly.resolvedBackgroundUris())

        val inputUris = (1..(ReelVideoOptions.MAX_SLIDESHOW_PHOTOS + 5)).map { "photo_$it" } + listOf("photo_1", "  ")
        val many = ReelVideoOptions(
            backgroundImageUri = "content://legacy",
            backgroundImageUris = inputUris
        )
        val expected = (1..ReelVideoOptions.MAX_SLIDESHOW_PHOTOS).map { "photo_$it" }
        assertEquals(30, ReelVideoOptions.MAX_SLIDESHOW_PHOTOS)
        assertEquals(expected, many.resolvedBackgroundUris())
    }

    @Test
    fun hookPunchScale_zoomsDuringFirstThreeSecondsAndResetsAfter() {
        val disabled = SlideshowMath.hookPunchScale(positionMs = 400L, hookDurationMs = 3_000L, enabled = false)
        val atStart = SlideshowMath.hookPunchScale(positionMs = 0L, hookDurationMs = 3_000L, enabled = true)
        val atPeak = SlideshowMath.hookPunchScale(positionMs = 260L, hookDurationMs = 3_000L, enabled = true)
        val atMiddle = SlideshowMath.hookPunchScale(positionMs = 1_500L, hookDurationMs = 3_000L, enabled = true)
        val afterHook = SlideshowMath.hookPunchScale(positionMs = 3_200L, hookDurationMs = 3_000L, enabled = true)

        assertEquals(1f, disabled, 0.0001f)
        assertEquals(1f, atStart, 0.0001f)
        assertTrue("Expected noticeable hook zoom > 1.08, got $atPeak", atPeak > 1.08f)
        assertTrue("Expected hook zoom easing back toward 1.0, got $atMiddle", atMiddle in 1.001f..atPeak)
        assertEquals(1f, afterHook, 0.0001f)
    }

    @Test
    fun transitionState_computesDistinctOffsetsScalesAndAlphasPerStyle() {
        val slideEven = SlideshowMath.transitionState(
            slideIndex = 0,
            blendAlpha = 0.5f,
            style = SlideTransitionStyle.SLIDE_LEFT
        )
        val slideOdd = SlideshowMath.transitionState(
            slideIndex = 1,
            blendAlpha = 0.5f,
            style = SlideTransitionStyle.SLIDE_LEFT
        )
        assertTrue(slideEven.outgoingOffsetX < 0f && slideEven.incomingOffsetX > 0f)
        assertTrue(slideOdd.outgoingOffsetX > 0f && slideOdd.incomingOffsetX < 0f)

        val zoomPush = SlideshowMath.transitionState(
            slideIndex = 0,
            blendAlpha = 0.5f,
            style = SlideTransitionStyle.ZOOM_PUSH
        )
        assertTrue(zoomPush.outgoingExtraScale > 1.0f)
        assertTrue(zoomPush.incomingExtraScale > 1.0f)
        assertEquals(0f, zoomPush.outgoingOffsetX, 0.0001f)

        val crossfade = SlideshowMath.transitionState(
            slideIndex = 0,
            blendAlpha = 0.4f,
            style = SlideTransitionStyle.CROSSFADE
        )
        assertEquals(0f, crossfade.outgoingOffsetX, 0.0001f)
        assertEquals(1f, crossfade.outgoingExtraScale, 0.0001f)
        assertTrue(crossfade.incomingAlpha in 0.2f..0.6f)
    }

    @Test
    fun buildVideoFileName_appendsVariantTagForAbTesting() {
        val clip = sampleClip(title = "Reel Test", sourceText = "Test")
        val variantB = VideoExporter.buildVideoFileName(
            clip = clip,
            aspectRatio = ReelAspectRatio.VERTICAL_9_16,
            variantTag = "b"
        )
        assertTrue("Expected variant suffix _varB.mp4, got $variantB", variantB.endsWith("_9x16_varB.mp4"))
        assertTrue(VideoExporter.buildVideoFileName(clip, ReelAspectRatio.VERTICAL_9_16, variantTag = " ").endsWith("_9x16.mp4"))
    }
}

