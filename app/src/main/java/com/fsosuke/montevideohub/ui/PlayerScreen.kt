package com.fsosuke.montevideohub.ui

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.fsosuke.montevideohub.data.Favorites
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.SubscriptionStore
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.playback.PlayerUiState
import com.fsosuke.montevideohub.playback.toTrack
import com.fsosuke.montevideohub.ui.components.Artwork
import com.fsosuke.montevideohub.ui.components.DanmakuOverlay
import com.fsosuke.montevideohub.ui.components.DownloadMenuItems
import com.fsosuke.montevideohub.ui.components.RowCardCompact
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.components.VideoSurface
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy800
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

private enum class WatchTab(val label: String) { RELATED("関連動画"), COMMENTS("コメント"), QUEUE("キュー") }

/** C: Wiedergabeseite im Stil von niconico – Video mit Kommentaren, Tags, Aktionen, ähnliche Videos. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    player: Player?,
    details: DetailsState,
    vm: PlayerViewModel,
    showVideo: Boolean,
    commentsOn: Boolean,
    onToggleComments: () -> Unit,
    onFullscreen: () -> Unit,
    onTag: (String) -> Unit,
    actions: TrackActions,
    onClose: () -> Unit,
) {
    val current = state.current ?: return
    val track = current.toTrack()
    val info = details.details.takeIf { details.key == track?.key }
    val isNico = current.source == Source.NICONICO
    val showsVideo = state.videoMode && state.hasVideo
    var tab by rememberSaveable { mutableStateOf(WatchTab.RELATED) }
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .background(Navy900)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ── Video bzw. Cover mit fliegenden Kommentaren ─────────────────────
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
        ) {
            if (showsVideo && showVideo) {
                VideoSurface(player = player, keepScreenOn = state.isPlaying, modifier = Modifier.fillMaxSize())
            } else if (current.artwork != null) {
                AsyncImage(
                    model = current.artwork,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (isNico && commentsOn && info != null) {
                DanmakuOverlay(info.danmaku, state.positionMs, state.isPlaying)
            }
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart)) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Schließen", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
            ) {
                if (isNico && info != null && info.danmaku.isNotEmpty()) {
                    Surface(
                        onClick = onToggleComments,
                        shape = RoundedCornerShape(13.dp),
                        color = if (commentsOn) MontedioYellow else Color.Black.copy(alpha = 0.5f),
                        border = if (commentsOn) null else androidx.compose.foundation.BorderStroke(1.dp, Color.White),
                        modifier = Modifier.height(26.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                            Text("コメ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (commentsOn) Navy900 else Color.White)
                        }
                    }
                }
                if (showsVideo) {
                    IconButton(onClick = onFullscreen) { Icon(Icons.Rounded.Fullscreen, "全画面", tint = Color.White) }
                }
            }
            if (!state.videoMode) {
                Text(
                    "音声のみ",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Navy900,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .background(MontedioYellow, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        SeekBar(state, onSeek = vm::seekTo)
        Controls(state, vm)

        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            // Titel + Zahlen
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(current.title, fontSize = 16.sp, fontWeight = FontWeight.Black, lineHeight = 22.sp, color = Snow)
                    val stats = listOfNotNull(
                        info?.uploadedAt?.takeIf { it > 0 }?.let { formatAgeJa(it) + " 投稿" },
                        info?.views?.takeIf { it >= 0 }?.let { "再生 " + formatCount(it) },
                        info?.comments?.takeIf { it >= 0 }?.let { "コメ " + formatCount(it) },
                        info?.mylists?.takeIf { it >= 0 }?.let { "マイリス " + formatCount(it) },
                        info?.likes?.takeIf { it >= 0 }?.let { "いいね " + formatCount(it) },
                    )
                    if (stats.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            stats.forEach { Text(it, fontSize = 11.sp, color = Mist) }
                        }
                    } else if (details.loading) {
                        Text("読み込み中…", fontSize = 11.sp, color = Mist)
                    }
                    if (!info?.tags.isNullOrEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            info!!.tags.forEach { tag ->
                                Text(
                                    tag,
                                    fontSize = 11.sp,
                                    color = Snow,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Navy800)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                                        .clickable { onTag(tag) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Aktionen
            if (track != null) item {
                val favorites by Favorites.items.collectAsState()
                val liked = favorites.any { it.key == track.key }
                var downloadMenu by remember { mutableStateOf(false) }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    ActionButton(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "いいね！", liked, Modifier.weight(1f)) {
                        vm.toggleFavorite(track)
                    }
                    Box(Modifier.weight(1f)) {
                        ActionButton(Icons.Rounded.Download, "保存", false, Modifier.fillMaxWidth()) { downloadMenu = true }
                        DropdownMenu(expanded = downloadMenu, onDismissRequest = { downloadMenu = false }) {
                            DownloadMenuItems(onDownload = { downloadMenu = false; actions.download(track, it) })
                        }
                    }
                    ActionButton(
                        if (state.videoMode) Icons.Rounded.Videocam else Icons.Rounded.Headphones,
                        if (state.videoMode) "動画" else "音声のみ",
                        !state.videoMode,
                        Modifier.weight(1f),
                    ) { vm.setVideoMode(!state.videoMode) }
                    ActionButton(Icons.Rounded.Share, "共有", false, Modifier.weight(1f)) {
                        val url = if (track.source == Source.YOUTUBE) "https://youtu.be/${track.id}" else "https://nico.ms/${track.id}"
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${current.title}\n$url"),
                                null,
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }

            // Uploader + Folgen
            item {
                val subs by SubscriptionStore.items.collectAsState()
                val subscribed = track?.channelId != null && subs.any { it.source == track.source && it.id == track.channelId }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    ChannelAvatar(
                        info?.ownerName ?: current.artist,
                        info?.ownerAvatar ?: current.channelAvatar,
                        Modifier.size(36.dp),
                    )
                    Text(
                        info?.ownerName ?: current.artist,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Snow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp),
                    )
                    if (track?.channelId != null) {
                        Surface(
                            onClick = { actions.toggleSubscribe(track) },
                            shape = RoundedCornerShape(16.dp),
                            color = if (subscribed) Color.Transparent else MontedioYellow,
                            border = if (subscribed) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                            modifier = Modifier.height(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(
                                    if (subscribed) "フォロー中" else "フォローする",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (subscribed) Snow else Navy900,
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            // Reiter
            item {
                Row(Modifier.padding(horizontal = 8.dp)) {
                    WatchTab.entries.forEach { t ->
                        val selected = t == tab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { tab = t }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                        ) {
                            Text(
                                t.label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MontedioYellow else Mist,
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier
                                    .width(28.dp)
                                    .height(3.dp)
                                    .background(if (selected) MontedioYellow else Color.Transparent)
                            )
                        }
                    }
                }
            }

            when (tab) {
                WatchTab.RELATED -> {
                    val related = info?.related.orEmpty()
                    if (related.isEmpty()) item { Hint(if (details.loading) "読み込み中…" else "関連動画はありません") }
                    items(related.take(30), key = { "r_" + it.key }) { t ->
                        RowCardCompact(t, actions, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    }
                }

                WatchTab.COMMENTS -> {
                    val comments = info?.danmaku.orEmpty()
                    if (!isNico) item { Hint("コメントはニコニコ動画のみ表示できます") }
                    else if (comments.isEmpty()) item { Hint(if (details.loading) "読み込み中…" else "コメントはありません") }
                    items(comments.take(400)) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.seekTo(c.vposMs) }
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Text(formatMs(c.vposMs), fontSize = 11.sp, color = MontedioYellow, modifier = Modifier.width(48.dp))
                            Text(c.body, fontSize = 13.sp, color = Snow)
                        }
                    }
                }

                WatchTab.QUEUE -> {
                    itemsIndexed(state.queue) { index, entry ->
                        val isCurrent = index == state.currentIndex
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.skipTo(index) }
                                .background(if (isCurrent) Navy800 else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                        ) {
                            Artwork(entry.artwork, Modifier.size(width = 72.dp, height = 40.dp), RoundedCornerShape(6.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(
                                    entry.title,
                                    color = if (isCurrent) MontedioYellow else Snow,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(entry.artist, fontSize = 11.sp, color = Mist, maxLines = 1)
                            }
                            if (!isCurrent) {
                                IconButton(onClick = { vm.remove(index) }) {
                                    Icon(Icons.Rounded.Close, "Entfernen", tint = Mist)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, fontSize = 12.sp, color = Mist, modifier = Modifier.padding(16.dp))
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) MontedioYellow else Navy800,
        contentColor = if (active) Navy900 else Snow,
        modifier = modifier.height(54.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Text(label, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

@Composable
private fun SeekBar(state: PlayerUiState, onSeek: (Long) -> Unit) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs
    val progress = if (duration > 0) (state.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Column(Modifier.padding(horizontal = 12.dp)) {
        Slider(
            value = dragging ?: progress,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { if (duration > 0) onSeek((it * duration).toLong()) }
                dragging = null
            },
            colors = SliderDefaults.colors(
                thumbColor = MontedioYellow,
                activeTrackColor = MontedioYellow,
                inactiveTrackColor = Snow.copy(alpha = 0.2f),
            ),
        )
        Row(Modifier.fillMaxWidth()) {
            val shown = dragging?.let { (it * duration).toLong() } ?: state.positionMs
            Text(formatMs(shown), fontSize = 12.sp, color = Snow.copy(alpha = 0.7f))
            Spacer(Modifier.weight(1f))
            Text(formatMs(duration), fontSize = 12.sp, color = Snow.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun Controls(state: PlayerUiState, vm: PlayerViewModel) {
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        IconButton(onClick = vm::toggleShuffle) {
            Icon(
                Icons.Rounded.Shuffle, "Zufall",
                tint = if (state.shuffle) MontedioYellow else Snow.copy(alpha = 0.6f),
            )
        }
        IconButton(onClick = vm::previous) {
            Icon(Icons.Rounded.SkipPrevious, "Zurück", Modifier.size(36.dp))
        }
        Surface(
            onClick = vm::togglePlayPause,
            shape = CircleShape,
            color = MontedioYellow,
            contentColor = Navy900,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    state.isBuffering -> CircularProgressIndicator(
                        color = Navy900,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp),
                    )
                    state.isPlaying -> Icon(Icons.Rounded.Pause, "Pause", Modifier.size(40.dp))
                    else -> Icon(Icons.Rounded.PlayArrow, "Abspielen", Modifier.size(40.dp))
                }
            }
        }
        IconButton(onClick = vm::next) {
            Icon(Icons.Rounded.SkipNext, "Weiter", Modifier.size(36.dp))
        }
        IconButton(onClick = vm::cycleRepeat) {
            Icon(
                if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                "Wiederholen",
                tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) MontedioYellow else Snow.copy(alpha = 0.6f),
            )
        }
    }
}

