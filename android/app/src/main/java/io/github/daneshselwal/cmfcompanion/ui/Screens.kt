package io.github.daneshselwal.cmfcompanion.ui

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.cmfcompanion.data.GpsRow
import io.github.daneshselwal.cmfcompanion.data.HeartRateRow
import io.github.daneshselwal.cmfcompanion.data.SleepStageRow
import io.github.daneshselwal.cmfcompanion.records.WorkoutInfo
import io.github.daneshselwal.cmfcompanion.records.Workouts
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Fact
import io.github.daneshselwal.wristlore.design.Figure
import io.github.daneshselwal.wristlore.design.LineRow
import io.github.daneshselwal.wristlore.design.MainButton
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.MeasuredStage
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.TopLine
import io.github.daneshselwal.wristlore.design.World
import io.github.daneshselwal.wristlore.design.WorldPage
import io.github.daneshselwal.wristlore.design.Wrist
import io.github.daneshselwal.wristlore.design.arcStage
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.map

// ---------- formatting ----------

/** Goals next to the step goal (Nothing X uses fixed goals the same way). */
const val CALORIE_GOAL = 500
const val DISTANCE_GOAL_M = 5000

private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val dowFmt = DateTimeFormatter.ofPattern("EEEEE", Locale.getDefault())

fun WatchViewModel.time(ts: Long): String = timeFmt.format(Instant.ofEpochSecond(ts).atZone(zone))
fun WatchViewModel.day(ts: Long): String = dayFmt.format(Instant.ofEpochSecond(ts).atZone(zone))
fun WatchViewModel.dateOf(ts: Long): LocalDate = Instant.ofEpochSecond(ts).atZone(zone).toLocalDate()

fun duration(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "${h}h ${m}m" else if (m > 0) "${m}m ${s}s" else "${s}s"
}

fun km(m: Int?): String = if (m == null) "—" else "%.2f".format(Locale.US, m / 1000.0)
fun pace(secPerKm: Int?): String = if (secPerKm == null || secPerKm <= 0) "—" else "%d'%02d\"".format(secPerKm / 60, secPerKm % 60)
fun grouped(n: Int): String = "%,d".format(Locale.getDefault(), n)

// ---------- Health tab ----------

/** Everything the Health tab shows. Lines are (unix seconds, value) for the small charts. */
class TodayState(
    val paired: Boolean, val busy: Boolean, val status: String, val needsSetup: Boolean, val date: String,
    val steps: Int, val goal: Int, val kcal: Int, val metres: Int, val from: Long, val to: Long,
    val heart: Pair<String, String>? = null, val heartLine: List<Pair<Long, Float>> = emptyList(),
    val oxygen: Pair<String, String>? = null, val oxygenLine: List<Pair<Long, Float>> = emptyList(),
    val stress: Pair<String, String>? = null, val stressLine: List<Pair<Long, Float>> = emptyList(),
    val sleep: Pair<String, String>? = null, val sleepSpan: Pair<Long, Long> = 0L to 1L, val stages: List<SleepStageRow> = emptyList(),
    val workout: Pair<String, String>? = null, val workoutCount: Int = 0,
    val week: List<Pair<String, Float>> = emptyList(),
)

