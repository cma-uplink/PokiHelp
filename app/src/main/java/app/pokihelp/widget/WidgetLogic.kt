package app.pokihelp.widget

import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.dateText
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The credit line under the ladder; always the exact wording (live data is the only data the widget shows). */
const val WIDGET_CREDIT = BATTLE_DATA_CREDIT

/** One ladder row: [spriteId] names the cached picture file. */
data class WidgetRow(val rank: Int, val id: String, val name: String, val spriteId: String)

/** The top [max] of [ladder] by rank (ties by id), only species [species] knows, each once. */
fun widgetRows(ladder: UsageFormat, species: (String) -> Species?, max: Int): List<WidgetRow> {
    if (max <= 0) return emptyList()
    val seen = HashSet<String>()
    return ladder.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).mapNotNull { m ->
        val sp = species(m.id) ?: return@mapNotNull null
        if (!seen.add(m.id)) return@mapNotNull null
        WidgetRow(m.rank, m.id, displayName(sp), sp.spriteId)
    }.take(max)
}

/** "updated 22 Dec 2026", plus " · 3 days old" from 2 whole days (the app refreshes daily). Null for no date; a date that can't be read is shown as it is. */
fun widgetUpdatedLine(updated: String?, today: LocalDate): String? {
    if (updated.isNullOrBlank()) return null
    val base = "updated " + dateText(updated)
    val day = runCatching { LocalDate.parse(updated.take(10)) }.getOrNull() ?: return base
    val age = ChronoUnit.DAYS.between(day, today)
    return if (age >= 2) "$base · $age days old" else base
}

/** Rows that fit: 3 for the 3x2 size, 5 from about 150 dp tall. */
fun widgetRowCount(heightDp: Float): Int = if (heightDp >= 150f) 5 else 3

/** What the widget draws: ranked rows with the credit, or the empty prompt. */
sealed interface WidgetBody {
    data class Ranked(val rows: List<WidgetRow>, val updatedLine: String?) : WidgetBody
    data object Empty : WidgetBody
}

data class WidgetState(val format: String, val regulation: String?, val body: WidgetBody)
