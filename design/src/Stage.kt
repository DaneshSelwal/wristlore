package io.github.daneshselwal.wristlore.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** What the sky of a screen holds: a watch on its wheel, a progress arc, or just a title. */
enum class Scene { Watch, Arc, Strip }

/** Measures of a sky. All positions are from its top left. */
@Immutable
data class StageShape(
    val scene: Scene, val width: Dp, val height: Dp, val horizon: Dp,
    val centerX: Dp, val centerY: Dp, val radius: Dp, val orbit: Dp,
)

fun watchStage(width: Dp, screenHeight: Dp, topInset: Dp): StageShape {
    val r = minOf(width * .355f, screenHeight * .172f, 190.dp).coerceAtLeast(84.dp)
    val orbit = r + 29.dp
    val cy = topInset + 66.dp + orbit
    return StageShape(Scene.Watch, width, cy + r + 22.dp, cy + r * .52f, width / 2, cy, r, orbit)
}

fun arcStage(width: Dp, topInset: Dp): StageShape {
    val orbit = minOf(150.dp, width / 2 - 40.dp)
    val cy = topInset + 70.dp + orbit
    return StageShape(Scene.Arc, width, cy + 44.dp, cy + 10.dp, width / 2, cy, 0.dp, orbit)
}

fun stripStage(width: Dp, topInset: Dp, titleHeight: Dp): StageShape {
    val h = topInset + 78.dp + titleHeight
    return StageShape(Scene.Strip, width, h, h - 26.dp, width / 2, 0.dp, 0.dp, 0.dp)
}

/**
 * Day or night, as a wheel that only turns forward: even whole turns are day, odd ones night.
 * [night] runs from 0 (day) to 1 (night) and back.
 */
@Stable
class Daylight(startAtNight: Boolean) {
    private val turn = Animatable(if (startAtNight) 1f else 0f)
    internal val phase: Float get() = turn.value
    val night: Float get() = (turn.value % 2f).let { if (it <= 1f) it else 2f - it }
    /** True once the ground and the text have gone dark. */
    val dark: Boolean by derivedStateOf { night > .375f }
    val settledAtNight: Boolean get() = turn.targetValue.roundToInt() % 2 == 1

    internal suspend fun hold(at: Float) = turn.snapTo(at)
    internal suspend fun settleAt(whole: Float) { turn.animateTo(whole, tween(700, easing = FastOutSlowInEasing)) }

    suspend fun settle(night: Boolean) {
        val now = turn.targetValue.roundToInt()
        settleAt((if ((now % 2 == 1) == night) now else now + 1).toFloat())
    }
}

private val SunColor = Color(0xFFFFA733)
private val MoonColor = Color(0xFFE9E2F2)
private val StarColor = Color(0xFFFFF3D6)
private const val FIRST = -135f

/** Sky, stars, wheel and land. [position] can sit between two worlds; the two scenes then blend. */
@Composable
fun Sky(
    shape: StageShape, daylight: Daylight, worldAt: (Int) -> World,
    position: () -> Float = { 0f }, progress: () -> Float = { 0f }, modifier: Modifier = Modifier,
) {
    Canvas(modifier.size(shape.width, shape.height).clipToBounds()) {
        val p = position()
        val left = floor(p).toInt()
        val right = ceil(p).toInt()
        val between = p - left
        land(shape, worldAt(left), daylight, (p - left) * 60f, progress())
        if (right != left && between > .001f) {
            drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint().apply { alpha = between })
            land(shape, worldAt(right), daylight, (p - right) * 60f, progress())
            drawContext.canvas.restore()
        }
    }
}

/** Colour of the ground for the whole page, in step with [Sky]. */
fun groundColor(daylight: Daylight, worldAt: (Int) -> World, position: Float): Color {
    val left = floor(position).toInt()
    return mix(worldAt(left).light(daylight.night).ground, worldAt(ceil(position).toInt()).light(daylight.night).ground, position - left)
}

private fun DrawScope.land(shape: StageShape, world: World, daylight: Daylight, shift: Float, progress: Float) {
    val night = daylight.night
    val c = world.light(night)
    val w = size.width
    val horizon = shape.horizon.toPx()
    drawRect(Brush.verticalGradient(listOf(c.top, c.low), 0f, horizon))
    val stars = smooth(.45f, 1f, night)
    if (stars > 0f) for (i in 0 until 46) {
        val at = Offset((hash(i * 3.0 + 1) * w).toFloat(), (hash(i * 3.0 + 2) * horizon * .9).toFloat())
        val glow = stars * (.35f + .6f * hash(i + 90.0).toFloat())
        if (i % 6 == 0) {   // four-pointed, like the stars on the faces
            drawRect(StarColor, at - Offset(3.5.dp.toPx(), .6.dp.toPx()), Size(7.dp.toPx(), 1.2.dp.toPx()), glow)
            drawRect(StarColor, at - Offset(.6.dp.toPx(), 3.5.dp.toPx()), Size(1.2.dp.toPx(), 7.dp.toPx()), glow)
        } else drawCircle(StarColor, (.7f + hash(i * 3.0 + 3).toFloat() * .9f).dp.toPx(), at, glow)
    }
    val center = Offset(shape.centerX.toPx(), shape.centerY.toPx())
    val orbit = shape.orbit.toPx()
    fun on(degrees: Float): Offset {
        val a = degrees * PI / 180
        return center + Offset((orbit * cos(a)).toFloat(), (orbit * sin(a)).toFloat())
    }
    when (shape.scene) {
        Scene.Watch -> {
            drawCircle(c.ink, orbit, center, .24f, Stroke(1.2.dp.toPx()))
            sun(on(FIRST + 180 * daylight.phase))
            moon(on(FIRST + 180 * daylight.phase + 180))
        }
        Scene.Arc -> {
            val box = Size(orbit * 2, orbit * 2)
            val corner = center - Offset(orbit, orbit)
            val line = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
            val done = progress.coerceIn(0f, 1f)
            drawArc(c.ink, 180f, 180f, false, corner, box, .24f, line)
            if (done > 0f) drawArc(c.accent, 180f, 180f * done, false, corner, box, 1f, line)
            on(180 + 180 * done).let { if (night > .5f) moon(it) else sun(it) }
        }
        Scene.Strip -> {}
    }
    val strip = shape.scene == Scene.Strip
    val soft = if (world.land == Land.Peaks || world.land == Land.Roofs || world.land == Land.Clouds) Land.Hills else world.land
    ridgeLine(c.far, horizon - 6.dp.toPx(), if (strip) 44f else 66f, world.land, world.seed, shift * .5f)
    ridgeLine(c.near, horizon + 4.dp.toPx(), if (strip) 24f else 34f, world.land, world.seed + .37, shift)
    ridgeLine(c.ground, horizon + 12.dp.toPx(), 12f, soft, world.seed + .7, 0f)
}

