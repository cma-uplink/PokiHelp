package app.pokihelp.feature.calc

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Effect
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.HitRange
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MODELLED_ABILITIES
import app.pokihelp.core.domain.damage.MULTI_ACCURACY
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.PSYCHIC_TERRAIN_BLOCK
import app.pokihelp.core.domain.damage.SPECIAL_MOVES
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.StatDrop
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.allyBlocker
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.ASKING_MOVES
import app.pokihelp.core.domain.damage.RETURN_MOVES
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.finalSpeed
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.damage.isPriorityBlock
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.koResultOf
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.damage.resolveMove
import app.pokihelp.core.domain.damage.statDropBoosts
import app.pokihelp.core.domain.damage.verdict
import app.pokihelp.core.domain.damage.verdictKind
import app.pokihelp.core.domain.damage.weatherFor
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.teams.megaTeamForm
import app.pokihelp.feature.teams.usageMon
import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** Mega Stones: the calc gives each Mega its own stone and offers no stone otherwise. */
fun megaStones(data: GameData): Set<String> = data.species.mapNotNullTo(HashSet()) { it.megaItem }

/** Every item but Mega Stones can be held in the calc: Knock Off and Poltergeist care that there is one, whatever it is. */
fun isCalcItem(data: GameData, id: String?): Boolean = id == null || id in data.itemsById && id !in megaStones(data)

/** The items the calc's item picker offers, by name. A Pokémon with a Mega also gets its own stones ([calcMegaStones]). */
fun calcItems(data: GameData): List<Item> {
    val stones = megaStones(data)
    return data.items.filter { it.id !in stones }.sortedBy { it.name }
}

/** [species]' base form: a Mega's team form (megaTeamForm), else itself. */
fun calcBaseForm(data: GameData, species: Species): Species =
    if (species.isMega) data.speciesById[megaTeamForm(data, species)] ?: species else species

/** The Megas [species] (or, for a Mega, its base form) can become in the calc: legal ones, each with its stone. Charizard: X and Y. */
fun calcMegas(data: GameData, species: Species): List<Species> {
    val base = calcBaseForm(data, species)
    return data.species.filter { it.isMega && it.megaItem != null && it.status == "legal" && megaTeamForm(data, it) == base.id }
}

/** The Mega Stones of [calcMegas], by name: the only stones the calc's item picker lists for this Pokémon. */
fun calcMegaStones(data: GameData, species: Species): List<Item> =
    calcMegas(data, species).mapNotNull { data.itemsById[it.megaItem] }.distinctBy { it.id }.sortedBy { it.name }

/**
 * [side] holding [id], as the calc's item picker sets it (owner, 0.43): its own Mega Stone makes it that Mega; on a Mega, any other
 * item, or none, makes it its base form again. The build stays (nature, SP, boosts, its move when the new form has it); the ability
 * goes back to the form's default, as on any form change. Null for an item the data lacks or another Pokémon's stone.
 */
fun withItem(data: GameData, side: Side, id: String?): Side? {
    val species = data.speciesById[side.speciesId] ?: return null
    if (id != null && id !in data.itemsById) return null
    val megas = calcMegas(data, species)
    val mega = id?.let { stone -> megas.firstOrNull { it.megaItem == stone } }
    if (id != null && mega == null && id in megaStones(data)) return null
    val target = mega ?: calcBaseForm(data, species)
    if (target.id == species.id) return side.copy(item = id)
    val supported = moveOptions(data, target).filter { it.usable }.mapTo(HashSet()) { it.move.id }
    val ability = side.ability?.takeIf { it in speciesAbilities(target) }
    return side.copy(
        speciesId = target.id, item = id, ability = ability, abilityOn = false,
        moveId = side.moveId?.takeIf { it in supported } ?: defaultMoveId(data, target), hits = null,
        intimidate = (ability ?: defaultAbility(target)) == "intimidate",
    )
}

/** [species]' top items in [format] by rank (live or Smogon, read for its base form), for the item picker's Popular chip. */
fun popularItems(data: GameData, format: UsageFormat?, species: Species): List<String> {
    val mon = usageMon(format, calcBaseForm(data, species).id) ?: usageMon(format, species.id) ?: return emptyList()
    return mon.items.sortedByDescending { it.p }.map { it.id }.filter { it in data.itemsById }.distinct()
}

/** koChance looks this many hits ahead; past it the verdict is "Survives 5+ hits". */
const val MAX_HITS = 5

/** One Pokémon in the calc. Both sides carry every field so a swap is a plain exchange. */
@Serializable
data class Side(
    val speciesId: String,
    val nature: Nature,
    val sp: Stats,
    val item: String?,
    val moveId: String?,             // null only for species with no supported damaging move (Ditto); such a side never attacks
    val boost: Int = 0,              // attack-stat stage from the stepper, -6..6
    val burned: Boolean = false,
    val intimidate: Boolean = false, // this Pokémon's Intimidate is active against the other side
    val hits: Int? = null,           // multi-hit moves: the chosen hit count; null = the move's default (2–5 hit moves: Showdown's odds)
    val ability: String? = null,     // null = the species' default (see defaultAbility)
    val status: Status = Status.NONE,
    val hpPercent: Int = 100,        // current HP, 1..100
    val abilityOn: Boolean = false,  // Analytic, Stakeout, Flash Fire, Slow Start: the condition the user says holds
    val fainted: Int = 0,            // allies fainted: Supreme Overlord, Last Respects
    val timesHit: Int = 0,           // Rage Fist
    val otherRaises: Int = 0,        // Stored Power, Power Trip: raised stages besides the boost stepper
    // The battle tracker's stage is Attack only (Intimidate): [boost] then changes only moves that attack with Atk, never
    // Sp. Atk, Body Press (Def) or Foul Play (the target's Atk). False = the calc stepper: the move's own attack stat.
    val atkOnly: Boolean = false,
    val intimidated: Int = 0,        // battle tracker and Vs the meta: Intimidate drops this Pokémon took since it came in (the calc page leaves it 0)
    val shiny: Boolean = false,      // only the user's own Pokémon from a team slot; shown on the attacker card alone
    val setMoves: List<String> = emptyList(), // the team slot's moves, listed first in the move picker
    val snarled: Int = 0,            // Vs the meta: Snarl drops this Pokémon took (Sp. Atk −1 each, as its ability takes it); the calc page leaves it 0
    // The stages of the stats [boost] does not hold: Def, Sp. Def and Speed, and for a defender Attack and Sp. Atk too (see [stageOf]).
    val stages: Map<Stat, Int> = emptyMap(),
    // Doubles: the partner's ability where it guards this one (Armor Tail and the like). Never saved: the calc page uses its Defender's ally chip.
    @Transient val allyAbility: String? = null,
    // Vs the meta: Icy Wind and Parting Shot drops this Pokémon took. Never saved: the calc page gets them as stages.
    @Transient val icyWinds: Int = 0,
    @Transient val partingShots: Int = 0,
    val moveOn: Boolean = false,              // the move's own condition holds ([moveSwitch]): Stomping Tantrum after a failed move
    val stockpiles: Int = 1,                  // Spit Up
    val helpers: List<String> = emptyList(),  // Beat Up: the healthy Pokémon brought beside this one, by species id
)

/** The status in force; older saved calcs only had the attacker's burn flag. */
val Side.effectiveStatus: Status get() = if (status == Status.NONE && burned) Status.BURN else status

