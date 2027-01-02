package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.MOLD_BREAKERS
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.feature.teams.inWords

/**
 * A team's style as a player names it (owner 2026-12-26 videos; split per coordinator 2026-12-27): one speed style (Trick Room,
 * Tailwind, both, hyper offense or balance), plus the weather it builds around, plus Perish Song. A team can be two at once ("Sun" and
 * "Tailwind"). [BOTH]: [isDual]; [PERISH_SONG]: [perishPlan]. New ones go last.
 */
enum class TeamStyle(val label: String) {
    TRICK_ROOM("Trick Room"), TAILWIND("Tailwind"), HYPER_OFFENSE("Hyper offense"), SUN("Sun"), RAIN("Rain"), SAND("Sand"), SNOW("Snow"),
    BALANCE("Balance"), BOTH("Tailwind and Trick Room"), PERISH_SONG("Perish Song"),
}

/** The weather styles and the field each needs. */
private val WEATHER_STYLES = listOf(TeamStyle.SUN to FieldKind.SUN, TeamStyle.RAIN to FieldKind.RAIN, TeamStyle.SAND to FieldKind.SAND, TeamStyle.SNOW to FieldKind.SNOW)

/**
 * [slots]' styles. One speed style: both when it plays both modes ([isDual]); Trick Room when it sets Trick Room for 2 slow members ([speedPlan]); Tailwind when a member sets
 * Tailwind; hyper offense with no speed-control setter and 4 attackers, 3 of them fast (base Speed [TAILWIND_FAST] and up), or Fake Out
 * and 4 attackers with no Intimidate, redirection or pivot; balance otherwise. Plus Sun, Rain, Sand or Snow when a setter and another
 * member that gains from it are both on the team, and Perish Song when it can play that out ([perishPlan]). Empty for fewer than 4 members.
 */
fun stylesOf(data: GameData, slots: List<TeamSlot>): Set<TeamStyle> {
    val ms = slots.mapNotNull { s -> s.speciesId?.let { memberFacts(data, s) } }
    if (ms.size < 4) return emptySet()
    return buildSet {
        add(speedStyle(ms))
        for ((style, f) in WEATHER_STYLES) if (setsWeather(ms, f)) add(style)
        if (perishPlan(ms) != null) add(TeamStyle.PERISH_SONG)
    }
}

private fun speedStyle(ms: List<Member>): TeamStyle {
    if (isDual(ms)) return TeamStyle.BOTH
    if (speedPlan(ms) == SpeedPlan.TRICK_ROOM) return TeamStyle.TRICK_ROOM
    if (ms.any { Role.TAILWIND in it.roles }) return TeamStyle.TAILWIND
    val attackers = ms.filter { !it.support }
    val fast = attackers.count { it.planSpeed >= TAILWIND_FAST }
    val noSetter = ms.none { Role.TRICK_ROOM in it.roles }
    val balanceMarks = ms.any { m -> Role.INTIMIDATE in m.roles || m.moveIds.any { it in REDIRECT_MOVES || it in SWITCH_MOVES } }
    val hyper = noSetter && attackers.size >= 4 && (fast >= 3 || ms.any { Role.FAKE_OUT in it.roles } && !balanceMarks)
    return if (hyper) TeamStyle.HYPER_OFFENSE else TeamStyle.BALANCE
}

/** True when [ms] hold a setter of [f] (ability or move) and another member that gains from it (an abuser). */
internal fun setsWeather(ms: List<Member>, f: FieldKind): Boolean =
    ms.filter { f in it.sets }.any { setter -> ms.any { it !== setter && f in it.uses } }

/** "Sun · Hyper offense", "Trick Room": the styles in reading order (weather first, as players say "sun hyper offense"). */
fun styleLabel(styles: Set<TeamStyle>): String =
    (WEATHER_STYLES.map { it.first }.filter { it in styles } + listOf(TeamStyle.PERISH_SONG, TeamStyle.BOTH, TeamStyle.TRICK_ROOM, TeamStyle.TAILWIND, TeamStyle.HYPER_OFFENSE, TeamStyle.BALANCE).filter { it in styles })
        .let { s -> if (s.size > 1 && TeamStyle.BALANCE in s) s - TeamStyle.BALANCE else s }
        .joinToString(" · ") { it.label }

/** A team's own plan leads its Game plan when it can be played against this share of the top teams. */
private const val PLAN_WORKS = 0.25

