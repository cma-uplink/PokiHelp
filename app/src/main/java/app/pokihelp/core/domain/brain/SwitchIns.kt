package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.damage.ignoresRedirection
import app.pokihelp.core.domain.damage.redirectMiss
import app.pokihelp.core.domain.pro.live.meanDamage
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.teams.Matchup
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/*
 * The switch-in model (pivot spec §1, owner 2026-12-27: "take switch-ins into account: a Flying type into Ground moves, Flash Fire
 * into Fire moves, members that take 1/2 or 1/4 from the attack threatening the partner"). For every top threat's real attack and
 * every team member that attack 2HKOs or OHKOs, it lists the teammates that can come in on it, from the damage calc:
 *  - what the switch-in takes: the attack's top roll as a share of its HP, with type and ability immunities and absorbs (Flash Fire,
 *    Levitate, Water Absorb, Storm Drain...), halving abilities (Thick Fat, Heatproof, Purifying Salt, Water Bubble), Air Balloon
 *    (immune until hit: "once"), resists ×0.5 and ×0.25, the threat's item and ability, the switch-in's Intimidate and the weather;
 *  - the follow-up: the threat's strongest attack into it next turn, from the HP it has left; one that KOs makes it "safe once";
 *  - whether it then wins the duel against the threat (under the team's own Trick Room for a slow member), and whether it keeps the
 *    team's speed plan (a slow pivot on a Trick Room team, a fast one on a Tailwind team).
 * Doubles covers: Wide Guard against spread attacks; Follow Me / Rage Powder and Storm Drain / Lightning Rod against single-target
 * ones (redirection never pulls a spread move); our own spread moves that hit the partner (Earthquake) with the partners that float
 * over them or absorb them.
 */

/** A switch-in takes at most this share of its HP (top roll, in %) from the attack to count as safe (pivot spec §1; tunable). */
const val SAFE_SWITCH_TAKEN = 35.0

/** Coverage value of a case with a fully safe switch-in. */
const val CASE_SAFE = 1.0
/** Coverage value of a case whose best switch-in is safe once (Air Balloon, or the follow-up KOs it). */
const val CASE_ONCE = 0.6
/** Coverage value of a case covered only by the member's own Air Balloon, Wide Guard or redirection. */
const val CASE_COVER = 0.5

/** The threats [switchThreats] reads by default: the scored top 20. */
const val SWITCH_THREATS = 20

/** A follow-up hit of this % of HP or more makes a switch-in safe once, not safe (it cannot come in on the threat again). */
const val HEAVY_FOLLOW_UP = 60.0

/** A pivot "beats" the threat only when it wins the duel in this many hits or fewer. */
const val BEATS_MAX_HITS = 3

internal const val AIR_BALLOON = "airballoon"
private const val WIDE_GUARD = "wideguard"
private const val SITRUS = "sitrusberry"
/** Abilities that pull single-target moves of their type to the holder (and absorb them). */
private val TYPE_REDIRECTORS = mapOf("stormdrain" to "Water", "lightningrod" to "Electric")
/** Targets a redirection move can pull: one chosen foe. */
private val SINGLE_TARGETS = setOf("normal", "any", "adjacentFoe")

/**
 * A foe the team must answer: its member, its usage weight (given by the caller: the integrator's usage weights), and the attacks its
 * players use (live top moves under the ≥ 40% / top-4 rule, [liveAttacks]).
 */
data class SwitchThreat(val member: Member, val weight: Double, val attacks: List<Move>)

enum class SwitchSafety { SAFE, ONCE, UNSAFE }

/** The threat's strongest common attack into the switch-in on the next turn: [percent] mean damage that lands; [kos] from the HP it has left. */
data class FollowUp(val move: Move, val percent: Double, val kos: Boolean, val accuracy: Double)

/**
 * One teammate coming in on the attack. [taken]: the attack's top roll in % of its HP (0 when immune). [immunity]: what stops it, an
 * ability or item id ("flashfire", "airballoon") or a type name ("Flying"). [once]: only the first time (Air Balloon). [beats]: its hit
 * when it then wins the duel against the threat, else null. [keepsSpeedPlan]: slow on a Trick Room team, fast on a Tailwind team.
 * [beatsNote]: the threat's common sets it does not beat, for the end of the line ([exceptNote]); empty when it beats them all.
 */
