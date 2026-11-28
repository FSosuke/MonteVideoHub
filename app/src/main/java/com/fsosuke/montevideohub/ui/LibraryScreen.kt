package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.ui.components.RowCardCompact
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

enum class LibraryTab(val label: String) { DOWNLOADS("ダウンロード"), LIKES("いいね"), HISTORY("履歴") }

/** ライブラリ: Downloads, „いいね“ und Verlauf an einem Ort; Einstellungen über das Zahnrad. */
@Composable
fun LibraryScreen(
    favorites: List<Track>,
    history: List<Track>,
    contentPadding: PaddingValues,
    actions: TrackActions,
    onSettings: () -> Unit,
    downloads: @Composable () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(LibraryTab.DOWNLOADS) }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp)) {
            Text("ライブラリ", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Snow, modifier = Modifier.weight(1f))
            IconButton(onClick = onSettings) { Icon(Icons.Rounded.Settings, "設定", tint = Snow) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            LibraryTab.entries.forEach { t ->
                val selected = t == tab
                Surface(
                    onClick = { tab = t },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) MontedioYellow else Color.Transparent,
                    border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.height(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(t.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = if (selected) Navy900 else Snow)
                    }
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                LibraryTab.DOWNLOADS -> downloads()
                LibraryTab.LIKES -> TrackList(favorites, "まだ「いいね」した動画はありません。再生画面の「いいね！」で追加できます。", contentPadding, actions)
                LibraryTab.HISTORY -> TrackList(history, "まだ再生履歴はありません。", contentPadding, actions)
            }
        }
    }
}

@Composable
private fun TrackList(tracks: List<Track>, empty: String, contentPadding: PaddingValues, actions: TrackActions) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (tracks.isEmpty()) item { Text(empty, fontSize = 13.sp, color = Mist, modifier = Modifier.padding(top = 16.dp)) }
        items(tracks, key = { it.key }) { RowCardCompact(it, actions) }
    }
}
