package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.inWords

/**
 * What one change does in real matchups (owner 2026-12-26: "reasons only from real matchups"): the top threats the changed slot now
 * beats in the duel calc and the ones it no longer beats, each with the calc fact behind it ("Beats Sneasler: OHKO with Psychic, its
 * Dire Claw needs 3 hits"). A threat's moves are the moves of its live top set (its 4 most used). [fixesTop]: it gives the team an
 * answer to a top-[TOP_FIX] threat it had fewer than 2 answers to. [gainLines] and [costLines] are each line, strongest first.
 */
class MatchupFacts(
    val gainLines: List<String>, costs: () -> List<Pair<Int, String>>, val fixesTop: Boolean, private val wonTop: Int? = null,
    /** How many top threats were read (the user's Top N): the no-cost line names it. */
    val top: Int = SCORED_THREATS,
) {
    /** Read only when shown: each takes two duels per threat, and the search asks only [hasFact]. Each with its threat's usage place. */
    private val costs: List<Pair<Int, String>> by lazy(LazyThreadSafetyMode.NONE, costs)
    val costLines: List<String> get() = costs.map { it.second }
    val hasFact: Boolean get() = gainLines.isNotEmpty()
    /** "Loses: no top-50 matchup" for this many threats. */
    val noCost: String get() = noCost(top)

    /**
     * True when the change loses a matchup to a more used threat than any it wins (coordinator 2026-12-27: Primarina's Defense moved to
     * Sp. Atk beat Kingambit but let the #1 Sneasler OHKO it). Fit puts such a change back.
     */
    val outweighed: Boolean get() = costs.minOfOrNull { it.first }?.let { lost -> wonTop == null || lost < wonTop } ?: false

    /** "Beats their Sneasler: …\nLoses: their Urshifu (…)": [extra] notes (a Mega trade, a job kept), up to two gains, up to two costs. */
    fun reason(extra: List<String> = emptyList()): String =
        (extra + gainLines.take(MAX_GAIN_LINES) + costLines.take(MAX_COST_LINES).ifEmpty { listOf(noCost) }).joinToString("\n")
}

/** Cost lines on one change at most (coordinator 2026-12-27: defensive losses show too). */
private const val MAX_COST_LINES = 2
/**
 * Speeds closer than this share of the foe's Speed are no sure order (coordinator 2026-12-27): another common spread flips them, so
 * no "you move first" and no win claimed on it.
 */
private const val SPEED_MARGIN = 0.05
/** A duel won in more hits than this is no reason: a 4HKO "win" in doubles is a partner's KO. */
private const val DUEL_LINE_HITS = 3
/** Speeds within this many points are close whatever the share. */
private const val SPEED_MARGIN_MIN = 3

/** Threats whose new answer counts as fixing a real loss: the most used ten. */
const val TOP_FIX = 10
/** Gain lines on one change at most: the row stays three short lines. */
private const val MAX_GAIN_LINES = 2
/** The cost line when the change loses no duel the old set or Pokémon won, against the top [n] (the user's Top N). */
fun noCost(n: Int): String = "Loses: no top-$n matchup"

/** True for a [noCost] line at any Top N. */
fun isNoCost(line: String): Boolean = NO_COST_LINE.matches(line)

private val NO_COST_LINE = Regex("""Loses: no top-\d+ matchup""")

/**
 * The duel flips of slot [slot] from [beforeTeam] to [afterTeam] against the brain's top threats, read under the team's own Trick
 * Room when it sets one. Gains where the team had fewer than 2 answers come first; [bench] lines (a Speed line, a hit survived) are
 * calc facts too and lead. A loss is any downgrade (a win to a speed tie or a loss, a tie to a loss), both ways: a threat that now
 * KOs the slot sooner counts as much as one the slot no longer KOs (coordinator 2026-12-27).
 */
