package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fsosuke.montevideohub.data.Favorites
import com.fsosuke.montevideohub.data.History
import com.fsosuke.montevideohub.data.NicoUser
import com.fsosuke.montevideohub.data.Playlists
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.ui.components.Artwork
import com.fsosuke.montevideohub.ui.components.Pill
import com.fsosuke.montevideohub.ui.components.SectionHeader
import com.fsosuke.montevideohub.ui.components.Thumb
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.components.TrackRow
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy800
import com.fsosuke.montevideohub.ui.theme.Snow

fun playlistName(p: com.fsosuke.montevideohub.data.Playlist) =
    if (p.id == Playlists.WATCH_LATER) label("あとで見る", "Watch later", "Später ansehen") else p.name

private fun countText(n: Int) = msg(if (n == 1) "1 video" else "$n videos", if (n == 1) "1 Video" else "$n Videos", "${n}本")

/** ライブラリ: Verlauf, いいね, Downloads und Mylists auf einen Blick. */
@Composable
fun LibraryScreen(actions: TrackActions, downloads: Int, downloading: Boolean, nicoUser: NicoUser?, contentPadding: PaddingValues) {
    val ui = LocalUi.current
    val history by History.items.collectAsStateWithLifecycle()
    val likes by Favorites.items.collectAsStateWithLifecycle()
    val playlists by Playlists.items.collectAsStateWithLifecycle()
    var create by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp), modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        item(key = "bar") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 4.dp)) {
                Text(label("ライブラリ", "Library", "Bibliothek"), fontSize = 21.sp, fontWeight = FontWeight.Black, color = Snow, modifier = Modifier.weight(1f))
                IconButton(onClick = { ui.open(Route.SettingsPage) }) { Icon(Icons.Rounded.Settings, msg("Settings", "Einstellungen", "設定"), tint = Snow) }
            }
        }
        if (nicoUser != null) item(key = "user") {
            Text(
                msg("Signed in to niconico as ${nicoUser.nickname}", "Bei niconico angemeldet als ${nicoUser.nickname}", "ニコニコ: ${nicoUser.nickname} さん"),
                fontSize = 13.sp, color = Mist, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp),
            )
        }
        item(key = "history_title") {
            SectionHeader(label("再生履歴", "History", "Verlauf"), onMore = if (history.isEmpty()) null else ({ ui.open(Route.HistoryPage) }))
        }
        item(key = "history") {
            if (history.isEmpty()) {
                Text(msg("Videos you watch show up here.", "Hier erscheinen die Videos, die du ansiehst.", "再生した動画がここに表示されます。"), fontSize = 13.sp, color = Mist, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            } else {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(history.take(20), key = { it.key }) { t -> SmallCard(t, actions) }
                }
            }
        }
        item(key = "gap") { Box(Modifier.height(12.dp)) }
        item(key = "likes") { LibraryEntry(Icons.Rounded.Favorite, label("いいね！した動画", "Liked videos", "Gefällt mir"), countText(likes.size)) { ui.open(Route.Likes) } }
        item(key = "downloads") {
            LibraryEntry(
                Icons.Rounded.Download, label("保存した動画", "Downloads", "Downloads"),
                if (downloading) msg("Downloading…", "Lädt gerade …", "ダウンロード中…") else countText(downloads),
            ) { ui.open(Route.Downloads) }
        }
        item(key = "lists_title") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SectionHeader(label("マイリスト", "Playlists", "Playlists")) }
                TextButton(onClick = { create = true }) {
                    Icon(Icons.Rounded.Add, null, tint = MontedioYellow, modifier = Modifier.size(20.dp))
                    Text(label("新規作成", "New", "Neu"), color = MontedioYellow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        items(playlists, key = { it.id }) { p ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { ui.open(Route.PlaylistPage(p.id)) }.padding(horizontal = 16.dp, vertical = 7.dp),
            ) {
                Artwork(p.tracks.firstOrNull()?.thumbnail, Modifier.size(width = 104.dp, height = 58.dp), RoundedCornerShape(8.dp))
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(playlistName(p), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Snow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(countText(p.tracks.size), fontSize = 12.sp, color = Mist)
                }
                Icon(if (p.id == Playlists.WATCH_LATER) Icons.Rounded.WatchLater else Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = Mist)
            }
        }
    }
    if (create) NameDialog(label("新しいマイリスト", "New playlist", "Neue Playlist"), "", onDismiss = { create = false }) { Playlists.create(it) }
}

