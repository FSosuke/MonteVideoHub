package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.fsosuke.montevideohub.data.ChannelProfile
import com.fsosuke.montevideohub.data.NicoSource
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.Subscription
import com.fsosuke.montevideohub.data.SubscriptionStore
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.TrackPager
import com.fsosuke.montevideohub.data.YouTubeShorts
import com.fsosuke.montevideohub.data.YouTubeSource
import com.fsosuke.montevideohub.ui.components.ChannelAvatar
import com.fsosuke.montevideohub.ui.components.FollowButton
import com.fsosuke.montevideohub.ui.components.ListStatus
import com.fsosuke.montevideohub.ui.components.Pill
import com.fsosuke.montevideohub.ui.components.SectionHeader
import com.fsosuke.montevideohub.ui.components.ShortsShelf
import com.fsosuke.montevideohub.ui.components.SourceBadge
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.components.TrackRow
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.Snow

/** Kopfzeile aller Unterseiten. */
@Composable
fun PageBar(title: String, actions: @Composable () -> Unit = {}) {
    val ui = LocalUi.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(56.dp).padding(end = 4.dp)) {
        IconButton(onClick = ui.back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, msg("Back", "Zurück", "戻る"), tint = Snow) }
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Snow, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 4.dp))
        actions()
    }
}

/** Kanal- bzw. Nutzerseite: Profil, Shorts und alle Videos. */
@Composable
fun ChannelScreen(channel: Subscription, actions: TrackActions, contentPadding: PaddingValues, onPlayAll: (List<Track>) -> Unit) {
    val scope = rememberCoroutineScope()
    val videos = remember(channel.key) { PagedList(scope) }
    val state by videos.state.collectAsStateWithLifecycle()
    var profile by remember(channel.key) { mutableStateOf<ChannelProfile?>(null) }
    var shorts by remember(channel.key) { mutableStateOf<List<Track>>(emptyList()) }
    var expanded by remember { mutableStateOf(false) }
    val subs by SubscriptionStore.items.collectAsStateWithLifecycle()
    val ui = LocalUi.current
    val list = rememberLazyListState()

    LaunchedEffect(channel.key) {
        val loaded = runCatching {
            if (channel.source == Source.YOUTUBE) YouTubeSource.channelProfile(channel.id) else NicoSource.user(channel.id)
        }.getOrNull()
        profile = loaded
        val sub = loaded?.subscription ?: channel
        val pager = if (channel.source == Source.YOUTUBE) YouTubeSource.channelPager(sub)
        else TrackPager { page -> NicoSource.userVideos(sub.id, page).map { it.copy(channelAvatar = it.channelAvatar ?: sub.avatar) } }
        videos.start { pager.next() }
        if (channel.source == Source.YOUTUBE) {
            shorts = runCatching { YouTubeShorts.channel(sub.id, sub.name, sub.avatar).items.take(20) }.getOrDefault(emptyList())
        }
    }
    LoadMoreEffect(list, state, onLoadMore = videos::loadMore)

    val sub = profile?.subscription ?: channel
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        PageBar(sub.name)
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp)) {
            profile?.banner?.let { banner ->
                item(key = "banner") {
                    AsyncImage(model = banner, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().aspectRatio(5.2f))
                }
            }
            item(key = "profile") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChannelAvatar(sub.name, sub.avatar, Modifier.size(68.dp))
                        Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(sub.name, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black, color = Snow, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SourceBadge(channel.source)
                                val f = profile?.followers ?: -1
                                if (f >= 0) Text(
                                    label("フォロワー ${formatCount(f)}", "${formatCount(f)} followers", "${formatCount(f)} Abonnenten"),
                                    fontSize = 12.sp, color = Mist, modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                    val about = profile?.description.orEmpty()
                    if (about.isNotBlank()) {
                        Text(
                            about, fontSize = 13.sp, lineHeight = 19.sp, color = Mist, maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { expanded = !expanded },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FollowButton(subs.any { it.key == sub.key }, onClick = {
                            ui.toggleFollow(Track(sub.source, "", "", sub.name, -1, null, -1, channelId = sub.id, channelAvatar = sub.avatar))
                        })
                        Pill(Icons.Rounded.PlayArrow, label("連続再生", "Play all", "Alle abspielen")) { onPlayAll(state.items) }
                    }
                }
            }
            if (shorts.isNotEmpty()) {
                item(key = "shorts_title") { SectionHeader(label("ショート", "Shorts", "Shorts"), Icons.Rounded.Bolt) }
                item(key = "shorts") { ShortsShelf(shorts, actions) }
            }
            item(key = "videos_title") { SectionHeader(label("投稿動画", "Videos", "Videos")) }
            items(state.items, key = { it.key }) { TrackRow(it, actions, showSource = false) }
            if (state.items.isEmpty() || state.loading || state.error != null) item(key = "status") {
                ListStatus(
                    loading = state.loading || (state.items.isEmpty() && !state.ended && state.error == null), error = state.error,
                    empty = msg("No videos", "Keine Videos", "動画がありません"), onRetry = videos::loadMore,
                )
            }
        }
    }
}
