package io.github.daneshselwal.wristlorelite

/** Name of the page that shows a file you imported. */
const val CUSTOM = "Custom"

enum class Tab { Faces, Photos, Report, Watch }

/** What is asked or chosen in the sheet that rises from the bottom. */
sealed interface Sheet {
    data object AllFaces : Sheet
    class Ask(val title: String, val detail: String, val yes: String, val warning: String?, val action: () -> Unit) : Sheet
    class Watches(val found: List<Pair<String, String>>) : Sheet
    class Access(val newWatch: Boolean) : Sheet
    data object Key : Sheet
}

/** Everything the screens show. */
data class LiteState(
    val tab: Tab = Tab.Faces,
    val names: List<String> = emptyList(),
    val selection: String = "ClaudeSun",
    val customName: String? = null,
    val weather: String = "Clear",
    val tint: String? = null,
    val keySaved: Boolean = false,
    val busy: Boolean = false,
    val note: String = "",
    val problem: Boolean = false,
    /** Upload progress, only while a face is being sent. */
    val percent: Int? = null,
    val period: Int = 7,
    val preview: String = "",
    val hint: Boolean = true,
    val sheet: Sheet? = null,
) {
    val pages: List<String> get() = if (customName != null) names + CUSTOM else names

    /** A status line from the transfer. "Sending Nine   42%" also moves the light round the rim. */
    fun progress(line: String): LiteState {
        val found = Regex("""^(.*?)\s+(\d{1,3})%$""").find(line.trim())
        return if (found == null) copy(note = line, percent = null, problem = false)
        else copy(note = found.groupValues[1], percent = found.groupValues[2].toInt().coerceIn(0, 100), problem = false)
    }
}

interface LiteActions {
    fun go(tab: Tab)
    fun showSheet(sheet: Sheet)
    fun closeSheet()
    fun select(name: String)
    fun weather(kind: String)
    fun tint(key: String?)
    fun saveCopy()
    fun importFile()
    fun install()
    fun savePhoto(scene: String)
    fun checkSharedLink()
    fun checkSaved()
    fun forget()
    fun pauseGuide()
    fun openNothing()
    fun setUp()
    fun pickWatch(index: Int)
    fun pairNew()
    fun verifyKey(text: String)
    fun period(days: Int)
    fun askHealth()
    fun readReport()
    fun saveReportCopy()
    fun shareReport()
}

/** One day of the text report, for reading on screen. The shared file keeps the original text. */
data class ReportDay(val date: java.time.LocalDate, val main: String, val more: String)

object ReportText {
    private val row = Regex("""^(\d{4}-\d{2}-\d{2})\s{2,}(.+)$""")

    fun days(text: String): List<ReportDay> = text.lines().mapNotNull { line ->
        val (date, body) = row.find(line)?.destructured ?: return@mapNotNull null
        val parts = body.split(" · ")
        val lead = parts.takeWhile { it.endsWith("steps") || it.endsWith(" km") }.ifEmpty { parts.take(1) }
        ReportDay(java.time.LocalDate.parse(date), lead.joinToString(", "), parts.drop(lead.size).joinToString(", "))
    }

    /** Lines about what could not be read, and how the numbers are counted. */
    fun unavailable(text: String): String? = text.lines().firstOrNull { it.startsWith("Unavailable: ") }
    fun footnote(text: String): String = text.lines().lastOrNull { it.isNotBlank() }.orEmpty()
}
