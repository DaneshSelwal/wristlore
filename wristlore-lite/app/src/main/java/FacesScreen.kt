package io.github.daneshselwal.wristlorelite

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.daneshselwal.wristlore.design.*
import kotlinx.coroutines.launch
import kotlin.math.abs

private val WEATHER = mapOf(
    "Clear" to Mark.Sun, "Clouds" to Mark.Cloud, "Wind" to Mark.Wind, "Rain" to Mark.Rain, "Snow" to Mark.Snow,
    "Ice" to Mark.Ice, "Fog" to Mark.Fog, "Storm" to Mark.Storm, "Partly" to Mark.Partly,
)

@Composable
internal fun FacesScreen(
    state: LiteState, pages: List<String>, pager: PagerState, daylight: Daylight, actions: LiteActions, onTurned: () -> Unit,
) = MeasuredStage { width, tall, inset ->
    val scope = rememberCoroutineScope()
    val shape = watchStage(width, tall, inset)
    val name = pages.getOrNull(pager.currentPage) ?: return@MeasuredStage
    val worldAt = { i: Int -> Worlds.of(pages.getOrNull(i.coerceIn(0, pages.lastIndex))) }
    val at = { (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, pages.lastIndex.toFloat()) }
    val step = shape.radius * 1.62f + width * .055f
    val settle = { night: Boolean -> onTurned(); scope.launch { daylight.settle(night) }; Unit }

    WorldPage(shape, daylight, worldAt, at, sky = {
        Box(Modifier.fillMaxSize().turnsTheSun(shape, daylight, scope) { onTurned() }) {
            HorizontalPager(
                pager, Modifier.offset(y = shape.centerY - shape.radius - 20.dp).fillMaxWidth().height(shape.radius * 2 + 40.dp),
                contentPadding = PaddingValues(horizontal = (width - step) / 2), pageSize = PageSize.Fixed(step),
                beyondViewportPageCount = 1, userScrollEnabled = !state.busy, key = { pages[it] },
            ) { page ->
                val face = pages[page]
                val current = page == pager.currentPage
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Lens(
                        shape.radius * 2, Wrist.light.rim,
                        Modifier.requiredSize(shape.radius * 2).graphicsLayer {
                            val away = abs(page - pager.currentPage - pager.currentPageOffsetFraction).coerceAtMost(1f)
                            scaleX = 1 - .36f * away
                            scaleY = scaleX
                            translationY = 14.dp.toPx() * away
                        }.clickable(remember { MutableInteractionSource() }, null, enabled = !current && !state.busy, onClickLabel = "Show") {
                            scope.launch { pager.animateScrollToPage(page) }
                        }.semantics { contentDescription = "${titleOf(face, state)}, face ${page + 1} of ${pages.size}" },
                    ) {
                        val chosen = face == state.selection
                        FacePicture(face, current && chosen, if (chosen) state.weather else "Clear", state.tint.takeIf { chosen }) { daylight.night }
                    }
                }
            }
            state.percent?.let { RimRing(shape, it / 100f, Wrist.light.accent, "Installing") }
            SunSwitch(shape, daylight, settle)
        }
        TopLine("Wristlore") {
            Row(
                Modifier.clip(RoundedCornerShape(24.dp)).clickable(enabled = !state.busy, role = Role.Button, onClickLabel = "See all faces") { actions.showSheet(Sheet.AllFaces) }
                    .heightIn(min = 48.dp).padding(horizontal = 10.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                Aside("${pager.currentPage + 1} of ${pages.size}", color = Wrist.light.ink)
                Glyph(Mark.Grid, 22.dp)
            }
        }
    }) {
        val animated = name in Gallery.animated
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Title(titleOf(name, state))
            Say(when {
                name == CUSTOM -> "A face from your own file."
                animated -> Gallery.detail(name).replace(" · ", ". ")
                else -> "A still face. It looks the same day and night."
            })
            if (state.hint && animated && name != "Pulse")
                Aside(if (daylight.settledAtNight) "Turn the moon to see it by day." else "Turn the sun to see it at night.")
        }
        Status(state)
        if (state.keySaved) MainButton("Install on watch", enabled = !state.busy) { actions.select(name); actions.install() }
        else MainButton("Set up watch", enabled = !state.busy) { actions.go(Tab.Watch) }
        if (name == state.selection && name == "Nimbus") PickRail(
            Gallery.weather.map { Pick(it, it, WEATHER[it]) }, state.weather, !state.busy, onSelect = actions::weather,
        )
        if (name == state.selection && name in Gallery.templates) {
            val original = Brush.linearGradient(listOf(Color(0xFFFFAB83), Color(0xFFFFE27A), Color(0xFF7BFFD6)))
            PickRail(
                listOf(Pick<String?>(null, "Original", swatch = original)) +
                    Gallery.colors.map { (k, v) -> Pick<String?>(k, k, swatch = SolidColor(Color(v or (0xFF shl 24)))) },
                state.tint, !state.busy, onSelect = actions::tint,
            )
            if (state.tint != null) {
                Aside("This colours the main clock. The small picture on the watch and the always-on display keep the original colours.")
                QuietButton("Save a copy", Modifier.fillMaxWidth(), !state.busy, Mark.Save, actions::saveCopy)
            }
        }
        if (animated) Note("Experimental. It may restart the watch and erase today’s counters.")
        Aside(when {
            name == "Pulse" || name == CUSTOM -> "Needs a free slot on the watch."
            name in Gallery.minimal -> "Live time, weekday, date, weather, temperature and steps. Needs a free slot on the watch."
            animated -> "Live time, date, weather, sleep, steps and distance. Needs a free slot on the watch."
            else -> "Live time, date and steps. Needs a free slot on the watch."
        })
        if (animated) Aside("The picture above plays at the watch’s one frame a second, with sample readings.")
    }
}
