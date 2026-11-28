package com.fsosuke.montevideohub.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fsosuke.montevideohub.data.DownloadFormat
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.ui.formatAgeJa
import com.fsosuke.montevideohub.ui.formatCount
import com.fsosuke.montevideohub.ui.formatDuration
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

/** Alle Aktionen für einen Titel – wird durch die Bildschirme gereicht. */
class TrackActions(
    val play: (Track) -> Unit,
    val playNext: (Track) -> Unit,
    val enqueue: (Track) -> Unit,
    val download: (Track, DownloadFormat) -> Unit,
    val toggleSubscribe: (Track) -> Unit,
)

val RankGold = Color(0xFFFFDD00)
val RankSilver = Color(0xFFC9D2F2)
val RankBronze = Color(0xFFE0A060)

fun rankColor(rank: Int): Color = when (rank) {
    1 -> RankGold
    2 -> RankSilver
    3 -> RankBronze
    else -> Mist
}

/** Kontextmenü (lange drücken oder ⋮). */
@Composable
fun TrackMenu(track: Track, expanded: Boolean, onDismiss: () -> Unit, actions: TrackActions) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("次に再生") },
            leadingIcon = { Icon(Icons.Rounded.SkipNext, null) },
            onClick = { onDismiss(); actions.playNext(track) },
        )
        DropdownMenuItem(
            text = { Text("キューに追加") },
            leadingIcon = { Icon(Icons.Rounded.Add, null) },
            onClick = { onDismiss(); actions.enqueue(track) },
        )
        DownloadMenuItems(onDownload = { onDismiss(); actions.download(track, it) })
        SubscribeMenuItem(track, onToggle = { onDismiss(); actions.toggleSubscribe(track) })
    }
}

/** Vorschaubild mit Dauer, optional Rang-Ecke und Quelle. */
@Composable
fun Thumb(
    track: Track,
    modifier: Modifier = Modifier,
    rank: Int? = null,
    showSource: Boolean = false,
    resolving: Boolean = false,
    corner: Int = 8,
) {
    Box(modifier.clip(RoundedCornerShape(corner.dp))) {
        Artwork(track.thumbnail, Modifier.fillMaxSize(), RoundedCornerShape(corner.dp))
        if (rank != null) {
            Text(
                "$rank",
                color = Navy900,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(rankColor(rank), RoundedCornerShape(bottomEnd = corner.dp))
                    .size(26.dp)
                    .padding(top = 3.dp),
            )
        }
        if (showSource) SourceBadge(track.source, Modifier.align(Alignment.TopStart).padding(4.dp))
        DurationBadge(track)
        if (resolving) CircularProgressIndicator(color = MontedioYellow, modifier = Modifier.align(Alignment.Center).size(28.dp))
    }
}

@Composable
private fun BoxScope.DurationBadge(track: Track) {
    val d = formatDuration(track.durationSec)
    if (d.isEmpty()) return
    Text(
        d,
        color = Color.White,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(4.dp)
            .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

@Composable
fun StatsRow(track: Track, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Stat(Icons.Rounded.PlayArrow, track.views)
        Stat(Icons.Rounded.ChatBubbleOutline, track.comments)
        Stat(Icons.Rounded.FavoriteBorder, track.likes)
    }
}

@Composable
private fun Stat(icon: ImageVector, value: Long) {
    if (value < 0) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, null, tint = Mist, modifier = Modifier.size(12.dp))
        Text(formatCount(value), fontSize = 11.sp, color = Mist, maxLines = 1)
    }
}

/** B: Karte im 2-Spalten-Raster (Ranking-Abschnitte der Startseite). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridCard(track: Track, rank: Int?, resolving: Boolean, actions: TrackActions, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(onClick = { actions.play(track) }, onLongClick = { menu = true }),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Thumb(track, Modifier.fillMaxWidth().aspectRatio(16f / 9f), rank = rank, resolving = resolving)
        Text(
            track.title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = Snow,
        )
        StatsRow(track)
        TrackMenu(track, menu, { menu = false }, actions)
    }
}

/** B: kleine Karte für waagerechte Reihen (フォロー中の新着, 最近再生). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RowCard(track: Track, resolving: Boolean, actions: TrackActions, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Column(
        modifier
            .width(156.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(onClick = { actions.play(track) }, onLongClick = { menu = true }),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Thumb(track, Modifier.width(156.dp).aspectRatio(16f / 9f), showSource = true, resolving = resolving)
        Text(
            track.title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = Snow,
        )
        Text(
            listOf(track.artist, formatAgeJa(track.uploadedAt)).filter { it.isNotBlank() }.joinToString(" · "),
            fontSize = 10.sp,
            color = Mist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        TrackMenu(track, menu, { menu = false }, actions)
    }
}

/** A: Ranking-Zeile mit großer Platzierung. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RankRow(track: Track, rank: Int, resolving: Boolean, actions: TrackActions, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .combinedClickable(onClick = { actions.play(track) }, onLongClick = { menu = true })
            .padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "$rank",
            color = rankColor(rank),
            fontSize = if (rank < 100) 22.sp else 16.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(30.dp),
        )
        Thumb(track, Modifier.width(128.dp).aspectRatio(16f / 9f), corner = 6, resolving = resolving)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                track.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = Snow,
            )
            Text(
                listOf(track.artist, formatAgeJa(track.uploadedAt)).filter { it.isNotBlank() }.joinToString(" · "),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            StatsRow(track)
        }
        TrackMenu(track, menu, { menu = false }, actions)
    }
}

/** C: kompakte Zeile für „関連動画“. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RowCardCompact(track: Track, actions: TrackActions, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(onClick = { actions.play(track) }, onLongClick = { menu = true }),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Thumb(track, Modifier.width(120.dp).aspectRatio(16f / 9f), corner = 6)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                track.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = Snow,
            )
            Text(track.artist, fontSize = 10.sp, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
            StatsRow(track)
        }
        TrackMenu(track, menu, { menu = false }, actions)
    }
}
