package com.example

import com.example.data.ai.ViralTrendAiService
import com.example.data.audio.AmbientBedStyle
import com.example.data.audio.HookSfxType
import com.example.data.model.CinemaColorGrade
import com.example.data.model.ReelPhotoPack
import com.example.data.model.SlideTransitionStyle
import com.example.data.model.SlideshowMath
import com.example.data.model.ViralFormatCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ViralTrendTest {

    @Test
    fun viralPulseScale_returnsNeutralWhenDisabledOrInsideHookWindow() {
        assertEquals(
            1f,
            SlideshowMath.viralPulseScale(positionMs = 4_000L, hookDurationMs = 3_000L, enabled = false),
            0.0001f
        )
        assertEquals(
            1f,
            SlideshowMath.viralPulseScale(positionMs = 1_500L, hookDurationMs = 3_000L, enabled = true),
            0.0001f
        )
        assertEquals(
            1f,
            SlideshowMath.viralPulseScale(positionMs = 2_999L, hookDurationMs = 3_000L, enabled = true),
            0.0001f
        )
    }

    @Test
    fun viralPulseScale_pulsesAtBeatStartAndReturnsNeutralAtBeatEnd() {
        // Near peak of the 12% punch-in of the 2600ms beat (~312ms after 3s hook window)
        val pulse = SlideshowMath.viralPulseScale(
            positionMs = 3_300L,
            hookDurationMs = 3_000L,
            enabled = true,
            intervalMs = 2_600L
        )
        assertTrue("Expected noticeable micro-zoom > 1.04, got $pulse", pulse > 1.04f)
        assertTrue("Expected subtle micro-zoom <= 1.06, got $pulse", pulse <= 1.06f)

        // Late in the beat (e.g. +2000ms -> 76% of 2600ms beat) -> back to neutral 1f
        val settled = SlideshowMath.viralPulseScale(
            positionMs = 5_000L,
            hookDurationMs = 3_000L,
            enabled = true,
            intervalMs = 2_600L
        )
        assertEquals(1f, settled, 0.0001f)
    }

    @Test
    fun catalog_containsSixUniqueBlueprintsWithValidLookup() {
        val blueprints = ViralFormatCatalog.blueprints
        assertEquals(6, blueprints.size)
        assertEquals(6, blueprints.map { it.id }.toSet().size)
        assertTrue(blueprints.all { it.titleFr.isNotBlank() && it.exampleHookAr.isNotBlank() })
        assertEquals("dz_problem_demo", ViralFormatCatalog.byId("dz_problem_demo").id)
        assertEquals(blueprints.first().id, ViralFormatCatalog.byId("unknown_id").id)
    }

    @Test
    fun parseTrendsJson_parsesValidEntriesSkipsBlankAndFallsBackOnUnknownEnums() {
        val raw = """
            {
              "trends": [
                {
                  "titleFr": "Preuve Rapide DZ",
                  "badgeLabel": "COD 58",
                  "platform": "TikTok DZ",
                  "whyTrendingFr": "Montre le résultat avant le discours.",
                  "hookIdeaAr": "شوف بعينيك قبل ما تشري!",
                  "hookMeaningFr": "Regarde par toi-même avant d'acheter !",
                  "editingTipFr": "Relance zoom toutes les 2,6s.",
                  "colorGradeId": "golden_algiers",
                  "transitionId": "unknown_transition",
                  "hookSfxId": "bass_drop",
                  "ambientBedId": "unknown_bed",
                  "photoPackId": "commerce",
                  "enableViralPacing": true,
                  "enableFilmGrain": false
                },
                {
                  "titleFr": "",
                  "hookIdeaAr": "يجب تجاهله"
                }
              ]
            }
        """.trimIndent()

        val parsed = ViralTrendAiService.parseTrendsJson(raw)
        assertEquals(1, parsed.size)
        val trend = parsed.first()
        assertEquals("Preuve Rapide DZ", trend.titleFr)
        assertEquals("COD 58", trend.badgeLabel)
        assertEquals(CinemaColorGrade.GOLDEN_ALGIERS, trend.colorGrade)
        assertEquals(SlideTransitionStyle.fromId("unknown_transition"), trend.transition)
        assertEquals(HookSfxType.BASS_DROP, trend.hookSfx)
        assertEquals(AmbientBedStyle.fromId("unknown_bed"), trend.ambientBed)
        assertEquals(ReelPhotoPack.COMMERCE, trend.photoPack)
        assertTrue(trend.enableViralPacing)
        assertFalse(trend.enableFilmGrain)
    }

    @Test
    fun parseAdaptationJson_normalizesHashtagsAndFallsBackOnEmptyBeats() {
        val bp = ViralFormatCatalog.byId("proof_first")
        val raw = """
            {
              "adaptedHookAr": "نتيجة صادمة فـ 3 ثواني!",
              "triggerLabel": "Preuve choc",
              "whyItConvertsFr": "Capte l'attention dès la première seconde.",
              "beatPlanFr": [],
              "seamlessLoopLineAr": "وعلى هاد الشي قلتلك…",
              "colorGradeId": "night_contrast",
              "transitionId": "zoom_push",
              "hookSfxId": "whoosh",
              "ambientBedId": "news_drive",
              "recommendRemoveSilences": true,
              "recommendViralPacing": true,
              "captionSuggestionFr": "Testé et validé en Algérie !",
              "hashtags": ["dz", "#algerie", "tiktok dz", "dz"]
            }
        """.trimIndent()

        val result = ViralTrendAiService.parseAdaptationJson(raw, bp)
        assertEquals(bp.id, result.blueprintId)
        assertEquals("نتيجة صادمة فـ 3 ثواني!", result.adaptedHookAr)
        assertEquals(listOf(bp.retentionRuleFr), result.beatPlanFr)
        assertEquals(CinemaColorGrade.NIGHT_CONTRAST, result.recommendedColorGrade)
        assertEquals(SlideTransitionStyle.ZOOM_PUSH, result.recommendedTransition)
        assertEquals(HookSfxType.WHOOSH, result.recommendedSfx)
        assertEquals(AmbientBedStyle.NEWS_DRIVE, result.recommendedAmbient)
        assertEquals(listOf("#dz", "#algerie", "#tiktokdz"), result.hashtags)
    }
}
