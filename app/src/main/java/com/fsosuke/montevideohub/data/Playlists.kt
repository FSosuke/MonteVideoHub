package com.fsosuke.montevideohub.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Playlist(val id: String, val name: String, val tracks: List<Track>)

/** マイリスト – eigene Playlists, YouTube und niconico gemischt, nur auf dem Gerät. */
object Playlists {
    /** „あとで見る“ gibt es immer. */
    const val WATCH_LATER = "watch_later"
    private lateinit var file: File
    private val _items = MutableStateFlow<List<Playlist>>(emptyList())
    val items: StateFlow<List<Playlist>> = _items.asStateFlow()

    fun init(context: Context) {
        file = File(context.filesDir, "playlists.json")
        val stored = runCatching {
            JSONArray(file.readText()).objects().map { o ->
                Playlist(o.getString("id"), o.optString("name"), o.optJSONArray("tracks").objects().mapNotNull { it.toTrack() })
            }
        }.getOrDefault(emptyList())
        _items.value = if (stored.any { it.id == WATCH_LATER }) stored else listOf(Playlist(WATCH_LATER, "あとで見る", emptyList())) + stored
    }

    fun create(name: String, first: Track? = null): Playlist {
        val list = Playlist(UUID.randomUUID().toString(), name.trim(), listOfNotNull(first))
        change { it + list }
        return list
    }

    fun rename(id: String, name: String) = change { l -> l.map { if (it.id == id) it.copy(name = name.trim()) else it } }

    fun delete(id: String) = change { l -> l.filterNot { it.id == id && id != WATCH_LATER } }

    /** Fügt hinzu bzw. entfernt. true = jetzt enthalten. */
    fun toggle(id: String, track: Track): Boolean {
        val contains = _items.value.firstOrNull { it.id == id }?.tracks?.any { it.key == track.key } == true
        change { l ->
            l.map { p ->
                when {
                    p.id != id -> p
                    contains -> p.copy(tracks = p.tracks.filterNot { it.key == track.key })
                    else -> p.copy(tracks = p.tracks + track)
                }
            }
        }
        return !contains
    }

    private fun change(transform: (List<Playlist>) -> List<Playlist>) {
        _items.update(transform)
        val json = JSONArray(_items.value.map { p ->
            JSONObject().put("id", p.id).put("name", p.name).put("tracks", JSONArray(p.tracks.map { it.toJson() }))
        })
        file.writeText(json.toString())
    }
}
