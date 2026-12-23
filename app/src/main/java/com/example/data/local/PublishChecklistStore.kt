package com.example.data.local

import android.content.Context
import java.util.Calendar

enum class PublishChecklistItem(
    val id: String,
    val labelFr: String,
    val hintFr: String
) {
    VIDEO_WATCHED(
        id = "video_watched",
        labelFr = "Vidéo MP4 relue en entier",
        hintFr = "Vérifier l’image, la fluidité 30 fps et la fin"
    ),
    HOOK_CHECKED(
        id = "hook_checked",
        labelFr = "Accroche des 3 premières secondes",
        hintFr = "Zoom hook / effet sonore prêt à stopper le scroll"
    ),
    AUDIO_CHECKED(
        id = "audio_checked",
        labelFr = "Voix claire & silences coupés",
        hintFr = "Mix voix, SFX et ambiance bien équilibré"
    ),
    CAPTION_READY(
        id = "caption_ready",
        labelFr = "Légende & hashtags DZ copiés",
        hintFr = "Prêt à coller dans TikTok, Reels ou Shorts"
    ),
    COVER_PICKED(
        id = "cover_picked",
        labelFr = "Image de couverture choisie",
        hintFr = "Une miniature nette booste le taux de clic"
    )
}

enum class PublishReminderPreset(
    val id: String,
    val labelFr: String
) {
    IN_1_HOUR("in_1h", "Dans 1 h"),
    TONIGHT_20H("tonight_20h", "20h00"),
    TOMORROW_12H30("tomorrow_12h30", "Demain 12h30"),
    TOMORROW_20H30("tomorrow_20h30", "Demain 20h30")
}

data class ScheduledPublishReminder(
    val triggerAtMs: Long = 0L,
    val clipTitle: String = "",
    val presetLabel: String = ""
) {
    val isActive: Boolean get() = triggerAtMs > System.currentTimeMillis()
}

data class PublishChecklistState(
    val checkedItemIds: Set<String> = emptySet(),
    val reminder: ScheduledPublishReminder? = null
) {
    val completedCount: Int get() = checkedItemIds.count { id -> PublishChecklistItem.entries.any { it.id == id } }
    val totalCount: Int get() = PublishChecklistItem.entries.size
    val allCompleted: Boolean get() = completedCount == totalCount
}

object PublishReminderTimeCalculator {
    fun computeTriggerMillis(preset: PublishReminderPreset, nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (preset) {
            PublishReminderPreset.IN_1_HOUR -> nowMillis + 60L * 60L * 1000L
            PublishReminderPreset.TONIGHT_20H -> {
                cal.set(Calendar.HOUR_OF_DAY, 20)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (cal.timeInMillis <= nowMillis + 5L * 60L * 1000L) {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
                cal.timeInMillis
            }
            PublishReminderPreset.TOMORROW_12H30 -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 12)
                cal.set(Calendar.MINUTE, 30)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            PublishReminderPreset.TOMORROW_20H30 -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                cal.set(Calendar.HOUR_OF_DAY, 20)
                cal.set(Calendar.MINUTE, 30)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
        }
    }
}

class PublishChecklistStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): PublishChecklistState {
        val checked = prefs.getStringSet(KEY_CHECKED_IDS, emptySet()).orEmpty().toSet()
        val triggerAt = prefs.getLong(KEY_REMINDER_AT_MS, 0L)
        val clipTitle = prefs.getString(KEY_REMINDER_TITLE, "").orEmpty()
        val presetLabel = prefs.getString(KEY_REMINDER_LABEL, "").orEmpty()
        val reminder = if (triggerAt > System.currentTimeMillis()) {
            ScheduledPublishReminder(
                triggerAtMs = triggerAt,
                clipTitle = clipTitle,
                presetLabel = presetLabel
            )
        } else {
            null
        }
        return PublishChecklistState(
            checkedItemIds = checked,
            reminder = reminder
        )
    }

    fun saveCheckedIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_CHECKED_IDS, ids).apply()
    }

    fun saveReminder(reminder: ScheduledPublishReminder?) {
        prefs.edit().apply {
            if (reminder == null || reminder.triggerAtMs <= 0L) {
                remove(KEY_REMINDER_AT_MS)
                remove(KEY_REMINDER_TITLE)
                remove(KEY_REMINDER_LABEL)
            } else {
                putLong(KEY_REMINDER_AT_MS, reminder.triggerAtMs)
                putString(KEY_REMINDER_TITLE, reminder.clipTitle)
                putString(KEY_REMINDER_LABEL, reminder.presetLabel)
            }
        }.apply()
    }

    companion object {
        private const val PREFS_NAME = "sawtdz_publish_checklist"
        private const val KEY_CHECKED_IDS = "checked_item_ids"
        private const val KEY_REMINDER_AT_MS = "reminder_at_ms"
        private const val KEY_REMINDER_TITLE = "reminder_clip_title"
        private const val KEY_REMINDER_LABEL = "reminder_preset_label"
    }
}