/** The stage that [Side.boost] holds while [side] attacks: its move's attack stat, or none for Foul Play, whose boost is the target's Attack. */
internal fun boostStat(data: GameData, side: Side): Stat? = side.moveId?.let(data.movesById::get)?.takeIf { it.id !in TARGET_ATTACK }?.let(::offenseStat)
/** [side]'s stage in [stat], -6..6. An attacker keeps its move's attack stat in [Side.boost], every other stage is in [Side.stages]. */
fun stageOf(data: GameData, side: Side, stat: Stat, attacker: Boolean): Int =
    if (attacker && stat == boostStat(data, side)) side.boost else side.stages[stat] ?: 0
/** [side] with its stage in [stat] set to [value] (kept in -6..6); a stage of 0 is not written. */
fun withStage(data: GameData, side: Side, stat: Stat, value: Int, attacker: Boolean): Side {
    val v = value.coerceIn(-6, 6)
    return if (attacker && stat == boostStat(data, side)) side.copy(boost = v)
    else side.copy(stages = if (v == 0) side.stages - stat else side.stages + (stat to v))
}
/** [side] with another move: the stage of the stat it now attacks with comes to the stepper, and the old one stays with its own stat. */
fun withMove(data: GameData, side: Side, moveId: String): Side {
    val from = boostStat(data, side)
    val next = side.copy(moveId = moveId, hits = null, moveOn = false)
    val to = boostStat(data, next)
    // The first move of a set without one: a stage set by hand before it counts as that move's own.
    if (side.moveId == null && to != null) return next.copy(boost = next.stages[to] ?: side.boost, stages = next.stages - to)
    if (from == to || from == null || to == null) return next
    return withStage(data, next.copy(boost = next.stages[to] ?: 0, stages = next.stages - to), from, side.boost, attacker = false)
}

/** The field A was pinned on in Compare. Its Doubles flag is ignored: the format is app-wide. */
@Serializable
data class PinnedField(val field: Field, val tailwind: Boolean = false, val trickRoom: Boolean = false)

@Serializable
data class CalcInputs(
    val attacker: Side,
    val defender: Side,
    val field: Field = Field(),
    val tailwind: Boolean = false,  // the attacker's side; drives the speed line only
    val trickRoom: Boolean = false, // drives the speed line only
    val compare: Side? = null,      // Compare: the pinned attacker A; the live attacker is B
    val foe2: Side? = null,         // Doubles spread moves: the defender's partner (kept as the last one used)
    val ally: Side? = null,         // Doubles spread moves that hit allies: the attacker's partner
    val compareField: PinnedField? = null, // Compare: the field A was pinned on; null (older saves) = the live field
)

data class SideView(
    val species: Species, val stats: Stats, val itemName: String,
    val ability: Ability, val abilities: List<Ability>, // the ability in use, and the species' own
    // The item picker: the species' own Mega Stones (calcMegaStones), their Megas' types for the stone art, and its top items by rank.
    val stones: List<Item> = emptyList(), val megaTypes: Map<String, List<String>> = emptyMap(), val popular: List<String> = emptyList(),
)
/** [supported]: worked out from the two Pokémon alone. [asks]: the Damage tab works it out once it knows more ([ASKING_MOVES]). */
data class MoveOption(val move: Move, val supported: Boolean, val asks: Boolean = false) {
    /** The Damage tab takes it. Whatever picks moves by itself reads [supported]. */
    val usable: Boolean get() = supported || asks
}
data class ItemOption(val id: String?, val name: String, val minPercent: Double, val maxPercent: Double, val verdict: String, val ko: KoResult? = null)
data class Verdict(val text: String, val kind: VerdictKind)

/** A doubles spread move's hit on the other foe or on the ally. */
data class SpreadLine(val role: String, val species: Species, val range: String, val badge: String, val kind: VerdictKind, val hits: Int? = null)

/**
 * The top real-usage sets for both sides; [source] reads "Smogon, Nov 2026", "Sample" or the live source. [attackerNote] and
 * [defenderNote]: a side that holds its live set says how the ladder's set was read (liveSetNote); null otherwise.
 */
data class MetaSets(
    val source: String, val attacker: Side?, val defender: Side?, val attackerNote: String? = null, val defenderNote: String? = null,
    // A side whose set is the Smogon fallback (its live set not held yet): that source, in place of [source]; null = [source].
    val attackerSource: String? = null, val defenderSource: String? = null,
) {
    fun sourceOf(side: CalcSide): String = (if (side == CalcSide.ATTACKER) attackerSource else defenderSource) ?: source
}

data class CalcUiState(
    val inputs: CalcInputs,
    val attacker: SideView,
    val defender: SideView,
    val move: Move,
    val moves: List<MoveOption>,
    val result: MoveDamage,
    val ko: KoResult?,
    val verdict: Verdict,
    val sentence: String,
    val sitrus: Boolean,
    val itemStrip: List<ItemOption>,
    val items: List<Item>, // what the item picker offers; no item is its clear action
    val roster: List<Species>,
    val attackerRoster: List<Species>,
    val canSwap: Boolean,
    val maxSpTotal: Int,
    val maxSpPerStat: Int,
    val hitRange: HitRange?, // null for one-hit moves; fixed two-hit moves have min == max, so the stepper shows only when min < max
    val hits: Int,
    val speedLine: String,
    val hitsRandom: Boolean = false,      // a 2–5 hit move left on Showdown's odds
    val accuracyLine: String? = null,     // "With 90% accuracy: 63% to 2HKO"
    val applied: String? = null,          // "Applied: Tough Claws ×1.3, Life Orb ×1.3"
    val warning: String? = null,          // an ability Champions does not have
    val attackerToggle: String? = null,   // label of the attacker's ability condition switch, when its ability has one
    val counter: Counter? = null,         // the attacker's count input this move or ability uses
    val allAbilities: List<Ability> = emptyList(), // the ability picker: every ability in the data
    val setterNote: String? = null,       // "Drought sets Sun"
    val spread: List<SpreadLine>? = null, // doubles spread move: foe 2 (and the ally) rows; null otherwise
    val hitsAlly: Boolean = false,        // the spread move hits the user's ally too (Earthquake, Surf, Discharge)
    val oneTarget: Boolean? = null,       // doubles spread move: the "hits one target" switch; null hides it (Singles, one-target moves)
    val attackerSpeed: Int = 0,           // final Speed, Tailwind and Scarf counted
    val metaSpeed: MetaSpeedShare? = null,
    val meta: MetaSets? = null,           // null: no usage data for this format
    val usage: BestUsage? = null,         // this format's usage (live or Smogon), for the source line
    val metaSpeedNote: String? = null,    // how the meta speed list reads each Speed (metaSpeedSetsNote); null without it
    val attackerMovesLast: Boolean = false, // for the mascot: "you'd be KO'd first"
    val noMove: Boolean = false,          // the attacker's set has no attack: [move] and [result] are a stand-in and are not shown
    val moveSwitch: String? = null,       // the label of the move's own condition switch, when it has one
    val moveNote: String? = null,         // what a returned hit gives back, or why there is nothing to give back
    val helpers: List<Species>? = null,   // Beat Up: who helps; null for every other move
    val maxHelpers: Int = 0,
    val nearMiss: String? = null,         // S3: "Near miss: +4 Atk SP → OHKO 16 of 16 · Incineroar: +3 HP SP → survives 16 of 16"
)

/** The move does nothing to this defender: its type, an ability or an item stops it. */
val CalcUiState.immune: Boolean get() = result.effectiveness == 0.0

/** One count input under More conditions: Supreme Overlord and Last Respects count fainted allies, Rage Fist hits taken. */
enum class Counter(val label: String, val max: Int, val min: Int = 0) {
    FAINTED("Fainted allies", 5), TIMES_HIT("Times hit", 6), RAISES("Other stat raises", 30), STOCKPILES("Stockpiles", 3, min = 1);
}

