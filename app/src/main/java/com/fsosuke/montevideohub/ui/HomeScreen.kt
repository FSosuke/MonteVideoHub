package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fsosuke.montevideohub.data.HomeTopic
import com.fsosuke.montevideohub.ui.components.Chip
import com.fsosuke.montevideohub.ui.components.FeedCard
import com.fsosuke.montevideohub.ui.components.ListStatus
import com.fsosuke.montevideohub.ui.components.RankingShelf
import com.fsosuke.montevideohub.ui.components.SectionHeader
import com.fsosuke.montevideohub.ui.components.ShortsShelf
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

private fun topicLabel(t: HomeTopic) = when (t) {
    HomeTopic.ALL -> label("すべて", "All", "Alle")
    HomeTopic.MUSIC -> label("音楽", "Music", "Musik")
    HomeTopic.VOCALOID -> "VOCALOID"
    HomeTopic.UTATTEMITA -> "歌ってみた"
    HomeTopic.GAME -> label("ゲーム", "Gaming", "Games")
    HomeTopic.ANIME -> label("アニメ", "Anime", "Anime")
    HomeTopic.DANCE -> label("踊ってみた", "Dance", "Tanz")
    HomeTopic.YOUTUBE -> "YouTube"
    HomeTopic.NICONICO -> "ニコニコ"
}

/** Startseite: Bedienung wie YouTube (Chips, große Karten, endlos), dazwischen Shorts und niconico-Ranking. */
@Composable
fun HomeScreen(
    vm: HomeViewModel,
    list: LazyListState,
    actions: TrackActions,
    updateAvailable: Boolean,
    contentPadding: PaddingValues,
    onUpdate: () -> Unit,
    onMoreRanking: () -> Unit,
) {
    val state by vm.feed.state.collectAsStateWithLifecycle()
    val topic by vm.topic.collectAsStateWithLifecycle()
    val shorts by vm.shorts.collectAsStateWithLifecycle()
    val ranking by vm.ranking.collectAsStateWithLifecycle()
    val ui = LocalUi.current
    LoadMoreEffect(list, state, onLoadMore = vm.feed::loadMore)

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp)) {
            item(key = "bar") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 4.dp)) {
                    Logo(Modifier.weight(1f))
                    if (updateAvailable) {
                        IconButton(onClick = onUpdate) {
                            Icon(Icons.Rounded.SystemUpdate, msg("Update available", "Update verfügbar", "アップデートがあります"), tint = MontedioYellow)
                        }
                    }
                    IconButton(onClick = { ui.open(Route.Search()) }) { Icon(Icons.Rounded.Search, msg("Search", "Suche", "検索"), tint = Snow) }
                    IconButton(onClick = { ui.open(Route.SettingsPage) }) { Icon(Icons.Rounded.Settings, msg("Settings", "Einstellungen", "設定"), tint = Snow) }
                }
            }
            stickyHeader(key = "chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().background(Navy900.copy(alpha = 0.96f)),
                ) {
                    items(HomeTopic.entries) { t -> Chip(topicLabel(t), t == topic, { vm.select(t) }) }
                }
            }

            val all = topic == HomeTopic.ALL
            state.items.forEachIndexed { index, track ->
                if (all && index == 2 && shorts.isNotEmpty()) {
                    item(key = "shorts_title") { SectionHeader(label("ショート", "Shorts", "Shorts"), Icons.Rounded.Bolt) { actions.openShorts(shorts, 0) } }
                    item(key = "shorts") { ShortsShelf(shorts, actions) }
                }
                if (all && index == 5 && ranking.isNotEmpty()) {
                    item(key = "rank_title") { SectionHeader(label("ニコニコ 音楽ランキング", "niconico music ranking", "niconico Musik-Ranking"), Icons.Rounded.BarChart, onMoreRanking) }
                    item(key = "rank") { RankingShelf(ranking, actions) }
                }
                item(key = track.key) { FeedCard(track, actions) }
            }
            if (state.items.isEmpty() || state.loading || state.error != null) item(key = "status") {
                ListStatus(
                    loading = state.loading && !state.refreshing,
                    error = state.error,
                    empty = if (state.ended) msg("Nothing here yet", "Hier ist noch nichts", "まだ何もありません") else null,
                    onRetry = vm.feed::loadMore,
                )
            }
        }
    }
}

@Composable
fun Logo(modifier: Modifier = Modifier) {
    Box(modifier) {
        Text(
            buildAnnotatedString {
                append("Monte")
                withStyle(SpanStyle(color = MontedioYellow)) { append("Video") }
                append("Hub")
            },
            fontSize = 21.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, letterSpacing = (-0.4).sp, color = Snow,
        )
    }
}
