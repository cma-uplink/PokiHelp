package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.PINCH
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.matchupOf

/**
 * One side's opening move in a duel: turns to KO (null above [MAX_HITS]) and the mean damage it really does on turn 1, at the HP it
 * has left when it acts. [foeHp]: the target's HP percent after turn 1, 0 when it fell, at least 1 while it stands (Focus Sash).
 */
data class DuelHit(val moveId: String, val uses: Int?, val mean: Double, val priority: Int, val foeHp: Int = 100)

/**
 * a against b (spec 5.3). [order]: who acts first on turn 1. [decided]: who acts first on the turn that decides it, when both
 * need as many turns (a priority move can finish what a stronger one started); else [order]. [finish]: the move that one used then,
 * only when [decided] differs from [order]. [value]: 1 wins, 0.5 speed tie, 0 loses.
 */
data class DuelResult(
    val mine: DuelHit?, val theirs: DuelHit?, val order: Order, val matchup: Matchup, val decided: Order = order, val finish: DuelHit? = null,
) {
    val value: Double get() = cellValue(matchup)
}

fun cellValue(m: Matchup): Double = when (m) { Matchup.WINS -> 1.0; Matchup.SPEED_TIE -> 0.5; Matchup.LOSES -> 0.0 }

/** Moves that get weaker as their user loses HP: worth full power only to a Pokémon that moves before it is hit. */
val FALLING_MOVES = setOf("eruption", "waterspout", "dragonenergy")
private val USER_HP_MOVES = FALLING_MOVES + setOf("flail", "reversal")
private val TARGET_HP_MOVES = setOf("hardpress", "crushgrip", "wringout", "brine")

/**
 * Doubles rule: the foe's partner can hit too. For [FALLING_MOVES] the user is taken to lose half a hit more than its duel foe
 * deals, because two foes pick between two targets. Other moves do not depend on it, so the duel itself stays one on one.
 */
const val PARTNER_HIT = 0.5

/** Abilities the plain duel knows: the ones that turn on HP, and Mold Breaker, which ignores them. */
private val HP_ABILITIES = PINCH.keys + MOLD_BREAKERS + setOf("multiscale", "shadowshield", "sturdy", "defeatist")

/** One side of a [Duel]. [battler] already carries the foe's Intimidate; its [Battler.hpPercent] is the HP it starts with. */
class Fighter(val battler: Battler, moves: List<Move>, val sitrus: Boolean) {
    val moves: List<Move> = moves.filter {
        it.id !in DUEL_SKIPS && it.category != "Status" && (it.power > 0 || it.id in USER_HP_MOVES || it.id in TARGET_HP_MOVES)
    }
}

/**
 * Two Pokémon trading their best moves turn by turn with mean damage. Each turn both pick the move that does most at the HP they
 * will have when they act, so the one that moves second pays for the hit it takes first: Eruption shrinks, Flail grows, and
 * Multiscale, Focus Sash, Sturdy and a resist berry work once. Damage that does not depend on HP is worked out once.
 */
class Duel(private val data: GameData, private val a: Fighter, private val b: Fighter, private val field: Field) {
    /** One move at full HP: damage of the first use and of later ones, and whether the target holds on at 1 HP. */
    private class Strike(val move: Move, val first: Double, val later: Double, val heldOn: Boolean)

    private fun strike(from: Battler, to: Battler, move: Move): Strike {
        val d = calcMoveDamage(from, to, move, field, data.typeChart)
        return Strike(move, d.hits.sumOf { it.rolls.average() }, d.later.sumOf { it.rolls.average() }, (d.sash || d.sturdy) && d.hits.size == 1)
    }

