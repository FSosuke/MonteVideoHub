package com.fsosuke.montevideohub.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.TrackPager
import com.fsosuke.montevideohub.data.YouTubeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Genre-Reiter der Ranking-Seite; Schlüssel = niconico-Genre, null = YouTube-Trends. */
enum class RankingTab(val genre: String?) {
    MUSIC("music_sound"), ALL("all"), ENTERTAINMENT("entertainment"), GAME("game"), ANIME("anime"), DANCE("dance"), YOUTUBE(null);

    fun text() = when (this) {
        MUSIC -> label("音楽・サウンド", "Music", "Musik")
        ALL -> label("総合", "Overall", "Gesamt")
        ENTERTAINMENT -> label("エンタメ", "Entertainment", "Unterhaltung")
        GAME -> label("ゲーム", "Gaming", "Games")
        ANIME -> label("アニメ", "Anime", "Anime")
        DANCE -> label("ダンス", "Dance", "Tanz")
        YOUTUBE -> "YouTube"
    }
}

enum class RankingTerm(val api: String) {
    HOUR("hour"), DAY("24h"), WEEK("week"), MONTH("month"), TOTAL("total");

    fun text() = when (this) {
        HOUR -> label("毎時", "Hourly", "Stunde")
        DAY -> label("24時間", "24 hours", "24 Stunden")
        WEEK -> label("週間", "Week", "Woche")
        MONTH -> label("月間", "Month", "Monat")
        TOTAL -> label("全期間", "All time", "Gesamt")
    }
}

data class RankingUiState(
    val tab: RankingTab = RankingTab.MUSIC,
    val term: RankingTerm = RankingTerm.DAY,
    val tag: String? = null,
    /** beliebte Tags des Genres – kommen live von niconico */
    val tags: List<String> = emptyList(),
)

class RankingViewModel : ViewModel() {
    private val _state = MutableStateFlow(RankingUiState())
    val state: StateFlow<RankingUiState> = _state.asStateFlow()
    val list = PagedList(viewModelScope)
    private val tagCache = HashMap<RankingTab, List<String>>()

    init {
        load()
        loadTags()
    }

    fun select(tab: RankingTab) {
        if (tab == _state.value.tab) return
        _state.update { it.copy(tab = tab, tag = null, tags = tagCache[tab].orEmpty()) }
        load()
        loadTags()
    }

    fun select(term: RankingTerm) {
        _state.update { it.copy(term = term) }
        load()
    }

    fun selectTag(tag: String?) {
        // Tag-Rankings gibt es bei niconico nur für 毎時 und 24時間
        _state.update { s ->
            val new = if (s.tag == tag) null else tag
            s.copy(tag = new, term = if (new != null && s.term !in TAG_TERMS) RankingTerm.DAY else s.term)
        }
        load()
    }

    fun refresh() = load(keep = true)

    private fun load(keep: Boolean = false) {
        val s = _state.value
        val pager = if (s.tab.genre == null) TrackPager { page -> if (page == 1) YouTubeSource.home().second else emptyList() }
        else TrackPager { page -> NicoSource.ranking(s.tab.genre, s.term.api, s.tag, page) }
        list.start(keep) { pager.next() }
    }

    private fun loadTags() {
        val tab = _state.value.tab
        val genre = tab.genre?.takeIf { it != "all" } ?: return
        if (tab in tagCache) return
        viewModelScope.launch {
            val tags = runCatching { NicoSource.popularTags(genre) }.getOrNull() ?: return@launch
            tagCache[tab] = tags
            _state.update { if (it.tab == tab) it.copy(tags = tags) else it }
        }
    }

    companion object {
        val TAG_TERMS = setOf(RankingTerm.HOUR, RankingTerm.DAY)
    }
}
