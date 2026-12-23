package io.github.daneshselwal.wristlorelite

object Gallery {
    val templates = listOf("Nimbus", "Codex", "Gemini", "Agy", "Alpine", "Lagoon", "Cosmos")
    val minimal = listOf("Nine", "Fold", "Hello")
    val animated = listOf("ClaudeSun") + minimal + templates + "Pulse"
    val weather = listOf("Clear", "Clouds", "Wind", "Rain", "Snow", "Ice", "Fog", "Storm", "Partly")
    val colors = linkedMapOf("Peach" to 0xffab83, "Mint" to 0x8cffe4, "Gold" to 0xffda72, "Pearl" to 0xfff6ed)
    fun ordered(names: List<String>) = names.sortedBy {
        animated.indexOf(it).takeIf { index -> index >= 0 } ?: animated.size
    }
    fun title(name: String) = when (name) {
        "ClaudeSun" -> "Claude Sun 6"
        "Nimbus" -> "Claude Sky"
        "Agy" -> "agy"
        else -> name.replace("Claude","Claude ")
    }
    fun detail(name: String) = when (name) {
        "Nine" -> "A cat turns to see who’s there."
        "Fold" -> "A paper boat folds into a bird and takes flight."
        "Hello" -> "Claude peeks over the edge of the dial."
        "Nimbus" -> "Claude’s hilltop studio · Watch the clouds race ahead of the storm."
        "Codex" -> "A terminal robot tends a server garden under the circuit canopy."
        "Gemini" -> "A twin-finned stargazer works beneath a binary star."
        "Agy" -> "A floating courier codes between the sky islands."
        "Alpine" -> "A steam train passes beneath the mountain cableway."
        "Lagoon" -> "A whale and calf swim through the reef."
        "Cosmos" -> "A rocket launches and lands below the rings."
        "Pulse" -> "Diagnostic only · Seconds counter without a clock or solar conditions."
        else -> "Claude types by day and sleeps at night."
    }
    fun warning(face: String): String? {
        val probe = face.startsWith("Pulse-", true)
        if (!probe && face !in minimal && !face.startsWith("Claude Sun", true) &&
            templates.none { face.startsWith("$it-", true) }) return null
        return "Experimental. May restart the watch and erase today's counters. " +
            (if (probe) "Pulse isolates the seconds animation. " else "") +
            "Sun 6 ran about 22 hours before a restart on 11 Dec 2026 at 07:40. " +
            "Sun 8 restarted after 19 seconds. Claude Lite also restarted. The cause is unknown."
    }
}
