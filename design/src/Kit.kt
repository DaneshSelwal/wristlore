package io.github.daneshselwal.wristlore.design

import android.graphics.Typeface
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LocalLight = compositionLocalOf { Worlds.Unknown.light(0f) }

object Wrist {
    /** Colours of this moment. */
    val light: Light @Composable @ReadOnlyComposable get() = LocalLight.current
}

private fun condensed(weight: Int) = FontFamily(Typeface.create(Typeface.create("sans-serif-condensed", Typeface.NORMAL), weight, false))

/** The heavy condensed voice of the watch faces: names, titles and numbers. */
val Display: FontFamily = condensed(900)
val Headline: FontFamily = condensed(700)

@Composable
fun WristTheme(light: Light, content: @Composable () -> Unit) {
    val scheme = (if (light.dark) darkColorScheme() else lightColorScheme()).copy(
        primary = light.accent, onPrimary = light.onAccent, secondary = light.accent, onSecondary = light.onAccent,
        background = light.ground, onBackground = light.ink, surface = light.ground, onSurface = light.ink,
        surfaceVariant = light.ground, onSurfaceVariant = light.muted, outline = light.muted, outlineVariant = light.line,
        surfaceContainer = light.ground, surfaceContainerLow = light.ground, surfaceContainerHigh = light.ground,
        surfaceContainerHighest = light.ground, surfaceContainerLowest = light.ground, surfaceTint = light.ground, error = light.accent,
    )
    val base = Typography()
    MaterialTheme(
        colorScheme = scheme,
        typography = base.copy(
            headlineSmall = base.headlineSmall.copy(fontFamily = Headline, fontSize = 24.sp),
            bodyLarge = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 23.sp, letterSpacing = 0.sp),
            bodyMedium = base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.sp),
            labelLarge = base.labelLarge.copy(fontSize = 15.sp, letterSpacing = 0.sp),
        ),
    ) {
        CompositionLocalProvider(LocalLight provides light, LocalContentColor provides light.ink, content = content)
    }
}

/** True when the phone is set to remove animations. */
@Composable
fun stillPictures(): Boolean {
    val ctx = LocalContext.current
    return remember { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

// ---------------------------------------------------------------- text

@Composable
fun Title(text: String, modifier: Modifier = Modifier, size: TextUnit = 44.sp, color: Color = Wrist.light.ink) =
    Text(text, modifier.semantics { heading() }, color = color, style = TextStyle(fontFamily = Display, fontSize = size, lineHeight = size, letterSpacing = (-.4).sp, lineBreak = LineBreak.Heading))

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, color = Wrist.light.ink, style = TextStyle(fontFamily = Headline, fontSize = 22.sp, lineHeight = 26.sp))

/** A number in the voice of the watch. */
@Composable
fun Figure(text: String, size: TextUnit = 24.sp, color: Color = Wrist.light.ink, modifier: Modifier = Modifier) =
    Text(text, modifier, color = color, style = TextStyle(fontFamily = if (size.value > 40) Display else Headline, fontSize = size, lineHeight = size, fontFeatureSettings = "tnum"))

@Composable
fun Say(text: String, modifier: Modifier = Modifier, color: Color = Wrist.light.ink) =
    Text(text, modifier, color = color, fontSize = 16.sp, lineHeight = 23.sp)

@Composable
fun Aside(text: String, modifier: Modifier = Modifier, color: Color = Wrist.light.muted) =
    Text(text, modifier, color = color, fontSize = 14.sp, lineHeight = 20.sp)

// ---------------------------------------------------------------- icons

@Composable
fun Glyph(mark: Mark, size: Dp = 24.dp, color: Color = LocalContentColor.current, modifier: Modifier = Modifier) {
    val unit = with(LocalDensity.current) { size.toPx() / 24f }
    val path = remember(mark, unit) { Path().apply { addPath(mark.path); transform(Matrix().apply { scale(unit, unit) }) } }
    Canvas(modifier.size(size)) { drawPath(path, color, style = Stroke(1.7f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
}

@Composable
fun Disc(mark: Mark, on: Boolean = false, size: Dp = 42.dp) {
    val c = Wrist.light
    Box(Modifier.size(size).clip(CircleShape).background(if (on) c.accent else c.raised), Alignment.Center) {
        Glyph(mark, size * .52f, if (on) c.onAccent else c.ink)
    }
}

@Composable
fun MarkButton(mark: Mark, label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }.alpha(if (enabled) 1f else .35f),
        Alignment.Center,
    ) { Glyph(mark, color = Wrist.light.ink) }
}

// ---------------------------------------------------------------- buttons

private val Stadium = RoundedCornerShape(50)

/** The one filled button of a screen. */
@Composable
fun MainButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, mark: Mark? = null, onClick: () -> Unit) {
    val c = Wrist.light
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else .45f).clip(Stadium).background(c.accent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 22.dp, vertical = 10.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (mark != null) Glyph(mark, 20.dp, c.onAccent)
        Text(text, color = c.onAccent, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun QuietButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, mark: Mark? = null, onClick: () -> Unit) {
    val c = Wrist.light
    Row(
        modifier.alpha(if (enabled) 1f else .45f).clip(Stadium).background(c.raised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 8.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (mark != null) Glyph(mark, 20.dp, c.ink)
        Text(text, color = c.ink, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }
}

@Composable
fun WordButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Wrist.light.accent, onClick: () -> Unit) {
    Box(
        modifier.alpha(if (enabled) 1f else .45f).clip(Stadium).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).widthIn(min = 48.dp).padding(horizontal = 12.dp),
        Alignment.Center,
    ) { Text(text, color = color, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold) }
}

// ---------------------------------------------------------------- rows

/** Icon, title, one line of help and an arrow (or your own [trailing] piece). */
@Composable
fun LineRow(
    title: String, sub: String? = null, mark: Mark? = null, enabled: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null, onClick: (() -> Unit)? = null,
) {
    val c = Wrist.light
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else .45f).heightIn(min = 60.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark != null) { Disc(mark); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
            if (!sub.isNullOrEmpty()) Aside(sub)
        }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
        else if (onClick != null) { Spacer(Modifier.width(12.dp)); Glyph(Mark.Next, 20.dp, c.muted) }
    }
}

