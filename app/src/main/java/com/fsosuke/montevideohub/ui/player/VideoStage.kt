package com.fsosuke.montevideohub.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.fsosuke.montevideohub.data.AppSettings
import com.fsosuke.montevideohub.data.NicoComment
import com.fsosuke.montevideohub.data.Settings
import com.fsosuke.montevideohub.playback.PlayerUiState
import com.fsosuke.montevideohub.ui.PlayerViewModel
import com.fsosuke.montevideohub.ui.components.DanmakuOverlay
import com.fsosuke.montevideohub.ui.components.VideoSurface
import com.fsosuke.montevideohub.ui.components.commentDensity
import com.fsosuke.montevideohub.ui.formatMs
import com.fsosuke.montevideohub.ui.msg
import com.fsosuke.montevideohub.ui.theme.MontedioYellow
import com.fsosuke.montevideohub.ui.theme.Navy900
import kotlinx.coroutines.delay

/**
 * Das Videobild mit allem, was darauf liegt: Kommentare, Gesten, Bedienelemente.
 *
 * Gesten wie in der YouTube-App: tippen = Bedienung ein/aus, links/rechts doppelt tippen = ±10 s
 * (weiteres Tippen addiert), gedrückt halten = 2× Tempo.
 */
@Composable
fun VideoStage(
    state: PlayerUiState,
    player: Player?,
    vm: PlayerViewModel,
    danmaku: List<NicoComment>,
    settings: AppSettings,
    /** Vorschaubild, solange ein neu angetippter Titel noch lädt */
    openingThumb: String?,
    interactive: Boolean,
    fullscreen: Boolean,
    pip: Boolean,
    onCollapse: () -> Unit,
    onFullscreen: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress by vm.progress.collectAsStateWithLifecycle()
    var controls by remember { mutableStateOf(true) }
    var scrub by remember { mutableStateOf<Float?>(null) }
    var zoom by rememberSaveable { mutableStateOf(false) }
    var skipSum by remember { mutableIntStateOf(0) }
    var boosted by remember { mutableStateOf(false) }
    var speedBefore by remember { mutableFloatStateOf(1f) }
    val currentState by rememberUpdatedState(state)
    val showsVideo = state.videoMode && state.hasVideo && openingThumb == null
    val density = remember(danmaku, progress.durationMs) { commentDensity(danmaku, progress.durationMs) }
    val controlsShown = controls && interactive && !pip

    LaunchedEffect(controls, state.isPlaying, scrub, interactive) {
        if (controls && state.isPlaying && scrub == null && interactive) {
            delay(3200)
            controls = false
        }
    }
    LaunchedEffect(skipSum) {
        if (skipSum != 0) {
            delay(700)
            skipSum = 0
        }
    }

    Box(modifier.background(Color.Black)) {
        if (showsVideo) {
            VideoSurface(player, keepScreenOn = state.isPlaying, zoom = zoom && fullscreen, modifier = Modifier.fillMaxSize())
        } else {
            AsyncImage(
                model = openingThumb ?: state.current?.artwork,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (settings.commentsOn && danmaku.isNotEmpty() && openingThumb == null && (interactive || pip)) {
            DanmakuOverlay(
                comments = danmaku,
                positionMs = progress.positionMs,
                isPlaying = state.isPlaying,
                speed = state.speed,
                opacity = settings.commentOpacity,
                scale = settings.commentScale,
                ngWords = settings.ngWords,
            )
        }

        if (interactive && !pip) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { if (skipSum == 0) controls = !controls else Unit },
                            onDoubleTap = { o ->
                                val dir = when {
                                    o.x < size.width * 0.4f -> -10
                                    o.x > size.width * 0.6f -> 10
                                    else -> 0
                                }
                                if (dir != 0) {
                                    skipSum = if (skipSum * dir > 0) skipSum + dir else dir
                                    vm.seekBy(dir * 1000L)
                                    controls = false
                                } else {
                                    vm.togglePlayPause()
                                }
                            },
                            onLongPress = {
                                if (currentState.isPlaying) {
                                    speedBefore = currentState.speed
                                    boosted = true
                                    vm.setSpeed(2f)
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (boosted) {
                                    boosted = false
                                    vm.setSpeed(speedBefore)
                                }
                            },
                        )
                    }
            )
        }

        if (state.isBuffering || openingThumb != null) {
            CircularProgressIndicator(
                color = MontedioYellow,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(if (interactive) 52.dp else 24.dp),
            )
        }

        if (!state.videoMode && interactive && openingThumb == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 40.dp)
                    .background(MontedioYellow, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Icon(Icons.Rounded.Headphones, null, tint = Navy900, modifier = Modifier.size(14.dp))
                Text(
                    msg("Audio only", "Nur Ton", "音声のみ"),
                    color = Navy900, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp),
                )
            }
        }

        SkipIndicator(skipSum)
        if (boosted) {
            Text(
                "2× ▶▶",
                color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 5.dp),
            )
        }

        AnimatedVisibility(controlsShown, enter = fadeIn(), exit = fadeOut()) {
            Controls(
                state = state,
                vm = vm,
                settings = settings,
                hasComments = danmaku.isNotEmpty(),
                fullscreen = fullscreen,
                showsVideo = showsVideo,
                loading = openingThumb != null,
                zoom = zoom,
                timeText = "${formatMs(scrub?.let { (it * progress.durationMs).toLong() } ?: progress.positionMs)} / ${formatMs(progress.durationMs)}",
                onZoom = { zoom = !zoom },
                onCollapse = onCollapse,
                onFullscreen = onFullscreen,
                onSettings = onSettings,
            )
        }

        if (interactive && !pip && (controlsShown || !fullscreen)) {
            val inset = if (fullscreen) 28.dp else 0.dp
            VideoSeekBar(
                progress = progress,
                density = density,
                active = controlsShown,
                onScrub = { scrub = it; controls = true },
                onSeek = vm::seekTo,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = inset)
                    .padding(bottom = if (fullscreen) 20.dp else 0.dp),
            )
        }
    }
}

