package app.pokihelp.core.domain.pro.advisor

import app.pokihelp.core.domain.damage.PRANKSTER_DARK_BLOCK
import app.pokihelp.core.domain.damage.PSYCHIC_TERRAIN_BLOCK
import app.pokihelp.core.domain.damage.allyBlocker
import app.pokihelp.core.domain.damage.GOOD_AS_GOLD
import app.pokihelp.core.domain.damage.GRASS_POWDER_BLOCK
import app.pokihelp.core.domain.damage.OVERCOAT
import app.pokihelp.core.domain.damage.SAFETY_GOGGLES
import app.pokihelp.core.domain.damage.NEEDS_FOE_ATTACK
import app.pokihelp.core.domain.damage.cannotFlinch
import app.pokihelp.core.domain.damage.choiceLocked
import app.pokihelp.core.domain.damage.goodAsGoldBlocks
import app.pokihelp.core.domain.damage.powderBlock
import app.pokihelp.core.domain.damage.suckerPunchSure
import app.pokihelp.core.domain.brain.SETUP_MOVES
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.pro.Action
import app.pokihelp.core.domain.pro.FAKE_OUT
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.PROTECT_MOVES
import app.pokihelp.core.domain.pro.Risk
import app.pokihelp.core.domain.pro.SPEED_DROP_MOVES
import app.pokihelp.core.domain.pro.TAILWIND
import app.pokihelp.core.domain.pro.THUNDER_WAVE
import app.pokihelp.core.domain.pro.TRICK_ROOM
import app.pokihelp.core.domain.pro.TurnIdea
import app.pokihelp.core.domain.pro.cappedChance
import app.pokihelp.core.domain.pro.live.koOnce
import app.pokihelp.core.domain.pro.live.charges
import app.pokihelp.core.domain.pro.mySide
import app.pokihelp.core.domain.pro.mySpeed
import app.pokihelp.core.domain.pro.theirSpeed
import app.pokihelp.core.domain.pro.live.BattleContext
import app.pokihelp.core.domain.pro.live.Foe
import app.pokihelp.core.domain.pro.live.Me
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.teams.abilityTypeModifier
import java.util.IdentityHashMap
import kotlin.math.roundToInt

/** Spec 6.4 weights. */
private const val W_PROGRESS = 30.0
private const val W_KO = 50.0
private const val W_PROTECT = 35.0
private const val W_PROTECT_PARTNER = 10.0
private const val W_FAKE_OUT = 45.0
private const val W_SPEED = 20.0
private const val W_SWITCH = 25.0
private const val W_SWITCH_SAFE = 10.0
private const val SWITCH_TEMPO = 10.0
private const val W_STATUS = 5.0
private const val W_RISK = 40.0
private const val W_ALLY_KO = 40.0
private const val W_ALLY_DAMAGE = 15.0
private const val OVERKILL = 0.3
private const val OVERKILL_KO = 0.9
/** A bench switch is offered only when the active Pokémon is at least this likely to faint this turn. */
private const val SWITCH_WHEN = 0.4
private const val PARTNER_KO = 0.5
private const val INNER_FOCUS_P = 0.5
/** What Sucker Punch is worth into a support or setup foe: it may use a status move, and then Sucker Punch fails. */
private const val SUCKER_UNSURE = 0.5
/** The risk line says "can KO" from this chance; below it, "a small chance". */
const val LIKELY_KO = 0.5
const val LOW_RISK_BELOW = 0.15
const val MEDIUM_RISK_BELOW = 0.40

fun riskOf(lossChance: Double): Risk = when {
    lossChance < LOW_RISK_BELOW -> Risk.LOW
    lossChance < MEDIUM_RISK_BELOW -> Risk.MEDIUM
    else -> Risk.HIGH
}

private fun pct(p: Double) = "${(p * 100).roundToInt()}%"

/** What a charge move's hit is worth this turn, against one that lands now. */
private const val CHARGE_WORTH = 0.5

/** A KO or faint chance from a foe's top sets, worded by [cappedChance]: "62%", ">90%" or "likely". */
private fun chance(p: Double, share: Double) = cappedChance(p, share) ?: pct(p)

private enum class Kind { ATTACK, SPREAD, PROTECT, FAKE_OUT, SPEED, STATUS, SWITCH }

/** One choice for one of my active Pokémon. [target]: a foe position; [bench]: an index into the view's bench. */
private class Cand(val me: Me, val kind: Kind, val move: Move?, val target: Int?, val bench: Int = -1, val charging: Boolean = false) {
    val action: Action = if (kind == Kind.SWITCH) Action.Switch(me.pos, bench) else Action.UseMove(me.pos, move!!.id, target)
}

