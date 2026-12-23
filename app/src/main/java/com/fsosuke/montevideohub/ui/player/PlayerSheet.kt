package com.fsosuke.montevideohub.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.fsosuke.montevideohub.data.AppSettings
import com.fsosuke.montevideohub.data.Track
import com.fsosuke.montevideohub.playback.PlayerUiState
import com.fsosuke.montevideohub.ui.DetailsState
import com.fsosuke.montevideohub.ui.PlayerViewModel
import com.fsosuke.montevideohub.ui.components.TrackActions
import com.fsosuke.montevideohub.ui.msg
import com.fsosuke.montevideohub.ui.theme.Mist
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy700
import com.fsosuke.montevideohub.ui.theme.Navy900
import com.fsosuke.montevideohub.ui.theme.Snow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val MiniPlayerHeight = 60.dp

/** 0 = Mini-Player über der Navigationsleiste, 1 = ausgeklappt. Dazwischen folgt alles dem Finger. */
@Stable
class PlayerSheetState(private val scope: CoroutineScope) {
    val position = Animatable(0f)
    val expanded: Boolean get() = position.targetValue > 0.5f
    var fullscreen by mutableStateOf(false)

    fun expand() = animateTo(1f)

    fun collapse() {
        fullscreen = false
        animateTo(0f)
    }

    fun drag(delta: Float) {
        scope.launch { position.snapTo((position.value + delta).coerceIn(0f, 1f)) }
    }

    fun settle(velocity: Float) = when {
        velocity > 1.2f -> animateTo(1f)
        velocity < -1.2f -> animateTo(0f)
        else -> animateTo(if (position.value > 0.5f) 1f else 0f)
    }

    private fun animateTo(target: Float) {
        scope.launch { position.animateTo(target, spring(dampingRatio = 0.9f, stiffness = 380f)) }
    }
}

@Composable
fun rememberPlayerSheetState(): PlayerSheetState {
    val scope = rememberCoroutineScope()
    return remember { PlayerSheetState(scope) }
}

