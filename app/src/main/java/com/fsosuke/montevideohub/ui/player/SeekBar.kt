package com.fsosuke.montevideohub.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.fsosuke.montevideohub.playback.PlayerProgress
import com.fsosuke.montevideohub.ui.msg
import com.fsosuke.montevideohub.ui.theme.MontedioYellow

/**
 * Zeitleiste mit Puffer-Anzeige und – bei niconico – der Kurve, an welchen Stellen am meisten
 * kommentiert wurde. [active] = Bedienelemente sichtbar (Kurve und Griff erscheinen).
 */
@Composable
fun VideoSeekBar(
    progress: PlayerProgress,
    density: FloatArray,
    active: Boolean,
    onScrub: (Float?) -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val duration by rememberUpdatedState(progress.durationMs)
    val current by rememberUpdatedState(progress.fraction)
    val fraction = drag ?: progress.fraction

    fun update(v: Float?) {
        drag = v
        onScrub(v)
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(28.dp)
            .semantics {
                contentDescription = msg("Seek bar", "Zeitleiste", "シークバー")
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                setProgress { v -> onSeek((v * duration).toLong()); true }
            }
            .pointerInput(Unit) {
                detectTapGestures { o -> if (duration > 0) onSeek((o.x / size.width * duration).toLong()) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { update(current) },
                    onDragEnd = {
                        drag?.let { if (duration > 0) onSeek((it * duration).toLong()) }
                        update(null)
                    },
                    onDragCancel = { update(null) },
                ) { change, dx ->
                    change.consume()
                    update(((drag ?: current) + dx / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        val thick = (if (active) 4.dp else 2.dp).toPx()
        val y = size.height - thick
        if (active && density.isNotEmpty()) {
            val h = size.height - thick - 4.dp.toPx()
            val step = size.width / (density.size - 1)
            val path = Path().apply {
                moveTo(0f, y)
                density.forEachIndexed { i, v -> lineTo(i * step, y - v * h) }
                lineTo(size.width, y)
                close()
            }
            drawPath(path, Color.White.copy(alpha = 0.28f))
        }
        val r = CornerRadius(thick / 2)
        drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(0f, y), Size(size.width, thick), r)
        if (progress.durationMs > 0) {
            val buffered = (progress.bufferedMs.toFloat() / progress.durationMs).coerceIn(0f, 1f)
            drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(0f, y), Size(size.width * buffered, thick), r)
        }
        drawRoundRect(MontedioYellow, Offset(0f, y), Size(size.width * fraction, thick), r)
        if (active) {
            val radius = (if (drag != null) 9.dp else 6.dp).toPx()
            drawCircle(MontedioYellow, radius, Offset((size.width * fraction).coerceIn(radius, size.width - radius), y + thick / 2 - radius / 3))
        }
    }
}
