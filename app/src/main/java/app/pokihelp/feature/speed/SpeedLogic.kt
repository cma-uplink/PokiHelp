package app.pokihelp.feature.speed

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.damage.applyStage
import app.pokihelp.core.domain.damage.chain
import app.pokihelp.core.domain.damage.modify
import kotlinx.serialization.Serializable
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.doublesSpeedIn
import app.pokihelp.core.domain.SearchQuery
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.speciesAbilities
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.slotStats

/** The tiers a player can rank by. BST has no level-50 form: it is the base stat total. */
@Serializable
enum class StatKind(val label: String, val stat: Stat?) {
    HP("HP", Stat.HP), ATK("Atk", Stat.ATK), DEF("Def", Stat.DEF), SPA("SpA", Stat.SPA), SPD("SpD", Stat.SPD), SPE("Spe", Stat.SPE), BST("BST", null);

    /** HP and BST have no nature. */
    val hasNature: Boolean get() = stat != null && stat != Stat.HP
}

/** Nature effect on the ranked stat only (the other stat a real nature lowers is irrelevant here). */
@Serializable
enum class SpeedNature(val label: String) { NEUTRAL("Neutral"), PLUS("+10%"), MINUS("-10%") }

private fun spStats(kind: StatKind, sp: Int): Stats {
    fun v(k: StatKind) = if (k == kind) sp else 0
    return Stats(v(StatKind.HP), v(StatKind.ATK), v(StatKind.DEF), v(StatKind.SPA), v(StatKind.SPD), v(StatKind.SPE))
}

/** Level-50 Champions value of [kind]; reuses statsAt50, so the game math lives in one place. */
fun statValue(base: Stats, kind: StatKind, sp: Int, nature: SpeedNature): Int {
    val stat = kind.stat ?: return base.total
    return statsAt50(base, spStats(kind, sp), plus = stat.takeIf { nature == SpeedNature.PLUS }, minus = stat.takeIf { nature == SpeedNature.MINUS })[stat]
}

/**
 * Stage, Scarf, Tailwind, paralysis for one Pokemon. Tailwind here is the field effect (the screen sets it globally).
 * [weatherAbility]: Swift Swim, Chlorophyll, Sand Rush or Slush Rush in its weather (2x).
 */
@Serializable
data class SpeedMods(
    val stage: Int = 0, val tailwind: Boolean = false, val scarf: Boolean = false, val paralyzed: Boolean = false,
    val weatherAbility: Boolean = false, val ironBall: Boolean = false,
)

/**
 * The calc's finalSpeed order, with its own helpers: stage first (floored), then Tailwind, the weather ability, Scarf and Iron Ball
 * (×0.5) chained in 4096ths and applied once (half rounds down), then paralysis halves the result (floored). Scarf + paralysis on 169 = 126.
 */
fun effectiveSpeed(speed: Int, mods: SpeedMods): Int {
    val m = chain(listOfNotNull(8192.takeIf { mods.tailwind }, 8192.takeIf { mods.weatherAbility }, 6144.takeIf { mods.scarf }, 2048.takeIf { mods.ironBall }))
    val s = modify(applyStage(speed, mods.stage), m)
    return if (mods.paralyzed) s * 50 / 100 else s
}

/** The three benchmarks: 0 SP neutral, 32 SP neutral, 32 SP with a +10% nature. */
data class Bench(val zero: Int, val n32: Int, val max: Int)

/** [raw] is unmodified; [shown] has Tailwind applied when it is on (Spe only), so the screen can show both. */
data class StatRow(val species: Species, val kind: StatKind, val raw: Bench, val shown: Bench) {
    private fun values(b: Bench) = when {
        kind == StatKind.BST -> listOf(b.max)
        kind == StatKind.HP -> listOf(b.zero, b.n32)
        else -> listOf(b.zero, b.n32, b.max)
    }
    /** Column names matching [shownValues]. */
    val labels get() = when {
        kind == StatKind.BST -> listOf("Total")
        kind == StatKind.HP -> listOf("0 SP", "32 SP")
        else -> listOf("0 SP", "32 SP", "Max")
    }
    val rawValues get() = values(raw)
    val shownValues get() = values(shown)
    /** Sort key: the largest benchmark (HP: 32 SP, BST: the total). */
    val key get() = shown.max
}

