package io.github.daneshselwal.wristlorelite

import io.github.daneshselwal.cmfcompanion.protocol.Features
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/** Only for bundled templates. Clock resources 20..30 are single LZ4 literal runs.
 * Changing RGB565 in place preserves all glyph alpha, references and live bindings. */
object ClockTemplate {
    fun paint(base: ByteArray, theme: String, color: Int): ByteArray {
        require(theme in Gallery.templates && color in Gallery.colors.values)
        val orig = requireNotNull(Features.checkWatchface(base))
        require(orig.name.startsWith("$theme-"))
        val bytes = base.copyOf()
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val first = 39 + (buf.getShort(37).toInt() and 65535)
        val rgb = (((color shr 19) shl 11) or (((color shr 10) and 63) shl 5) or
            ((color shr 3) and 31)).toShort()
        var pos = first
        for (index in 0..30) {
            val end = pos + 8 + buf.getInt(pos+4)
            require(end in (pos+9)..(bytes.size-36))
            if (index >= 20) {
                val w = if (index==30) 18 else 52
                require(buf.getInt(pos) == (5 or (w shl 10) or (80 shl 21)))
                var p = pos+8
                require(bytes[p++].toInt() and 255 == 240)
                var length = 15
                do {
                    val extra = bytes[p++].toInt() and 255
                    length += extra
                } while (extra == 255)
                require(length == 3*w*80 && p+length == end)
                while (p<end) {
                    buf.putShort(p,rgb)
                    p+=3
                }
            }
            pos=end
        }
        val name = "$theme-" + UUID.randomUUID().toString().take(13-theme.length)
        require(bytes[39].toInt()==33 && bytes[42].toInt() and 255==134 && buf.getShort(43).toInt()==64)
        name.toByteArray().copyOf(15).copyInto(bytes,8)
        name.toByteArray().copyOf(64).copyInto(bytes,45)
        buf.putInt(32,Features.crc32Raw(bytes,first,bytes.size-36-first).toInt())
        buf.putInt(0,Features.crc32Raw(bytes,4,first-4).toInt())
        bytes.copyInto(bytes,bytes.size-36,0,36)
        val result = requireNotNull(Features.checkWatchface(bytes))
        check(result.name==name && result.id!=orig.id)
        return bytes
    }
}
