package io.github.daneshselwal.cmfcompanion.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.cmfcompanion.WallpaperInbox
import io.github.daneshselwal.cmfcompanion.protocol.WallpaperFace
import io.github.daneshselwal.cmfcompanion.wallpaperInbox
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.HorizonSheet
import io.github.daneshselwal.wristlore.design.Lens
import io.github.daneshselwal.wristlore.design.MainButton
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.Note
import io.github.daneshselwal.wristlore.design.Pick
import io.github.daneshselwal.wristlore.design.QuietButton
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.Title
import io.github.daneshselwal.wristlore.design.Wrist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val WALLPAPER_WARNING = "Experimental. This may restart the watch and erase today's counters. " +
    "Claude Sun 6 ran about 22 hours before a restart on 11 Dec 2026 at 07:40. " +
    "Sun 8 and Claude Lite also restarted the watch. The cause is unknown."

private fun crop(source: Bitmap, zoom: Float, x: Float, y: Float): ByteArray {
    val side = (minOf(source.width, source.height) / zoom).toInt().coerceAtLeast(1)
    val l = ((source.width-side)*x).toInt()
    val t = ((source.height-side)*y).toInt()
    val out = Bitmap.createBitmap(466,466,Bitmap.Config.ARGB_8888)
    Canvas(out).apply {
        drawColor(android.graphics.Color.BLACK)
        drawBitmap(source, Rect(l,t,l+side,t+side), Rect(0,0,466,466), Paint(Paint.FILTER_BITMAP_FLAG))
    }
    val pixels = IntArray(466*466)
    out.getPixels(pixels,0,466,0,0,466,466)
    return ByteArray(WallpaperFace.SIZE) { (pixels[it/3] ushr (16-8*(it%3))).toByte() }
}

private fun render(rgb: ByteArray): Bitmap {
    val p = WallpaperFace.preview(rgb)
    val colors = IntArray(466*466) {
        android.graphics.Color.rgb(p[it*3].toInt() and 255, p[it*3+1].toInt() and 255, p[it*3+2].toInt() and 255)
    }
    return Bitmap.createBitmap(colors,466,466,Bitmap.Config.ARGB_8888)
}

private class Review(val name: String, val image: Bitmap, val bytes: ByteArray,
                     val request: WallpaperInbox.Request?)