fun matchupFacts(b: DefaultTeamBrain, beforeTeam: List<TeamSlot>, afterTeam: List<TeamSlot>, slot: Int, bench: List<String> = emptyList()): MatchupFacts {
    val th = b.threats
    val m1 = b.member(afterTeam[slot]) ?: return MatchupFacts(bench, { emptyList() }, false, top = b.threats.size)
    val m0 = b.member(beforeTeam[slot])
    val ms0 = b.membersOf(beforeTeam)
    val ms1 = b.membersOf(afterTeam)
    val tr0 = ms0.any { Role.TRICK_ROOM in it.roles }
    val tr1 = ms1.any { Role.TRICK_ROOM in it.roles }
    val c0 = m0?.cellsOn(ms0, tr0, b.doubles)
    val c1 = m1.cellsOn(ms1, tr1, b.doubles)
    val a0 = b.scorer.answers(ms0)
    val a1 = b.scorer.answers(ms1)
    fun v0(k: Int) = c0?.getOrElse(k) { 0.0 } ?: 0.0
    fun v1(k: Int) = c1.getOrElse(k) { 0.0 }
    val won = th.indices.filter { beats(v1(it)) && !beats(v0(it)) }
    val lost = th.indices.filter { answerOf(v0(it)) > answerOf(v1(it)) }
    val gainsAt = won.sortedWith(compareBy({ if (a0[it] < 2.0) 0 else 1 }, { it })).mapNotNull { k ->
        beatsLine(b, m1, th[k], tr1)?.let { k to it + (m0?.let { old -> alsoNote(b.data, old, m1, th[k], b.doubles, tr0 && old.slow, tr1 && m1.slow) } ?: "") }
    }
    val gains = gainsAt.map { it.second }
    // A top threat that newly OHKOs the slot is a loss too, even where the old slot lost the duel anyway (Swampert's 4× Grass weakness).
    val costs = {
        val down = lost.sortedWith(compareBy({ if (a1[it] < 2.0) 0 else 1 }, { it }))
        val newOhko = if (m0 == null) emptyList() else th.indices.filter { k ->
            k !in lost && bestDuelHit(b.data, th[k], m1, b.doubles)?.uses == 1 && (bestDuelHit(b.data, th[k], m0, b.doubles)?.uses ?: Int.MAX_VALUE) > 1
        }
        (down + newOhko).map { k -> k to lostLine(b, m0!!, m1, th[k], tr0, tr1) }
    }
    // A real fix moves the threat's answer level (none to one, or thin to two or more): a speed-tie half answer is not one.
    // One that rests on which set the foe runs also needs its line: a fix nobody can name is no reason.
    val fixesTop = won.any { it < TOP_FIX && (th[it].foeSets.size < 2 || gainsAt.any { (k, _) -> k == it }) && answerLevel(a1[it]) > answerLevel(a0[it]) }
    return MatchupFacts(bench + gains, costs, fixesTop, gainsAt.minOfOrNull { it.first }, b.threats.size)
}

/**
 * "Beats Sneasler: OHKO with Psychic, its Dire Claw needs 3 hits". When both need the same hits the win rests on order, read from the
 * real duel under the team's mode ([tr]: Trick Room reverses Speed, priority still first): "2HKO each, you move first (Speed 45 vs
 * 85 under Trick Room)" or "…: priority". Speeds within [SPEED_MARGIN] are no sure order: null then, as without a KO.
 */
