package io.github.daneshselwal.cmfcompanion

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.daneshselwal.cmfcompanion.data.SleepStageRow
import io.github.daneshselwal.cmfcompanion.protocol.WatchAlarm
import io.github.daneshselwal.cmfcompanion.ui.*
import io.github.daneshselwal.wristlore.design.*
import kotlin.math.sin
import kotlinx.coroutines.flow.map

/** adb shell am start -n …/.ScreenPreview --es show health --ez night true. Invented values only. */
class ScreenPreview : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val show = intent.getStringExtra("show") ?: "watch"
        val night = intent.getBooleanExtra("night", false)
        val style = if (night) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
        enableEdgeToEdge(style, style)
        setContent {
            AppTheme(if (night) "dark" else "light", Worlds.of(if (show == "connect" || show == "nodata") null else "Claude Sun 6")) {
                Column(Modifier.fillMaxSize().background(Wrist.light.ground)) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { Show(show) }
                    val tab = when (show) { "health", "nodata", "heart", "sleep" -> 1; "faces", "photo" -> 2; "you", "claude", "about" -> 3; else -> 0 }
                    PlacesBar(listOf(Place(0, "Watch", Mark.Watch), Place(1, "Health", Mark.Heart), Place(2, "Faces", Mark.Faces), Place(3, "You", Mark.Person)), tab) {}
                }
            }
        }
    }

    private fun picture(name: String) = assets.open("faces/$name.png").use { BitmapFactory.decodeStream(it).asImageBitmap() }

    private object NoWatch : WatchHomeActions {
        override fun connect() {}
        override fun sync() {}
        override fun find() {}
        override fun report() {}
        override fun stayConnected(on: Boolean) {}
        override fun open(page: Page) {}
        override fun setup() {}
        override fun claudeVoice() {}
        override fun turned(night: Boolean) {}
    }

    private fun home(paired: Boolean = true, connected: Boolean = true, busy: Boolean = false, status: String = "", percent: Int? = null) = WatchHomeState(
        paired, connected, busy, status, "CMF Watch Pro 2", 72, false, "Thu 24 Dec at 08:12",
        if (paired) picture("ClaudeSun") else null, if (paired) "Claude Sun 6" else null, true, false, percent,
    )

    private val from = 1_766_534_400L
    private fun line(base: Float, swing: Float) = (0 until 40).map { from + it * 1500L to base + swing * (sin(it * .7f) + .6f * sin(it * 1.9f)) }
    private val night = listOf(2 to 40, 1 to 70, 2 to 60, 3 to 25, 2 to 55, 1 to 45, 2 to 70, 3 to 40, 0 to 6, 2 to 49)
        .runningFold(SleepStageRow(from - 3000, from, 0, 0)) { last, (stage, min) -> SleepStageRow(last.ts + last.duration, from, min * 60, stage) }.drop(1)

    private fun today(some: Boolean) = if (!some) TodayState(false, false, "", false, "Thu 24 Dec", 0, 8000, 0, 0, from, from + 86400)
    else TodayState(
        true, false, "", false, "Thu 24 Dec", 6204, 8000, 312, 4100, from, from + 86400,
        "62 bpm" to "Heart rate, resting 54", line(66f, 9f), "97%" to "Blood oxygen, Thu 24 Dec 06:40", line(96f, 1f),
        "31" to "Stress, Thu 24 Dec 09:20", line(34f, 11f), "7h 30m" to "In bed 23:20 to 06:50, Thu 24 Dec", night.first().ts to night.last().let { it.ts + it.duration }, night,
        "Outdoor running, 5.00 km" to "Tue 22 Dec 18:05, 28m 10s, 151 bpm", 12,
        listOf("F" to 7100f, "S" to 5200f, "S" to 8400f, "M" to 9300f, "T" to 7000f, "W" to 9100f, "T" to 6204f),
    )

    @Composable
    private fun Show(show: String) {
        when (show) {
            "watch" -> WatchHomeContent(home(), NoWatch)
            "syncing" -> WatchHomeContent(home(busy = true, status = "Reading heart rate…"), NoWatch)
            "installing" -> WatchHomeContent(home(busy = true, status = "Sending the new face…", percent = 62), NoWatch)
            "away" -> WatchHomeContent(home(connected = false), NoWatch)
            "connect" -> WatchHomeContent(home(paired = false, connected = false), NoWatch)
            "health" -> TodayContent(today(true), {}, {}, {}, {})
            "nodata" -> TodayContent(today(false), {}, {}, {}, {})
            "setup" -> SetupScreen {}
            "you" -> YouScreen({}, {})
            "alarms" -> CompositionLocalProvider(LocalBack provides {}) {
                Screen("Alarms") {
                    AlarmRow(WatchAlarm(6, 30, true, 0x1f), {}, {}, {}, {})
                    AlarmRow(WatchAlarm(8, 15, false, 0x60), {}, {}, {}, {})
                    MainButton("Add alarm", mark = Mark.Plus) {}
                }
            }
            "heartsample" -> CompositionLocalProvider(LocalBack provides {}) {
                Screen("Heart rate") {
                    SpanSwitch(io.github.daneshselwal.cmfcompanion.data.Span.D) {}
                    Figure("68", 64.dpText)
                    TimeChart(line(70f, 16f), from, from + 60000, Palette.Accent, yMin = 40f, yMax = 120f)
                    Column { Fact("Resting", "54 bpm"); Fact("Highest", "148 bpm") }
                    Section("Time in each zone") {
                        Shares(listOf(Share("High", "140 and up", "4%", 4f), Share("Elevated", "100 to 139", "11%", 11f), Share("Normal", "60 to 99", "63%", 63f), Share("Low", "under 60", "22%", 22f)))
                    }
                }
            }
            else -> {   // pages that read the app's own (empty) storage
                val vm: WatchViewModel = viewModel()
                CompositionLocalProvider(LocalBack provides {}) {
                    when (show) {
                        "faces" -> FacesScreen(vm) {}
                        "photo" -> SubPage(vm, Page.WALLPAPER, {}, {})
                        "claude" -> SubPage(vm, Page.CLAUDE, {}, {})
                        "about" -> SubPage(vm, Page.ABOUT, {}, {})
                        "heart" -> MetricPage(vm, Vital.HEART)
                        "sleep" -> SleepPage(vm)
                        "monitoring" -> SubPage(vm, Page.HEALTH, {}, {})
                        "workouts" -> ActivityScreen(vm, null) {}
                        "activity" -> ActivityDetailsPage(vm) {}
                        else -> Page.entries.firstOrNull { it.name.equals(show, true) }?.let { SubPage(vm, it, {}, {}) }
                    }
                }
            }
        }
    }
}

private val Int.dpText get() = androidx.compose.ui.unit.TextUnit(toFloat(), androidx.compose.ui.unit.TextUnitType.Sp)