data class Pivot(
    val member: Member, val taken: Double, val effectiveness: Double, val immunity: String?, val once: Boolean, val safety: SwitchSafety,
    val followUp: FollowUp?, val beats: DuelHit?, val keepsSpeedPlan: Boolean, val beatsNote: String = "",
)

enum class CoverKind { WIDE_GUARD, REDIRECT, ABILITY_REDIRECT }

/** A Doubles cover for the attack: Wide Guard, Follow Me / Rage Powder ([move]) or Storm Drain / Lightning Rod; [taken] by a redirector. */
data class SwitchCover(val kind: CoverKind, val member: Member, val move: Move?, val taken: Double)

/**
 * The threat's [attack] OHKOs or 2HKOs [threatened] ([hitsToKo], accuracy counted as the duels do). [pivots]: the safe and safe-once
 * switch-ins, best first; [closest]: the least-hurt unsafe one when there are none. [selfBalloon]: [threatened] holds an Air Balloon
 * against this Ground attack, so it is immune once by itself (the hit is read with the balloon popped).
 */
data class SwitchCase(
    val threat: SwitchThreat, val attack: Move, val threatened: Member, val hitsToKo: Int, val accuracy: Double,
    val pivots: List<Pivot>, val closest: Pivot?, val selfBalloon: Boolean, val covers: List<SwitchCover>,
) {
    /** [CASE_SAFE], [CASE_ONCE], [CASE_COVER] or 0. */
    val value: Double get() = when {
        pivots.any { it.safety == SwitchSafety.SAFE } -> CASE_SAFE
        pivots.isNotEmpty() -> CASE_ONCE
        selfBalloon || covers.isNotEmpty() -> CASE_COVER
        else -> 0.0
    }
    val covered: Boolean get() = value > 0.0
    /** A switch-in that then wins the duel. */
    val pivotBeats: Pivot? get() = pivots.firstOrNull { it.beats != null }
}

/** A partner hit by our own spread move: [immunity] as in [Pivot], else [taken] (top roll %). */
data class SynergyPartner(val member: Member, val immunity: String?, val once: Boolean, val taken: Double)

/** Our [user]'s [move] that also hits the partner (Earthquake, Surf, Discharge) and what each partner takes from it. */
data class SpreadSynergy(val user: Member, val move: Move, val partners: List<SynergyPartner>) {
    val immune: List<SynergyPartner> get() = partners.filter { it.immunity != null }
}

/** One threat's cases, for the per-threat list. [covered]: every case has a switch-in or a cover. */
data class ThreatSwitchIns(val threat: SwitchThreat, val cases: List<SwitchCase>) {
    val covered: Boolean get() = cases.all { it.covered }
}

/**
 * The team's switch-ins. [coverage]: Σ weight × case value / Σ weight over [cases], 0..1 (1 with no case: nothing 2HKOs the team).
 * [beatShare]: the weighted share of cases with a switch-in that also wins the duel. [threatsTotal]: threats that 2HKO someone;
 * [threatsCovered]: those whose every case is covered.
 */
data class SwitchInReport(
    val cases: List<SwitchCase>, val coverage: Double, val beatShare: Double, val threatsCovered: Int, val threatsTotal: Int,
    val synergies: List<SpreadSynergy>,
) {
    /** Cases grouped per threat, uncovered threats first (then heaviest weight first), each threat's uncovered cases first. */
    val byThreat: List<ThreatSwitchIns> get() = cases.groupBy { it.threat }.map { (t, cs) -> ThreatSwitchIns(t, cs.sortedBy { if (it.covered) 1 else 0 }) }
        .sortedWith(compareBy<ThreatSwitchIns> { if (it.covered) 1 else 0 }.thenByDescending { it.threat.weight })
}

