package com.example.data.local

import android.content.Context
import com.example.data.model.WeeklyReelPlanItem
import org.json.JSONArray
import org.json.JSONObject

data class SavedWeeklyPlanState(
    val items: List<WeeklyReelPlanItem> = emptyList(),
    val streakCount: Int = 0,
    val lastCompletedEpochDay: Long = -1L,
    val generatedAtMs: Long = 0L
)

object WeeklyStreakCalculator {
    fun updateOnCompletion(
        currentStreak: Int,
        lastEpochDay: Long,
        todayEpochDay: Long
    ): Pair<Int, Long> {
        return when {
            lastEpochDay == todayEpochDay -> currentStreak.coerceAtLeast(1) to todayEpochDay
            lastEpochDay == todayEpochDay - 1L -> (currentStreak.coerceAtLeast(0) + 1) to todayEpochDay
            else -> 1 to todayEpochDay
        }
    }

    fun effectiveStreak(
        storedStreak: Int,
        lastEpochDay: Long,
        todayEpochDay: Long
    ): Int {
        if (storedStreak <= 0 || lastEpochDay < 0L) return 0
        return if (todayEpochDay - lastEpochDay <= 1L) storedStreak else 0
    }
}

class WeeklyPlanStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(todayEpochDay: Long = currentEpochDay()): SavedWeeklyPlanState {
        val raw = prefs.getString(KEY_PLAN_JSON, null).orEmpty()
        val storedStreak = prefs.getInt(KEY_STREAK_COUNT, 0)
        val lastEpochDay = prefs.getLong(KEY_LAST_COMPLETED_DAY, -1L)
        val generatedAt = prefs.getLong(KEY_GENERATED_AT_MS, 0L)
        val items = parseItems(raw)
        return SavedWeeklyPlanState(
            items = items,
            streakCount = WeeklyStreakCalculator.effectiveStreak(storedStreak, lastEpochDay, todayEpochDay),
            lastCompletedEpochDay = lastEpochDay,
            generatedAtMs = generatedAt
        )
    }

    fun save(state: SavedWeeklyPlanState) {
        prefs.edit()
            .putString(KEY_PLAN_JSON, serializeItems(state.items))
            .putInt(KEY_STREAK_COUNT, state.streakCount.coerceAtLeast(0))
            .putLong(KEY_LAST_COMPLETED_DAY, state.lastCompletedEpochDay)
            .putLong(KEY_GENERATED_AT_MS, state.generatedAtMs)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "sawtdz_weekly_plan"
        private const val KEY_PLAN_JSON = "plan_json"
        private const val KEY_STREAK_COUNT = "streak_count"
        private const val KEY_LAST_COMPLETED_DAY = "last_completed_epoch_day"
        private const val KEY_GENERATED_AT_MS = "generated_at_ms"

        fun currentEpochDay(nowMs: Long = System.currentTimeMillis()): Long =
            nowMs / 86_400_000L

        internal fun serializeItems(items: List<WeeklyReelPlanItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("dayNumber", item.dayNumber)
                        put("dayLabelFr", item.dayLabelFr)
                        put("angleLabel", item.angleLabel)
                        put("titleFr", item.titleFr)
                        put("hookHeadlineAr", item.hookHeadlineAr)
                        put("spokenOpenerAr", item.spokenOpenerAr)
                        put("meaningFr", item.meaningFr)
                        put("ctaIdeaFr", item.ctaIdeaFr)
                        put("isCompleted", item.isCompleted)
                        put("completedAtMs", item.completedAtMs)
                    }
                )
            }
            return arr.toString()
        }

        internal fun parseItems(json: String): List<WeeklyReelPlanItem> {
            if (json.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                val out = mutableListOf<WeeklyReelPlanItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val headline = obj.optString("hookHeadlineAr").trim()
                    if (headline.isBlank()) continue
                    val dayNum = obj.optInt("dayNumber", i + 1).coerceIn(1, 7)
                    out.add(
                        WeeklyReelPlanItem(
                            dayNumber = dayNum,
                            dayLabelFr = obj.optString("dayLabelFr").trim().ifBlank { "Jour $dayNum" },
                            angleLabel = obj.optString("angleLabel").trim().ifBlank { "Idée DZ" },
                            titleFr = obj.optString("titleFr").trim().ifBlank { "Reel #$dayNum" },
                            hookHeadlineAr = headline,
                            spokenOpenerAr = obj.optString("spokenOpenerAr").trim().ifBlank { headline },
                            meaningFr = obj.optString("meaningFr").trim(),
                            ctaIdeaFr = obj.optString("ctaIdeaFr").trim(),
                            isCompleted = obj.optBoolean("isCompleted", false),
                            completedAtMs = obj.optLong("completedAtMs", 0L)
                        )
                    )
                }
                out.sortedBy { it.dayNumber }
            }.getOrDefault(emptyList())
        }
    }
}
