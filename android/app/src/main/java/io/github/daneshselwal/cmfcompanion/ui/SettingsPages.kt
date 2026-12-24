package io.github.daneshselwal.cmfcompanion.ui

import android.Manifest
import android.app.Notification
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import io.github.daneshselwal.cmfcompanion.phone.WeatherFetcher
import io.github.daneshselwal.cmfcompanion.protocol.WatchAlarm
import io.github.daneshselwal.cmfcompanion.protocol.WatchContact
import io.github.daneshselwal.cmfcompanion.sync.ExtrasSync
import io.github.daneshselwal.cmfcompanion.sync.HealthConnectImport
import io.github.daneshselwal.cmfcompanion.sync.WatchLink
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Fact
import io.github.daneshselwal.wristlore.design.Figure
import io.github.daneshselwal.wristlore.design.HorizonSheet
import io.github.daneshselwal.wristlore.design.LineRow
import io.github.daneshselwal.wristlore.design.MainButton
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.MarkButton
import io.github.daneshselwal.wristlore.design.Note
import io.github.daneshselwal.wristlore.design.QuietButton
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.SwitchShape
import io.github.daneshselwal.wristlore.design.Title
import io.github.daneshselwal.wristlore.design.Wrist

// Pages behind the Watch and You tabs. Each one is the content of a Screen (see SubPage).

/** A question with one clear answer, in a sheet from the bottom. */
@Composable
internal fun AskSheet(title: String, detail: String, yes: String, onNo: () -> Unit, onYes: () -> Unit) = HorizonSheet(onNo) {
    Title(title, size = 32.sp)
    Say(detail)
    MainButton(yes, onClick = onYes)
    QuietButton("Not now", Modifier.fillMaxWidth(), onClick = onNo)
}

@Composable
internal fun ColumnScope.NotificationsPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(vm.notificationAccessGranted()) }
    LaunchedEffect(Unit) { granted = vm.notificationAccessGranted() }
    Column {
        Toggle("Send to the watch", "WhatsApp, SMS, calls, email and other apps", vm.settings.forwardNotifications) { v -> vm.change(false) { forwardNotifications = v } }
        Toggle("Only when the phone screen is off", "Skip alerts while you use the phone", vm.settings.forwardOnlyWhenScreenOff) { v -> vm.change(false) { forwardOnlyWhenScreenOff = v } }
        Toggle("Call alerts", "The watch’s own incoming-call alert", vm.settings.callAlerts) { v -> vm.change { callAlerts = v } }
    }
    Section("Notification access") {
        Say(
            if (granted) "Allowed. Notifications are sent while the watch is connected."
            else "Android needs you to allow notification access for Everything X. Find it in the list and switch it on.",
        )
        val open = { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        if (granted) QuietButton("Open notification access", mark = Mark.Open, onClick = open)
        else MainButton("Allow notification access", mark = Mark.Open, onClick = open)
        QuietButton("Check again", mark = Mark.Sync) { granted = vm.notificationAccessGranted() }
        if (!granted) Aside("Switch greyed out? Open App info, tap ⋮, choose Allow restricted settings, then try again. You, then Permissions and setup, walks you through it.")
    }
    Section("Try it") {
        Say("Sends a sample alert straight to the watch. If it arrives, the watch side works.")
        QuietButton("Send a test", enabled = !vm.busy, mark = Mark.Bell) { vm.testNotification() }
    }
    MutedApps(vm)
}

