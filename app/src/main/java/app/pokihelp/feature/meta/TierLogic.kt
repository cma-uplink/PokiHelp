package app.pokihelp.feature.meta

import androidx.compose.ui.graphics.Color
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.notify.placesMoved
import app.pokihelp.feature.pro.monthText
import java.text.NumberFormat
import java.util.Locale

/** Wisp idea 9: the Usage tab's two views. */
val USAGE_VIEWS = listOf("List", "Tiers")
const val TIERS_HEADING = "Tiers by usage rank"
const val SHARE_TIERS = "Share tiers"
/** UI wave B32: the Tiers view's switch for names under the sprites. */
const val TIER_NAMES_CHIP = "Names"

/** A tier letter's tile: [fill] behind the letter and [ink] for it. */
data class TierSwatch(val fill: Color, val ink: Color)

/**
 * UI wave A1: the tier letters as a graded ramp instead of four golds. S is ink on light gold, A teal, B slate, C sand and D
 * the plain card, so the colour steps down with the tier while the letter still says it. Every pair keeps 4.5:1.
 */
fun tierSwatch(name: String, dark: Boolean): TierSwatch = if (dark) when (name) {
    "S" -> TierSwatch(Color(0xFFFFE38A), Color(0xFF1C1405))
    "A" -> TierSwatch(Color(0xFF6EDAFF), Color(0xFF04212C))
    "B" -> TierSwatch(Color(0xFF9AA6BD), Color(0xFF0C0D26))
    "C" -> TierSwatch(Color(0xFF5B5240), Color(0xFFF6EEDA))
    else -> TierSwatch(Color(0xFF1A1D40), Color(0xFFCACDEB))
} else when (name) {
    "S" -> TierSwatch(Color(0xFFFFE38A), Color(0xFF2A1F35))
    "A" -> TierSwatch(Color(0xFF00617F), Color(0xFFFFF9EC))
    "B" -> TierSwatch(Color(0xFF4E5B6E), Color(0xFFFFF9EC))
    "C" -> TierSwatch(Color(0xFFE0D2B4), Color(0xFF2A1F35))
    else -> TierSwatch(Color(0xFFFFFDF7), Color(0xFF5A4C62))
}

/**
 * How many sprite columns a tier row [roomDp] wide gets: 6 (5 with names under them), fewer when a tile would be under [minTileDp]
 * (a 40 dp sprite and a little air; a 360 dp phone still gets 6).
 */
fun tierColumns(roomDp: Float, names: Boolean, minTileDp: Float = 42f, gapDp: Float = 4f): Int {
    val most = if (names) 5 else 6
    return (most downTo 1).firstOrNull { n -> (roomDp - gapDp * (n - 1)) / n >= minTileDp } ?: 1
}

/** One tier of the Usage list: its letter and its rows in rank order. */
data class Tier(val name: String, val rows: List<UsageRow>)

/** The tier letters and the last rank each takes: S 1-5, A 6-15, B 16-30, C 31-50, D the rest. */
private val TIER_BANDS = listOf("S" to 5, "A" to 15, "B" to 30, "C" to 50)
private const val LAST_TIER = "D"
val TIER_NAMES: List<String> = TIER_BANDS.map { it.first } + LAST_TIER

/** The tier letter for usage rank [rank]. */
fun tierOf(rank: Int): String = TIER_BANDS.firstOrNull { rank <= it.second }?.first ?: LAST_TIER

/** "Ranks 1-5", "Ranks 51+": what a tier's letter stands for, for TalkBack and the shared card. */
fun tierRanks(name: String): String {
    val i = TIER_NAMES.indexOf(name)
    val first = if (i <= 0) 1 else TIER_BANDS[i - 1].second + 1
    return TIER_BANDS.getOrNull(i)?.let { "Ranks $first–${it.second}" } ?: "Ranks $first+"
}

/** [rows] grouped into tiers by their usage rank (not their place in a filtered list), in rank order; empty tiers are left out. */
fun tiersByRank(rows: List<UsageRow>): List<Tier> {
    val byTier = rows.sortedWith(compareBy({ it.mon.rank }, { it.id })).groupBy { tierOf(it.mon.rank) }
    return TIER_NAMES.mapNotNull { name -> byTier[name]?.let { Tier(name, it) } }
}

/** Wisp idea 10: a row's rank change, [places] moved (0 for [Mover.NEW]). */
data class RankArrow(val kind: Mover, val places: Int)

/** "▲3", "▼2" or "NEW". */
fun arrowText(a: RankArrow): String = when (a.kind) {
    Mover.RISING -> "▲${a.places}"
    Mover.FALLING -> "▼${a.places}"
    Mover.NEW -> "NEW"
}