/**
 * Spec 6.4: a one-turn heuristic over every combination of my actions against the fixed foe model of 6.3 (never a search tree).
 * Deterministic; [checkCancel] runs between steps so a newer battle state can stop a run.
 */
class TurnAdvisor(private val ctx: BattleContext, private val checkCancel: () -> Unit = {}) {
    private val data = ctx.data
    private val mine = ctx.me.filterNotNull()
    private val foes = ctx.foes.filterNotNull()
    private val actions: List<FoeAction> = foeActions(ctx, checkCancel)
    /** The smallest part of a foe's belief its top sets cover. */
    private val share = foes.minOfOrNull { it.share } ?: 1.0
    private val dists = IdentityHashMap<MoveDamage, Attack>()
    private fun dist(d: MoveDamage) = dists.getOrPut(d) { useDist(d) }
    private fun name(id: String?) = id?.let { displayName(data, it) } ?: "?"
    private fun myName(m: Me) = name(m.mon.slot.speciesId)
    private fun foeName(f: Foe) = name(f.mon.speciesId)
    private fun foeAt(pos: Int) = foes.firstOrNull { it.pos == pos }
    private fun actionOf(f: Foe) = actions.first { it.foe === f }

    /** Foe [a]'s attack into my [target] side (an active Pokémon's, or a bench Pokémon's), mixed over its sets, each set kept when [keep]. */
    private fun foeAttack(a: FoeAction, target: Side, scale: Double, keep: (Int) -> Double): Attack? {
        val move = a.move ?: return null
        var out: DoubleArray? = null
        var multi = false
        var holds = true // Sash or Sturdy holds only if it holds against every set's version of the attack
        a.foe.sets.forEachIndexed { h, f ->
            val w = f.p * keep(h) * scale
            if (w <= 0.0) return@forEachIndexed
            val at = dist(ctx.theirs(f, move, target))
            val acc = out ?: DoubleArray(at.dist.size).also { out = it }
            for (i in at.dist.indices) acc[i] += at.dist[i] * w
            multi = multi || at.multi
            holds = holds && at.holds
        }
        return out?.let { Attack(it, multi, holds) }
    }

    /** The foes' attacks that land on my position [pos] this turn; [scaleOf] adds Protect and my Fake Out; [keep] filters sets by order. */
    private fun attacksOn(pos: Int, target: Side, scaleOf: (FoeAction) -> Double, keep: (FoeAction, Int) -> Double): List<Attack> =
        actions.filter { pos in it.targets }.mapNotNull { a -> foeAttack(a, target, scaleOf(a)) { h -> keep(a, h) } }

    /** P(my [m] faints this turn) if it stays in and does not protect: every foe attack aimed at it, any order. */
    private val faintThisTurn: Map<Int, Double> = mine.associate { m ->
        checkCancel()
        m.pos to koChance(attacksOn(m.pos, m.side, { 1.0 - it.protectP }) { _, _ -> 1.0 }, m.hp, m.mon.maxHp, m.sitrus)
    }

    private fun chargesNow(m: Me, move: Move) = charges(move, ctx.field.weather, m.mon.slot.item.takeUnless { m.mon.itemGone }, m.ability)

    /** Chance [a]'s foe acts before my [m] using a move of priority [pr], over every set it might run (as the live calcs). */
    private fun firstOverAll(a: FoeAction, m: Me, pr: Int): Double =
        a.foe.allSpeeds.sumOf { s -> s.p * ctx.theyFirst(pr, ctx.theirPriority(a.foe, s.ability, a.move), m.speed, s.speed) }

    /** The share a chance stands for: all of the belief when no set outside the top ones survives [move] from [m] (as the live calcs). */
    private fun shareOf(foe: Foe, m: Me, move: Move, p: Double): Double =
        if (foe.share < 1.0 && p >= 0.9 && ctx.survivors(foe, move, theyDefend = true).all { f -> koOnce(ctx.mine(m, move, f), f.hp, f.sitrus) >= 1 - 1e-9 }) 1.0 else foe.share

    /** Chance foe set [h] acts before my [m] using a move of priority [pr]. */
    private fun before(a: FoeAction, h: Int, m: Me, pr: Int): Double {
        val f = a.foe.sets[h]
        return ctx.theyFirst(pr, ctx.theirPriority(a.foe, f, a.move), m.speed, f.speed)
    }

