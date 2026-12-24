package io.github.daneshselwal.wristlorelite

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.stillPictures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

private val stills = android.util.LruCache<String, ImageBitmap>(24)

private fun AssetManager.picture(path: String, sample: Int): ImageBitmap? = stills.get("$path/$sample") ?: runCatching {
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    open(path).use { BitmapFactory.decodeStream(it, null, opts) }?.asImageBitmap()
}.getOrNull()?.also { stills.put("$path/$sample", it) }

/** A bundled picture, read off the main thread and kept for next time. */
@Composable
fun Still(path: String, modifier: Modifier = Modifier, sample: Int = 1, filter: ColorFilter? = null, description: String? = null) {
    val assets = LocalContext.current.assets
    var picture by remember(path, sample) { mutableStateOf(stills.get("$path/$sample")) }
    LaunchedEffect(path, sample) { if (picture == null) picture = withContext(Dispatchers.IO) { assets.picture(path, sample) } }
    picture?.let { Image(it, description, modifier, contentScale = ContentScale.Crop, colorFilter = filter) }
}

/** A bundled animation at its own one frame a second, or its first picture when [animate] is off. */
@Composable
private fun Moving(path: String, animate: Boolean, modifier: Modifier) = key(path, animate) {
    val assets = LocalContext.current.assets
    val drawable by produceState<Drawable?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val source = ImageDecoder.createSource(ByteBuffer.wrap(assets.open(path).use { it.readBytes() }))
                if (animate) ImageDecoder.decodeDrawable(source)
                else android.graphics.drawable.BitmapDrawable(null, ImageDecoder.decodeBitmap(source))
            }.getOrNull()
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(drawable, lifecycle) {
        val moving = drawable as? AnimatedImageDrawable
        moving?.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
        val watcher = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_START) moving?.start() else if (e == Lifecycle.Event.ON_STOP) moving?.stop()
        }
        lifecycle.addObserver(watcher)
        onDispose { lifecycle.removeObserver(watcher); moving?.stop() }
    }
    AndroidView(
        { ImageView(it).apply { scaleType = ImageView.ScaleType.CENTER_CROP; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO } },
        modifier,
    ) { it.setImageDrawable(drawable) }
}

/** The picture behind the glass. Day and night lie on top of each other, so night can fade in as the sun goes down. */
@Composable
fun BoxScope.FacePicture(name: String, live: Boolean, weather: String, tint: String?, night: () -> Float) {
    if (name == CUSTOM) {
        Box(Modifier.fillMaxSize().background(Color(0xFF14181C)).padding(30.dp), Alignment.Center) {
            Aside("No picture in this file", color = Color(0xFFDDE3E8))
        }
        return
    }
    Still("faces/$name.png", Modifier.fillMaxSize())
    if (!live || name !in Gallery.animated) return
    val animate = !stillPictures()
    val sky = if (name == "Nimbus" && weather != "Clear") "-$weather" else ""
    if (animate || sky.isNotEmpty()) Moving("previews/$name$sky.gif", animate, Modifier.fillMaxSize())
    val nights = Modifier.fillMaxSize().graphicsLayer { alpha = night() }
    if (name != "Pulse") Moving("previews/$name-night$sky.gif", animate, nights)
    tint?.takeIf { name in Gallery.templates }?.let {
        val color = ColorFilter.tint(Color(Gallery.colors.getValue(it) or (0xFF shl 24)), BlendMode.SrcAtop)
        Still("clock.png", Modifier.fillMaxSize().graphicsLayer { alpha = 1 - night() }, filter = color)
        Still("clock-night.png", nights, filter = color)
    }
}