fun itemName(data: GameData, id: String?): String = if (id == null) "No item" else data.itemsById[id]?.name ?: id

/** Whether a player can bring [s] (a Mega through its stone): the rule of [calcRoster] for one Pokémon. */
internal fun canBring(s: Species): Boolean = s.status == "legal" && !s.isBattleOnly

/** Species a player can bring: legal, no battle-only formes (Megas stay, chosen via their stone). */
fun calcRoster(data: GameData): List<Species> =
    data.species.filter(::canBring).sortedWith(compareBy({ it.num }, { it.name }))

fun attackerRoster(data: GameData, roster: List<Species>): List<Species> = roster.filter { defaultMoveId(data, it) != null }

/** Damaging moves the species learns; the ones the calc must ask about (Counter, Spit Up, Beat Up) say so. */
fun moveOptions(data: GameData, species: Species): List<MoveOption> =
    species.learnset.mapNotNull(data.movesById::get)
        .filter { it.category != "Status" }
        .map { MoveOption(it, supported = calcSupports(it), asks = it.id in ASKING_MOVES) }
        .sortedWith(compareBy({ !it.supported }, { it.move.name }))

/**
 * Strongest supported STAB move, preferring the category of the species' higher base attack stat (no preference on a tie); else the
 * strongest supported move. Special moves are picked only when the species has no other supported damaging move: their listed
 * power does not rank them. Null when there is none (Ditto).
 */
fun defaultMoveId(data: GameData, species: Species): String? {
    val b = species.baseStats
    val preferred = if (b.atk > b.spa) "Physical" else if (b.spa > b.atk) "Special" else null
    val (special, plain) = moveOptions(data, species).filter { it.supported }.map { it.move }.partition { it.id in SPECIAL_MOVES }
    return plain.ifEmpty { special }
        .sortedWith(compareBy({ it.type !in species.types }, { preferred != null && it.category != preferred }, { -it.power }, { it.name }))
        .firstOrNull()?.id
}

fun withSpecies(side: Side, species: Species, data: GameData): Side = side.copy(
    speciesId = species.id,
    nature = Nature.SERIOUS, // the old build was tuned for the old species
    sp = Stats.ZERO,
    moveId = defaultMoveId(data, species),
    item = when {
        species.isMega -> species.megaItem
        isCalcItem(data, side.item) -> side.item
        else -> null // leaving a Mega: its stone does not carry over
    },
    boost = 0,
    stages = emptyMap(),
    hits = null,
    intimidate = with(species.abilities) { "intimidate" in listOf(slot0, slot1, hidden) },
    ability = null,
    abilityOn = false,
    shiny = false,
    setMoves = emptyList(),
    moveOn = false,
    helpers = emptyList(),
)

/** The species' abilities, in slot order. */
fun speciesAbilities(species: Species): List<String> = with(species.abilities) { listOfNotNull(slot0, slot1, hidden).distinct() }

/** Default ability: Intimidate, else a weather or terrain setter, else the first one the calc models (Multiscale over Inner Focus), else the first. */
fun defaultAbility(species: Species): String {
    val own = speciesAbilities(species)
    // A weather or terrain setter is why players bring these (Torkoal, Pelipper, Politoed, Rillaboom), even as a hidden ability.
    return own.firstOrNull { it == "intimidate" } ?: own.firstOrNull { it in WEATHER_SETTERS || it in TERRAIN_SETTERS }
        ?: own.firstOrNull { it in MODELLED_ABILITIES } ?: own.first()
}

fun abilityOf(side: Side, species: Species): String = side.ability ?: defaultAbility(species)

/** The switch label for an attacker ability with a condition the calc can't see. */
fun abilityToggle(ability: String): String? = when (ability) {
    "analytic" -> "Analytic: moves after the target"
    "stakeout" -> "Stakeout: target just switched in"
    "flashfire" -> "Flash Fire is active"
    "slowstart" -> "Slow Start is active"
    "unburden" -> "Unburden: item used up"
    else -> null
}

/** The switch label for a move that hits twice as hard when something happened first; null for other moves, and for Round without a partner. */
fun moveSwitch(moveId: String?, doubles: Boolean): String? = when (moveId) {
    "stompingtantrum", "temperflare" -> "Its move failed last turn"
    "lashout" -> "Its stats were lowered this turn"
    "assurance" -> "The target was already hit this turn"
    "avalanche" -> "The target hit it first this turn"
    "round" -> if (doubles) "Its partner used Round first" else null
    "ficklebeam" -> "All out (30% of the time)"
    else -> null
}

/** Beat Up: how many Pokémon can help the user, all the others a player brings. */
fun maxHelpers(doubles: Boolean): Int = if (doubles) 3 else 2

/** The powers of [side]'s Beat Up, the user's first: 5 and a tenth of each one's base Attack. A Mega counts as the form it came from. */
internal fun beatUpPowers(data: GameData, side: Side, doubles: Boolean): List<Int> =
    (listOf(side.speciesId) + side.helpers.take(maxHelpers(doubles))).mapNotNull(data.speciesById::get).map { calcBaseForm(data, it).baseStats.atk / 10 + 5 }

/** The hit [attacker]'s returning move gives back: the HP it took by roll (0 where it did not live), how many turns running it lives it, and [why] there is none. */
internal data class Taken(val rolls: List<Int>, val turns: Int, val why: String? = null)

/**
 * What the defender's own move ([Side.moveId]) does to [attacker] before [move] ([RETURN_MOVES]) answers it. Screens, Friend Guard and
 * Helping Hand on the calc's field belong to the other direction, so this hit gets none of them.
 */
internal fun takenBy(data: GameData, inputs: CalcInputs, attacker: Side, move: Move): Taken {
    fun none(why: String) = Taken(emptyList(), 1, why)
    val foe = inputs.defender
    val foeName = displayName(data.speciesById.getValue(foe.speciesId))
    val me = displayName(data.speciesById.getValue(attacker.speciesId))
    val hit = foe.moveId?.let(data.movesById::get) ?: return none("$foeName has no attack to give back.")
    val change = "Swap the two to change $foeName's move."
    val wanted = when (move.id) { "counter" -> "Physical"; "mirrorcoat" -> "Special"; else -> null }
    if (wanted != null && hit.category != wanted) return none("${move.name} only gives back ${wanted.lowercase()} hits, and ${hit.name} is ${hit.category.lowercase()}. $change")
    if (hit.id in ASKING_MOVES) return none("$foeName's ${hit.name} can't be given back here. $change")
    val guards = (ALLY_ABILITIES + GUARD_ABILITIES).mapTo(HashSet()) { it.first }
    val turned = inputs.copy(
        attacker = asAttacker(data, foe), defender = asDefender(data, attacker), tailwind = false, compare = null, compareField = null, foe2 = null, ally = null,
        field = inputs.field.copy(reflect = false, lightScreen = false, auroraVeil = false, friendGuard = false, helpingHand = false, crit = false, fieldAbilities = inputs.field.fieldAbilities - guards),
    )
    val mine = calcPriority(data, inputs, attacker, move)
    val theirs = calcPriority(data, turned, turned.attacker, hit)
    if (mine > theirs || mine == theirs && !attackerMovesLast(inputs, data, attacker)) return none("$me moves first, so there is no hit to give back yet.")
    val r = damageOf(data, turned)
    if (r.effectiveness == 0.0) return none("$foeName's ${hit.name} does nothing to $me. $change")
    // It gives back the last hit alone, but has to live all of them.
    val total = List(16) { i -> r.hits.sumOf { it.rolls[i] } }
    val hp = r.startHp
    val rolls = r.hits.last().rolls.mapIndexed { i, last -> if (total[i] < hp) last else if (r.holdsOn && r.hits.size == 1) hp - 1 else 0 }
    if (rolls.none { it > 0 }) return none("$me doesn't live $foeName's ${hit.name}, so there is nothing to give back.")
    return Taken(rolls, maxOf(1, (hp - 1) / total.max()))
}

