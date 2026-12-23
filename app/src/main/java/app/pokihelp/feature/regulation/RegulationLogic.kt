package app.pokihelp.feature.regulation

import app.pokihelp.core.data.meta.Regulation
import app.pokihelp.core.data.meta.RegulationFile
import java.time.LocalDate

/** One line of the regulation history; [added] and [removed] are null on the first regulation (nothing to compare with). */
data class RegRow(val id: String, val name: String, val current: Boolean, val dates: String, val legalCount: Int, val added: Int?, val removed: Int?)

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun day(d: LocalDate, year: Boolean) = "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}" + if (year) " ${d.year}" else ""

/** "Since 2 Dec 2026", "9 Sep – 2 Dec 2026", "Until 17 Jun 2026"; both years show when the range crosses a year. */
fun regulationDates(start: String?, end: String?): String {
    val s = start?.let(LocalDate::parse)
    val e = end?.let(LocalDate::parse)
    return when {
        s != null && e != null -> "${day(s, s.year != e.year)} – ${day(e, true)}"
        s != null -> "Since ${day(s, true)}"
        e != null -> "Until ${day(e, true)}"
        else -> "Dates not known"
    }
}

/** "2 Dec 2026" from "2026-12-02" or a timestamp starting with it, as the rows show dates; the raw date when it doesn't parse. */
fun regulationDay(iso: String): String =
    runCatching { day(LocalDate.parse(iso.take(10)), true) }.getOrElse { iso.take(10) }

/** "+32 added", "\u22123 removed" or "+5 added · \u22122 removed"; a zero count is left out, and null when nothing changed or the counts are unknown. */
fun changeLine(added: Int?, removed: Int?): String? =
    listOfNotNull(added?.takeIf { it > 0 }?.let { "+$it added" }, removed?.takeIf { it > 0 }?.let { "\u2212$it removed" })
        .joinToString(" \u00B7 ").ifEmpty { null }

/** The regulation with [id]; null when the file has none (an old link, or a data update dropped it). */
fun regulationById(file: RegulationFile, id: String?): Regulation? = file.regulations.firstOrNull { it.id == id }

/** Newest first. Only the last entry with no end date is the current regulation. */
fun regulationRows(file: RegulationFile): List<RegRow> {
    val currentId = file.regulations.lastOrNull { it.end == null }?.id
    return file.regulations.asReversed().map { r ->
        RegRow(
            r.id, r.name, r.id == currentId, regulationDates(r.start, r.end), r.legal.species.size,
            r.added?.species?.size, r.removed?.species?.size,
        )
    }
}
