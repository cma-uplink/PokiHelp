package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.battleSpecies

/**
 * A member's jobs, read from its actual set (owner 2026-12-26 "u dont know why u doing": roles first). Improve team never takes a
 * job off the team that no one else does, so a swap is support for support, attacker for attacker.
 */
enum class Job(val label: String) {
    TRICK_ROOM("Trick Room"), TAILWIND("Tailwind"), SPEED_CONTROL("speed control"), FAKE_OUT("Fake Out"), REDIRECTION("redirection"),
    INTIMIDATE("Intimidate"), SCREENS("screens"), ATTACKER("attacker"),
}


/** Icy Wind, Electroweb, Thunder Wave and the like: speed control that is not Tailwind or Trick Room. */
private val OTHER_SPEED_MOVES = setOf("icywind", "electroweb", "thunderwave", "bulldoze", "rocktomb", "scaryface", "glare", "nuzzle")

/**
 * [m]'s jobs: its speed setting, turn-1 and redirection support, Intimidate, screens, and attacker when it runs 2 or more attacks and
 * at most one support job (Sneasler with Fake Out attacks; Incineroar with Fake Out and Intimidate is a support pivot).
 */
fun jobsOf(m: Member): Set<Job> = buildSet {
    if (Role.TRICK_ROOM in m.roles) add(Job.TRICK_ROOM)
    if (Role.TAILWIND in m.roles) add(Job.TAILWIND)
    if (m.moveIds.any { it in OTHER_SPEED_MOVES }) add(Job.SPEED_CONTROL)
    if (Role.FAKE_OUT in m.roles) add(Job.FAKE_OUT)
    if (Role.REDIRECTION in m.roles) add(Job.REDIRECTION)
    if (Role.INTIMIDATE in m.roles) add(Job.INTIMIDATE)
    if (m.moveIds.any { it in SCREEN_MOVES }) add(Job.SCREENS)
    if (!m.support && size < 2) add(Job.ATTACKER)
}

/**
 * "Keeps Trick Room: Hatterene sets it in Farigiraf's place" when slot [i] holds the team's only Trick Room or Tailwind setter and
 * [incoming] (another species) takes the job; null otherwise. Such a swap needs [MEGA_TRADE_MIN], as the Mega does.
 */
fun keptJobNote(team: List<TeamSlot>, i: Int, incoming: TeamSlot, facts: (TeamSlot) -> Member?): String? {
    if (incoming.speciesId == team[i].speciesId) return null
    val out = facts(team[i]) ?: return null
    val inc = facts(incoming) ?: return null
    val others = team.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNull(facts)
    val job = listOf(Job.TRICK_ROOM, Job.TAILWIND).firstOrNull { j -> j in jobsOf(out) && others.none { j in jobsOf(it) } } ?: return null
    return "Keeps ${job.label}: ${inc.name} sets it in ${out.name}'s place"
}

/**
 * "Gives up Armor Tail: nothing else blocks Fake Out and priority on your Trick Room setter" when slot [i] holds the team's only priority
 * blocker (Armor Tail, Queenly Majesty, Dazzling), the team has a Trick Room or Tailwind setter to guard, and [incoming] drops it
 * (coordinator 2026-12-27: "Farigiraf: Armor Tail → Sap Sipper" read as a free change). Such a change needs [MEGA_TRADE_MIN]. Null otherwise.
 */
fun guardLossNote(team: List<TeamSlot>, i: Int, incoming: TeamSlot, facts: (TeamSlot) -> Member?): String? {
    val out = facts(team[i]) ?: return null
    val guard = out.ability?.takeIf { it in app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS } ?: return null
    val inc = facts(incoming) ?: return null
    if (inc.ability in app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS) return null
    val rest = team.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNull(facts)
    if (rest.any { it.ability in app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS }) return null
    val mode = listOf(Role.TRICK_ROOM, Role.TAILWIND).firstOrNull { r -> (rest + inc).any { r in it.roles } } ?: return null
    val name = guard.let { id -> GUARD_NAMES[id] ?: id }
    return "Gives up $name: nothing else blocks Fake Out and priority on your ${mode.label} setter"
}

private val GUARD_NAMES = mapOf("armortail" to "Armor Tail", "queenlymajesty" to "Queenly Majesty", "dazzling" to "Dazzling")