/** "Gives back Flare Blitz: 82–97 HP, times 2. Swap the two to change Incineroar's move." */
private fun givesBack(data: GameData, inputs: CalcInputs, move: Move, t: Taken): String {
    t.why?.let { return it }
    val lived = t.rolls.filter { it > 0 }
    val times = RETURN_MOVES.getValue(move.id).let { if (it == 2.0) "2" else "$it" }
    val foe = displayName(data.speciesById.getValue(inputs.defender.speciesId))
    val dies = t.rolls.size - lived.size
    val risk = if (dies == 0) "" else " In $dies of ${t.rolls.size} rolls ${displayName(data.speciesById.getValue(inputs.attacker.speciesId))} faints first."
    return "Gives back ${data.movesById.getValue(inputs.defender.moveId!!).name}: ${lived.min()}\u2013${lived.max()} HP, times $times.$risk Swap the two to change $foe's move."
}

/** The field both Pokémon see: no ally in Singles, and no weather under Cloud Nine or Air Lock. */
fun battleField(data: GameData, inputs: CalcInputs, attacker: Side = inputs.attacker): Field =
    weatherFor(calcField(inputs), abilityOf(attacker, data.speciesById.getValue(attacker.speciesId)), abilityOf(inputs.defender, data.speciesById.getValue(inputs.defender.speciesId)))

/** [side]'s Speed this turn ([finalSpeed]: Tailwind, weather abilities, Scarf, paralysis...). Tailwind is the attacker's side only. */
fun sideSpeed(data: GameData, inputs: CalcInputs, side: Side, tailwind: Boolean, attacker: Side = inputs.attacker): Int =
    finalSpeed(
        battlerOf(data, side).copy(abilityOn = side.abilityOn, boosts = mapOf(Stat.SPE to speedStage(data, side))), tailwind, battleField(data, inputs, attacker),
    )

/** [side]'s Speed stage: its own, and the Icy Winds it took, as its ability takes them. */
private fun speedStage(data: GameData, side: Side): Int =
    ((side.stages[Stat.SPE] ?: 0) + (if (side.icyWinds > 0) dropBoosts(data, side)[Stat.SPE] ?: 0 else 0)).coerceIn(-6, 6)

/** Whether the attacker acts after the defender this turn: priority, then Speed (Trick Room reverses; a tie counts as last, as Showdown's calc). */
fun attackerMovesLast(inputs: CalcInputs, data: GameData, attacker: Side = inputs.attacker): Boolean {
    val move = attacker.moveId?.let(data.movesById::get) ?: return false
    val priority = calcPriority(data, inputs, attacker, move)
    if (priority != 0) return priority < 0
    val a = sideSpeed(data, inputs, attacker, inputs.tailwind, attacker)
    val d = sideSpeed(data, inputs, inputs.defender, false, attacker)
    return if (inputs.trickRoom) a >= d else a <= d
}

/** [attacker]'s [move] priority on the calc's field: Prankster, Gale Wings at full HP, Triage, Grassy Glide on the ground. */
fun calcPriority(data: GameData, inputs: CalcInputs, attacker: Side, move: Move): Int {
    val b = battlerOf(data, attacker)
    return effectivePriority(move, b.ability, attacker.hpPercent.toDouble(), battleField(data, inputs, attacker).terrain, isGrounded(b, b.ability, b.item))
}

/**
 * After [which]'s ability changes: a weather or terrain setter (Drought, Electric Surge...) sets the field, as on switching in.
 * The defender is the same for both sides of Compare, so its weather or terrain also reaches the field A was pinned on.
 */
fun withSetter(inputs: CalcInputs, data: GameData, which: CalcSide): CalcInputs {
    val side = if (which == CalcSide.ATTACKER) inputs.attacker else inputs.defender
    val ability = abilityOf(side, data.speciesById.getValue(side.speciesId))
    fun set(f: Field) = f.copy(weather = WEATHER_SETTERS[ability] ?: f.weather, terrain = TERRAIN_SETTERS[ability] ?: f.terrain)
    val pinned = inputs.compareField
    return inputs.copy(field = set(inputs.field), compareField = if (which == CalcSide.DEFENDER) pinned?.copy(field = set(pinned.field)) else pinned)
}

/**
 * [which] with ability [id], as the ability picker sets it: its condition switch off, Intimidate on only for Intimidate, and a
 * weather or terrain setter sets the field ([withSetter]). Reverse's Other ways uses the same, so Use matches its row.
 */
fun withAbility(inputs: CalcInputs, data: GameData, which: CalcSide, id: String): CalcInputs {
    fun set(s: Side) = s.copy(ability = id, abilityOn = false, intimidate = id == "intimidate")
    val changed = if (which == CalcSide.ATTACKER) inputs.copy(attacker = set(inputs.attacker)) else inputs.copy(defender = set(inputs.defender))
    return withSetter(changed, data, which)
}

/** "Drought sets Sun": each side's weather or terrain setter, and whether the field still shows what it set. */
fun setterNote(data: GameData, inputs: CalcInputs): String? = listOf(inputs.attacker, inputs.defender).mapNotNull { side ->
    val id = abilityOf(side, data.speciesById.getValue(side.speciesId))
    val name = abilityById(data, id).name
    WEATHER_SETTERS[id]?.let { w -> "$name ${if (inputs.field.weather == w) "sets" else "would set"} ${enumLabel(w)}" }
        ?: TERRAIN_SETTERS[id]?.let { t -> "$name ${if (inputs.field.terrain == t) "sets" else "would set"} ${enumLabel(t)} Terrain" }
}.distinct().takeIf { it.isNotEmpty() }?.joinToString(" · ")

/** True when [item] is the Mega Stone [species] uses (or its Mega uses): Knock Off cannot take it. */
fun isOwnMegaStone(data: GameData, item: String?, species: Species): Boolean =
    item != null && item in data.megaStones && data.species.any { it.megaItem == item && (it.id == species.id || megaTeamForm(data, it) == species.id) }

/** Sets one stat's SP, clamped to 0..[maxPer] and to what the [maxTotal] budget leaves. */
fun withSp(sp: Stats, stat: Stat, value: Int, maxPer: Int, maxTotal: Int): Stats {
    val room = maxTotal - (sp.total - sp[stat])
    val v = value.coerceIn(0, maxOf(0, minOf(maxPer, room)))
    return when (stat) {
        Stat.HP -> sp.copy(hp = v)
        Stat.ATK -> sp.copy(atk = v)
        Stat.DEF -> sp.copy(def = v)
        Stat.SPA -> sp.copy(spa = v)
        Stat.SPD -> sp.copy(spd = v)
        Stat.SPE -> sp.copy(spe = v)
    }
}

private fun physical(move: Move) = move.category == "Physical"

internal fun statsOf(data: GameData, side: Side, species: Species) =
    statsAt50(species.baseStats, side.sp, side.nature, data.rules.maxSpPerStat)

/** The form [species] attacks in: Aegislash turns into its Blade Forme before the hit (Stance Change); itself for every other one. */
fun attackForm(data: GameData, species: Species): Species =
    if (species.id == "aegislash") data.speciesById["aegislashblade"] ?: species else species