/** Two members that start or finish together, with one line of why. [slots]: team slot indices. */
data class PlanPair(val slots: List<Int>, val names: String, val why: String)

/**
 * The Game plan (coach item 1): the team's [style], its [winCondition] with [winDetail] behind the ▾, the two leads the brain picks most
 * often against the top teams (by how they play their likely leads) and the back pair that most often goes with the first, each with its reason. [teams]: how many top teams
 * the leads were read against; [threats]: how many top threats the duel counts are out of. [modes]: the four for Tailwind and the four for
 * Trick Room of a team that plays both, the setter first; empty for every other team.
 */
data class GamePlan(
    val style: String, val winCondition: String, val winDetail: List<String>,
    val leads: List<PlanPair>, val back: PlanPair?, val teams: Int, val threats: Int,
    val modes: List<PlanPair> = emptyList(),
    /** What the team was built to do together ([teamPlan]); null for one that just fights. */
    val partner: PlanTurns? = null,
)

/**
 * The Game plan for [slots], read from real duels only: the win condition counts the top threats the team's attackers beat under its own
 * mode ("Under Trick Room from Farigiraf, each of the top 20 is beaten by at least one of Meganium, Clawitzer, Heatran or Primarina");
 * the leads are the brain's
 * own bring-4 leads against each top team ([BattlePlanner]), counted, each with its turn-1 jobs against the top threats. Null with fewer
 * than 4 members or no meta teams to read the leads against.
 */
fun gamePlan(b: DefaultTeamBrain, slots: List<TeamSlot>, checkCancel: () -> Unit = {}): GamePlan? = gamePlan(b, slots, null, checkCancel)