/** The whole row is the switch. */
@Composable
fun SwitchRow(title: String, sub: String? = null, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = Wrist.light
    Row(
        Modifier.fillMaxWidth().toggleable(checked, enabled, Role.Switch, onChange)
            .alpha(if (enabled) 1f else .45f).heightIn(min = 60.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, color = c.ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
            if (!sub.isNullOrEmpty()) Aside(sub)
        }
        SwitchShape(checked)
    }
}

@Composable
fun SwitchShape(checked: Boolean) {
    val c = Wrist.light
    Box(
        Modifier.size(52.dp, 30.dp).clip(Stadium)
            .then(if (checked) Modifier.background(c.accent) else Modifier.background(c.raised).border(2.dp, c.muted, Stadium)),
        Alignment.CenterStart,
    ) { Box(Modifier.offset(x = if (checked) 28.dp else 6.dp).size(18.dp).clip(CircleShape).background(if (checked) c.onAccent else c.muted)) }
}

/** Warning icon with plain words. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        Glyph(Mark.Alert, 20.dp, Wrist.light.accent)
        Spacer(Modifier.width(10.dp))
        Aside(text)
    }
}

/** Numbered steps, only for things done in order. */
@Composable
fun StepsList(steps: List<String>) {
    Column {
        steps.forEachIndexed { i, s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Figure("${i + 1}", 24.sp, modifier = Modifier.widthIn(min = 30.dp))
                Say(s)
            }
        }
    }
}

/** Name on the left, value on the right, a hairline below. */
@Composable
fun Fact(name: String, value: String, valueColor: Color = Wrist.light.muted) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(16.dp)) {
            Text(name, Modifier.weight(1f), fontSize = 16.sp, lineHeight = 21.sp, color = Wrist.light.ink)
            Text(value, fontSize = 16.sp, lineHeight = 21.sp, color = valueColor, textAlign = TextAlign.End)
        }
        Hairline()
    }
}

@Composable
fun Hairline() {
    val line = Wrist.light.line
    Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawRect(line) }
}

// ---------------------------------------------------------------- choices