/** One attack into one member: mean, top and lowest ([low]) roll in % of HP, the chance to hit and the expected uses to KO (null above [MAX_HITS]). */
internal class HitFacts(val mean: Double, val top: Double, val effectiveness: Double, val immunity: String?, val accuracy: Double, val uses: Int?, val low: Double = 0.0)

/** Entries kept by [keep]: a Best 6 run needs about 10,000 hits, so a long session of searches is what reaches it. */
internal const val SWITCH_CACHE = 60_000

/**
 * [make]'s value for [key], kept. A map that reaches [cap] starts over: every value is a pure calculation, so that costs time, never a
 * different result, and a phone's memory stays bounded however many searches run.
 */
internal inline fun <K : Any, V : Any> ConcurrentHashMap<K, V>.keep(key: K, cap: Int = SWITCH_CACHE, make: () -> V): V {
    get(key)?.let { return it }
    val v = make()
    if (mappingCount() >= cap) clear()
    return putIfAbsent(key, v) ?: v
}

/**
 * Works out switch-ins and keeps every attack-into-member hit and every duel it reads, keyed by the two builds, so a search that scores
 * thousands of teams from the same pool pays for each pair once. Thread-safe.
 */
class SwitchInModel(val data: GameData, val doubles: Boolean) {
    private data class HitKey(val att: TeamSlot, val def: TeamSlot, val move: String, val mode: Int, val terrain: Terrain)
    private val hits = ConcurrentHashMap<HitKey, HitFacts>()
    private val duelCache = ConcurrentHashMap<Pair<TeamSlot, TeamSlot>, DuelResult>()

    /**
     * The whole report for [team] against [threats]. [duels]: also read whether each safe pivot then wins the duel ([Pivot.beats],
     * [SwitchInReport.beatShare]); the duels are two thirds of a fresh run's cost, so a coverage-only caller can leave them out.
     */
    fun report(team: List<Member>, threats: List<SwitchThreat>, duels: Boolean = true): SwitchInReport {
        val plan = speedPlan(team)
        val terrain = switchTerrain(team)
        val cases = ArrayList<SwitchCase>()
        for (th in threats) {
            for (atk in usable(th.attacks)) for (mem in team) caseOf(th, atk, mem, team, plan, duels, terrain)?.let(cases::add)
        }
        // By threat, not by case (coordinator 2026-12-27): a threat's value is the mean of its cases, so one move that 2HKOs five
        // members counts once, then Σ weight × value / Σ weight over the threats that 2HKO someone.
        val groups = cases.groupBy { it.threat }
        val total = groups.keys.sumOf { it.weight }
        val coverage = if (total > 0) groups.entries.sumOf { (t, cs) -> t.weight * cs.sumOf { it.value } / cs.size } / total else 1.0
        val beats = if (total > 0) groups.entries.sumOf { (t, cs) -> t.weight * cs.count { it.pivotBeats != null } / cs.size } / total else 0.0
        return SwitchInReport(cases, coverage, beats, groups.count { (_, cs) -> cs.all { it.covered } }, groups.size, synergies(team))
    }

    /** [report]'s [SwitchInReport.coverage] alone, without the duels, for a score part or a search. */
    fun coverage(team: List<Member>, threats: List<SwitchThreat>): Double = report(team, threats, duels = false).coverage

    /** Our spread moves that hit the partner, with what each partner takes (Doubles only). */
    fun synergies(team: List<Member>): List<SpreadSynergy> {
        if (!doubles) return emptyList()
        val terrain = switchTerrain(team)
        return team.flatMap { user ->
            user.damaging.filter { it.target == "allAdjacent" }.map { move ->
                SpreadSynergy(user, move, team.filter { it !== user }.map { p ->
                    val h = hit(user, p, move, MODE_ALLY, terrain)
                    val telepathy = p.ability == "telepathy"
                    val imm = if (telepathy) p.ability else h.immunity
                    SynergyPartner(p, imm, imm == AIR_BALLOON, if (imm != null) 0.0 else h.top)
                })
            }
        }
    }

