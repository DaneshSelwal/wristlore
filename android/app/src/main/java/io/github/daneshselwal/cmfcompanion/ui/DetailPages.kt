package io.github.daneshselwal.cmfcompanion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.cmfcompanion.data.Periods
import io.github.daneshselwal.cmfcompanion.data.SleepSessionRow
import io.github.daneshselwal.cmfcompanion.data.SleepStageRow
import io.github.daneshselwal.cmfcompanion.data.Span
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Fact
import io.github.daneshselwal.wristlore.design.Figure
import io.github.daneshselwal.wristlore.design.LineRow
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.MarkButton
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.Segments
import io.github.daneshselwal.wristlore.design.Wrist
import java.time.LocalDate

// Detail pages: how long a stretch, which one, one big number, the chart, then what it means.

/** Which vital a [MetricPage] shows. */
enum class Vital(val title: String, val unit: String) { HEART("Heart rate", "bpm"), SPO2("Blood oxygen", "%"), STRESS("Stress", "") }

@Composable
fun SpanSwitch(span: Span, onSpan: (Span) -> Unit) = Segments(
    Span.entries.map { it to when (it) { Span.D -> "Day"; Span.W -> "Week"; Span.M -> "Month"; Span.Y -> "Year" } }, span, onSelect = onSpan,
)

@Composable
private fun PeriodStepper(title: String, canNext: Boolean, onStep: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MarkButton(Mark.Back, "Earlier") { onStep(-1) }
        Text(title, Modifier.weight(1f), fontSize = 16.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        MarkButton(Mark.Next, "Later", enabled = canNext) { onStep(1) }
    }
}

/** One big number with its unit beside it, and what it counts below. */
@Composable
private fun BigNumber(value: String, unit: String, what: String) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Figure(value, 64.sp, modifier = Modifier.alignByBaseline())
            if (unit.isNotEmpty()) Text(unit, Modifier.alignByBaseline(), fontSize = 20.sp, color = Palette.Dim)
        }
        Aside(what)
    }
}

private fun fmt(v: Float?) = v?.let { Math.round(it).toString() } ?: "—"

/** Shared state of a detail page: span, anchor day and the period they give. */
@Composable
private fun rememberPeriod(vm: WatchViewModel): Triple<Span, LocalDate, Pair<(Span) -> Unit, (Int) -> Unit>> {
    var span by rememberSaveable { mutableStateOf(Span.D) }
    var day by rememberSaveable { mutableStateOf(LocalDate.now(vm.zone).toString()) }
    val d = LocalDate.parse(day)
    return Triple(span, d, Pair({ s: Span -> span = s }, { dir: Int -> day = Periods.step(span, d, dir).toString() }))
}

@Composable
fun MetricPage(vm: WatchViewModel, vital: Vital) {
    val (span, day, actions) = rememberPeriod(vm)
    val period = remember(span, day) { Periods.of(span, day, vm.zone) }
    val canNext = period.to <= vm.dayStart(LocalDate.now(vm.zone)) + 86_400 - 1 && period.to < System.currentTimeMillis() / 1000
    var points by remember { mutableStateOf<List<Pair<Long, Float>>>(emptyList()) }
    var resting by remember { mutableStateOf<List<Pair<Long, Float>>>(emptyList()) }
    LaunchedEffect(period, vital) {
        points = when (vital) {
            Vital.HEART -> vm.dao.heartRateList(period.from, period.to).filter { it.bpm > 0 }.map { it.ts to it.bpm.toFloat() }
            Vital.SPO2 -> vm.dao.spo2List(period.from, period.to).filter { it.spo2 > 0 }.map { it.ts to it.spo2.toFloat() }
            Vital.STRESS -> vm.dao.stressList(period.from, period.to).filter { it.stress > 0 }.map { it.ts to it.stress.toFloat() }
        }
        resting = if (vital == Vital.HEART) vm.dao.restingHrList(period.from, period.to).map { it.ts to it.bpm.toFloat() } else emptyList()
    }
    val even = remember(points) { Periods.evenOut(points) }
    val raw = Periods.stats(points)
    val stats = Periods.stats(even).copy(min = raw.min, max = raw.max, count = raw.count)   // average by time, extremes from every reading
    fun reading(v: Float?) = v?.let { "${fmt(it)} ${vital.unit}".trim() } ?: "—"

    Screen(vital.title) {
        SpanSwitch(span, actions.first)
        PeriodStepper(if (span == Span.D && day == LocalDate.now(vm.zone)) "Today" else period.title, canNext, actions.second)
        if (points.isEmpty()) {
            Say("No readings in this period. Wear the watch and sync, or step back to an earlier day.")
        } else {
            BigNumber(fmt(stats.avg), vital.unit, "On average, from ${grouped(stats.count)} readings")
            val (lo, hi) = when (vital) { Vital.HEART -> 40f to 180f; Vital.SPO2 -> 80f to 100f; Vital.STRESS -> 0f to 100f }
            if (span == Span.D) TimeChart(points, period.from, period.to, Palette.Accent, yMin = lo, yMax = hi, gapSec = 2 * 3600)
            else Bars(Periods.bucketAverages(even, period.buckets).map { it ?: 0f }, period.buckets.map { it.label }, Palette.Accent)
            Column {
                if (vital == Vital.HEART) Fact("Resting", reading(resting.lastOrNull()?.second))
                Fact("Highest", reading(stats.max))
                Fact("Lowest", reading(stats.min))
            }
            val values = even.map { Math.round(it.second) }
            val (heading, bands) = when (vital) {
                Vital.SPO2 -> "Time at each level" to listOf(
                    Triple("Needs attention", "under 90%", 0..89), Triple("Resting", "90 to 94%", 90..94), Triple("Active", "95% and up", 95..100))
                Vital.STRESS -> "Time at each level" to listOf(
                    Triple("High", "80 to 99", 80..99), Triple("Medium", "60 to 79", 60..79), Triple("Normal", "30 to 59", 30..59), Triple("Relaxed", "1 to 29", 1..29))
                Vital.HEART -> "Time in each zone" to listOf(
                    Triple("High", "140 and up", 140..250), Triple("Elevated", "100 to 139", 100..139), Triple("Normal", "60 to 99", 60..99), Triple("Low", "under 60", 1..59))
            }
            val shares = Periods.shares(values, bands.map { it.third })
            Section(heading) {
                Shares(bands.mapIndexed { i, (name, range, _) -> shares.getOrElse(i) { 0f }.let { Share(name, range, "${(it * 100).toInt()}%", it) } })
            }
        }
        Disclaimer()
    }
}

