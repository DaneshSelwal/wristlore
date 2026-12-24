package io.github.daneshselwal.wristlore.design

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun topInset(): Dp = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()

/** A sky with a ground below it. The sky scrolls away with the page. */
@Composable
fun WorldPage(
    shape: StageShape, daylight: Daylight, worldAt: (Int) -> World,
    position: () -> Float = { 0f }, progress: () -> Float = { 0f }, scroll: ScrollState = rememberScrollState(),
    sky: @Composable BoxScope.() -> Unit = {}, ground: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxSize().drawBehind { drawRect(groundColor(daylight, worldAt, position())) }.verticalScroll(scroll),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(shape.width, shape.height)) {
            Sky(shape, daylight, worldAt, position, progress)
            sky()
        }
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            Arrangement.spacedBy(14.dp), content = ground,
        )
    }
}

/** A tall sky for a watch. [content] gets the measures so it can place things around the wheel. */
@Composable
fun MeasuredStage(content: @Composable (Dp, Dp, Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) { content(maxWidth, LocalConfiguration.current.screenHeightDp.dp, topInset()) }
}

/** First line of a main screen: where you are on the left, one thing on the right. */
@Composable
fun BoxScope.TopLine(name: String, end: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.align(Alignment.TopCenter).offset(y = topInset()).fillMaxWidth().padding(start = 20.dp, end = 14.dp).heightIn(min = 56.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        Title(name, size = 21.sp)
        Row(verticalAlignment = Alignment.CenterVertically, content = end)
    }
}

/** A page with a short sky and its title in it. */
@Composable
fun StripPage(
    title: String, daylight: Daylight, world: World, onBack: (() -> Unit)? = null,
    scroll: ScrollState = rememberScrollState(), ground: @Composable ColumnScope.() -> Unit,
) = MeasuredStage { width, _, inset ->
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = TextStyle(fontFamily = Display, fontSize = 38.sp, lineHeight = 38.sp, letterSpacing = (-.4).sp, lineBreak = LineBreak.Heading)
    val room = with(density) { (width - 48.dp).roundToPx() }
    val tall = with(density) { measurer.measure(title, style, constraints = Constraints(maxWidth = room)).size.height.toDp() }
    val top = if (onBack != null) 48.dp else 20.dp
    val shape = stripStage(width, inset + top - 48.dp + 12.dp, tall)
    WorldPage(shape, daylight, { world }, scroll = scroll, sky = {
        if (onBack != null) MarkButton(Mark.Back, "Back", modifier = Modifier.offset(12.dp, inset), onClick = onBack)
        Title(title, Modifier.offset(24.dp, inset + top).widthIn(max = width - 48.dp), 38.sp)
    }, ground = ground)
}

/** Lets a row reach past the page margin to the screen edge. */
fun Modifier.bleed(margin: Dp): Modifier = layout { measurable, limits ->
    val extra = margin.roundToPx()
    val wide = limits.maxWidth + extra * 2
    val placeable = measurable.measure(limits.copy(minWidth = wide, maxWidth = wide))
    layout(limits.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}