/** As above, with the anchor where [hold] ("Play it as") starts it. */
internal fun gamePlan(b: DefaultTeamBrain, slots: List<TeamSlot>, hold: RoleHold?, checkCancel: () -> Unit = {}): GamePlan? {
    val filled = slots.indices.filter { slots[it].speciesId != null && b.member(slots[it]) != null }
    if (filled.size < 4) return null
    val ms = filled.map { b.member(slots[it])!! }
    val idx = filled.withIndex().associate { (n, slot) -> slot to n }
    val th = b.threats
    val tr = speedPlan(ms) == SpeedPlan.TRICK_ROOM
    val style = styleLabel(stylesOf(b.data, slots)).ifEmpty { TeamStyle.BALANCE.label }
    val dual = dualModes(ms)
    val perish = perishPlan(ms)
    val modes = dual?.let { d -> listOf(d.tailwind to false, d.trickRoom to true) }.orEmpty().map { (four, room) ->
        PlanPair(four.four.map { filled[ms.indexOf(it)] }, inWords(four.four.map { it.name }), modeWhy(b, ms, four, room))
    }
    val planner = BattlePlanner(b)
    val teams = b.context.metaTeams.filter { t -> t.slots.count { it.speciesId != null } >= 4 }
    if (teams.isEmpty()) return winCondition(b, ms, tr, emptyList(), emptyList()).let { (win, detail) -> GamePlan(style, win, detail, emptyList(), null, 0, th.size, modes) }
    val plans = teams.map { t -> checkCancel(); planner.bringFour(slots, t.slots, others = 0, hold, checkCancel) }
    fun startsOf(p: TeamPlan) = p.starters.map { m -> filled[ms.indexOfFirst { it.slot == m.slot }] }.sorted()
    // A raise most top teams stop is no plan to start every game with.
    val partner = (if (hold == null) teamPlan(b, slots, techs = true, checkCancel) else null)?.takeIf { p -> p.up == null || startsOf(p).let { s -> plans.count { it.lead.sorted() == s } } >= plans.size * PLAN_WORKS }
    val starts = partner?.let(::startsOf)
    val works = if (partner?.up == null) null else plans.count { it.lead.sorted() == starts }
    // The plan the team was built for leads the list, however many teams stop it.
    val counted = plans.groupingBy { it.lead.sorted() }.eachCount()
    val leadCounts = (if (starts == null || starts in counted) counted else counted + (starts to 0)).entries.sortedWith(compareBy({ it.key != starts }, { -it.value }, { it.key.joinToString() }))
    fun name(slot: Int) = ms[idx.getValue(slot)].name
    val leads = leadCounts.take(2).map { (lead, n) ->
        val lm = lead.map { ms[idx.getValue(it)] }
        // Turn-1 jobs without foe details (those belong to a matchup, not the plan), then what the attacker beside them beats, so
        // two leads around the same setter read differently.
        val jobs = leadJobs(b, lm, emptyList())
        val hitters = lm.filter { !it.support && Role.TRICK_ROOM !in it.roles && Role.TAILWIND !in it.roles }
        fun wins(m: Member) = m.cellsOn(ms, tr, b.doubles).count(::beats)
        val under = if (tr) " under it" else ""
        val why = when {
            lead == starts -> partner!!.turns.joinToString(". ")
            jobs == null -> "attack from turn 1: ${coveredWords(th.indices.count { k -> lm.any { beats(it.cellsOn(ms, false, b.doubles).getOrElse(k) { 0.0 }) } }, th.size)} by at least one of them"
            hitters.isEmpty() -> jobs
            else -> "$jobs; ${hitters.joinToString(", ") { "${it.name} beats ${wins(it)} of the top ${th.size}" }}$under"
        }
        PlanPair(lead, lead.joinToString(" + ") { name(it) }, if (lead == starts) why + (if (works == null) "" else " · it works vs $n of ${teams.size} top teams") else "$why · best lead vs $n of ${teams.size} top teams")
    }
    val first = leadCounts.firstOrNull()?.key
    val back = first?.let { f ->
        plans.filter { it.lead.sorted() == f && it.back.size == 2 }.groupingBy { it.back.sorted() }.eachCount().entries
            .sortedWith(compareBy({ -it.value }, { it.key.joinToString() })).firstOrNull()
    }?.let { (pair, n) ->
        val pm = pair.map { ms[idx.getValue(it)] }
        val beat = th.indices.count { k -> pm.any { beats(it.cellsOn(ms, tr, b.doubles).getOrElse(k) { 0.0 }) } }
        val under = if (tr) "under Trick Room, " else ""
        PlanPair(pair, pair.joinToString(" + ") { name(it) }, "$under${coveredWords(beat, th.size)} by at least one of them · back in $n of ${teams.size}")
    }
    // The plan's details describe the lead it recommends (coordinator 2026-12-27: no Grimmsnarl Fake Out line when Grimmsnarl is in the back).
    val (usualWin, usualDetail) = winCondition(b, ms, tr, first?.map { ms[idx.getValue(it)] }.orEmpty(), back?.slots?.map { ms[idx.getValue(it)] }.orEmpty())
    val (win, detail) = if (partner == null) usualWin to usualDetail else "${partner.name}: ${partner.gain}" to listOf(usualWin) + usualDetail
    // Plan B: what a Taunt on the setter leaves, as the Speed control part charges it.
    val planB = b.pairs?.let { planB(it, ms, checkCancel) }?.line
    return GamePlan(style, win, detail + listOfNotNull(planB) + combosOf(b, ms).take(PLAN_COMBO_LINES).map { it.line }, leads, back, teams.size, th.size, modes,
        partner?.let { PlanTurns(it.name, it.turns, it.stops, it.gain, works) })
        .let { if (perish == null) it else perishLeads(it, ms, filled, perish) }
}

/** What [four] beats in its mode, and who in it moves last there. */
private fun modeWhy(b: DefaultTeamBrain, ms: List<Member>, four: ModeFour, trickRoom: Boolean): String {
    val hitters = four.four.filter { !it.support }
    val beat = b.threats.indices.count { k -> hitters.any { beats(it.cellsOn(ms, trickRoom, b.doubles).getOrElse(k) { 0.0 }) } }
    val when_ = if (trickRoom) "under it" else "even before it"
    val slow = if (four.misfits.isEmpty()) "" else "; ${inWords(four.misfits.map { it.name })} ${if (trickRoom) "moves last under Trick Room" else "is slow even with Tailwind"}"
    return "$when_, ${coveredWords(beat, b.threats.size)} by at least one of them$slow"
}

/**
 * [plan] with the song's own lead first (the one that keeps the foes in, beside the singer or the partner that covers the song), the team's
 * usual lead as the second, and two in the back that buy the last turns.
 */
