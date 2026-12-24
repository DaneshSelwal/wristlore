package io.github.daneshselwal.cmfcompanion.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.cmfcompanion.protocol.Extras
import io.github.daneshselwal.cmfcompanion.sync.ExtrasSync
import io.github.daneshselwal.cmfcompanion.sync.WatchSettings
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Fact
import io.github.daneshselwal.wristlore.design.Figure
import io.github.daneshselwal.wristlore.design.Glyph
import io.github.daneshselwal.wristlore.design.Heading
import io.github.daneshselwal.wristlore.design.HorizonSheet
import io.github.daneshselwal.wristlore.design.LineRow
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.MarkButton
import io.github.daneshselwal.wristlore.design.Pick
import io.github.daneshselwal.wristlore.design.QuietButton
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.StepsList
import io.github.daneshselwal.wristlore.design.World
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date

/** "Read from the watch" line shown at the top of every read-first page; reads on open when stale. */
@Composable
internal fun ReadBar(vm: WatchViewModel) {
    val s by vm.extras.collectAsState()
    val connected by vm.connected.collectAsState()
    LaunchedEffect(connected) { vm.readExtrasIfStale() }
    val told = if (s.readAt == 0L) "Not read from the watch yet" else "Read from the watch ${agoText(s.readAt)}"
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Aside(told)
            if (!connected) Aside("Not connected")
        }
        QuietButton(if (vm.busy) "Working…" else "Refresh", enabled = !vm.busy, mark = Mark.Sync) { vm.readExtras() }
    }
}

private fun agoText(sec: Long): String {
    val d = System.currentTimeMillis() / 1000 - sec
    return when {
        d < 60 -> "just now"
        d < 3600 -> "${d / 60} min ago"
        d < 86400 -> "${d / 3600} h ago"
        else -> "${d / 86400} d ago"
    }
}

@Composable
private fun Unknown() = Say("Not read yet. Connect the watch and tap Refresh.")

// ---------------------------------------------------------------- sleep & do not disturb

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepDndPage(vm: WatchViewModel) {
    val s by vm.extras.collectAsState()
    ReadBar(vm)
    Column {
        if (s.dnd == null) Unknown()
        else Toggle("Do not disturb", "Silences alerts and keeps the screen dark until you switch it off", s.dnd!!) { v ->
            vm.extra("Do not disturb") { ExtrasSync.setDnd(this, v) }
        }
    }
    Section("Sleep goal") {
        val t = s.sleepTarget
        if (t == null) Unknown()
        else {
            Figure("${t / 60}h %02dm".format(t % 60), 52.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(-30, -15, 15, 30).forEach { d ->
                    Chip(if (d > 0) "+$d min" else "−${-d} min", false) {
                        val v = (t + d).coerceIn(Extras.SLEEP_MIN, Extras.SLEEP_MAX)
                        if (v != t) vm.extra("Sleep goal") { ExtrasSync.setSleepTarget(this, v) }
                    }
                }
            }
            Hint("The watch scores your night against this goal. From 4 to 24 hours.")
        }
    }
}

// ---------------------------------------------------------------- workouts

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkoutsPage(vm: WatchViewModel) {
    val s by vm.extras.collectAsState()
    var editing by remember { mutableStateOf<List<Int>?>(null) }
    var search by remember { mutableStateOf("") }
    ReadBar(vm)
    Section("Automatic detection") {
        if (s.sportDetect == null) Unknown()
        else Toggle("Detect workouts", "Asks to record when you run, walk or cycle for a while", s.sportDetect!!) { v ->
            vm.extra("Workout detection") { ExtrasSync.setSportDetect(this, v) }
        }
    }
    Section("Workout list on the watch") {
        val list = editing ?: s.sports
        if (list == null) Unknown()
        else {
            Hint("${list.size} of ${Extras.MAX_SPORTS} workouts, in the order the watch shows them.")
            list.forEachIndexed { i, code ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Figure("${i + 1}", 20.sp, Palette.Dim, Modifier.widthIn(min = 30.dp))
                    Say(Extras.sportName(code), Modifier.weight(1f))
                    if (i > 0) MarkButton(Mark.Up, "Move ${Extras.sportName(code)} up") { editing = list.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) } }
                    if (list.size > 1) MarkButton(Mark.Trash, "Remove ${Extras.sportName(code)}") { editing = list - code }
                }
            }
            if (editing != null && editing != s.sports) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MainAction(enabled = !vm.busy, onClick = {
                        val l = editing!!
                        vm.extra("Workout list") { ExtrasSync.setSports(this, l) }
                        editing = null
                    }) { Text("Save to watch") }
                    QuietAction(onClick = { editing = null }) { Text("Undo") }
                }
            }
        }
    }
    val list = editing ?: s.sports
    if (list != null && list.size < Extras.MAX_SPORTS) Section("Add a workout") {
        OutlinedTextField(search, { search = it }, label = { Text("Search") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Extras.SPORTS.filter { it.first !in list && (search.isBlank() || it.second.contains(search.trim(), ignoreCase = true)) }
                .sortedBy { it.second }.take(if (search.isBlank()) 24 else 60).forEach { (code, name) ->
                    Chip(name, false) { editing = list + code }
                }
        }
    }
}

