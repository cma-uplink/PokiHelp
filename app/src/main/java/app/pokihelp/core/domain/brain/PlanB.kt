package app.pokihelp.core.domain.brain

// Plan B's two judgment numbers, for a sweep to set. Neither is measured against results yet.
/** What a Taunted speed plan can cost of Speed control's points at most. */
internal const val PLAN_B_MAX_COST = 3.0
/** The fall in the setter's leads' pair value that costs all of [PLAN_B_MAX_COST] (top-4 library teams fall 0.01 to 0.54). */
internal const val PLAN_B_FULL_DROP = 0.4

/** A pair value above this is ahead: more HP and Speed control left than the other side ([PairOutcome.value], 0.5 even). */
private const val AHEAD = 0.5 + 1e-9

/**
 * What is left of a team's leads when its speed [setter] is Taunted on turn 1. [before] and [after]: the mean pair value (0..1) over the
 * [led] top teams the setter leads against. [ahead] and [aheadTaunted]: against how many of all [teams] top teams the best lead is ahead
 * of their likely leads, with the plan and with the setter Taunted (a match it doesn't lead stays as it is).
 */
data class PlanBResult(
    val setter: Member, val before: Double, val after: Double, val led: Int, val ahead: Int, val aheadTaunted: Int, val teams: Int,
) {
    /** Speed control points lost: more the further the lead falls, and the more top teams it meets that way. */
    val cost: Double get() = PLAN_B_MAX_COST * ((before - after) / PLAN_B_FULL_DROP).coerceIn(0.0, 1.0) * led / teams

    /** "If Farigiraf is Taunted, your best lead is ahead against 4 of 12 top teams, not 9". */
    val line: String get() = "If ${setter.name} is Taunted, your best lead is " + when {
        aheadTaunted == 0 -> "ahead against none of $teams top teams" + if (ahead == 0) "" else ", not $ahead"
        aheadTaunted == ahead -> "still ahead against $ahead of $teams top teams"
        else -> "ahead against $aheadTaunted of $teams top teams, not $ahead"
    }
}

/**
 * What a Taunt on [team]'s speed setter costs it, read from the same leads as Pair play. A Taunt counts only where it lands
 * ([PairBattle.tauntLands]): on its own ability or item, its partner's, or a priority block it does nothing. Null when it lands
 * nowhere, with no speed setter, when the setter leads against no top team, and without top teams (Singles).
 */
fun planB(play: PairPlay, team: List<Member>, checkCancel: () -> Unit = {}): PlanBResult? {
    if (planSetter(team) == null || play.teamCount == 0) return null
    val matches = play.read(team, checkCancel).matches
    val led = matches.filter { planSetter(it.lead) != null }
    // With two setters, the one that leads more often; then by build.
    val setter = led.map { planSetter(it.lead)!! }.groupBy { it.slot }.values.sortedWith(compareByDescending<List<Member>> { it.size }.thenBy(BY_BUILD) { it.first() })
        .firstOrNull()?.first() ?: return null
    var landed = false
    var before = 0.0
    var after = 0.0
    var leads = 0
    var aheadTaunted = 0
    for (m in matches) {
        checkCancel()
        var value = m.outcome.value
        if (planSetter(m.lead)?.slot == setter.slot) {
            leads++
            before += value
            value = play.outcome(m.lead, play.membersOf(m.team)) { foes ->
                if (play.tauntLands(setter, m.lead, foes)) PlanStop.SETTER_TAUNTED.also { landed = true } else PlanStop.NONE
            }.value
            after += value
        }
        if (value > AHEAD) aheadTaunted++
    }
    if (!landed) return null
    return PlanBResult(setter, before / leads, after / leads, leads, matches.count { it.outcome.value > AHEAD }, aheadTaunted, matches.size)
}
