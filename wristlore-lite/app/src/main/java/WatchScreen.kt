package io.github.daneshselwal.wristlorelite

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import io.github.daneshselwal.wristlore.design.*

@Composable
internal fun WatchScreen(state: LiteState, daylight: Daylight, world: World, actions: LiteActions) = StripPage("Your watch", daylight, world) {
    Say(
        if (state.keySaved) "The key for your Pro 2 is saved on this phone. Sync in Nothing X first. Pause it only when no sync or transfer is running, and open it again afterwards."
        else "No key saved yet. To install faces, Lite needs the pairing key your watch already uses. Until then, keep Nothing X connected.",
    )
    Status(state)
    if (state.keySaved) MainButton("Check saved watch", enabled = !state.busy, onClick = actions::checkSaved)
    else MainButton("Set up watch", enabled = !state.busy, onClick = actions::setUp)
    Column {
        LineRow("Check the Bluetooth link", "Looks for the watch. Signs in to nothing, sends nothing.", Mark.Link, !state.busy, onClick = actions::checkSharedLink)
        LineRow(if (state.keySaved) "Pause Nothing X" else "I have the current key", "Shows how, then opens its App info page.", Mark.Key, !state.busy, onClick = actions::pauseGuide)
        LineRow("Open Nothing X", "Turns syncing back on.", Mark.Open, !state.busy, onClick = actions::openNothing)
        if (state.keySaved) LineRow("Forget the key", "Removes it from this app. The watch stays bound.", Mark.Trash, !state.busy, onClick = actions::forget)
    }
    Note("Never unbind or reset the watch to use this app.")
}
