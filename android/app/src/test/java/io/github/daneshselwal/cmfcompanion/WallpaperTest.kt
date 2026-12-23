package io.github.daneshselwal.cmfcompanion

import io.github.daneshselwal.cmfcompanion.protocol.Features
import io.github.daneshselwal.cmfcompanion.protocol.WallpaperFace
import org.junit.Assert.*
import org.junit.Test

class WallpaperTest {
    private val pixels = ByteArray(WallpaperFace.SIZE) { if (it%3 == 0) -1 else 0 }
    private val id = "a".repeat(32)

    @Test fun approvalIsSingleUseAndBoundToSnapshot() {
        val inbox = WallpaperInbox()
        inbox.begin(id)
        inbox.received(id, pixels)
        val item = inbox.requests.value!!
        assertThrows(IllegalStateException::class.java) { inbox.begin("b".repeat(32)) }
        assertFalse(inbox.decide(item.copy(),true))
        assertTrue(inbox.decide(item,true))
        assertNull(inbox.requests.value!!.pixels)
        assertFalse(inbox.decide(item,true))
        inbox.expire(id)
        assertEquals("uploading", inbox.requests.value!!.state)
        inbox.finish(id,true)
        assertEquals("installed", inbox.requests.value!!.state)
    }

    @Test fun invalidExpiredAndRejected() {
        val inbox = WallpaperInbox()
        assertThrows(IllegalArgumentException::class.java) { inbox.begin("../") }
        for (n in listOf(0,pixels.size-1,pixels.size+1)) {
            inbox.begin(id)
            inbox.received(id,ByteArray(n))
            assertEquals("failed",inbox.requests.value!!.state)
        }
        inbox.begin(id)
        inbox.received(id,pixels)
        val item = inbox.requests.value!!
        inbox.expire(id)
        assertFalse(inbox.decide(item,true))
        inbox.begin(id)
        inbox.received(id,pixels)
        assertTrue(inbox.decide(inbox.requests.value!!,false))
        assertEquals("cancelled",inbox.requests.value!!.state)
    }

    @Test fun generatedFace() {
        assertThrows(IllegalArgumentException::class.java) { WallpaperFace.build(ByteArray(0)) }
        val file = WallpaperFace.build(pixels)
        val face = Features.checkWatchface(file)!!
        val next = Features.checkWatchface(WallpaperFace.build(pixels,setOf(face.id.toLong())))!!
        assertNotEquals(face.name,next.name)
        assertNotEquals(face.id,next.id)
        assertEquals(0x20,file[36].toInt())
        assertEquals(0x21,file[39].toInt())
        val start = 39 + (file[37].toInt() and 255) + ((file[38].toInt() and 255) shl 8)
        val buf = java.nio.ByteBuffer.wrap(file).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        var offset = start
        for (i in 0..12) {
            val header = buf.getInt(offset)
            assertEquals(if (i < 2) 4 else 5,header and 31)
            if (i == 1) assertEquals(466,header ushr 21)
            offset += 8 + buf.getInt(offset+4)
        }
        assertEquals(file.size-36,offset)
        System.getenv("WALLPAPER_FIXTURE")?.let {
            // Only create a new fixture, never overwrite a user file.
            java.nio.file.Files.write(java.nio.file.Paths.get(it), file, java.nio.file.StandardOpenOption.CREATE_NEW)
        }
        file[start] = 0
        assertNull(Features.checkWatchface(file))
    }
}
