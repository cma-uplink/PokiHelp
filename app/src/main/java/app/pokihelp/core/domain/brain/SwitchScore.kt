package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.Terrain
import java.util.concurrent.ConcurrentHashMap

/** Builds whose switch-in facts are kept, per brain. */
private const val FACTS_CACHE = 5_000

/**
 * Share of the Switch-ins part (pivot spec 2) that is coverage: the usage-weighted share of (threat, attack, threatened member) cases with
 * a safe switch-in. The rest is the bonus for a switch-in that also beats the threat. Swept with [SWITCH_FLOOR] on ScoreCalibrationTest
 * (2026-12-27): top tournament teams cover 0.78-0.80 of their cases and random usage teams 0.71-0.76.
 */
const val SWITCH_COVERAGE_SHARE = 0.5

/** The blended share at which the part starts to score: random usage teams sit near 0.65, so below 0.6 is no plan for switch-ins. */
const val SWITCH_FLOOR = 0.6

/**
 * The Switch-ins score part, fast enough for a search that scores thousands of teams: per member and per scored threat, which live
 * attacks threaten it (2HKO or worse), how safely it switches into each, and whether it redirects it, all read once from
 * [SwitchInModel] (the same calcs as the Summary row) and kept by build. A team's part is then arithmetic over six members.
 *
 * Value by threat, not by case (coordinator 2026-12-27): each threat's value is the mean of its cases (attack × member it 2HKOs), so
 * one move that 2HKOs five members counts once; then Σ w(k) × value / Σ w(k) over the threats that 2HKO someone, with w(k) the threat's
 * usage weight ([threatWeight]). A case is worth 1.0 for a safe switch-in, 0.6 for safe once (Air Balloon, or the next attack KOs it),
 * 0.5 for its own Air Balloon, Wide Guard or redirection cover, 0 for none. The team's Grassy or Psychic Terrain counts ([switchTerrain]). Then
 * points = max × clamp((share − [SWITCH_FLOOR]) / (1 − [SWITCH_FLOOR])), share = [SWITCH_COVERAGE_SHARE] × coverage + (1 − it) × beat share. The beat share counts cases whose safe switch-in also wins the
 * duel by the brain's duel cell (the score's own duels, read under the team's mode). A team nothing 2HKOs scores full.
 */
class SwitchScore internal constructor(private val model: SwitchInModel, val threats: List<SwitchThreat>) {
    private val attacks: List<List<Move>> = threats.map { model.usableAttacks(it.attacks) }
    private val spread: List<BooleanArray> = attacks.map { a -> BooleanArray(a.size) { a[it].target in SPREAD_TARGETS } }
    private val weightSum = threats.sumOf { it.weight }

    /** Per member, flattened over (threat, attack): 1 threatened, plus the safety level and the redirect flag. */
    private class Facts(
        val threatened: Array<BooleanArray>, val level: Array<DoubleArray>, val redirects: Array<BooleanArray>, val wideGuard: Boolean,
        /** Its own Air Balloon takes this Ground attack once (the report's cover). */
        val balloon: Array<BooleanArray>,
    )

    private data class FactsKey(val slot: TeamSlot, val terrain: Terrain)
    private val facts = ConcurrentHashMap<FactsKey, Facts>() // at most FACTS_CACHE builds ([keep])

    private fun factsOf(m: Member, terrain: Terrain): Facts = facts.keep(FactsKey(m.slot, terrain), FACTS_CACHE) {
        val threatened = Array(threats.size) { k -> BooleanArray(attacks[k].size) { j -> model.threatens(threats[k].member, attacks[k][j], m, terrain) } }
        val level = Array(threats.size) { k ->
            DoubleArray(attacks[k].size) { j ->
                when (model.safety(threats[k], attacks[k][j], m, terrain)) {
                    SwitchSafety.SAFE -> CASE_SAFE
                    SwitchSafety.ONCE -> CASE_ONCE
                    SwitchSafety.UNSAFE -> 0.0
                }
            }
        }
        val redirects = Array(threats.size) { k -> BooleanArray(attacks[k].size) { j -> model.redirects(threats[k].member, attacks[k][j], m, terrain) } }
        val balloon = Array(threats.size) { k ->
            BooleanArray(attacks[k].size) { j -> m.slot.item == AIR_BALLOON && AbilityEffects.typeAfterAbility(threats[k].member.ability, attacks[k][j]) == "Ground" }
        }
        Facts(threatened, level, redirects, m.moves.any { it.id == "wideguard" }, balloon)
    }

    /**
     * Works out [ms]' switch-in facts ahead (no terrain), so a time-boxed search spends its clock on teams, not on first calcs. A cold
     * Best 6 pool of about 120 builds against the Top 20 is roughly 10,000 cached hits.
     */
    fun warm(ms: List<Member>, checkCancel: () -> Unit = {}) = ms.forEach { checkCancel(); factsOf(it, Terrain.NONE) }