@Composable
fun PlayerSheet(
    sheet: PlayerSheetState,
    state: PlayerUiState,
    player: Player?,
    details: DetailsState,
    opening: Track?,
    vm: PlayerViewModel,
    settings: AppSettings,
    /** Höhe der Navigationsleiste inkl. Systemleiste */
    bottomBar: Dp,
    pip: Boolean,
    actions: TrackActions,
    onTag: (String) -> Unit,
) {
    val current = state.current
    if (current == null && opening == null) return
    val info = details.details.takeIf { details.key == current?.mediaId }
    val danmaku = info?.danmaku.orEmpty()
    var settingsOpen by remember { mutableStateOf(false) }

    val activity = LocalContext.current.findActivity()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val portraitVideo = state.videoAspect in 0.01f..0.99f
    val fullscreen = sheet.expanded && (sheet.fullscreen || landscape) && !pip
    FullscreenEffect(activity, fullscreen, forceLandscape = sheet.fullscreen && !portraitVideo)

    // Handy gedreht: Vollbild an; Vollbild-Taste im Querformat: zurück ins Hochformat
    val toggleFullscreen = {
        if (fullscreen) {
            sheet.fullscreen = false
            if (landscape) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        } else {
            sheet.fullscreen = true
        }
    }
    LaunchedEffect(sheet.expanded) {
        if (!sheet.expanded) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    BackHandler(sheet.expanded && !fullscreen && !pip) { sheet.collapse() }
    BackHandler(fullscreen) { toggleFullscreen() }

    val stage: @Composable (Modifier, Boolean, Boolean) -> Unit = { modifier, interactive, full ->
        VideoStage(
            state = state,
            player = player,
            vm = vm,
            danmaku = danmaku,
            settings = settings,
            openingThumb = opening?.let { it.thumbnail.orEmpty() },
            interactive = interactive,
            fullscreen = full,
            pip = pip,
            onCollapse = { if (full) toggleFullscreen() else sheet.collapse() },
            onFullscreen = toggleFullscreen,
            onSettings = { settingsOpen = true },
            modifier = modifier,
        )
    }

    if (pip) {
        stage(Modifier.fillMaxSize(), false, false)
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val p = sheet.position.value
        val statusBar = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
        val navBar = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
        val collapsedTop = maxHeight - bottomBar - MiniPlayerHeight
        val top = lerp(collapsedTop, 0.dp, p)
        val range = with(density) { collapsedTop.toPx() }

        // Hochkant-Videos bekommen mehr Platz, wie bei YouTube
        val fullH = if (portraitVideo && state.videoMode) minOf(maxWidth / state.videoAspect, maxHeight * 0.58f) else maxWidth * 9f / 16f
        val videoH = lerp(MiniPlayerHeight - 2.dp, fullH, p)
        val videoW = lerp((MiniPlayerHeight - 2.dp) * 16f / 9f, maxWidth, p)
        val videoY = lerp(0.dp, statusBar, p)

        val dragState = rememberDraggableState { dy -> sheet.drag(-dy / range) }
        val drag = Modifier.draggable(
            state = dragState,
            orientation = Orientation.Vertical,
            enabled = !fullscreen,
            onDragStopped = { v -> sheet.settle(-v / range) },
        )

        Box(
            if (fullscreen) Modifier.fillMaxSize().background(Color.Black)
            else Modifier
                .offset(y = top)
                .fillMaxWidth()
                .height(maxHeight - top)
                .background(if (p > 0.02f) Navy900 else Navy700)
                // Tippen darf nicht zu den Listen dahinter durchfallen
                .clickable(remember { MutableInteractionSource() }, null) { if (!sheet.expanded) sheet.expand() }
        ) {
            if (!fullscreen && p < 0.99f) {
                MiniControls(
                    title = opening?.title ?: current?.title.orEmpty(),
                    artist = opening?.artist ?: current?.artist.orEmpty(),
                    playing = state.isPlaying,
                    vm = vm,
                    modifier = Modifier
                        .graphicsLayer { alpha = (1f - p * 4f).coerceAtLeast(0f) }
                        .then(drag)
                        .padding(start = (MiniPlayerHeight - 2.dp) * 16f / 9f),
                )
                MiniProgress(vm, Modifier.align(Alignment.TopStart).padding(top = MiniPlayerHeight - 2.dp).graphicsLayer { alpha = 1f - p })
            }

            // Ein und dieselbe Videofläche in allen Zuständen – so ruckelt beim Wechsel nichts.
            stage(
                if (fullscreen) Modifier.fillMaxSize()
                else Modifier.offset(y = videoY).size(videoW, videoH).then(drag),
                sheet.expanded && p > 0.95f,
                fullscreen,
            )

            if (!fullscreen && p > 0.05f) {
                WatchBody(
                    state = state,
                    details = details,
                    opening = opening,
                    vm = vm,
                    settings = settings,
                    actions = actions,
                    onTag = onTag,
                    onPlayerSettings = { settingsOpen = true },
                    modifier = Modifier
                        .padding(top = videoY + videoH)
                        .fillMaxSize()
                        .graphicsLayer { alpha = ((p - 0.25f) / 0.6f).coerceIn(0f, 1f) },
                    bottomInset = navBar,
                )
            }
        }
    }

    if (settingsOpen) PlayerSettingsSheet(state, vm, settings, hasComments = danmaku.isNotEmpty()) { settingsOpen = false }
}

@Composable
private fun MiniControls(title: String, artist: String, playing: Boolean, vm: PlayerViewModel, modifier: Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth().height(MiniPlayerHeight - 2.dp)) {
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = Snow, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, fontSize = 11.sp, lineHeight = 15.sp, color = Mist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        MiniButton(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            if (playing) msg("Pause", "Pause", "一時停止") else msg("Play", "Abspielen", "再生"), vm::togglePlayPause,
        )
        MiniButton(Icons.Rounded.SkipNext, msg("Next", "Weiter", "次へ"), vm::next)
        MiniButton(Icons.Rounded.Close, msg("Close", "Schließen", "閉じる"), vm::close)
    }
}

@Composable
private fun MiniButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.width(44.dp)) { Icon(icon, description, tint = Snow, modifier = Modifier.size(25.dp)) }
}

@Composable
private fun MiniProgress(vm: PlayerViewModel, modifier: Modifier) {
    val progress by vm.progress.collectAsStateWithLifecycle()
    Box(modifier.fillMaxWidth().height(2.dp).background(Color.White.copy(alpha = 0.15f))) {
        Box(Modifier.fillMaxWidth(progress.fraction).height(2.dp).background(MontedioYellow))
    }
}

/** Systemleisten ausblenden und (bei Querformat-Videos) ins Querformat drehen. */
@Composable
private fun FullscreenEffect(activity: Activity?, fullscreen: Boolean, forceLandscape: Boolean) {
    DisposableEffect(activity, fullscreen, forceLandscape) {
        val window = activity?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (fullscreen) {
            insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insets?.hide(WindowInsetsCompat.Type.systemBars())
            if (forceLandscape) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        onDispose { if (fullscreen) insets?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