private fun perishLeads(plan: GamePlan, ms: List<Member>, filled: List<Int>, p: PerishPlan): GamePlan {
    fun slots(two: List<Member>) = two.map { filled[ms.indexOf(it)] }.sorted()
    fun names(two: List<Member>) = two.sortedBy { ms.indexOf(it) }.joinToString(" + ") { it.name }
    val alone = p.singer === p.trapper
    val lead = listOf(p.trapper, if (alone) p.stallers.first() else p.singer)
    val back = (p.stallers + ms.filter { it !in p.stallers }.sortedWith(compareByDescending<Member> { m -> m.cells.count(::beats) }.then(BY_BUILD))).filter { it !in lead }.take(2)
    val why = if (alone) "for the song: ${p.stallers.first().name} covers the turn ${p.singer.name} sings" else "for the song: ${p.trapper.name} keeps a foe in, ${p.singer.name} sings"
    val first = PlanPair(slots(lead), names(lead), why)
    return plan.copy(
        leads = listOf(first) + plan.leads.filter { it.slots.sorted() != first.slots }.take(1),
        back = PlanPair(slots(back), names(back), "they come in for the turns after the song"),
    )
}

/** "each of the top 20 is beaten", "15 of the top 20 are beaten": a union count read as what it is, never as one member's count. */
internal fun coveredWords(n: Int, of: Int): String = if (n >= of) "each of the top $of is beaten" else "$n of the top $of ${if (n == 1) "is" else "are"} beaten"

/**
 * The win condition and its details. Trick Room: the setter and the attackers it serves, with the top threats at least one of them
 * beats under it (each member's own count behind the ▾), what covers the Trick Room turn in the recommended [lead], and who carries the
 * game once it ends. Tailwind: the setter and the attackers. Else the anchor: the attacker that beats the most top threats. Every
 * count is a duel count against the live top threats. The setter named is the one the [lead] brings; a Tailwind setter in the [back]
 * says so, and one the recommended four leaves home is no plan. A team that plays both modes names both setters and a four for each; a
 * Perish Song team tells the song and its three turns. With no lead read (no top teams), the team's first setter.
 */
private fun winCondition(b: DefaultTeamBrain, ms: List<Member>, tr: Boolean, lead: List<Member>, back: List<Member>): Pair<String, List<String>> {
    val th = b.threats
    val of = "of the top ${th.size}"
    fun beaten(group: List<Member>, underTr: Boolean) = th.indices.count { k -> group.any { beats(it.cellsOn(ms, underTr, b.doubles).getOrElse(k) { 0.0 }) } }
    fun own(m: Member, underTr: Boolean) = m.cellsOn(ms, underTr, b.doubles).count(::beats)
    fun orWords(names: List<String>) = if (names.size <= 1) names.joinToString() else names.dropLast(1).joinToString(", ") + " or " + names.last()
    val attackers = ms.filter { !it.support }
    val anchor = attackers.maxByOrNull { m -> m.cellsOn(ms, false, b.doubles).count(::beats) }
    val anchorLine = anchor?.let { a -> "${a.name} beats ${a.cellsOn(ms, false, b.doubles).count(::beats)} $of without speed control" }
    perishPlan(ms)?.let { return perishWin(b, it) to perishTurns(b, it) }
    dualModes(ms)?.let { d ->
        val (wind, room) = d.tailwind.setter to d.trickRoom.setter
        val beat = th.indices.count { k ->
            d.tailwind.four.any { !it.support && beats(it.cellsOn(ms, false, b.doubles).getOrElse(k) { 0.0 }) } || d.trickRoom.four.any { !it.support && beats(it.cellsOn(ms, true, b.doubles).getOrElse(k) { 0.0 }) }
        }
        val who = if (wind === room) "${wind.name} sets either one" else "${wind.name} sets one, ${room.name} the other"
        return "Tailwind or Trick Room: $who. ${coveredWords(beat, th.size).replaceFirstChar { it.uppercase() }} by one of the two fours" to listOfNotNull(
            "Tailwind four: ${inWords(d.tailwind.four.map { it.name })}: ${modeWhy(b, ms, d.tailwind, false)}",
            "Trick Room four: ${inWords(d.trickRoom.four.map { it.name })}: ${modeWhy(b, ms, d.trickRoom, true)}",
            "Trick Room against faster foes or their own Tailwind, Tailwind against the rest. Never both at once",
            anchorLine?.let { "Late game: $it" },
        )
    }
    val setter = (lead + ms).firstOrNull { Role.TRICK_ROOM in it.roles }
    if (tr && setter != null) {
        val users = attackers.filter { it !== setter && it.planSpeed < TRICK_ROOM_TOO_FAST }
        val main = "Under Trick Room from ${setter.name}, ${coveredWords(beaten(users, true), th.size)} by at least one of ${orWords(users.map { it.name })}"
        // What covers the Trick Room turn, in the lead the plan recommends: its Fake Out partner, else the setter's own Armor Tail-type ability.
        val faker = lead.takeIf { setter in it }?.firstOrNull { it !== setter && Role.FAKE_OUT in it.roles }
        val guard = setter.ability?.takeIf { it in PRIORITY_BLOCKERS }?.let { b.data.abilitiesById[it]?.name ?: it }
        val cover = when {
            faker != null -> "${faker.name}'s Fake Out covers the turn ${setter.name} sets it"
            guard != null -> "$guard blocks Fake Out and priority on the Trick Room turn"
            else -> null
        }
        val detail = listOfNotNull(
            users.takeIf { it.isNotEmpty() }?.let { u -> "Under Trick Room: " + u.joinToString(", ") { "${it.name} beats ${own(it, true)}" } + " $of" },
            cover,
            anchorLine?.let { "When Trick Room ends: $it" },
        )
        return main to detail
    }
    val tw = (if (lead.isEmpty()) ms else lead + back).firstOrNull { Role.TAILWIND in it.roles }
    if (tw != null) {
        // The ones it helps: the brought attackers first, since the line names three.
        val users = attackers.filter { it !== tw }.sortedBy { if (it in lead) 0 else if (it in back) 1 else 2 }
        val from = if (lead.isEmpty() || tw in lead) "Tailwind from ${tw.name}" else "${tw.name} comes in from the back to set Tailwind"
        val main = "$from for ${inWords(users.take(3).map { it.name })}: even before it, ${coveredWords(beaten(users.take(3), false), th.size)} by at least one of them"
        return main to listOfNotNull(
            users.takeIf { it.isNotEmpty() }?.let { u -> "Without Tailwind: " + u.joinToString(", ") { "${it.name} beats ${own(it, false)}" } + " $of" },
            anchorLine?.let { "Late game: $it" },
        )
    }
    if (anchor == null) return "No attacker to win with" to emptyList()
    return "Late game: $anchorLine" to emptyList()
}

