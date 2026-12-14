package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.calcDamage
import app.pokihelp.core.domain.damage.koChance
import app.pokihelp.core.domain.damage.verdict
import app.pokihelp.core.domain.damage.verdictKind
import app.pokihelp.core.domain.statsAt50
import kotlinx.serialization.Serializable
import java.util.Locale

/** shortcut: champions.json has no item effects, so the calc offers only the items the engine models; add ids here as the engine learns them. */
val CALC_ITEMS: List<String?> = listOf(null, "lifeorb", "expertbelt", "choiceband", "choicespecs", "sitrusberry")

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
)

@Serializable
data class CalcInputs(
    val attacker: Side,
    val defender: Side,
    val field: Field = Field(),
    val tailwind: Boolean = false, // shortcut: the engine has no Speed step, so Tailwind is shown but inert; wire it in with Speed tiers
)

data class SideView(val species: Species, val stats: Stats, val itemName: String)
data class MoveOption(val move: Move, val supported: Boolean)
data class ItemChoice(val id: String?, val name: String)
data class ItemOption(val id: String?, val name: String, val minPercent: Double, val maxPercent: Double, val verdict: String)
data class Verdict(val text: String, val kind: VerdictKind)

data class CalcUiState(
    val inputs: CalcInputs,
    val attacker: SideView,
    val defender: SideView,
    val move: Move,
    val moves: List<MoveOption>,
    val result: DamageResult,
    val ko: KoResult?,
    val verdict: Verdict,
    val sentence: String,
    val sitrus: Boolean,
    val itemStrip: List<ItemOption>,
    val items: List<ItemChoice>,
    val roster: List<Species>,
    val attackerRoster: List<Species>,
    val canSwap: Boolean,
    val maxSpTotal: Int,
)

fun itemName(data: GameData, id: String?): String = if (id == null) "No item" else data.itemsById[id]?.name ?: id

/** Species a player can bring: legal, no battle-only formes (Megas stay, chosen via their stone). */
fun calcRoster(data: GameData): List<Species> =
    data.species.filter { it.status == "legal" && !it.isBattleOnly }.sortedWith(compareBy({ it.num }, { it.name }))

fun attackerRoster(data: GameData, roster: List<Species>): List<Species> = roster.filter { defaultMoveId(data, it) != null }

/** Moves with special damage rules the engine models as one plain hit; listed but unsupported. champions.json has no multihit marker, so ids are listed by hand. */
private val FORMULA_MOVES = setOf(
    "scaleshot", "bulletseed", "rockblast", "iciclespear", "dualwingbeat", "tripleaxel", "doublehit", "dragondarts",
    "populationbomb", "watershuriken", "pinmissile", "bonerush", "twinbeam", // multi-hit
    "bodypress", "foulplay", "psyshock", "psystrike", "secretsword", // other stat
    "facade",
    "weatherball", "expandingforce", "risingvoltage", "terrainpulse", // weather and terrain
)

/** Damaging moves the species learns. basePower-0 and [FORMULA_MOVES] are listed but unsupported. */
fun moveOptions(data: GameData, species: Species): List<MoveOption> =
    species.learnset.mapNotNull(data.movesById::get)
        .filter { it.category != "Status" }
        .map { MoveOption(it, supported = it.power > 0 && it.id !in FORMULA_MOVES) }
        .sortedWith(compareBy({ !it.supported }, { it.move.name }))

/** Strongest supported STAB move, preferring the category of the species' higher base attack stat (no preference on a tie); else the strongest supported move. Null when there is none (Ditto). */
fun defaultMoveId(data: GameData, species: Species): String? {
    val b = species.baseStats
    val preferred = if (b.atk > b.spa) "Physical" else if (b.spa > b.atk) "Special" else null
    return moveOptions(data, species).filter { it.supported }.map { it.move }
        .sortedWith(compareBy({ it.type !in species.types }, { preferred != null && it.category != preferred }, { -it.power }, { it.name }))
        .firstOrNull()?.id
}

fun withSpecies(side: Side, species: Species, data: GameData): Side = side.copy(
    speciesId = species.id,
    nature = Nature.HARDY, // the old build was tuned for the old species
    sp = Stats.ZERO,
    moveId = defaultMoveId(data, species),
    item = when {
        species.isMega -> species.megaItem
        side.item in CALC_ITEMS -> side.item
        else -> null // leaving a Mega: its stone does not carry over
    },
    boost = 0,
    intimidate = with(species.abilities) { "intimidate" in listOf(slot0, slot1, hidden) },
)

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

private fun statsOf(data: GameData, side: Side, species: Species) =
    statsAt50(species.baseStats, side.sp, side.nature, data.rules.maxSpPerStat)

