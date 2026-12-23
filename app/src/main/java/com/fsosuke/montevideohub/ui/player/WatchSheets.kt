package com.fsosuke.montevideohub.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.fsosuke.montevideohub.data.AppSettings
import com.fsosuke.montevideohub.data.NicoComment
import com.fsosuke.montevideohub.data.Settings
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.data.VideoDetails
import com.fsosuke.montevideohub.playback.PlayerUiState
import com.fsosuke.montevideohub.ui.PlayerViewModel
import com.fsosuke.montevideohub.ui.SleepTimer
import com.fsosuke.montevideohub.ui.components.Artwork
import com.fsosuke.montevideohub.ui.components.Chip
import com.fsosuke.montevideohub.ui.formatAge
import com.fsosuke.montevideohub.ui.formatCount
import com.fsosuke.montevideohub.ui.formatMs
import com.fsosuke.montevideohub.ui.label
import com.fsosuke.montevideohub.ui.msg
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy700
import com.fsosuke.montevideohub.ui.theme.Navy800
import com.fsosuke.montevideohub.ui.theme.Snow

/** Einheitliches Blatt von unten, wie in der YouTube-App. */
@Composable
fun AppSheet(title: String?, onDismiss: () -> Unit, tall: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Navy800,
        contentColor = Snow,
        scrimColor = Color.Black.copy(alpha = 0.5f),
    ) {
        Column(if (tall) Modifier.fillMaxWidth().fillMaxHeight(0.62f) else Modifier.fillMaxWidth()) {
            if (title != null) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Snow, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp))
            }
            content()
        }
    }
}

@Composable
fun DescriptionSheet(title: String, info: VideoDetails?, track: Track?, onTag: (String) -> Unit, onDismiss: () -> Unit) {
    AppSheet(label("説明", "Description", "Beschreibung"), onDismiss, tall = true) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            Text(title, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = Snow)
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                BigNumber(formatCount(info?.views ?: -1), label("再生", "Views", "Aufrufe"))
                BigNumber(formatCount(info?.likes ?: -1), label("いいね", "Likes", "Likes"))
                if ((info?.comments ?: -1) >= 0) BigNumber(formatCount(info!!.comments), label("コメント", "Comments", "Kommentare"))
                if ((info?.mylists ?: -1) >= 0) BigNumber(formatCount(info!!.mylists), label("マイリスト", "Mylists", "Mylists"))
                BigNumber(formatAge(info?.uploadedAt ?: -1), label("投稿", "Posted", "Datum"))
            }
            if (!info?.tags.isNullOrEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                    info!!.tags.forEach { TagChip(it) { onTag(it) } }
                }
            }
            SelectionContainer {
                Text(
                    info?.description?.ifBlank { null } ?: msg("No description", "Keine Beschreibung", "説明はありません"),
                    fontSize = 14.sp, lineHeight = 22.sp, color = Snow,
                )
            }
            if (track != null) Text(track.id, fontSize = 12.sp, color = Mist, modifier = Modifier.padding(top = 16.dp))
        }
    }
}

@Composable
private fun BigNumber(value: String, name: String) {
    if (value.isEmpty()) return
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Black, color = Snow, maxLines = 1)
        Text(name, fontSize = 11.sp, color = Mist)
    }
}