@Composable
fun TodayScreen(vm: WatchViewModel, onConnect: () -> Unit, onSetup: () -> Unit, openWorkout: (WorkoutInfo) -> Unit, open: (String) -> Unit) {
    val today = LocalDate.now(vm.zone)
    val start = vm.dayStart(today)
    val end = start + 86_400
    val weekStart = vm.dayStart(today.minusDays(6))
    val summary by remember(start) { vm.dao.daySummary(start, end) }.collectAsState(initial = null)
    val hr by remember(start) { vm.dao.heartRateBetween(start, end) }.collectAsState(initial = emptyList())
    val lastHr by remember { vm.dao.lastHeartRate() }.collectAsState(initial = null)
    val resting by remember { vm.dao.lastRestingHr() }.collectAsState(initial = null)
    val spo2 by remember { vm.dao.lastSpo2() }.collectAsState(initial = null)
    val stress by remember { vm.dao.lastStress() }.collectAsState(initial = null)
    val spo2Today by remember(start) { vm.dao.spo2Between(start, end) }.collectAsState(initial = emptyList())
    val stressToday by remember(start) { vm.dao.stressBetween(start, end) }.collectAsState(initial = emptyList())
    val week by remember(weekStart) { vm.dao.activityFlow(weekStart, end) }.collectAsState(initial = emptyList())
    val sleep by remember { vm.dao.recentSleep(1).map { it.firstOrNull() } }.collectAsState(initial = null)
    var stages by remember { mutableStateOf<List<SleepStageRow>>(emptyList()) }
    LaunchedEffect(sleep) { stages = sleep?.let { vm.dao.sleepStages(it.start) }.orEmpty() }
    val workouts by remember { vm.dao.workoutRows() }.collectAsState(initial = emptyList())
    val lastWorkout = remember(workouts) { workouts.firstNotNullOfOrNull { Workouts.parseHex(it.hex) } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val byDay = week.groupBy { vm.dateOf(it.ts) }.mapValues { e -> e.value.maxOf { it.steps } }

    val state = TodayState(
        paired = vm.paired, busy = vm.busy, status = vm.status, needsSetup = vm.paired && !Perms.allEssential(ctx), date = dayFmt.format(today),
        steps = summary?.steps ?: 0, goal = vm.stepGoal, kcal = summary?.calories ?: 0, metres = summary?.distance ?: 0, from = start, to = end,
        heart = lastHr?.let { "${it.bpm} bpm" to ("Heart rate" + (resting?.let { r -> ", resting ${r.bpm}" } ?: "")) },
        heartLine = hr.filter { it.bpm > 0 }.map { it.ts to it.bpm.toFloat() },
        oxygen = spo2?.let { "${it.spo2}%" to "Blood oxygen, ${vm.day(it.ts)} ${vm.time(it.ts)}" },
        oxygenLine = spo2Today.map { it.ts to it.spo2.toFloat() },
        stress = stress?.let { "${it.stress}" to "Stress, ${vm.day(it.ts)} ${vm.time(it.ts)}" },
        stressLine = stressToday.map { it.ts to it.stress.toFloat() },
        sleep = sleep?.let { duration(it.wakeup - it.start) to "In bed ${vm.time(it.start)} to ${vm.time(it.wakeup)}, ${vm.day(it.wakeup)}" },
        sleepSpan = sleep?.let { it.start to it.wakeup } ?: (0L to 1L), stages = stages,
        workout = lastWorkout?.let { w -> (w.typeName + if ((w.distanceM ?: 0) > 0) ", ${km(w.distanceM)} km" else "") to workoutLine(vm, w) },
        workoutCount = workouts.size,
        week = days.map { dowFmt.format(it) to (byDay[it] ?: 0).toFloat() },
    )
    TodayContent(state, onConnect, onSetup, { lastWorkout?.let(openWorkout) }, open)
}

@Composable
fun TodayContent(s: TodayState, onConnect: () -> Unit, onSetup: () -> Unit, openLast: () -> Unit, open: (String) -> Unit) = MeasuredStage { width, _, inset ->
    val shape = arcStage(width, inset)
    val world: World = LocalWorld.current
    val part = if (s.goal > 0) s.steps / s.goal.toFloat() else 0f
    WorldPage(shape, LocalDaylight.current, { world }, progress = { part }, sky = {
        Column(
            Modifier.align(Alignment.TopCenter).offset(y = shape.centerY - (if (width < 350.dp) 84.dp else 96.dp))
                .clickable(role = Role.Button, onClickLabel = "See activity") { open("activity") }
                .semantics(mergeDescendants = true) { contentDescription = "${s.steps} of ${s.goal} steps" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // the number has to fit under the arc, whatever the text size
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(androidx.compose.ui.platform.LocalDensity.current.density, 1f)) {
                Figure(grouped(s.steps), if (width < 350.dp) 54.sp else 64.sp)
                Say("of ${grouped(s.goal)} steps", Modifier.padding(top = 4.dp))
            }
        }
        TopLine("Today") { Aside(s.date, color = Wrist.light.ink) }
    }) {
        if (!s.paired) {
            Say("Your day appears here after the first sync.")
            StatusText(s.busy, s.status)
            MainButton("Connect watch", enabled = !s.busy, onClick = onConnect)
            return@WorldPage
        }
        StatusText(s.busy, s.status)
        if (s.needsSetup) SetupRow(onSetup)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).clickable(role = Role.Button, onClickLabel = "See activity") { open("activity") }, Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f)) { Figure("${s.kcal}", 30.sp); Aside("of $CALORIE_GOAL kcal") }
            Column(Modifier.weight(1f)) { Figure("${km(s.metres)} km", 30.sp); Aside("of ${DISTANCE_GOAL_M / 1000} km") }
        }
        Column {
            VitalRow(Mark.Heart, s.heart, "Heart rate", { open("heart") }) { Spark(s.heartLine, s.from, s.to) }
            VitalRow(Mark.Bed, s.sleep, "Sleep", { open("sleep") }) {
                if (s.stages.isNotEmpty()) Hypnogram(s.stages, s.sleepSpan.first, s.sleepSpan.second, Modifier.size(92.dp, 36.dp))
            }
            VitalRow(Mark.Drop, s.oxygen, "Blood oxygen", { open("spo2") }) { Spark(s.oxygenLine, s.from, s.to) }
            VitalRow(Mark.Stress, s.stress, "Stress", { open("stress") }) { Spark(s.stressLine, s.from, s.to) }
        }
        Section("Workouts") {
            if (s.workout != null) LineRow(s.workout.first, s.workout.second, Mark.Run, onClick = openLast)
            else Say("None yet. Start one on the watch and it appears here after a sync.")
            if (s.workoutCount > 1) LineRow("All workouts", "${s.workoutCount} recorded", Mark.Todo) { open("workouts") }
        }
        Section("Steps this week") {
            Bars(s.week.map { it.second }, s.week.map { it.first }, Wrist.light.accent, goal = s.goal.toFloat())
        }
        Disclaimer()
    }
}