@Composable
fun <T> Segments(options: List<Pair<T, String>>, selected: T, enabled: Boolean = true, onSelect: (T) -> Unit) {
    val c = Wrist.light
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.raised).padding(4.dp).selectableGroup()) {
        options.forEach { (key, label) ->
            val on = key == selected
            Box(
                Modifier.weight(label.length + 4f).clip(RoundedCornerShape(20.dp)).background(if (on) c.ink else Color.Transparent)
                    .selectable(on, enabled, Role.RadioButton) { onSelect(key) }.heightIn(min = 44.dp).padding(horizontal = 2.dp),
                Alignment.Center,
            ) {
                Text(label, color = if (on) c.ground else c.ink, fontSize = 14.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

class Pick<T>(val key: T, val label: String, val mark: Mark? = null, val swatch: Brush? = null)

/** Round, labelled choices that scroll sideways to the screen edge ([bleed] is the page margin). */
@Composable
fun <T> PickRail(picks: List<Pick<T>>, selected: T, enabled: Boolean = true, bleed: Dp = 24.dp, onSelect: (T) -> Unit) {
    val c = Wrist.light
    Row(Modifier.bleed(bleed).horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = bleed - 6.dp)) {
        picks.forEach { p ->
            val on = p.key == selected
            Column(
                Modifier.clip(RoundedCornerShape(22.dp)).selectable(on, enabled, Role.RadioButton) { onSelect(p.key) }
                    .widthIn(min = 62.dp).padding(horizontal = 4.dp, vertical = 8.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
            ) {
                val ring = if (on && p.swatch != null) Modifier.border(3.dp, c.ink, CircleShape) else Modifier
                Box(ring.padding(if (p.swatch != null) 5.dp else 0.dp).size(44.dp).clip(CircleShape)
                    .background(p.swatch ?: SolidColor(if (on) c.accent else c.raised))
                    .then(if (p.swatch != null) Modifier.border(1.dp, c.muted, CircleShape) else Modifier), Alignment.Center) {
                    if (p.mark != null) Glyph(p.mark, 22.dp, if (on) c.onAccent else c.ink)
                }
                Text(p.label, color = if (on) c.ink else c.muted, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

// ---------------------------------------------------------------- waiting

/** A small sun circling a ring. */
@Composable
fun Waiting(label: String, modifier: Modifier = Modifier) {
    val c = Wrist.light
    val still = stillPictures()
    val turn = rememberInfiniteTransition(label = "waiting")
    val angle by turn.animateFloat(0f, 360f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "sun")
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Canvas(Modifier.size(38.dp).clearAndSetSemantics {}) {
            val r = size.minDimension / 2 - 6.dp.toPx()
            drawCircle(c.muted, r, alpha = .4f, style = Stroke(1.5.dp.toPx()))
            val a = Math.toRadians((if (still) 0f else angle) - 90.0)
            drawCircle(Color(0xFFFFA733), 5.dp.toPx(), center + Offset((r * Math.cos(a)).toFloat(), (r * Math.sin(a)).toFloat()))
        }
        Say(label, Modifier.weight(1f))
    }
}

// ---------------------------------------------------------------- places

class Place<T>(val key: T, val label: String, val mark: Mark)

@Composable
fun <T> PlacesBar(places: List<Place<T>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val c = Wrist.light
    Row(
        modifier.fillMaxWidth().background(c.ground).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 10.dp, vertical = 6.dp).selectableGroup(),
        Arrangement.Center,
    ) {
        places.forEach { p ->
            val on = p.key == selected
            Column(
                Modifier.weight(1f).widthIn(max = 140.dp).clip(RoundedCornerShape(24.dp)).selectable(on, role = Role.Tab) { onSelect(p.key) }.padding(vertical = 4.dp),
                Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(if (on) c.ink else Color.Transparent), Alignment.Center) {
                    Glyph(p.mark, 24.dp, if (on) c.ground else c.muted)
                }
                Text(p.label, color = if (on) c.ink else c.muted, fontSize = 13.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

// ---------------------------------------------------------------- sheet

/** The top edge is the curve of a horizon. */
private val HorizonShape = GenericShape { size, _ ->
    val dip = size.width * .085f
    moveTo(0f, dip)
    quadraticTo(size.width / 2, -dip, size.width, dip)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HorizonSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = Wrist.light
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = HorizonShape, containerColor = c.ground, contentColor = c.ink, tonalElevation = 0.dp, dragHandle = null,
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .86f)
                .verticalScroll(rememberScrollState()).padding(PaddingValues(24.dp, 44.dp, 24.dp, 28.dp)),
            Arrangement.spacedBy(14.dp), content = content,
        )
    }
}
