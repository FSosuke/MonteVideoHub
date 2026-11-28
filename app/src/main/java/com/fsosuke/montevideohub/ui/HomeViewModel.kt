package com.fsosuke.montevideohub.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fsosuke.montevideohub.data.FeedRepository
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.YouTubeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeSection(val tracks: List<Track> = emptyList(), val error: String? = null)

data class HomeUiState(
    val loading: Boolean = false,
    val music: HomeSection = HomeSection(),
    val youtube: HomeSection = HomeSection(),
    val all: HomeSection = HomeSection(),
)

class HomeViewModel : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            launch { FeedRepository.refresh() }
            val music = async { section { NicoSource.ranking("music_sound") } }
            val youtube = async { section { YouTubeSource.home().second } }
            val all = async { section { NicoSource.ranking("all") } }
            _state.update { HomeUiState(false, music.await(), youtube.await(), all.await()) }
        }
    }

    private suspend fun section(load: suspend () -> List<Track>): HomeSection =
        runCatching { load() }.fold(
            { HomeSection(it.distinctBy { t -> t.key }) },
            { HomeSection(error = it.message ?: it.javaClass.simpleName) },
        )
}
