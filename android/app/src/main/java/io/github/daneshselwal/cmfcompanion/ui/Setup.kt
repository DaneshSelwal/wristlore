package io.github.daneshselwal.cmfcompanion.ui

import android.Manifest
import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.daneshselwal.cmfcompanion.phone.NotifyListener
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Figure
import io.github.daneshselwal.wristlore.design.Glyph
import io.github.daneshselwal.wristlore.design.MainButton
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.QuietButton
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.StepsList
import io.github.daneshselwal.wristlore.design.Wrist

/** What the app needs from Android, and how to check each one. */
object Perms {
    fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    fun bluetooth(ctx: Context) = granted(ctx, Manifest.permission.BLUETOOTH_CONNECT) && granted(ctx, Manifest.permission.BLUETOOTH_SCAN)
    fun postNotifications(ctx: Context) = granted(ctx, Manifest.permission.POST_NOTIFICATIONS)
    fun location(ctx: Context) = granted(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun notificationAccess(ctx: Context): Boolean {
        val flat = Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners") ?: return false
        val me = ComponentName(ctx, NotifyListener::class.java).flattenToString()
        return flat.split(":").any { it == me }
    }

    fun unrestrictedBattery(ctx: Context) = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

    /** Everything needed for notifications, music and staying connected. */
    fun allEssential(ctx: Context) = bluetooth(ctx) && postNotifications(ctx) && notificationAccess(ctx) && unrestrictedBattery(ctx)
}

/**
 * One screen that walks through every permission, shown right after connecting the watch and
 * whenever something essential is missing. Each row re-checks when you come back from Settings.
 */
@Composable
fun SetupScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val multi = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    @Suppress("UNUSED_VARIABLE") val t = tick // re-read on every change

    val bt = Perms.bluetooth(ctx)
    val post = Perms.postNotifications(ctx)
    val access = Perms.notificationAccess(ctx)
    val battery = Perms.unrestrictedBattery(ctx)
    val loc = Perms.location(ctx)

    val done = bt && post && access && battery
    Screen("Set up") {
        Say(if (done) "Everything the watch needs is allowed." else "Android blocks a few things until you allow them. Go down the list. Each one turns into a tick.")
        Step(1, "Nearby devices", "Find and talk to the watch over Bluetooth.", bt) {
            multi.launch(arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT))
        }
        Step(2, "Show notifications", "The connection status and the find-my-phone alarm.", post) {
            multi.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
        }
        Step(
            3, "Notification access",
            "Lets the app copy your WhatsApp, SMS, call and other alerts to the watch, and control music. " +
                "Find Everything X in the list and switch it on.",
            access,
            extra = {
                Aside("Switch greyed out, or “Restricted setting”? Android does this for apps installed from a file. Fix it once:")
                StepsList(listOf("Tap Open App info below.", "Tap ⋮ at the top right, then Allow restricted settings, and confirm.", "Come back and tap Allow on this step again."))
                QuietButton("Open App info", mark = Mark.Open) {
                    ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                }
            },
        ) { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        Step(
            4, "Run in the background",
            "Stops Android from closing the watch connection to save battery (like Nothing X asks for).",
            battery,
        ) {
            @Suppress("BatteryLife")
            val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
            runCatching { ctx.startActivity(i) }.onFailure { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
        Step(5, "Location, if you like", "Only for weather on the watch. Your rough area, never stored.", loc, optional = true) {
            multi.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        if (done) MainButton("Done", onClick = onDone) else QuietButton("Skip for now", Modifier.fillMaxWidth(), onClick = onDone)
        Aside(
            "Your watch key is stored encrypted with Android Keystore, the watch link is AES-encrypted, " +
                "and your health data never leaves the phone unless you share it.",
        )
    }
}

@Composable
private fun Step(
    n: Int, title: String, body: String, ok: Boolean, optional: Boolean = false,
    extra: (@Composable () -> Unit)? = null, onAllow: () -> Unit,
) {
    val c = Wrist.light
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(if (ok) c.accent else c.raised), contentAlignment = Alignment.Center) {
            if (ok) Glyph(Mark.Check, 22.dp, c.onAccent) else Figure("$n", 22.sp)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            Column {
                Text(title, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 21.sp)
                Aside(if (ok) "Allowed" else body)
            }
            if (!ok) {
                QuietButton("Allow", onClick = onAllow)
                extra?.invoke()
            }
        }
    }
}
