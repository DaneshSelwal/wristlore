package io.github.daneshselwal.cmfcompanion.ui

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.cmfcompanion.R
import io.github.daneshselwal.cmfcompanion.ai.VoiceToClaudeActivity
import io.github.daneshselwal.cmfcompanion.protocol.Features
import io.github.daneshselwal.cmfcompanion.records.Workouts
import io.github.daneshselwal.cmfcompanion.sync.WatchLink
import io.github.daneshselwal.wristlore.design.AtCenter
import io.github.daneshselwal.wristlore.design.Disc
import io.github.daneshselwal.wristlore.design.Display
import io.github.daneshselwal.wristlore.design.Figure
import io.github.daneshselwal.wristlore.design.Lens
import io.github.daneshselwal.wristlore.design.LineRow
import io.github.daneshselwal.wristlore.design.MainButton
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.MeasuredStage
import io.github.daneshselwal.wristlore.design.Note
import io.github.daneshselwal.wristlore.design.QuietButton
import io.github.daneshselwal.wristlore.design.RimRing
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.StepsList
import io.github.daneshselwal.wristlore.design.SunSwitch
import io.github.daneshselwal.wristlore.design.Title
import io.github.daneshselwal.wristlore.design.TopLine
import io.github.daneshselwal.wristlore.design.World
import io.github.daneshselwal.wristlore.design.WorldPage
import io.github.daneshselwal.wristlore.design.Wrist
import io.github.daneshselwal.wristlore.design.turnsTheSun
import io.github.daneshselwal.wristlore.design.watchStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A page behind the tabs: its title, its short name in lists, and its icon. */
enum class Page(val title: String, val label: String, val mark: Mark) {
    CARDS("Widgets", "Widgets", Mark.Cards),
    WORLD_CLOCK("World clock", "World clock", Mark.Globe),
    WORKOUTS("Workouts on the watch", "Workouts", Mark.Run),
    DISPLAY("Display and units", "Display and units", Mark.Sliders),
    NOTIFICATIONS("Notifications", "Notifications", Mark.Bell),
    QUICK_REPLIES("Quick replies", "Quick replies", Mark.Reply),
    CALLS("Calls and audio", "Calls and audio", Mark.Phone),
    MUSIC("Music and find phone", "Music, find phone", Mark.Music),
    CAMERA("Camera remote", "Camera remote", Mark.Camera),
    CONTACTS("Frequent contacts", "Contacts", Mark.Person),
    HEALTH("Health monitoring", "Monitoring", Mark.Heart),
    SLEEP("Quiet and sleep", "Quiet and sleep", Mark.Moon),
    REMINDERS("Reminders", "Reminders", Mark.Glass),
    WOMEN("Cycle tracking", "Cycle tracking", Mark.Cycle),
    ALARMS("Alarms", "Alarms", Mark.Alarm),
    TODO("To-do", "To-do", Mark.Todo),
    WEATHER("Weather", "Weather", Mark.Cloud),
    WALLPAPER("Wallpaper", "Wallpaper", Mark.Photo),
    PROFILE("Body details", "Body details", Mark.Person),
    CLAUDE("Claude", "Claude", Mark.Spark),
    APPEARANCE("Appearance", "Appearance", Mark.Sun),
    ABOUT("About this watch", "About", Mark.Info),
}

private val GROUPS: List<Pair<String, List<Page>>> = listOf(
    "On your wrist" to listOf(Page.CARDS, Page.WORLD_CLOCK, Page.WORKOUTS, Page.DISPLAY),
    "From your phone" to listOf(Page.NOTIFICATIONS, Page.QUICK_REPLIES, Page.CALLS, Page.MUSIC, Page.CAMERA, Page.CONTACTS),
    "Health" to listOf(Page.HEALTH, Page.SLEEP, Page.REMINDERS, Page.WOMEN),
    "Plan" to listOf(Page.ALARMS, Page.TODO, Page.WEATHER),
)

/** Everything the Watch tab shows. */
class WatchHomeState(
    val paired: Boolean, val connected: Boolean, val busy: Boolean, val status: String, val name: String,
    val battery: Int?, val charging: Boolean, val lastSeen: String?, val face: ImageBitmap?, val faceName: String?,
    val stayConnected: Boolean, val needsSetup: Boolean, val percent: Int? = null,
)

interface WatchHomeActions {
    fun connect()
    fun sync()
    fun find()
    fun report()
    fun stayConnected(on: Boolean)
    fun open(page: Page)
    fun setup()
    fun claudeVoice()
    /** The sun was turned: remember day or night. */
    fun turned(night: Boolean)
}