/** The stepper boosts the move's attack stat; the defender's Intimidate adds Atk -1 on top. */
fun attackerBattler(data: GameData, side: Side, move: Move, opponentIntimidate: Boolean): Battler {
    val species = data.speciesById.getValue(side.speciesId)
    val boosts = HashMap<Stat, Int>()
    if (side.boost != 0) boosts[if (physical(move)) Stat.ATK else Stat.SPA] = side.boost
    if (opponentIntimidate) boosts.merge(Stat.ATK, -1, Int::plus)
    return Battler(
        types = species.types,
        stats = statsOf(data, side, species),
        boosts = boosts.mapValues { it.value.coerceIn(-6, 6) },
        item = side.item,
        burned = side.burned,
        grounded = "Flying" !in species.types, // Levitate and Air Balloon are not modelled
    )
}

fun defenderBattler(data: GameData, side: Side): Battler {
    val species = data.speciesById.getValue(side.speciesId)
    return Battler(
        types = species.types,
        stats = statsOf(data, side, species),
        item = side.item,
        burned = side.burned,
        grounded = "Flying" !in species.types,
    )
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

/** The plain-English line under the HP bar. */
fun koSentence(defender: String, move: String, ko: KoResult?, immune: Boolean, sitrus: Boolean): String {
    val berry = if (sitrus) ", counting Sitrus Berry" else ""
    if (immune) return "$defender is immune to $move."
    if (ko == null) return "$defender survives ${WORDS[MAX_HITS]} hits$berry."
    if (ko.hits == 1) {
        return if (ko.chance >= 1.0) "One hit always KOs $defender." else "One hit KOs $defender ${pct(ko.chance)} of the time."
    }
    val before = ko.hits - 1
    val survives = "$defender always survives ${WORDS[before]} hit${if (before > 1) "s" else ""}."
    val n = WORDS[ko.hits].replaceFirstChar { it.uppercase() }
    return if (ko.chance >= 1.0) "$survives $n hits always KO$berry." else "$survives $n hits KO ${pct(ko.chance)} of the time$berry."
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

fun swapSides(inputs: CalcInputs): CalcInputs =
    if (inputs.defender.moveId == null) inputs else inputs.copy(attacker = inputs.defender, defender = inputs.attacker)

private fun stripItems(physical: Boolean): List<String?> =
    listOf(null, "lifeorb", if (physical) "choiceband" else "choicespecs", "expertbelt")

/** Everything the screen shows, from the inputs alone. The view model passes cached rosters. */
fun buildState(
    inputs: CalcInputs,
    data: GameData,
    roster: List<Species> = calcRoster(data),
    attackers: List<Species> = attackerRoster(data, roster),
): CalcUiState {
    val a = inputs.attacker
    val d = inputs.defender
    val aSpecies = data.speciesById.getValue(a.speciesId)
    val dSpecies = data.speciesById.getValue(d.speciesId)
    val move = data.movesById.getValue(requireNotNull(a.moveId) { "the attacker always has a move" })
    val field = if (inputs.field.doubles) inputs.field else inputs.field.copy(helpingHand = false, friendGuard = false) // no ally in Singles
    val defender = defenderBattler(data, d)
    val sitrus = d.item == "sitrusberry"
    fun run(item: String?): Pair<DamageResult, KoResult?> {
        val r = calcDamage(attackerBattler(data, a.copy(item = item), move, d.intimidate), defender, move, field, data.typeChart)
        return r to koChance(r.rolls, r.defenderHp, MAX_HITS, sitrus)
    }
    val (result, ko) = run(a.item)
    val immune = result.effectiveness == 0.0
    val strip = if (aSpecies.isMega) emptyList() else stripItems(physical(move)).map { id ->
        val (r, k) = run(id)
        ItemOption(id, itemName(data, id), r.minPercent, r.maxPercent, shortVerdict(k, immune))
    }
    return CalcUiState(
        inputs = inputs,
        attacker = SideView(aSpecies, statsOf(data, a, aSpecies), itemName(data, a.item)),
        defender = SideView(dSpecies, defender.stats, itemName(data, d.item)),
        move = move,
        moves = moveOptions(data, aSpecies),
        result = result,
        ko = ko,
        verdict = verdictOf(ko, immune),
        sentence = koSentence(dSpecies.name, move.name, ko, immune, sitrus),
        sitrus = sitrus,
        itemStrip = strip,
        items = CALC_ITEMS.map { ItemChoice(it, itemName(data, it)) },
        roster = roster,
        attackerRoster = attackers,
        canSwap = d.moveId != null,
        maxSpTotal = data.rules.maxSpTotal,
    )
}
