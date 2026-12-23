package com.fsosuke.montevideohub.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.ui.formatAge
import com.fsosuke.montevideohub.ui.formatCount
import com.fsosuke.montevideohub.ui.formatDuration
import com.fsosuke.montevideohub.ui.formatViews
import com.fsosuke.montevideohub.ui.label
import com.fsosuke.montevideohub.ui.metaLine
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioBlue
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy700
import com.fsosuke.montevideohub.ui.theme.Navy800
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow

/** Was man mit einem Titel tun kann – gilt für alle Karten der App. */
@Immutable
class TrackActions(
    val play: (Track) -> Unit,
    val menu: (Track) -> Unit,
    val openChannel: (Track) -> Unit,
    /** Shorts-Ansicht mit dieser Liste ab Position öffnen */
    val openShorts: (List<Track>, Int) -> Unit,
)

/** Keys der Titel, deren Stream gerade lädt. */
val LocalResolving = staticCompositionLocalOf<Set<String>> { emptySet() }

val RankGold = Color(0xFFFFDD00)
val RankSilver = Color(0xFFC9D2F2)
val RankBronze = Color(0xFFE0A060)

fun rankColor(rank: Int): Color = when (rank) {
    1 -> RankGold
    2 -> RankSilver
    3 -> RankBronze
    else -> Snow
}

// ── Vorschaubild ────────────────────────────────────────────────────────────

@Composable
fun Thumb(
    track: Track,
    modifier: Modifier = Modifier,
    corner: Int = 8,
    showSource: Boolean = false,
    resolving: Boolean = false,
) {
    Box(modifier.clip(RoundedCornerShape(corner.dp)).background(Navy800)) {
        if (track.thumbnail != null) {
            AsyncImage(
                model = track.thumbnail,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showSource) SourceBadge(track.source, Modifier.align(Alignment.TopStart).padding(6.dp))
        DurationBadge(track)
        if (resolving) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MontedioYellow, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
            }
        }
    }
}

@Composable
private fun BoxScope.DurationBadge(track: Track) {
    val d = formatDuration(track.durationSec)
    if (d.isEmpty()) return
    Text(
        d,
        color = Color.White,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(6.dp)
            .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** Rundes Kanalbild; ohne Bild der Anfangsbuchstabe auf Vereinsblau. */
@Composable
fun ChannelAvatar(name: String, avatar: String?, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(MontedioBlue), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase().ifEmpty { "★" }, color = Snow, fontWeight = FontWeight.Black, fontSize = 15.sp)
        if (avatar != null) AsyncImage(model = avatar, contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

// ── Große Feed-Karte (YouTube-Bedienung, niconico-Zahlen) ───────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeedCard(track: Track, actions: TrackActions, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .combinedClickable(onClick = { actions.play(track) }, onLongClick = { actions.menu(track) })
            .padding(bottom = 18.dp)
    ) {
        Thumb(
            track,
            Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            corner = 0,
            showSource = true,
            resolving = track.key in LocalResolving.current,
        )
        Row(Modifier.padding(start = 12.dp, top = 10.dp)) {
            ChannelAvatar(
                track.artist, track.channelAvatar,
                Modifier.size(36.dp).clip(CircleShape).clickable(enabled = track.channelId != null) { actions.openChannel(track) },
            )
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    track.title,
                    fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = Snow,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    metaLine(track.artist, formatViews(track.views), formatAge(track.uploadedAt)),
                    fontSize = 12.sp, lineHeight = 17.sp, color = Mist,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                if (track.comments >= 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 3.dp)) {
                        Stat(Icons.Rounded.ChatBubbleOutline, track.comments)
                        Stat(Icons.Rounded.FavoriteBorder, track.likes)
                    }
                }
            }
            MoreButton { actions.menu(track) }
        }
    }
}

@Composable
fun MoreButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Rounded.MoreVert, msgMore(), tint = Mist, modifier = Modifier.size(20.dp))
    }
}

private fun msgMore() = com.fsosuke.montevideohub.ui.msg("More options", "Weitere Optionen", "その他")

@Composable
fun Stat(icon: ImageVector, value: Long, color: Color = Mist) {
    if (value < 0) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(formatCount(value), fontSize = 11.sp, lineHeight = 14.sp, color = color, maxLines = 1)
    }
}

// ── Kompakte Zeile (Playlists, Verlauf, Ranking) ────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    actions: TrackActions,
    modifier: Modifier = Modifier,
    rank: Int? = null,
    showSource: Boolean = rank == null,
    onClick: () -> Unit = { actions.play(track) },
) {
    Row(
        modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = { actions.menu(track) })
            .padding(start = if (rank == null) 16.dp else 6.dp, top = 7.dp, bottom = 7.dp),
    ) {
        if (rank != null) {
            Text(
                "$rank",
                color = rankColor(rank),
                fontSize = if (rank < 100) 20.sp else 15.sp,
                fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center,
                modifier = Modifier.width(40.dp).padding(top = 20.dp),
            )
        }
        Thumb(
            track, Modifier.width(148.dp).aspectRatio(16f / 9f),
            showSource = showSource, resolving = track.key in LocalResolving.current,
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                track.title,
                fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Snow,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artist, fontSize = 11.sp, lineHeight = 16.sp, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
            if (track.comments >= 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.padding(top = 2.dp)) {
                    Stat(Icons.Rounded.PlayArrow, track.views)
                    Stat(Icons.Rounded.ChatBubbleOutline, track.comments)
                    Stat(Icons.Rounded.FavoriteBorder, track.likes)
                }
            } else {
                Text(
                    metaLine(formatViews(track.views), formatAge(track.uploadedAt)),
                    fontSize = 11.sp, lineHeight = 16.sp, color = Mist, maxLines = 1,
                )
            }
        }
        MoreButton { actions.menu(track) }
    }
}