@Composable
private fun Controls(
    state: PlayerUiState,
    vm: PlayerViewModel,
    settings: AppSettings,
    hasComments: Boolean,
    fullscreen: Boolean,
    showsVideo: Boolean,
    loading: Boolean,
    zoom: Boolean,
    timeText: String,
    onZoom: () -> Unit,
    onCollapse: () -> Unit,
    onFullscreen: () -> Unit,
    onSettings: () -> Unit,
) {
    val side: Dp = if (fullscreen) 20.dp else 2.dp
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .then(if (fullscreen) Modifier.windowInsetsPadding(WindowInsets.displayCutout) else Modifier)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = side)) {
            StageButton(Icons.Rounded.KeyboardArrowDown, msg("Minimise", "Verkleinern", "最小化"), 32.dp, onCollapse)
            if (fullscreen) {
                Text(
                    state.current?.title.orEmpty(),
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (hasComments) {
                CommentToggle(settings.commentsOn) { Settings.update { it.copy(commentsOn = !it.commentsOn) } }
            }
            StageButton(Icons.Rounded.Settings, msg("Player settings", "Player-Einstellungen", "再生設定"), 24.dp, onSettings)
        }

        if (!loading) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (fullscreen) 44.dp else 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.align(Alignment.Center),
            ) {
                RoundButton(Icons.Rounded.SkipPrevious, msg("Previous", "Zurück", "前へ"), 48.dp, 28.dp, vm::previous)
                if (state.isBuffering) {
                    Spacer(Modifier.size(64.dp))
                } else {
                    RoundButton(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (state.isPlaying) msg("Pause", "Pause", "一時停止") else msg("Play", "Abspielen", "再生"),
                        64.dp, 40.dp, vm::togglePlayPause,
                    )
                }
                RoundButton(Icons.Rounded.SkipNext, msg("Next", "Weiter", "次へ"), 48.dp, 28.dp, vm::next)
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = side + 12.dp, end = side, bottom = if (fullscreen) 46.dp else 18.dp),
        ) {
            Text(timeText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (state.speed != 1f) {
                Text("  ${state.speed}×".replace(".0×", "×"), color = MontedioYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            if (fullscreen && showsVideo) {
                StageButton(Icons.Rounded.AspectRatio, msg("Fill screen", "Bildschirm füllen", "画面に合わせる"), 22.dp, onZoom, if (zoom) MontedioYellow else Color.White)
            }
            StageButton(
                if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                if (fullscreen) msg("Exit full screen", "Vollbild beenden", "全画面を終了") else msg("Full screen", "Vollbild", "全画面"),
                26.dp, onFullscreen,
            )
        }
    }
}

/** コメント ein/aus – das Markenzeichen von niconico, deshalb direkt auf dem Video. */
@Composable
private fun CommentToggle(on: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (on) MontedioYellow else Color.Black.copy(alpha = 0.5f),
        contentColor = if (on) Navy900 else Color.White,
        border = if (on) null else androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
    ) {
        Text(
            if (on) "コメント ON" else "コメント OFF",
            fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun StageButton(icon: ImageVector, description: String, iconSize: Dp, onClick: () -> Unit, tint: Color = Color.White) {
    IconButton(onClick = onClick) { Icon(icon, description, tint = tint, modifier = Modifier.size(iconSize)) }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, size: Dp, iconSize: Dp, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Color.Black.copy(alpha = 0.4f), contentColor = Color.White, modifier = Modifier.size(size)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, modifier = Modifier.size(iconSize)) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.SkipIndicator(sum: Int) {
    if (sum == 0) return
    val left = sum < 0
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
            .fillMaxHeight()
            .fillMaxWidth(0.36f)
            .clip(if (left) RoundedCornerShape(topEndPercent = 50, bottomEndPercent = 50) else RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50))
            .background(Color.White.copy(alpha = 0.2f)),
    ) {
        Icon(if (left) Icons.Rounded.FastRewind else Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(34.dp))
        Text(msg("${kotlin.math.abs(sum)} s", "${kotlin.math.abs(sum)} s", "${kotlin.math.abs(sum)}秒"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}
