package app.pokihelp.feature.teams

import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.live.charges
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.koResultOf
import app.pokihelp.feature.calc.isCalcItem
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.speed.orderOf

/** A member's verdict against the threat (spec 7). Ordinal order is the sort order. */
enum class Matchup(val label: String) { WINS("Wins"), SPEED_TIE("Speed tie"), LOSES("Loses") }

/**
 * One side's best hit. [uses]: the first use count with at least a 50% KO chance within [MAX_HITS] (spec ruling 17), else null.
 * [catch]: why it may not land this turn ("charges first"), in words to show with it, else null.
 */
data class Hit(val move: Move, val damage: MoveDamage, val ko: KoResult?, val uses: Int?, val catch: String? = null)

/** Moves that fail when their user takes damage first. */
private val FAILS_WHEN_HIT = setOf("focuspunch")

private fun catchOf(move: Move, item: String?): String? = when {
    charges(move, Weather.NONE, item) -> "charges first" // the finder has no weather
    move.id in FAILS_WHEN_HIT -> "fails if hit first"
    else -> null
}

/** One team member against the threat: what it deals, what it takes, Speed, and the verdict. */
data class CounterRow(
    val species: Species, val dealt: Hit?, val taken: Hit?, val speed: Int, val threatSpeed: Int, val order: Order, val matchup: Matchup,
    val member: Side, val index: Int, // the member's calc side and its slot index in the team
)

/** Spec ruling 16: a +nature and 32 SP on the better attacking stat (Atk on a tie), 32 Speed SP, 2 HP SP, no item (a Mega: its stone). */
fun threatSide(data: GameData, species: Species): Side {
    val physical = species.baseStats.atk >= species.baseStats.spa
    val sp = if (physical) Stats(2, 32, 0, 0, 0, 32) else Stats(2, 0, 0, 32, 0, 32)
    // A Mega holds its stone (Acrobatics and Poltergeist see an item); others hold nothing.
    return Side(speciesId = species.id, nature = if (physical) Nature.ADAMANT else Nature.MODEST, sp = legalSp(data, sp), item = species.megaItem.takeIf { species.isMega }, moveId = null)
}

/** A team member as the calc sees it, as [species] (its Mega when it holds the stone). A Mega battles holding its stone. */
fun memberSide(data: GameData, slot: TeamSlot, species: Species): Side = Side(
    speciesId = species.id, nature = slot.nature, sp = legalSp(data, slot.sp),
    item = if (species.isMega) species.megaItem else slot.item?.takeIf { isCalcItem(data, it) },
    moveId = null, intimidate = slot.ability == "intimidate", ability = slot.ability.takeUnless { species.isMega },
)

/** One move's [Hit]: a single KO program run gives both the first use with any KO chance and the first likely one. */
private fun hitOf(move: Move, damage: MoveDamage, sitrus: Boolean, item: String?): Hit {
    val byUse = damage.koByUse(MAX_HITS, sitrus)
    return Hit(move, damage, koResultOf(byUse), byUse.indexOfFirst { it >= 0.5 }.takeIf { it >= 0 }?.plus(1), catchOf(move, item))
}

/** Fewer uses wins; equal uses goes to whoever moves first; no KO at all loses. */
fun matchupOf(mine: Int?, theirs: Int?, order: Order): Matchup = when {
    mine == null -> Matchup.LOSES
    theirs == null || mine < theirs -> Matchup.WINS
    mine > theirs -> Matchup.LOSES
    order == Order.FIRST -> Matchup.WINS
    order == Order.TIE -> Matchup.SPEED_TIE
    else -> Matchup.LOSES
}

/** [attacker]'s best move into [defender] (see [strongestHit]), through the calc's own damage path; null when none hits. */
fun bestHit(data: GameData, attacker: Side, moveIds: List<String>, defender: Side, doubles: Boolean): Hit? {
    val sitrus = defender.item == "sitrusberry"
    return strongestHit(moveIds.map { id ->
        hitOf(data.movesById.getValue(id), damageOf(data, CalcInputs(attacker.copy(moveId = id), defender, Field(doubles = doubles))), sitrus, attacker.item)
    })
}

/** A hit that lands this turn before one with a [Hit.catch] (as in the tracker); then the fewest uses to a likely KO, then the highest max damage; a move with no likely KO ranks after every one with. Null when none hits. */
fun strongestHit(hits: List<Hit>): Hit? =
    hits.filter { it.damage.effectiveness > 0.0 }.minWithOrNull(compareBy<Hit>({ it.catch != null }, { it.uses ?: Int.MAX_VALUE }, { -it.damage.max }))

private fun supportedMoves(data: GameData, species: Species): Set<String> =
    moveOptions(data, species).filter { it.supported }.mapTo(LinkedHashSet()) { it.move.id }

/** The threat as the finder sees it: its calc side, the damaging moves it may use, and its Speed. */
data class Threat(val side: Side, val moves: List<String>, val speed: Int)

/** Spec ruling 16's hard-hitting build ([threatSide]) using every supported damaging move it learns. */
fun defaultThreat(data: GameData, species: Species): Threat {
    val t = threatSide(data, species)
    return Threat(t, supportedMoves(data, species).toList(), slotStats(data, TeamSlot(speciesId = species.id, nature = t.nature, sp = t.sp))!!.spe)
}

