package io.github.daneshselwal.wristlorelite

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import io.github.daneshselwal.cmfcompanion.protocol.*
import io.github.daneshselwal.wristlore.design.*
import kotlinx.coroutines.*
import java.io.File
import java.time.LocalDate

private fun ComponentActivity.atNight() =
    resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

/** Clear system bars with icons that match the ground. */
internal fun ComponentActivity.clearBars(dark: Boolean) {
    val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    enableEdgeToEdge(style, style)
}

class Privacy : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val daylight = Daylight(atNight())
        clearBars(atNight())
        setContent {
            WristTheme(Worlds.ClaudeSun.light(daylight.night)) {
                StripPage("Your health data", daylight, Worlds.ClaudeSun) { Say(policy) }
            }
        }
    }
}

/** Holds the work: files, permissions, Bluetooth and Health Connect. What you see is in LiteApp.kt and the screen files. */
class MainActivity : ComponentActivity(), LiteActions {
    private val faces by lazy { Faces(applicationContext) }
    private val cache by lazy { File(cacheDir, "share").apply { mkdirs() } }
    private var ui by mutableStateOf(LiteState())
    private var custom: ByteArray? = null
    private var edited: ByteArray? = null
    private var devices: List<BluetoothDevice> = emptyList()
    private var watch: BluetoothDevice? = null
    private var exporting: ByteArray? = null
    private var pending: (() -> Unit)? = null