/** The parts of a [Battler] both sides share: stats, item, ability, status, HP, weight. Levitate and Air Balloon act in the engine. */
private fun battlerOf(data: GameData, side: Side, speed: Int? = null): Battler {
    val species = data.speciesById.getValue(side.speciesId)
    val stats = statsOf(data, side, species)
    return Battler(
        types = species.types, stats = stats, item = side.item, status = side.effectiveStatus,
        grounded = "Flying" !in species.types, ability = abilityOf(side, species), hpPercent = side.hpPercent.coerceIn(1, 100),
        weightKg = species.weightkg, itemRemovable = !isOwnMegaStone(data, side.item, species), speciesId = species.id,
        // A Mega Stone held by its own species cannot be Flung (Showdown: Fling fails).
        flingPower = side.item?.takeUnless { isOwnMegaStone(data, it, species) }?.let { data.itemsById[it]?.fling } ?: 0, speed = speed ?: stats.spe,
        allyAbility = side.allyAbility,
    )
}

/**
 * The stepper boosts the move's attack stat; the defender's Intimidate adds its stages on top, as the attacker's ability takes
 * them (Atk -1; see [intimidateBoosts]), and so do the drops [side] already took ([dropBoosts]). Body Press and Foul Play ignore it.
 */
fun attackerBattler(
    data: GameData, side: Side, move: Move, opponentIntimidate: Boolean, speed: Int? = null, movesLast: Boolean = false,
): Battler {
    val boosts = HashMap(if (move.id in TARGET_ATTACK) side.stages else side.stages - offenseStat(move))
    // The stepper is the stage of the stat the move attacks with (Def for Body Press); Foul Play's is the target's (see damageOf).
    if (side.boost != 0 && move.id !in TARGET_ATTACK && (!side.atkOnly || offenseStat(move) == Stat.ATK)) boosts[offenseStat(move)] = side.boost
    // The tracker's drops already taken count like the defender's Intimidate, each through the attacker's ability.
    dropBoosts(data, side, if (opponentIntimidate) 1 else 0).forEach { (stat, n) -> boosts.merge(stat, n, Int::plus) }
    val own = data.speciesById.getValue(side.speciesId)
    return battlerOf(data, side, speed).copy(
        stats = statsOf(data, side, attackForm(data, own)),
        boosts = boosts.mapValues { it.value.coerceIn(-6, 6) }, abilityOn = side.abilityOn, alliesFainted = side.fainted,
        timesHit = side.timesHit, otherRaises = side.otherRaises, movesLast = movesLast, moveOn = side.moveOn, stockpiles = side.stockpiles,
    )
}

fun defenderBattler(data: GameData, side: Side, speed: Int? = null): Battler = battlerOf(data, side, speed).copy(boosts = side.stages)

/**
 * The stages [side]'s drops leave on it, each through its ability ([statDropBoosts]): [Side.intimidated] plus [moreIntimidate]
 * Intimidate drops, [Side.snarled] Snarl drops, [Side.icyWinds] and [Side.partingShots]. Not yet clamped to -6..6.
 */
fun dropBoosts(data: GameData, side: Side, moreIntimidate: Int = 0): Map<Stat, Int> {
    val ability = abilityOf(side, data.speciesById.getValue(side.speciesId))
    val out = HashMap<Stat, Int>()
    repeat(moreIntimidate + side.intimidated.coerceAtLeast(0)) { statDropBoosts(StatDrop.INTIMIDATE, ability).forEach { (stat, n) -> out.merge(stat, n, Int::plus) } }
    repeat(side.snarled.coerceAtLeast(0)) { statDropBoosts(StatDrop.SNARL, ability).forEach { (stat, n) -> out.merge(stat, n, Int::plus) } }
    repeat(side.icyWinds.coerceAtLeast(0)) { statDropBoosts(StatDrop.ICY_WIND, ability).forEach { (stat, n) -> out.merge(stat, n, Int::plus) } }
    repeat(side.partingShots.coerceAtLeast(0)) { statDropBoosts(StatDrop.PARTING_SHOT, ability).forEach { (stat, n) -> out.merge(stat, n, Int::plus) } }
    return out
}

/** The Applied line's Intimidate entry for an attacker with [ability] using [move]: "Intimidate Atk −1", "Defiant Atk +1 (Intimidate)". */
fun intimidateEffect(ability: String, move: Move): Effect = when (ability) {
    "defiant", "contrary", "guarddog" -> Effect(ability, "Atk +1 (Intimidate)")
    "simple" -> Effect("intimidate", "Atk −2 (Simple)")
    "competitive" -> if (offenseStat(move) == Stat.SPA) Effect(ability, "SpA +2 (Intimidate)") else Effect("intimidate", "Atk −1")
    else -> Effect("intimidate", "Atk −1")
}

/** The defender's Intimidate counts only while Intimidate is its ability. */
fun intimidates(data: GameData, side: Side): Boolean = side.intimidate && abilityOf(side, data.speciesById.getValue(side.speciesId)) == "intimidate"

/** No ally in Singles: Helping Hand and Friend Guard are off there. */
fun calcField(inputs: CalcInputs): Field =
    if (inputs.field.doubles) inputs.field else inputs.field.copy(helpingHand = false, friendGuard = false, fieldAbilities = emptySet())

/**
 * "Hits one target": the other target fainted, protects or is immune, so a Doubles spread move does full damage (no ×0.75).
 * It is [Field.spreadHitsMultiple] turned around, so saves from before the switch (no key) still read as "hits both".
 */
fun withOneTarget(field: Field, on: Boolean): Field = field.copy(spreadHitsMultiple = !on)

fun withOneTarget(inputs: CalcInputs, on: Boolean): CalcInputs = inputs.copy(field = withOneTarget(inputs.field, on))

/**
 * [attacker]'s move into the live defender, exactly as the result card shows it (one path for the card, the item strip, compare,
 * reverse calc and counters). [attacker] defaults to the live one. Foul Play's stepper is the target's Attack stage.
 */
fun damageOf(
    data: GameData, inputs: CalcInputs, attacker: Side = inputs.attacker,
    intimidated: Boolean = intimidates(data, inputs.defender), // spread rows pass the main defender's Intimidate: it lowers Atk for every target
    defenderBoosts: Map<Stat, Int> = emptyMap(), // Reverse calc's setup rows: stages on top of the defender's own
): MoveDamage {
    val move = data.movesById.getValue(requireNotNull(attacker.moveId) { "the attacker always has a move" })
    val d = inputs.defender
    var defender = defenderBattler(data, d, sideSpeed(data, inputs, d, false, attacker))
    if (move.id in TARGET_ATTACK && attacker.boost != 0 && !attacker.atkOnly) defender = defender.copy(boosts = defender.boosts + (Stat.ATK to attacker.boost.coerceIn(-6, 6)))
    if (defenderBoosts.isNotEmpty()) defender = defender.copy(boosts = defender.boosts + defenderBoosts.mapValues { (stat, n) -> (n + (defender.boosts[stat] ?: 0)).coerceIn(-6, 6) })
    val plain = attackerBattler(
        data, attacker, move, intimidated, sideSpeed(data, inputs, attacker, inputs.tailwind, attacker), attackerMovesLast(inputs, data, attacker),
    )
    val atk = when (move.id) {
        "beatup" -> plain.copy(beatUp = beatUpPowers(data, attacker, inputs.field.doubles))
        in RETURN_MOVES -> takenBy(data, inputs, attacker, move).let { plain.copy(taken = it.rolls, returns = it.turns) }
        "round" -> plain.copy(moveOn = attacker.moveOn && inputs.field.doubles)
        else -> plain
    }
    return calcMoveDamage(atk, defender, move, calcField(inputs), data.typeChart, attacker.hits)
}

/** KO chance of one use of [damage], looking [maxUses] uses ahead. */
fun koOf(damage: MoveDamage, sitrus: Boolean, maxUses: Int = MAX_HITS): KoResult? =
    if (damage.effectiveness == 0.0) null else koResultOf(damage.koByUse(maxUses, sitrus)) // a blocked move never KOs