    /** The attacks a switch-in is read against: [attacks] less first-turn moves and moves that fail on a switch-in (the score part's view). */
    internal fun usableAttacks(attacks: List<Move>): List<Move> = usable(attacks)

    /** True when [th]'s [atk] 2HKOs or OHKOs [mem] (its own Air Balloon read as popped against Ground), as [report] reads a case. */
    internal fun threatens(th: Member, atk: Move, mem: Member, terrain: Terrain = Terrain.NONE): Boolean {
        val balloon = mem.slot.item == AIR_BALLOON && AbilityEffects.typeAfterAbility(th.ability, atk) == "Ground"
        val uses = hit(th, mem, atk, if (balloon) MODE_POPPED else MODE_FOE, terrain).uses ?: return false
        return uses <= 2
    }

    /** [p] switching into [th]'s [atk]: [SwitchSafety] as [report] reads it, without the duel. */
    internal fun safety(th: SwitchThreat, atk: Move, p: Member, terrain: Terrain = Terrain.NONE): SwitchSafety =
        pivotOf(th, atk, p, SpeedPlan.NONE, withDuel = false, terrain).safety

    /** True when [r] (not the target) covers [th]'s single-target [atk] by redirection, as [report] reads a cover. */
    internal fun redirects(th: Member, atk: Move, r: Member, terrain: Terrain = Terrain.NONE): Boolean {
        if (!doubles || atk.target !in SINGLE_TARGETS || ignoresRedirection(atk, th.ability)) return false
        val type = AbilityEffects.typeAfterAbility(th.ability, atk)
        if (TYPE_REDIRECTORS[r.ability] == type) return true
        val rm = r.moves.firstOrNull { it.id in REDIRECT_MOVES } ?: return false
        return redirectMiss(rm, th.types, th.ability, th.slot.item) == null && hit(th, r, atk, MODE_FOE, terrain).mean < 100.0
    }

    private fun usable(attacks: List<Move>) = attacks.filter { it.category != "Status" && it.power > 0 && it.id !in FIRST_TURN_MOVES && it.id !in NEEDS_FOE_ATTACK }

    private fun caseOf(th: SwitchThreat, atk: Move, mem: Member, team: List<Member>, plan: SpeedPlan, duels: Boolean, terrain: Terrain): SwitchCase? {
        val balloon = mem.slot.item == AIR_BALLOON && AbilityEffects.typeAfterAbility(th.member.ability, atk) == "Ground"
        val h = hit(th.member, mem, atk, if (balloon) MODE_POPPED else MODE_FOE, terrain)
        val uses = h.uses ?: return null
        if (uses > 2) return null
        val all = team.filter { it !== mem }.map { pivotOf(th, atk, it, plan, duels, terrain) }
        val safe = all.filter { it.safety != SwitchSafety.UNSAFE }.sortedWith(PIVOT_ORDER)
        val closest = if (safe.isEmpty()) all.minByOrNull { it.taken } else null
        return SwitchCase(th, atk, mem, uses, h.accuracy, safe, closest, balloon, coversOf(th, atk, mem, team, terrain))
    }

