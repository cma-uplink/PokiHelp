package app.pokihelp.core.domain.pro.advisor

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.choiceLocked
import app.pokihelp.core.domain.pro.FAKE_OUT
import app.pokihelp.core.domain.pro.PROTECT_MOVES
import app.pokihelp.core.domain.pro.live.BattleContext
import app.pokihelp.core.domain.pro.live.Foe
import app.pokihelp.core.domain.pro.live.Me
import app.pokihelp.core.domain.pro.live.accuracyOf
import app.pokihelp.core.domain.pro.live.koOnce
import app.pokihelp.core.domain.pro.live.meanDamage

/** A foe protects with this chance when Protect is revealed or likely (spec 6.3). */
const val FOE_PROTECT_P = 0.25
/** Listed moves at least this likely count as something the foe will do (Protect, Fake Out). */
const val LIKELY_MOVE_P = 0.5

/**
 * What one foe does this turn under spec 6.3: one attack ([move]) into [targets] (my positions; all of them for a spread move), or
 * Protect with [protectP]. [fakeOut]: the attack is Fake Out on its first turn out (my target can't move).
 * [threat] = 0.5 + min(1, its expected best damage fraction into my actives).
 */
class FoeAction(val foe: Foe, val move: Move?, val targets: List<Int>, val protectP: Double, val fakeOut: Boolean, val threat: Double)

/** Chance a foe uses [moveId]: 1 when revealed, else its listed p'. */
fun knownP(foe: Foe, moveId: String): Double = foe.mon.belief.moves.firstOrNull { it.moveId == moveId }?.let { if (it.revealed) 1.0 else it.p } ?: 0.0

/** Expected damage (percent of max HP, misses counted) and KO chance of a foe's [move] into my [m]. */
fun foeHit(ctx: BattleContext, foe: Foe, move: Move, m: Me): Pair<Double, Double> {
    var pct = 0.0
    var ko = 0.0
    for (f in foe.sets) {
        val d = ctx.theirs(f, move, m.side)
        pct += f.p * meanDamage(d) * accuracyOf(d) * 100.0 / d.defenderHp
        ko += f.p * koOnce(d, m.hp, m.sitrus) * accuracyOf(d)
    }
    return pct to ko
}

/** Spec 6.3 for every active foe. */
fun foeActions(ctx: BattleContext, checkCancel: () -> Unit = {}): List<FoeAction> {
    val mine = ctx.me.filterNotNull()
    return ctx.foes.filterNotNull().map { foe ->
        checkCancel()
        // Best move per target by expected percent; the target is where that move's KO chance is highest.
        val perTarget = mine.mapNotNull { m ->
            foe.moves.map { mv -> Triple(mv, foeHit(ctx, foe, mv, m), m) }.maxWithOrNull(compareBy { it.second.first })
        }
        val threat = 0.5 + minOf(1.0, mine.maxOfOrNull { m ->
            perTarget.firstOrNull { it.third === m }?.let { it.second.first / m.hpPercent.coerceAtLeast(1.0) } ?: 0.0
        } ?: 0.0)
        val fake = ctx.data.movesById[FAKE_OUT]
        val protects = foe.mon.protectedLastTurn.not() && PROTECT_MOVES.any { knownP(foe, it) >= LIKELY_MOVE_P }
        if (fake != null && foe.mon.firstTurnOut && knownP(foe, FAKE_OUT) >= LIKELY_MOVE_P && mine.isNotEmpty()) {
            val target = mine.maxWith(compareBy<Me> { foeHit(ctx, foe, fake, it).first }.thenByDescending { it.pos })
            FoeAction(foe, fake, listOf(target.pos), 0.0, true, threat)
        } else {
            val pick = perTarget.maxWithOrNull(compareBy<Triple<Move, Pair<Double, Double>, Me>>({ it.second.second }, { it.second.first }).thenByDescending { it.third.pos })
            val targets = when {
                pick == null -> emptyList()
                ctx.field.doubles && pick.first.target in SPREAD_TARGETS -> mine.map { it.pos }
                else -> listOf(pick.third.pos)
            }
            // A Choice item holder can't Protect and attack (choiceLocked): Protect counts only for the sets without one.
            val free = foe.mon.belief.sets.sumOf { w -> if (choiceLocked(w.value.item, foe.mon.state.itemGone)) 0.0 else w.p }
            FoeAction(foe, pick?.first, targets, if (protects) FOE_PROTECT_P * free else 0.0, false, threat)
        }
    }
}
