package com.fsosuke.montevideohub.ui.shorts

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.fsosuke.montevideohub.data.AppSettings
import com.fsosuke.montevideohub.data.Favorites
import com.fsosuke.montevideohub.data.History
import com.fsosuke.montevideohub.data.Http
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.Settings
import com.fsosuke.montevideohub.data.ShortsTopic
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.SubscriptionStore
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.VideoDetails
import com.fsosuke.montevideohub.data.YouTubeSource
import com.fsosuke.montevideohub.playback.MediaItems
import com.fsosuke.montevideohub.playback.MonteMediaSourceFactory
import com.fsosuke.montevideohub.ui.LocalUi
import com.fsosuke.montevideohub.ui.components.ChannelAvatar
import com.fsosuke.montevideohub.ui.components.DanmakuOverlay
import com.fsosuke.montevideohub.ui.components.FollowButton
import com.fsosuke.montevideohub.ui.components.ListStatus
import com.fsosuke.montevideohub.ui.components.SourceBadge
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.components.VideoSurface
import com.fsosuke.montevideohub.ui.formatCount
import com.fsosuke.montevideohub.ui.label
import com.fsosuke.montevideohub.ui.msg
import com.fsosuke.montevideohub.ui.player.shareTrack
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private fun topicLabel(t: ShortsTopic) = when (t) {
    ShortsTopic.FOR_YOU -> label("おすすめ", "For you", "Für dich")
    ShortsTopic.FOLLOWING -> label("フォロー中", "Following", "Abos")
    ShortsTopic.NICONICO -> "ニコニコ"
    ShortsTopic.VOCALOID -> "ボカロ"
    ShortsTopic.UTATTEMITA -> "歌ってみた"
    ShortsTopic.ANIME -> label("アニメ", "Anime", "Anime")
    ShortsTopic.GAME -> label("ゲーム", "Gaming", "Games")
}

