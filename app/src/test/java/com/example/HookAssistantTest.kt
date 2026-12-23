package com.example

import com.example.data.ai.HookAssistantAiService
import com.example.data.ai.SceneImageAiService
import com.example.data.local.WeeklyPlanStore
import com.example.data.local.WeeklyStreakCalculator
import com.example.data.model.DialectRegion
import com.example.data.model.HookPlatform
import com.example.data.model.HookPromptUtils
import com.example.data.model.SavedHookEntity
import com.example.data.model.WeeklyReelPlanItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HookAssistantTest {

    @Test
    fun parseResponse_sortsByViralScoreClampsAndSkipsInvalidEntries() {
        val rawJson = """
            {
              "strategyNoteFr": "Commencez par un chiffre précis dès la première seconde.",
              "hooks": [
                {
                  "triggerLabel": "Curiosité",
                  "viralScore": 84,
                  "visualHeadlineAr": "سر ما يقولوهولكش!",
                  "spokenOpenerAr": "حبس! هذا السر راح يبدلك خدمتك.",
                  "arabizi": "7abes! hada el ser ra7 ybedel khedmtek.",
                  "meaningFr": "Stop ! Ce secret va changer ton business.",
                  "visualCueFr": "Zoom rapide + texte jaune centré.",
                  "whyItWorksFr": "Crée une boucle de curiosité immédiate.",
                  "ctaIdeaFr": "تابعني للجزء الثاني!"
                },
                {
                  "triggerLabel": "Vide",
                  "viralScore": 99,
                  "visualHeadlineAr": "   ",
                  "spokenOpenerAr": "   "
                },
                {
                  "triggerLabel": "Choc Prix",
                  "viralScore": 120,
                  "visualHeadlineAr": "سومة تكسر السوق!",
                  "spokenOpenerAr": "هادي أرخص سومة فـ 58 ولاية اليوم!",
                  "arabizi": "hadi arkhas souma f 58 wilaya lyoum!",
                  "meaningFr": "Le prix le plus bas dans 58 wilayas !",
                  "visualCueFr": "Montre le produit en gros plan dès 0.0 s.",
                  "whyItWorksFr": "Choc valeur instantané pour les acheteurs DZ.",
                  "ctaIdeaFr": "اكتب تم في الكومنت!"
                }
              ]
            }
        """.trimIndent()

        val result = HookAssistantAiService.parseResponse(rawJson, idPrefix = "test")

        assertEquals("Commencez par un chiffre précis dès la première seconde.", result.strategyNoteFr)
        assertEquals(2, result.hooks.size)
        // Highest score (clamped from 120 -> 100) must appear first
        assertEquals(100, result.hooks[0].viralScore)
        assertEquals("Choc Prix", result.hooks[0].triggerLabel)
        assertEquals("test_2", result.hooks[0].id)
        assertEquals(84, result.hooks[1].viralScore)
        assertTrue(result.hooks[0].estimatedReadSeconds in 0.8..3.5)
    }

    @Test
    fun estimateReadSeconds_stripsExpressiveTagsAndStaysBounded() {
        val empty = HookPromptUtils.estimateReadSeconds("   ")
        val shortPunch = HookPromptUtils.estimateReadSeconds("[excitedly] حبس كلش وشوف هادي!")
        val longLine = HookPromptUtils.estimateReadSeconds(
            "واحد زوج ثلاثة ربعة خمسة ستة سبعة ثمانية تسعة عشرة حداش ثناش تلطاش ربعطاش خمسطاش سطاش سبعطاش"
        )

        assertEquals(0.0, empty, 0.001)
        assertTrue("Expected punchy opener <= 2.5s, got $shortPunch", shortPunch in 0.8..2.5)
        assertEquals(5.0, longLine, 0.001)
    }

    @Test
    fun savedHookAndVideoBridge_roundTripFaithfully() {
        val parsed = HookAssistantAiService.parseResponse(
            """
            {
              "strategyNoteFr": "Test",
              "hooks": [
                {
                  "triggerLabel": "Suspense",
                  "viralScore": 91,
                  "visualHeadlineAr": "ما راحش تآمن!",
                  "spokenOpenerAr": "ما راحش تآمن واش صرالي البارح!",
                  "arabizi": "ma ra7ch t2amen wach srali lbare7!",
                  "meaningFr": "Tu ne vas pas croire ce qui m'est arrivé hier !",
                  "visualCueFr": "Regard caméra sérieux.",
                  "whyItWorksFr": "Active le suspense narratif.",
                  "ctaIdeaFr": "تابعني للمزيد"
                }
              ]
            }
            """.trimIndent(),
            idPrefix = "bridge"
        ).hooks.first()

        val saved = SavedHookEntity.fromSmartHook(
            hook = parsed,
            topic = "Story Alger",
            platform = HookPlatform.INSTAGRAM_REELS,
            dialect = DialectRegion.ALGIERS
        )
        val restored = saved.toSmartViralHook()
        val videoHook = restored.toViralHook()
        val copied = HookPromptUtils.formatCopyText(restored)

        assertTrue(restored.isSaved)
        assertEquals(parsed.visualHeadlineAr, restored.visualHeadlineAr)
        assertEquals(parsed.spokenOpenerAr, videoHook.spokenOpenerAr)
        assertEquals(parsed.triggerLabel, videoHook.triggerLabel)
        assertTrue(copied.contains(parsed.visualHeadlineAr))
        assertTrue(copied.contains(parsed.arabizi))
        assertTrue(copied.contains(parsed.visualCueFr))
    }

    @Test
    fun parseFullScriptKit_normalizesHashtagsAndBuildsFallbackScript() {
        val raw = """
            {
              "titleFr": "Astuce Économie Alger",
              "coverTextAr": "سر التوفير!",
              "hookLineAr": "حبس! راك تضيع دراهمك!",
              "bodyScriptAr": "اليوم نوريلك طريقة بسيطة توفر بيها كل شهر.",
              "ctaLineAr": "تابعني للمزيد!",
              "fullScriptAr": "",
              "fullScriptArabizi": "7abes! rak tdaye3 drahmk!",
              "captionFr": "Voici comment mieux gérer ton budget en Algérie.",
              "hashtags": ["algerie", "#dz", "reels dz", "#dz"],
              "bestPostTimeFr": "Entre 20h00 et 22h30"
            }
        """.trimIndent()

        val kit = HookAssistantAiService.parseFullScriptKit(raw, hookId = "h1", durationSeconds = 30)
        val pubText = kit.formattedPublicationText()
        val scriptText = kit.formattedScriptText()

        assertEquals(30, kit.durationSeconds)
        assertTrue(kit.fullScriptAr.contains("حبس"))
        assertTrue(kit.fullScriptAr.contains("تابعني"))
        assertEquals(listOf("#algerie", "#dz", "#reelsdz"), kit.hashtags)
        assertTrue(pubText.contains("#algerie"))
        assertTrue(pubText.contains("#reelsdz"))
        assertTrue(scriptText.contains("Astuce Économie Alger"))
    }

    @Test
    fun parseWeeklyPlan_sortsClampsSkipsBlankAndConvertsToSmartHook() {
        val raw = """
            {
              "days": [
                {
                  "dayNumber": 9,
                  "dayLabelFr": "Dimanche",
                  "angleLabel": "Preuve sociale",
                  "titleFr": "Avis clients 58 wilayas",
                  "hookHeadlineAr": "شوف واش قالو الزبائن!",
                  "spokenOpenerAr": "قبل ما تشري شوف رأي الناس لي جربو.",
                  "meaningFr": "Regarde ce que disent les clients avant d'acheter.",
                  "ctaIdeaFr": "اكتب ولايتك!"
                },
                {
                  "dayNumber": 2,
                  "dayLabelFr": "Mardi",
                  "angleLabel": "Vide",
                  "hookHeadlineAr": "   "
                },
                {
                  "dayNumber": 0,
                  "dayLabelFr": "Lundi",
                  "angleLabel": "Curiosité",
                  "titleFr": "Erreur fréquente",
                  "hookHeadlineAr": "أكبر غلطة يديروها!",
                  "spokenOpenerAr": "",
                  "meaningFr": "La plus grande erreur.",
                  "ctaIdeaFr": "تابعني للمزيد"
                }
              ]
            }
        """.trimIndent()

        val plan = HookAssistantAiService.parseWeeklyPlan(raw)

        assertEquals(2, plan.size)
        // dayNumber 0 clamped -> 1, dayNumber 9 clamped -> 7, sorted ascending
        assertEquals(1, plan[0].dayNumber)
        assertEquals(7, plan[1].dayNumber)
        assertEquals(plan[0].hookHeadlineAr, plan[0].spokenOpenerAr)

        val hook = plan[1].toSmartViralHook()
        assertEquals(plan[1].hookHeadlineAr, hook.visualHeadlineAr)
        assertEquals(plan[1].spokenOpenerAr, hook.spokenOpenerAr)
        assertEquals("Preuve sociale", hook.triggerLabel)
        assertTrue(hook.viralScore in 90..98)
    }

    @Test
    fun weeklyPlanStore_roundTripsCompletionAndCalculatesStreak() {
        val original = listOf(
            WeeklyReelPlanItem(
                dayNumber = 2,
                dayLabelFr = "Mardi",
                angleLabel = "Astuce",
                titleFr = "Astuce Alger",
                hookHeadlineAr = "حيلة ساهلة بزاف!",
                spokenOpenerAr = "شوف هاد الحيلة!",
                meaningFr = "Regarde cette astuce !",
                ctaIdeaFr = "تابعني",
                isCompleted = true,
                completedAtMs = 1_700_000_000_000L
            ),
            WeeklyReelPlanItem(
                dayNumber = 1,
                dayLabelFr = "Lundi",
                angleLabel = "Choc",
                titleFr = "Prix DZ",
                hookHeadlineAr = "سومة هايلة!",
                spokenOpenerAr = "سومة تكسر السوق!",
                meaningFr = "Un prix incroyable !",
                ctaIdeaFr = "اكتب تم",
                isCompleted = false,
                completedAtMs = 0L
            )
        )

        val json = WeeklyPlanStore.serializeItems(original)
        val restored = WeeklyPlanStore.parseItems(json)

        assertEquals(2, restored.size)
        assertEquals(1, restored[0].dayNumber)
        assertEquals(false, restored[0].isCompleted)
        assertEquals(2, restored[1].dayNumber)
        assertEquals(true, restored[1].isCompleted)
        assertEquals(1_700_000_000_000L, restored[1].completedAtMs)

        // Streak progression rules
        val first = WeeklyStreakCalculator.updateOnCompletion(0, -1L, 100L)
        assertEquals(1 to 100L, first)
        val sameDay = WeeklyStreakCalculator.updateOnCompletion(first.first, first.second, 100L)
        assertEquals(1 to 100L, sameDay)
        val nextDay = WeeklyStreakCalculator.updateOnCompletion(sameDay.first, sameDay.second, 101L)
        assertEquals(2 to 101L, nextDay)
        val resetAfterGap = WeeklyStreakCalculator.updateOnCompletion(nextDay.first, nextDay.second, 105L)
        assertEquals(1 to 105L, resetAfterGap)

        assertEquals(2, WeeklyStreakCalculator.effectiveStreak(2, 101L, 102L))
        assertEquals(0, WeeklyStreakCalculator.effectiveStreak(2, 101L, 104L))
    }

    @Test
    fun parseScenePlan_filtersBlankPromptsAndAppliesDefaultLabels() {
        val raw = """
            {
              "scenes": [
                { "labelFr": "Rue d'Alger dorée", "promptEn": "Golden hour cinematic street in Algiers, Mediterranean architecture" },
                { "labelFr": "Ignorée", "promptEn": "   " },
                { "labelFr": "", "promptEn": "Minimalist studio microphone warm lighting shallow depth of field" }
              ]
            }
        """.trimIndent()

        val scenes = SceneImageAiService.parseScenePlan(raw)

        assertEquals(2, scenes.size)
        assertEquals("Rue d'Alger dorée", scenes[0].first)
        assertTrue(scenes[0].second.contains("Algiers"))
        assertEquals("Scène 3", scenes[1].first)
        assertTrue(scenes[1].second.contains("microphone"))
    }
}

