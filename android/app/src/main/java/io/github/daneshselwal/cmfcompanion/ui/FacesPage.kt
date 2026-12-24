package io.github.daneshselwal.cmfcompanion.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.daneshselwal.cmfcompanion.protocol.Features
import io.github.daneshselwal.cmfcompanion.sync.WatchLink
import io.github.daneshselwal.wristlore.design.Aside
import io.github.daneshselwal.wristlore.design.Glyph
import io.github.daneshselwal.wristlore.design.Heading
import io.github.daneshselwal.wristlore.design.HorizonSheet
import io.github.daneshselwal.wristlore.design.LineRow
import io.github.daneshselwal.wristlore.design.MainButton
import io.github.daneshselwal.wristlore.design.Mark
import io.github.daneshselwal.wristlore.design.Note
import io.github.daneshselwal.wristlore.design.QuietButton
import io.github.daneshselwal.wristlore.design.Say
import io.github.daneshselwal.wristlore.design.Title
import io.github.daneshselwal.wristlore.design.Wrist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A face this app ships: its file, the name inside it and its picture. */
class BundledFace(val file: String, val name: String, val picture: ImageBitmap?)

@Composable
private fun rememberBundledFaces(): List<BundledFace> {
    val assets = LocalContext.current.applicationContext.assets
    val faces by produceState(emptyList<BundledFace>()) {
        value = withContext(Dispatchers.IO) {
            runCatching { assets.list("faces")?.filter { it.endsWith(".bin") }?.sorted() }.getOrNull().orEmpty().map { f ->
                val picture = runCatching { assets.open("faces/${f.removeSuffix(".bin")}.png").use { BitmapFactory.decodeStream(it).asImageBitmap() } }.getOrNull()
                val name = runCatching { Features.checkWatchface(assets.open("faces/$f").use { it.readBytes() })?.name }.getOrNull()
                BundledFace(f, name ?: f.removeSuffix(".bin"), picture)
            }
        }
    }
    return faces
}

/** The Faces tab. */
@Composable
fun FacesScreen(vm: WatchViewModel, onPhoto: () -> Unit) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var opened by remember { mutableStateOf<WatchViewModel.FaceOnWatch?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.size < 8_000_000) pending = bytes else error = "Couldn't read that file, or it is larger than 8 MB."
        }
    }
    val bundled = rememberBundledFaces()
    val previews = rememberFacePreviews()
    val listVersion by WatchLink.faceListVersion.collectAsState()
    val onWatch = remember(listVersion, vm.busy) { vm.facesOnWatch() }
    val free = !vm.busy && vm.faceProgress == null

    Screen("Watch faces") {
        StatusLine(vm)
        error?.let { Note(it) }
        FacesContent(
            onWatch.map { FaceCellState(it.name, previews[it.name], it.id == vm.settings.lastFaceId) }, bundled, vm.settings.installedFaces.keys, free,
            openOnWatch = { i -> opened = onWatch[i] }, onPhoto = onPhoto,
            install = { f -> error = null; pending = ctx.assets.open("faces/${f.file}").use { it.readBytes() } },
            openFile = { error = null; pick.launch(arrayOf("*/*")) },
        )
        FaceOrder(vm, onWatch)
        Aside(
            "The watch holds about six faces and reports only their numbers, so faces from other phones or apps may be missing here. " +
                "To put Nothing’s own faces back, choose a Nothing_….bin file from Downloads. Every file’s structure and checksums are checked first, so firmware is never sent.",
        )
    }

    pending?.let { bytes -> InstallSheet(vm, bytes, onWatch, { pending = null }) { replace -> error = vm.uploadWatchface(bytes, replace); pending = null } }
    opened?.let { f ->
        HorizonSheet({ opened = null }) {
            Title(shownName(f.name), size = 32.sp)
            Say(when {
                !f.deletable -> "This face is built into the watch, so it can't be removed."
                f.ours -> "Added by this app. You can remove it and install it again any time."
                else -> "This face came with the watch or Nothing X. This app can’t put it back after it’s deleted."
            })
            if (f.deletable) MainButton("Delete from the watch", enabled = free, mark = Mark.Trash) { vm.deleteFace(f); opened = null }
            QuietButton("Close", Modifier.fillMaxWidth()) { opened = null }
        }
    }
}