// ---------------------------------------------------------------- world clock

@Composable
internal fun WorldClockPage(vm: WatchViewModel) {
    val s by vm.extras.collectAsState()
    var adding by remember { mutableStateOf(false) }
    ReadBar(vm)
    val ids = s.cities
    Section {
        if (ids == null) Unknown()
        else {
            if (ids.isEmpty()) Hint("No cities yet. Add up to ${Extras.MAX_CITIES}.")
            val fmt = remember { DateTimeFormatter.ofPattern(if (vm.settings.time24h) "HH:mm" else "h:mm a") }
            ids.forEach { id ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Extras.cityName(id), fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
                        val zone = Extras.cityZone(id)?.let { runCatching { ZoneId.of(it) }.getOrNull() }
                        Aside(zone?.let { fmt.format(Instant.now().atZone(it)) + " now" } ?: "")
                    }
                    MarkButton(Mark.Trash, "Remove ${Extras.cityName(id)}", enabled = !vm.busy) { vm.extra("World clock") { ExtrasSync.setCities(this, ids - id) } }
                }
            }
            if (ids.size < Extras.MAX_CITIES) MainAction(enabled = !vm.busy, onClick = { adding = true }) { Text("Add city") }
            Hint("City names follow our reading of the watch’s firmware. After you add one, check that the watch shows the same city.")
        }
    }
    if (adding && ids != null) {
        var q by remember { mutableStateOf("") }
        HorizonSheet({ adding = false }) {
            Heading("Add a city")
            OutlinedTextField(q, { q = it }, label = { Text("Search") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
            Column {
                Extras.CITY_CHOICES.filter { it.first !in ids && it.second.contains(q.trim(), ignoreCase = true) }.take(8).forEach { (id, name) ->
                    LineRow(name, mark = Mark.Globe, trailing = { Glyph(Mark.Plus, 20.dp) }) {
                        adding = false
                        vm.extra("World clock") { ExtrasSync.setCities(this, ids + id) }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- quick replies

@Composable
internal fun QuickRepliesPage(vm: WatchViewModel) {
    val s by vm.extras.collectAsState()
    var draft by remember(s.replies) { mutableStateOf(s.replies ?: emptyList()) }
    var newText by remember { mutableStateOf("") }
    ReadBar(vm)
    Section {
        if (s.replies == null) Unknown()
        else {
            if (draft.isEmpty()) Hint("No replies. The watch then uses its built-in ones.")
            draft.forEachIndexed { i, r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Say("“$r”", Modifier.weight(1f))
                    MarkButton(Mark.Trash, "Remove $r") { draft = draft.toMutableList().also { it.removeAt(i) } }
                }
            }
            if (draft.size < Extras.MAX_REPLIES) Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newText, { newText = it.take(120) }, label = { Text("New reply") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f))
                WordAction(enabled = newText.isNotBlank(), onClick = { draft = draft + newText.trim(); newText = "" }) { Text("Add") }
            }
            if (draft != s.replies) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MainAction(enabled = !vm.busy, onClick = { val d = draft; vm.extra("Quick replies") { ExtrasSync.setReplies(this, d) } }) { Text("Save to watch") }
                QuietAction(onClick = { draft = s.replies ?: emptyList() }) { Text("Undo") }
            }
        }
    }
    Section("How it works") {
        Hint(
            "When a message arrives on the watch, pick a reply there. This app answers through the messaging app's own Reply " +
                "(WhatsApp, Messages, Telegram and others that offer one), so no SMS permission is needed. The watch then shows " +
                "Send success or Send fail. Needs notification access and the watch connected.",
        )
    }
}

// ---------------------------------------------------------------- to-do

@Composable
internal fun TodoPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    val s by vm.extras.collectAsState()
    var draft by remember(s.todos) { mutableStateOf(s.todos ?: emptyList()) }
    var text by remember { mutableStateOf("") }
    var time by remember { mutableStateOf(0L) }
    val zone = ZoneId.systemDefault()
    val fmt = remember { DateTimeFormatter.ofPattern(if (vm.settings.time24h) "EEE d MMM, HH:mm" else "EEE d MMM, h:mm a") }
    ReadBar(vm)
    Section {
        if (s.todos == null) Unknown()
        else {
            if (draft.isEmpty()) Hint("Nothing to do. Add items below; the watch reminds you at the time you set.")
            draft.forEachIndexed { i, t ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.text, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
                        Aside(if (t.time > 0) fmt.format(Instant.ofEpochSecond(t.time).atZone(zone)) else "No reminder")
                    }
                    MarkButton(Mark.Trash, "Remove ${t.text}") { draft = draft.toMutableList().also { it.removeAt(i) } }
                }
            }
            if (draft.size < Extras.MAX_TODOS) {
                OutlinedTextField(text, { text = it.take(100) }, label = { Text("New to-do") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    QuietAction(onClick = {
                        val now = java.time.LocalDateTime.now().plusHours(1)
                        DatePickerDialog(ctx, { _, y, mo, d ->
                            TimePickerDialog(ctx, { _, h, mi ->
                                time = java.time.LocalDateTime.of(y, mo + 1, d, h, mi).atZone(zone).toEpochSecond()
                            }, now.hour, 0, vm.settings.time24h).show()
                        }, now.year, now.monthValue - 1, now.dayOfMonth).show()
                    }) { Text(if (time > 0) fmt.format(Instant.ofEpochSecond(time).atZone(zone)) else "Remind me at…") }
                    WordAction(enabled = text.isNotBlank(), onClick = {
                        val id = ((draft.maxOfOrNull { it.id } ?: 0) + 1).coerceAtMost(255)
                        draft = draft + Extras.Todo(id, text.trim(), time)
                        text = ""; time = 0
                    }) { Text("Add") }
                }
            }
            if (draft != s.todos) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MainAction(enabled = !vm.busy, onClick = { val d = draft; vm.extra("To-do list") { ExtrasSync.setTodos(this, d) } }) { Text("Save to watch") }
                QuietAction(onClick = { draft = s.todos ?: emptyList() }) { Text("Undo") }
            }
            Hint("After saving, the app reads the list back from the watch. The first time, check it there too.")
        }
    }
}