internal fun beatsLine(b: DefaultTeamBrain, m: Member, th: Member, tr: Boolean, weather: app.pokihelp.core.domain.damage.Weather? = null): String? {
    val d = duel(b.data, m, th, b.doubles, teamWeather = weather, charging = true)
    val mine = d.mine ?: return null
    val uses = mine.uses?.takeIf { it <= DUEL_LINE_HITS } ?: return null
    val theirs = d.theirs
    val move = (b.data.movesById[mine.moveId]?.name ?: mine.moveId) + hitNote(mine)
    // Their move is named only when players run it ([liveMove]); else only how many hits it takes.
    val theirMove = theirs?.moveId?.takeIf { liveMove(b, th, it) }?.let { "its ${b.data.movesById[it]?.name ?: it}${hitNote(theirs)}" } ?: "it"
    val tail = when {
        theirs?.uses == null -> "it can't KO back"
        theirs.uses == uses -> orderTail(d, m, th, mine, theirs, if (tr) d.trOrder else d.order, tr)?.let { "it ${koWord(uses)}s back, but $it" } ?: return null
        theirs.uses < uses -> return null
        else -> "$theirMove needs ${theirs.uses} ${if (theirs.uses == 1) "hit" else "hits"}"
    }
    return "Beats their ${th.name}: ${koWord(uses)} with $move, $tail" + exceptNote(b.data, m, th, b.doubles, tr, weather)
}

/** "you move first (Speed 45 vs 85 under Trick Room)", "you move first: priority", or null when [m] does not surely move first. */
private fun orderTail(d: DuelResult, m: Member, th: Member, mine: DuelHit, theirs: DuelHit, order: Order, tr: Boolean): String? {
    if (order != Order.FIRST) return null
    if (mine.priority > theirs.priority) return "you move first: priority"
    // The duel's own Speeds: weather speed abilities and Unburden counted.
    val a = d.mySpeed.takeIf { it > 0 } ?: m.speed
    val b = d.theirSpeed.takeIf { it > 0 } ?: th.speed
    if (closeSpeeds(a, b)) return null
    return "you move first (Speed $a vs $b${if (tr) " under Trick Room" else ""})"
}

/** True when the two Speeds are too close for a sure order ([SPEED_MARGIN]). */
internal fun closeSpeeds(a: Int, b: Int): Boolean = kotlin.math.abs(a - b) <= maxOf(SPEED_MARGIN_MIN, (maxOf(a, b) * SPEED_MARGIN).toInt())

/**
 * What the change gives up against [th], from the side that got worse (coordinator 2026-12-27). Defensive first: "Loses: their
 * Rillaboom (its Grassy Glide OHKOs Swampert; Primarina took 3 hits)"; then offensive: "Loses: their Farigiraf (was a 2HKO with Dark
 * Pulse, now 3 hits)"; then order: "now a speed tie", "now moves second"; else the set that turns it:
 * "Loses: their Garchomp with Choice Scarf (22% of sets)".
 */