private fun shownName(name: String) = if (name.startsWith("Watch face #")) "Built-in ${name.substringAfter('#')}" else name

class FaceCellState(val name: String, val picture: ImageBitmap?, val current: Boolean)

@Composable
fun FacesContent(
    onWatch: List<FaceCellState>, bundled: List<BundledFace>, installed: Set<String>, free: Boolean,
    openOnWatch: (Int) -> Unit, onPhoto: () -> Unit, install: (BundledFace) -> Unit, openFile: () -> Unit,
) {
    Heading("On your watch")
    if (onWatch.isEmpty()) Say("The list arrives when the watch connects.")
    else Cells(onWatch.size) { i, m ->
        val f = onWatch[i]
        FaceCell(shownName(f.name), f.picture, f.current, true, m, if (f.current) "Showing now" else null) { openOnWatch(i) }
    }
    LineRow("Wallpaper", "Turn a photo into a face", Mark.Photo, onClick = onPhoto)
    Section("Ready to install") {
        Cells(bundled.size + 1) { i, m ->
            val f = bundled.getOrNull(i)
            if (f != null) FaceCell(f.name, f.picture, false, free, m, if (f.name in installed) "Installed" else null) { install(f) }
            else FaceCell("From a file", null, false, free, m, null, plus = true, onClick = openFile)
        }
    }
}

@Composable
private fun Cells(count: Int, cell: @Composable (Int, Modifier) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        (0 until count).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { cell(it, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun FaceCell(
    name: String, picture: ImageBitmap?, current: Boolean, enabled: Boolean, modifier: Modifier, note: String?, plus: Boolean = false, onClick: () -> Unit,
) {
    val c = Wrist.light
    Column(
        modifier.alpha(if (enabled) 1f else .45f).clip(RoundedCornerShape(20.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { selected = current },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).then(if (current) Modifier.border(3.dp, c.accent, CircleShape) else Modifier).padding(5.dp)
                .clip(CircleShape).background(c.raised), Alignment.Center,
        ) {
            if (picture != null) Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Glyph(if (plus) Mark.Plus else Mark.Watch, 30.dp)
        }
        Text(name, Modifier.padding(top = 4.dp), color = if (current) c.accent else c.ink, fontSize = 14.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal)
        if (note != null) Text(note, color = c.muted, fontSize = 13.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
    }
}

/** Which face goes, what may happen, then one button. */
@Composable
private fun InstallSheet(vm: WatchViewModel, bytes: ByteArray, onWatch: List<WatchViewModel.FaceOnWatch>, onClose: () -> Unit, onInstall: (Long?) -> Unit) {
    val face = remember(bytes) { Features.checkWatchface(bytes) }
    val choices = onWatch.filter { it.deletable && (face == null || it.id != face.id.toLong()) }
    var replace by remember(bytes) { mutableStateOf(choices.firstOrNull { it.id == vm.settings.lastFaceId }?.id) }
    HorizonSheet(onClose) {
        if (face == null) {
            Title("Not a watch face", size = 32.sp)
            Say("This file failed the watch-face checks, so it will not be sent.")
            QuietButton("Close", Modifier.fillMaxWidth(), onClick = onClose)
            return@HorizonSheet
        }
        Title("Install ${face.name}?", size = 32.sp)
        Note(WALLPAPER_WARNING)
        Say("${bytes.size / 1024} KB. It takes a minute or two. Keep the watch next to the phone.")
        Column {
            Heading("Which face makes room?")
            choices.forEach { f -> ChoiceRow(shownName(f.name) + if (f.id == vm.settings.lastFaceId) ", showing now" else "", replace == f.id) { replace = f.id } }
            ChoiceRow("None. Add it as a new face, if a slot is free.", replace == null) { replace = null }
        }
        if (replace != null && choices.firstOrNull { it.id == replace }?.ours == false)
            Note("That face came with the watch or Nothing X. This app can’t put it back after it’s deleted.")
        MainButton(if (replace != null) "Replace and install" else "Install") { onInstall(replace) }
        QuietButton("Not now", Modifier.fillMaxWidth(), onClick = onClose)
    }
}