@Composable
private fun MutedApps(vm: WatchViewModel) {
    val ctx = LocalContext.current
    var show by remember { mutableStateOf(false) }
    Section("Apps") {
        val n = vm.settings.mutedApps.size
        Say(if (n == 0) "Every app is sent to the watch." else "${if (n == 1) "1 app is" else "$n apps are"} muted. All others are sent to the watch.")
        QuietButton(if (show) "Hide the list" else "Choose apps") { show = !show }
        if (show) {
            val apps = remember {
                val pm = ctx.packageManager
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                    .distinctBy { it.first }.filter { it.first != ctx.packageName }.sortedBy { it.second.lowercase() }
            }
            Column {
                apps.forEach { (pkg, label) ->
                    Toggle(label, pkg, pkg !in vm.settings.mutedApps) { v ->
                        vm.change(false) { mutedApps = if (v) mutedApps - pkg else mutedApps + pkg }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.ProfilePage(vm: WatchViewModel) {
    vm.settingsVersion // redraw (and step from the new value) after every change
    val s = vm.settings
    Say("The watch uses these for calories and distance. They stay on this phone and the watch, nowhere else.")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("Male", s.male) { vm.change { male = true; profileSet = true } }
        Chip("Female", !s.male) { vm.change { male = false; profileSet = true } }
    }
    Column {
        Stepper("Height", s.heightCm, "cm", 120, 230, 1) { v -> vm.change { heightCm = v; profileSet = true } }
        Stepper("Weight", s.weightKg, "kg", 30, 200, 1) { v -> vm.change { weightKg = v; profileSet = true } }
        Stepper("Year of birth", s.birthYear, "", 1930, 2015, 1) { v -> vm.change { birthYear = v; profileSet = true } }
    }
    Aside(if (s.profileSet) "Sent to the watch: age ${s.age}." else "Not sent yet. Change any value to send it.")
}

@Composable
internal fun ColumnScope.HealthPage(vm: WatchViewModel) {
    LaunchedEffect(Unit) { vm.readExtrasIfStale() }
    Column {
        Toggle("Heart rate", "All day", vm.monitorHr) { vm.setMonitoring(hr = it) }
        Toggle("Blood oxygen", "Now and then, mostly while you are still or asleep", vm.monitorSpo2) { vm.setMonitoring(spo2 = it) }
        Toggle("Stress", "Estimated from heart-rate variability", vm.monitorStress) { vm.setMonitoring(stress = it) }
        val x by vm.extras.collectAsState()
        x.vitality?.let { v ->
            Toggle("Vitality score", "The watch’s daily activity score from heart-rate zones", v) { on ->
                vm.extra("Vitality") { ExtrasSync.setVitality(this, on) }
            }
        }
    }
    Aside("Sleep is always tracked when you wear the watch to bed. More monitoring uses more battery.")
    Section("Alerts on the watch") {
        Column {
            Stepper("High heart rate alert", vm.settings.hrHigh, "bpm", 0, 200, 5, offText = "Off") { v -> vm.change { hrHigh = if (v < 100) 0 else v } }
            Stepper("Low heart rate alert", vm.settings.hrLow, "bpm", 0, 60, 5, offText = "Off") { v -> vm.change { hrLow = if (v < 30) 0 else v } }
            Stepper("Low blood oxygen alert", vm.settings.spo2Low, "%", 0, 95, 1, offText = "Off") { v -> vm.change { spo2Low = if (v < 80) 0 else v } }
        }
    }
    HistoryImport(vm)
    Disclaimer()
}

/** Bring in the history Nothing X saved in Health Connect before this app took over. */
@Composable
private fun HistoryImport(vm: WatchViewModel) {
    val ctx = LocalContext.current
    val hc = HealthConnectImport
    if (!remember { hc.available(ctx) }) return
    val ask = rememberLauncherForActivityResult(
        androidx.health.connect.client.PermissionController.createRequestPermissionResultContract(),
    ) { granted -> if (granted.containsAll(hc.PERMISSIONS)) vm.importHealthConnect() }
    Section("Your Nothing X history") {
        Say(
            "Nothing X saved your past steps, heart rate, blood oxygen and sleep in Health Connect. Copy them here so your " +
                "charts start from the beginning. Only its data from before this app’s first sync is read, so nothing " +
                "is counted twice. Health Connect itself is never changed.",
        )
        QuietButton("Import history", enabled = !vm.busy, mark = Mark.Save) { ask.launch(hc.PERMISSIONS) }
    }
}

@Composable
internal fun ColumnScope.AlarmsPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    val alarms = vm.settings.alarms
    fun save(list: List<WatchAlarm>) = vm.change(false) { this.alarms = list }.also { WatchLink.settingsChanged() }
    fun edit(i: Int, a: WatchAlarm) = save(alarms.toMutableList().also { it[i] = a })
    if (alarms.isEmpty()) Say("No alarms yet. Alarms you add here replace the ones on the watch.")
    alarms.forEachIndexed { i, a ->
        AlarmRow(
            a, onToggle = { edit(i, a.copy(enabled = it)) }, onDays = { edit(i, a.copy(repeat = it)) },
            onTime = { TimePickerDialog(ctx, { _, h, m -> edit(i, a.copy(hour = h, minute = m)) }, a.hour, a.minute, vm.settings.time24h).show() },
            onDelete = { save(alarms.toMutableList().also { it.removeAt(i) }) },
        )
    }
    if (alarms.size < 10) MainButton("Add alarm", mark = Mark.Plus) {
        TimePickerDialog(ctx, { _, h, m -> save(alarms + WatchAlarm(h, m)) }, 7, 0, vm.settings.time24h).show()
    }
}

private val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

@Composable
internal fun AlarmRow(a: WatchAlarm, onToggle: (Boolean) -> Unit, onTime: () -> Unit, onDays: (Int) -> Unit, onDelete: () -> Unit) {
    val c = Wrist.light
    val time = "%02d:%02d".format(a.hour, a.minute)
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClickLabel = "Change the time", onClick = onTime).padding(vertical = 4.dp)) {
                Figure(time, 52.sp, if (a.enabled) c.ink else c.muted)
                Aside(repeatText(a.repeat) + if (a.enabled) "" else ", off")
            }
            MarkButton(Mark.Trash, "Delete the $time alarm", onClick = onDelete)
            Box(
                Modifier.toggleable(a.enabled, role = Role.Switch, onValueChange = onToggle).semantics { contentDescription = "Alarm $time" }.heightIn(min = 48.dp),
                Alignment.Center,
            ) { SwitchShape(a.enabled) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            DAY_NAMES.forEachIndexed { d, name ->
                val bit = 1 shl d
                val on = a.repeat and bit != 0
                Box(
                    Modifier.weight(1f).clip(CircleShape).background(if (on) c.accent else c.raised)
                        .toggleable(on, role = Role.Checkbox) { onDays(a.repeat xor bit) }.semantics { contentDescription = name }.heightIn(min = 44.dp),
                    Alignment.Center,
                ) { Text(name.take(1), fontSize = 14.sp, color = if (on) c.onAccent else c.ink) }
            }
        }
    }
}

private fun repeatText(r: Int): String = when (r) {
    0 -> "Once"
    0x7f -> "Every day"
    0x1f -> "Weekdays"
    0x60 -> "Weekends"
    else -> DAY_NAMES.filterIndexed { i, _ -> r and (1 shl i) != 0 }.joinToString(", ") { it.take(3) }
}

@Composable
internal fun ColumnScope.RemindersPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    val s = vm.settings
    Column {
        Toggle("Stand up", "A nudge when you have been still too long", s.standOn) { v -> vm.change { standOn = v } }
        if (s.standOn) Stepper("Every", s.standMinutes, "minutes", 30, 180, 15) { v -> vm.change { standMinutes = v } }
        Toggle("Drink water", "Regular nudges through the day", s.waterOn) { v -> vm.change { waterOn = v } }
        if (s.waterOn) Stepper("Every", s.waterMinutes, "minutes", 30, 180, 15) { v -> vm.change { waterMinutes = v } }
    }
    Section("Quiet hours") {
        Say("No reminders between these times.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton("From %02d:%02d".format(s.quietStart / 60, s.quietStart % 60)) {
                TimePickerDialog(ctx, { _, h, m -> vm.change { quietStart = h * 60 + m } }, s.quietStart / 60, s.quietStart % 60, s.time24h).show()
            }
            QuietButton("To %02d:%02d".format(s.quietEnd / 60, s.quietEnd % 60)) {
                TimePickerDialog(ctx, { _, h, m -> vm.change { quietEnd = h * 60 + m } }, s.quietEnd / 60, s.quietEnd % 60, s.time24h).show()
            }
        }
    }
}