@Composable
private fun VitalRow(mark: Mark, value: Pair<String, String>?, name: String, onClick: () -> Unit, chart: @Composable () -> Unit) =
    LineRow(value?.first ?: name, value?.second ?: "No readings yet", mark, trailing = { chart() }, onClick = onClick)

/** Shown while something the watch link needs is not allowed yet. */
@Composable
fun SetupRow(onOpen: () -> Unit) =
    LineRow("Finish setting up", "Something still needs allowing, so the watch may miss your alerts.", Mark.Shield, onClick = onOpen)

private fun workoutLine(vm: WatchViewModel, w: WorkoutInfo) =
    listOfNotNull("${vm.day(w.start)} ${vm.time(w.start)}", duration(w.durationSec.toLong()), w.avgHr?.let { "$it bpm" }).joinToString(", ")

// ---------- Workouts ----------

@Composable
fun ActivityScreen(vm: WatchViewModel, selected: WorkoutInfo?, onSelect: (WorkoutInfo) -> Unit) {
    if (selected != null) return WorkoutDetail(vm, selected)
    val rows by remember { vm.dao.workoutRows() }.collectAsState(initial = emptyList())
    val workouts = remember(rows) { rows.mapNotNull { Workouts.parseHex(it.hex) }.distinctBy { it.start }.sortedByDescending { it.start } }
    Screen("Workouts") {
        StatusLine(vm)
        if (workouts.isEmpty()) {
            Say("No workouts yet. Start a run or any workout on the watch. After the next sync it appears here with distance, pace, heart rate zones and your route.")
        } else {
            StatRow("Workouts" to "${workouts.size}", "Distance" to "${km(workouts.sumOf { it.distanceM ?: 0 })} km")
            StatRow("Time" to duration(workouts.sumOf { it.durationSec.toLong() }))
            Column(Modifier.padding(top = 8.dp)) {
                workouts.forEach { w ->
                    LineRow(w.typeName + if ((w.distanceM ?: 0) > 0) ", ${km(w.distanceM)} km" else "", workoutLine(vm, w), Mark.Run) { onSelect(w) }
                }
            }
        }
    }
}

