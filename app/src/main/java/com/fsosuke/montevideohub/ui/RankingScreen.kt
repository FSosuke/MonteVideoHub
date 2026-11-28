package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fsosuke.montevideohub.ui.components.RankRow
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Navy950
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A: Ranking wie bei niconico – Genre-Reiter, Zeitraum, große Platzierungen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankingScreen(
    state: RankingUiState,
    resolving: Set<String>,
    contentPadding: PaddingValues,
    actions: TrackActions,
    onTab: (RankingTab) -> Unit,
    onTerm: (RankingTerm) -> Unit,
    onRefresh: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)) {
            Text("ランキング", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White)
            if (state.updatedAt > 0) {
                Text(
                    SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.JAPAN).format(Date(state.updatedAt)) + " 更新",
                    fontSize = 12.sp,
                    color = Mist,
                    modifier = Modifier.padding(start = 8.dp, bottom = 3.dp),
                )
            }
        }

        ScrollableTabRow(
            selectedTabIndex = state.tab.ordinal,
            containerColor = Color.Transparent,
            contentColor = MontedioYellow,
            edgePadding = 12.dp,
            indicator = { positions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(positions[state.tab.ordinal]),
                    height = 3.dp,
                    color = MontedioYellow,
                )
            },
            divider = { HorizontalDivider(color = MaterialTheme.colorScheme.outline) },
        ) {
            RankingTab.entries.forEach { tab ->
                val selected = tab == state.tab
                Tab(
                    selected = selected,
                    onClick = { onTab(tab) },
                    text = {
                        Text(
                            tab.label,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MontedioYellow else Mist,
                        )
                    },
                )
            }
        }

        if (state.tab != RankingTab.YOUTUBE) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                RankingTerm.entries.forEach { term ->
                    val selected = term == state.term
                    Surface(
                        onClick = { onTerm(term) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MontedioYellow else Color.Transparent,
                        modifier = Modifier
                            .height(32.dp)
                            .then(if (selected) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                term.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) Navy900 else Mist,
                            )
                        }
                    }
                }
            }
        } else {
            Text(
                "YouTube 急上昇（音楽）",
                fontSize = 12.sp,
                color = Mist,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }

        PullToRefreshBox(
            isRefreshing = state.loading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                state.error?.let { err ->
                    item {
                        Text(
                            "読み込めませんでした: $err",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                itemsIndexed(state.items, key = { _, t -> t.key }) { index, track ->
                    RankRow(track, index + 1, track.key in resolving, actions)
                    HorizontalDivider(color = Navy950.copy(alpha = 0.6f), modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}