/** "With 90% accuracy: 63% to 2HKO": the verdict's KO chance once misses count. Null when the move can't miss or nothing KOs. */
fun accuracyLine(damage: MoveDamage, ko: KoResult?, sitrus: Boolean): String? {
    val acc = damage.accuracy?.takeIf { it < 100 } ?: return null
    if (ko == null || damage.effectiveness == 0.0) return null
    val chance = damage.koByUse(ko.hits, sitrus, accuracy = true)[ko.hits - 1]
    val n = if (ko.hits == 1) "OHKO" else "${ko.hits}HKO"
    val each = if (damage.multiAccuracy) " each hit" else ""
    return "With $acc% accuracy$each: ${pct(chance)} to $n"
}

/** Weather and terrain effects read "Sun: Fire ×1.5". */
private val FIELD_NAMES = mapOf(
    "sun" to "Sun", "rain" to "Rain", "sand" to "Sand", "snow" to "Snow", "electricterrain" to "Electric Terrain",
    "grassyterrain" to "Grassy Terrain", "psychicterrain" to "Psychic Terrain", "mistyterrain" to "Misty Terrain",
)

/**
 * "Applied: Sun: Fire ×1.5, Tough Claws ×1.3, Life Orb ×1.3" from the effects that changed the result, by their names in the data.
 * [intimidate]: the defender's Intimidate entry, when it changed the rolls (see [intimidateEffect]).
 */
fun appliedLine(data: GameData, damage: MoveDamage, intimidate: Effect? = null, stance: Boolean = false): String? {
    val effects = listOfNotNull(Effect("stancechange", "(Blade Forme stats)").takeIf { stance }, intimidate) + damage.effects
    val parts = effects.map { e ->
        FIELD_NAMES[e.id]?.let { return@map "$it: ${e.note}" }
        val name = data.abilitiesById[e.id]?.name ?: data.itemsById[e.id]?.name ?: data.movesById[e.id]?.name ?: e.id.replaceFirstChar { it.uppercase() }
        "$name ${e.note}"
    }.distinct()
    return if (parts.isEmpty()) null else parts.joinToString(", ", prefix = "Applied: ")
}

/** Why the move does nothing, when an ability, item or missing item (not the type) stops it. */
fun blockedReason(data: GameData, damage: MoveDamage): String? {
    val by = damage.hits.first().blockedBy ?: return null
    allyBlocker(by)?.let { return "${data.abilitiesById[it]?.name ?: it} (ally)" }
    return when (by) {
        "fails" -> "fails"
        PSYCHIC_TERRAIN_BLOCK -> "Psychic Terrain"
        else -> data.abilitiesById[by]?.name ?: data.itemsById[by]?.name ?: by
    }
}

fun verdictOf(ko: KoResult?, immune: Boolean): Verdict = when {
    immune -> Verdict("No effect", VerdictKind.SURVIVES)
    ko == null -> Verdict("Survives $MAX_HITS+ hits", VerdictKind.SURVIVES)
    else -> Verdict(verdict(ko), verdictKind(ko))
}

/** Item-strip form: "7.8% to 2HKO". */
fun shortVerdict(ko: KoResult?, immune: Boolean): String = verdictOf(ko, immune).text.replace(" chance to ", " to ")

private val WORDS = listOf("zero", "one", "two", "three", "four", "five")

private fun pct(chance: Double) = String.format(Locale.ROOT, "%.1f%%", (chance * 100).coerceIn(0.1, 99.9))

/**
 * The plain-English line under the HP bar. [blocked]: what stops the move ("Levitate"; "fails" when the move itself fails).
 * [priorityBlocked]: [blocked] stops it for its priority ("Armor Tail (ally)", "Psychic Terrain").
 */
fun koSentence(defender: String, move: String, ko: KoResult?, immune: Boolean, sitrus: Boolean, blocked: String? = null, priorityBlocked: Boolean = false, uses: Boolean = false): String {
    val berry = if (sitrus) ", counting Sitrus Berry" else ""
    if (blocked == "fails") return "$move fails here."
    if (priorityBlocked && blocked != null) return "$move is blocked by $blocked: it can't hit $defender first."
    if (immune && blocked != null) return "$blocked makes $defender immune to $move."
    if (immune) return "$defender is immune to $move."
    val unit = if (uses) "use" else "hit" // a move that hits more than once: the count is of uses
    if (ko == null) return "$defender survives ${WORDS[MAX_HITS]} ${unit}s$berry."
    if (ko.hits == 1) {
        if (uses) return if (ko.chance >= 1.0) "One use always KOs $defender." else "One use KOs $defender ${pct(ko.chance)} of the time."
        return if (ko.chance >= 1.0) "One hit always KOs $defender." else "One hit KOs $defender ${pct(ko.chance)} of the time."
    }
    val before = ko.hits - 1
    val survives = "$defender always survives ${WORDS[before]} $unit${if (before > 1) "s" else ""}."
    val n = WORDS[ko.hits].replaceFirstChar { it.uppercase() }
    return if (ko.chance >= 1.0) "$survives $n ${unit}s always KO$berry." else "$survives $n ${unit}s KO ${pct(ko.chance)} of the time$berry."
}

/** "Three hits of 17–21 HP each.": what one use of a move with a known number of equal hits does; null for any other move. */
fun hitsSentence(r: MoveDamage): String? {
    val n = r.hits.size
    if (n < 2 || !r.sameHits || r.counts.size > 1) return null
    return "${(if (n < WORDS.size) WORDS[n] else "$n").replaceFirstChar { it.uppercase() }} hits of ${r.rolls.min()}–${r.rolls.max()} HP each."
}

/**
 * Who moves first, for the result card (spec ruling 12), kept to one short line beside the Speed icon. Tailwind is the
 * attacker's side and exactly x2, as Stat tiers' effectiveSpeed; Trick Room reverses; a priority move always goes first; the
 * defender's move is taken as priority 0.
 */
fun speedLine(attacker: String, attackerSpe: Int, defender: String, defenderSpe: Int, priority: Int, tailwind: Boolean, trickRoom: Boolean): String {
    if (priority > 0) return "$attacker first · priority"
    if (priority < 0) return "$attacker last · negative priority"
    val a = if (tailwind) attackerSpe * 2 else attackerSpe
    val room = if (trickRoom) " · Trick Room" else ""
    return when {
        a == defenderSpe -> "Speed tie at $a$room"
        (a > defenderSpe) != trickRoom -> "$attacker first · $a vs $defenderSpe$room"
        else -> "$defender first · $defenderSpe vs $a$room"
    }
}

/** Handoff §4 acceptance example: Adamant Garchomp (Life Orb) Earthquake into Intimidate Impish Incineroar (Sitrus). */
fun defaultInputs(data: GameData): CalcInputs {
    // Data can change over the air: if an example id is gone, fall back to the first roster entries.
    val roster = calcRoster(data)
    val attacker = data.speciesById["garchomp"]?.takeIf { defaultMoveId(data, it) != null } ?: attackerRoster(data, roster).first()
    val defender = data.speciesById["incineroar"] ?: roster.first()
    val moveId = "earthquake".takeIf { it in data.movesById && it in attacker.learnset } ?: defaultMoveId(data, attacker)
    return CalcInputs(
        attacker = Side(attacker.id, Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "lifeorb", moveId),
        defender = withSpecies(Side(defender.id, Nature.IMPISH, Stats(32, 0, 32, 0, 0, 0), "sitrusberry", null), defender, data).copy(nature = Nature.IMPISH, sp = Stats(32, 0, 32, 0, 0, 0), item = "sitrusberry"), // withSpecies resets build; the starting setup keeps it
    )
}

