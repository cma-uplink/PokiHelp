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
import app.pokihelp.feature.calc.CALC_ITEMS
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.koOf
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf

/** A member's verdict against the threat (spec 7). Ordinal order is the sort order. */
enum class Matchup(val label: String) { WINS("Wins"), SPEED_TIE("Speed tie"), LOSES("Loses") }

/** One side's best hit. [uses]: the first use count with at least a 50% KO chance within [MAX_HITS] (spec ruling 17), else null. */
data class Hit(val move: Move, val damage: MoveDamage, val ko: KoResult?, val uses: Int?)

/** One team member against the threat: what it deals, what it takes, Speed, and the verdict. */
data class CounterRow(
    val species: Species, val dealt: Hit?, val taken: Hit?, val speed: Int, val threatSpeed: Int, val order: Order, val matchup: Matchup,
)

/** Spec ruling 16: a +nature and 32 SP on the better attacking stat (Atk on a tie), 32 Speed SP, 2 HP SP, no item. */
fun threatSide(data: GameData, species: Species): Side {
    val physical = species.baseStats.atk >= species.baseStats.spa
    val sp = if (physical) Stats(2, 32, 0, 0, 0, 32) else Stats(2, 0, 0, 32, 0, 32)
    return Side(speciesId = species.id, nature = if (physical) Nature.ADAMANT else Nature.MODEST, sp = legalSp(data, sp), item = null, moveId = null)
}

fun usesToKo(damage: MoveDamage, sitrus: Boolean): Int? =
    koByUse(damage.hits.map { it.rolls }, damage.defenderHp, MAX_HITS, sitrus).indexOfFirst { it >= 0.5 }.takeIf { it >= 0 }?.plus(1)

/** Fewer uses wins; equal uses goes to whoever moves first; no KO at all loses. */
fun matchupOf(mine: Int?, theirs: Int?, order: Order): Matchup = when {
    mine == null -> Matchup.LOSES
    theirs == null || mine < theirs -> Matchup.WINS
    mine > theirs -> Matchup.LOSES
    order == Order.FIRST -> Matchup.WINS
    order == Order.TIE -> Matchup.SPEED_TIE
    else -> Matchup.LOSES
}

/** [attacker]'s move with the highest max damage into [defender], through the calc's own damage path; null when none hits. */
fun bestHit(data: GameData, attacker: Side, moveIds: List<String>, defender: Side, doubles: Boolean): Hit? {
    val sitrus = defender.item == "sitrusberry"
    return moveIds.map { id ->
        val d = damageOf(data, CalcInputs(attacker.copy(moveId = id), defender, Field(doubles = doubles)))
        Hit(data.movesById.getValue(id), d, koOf(d, sitrus), usesToKo(d, sitrus))
    }.filter { it.damage.effectiveness > 0.0 }.maxByOrNull { it.damage.max }
}

private fun supportedMoves(data: GameData, species: Species): Set<String> =
    moveOptions(data, species).filter { it.supported }.mapTo(LinkedHashSet()) { it.move.id }

/**
 * Every filled slot against [threat] (spec 7). Members use their saved build, their supported damaging moves and their item
 * when the calc models it; a member with Intimidate lowers the threat's Attack. Sorted: wins first, then fewer uses to KO,
 * then more uses to be KO'd, then Speed.
 */
fun findCounters(data: GameData, slots: List<TeamSlot>, threat: Species, doubles: Boolean): List<CounterRow> {
    val t = threatSide(data, threat)
    val threatMoves = supportedMoves(data, threat).toList()
    val threatSpeed = slotStats(data, TeamSlot(speciesId = threat.id, nature = t.nature, sp = t.sp))!!.spe
    return slots.mapNotNull { slot ->
        val species = slot.speciesId?.let(data.speciesById::get) ?: return@mapNotNull null
        val stats = slotStats(data, slot) ?: return@mapNotNull null
        val member = Side(
            speciesId = species.id, nature = slot.nature, sp = legalSp(data, slot.sp), item = slot.item?.takeIf { it in CALC_ITEMS },
            moveId = null, intimidate = slot.ability == "intimidate",
        )
        val supported = supportedMoves(data, species)
        val dealt = bestHit(data, member, slot.moves.filterNotNull().filter { it in supported }.distinct(), t, doubles)
        val taken = bestHit(data, t, threatMoves, member, doubles)
        val order = orderOf(stats.spe, threatSpeed, reversed = false)
        CounterRow(species, dealt, taken, stats.spe, threatSpeed, order, matchupOf(dealt?.uses, taken?.uses, order))
    }.sortedWith(
        compareBy<CounterRow>({ it.matchup.ordinal }, { it.dealt?.uses ?: Int.MAX_VALUE }, { -(it.taken?.uses ?: Int.MAX_VALUE) }, { -it.speed }),
    )
}
