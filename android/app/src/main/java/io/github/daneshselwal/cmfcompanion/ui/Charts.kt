package io.github.daneshselwal.cmfcompanion.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.cmfcompanion.data.SleepStageRow
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Wrist
import kotlin.math.cos
import kotlin.math.max

/**
 * Time series as a line with dots. [points] are (unix seconds, value); x spans [from, to].
 * Gaps longer than [gapSec] break the line.
 */
@Composable
fun TimeChart(
    points: List<Pair<Long, Float>>,
    from: Long,
    to: Long,
    color: Color,
    modifier: Modifier = Modifier.fillMaxWidth().height(140.dp),
    yMin: Float? = null,
    yMax: Float? = null,
    gapSec: Long = 3 * 3600,
) {
    if (points.isEmpty()) {
        Box(modifier.heightIn(min = 60.dp), contentAlignment = Alignment.CenterStart) { Aside("No readings in this period.") }
        return
    }
    val grid = Wrist.light.line
    val lo = yMin ?: (points.minOf { it.second } - 5f)
    val hi = yMax ?: (points.maxOf { it.second } + 5f)
    Column {
        Canvas(modifier) {
            val span = max(1L, to - from).toFloat()
            val range = max(1f, hi - lo)
            fun x(t: Long) = (t - from) / span * size.width
            fun y(v: Float) = size.height - (v - lo) / range * size.height
            for (i in 0..3) {
                val gy = size.height * i / 3f
                drawLine(grid, Offset(0f, gy), Offset(size.width, gy), 1.dp.toPx())
            }
            val path = Path()
            var prev: Long? = null
            for ((t, v) in points) {
                if (prev == null || t - prev > gapSec) path.moveTo(x(t), y(v)) else path.lineTo(x(t), y(v))
                prev = t
            }
            drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            if (points.size < 60) points.forEach { (t, v) -> drawCircle(color, 3.5.dp.toPx(), Offset(x(t), y(v))) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Aside("Scale ${lo.toInt()} to ${hi.toInt()}")
        }
    }
}

/** Bars with labels underneath; the last bar is the strongest. A dotted line marks the goal. */
@Composable
fun Bars(values: List<Float>, labels: List<String>, color: Color, goal: Float? = null, modifier: Modifier = Modifier.fillMaxWidth().height(120.dp)) {
    val mark = Wrist.light.muted
    val top = max(values.maxOrNull() ?: 0f, goal ?: 0f).coerceAtLeast(1f)
    Column {
        Canvas(modifier) {
            val n = max(1, values.size)
            val slot = size.width / n
            val bw = slot * 0.55f
            values.forEachIndexed { i, v ->
                val h = v / top * size.height
                drawRoundRect(
                    if (i == values.lastIndex) color else color.copy(alpha = 0.45f),
                    Offset(i * slot + (slot - bw) / 2, size.height - h), Size(bw, h), CornerRadius(bw / 2, bw / 2),
                )
            }
            goal?.let {
                val gy = size.height - it / top * size.height
                drawLine(mark, Offset(0f, gy), Offset(size.width, gy), 2.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(1f, 6.dp.toPx())))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { Text(it, Modifier.weight(1f), color = Palette.Dim, fontSize = 13.sp, maxLines = 1, softWrap = false, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
}

/** Sleep stages and zones are steps of one colour, strongest first, always next to their names. */
fun shade(accent: Color, step: Int): Color = accent.copy(alpha = listOf(1f, .7f, .48f, .3f, .18f).getOrElse(step) { .18f })

/** Watch codes: 1 deep, 2 core, 3 REM, anything else awake. */
fun stageShade(accent: Color, stage: Int): Color = shade(accent, when (stage) { 1 -> 0; 2 -> 1; 3 -> 2; else -> 3 })

/** Sleep stages as a stepped timeline (awake on top, deep at the bottom). */
@Composable
fun Hypnogram(stages: List<SleepStageRow>, start: Long, end: Long, modifier: Modifier = Modifier.fillMaxWidth().height(110.dp)) {
    val accent = Wrist.light.accent
    Canvas(modifier) {
        val span = max(1L, end - start).toFloat()
        val rowH = size.height / 4f
        fun level(stage: Int) = when (stage) { 1 -> 3; 2 -> 2; 3 -> 1; else -> 0 }
        for (s in stages) {
            val x0 = (s.ts - start) / span * size.width
            val w = max(2f, s.duration / span * size.width)
            drawRoundRect(stageShade(accent, s.stage), Offset(x0, level(s.stage) * rowH + 2f), Size(w, rowH - 4f), CornerRadius(rowH / 3))
        }
    }
}

/** A GPS route drawn to scale (no map tiles: works offline, sends location nowhere). */
@Composable
fun RouteMap(points: List<Pair<Double, Double>>, color: Color, modifier: Modifier = Modifier.fillMaxWidth().height(220.dp)) {
    if (points.size < 2) {
        Box(modifier, contentAlignment = Alignment.Center) { Aside("No route recorded.") }
        return
    }
    val end = Wrist.light.ink
    val paper = Wrist.light.ground
    Canvas(modifier) {
        val lat0 = Math.toRadians(points.map { it.first }.average())
        val xs = points.map { it.second * cos(lat0) }
        val ys = points.map { it.first }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val scale = minOf(size.width / max(1e-9, maxX - minX), size.height / max(1e-9, maxY - minY)) * 0.9
        val ox = (size.width - (maxX - minX) * scale) / 2
        val oy = (size.height - (maxY - minY) * scale) / 2
        fun px(i: Int) = Offset((ox + (xs[i] - minX) * scale).toFloat(), (size.height - oy - (ys[i] - minY) * scale).toFloat())
        val path = Path().apply { moveTo(px(0).x, px(0).y); for (i in 1 until points.size) lineTo(px(i).x, px(i).y) }
        drawPath(path, color, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(end, 8.dp.toPx(), px(0))
        drawCircle(paper, 4.5.dp.toPx(), px(0))
        drawCircle(end, 8.dp.toPx(), px(points.lastIndex))
    }
}

/** One bar split into shares, then a line for each: name, range, percent. */
@Composable
fun Shares(rows: List<Share>) {
    val accent = Wrist.light.accent
    val empty = Wrist.light.raised
    val total = rows.sumOf { it.amount.toDouble() }.toFloat()
    Canvas(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))) {
        drawRect(empty)
        if (total > 0f) {
            var x = 0f
            rows.forEachIndexed { i, r ->
                val w = size.width * r.amount / total
                if (w > 0f) drawRect(shade(accent, i), Offset(x, 0f), Size((w - 2.dp.toPx()).coerceAtLeast(1f), size.height))
                x += w
            }
        }
    }
    rows.forEachIndexed { i, r ->
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Canvas(Modifier.size(12.dp)) { drawCircle(shade(accent, i)) }
            Text(r.name, Modifier.weight(1f), fontSize = 16.sp, lineHeight = 21.sp)
            Aside(r.range)
            Text(r.value, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
        }
    }
}

class Share(val name: String, val range: String, val value: String, val amount: Float)

/** A small line for a row: shape only, no axes. */
@Composable
fun Spark(points: List<Pair<Long, Float>>, from: Long, to: Long) {
    val color = Wrist.light.accent
    if (points.size < 2) return
    Canvas(Modifier.size(92.dp, 36.dp)) {
        val lo = points.minOf { it.second }
        val range = (points.maxOf { it.second } - lo).coerceAtLeast(1f)
        val span = (to - from).coerceAtLeast(1).toFloat()
        val path = Path()
        var last = 0L
        points.forEachIndexed { i, (t, v) ->
            val x = (t - from) / span * size.width
            val y = size.height * (.92f - .84f * (v - lo) / range)
            if (i == 0 || t - last > 3 * 3600) path.moveTo(x, y) else path.lineTo(x, y)
            last = t
        }
        drawPath(path, color, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
