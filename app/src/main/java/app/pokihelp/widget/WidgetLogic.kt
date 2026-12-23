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

const val WIDGET_PAD_H = 12          // inner padding in dp, clear of launcher corner rounding
const val WIDGET_PAD_V = 8
private const val PAD_DP = WIDGET_PAD_V * 2f // widget padding, top plus bottom
private const val HEADER_DP = 13f       // header line at 10 sp, before font scale
private const val GAP_DP = 2f
private const val FOOTER_LINES = 3      // the date line and the credit on two lines, 9 sp
private const val FOOTER_LINE_DP = 11.5f
/** One ladder row: a 22 dp picture plus 1 dp above and below; a name at 12 sp stays inside it up to fontScale 1.5 only when taller. */
const val ROW_DP = 24f

/**
 * How many ladder rows fit in [heightDp] once the footer (date and the whole credit) and the header are budgeted first;
 * text in the footer grows with [fontScale]. Never under 1, never over 8.
 */
fun rowsThatFit(heightDp: Float, fontScale: Float = 1f): Int {
    val fs = fontScale.coerceAtLeast(1f)
    val fixed = PAD_DP + GAP_DP + (HEADER_DP + FOOTER_LINES * FOOTER_LINE_DP) * fs
    val row = maxOf(ROW_DP, 12f * 1.25f * fs + 2f)
    return ((heightDp - fixed) / row).toInt().coerceIn(1, 8)
}

/** What the widget draws: ranked rows with the credit, or the empty prompt. */
sealed interface WidgetBody {
    data class Ranked(val rows: List<WidgetRow>, val updatedLine: String?) : WidgetBody
    data object Empty : WidgetBody
}

data class WidgetState(val format: String, val regulation: String?, val body: WidgetBody)