    private inner class Side(val me: Fighter, val foe: Fighter) {
        val strikes = me.moves.map { strike(me.battler, foe.battler, it) }

        /** The best move when the user has [hp] and the target [target] of its HP (1.0 is full); [fresh]: the target was not hit yet. */
        fun best(hp: Double, falling: Double, target: Double, fresh: Boolean, usable: (Move) -> Boolean = { true }): Pair<Strike, Double>? {
            var top: Pair<Strike, Double>? = null
            for (s in strikes) {
                if (!usable(s.move)) continue
                val mine = percent(if (s.move.id in FALLING_MOVES) falling else hp)
                val theirs = percent(target)
                val ability = me.battler.ability
                val depends = mine < 100 && (s.move.id in USER_HP_MOVES || PINCH[ability] == s.move.type && mine * 3 <= 100 || ability == "defeatist" && mine <= 50) ||
                    theirs < 100 && s.move.id in TARGET_HP_MOVES
                val now = if (depends) strike(me.battler.copy(hpPercent = mine), foe.battler.copy(hpPercent = theirs), s.move) else s
                val damage = if (fresh) now.first else now.later
                val cur = top
                if (damage > 0.0 && (cur == null || damage > cur.second || damage == cur.second && s.move.id < cur.first.move.id)) top = now to damage
            }
            return top
        }
    }

    private val mine = Side(a, b)
    private val theirs = Side(b, a)

    /**
     * What each side has been through: HP left (may pass 0, so the hits needed can still be counted) and the damage taken.
     * One that starts hurt was hit already: Focus Sash, Sturdy and Multiscale are spent, but a berry it still holds is not.
     */
    private class Body(val fighter: Fighter) {
        val full = fighter.battler.stats.hp.toDouble()
        var left = full * fighter.battler.hpPercent.coerceIn(1, 100) / 100.0
        var taken = 0.0
        /** Hits taken in this duel: the first one meets a resist berry. */
        var hits = 0
        private val whole = fighter.battler.hpPercent >= 100
        /** Sitrus heals a quarter once HP falls to half; at half or less from the start it was eaten already. */
        private var sitrus = fighter.sitrus && left > full / 2
        val hp get() = left / full
        /** Focus Sash or Sturdy can still hold it on at 1 HP. */
        val canHoldOn get() = whole && hits == 0
        /** HP left in percent: 0 when out, at least 1 while it stands. */
        val percentLeft get() = if (left <= 0) 0 else (left * 100 / full).toInt().coerceIn(1, 100)
        fun after(damage: Double) = (left - damage) / full
        fun falling(partner: Double, extra: Double = 0.0) = (left - extra - partner * (taken + extra)) / full
        /** True when this hit takes it out. */
        fun take(damage: Double, heldOn: Boolean): Boolean {
            val holds = heldOn && canHoldOn
            val alive = left > 0
            left -= damage
            taken += damage
            hits++
            if (holds && left <= 0) left = 1.0
            if (sitrus && left > 0 && left <= full / 2) { left += full / 4; sitrus = false }
            return alive && left <= 0
        }
    }

    private class Run(val mine: DuelHit?, val theirs: DuelHit?, val order: Order, val matchup: Matchup, val decided: Order, val finish: DuelHit?)

    /** [speedA], [speedB]: final Speeds; [reversed]: Trick Room; [priority]: a move's priority for side a (true) or b at an HP share. */
    fun result(speedA: Int, speedB: Int, reversed: Boolean = false, priority: (Move, Boolean, Double) -> Int = { m, _, _ -> m.priority }): DuelResult {
        val speed = orderOf(speedA, speedB, reversed)
        if (speed != Order.TIE) return run(speed == Order.FIRST, priority).let { DuelResult(it.mine, it.theirs, it.order, it.matchup, it.decided, it.finish) }
        // A Speed tie is a coin flip: it only counts as one when the flip decides the duel.
        val (won, lost) = run(true, priority) to run(false, priority)
        if (won.order == lost.order) return DuelResult(won.mine, won.theirs, won.order, won.matchup, won.decided, won.finish) // priority decides turn 1 either way
        return DuelResult(lost.mine, lost.theirs, Order.TIE, if (won.matchup == lost.matchup) won.matchup else Matchup.SPEED_TIE)
    }

