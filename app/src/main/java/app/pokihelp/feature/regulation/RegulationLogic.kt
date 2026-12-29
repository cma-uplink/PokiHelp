package app.pokihelp.feature.regulation

import app.pokihelp.core.data.meta.Regulation
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.feature.meta.usageValueText
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * One line of the regulation history; [added] and [removed] are null on the first regulation (nothing to compare with). [upcoming]: it is
 * announced but has not started.
 */
data class RegRow(
    val id: String, val name: String, val current: Boolean, val dates: String, val legalCount: Int, val added: Int?, val removed: Int?, val upcoming: Boolean = false,
)

/** "Regulation M-D" from the data's "Reg M-D"; any other name as it is. */
fun regulationName(name: String): String = if (name.startsWith("Reg ")) "Regulation " + name.removePrefix("Reg ") else name

/** How far a regulation with both dates is: [daysLeft] from today and the part of its time that is over (0..1). */
data class RegProgress(val daysLeft: Int, val fraction: Float)

/** Null when [start] or [end] is not known, or [today] is outside them. */
fun regulationProgress(start: String?, end: String?, today: LocalDate): RegProgress? {
    val s = start?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val e = end?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    if (today < s || today > e || e <= s) return null
    val left = ChronoUnit.DAYS.between(today, e)
    return RegProgress(left.toInt(), 1f - left.toFloat() / ChronoUnit.DAYS.between(s, e))
}

/** "34 days left", "1 day left", "Last day". */
fun daysLeftText(days: Int): String = when (days) { 0 -> "Last day"; 1 -> "1 day left"; else -> "$days days left" }

/** The regulation played on [today]: the newest one that has started and has no end or ends later. */
fun currentRegulation(file: RegulationFile, today: LocalDate): Regulation? = file.regulations.lastOrNull { r ->
    (r.start == null || r.start <= today.toString()) && (r.end == null || r.end >= today.toString())
}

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

/** Newest first; at most one is the current regulation ([currentRegulation]). */
fun regulationRows(file: RegulationFile, today: LocalDate = LocalDate.now()): List<RegRow> {
    val currentId = currentRegulation(file, today)?.id
    return file.regulations.asReversed().map { r ->
        RegRow(
            r.id, r.name, r.id == currentId, regulationDates(r.start, r.end), r.legal.species.size,
            r.added?.species?.size, r.removed?.species?.size, upcoming = r.start != null && r.start > today.toString(),
        )
    }
}

/** One legal Pokémon of a regulation: [rank] and [value] ("41.4%", or "#1" from the live ranking) are null for one the usage does not know. */
data class LegalRow(val id: String, val name: String, val species: Species?, val rank: Int?, val value: String?)

/** The legal list, the most used first, then the rest by name. [name] writes an id the data may no longer have. */
fun legalRows(ids: List<String>, data: GameData, usage: UsageFormat?, name: (String) -> String): List<LegalRow> {
    val mons = usage?.pokemon.orEmpty().associateBy { it.id }
    return ids.distinct().map { id -> // keys must be unique
        val m = mons[id]
        LegalRow(id, name(id), data.speciesById[id], m?.rank, m?.let { usageValueText(it, usage?.rankOnly == true) })
    }.sortedWith(compareBy<LegalRow> { it.rank ?: Int.MAX_VALUE }.thenBy { it.name.lowercase() })
}

/** The rows whose name matches [query], in the same order; all of them for a blank query. */
fun searchLegal(rows: List<LegalRow>, query: String): List<LegalRow> =
    normalizeForSearch(query).let { q -> if (q.isEmpty()) rows else rows.filter { q in normalizeForSearch(it.name) } }