/** "Farigiraf: Trick Room · Meganium: Mega, attacker": the team's jobs, for the report and the tests. */
fun jobsLine(data: GameData, slots: List<TeamSlot>): String = slots.mapNotNull { s ->
    val m = memberFacts(data, s) ?: return@mapNotNull null
    val mega = if (battleSpecies(data, s)?.isMega == true) listOf("Mega") else emptyList()
    "${app.pokihelp.core.domain.displayName(m.species)}: " + (mega + jobsOf(m).map { it.label }).joinToString(", ")
}.joinToString(" · ")

/**
 * Why putting [incoming] in slot [i] of [team] breaks the team's jobs, or null when it doesn't (owner 2026-12-26 hard rules):
 * it takes away a support job (speed setting, Fake Out, redirection, Intimidate, screens) no other member does; it swaps an
 * attacker for a support Pokémon; or it brings a fast member into a Trick Room team (base Speed over [SLOW_BASE_SPEED], no Iron
 * Ball, not a setter itself): it would move last under its own team's Trick Room. The only Mega and a member's main same-type attack
 * stay too ([coreLoss]), a Dondozo and its Tatsugiri stay together ([commanderBreak]), and so does a Perish Song plan the team can play ([perishPlan]).
 */
fun jobBreak(team: List<TeamSlot>, i: Int, incoming: TeamSlot, facts: (TeamSlot) -> Member?): String? {
    val out = facts(team[i]) ?: return null
    val inc = facts(incoming) ?: return null
    val others = team.filterIndexed { j, s -> j != i && s.speciesId != null }.mapNotNull(facts)
    coreLoss(out, inc, others)?.let { return it }
    commanderBreak(out, inc, others)?.let { return it }
    if (perishPlan(others + out) != null && perishPlan(others + inc) == null) return "${out.name} is part of your Perish Song plan"
    val covered = others.flatMapTo(HashSet()) { jobsOf(it) }
    val outJobs = jobsOf(out)
    val inJobs = jobsOf(inc)
    val lost = outJobs.filter { it != Job.ATTACKER && it !in inJobs && it !in covered }
    if (lost.isNotEmpty()) return "${out.name} is your only ${lost.joinToString(" and ") { it.label }}"
    // The only Trick Room setter goes only for a slow one: a fast, frail setter (Gengar) is not Farigiraf's job done better.
    if (inc.id != out.id && Job.TRICK_ROOM in outJobs && Job.TRICK_ROOM !in covered && inc.planSpeed > SLOW_BASE_SPEED) return "${inc.name} is a fast Trick Room setter"
    if (Job.ATTACKER in outJobs && Job.ATTACKER !in inJobs) return "${inc.name} doesn't attack like ${out.name}"
    // A team with both Trick Room and Tailwind plays both modes: a fast member is its Tailwind side.
    val trickRoom = (others + out).any { Role.TRICK_ROOM in it.roles } && (others + out).none { Role.TAILWIND in it.roles }
    if (inc.id != out.id && trickRoom && inc.planSpeed > SLOW_BASE_SPEED && Job.TRICK_ROOM !in inJobs) return "${inc.name} is too fast for your Trick Room"
    // A swap keeps the speed mode (coordinator 2026-12-27): no Trick Room setter into a Tailwind team, no Tailwind setter into a Trick Room one.
    val tailwind = (others + out).any { Role.TAILWIND in it.roles } && (others + out).none { Role.TRICK_ROOM in it.roles }
    if (inc.id != out.id && tailwind && Role.TRICK_ROOM in inc.roles) return "${inc.name} sets Trick Room on a Tailwind team"
    if (inc.id != out.id && trickRoom && Role.TAILWIND in inc.roles && Role.TRICK_ROOM !in inc.roles) return "${inc.name} sets Tailwind on a Trick Room team"
    return null
}

/**
 * The moves a member's job rests on, by job (coordinator 2026-12-27: "never remove Protect, Fake Out, Trick Room..."): Fit drops one
 * only for a move of the same group.
 */
val KEY_MOVE_GROUPS: List<Set<String>> = listOf(
    (PROTECT_MOVES + listOf("silktrap", "burningbulwark", "obstruct")).toSet(),
    setOf(FAKE_OUT), setOf("trickroom"), setOf("tailwind"), SCREEN_MOVES, REDIRECT_MOVES.toSet(), setOf("wideguard"), setOf("partingshot"), setOf(FINAL_GAMBIT),
)

fun keyMoveGroup(id: String): Set<String>? = KEY_MOVE_GROUPS.firstOrNull { id in it }