    fun ideas(limit: Int): List<TurnIdea> {
        if (mine.isEmpty() || limit <= 0) return emptyList()
        checkCancel()
        val cands = mine.map { candidates(it) }.filter { it.isNotEmpty() }
        if (cands.isEmpty()) return emptyList()
        var plans: List<List<Cand>> = listOf(emptyList())
        for (c in cands) plans = plans.flatMap { p -> c.map { p + it } }
        plans = plans.filter { p -> p.filter { it.kind == Kind.SWITCH }.let { s -> s.map { it.bench }.distinct().size == s.size } }
        val scored = plans.mapIndexed { index, p ->
            checkCancel()
            Triple(index, p, evaluate(p))
        }
        return scored.sortedWith(compareBy({ -it.third.score }, { t -> t.second.count { it.kind == Kind.SWITCH } }, { it.first }))
            .take(limit).map { it.third }
    }

    private fun candidates(m: Me): List<Cand> {
        val out = ArrayList<Cand>()
        val topThreat = actions.maxWithOrNull(compareBy<FoeAction> { it.threat }.thenByDescending { it.foe.pos })?.foe?.pos
        for (mv in ctx.myMoves(m)) when {
            // A Choice item holder can't switch moves: Protect would lock it there, so it is never offered (choiceLocked).
            mv.id in PROTECT_MOVES -> if (!choiceLocked(m.mon.slot.item, m.mon.itemGone)) out += Cand(m, Kind.PROTECT, mv, null)
            mv.id == FAKE_OUT -> if (m.mon.firstTurnOut && topThreat != null) out += Cand(m, Kind.FAKE_OUT, mv, topThreat)
            mv.id == TAILWIND || mv.id == TRICK_ROOM -> out += Cand(m, Kind.SPEED, mv, null)
            mv.id == THUNDER_WAVE -> foes.forEach { out += Cand(m, Kind.SPEED, mv, it.pos) }
            calcSupports(mv) && ctx.field.doubles && mv.target in SPREAD_TARGETS -> if (foes.isNotEmpty()) out += Cand(m, Kind.SPREAD, mv, null, charging = chargesNow(m, mv))
            calcSupports(mv) -> foes.forEach { out += Cand(m, Kind.ATTACK, mv, it.pos, charging = chargesNow(m, mv)) }
            else -> out += Cand(m, Kind.STATUS, mv, if (mv.target in TARGETED) topThreat else null)
        }
        // As the live calcs: a hit that lands this turn goes before one that must charge; a charge move stays only when it is all there is.
        if (out.any { (it.kind == Kind.ATTACK || it.kind == Kind.SPREAD) && !it.charging }) out.removeAll { it.charging }
        if ((faintThisTurn[m.pos] ?: 0.0) >= SWITCH_WHEN) ctx.view.bench.indices.filter { mySide(data, ctx.view.bench[it]) != null }.forEach { out += Cand(m, Kind.SWITCH, null, null, it) }
        return out
    }

    private class Value(var score: Double = 0.0, val lines: MutableList<Reason> = ArrayList())

