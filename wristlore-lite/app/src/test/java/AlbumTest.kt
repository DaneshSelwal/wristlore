package io.github.daneshselwal.wristlorelite
import java.io.File
import org.junit.Test
import org.junit.Assert.*
class AlbumTest {
    @Test fun originalArtwork() {
        val assets=File("src/main/assets")
        val dial=File(assets,"faces/ClaudeSun.bin").readBytes().toString(Charsets.ISO_8859_1)
        for(scene in Album.scenes) {
            val file=File(assets,"wallpapers/"+Album.file(scene))
            assertTrue(dial.contains(file.readBytes().toString(Charsets.ISO_8859_1)))
        }
    }
    @Test fun onlyBundledScenes() {
        assertThrows(IllegalArgumentException::class.java) { Album.file("../other") }
    }
}