// ── Regale ──────────────────────────────────────────────────────────────────

@Composable
fun SectionHeader(title: String, icon: ImageVector? = null, onMore: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(48.dp).padding(start = 16.dp, end = 4.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = MontedioYellow, modifier = Modifier.padding(end = 8.dp).size(22.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Black, color = Snow, modifier = Modifier.weight(1f))
        if (onMore != null) {
            TextButton(onClick = onMore) {
                Text(label("もっと見る", "See all", "Alle"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MontedioYellow)
            }
        }
    }
}

/** Waagerechtes Shorts-Regal mit Hochkant-Karten. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShortsShelf(tracks: List<Track>, actions: TrackActions) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 20.dp),
    ) {
        itemsIndexed(tracks, key = { _, t -> t.key }) { index, track ->
            Box(
                Modifier
                    .width(154.dp)
                    .aspectRatio(9f / 15f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Navy700)
                    .combinedClickable(onClick = { actions.openShorts(tracks, index) }, onLongClick = { actions.menu(track) })
            ) {
                AsyncImage(
                    model = track.thumbnail, contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))
                    )
                )
                SourceBadge(track.source, Modifier.align(Alignment.TopStart).padding(8.dp))
                Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                    Text(
                        track.title, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Color.White,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(formatViews(track.views), fontSize = 11.sp, lineHeight = 16.sp, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
    }
}

/** Ranking-Regal: Karten mit großer Platzierung wie auf der niconico-Startseite. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RankingShelf(tracks: List<Track>, actions: TrackActions) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(bottom = 20.dp),
    ) {
        itemsIndexed(tracks, key = { _, t -> t.key }) { index, track ->
            Column(
                Modifier
                    .width(204.dp)
                    .combinedClickable(onClick = { actions.play(track) }, onLongClick = { actions.menu(track) })
            ) {
                Box {
                    Thumb(track, Modifier.fillMaxWidth().aspectRatio(16f / 9f), resolving = track.key in LocalResolving.current)
                    val rank = index + 1
                    Text(
                        "$rank",
                        color = if (rank <= 3) Navy900 else Snow,
                        fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(if (rank <= 3) rankColor(rank) else Navy900.copy(alpha = 0.85f), RoundedCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                            .width(32.dp)
                            .padding(vertical = 4.dp),
                    )
                }
                Text(
                    track.title, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Snow,
                    maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 2.dp)) {
                    Stat(Icons.Rounded.PlayArrow, track.views)
                    Stat(Icons.Rounded.ChatBubbleOutline, track.comments)
                }
            }
        }
    }
}

// ── Chips & Pillen ──────────────────────────────────────────────────────────

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MontedioYellow else Navy700,
        contentColor = if (selected) Navy900 else Snow,
        modifier = modifier.height(34.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
            if (icon != null) Icon(icon, null, modifier = Modifier.padding(end = 6.dp).size(16.dp))
            Text(text, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
        }
    }
}

/** Aktions-Pille unter dem Video. */
@Composable
fun Pill(icon: ImageVector, text: String, active: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) MontedioYellow else Navy700,
        contentColor = if (active) Navy900 else Snow,
        modifier = Modifier.height(38.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
            Icon(icon, null, modifier = Modifier.size(19.dp))
            if (text.isNotEmpty()) Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 7.dp))
        }
    }
}

@Composable
fun FollowButton(following: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (following) Color.Transparent else MontedioYellow,
        contentColor = if (following) Snow else Navy900,
        border = if (following) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = modifier.height(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                if (following) label("フォロー中", "Following", "Abonniert") else label("フォロー", "Follow", "Abonnieren"),
                fontSize = 13.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** Ladeanzeige, Fehler oder Leermeldung mitten in einer Liste. */
@Composable
fun ListStatus(loading: Boolean, error: String?, empty: String?, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        when {
            loading -> CircularProgressIndicator(color = MontedioYellow, modifier = Modifier.size(32.dp))
            error != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    com.fsosuke.montevideohub.ui.msg("Could not load", "Konnte nicht geladen werden", "読み込めませんでした"),
                    color = Snow, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                )
                Text(error, color = Mist, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                Pill(Icons.Rounded.PlayArrow, com.fsosuke.montevideohub.ui.msg("Try again", "Erneut versuchen", "再試行"), active = true, onClick = onRetry)
            }
            empty != null -> Text(empty, color = Mist, fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        }
    }
}
