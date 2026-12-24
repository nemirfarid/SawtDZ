package com.example.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

enum class ReelPerformancePlatform(val id: String, val labelFr: String) {
    TIKTOK("tiktok", "TikTok"),
    INSTAGRAM("instagram", "Reels"),
    YOUTUBE("youtube", "Shorts"),
    FACEBOOK("facebook", "Facebook");

    companion object {
        fun fromId(id: String): ReelPerformancePlatform = entries.firstOrNull { it.id == id } ?: TIKTOK
    }
}

data class ReelPerformanceEntry(
    val id: String,
    val title: String,
    val hookHeadline: String,
    val platform: ReelPerformancePlatform = ReelPerformancePlatform.TIKTOK,
    val views: Int = 0,
    val likes: Int = 0,
    val comments: Int = 0,
    val shares: Int = 0,
    val saves: Int = 0,
    val postedHour: Int = 20,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val totalInteractions: Int
        get() = likes + comments + shares + saves

    val engagementRatePercent: Float
        get() = if (views <= 0) 0f else (totalInteractions.toFloat() / views.toFloat()) * 100f

    /**
     * Weighted score prioritizing saves and shares (strongest TikTok/Reels distribution signals).
     */
    val performanceScore: Float
        get() = views * 0.01f + likes * 1f + comments * 2.5f + shares * 4f + saves * 3.5f
}

data class ReelPerformanceSummary(
    val totalEntries: Int,
    val totalViews: Long,
    val avgEngagementRate: Float,
    val bestHook: String?,
    val bestHour: Int?,
    val topPlatform: ReelPerformancePlatform?
)

object ReelPerformanceAnalytics {
    fun summarize(entries: List<ReelPerformanceEntry>): ReelPerformanceSummary {
        if (entries.isEmpty()) {
            return ReelPerformanceSummary(
                totalEntries = 0,
                totalViews = 0L,
                avgEngagementRate = 0f,
                bestHook = null,
                bestHour = null,
                topPlatform = null
            )
        }
        val totalViews = entries.sumOf { it.views.coerceAtLeast(0).toLong() }
        val viewedEntries = entries.filter { it.views > 0 }
        val avgEngagement = if (viewedEntries.isNotEmpty()) {
            viewedEntries.map { it.engagementRatePercent }.average().toFloat()
        } else {
            0f
        }
        val bestHook = entries
            .filter { it.hookHeadline.isNotBlank() }
            .maxByOrNull { it.performanceScore }
            ?.hookHeadline
        val bestHour = entries
            .groupBy { it.postedHour.coerceIn(0, 23) }
            .maxByOrNull { (_, list) -> list.map { it.performanceScore }.average() }
            ?.key
        val topPlatform = entries
            .groupBy { it.platform }
            .maxByOrNull { (_, list) -> list.map { it.performanceScore }.average() }
            ?.key

        return ReelPerformanceSummary(
            totalEntries = entries.size,
            totalViews = totalViews,
            avgEngagementRate = ((avgEngagement * 10f).roundToInt() / 10f),
            bestHook = bestHook,
            bestHour = bestHour,
            topPlatform = topPlatform
        )
    }
}

object ReelPerformanceCodec {
    fun encode(entries: List<ReelPerformanceEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("hookHeadline", e.hookHeadline)
                    put("platform", e.platform.id)
                    put("views", e.views)
                    put("likes", e.likes)
                    put("comments", e.comments)
                    put("shares", e.shares)
                    put("saves", e.saves)
                    put("postedHour", e.postedHour)
                    put("createdAtMs", e.createdAtMs)
                }
            )
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<ReelPerformanceEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                    add(
                        ReelPerformanceEntry(
                            id = id,
                            title = o.optString("title"),
                            hookHeadline = o.optString("hookHeadline"),
                            platform = ReelPerformancePlatform.fromId(o.optString("platform")),
                            views = o.optInt("views", 0).coerceAtLeast(0),
                            likes = o.optInt("likes", 0).coerceAtLeast(0),
                            comments = o.optInt("comments", 0).coerceAtLeast(0),
                            shares = o.optInt("shares", 0).coerceAtLeast(0),
                            saves = o.optInt("saves", 0).coerceAtLeast(0),
                            postedHour = o.optInt("postedHour", 20).coerceIn(0, 23),
                            createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

class ReelPerformanceStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadEntries(): List<ReelPerformanceEntry> {
        return ReelPerformanceCodec.decode(prefs.getString(KEY_ENTRIES, null))
            .sortedByDescending { it.createdAtMs }
    }

    fun upsertEntry(entry: ReelPerformanceEntry): List<ReelPerformanceEntry> {
        val current = loadEntries().filterNot { it.id == entry.id }.toMutableList()
        current.add(0, entry)
        val trimmed = current.take(MAX_ENTRIES)
        prefs.edit().putString(KEY_ENTRIES, ReelPerformanceCodec.encode(trimmed)).apply()
        return trimmed
    }

    fun deleteEntry(entryId: String): List<ReelPerformanceEntry> {
        val filtered = loadEntries().filterNot { it.id == entryId }
        prefs.edit().putString(KEY_ENTRIES, ReelPerformanceCodec.encode(filtered)).apply()
        return filtered
    }

    companion object {
        private const val PREFS_NAME = "sawtdz_reel_stats"
        private const val KEY_ENTRIES = "entries_json"
        private const val MAX_ENTRIES = 60
    }
}
