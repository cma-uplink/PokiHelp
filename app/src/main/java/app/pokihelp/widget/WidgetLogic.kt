package app.pokihelp.widget

import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.liveMovers
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.notify.placesMoved
import app.pokihelp.feature.meta.dateText
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** The credit line under the pictures; always the exact wording (live data is the only data the widget shows). */
const val WIDGET_CREDIT = BATTLE_DATA_CREDIT

/** One Pokémon of the ladder: [spriteId] names the cached picture file, [type] tints its tile, [places] is its move in a week (+ = up), null when it is not known. */
data class WidgetRow(val rank: Int, val id: String, val name: String, val spriteId: String, val type: String = "", val places: Int? = null)

/** The top [max] of [ladder] by rank (ties by id), only species [species] knows, each once. */
fun widgetRows(ladder: UsageFormat, species: (String) -> Species?, max: Int, places: Map<String, Int> = emptyMap()): List<WidgetRow> {
    if (max <= 0) return emptyList()
    val seen = HashSet<String>()
    return ladder.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).mapNotNull { m ->
        val sp = species(m.id) ?: return@mapNotNull null
        if (!seen.add(m.id)) return@mapNotNull null
        WidgetRow(m.rank, m.id, displayName(sp), sp.spriteId, sp.types.first(), places[m.id])
    }.take(max)
}

/** Places moved in a week by everyone on the ladder, by the Live movers' own rule; empty until the phone has ranks that old. */
fun widgetPlaces(live: LiveRankings, snapshots: List<RankSnapshot>): Map<String, Int> =
    liveMovers(live, snapshots)?.let { placesMoved(live.format.pokemon.associate { m -> m.id to m.rank }, it.base) }.orEmpty()

/** "+3" or "−1"; null when nothing moved or it is not known. */
fun widgetMove(places: Int?): String? = places?.takeIf { it != 0 }?.let { if (it > 0) "+$it" else "−${-it}" }

/** ", up 3 places" for TalkBack; empty when nothing moved. */
fun widgetMoveSpoken(places: Int?): String = places?.takeIf { it != 0 }?.let { ", ${if (it > 0) "up" else "down"} ${abs(it)} ${if (abs(it) == 1) "place" else "places"}" }.orEmpty()

/** The header's date: "26 Dec", or [old] "3 days old" from 2 whole days on (the app refreshes daily). */
data class WidgetDate(val text: String, val old: Boolean = false)

/** Null for no date; a date that can't be read is shown as it is. */
fun widgetDate(updated: String?, today: LocalDate): WidgetDate? {
    if (updated.isNullOrBlank()) return null
    val day = runCatching { LocalDate.parse(updated.take(10)) }.getOrNull() ?: return WidgetDate(updated)
    val age = ChronoUnit.DAYS.between(day, today)
    return if (age >= 2) WidgetDate("$age days old", old = true) else WidgetDate(dateText(updated).substringBeforeLast(' '))
}

/** How the widget fills its size. [compact]: one low row, the rank beside a smaller picture. [sprite] in dp; [columns] by [rows] Pokémon; [moves] and [header]: there is room for the places moved and for the top line. */
data class WidgetFit(val compact: Boolean, val padH: Int, val padV: Int, val sprite: Int, val columns: Int, val rows: Int, val moves: Boolean = true, val header: Boolean = true) { val count get() = columns * rows }

const val WIDGET_MAX = 20 // four rows of five
private const val COMPACT_UNDER_DP = 100f
private const val HEADER_LINE_DP = 18f // the header, before font scale
private const val CREDIT_LINE_DP = 12f // one credit line at 9 sp
private const val CREDIT_WIDTH_DP = 250f // the whole credit on one line at 9 sp
private const val UNDER_SPRITE_DP = 22f // 4 dp and the rank's line, of which 18 grow with the text
private const val RANK_LINE_DP = 18f
private const val BESIDE_SPRITE_DP = 33f // the rank over the places moved, in the low widget
private const val ROW_GAP_DP = 6f

/** The credit's lines at this width: it is never cut. */
fun widgetCreditLines(widthDp: Float, fontScale: Float, padH: Int): Int = if (widthDp - 2 * padH >= CREDIT_WIDTH_DP * fontScale) 1 else 2

/** The credit is never cut: the pictures shrink, the columns get fewer, and in a very small widget with large text the header goes. */
fun widgetFit(widthDp: Float, heightDp: Float, fontScale: Float = 1f): WidgetFit {
    val fs = fontScale.coerceAtLeast(1f)
    val compact = heightDp < COMPACT_UNDER_DP
    val padH = if (compact) 8 else 12
    val padV = if (compact) 2 else 8
    val under = 4 + (UNDER_SPRITE_DP - 4) * fs
    val all = heightDp - 2 * padV - widgetCreditLines(widthDp, fs, padH) * CREDIT_LINE_DP * fs
    val header = all - HEADER_LINE_DP * fs >= if (compact) maxOf(20f, RANK_LINE_DP * fs) else 24 + under
    val free = if (header) all - HEADER_LINE_DP * fs else all
    val inside = widthDp - 2 * padH
    if (compact) {
        val sprite = free.toInt().coerceIn(20, 32)
        return WidgetFit(true, padH, padV, sprite, (inside / (sprite + 2 + 22 * fs)).toInt().coerceIn(2, 5), 1, moves = free >= BESIDE_SPRITE_DP * fs, header = header)
    }
    val sprite = (free - under).toInt().coerceIn(24, 40)
    return WidgetFit(false, padH, padV, sprite, (inside / (44 * fs)).toInt().coerceIn(2, 5), ((free + ROW_GAP_DP) / (sprite + under + ROW_GAP_DP)).toInt().coerceIn(1, 4), header = header)
}

/** The header's words after the name: "Doubles · M-D" (the regulation without "Reg "), the format alone when there is none. */
fun widgetPillText(format: String, regulation: String?): String =
    listOfNotNull(format, regulation?.removePrefix("Reg ")?.takeIf { it.isNotBlank() }).joinToString(" · ")

/** What the widget draws: ranked Pokémon with the credit, or the empty prompt. */
sealed interface WidgetBody {
    data class Ranked(val rows: List<WidgetRow>, val date: WidgetDate?) : WidgetBody
    data object Empty : WidgetBody
}

data class WidgetState(val format: String, val regulation: String?, val body: WidgetBody)