/** True when one of [s]'s abilities doubles its Speed in [w] (Swift Swim in Rain...): the list assumes it runs that ability. */
fun weatherRush(s: Species, w: Weather): Boolean = w != Weather.NONE && speciesAbilities(s).any { doublesSpeedIn(it, w) }

fun statRow(s: Species, kind: StatKind, tailwind: Boolean = false, weather: Weather = Weather.NONE): StatRow {
    val b = s.baseStats
    val raw = when (kind) {
        StatKind.BST -> b.total.let { Bench(it, it, it) }
        StatKind.HP -> Bench(statValue(b, kind, 0, SpeedNature.NEUTRAL), statValue(b, kind, 32, SpeedNature.NEUTRAL), statValue(b, kind, 32, SpeedNature.NEUTRAL))
        else -> Bench(statValue(b, kind, 0, SpeedNature.NEUTRAL), statValue(b, kind, 32, SpeedNature.NEUTRAL), statValue(b, kind, 32, SpeedNature.PLUS))
    }
    // Tailwind and a weather Speed ability are exact doublings, so they chain as plain multiplications.
    val x = if (kind != StatKind.SPE) 1 else (if (tailwind) 2 else 1) * (if (weatherRush(s, weather)) 2 else 1)
    val shown = if (x == 1) raw else Bench(raw.zero * x, raw.n32 * x, raw.max * x)
    return StatRow(s, kind, raw, shown)
}

/** Same roster rules as the calc: legal species, no battle-only formes. */
fun speedRoster(data: GameData): List<Species> = calcRoster(data)

fun sortTiers(rows: List<StatRow>, ascending: Boolean): List<StatRow> {
    val byNumber = compareBy<StatRow>({ it.species.num }, { it.species.name })
    return rows.sortedWith((if (ascending) compareBy<StatRow> { it.key } else compareByDescending { it.key }).then(byNumber))
}

fun filterRows(rows: List<StatRow>, query: String, types: Set<String>): List<StatRow> {
    val q = SearchQuery.of(query)
    // Forgiving like the other searches; the tier order stays as sorted, typo matches after the real ones.
    return rows.mapNotNull { r -> q.rank(r.species.name)?.takeIf { r.species.types.containsAll(types) }?.let { r to it } }
        .sortedBy { (_, rank) -> if (isDirect(rank)) 0 else rank }.map { it.first }
}

/** FIRST = the pinned Pokemon is ahead (higher stat, or moves first in Speed). [reversed] is Trick Room. Equal is always TIE. */
enum class Order { FIRST, LAST, TIE }

fun orderOf(mine: Int, theirs: Int, reversed: Boolean): Order = when {
    mine == theirs -> Order.TIE
    (mine > theirs) != reversed -> Order.FIRST
    else -> Order.LAST
}

/** The word beside a team member's verdict icon. */
fun speedVerdict(o: Order): String = when (o) {
    Order.FIRST -> "Moves first"
    Order.LAST -> "Moves after"
    Order.TIE -> "Speed tie"
}

/** One team member in My team mode. [order] is against the opponent; null until one is picked. */
data class TeamSpeedRow(val species: Species, val speed: Int, val scarf: Boolean, val order: Order?)

/** What TalkBack reads for a team row: name, Speed, Scarf, verdict. */
fun teamRowSpoken(r: TeamSpeedRow): String =
    "${displayName(r.species)}. Speed ${r.speed}" + (if (r.scarf) ", Choice Scarf" else "") + "." + (r.order?.let { " ${speedVerdict(it)}." } ?: "")

/**
 * Each member's Speed from its saved build (SP clamped to the rules, nature, Choice Scarf when held; the Mega's base Speed when it
 * holds its Mega Stone, as the counter finder judges it), doubled by [myTailwind] and by a weather Speed ability in [weather],
 * against [opponent]'s effective Speed. Turn order: fastest first, slowest first in Trick Room; ties keep team order.
 */
fun teamSpeedRows(
    data: GameData, slots: List<TeamSlot>, opponent: Int?, myTailwind: Boolean, trickRoom: Boolean, weather: Weather = Weather.NONE,
): List<TeamSpeedRow> {
    val rows = slots.mapNotNull { slot ->
        val species = battleSpecies(data, slot) ?: return@mapNotNull null
        val stats = slotStats(data, slot, species) ?: return@mapNotNull null
        val scarf = slot.item == "choicescarf"
        val rush = doublesSpeedIn(battleAbility(slot, species), weather)
        val speed = effectiveSpeed(stats.spe, SpeedMods(tailwind = myTailwind, scarf = scarf, weatherAbility = rush))
        TeamSpeedRow(species, speed, scarf, opponent?.let { orderOf(speed, it, trickRoom) })
    }
    return if (trickRoom) rows.sortedBy { it.speed } else rows.sortedByDescending { it.speed }
}

