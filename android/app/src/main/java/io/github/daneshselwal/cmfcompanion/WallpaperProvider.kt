package io.github.daneshselwal.cmfcompanion

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.*
import io.github.daneshselwal.cmfcompanion.protocol.WallpaperFace
import io.github.daneshselwal.cmfcompanion.sync.WatchLink
import kotlin.concurrent.thread

class WallpaperProvider : ContentProvider() {
    override fun onCreate() = true

    private fun shellOnly() {
        if (Binder.getCallingUid() != android.os.Process.SHELL_UID) throw SecurityException()
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        shellOnly()
        val result = when (method) {
            "status" -> if (WatchLink.connected.value) "connected" else "disconnected"
            "result" -> wallpaperInbox.requests.value?.takeIf { it.id == arg }?.state ?: "unknown"
            else -> throw IllegalArgumentException()
        }
        return Bundle().apply { putString("wristlore", result) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        shellOnly()
        require(mode == "w")
        val id = uri.pathSegments.single()
        wallpaperInbox.begin(id)
        val (reader, writer) = try {
            ParcelFileDescriptor.createPipe()
        } catch (e: java.io.IOException) {
            wallpaperInbox.received(id, null)
            throw e
        }
        val handler = Handler(Looper.getMainLooper())
        val timeout = Runnable { runCatching { reader.close() } }
        handler.postDelayed(timeout, 30_000)
        thread(name = "wallpaper-inbox") {
            val data = runCatching {
                ParcelFileDescriptor.AutoCloseInputStream(reader).use { it.readNBytes(WallpaperFace.SIZE + 1) }
            }.getOrNull()
            handler.removeCallbacks(timeout)
            wallpaperInbox.received(id, data)
            handler.postDelayed({ wallpaperInbox.expire(id) }, 300_000)
        }
        return writer
    }

    override fun getType(uri: Uri): String? = null
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
}
