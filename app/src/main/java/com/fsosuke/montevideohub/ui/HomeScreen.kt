package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.ui.components.GridCard
import com.fsosuke.montevideohub.ui.components.RowCard
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy800
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

/** Schnellwahl-Chips der Startseite – führen zu Folge-Seiten wie bei niconico. */
enum class HomeChip(val label: String) { RECOMMENDED("おすすめ"), FOLLOWING("フォロー中"), VOCALOID("VOCALOID"), UTATTEMITA("歌ってみた"), YOUTUBE("YouTube") }

/** B: Startseite im Stil der niconico-Startseite. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    history: List<Track>,
    feed: List<Track>,
    resolving: Set<String>,
    contentPadding: PaddingValues,
    actions: TrackActions,
    onRefresh: () -> Unit,
    onSearchClick: () -> Unit,
    onChip: (HomeChip) -> Unit,
    onMoreFollowing: () -> Unit,
    onMoreRanking: (RankingTab) -> Unit,
    header: @Composable () -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = state.loading,
        onRefresh = onRefresh,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { header() }
            item {
                Surface(
                    onClick = onSearchClick,
                    shape = RoundedCornerShape(20.dp),
                    color = Navy800,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(42.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Icon(Icons.Rounded.Search, null, tint = Mist, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("キーワード・タグで検索", fontSize = 13.sp, color = Mist)
                    }
                }
            }
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    HomeChip.entries.forEach { chip ->
                        val selected = chip == HomeChip.RECOMMENDED
                        Surface(
                            onClick = { onChip(chip) },
                            shape = RoundedCornerShape(15.dp),
                            color = if (selected) MontedioYellow else Color.Transparent,
                            border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.height(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    chip.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) Navy900 else Snow,
                                )
                            }
                        }
                    }
                }
            }

            if (feed.isNotEmpty()) {
                item { SectionHeader("フォロー中の新着", onMoreFollowing) }
                item { TrackRowStrip(feed.take(15), resolving, actions, "f") }
            }
            if (history.isNotEmpty()) {
                item { SectionHeader("最近再生した動画", null) }
                item { TrackRowStrip(history.take(15), resolving, actions, "h") }
            }

            gridSection("音楽・サウンド ランキング", state.music, resolving, actions, ranked = true) { onMoreRanking(RankingTab.MUSIC) }
            gridSection("YouTube 急上昇", state.youtube, resolving, actions, ranked = true) { onMoreRanking(RankingTab.YOUTUBE) }
            gridSection("総合 ランキング", state.all, resolving, actions, ranked = true) { onMoreRanking(RankingTab.ALL) }
        }
    }
}

private fun LazyListScope.gridSection(
    title: String,
    section: HomeSection,
    resolving: Set<String>,
    actions: TrackActions,
    ranked: Boolean,
    onMore: () -> Unit,
) {
    if (section.tracks.isEmpty() && section.error == null) return
    item(key = "t_$title") { SectionHeader(title, onMore) }
    section.error?.let {
        item(key = "e_$title") {
            Text(
                "読み込めませんでした: $it",
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
    val rows = section.tracks.take(6).chunked(2)
    rows.forEachIndexed { rowIndex, pair ->
        item(key = "g_${title}_$rowIndex") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
            ) {
                pair.forEachIndexed { i, track ->
                    GridCard(
                        track = track,
                        rank = if (ranked) rowIndex * 2 + i + 1 else null,
                        resolving = track.key in resolving,
                        actions = actions,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, onMore: (() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 4.dp),
    ) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Black, color = Snow, modifier = Modifier.weight(1f))
        if (onMore != null) {
            TextButton(onClick = onMore) { Text("もっと見る", fontSize = 12.sp, color = MontedioYellow) }
        }
    }
}

@Composable
private fun TrackRowStrip(tracks: List<Track>, resolving: Set<String>, actions: TrackActions, prefix: String) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(bottom = 8.dp),
    ) {
        items(tracks, key = { prefix + it.key }) { track ->
            RowCard(track, track.key in resolving, actions)
        }
    }
}

