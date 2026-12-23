package com.fsosuke.montevideohub.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fsosuke.montevideohub.data.FeedRepository
import com.fsosuke.montevideohub.data.HomeFeed
import com.fsosuke.montevideohub.data.HomeTopic
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.ShortsFeed
import com.fsosuke.montevideohub.data.ShortsTopic
import com.fsosuke.montevideohub.data.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel : ViewModel() {
    val feed = PagedList(viewModelScope)

    private val _topic = MutableStateFlow(HomeTopic.ALL)
    val topic: StateFlow<HomeTopic> = _topic.asStateFlow()

    private val _shorts = MutableStateFlow<List<Track>>(emptyList())
    val shorts: StateFlow<List<Track>> = _shorts.asStateFlow()

    private val _ranking = MutableStateFlow<List<Track>>(emptyList())
    val ranking: StateFlow<List<Track>> = _ranking.asStateFlow()

    init {
        load(keep = false)
    }

    fun select(topic: HomeTopic) {
        if (_topic.value == topic) return
        _topic.value = topic
        load(keep = false)
    }

    fun refresh() = load(keep = true)

    private fun load(keep: Boolean) {
        val topic = _topic.value
        var engine: HomeFeed? = null
        feed.start(keep) {
            // Abos zuerst aktualisieren, sie kommen im Feed ganz oben
            if (engine == null && (keep || FeedRepository.isStale)) runCatching { FeedRepository.refresh() }
            (engine ?: HomeFeed(topic).also { engine = it }).next()
        }
        if (topic == HomeTopic.ALL) {
            viewModelScope.launch { runCatching { ShortsFeed(ShortsTopic.FOR_YOU).next() }.onSuccess { _shorts.value = it.take(14) } }
            viewModelScope.launch { runCatching { NicoSource.ranking("music_sound") }.onSuccess { _ranking.value = it.take(15) } }
        }
    }
}
