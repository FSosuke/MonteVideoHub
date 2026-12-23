package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.fsosuke.montevideohub.data.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PagedState(
    val items: List<Track> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val ended: Boolean = false,
)

/** Gemeinsame Logik für endlose Listen: laden, anhängen, Fehler, neu laden. */
class PagedList(private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(PagedState())
    val state: StateFlow<PagedState> = _state.asStateFlow()
    private var source: (suspend () -> List<Track>)? = null
    private var job: Job? = null

    /** Neue Quelle; [keep] = alte Einträge bis zum ersten Ergebnis stehen lassen (Pull-to-Refresh). */
    fun start(keep: Boolean = false, load: suspend () -> List<Track>) {
        job?.cancel()
        source = load
        _state.value = if (keep) _state.value.copy(refreshing = true, loading = false, error = null, ended = false) else PagedState()
        loadMore()
    }

    fun loadMore() {
        val load = source ?: return
        val s = _state.value
        if (s.loading || s.ended) return
        job = scope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val more = load()
                _state.update { st ->
                    val base = if (st.refreshing) emptyList() else st.items
                    val known = base.mapTo(HashSet()) { it.key }
                    st.copy(items = base + more.filter { known.add(it.key) }, loading = false, refreshing = false, ended = more.isEmpty())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, refreshing = false, error = e.message ?: e.javaClass.simpleName) }
            }
        }
    }
}

/** Lädt nach, sobald man sich dem Listenende nähert. */
@Composable
fun LoadMoreEffect(list: LazyListState, state: PagedState, ahead: Int = 6, onLoadMore: () -> Unit) {
    val load by rememberUpdatedState(onLoadMore)
    LaunchedEffect(list, state.items.size, state.error) {
        if (state.error != null) return@LaunchedEffect
        snapshotFlow {
            val info = list.layoutInfo
            info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - ahead
        }.distinctUntilChanged().collect { if (it) load() }
    }
}
