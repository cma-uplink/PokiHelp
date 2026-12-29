package app.pokihelp.feature.speed

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.DEFAULT_NATURE
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.SearchQuery
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.applyStage
import app.pokihelp.core.domain.damage.chain
import app.pokihelp.core.domain.damage.doublesSpeedIn
import app.pokihelp.core.domain.damage.modify
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.boostingNature
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.speciesAbilities
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.slotStats
import kotlinx.serialization.Serializable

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

/** Surge Surfer doubles Speed on Electric Terrain. */
private const val SURGE_SURFER = "surgesurfer"

/** True when [s] can have an ability that doubles its Speed in [w], or on Electric Terrain when [electric]. */
fun fieldRush(s: Species, w: Weather, electric: Boolean): Boolean = weatherRush(s, w) || electric && SURGE_SURFER in speciesAbilities(s)

/** Two sets of modifiers on one Pokémon: what counts for everyone and its own. A Scarf, paralysis or Iron Ball counts once; stages add up. */
operator fun SpeedMods.plus(o: SpeedMods): SpeedMods = SpeedMods(
    (stage + o.stage).coerceIn(-6, 6), tailwind || o.tailwind, scarf || o.scarf, paralyzed || o.paralyzed, weatherAbility || o.weatherAbility, ironBall || o.ironBall,
)