    private fun evaluate(plan: List<Cand>): TurnIdea {
        val v = Value()
        // My Fake Out: the target flinches unless it protects, is immune or has Inner Focus.
        val flinch = HashMap<Int, Double>()
        for (c in plan.filter { it.kind == Kind.FAKE_OUT }) {
            val f = foeAt(c.target!!) ?: continue
            flinch[f.pos] = (fakeOutWorks(c.me, c.move!!, f)) * (1.0 - actionOf(f).protectP)
        }
        val land = { a: FoeAction -> (1.0 - a.protectP) * (1.0 - (flinch[a.foe.pos] ?: 0.0)) }

        // Who of mine acts, and the risk (spec 6.4: P(at least one of mine faints before acting), my Protects applied).
        val act = HashMap<Int, Double>()
        val faintBefore = HashMap<Int, Double>()
        for (c in plan) {
            if (c.kind == Kind.SWITCH) { act[c.me.pos] = 1.0; continue }
            if (c.kind == Kind.PROTECT) {
                act[c.me.pos] = 1.0
                // A Protect right after a Protect fails 2 times in 3: then it is as exposed as if it stayed in.
                if (c.me.mon.protectedLastTurn) faintBefore[c.me.pos] = (faintThisTurn[c.me.pos] ?: 0.0) * 2.0 / 3.0
                continue
            }
            val m = c.me
            val pr = ctx.myPriority(m, c.move)
            // Their Sucker Punch fails into my status move: it needs me to attack.
            val landOnMe = { a: FoeAction -> if (c.move?.category == "Status" && a.move?.id in NEEDS_FOE_ATTACK) 0.0 else land(a) }
            val fb = koChance(attacksOn(m.pos, m.side, landOnMe) { a, h -> before(a, h, m, pr) }, m.hp, m.mon.maxHp, m.sitrus)
            val flinched = actions.filter { it.fakeOut && m.pos in it.targets && fakeOutHits(it, m) }
                .fold(1.0) { keep, a -> keep * (1.0 - land(a) * a.foe.sets.indices.sumOf { h -> a.foe.sets[h].p * before(a, h, m, pr) }) }
            faintBefore[m.pos] = fb
            act[m.pos] = (1.0 - fb) * flinched
        }
        val loss = 1.0 - faintBefore.values.fold(1.0) { k, p -> k * (1.0 - p) }

        attackValues(plan, act, v)
        // A single-use effect on the same target counts once: a second Fake Out, Tailwind, Trick Room or Thunder Wave adds nothing.
        val used = HashSet<String>()
        for (c in plan) {
            val pAct = act[c.me.pos] ?: 1.0
            val once = when {
                c.kind == Kind.FAKE_OUT -> "fakeout:${c.target}"
                c.kind == Kind.SPEED -> "${c.move!!.id}:${c.target}"
                else -> null
            }
            if (once != null && !used.add(once)) continue
            when (c.kind) {
                Kind.PROTECT -> protectValue(c, plan, v)
                Kind.FAKE_OUT -> {
                    val f = foeAt(c.target!!) ?: continue
                    priorityBlockOn(c.me, c.move!!, f)?.let { by -> v.lines += Reason("advisor:fakeout:${f.pos}", "Fake Out fails on ${foeName(f)}: ${blockWords(by)}", 0.0, Tone.WARN) }
                    val worth = if (fakeOutWorks(c.me, c.move!!, f) > 0.0 && innerFocus(f, c.me) < INNER_FOCUS_P) W_FAKE_OUT * actionOf(f).threat * pAct else 0.0
                    v.score += worth
                    if (worth > 0) v.lines += Reason("advisor:fakeout:${f.pos}", "Fake Out on ${foeName(f)}: it can't attack this turn", worth, Tone.GOOD)
                }
                Kind.SPEED -> speedValue(c, pAct, v)
                Kind.ATTACK, Kind.SPREAD -> if (c.move!!.id in SPEED_DROP_MOVES) speedValue(c, pAct, v)
                Kind.STATUS -> {
                    val f = c.target?.let { foeAt(it) }
                    val by = f?.let { priorityBlockOn(c.me, c.move!!, it) ?: statusBlockOn(c.me, c.move, it) }
                    if (f != null && by != null) {
                        v.lines += Reason("advisor:status:${c.me.pos}", "${c.move!!.name} fails on ${foeName(f)}: ${blockWords(by)}", 0.0, Tone.WARN)
                        continue
                    }
                    v.score += W_STATUS * pAct
                    v.lines += Reason("advisor:status:${c.me.pos}", "${c.move!!.name}: support move", W_STATUS * pAct, Tone.INFO)
                }
                Kind.SWITCH -> switchValue(c, land, v)
            }
        }
        val penalty = W_RISK * loss
        v.score -= penalty
        if (loss >= LOW_RISK_BELOW) riskLine(plan, land, loss, penalty)?.let { v.lines += it }
        val reasons = v.lines.distinctBy { it.key }.withIndex().sortedWith(compareBy({ -kotlin.math.abs(it.value.points) }, { it.index })).take(3).map { it.value }
        return TurnIdea(plan.map { it.action }, v.score, riskOf(loss), loss, reasons, share)
    }

    /** Why my [move] fails on [f] for its priority, judged on its likeliest set; null when it lands. */
    private fun priorityBlockOn(m: Me, move: Move, f: Foe): String? = f.sets.maxByOrNull { it.p }?.let { ctx.myPriorityBlock(m, move, it) }

    /**
     * Why my status [move] does nothing to [f], judged on its likeliest set: Good as Gold ([goodAsGoldBlocks]), or a powder move on a
     * Grass type, Overcoat or Safety Goggles ([powderBlock]); null when it lands.
     */
    private fun statusBlockOn(m: Me, move: Move, f: Foe): String? = f.sets.maxByOrNull { it.p }?.let { s ->
        if (goodAsGoldBlocks(move, s.ability, m.ability)) GOOD_AS_GOLD
        else powderBlock(move, s.form.types, s.ability, s.set.item.takeUnless { f.mon.state.itemGone }, m.ability)
    }

    /**
     * "Armor Tail blocks priority", "its partner's Armor Tail blocks priority", "Psychic Terrain blocks priority", "Dark types ignore
     * Prankster moves", "Good as Gold blocks status moves", "Grass types ignore powder moves", "Overcoat ignores powder moves".
     */
    private fun blockWords(by: String): String = when (by) {
        PRANKSTER_DARK_BLOCK -> "Dark types ignore Prankster moves"
        PSYCHIC_TERRAIN_BLOCK -> "Psychic Terrain blocks priority"
        GOOD_AS_GOLD -> "Good as Gold blocks status moves"
        GRASS_POWDER_BLOCK -> "Grass types ignore powder moves"
        OVERCOAT, SAFETY_GOGGLES -> "${data.abilitiesById[by]?.name ?: data.itemsById[by]?.name ?: by} ignores powder moves"
        else -> allyBlocker(by)?.let { "its partner's ${data.abilitiesById[it]?.name ?: it} blocks priority" } ?: "${data.abilitiesById[by]?.name ?: by} blocks priority"
    }

