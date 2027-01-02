package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.builder.FunTech
import app.pokihelp.core.domain.builder.techsOf

/*
 * The plan a team was built for (0.81.0): two partners that do together what neither does alone, or a fun tech. The Game plan, the Battle plan
 * and the four to bring all read it here, so a saved Speed Swap team still starts with the Speed Swap.
 */

/**
 * What the team does together. [starters] lead; [back] comes in for it. [turns]: what to do, in order; [stops]: what stops it; [gain]: what it
 * wins. [up]: the raise behind it, null for a tech without one.
 */
internal class TeamPlan(val name: String, val starters: List<Member>, val back: List<Member>, val turns: List<String>, val stops: String, val gain: String, val up: HandUp? = null)

/** The plan as the pages show it. [works]: against how many of the top teams it can be played. */
data class PlanTurns(val name: String, val turns: List<String>, val stops: String, val gain: String, val works: Int? = null)

/** Foes of the Top N a raise has to add before it is what the team is for, as a share. */
private const val PLAN_ADDS = 0.15

/** What makes a team without a raise a tech's team: worth looking through the techs for. */
private val TECH_MOVES = setOf("instruct", "worryseed", "bellydrum", "shedtail", "lastresort", "sleeppowder", "gravity", "explosion", "frostbreath", "stormthrow", SPEED_SWAP, AFTER_YOU, SKILL_SWAP, DECORATE, DRAGON_CHEER, BEAT_UP)

/** Moves that do their part only when they are not taunted away. */
private val SWAPS = setOf(SPEED_SWAP, AFTER_YOU, SKILL_SWAP)

/** What [ms] were built to do together, or null for a team that just fights. [techs]: look through the fun techs too (about a second, once per brain). */
internal fun teamPlan(b: DefaultTeamBrain, slots: List<app.pokihelp.core.data.TeamSlot>, techs: Boolean = false, cancel: () -> Unit = {}): TeamPlan? {
    val ms = b.membersOf(slots)
    if (!b.doubles || ms.size < 4 || b.threats.isEmpty() || perishPlan(ms) != null) return null
    raisePlan(b, ms)?.let { return it }
    if (!techs || ms.none { m -> m.ability == STEELY_SPIRIT || m.moveIds.any { it in TECH_MOVES } }) return null
    // One Pokémon with a strong move is no team plan; Last Resort is, as its set can do nothing else.
    return techsOf(b, cancel).filter { it.slots.size > 1 || it.id == "lastresort" }.sortedByDescending { it.slots.size }.firstNotNullOfOrNull { t -> techPlan(b, t, ms) }
}

private fun raisePlan(b: DefaultTeamBrain, ms: List<Member>): TeamPlan? {
    val room = speedPlan(ms) == SpeedPlan.TRICK_ROOM
    val n = b.threats.size
    fun wins(m: Member, up: HandUp?): Int {
        val at = if (room && m.slow) 1 else 0
        return (up?.let { m.cellsRaised(it.stages)?.getOrNull(at) } ?: m.cellsIn(at == 1)).count(::beats)
    }
    val (up, after, before) = ms.filter { !it.support }.mapNotNull { t -> t.handUpFrom(ms)?.takeIf { !it.own }?.let { Triple(it, wins(t, it), wins(t, null)) } }
        .filter { (up, _, _) -> meant(b, up) && up.cost <= HAND_UP_FAIR }
        // Under Trick Room the first turn is the setter's: only its own help fits beside it.
        .filter { (up, _, _) -> !room || Role.TRICK_ROOM in up.giver.roles }
        .filter { (_, after, before) -> after - before >= PLAN_ADDS * n && after * 2 >= n }
        .maxWithOrNull(compareBy({ it.second }, { it.second - it.third }, { it.first.taker.id })) ?: return null
    val (g, t) = up.giver to up.taker
    val third = up.third?.first
    val turns = (if (room) listOf("${g.name} uses Trick Room") else emptyList()) + raiseTurns(up)
    return TeamPlan(
        planName(up), if (third != null) listOf(third, t) else listOf(g, t), if (third != null) listOf(g) else emptyList(), turns, raiseStops(up),
        "${t.name} then beats $after of the top $n, $before without it", up,
    )
}

/**
 * The team was built for [up]: a move that does nothing but help a partner, or one hardly anyone else would bring, or an item or ability that
 * waits for the hit. Incineroar's own Parting Shot beside a Defiant Kingambit is no plan, and nobody attacks a partner for one stage.
 */
private fun meant(b: DefaultTeamBrain, up: HandUp): Boolean = when {
    up.said || planName(up) == "Commander" || up.move.id in setOf(BEAT_UP, SPEED_SWAP, AFTER_YOU, SKILL_SWAP, DECORATE, DRAGON_CHEER) -> true
    up.move.category == "Status" -> up.stages.of(Stat.ATK) >= 2 || up.stages.of(Stat.SPA) >= 2 || b.choice.rareMove(up.giver.slot, up.move.id)
    policyHit(up) || up.stages.of(Stat.ATK) >= 6 -> true
    else -> up.cost == 0.0 // Lightning Rod and its kin take nothing
}