/** A tie on any benchmark the row shows is reported as a tie; otherwise compared on its largest. */
fun orderVsRow(pinned: Int, row: StatRow, reversed: Boolean): Order {
    val all = row.shownValues.map { orderOf(pinned, it, reversed) }
    return if (Order.TIE in all) Order.TIE else orderOf(pinned, row.key, reversed)
}

/** Which benchmark ties, e.g. "Max 169", or null. */
fun tieLabel(pinned: Int, row: StatRow): String? =
    row.shownValues.indexOf(pinned).takeIf { it >= 0 }?.let { "${row.labels[it]} $pinned" }

sealed interface SpeedEntry {
    /** [diff]: the pinned value minus this row's largest benchmark (+12 = yours is 12 higher); null without a pin. */
    data class Tier(val row: StatRow, val vsPinned: Order?, val tie: String? = null, val diff: Int? = null) : SpeedEntry
    data class Pinned(val species: Species, val kind: StatKind, val value: Int) : SpeedEntry
}

/** Sorted rows with the pinned line before the first row that comes strictly after it in list order (ties stay above it). */
fun buildEntries(rows: List<StatRow>, ascending: Boolean, reversed: Boolean, pinned: Species?, kind: StatKind, value: Int): List<SpeedEntry> {
    val sorted = sortTiers(rows, ascending)
    if (pinned == null) return sorted.map { SpeedEntry.Tier(it, null) }
    val at = sorted.indexOfFirst { if (ascending) it.key > value else it.key < value }.let { if (it < 0) sorted.size else it }
    val tiers = sorted.map { SpeedEntry.Tier(it, orderVsRow(value, it, reversed), tieLabel(value, it), value - it.key) }
    return tiers.take(at) + SpeedEntry.Pinned(pinned, kind, value) + tiers.drop(at)
}

/** The pinned Pokemon's choices. Stage/Scarf/paralysis apply to it only (Spe); SP and nature apply to any stat that has them. */
@Serializable
data class PinConfig(val speciesId: String, val sp: Int = 32, val nature: SpeedNature = SpeedNature.PLUS, val mods: SpeedMods = SpeedMods())

/** Saved across process death (SpeedViewModel), so every field must stay serializable. */
@Serializable
data class SpeedInputs(
    val kind: StatKind = StatKind.SPE, val lowestFirst: Boolean = false, val tailwind: Boolean = false, val trickRoom: Boolean = false,
    val query: String = "", val types: Set<String> = emptySet(), val pin: PinConfig? = null,
    /** My team mode (spec 6): the pin is the opponent; [tailwind] is "Their Tailwind" and [myTailwind] doubles the team. */
    val teamMode: Boolean = false, val teamId: String? = null, val myTailwind: Boolean = false,
    /** Spe only: every row, team member and the pin whose ability doubles Speed in it (Swift Swim in Rain...) is doubled. */
    val weather: Weather = Weather.NONE,
)

data class SpeedUiState(
    val inputs: SpeedInputs, val entries: List<SpeedEntry>, val roster: List<Species>,
    val pinned: Species?, val pinnedBase: Int, val pinnedValue: Int,
    val teams: List<Team> = emptyList(), val team: Team? = null, val teamRows: List<TeamSpeedRow> = emptyList(),
    /** The pin against the top 50 of the real usage (All Pokémon, Spe only); [usage] (live or Smogon, this format's) is kept for the source line. */
    val meta: MetaSpeedShare? = null, val usage: BestUsage? = null, val doubles: Boolean = true,
)

/**
 * The source of a meta speed line in one word, for a row with no room for the source line: "Ladder" (live), the usage file's
 * label ("Smogon", "Sample"), or null with no usage. The full source line, credit and link sit one tap away.
 */
fun usageTag(b: BestUsage?): String? = when {
    b?.format == null -> null
    b.live -> "Ladder"
    else -> b.label
}

