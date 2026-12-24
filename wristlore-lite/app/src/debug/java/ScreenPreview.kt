package io.github.daneshselwal.wristlorelite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.daneshselwal.wristlore.design.Daylight

/** adb shell am start -n …/.ScreenPreview --es show faces --es face Lagoon --ez night true */
class ScreenPreview : ComponentActivity() {
    private var ui by mutableStateOf(LiteState())

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val show = intent.getStringExtra("show") ?: "faces"
        val names = Gallery.ordered(assets.list("faces").orEmpty().filter { it.endsWith(".bin") }.map { it.removeSuffix(".bin") })
        val sample = "Nothing X  /  2026-12-22 to 2026-12-24\nHealth Connect · UTC\nRead: steps, distance, sleep\n\n" +
            "2026-12-24   6204 steps · 4.25 km · Sleep sessions 7h 44m · Resting HR 54 bpm\n\n" +
            "2026-12-23   9310 steps · 6.80 km · Sleep sessions 6h 58m · Run 32 min\n\n" +
            "2026-12-22   7045 steps · 5.02 km · Sleep sessions 7h 12m\n\nSample values for this preview."
        val base = LiteState(names = names, selection = intent.getStringExtra("face") ?: "ClaudeSun", keySaved = true)
        ui = when (show) {
            "nokey" -> base.copy(keySaved = false)
            "installing" -> base.copy(busy = true).progress("Sending ${Gallery.title(base.selection)}   62%")
            "problem" -> base.copy(problem = true, note = "Watch is busy. Nothing X may be connected. Retry after the connection is released. Do not unbind.")
            "tint" -> base.copy(tint = "Mint")
            "weather" -> base.copy(weather = "Rain")
            "custom" -> base.copy(selection = CUSTOM, customName = "My face", note = "File checked. Nothing has been sent yet.")
            "all" -> base.copy(sheet = Sheet.AllFaces)
            "ask" -> base.copy(sheet = Sheet.Ask("Install ${Gallery.title(base.selection)}?",
                "Keep the watch nearby. If Nothing X is connected, the upload will stop. No faces will be removed.", "Install", Gallery.warning("Claude Sun 6")) {})
            "key" -> base.copy(sheet = Sheet.Key)
            "photos" -> base.copy(tab = Tab.Photos)
            "report" -> base.copy(tab = Tab.Report)
            "loading" -> base.copy(tab = Tab.Report, busy = true, note = "Reading Nothing X records…")
            "error" -> base.copy(tab = Tab.Report, problem = true, note = "No Nothing X records for these dates. Sync in Nothing X and check its Health Connect settings.")
            "days" -> base.copy(tab = Tab.Report, preview = sample)
            "watch" -> base.copy(tab = Tab.Watch)
            "watchnokey" -> base.copy(tab = Tab.Watch, keySaved = false)
            else -> base
        }
        val daylight = Daylight(intent.getBooleanExtra("night", false))
        setContent {
            LaunchedEffect(daylight.dark) { clearBars(daylight.dark) }
            LiteApp(ui, daylight, Sample()) {}
        }
    }

    private inner class Sample : LiteActions {
        override fun go(tab: Tab) { ui = ui.copy(tab = tab) }
        override fun showSheet(sheet: Sheet) { ui = ui.copy(sheet = sheet) }
        override fun closeSheet() { ui = ui.copy(sheet = null) }
        override fun select(name: String) { ui = ui.copy(selection = name, tint = if (name == ui.selection) ui.tint else null) }
        override fun weather(kind: String) { ui = ui.copy(weather = kind) }
        override fun tint(key: String?) { ui = ui.copy(tint = key) }
        override fun period(days: Int) { ui = ui.copy(period = days) }
        override fun saveCopy() {}
        override fun importFile() {}
        override fun install() {}
        override fun savePhoto(scene: String) {}
        override fun checkSharedLink() {}
        override fun checkSaved() {}
        override fun forget() {}
        override fun pauseGuide() {}
        override fun openNothing() {}
        override fun setUp() {}
        override fun pickWatch(index: Int) {}
        override fun pairNew() {}
        override fun verifyKey(text: String) {}
        override fun askHealth() {}
        override fun readReport() {}
        override fun saveReportCopy() {}
        override fun shareReport() {}
    }
}
