package com.fsosuke.montevideohub.ui.components

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.fsosuke.montevideohub.R

/** Zeigt das Videobild des Players (ohne eigene Bedienelemente – die baut die App selbst). */
@OptIn(UnstableApi::class)
@Composable
fun VideoSurface(
    player: Player?,
    keepScreenOn: Boolean,
    modifier: Modifier = Modifier,
    zoom: Boolean = false,
) {
    AndroidView(
        factory = { context ->
            (LayoutInflater.from(context).inflate(R.layout.player_texture_view, null) as PlayerView).apply {
                isClickable = false
                isFocusable = false
            }
        },
        update = { view ->
            if (view.player !== player) view.player = player
            view.resizeMode = if (zoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
            view.keepScreenOn = keepScreenOn
        },
        onRelease = { it.player = null },
        modifier = modifier,
    )
}