@Composable
private fun SmallCard(track: Track, actions: TrackActions) {
    Column(Modifier.width(148.dp).clickable { actions.play(track) }) {
        Thumb(track, Modifier.size(width = 148.dp, height = 83.dp), showSource = true)
        Text(track.title, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = Snow, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
        Text(track.artist, fontSize = 11.sp, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LibraryEntry(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp)) {
        Icon(icon, null, tint = MontedioYellow, modifier = Modifier.size(25.dp))
        Column(Modifier.padding(start = 18.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Snow)
            Text(subtitle, fontSize = 12.sp, color = Mist)
        }
    }
}

/** Name eingeben (neue Playlist, umbenennen). */
@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Navy800,
        title = { Text(title, color = Snow, fontWeight = FontWeight.Black, fontSize = 18.sp) },
        text = {
            OutlinedTextField(
                name, { name = it }, singleLine = true, label = { Text(msg("Name", "Name", "名前")) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MontedioYellow, cursorColor = MontedioYellow, focusedLabelColor = MontedioYellow),
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onDone(name); onDismiss() }) {
                Text(msg("Save", "Speichern", "保存"), fontWeight = FontWeight.Bold, color = if (name.isNotBlank()) MontedioYellow else Mist)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(msg("Cancel", "Abbrechen", "キャンセル"), color = Snow) } },
    )
}

/** Einfache Liste mit „Alle abspielen“: いいね, Verlauf, Playlist. */
@Composable
fun TrackListPage(
    title: String,
    tracks: List<Track>,
    empty: String,
    actions: TrackActions,
    contentPadding: PaddingValues,
    onPlayAll: (List<Track>, Int, Boolean) -> Unit,
    barActions: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        PageBar(title, barActions)
        LazyColumn(contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp)) {
            if (tracks.isEmpty()) item {
                Text(empty, fontSize = 14.sp, lineHeight = 21.sp, color = Mist, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(36.dp))
            } else item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Pill(Icons.Rounded.PlayArrow, label("すべて再生", "Play all", "Alle abspielen"), active = true) { onPlayAll(tracks, 0, false) }
                    Pill(Icons.Rounded.Shuffle, label("シャッフル", "Shuffle", "Zufall")) { onPlayAll(tracks, 0, true) }
                }
            }
            // Antippen spielt ab hier die ganze Liste weiter
            itemsIndexed(tracks, key = { _, t -> t.key }) { i, t -> TrackRow(t, actions, onClick = { onPlayAll(tracks, i, false) }) }
        }
    }
}

@Composable
fun PlaylistPage(id: String, actions: TrackActions, contentPadding: PaddingValues, onPlayAll: (List<Track>, Int, Boolean) -> Unit) {
    val playlists by Playlists.items.collectAsStateWithLifecycle()
    val ui = LocalUi.current
    val playlist = playlists.firstOrNull { it.id == id } ?: return
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    TrackListPage(
        title = playlistName(playlist),
        tracks = playlist.tracks,
        empty = msg(
            "Nothing in here yet. Open the ⋮ menu on any video and choose “Save to playlist”.",
            "Hier ist noch nichts. Über ⋮ bei einem Video „In Playlist speichern“ wählen.",
            "まだ動画がありません。動画の「⋮」から「マイリストに追加」を選んでください。",
        ),
        actions = actions, contentPadding = contentPadding, onPlayAll = onPlayAll,
    ) {
        if (id != Playlists.WATCH_LATER) {
            IconButton(onClick = { rename = true }) { Icon(Icons.Rounded.Edit, msg("Rename", "Umbenennen", "名前を変更"), tint = Snow) }
            IconButton(onClick = { delete = true }) { Icon(Icons.Rounded.Delete, msg("Delete", "Löschen", "削除"), tint = Snow) }
        }
    }
    if (rename) NameDialog(msg("Rename playlist", "Playlist umbenennen", "マイリスト名を変更"), playlist.name, { rename = false }) { Playlists.rename(id, it) }
    if (delete) AlertDialog(
        onDismissRequest = { delete = false },
        containerColor = Navy800,
        title = { Text(msg("Delete “${playlist.name}”?", "„${playlist.name}“ löschen?", "「${playlist.name}」を削除しますか？"), color = Snow, fontSize = 18.sp, fontWeight = FontWeight.Black) },
        confirmButton = { TextButton(onClick = { delete = false; ui.back(); Playlists.delete(id) }) { Text(msg("Delete", "Löschen", "削除"), color = MontedioYellow, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { delete = false }) { Text(msg("Cancel", "Abbrechen", "キャンセル"), color = Snow) } },
    )
}
