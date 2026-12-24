package io.github.daneshselwal.wristlore.design

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The shape of the land behind a watch. */
enum class Land { Hills, Peaks, Sea, Roofs, Clouds, Flat }

/** The place a watch face shows. Colours in order: top, low, far, near, ground, ink, accent. */
class World(val land: Land, val seed: Double, val day: IntArray, val night: IntArray)

/** Every colour the app uses at one moment, taken from a [World]. */
data class Light(
    val top: Color, val low: Color, val far: Color, val near: Color,
    val ground: Color, val ink: Color, val accent: Color, val dark: Boolean,
) {
    val muted = mix(ground, ink, .72f)
    /** Fill of things you can press. See-through, so it sits on any ground. */
    val raised = ink.copy(alpha = .085f)
    val line = ink.copy(alpha = .16f)
    val onAccent = if (contrast(accent, Color.White) > 4.5) Color.White else mix(accent, Color.Black, .86f)
    val rim = if (dark) mix(near, ink, .34f) else mix(near, Color(0xFF14161C), .62f)
}

fun mix(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t,
)

private fun luminance(c: Color): Double {
    fun f(v: Float) = if (v <= .03928f) v / 12.92 else ((v + .055) / 1.055).pow(2.4)
    return .2126 * f(c.red) + .7152 * f(c.green) + .0722 * f(c.blue)
}

fun contrast(a: Color, b: Color): Double {
    val x = luminance(a)
    val y = luminance(b)
    return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
}