    private fun pivotOf(th: SwitchThreat, atk: Move, p: Member, plan: SpeedPlan, withDuel: Boolean, terrain: Terrain): Pivot {
        val h = hit(th.member, p, atk, MODE_FOE, terrain)
        val once = h.immunity == AIR_BALLOON
        var left = 100.0 - h.top
        if (h.top > 0 && left < 50 && p.slot.item == SITRUS) left += 25
        val follow = usableNext(th.attacks).map { it to hit(th.member, p, it, MODE_FOE, terrain) }.maxByOrNull { it.second.mean }
            ?.let { (mv, f) -> FollowUp(mv, f.mean, f.mean >= left, f.accuracy) }
        val safety = when {
            h.top > SAFE_SWITCH_TAKEN -> SwitchSafety.UNSAFE
            // A follow-up that takes most of what is left (Wave Crash 89% after an immune switch) leaves it safe for one turn only.
            once || follow?.kos == true || (follow?.percent ?: 0.0) >= HEAVY_FOLLOW_UP -> SwitchSafety.ONCE
            else -> SwitchSafety.SAFE
        }
        val beats = if (safety == SwitchSafety.UNSAFE || !withDuel) null else {
            val d = duelCache.keep(p.slot to th.member.slot, SWITCH_CACHE / 6) { duel(data, p, th.member, doubles) }
            val tr = plan == SpeedPlan.TRICK_ROOM && p.slow
            // A win that takes more than 3 hits is no reason to bring it in (brain2k: duel lines above 3HKO are not reasons).
            // Its answer to the foe's other common sets counts too ([beats]).
            d.mine.takeIf { (if (tr) d.trMatchup else d.matchup) == Matchup.WINS && (it?.uses ?: Int.MAX_VALUE) <= BEATS_MAX_HITS &&
                (th.member.foeSets.size < 2 || beats(weighted(foeCells(data, p, th.member, doubles), th.member)[if (tr) 1 else 0])) }
        }
        val note = if (beats == null) "" else exceptNote(data, p, th.member, doubles, trickRoom = plan == SpeedPlan.TRICK_ROOM && p.slow)
        val keeps = when (plan) {
            SpeedPlan.TRICK_ROOM -> p.slow
            SpeedPlan.TAILWIND, SpeedPlan.FAST -> !p.slow
            else -> true
        }
        return Pivot(p, h.top, h.effectiveness, h.immunity, once, safety, follow, beats, keeps, note)
    }

    /** Next turn the threat can use any of its attacks but Fake Out (first turn out only); Sucker Punch works on an attacking pivot. */
    private fun usableNext(attacks: List<Move>) = attacks.filter { it.category != "Status" && it.power > 0 && it.id !in FIRST_TURN_MOVES }

    private fun coversOf(th: SwitchThreat, atk: Move, mem: Member, team: List<Member>, terrain: Terrain): List<SwitchCover> {
        if (!doubles) return emptyList()
        if (atk.target in SPREAD_TARGETS) {
            return team.mapNotNull { m -> m.moves.firstOrNull { it.id == WIDE_GUARD }?.let { SwitchCover(CoverKind.WIDE_GUARD, m, it, 0.0) } }
        }
        if (atk.target !in SINGLE_TARGETS || ignoresRedirection(atk, th.member.ability)) return emptyList()
        val type = AbilityEffects.typeAfterAbility(th.member.ability, atk)
        val foe = th.member
        return team.filter { it !== mem }.flatMap { r ->
            buildList {
                r.moves.firstOrNull { it.id in REDIRECT_MOVES }?.let { rm ->
                    if (redirectMiss(rm, foe.types, foe.ability, foe.slot.item) == null) {
                        val t = hit(foe, r, atk, MODE_FOE, terrain)
                        if (t.mean < 100.0) add(SwitchCover(CoverKind.REDIRECT, r, rm, t.top))
                    }
                }
                if (TYPE_REDIRECTORS[r.ability] == type) add(SwitchCover(CoverKind.ABILITY_REDIRECT, r, null, 0.0))
            }
        }
    }

    /** [att]'s [move] into [def], from the cache. */
    internal fun hit(att: Member, def: Member, move: Move, mode: Int = MODE_FOE, terrain: Terrain = Terrain.NONE): HitFacts =
        hits.keep(HitKey(att.slot, def.slot, move.id, mode, terrain)) { computeHit(att, def, move, mode, terrain) }