    /**
     * 1 when my Fake Out can make [f] flinch (it hits, nothing stops the flinch), else the chance it can; 0 when immune. Inner Focus,
     * Shield Dust and a Covert Cloak stop the flinch ([cannotFlinch]), over the whole belief.
     */
    private fun fakeOutWorks(m: Me, move: Move, f: Foe): Double {
        if (f.sets.all { ctx.mine(m, move, it).effectiveness == 0.0 }) return 0.0
        return 1.0 - innerFocus(f, m)
    }

    /** The chance [f] can't flinch from my [m]'s Fake Out: its ability or its item (while it still holds one) stops it. */
    private fun innerFocus(f: Foe, m: Me) = f.mon.belief.sets.sumOf { w ->
        if (cannotFlinch(w.value.ability, w.value.item.takeUnless { f.mon.state.itemGone }, m.ability)) w.p else 0.0
    }

    /** A foe's Fake Out makes my [m] flinch unless it is immune (Ghost) or can't flinch (Inner Focus, Shield Dust, Covert Cloak). */
    private fun fakeOutHits(a: FoeAction, m: Me): Boolean =
        !cannotFlinch(m.ability, m.mon.slot.item.takeUnless { m.mon.itemGone }) && a.foe.sets.any { ctx.theirs(it, a.move!!, m.side).effectiveness > 0.0 }

    /** Progress and KO for every attack in [plan]; double-targeting is valued as one combined KO per foe. */
    private fun attackValues(plan: List<Cand>, act: Map<Int, Double>, v: Value) {
        class Hit(val c: Cand, val foe: Foe, val spread: Boolean)
        val hits = plan.flatMap { c ->
            when (c.kind) {
                Kind.ATTACK -> listOfNotNull(foeAt(c.target!!)?.let { Hit(c, it, false) })
                Kind.SPREAD -> foes.map { Hit(c, it, foes.size > 1) }
                else -> emptyList()
            }
        }.filter { h ->
            // Sucker Punch fails on a foe that isn't attacking: every move it is known or likely to use is a status move.
            val fails = h.c.move!!.id in NEEDS_FOE_ATTACK && suckerChance(h.foe) == 0.0
            if (fails) v.lines += Reason("advisor:hit:${h.c.me.pos}:${h.foe.pos}", "${h.c.move.name} fails on ${foeName(h.foe)}: it isn't attacking", 0.0, Tone.WARN)
            !fails
        }
        allyPenalty(plan, act, v)
        val spreadBest = LinkedHashMap<Cand, Triple<Foe, Double, Double>>() // per spread move: the foe it most likely KOs, that chance, summed points
        for (foe in foes) {
            val on = hits.filter { it.foe === foe }
            if (on.isEmpty()) continue
            val fa = actionOf(foe)
            val open = 1.0 - fa.protectP
            // A charge move lands next turn at best: half its worth now, so a hit that lands this turn wins.
            fun attack(h: Hit, set: Int, full: Boolean = false): Attack =
                dist(ctx.mine(h.c.me, h.c.move!!, foe.sets[set])).scaled((act[h.c.me.pos] ?: 1.0) * (if (h.c.charging && !full) CHARGE_WORTH else 1.0) *
                    if (h.c.move.id in NEEDS_FOE_ATTACK) suckerChance(foe) else 1.0)
            fun kos(which: List<Hit>, full: Boolean = false) = foe.sets.indices.sumOf { s ->
                val f = foe.sets[s]
                f.p * koChance(which.map { attack(it, s, full) }, f.hp, f.maxHp, f.sitrus)
            }
            val solo = on.map { kos(listOf(it)) }
            val together = if (on.size > 1) kos(on) else solo.first()
            val koValue = W_KO * together * fa.threat * open
            v.score += koValue
            on.forEachIndexed { i, h ->
                // Overkill: the partner already KOs this target (>= 0.9) and is the surer (or earlier) of the two.
                val partner = on.indices.filter { on[it].c.me !== h.c.me }
                val partnerKo = partner.maxOfOrNull { solo[it] } ?: 0.0
                val over = !h.spread && partnerKo >= OVERKILL_KO && (partnerKo > solo[i] || partner.first() < i)
                val prog = foe.sets.indices.sumOf { s -> foe.sets[s].p * progress(attack(h, s), foe.sets[s].hp) }
                val value = W_PROGRESS * prog * open * (if (over) OVERKILL else 1.0)
                v.score += value
                val points = value + W_KO * solo[i] * fa.threat * open
                if (h.spread) {
                    val prev = spreadBest[h.c]
                    spreadBest[h.c] = if (prev == null || solo[i] > prev.second) Triple(foe, solo[i], (prev?.third ?: 0.0) + points) else prev.copy(third = prev.third + points)
                } else {
                    val name = h.c.move!!.name
                    val text = if (foe.sets.all { ctx.mine(h.c.me, h.c.move, it).effectiveness == 0.0 }) "$name does nothing to ${foeName(foe)}"
                    else if (h.c.charging) kos(listOf(h), full = true).let { ko ->
                        "$name on ${foeName(foe)}: charges first" + if (ko >= 0.05) ", then ${chance(ko, shareOf(foe, h.c.me, h.c.move, ko))} to KO" else ""
                    }
                    else if (solo[i] >= 0.05) "$name on ${foeName(foe)}: ${chance(solo[i], shareOf(foe, h.c.me, h.c.move, solo[i]))} to KO"
                    else "$name on ${foeName(foe)}: about ${(prog * foe.mon.hpPercent).roundToInt()}% damage"
                    v.lines += Reason("advisor:hit:${h.c.me.pos}:${foe.pos}", text, points, if (points > 0.0) Tone.GOOD else Tone.WARN)
                }
            }
            if (on.map { it.c.me }.distinct().size > 1 && together > (solo.maxOrNull() ?: 0.0) + 0.05) {
                v.lines += Reason("advisor:double:${foe.pos}", "Double into ${foeName(foe)}: ${chance(together, foe.share)} KO together", koValue, Tone.GOOD)
            }
        }
        spreadBest.forEach { (c, t) ->
            val text = if (t.second >= 0.05) "${c.move!!.name} hits both: ${chance(t.second, t.first.share)} to KO ${foeName(t.first)}" else "${c.move!!.name} hits both foes"
            v.lines += Reason("advisor:spread:${c.me.pos}", text, t.third, Tone.GOOD)
        }
    }

