package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.PersonAddAlt
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fsosuke.montevideohub.data.DownloadFormat
import com.fsosuke.montevideohub.data.Favorites
import com.fsosuke.montevideohub.data.History
import com.fsosuke.montevideohub.data.Playlists
import com.fsosuke.montevideohub.data.SubscriptionStore
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.ui.components.Thumb
import com.fsosuke.montevideohub.ui.player.AppSheet
import com.fsosuke.montevideohub.ui.player.SheetGap
import com.fsosuke.montevideohub.ui.player.SheetRow
import com.fsosuke.montevideohub.ui.player.shareTrack
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

/** Das ⋮-Menü – überall dasselbe. */
@Composable
fun TrackMenuSheet(track: Track, vm: PlayerViewModel, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val context = LocalContext.current
    val likes by Favorites.items.collectAsStateWithLifecycle()
    val subs by SubscriptionStore.items.collectAsStateWithLifecycle()
    val history by History.items.collectAsStateWithLifecycle()
    val liked = likes.any { it.key == track.key }
    fun act(block: () -> Unit): () -> Unit = { onDismiss(); block() }

    AppSheet(null, onDismiss) {
        Row(Modifier.padding(horizontal = 20.dp).padding(bottom = 10.dp)) {
            Thumb(track, Modifier.width(104.dp).aspectRatio(16f / 9f))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(track.title, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold, color = Snow, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(track.artist, fontSize = 12.sp, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!track.isShort) {
            SheetRow(Icons.Rounded.SkipNext, label("次に再生", "Play next", "Als Nächstes spielen"), act { vm.playNext(track) })
            SheetRow(Icons.AutoMirrored.Rounded.QueueMusic, label("キューに追加", "Add to queue", "Zur Warteschlange"), act { vm.enqueue(track) })
        }
        SheetRow(Icons.Rounded.WatchLater, label("あとで見る", "Watch later", "Später ansehen"), act { Playlists.toggle(Playlists.WATCH_LATER, track) })
        SheetRow(Icons.Rounded.LibraryAdd, label("マイリストに追加", "Save to playlist", "In Playlist speichern"), act { ui.pickPlaylist(track) })
        SheetRow(
            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            if (liked) label("いいね！を取り消す", "Remove like", "„Gefällt mir“ entfernen") else label("いいね！", "Like", "Gefällt mir"),
            act { vm.toggleFavorite(track) },
        )
        SheetRow(Icons.Rounded.Download, label("保存", "Download", "Laden"), act { ui.pickDownload(track) })
        SheetRow(Icons.Rounded.Share, label("共有", "Share", "Teilen"), act { shareTrack(context, track) })
        track.toChannel()?.let { ch ->
            SheetRow(Icons.Rounded.AccountCircle, label("チャンネルへ", "Go to channel", "Zum Kanal"), act { ui.open(Route.Channel(ch)) })
            val following = subs.any { it.key == ch.key }
            SheetRow(
                if (following) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAddAlt,
                if (following) label("フォローを解除", "Unfollow", "Abo beenden") else label("フォローする", "Follow", "Abonnieren"),
                act { ui.toggleFollow(track) },
            )
        }
        if (history.any { it.key == track.key }) {
            SheetRow(Icons.Rounded.Delete, label("履歴から削除", "Remove from history", "Aus dem Verlauf entfernen"), act { History.remove(track) })
        }
        SheetGap()
    }
}

/** In Playlists ein- und austragen. */
@Composable
fun PlaylistPickerSheet(track: Track, onDismiss: () -> Unit) {
    val playlists by Playlists.items.collectAsStateWithLifecycle()
    var create by remember { mutableStateOf(false) }
    AppSheet(label("マイリストに追加", "Save to playlist", "In Playlist speichern"), onDismiss) {
        LazyColumn(Modifier.heightIn(max = 380.dp)) {
            items(playlists, key = { it.id }) { p ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { Playlists.toggle(p.id, track) }.padding(horizontal = 10.dp),
                ) {
                    Checkbox(
                        checked = p.tracks.any { it.key == track.key }, onCheckedChange = { Playlists.toggle(p.id, track) },
                        colors = CheckboxDefaults.colors(checkedColor = MontedioYellow, checkmarkColor = Navy900),
                    )
                    Text(playlistName(p), fontSize = 15.sp, color = Snow, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
        SheetRow(Icons.Rounded.Add, label("新しいマイリスト", "New playlist", "Neue Playlist")) { create = true }
        SheetGap()
    }
    if (create) NameDialog(label("新しいマイリスト", "New playlist", "Neue Playlist"), "", { create = false }) { Playlists.create(it, track) }
}

@Composable
fun DownloadPickerSheet(onDismiss: () -> Unit, onPick: (DownloadFormat) -> Unit) {
    AppSheet(label("保存", "Download", "Laden"), onDismiss) {
        SheetRow(Icons.Rounded.Headphones, msg("Audio (.m4a)", "Audio (.m4a)", "音声 (.m4a)")) { onDismiss(); onPick(DownloadFormat.AUDIO) }
        SheetRow(Icons.Rounded.Videocam, msg("Video (.mp4)", "Video (.mp4)", "動画 (.mp4)")) { onDismiss(); onPick(DownloadFormat.VIDEO) }
        SheetGap()
    }
}