    private fun run(fasterIsA: Boolean, priority: (Move, Boolean, Double) -> Int): Run {
        val partner = if (field.doubles) PARTNER_HIT else 0.0
        val bodies = Body(a) to Body(b)
        var opening: Pair<DuelHit?, DuelHit?> = null to null
        var openOrder = Order.FIRST
        var usesA: Int? = null
        var usesB: Int? = null
        var last = Order.FIRST
        var finish: DuelHit? = null
        for (turn in 1..MAX_HITS) {
            fun body(isA: Boolean) = if (isA) bodies.first else bodies.second
            fun side(isA: Boolean) = if (isA) mine else theirs
            fun prio(s: Pair<Strike, Double>?, isA: Boolean) = s?.let { priority(it.first.move, isA, body(isA).hp) } ?: 0
            fun pick(isA: Boolean, extra: Double = 0.0, usable: (Move) -> Boolean = { true }) =
                side(isA).best(body(isA).after(extra), body(isA).falling(partner, extra), body(!isA).hp, body(!isA).hits == 0, usable)
            val (wantA, wantB) = pick(true) to pick(false)
            val (pa, pb) = prio(wantA, true) to prio(wantB, false)
            var aFirst = if (pa != pb) pa > pb else fasterIsA
            var lead = if (aFirst) wantA else wantB
            // The second one knows it will be hit first: it plans for the HP it will have, or takes a priority move that gets in before.
            val hit = lead?.second ?: 0.0
            val leadPriority = prio(lead, aFirst)
            // Knocked out before it acts (no Sash or Sturdy to hold on): only a move that gets in first is left.
            val falls = body(!aFirst).after(hit) <= 0.0 && !(lead?.first?.heldOn == true && body(!aFirst).canHoldOn)
            val slow = if (falls) null else pick(!aFirst, hit) { priority(it, !aFirst, body(!aFirst).hp) <= leadPriority }
            val quick = pick(!aFirst) { priority(it, !aFirst, body(!aFirst).hp) > leadPriority }
            var reply = if (quick != null && quick.second > (slow?.second ?: 0.0)) quick else slow
            if (reply != null && reply === quick) {
                aFirst = !aFirst
                val first = reply
                reply = pick(!aFirst, first.second) { priority(it, !aFirst, body(!aFirst).hp) <= priority(first.first.move, aFirst, 1.0) }
                lead = first
            }
            val (hitA, hitB) = if (aFirst) lead to reply else reply to lead
            last = if (aFirst) Order.FIRST else Order.LAST
            if (turn == 1) {
                openOrder = last
                // One that falls before it acts still names the move it wanted, with no KO: the page shows it as "falls first".
                val (shownA, shownB) = (hitA ?: wantA.takeIf { falls && !aFirst }) to (hitB ?: wantB.takeIf { falls && aFirst })
                opening = shownA?.let { DuelHit(it.first.move.id, null, it.second, prio(it, true)) } to shownB?.let { DuelHit(it.first.move.id, null, it.second, prio(it, false)) }
            }
            if (hitA != null && bodies.second.take(hitA.second, hitA.first.heldOn) && usesA == null) usesA = turn
            if (hitB != null && bodies.first.take(hitB.second, hitB.first.heldOn) && usesB == null) usesB = turn
            if (turn == 1) opening = opening.first?.copy(foeHp = bodies.second.percentLeft) to opening.second?.copy(foeHp = bodies.first.percentLeft)
            if (usesA != null && usesB != null) {
                if (usesA == usesB && last != openOrder) finish = lead?.let { DuelHit(it.first.move.id, turn, it.second, prio(it, aFirst)) }
                break
            }
            if (hitA == null && hitB == null) break
        }
        // Equal turns: the order on the turn both fall decides.
        val end = matchupOf(usesA, usesB, last)
        val decided = if (usesA != null && usesA == usesB) last else openOrder
        return Run(opening.first?.copy(uses = usesA), opening.second?.copy(uses = usesB), openOrder, end, decided, finish)
    }

    private fun percent(share: Double) = (share * 100).toInt().coerceIn(1, 100)
}

/** The calc's battler of [m] facing [foe], with the abilities that turn on HP. */
private fun fighter(m: Member, foe: Member): Fighter =
    Fighter((if (foe.ability == INTIMIDATE) m.attackerIntimidated else m.attacker).copy(ability = m.ability?.takeIf { it in HP_ABILITIES }), m.moves, m.slot.item == "sitrusberry")

/**
 * Member [a] against member [b]: higher priority of the two best moves goes first, else Speed (Scarf counted). Mean damage, not
 * the exact KO program: the search runs tens of thousands of duels (Ruling in the spec).
 */
fun duel(data: GameData, a: Member, b: Member, doubles: Boolean, trickRoom: Boolean = false): DuelResult =
    Duel(data, fighter(a, b), fighter(b, a), Field(doubles = doubles)).result(a.speed, b.speed, trickRoom)
