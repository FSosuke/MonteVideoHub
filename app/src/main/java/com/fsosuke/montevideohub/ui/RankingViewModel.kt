package com.fsosuke.montevideohub.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.YouTubeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Reiter der Ranking-Seite (wie die Genre-Leiste auf niconico). */
enum class RankingTab(val label: String, val genre: String?, val tag: String?) {
    MUSIC("音楽・サウンド", "music_sound", null),
    ALL("総合", "all", null),
    VOCALOID("VOCALOID", "music_sound", "VOCALOID"),
    UTATTEMITA("歌ってみた", "music_sound", "歌ってみた"),
    ENSOU("演奏してみた", "music_sound", "演奏してみた"),
    YOUTUBE("YouTube", null, null),
}

enum class RankingTerm(val label: String, val api: String) {
    HOUR("毎時", "hour"),
    DAY("24時間", "24h"),
    WEEK("週間", "week"),
    MONTH("月間", "month"),
}

data class RankingUiState(
    val tab: RankingTab = RankingTab.MUSIC,
    val term: RankingTerm = RankingTerm.DAY,
    val loading: Boolean = false,
    val items: List<Track> = emptyList(),
    val error: String? = null,
    val updatedAt: Long = 0,
)

class RankingViewModel : ViewModel() {
    private val _state = MutableStateFlow(RankingUiState())
    val state: StateFlow<RankingUiState> = _state.asStateFlow()
    private val cache = HashMap<Pair<RankingTab, RankingTerm>, Pair<Long, List<Track>>>()
    private var job: Job? = null

    init {
        load()
    }

    fun select(tab: RankingTab) {
        _state.update { it.copy(tab = tab) }
        load()
    }

    fun select(term: RankingTerm) {
        _state.update { it.copy(term = term) }
        load()
    }

    fun refresh() = load(force = true)

    private fun load(force: Boolean = false) {
        val s = _state.value
        val key = s.tab to s.term
        val cached = cache[key]
        if (!force && cached != null && System.currentTimeMillis() - cached.first < 10 * 60 * 1000) {
            _state.update { it.copy(items = cached.second, error = null, loading = false, updatedAt = cached.first) }
            return
        }
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, items = if (force) it.items else emptyList()) }
            val result = runCatching {
                if (s.tab == RankingTab.YOUTUBE) YouTubeSource.home().second
                else NicoSource.ranking(s.tab.genre!!, s.term.api, s.tab.tag)
            }
            val now = System.currentTimeMillis()
            result.getOrNull()?.let { cache[key] = now to it }
            _state.update {
                it.copy(
                    loading = false,
                    items = result.getOrDefault(emptyList()).distinctBy { t -> t.key },
                    error = result.exceptionOrNull()?.let { e -> e.message ?: e.javaClass.simpleName },
                    updatedAt = now,
                )
            }
        }
    }
}