    private fun computeHit(att: Member, def: Member, move: Move, mode: Int, terrain: Terrain): HitFacts {
        val defender = if (mode == MODE_POPPED) def.defender.copy(item = null) else def.defender
        val attacker = if (mode != MODE_ALLY && def.ability == INTIMIDATE) att.attackerIntimidated else att.attacker
        val field = Field(doubles = doubles, weather = duelWeather(att, def), terrain = terrain)
        val d = calcMoveDamage(attacker, defender, move, field, data.typeChart)
        val acc = hitChance(move, att.ability)
        if (d.effectiveness == 0.0) {
            val type = AbilityEffects.typeAfterAbility(att.ability, move)
            val why = d.hits.first().blockedBy ?: def.types.firstOrNull { (data.typeChart[type]?.get(it) ?: 1.0) == 0.0 } ?: "fails"
            return HitFacts(0.0, 0.0, 0.0, why, acc, null)
        }
        val hp = d.defenderHp.toDouble()
        val mean = meanDamage(d)
        if (mean <= 0.0) return HitFacts(0.0, 0.0, d.effectiveness, null, acc, null)
        val expected = mean * acc
        var uses = ceil(hp / expected).toInt()
        if (uses > 1 && def.slot.item == SITRUS) uses = ceil((hp + hp / 4) / expected).toInt()
        return HitFacts(mean * 100 / hp, d.maxPercent, d.effectiveness, null, acc, uses.takeIf { it <= MAX_HITS }, d.minPercent)
    }

    private companion object {
        const val MODE_FOE = 0
        const val MODE_POPPED = 1
        const val MODE_ALLY = 2
        /** Safe before safe once, then a pivot that wins the duel, then one that keeps the speed plan, then the least hurt. */
        val PIVOT_ORDER: Comparator<Pivot> = compareBy<Pivot>({ it.safety.ordinal }, { if (it.beats != null) 0 else 1 }, { if (it.keepsSpeedPlan) 0 else 1 }, { it.taken })
    }
}

/**
 * The terrain [team] sets that changes switch-ins (coordinator 2026-12-27): Grassy Terrain (Grassy Surge) halves Earthquake and Bulldoze,
 * Psychic Terrain (Psychic Surge) stops priority moves into grounded members. The calc reads both from the field; other terrains and
 * the duels behind "beats it" are left as they are.
 */
fun switchTerrain(team: List<Member>): Terrain =
    team.firstNotNullOfOrNull { m -> TERRAIN_SETTERS[m.ability]?.takeIf { it == Terrain.GRASSY || it == Terrain.PSYCHIC } } ?: Terrain.NONE

/** [team]'s switch-ins against [threats], with a fresh model (no cache kept). */
fun switchIns(data: GameData, doubles: Boolean, team: List<Member>, threats: List<SwitchThreat>): SwitchInReport =
    SwitchInModel(data, doubles).report(team, threats)

/** [th]'s attacks its players use: in its live top 4 on ≥ 40% of sets ([liveMove]; any attack of its set without usage data). */
fun liveAttacks(b: DefaultTeamBrain, th: Member): List<Move> = th.damaging.filter { liveMove(b, th, it.id) }

/** Default usage weight by rank: 1.0 for the first threat down to 0.5 for the last, as the Meta threats part reads them. */
fun switchRankWeight(k: Int, n: Int): Double = if (n <= 1) 1.0 else 1.0 - 0.5 * k / (n - 1)

/** The brain's top [top] threats (up to 50) with their live attacks and [weights] (by threat order), else [switchRankWeight]. */
fun switchThreats(b: DefaultTeamBrain, top: Int = b.threats.size, weights: List<Double>? = null): List<SwitchThreat> {
    val ms = topThreats(b, top)
    return ms.mapIndexed { k, m -> SwitchThreat(m, weights?.getOrNull(k) ?: if (top <= b.threats.size) b.weights[k] else threatWeight(k) * (b.context.learned[m.slot.speciesId] ?: 1.0), liveAttacks(b, m)) }
}

private val models = WeakHashMap<DefaultTeamBrain, SwitchInModel>()

/** The one cached model for [b]: its hits and duels stay warm across every team a search scores. */
fun switchInModel(b: DefaultTeamBrain): SwitchInModel = synchronized(models) { models.getOrPut(b) { SwitchInModel(b.data, b.doubles) } }

/** [team]'s switch-ins against [b]'s top [top] threats, on [b]'s cached model. */
fun switchIns(b: DefaultTeamBrain, team: List<TeamSlot>, top: Int = b.threats.size, weights: List<Double>? = null, duels: Boolean = true): SwitchInReport =
    switchInModel(b).report(b.membersOf(team), switchThreats(b, top, weights), duels)
