package com.fsosuke.montevideohub.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/** „いいね“ – lokale Lieblingstitel (YouTube + niconico gemischt). */
object Favorites {
    private lateinit var prefs: SharedPreferences
    private val _items = MutableStateFlow<List<Track>>(emptyList())
    val items: StateFlow<List<Track>> = _items.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("favorites", Context.MODE_PRIVATE)
        _items.value = runCatching {
            JSONArray(prefs.getString("tracks", "[]")).objects().mapNotNull { it.toTrack() }
        }.getOrDefault(emptyList())
    }

    fun isFavorite(key: String) = _items.value.any { it.key == key }

    /** true = jetzt favorisiert */
    fun toggle(track: Track): Boolean {
        val now = !isFavorite(track.key)
        _items.value = if (now) listOf(track) + _items.value else _items.value.filterNot { it.key == track.key }
        prefs.edit().putString("tracks", JSONArray(_items.value.map { it.toJson() }).toString()).apply()
        return now
    }
}
