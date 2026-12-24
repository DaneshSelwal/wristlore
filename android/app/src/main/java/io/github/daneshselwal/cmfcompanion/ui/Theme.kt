package io.github.daneshselwal.cmfcompanion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Daylight
import io.github.daneshselwal.wristlore.design.Heading
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.MarkButton
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.StripPage
import io.github.daneshselwal.wristlore.design.SwitchRow
import io.github.daneshselwal.wristlore.design.Waiting
import io.github.daneshselwal.wristlore.design.World
import io.github.daneshselwal.wristlore.design.Worlds
import io.github.daneshselwal.wristlore.design.Wrist
import io.github.daneshselwal.wristlore.design.WristTheme
import io.github.daneshselwal.wristlore.design.light

// The main app on top of the shared kit in design/src. See docs/REDESIGN.md.

/** Short names for the colours of the moment. */
object Palette {
    val Text: Color @Composable @ReadOnlyComposable get() = Wrist.light.ink
    val Dim: Color @Composable @ReadOnlyComposable get() = Wrist.light.muted
    val Accent: Color @Composable @ReadOnlyComposable get() = Wrist.light.accent
}

/** The world of the face on the watch, the state of the sun, and the way back. Set once in App. */
val LocalWorld = compositionLocalOf { Worlds.Unknown }
val LocalDaylight = staticCompositionLocalOf { Daylight(false) }
val LocalBack = compositionLocalOf<(() -> Unit)?> { null }

/** [mode] is the saved choice: "light", "dark" or "system". */
@Composable
fun AppTheme(mode: String, world: World, content: @Composable () -> Unit) {
    val night = when (mode) { "dark" -> true; "system" -> isSystemInDarkTheme(); else -> false }
    val daylight = remember { Daylight(night) }
    LaunchedEffect(night) { daylight.settle(night) }
    WristTheme(world.light(if (daylight.dark) 1f else 0f)) {
        CompositionLocalProvider(LocalWorld provides world, LocalDaylight provides daylight, content = content)
    }
}

/** A page with a short sky. It gets a back arrow when there is somewhere to go back to. */
@Composable
fun Screen(title: String, content: @Composable ColumnScope.() -> Unit) =
    StripPage(title, LocalDaylight.current, LocalWorld.current, LocalBack.current, ground = content)

/** What the app is doing, or the result of the last thing it did. Read aloud when it changes. */
@Composable
fun StatusLine(vm: WatchViewModel) = StatusText(vm.busy, vm.status, vm.faceProgress)

@Composable
fun StatusText(busy: Boolean, status: String, percent: Int? = null) {
    val aloud = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when {
        percent != null -> Waiting("$percent%. ${status.ifEmpty { "Sending the face…" }} Keep the watch close.")
        busy -> Waiting(status.ifEmpty { "Talking to the watch…" }, aloud)
        status.isNotEmpty() -> Say(status, aloud)
    }
}

/** A group of things that belong together: a heading and space, no box. */
@Composable
fun Section(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(top = if (title != null) 14.dp else 0.dp), Arrangement.spacedBy(8.dp)) {
        if (title != null) Heading(title)
        content()
    }
}

@Composable
fun Hint(text: String, color: Color = Palette.Dim) = Aside(text, color = color)

// ---------------------------------------------------------------- buttons that take any content

@Composable
private fun Pill(
    onClick: () -> Unit, modifier: Modifier, enabled: Boolean, fill: Color, ink: Color, tall: Int, size: Int,
    content: @Composable RowScope.() -> Unit,
) = Row(
    modifier.alpha(if (enabled) 1f else .45f).clip(RoundedCornerShape(50)).background(fill)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .heightIn(min = tall.dp).widthIn(min = 48.dp).padding(horizontal = if (fill == Color.Transparent) 10.dp else 18.dp, vertical = 8.dp),
    Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
) {
    CompositionLocalProvider(
        LocalContentColor provides ink,
        LocalTextStyle provides LocalTextStyle.current.copy(fontSize = size.sp, lineHeight = (size + 4).sp, fontWeight = FontWeight.SemiBold),
    ) { content() }
}

@Composable
fun MainAction(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    Pill(onClick, modifier.fillMaxWidth(), enabled, Wrist.light.accent, Wrist.light.onAccent, 56, 17, content)

@Composable
fun QuietAction(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    Pill(onClick, modifier, enabled, Wrist.light.raised, Wrist.light.ink, 48, 15, content)

@Composable
fun WordAction(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) =
    Pill(onClick, modifier, enabled, Color.Transparent, Wrist.light.accent, 48, 15, content)

/** Small choice, filled when chosen. */
@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = Wrist.light
    Box(
        modifier.clip(RoundedCornerShape(50)).background(if (selected) c.ink else c.raised).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        Alignment.Center,
    ) { Text(text, color = if (selected) c.ground else c.ink, fontSize = 15.sp, lineHeight = 19.sp) }
}

// ---------------------------------------------------------------- settings

@Composable
internal fun Toggle(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) = SwitchRow(title, sub, checked, onChange = onChange)

@Composable
internal fun Stepper(title: String, value: Int, unit: String, min: Int, max: Int, step: Int, offText: String? = null, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
            Aside(if (value == 0 && offText != null) offText else "$value $unit".trim())
        }
        MarkButton(Mark.Minus, "Less, $title", enabled = value > min) { onChange((value - step).coerceIn(min, max)) }
        MarkButton(Mark.Plus, "More, $title", enabled = value < max) {
            val start = if (value == 0 && offText != null) maxOf(min, when (unit) { "%" -> 90; else -> if (title.contains("High")) 120 else 40 }) else value + step
            onChange(start.coerceIn(min, max))
        }
    }
}

/** One choice of several, as a full-width row. */
@Composable
internal fun ChoiceRow(text: String, chosen: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .then(Modifier.clickable(role = Role.RadioButton, onClick = onClick)).semantics { this.selected = chosen }
            .heightIn(min = 52.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.RadioButton(chosen, null, Modifier.padding(end = 14.dp))
        Text(text, fontSize = 16.sp, lineHeight = 21.sp)
    }
}