// ---------------------------------------------------------------- cards

@Composable
internal fun CardsPage(vm: WatchViewModel) {
    val s by vm.extras.collectAsState()
    var draft by remember(s.cards) { mutableStateOf(s.cards) }
    ReadBar(vm)
    Section {
        val d = draft
        if (d == null) Unknown()
        else {
            Toggle("Loop around", "After the last card, continue with the first", d.cycleScrolling) { v -> draft = d.copy(cycleScrolling = v) }
            d.cards.forEachIndexed { i, c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Figure("${i + 1}", 24.sp, modifier = Modifier.widthIn(min = 30.dp))
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(if (c.type == 2) "Screen ${c.viewId}" else "Widget card", fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
                        Aside(if (c.type == 2) "A full watch screen" else "${c.widgets.size} widgets: " + c.widgets.joinToString { "${it.first}" })
                    }
                    if (i > 0) MarkButton(Mark.Up, "Move card ${i + 1} up") { draft = d.copy(cards = d.cards.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }) }
                }
            }
            if (d != s.cards) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MainAction(enabled = !vm.busy, onClick = { vm.extra("Cards") { ExtrasSync.setCards(this, d) } }) { Text("Save to watch") }
                QuietAction(onClick = { draft = s.cards }) { Text("Undo") }
            }
            Hint("The watch reports cards by number only. Reorder them here and check the watch to see which is which. Cards are only moved, never removed.")
        }
    }
}