@Composable
fun WatchHome(vm: WatchViewModel, onConnect: () -> Unit, onSync: () -> Unit, onOpenSetup: () -> Unit, onOpen: (Page) -> Unit) {
    val ctx = LocalContext.current
    val connected by vm.connected.collectAsState()
    vm.settingsVersion // read so the screen redraws when settings change
    LaunchedEffect(connected) { vm.refreshInfo() }
    val current = currentFace(vm)
    val previews = rememberFacePreviews()
    val state = WatchHomeState(
        paired = vm.paired, connected = connected, busy = vm.busy, status = vm.status, name = vm.info.name ?: "CMF watch",
        battery = vm.info.battery, charging = vm.info.charging, lastSeen = vm.info.seenAt?.let { "${vm.day(it)} at ${vm.time(it)}" },
        face = current?.let { previews[it] }, faceName = current, stayConnected = vm.settings.keepConnected,
        needsSetup = !Perms.allEssential(ctx), percent = vm.faceProgress,
    )
    WatchHomeContent(state, object : WatchHomeActions {
        override fun connect() = onConnect()
        override fun sync() = onSync()
        override fun find() = vm.findWatch()
        override fun report() = vm.createReport()
        override fun stayConnected(on: Boolean) = vm.setKeepConnected(on)
        override fun open(page: Page) = onOpen(page)
        override fun setup() = onOpenSetup()
        override fun turned(night: Boolean) = vm.chooseTheme(if (night) "dark" else "light")
        // The watch's voice-assistant button opens Claude (VoiceToClaudeActivity). Tap to try it.
        override fun claudeVoice() { runCatching { ctx.startActivity(Intent(ctx, VoiceToClaudeActivity::class.java)) } }
    })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchHomeContent(s: WatchHomeState, actions: WatchHomeActions) = MeasuredStage { width, tall, inset ->
    val shape = watchStage(width, tall, inset)
    val world = LocalWorld.current
    val daylight = LocalDaylight.current
    val scope = rememberCoroutineScope()
    val asleep = !s.paired || !s.connected
    WorldPage(shape, daylight, { world }, sky = {
        Box(Modifier.fillMaxSize().turnsTheSun(shape, daylight, scope, actions::turned)) {
            AtCenter(shape) {
                val told = listOfNotNull("Your watch", s.faceName?.let { "showing $it" }, "not connected".takeIf { asleep }).joinToString(", ")
                Lens(shape.radius * 2, Wrist.light.rim, Modifier.semantics(mergeDescendants = true) { contentDescription = told }) { Glass(s.face, asleep) }
            }
            if (s.percent != null) RimRing(shape, s.percent / 100f, Wrist.light.accent, "Installing")
            else if (s.paired && s.battery != null && s.connected) RimRing(shape, s.battery / 100f, Wrist.light.accent, "Battery")
            SunSwitch(shape, daylight, actions::turned)
        }
        TopLine(LocalContext.current.getString(R.string.app_name))
    }) {
        if (!s.paired) {
            Title("Connect your watch")
            StatusText(s.busy, s.status)
            StepsList(listOf(
                "In the phone’s Bluetooth settings, choose Forget if “CMF Watch Pro 2” is listed.",
                "The watch must be unbound. It shows a QR code when it is.",
                "Keep it next to the phone with its screen on, tap Connect, and confirm on the watch if asked.",
            ))
            MainButton("Connect watch", enabled = !s.busy, onClick = actions::connect)
            if (s.needsSetup) SetupRow(actions::setup)
            LineRow("I already have a watch key", "Paste it or open a key file.", Mark.Key) { actions.open(Page.ABOUT) }
            Disclaimer()
            return@WorldPage
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Title(s.name)
            Say(when {
                s.connected -> listOfNotNull("Connected", s.battery?.let { "$it% battery" }, "charging".takeIf { s.charging }).joinToString(", ") + "."
                else -> "Not connected." + (s.lastSeen?.let { " Last seen $it" + (s.battery?.let { b -> ", with $b% battery." } ?: ".") } ?: "")
            })
        }
        StatusText(s.busy, s.status, s.percent)
        if (!s.connected) {
            MainButton("Sync now", enabled = !s.busy, onClick = actions::sync)
            Note("Close Nothing X if it is open. The watch talks to one app at a time.")
        }
        if (s.needsSetup) SetupRow(actions::setup)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton("Find watch", enabled = !s.busy, mark = Mark.Find, onClick = actions::find)
            if (s.connected) QuietButton("Sync now", enabled = !s.busy, mark = Mark.Sync, onClick = actions::sync)
            QuietButton("Watch report", enabled = !s.busy, mark = Mark.Report, onClick = actions::report)
        }
        Toggle("Stay connected", "For notifications, music, quick replies and finding your phone", s.stayConnected, actions::stayConnected)
        GROUPS.forEach { (title, pages) ->
            Section(title) {
                Column {
                    pages.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            pair.forEach { p -> Door(p, Modifier.weight(1f)) { actions.open(p) } }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        LineRow("Claude voice", "The watch’s voice button opens Claude. Tap to try it.", Mark.Spark, onClick = actions::claudeVoice)
        Disclaimer()
    }
}

@Composable
private fun Door(page: Page, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Disc(page.mark)
        Spacer(Modifier.width(12.dp))
        Text(page.label, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
    }
}

/** The current face behind the glass, or the time when its picture is not known. Grey while the watch is away. */
@Composable
private fun Glass(face: ImageBitmap?, asleep: Boolean) {
    if (face != null) {
        val dim = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f); timesAssign(ColorMatrix().apply { setToScale(.55f, .55f, .55f, 1f) }) })
        Image(face, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = dim.takeIf { asleep })
    } else Box(Modifier.fillMaxSize(), Alignment.Center) {
        val now = remember { java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) }
        Figure(if (asleep) "--:--" else now, 56.sp, if (asleep) Color(0xFF7E8790) else Color.White)
    }
}