/**
 * A lead's turn-1 jobs against [foes] (coach 2026-12-27): "Fake Out + Trick Room on turn 1", then one detail each: foes whose live
 * Tailwind slows them under its own Trick Room, foes Fake Out can't hit, and foes whose live Fake Out its Armor Tail-type ability blocks.
 * Null when the lead brings no turn-1 job.
 */
internal fun leadJobs(b: DefaultTeamBrain, lead: List<Member>, foes: List<Member>): String? {
    val faker = lead.firstOrNull { Role.FAKE_OUT in it.roles }?.takeIf { foes.isEmpty() || fakeOutTargets(lead, foes).isNotEmpty() }
    val setsTr = lead.any { Role.TRICK_ROOM in it.roles }
    val setsTw = lead.any { Role.TAILWIND in it.roles }
    val jobs = listOfNotNull(faker?.let { "Fake Out" }, "Trick Room".takeIf { setsTr }, "Tailwind".takeIf { setsTw }, "Intimidate".takeIf { lead.any { Role.INTIMIDATE in it.roles } })
    if (jobs.isEmpty()) return null
    val details = ArrayList<String>()
    if (setsTr) foes.filter { f -> Role.TAILWIND in f.roles && liveMove(b, f, "tailwind") }.takeIf { it.isNotEmpty() }
        ?.let { tw -> details += "their ${inWords(tw.take(2).map { it.name })}'s Tailwind then makes them slower" }
    if (faker != null && foes.isNotEmpty()) {
        val side = fakeOutSideStop(faker, foes)
        val not = foes.filter { fakeOutStopOn(faker, it) != null }
        when {
            side != null -> details += "Fake Out fails beside their ${side.name}"
            not.isNotEmpty() -> details += "Fake Out can't hit their ${inWords(not.take(2).map { it.name })}"
        }
    }
    lead.firstOrNull { it.ability in PRIORITY_BLOCKERS }?.let { guard ->
        val fakers = foes.filter { Role.FAKE_OUT in it.roles && liveMove(b, it, FAKE_OUT) && it.ability !in MOLD_BREAKERS }
        if (fakers.isNotEmpty()) details += "${b.data.abilitiesById[guard.ability]?.name ?: guard.ability} blocks their ${inWords(fakers.take(2).map { it.name })}'s Fake Out"
    }
    return (listOf("${jobs.joinToString(" + ")} on turn 1") + details.take(2)).joinToString("; ")
}
