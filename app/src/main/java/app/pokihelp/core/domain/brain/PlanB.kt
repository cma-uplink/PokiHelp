package app.pokihelp.core.domain.brain

// Plan B's three judgment numbers, for a sweep to set. None is measured against results yet.
/** What a stopped speed plan can cost of Speed control's points at most. */
internal const val PLAN_B_MAX_COST = 3.0
/** The fall in pair value that costs nothing: a pair that starts one Pokémon down loses this much, plan or no plan (real top teams fall 0.45 to 0.87). */
internal const val PLAN_B_FREE_DROP = 0.45
/** The fall that costs all of [PLAN_B_MAX_COST]. */
internal const val PLAN_B_FULL_DROP = 0.75

/**
 * What is left when the speed plan is stopped on turn 1. [before] and [after]: the mean pair value (0..1) with the plan and with [stop],
 * over the [led] of [teams] top teams [setter] leads against. [stillBeats] of [of]: the top threats at least one of the best four still
 * beats, [setter] left out when it is KO'd. [tauntAfter]: the same as [after] for a Taunt, null when none lands.
 */
data class PlanBResult(
    val setter: Member, val stop: PlanStop, val before: Double, val after: Double, val stillBeats: Int, val of: Int,
    val led: Int, val teams: Int, val tauntAfter: Double?,
) {
    /** Speed control points lost: more the further the lead falls, and the more top teams it meets that way. */
    val cost: Double get() = PLAN_B_MAX_COST * ((before - after - PLAN_B_FREE_DROP) / (PLAN_B_FULL_DROP - PLAN_B_FREE_DROP)).coerceIn(0.0, 1.0) * led / teams

    /** "If Farigiraf is Taunted: your best four still beat 11 of the top 20". */
    val line: String get() = planBLine(setter, stop, stillBeats, of)
}

internal fun planBLine(setter: Member, stop: PlanStop, beats: Int, of: Int): String =
    (if (stop == PlanStop.SETTER_TAUNTED) "If ${setter.name} is Taunted: your best four still beat" else "If ${setter.name} is KO'd first: the rest of your best four still beat") +
        " $beats of the top $of"

/**
 * The worse of the two ways [team]'s speed plan is stopped before it starts: its setter Taunted or KO'd, over the matches where the
 * setter leads. A Taunt counts only where it lands ([PairBattle.tauntLands]); one that lands nowhere is never the answer. The best four
 * is the one the setter leads against the most top teams. Null with no speed setter, when it leads against none, and without top teams
 * or top threats (Singles).
 */
fun planB(play: PairPlay, scorer: TeamScorer, team: List<Member>, checkCancel: () -> Unit = {}): PlanBResult? {
    if (planSetter(team) == null || play.teamCount == 0 || scorer.scoredThreats.isEmpty()) return null
    val matches = play.read(team, checkCancel).matches.mapNotNull { m -> planSetter(m.lead)?.let { it to m } }
    // With two setters, the one that leads more often; then by build.
    val setter = team.sortedWith(BY_BUILD).maxByOrNull { s -> matches.count { it.first.slot == s.slot } }!!
    val led = matches.filter { it.first.slot == setter.slot }.map { it.second }
    if (led.isEmpty()) return null
    val four = led.groupingBy { it.four }.eachCount().maxByOrNull { it.value }!!.key

    var landed = false
    fun after(stopFor: (PairMatch, List<Member>) -> PlanStop): Double =
        led.sumOf { m -> checkCancel(); play.outcome(m.lead, play.membersOf(m.team)) { foes -> stopFor(m, foes) }.value } / led.size
    val taunted = after { m, foes -> if (play.tauntLands(planSetter(m.lead)!!, m.lead, foes)) PlanStop.SETTER_TAUNTED.also { landed = true } else PlanStop.NONE }
    val fainted = after { _, _ -> PlanStop.SETTER_KO }
    val stop = if (landed && taunted < fainted) PlanStop.SETTER_TAUNTED else PlanStop.SETTER_KO
    return PlanBResult(
        setter, stop, led.sumOf { it.outcome.value } / led.size, if (stop == PlanStop.SETTER_TAUNTED) taunted else fainted,
        stillBeaten(scorer, four, setter, stop), scorer.scoredThreats.size, led.size, play.teamCount, taunted.takeIf { landed },
    )
}

/** The top threats at least one of [four] beats with [setter] stopped: under Trick Room only when another of them can still set it. */
internal fun stillBeaten(scorer: TeamScorer, four: List<Member>, setter: Member, stop: PlanStop): Int {
    val left = if (stop == PlanStop.SETTER_KO) four.filter { it.slot != setter.slot } else four
    val trickRoom = left.any { it.slot != setter.slot && Role.TRICK_ROOM in it.roles }
    val cells = left.map { it.cellsOn(left, trickRoom, doubles = true) }
    return scorer.scoredThreats.indices.count { k -> cells.any { it.getOrElse(k) { 0.0 } >= 1.0 } }
}