@Composable
internal fun WallpaperPage(vm: WatchViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val connected by vm.connected.collectAsState()
    val inbox by wallpaperInbox.requests.collectAsState()
    val pending = inbox?.takeIf { it.state == "pending" }
    var agent by remember { mutableStateOf<WallpaperInbox.Request?>(null) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var zoom by remember(photo) { mutableFloatStateOf(1f) }
    var x by remember(photo) { mutableFloatStateOf(.5f) }
    var y by remember(photo) { mutableFloatStateOf(.5f) }
    var review by remember { mutableStateOf<Review?>(null) }
    var message by remember { mutableStateOf("") }
    var preparing by remember { mutableStateOf(false) }
    var auth by remember { mutableStateOf<CancellationSignal?>(null) }
    DisposableEffect(Unit) { onDispose { auth?.cancel() } }
    LaunchedEffect(inbox) {
        if (agent != null && agent !== pending) {
            agent = null
            review = null
            auth?.cancel()
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            preparing = true
            message = ""
            try {
                photo = withContext(Dispatchers.IO) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { decoder, info, _ ->
                        require(!info.isAnimated && info.size.width.toLong()*info.size.height <= 40_000_000)
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.setTargetSampleSize((maxOf(info.size.width,info.size.height)/1600).coerceAtLeast(1))
                    }
                }
                agent = null
            } catch (_: Exception) {
                message = "Couldn't open that photo. Pick a still image up to 40 megapixels."
            } finally { preparing = false }
        }
    }
    val sun = remember { ctx.assets.open("faces/ClaudeSun.png").use { BitmapFactory.decodeStream(it) } }
    val rgb = remember(photo, agent, zoom, x, y) { agent?.pixels ?: photo?.let { crop(it,zoom,x,y) } }
    val preview = remember(rgb) { rgb?.let(::render) ?: sun }
    val title = when {
        agent != null -> "Agent photo"
        photo != null -> "My photo"
        else -> "Claude Sun 6"
    }
    val ready = !vm.busy && !preparing && auth == null
    Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), Alignment.Center) {
        Lens(240.dp, Wrist.light.rim) { Image(preview.asImageBitmap(), title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
    Title(title, size = 32.sp)
    Say(if (photo == null && agent == null) "The animated day and night face. Or pick a photo and crop it to the round screen." else "This is how it will look, 466 by 466 pixels.")
    pending?.let {
        Section("A photo is waiting") {
            Aside("Sent by your agent plugin, request ${it.id.take(8)}.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuietButton("Look at it", enabled = ready, mark = Mark.Photo) { photo = null; agent = it; message = "" }
                WordAction(enabled = ready, onClick = { wallpaperInbox.decide(it,false) }) { Text("Discard") }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuietButton(if (photo == null) "Pick a photo" else "Another photo", enabled = ready, mark = Mark.Photo) { picker.launch("image/*") }
        if (photo != null || agent != null) QuietButton("Use Sun 6", enabled = ready) { agent = null; photo = null; message = "" }
    }
    if (photo != null) Column {
        Crop("Zoom", zoom, 1f..4f, ready) { zoom = it }
        Crop("Left or right", x, 0f..1f, ready) { x = it }
        Crop("Up or down", y, 0f..1f, ready) { y = it }
    }
    if (message.isNotBlank()) Say(message)
    MainButton(if (preparing) "Preparing…" else "Install on watch", enabled = connected && ready) {
            preparing = true
            message = ""
            val request = agent
            val excluded = vm.facesOnWatch().map { it.id }.toSet()
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.Default) {
                        if (rgb == null) ctx.assets.open("faces/ClaudeSun.bin").use { it.readBytes() }
                        else WallpaperFace.build(rgb, excluded)
                    }
                    review = Review(title, preview, bytes, request)
                } catch (_: Exception) { message = "Couldn't prepare wallpaper. Nothing sent." }
                finally { preparing = false }
            }
    }
    if (!connected) Say("Connect the watch before installing.")
    Note("Experimental. It may restart the watch and erase today’s counters. Needs a free slot.")
    review?.let { item ->
        fun cancelReview() {
            item.request?.let { wallpaperInbox.decide(it, false) }
            review = null
            message = "Cancelled. Nothing sent."
        }
        HorizonSheet({ cancelReview() }) {
            Image(item.image.asImageBitmap(), null, Modifier.size(120.dp).clip(CircleShape))
            Title("Install ${item.name}?", size = 32.sp)
            Note(WALLPAPER_WARNING)
            MainButton("Install", enabled = connected && ready) {
                review = null
                val request = item.request
                fun upload() {
                    if (request != null && !wallpaperInbox.decide(request,true)) {
                        message = "Request expired. Nothing sent."
                        return
                    }
                    val error = vm.uploadWatchface(item.bytes) { ok ->
                        if (request != null) wallpaperInbox.finish(request.id,ok)
                        message = if (ok) "Installed ${item.name}." else "Upload failed. Check watch status."
                    }
                    if (error != null) {
                        if (request != null) wallpaperInbox.finish(request.id,false)
                        message = error
                    }
                }
                if (request == null) upload() else {
                    val signal = CancellationSignal()
                    auth = signal
                    BiometricPrompt.Builder(ctx).setTitle("Approve this Wristlore photo")
                        .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
                        .build().authenticate(signal, ctx.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                auth = null
                                if (!signal.isCanceled) upload()
                            }
                            override fun onAuthenticationError(code: Int, text: CharSequence) {
                                auth = null
                                wallpaperInbox.decide(request, false)
                                message = "Nothing sent. $text"
                            }
                        })
                }
            }
            QuietButton("Not now", Modifier.fillMaxWidth()) { cancelReview() }
        }
    }
}

@Composable
private fun Crop(name: String, value: Float, range: ClosedFloatingPointRange<Float>, enabled: Boolean, onChange: (Float) -> Unit) {
    Aside(name)
    Slider(value, onChange, Modifier.semantics { contentDescription = name }, enabled, range)
}