/** Alle Kommentare; die Liste läuft mit dem Video mit, bis man selbst scrollt. */
@Composable
fun CommentsSheet(comments: List<NicoComment>, total: Long, vm: PlayerViewModel, settings: AppSettings, onDismiss: () -> Unit) {
    val visible = remember(comments, settings.ngWords) {
        comments.filter { c -> settings.ngWords.none { c.body.contains(it, ignoreCase = true) } }
    }
    val progress by vm.progress.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    var follow by remember { mutableStateOf(true) }
    val index = remember(visible, progress.positionMs / 1000) {
        visible.binarySearchBy(progress.positionMs) { it.vposMs }.let { if (it >= 0) it else (-it - 2).coerceAtLeast(0) }
    }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) follow = false }
    LaunchedEffect(index, follow) { if (follow && visible.isNotEmpty()) list.scrollToItem((index - 3).coerceAtLeast(0)) }

    AppSheet(label("コメント", "Comments", "Kommentare") + "  " + formatCount(total), onDismiss, tall = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
            Chip(msg("Follow video", "Mitlaufen", "再生に合わせる"), follow, { follow = !follow })
            Chip(msg("On video", "Auf dem Video", "動画に表示"), settings.commentsOn, { Settings.update { it.copy(commentsOn = !it.commentsOn) } })
        }
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            itemsIndexed(visible) { i, c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (i == index) Navy700 else Color.Transparent)
                        .clickable { vm.seekTo(c.vposMs) }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                ) {
                    Text(formatMs(c.vposMs), fontSize = 12.sp, lineHeight = 20.sp, color = MontedioYellow, modifier = Modifier.width(52.dp))
                    Text(c.body, fontSize = 14.sp, lineHeight = 20.sp, color = Snow)
                }
            }
        }
    }
}

@Composable
fun QueueSheet(state: PlayerUiState, vm: PlayerViewModel, settings: AppSettings, onDismiss: () -> Unit) {
    val upNext by vm.upNext.collectAsStateWithLifecycle()
    AppSheet(label("再生キュー", "Queue", "Warteschlange"), onDismiss, tall = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
            Chip(msg("Shuffle", "Zufall", "シャッフル"), state.shuffle, vm::toggleShuffle, icon = Icons.Rounded.Shuffle)
            Chip(repeatText(state.repeatMode), state.repeatMode != Player.REPEAT_MODE_OFF, vm::cycleRepeat, icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat)
            Chip(label("自動再生", "Autoplay", "Autoplay"), settings.autoplay, { Settings.update { it.copy(autoplay = !it.autoplay) } })
        }
        val start = (state.currentIndex).coerceAtLeast(0)
        val list = rememberLazyListState(initialFirstVisibleItemIndex = start)
        LazyColumn(state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            itemsIndexed(state.queue) { i, e ->
                QueueRow(e.title, e.artist, e.artwork, current = i == state.currentIndex, dim = i < state.currentIndex, onClick = { vm.skipTo(i) }, onRemove = if (i == state.currentIndex) null else ({ vm.remove(i) }))
            }
            itemsIndexed(upNext) { i, t ->
                QueueRow(t.title, t.artist, t.thumbnail, current = false, dim = false, onClick = { vm.playUpNext(i) }, onRemove = { vm.removeUpNext(i) })
            }
        }
    }
}

private fun repeatText(mode: Int) = when (mode) {
    Player.REPEAT_MODE_ONE -> msg("Repeat one", "Titel wiederholen", "1曲リピート")
    Player.REPEAT_MODE_ALL -> msg("Repeat all", "Alle wiederholen", "全曲リピート")
    else -> msg("Repeat", "Wiederholen", "リピート")
}

@Composable
private fun QueueRow(title: String, artist: String, image: String?, current: Boolean, dim: Boolean, onClick: () -> Unit, onRemove: (() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (current) Navy700 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 20.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
    ) {
        Artwork(image, Modifier.size(width = 86.dp, height = 48.dp), RoundedCornerShape(6.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                title, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (current) MontedioYellow else if (dim) Mist else Snow,
            )
            Text(artist, fontSize = 11.sp, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, msg("Remove", "Entfernen", "削除"), tint = Mist) }
    }
}

