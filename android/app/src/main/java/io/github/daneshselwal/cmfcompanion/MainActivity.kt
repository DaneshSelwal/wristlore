package io.github.daneshselwal.cmfcompanion

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.daneshselwal.cmfcompanion.ai.ClaudeLink
import io.github.daneshselwal.cmfcompanion.phone.NotifyListener
import io.github.daneshselwal.cmfcompanion.records.WorkoutInfo
import io.github.daneshselwal.cmfcompanion.sync.WatchSync
import io.github.daneshselwal.cmfcompanion.ui.ActivityDetailsPage
import io.github.daneshselwal.cmfcompanion.ui.ActivityScreen
import io.github.daneshselwal.cmfcompanion.ui.AppTheme
import io.github.daneshselwal.cmfcompanion.ui.FacesScreen
import io.github.daneshselwal.cmfcompanion.ui.LocalBack
import io.github.daneshselwal.cmfcompanion.ui.MetricPage
import io.github.daneshselwal.cmfcompanion.ui.Page
import io.github.daneshselwal.cmfcompanion.ui.Perms
import io.github.daneshselwal.cmfcompanion.ui.SetupScreen
import io.github.daneshselwal.cmfcompanion.ui.SleepPage
import io.github.daneshselwal.cmfcompanion.ui.SubPage
import io.github.daneshselwal.cmfcompanion.ui.TodayScreen
import io.github.daneshselwal.cmfcompanion.ui.Vital
import io.github.daneshselwal.cmfcompanion.ui.WatchHome
import io.github.daneshselwal.cmfcompanion.ui.WatchViewModel
import io.github.daneshselwal.cmfcompanion.ui.YouScreen
import io.github.daneshselwal.cmfcompanion.ui.currentFace
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.Place
import io.github.daneshselwal.wristlore.design.PlacesBar
import io.github.daneshselwal.wristlore.design.Worlds
import io.github.daneshselwal.wristlore.design.Wrist

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    /** cmfcompanion://link?server=…&token=… from the Claude connector's link page. */
    private fun handleLink(intent: Intent?) {
        if (intent?.data?.scheme != "cmfcompanion") return
        val ok = ClaudeLink.handleLink(this, intent.data)
        android.widget.Toast.makeText(this, if (ok) "Linked to Claude connector" else "That link didn't work, try again", android.widget.Toast.LENGTH_LONG).show()
        intent.data = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WatchSync.schedule(applicationContext)
        handleLink(intent)
        setContent {
            val vm: WatchViewModel = viewModel()
            // The app wears the face on the watch; with no watch set up it is a calm sea.
            AppTheme(vm.theme, Worlds.of(currentFace(vm).takeIf { vm.paired })) {
                val dark = Wrist.light.dark
                LaunchedEffect(dark) {
                    val style = if (dark) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    enableEdgeToEdge(style, style)
                }
                App(vm)
            }
        }
    }
}

private val BLE_PERMISSIONS = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
private val ALL_PERMISSIONS = BLE_PERMISSIONS + Manifest.permission.POST_NOTIFICATIONS
private enum class Tab { Watch, Health, Faces, You }
private val PLACES = listOf(
    Place(Tab.Watch, "Watch", Mark.Watch), Place(Tab.Health, "Health", Mark.Heart),
    Place(Tab.Faces, "Faces", Mark.Faces), Place(Tab.You, "You", Mark.Person),
)

@Composable
fun App(vm: WatchViewModel = viewModel()) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.Watch) }
    var page by rememberSaveable { mutableStateOf<Page?>(null) }       // a page opened from any tab
    var detail by rememberSaveable { mutableStateOf<String?>(null) }   // Health tab sub-page
    var workout by remember { mutableStateOf<WorkoutInfo?>(null) }
    var showSetup by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm.askSetup) {
        if (vm.askSetup && !Perms.allEssential(ctx)) showSetup = true
        vm.askSetup = false
    }
    LaunchedEffect(Unit) {
        if (vm.paired && !Perms.allEssential(ctx)) showSetup = true
    }

    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (BLE_PERMISSIONS.all { granted[it] != false }) pendingAction?.invoke()
        pendingAction = null
    }
    fun withPermissions(action: () -> Unit) {
        val missing = BLE_PERMISSIONS.any { ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED }
        if (missing) {
            pendingAction = action
            permissionLauncher.launch(ALL_PERMISSIONS)
        } else action()
    }
    val pickKeyFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            if (text != null) vm.importKey(text.take(200))
        }
    }
    val scope = rememberCoroutineScope()
    val sync = { withPermissions(vm::syncNow) }
    val connect = { withPermissions(vm::pairNewWatch) }
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) vm.onOpen() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val inside = page != null || workout != null || detail != null
    val back: () -> Unit = {
        when {
            page != null -> page = null
            workout != null -> workout = null
            detail != null -> detail = null
            else -> tab = Tab.Watch
        }
    }
    BackHandler(enabled = inside || tab != Tab.Watch, onBack = back)

    if (showSetup) {
        BackHandler { showSetup = false }
        Box(Modifier.fillMaxSize().background(Wrist.light.ground).navigationBarsPadding()) {
            SetupScreen {
                showSetup = false
                NotifyListener.rebind(ctx)
                vm.onOpen()
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().background(Wrist.light.ground).imePadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CompositionLocalProvider(LocalBack provides back.takeIf { inside }) {
                key(tab, page, detail, workout?.start) {   // every page starts at its top
                    val opened = page
                    when {
                        opened != null -> SubPage(vm, opened, { withPermissions(vm::checkWatch) }, { pickKeyFile.launch(arrayOf("*/*")) })
                        tab == Tab.Watch -> WatchHome(vm, connect, sync, { showSetup = true }) { page = it }
                        tab == Tab.Faces -> FacesScreen(vm) { page = Page.WALLPAPER }
                        tab == Tab.You -> YouScreen({ page = it }) { showSetup = true }
                        workout != null || detail == "workouts" -> ActivityScreen(vm, workout) { workout = it }
                        detail == "activity" -> ActivityDetailsPage(vm) { detail = "workouts" }
                        detail == "sleep" -> SleepPage(vm)
                        detail == "heart" -> MetricPage(vm, Vital.HEART)
                        detail == "spo2" -> MetricPage(vm, Vital.SPO2)
                        detail == "stress" -> MetricPage(vm, Vital.STRESS)
                        else -> TodayScreen(vm, connect, { showSetup = true }, { workout = it }) { detail = it }
                    }
                }
            }
        }
        PlacesBar(PLACES, tab) { tab = it; page = null; detail = null; workout = null }
    }
}