/**
 * A full build as the threat (J2): its battle form (the Mega when it holds the stone), item, ability, nature and SP, and only its own
 * supported damaging moves. Speed counts a Choice Scarf. Null when the species is unknown.
 */
fun threatOf(data: GameData, slot: TeamSlot): Threat? {
    val species = battleSpecies(data, slot) ?: return null
    val stats = slotStats(data, slot, species) ?: return null
    val supported = supportedMoves(data, species)
    return Threat(
        memberSide(data, slot, species), slot.moves.filterNotNull().filter { it in supported }.distinct(),
        effectiveSpeed(stats.spe, SpeedMods(scarf = slot.item == "choicescarf")),
    )
}

/**
 * Every filled slot against [threat] (spec 7). Members use their saved build, their supported damaging moves and their item
 * when the calc models it; a member holding its Mega Stone is the Mega; a member with Intimidate lowers the threat's Attack;
 * Speed counts a Choice Scarf. Sorted: wins first, then fewer uses to KO, then more uses to be KO'd, then Speed.
 * [checkCancel] runs once per member, so a newer team can stop a long run.
 */
fun findCounters(data: GameData, slots: List<TeamSlot>, threat: Species, doubles: Boolean, checkCancel: () -> Unit = {}): List<CounterRow> =
    countersAgainst(data, slots, defaultThreat(data, threat), doubles, checkCancel)

/** [findCounters] against any [Threat]; each row keeps its slot index and the member's calc side. */
fun countersAgainst(data: GameData, slots: List<TeamSlot>, threat: Threat, doubles: Boolean, checkCancel: () -> Unit = {}): List<CounterRow> {
    val t = threat.side
    return slots.mapIndexedNotNull { i, slot ->
        val species = battleSpecies(data, slot) ?: return@mapIndexedNotNull null
        val stats = slotStats(data, slot, species) ?: return@mapIndexedNotNull null
        checkCancel()
        val member = memberSide(data, slot, species)
        val supported = supportedMoves(data, species)
        val dealt = bestHit(data, member, slot.moves.filterNotNull().filter { it in supported }.distinct(), t, doubles)
        val taken = bestHit(data, t, threat.moves, member, doubles)
        val speed = effectiveSpeed(stats.spe, SpeedMods(scarf = slot.item == "choicescarf"))
        val order = orderOf(speed, threat.speed, reversed = false)
        CounterRow(species, dealt, taken, speed, threat.speed, order, matchupOf(dealt?.uses, taken?.uses, order), member, i)
    }.sortedWith(
        compareBy<CounterRow>({ it.matchup.ordinal }, { it.dealt?.uses ?: Int.MAX_VALUE }, { -(it.taken?.uses ?: Int.MAX_VALUE) }, { -it.speed }),
    )
}

/** A usage entry's items that the data has and Champions allows, most used first, with their share (0..1). */
fun usageItems(mon: UsageMon?, data: GameData): List<Pair<Item, Double>> =
    mon?.items.orEmpty().sortedByDescending { it.p }
        .mapNotNull { s -> data.itemsById[s.id]?.takeIf { s.id !in data.notInChampionsItems }?.let { it to s.p } }

/** [id]'s own usage entry (a Mega has its own), else null. */
fun usageMon(format: UsageFormat?, id: String): UsageMon? = format?.pokemon?.firstOrNull { it.id == id }

/**
 * A build for a Pokémon with no usage data: [threatSide]'s nature, SP and item, its first ability, and its four strongest supported
 * damaging moves, same-type first. A Mega is its base form holding the stone.
 */
fun defaultBuild(data: GameData, species: Species): TeamSlot {
    val t = threatSide(data, species)
    val base = if (species.isMega) data.speciesById[species.baseSpecies] ?: species else species
    val moves = moveOptions(data, species).filter { it.supported }.map { it.move }
        .sortedWith(compareBy({ it.type !in species.types }, { -it.power })).take(MOVES_PER_SLOT).map { it.id }
    return TeamSlot(
        speciesId = base.id, ability = base.abilities.slot0, item = t.item, nature = t.nature, sp = t.sp,
        moves = List(MOVES_PER_SLOT) { moves.getOrNull(it) },
    )
}

/** The most used real set for [id] ([topSet]) and true, else [defaultBuild] and false; null when [id] is unknown. */
fun prefillBuild(data: GameData, id: String, format: UsageFormat?): Pair<TeamSlot, Boolean>? {
    val species = data.speciesById[id] ?: return null
    return usageMon(format, id)?.let { topSet(it, data) }?.let { it to true } ?: (defaultBuild(data, species) to false)
}

/**
 * The full calc for a row: the threat's best move into the member, or, when the threat cannot hit it, the member's best move into
 * the threat. Null when neither side hits.
 */
fun calcInputsFor(row: CounterRow, threat: Side, doubles: Boolean): CalcInputs? = when {
    row.taken != null -> CalcInputs(threat.copy(moveId = row.taken.move.id), row.member, Field(doubles = doubles))
    row.dealt != null -> CalcInputs(row.member.copy(moveId = row.dealt.move.id), threat, Field(doubles = doubles))
    else -> null
}