private fun DrawScope.ridgeLine(color: Color, base: Float, tall: Float, land: Land, seed: Double, shift: Float) {
    val path = Path().apply {
        moveTo(0f, size.height)
        val step = 2.dp.toPx()
        var x = 0f
        while (x <= size.width + step) {
            lineTo(x, base - (tall.dp.toPx() * ridge(land, seed, (x / density + shift) / 400.0)).toFloat())
            x += step
        }
        lineTo(size.width + step, size.height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.sun(at: Offset) {
    drawCircle(SunColor, 25.dp.toPx(), at, .32f)
    drawCircle(SunColor, 16.dp.toPx(), at)
}

private fun DrawScope.moon(at: Offset) {
    drawCircle(MoonColor, 25.dp.toPx(), at, .16f)
    val full = Path().apply { addOval(Rect(at, 16.dp.toPx())) }
    val bite = Path().apply { addOval(Rect(at + Offset(6.5.dp.toPx(), (-5).dp.toPx()), 14.dp.toPx())) }
    drawPath(Path().apply { op(full, bite, PathOperation.Difference) }, MoonColor)
}

/** Lets a finger that starts on the sun (or moon) turn the wheel. Everything else passes through. */
fun Modifier.turnsTheSun(shape: StageShape, daylight: Daylight, scope: CoroutineScope, onTurned: (Boolean) -> Unit): Modifier =
    pointerInput(shape, daylight) {
        val center = Offset(shape.centerX.toPx(), shape.centerY.toPx())
        val orbit = shape.orbit.toPx()
        val body = center + Offset((orbit * cos(FIRST * PI / 180)).toFloat(), (orbit * sin(FIRST * PI / 180)).toFloat())
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if ((down.position - body).getDistance() > 34.dp.toPx()) return@awaitEachGesture
            down.consume()
            val start = daylight.phase.roundToInt()
            var moved = false
            var turned = 0f
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                if (!change.pressed) break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                if (!moved) continue
                val angle = atan2(change.position.y - center.y, change.position.x - center.x) * 180 / PI.toFloat()
                val degrees = (angle - FIRST + 720) % 360
                turned = if (degrees > 270) 0f else (degrees / 180).coerceAtMost(1f)   // no turning backwards
                val at = start + turned
                scope.launch { daylight.hold(at) }
            }
            val go = !moved || turned > .25f
            onTurned((start % 2 == 1) != go)
            scope.launch { daylight.settleAt((if (go) start + 1 else start).toFloat()) }
        }
    }

/** The same switch for TalkBack and keyboards, sitting on the sun. */
@Composable
fun BoxScope.SunSwitch(shape: StageShape, daylight: Daylight, settle: (Boolean) -> Unit) {
    val night = daylight.settledAtNight
    val a = FIRST * PI / 180
    Box(
        Modifier
            .offset(shape.centerX + shape.orbit * cos(a).toFloat() - 28.dp, shape.centerY + shape.orbit * sin(a).toFloat() - 28.dp)
            .size(56.dp).clip(CircleShape)
            .toggleable(night, role = Role.Switch) { settle(it) }
            .semantics { contentDescription = "Night" },
    )
}

/** The watch itself: a rim, a crown and whatever is behind the glass. */
@Composable
fun Lens(diameter: Dp, rim: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.size(diameter).drawBehind {
            val r = size.minDimension / 2
            rotate(-24f) {
                drawRoundRect(rim, Offset(center.x + r + 2.dp.toPx(), center.y - r * .15f), Size(10.dp.toPx(), r * .3f), CornerRadius(4.dp.toPx()))
            }
            drawCircle(rim, r + 5.dp.toPx())
        },
    ) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.Black), content = content)
    }
}

/** Light running round the rim: install progress, or the battery. */
@Composable
fun BoxScope.RimRing(shape: StageShape, amount: Float, color: Color, label: String) {
    val pad = 3.dp
    Canvas(
        Modifier.offset(shape.centerX - shape.radius - pad, shape.centerY - shape.radius - pad).size((shape.radius + pad) * 2)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(amount.coerceIn(0f, 1f), 0f..1f)
            },
    ) {
        drawArc(color, -90f, 360f * amount.coerceIn(0f, 1f), false, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Puts [content] of [diameter] at the middle of the wheel. */
@Composable
fun BoxScope.AtCenter(shape: StageShape, content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.offset { IntOffset((shape.centerX - shape.radius).toPx().roundToInt(), (shape.centerY - shape.radius).toPx().roundToInt()) }
            .size(shape.radius * 2),
        content = content,
    )
}
