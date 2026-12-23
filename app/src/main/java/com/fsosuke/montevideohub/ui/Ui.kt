package com.fsosuke.montevideohub.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.fsosuke.montevideohub.data.Source
import com.fsosuke.montevideohub.data.Subscription
import com.fsosuke.montevideohub.data.Track

/** App-weite Aktionen, die einen Dialog oder eine andere Seite öffnen. */
@Immutable
class UiActions(
    val toggleFollow: (Track) -> Unit,
    val pickPlaylist: (Track) -> Unit,
    val pickDownload: (Track) -> Unit,
    val open: (Route) -> Unit,
    val back: () -> Unit,
)

val LocalUi = staticCompositionLocalOf<UiActions> { error("UiActions fehlen") }

/** Seiten, die sich über die Reiter legen. */
sealed interface Route {
    data class Search(val query: String? = null, val tag: Boolean = false) : Route
    data class Channel(val channel: Subscription) : Route
    data class PlaylistPage(val id: String) : Route
    data object Likes : Route
    data object HistoryPage : Route
    data object Downloads : Route
    data object SettingsPage : Route
}

fun Track.toChannel(): Subscription? = channelId?.let { Subscription(source, it, artist, channelAvatar) }

fun sourceName(source: Source) = if (source == Source.YOUTUBE) "YouTube" else "ニコニコ"
