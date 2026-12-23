package io.github.daneshselwal.cmfcompanion.protocol

import java.io.ByteArrayOutputStream
import java.util.UUID

/** Independent static layout. No stock template, conditions or ticking widgets. */
object WallpaperFace {
    const val SIDE = 466
    const val SIZE = SIDE * SIDE * 3
    private val segments = intArrayOf(63, 6, 91, 79, 102, 109, 125, 7, 127, 111)
    private val bars = listOf(
        intArrayOf(9, 5, 43, 12), intArrayOf(38, 9, 45, 39),
        intArrayOf(38, 41, 45, 71), intArrayOf(9, 68, 43, 75),
        intArrayOf(7, 41, 14, 71), intArrayOf(7, 9, 14, 39), intArrayOf(9, 36, 43, 43)
    )

    private fun glyph(i: Int): ByteArray {
        val w = if (i == 10) 18 else 52
        val pixels = ByteArray(w * 80 * 3)
        val boxes = if (i == 10) listOf(intArrayOf(5,24,13,32), intArrayOf(5,48,13,56))
            else bars.filterIndexed { j, _ -> segments[i] and (1 shl j) != 0 }
        for (pad in 2 downTo 0 step 2) for ((l,t,r,b) in boxes) {
            for (y in t-pad until b+pad) for (x in l-pad until r+pad) {
                val p = (y*w+x)*3
                pixels[p] = if (pad == 0) -1 else 0
                pixels[p+1] = pixels[p]
                pixels[p+2] = -1
            }
        }
        return pixels
    }

    fun preview(rgb: ByteArray): ByteArray {
        require(rgb.size == SIZE)
        val result = rgb.copyOf()
        var left = 120
        for (digit in listOf(1,0,10,0,8)) {
            val pixels = glyph(digit)
            val w = pixels.size / 240
            for (y in 0 until 80) for (x in 0 until w) {
                val p = (y*w+x)*3
                val q = ((y+193)*SIDE + left+x)*3
                if (pixels[p+2] != 0.toByte()) result.fill(pixels[p], q, q+3)
            }
            left += w
        }
        return result
    }

    private fun le(n: Int, count: Int = 4) = ByteArray(count) { (n ushr (8*it)).toByte() }
    private fun short(n: Int) = le(n,2)
    private fun tlv(tag: Int, data: ByteArray) = byteArrayOf(tag.toByte()) + short(data.size) + data
    private fun crc(b: ByteArray) = le(Features.crc32Raw(b,0,b.size).toInt())

    private fun opaque(rgb: ByteArray, side: Int): ByteArray {
        val out = ByteArray(side*side*2)
        for (i in 0 until side*side) {
            val p = ((i/side*SIDE/side)*SIDE + i%side*SIDE/side)*3
            val v = ((rgb[p].toInt() and 248) shl 8) or
                ((rgb[p+1].toInt() and 252) shl 3) or ((rgb[p+2].toInt() and 255) shr 3)
            out[2*i] = v.toByte()
            out[2*i+1] = (v ushr 8).toByte()
        }
        return out
    }

    // A single terminal literal run is a valid raw LZ4 block. Use absolute
    // references (kind 1) because photos exceed the 16-bit block size table.
    private fun resource(cf: Int, w: Int, h: Int, raw: ByteArray): ByteArray {
        val extra = raw.size - 15
        val block = byteArrayOf(0xf0.toByte()) + ByteArray(extra/255) { -1 } +
            byteArrayOf((extra%255).toByte()) + raw
        return le(cf or (w shl 10) or (h shl 21)) + le(block.size) + block
    }

    fun build(rgb: ByteArray, excluded: Set<Long> = emptySet()): ByteArray {
        require(rgb.size == SIZE)
        val name = generateSequence { "WP" + UUID.randomUUID().toString().take(12).replace("-", "") }
            .first { Features.dialId(it).toLong() !in excluded }
        val images = listOf(resource(4,270,270,opaque(preview(rgb),270)),
            resource(4,SIDE,SIDE,opaque(rgb,SIDE))) +
            (0..10).map { resource(5,if (it == 10) 18 else 52,80,glyph(it)) }
        val offsets = IntArray(images.size)
        fun ref(indices: IntRange) = byteArrayOf(1) + short(indices.count()) +
            indices.fold(byteArrayOf()) { data, i -> data + le(offsets[i]) }
        fun number(value: Int, limit: Int) = tlv(0x60,
            tlv(1,ByteArray(5) + byteArrayOf(-128) + ByteArray(7) + short(value) +
                le(limit,3) + ref(2..11)) + tlv(0x40,byteArrayOf(-126)))
        fun tree() = tlv(0x20,tlv(0x21,
            tlv(0x86,name.toByteArray().copyOf(64)) +
            tlv(0x28,tlv(8,ByteArray(5) + ref(0..0))) +
            tlv(0x30,tlv(1,ByteArray(4) + short(SIDE) + short(SIDE) + ByteArray(10) + ref(1..1))) +
            tlv(0x68,tlv(0x48,short(120)+short(193)+short(226)+short(80)+byteArrayOf(9)+ByteArray(12)) +
                number(7,0) + tlv(0x30,tlv(1,ByteArray(5)+byteArrayOf(-128)+ByteArray(12)+ref(12..12))) +
                number(11,60))))
        val start = 36 + tree().size
        val stream = ByteArrayOutputStream()
        images.forEachIndexed { i, bytes ->
            offsets[i] = start + stream.size()
            stream.write(bytes)
        }
        val resources = stream.toByteArray()
        val layout = tree()
        val fields = le(1) + name.toByteArray().copyOf(15) + byteArrayOf(14) +
            le(start+resources.size) + le(resources.size) + crc(resources)
        val header = crc(fields+layout) + fields
        return (header + layout + resources + header).also {
            check(Features.checkWatchface(it)?.name == name)
        }
    }
}