/** "Outspeeds 71% of top 50, ties 2"; in Trick Room the slower side moves first, so it counts the faster ones. Ties are their own count. */
fun metaSpeedText(m: MetaSpeedShare, trickRoom: Boolean): String {
    val n = if (trickRoom) m.outspedBy.size else m.outspeeds.size
    val pct = if (m.total == 0) 0 else Math.round(n * 100.0 / m.total).toInt()
    val ties = if (m.ties.isEmpty()) "" else ", ties ${m.ties.size}"
    return (if (trickRoom) "Moves first vs $pct% of top ${m.total}" else "Outspeeds $pct% of top ${m.total}") + ties
}

/**
 * [MetaSpeed]'s top list, with [weather] doubling each meta Pokémon whose most used ability doubles Speed in it (Swift Swim
 * in Rain...), so the pin's own weather ability is matched on their side. Tailwind is not applied: it doubles everyone.
 */
@androidx.annotation.VisibleForTesting // the app reads bestUsage's format (the overload below); tests build a usage file
fun metaSpeedIn(speed: Int, weather: Weather, doubles: Boolean, data: GameData, usage: UsageFile?): MetaSpeedShare? =
    metaSpeedIn(speed, weather, data, if (doubles) usage?.doubles else usage?.singles)

/** [metaSpeedIn] against [format] (live, rank-only, or the Smogon file's). */
fun metaSpeedIn(speed: Int, weather: Weather, data: GameData, format: UsageFormat?): MetaSpeedShare? {
    val base = MetaSpeed.outspeedShare(speed, data, format) ?: return null
    if (weather == Weather.NONE) return base
    // Keyed by the species id MetaSpeed resolved (a usage id can name the species by another key, or a Mega by its base).
    val mons = format?.pokemon.orEmpty()
        .mapNotNull { m -> (data.speciesById[m.id] ?: m.base?.let(data.speciesById::get))?.let { it.id to m } }.toMap()
    val all = (base.outspeeds + base.ties + base.outspedBy)
        .map { e -> if (doublesSpeedIn(mons[e.id]?.abilities?.maxByOrNull { it.p }?.id, weather)) e.copy(speed = e.speed * 2) else e }
        .sortedBy { mons[it.id]?.rank ?: Int.MAX_VALUE }
    val faster = all.filter { speed > it.speed }
    return MetaSpeedShare(faster.size.toDouble() / all.size, faster, all.filter { it.speed == speed }, all.filter { speed < it.speed })
}

/** Tailwind and Trick Room only mean something for Spe; they are ignored for every other stat. */
fun buildSpeedState(
    data: GameData, inputs: SpeedInputs, roster: List<Species> = speedRoster(data), teams: List<Team> = emptyList(),
    usage: BestUsagePair? = null, doubles: Boolean = true,
): SpeedUiState {
    val kind = inputs.kind
    val spe = kind == StatKind.SPE
    val tailwind = spe && inputs.tailwind
    val trickRoom = spe && inputs.trickRoom
    val pin = inputs.pin
    val pinned = pin?.let { data.speciesById[it.speciesId] }
    val base = if (pin != null && pinned != null) statValue(pinned.baseStats, kind, pin.sp, pin.nature) else 0
    val weather = if (spe) inputs.weather else Weather.NONE
    val own = (pin?.mods ?: SpeedMods()).copy(weatherAbility = pinned != null && weatherRush(pinned, weather))
    val value = if (spe) effectiveSpeed(base, own.copy(tailwind = tailwind)) else base
    val rows = filterRows(roster.map { statRow(it, kind, tailwind, weather) }, inputs.query, inputs.types)
    // Trick Room forces turn order (slowest first), whatever the toggle says.
    val entries = buildEntries(rows, trickRoom || inputs.lowestFirst, trickRoom, pinned, kind, value)
    val team = teams.firstOrNull { it.id == inputs.teamId } ?: teams.firstOrNull()
    val teamRows = if (inputs.teamMode && team != null) teamSpeedRows(data, team.slots, value.takeIf { pinned != null }, inputs.myTailwind, trickRoom, weather) else emptyList()
    // Tailwind doubles the whole list, so it is left out here: the meta Speeds are unmodified.
    val best = usage?.of(doubles)
    val meta = if (spe && !inputs.teamMode && pinned != null) metaSpeedIn(effectiveSpeed(base, own), weather, data, best?.format) else null
    return SpeedUiState(inputs, entries, roster, pinned, base, value, teams, team, teamRows, meta, best, doubles)
}