@Composable
private fun WorkoutDetail(vm: WatchViewModel, w: WorkoutInfo) {
    var hr by remember(w.start) { mutableStateOf<List<HeartRateRow>>(emptyList()) }
    var gps by remember(w.start) { mutableStateOf<List<GpsRow>>(emptyList()) }
    LaunchedEffect(w.start) {
        hr = vm.dao.heartRateList(w.start, w.end + 1)
        gps = vm.dao.gpsBetween(w.start - 60, w.end + 60)
    }
    Screen(w.typeName) {
        Say("${vm.day(w.start)}, ${vm.time(w.start)} to ${vm.time(w.end)}", color = Palette.Dim)
        StatRow("Distance" to "${km(w.distanceM)} km", "Time" to duration(w.durationSec.toLong()))
        StatRow("Average pace" to "${pace(w.paceSecPerKm)} /km", "Average heart rate" to (w.avgHr?.let { "$it bpm" } ?: "—"))
        StatRow("Energy" to (w.calories?.let { "$it kcal" } ?: "—"), "Steps" to (w.steps?.let(::grouped) ?: "—"))
        if ((w.steps ?: 0) > 0 && w.durationSec > 0) {
            val stride = if ((w.distanceM ?: 0) > 0) "%.2f m".format(Locale.US, w.distanceM!!.toDouble() / w.steps!!) else "—"
            StatRow("Steps a minute" to "${w.steps!! * 60L / w.durationSec}", "Stride" to stride)
        }
        if (w.hasGps || gps.isNotEmpty()) Section("Route") {
            RouteMap(gps.map { it.latRaw / 1e7 to it.lonRaw / 1e7 }, Palette.Accent)
            Aside("The open dot is the start, the solid dot the finish. Drawn on the phone, no map service.")
        }
        Section("Heart rate") {
            TimeChart(hr.filter { it.bpm > 0 }.map { it.ts to it.bpm.toFloat() }, w.start, w.end, Palette.Accent, gapSec = 600)
            if (hr.isNotEmpty()) Fact("Highest", "${hr.maxOf { it.bpm }} bpm")
        }
        if (w.zoneMinutes.sum() > 0) Section("Time in each zone") {
            // hardest zone first, so it carries the strongest colour
            Shares(w.zoneMinutes.mapIndexed { i, m -> Share(Workouts.ZONE_NAMES[i], "", "$m min", m.toFloat()) }.reversed())
        }
        if (w.trainingLoad != null) Section("Training") {
            Column {
                Fact("Training load", "${w.trainingLoad}")
                Fact("Aerobic effect", "%.1f".format(Locale.US, w.aerobicEffect ?: 0f))
                Fact("Anaerobic effect", "%.1f".format(Locale.US, w.anaerobicEffect ?: 0f))
                Fact("Recovery time", w.recoveryMin?.let { duration(it * 60L) } ?: "—")
                w.score?.let { Fact("Activity score", "$it") }
            }
        }
        Disclaimer()
    }
}

// ---------- shared pieces ----------

/** Up to two numbers side by side, each with its name below. */
@Composable
fun ColumnScope.StatRow(vararg stats: Pair<String, String>) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        stats.forEach { (name, value) ->
            Column(Modifier.weight(1f)) {
                Figure(value, 30.sp)
                Aside(name)
            }
        }
    }
}

@Composable
fun Disclaimer() = Aside("A wellness tool, not a medical device.", Modifier.padding(top = 10.dp))
