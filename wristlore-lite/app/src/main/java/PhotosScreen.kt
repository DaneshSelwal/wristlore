package io.github.daneshselwal.wristlorelite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.daneshselwal.wristlore.design.*
import kotlinx.coroutines.launch

@Composable
internal fun PhotosScreen(state: LiteState, daylight: Daylight, actions: LiteActions, onTurned: () -> Unit) = MeasuredStage { width, tall, inset ->
    val scope = rememberCoroutineScope()
    val shape = watchStage(width, tall, inset)
    val scene = Album.scenes[if (daylight.settledAtNight) 1 else 0]
    WorldPage(shape, daylight, { Worlds.ClaudeSun }, sky = {
        Box(Modifier.fillMaxSize().turnsTheSun(shape, daylight, scope) { onTurned() }) {
            AtCenter(shape) {
                Lens(shape.radius * 2, Wrist.light.rim, Modifier.semantics { contentDescription = "Claude $scene photo" }) {
                    Still("wallpapers/" + Album.file("Day"), Modifier.fillMaxSize())
                    Still("wallpapers/" + Album.file("Night"), Modifier.fillMaxSize().graphicsLayer { alpha = daylight.night })
                }
            }
            SunSwitch(shape, daylight) { onTurned(); scope.launch { daylight.settle(it) } }
        }
        TopLine("Photos")
    }) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Title("Claude $scene")
            Say("A still photo for the Album dial in Nothing X. Your watch adds the clock. No Bluetooth or key needed.")
            Aside("Turn the ${if (daylight.settledAtNight) "moon" else "sun"} for the other photo.")
        }
        Status(state)
        MainButton("Save photo and open Nothing X", enabled = !state.busy) { actions.savePhoto(scene) }
        Gap()
        Heading("Then, in Nothing X")
        StepsList(listOf(
            "Choose your watch and open Dial gallery.",
            "Open Album dial and add the photo from Pictures/Wristlore.",
            "Set the clock near the top, then sync.",
        ))
        Aside("Nothing X may sync album photos to your account. Lite does not use Bluetooth for this.")
    }
}