private fun lostLine(b: DefaultTeamBrain, old: Member, new: Member, th: Member, tr0: Boolean, tr1: Boolean): String {
    val d0 = duel(b.data, old, th, b.doubles)
    val d1 = duel(b.data, new, th, b.doubles)
    fun name(id: String) = b.data.movesById[id]?.name ?: id
    fun hits(n: Int) = if (n == 1) "1 hit" else "$n hits"
    val same = old.id == new.id
    val head = "Loses: their ${th.name}"
    // A mirror match reads "OHKOs yours", not "their Gholdengo's Shadow Ball OHKOs Gholdengo".
    val newName = if (new.name == th.name) "yours" else new.name
    val oldName = if (old.name == th.name) "yours" else old.name
    val foe0 = d0.theirs?.uses
    val foe1 = d1.theirs?.uses
    if (d1.theirs != null && foe1 != null && (foe0 == null || foe1 < foe0)) {
        val by = d1.theirs.moveId.takeIf { liveMove(b, th, it) }?.let { "its ${name(it)}${hitNote(d1.theirs)}" } ?: "it"
        val was = when {
            same -> if (foe0 == null) "was no KO" else "was ${hits(foe0)}"
            foe0 == null -> "$oldName took no KO"
            else -> "$oldName took ${hits(foe0)}"
        }
        return "$head ($by ${koWord(foe1)}s $newName${if (same) " now" else ""}; $was)"
    }
    val mine0 = d0.mine?.takeIf { it.uses != null }
    val mine1 = d1.mine?.uses
    if (mine0 != null && (mine1 == null || mine1 > mine0.uses!!)) {
        val ko = koWord(mine0.uses)
        val now = when {
            mine1 == null -> if (same) "now no KO" else "$newName can't KO it"
            same -> "now ${hits(mine1)}"
            else -> "$newName needs ${hits(mine1)}"
        }
        return "$head (was ${if (ko.startsWith("O")) "an" else "a"} $ko with ${name(mine0.moveId)}${hitNote(mine0)}, $now)"
    }
    if ((if (tr1 && new.slow) d1.trValue else d1.value) == 0.5) return "$head (now a speed tie)"
    val o0 = if (tr0) d0.trOrder else d0.order
    val o1 = if (tr1) d1.trOrder else d1.order
    if (o1 == Order.LAST && o0 != Order.LAST) {
        // A foe that strikes first through priority is no faster: Pelipper outspeeds Kingambit and still takes Sucker Punch first.
        val theirs = d1.theirs
        if (theirs != null && theirs.priority > (d1.mine?.priority ?: 0)) {
            val by = theirs.moveId.takeIf { liveMove(b, th, it) }?.let { "its ${name(it)}" } ?: "it"
            return "$head ($by hits first: priority)"
        }
        val a = d1.mySpeed.takeIf { it > 0 } ?: new.speed
        val c = d1.theirSpeed.takeIf { it > 0 } ?: th.speed
        return "$head (now moves second: Speed $a vs $c${if (tr1) " under Trick Room" else ""})"
    }
    val turned = worseSets(b.data, old, new, th, b.doubles, tr0 && old.slow, tr1 && new.slow)
    return if (turned.isEmpty()) head else "$head with $turned"
}

/**
 * A move counts as a threat's only when players run it: among its 4 most used moves and on at least this share of its live sets
 * (owner 2026-12-26: Farigiraf's Thunderbolt, on 29% of sets and 5th, does not make it an Electric attacker).
 */
const val LIVE_MOVE_SHARE = 0.4

/** True when [th]'s players run [moveId]: in its live top 4 at [LIVE_MOVE_SHARE] or more (any move of its set without usage data). */
internal fun liveMove(b: DefaultTeamBrain, th: Member, moveId: String): Boolean {
    val usage = b.rawBuilds.usageOf(th.slot) ?: return moveId in th.moveIds
    return usage.moves.sortedByDescending { it.second }.take(4).any { it.first.id == moveId && it.second >= LIVE_MOVE_SHARE }
}

/** True when [th] runs a [type] attack players use ([liveMove]). */
internal fun usesLive(b: DefaultTeamBrain, th: Member, type: String): Boolean = th.damaging.any { it.type == type && liveMove(b, th, it.id) }

/**
 * A weak-spot line in battle terms: "Sneasler and Glimmora hit 3 of your 6 with super-effective Poison", naming only threats that run
 * such a move on [LIVE_MOVE_SHARE] of their sets; "3 of your 6 weak to Poison" when none does. Null for any other line.
 */
fun battleWeakLine(brain: TeamBrain, team: List<TeamSlot>, r: Reason): String? {
    if (!r.key.startsWith("weak:")) return null
    val type = r.key.split(':').getOrNull(1) ?: return null
    val b = brain as? DefaultTeamBrain ?: return null
    val ms = b.membersOf(team)
    val weak = ms.count { it.takesFrom(type) > 1.0 }
    val by = b.scorer.carriersOf(type).filter { usesLive(b, it, type) }.take(2).map { it.name }
    return if (by.isEmpty()) "$weak of your ${ms.size} weak to $type"
    else "${inWords(by)} ${if (by.size == 1) "hits" else "hit"} $weak of your ${ms.size} with super-effective $type"
}
