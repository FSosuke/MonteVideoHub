package com.fsosuke.montevideohub.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fsosuke.montevideohub.data.NicoSort
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.SearchHistory
import com.fsosuke.montevideohub.data.SourceFilter
import com.fsosuke.montevideohub.data.Suggestions
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.TrackPager
import com.fsosuke.montevideohub.data.YouTubeShorts
import com.fsosuke.montevideohub.data.YouTubeSource
import com.fsosuke.montevideohub.data.nextMixed
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    /** exakte Tag-Suche (niconico); YouTube sucht dann nach dem Begriff */
    val tag: Boolean = false,
    val submitted: Boolean = false,
    val filter: SourceFilter = SourceFilter.ALL,
    val musicOnly: Boolean = false,
    val sort: NicoSort = NicoSort.HOT,
    val suggestions: List<String> = emptyList(),
    val shorts: List<Track> = emptyList(),
)

class SearchViewModel : ViewModel() {
    val results = PagedList(viewModelScope)
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var suggestJob: Job? = null
    private var shortsJob: Job? = null

    /** Leere Suche öffnen (Filter bleiben). */
    fun reset() = _state.update { it.copy(query = "", tag = false, submitted = false, suggestions = emptyList()) }

    fun onQuery(query: String) {
        _state.update { it.copy(query = query, submitted = false, tag = false) }
        suggestJob?.cancel()
        suggestJob = viewModelScope.launch {
            if (query.isBlank()) {
                _state.update { it.copy(suggestions = emptyList()) }
                return@launch
            }
            delay(180)
            val s = Suggestions.load(query.trim())
            _state.update { it.copy(suggestions = s) }
        }
    }

    fun submit(query: String = _state.value.query, tag: Boolean = false) {
        val q = query.trim()
        if (q.isEmpty()) return
        suggestJob?.cancel()
        SearchHistory.add(q)
        _state.update { it.copy(query = q, tag = tag, submitted = true, shorts = emptyList()) }
        run()
    }

    fun setFilter(f: SourceFilter) = change { it.copy(filter = f) }
    fun setMusicOnly(on: Boolean) = change { it.copy(musicOnly = on) }
    fun setSort(s: NicoSort) = change { it.copy(sort = s) }

    private fun change(transform: (SearchUiState) -> SearchUiState) {
        _state.update(transform)
        if (_state.value.submitted) run()
    }

    private fun run() {
        val s = _state.value
        val pagers = buildList {
            if (s.filter != SourceFilter.NICONICO) add(YouTubeSource.searchPager(s.query, s.musicOnly))
            if (s.filter != SourceFilter.YOUTUBE) add(
                TrackPager { page ->
                    NicoSource.query(
                        keyword = s.query.takeIf { !s.tag }, tag = s.query.takeIf { s.tag },
                        sort = s.sort, page = page, genre = if (s.musicOnly) "music_sound" else null,
                    )
                }
            )
        }.toMutableList()
        val seen = HashSet<String>()
        results.start { nextMixed(pagers, seen, perPager = 10) }

        shortsJob?.cancel()
        shortsJob = viewModelScope.launch {
            val shorts = if (s.filter == SourceFilter.NICONICO || s.musicOnly) emptyList()
            else runCatching { YouTubeShorts.search(s.query).items.take(12) }.getOrDefault(emptyList())
            _state.update { it.copy(shorts = shorts) }
        }
    }
}