// ---------------------------------------------------------------- calls & bluetooth audio

@Composable
internal fun CallsPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    Section("Two Bluetooth links") {
        Hint(
            "This app talks to the watch over Bluetooth Low Energy (notifications, health data, settings). " +
                "Calls, the watch's speaker and microphone, the voice assistant and the camera shutter use a second, " +
                "classic Bluetooth link that Android manages itself.",
        )
    }
    Section("Set up calling from the watch") {
        StepsList(listOf(
            "On the watch, open Settings, then Bluetooth calling, and switch it on.",
            "On the phone, open Bluetooth settings and pair a new device.",
            "Pick the watch entry ending in “-call” or with a headset icon, not the one this app uses.",
            "Allow Phone calls and Contacts when Android asks.",
            "Calls now ring on the watch. Answer and talk there. Its dial pad and contacts call through the phone.",
        ))
        QuietAction(onClick = { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }) { Text("Open Bluetooth settings") }
    }
    Section("Call alerts") {
        Toggle("Ring the watch for calls", "The watch's incoming-call screen (works without classic pairing)", vm.settings.callAlerts) { v -> vm.change { callAlerts = v } }
        Hint("Without classic pairing the watch still shows who is calling; answering then happens on the phone.")
    }
}

// ---------------------------------------------------------------- camera

@Composable
internal fun CameraPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    Section("Camera remote") {
        Hint("Opens the phone camera and tells the watch, so its Camera page shows the shutter. Press it on the watch to take the photo.")
        MainAction(enabled = !vm.busy, onClick = {
            vm.openCameraRemote {
                ctx.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }) { Text("Open camera") }
    }
    Section("Needs classic Bluetooth") {
        Hint(
            "The watch's shutter is a Bluetooth keyboard press (like a selfie remote), sent over the classic Bluetooth link. " +
                "Pair the watch once as described in Calls and audio. Then the shutter works in any camera app.",
        )
    }
}

// ---------------------------------------------------------------- women's health

@Composable
internal fun WomenHealthPage(vm: WatchViewModel) {
    val s by vm.extras.collectAsState()
    ReadBar(vm)
    Section("Cycle tracking on the watch") {
        val w = s.women
        if (w == null) Unknown()
        else {
            Hint("The watch tracks cycles and shows period, fertile and ovulation predictions from these settings.")
            val df = DateTimeFormatter.ofPattern("d MMM yyyy")
            w.dates.forEachIndexed { i, d ->
                Fact("Date ${i + 1}", if (d > 946684800) df.format(Instant.ofEpochSecond(d).atZone(ZoneId.systemDefault())) else "not set")
            }
            Fact("Settings", w.bytes.joinToString(" "))
        }
    }
    Section("Editing") {
        Hint(
            "Read-only for now. The watch stores ten settings and three dates, but which number is the cycle length is not known yet. " +
                "To change it, use Nothing X, then tap Refresh here.",
        )
    }
}

// ---------------------------------------------------------------- face order (on the Watch faces page)

@Composable
internal fun FaceOrder(vm: WatchViewModel, faces: List<WatchViewModel.FaceOnWatch>) {
    val ids = WatchSettings(LocalContext.current).watchFaceIds
    if (ids.size < 2) return
    var order by remember(ids) { mutableStateOf(ids) }
    val names = faces.associate { it.id to it.name }
    Section("Order and current face") {
        Hint("The order you swipe through faces on the watch. Tap Show to switch to a face.")
        order.forEachIndexed { i, id ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Figure("${i + 1}", 20.sp, Palette.Dim, Modifier.widthIn(min = 26.dp))
                Say(names[id] ?: "Face $id", Modifier.weight(1f))
                if (i > 0) MarkButton(Mark.Up, "Move ${names[id] ?: "face $id"} up") { order = order.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) } }
                WordAction(enabled = !vm.busy, onClick = { vm.setFaceOrder(order, i) }) { Text("Show") }
            }
        }
        if (order != ids) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MainAction(enabled = !vm.busy, onClick = { vm.setFaceOrder(order, 0) }) { Text("Save order") }
            QuietAction(onClick = { order = ids }) { Text("Undo") }
        }
    }
}
