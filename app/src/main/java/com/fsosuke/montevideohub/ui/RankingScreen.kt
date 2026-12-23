package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.ui.components.Chip
import com.fsosuke.montevideohub.ui.components.ListStatus
import com.fsosuke.montevideohub.ui.components.Pill
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.components.TrackRow
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Snow

/** ランキング: Genres, Zeiträume und beliebte Tags live von niconico. */
@Composable
fun RankingScreen(vm: RankingViewModel, actions: TrackActions, contentPadding: PaddingValues, onPlayAll: (List<Track>) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val items by vm.list.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    LoadMoreEffect(list, items, onLoadMore = vm.list::loadMore)
    LaunchedEffect(state.tab, state.term, state.tag) { list.scrollToItem(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 12.dp)) {
            Text(label("ランキング", "Ranking", "Ranking"), fontSize = 21.sp, fontWeight = FontWeight.Black, color = Snow, modifier = Modifier.weight(1f))
            Pill(Icons.Rounded.PlayArrow, label("連続再生", "Play all", "Alle abspielen")) { onPlayAll(items.items) }
        }
        ScrollableTabRow(
            selectedTabIndex = state.tab.ordinal,
            containerColor = Color.Transparent,
            contentColor = MontedioYellow,
            edgePadding = 8.dp,
            indicator = { p -> TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(p[state.tab.ordinal]), 3.dp, MontedioYellow) },
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) },
        ) {
            RankingTab.entries.forEach { t ->
                val on = t == state.tab
                Tab(selected = on, onClick = { vm.select(t) }, text = {
                    Text(t.text(), fontSize = 14.sp, maxLines = 1, fontWeight = if (on) FontWeight.Black else FontWeight.Normal, color = if (on) MontedioYellow else Mist)
                })
            }
        }
        PullToRefreshBox(isRefreshing = items.refreshing, onRefresh = vm::refresh, modifier = Modifier.weight(1f)) {
            LazyColumn(state = list, contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp), modifier = Modifier.fillMaxSize()) {
                if (state.tab.genre != null) {
                    item(key = "terms") {
                        LazyRow(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val terms = if (state.tag == null) RankingTerm.entries else RankingTerm.entries.filter { it in RankingViewModel.TAG_TERMS }
                            items(terms) { t -> Chip(t.text(), t == state.term, { vm.select(t) }) }
                        }
                    }
                    if (state.tags.isNotEmpty()) item(key = "tags") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.tags) { t -> Chip("#$t", t == state.tag, { vm.selectTag(t) }) }
                        }
                    }
                }
                itemsIndexed(items.items, key = { _, t -> t.key }) { i, t -> TrackRow(t, actions, rank = i + 1) }
                if (items.items.isEmpty() || items.loading || items.error != null) item(key = "status") {
                    ListStatus(
                        items.loading && !items.refreshing, items.error,
                        if (items.ended) msg("No ranking available here", "Hier gibt es kein Ranking", "ランキングがありません") else null, vm.list::loadMore,
                    )
                }
            }
        }
    }
}