/** What TalkBack hears for [arrowText]: "up 3 places", "down 1 place", "new". */
fun arrowSpoken(a: RankArrow): String = when (a.kind) {
    Mover.RISING -> "up ${a.places} ${if (a.places == 1) "place" else "places"}"
    Mover.FALLING -> "down ${a.places} ${if (a.places == 1) "place" else "places"}"
    Mover.NEW -> "new"
}

/**
 * Live rank arrows: places moved since [base], the snapshot the live Movers compare with (at least 7 days old), counted with
 * the Movers' own rule ([placesMoved]). A species [base] doesn't list is new. No base, or a base sharing no species with
 * [current] (another data set), gives no arrows at all, so a row never says "NEW" just because history is missing.
 */
fun liveArrows(current: Map<String, Int>, base: Map<String, Int>?): Map<String, RankArrow> {
    if (base.isNullOrEmpty() || current.keys.none { it in base }) return emptyMap()
    val moved = placesMoved(current, base)
    return current.keys.mapNotNull { id ->
        val p = moved[id] ?: return@mapNotNull id to RankArrow(Mover.NEW, 0)
        when {
            p > 0 -> id to RankArrow(Mover.RISING, p)
            p < 0 -> id to RankArrow(Mover.FALLING, -p)
            else -> null
        }
    }.toMap()
}

/**
 * Smogon rank arrows from last month's rank ([UsageMon.prevRank]): none with only one month, or when no entry has a last
 * rank (never "NEW" on every row). An entry without one is new.
 */
fun smogonArrows(format: UsageFormat): Map<String, RankArrow> {
    if (format.months.size < 2 || format.pokemon.none { it.prevRank != null }) return emptyMap()
    return format.pokemon.mapNotNull { m ->
        val prev = m.prevRank ?: return@mapNotNull m.id to RankArrow(Mover.NEW, 0)
        when {
            prev > m.rank -> m.id to RankArrow(Mover.RISING, prev - m.rank)
            prev < m.rank -> m.id to RankArrow(Mover.FALLING, m.rank - prev)
            else -> null
        }
    }.toMap()
}

/** The arrow a row shows: none when its trend word already says New, so "New" is never said twice. */
fun shownArrow(row: UsageRow): RankArrow? = row.arrow?.takeUnless { it.kind == Mover.NEW && row.mover?.kind == Mover.NEW }

/** Wisp idea 11: the Smogon battles line, "From 1,063,949 battles · Nov 2026"; null without a battle count.
 *  [withMonth] false drops the month where the line above already names it (the Usage header). */
fun battlesLine(f: UsageFormat, withMonth: Boolean = true): String? {
    if (f.battles <= 0) return null
    val n = "From ${NumberFormat.getIntegerInstance(Locale.US).format(f.battles)} battles"
    return if (withMonth) "$n · ${monthText(f.month)}" else n
}

/** The main item from the usage file's items (the most used one the data knows), or null when the sets aren't loaded. */
fun mainItem(m: UsageMon, data: GameData): String? =
    m.items.filter { it.id.isNotEmpty() && it.id in data.itemsById }.maxByOrNull { it.p }?.id

/** What TalkBack hears for a tier tile: "Rank 2, Garchomp, Life Orb, up 3 places". */
fun tileSpoken(row: UsageRow, data: GameData): String = listOfNotNull(
    "Rank ${row.mon.rank}", row.name, mainItem(row.mon, data)?.let { data.itemsById[it]?.name ?: it }, shownArrow(row)?.let(::arrowSpoken),
).joinToString(", ")

/** The Usage header's second line: the battles for Smogon (not the sample), else the update date. */
fun usageSecondLine(s: MetaState): String? {
    val file = s.file ?: return null
    val battles = s.format?.takeIf { file.label != app.pokihelp.core.data.meta.SAMPLE_LABEL }?.let { battlesLine(it, withMonth = false) }
    return battles ?: "Updated ${dateText(file.generatedAt)}"
}

/** The "?" note for the arrows: "▲ and ▼ are places moved since 15 Dec 2026. NEW wasn't ranked then." [since] is a shown date or month. */
fun arrowNote(since: String): String = "▲ and ▼ are places moved since $since. NEW wasn't ranked then."

/** The arrows' base for [s]'s Usage list, as shown: the live movers' snapshot day, or last month for Smogon; null when no row has an arrow. */
fun arrowSince(s: MetaState): String? {
    val rows = s.live?.rows ?: s.rows
    if (rows.none { it.arrow != null }) return null
    if (s.live != null) return s.liveMovers?.since?.let(::dateText)
    return s.format?.months?.dropLast(1)?.lastOrNull()?.let(::monthText)
}

/** [USAGE_VIEWS] index of the Tiers view. */
const val TIERS_VIEW = 1