/** [t] when its Pokémon are all here with the moves, items and abilities it needs. */
private fun techPlan(b: DefaultTeamBrain, t: FunTech, ms: List<Member>): TeamPlan? {
    val at = t.slots.map { s ->
        ms.firstOrNull { m ->
            m.slot.speciesId == s.speciesId && s.keep.all { s.moves[it] in m.moveIds } && (!s.locks.item || m.slot.item == s.item) && (!s.locks.ability || m.slot.ability == s.ability) &&
                (s.moves.none { it == null } || m.slot.moves.filterNotNull().toSet() == s.moves.filterNotNull().toSet())
        } ?: return null
    }
    val mates = ms.filter { m -> at.none { it === m } }
    // A tech of one starts beside whoever covers it best on turn 1.
    val lead = if (at.size >= LEAD_DOUBLES) at.take(LEAD_DOUBLES) else at + listOfNotNull(mates.maxWithOrNull(compareBy({ leadValue(at + it, b.threats, 0.0) }, { it.cells.count(::beats) }, { it.id })))
    return TeamPlan(t.name, lead, at.drop(LEAD_DOUBLES), t.turns, t.stops, t.gain)
}

/** "Speed Swap", "Weakness Policy": the plan in the fewest words. */
private fun planName(up: HandUp): String = when {
    up.third != null -> up.third.second.name
    up.taker.slot.speciesId == DONDOZO && up.stages.of(Stat.DEF) == 2 -> "Commander"
    policyHit(up) -> "Weakness Policy"
    else -> up.move.name
}

private fun policyHit(up: HandUp) = up.taker.slot.item == WEAKNESS_POLICY && up.move.category != "Status" && up.stages.of(Stat.ATK) >= 2 && up.stages.of(Stat.SPA) >= 2

/** What to do on each turn of a raise. */
internal fun raiseTurns(up: HandUp): List<String> {
    val (g, t) = up.giver.name to up.taker.name
    val full = up.taker.moves.firstOrNull { it.id in FULL_HP_MOVES }
    val hitsAll = up.move.target == "allAdjacent"
    return when {
        up.third != null -> listOf("${up.third.first.name} uses ${up.third.second.name} on $t", "Swap ${up.third.first.name} for $g: it goes into $t's mouth")
        up.taker.slot.speciesId == DONDOZO && planName(up) == "Commander" -> listOf("$g goes into $t's mouth as soon as both are out", "$t attacks with +2 in all of its stats")
        up.move.id == SPEED_SWAP -> listOf("$g uses ${up.move.name} on $t", if (full != null) "$t uses ${full.name} while its HP is full" else "$t attacks before both foes")
        up.move.id == AFTER_YOU -> listOf("$g uses ${up.move.name} on $t, and $t attacks at once", "Do it again: it lasts one turn each time")
        up.move.id == SKILL_SWAP -> listOf("$g uses ${up.move.name} on $t", "$t attacks with double Attack until it leaves the field")
        up.move.id == DECORATE || up.move.id == DRAGON_CHEER -> listOf("$g uses ${up.move.name} on $t" + if ("protect" in up.taker.moveIds) ", and $t protects itself" else "", if (up.stages.crits) "$t attacks: every hit is a critical hit" else "$t attacks with +2")
        up.stages.hits > 0 -> listOf("$g uses ${up.move.name} on $t: each hit adds 50 power to Rage Fist", "$t uses Rage Fist, and it stays this strong")
        else -> listOf("$g uses ${up.move.name}" + if (hitsAll) ": it hits $t and both foes" else " on $t", "$t attacks with ${raisedWords(up)}")
    }
}

private val FULL_HP_MOVES = setOf("eruption", "waterspout")

private fun raisedWords(up: HandUp): String {
    val (atk, spa) = up.stages.of(Stat.ATK) to up.stages.of(Stat.SPA)
    return when {
        atk > 0 && atk == spa -> "+$atk in both attacks"
        atk > 0 -> "+$atk Attack"
        spa > 0 -> "+$spa Sp. Atk"
        up.stages.of(Stat.SPE) > 0 -> "+${up.stages.of(Stat.SPE)} Speed"
        else -> "its raised stats"
    }
}

/** What stops a raise, most likely first. */
internal fun raiseStops(up: HandUp): String {
    val ko = "a knockout on ${up.taker.name} before it moves"
    val giver = up.third?.first ?: up.giver
    return when {
        up.third == null && planName(up) == "Commander" -> "Haze, Clear Smog, Roar, and $ko"
        up.move.id in SWAPS -> "A Taunt on ${giver.name}, and $ko"
        up.move.id == DRAGON_CHEER || up.stages.hits > 0 -> "Swapping ${up.taker.name} out, and $ko"
        policyHit(up) -> "Knock Off, which takes the Weakness Policy, Haze, and $ko"
        up.move.category == "Status" || up.third != null -> "A Taunt on ${giver.name}, Haze, and $ko"
        else -> "Haze, Clear Smog, and $ko"
    }
}

/** Why [p] can't be played against [foes] ("their Whimsicott can Taunt Alakazam first"), or null when it can. [raised], [plain]: the foes its star beats with and without it. */
internal fun planStopped(b: DefaultTeamBrain, p: TeamPlan, foes: List<Member>, raised: Int, plain: Int): String? {
    val up = p.up ?: return null
    val helper = up.third?.first ?: up.giver
    val move: Move = up.third?.second ?: up.move
    val commander = up.third == null && planName(up) == "Commander"
    if (!commander && move.category == "Status") {
        val first = foes.firstOrNull { f -> "taunt" in f.moveIds && liveMove(b, f, "taunt") && (f.ability == "prankster" || f.speed > helper.speed && helper.ability != "prankster") && b.pairs?.tauntLands(helper, p.starters, listOf(f)) != false }
        if (first != null) return "their ${first.name} can Taunt ${helper.name} first"
    }
    return if (raised <= plain) "${up.taker.name} beats no more of theirs with it" else if (raised * 2 < foes.size) "${up.taker.name} beats only $raised of their ${foes.size} even then" else null
}
