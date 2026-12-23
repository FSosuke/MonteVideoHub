package com.fsosuke.montevideohub.ui.player

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fsosuke.montevideohub.data.AppSettings
import com.fsosuke.montevideohub.data.Favorites
import com.fsosuke.montevideohub.data.NicoComment
import com.fsosuke.montevideohub.data.Settings
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.SubscriptionStore
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.VideoDetails
import com.fsosuke.montevideohub.playback.PlayerUiState
import com.fsosuke.montevideohub.playback.toTrack
import com.fsosuke.montevideohub.ui.DetailsState
import com.fsosuke.montevideohub.ui.LocalUi
import com.fsosuke.montevideohub.ui.PlayerViewModel
import com.fsosuke.montevideohub.ui.components.ChannelAvatar
import com.fsosuke.montevideohub.ui.components.FeedCard
import com.fsosuke.montevideohub.ui.components.FollowButton
import com.fsosuke.montevideohub.ui.components.ListStatus
import com.fsosuke.montevideohub.ui.components.Pill
import com.fsosuke.montevideohub.ui.components.SourceBadge
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.formatAge
import com.fsosuke.montevideohub.ui.formatCount
import com.fsosuke.montevideohub.ui.formatMs
import com.fsosuke.montevideohub.ui.formatViews
import com.fsosuke.montevideohub.ui.label
import com.fsosuke.montevideohub.ui.metaLine
import com.fsosuke.montevideohub.ui.msg
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy700
import com.fsosuke.montevideohub.ui.theme.Navy800
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

fun shareTrack(context: Context, track: Track) {
    val url = when {
        track.source == Source.NICONICO -> "https://nico.ms/${track.id}"
        track.isShort -> "https://youtube.com/shorts/${track.id}"
        else -> "https://youtu.be/${track.id}"
    }
    context.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${track.title}\n$url"), null,
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

/** Alles unter dem Video: Aufbau wie bei YouTube, Tags und Kommentar-Ticker von niconico. */
@Composable
fun WatchBody(
    state: PlayerUiState,
    details: DetailsState,
    opening: Track?,
    vm: PlayerViewModel,
    settings: AppSettings,
    actions: TrackActions,
    onTag: (String) -> Unit,
    onPlayerSettings: () -> Unit,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val entry = state.current
    val track = opening ?: entry?.toTrack()
    val info = details.details.takeIf { opening == null && details.key == entry?.mediaId }
    val loading = opening != null || details.loading
    val title = opening?.title ?: entry?.title.orEmpty()
    var sheet by remember { mutableStateOf<WatchSheet?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(track?.key) { listState.scrollToItem(0) }

    LazyColumn(state = listState, contentPadding = PaddingValues(bottom = bottomInset + 16.dp), modifier = modifier) {
        item(key = "title") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { sheet = WatchSheet.DESCRIPTION }
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)
            ) {
                Text(title, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Black, color = Snow, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 5.dp)) {
                    SourceBadge(track?.source)
                    Text(
                        metaLine(
                            formatViews(info?.views ?: opening?.views ?: -1),
                            info?.comments?.takeIf { it >= 0 }?.let { label("コメ ${formatCount(it)}", "${formatCount(it)} comments", "${formatCount(it)} Kommentare") }.orEmpty(),
                            formatAge(info?.uploadedAt ?: opening?.uploadedAt ?: -1),
                        ),
                        fontSize = 12.sp, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp),
                    )
                    Text(
                        " " + msg("…more", "…mehr", "…もっと見る"),
                        fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Snow, maxLines = 1,
                    )
                }
            }
        }

        if (!info?.tags.isNullOrEmpty()) item(key = "tags") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(info!!.tags) { TagChip(it) { onTag(it) } }
            }
        }

        if (track != null) {
            item(key = "channel") { ChannelRow(track, info, actions) }
            item(key = "actions") { ActionRow(track, info, state, vm, onPlayerSettings) { sheet = WatchSheet.QUEUE } }
        }

        if (track?.source == Source.NICONICO && opening == null) item(key = "comments") {
            CommentTeaser(info, loading, vm) { sheet = WatchSheet.COMMENTS }
        }

        item(key = "upnext") { UpNextRow(state, vm, settings) { sheet = WatchSheet.QUEUE } }

        val related = info?.related.orEmpty().filter { !it.isShort }
        items(related, key = { "r_" + it.key }) { FeedCard(it, actions) }
        if (related.isEmpty() && (loading || track?.source != null)) item(key = "status") {
            ListStatus(
                loading = loading,
                error = details.error.takeIf { !loading },
                empty = msg("No related videos", "Keine ähnlichen Videos", "関連動画はありません"),
                onRetry = { track?.let(vm::play) },
            )
        }
    }

    when (sheet) {
        WatchSheet.DESCRIPTION -> DescriptionSheet(title, info, track, onTag = { sheet = null; onTag(it) }) { sheet = null }
        WatchSheet.COMMENTS -> CommentsSheet(info?.danmaku.orEmpty(), info?.comments ?: -1, vm, settings) { sheet = null }
        WatchSheet.QUEUE -> QueueSheet(state, vm, settings) { sheet = null }
        null -> Unit
    }
}

private enum class WatchSheet { DESCRIPTION, COMMENTS, QUEUE }