/** Hochkant-Feed zum Durchwischen: YouTube Shorts und kurze niconico-Clips gemischt. */
@Composable
fun ShortsScreen(
    vm: ShortsViewModel,
    actions: TrackActions,
    settings: AppSettings,
    /** false, wenn etwas darüber liegt (Suche, Player …) – dann pausiert die Wiedergabe */
    visible: Boolean,
    bottomPadding: Dp,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val details by vm.details.collectAsStateWithLifecycle()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val foreground = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(Unit) { vm.ensureLoaded() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (state.items.isNotEmpty()) key(state.session) {
            val pager = rememberPagerState(state.startIndex.coerceIn(0, state.items.lastIndex)) { state.items.size }
            val scope = rememberCoroutineScope()
            LaunchedEffect(pager) {
                snapshotFlow { pager.settledPage }.collect { page ->
                    vm.rememberPage(page)
                    if (page >= pager.pageCount - 4) vm.loadMore()
                }
            }
            VerticalPager(
                state = pager,
                beyondViewportPageCount = 1, // nächstes Video schon vorladen
                key = { state.items.getOrNull(it)?.key ?: it },
                modifier = Modifier.fillMaxSize().padding(bottom = bottomPadding),
            ) { page ->
                val track = state.items.getOrNull(page) ?: return@VerticalPager
                ShortPage(
                    track = track,
                    current = page == pager.settledPage,
                    active = page == pager.settledPage && visible && foreground,
                    info = details[track.key],
                    settings = settings,
                    actions = actions,
                    loadDetails = { vm.loadDetails(track) },
                    onSkip = { if (page < pager.pageCount - 1) scope.launch { pager.animateScrollToPage(page + 1) } },
                )
            }
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ListStatus(
                    loading = state.loading,
                    error = state.error,
                    empty = if (state.topic == ShortsTopic.FOLLOWING)
                        msg("Follow some YouTube channels and their Shorts appear here.", "Abonniere YouTube-Kanäle, dann erscheinen ihre Shorts hier.", "YouTubeチャンネルをフォローすると、ここにショートが表示されます。")
                    else msg("No Shorts found", "Keine Shorts gefunden", "ショートが見つかりません"),
                    onRetry = vm::loadMore,
                )
            }
        }

        // Themen oben
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
                .statusBarsPadding()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            ShortsTopic.entries.forEach { t ->
                val selected = t == state.topic
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { vm.select(t) }.padding(vertical = 12.dp),
                ) {
                    Text(
                        topicLabel(t), fontSize = 15.sp, lineHeight = 20.sp, maxLines = 1,
                        fontWeight = if (selected) FontWeight.Black else FontWeight.Bold,
                        color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                    )
                    Box(Modifier.padding(top = 4.dp).size(width = 22.dp, height = 3.dp).background(if (selected) MontedioYellow else Color.Transparent, CircleShape))
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun shortsPlayer(context: Context): ExoPlayer =
    ExoPlayer.Builder(context)
        .setMediaSourceFactory(MonteMediaSourceFactory(OkHttpDataSource.Factory(Http.client)))
        // Kleine Puffer: es sind bis zu drei Videos gleichzeitig geladen
        .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(8_000, 15_000, 700, 1_200).build())
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .build()
        .apply { repeatMode = Player.REPEAT_MODE_ONE }

@Composable
private fun ShortPage(
    track: Track,
    /** diese Seite ist gerade zu sehen */
    current: Boolean,
    /** … und nichts liegt darüber, darf also spielen */
    active: Boolean,
    info: VideoDetails?,
    settings: AppSettings,
    actions: TrackActions,
    loadDetails: suspend () -> Unit,
    onSkip: () -> Unit,
) {
    val context = LocalContext.current
    val ui = LocalUi.current
    val player = remember { shortsPlayer(context) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var firstFrame by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var paused by remember { mutableStateOf(false) }
    var aspect by remember { mutableStateOf(0f) }
    var position by remember { mutableLongStateOf(0L) }
    val favorites by Favorites.items.collectAsStateWithLifecycle()
    val liked = favorites.any { it.key == track.key }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { firstFrame = true }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlaybackStateChanged(state: Int) { buffering = state == Player.STATE_BUFFERING || state == Player.STATE_IDLE }
            override fun onVideoSizeChanged(size: VideoSize) { if (size.height > 0) aspect = size.width * size.pixelWidthHeightRatio / size.height }
            override fun onPlayerError(e: PlaybackException) {
                if (attempt == 0) {
                    if (track.source == Source.YOUTUBE) YouTubeSource.invalidate(track.id)
                    attempt = 1
                } else error = e.errorCodeName
                Log.w("MonteVideoHub", "Short: ${track.key}", e)
            }
        }
        player.addListener(listener)
        onDispose { player.release() }
    }

    LaunchedEffect(attempt) {
        try {
            val stream = when (track.source) {
                Source.YOUTUBE -> YouTubeSource.resolve(track.id, minOf(720, settings.maxVideoHeight))
                Source.NICONICO -> NicoSource.resolve(track.id)
            }
            player.setMediaItem(MediaItems.from(track, stream))
            player.prepare()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("MonteVideoHub", "Short: ${track.key}", e)
            error = e.message ?: e.javaClass.simpleName
        }
    }

    LaunchedEffect(active, paused) { player.playWhenReady = active && !paused }
    LaunchedEffect(current) {
        // Nur beim Wegwischen zurückspulen, nicht wenn bloß ein Menü darüber aufgeht
        if (!current) {
            paused = false
            if (player.currentPosition > 0) player.seekTo(0)
        }
    }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        launch { loadDetails() }
        launch {
            delay(4000) // wirklich angesehen, nicht nur vorbeigewischt
            History.add(track.copy(artist = track.artist.ifBlank { info?.ownerName.orEmpty() }))
        }
        while (isActive) {
            position = player.currentPosition
            delay(250)
        }
    }
    // Kaputtes Video: kurz zeigen, dann automatisch weiter
    LaunchedEffect(error, active) {
        if (error != null && active) {
            delay(1800)
            onSkip()
        }
    }

    val heart = remember { Animatable(0f) }
    var heartAt by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    val full = track.copy(
        artist = info?.ownerName ?: track.artist,
        channelId = info?.ownerId ?: track.channelId,
        channelAvatar = info?.ownerAvatar ?: track.channelAvatar,
    )
    val portrait = aspect in 0.01f..0.8f

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(track.key) {
                detectTapGestures(
                    onTap = { paused = !paused },
                    onDoubleTap = { o ->
                        if (!Favorites.isFavorite(track.key)) Favorites.toggle(full)
                        heartAt = o
                        scope.launch {
                            heart.snapTo(1f)
                            heart.animateTo(0f, tween(700))
                        }
                    },
                    onLongPress = { actions.menu(full) },
                )
            }
    ) {
        VideoSurface(player, keepScreenOn = playing, zoom = portrait, modifier = Modifier.fillMaxSize())
        if (!firstFrame) {
            AsyncImage(
                model = track.thumbnail, contentDescription = null, modifier = Modifier.fillMaxSize(),
                contentScale = if (track.source == Source.YOUTUBE) ContentScale.Crop else ContentScale.Fit,
            )
        }

        val danmaku = info?.danmaku.orEmpty()
        if (settings.commentsOn && danmaku.isNotEmpty() && active) {
            // Nur über dem Bild, nicht über den schwarzen Balken
            DanmakuOverlay(
                comments = danmaku, positionMs = position, isPlaying = playing,
                opacity = settings.commentOpacity, scale = settings.commentScale, ngWords = settings.ngWords,
                modifier = Modifier.align(Alignment.Center).fillMaxWidth().then(
                    if (aspect > 0.8f) Modifier.height((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / aspect).dp)
                    else Modifier.height(360.dp)
                ),
            )
        }

        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(240.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
        )

        when {
            error != null -> Text(
                msg("Can't play this one – next…", "Lässt sich nicht abspielen – weiter …", "再生できません。次へ…") + "\n" + error,
                color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 28.dp, vertical = 14.dp),
            )
            paused -> Icon(
                Icons.Rounded.PlayArrow, msg("Paused", "Pausiert", "一時停止中"), tint = Color.White,
                modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.45f), CircleShape).padding(14.dp).size(48.dp),
            )
            buffering && active -> CircularProgressIndicator(color = MontedioYellow, modifier = Modifier.align(Alignment.Center).size(46.dp))
        }

        if (heart.value > 0f) {
            val density = LocalDensity.current
            Icon(
                Icons.Rounded.Favorite, null, tint = MontedioYellow,
                modifier = Modifier
                    .offset(with(density) { heartAt.x.toDp() } - 48.dp, with(density) { heartAt.y.toDp() } - 48.dp)
                    .size(96.dp)
                    .graphicsLayer { alpha = heart.value; scaleX = 1.4f - heart.value * 0.4f; scaleY = scaleX },
            )
        }

        // Rechte Spalte
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 26.dp),
        ) {
            SideButton(
                Icons.Rounded.Favorite,
                info?.likes?.takeIf { it >= 0 }?.let(::formatCount) ?: label("いいね", "Like", "Like"),
                if (liked) MontedioYellow else Color.White,
            ) { Favorites.toggle(full) }
            if (track.source == Source.NICONICO) {
                SideButton(
                    Icons.Rounded.ChatBubble, formatCount(info?.comments ?: -1).ifEmpty { "コメ" },
                    if (settings.commentsOn) MontedioYellow else Color.White,
                ) { Settings.update { it.copy(commentsOn = !it.commentsOn) } }
            }
            SideButton(Icons.Rounded.LibraryAdd, label("マイリスト", "Save", "Merken")) { ui.pickPlaylist(full) }
            SideButton(Icons.Rounded.Share, label("共有", "Share", "Teilen")) { shareTrack(context, full) }
            SideButton(Icons.Rounded.MoreHoriz, "") { actions.menu(full) }
        }

        // Titel und Kanal
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 14.dp, end = 84.dp, bottom = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false).clip(CircleShape).clickable(enabled = full.channelId != null) { actions.openChannel(full) },
                ) {
                    ChannelAvatar(full.artist, full.channelAvatar, Modifier.size(36.dp).border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape))
                    Text(
                        full.artist, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp),
                    )
                }
                if (full.channelId != null) {
                    val subs by SubscriptionStore.items.collectAsStateWithLifecycle()
                    FollowButton(subs.any { it.source == full.source && it.id == full.channelId }, onClick = { ui.toggleFollow(full) }, modifier = Modifier.height(32.dp))
                }
            }
            Text(
                track.title, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 9.dp),
            )
            SourceBadge(track.source, Modifier.padding(top = 7.dp))
        }

        val duration = player.duration.takeIf { it > 0 } ?: 1L
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.25f))) {
            Box(Modifier.fillMaxWidth((position.toFloat() / duration).coerceIn(0f, 1f)).height(3.dp).background(MontedioYellow))
        }
    }
}

@Composable
private fun SideButton(icon: ImageVector, text: String, tint: Color = Color.White, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(64.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
    ) {
        Icon(icon, text.ifEmpty { msg("More options", "Weitere Optionen", "その他") }, tint = tint, modifier = Modifier.size(31.dp))
        if (text.isNotEmpty()) Text(text, color = Color.White, fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
    }
}
