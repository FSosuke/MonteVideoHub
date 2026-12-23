package com.fsosuke.montevideohub.ui.shorts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.ShortsFeed
import com.fsosuke.montevideohub.data.ShortsTopic
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.VideoDetails
import com.fsosuke.montevideohub.data.YouTubeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShortsUiState(
    val topic: ShortsTopic = ShortsTopic.FOR_YOU,
    val items: List<Track> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    /** Seite, auf der begonnen wird; [session] wechselt bei jeder neuen Liste */
    val startIndex: Int = 0,
    val session: Int = 0,
)

class ShortsViewModel : ViewModel() {
    private val _state = MutableStateFlow(ShortsUiState())
    val state: StateFlow<ShortsUiState> = _state.asStateFlow()

    /** Zusatzinfos (Uploader, Likes, niconico-Kommentare) je Titel */
    private val _details = MutableStateFlow<Map<String, VideoDetails>>(emptyMap())
    val details: StateFlow<Map<String, VideoDetails>> = _details.asStateFlow()

    private var feed = ShortsFeed(ShortsTopic.FOR_YOU)
    private var job: Job? = null

    /** Zuletzt gesehene Position, damit der Reiter beim Zurückkommen dort weitermacht. */
    fun rememberPage(index: Int) {
        _state.value = _state.value.copy(startIndex = index)
    }

    fun ensureLoaded() {
        if (_state.value.items.isEmpty()) loadMore()
    }

    fun select(topic: ShortsTopic) = restart(topic, emptyList(), 0)

    /** Aus einem Regal heraus öffnen: diese Liste, danach geht es mit dem Feed weiter. */
    fun open(tracks: List<Track>, index: Int) = restart(ShortsTopic.FOR_YOU, tracks, index)

    private fun restart(topic: ShortsTopic, items: List<Track>, index: Int) {
        job?.cancel()
        feed = ShortsFeed(topic)
        _state.update { ShortsUiState(topic, items, startIndex = index, session = it.session + 1) }
        loadMore()
    }

    fun loadMore() {
        if (_state.value.loading) return
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val more = feed.next()
                _state.update { s ->
                    val known = s.items.map { it.key }.toSet()
                    s.copy(items = s.items + more.filter { it.key !in known }, loading = false)
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(loading = false) }
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    suspend fun loadDetails(track: Track) {
        if (track.key in _details.value) return
        val d = runCatching {
            if (track.source == Source.YOUTUBE) YouTubeSource.details(track.id) else NicoSource.details(track.id)
        }.getOrNull() ?: return
        _details.update { it + (track.key to d) }
    }
}