    private val perms = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    private val bt = registerForActivityResult(RequestMultiplePermissions()) {
        val next = pending; pending = null
        if (perms.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) next?.invoke()
        else problem("Nearby devices permission is needed for watch access.")
    }
    private val hc = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        if (it.isEmpty()) problem("No health access granted.") else readReport()
    }
    private val pick = registerForActivityResult(OpenDocument()) { uri ->
        if (uri != null) work {
            val bytes = withContext(Dispatchers.IO) { requireNotNull(contentResolver.openInputStream(uri)).use { it.readNBytes(4194305) } }
            val face = if (bytes.size <= 4194304) Features.checkWatchface(bytes) else null
            checkNotNull(face) { "Choose a valid Pro 2 .bin file up to 4 MiB." }
            edited = null; custom = bytes
            ui = ui.copy(selection = CUSTOM, tint = null, weather = "Clear", customName = face.name, note = "File checked. Nothing has been sent yet.")
        }
    }
    private val saveFace = registerForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        val data = exporting
        exporting = null
        if (uri != null && data != null) work {
            withContext(Dispatchers.IO) { requireNotNull(contentResolver.openOutputStream(uri)).use { it.write(data) } }
            ui = ui.copy(note = "Saved your face on this phone. Nothing was uploaded.")
        }
    }
    private val saveReport = registerForActivityResult(CreateDocument("text/plain")) { uri ->
        if (uri != null && ui.preview.isNotEmpty()) work {
            withContext(Dispatchers.IO) { requireNotNull(contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(ui.preview) } }
            ui = ui.copy(note = "Report saved.")
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        cache.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 3600000 }?.forEach { it.delete() }
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        val names = assets.list("faces").orEmpty().filter { it.endsWith(".bin") }.map { it.removeSuffix(".bin") }
        val hints = getSharedPreferences("ui", MODE_PRIVATE)
        ui = ui.copy(names = Gallery.ordered(names), keySaved = faces.saved != null, hint = !hints.getBoolean("turned", false))
        val daylight = Daylight(atNight())
        clearBars(daylight.dark)
        setContent {
            LaunchedEffect(daylight.dark) { clearBars(daylight.dark) }
            LiteApp(ui, daylight, this) { hints.edit().putBoolean("turned", true).apply(); ui = ui.copy(hint = false) }
        }
    }

    // ---------------------------------------------------------------- shared

    private fun report(s: String) { ui = ui.progress(s) }
    private fun problem(s: String) { ui = ui.copy(note = s, problem = true) }

    private fun work(block: suspend () -> Unit) {
        if (ui.busy) return
        ui = ui.copy(busy = true, problem = false, percent = null)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            try { block() }
            catch (e: TimeoutCancellationException) { problem("Watch timed out. Check its screen before retrying.") }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { problem(e.message ?: "Operation failed.") }
            finally {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                ui = ui.copy(busy = false, percent = null, keySaved = faces.saved != null)
            }
        }
    }
    private fun bluetooth(action: () -> Unit) {
        if (perms.all { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }) action()
        else { pending = action; bt.launch(perms) }
    }
    private fun confirm(title: String, detail: String, yes: String, warning: String? = null, action: () -> Unit) {
        ui = ui.copy(sheet = Sheet.Ask(title, detail, yes, warning, action))
    }
    override fun closeSheet() { ui = ui.copy(sheet = null) }
    override fun showSheet(sheet: Sheet) { if (!ui.busy) ui = ui.copy(sheet = sheet) }
    override fun go(tab: Tab) { ui = if (ui.busy) ui.copy(tab = tab) else ui.copy(tab = tab, note = "", problem = false) }

    // ---------------------------------------------------------------- faces

    override fun select(name: String) {
        if (ui.busy || name == ui.selection) return
        edited = null
        ui = ui.copy(selection = name, tint = null, weather = "Clear", note = "", problem = false)
    }
    override fun weather(kind: String) { if (!ui.busy) ui = ui.copy(weather = kind) }
    override fun tint(key: String?) {
        if (ui.busy) return
        if (key == null) { edited = null; ui = ui.copy(tint = null) }
        else work {
            val name = ui.selection
            edited = withContext(Dispatchers.Default) {
                val base = assets.open("faces/$name.bin").use { it.readBytes() }
                ClockTemplate.paint(base, name, Gallery.colors.getValue(key))
            }
            ui = ui.copy(tint = key, note = "")
        }
    }
    private fun chosen(): ByteArray =
        (if (ui.selection == CUSTOM) custom else edited) ?: assets.open("faces/${ui.selection}.bin").use { it.readBytes() }

    override fun saveCopy() {
        val bytes = edited ?: return
        val face = Features.checkWatchface(bytes) ?: return problem("Face file failed validation.")
        exporting = bytes
        saveFace.launch("${face.name}.bin")
    }
    override fun importFile() { closeSheet(); pick.launch(arrayOf("*/*")) }
    override fun install() {
        val bytes = chosen()
        val face = Features.checkWatchface(bytes) ?: return problem("Face file failed validation.")
        confirm(
            "Install ${if (ui.selection == CUSTOM) face.name else Gallery.title(ui.selection)}?",
            "Keep the watch nearby. If Nothing X is connected, the upload will stop. No faces will be removed. " +
                "This face is ${bytes.size / 1024} KiB and needs a free slot.",
            "Install", Gallery.warning(face.name),
        ) { bluetooth { send(bytes) } }
    }

    // ---------------------------------------------------------------- photos

    override fun savePhoto(scene: String) = work {
        report("Saving artwork…")
        withContext(Dispatchers.IO) { Album.publish(applicationContext, scene) }
        ui = ui.copy(note = "Saved to Pictures/Wristlore/" + Album.file(scene))
        Toast.makeText(this, "Dial gallery → Album dial → " + Album.file(scene), Toast.LENGTH_LONG).show()
        openNothing()
    }

    // ---------------------------------------------------------------- watch

    override fun checkSharedLink() = bluetooth { work { report("Looking for the watch…"); ui = ui.copy(note = checkLink(applicationContext)) } }
    override fun checkSaved() = bluetooth { send(null) }
    override fun forget() = confirm("Remove local key?", "Only this app’s saved key will be removed. The watch stays bound.", "Remove") {
        faces.forget()
        ui = ui.copy(keySaved = false, note = "")
    }
    override fun pauseGuide() {
        val next = if (faces.saved == null) "Choose Set up watch, then Existing key, and verify your current key." else "Tap Check saved watch."
        confirm("Temporarily pause Nothing X?", "Only continue if you have the current pairing key. Finish syncing first, then tap Force stop in App info. Leave Bluetooth on. Never tap Unbind, Forget or Clear storage. Return to Lite. $next Reopen Nothing X when finished, even if verification fails.", "Open App info") {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$NOTHING")))
        }
    }
    override fun openNothing() {
        val launch = packageManager.getLaunchIntentForPackage(NOTHING)
        if (launch != null) startActivity(launch) else problem("Nothing X is unavailable.")
    }
    override fun setUp() = bluetooth {
        work {
            report("Looking for nearby Pro 2 watches…")
            devices = faces.nearby()
            if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) error("Allow Nearby devices.")
            ui = ui.copy(note = "", sheet = Sheet.Watches(devices.map { (it.name ?: "Pro 2") to it.address.takeLast(5) }))
        }
    }
    override fun pickWatch(index: Int) {
        val d = devices.getOrNull(index) ?: return
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return problem("Allow Nearby devices.")
        watch = d
        ui = ui.copy(sheet = Sheet.Access(newWatch = d.bondState == BluetoothDevice.BOND_NONE && !faces.busy(d)))
    }
    override fun pairNew() {
        val d = watch ?: return
        confirm("Already showing a QR code?", "Use only on an unbound watch. Pairing could replace an existing connection.", "Pair") { send(null, d, pairing = true) }
    }
    override fun verifyKey(text: String) {
        val d = watch ?: return
        val k = runCatching { Auth.parseKey(text) }.getOrNull()
        closeSheet()
        if (k == null) problem("Invalid key format.") else send(null, d, k)
    }
    private fun send(bytes: ByteArray?, d: BluetoothDevice? = null, k: ByteArray? = null, pairing: Boolean = false) = work {
        val result = withContext(Dispatchers.IO) { faces.transfer(bytes, d, k, pairing) { msg -> runOnUiThread { if (ui.busy) report(msg) } } }
        ui = ui.copy(note = result, percent = null)
    }

    // ---------------------------------------------------------------- report

    override fun period(days: Int) { if (!ui.busy) ui = ui.copy(period = days, preview = "", note = "", problem = false) }
    override fun askHealth() {
        if (HealthConnectClient.getSdkStatus(this) == HealthConnectClient.SDK_AVAILABLE) hc.launch(Reports.permissions)
        else problem("Health Connect is unavailable.")
    }
    override fun readReport() = work {
        ui = ui.copy(preview = "")
        report("Reading Nothing X records…")
        check(HealthConnectClient.getSdkStatus(this) == HealthConnectClient.SDK_AVAILABLE) { "Health Connect is unavailable." }
        val period = ui.period
        val end = LocalDate.now().minusDays(if (period == 0) 1L else 0L)
        val text = Reports.read(this, end.minusDays((maxOf(1, period) - 1).toLong()), end)
        ui = ui.copy(preview = text, note = "")
    }
    override fun saveReportCopy() { if (!ui.busy) saveReport.launch("Wristlore-${LocalDate.now()}.txt") }
    override fun shareReport() {
        val file = File(cache, "Wristlore-${System.currentTimeMillis()}.txt").apply { writeText(ui.preview) }
        val uri = FileProvider.getUriForFile(this, "$packageName.reports", file)
        val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.clipData = ClipData.newUri(contentResolver, "Health report", uri)
        startActivity(Intent.createChooser(intent, "Share health report"))
    }
}
