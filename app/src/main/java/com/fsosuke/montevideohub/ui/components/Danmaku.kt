package com.fsosuke.montevideohub.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.fsosuke.montevideohub.data.NicoComment
import kotlinx.coroutines.isActive

private const val SCROLL_MS = 4000L
private const val FIXED_MS = 3000L
private const val LANES = 11

private enum class Place { SCROLL, TOP, BOTTOM }

private class Styled(val c: NicoComment, val index: Int, val color: Color, val scale: Float, val place: Place)

private val namedColors = mapOf(
    "white" to Color.White, "red" to Color(0xFFFF0000), "pink" to Color(0xFFFF8080),
    "orange" to Color(0xFFFFC000), "yellow" to Color(0xFFFFFF00), "green" to Color(0xFF00FF00),
    "cyan" to Color(0xFF00FFFF), "blue" to Color(0xFF0000FF), "purple" to Color(0xFFC000FF),
    "black" to Color.Black,
)

private fun style(c: NicoComment, index: Int): Styled {
    var color = Color.White
    var scale = 1f
    var place = Place.SCROLL
    for (cmd in c.commands) {
        when {
            cmd == "big" -> scale = 1.4f
            cmd == "small" -> scale = 0.7f
            cmd == "ue" -> place = Place.TOP
            cmd == "shita" -> place = Place.BOTTOM
            cmd.startsWith("#") && cmd.length == 7 -> runCatching { color = Color(android.graphics.Color.parseColor(cmd)) }
            cmd in namedColors -> color = namedColors.getValue(cmd)
        }
    }
    return Styled(c, index, color, scale, place)
}

/**
 * niconico-Kommentare, die über das Video fliegen (弾幕).
 * Die Position wird zwischen den Player-Updates pro Bild weitergerechnet, damit es flüssig läuft.
 */
@Composable
fun DanmakuOverlay(
    comments: List<NicoComment>,
    positionMs: Long,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    speed: Float = 1f,
    opacity: Float = 1f,
    scale: Float = 1f,
    ngWords: Set<String> = emptySet(),
    lanes: Int = LANES,
) {
    if (comments.isEmpty()) return
    val styled = remember(comments, ngWords) {
        comments.filter { c -> ngWords.none { c.body.contains(it, ignoreCase = true) } }.mapIndexed { i, c -> style(c, i) }
    }
    val measurer = rememberTextMeasurer(cacheSize = 128)
    var now by remember { mutableLongStateOf(positionMs) }

    LaunchedEffect(positionMs, isPlaying, speed) {
        now = positionMs
        if (!isPlaying) return@LaunchedEffect
        var start = -1L
        while (isActive) {
            withFrameNanos { t ->
                if (start < 0) start = t
                now = positionMs + ((t - start) / 1_000_000 * speed).toLong()
            }
        }
    }

    Canvas(modifier.fillMaxSize().clipToBounds().graphicsLayer { alpha = opacity }) {
        val laneH = size.height / lanes
        val first = lowerBound(styled, now - SCROLL_MS)
        var drawn = 0
        var i = first
        while (i < styled.size && drawn < 40) {
            val s = styled[i]
            i++
            if (s.c.vposMs > now) break
            val age = now - s.c.vposMs
            if (s.place != Place.SCROLL && age > FIXED_MS) continue
            val textStyle = TextStyle(
                color = s.color,
                fontSize = (laneH * 0.72f * s.scale * scale).toSp(),
                fontWeight = FontWeight.Bold,
                shadow = Shadow(if (s.color == Color.Black) Color.White else Color.Black, Offset(1.5f, 1.5f), 3f),
            )
            val layout = measurer.measure(s.c.body, textStyle, maxLines = 1)
            val w = layout.size.width.toFloat()
            val (x, y) = when (s.place) {
                Place.SCROLL -> {
                    val progress = age.toFloat() / SCROLL_MS
                    (size.width - progress * (size.width + w)) to (s.index % lanes) * laneH
                }
                Place.TOP -> (size.width - w) / 2 to (s.index % 3) * laneH
                Place.BOTTOM -> (size.width - w) / 2 to size.height - (1 + s.index % 3) * laneH
            }
            drawText(layout, topLeft = Offset(x, y))
            drawn++
        }
    }
}

/** Erster Index mit vposMs >= from (Liste ist nach Zeit sortiert). */
private fun lowerBound(list: List<Styled>, from: Long): Int {
    var lo = 0
    var hi = list.size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (list[mid].c.vposMs < from) lo = mid + 1 else hi = mid
    }
    return lo
}

/** Kommentardichte über die Laufzeit (0..1) – für die „盛り上がり“-Kurve über der Zeitleiste. */
fun commentDensity(comments: List<NicoComment>, durationMs: Long, buckets: Int = 80): FloatArray {
    if (comments.size < 20 || durationMs <= 0) return FloatArray(0)
    val raw = FloatArray(buckets)
    comments.forEach { c ->
        val i = (c.vposMs * buckets / durationMs).toInt()
        if (i in 0 until buckets) raw[i] += 1f
    }
    val smooth = FloatArray(buckets) { i ->
        (raw[maxOf(0, i - 1)] + raw[i] * 2 + raw[minOf(buckets - 1, i + 1)]) / 4
    }
    val max = smooth.max().takeIf { it > 0 } ?: return FloatArray(0)
    return FloatArray(buckets) { smooth[it] / max }
}