@Composable
fun TagChip(tag: String, onClick: () -> Unit) {
    Text(
        "#$tag",
        fontSize = 12.sp, lineHeight = 16.sp, color = MontedioYellow, maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Navy800)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

@Composable
private fun ChannelRow(track: Track, info: VideoDetails?, actions: TrackActions) {
    val subs by SubscriptionStore.items.collectAsStateWithLifecycle()
    val ui = LocalUi.current
    val id = info?.ownerId ?: track.channelId
    val full = track.copy(
        artist = info?.ownerName ?: track.artist,
        channelId = id,
        channelAvatar = info?.ownerAvatar ?: track.channelAvatar,
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = id != null) { actions.openChannel(full) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        ChannelAvatar(full.artist, full.channelAvatar, Modifier.size(38.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(full.artist, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Snow, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if ((info?.followers ?: -1) > 0) {
                Text(
                    label("フォロワー ${formatCount(info!!.followers)}", "${formatCount(info.followers)} followers", "${formatCount(info.followers)} Abonnenten"),
                    fontSize = 11.sp, color = Mist,
                )
            }
        }
        if (id != null) {
            FollowButton(subs.any { it.source == track.source && it.id == id }, onClick = { ui.toggleFollow(full) })
        }
    }
}

@Composable
private fun ActionRow(
    track: Track,
    info: VideoDetails?,
    state: PlayerUiState,
    vm: PlayerViewModel,
    onPlayerSettings: () -> Unit,
    onQueue: () -> Unit,
) {
    val favorites by Favorites.items.collectAsStateWithLifecycle()
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    val liked = favorites.any { it.key == track.key }
    val context = LocalContext.current
    val ui = LocalUi.current
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Pill(
                if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                info?.likes?.takeIf { it >= 0 }?.let(::formatCount) ?: label("いいね！", "Like", "Gefällt mir"),
                active = liked,
            ) { vm.toggleFavorite(track) }
        }
        item { Pill(Icons.Rounded.LibraryAdd, label("マイリスト", "Save to list", "Merken")) { ui.pickPlaylist(track) } }
        item { Pill(Icons.Rounded.Headphones, label("音声のみ", "Audio only", "Nur Ton"), active = !state.videoMode) { vm.setVideoMode(!state.videoMode) } }
        item { Pill(Icons.Rounded.Download, label("保存", "Download", "Laden")) { ui.pickDownload(track) } }
        item { Pill(Icons.Rounded.Share, label("共有", "Share", "Teilen")) { shareTrack(context, track) } }
        item { Pill(Icons.AutoMirrored.Rounded.QueueMusic, label("キュー", "Queue", "Warteschlange"), onClick = onQueue) }
        item { Pill(Icons.Rounded.Timer, label("スリープ", "Sleep timer", "Sleep-Timer"), active = sleep != null, onClick = onPlayerSettings) }
    }
}

/** Kommentar-Karte: zeigt laufend, was gerade an dieser Stelle im Video kommentiert wurde. */
@Composable
private fun CommentTeaser(info: VideoDetails?, loading: Boolean, vm: PlayerViewModel, onClick: () -> Unit) {
    val progress by vm.progress.collectAsStateWithLifecycle()
    val comments = info?.danmaku.orEmpty()
    val now: NicoComment? = remember(comments, progress.positionMs / 1500) {
        val i = comments.binarySearchBy(progress.positionMs) { it.vposMs }.let { if (it >= 0) it else -it - 2 }
        comments.getOrNull(i)
    }
    Surface(
        onClick = onClick,
        enabled = comments.isNotEmpty(),
        shape = RoundedCornerShape(12.dp),
        color = Navy700,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label("コメント", "Comments", "Kommentare"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Snow)
                Text("  " + formatCount(info?.comments ?: -1), fontSize = 13.sp, color = Mist)
            }
            AnimatedContent(
                targetState = when {
                    now != null -> formatMs(now.vposMs) to now.body
                    loading -> "" to msg("Loading…", "Wird geladen …", "読み込み中…")
                    comments.isEmpty() -> "" to msg("No comments", "Keine Kommentare", "コメントはありません")
                    else -> "" to msg("Comments appear here as the video plays", "Hier laufen die Kommentare zur aktuellen Stelle mit", "再生位置のコメントがここに流れます")
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "comment",
                modifier = Modifier.padding(top = 5.dp),
            ) { (time, body) ->
                Row {
                    if (time.isNotEmpty()) Text("$time  ", fontSize = 12.sp, lineHeight = 18.sp, color = MontedioYellow)
                    Text(body, fontSize = 13.sp, lineHeight = 18.sp, color = Snow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun UpNextRow(state: PlayerUiState, vm: PlayerViewModel, settings: AppSettings, onOpen: () -> Unit) {
    val upNext by vm.upNext.collectAsStateWithLifecycle()
    val next = state.queue.getOrNull(state.currentIndex + 1)?.title ?: upNext.firstOrNull()?.title
    val waiting = upNext.size + (state.queue.size - state.currentIndex - 1).coerceAtLeast(0)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
    ) {
        Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, tint = Mist, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                label("次の動画", "Up next", "Als Nächstes") + if (waiting > 1) " ($waiting)" else "",
                fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Snow,
            )
            Text(
                next ?: if (settings.autoplay) msg("Picking a similar video…", "Ähnliches Video wird gesucht …", "おすすめを選んでいます…")
                else msg("Playback stops after this one", "Danach stoppt die Wiedergabe", "この動画で停止します"),
                fontSize = 12.sp, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(label("自動再生", "Autoplay", "Autoplay"), fontSize = 11.sp, color = Mist, modifier = Modifier.padding(end = 8.dp))
        Switch(
            checked = settings.autoplay,
            onCheckedChange = { on -> Settings.update { it.copy(autoplay = on) } },
            colors = SwitchDefaults.colors(checkedThumbColor = Navy900, checkedTrackColor = MontedioYellow),
            modifier = Modifier.height(32.dp),
        )
    }
}
