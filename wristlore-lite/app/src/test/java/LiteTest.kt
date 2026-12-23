package io.github.daneshselwal.wristlorelite
import io.github.daneshselwal.cmfcompanion.protocol.Features
import org.junit.Test
import org.junit.Assert.*
import java.io.File
import java.time.LocalDate

class LiteTest {
    @Test fun faces() {
        val ids=mutableSetOf<Int>()
        File("src/main/assets/faces").listFiles()!!.filter {it.extension=="bin"}.forEach {
            val f=it.readBytes()
            val face=requireNotNull(Features.checkWatchface(f))
            assertTrue(ids.add(face.id))
            if (it.name=="ClaudeSun.bin") assertEquals("Claude Sun 6",face.name)
            f[100]=(f[100].toInt() xor 1).toByte()
            assertNull(Features.checkWatchface(f))
        }
        assertEquals(18,ids.size)
    }
    @Test fun minimalGallery() {
        assertEquals(listOf("ClaudeSun","Nine","Fold","Hello"),Gallery.animated.take(4))
        for (name in Gallery.minimal) {
            assertFalse(name in Gallery.templates)
            val base = File("src/main/assets/faces")
            assertEquals(name, requireNotNull(Features.checkWatchface(File(base,"$name.bin").readBytes())).name)
            val png = java.nio.ByteBuffer.wrap(File(base,"$name.png").readBytes())
            assertEquals(466,png.getInt(16))
            assertEquals(466,png.getInt(20))
        }
    }
    @Test fun animatedGallery() {
        val assets = File("src/main/assets")
        val names = File(assets,"faces").listFiles()!!.filter { it.extension=="bin" }.map { it.nameWithoutExtension }
        assertEquals(Gallery.animated,Gallery.ordered(names).take(Gallery.animated.size))
        for (name in Gallery.animated) {
            val face = requireNotNull(Features.checkWatchface(File(assets,"faces/$name.bin").readBytes()))
            val warning = requireNotNull(Gallery.warning(face.name))
            assertTrue(warning.contains("restart") && warning.contains("counters"))
            for (suffix in if (name=="Pulse") listOf("") else listOf("","-night")) {
                val gif = File(assets,"previews/$name$suffix.gif").readBytes()
                assertEquals("GIF89a", String(gif,0,6,Charsets.US_ASCII))
                assertEquals(466,(gif[6].toInt() and 255)+256*gif[7])
                assertEquals(466,(gif[8].toInt() and 255)+256*gif[9])
            }
        }
    }
    @Test fun localEditor() {
        for (theme in Gallery.templates) {
            val base = File("src/main/assets/faces/$theme.bin").readBytes()
            val face = requireNotNull(Features.checkWatchface(base))
            val copy = ClockTemplate.paint(base,theme,Gallery.colors.getValue("Mint"))
            val edited = requireNotNull(Features.checkWatchface(copy))
            assertNotEquals(face.id,edited.id)
            assertNotNull(Gallery.warning(edited.name))
            assertEquals(base.size,copy.size)
            assertEquals(face,Features.checkWatchface(base))
            val output = File("build/test-templates/$theme.bin")
            output.parentFile.mkdirs()
            output.writeBytes(copy)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ClockTemplate.paint(byteArrayOf(),"Pulse",0)
        }
    }

    @Test fun weatherChoices() {
        for (kind in Gallery.weather.drop(1)) for (suffix in listOf("","-night")) {
            val preview = File("src/main/assets/previews/Nimbus$suffix-$kind.gif")
            assertTrue(preview.length()>0)
        }
    }

    @Test fun filters() {
        assertFalse(isPro2("CMF Buds Pro 2"))
        assertTrue(isPro2("CMF Watch Pro 2-4253"))
        assertFalse(isPro2("CMF Watch Pro 20"))
        assertFalse(isPro2(null))
    }
    @Test fun counts() {
        val day=Day(LocalDate.now())
        assertTrue(day.describe().isEmpty())
        day.steps=0; day.sleep=464; day.distance=4250.0
        assertEquals("0 steps · 4.25 km · Sleep sessions 7h 44m",day.describe())
    }
    @Test fun response() {
        assertTrue(resultText(1).contains("confirmed"))
        assertTrue(resultText(10).contains("not activated"))
        assertTrue(resultText(3).contains("unconfirmed"))
    }
    @Test fun sharedCheckIsDiscoveryOnly() {
        val src=File("src/main/java/ConnectionCheck.kt").readText()
        for (op in listOf("writeCharacteristic(", "writeDescriptor(", "createBond(", "removeBond(",
            "setCharacteristicNotification(", "disconnect(", "authenticate(", "pair(", "send("))
            assertFalse(op,src.contains(op))
        assertTrue(src.contains("client.discoverServices()"))
        assertTrue(src.contains("finally { client.close() }"))
    }
    @Test fun narrowScope() {
        val manifest=File("src/main/AndroidManifest.xml").readText()
        for (s in listOf("INTERNET","health.WRITE","<service","<receiver","RECORD_AUDIO","ACCESS_FINE_LOCATION")) assertFalse(manifest.contains(s))
        val ble=File("src/main/java/WatchConnection.kt").readText()
        for (s in listOf("send(Cmd.TIME","send(Cmd.ACTIVITY","setMonitoring(","fetchRecords(","gatt?.disconnect()")) assertFalse(ble.contains(s))
    }
}
