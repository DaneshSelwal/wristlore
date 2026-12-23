package io.github.daneshselwal.cmfcompanion

import io.github.daneshselwal.cmfcompanion.protocol.WallpaperFace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class WallpaperInbox {
    data class Request(val id: String, val state: String, val pixels: ByteArray? = null)
    private val current = MutableStateFlow<Request?>(null)
    val requests = current.asStateFlow()

    @Synchronized fun begin(id: String) {
        require(id.matches(Regex("[a-f0-9]{32}")))
        check(current.value?.state !in listOf("receiving", "pending", "uploading"))
        current.value = Request(id, "receiving")
    }

    @Synchronized fun received(id: String, pixels: ByteArray?) {
        if (current.value?.id != id || current.value?.state != "receiving") return
        current.value = if (pixels?.size == WallpaperFace.SIZE) Request(id, "pending", pixels)
            else Request(id, "failed")
    }

    @Synchronized fun expire(id: String) {
        if (current.value?.id == id && current.value?.state in listOf("receiving", "pending"))
            current.value = Request(id, "expired")
    }

    @Synchronized fun decide(snapshot: Request, accept: Boolean): Boolean {
        if (current.value !== snapshot || snapshot.state != "pending") return false
        current.value = Request(snapshot.id, if (accept) "uploading" else "cancelled")
        return true
    }

    @Synchronized fun finish(id: String, success: Boolean) {
        if (current.value?.id == id && current.value?.state == "uploading")
            current.value = Request(id, if (success) "installed" else "failed")
    }
}

val wallpaperInbox = WallpaperInbox()