/** Zahnrad im Video: Tempo, Qualität, Wiederholung, Sleep-Timer und Kommentar-Darstellung. */
@Composable
fun PlayerSettingsSheet(state: PlayerUiState, vm: PlayerViewModel, settings: AppSettings, hasComments: Boolean, onDismiss: () -> Unit) {
    val sleep by vm.sleep.collectAsStateWithLifecycle()
    AppSheet(label("再生設定", "Player settings", "Player-Einstellungen"), onDismiss) {
        Column(
            Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Option(label("再生速度", "Speed", "Tempo")) {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { s ->
                    Chip("$s×".replace(".0×", "×"), state.speed == s, { vm.setSpeed(s) })
                }
            }
            Option(label("画質（上限）", "Maximum quality", "Maximale Qualität")) {
                listOf(360, 480, 720, 1080).forEach { h ->
                    Chip("${h}p", settings.maxVideoHeight == h, { Settings.update { it.copy(maxVideoHeight = h) } })
                }
                Text(
                    msg("On YouTube this applies from the next video.", "Bei YouTube gilt das ab dem nächsten Video.", "YouTubeでは次の動画から反映されます。"),
                    fontSize = 11.sp, color = Mist,
                )
            }
            Option(label("リピート", "Repeat", "Wiederholen")) {
                Chip(repeatText(state.repeatMode), state.repeatMode != Player.REPEAT_MODE_OFF, vm::cycleRepeat, icon = Icons.Rounded.Repeat)
            }
            Option(label("スリープタイマー", "Sleep timer", "Sleep-Timer") + sleepLeft(sleep)) {
                Chip(msg("Off", "Aus", "オフ"), sleep == null, { vm.setSleep(null) })
                Chip(msg("After this one", "Nach diesem Titel", "この動画の後"), sleep == SleepTimer.EndOfTrack, { vm.setSleep(SleepTimer.EndOfTrack) })
                listOf(15, 30, 45, 60, 90).forEach { m ->
                    Chip(msg("$m min", "$m Min.", "${m}分"), false, { vm.setSleep(SleepTimer.At(System.currentTimeMillis() + m * 60_000L)) })
                }
            }
            if (hasComments) {
                CommentStyleOptions(settings)
            }
        }
    }
}

private fun sleepLeft(sleep: SleepTimer?): String =
    if (sleep is SleepTimer.At) {
        val m = ((sleep.epochMs - System.currentTimeMillis()) / 60_000 + 1).coerceAtLeast(1)
        "  ·  " + msg("$m min left", "noch $m Min.", "残り${m}分")
    } else ""

/** Darstellung der fliegenden Kommentare – auch in den App-Einstellungen benutzt. */
@Composable
fun CommentStyleOptions(settings: AppSettings) {
    Column {
        Text(label("コメントの濃さ", "Comment opacity", "Kommentar-Deckkraft") + "  ${(settings.commentOpacity * 100).toInt()} %", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Snow)
        YellowSlider(settings.commentOpacity, 0.2f..1f) { v -> Settings.update { it.copy(commentOpacity = v) } }
        Text(label("コメントの大きさ", "Comment size", "Kommentar-Größe") + "  ${(settings.commentScale * 100).toInt()} %", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Snow)
        YellowSlider(settings.commentScale, 0.6f..1.5f) { v -> Settings.update { it.copy(commentScale = v) } }
    }
}

@Composable
private fun YellowSlider(value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    var local by remember(value) { mutableStateOf(value) }
    Slider(
        value = local, onValueChange = { local = it }, onValueChangeFinished = { onChange(local) }, valueRange = range,
        colors = SliderDefaults.colors(thumbColor = MontedioYellow, activeTrackColor = MontedioYellow, inactiveTrackColor = Snow.copy(alpha = 0.25f)),
    )
}

@Composable
private fun Option(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Snow, modifier = Modifier.padding(bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
fun SheetRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp),
    ) {
        Icon(icon, null, tint = Snow, modifier = Modifier.size(23.dp))
        Text(text, fontSize = 15.sp, color = Snow, modifier = Modifier.padding(start = 18.dp))
    }
}

@Composable
fun SheetGap() = Box(Modifier.padding(bottom = 20.dp))