/** Compare is closed: its pinned attacker was set up against the old defender. */
fun swapSides(inputs: CalcInputs, data: GameData): CalcInputs = if (inputs.defender.moveId == null) inputs
    else inputs.copy(attacker = asAttacker(data, inputs.defender), defender = asDefender(data, inputs.attacker), compare = null, compareField = null, foe2 = inputs.ally, ally = inputs.foe2)

/** A swap keeps every stage with its stat: the new attacker's stepper takes its attack stat's stage, the new defender's goes back to its stages. */
internal fun asAttacker(data: GameData, side: Side): Side =
    boostStat(data, side)?.let { stat -> side.copy(boost = side.stages[stat] ?: side.boost, stages = side.stages - stat) } ?: side
internal fun asDefender(data: GameData, side: Side): Side =
    boostStat(data, side)?.takeIf { side.boost != 0 }?.let { stat -> side.copy(boost = 0, stages = side.stages + (stat to side.boost)) } ?: side

/** [side] with no status the game blocks for its types and ability (a Fire type can't stay burned). */
fun withLegalStatus(side: Side, data: GameData): Side {
    val species = data.speciesById[side.speciesId] ?: return side
    return if (StatusRules.allowed(side.effectiveStatus, species.types, abilityOf(side, species))) side else side.copy(status = Status.NONE, burned = false)
}

/** Every side of [inputs] through [withLegalStatus]. */
fun withLegalStatuses(inputs: CalcInputs, data: GameData): CalcInputs = inputs.copy(
    attacker = withLegalStatus(inputs.attacker, data), defender = withLegalStatus(inputs.defender, data),
    compare = inputs.compare?.let { withLegalStatus(it, data) }, foe2 = inputs.foe2?.let { withLegalStatus(it, data) }, ally = inputs.ally?.let { withLegalStatus(it, data) },
)

/** Each of [species]' own Mega Stones to its Mega's types (the stone art's colours). */
private fun stoneTypes(data: GameData, species: Species): Map<String, List<String>> = calcMegas(data, species).associate { it.megaItem!! to it.types }

private fun stripItems(physical: Boolean): List<String?> =
    listOf(null, "lifeorb", if (physical) "choiceband" else "choicespecs", "expertbelt")

/** Everything the screen shows, from the inputs alone. The view model passes cached rosters. */
fun buildState(
    inputs: CalcInputs,
    data: GameData,
    roster: List<Species> = calcRoster(data),
    attackers: List<Species> = attackerRoster(data, roster),
    usage: BestUsagePair? = null,
): CalcUiState {
    // No attack chosen (a team set of status moves): the screen is built on the species' own first choice, and shows none of its numbers.
    if (inputs.attacker.moveId == null) {
        val stand = data.speciesById.getValue(inputs.attacker.speciesId).let { defaultMoveId(data, it) } ?: data.moves.first { calcSupports(it) }.id
        return buildState(inputs.copy(attacker = inputs.attacker.copy(moveId = stand)), data, roster, attackers, usage).copy(inputs = inputs, noMove = true)
    }
    val a = inputs.attacker
    val d = inputs.defender
    val aSpecies = data.speciesById.getValue(a.speciesId)
    val dSpecies = data.speciesById.getValue(d.speciesId)
    val raw = data.movesById.getValue(requireNotNull(a.moveId) { "the attacker always has a move" })
    val defender = defenderBattler(data, d)
    val sitrus = d.item == "sitrusberry"
    val aAbility = abilityOf(a, aSpecies)
    val dAbility = abilityOf(d, dSpecies)
    fun run(item: String?): Pair<MoveDamage, KoResult?> {
        val r = damageOf(data, inputs, a.copy(item = item))
        return r to koOf(r, sitrus)
    }
    val (result, ko) = run(a.item)
    val immune = result.effectiveness == 0.0
    // Item swaps (owner, 0.43): the usual items, plus its own Mega Stones (the Mega's hit). On a Mega the other items are its base
    // form's hits, as picking one makes it (withItem). A row whose form lacks this move, or can't attack in the calc, is left out.
    val strip = (stripItems(physical(raw)) + calcMegaStones(data, aSpecies).map { it.id }).distinct().mapNotNull { id ->
        val side = withItem(data, a, id)?.takeIf { it.moveId == a.moveId && (it.speciesId == a.speciesId || data.speciesById[it.speciesId] in attackers) }
            ?: return@mapNotNull null
        val r = damageOf(data, inputs, side)
        val k = koOf(r, sitrus)
        ItemOption(id, itemName(data, id), r.minPercent, r.maxPercent, shortVerdict(k, immune), k)
    }
    // Display only (Weather Ball in Rain reads "Water · 100 BP"); the engine always gets the data move.
    val move = resolveMove(raw, attackerBattler(data, a, raw, intimidates(data, d)), defender, battleField(data, inputs))
    // Intimidate is a stat stage, not an engine effect: it is listed when it changed the rolls (a blocking ability leaves them alone).
    val intimidated = intimidateEffect(aAbility, raw).takeIf {
        intimidates(data, d) && damageOf(data, inputs.copy(defender = d.copy(intimidate = false))).hits.map { it.rolls } != result.hits.map { it.rolls }
    }
    val doubles = inputs.field.doubles
    val spreadMove = doubles && raw.target in SPREAD_TARGETS
    val hitsAlly = spreadMove && raw.target == "allAdjacent"
    val oneTarget = spreadMove && !inputs.field.spreadHitsMultiple
    fun spreadLine(role: String, side: Side, against: CalcInputs): SpreadLine? {
        val species = data.speciesById[side.speciesId] ?: return null // a partner a data update removed: no row, no crash
        val r = damageOf(data, against, intimidated = intimidates(data, d))
        val k = koOf(r, side.item == "sitrusberry")
        return SpreadLine(role, species, formatRange(r.minPercent, r.maxPercent), badgeText(k), verdictOf(k, r.effectiveness == 0.0).kind, k?.hits)
    }
    // The main defender's Intimidate lowers the attacker's Atk for every target (a partner's own flag is off: one Intimidate
    // is modelled). The ally sits on the user's side, so the foes' screens and Friend Guard don't cover it.
    // Hits one target: only the defender is hit, so there are no partner rows (the partners stay saved for when it goes off).
    val spread = if (!spreadMove) null else if (oneTarget) emptyList() else listOfNotNull(
        inputs.foe2?.let { spreadLine("Foe 2", it, inputs.copy(defender = it.copy(intimidate = false))) },
        inputs.ally?.takeIf { hitsAlly }?.let {
            spreadLine("Ally", it, inputs.copy(defender = it.copy(intimidate = false), field = inputs.field.copy(reflect = false, lightScreen = false, auroraVeil = false, friendGuard = false)))
        },
    )
    val aSpeed = sideSpeed(data, inputs, a, inputs.tailwind)
    val notLegal = listOf(a to aSpecies, d to dSpecies).filter { (side, sp) -> side.ability != null && side.ability !in speciesAbilities(sp) && side.ability !in data.notInChampionsAbilities }
        .map { (side, sp) -> "${abilityById(data, side.ability!!).name}: not legal on ${displayName(sp)}" }
    val best = usage?.of(doubles)
    val format = best?.format
    val metaSpeed = MetaMemo.speed(aSpeed, data, format)
    return CalcUiState(
        inputs = inputs,
        attacker = SideView(
            aSpecies, statsOf(data, a, attackForm(data, aSpecies)), itemName(data, a.item), abilityById(data, aAbility), speciesAbilities(aSpecies).map { abilityById(data, it) },
            calcMegaStones(data, aSpecies), stoneTypes(data, aSpecies), popularItems(data, format, aSpecies),
        ),
        defender = SideView(
            dSpecies, defender.stats, itemName(data, d.item), abilityById(data, dAbility), speciesAbilities(dSpecies).map { abilityById(data, it) },
            calcMegaStones(data, dSpecies), stoneTypes(data, dSpecies), popularItems(data, format, dSpecies),
        ),
        move = move,
        moves = moveOptions(data, aSpecies),
        result = result,
        ko = ko,
        // It can't live that hit for ever, so there is no count of hits to name.
        verdict = if (!immune && ko == null && result.uses < MAX_HITS) Verdict("No KO", VerdictKind.SURVIVES) else verdictOf(ko, immune),
        sentence = listOfNotNull(
            hitsSentence(result).takeIf { !immune },
            if (!immune && ko == null && result.uses < MAX_HITS) "${displayName(dSpecies)} survives it."
            else koSentence(displayName(dSpecies), move.name, ko, immune, sitrus, blockedReason(data, result), isPriorityBlock(result.hits.first().blockedBy), uses = result.hits.size > 1),
        ).joinToString(" "),
        sitrus = sitrus,
        itemStrip = strip,
        items = calcItems(data),
        roster = roster,
        attackerRoster = attackers,
        canSwap = d.moveId != null,
        maxSpTotal = data.rules.maxSpTotal,
        maxSpPerStat = data.rules.maxSpPerStat,
        hitRange = MULTI_HIT[raw.id],
        hits = result.hits.size,
        speedLine = speedLine(
            // Tailwind is already in the attacker's Speed.
            displayName(aSpecies), aSpeed, displayName(dSpecies), sideSpeed(data, inputs, d, false),
            calcPriority(data, inputs, a, raw), false, inputs.trickRoom,
        ),
        hitsRandom = a.hits == null && result.counts.size > 1 && raw.id !in MULTI_ACCURACY,
        accuracyLine = accuracyLine(result, ko, sitrus),
        applied = appliedLine(data, result, intimidated, stance = attackForm(data, aSpecies) !== aSpecies),
        warning = (listOfNotNull(
            listOf(aAbility, dAbility).distinct().filter { it in data.notInChampionsAbilities }
                .takeIf { it.isNotEmpty() }?.joinToString(" and ") { abilityById(data, it).name }?.let { "$it: not in Champions yet" },
        ) + notLegal).takeIf { it.isNotEmpty() }?.joinToString("\n"),
        attackerToggle = abilityToggle(aAbility),
        counter = counterFor(raw.id, aAbility),
        allAbilities = data.abilities,
        setterNote = setterNote(data, inputs),
        spread = spread,
        hitsAlly = hitsAlly,
        oneTarget = oneTarget.takeIf { spreadMove },
        attackerSpeed = aSpeed,
        metaSpeed = metaSpeed,
        metaSpeedNote = metaSpeed?.let { MetaMemo.note(data, best, it) },
        meta = format?.let {
            // Live first; a Pokémon whose live set is not held yet takes its Smogon set, labelled as such (data policy).
            val ma = sourcedMetaSet(data, best, a)
            val md = sourcedMetaSet(data, best, d)
            fun note(s: SourcedSet?, side: Side) = s?.takeIf { it.side == side }?.let { if (it.from === best) liveSetNote(data, best, side.speciesId) else fallbackSetNote(it.from) }
            fun source(s: SourcedSet?) = s?.from?.takeIf { it !== best }?.let(::metaSourceText)
            MetaSets(
                metaSourceText(best), ma?.side, md?.side, attackerNote = note(ma, a), defenderNote = note(md, d),
                attackerSource = source(ma), defenderSource = source(md),
            )
        },
        usage = best,
        attackerMovesLast = attackerMovesLast(inputs, data),
        // Stat Points in its attack do nothing for a hit it gives back.
        nearMiss = if (raw.id in RETURN_MOVES) null else calcNearMiss(data, inputs, ko, immune, displayName(dSpecies)),
        moveSwitch = moveSwitch(raw.id, doubles),
        moveNote = if (raw.id in RETURN_MOVES) givesBack(data, inputs, raw, takenBy(data, inputs, a, raw)) else null,
        helpers = if (raw.id == "beatup") a.helpers.take(maxHelpers(doubles)).mapNotNull(data.speciesById::get) else null,
        maxHelpers = maxHelpers(doubles),
    )
}