/** Name of the face the watch shows now, if this app put it there. */
@Composable
fun currentFace(vm: WatchViewModel): String? {
    val version by WatchLink.faceListVersion.collectAsState()
    return remember(version, vm.settingsVersion) { vm.facesOnWatch().firstOrNull { it.id == vm.settings.lastFaceId }?.name }
}

/** Face name to picture for the faces this app ships. Read once, off the main thread. */
@Composable
fun rememberFacePreviews(): Map<String, ImageBitmap> {
    val assets = LocalContext.current.applicationContext.assets
    val previews by produceState(emptyMap<String, ImageBitmap>()) {
        value = withContext(Dispatchers.IO) {
            runCatching { assets.list("faces")?.filter { it.endsWith(".bin") }.orEmpty() }.getOrDefault(emptyList()).mapNotNull { f ->
                runCatching {
                    val name = Features.checkWatchface(assets.open("faces/$f").use { it.readBytes() })?.name ?: return@runCatching null
                    name to assets.open("faces/${f.removeSuffix(".bin")}.png").use { BitmapFactory.decodeStream(it).asImageBitmap() }
                }.getOrNull()
            }.flatMap { (n, img) ->
                // "Claude Sun 2" also covers "Claude Sun" (each new build gets a new name so the watch reloads it)
                listOf(n to img, n.replace(Regex(" \\d+$"), "") to img)
            }.reversed().toMap()
        }
    }
    return previews
}

/** The page you opened from a tab. */
@Composable
fun SubPage(vm: WatchViewModel, page: Page, onCheck: () -> Unit, onPickKeyFile: () -> Unit) = Screen(page.title) {
    StatusLine(vm)
    if (vm.settingsVersion >= 0) when (page) {
        Page.CARDS -> CardsPage(vm)
        Page.WORLD_CLOCK -> WorldClockPage(vm)
        Page.WORKOUTS -> WorkoutsPage(vm)
        Page.DISPLAY -> DisplayPage(vm)
        Page.NOTIFICATIONS -> NotificationsPage(vm)
        Page.QUICK_REPLIES -> QuickRepliesPage(vm)
        Page.CALLS -> CallsPage(vm)
        Page.MUSIC -> MusicPage(vm)
        Page.CAMERA -> CameraPage(vm)
        Page.CONTACTS -> ContactsPage(vm)
        Page.HEALTH -> HealthPage(vm)
        Page.SLEEP -> SleepDndPage(vm)
        Page.REMINDERS -> RemindersPage(vm)
        Page.WOMEN -> WomenHealthPage(vm)
        Page.ALARMS -> AlarmsPage(vm)
        Page.TODO -> TodoPage(vm)
        Page.WEATHER -> WeatherPage(vm)
        Page.WALLPAPER -> WallpaperPage(vm)
        Page.PROFILE -> ProfilePage(vm)
        Page.CLAUDE -> ClaudePage(vm)
        Page.APPEARANCE -> Column {
            listOf("light" to "Day", "dark" to "Night", "system" to "Follow the phone").forEach { (key, label) ->
                ChoiceRow(label, vm.theme == key) { vm.chooseTheme(key) }
            }
        }
        Page.ABOUT -> AboutPage(vm, onCheck, onPickKeyFile)
    }
}

/** The You tab. */
@Composable
fun YouScreen(onOpen: (Page) -> Unit, onOpenSetup: () -> Unit) = Screen("You") {
    Column {
        LineRow("Body details", "Height, weight and age, for calories and distance", Mark.Person) { onOpen(Page.PROFILE) }
        LineRow("Claude", "Let Claude read your health data", Mark.Spark) { onOpen(Page.CLAUDE) }
        LineRow("Appearance", "Day, night or follow the phone", Mark.Sun) { onOpen(Page.APPEARANCE) }
        LineRow("Permissions and setup", "What the app is allowed to do", Mark.Shield, onClick = onOpenSetup)
        LineRow("About this watch", "Firmware, key, sync history and log", Mark.Info) { onOpen(Page.ABOUT) }
    }
}
