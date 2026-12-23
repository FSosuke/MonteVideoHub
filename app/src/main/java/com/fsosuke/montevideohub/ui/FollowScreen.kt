package com.fsosuke.montevideohub.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.PersonAddAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fsosuke.montevideohub.data.FeedState
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.Subscription
import com.fsosuke.montevideohub.ui.components.ChannelAvatar
import com.fsosuke.montevideohub.ui.components.Chip
import com.fsosuke.montevideohub.ui.components.FeedCard
import com.fsosuke.montevideohub.ui.components.Pill
import com.fsosuke.montevideohub.ui.components.SourceBadge
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy700
import com.fsosuke.montevideohub.ui.theme.Snow

/** フォロー: Kanalleiste und die neuesten Videos – ganz ohne Konto. */
@Composable
fun FollowScreen(
    subscriptions: List<Subscription>,
    feed: FeedState,
    selected: String?,
    actions: TrackActions,
    contentPadding: PaddingValues,
    onSelect: (String?) -> Unit,
    onRefresh: () -> Unit,
    onAddChannel: () -> Unit,
    onImport: () -> Unit,
) {
    val ui = LocalUi.current
    val sub = subscriptions.firstOrNull { it.key == selected }
    val items = if (sub == null) feed.items else feed.items.filter { it.source == sub.source && it.channelId == sub.id }

    PullToRefreshBox(isRefreshing = feed.loading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        LazyColumn(contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 16.dp), modifier = Modifier.fillMaxSize()) {
            item(key = "bar") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 4.dp)) {
                    Text(label("フォロー中", "Following", "Abos"), fontSize = 21.sp, fontWeight = FontWeight.Black, color = Snow, modifier = Modifier.weight(1f))
                    IconButton(onClick = onAddChannel) { Icon(Icons.Rounded.PersonAddAlt, msg("Add channel", "Kanal hinzufügen", "チャンネルを追加"), tint = Snow) }
                    IconButton(onClick = onImport) { Icon(Icons.Rounded.FileOpen, msg("Import subscriptions", "Abos importieren", "登録チャンネルを読み込む"), tint = Snow) }
                }
            }
            if (subscriptions.isEmpty()) {
                item(key = "empty") { EmptyFollow(onAddChannel, onImport) }
                return@LazyColumn
            }
            item(key = "channels") {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subscriptions, key = { it.key }) { s ->
                        ChannelBubble(s, s.key == selected, onClick = { onSelect(s.key) }, onLongClick = { ui.open(Route.Channel(s)) })
                    }
                }
            }
            item(key = "info") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    if (sub != null) {
                        Chip(label("すべて", "All", "Alle"), false, { onSelect(null) })
                        Chip(label("チャンネルを見る", "View channel", "Zum Kanal"), true, { ui.open(Route.Channel(sub)) })
                    } else if (feed.failed > 0) {
                        Text(
                            msg("${feed.failed} channels could not be reached", "${feed.failed} Kanäle nicht erreichbar", "${feed.failed}件のチャンネルに接続できません"),
                            fontSize = 12.sp, color = Mist,
                        )
                    }
                }
            }
            items(items.take(150), key = { it.key }) { FeedCard(it, actions) }
            if (items.isEmpty() && !feed.loading) item(key = "none") {
                Text(
                    msg("No new videos. Pull down to refresh.", "Keine neuen Videos. Zum Aktualisieren nach unten ziehen.", "新しい動画はありません。引っ張って更新できます。"),
                    color = Mist, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        }
    }
}

@Composable
private fun ChannelBubble(sub: Subscription, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(74.dp).clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(vertical = 4.dp),
    ) {
        Box {
            ChannelAvatar(sub.name, sub.avatar, Modifier.size(56.dp).border(3.dp, if (selected) MontedioYellow else Color.Transparent, CircleShape))
            if (sub.source == Source.NICONICO) SourceBadge(sub.source, Modifier.align(Alignment.BottomCenter))
        }
        Text(
            sub.name, fontSize = 11.sp, color = if (selected) MontedioYellow else Snow, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 5.dp, start = 3.dp, end = 3.dp),
        )
    }
}

@Composable
private fun EmptyFollow(onAddChannel: () -> Unit, onImport: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = Navy700, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(msg("Follow channels without an account", "Kanälen folgen – ganz ohne Konto", "アカウントなしでフォロー"), color = Snow, fontWeight = FontWeight.Black, fontSize = 18.sp, lineHeight = 25.sp)
            Text(
                msg(
                    "YouTube channels and niconico users both work. The list stays on your phone.",
                    "Das geht mit YouTube-Kanälen und niconico-Nutzern. Die Liste bleibt auf deinem Handy.",
                    "YouTubeチャンネルもニコニコのユーザーもフォローできます。リストは端末内にだけ保存されます。",
                ),
                color = Mist, fontSize = 14.sp, lineHeight = 21.sp,
            )
            Pill(Icons.Rounded.PersonAddAlt, msg("Add channel", "Kanal hinzufügen", "チャンネルを追加"), active = true, onClick = onAddChannel)
            Text(msg("Bring your YouTube subscriptions", "YouTube-Abos übernehmen", "YouTubeの登録チャンネルを引き継ぐ"), color = Snow, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
            Text(
                msg(
                    "1. Open takeout.google.com\n2. Select only “YouTube and YouTube Music”, and in it only “subscriptions”\n3. Download and unzip the export\n4. Import subscriptions.csv here\n\nA NewPipe export (.json) works too.",
                    "1. takeout.google.com öffnen\n2. Nur „YouTube und YouTube Music“ wählen, darin nur „Abos“\n3. Export herunterladen und entpacken\n4. Hier Abos.csv importieren\n\nEin NewPipe-Export (.json) geht auch.",
                    "1. takeout.google.com を開く\n2.「YouTube と YouTube Music」の「登録チャンネル」だけを選ぶ\n3. ダウンロードして解凍する\n4. 登録チャンネル.csv をここで読み込む\n\nNewPipeのエクスポート（.json）も使えます。",
                ),
                color = Mist, fontSize = 13.sp, lineHeight = 20.sp,
            )
            Pill(Icons.Rounded.FileOpen, msg("Import file", "Datei importieren", "ファイルを読み込む"), onClick = onImport)
        }
    }
}
