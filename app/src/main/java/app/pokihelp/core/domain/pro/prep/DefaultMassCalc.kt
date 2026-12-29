package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.parseSpread
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.koByUse
import app.pokihelp.core.domain.damage.koResultOf
import app.pokihelp.core.domain.damage.verdictKind
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.dropBoosts
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.bestHit
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.slotStats

/** How many of a threat's most used moves it may attack with (spec 6.7). */
const val THREAT_MOVES = 6

/**
 * Vs the meta (spec 6.7). Each side's move is the best one ([bestHit]) against the threat's most common spread; that move is then
 * run against each of the threat's 1 or 3 most used spreads, and the KO chance per use count is weighted by spread share.
 */
object DefaultMassCalc : MassCalc {
    override fun run(data: GameData, mine: TeamSlot, threats: List<ThreatSet>, options: MassOptions, checkCancel: () -> Unit): List<MassRow> {
        val mySpecies = battleSpecies(data, mine) ?: return emptyList()
        val myStats = slotStats(data, mine, mySpecies) ?: return emptyList()
        val me = options.applyTo(memberSide(data, mine, mySpecies), mine = true)
        val myMoves = supported(data, mine, mine.moves.filterNotNull())
        val mySpeed = effectiveSpeed(myStats.spe, SpeedMods(stage = speedStage(data, me), scarf = mine.item == "choicescarf"))
        return threats.mapNotNull { threat ->
            checkCancel()
            val species = battleSpecies(data, threat.slot) ?: return@mapNotNull null
            val spreads = threatSpreads(data, threat, options.spreads)
            val sides = spreads.map { (slot, w) ->
                options.applyTo(memberSide(data, slot, species), mine = false) to w
            }
            // Their moves: the damaging ones among the 6 most used; the threat's own set when none of those hit.
            val listed = threat.mon.moves.sortedByDescending { it.p }.take(THREAT_MOVES).map { it.id }
            val theirMoves = supported(data, threat.slot, listed).ifEmpty { supported(data, threat.slot, threat.slot.moves.filterNotNull()) }
            val topStats = slotStats(data, spreads.first().first, species) ?: return@mapNotNull null
            val theirSpeed = effectiveSpeed(topStats.spe, SpeedMods(stage = speedStage(data, sides.first().first), scarf = threat.slot.item == "choicescarf"))
            val field = broughtField(data, me, sides.first().first, options.doubles) // as bestHit sees it
            MassRow(
                threat,
                myHit = bestHit(data, me, myMoves, sides.first().first, options.doubles)?.let { cell(data, field, sides.map { (s, w) -> Triple(me, s, w) }, it) },
                theirHit = bestHit(data, sides.first().first, theirMoves, me, options.doubles)?.let { cell(data, field, sides.map { (s, w) -> Triple(s, me, w) }, it) },
                speed = SpeedCompare(mySpeed, theirSpeed, orderOf(mySpeed, theirSpeed, reversed = false)),
            )
        }
    }

    /** The Speed stage [side]'s drops leave on it (Icy Wind). */
    private fun speedStage(data: GameData, side: Side): Int = (dropBoosts(data, side)[Stat.SPE] ?: 0).coerceIn(-6, 6)

    /** [ids] the slot's species learns, that exist and the calc can work out, without repeats, in order. */
    private fun supported(data: GameData, slot: TeamSlot, ids: List<String>): List<String> {
        val species = battleSpecies(data, slot) ?: return emptyList()
        val ok = moveOptions(data, species).filter { it.supported }.mapTo(HashSet()) { it.move.id }
        return ids.filter { it in ok && data.movesById[it]?.let(::calcSupports) == true }.distinct()
    }

    /** The threat's [n] most used parseable spreads as slots, with weights summing to 1; its own set when none parse. */
    internal fun threatSpreads(data: GameData, threat: ThreatSet, n: Int): List<Pair<TeamSlot, Double>> {
        val parsed = threat.mon.spreads.sortedByDescending { it.p }
            .mapNotNull { s -> parseSpread(s.spread, data.rules)?.let { (nature, sp) -> threat.slot.copy(nature = nature, sp = sp) to s.p } }
            .take(n.coerceAtLeast(1))
        val sum = parsed.sumOf { it.second }
        return if (parsed.isEmpty() || sum <= 0.0) listOf(threat.slot to 1.0) else parsed.map { it.first to it.second / sum }
    }

    /** [best]'s move for every (attacker, defender, weight): range over all, KO odds weighted per use count. Its own damage is the first pair's. */
    private fun cell(data: GameData, field: Field, pairs: List<Triple<Side, Side, Double>>, best: Hit): CalcCell {
        val results = pairs.mapIndexed { i, (a, d, w) -> Triple(if (i == 0) best.damage else damageOf(data, CalcInputs(a.copy(moveId = best.move.id), d, field)), d, w) }
        val weighted = DoubleArray(MAX_HITS)
        for ((md, d, w) in results) {
            if (md.effectiveness == 0.0) continue // a blocked hit never KOs
            md.koByUse(MAX_HITS, d.item == "sitrusberry").forEachIndexed { i, p -> weighted[i] += w * p }
        }
        val ko = if (results.all { it.first.effectiveness == 0.0 }) null else koResultOf(weighted.toList())
        return CalcCell(best.move.id, results.minOf { it.first.minPercent }, results.maxOf { it.first.maxPercent }, ko, badgeText(ko), verdictKind(ko), best.catch)
    }
}

/** The word for a speed comparison: "Faster 169-155", "Slower 120-155", "Tie 155". */
fun speedWord(s: SpeedCompare): String = when (s.order) {
    Order.FIRST -> "Faster ${s.mine}-${s.theirs}"
    Order.LAST -> "Slower ${s.mine}-${s.theirs}"
    Order.TIE -> "Tie ${s.mine}"
}