// ---------------------------------------------------------------- sleep

private fun asleepSec(stages: List<SleepStageRow>, s: SleepSessionRow) =
    stages.filter { it.stage in 1..3 }.sumOf { it.duration.toLong() }.takeIf { it > 0 } ?: (s.wakeup - s.start)

@Composable
fun SleepPage(vm: WatchViewModel) {
    val (span, day, actions) = rememberPeriod(vm)
    val period = remember(span, day) { Periods.of(span, day, vm.zone) }
    var nights by remember { mutableStateOf<List<Pair<SleepSessionRow, List<SleepStageRow>>>>(emptyList()) }
    LaunchedEffect(period) {
        // a night belongs to the day it ends on (wake-up time)
        nights = vm.dao.sleepSessions(period.from - 86_400, period.to)
            .filter { it.wakeup >= period.from && it.wakeup < period.to }
            .map { it to vm.dao.sleepStages(it.start) }
    }
    val extras by vm.extras.collectAsState()
    val goalSec = (extras.sleepTarget ?: 480) * 60L

    Screen("Sleep") {
        SpanSwitch(span, actions.first)
        PeriodStepper(if (span == Span.D && day == LocalDate.now(vm.zone)) "Today" else period.title, true, actions.second)
        if (nights.isEmpty()) {
            Say("No sleep recorded in this period. Wear the watch to bed and sync in the morning.")
        } else if (span == Span.D) {
            // the longest sleep ending that day is the night; shorter ones are naps
            val (s, stages) = nights.maxBy { it.first.wakeup - it.first.start }
            val naps = nights.filter { it.first.start != s.start }
            val asleep = asleepSec(stages, s)
            BigNumber("${asleep / 3600}h ${asleep % 3600 / 60}m", "", "Asleep")
            Hypnogram(stages, s.start, s.wakeup, Modifier.fillMaxWidth().height(130.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Aside(vm.time(s.start))
                Aside(vm.time(s.wakeup))
            }
            val by = stages.groupBy { it.stage }.mapValues { e -> e.value.sumOf { it.duration.toLong() } }
            val deep = by[1] ?: 0; val light = by[2] ?: 0; val rem = by[3] ?: 0; val awakeN = stages.count { it.stage == 0 }
            val awake = by.filterKeys { it !in 1..3 }.values.sum()
            val total = (deep + light + rem).coerceAtLeast(1)
            Section("Stages") {
                Shares(listOf(
                    Share("Deep", "", duration(deep), deep.toFloat()), Share("Core", "", duration(light), light.toFloat()),
                    Share("REM", "", duration(rem), rem.toFloat()), Share("Awake", "", duration(awake), awake.toFloat()),
                ))
            }
            val short = goalSec - asleep
            Section("Sleep goal") {
                val f = (asleep / goalSec.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Wrist.light.raised)) {
                    Box(Modifier.fillMaxWidth(f).height(14.dp).background(Palette.Accent))
                }
                Say(if (short <= 0) "You reached your goal of ${duration(goalSec)}." else "${duration(short)} short of your ${duration(goalSec)} goal.")
            }
            // Nothing X's reference ranges
            fun pct(v: Long) = (v * 100 / total).toInt()
            Section("Compared with the usual range") {
                Column {
                    RangeRow("Night sleep", duration(asleep), "6 to 10 hours", asleep in 6 * 3600..10 * 3600)
                    RangeRow("Deep sleep", "${pct(deep)}%", "20 to 60%", pct(deep) in 20..60)
                    RangeRow("Core sleep", "${pct(light)}%", "under 55%", pct(light) < 55)
                    RangeRow("REM sleep", "${pct(rem)}%", "10 to 30%", pct(rem) in 10..30)
                    RangeRow("Woke up", if (awakeN == 1) "once" else "$awakeN times", "at most once", awakeN <= 1)
                }
            }
            if (naps.isNotEmpty()) Section("Naps") {
                Column { naps.forEach { (n, _) -> Fact("${vm.time(n.start)} to ${vm.time(n.wakeup)}", duration(n.wakeup - n.start)) } }
            }
        } else {
            val perBucket = period.buckets.map { b ->
                val inside = nights.filter { it.first.wakeup >= b.from && it.first.wakeup < b.to }
                if (inside.isEmpty()) 0f else inside.map { asleepSec(it.second, it.first) / 3600f }.average().toFloat()
            }
            val avg = nights.map { asleepSec(it.second, it.first) }.average().toLong()
            BigNumber("${avg / 3600}h ${avg % 3600 / 60}m", "", "Asleep on average")
            Bars(perBucket, period.buckets.map { it.label }, Palette.Accent, goal = goalSec / 3600f)
            Column {
                Fact("Nights recorded", "${nights.size}")
                Fact("Longest", duration(nights.maxOf { asleepSec(it.second, it.first) }))
                Fact("Shortest", duration(nights.minOf { asleepSec(it.second, it.first) }))
                Fact("Goal reached", nights.count { asleepSec(it.second, it.first) >= goalSec }.let { if (it == 1) "1 night" else "$it nights" })
            }
        }
        Disclaimer()
    }
}