@Composable
internal fun ColumnScope.DisplayPage(vm: WatchViewModel) {
    val s = vm.settings
    Column {
        Toggle("Raise to wake", "The screen turns on when you lift your wrist", s.liftToWake) { v -> vm.change { liftToWake = v } }
        Toggle("24-hour time", "Off: 12-hour with AM and PM", s.time24h) { v -> vm.change { time24h = v } }
        Toggle("Kilometres", "Off: miles", s.metric) { v -> vm.change { metric = v } }
        Toggle("Celsius", "Off: Fahrenheit", s.celsius) { v -> vm.change { celsius = v } }
        Stepper("Daily step goal", s.stepGoal, "steps", 1000, 50000, 1000) { v -> vm.change { stepGoal = v } }
    }
    QuietButton("Send all settings again", enabled = !vm.busy, mark = Mark.Sync) { vm.resendSettings() }
}

@Composable
internal fun ColumnScope.WeatherPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.change(false) { weatherEnabled = ok }
        if (ok) vm.sendWeatherNow()
    }
    val hasPerm = WeatherFetcher.hasLocationPermission(ctx)
    Toggle("Weather on the watch", "Sent when the watch connects and every hour", vm.settings.weatherEnabled && hasPerm) { v ->
        if (v && !WeatherFetcher.hasLocationPermission(ctx)) perm.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        else vm.change(false) { weatherEnabled = v }
    }
    if (vm.settings.weatherEnabled && !hasPerm) Note("Weather needs your rough location. Tap the switch to allow it.")
    if (vm.settings.weatherEnabled && hasPerm) QuietButton("Update weather now", enabled = !vm.busy, mark = Mark.Cloud) { vm.sendWeatherNow() }
    Aside("Uses Open-Meteo, free and without an account. Only your rough position, rounded to about 1 km, is sent to it.")
}