fun smooth(from: Float, to: Float, v: Float): Float {
    val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

/** The world's colours while night falls: 0 is day, 1 is night. The ground turns quickly, the sky slowly. */
fun World.light(night: Float): Light {
    val g = smooth(.25f, .5f, night)
    fun at(i: Int, t: Float) = mix(Color(day[i] or (0xFF shl 24)), Color(this.night[i] or (0xFF shl 24)), t)
    val flip = if (g > .5f) 1f else 0f
    return Light(at(0, night), at(1, night), at(2, night), at(3, night), at(4, g), at(5, flip), at(6, flip), g > .5f)
}

internal fun hash(n: Double): Double {
    val v = sin(n * 127.1 + 311.7) * 43758.5453
    return v - floor(v)
}

private fun tri(v: Double) = 1 - abs((v - floor(v)) * 2 - 1)

/** Height from 0 to 1 of a ridge at [u]; one unit is 400 dp. */
internal fun ridge(land: Land, seed: Double, u: Double): Double {
    val turn = PI * 2
    return when (land) {
        Land.Hills -> .5 + .32 * sin(turn * (u * .9 + seed)) + .18 * sin(turn * (u * 2.1 + seed * 1.7))
        Land.Peaks -> maxOf(tri(u * 1.6 + seed), .72 * tri(u * 2.9 + seed * 2.3))
        Land.Sea -> .45 + .09 * sin(turn * (u * 9 + seed))
        Land.Roofs -> .2 + .8 * hash(floor(u * 9 + seed * 9))
        Land.Clouds -> {
            val c = u * 4.5 + seed * 5
            val f = 2 * (c - floor(c)) - 1
            .25 + (.35 + .4 * hash(floor(c))) * sqrt((1 - f * f).coerceAtLeast(0.0))
        }
        Land.Flat -> .45
    }
}

/** One world per watch face. Same values as docs/redesign/worlds.js. */
object Worlds {
    val ClaudeSun = World(
        Land.Hills, 0.12,
        intArrayOf(0xFFB98A, 0xFFE6CC, 0xF2B48F, 0xDF8E69, 0xFFF6EE, 0x40211A, 0xA93E19),
        intArrayOf(0x0A0E24, 0x2A2450, 0x221F45, 0x191836, 0x10112A, 0xFFEFDD, 0xFFA27A),
    )
    val Nine = World(
        Land.Roofs, 0.31,
        intArrayOf(0xF3CE9C, 0xFBE9CF, 0xE3B67F, 0xC99560, 0xFFF8EE, 0x1F2622, 0xA8380F),
        intArrayOf(0x0D0D0C, 0x2B2823, 0x24211D, 0x1B1916, 0x121110, 0xF3E6C8, 0xFF8A5C),
    )
    val Fold = World(
        Land.Sea, 0.2,
        intArrayOf(0x8DBBD8, 0xDDEBF2, 0x8FB3CC, 0x5E8CAD, 0xF3F8FA, 0x10304B, 0xA93A1D),
        intArrayOf(0x05101A, 0x143A5C, 0x0F304D, 0x0C2740, 0x081B2D, 0xFFF3DC, 0xFF9470),
    )
    val Hello = World(
        Land.Flat, 0.5,
        intArrayOf(0xE2D6B4, 0xF6F2E4, 0xDDAE90, 0xC97F5F, 0xFBF9F1, 0x33231F, 0xA63E1C),
        intArrayOf(0x0C0B0B, 0x2A2422, 0x3A2620, 0x241B18, 0x141211, 0xEFE3DC, 0xF08B66),
    )
    val Nimbus = World(
        Land.Hills, 0.62,
        intArrayOf(0xC9A2BE, 0xF6C7B0, 0xB4809A, 0x7E5A7C, 0xFCF3F3, 0x35203A, 0x98355A),
        intArrayOf(0x11132F, 0x4A2F50, 0x45305A, 0x332449, 0x1B1530, 0xFFF0DE, 0xFFAF8F),
    )
    val Codex = World(
        Land.Roofs, 0.77,
        intArrayOf(0x8FD6C2, 0xD8F3E8, 0x6DB8A4, 0x3B8C7C, 0xF0FAF6, 0x0C3531, 0x0B6655),
        intArrayOf(0x04211F, 0x0D5048, 0x0B3F3A, 0x08302D, 0x05201F, 0xE9FFF6, 0x7BFFD6),
    )
    val Gemini = World(
        Land.Peaks, 0.4,
        intArrayOf(0xC9A8EC, 0xF6D3EA, 0xB588D6, 0x8A5FB5, 0xFAF4FD, 0x2E1747, 0x852A99),
        intArrayOf(0x1A0F3A, 0x5B2F7C, 0x4A2A6E, 0x36205A, 0x1D1238, 0xFBEFFF, 0xF5B6FF),
    )
    val Agy = World(
        Land.Clouds, 0.15,
        intArrayOf(0x6FB2E0, 0xCFE9F2, 0x63C7A6, 0x3E7FA6, 0xF1F8FB, 0x0E2C4D, 0x1D5FA8),
        intArrayOf(0x08234C, 0x1E6F90, 0x1C5478, 0x163B63, 0x0B2344, 0xFFF6DC, 0xFFE27A),
    )
    val Alpine = World(
        Land.Peaks, 0.08,
        intArrayOf(0xFFC07C, 0xFFE2BE, 0xE29A7A, 0xA85A5C, 0xFFF6EF, 0x44202C, 0xA03339),
        intArrayOf(0x101A3E, 0x3A2C52, 0x2F2A52, 0x26203F, 0x1B1530, 0xFFF1DB, 0xFFE08F),
    )
    val Lagoon = World(
        Land.Hills, 0.35,
        intArrayOf(0x6FC6D6, 0xCDEFF0, 0x5AAEB8, 0x2F7F92, 0xEFFAFA, 0x07333F, 0x0B6477),
        intArrayOf(0x041A33, 0x0B4E68, 0x0A4460, 0x083450, 0x06223A, 0xE9FFFB, 0xA5FFE9),
    )
    val Cosmos = World(
        Land.Hills, 0.88,
        intArrayOf(0xB9A3E6, 0xFFD3B8, 0x9F86D2, 0x6C55A8, 0xF8F4FE, 0x27174A, 0x5E3BB0),
        intArrayOf(0x170E36, 0x4A2A7E, 0x3B2469, 0x2C1B52, 0x190F35, 0xFFF3DC, 0xFFD98A),
    )
    val Arctic = World(
        Land.Peaks, 0.66,
        intArrayOf(0xA9D3EE, 0xE3F2FA, 0x8DBCDD, 0x5589B0, 0xF4FAFD, 0x0B2A42, 0x0D6193),
        intArrayOf(0x030A14, 0x123258, 0x0E2745, 0x0A1D35, 0x061324, 0xEAF6FF, 0x6FD3FF),
    )
    val EmberPixel = World(
        Land.Roofs, 0.05,
        intArrayOf(0xFFB48A, 0xFFE0CC, 0xE9895A, 0xB9542A, 0xFFF5F0, 0x3A1508, 0xAE380A),
        intArrayOf(0x000000, 0x2B0F04, 0x3A1506, 0x220C03, 0x0B0502, 0xFFF1EA, 0xFF7A40),
    )
    val NeonGrid = World(
        Land.Roofs, 0.5,
        intArrayOf(0xCBEB8F, 0xEDF9D2, 0xA9CF62, 0x6E9A2C, 0xF8FCEE, 0x1F2E08, 0x44690B),
        intArrayOf(0x020401, 0x14240A, 0x122008, 0x0C1605, 0x060B03, 0xF4FFE6, 0xB6FF3C),
    )
    val Sunset = World(
        Land.Peaks, 0.52,
        intArrayOf(0xFFBE73, 0xF9C5C9, 0xD98BA6, 0x8E4F7E, 0xFFF5F2, 0x3B1636, 0xA4325E),
        intArrayOf(0x05030D, 0x5A1A4A, 0x2C1238, 0x1B0C27, 0x0F0819, 0xFFF1DE, 0xFFB340),
    )
    val Pulse = World(
        Land.Flat, 0.5,
        intArrayOf(0xC8CED4, 0xEEF1F3, 0xB0B8C0, 0x7B858F, 0xF7F8F9, 0x1C2126, 0x3E4C59),
        intArrayOf(0x000000, 0x14181C, 0x1C2126, 0x12161A, 0x080A0C, 0xF2F5F7, 0xDDE3E8),
    )

    /** Used while no face is known: a calm sea. */
    val Unknown = Fold

    /** By asset name ("Nimbus") or by the name inside a face file ("Claude Sun 6"). */
    fun of(name: String?): World = when (val key = name.orEmpty().replace(" ", "").lowercase()) {
        "" -> Unknown
        else -> byKey[key] ?: when {
            key.startsWith("claude") -> ClaudeSun
            else -> byKey.entries.firstOrNull { key.startsWith("${it.key}-") }?.value ?: Unknown
        }
    }

    val byKey: Map<String, World> = mapOf(
        "claudesun" to ClaudeSun,
        "claudeday" to ClaudeSun,
        "claudenight" to ClaudeSun,
        "nine" to Nine,
        "fold" to Fold,
        "hello" to Hello,
        "nimbus" to Nimbus,
        "codex" to Codex,
        "gemini" to Gemini,
        "agy" to Agy,
        "alpine" to Alpine,
        "lagoon" to Lagoon,
        "cosmos" to Cosmos,
        "arctic" to Arctic,
        "emberpixel" to EmberPixel,
        "neongrid" to NeonGrid,
        "sunset" to Sunset,
        "pulse" to Pulse,
        "custom" to Pulse,
    )
}
