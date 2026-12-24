package com.example.data.local

import android.content.Context

/**
 * Persists the creator's starred favorite beats from the TikTok-style Sound Library.
 */
class SoundFavoritesStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadFavoriteIds(): Set<String> =
        prefs.getStringSet(KEY_FAVORITE_IDS, emptySet())?.toSet() ?: emptySet()

    fun toggleFavorite(trackId: String): Set<String> {
        val current = loadFavoriteIds()
        val updated = if (trackId in current) current - trackId else current + trackId
        prefs.edit().putStringSet(KEY_FAVORITE_IDS, updated).apply()
        return updated
    }

    companion object {
        private const val PREFS_NAME = "sawtdz_sound_favorites"
        private const val KEY_FAVORITE_IDS = "favorite_track_ids"
    }
}
