package io.github.daneshselwal.wristlorelite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.wristlore.design.*

@Composable
internal fun ColumnScope.SheetContent(sheet: Sheet, state: LiteState, actions: LiteActions) {
    when (sheet) {
        Sheet.AllFaces -> {
            Heading("All faces")
            (state.pages + null).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    row.forEach { name -> FaceCell(name, state, actions, Modifier.weight(1f)) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        is Sheet.Ask -> {
            Title(sheet.title, size = 32.sp)
            sheet.warning?.let { Note(it) }
            Say(sheet.detail)
            MainButton(sheet.yes) { actions.closeSheet(); sheet.action() }
            QuietButton("Not now", Modifier.fillMaxWidth(), onClick = actions::closeSheet)
        }
        is Sheet.Watches -> {
            Heading("Which watch is yours?")
            Column {
                sheet.found.forEachIndexed { i, (name, tail) -> LineRow(name, "Address ends in $tail", Mark.Watch) { actions.pickWatch(i) } }
            }
            Aside("Don’t see it? Wake its screen, hold it close and try again.")
        }
        is Sheet.Access -> {
            Heading("How do you want to connect?")
            Say("For a watch bound to Nothing X, use your own saved pairing key. Do not reset or unbind it. Only pair a new watch that already shows its setup QR code.")
            MainButton("Existing key") { actions.showSheet(Sheet.Key) }
            if (sheet.newWatch) QuietButton("New watch", Modifier.fillMaxWidth(), onClick = actions::pairNew)
            QuietButton("Not now", Modifier.fillMaxWidth(), onClick = actions::closeSheet)
        }
        Sheet.Key -> {
            var text by remember { mutableStateOf("") }
            Heading("Enter the pairing key")
            Say("32 characters, 0 to 9 and a to f. It is encrypted on this phone and left out of backups.")
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Pairing key") }, singleLine = true, shape = RoundedCornerShape(16.dp),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            )
            MainButton("Verify", enabled = text.isNotBlank()) { val key = text; text = ""; actions.verifyKey(key) }
            QuietButton("Not now", Modifier.fillMaxWidth(), onClick = actions::closeSheet)
        }
    }
}

@Composable
private fun FaceCell(name: String?, state: LiteState, actions: LiteActions, modifier: Modifier) {
    val c = Wrist.light
    val on = name != null && name == state.selection
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button) {
            if (name == null) actions.importFile() else { actions.closeSheet(); actions.select(name) }
        }.semantics { selected = on }.padding(4.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).then(if (on) Modifier.border(3.dp, c.accent, CircleShape) else Modifier)
                .padding(5.dp).clip(CircleShape).background(c.raised), Alignment.Center,
        ) {
            when (name) {
                null -> Glyph(Mark.Plus, 30.dp)
                CUSTOM -> Glyph(Mark.Faces, 30.dp)
                else -> Still("faces/$name.png", Modifier.fillMaxSize(), sample = 2)
            }
        }
        Text(
            if (name == null) "Import a .bin file" else titleOf(name, state), color = if (on) c.accent else c.ink, fontSize = 14.sp, lineHeight = 17.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center,
        )
    }
}
