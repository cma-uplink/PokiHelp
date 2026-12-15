package app.pokihelp.feature.teams

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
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

/** One side's best hit. [uses]: the first use count with at least a 50% KO chance within [MAX_HITS] (spec ruling 17), else null. */
data class Hit(val move: Move, val damage: MoveDamage, val ko: KoResult?, val uses: Int?)

/** One team member against the threat: what it deals, what it takes, Speed, and the verdict. */
data class CounterRow(
    val species: Species, val dealt: Hit?, val taken: Hit?, val speed: Int, val threatSpeed: Int, val order: Order, val matchup: Matchup,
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
private fun hitOf(move: Move, damage: MoveDamage, sitrus: Boolean): Hit {
    val byUse = damage.koByUse(MAX_HITS, sitrus)
    return Hit(move, damage, koResultOf(byUse), byUse.indexOfFirst { it >= 0.5 }.takeIf { it >= 0 }?.plus(1))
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
        hitOf(data.movesById.getValue(id), damageOf(data, CalcInputs(attacker.copy(moveId = id), defender, Field(doubles = doubles))), sitrus)
    })
}

/** The fewest uses to a likely KO, then the highest max damage; a move with no likely KO ranks after every one with. Null when none hits. */
fun strongestHit(hits: List<Hit>): Hit? =
    hits.filter { it.damage.effectiveness > 0.0 }.minWithOrNull(compareBy<Hit>({ it.uses ?: Int.MAX_VALUE }, { -it.damage.max }))

private fun supportedMoves(data: GameData, species: Species): Set<String> =
    moveOptions(data, species).filter { it.supported }.mapTo(LinkedHashSet()) { it.move.id }

/**
 * Every filled slot against [threat] (spec 7). Members use their saved build, their supported damaging moves and their item
 * when the calc models it; a member holding its Mega Stone is the Mega; a member with Intimidate lowers the threat's Attack;
 * Speed counts a Choice Scarf. Sorted: wins first, then fewer uses to KO, then more uses to be KO'd, then Speed.
 * [checkCancel] runs once per member, so a newer team can stop a long run.
 */
fun findCounters(data: GameData, slots: List<TeamSlot>, threat: Species, doubles: Boolean, checkCancel: () -> Unit = {}): List<CounterRow> {
    val t = threatSide(data, threat)
    val threatMoves = supportedMoves(data, threat).toList()
    val threatSpeed = slotStats(data, TeamSlot(speciesId = threat.id, nature = t.nature, sp = t.sp))!!.spe
    return slots.mapNotNull { slot ->
        val species = battleSpecies(data, slot) ?: return@mapNotNull null
        val stats = slotStats(data, slot, species) ?: return@mapNotNull null
        checkCancel()
        val member = memberSide(data, slot, species)
        val supported = supportedMoves(data, species)
        val dealt = bestHit(data, member, slot.moves.filterNotNull().filter { it in supported }.distinct(), t, doubles)
        val taken = bestHit(data, t, threatMoves, member, doubles)
        val speed = effectiveSpeed(stats.spe, SpeedMods(scarf = slot.item == "choicescarf"))
        val order = orderOf(speed, threatSpeed, reversed = false)
        CounterRow(species, dealt, taken, speed, threatSpeed, order, matchupOf(dealt?.uses, taken?.uses, order))
    }.sortedWith(
        compareBy<CounterRow>({ it.matchup.ordinal }, { it.dealt?.uses ?: Int.MAX_VALUE }, { -(it.taken?.uses ?: Int.MAX_VALUE) }, { -it.speed }),
    )
}
