package io.github.daneshselwal.wristlorelite

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.wristlore.design.*

private val PLACES = listOf(
    Place(Tab.Faces, "Faces", Mark.Faces), Place(Tab.Photos, "Photos", Mark.Photo),
    Place(Tab.Report, "Report", Mark.Report), Place(Tab.Watch, "Watch", Mark.Watch),
)

internal fun titleOf(name: String, state: LiteState) = if (name == CUSTOM) state.customName ?: "Your file" else Gallery.title(name)

@Composable
fun LiteApp(state: LiteState, daylight: Daylight, actions: LiteActions, onTurned: () -> Unit) {
    val pages = state.pages
    val pager = rememberPagerState(pages.indexOf(state.selection).coerceAtLeast(0)) { pages.size }
    val shown = pages.getOrNull(pager.currentPage) ?: state.selection
    val light = Worlds.of(if (state.tab == Tab.Photos) "ClaudeSun" else shown).light(if (daylight.dark) 1f else 0f)

    // The pager and the chosen face follow each other.
    val latest by rememberUpdatedState(state)
    LaunchedEffect(pager.settledPage) { latest.pages.getOrNull(pager.settledPage)?.let(actions::select) }
    LaunchedEffect(state.selection, pages.size) {
        val i = pages.indexOf(state.selection)
        if (i >= 0 && i != pager.currentPage && !pager.isScrollInProgress) pager.scrollToPage(i)
    }

    WristTheme(light) {
        BackHandler(enabled = state.tab != Tab.Faces) { actions.go(Tab.Faces) }
        Column(Modifier.fillMaxSize().background(light.ground).imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state.tab) {
                    Tab.Faces -> FacesScreen(state, pages, pager, daylight, actions, onTurned)
                    Tab.Photos -> PhotosScreen(state, daylight, actions, onTurned)
                    Tab.Report -> ReportScreen(state, daylight, Worlds.of(shown), actions)
                    Tab.Watch -> WatchScreen(state, daylight, Worlds.of(shown), actions)
                }
            }
            PlacesBar(PLACES, state.tab, onSelect = actions::go)
        }
        state.sheet?.let { sheet ->
            HorizonSheet(actions::closeSheet) { SheetContent(sheet, state, actions) }
        }
    }
}

/** Result or problem of the last thing you did, read aloud when it changes. */
@Composable
internal fun Status(state: LiteState) {
    if (state.note.isBlank()) return
    val aloud = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    when {
        state.percent != null -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Figure("${state.percent}%", 30.sp)
            Say("${state.note}. Keep the watch close.")
        }
        state.busy -> Waiting(state.note, aloud)
        state.problem -> Note(state.note, aloud)
        else -> Say(state.note, aloud)
    }
}

@Composable
internal fun Gap() = Spacer(Modifier.height(10.dp))
