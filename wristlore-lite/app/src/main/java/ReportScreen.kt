package io.github.daneshselwal.wristlorelite

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.wristlore.design.*
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

internal const val policy="Wristlore Lite reads only the health categories you allow from Nothing X in Health Connect. Previews stay on your phone. Share creates a temporary text file for the app you select. Cached reports over an hour old are cleared at launch. No automatic uploads or location history."

private val dayName = DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())
private val fullDay = DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault())

@Composable
internal fun ReportScreen(state: LiteState, daylight: Daylight, world: World, actions: LiteActions) = StripPage("Health report", daylight, world) {
    Say("Reads what Nothing X saved in Health Connect. It stays on this phone until you share it.")
    Segments(listOf(1 to "Today", 0 to "Yesterday", 7 to "7 days", 30 to "30 days"), state.period, !state.busy, actions::period)
    val days = remember(state.preview) { ReportText.days(state.preview) }
    if (state.busy) Waiting(state.note.ifBlank { "Reading Nothing X records…" }, Modifier.padding(vertical = 18.dp)) else Status(state)
    if (days.isEmpty()) {
        MainButton(if (state.problem) "Read again" else "Read my records", enabled = !state.busy, onClick = actions::readReport)
        QuietButton("Choose what it can read", Modifier.fillMaxWidth(), !state.busy, Mark.Shield, actions::askHealth)
        QuietButton("Open Nothing X", Modifier.fillMaxWidth(), !state.busy, Mark.Open, actions::openNothing)
    } else {
        Gap()
        val first = days.minOf { it.date }
        val last = days.maxOf { it.date }
        Heading(if (first == last) fullDay.format(last) else "${fullDay.format(first)} to ${fullDay.format(last)}")
        Column {
            days.forEach { d ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Figure(dayName.format(d.date), 22.sp, modifier = Modifier.widthIn(min = 84.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.main, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
                        if (d.more.isNotEmpty()) Aside(d.more)
                    }
                }
            }
        }
        ReportText.unavailable(state.preview)?.let { Note(it) }
        MainButton("Share text file", enabled = !state.busy, mark = Mark.Share, onClick = actions::shareReport)
        QuietButton("Save a copy", Modifier.fillMaxWidth(), !state.busy, Mark.Save, actions::saveReportCopy)
        QuietButton("Choose what it can read", Modifier.fillMaxWidth(), !state.busy, Mark.Shield, actions::askHealth)
        Aside(ReportText.footnote(state.preview))
    }
    Aside(policy)
}