    /** Coverage and beat share of [ms] (cells: each member's duel cells under the team's mode, as the score reads them). */
    fun shares(ms: List<Member>, cells: List<DoubleArray>): Pair<Double, Double> {
        if (threats.isEmpty() || ms.isEmpty()) return 1.0 to 1.0
        val terrain = switchTerrain(ms)
        val f = ms.map { factsOf(it, terrain) }
        val wide = f.any { it.wideGuard }
        var total = 0.0
        var sum = 0.0
        var beat = 0.0
        for (k in threats.indices) {
            val w = threats[k].weight
            var cases = 0
            var value = 0.0
            var won = 0
            for (j in attacks[k].indices) for (i in ms.indices) {
                if (!f[i].threatened[k][j]) continue
                cases++
                var best = 0.0
                var wins = false
                var cover = wide && spread[k][j] || f[i].balloon[k][j]
                for (p in ms.indices) {
                    if (p == i) continue
                    val lv = f[p].level[k][j]
                    if (lv > best) best = lv
                    if (lv > 0.0 && beats(cells[p].getOrElse(k) { 0.0 })) wins = true
                    if (f[p].redirects[k][j]) cover = true
                }
                value += if (best > 0.0) best else if (cover) CASE_COVER else 0.0
                if (wins) won++
            }
            if (cases == 0) continue
            total += w
            sum += w * value / cases
            beat += w * won / cases
        }
        return if (total <= 0.0) 1.0 to 1.0 else sum / total to beat / total
    }

    /**
     * Switch loops in [ms] (guided spec G2): pairs where each member is a fully safe switch-in into a super-effective attack that 2HKOs
     * the other, read from the same facts as [shares], counted up to [SWITCH_LOOP_CAP]. Not scored: calibrated on the bundled library
     * (ScoreCalibrationTest), top tournament teams average 2.00 loops and random top-60 usage teams 1.93 at Top 20, so a bonus would
     * not separate them. The Switch-ins row and the guided build show the loops instead.
     */
    fun loopCount(ms: List<Member>): Int {
        if (threats.isEmpty() || ms.size < 2) return 0
        val terrain = switchTerrain(ms)
        val f = ms.map { factsOf(it, terrain) }
        fun into(i: Int, p: Int): Boolean {
            for (k in threats.indices) for (j in attacks[k].indices) {
                if (f[p].level[k][j] >= CASE_SAFE && f[i].threatened[k][j] && hitsWeakness(threats[k].member, attacks[k][j], ms[i])) return true
            }
            return false
        }
        var n = 0
        for (i in ms.indices) for (p in i + 1 until ms.size) {
            if (into(i, p) && into(p, i)) n++
            if (n >= SWITCH_LOOP_CAP) return n
        }
        return n
    }

    /** The part's points out of [max]; with [r], its lines: each case with no switch-in at all, then the summary. */
    internal fun part(ms: List<Member>, cells: List<DoubleArray>, max: Double, r: MutableList<Reason>?): Double {
        val (coverage, beats) = shares(ms, cells)
        val share = SWITCH_COVERAGE_SHARE * coverage + (1 - SWITCH_COVERAGE_SHARE) * beats
        val points = max * ((share - SWITCH_FLOOR) / (1 - SWITCH_FLOOR)).coerceIn(0.0, 1.0)
        if (r != null) {
            val report = model.report(ms, threats)
            val perThreat = report.cases.groupingBy { it.threat }.eachCount()
            val total = perThreat.keys.sumOf { it.weight }.takeIf { it > 0 } ?: 1.0
            // One line per open attack (its cases summed): "No safe switch-in into Sneasler's Close Combat: closest Meganium takes 38%".
            report.cases.filter { it.value <= 0.0 }.groupBy { it.threat to it.attack.id }.values.forEach { cs ->
                val c = cs.first()
                r += Reason("switch:${c.threat.member.id}:${c.attack.id}", switchHoleLine(c),
                    -max * SWITCH_COVERAGE_SHARE / (1 - SWITCH_FLOOR) * c.threat.weight / total * cs.size / perThreat.getValue(c.threat), Tone.BAD)
            }
            r += Reason("switch:summary", "Safe switch-ins: ${switchInsSummary(report)}", 0.0, if (report.threatsCovered == report.threatsTotal) Tone.GOOD else Tone.INFO)
        }
        return points
    }

    /** The Summary row's report for [ms]: the same threats and calcs as the score. */
    fun report(ms: List<Member>): SwitchInReport = model.report(ms, threats)

    internal val weightTotal: Double get() = weightSum
}

/** [b]'s Switch-ins scorer: its scored threats with their usage weights and live attacks, on [b]'s cached model. */
internal fun switchScoreOf(b: DefaultTeamBrain): SwitchScore =
    SwitchScore(switchInModel(b), b.threats.mapIndexed { k, m -> SwitchThreat(m, threatWeight(k), liveAttacks(b, m)) })