    /**
     * The chance Sucker Punch lands on [f]: 0 when every move it is known or likely to use is a status move, [SUCKER_UNSURE] for a
     * support or setup set ([suckerPunchSure] false: it may use a status move instead), else 1.
     */
    private fun suckerChance(f: Foe): Double {
        val known = f.mon.belief.moves.filter { it.revealed || it.p >= LIKELY_MOVE_P }.mapNotNull { data.movesById[it.moveId] }
        if (known.isEmpty()) return 1.0
        val attacks = known.count { it.category != "Status" && it.id != FAKE_OUT }
        // Protect is the foe model's own chance; the other status moves are turns it may not attack.
        val support = known.count { it.category == "Status" && it.id !in PROTECT_MOVES } >= 2
        val setup = known.any { it.id in SETUP_MOVES }
        return when {
            attacks == 0 -> 0.0 // Fake Out alone goes first anyway: the target has moved, so Sucker Punch fails
            (support || setup) && !suckerPunchSure(attacks, setup) -> SUCKER_UNSURE
            else -> 1.0
        }
    }

    /** allAdjacent moves also hit my partner: - (40 P(partner faints) + 15 expected damage share) unless it is immune or protecting. */
    private fun allyPenalty(plan: List<Cand>, act: Map<Int, Double>, v: Value) {
        for (c in plan.filter { it.move?.target == "allAdjacent" && calcSupports(it.move) && ctx.field.doubles }) {
            val partner = plan.firstOrNull { it.me !== c.me && it.kind != Kind.PROTECT && it.kind != Kind.SWITCH }?.me ?: continue
            val d = ctx.intoPartner(c.me, c.move!!, partner)
            if (d.effectiveness == 0.0 || abilityTypeModifier(partner.ability, c.move.type) == 0.0) continue
            val a = dist(d).scaled(act[c.me.pos] ?: 1.0)
            val cost = W_ALLY_KO * koChance(listOf(a), partner.hp, partner.mon.maxHp, partner.sitrus) +
                W_ALLY_DAMAGE * expected(a) / partner.mon.maxHp.coerceAtLeast(1)
            v.score -= cost
            v.lines += Reason("advisor:ally:${c.me.pos}", "${c.move.name} also hits ${myName(partner)}", -cost, Tone.WARN)
        }
    }