/**
 * S3 on the result card: when the verdict is a partial KO (some rolls short), the smallest change for each side, one line: the
 * attacker's to make it sure ([nearMissKo]) and the defender's to live it every time ([nearMissSurvive]). Null otherwise.
 */
internal fun calcNearMiss(data: GameData, inputs: CalcInputs, ko: KoResult?, immune: Boolean, defender: String): String? {
    if (immune || ko == null || ko.chance >= app.pokihelp.core.domain.damage.SURE_KO || ko.chance <= 0.0) return null
    val parts = listOfNotNull(
        runCatching { nearMissKo(data, inputs, ko.hits) }.getOrNull(),
        runCatching { nearMissSurvive(data, inputs, ko.hits) }.getOrNull()?.let { "$defender: $it" },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ", prefix = "Near miss: ")
}

fun abilityById(data: GameData, id: String): Ability = data.abilitiesById[id] ?: Ability(id, id.replaceFirstChar { it.uppercase() }, "")

/** The count input this move or ability uses, or null. */
fun counterFor(moveId: String?, ability: String): Counter? = when {
    moveId == "ragefist" -> Counter.TIMES_HIT
    moveId == "storedpower" || moveId == "powertrip" -> Counter.RAISES
    moveId == "spitup" -> Counter.STOCKPILES
    moveId == "lastrespects" || ability == "supremeoverlord" -> Counter.FAINTED
    else -> null
}

/** What the count input under More conditions reads for [counter]. */
fun counterValue(side: Side, counter: Counter): Int = when (counter) {
    Counter.FAINTED -> side.fainted
    Counter.TIMES_HIT -> side.timesHit
    Counter.RAISES -> side.otherRaises
    Counter.STOCKPILES -> side.stockpiles
}

fun withCounter(side: Side, counter: Counter, value: Int): Side {
    val v = value.coerceIn(counter.min, counter.max)
    return when (counter) {
        Counter.FAINTED -> side.copy(fainted = v)
        Counter.TIMES_HIT -> side.copy(timesHit = v)
        Counter.RAISES -> side.copy(otherRaises = v)
        Counter.STOCKPILES -> side.copy(stockpiles = v)
    }
}

/** buildState runs on every slider tick: the outspeed share (50 spreads parsed) is kept for the last Speed, format and files. */
private object MetaMemo {
    private var filled = false
    private var kSpeed = 0
    private var kData: GameData? = null
    private var kFormat: UsageFormat? = null
    private var value: MetaSpeedShare? = null

    @Synchronized fun speed(speed: Int, data: GameData, format: UsageFormat?): MetaSpeedShare? {
        if (!filled || speed != kSpeed || data !== kData || format !== kFormat) {
            value = MetaSpeed.outspeedShare(speed, data, format)
            filled = true; kSpeed = speed; kData = data; kFormat = format
        }
        return value
    }

    // The note reads who is in the top list, not the Speed: kept for the last format and files.
    private var nData: GameData? = null
    private var nUsage: BestUsage? = null
    private var note: String? = null

    @Synchronized fun note(data: GameData, best: BestUsage?, m: MetaSpeedShare): String {
        if (note == null || data !== nData || best?.format !== nUsage?.format || best?.updated != nUsage?.updated) {
            note = metaSpeedSetsNote(data, best, m)
            nData = data; nUsage = best
        }
        return note!!
    }
}
