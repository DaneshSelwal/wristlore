package io.github.daneshselwal.wristlorelite

import io.github.daneshselwal.wristlore.design.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class DesignTest {
    /** 4.5:1 or better wherever words sit, in every world, day and night. */
    @Test fun contrast() {
        for ((name, world) in Worlds.byKey) for (night in listOf(0f, 1f)) {
            val c = world.light(night)
            assertEquals(night == 1f, c.dark)
            val pressed = mix(c.ground, c.ink, .085f)
            for ((what, pair) in mapOf(
                "ink" to (c.ink to c.ground), "muted" to (c.muted to c.ground), "muted on fill" to (c.muted to pressed),
                "accent" to (c.accent to c.ground), "button" to (c.onAccent to c.accent),
                "sky" to (c.ink to c.top), "horizon" to (c.ink to c.low), "land" to (c.ink to c.far),
            )) assertTrue("$name $night $what ${contrast(pair.first, pair.second)}", contrast(pair.first, pair.second) >= 4.5)
        }
    }

    @Test fun everyFaceHasItsWorld() {
        for (f in File("src/main/assets/faces").listFiles()!!.filter { it.extension == "bin" })
            assertTrue(f.name, f.nameWithoutExtension.lowercase() in Worlds.byKey)
        assertSame(Worlds.ClaudeSun, Worlds.of("Claude Sun 6"))
        assertSame(Worlds.Nimbus, Worlds.of("Nimbus-4f2a"))
        assertSame(Worlds.Unknown, Worlds.of(null))
    }

    @Test fun progressLine() {
        val s = LiteState().progress("Sending Claude Sun 6   42%")
        assertEquals(42, s.percent)
        assertEquals("Sending Claude Sun 6", s.note)
        assertNull(s.progress("Connecting to Pro 2…").percent)
    }

    @Test fun reportDays() {
        val days = ReportText.days("Nothing X  /  2026-01-01 to 2026-01-02\n\n2026-01-02   0 steps · 4.25 km · Sleep sessions 7h 44m\n\n2026-01-01   Mean HR 60 bpm\n\nNotes")
        assertEquals(2, days.size)
        assertEquals("0 steps, 4.25 km", days[0].main)
        assertEquals("Sleep sessions 7h 44m", days[0].more)
        assertEquals("Mean HR 60 bpm", days[1].main)
        assertEquals("Notes", ReportText.footnote("a\nNotes\n"))
    }

    @Test fun previewPageIsDebugOnly() {
        assertFalse(File("src/main/AndroidManifest.xml").readText().contains("ScreenPreview"))
        assertTrue(File("src/main/java/MainActivity.kt").readText().contains("FLAG_SECURE"))
    }
}