/** [everyone]: the modifiers every row gets (Choice Scarf, paralysis, a Speed stage). */
fun statRow(
    s: Species, kind: StatKind, tailwind: Boolean = false, weather: Weather = Weather.NONE, electric: Boolean = false, everyone: SpeedMods = SpeedMods(),
): StatRow {
    val b = s.baseStats
    val raw = when (kind) {
        StatKind.BST -> b.total.let { Bench(it, it, it) }
        StatKind.HP -> Bench(statValue(b, kind, 0, SpeedNature.NEUTRAL), statValue(b, kind, 32, SpeedNature.NEUTRAL), statValue(b, kind, 32, SpeedNature.NEUTRAL))
        else -> Bench(statValue(b, kind, 0, SpeedNature.NEUTRAL), statValue(b, kind, 32, SpeedNature.NEUTRAL), statValue(b, kind, 32, SpeedNature.PLUS))
    }
    val mods = everyone + SpeedMods(tailwind = tailwind, weatherAbility = fieldRush(s, weather, electric))
    val shown = if (kind != StatKind.SPE || mods == SpeedMods()) raw else Bench(effectiveSpeed(raw.zero, mods), effectiveSpeed(raw.n32, mods), effectiveSpeed(raw.max, mods))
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

/** What TalkBack says of a team member against the foe. */
fun speedVerdict(o: Order): String = when (o) {
    Order.FIRST -> "Moves first"
    Order.LAST -> "Moves after"
    Order.TIE -> "Speed tie"
}

/** The same verdict in the one word a row has room for. */
fun shortVerdict(o: Order): String = when (o) {
    Order.FIRST -> "First"
    Order.LAST -> "After"
    Order.TIE -> "Tie"
}

/**
 * [i] entering or leaving My team. "All" has one Tailwind for every row, My team one for each side: going in it counts for both, and coming
 * back it stays only when both had it. The pin changes role (yours / the opponent), so its Scarf, paralysis and stage start clear.
 */
fun withTeamMode(i: SpeedInputs, on: Boolean): SpeedInputs = if (on == i.teamMode) i else i.copy(
    teamMode = on, pin = i.pin?.copy(mods = SpeedMods()),
    tailwind = if (on) i.tailwind else i.tailwind && i.myTailwind, myTailwind = on && i.tailwind,
)

/** The line under a team: how many of it move before the foe. Null without a foe. */
fun movesFirstLine(rows: List<TeamSpeedRow>): String? {
    if (rows.isEmpty() || rows.any { it.order == null }) return null
    val n = rows.count { it.order == Order.FIRST }
    return "$n of ${rows.size} ${if (n == 1) "moves" else "move"} first"
}

/** One team member in My team mode. [sp] is its Speed Stat Points. [order] is against the opponent; null until one is picked. */
data class TeamSpeedRow(val species: Species, val speed: Int, val scarf: Boolean, val order: Order?, val sp: Int = 0)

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
    electric: Boolean = false, everyone: SpeedMods = SpeedMods(),
): List<TeamSpeedRow> {
    val rows = slots.mapNotNull { slot ->
        val species = battleSpecies(data, slot) ?: return@mapNotNull null
        val stats = slotStats(data, slot, species) ?: return@mapNotNull null
        val scarf = slot.item == "choicescarf"
        val ability = battleAbility(slot, species)
        val rush = doublesSpeedIn(ability, weather) || electric && ability == SURGE_SURFER
        val speed = effectiveSpeed(stats.spe, everyone + SpeedMods(tailwind = myTailwind, scarf = scarf, weatherAbility = rush))
        TeamSpeedRow(species, speed, scarf, opponent?.let { orderOf(speed, it, trickRoom) }, slot.sp.spe)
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

/**
 * One row of the table. [rank]: its place in the whole table, shared by equal values, whatever the search shows. [diff]: the pinned value
 * minus the compared column (+12 = yours is 12 higher); null without a pin. [vsPinned] and [tie] also know the other columns.
 * [reversed]: Trick Room, where the slower one moves first.
 */
data class SpeedTier(val row: StatRow, val vsPinned: Order?, val tie: String? = null, val diff: Int? = null, val rank: Int = 0, val reversed: Boolean = false)

/** Rows in their order with their ranks: equal values share one, and the next one counts them ("4, 4, 6"). */
fun buildEntries(rows: List<StatRow>, ascending: Boolean, reversed: Boolean, pinned: Int?, versus32: Boolean = false): List<SpeedTier> {
    var rank = 0
    var last: Int? = null
    return sortTiers(rows, ascending).mapIndexed { i, r ->
        if (r.key != last) { rank = i + 1; last = r.key }
        if (pinned == null) SpeedTier(r, null, rank = rank)
        else SpeedTier(r, orderVsRow(pinned, r, reversed), tieLabel(pinned, r), pinned - (if (versus32) r.shown.n32 else r.key), rank, reversed)
    }
}

/**
 * The pinned Pokemon's choices. [mods] are its own only (Spe); SP and nature apply to any stat that has them. [natureOf]: the real nature
 * picked for it, or its team's; without one [nature] stands. [spread]: all its Stat Points when a team brought it, so another stat reads its own.
 */
@Serializable
data class PinConfig(
    val speciesId: String, val sp: Int = 32, val nature: SpeedNature = SpeedNature.PLUS, val mods: SpeedMods = SpeedMods(),
    val natureOf: Nature? = null, val spread: Stats? = null,
) {
    /** What its nature does to [kind]. */
    fun natureFor(kind: StatKind): SpeedNature = when {
        natureOf == null -> nature
        !kind.hasNature -> SpeedNature.NEUTRAL
        natureOf.plus == kind.stat -> SpeedNature.PLUS
        natureOf.minus == kind.stat -> SpeedNature.MINUS
        else -> SpeedNature.NEUTRAL
    }

    /** Its Stat Points in [kind]. */
    fun spFor(kind: StatKind): Int = kind.stat?.let { spread?.get(it) } ?: sp
}

/** The nature the Adjust row names: the picked one, else the common one that does what [PinConfig.nature] says for [kind]. */
fun shownNature(pin: PinConfig, species: Species, kind: StatKind): Nature {
    pin.natureOf?.let { return it }
    val stat = kind.stat?.takeIf { kind.hasNature } ?: return DEFAULT_NATURE
    return when (pin.nature) {
        SpeedNature.PLUS -> boostingNature(species.baseStats, stat)
        SpeedNature.MINUS -> Nature.entries.first { it.minus == stat }
        SpeedNature.NEUTRAL -> DEFAULT_NATURE
    }
}

/** A team member as something to compare: it brings its Stat Points, its nature and its Choice Scarf. */
data class TeamPick(val pin: PinConfig, val species: Species, val slot: TeamSlot, val team: String, val value: Int)

/** Every member of [teams], in their order; the same Pokémon with the same value counts once. */
fun teamPicks(data: GameData, teams: List<Team>, kind: StatKind): List<TeamPick> = teams.flatMap { team ->
    team.slots.mapNotNull { slot ->
        val species = battleSpecies(data, slot) ?: return@mapNotNull null
        val pin = PinConfig(species.id, slot.sp[kind.stat ?: Stat.SPE], mods = SpeedMods(scarf = slot.item == "choicescarf"), natureOf = slot.nature, spread = slot.sp)
        val base = statValue(species.baseStats, kind, pin.spFor(kind).coerceIn(0, MAX_SP), pin.natureFor(kind))
        TeamPick(pin, species, slot, team.name, if (kind == StatKind.SPE) effectiveSpeed(base, pin.mods) else base)
    }
}.distinctBy { it.species.id to it.value }

/** The most Stat Points one stat takes. */
internal const val MAX_SP = 32

/** Saved across process death (SpeedViewModel), so every field must stay serializable. */
@Serializable
data class SpeedInputs(
    val kind: StatKind = StatKind.SPE, val lowestFirst: Boolean = false, val tailwind: Boolean = false, val trickRoom: Boolean = false,
    val query: String = "", val types: Set<String> = emptySet(), val pin: PinConfig? = null,
    /** My team mode (spec 6): the pin is the opponent; [tailwind] is "Their Tailwind" and [myTailwind] doubles the team. */
    val teamMode: Boolean = false, val teamId: String? = null, val myTailwind: Boolean = false,
    /** Spe only: every row, team member and the pin whose ability doubles Speed in it (Swift Swim in Rain...) is doubled. */
    val weather: Weather = Weather.NONE,
    /** Electric Terrain: doubles Surge Surfer. */
    val electric: Boolean = false,
    /** Choice Scarf, paralysis and a stage for every row, team member and the pin (Spe only). */
    val everyone: SpeedMods = SpeedMods(),
    /** The You column compares with 32 SP instead of Max. */
    val versus32: Boolean = false,
)

data class SpeedUiState(
    val inputs: SpeedInputs, val entries: List<SpeedTier>, val roster: List<Species>,
    val pinned: Species?, val pinnedBase: Int, val pinnedValue: Int,
    val teams: List<Team> = emptyList(), val team: Team? = null, val teamRows: List<TeamSpeedRow> = emptyList(),
    /** The pin against the top 50 of the real usage (All Pokémon, Spe only); [usage] (live or Smogon, this format's) is kept for the source line. */
    val meta: MetaSpeedShare? = null, val usage: BestUsage? = null, val doubles: Boolean = true,
    /** The pinned Pokémon's place in the whole table; null when it is not in it. */
    val pinnedRank: Int? = null,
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

/** [metaSpeedIn] against [format] (live, rank-only, or the Smogon file's). [electric]: Electric Terrain doubles those whose most used ability is Surge Surfer. */
fun metaSpeedIn(speed: Int, weather: Weather, data: GameData, format: UsageFormat?, electric: Boolean = false): MetaSpeedShare? {
    val base = MetaSpeed.outspeedShare(speed, data, format) ?: return null
    if (weather == Weather.NONE && !electric) return base
    // Keyed by the species id MetaSpeed resolved (a usage id can name the species by another key, or a Mega by its base).
    val mons = format?.pokemon.orEmpty()
        .mapNotNull { m -> (data.speciesById[m.id] ?: m.base?.let(data.speciesById::get))?.let { it.id to m } }.toMap()
    val all = (base.outspeeds + base.ties + base.outspedBy)
        .map { e -> mons[e.id]?.abilities?.maxByOrNull { it.p }?.id.let { a -> if (doublesSpeedIn(a, weather) || electric && a == SURGE_SURFER) e.copy(speed = e.speed * 2) else e } }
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
    val base = if (pin != null && pinned != null) statValue(pinned.baseStats, kind, pin.spFor(kind).coerceIn(0, MAX_SP), pin.natureFor(kind)) else 0
    val weather = if (spe) inputs.weather else Weather.NONE
    val own = (pin?.mods ?: SpeedMods()).copy(weatherAbility = pinned != null && fieldRush(pinned, weather, inputs.electric))
    val value = if (spe) effectiveSpeed(base, inputs.everyone + own.copy(tailwind = tailwind)) else base
    // Trick Room forces turn order (slowest first), whatever the toggle says.
    val rows = roster.map { statRow(it, kind, tailwind, weather, inputs.electric, inputs.everyone) }
    val all = buildEntries(rows, trickRoom || inputs.lowestFirst, trickRoom, value.takeIf { pinned != null }, inputs.versus32)
    val byId = all.associateBy { it.row.species.id }
    val entries = filterRows(all.map { it.row }, inputs.query, inputs.types).map { byId.getValue(it.species.id) }
    val team = teams.firstOrNull { it.id == inputs.teamId } ?: teams.firstOrNull()
    val teamRows = if (inputs.teamMode && team != null) teamSpeedRows(data, team.slots, value.takeIf { pinned != null }, inputs.myTailwind, trickRoom, weather, inputs.electric, inputs.everyone) else emptyList()
    // Tailwind doubles the whole list, so it is left out here: the meta Speeds are unmodified.
    val best = usage?.of(doubles)
    val meta = if (spe && !inputs.teamMode && pinned != null) metaSpeedIn(effectiveSpeed(base, own), weather, data, best?.format, inputs.electric) else null
    return SpeedUiState(inputs, entries, roster, pinned, base, value, teams, team, teamRows, meta, best, doubles, pinned?.let { byId[it.id]?.rank })
}