@Composable
private fun RangeRow(title: String, value: String, usual: String, ok: Boolean) =
    LineRow("$title, $value", "Usually $usual", trailing = {
        Text(if (ok) "In range" else "Outside", fontSize = 15.sp, color = if (ok) Palette.Dim else Palette.Accent, fontWeight = FontWeight.Medium)
    })

// ---------------------------------------------------------------- activity

@Composable
fun ActivityDetailsPage(vm: WatchViewModel, onWorkouts: () -> Unit) {
    val (span, day, actions) = rememberPeriod(vm)
    val period = remember(span, day) { Periods.of(span, day, vm.zone) }
    var rows by remember { mutableStateOf<List<io.github.daneshselwal.cmfcompanion.data.ActivityRow>>(emptyList()) }
    LaunchedEffect(period) { rows = vm.dao.activityBetween(period.from, period.to) }
    val steps = Periods.increments(rows.map { it.ts to it.steps }, period.buckets, vm.zone)
    val kcal = Periods.increments(rows.map { it.ts to it.calories }, period.buckets, vm.zone)
    val metres = Periods.increments(rows.map { it.ts to it.distance }, period.buckets, vm.zone)
    val days = when (span) { Span.D -> 1; Span.W -> 7; Span.M -> period.buckets.size; Span.Y -> 365 }

    Screen("Activity") {
        SpanSwitch(span, actions.first)
        PeriodStepper(if (span == Span.D && day == LocalDate.now(vm.zone)) "Today" else period.title, true, actions.second)
        listOf(
            Triple("Steps", steps, vm.stepGoal * days),
            Triple("Energy in kcal", kcal, CALORIE_GOAL * days),
            Triple("Distance in metres", metres, DISTANCE_GOAL_M * days),
        ).forEach { (name, series, goal) ->
            Section(name) {
                val sum = series.sum()
                Figure(grouped(sum), 40.sp)
                Aside("of ${grouped(goal)}" + if (sum >= goal) ", goal reached" else "")
                Bars(series.map { it.toFloat() }, period.buckets.map { it.label }, Palette.Accent)
            }
        }
        LineRow("Workouts", "Runs, walks and everything else you recorded", Mark.Run, onClick = onWorkouts)
        Disclaimer()
    }
}