    private fun protectValue(c: Cand, plan: List<Cand>, v: Value) {
        val m = c.me
        val faint = faintThisTurn[m.pos] ?: 0.0
        // The partner is likely to KO something this turn: Protect stalls for it.
        val partnerKo = plan.filter { it.me !== m && (it.kind == Kind.ATTACK || it.kind == Kind.SPREAD) }.maxOfOrNull { p ->
            foes.filter { p.kind == Kind.SPREAD || it.pos == p.target }.maxOfOrNull { f ->
                f.sets.sumOf { s -> s.p * koChance(listOf(dist(ctx.mine(p.me, p.move!!, s))), s.hp, s.maxHp, s.sitrus) }
            } ?: 0.0
        } ?: 0.0
        var value = W_PROTECT * faint + if (partnerKo >= PARTNER_KO) W_PROTECT_PARTNER else 0.0
        if (m.mon.protectedLastTurn) value /= 3.0
        v.score += value
        val text = if (faint >= 0.2) "${c.move!!.name}: ${myName(m)} is ${chance(faint, share).let { if (it == "likely") it else "$it likely" }} to faint first" else "${c.move!!.name}: ${myName(m)} is safe this turn"
        v.lines += Reason("advisor:protect:${m.pos}", text, value, Tone.GOOD)
    }

    /** Spec 6.4 speed control: pairs of mine against theirs that flip to me moving first, out of all pairs. */
    private fun speedValue(c: Cand, pAct: Double, v: Value) {
        val move = c.move!!
        val field = ctx.field
        val pairs = mine.flatMap { m -> foes.map { m to it } }
        if (pairs.isEmpty()) return
        fun theyFirst(m: Me, f: Foe, mySpeed: Int, theirSpeed: (Int) -> Int, tr: Boolean) =
            f.sets.indices.sumOf { h -> f.sets[h].p * ctx.theyFirst(0, 0, mySpeed, theirSpeed(h), tr) }
        val nowSpeed = { f: Foe -> { h: Int -> f.sets[h].speed } }
        val beforeP = pairs.map { (m, f) -> theyFirst(m, f, m.speed, nowSpeed(f), field.trickRoom) }
        val acc = (move.accuracy ?: 100) / 100.0
        val afterP: List<Double> = when (move.id) {
            TAILWIND -> if (field.myTailwind) {
                v.lines += Reason("advisor:speed:${c.me.pos}:${move.id}", "${move.name} is already up", 0.0, Tone.INFO)
                return
            } else pairs.map { (m, f) ->
                theyFirst(m, f, mySpeed(data, m.mon, field.copy(myTailwind = true)), nowSpeed(f), field.trickRoom)
            }
            TRICK_ROOM -> pairs.map { (m, f) -> theyFirst(m, f, m.speed, nowSpeed(f), !field.trickRoom) }
            THUNDER_WAVE -> {
                val target = foeAt(c.target!!) ?: return
                // Electric types can't be paralysed and Ground types are immune to Thunder Wave.
                if (target.mon.state.paralyzed || target.sets.first().form.types.any { it == "Electric" || it == "Ground" }) {
                    v.lines += Reason("advisor:speed:${c.me.pos}:${move.id}", "${move.name} can't paralyse ${foeName(target)}", 0.0, Tone.WARN)
                    return
                }
                // A Prankster Thunder Wave meets Armor Tail and the like, Psychic Terrain and Dark types; Good as Gold stops any.
                (priorityBlockOn(c.me, move, target) ?: statusBlockOn(c.me, move, target))?.let { by ->
                    v.lines += Reason("advisor:speed:${c.me.pos}:${move.id}", "${move.name} fails on ${foeName(target)}: ${blockWords(by)}", 0.0, Tone.WARN)
                    return
                }
                pairs.map { (m, f) ->
                    if (f !== target) theyFirst(m, f, m.speed, nowSpeed(f), field.trickRoom)
                    else theyFirst(m, f, m.speed, { h -> theirSpeed(data, f.sets[h].set, f.mon.state.copy(paralyzed = true), field, mega = true) }, field.trickRoom)
                }
            }
            else -> pairs.map { (m, f) ->
                theyFirst(m, f, m.speed, { h -> theirSpeed(data, f.sets[h].set, f.mon.state.copy(stage = f.mon.state.stage - 1), field, mega = true) }, field.trickRoom)
            }
        }
        val toMe = pairs.indices.sumOf { maxOf(0.0, beforeP[it] - afterP[it]) }
        val toThem = pairs.indices.sumOf { maxOf(0.0, afterP[it] - beforeP[it]) }
        val gain = if (move.id == TRICK_ROOM) toMe - toThem else toMe
        val value = W_SPEED * gain / pairs.size * pAct * (if (move.id == TAILWIND || move.id == TRICK_ROOM) 1.0 else acc)
        v.score += value
        val first = afterP.count { it < 0.5 }
        val on = c.target?.let { foeAt(it) }?.let { " on ${foeName(it)}" } ?: ""
        v.lines += Reason("advisor:speed:${c.me.pos}:${move.id}", "${move.name}$on: you move first in $first of ${pairs.size} matchups", value, if (value >= 0) Tone.GOOD else Tone.WARN)
    }