@Composable
internal fun ColumnScope.ContactsPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    val contacts = vm.settings.contacts
    fun save(list: List<WatchContact>) {
        vm.change(false) { this.contacts = list }
        WatchLink.settingsChanged()
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@rememberLauncherForActivityResult
        ctx.contentResolver.query(
            uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null,
        )?.use { c ->
            if (c.moveToFirst()) save(contacts + WatchContact(c.getString(0) ?: "", c.getString(1) ?: ""))
        }
    }
    if (contacts.isEmpty()) Say("No contacts yet. Contacts you add here replace the ones on the watch.")
    Column {
        contacts.forEachIndexed { i, c ->
            LineRow(c.name, c.number, Mark.Person, trailing = {
                MarkButton(Mark.Trash, "Remove ${c.name}") { save(contacts.toMutableList().also { it.removeAt(i) }) }
            })
        }
    }
    if (contacts.size < 20) MainButton("Add contact", mark = Mark.Plus) {
        pick.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
    }
}

@Composable
internal fun ColumnScope.MusicPage(vm: WatchViewModel) {
    Column {
        Toggle("Music control", "See the track on the watch. Play, pause, skip and change the volume there.", vm.settings.musicControl) { v -> vm.change(false) { musicControl = v } }
        Toggle("Find my phone", "The watch can make this phone ring loudly", vm.settings.findPhone) { v -> vm.change(false) { findPhone = v } }
    }
    Aside("Both need Stay connected and notification access, because Android gives media control through it.")
    Section("Find my watch") {
        Say("Makes the watch ring and vibrate.")
        QuietButton("Ring the watch", enabled = !vm.busy, mark = Mark.Find) { vm.findWatch() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.AboutPage(vm: WatchViewModel, onCheck: () -> Unit, onPickKeyFile: () -> Unit) {
    val log by vm.log.collectAsState()
    val history by remember { vm.dao.syncHistory() }.collectAsState(initial = emptyList())
    var pasting by remember { mutableStateOf(false) }
    var pasted by remember { mutableStateOf("") }
    var confirmForget by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    Column {
        Fact("Watch", vm.info.name ?: "Not connected yet")
        Fact("Firmware", vm.info.firmware ?: "—")
        vm.info.seenAt?.let { Fact("Last seen", "${vm.day(it)} ${vm.time(it)}") }
        vm.keyFingerprint?.let { Fact("Key fingerprint", it) }
        Toggle("Sync every hour", "A backup in case the connection service is stopped", vm.autoSync) { vm.updateAutoSync(it) }
    }
    if (vm.keyFingerprint != null) Aside("The key itself never leaves this phone.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuietButton("Check watch", enabled = !vm.busy && vm.paired, mark = Mark.Watch, onClick = onCheck)
        QuietButton(if (pasting) "Cancel" else "Paste a key", mark = Mark.Key) { pasting = !pasting; pasted = "" }
        QuietButton("Open a key file", mark = Mark.Open, onClick = onPickKeyFile)
    }
    if (pasting) {
        OutlinedTextField(pasted, { pasted = it }, label = { Text("32 characters, 0 to 9 and a to f") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        MainButton("Save key", enabled = pasted.isNotBlank()) { vm.importKey(pasted); pasted = ""; pasting = false }
    }
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
        Note("Allow notifications for this app so the connection status and the find-my-phone alert can show.")
    if (history.isNotEmpty()) Section("Recent syncs") {
        Column { history.take(8).forEach { h -> Fact("${vm.day(h.finishedAt)} ${vm.time(h.finishedAt)}", "${h.records} records") } }
    }
    Section("Log") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton("Share log", mark = Mark.Share) {
                val text = log.reversed().joinToString("\n")
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share log"))
            }
            QuietButton(if (showLog) "Hide log" else "Show log") { showLog = !showLog }
        }
        if (showLog) log.take(120).forEach { Aside(it, Modifier.alpha(.9f)) }
    }
    if (vm.paired) WordAction(enabled = !vm.busy, onClick = { confirmForget = true }) { Text("Forget this watch") }
    if (confirmForget) AskSheet(
        "Forget this watch?",
        "Removes the key from this phone. Your synced data stays. To use the watch again, reset or unbind it and tap Connect watch.",
        "Forget", { confirmForget = false },
    ) { vm.forgetWatch(); confirmForget = false }
}
