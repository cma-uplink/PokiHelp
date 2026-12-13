package app.pokihelp.feature.speed

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.stageMultiplier
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.calcRoster

/** Speed nature choices: Jolly stands for any +Spe nature, Brave for any -Spe nature (the other stat is irrelevant here). */
enum class SpeedNature(val label: String, val nature: Nature) {
    NEUTRAL("Neutral", Nature.HARDY), PLUS("+Spe", Nature.JOLLY), MINUS("-Spe", Nature.BRAVE)
}

/** Level-50 Champions Speed: reuses statsAt50, so the game math lives in one place. */
fun baseSpeed(base: Int, sp: Int, nature: SpeedNature): Int =
    statsAt50(Stats(0, 0, 0, 0, 0, base), Stats(0, 0, 0, 0, 0, sp), nature.nature).spe

/**
 * Modifiers for one Pokemon. Order: stage (floored), then Scarf x1.5, Tailwind x2, paralysis x0.5, each floored.
 * shortcut: floors per step instead of the games' 4096-based chain; can differ by 1 in rare stacks, upgrade if exact stacking matters.
 */
data class SpeedMods(val stage: Int = 0, val tailwind: Boolean = false, val scarf: Boolean = false, val paralyzed: Boolean = false)

fun effectiveSpeed(speed: Int, mods: SpeedMods): Int {
    var s = (speed * stageMultiplier(mods.stage.coerceIn(-6, 6))).toInt()
    if (mods.scarf) s = s * 3 / 2
    if (mods.tailwind) s *= 2
    if (mods.paralyzed) s /= 2
    return s
}

/** The three benchmarks every row shows. */
data class SpeedRow(val species: Species, val zero: Int, val neutral32: Int, val max: Int)

fun speedRow(s: Species): SpeedRow {
    val b = s.baseStats.spe
    return SpeedRow(s, baseSpeed(b, 0, SpeedNature.NEUTRAL), baseSpeed(b, 32, SpeedNature.NEUTRAL), baseSpeed(b, 32, SpeedNature.PLUS))
}

/** Same roster rules as the calc: legal species, no battle-only formes. */
fun speedRoster(data: GameData): List<Species> = calcRoster(data)

/** Fastest-first by the max benchmark (slowest-first under Trick Room); ties fall back to dex number. */
fun sortTiers(rows: List<SpeedRow>, trickRoom: Boolean): List<SpeedRow> {
    val byNumber = compareBy<SpeedRow>({ it.species.num }, { it.species.name })
    return rows.sortedWith((if (trickRoom) compareBy<SpeedRow> { it.max } else compareByDescending { it.max }).then(byNumber))
}

fun filterRows(rows: List<SpeedRow>, query: String, types: Set<String>): List<SpeedRow> {
    val q = normalizeForSearch(query)
    return rows.filter { (q.isEmpty() || normalizeForSearch(it.species.name).contains(q)) && it.species.types.containsAll(types) }
}

/** Who acts first. [trickRoom] flips it; equal speeds are always a TIE (the game rolls a coin). */
enum class Order { FIRST, LAST, TIE }

fun orderOf(mine: Int, theirs: Int, trickRoom: Boolean): Order = when {
    mine == theirs -> Order.TIE
    (mine > theirs) != trickRoom -> Order.FIRST
    else -> Order.LAST
}

/** How the pinned Pokemon fares against one row: against its max, 32 SP neutral and 0 SP benchmarks. A tie on any benchmark is reported as a tie. */
fun orderVsRow(pinned: Int, row: SpeedRow, trickRoom: Boolean): Order {
    val all = listOf(row.max, row.neutral32, row.zero).map { orderOf(pinned, it, trickRoom) }
    return if (Order.TIE in all) Order.TIE else orderOf(pinned, row.max, trickRoom)
}

sealed interface SpeedEntry {
    data class Tier(val row: SpeedRow, val vsPinned: Order?) : SpeedEntry
    data class Pinned(val species: Species, val speed: Int) : SpeedEntry
}

/** Sorted rows with the pinned line inserted at its place: before the first row it outspeeds on max (after rows it ties). */
fun buildEntries(rows: List<SpeedRow>, trickRoom: Boolean, pinned: Species?, pinnedSpeed: Int): List<SpeedEntry> {
    val sorted = sortTiers(rows, trickRoom)
    if (pinned == null) return sorted.map { SpeedEntry.Tier(it, null) }
    val at = sorted.indexOfFirst { orderOf(pinnedSpeed, it.max, trickRoom) == Order.FIRST }.let { if (it < 0) sorted.size else it }
    val tiers = sorted.map { SpeedEntry.Tier(it, orderVsRow(pinnedSpeed, it, trickRoom)) }
    return tiers.take(at) + SpeedEntry.Pinned(pinned, pinnedSpeed) + tiers.drop(at)
}

/** The pinned Pokemon's choices. Modifiers apply to it only; Trick Room is global. */
data class PinConfig(val speciesId: String, val sp: Int = 32, val nature: SpeedNature = SpeedNature.PLUS, val mods: SpeedMods = SpeedMods())

data class SpeedInputs(
    val query: String = "", val types: Set<String> = emptySet(), val trickRoom: Boolean = false, val pin: PinConfig? = null,
)

data class SpeedUiState(
    val inputs: SpeedInputs, val entries: List<SpeedEntry>, val roster: List<Species>,
    val pinned: Species?, val pinnedBase: Int, val pinnedSpeed: Int,
)

fun buildSpeedState(data: GameData, inputs: SpeedInputs, roster: List<Species> = speedRoster(data)): SpeedUiState {
    val pin = inputs.pin
    val pinned = pin?.let { data.speciesById[it.speciesId] }
    val base = if (pin != null && pinned != null) baseSpeed(pinned.baseStats.spe, pin.sp, pin.nature) else 0
    val speed = if (pin != null && pinned != null) effectiveSpeed(base, pin.mods) else 0
    val rows = filterRows(roster.map(::speedRow), inputs.query, inputs.types)
    return SpeedUiState(inputs, buildEntries(rows, inputs.trickRoom, pinned, speed), roster, pinned, base, speed)
}