    private fun switchValue(c: Cand, land: (FoeAction) -> Double, v: Value) {
        val m = c.me
        val k: MyMon = ctx.view.bench[c.bench]
        // Coming in, its Intimidate goes off before their attacks land on it (the calc checks that Intimidate is its ability).
        val side = mySide(data, k)?.copy(intimidate = true) ?: return
        val entry = koChance(attacksOn(m.pos, side, land) { _, _ -> 1.0 }, k.hp, k.maxHp, k.slot.item == "sitrusberry" && !k.itemGone)
        // Takes half or less from each foe's best move.
        val worst = foes.map { f -> f.moves.maxOfOrNull { mv -> f.sets.sumOf { s -> val d = ctx.theirs(s, mv, side); s.p * expected(dist(d)) * 100.0 / d.defenderHp } } ?: 0.0 }
        val safe = worst.all { it <= 50.0 }
        val value = W_SWITCH * ((faintThisTurn[m.pos] ?: 0.0) - entry) + (if (safe) W_SWITCH_SAFE else 0.0) - SWITCH_TEMPO
        v.score += value
        val kName = name(k.slot.speciesId)
        val aimed = actions.filter { m.pos in it.targets && it.move != null }
        val immune = aimed.firstOrNull { a -> a.foe.sets.all { ctx.theirs(it, a.move!!, side).effectiveness == 0.0 } }
        val text = if (immune != null) {
            val ability = k.slot.ability?.takeIf { abilityTypeModifier(it, immune.move!!.type) == 0.0 }?.let { data.abilitiesById[it]?.name ?: it }
            "Switch to $kName: immune to ${immune.move!!.name}" + (ability?.let { " ($it)" } ?: "")
        } else "Switch to $kName: takes about ${worst.maxOrNull()?.roundToInt() ?: 0}% from their best attack"
        v.lines += Reason("advisor:switch:${m.pos}:${c.bench}", text, value, if (value >= 0) Tone.GOOD else Tone.WARN)
    }

    /** "Risky: Dragapult is likely faster (88%) and can KO Garchomp": the foe most likely to KO one of mine before it acts. */
    private fun riskLine(plan: List<Cand>, land: (FoeAction) -> Double, loss: Double, penalty: Double): Reason? {
        var best: Triple<FoeAction, Me, Pair<Double, Double>>? = null
        for (c in plan) {
            if (c.kind == Kind.SWITCH || c.kind == Kind.PROTECT) continue
            val m = c.me
            val pr = ctx.myPriority(m, c.move)
            for (a in actions.filter { m.pos in it.targets && it.move != null }) {
                val first = firstOverAll(a, m, pr)
                val ko = koChance(listOfNotNull(foeAttack(a, m.side, land(a)) { 1.0 }), m.hp, m.mon.maxHp, m.sitrus)
                if (best == null || first * ko > best.third.first * best.third.second) best = Triple(a, m, first to ko)
            }
        }
        val (a, m, fk) = best ?: return null
        // "can KO" only when it is likely; otherwise the chance is named as small.
        // The odds of a KO from their top sets, checked against the sets left out (as the live calcs); never "likely ... (likely)".
        val share = if (a.foe.share < 1.0 && fk.second >= 0.9 && a.move != null &&
            ctx.survivors(a.foe, a.move, theyDefend = false).all { f -> koOnce(ctx.theirs(f, a.move, m.side), m.hp, m.sitrus) >= 1 - 1e-9 }) 1.0 else a.foe.share
        val koWord = chance(fk.second, share)
        val threat = when {
            fk.second < LIKELY_KO -> "has a small chance (${pct(fk.second)}) to KO ${myName(m)}"
            koWord == "likely" -> "is likely to KO ${myName(m)}"
            else -> "can KO ${myName(m)} ($koWord)"
        }
        // Who is faster counts every set, so it is a plain percent.
        val text = if (fk.first >= 0.5) "Risky: ${foeName(a.foe)} is likely faster (${pct(fk.first)}) and $threat" else "Risky: ${foeName(a.foe)} $threat"
        return Reason("advisor:risk", text, -penalty, if (riskOf(loss) == Risk.HIGH) Tone.BAD else Tone.WARN)
    }

    private companion object {
        val TARGETED = setOf("normal", "any", "adjacentFoe", "randomNormal")
    }
}
