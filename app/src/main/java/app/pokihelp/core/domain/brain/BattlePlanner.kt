package app.pokihelp.core.domain.brain

import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.inWords

/** Bring 4 (3 in Singles) and the meta check (spec 5.12). */
class BattlePlanner(private val brain: DefaultTeamBrain) {
    private val data = brain.data
    private val doubles = brain.doubles
    private val pick = if (doubles) PICK_DOUBLES else PICK_SINGLES
    private val leadSize = if (doubles) LEAD_DOUBLES else LEAD_SINGLES

    /** My filled slots, their filled slots and every duel between them. */
    private class Board(val mine: List<Pair<Int, Member>>, val opp: List<Pair<Int, Member>>, val cells: Array<Array<DuelResult>>, val trickRoom: Boolean = false, val plan: TeamPlan? = null, val stopped: String? = null, val raised: BooleanArray? = null) {
        /** Cell [a] vs [j] under the team's plan: under its own Trick Room when the team plays Trick Room (coach 2026-12-27). */
        fun v(a: Int, j: Int): Double = (if (trickRoom) cells[a][j].trValue else cells[a][j].value).let { if (raised != null && raised[j] && mine[a].second === plan?.up?.taker) maxOf(it, PLAN_ANSWER) else it }
        /** The places of the plan's Pokémon when it can be played here, its starters first. */
        val planned: List<Int> = if (plan == null || stopped != null) emptyList() else (plan.starters + plan.back).map { m -> mine.indexOfFirst { it.second === m } }
        fun m(a: Int, j: Int): Matchup = if (trickRoom) cells[a][j].trMatchup else cells[a][j].matchup
        fun s(set: List<Int>, j: Int) = answerLevel(set.sumOf { v(it, j) })
        /** The Trick Room setters among [mine] (indices); a Trick Room plan always brings one. */
        val setters: List<Int> = mine.indices.filter { Role.TRICK_ROOM in mine[it].second.roles }
    }

    /** Given moves as is; none: the first sample build of that species, else a proposed build. */
    fun opponentSlot(o: TeamSlot): TeamSlot {
        if (o.moves.any { it != null }) return o
        brain.allThreats.firstOrNull { it.speciesId == o.speciesId }?.let { return it }
        return data.speciesById[o.speciesId]?.let { brain.rawBuilds.propose(slotWithSpecies(TeamSlot(), it), emptyList()).slot.copy(item = o.item) } ?: o
    }

    private fun board(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit, plan: TeamPlan? = teamPlan(brain, slots)): Board {
        val mine = slots.indices.mapNotNull { i -> brain.member(slots[i])?.let { i to it } }
        val opp = opponents.indices.mapNotNull { j -> opponents[j].takeIf { it.speciesId != null }?.let { memberFacts(data, opponentSlot(it)) }?.let { j to it } }
        // A drawback (Slow Start, Truant) holds in a duel unless a teammate on that side removes it.
        fun hampered(side: List<Member>): BooleanArray = BooleanArray(side.size) { side[it].drawback?.inDuels == true && !drawbackLifted(side[it], side, doubles) }
        val mineH = hampered(mine.map { it.second })
        val oppH = hampered(opp.map { it.second })
        // A weather speed ability counts when its own team sets that weather (Chlorophyll beside Mega Charizard Y), on either side.
        val myTeam = mine.map { it.second }
        val theirTeam = opp.map { it.second }
        val cells = Array(mine.size) { a -> checkCancel(); Array(opp.size) { b -> duel(data, mine[a].second, opp[b].second, doubles, mineH[a], oppH[b], teamWeather(myTeam, theirTeam, mine[a].second, opp[b].second)) } }
        val trickRoom = speedPlan(myTeam) == SpeedPlan.TRICK_ROOM
        val up = plan?.up
        if (up == null || opp.isEmpty()) return Board(mine, opp, cells, trickRoom)
        val star = myTeam.indexOfFirst { it === up.taker }
        if (star < 0) return Board(mine, opp, cells, trickRoom)
        val lifted = up.taker.raisedBy(up.stages)
        fun wins(d: DuelResult) = (if (trickRoom) d.trMatchup else d.matchup) == Matchup.WINS
        val raised = BooleanArray(opp.size) { b -> checkCancel(); wins(duel(data, lifted, opp[b].second, doubles, mineH[star] && up.stages.ability == null, oppH[b], teamWeather(myTeam, theirTeam, up.taker, opp[b].second))) }
        val stopped = planStopped(brain, plan, theirTeam, raised.count { it }, cells[star].count(::wins))
        return Board(mine, opp, cells, trickRoom, plan, stopped, raised.takeIf { stopped == null })
    }

    /** Spec 5.12 bring-set value; [set] holds indices into [Board.mine]. */
    private fun setValue(b: Board, set: List<Int>): Double {
        if (b.opp.isEmpty()) return 0.0
        val ms = set.map { b.mine[it].second }
        val opp = b.opp.map { it.second }
        var v = 10 * b.opp.indices.sumOf { b.s(set, it) } / b.opp.size
        val outspeeders = opp.count { o -> ms.count { it.speed < o.speed } >= 2 }
        if (ms.any { it.speedSources.isNotEmpty() } && outspeeders >= 2) v += 2
        // Fake Out counts for the foes it makes flinch: not Ghost types, Inner Focus, Covert Cloak or Armor Tail-type holders.
        if (doubles) v += 1.5 * fakeOutWorth(ms, opp)
        val proof = opp.count { it.ability in INTIMIDATE_PROOF || it.ability in INTIMIDATE_PUNISHERS }
        if (ms.any { Role.INTIMIDATE in it.roles } && opp.count { it.physical } >= 2 && proof < 2) v += 1.5
        for (t in ALL_TYPES.indices) {
            val type = ALL_TYPES[t]
            if (ms.count { it.takes[t] > 1.0 } >= 2 && opp.count { o -> type in o.types && o.damaging.any { it.type == type } } >= 2) v -= 2
        }
        return v
    }

    /**
     * The lead of [set]: the pair that plays best against their likely leads ([PairPlay.bestLead], as in the Pair play part). In Singles,
     * with no opponents or no top teams to know leads from, the best by its jobs and duels ([leadValue]).
     */
    private fun leadOf(b: Board, set: List<Int>, hold: RoleHold? = null): List<Int> {
        val opp = b.opp.map { it.second }
        val pairs = brain.pairs
        if (pairs != null && opp.isNotEmpty()) {
            val lead = pairs.bestLead(set.map { b.mine[it].second }, opp, b.trickRoom, hold).first
            return set.filter { i -> lead.any { it === b.mine[i].second } }
        }
        fun worth(lead: List<Int>): Double {
            val duels = if (opp.isEmpty()) 0.0 else lead.sumOf { a -> opp.indices.sumOf { b.cells[a][it].value } } / (lead.size * opp.size)
            return leadValue(lead.map { b.mine[it].second }, opp, duels)
        }
        return combinations(set, minOf(leadSize, set.size)).map { it to worth(it) }
            .sortedWith(compareBy<Pair<List<Int>, Double>> { -it.second }.thenComparing({ it.first }, byIndices)).first().first
    }

    /**
     * What [m] is brought for besides duels: "Sets Trick Room for Clawitzer and Primarina" (the slow attackers beside it), "Fake Out and
     * Reflect", "Tailwind", "Intimidate", "Follow Me"; null for a plain attacker.
     */
    private fun bringJob(m: Member, rest: List<Member>, tr: Boolean, opp: List<Member>): String? {
        val parts = ArrayList<String>()
        if (Role.TRICK_ROOM in m.roles) {
            val slow = rest.filter { !it.support && it.planSpeed < TRICK_ROOM_TOO_FAST }.take(3).map { it.name }
            parts += if (tr && slow.isNotEmpty()) "Sets Trick Room for ${inWords(slow)}" else "Sets Trick Room"
        }
        if (Role.TAILWIND in m.roles) parts += "Sets Tailwind"
        if (Role.FAKE_OUT in m.roles && m.support && flinches(m, opp)) parts += "Fake Out"
        m.moves.filter { it.id in SCREEN_MOVES }.takeIf { it.isNotEmpty() }?.let { parts += inWords(it.map { mv -> mv.name }) }
        if (Role.INTIMIDATE in m.roles) parts += "Intimidate"
        m.moves.firstOrNull { it.id in REDIRECT_MOVES }?.let { parts += it.name }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")?.replaceFirstChar { it.uppercaseChar() }
    }

    /** The weather [m] and [foe] duel in when a team sets the one its own Pokémon is made for (Chlorophyll beside Mega Charizard Y), else null. */
    private fun teamWeather(myTeam: List<Member>, theirTeam: List<Member>, m: Member, foe: Member) =
        ownWeatherOn(m, myTeam) ?: ownWeatherOn(foe, theirTeam)

    /** True when [m]'s Fake Out makes one of [opp] flinch on its own terms (no foes: it may). */
    private fun flinches(m: Member, opp: List<Member>) = opp.isEmpty() || fakeOutTargets(listOf(m), opp).isNotEmpty()

    /** [m]'s team jobs by name: Trick Room, Tailwind, Fake Out, its screens, Intimidate, its redirection move. */
    private fun jobNames(m: Member, opp: List<Member>): List<String> = listOfNotNull(
        "Trick Room".takeIf { Role.TRICK_ROOM in m.roles }, "Tailwind".takeIf { Role.TAILWIND in m.roles },
        "Fake Out".takeIf { Role.FAKE_OUT in m.roles && flinches(m, opp) },
    ) + m.moves.filter { it.id in SCREEN_MOVES }.map { it.name } + listOfNotNull("Intimidate".takeIf { Role.INTIMIDATE in m.roles }) +
        m.moves.filter { it.id in REDIRECT_MOVES }.map { it.name }

    /** "Speed tie with their Kingambit", or what the member adds to the set when it wins no duel outright. */
    private fun coverWords(b: Board, a: Int, set: List<Int>): String {
        val tie = b.opp.indices.firstOrNull { b.m(a, it) == Matchup.SPEED_TIE }
        if (tie != null) return "speed tie with their ${b.opp[tie].second.name}"
        return "wins no duel outright; the best fourth for this matchup"
    }

    /**
     * Why the lead (coach 2026-12-27, battle terms): "Fake Out + Trick Room on turn 1", then one detail each: their Tailwind slows them
     * once Trick Room is up (a foe with live Tailwind), Fake Out can't hit one of theirs, Armor Tail blocks their Fake Out (a foe with live
     * Fake Out), or the duels the pair wins from turn 1 when it brings no turn-1 job.
     */
    private fun leadWhy(b: Board, lead: List<Int>): String {
        val opp = b.opp.map { it.second }
        leadJobs(brain, lead.map { b.mine[it].second }, opp)?.let { return it }
        val beat = b.opp.indices.filter { j -> lead.any { b.cells[it][j].matchup == Matchup.WINS } }.take(2).map { opp[it].name }
        return if (beat.isEmpty()) "the best start against their team" else "beat their ${inWords(beat)} from turn 1"
    }

    /**
     * Why [a] stays home: their Pokémon that KOs it in one hit with a move players run ("their Basculegion's Wave Crash OHKOs it"); else
     * that the four already beat everything it beats; else that the four answer more of their team.
     */
    private fun leaveWhy(b: Board, a: Int, set: List<Int>): String {
        val m = b.mine[a].second
        val ohko = b.opp.indices.firstOrNull { j -> b.cells[a][j].theirs?.uses == 1 && b.m(a, j) == Matchup.LOSES }
        if (ohko != null) {
            val th = b.opp[ohko].second
            val hit = b.cells[a][ohko].theirs!!
            val move = hit.moveId.takeIf { liveMove(brain, th, it) }?.let { "'s ${data.movesById[it]?.name ?: it}${hitNote(hit)}" } ?: ""
            return "their ${th.name}$move OHKOs ${m.name}"
        }
        val only = b.opp.indices.filter { j -> b.m(a, j) == Matchup.WINS && set.none { b.m(it, j) == Matchup.WINS } }
        val why = if (only.isEmpty()) "your four already beat every Pokémon it beats" else "your four answer more of their team"
        // What leaving it costs: the team jobs no member of the four does (coach rule: every change states its cost).
        val four = set.map { b.mine[it].second }
        val opp = b.opp.map { it.second }
        val lost = jobNames(m, opp).filter { job -> four.none { job in jobNames(it, opp) } }
        return if (lost.isEmpty()) why else "$why; you lose ${inWords(lost)}"
    }

    private val byIndices = Comparator<List<Int>> { a, b -> a.zip(b).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 } ?: 0 }

    /** Every bring set ([bringSets]), best first. */
    private fun ranked(b: Board, hold: RoleHold? = null): List<Pair<List<Int>, Double>> =
        bringSets(b.mine.map { it.second }, pick).let { all -> if (hold == null) all else hold.sets(all) { set -> set.map { b.mine[it].second } } }
            .map { it to setValue(b, it) }
            .sortedWith(compareBy<Pair<List<Int>, Double>> { -it.second }.thenComparing({ it.first }, byIndices))

    private fun plan(b: Board, set: List<Int>, value: Double, alternatives: List<BringPlan>, hold: RoleHold? = null): BringPlan {
        // The plan the team was built for starts the game wherever it can be played.
        val planned = b.planned.take(leadSize).takeIf { it.size == leadSize && hold == null && b.planned.all { p -> p in set } }
        val lead = planned?.sorted() ?: leadOf(b, set, hold)
        val name = { a: Int -> b.mine[a].second.name }
        val oppMs = b.opp.map { it.second }
        val reasons = mutableListOf<Reason>()
        val tr = b.trickRoom
        // Bring: each member's job first (the Trick Room setter, Fake Out, screens), then up to two real duels it wins against their
        // team under the plan's mode, each a calc fact with their move named only when players run it (coach 2026-12-27).
        for (a in set) {
            val m = b.mine[a].second
            val job = bringJob(m, set.filter { it != a }.map { b.mine[it].second }, tr, oppMs)
            job?.let { reasons += Reason("bring:${m.id}:job", "Bring ${m.name}: $it", 0.0, Tone.GOOD) }
            val facts = b.opp.indices.filter { b.m(a, it) == Matchup.WINS }.mapNotNull { j -> beatsLine(brain, m, oppMs[j], tr, teamWeather(b.mine.map { it.second }, oppMs, m, oppMs[j])) }.take(if (job == null) 2 else 1)
            facts.forEachIndexed { n, f -> reasons += Reason("bring:${m.id}:$n", "Bring ${m.name}: $f", 0.0, Tone.GOOD) }
            if (job == null && facts.isEmpty()) reasons += Reason("bring:${m.id}", "Bring ${m.name}: ${coverWords(b, a, set)}", 0.0, Tone.GOOD)
        }
        val leadMs = lead.map { b.mine[it].second }
        reasons += Reason("lead:${leadMs.joinToString("+") { it.id }}", "Lead ${lead.joinToString(" and ") { name(it) }}: ${if (planned != null) b.plan!!.turns.first() else leadWhy(b, lead)}", 0.0, Tone.GOOD)
        if (planned != null) b.plan!!.turns.drop(1).forEachIndexed { n, t -> reasons += Reason("lead:plan:$n", "Lead: $t", 0.0, Tone.GOOD) }
        else if (b.stopped != null && hold == null) reasons += Reason("lead:plan", "Lead: ${b.plan!!.name} stays home here: ${b.stopped}", 0.0, Tone.INFO)
        val back = set.filter { it !in lead }
        if (back.isNotEmpty()) {
            val beat = b.opp.indices.filter { j -> back.any { b.m(it, j) == Matchup.WINS } }.take(3).map { oppMs[it].name }
            if (beat.isNotEmpty()) {
                val under = if (tr) "under Trick Room " else ""
                reasons += Reason("back:${back.joinToString("+") { b.mine[it].second.id }}", "Back ${back.joinToString(" and ") { name(it) }}: ${under}beat their ${inWords(beat)}", 0.0, Tone.GOOD)
            }
        }
        for (a in b.mine.indices.filter { it !in set }) reasons += Reason("leave:${b.mine[a].second.id}", "Leave ${name(a)}: ${leaveWhy(b, a, set)}", 0.0, Tone.INFO)
        val answers = b.opp.indices.map { j ->
            val best = set.minWithOrNull(compareBy({ -b.v(it, j) }, { b.cells[it][j].mine?.uses ?: Int.MAX_VALUE }, { b.mine[it].first }))
            when {
                best == null || b.v(best, j) <= 0.0 -> OpponentAnswer(b.opp[j].first, null, Matchup.LOSES, "No answer in your ${if (doubles) "four" else "three"}")
                b.m(best, j) == Matchup.WINS -> OpponentAnswer(b.opp[j].first, b.mine[best].first, Matchup.WINS, "${name(best)} beats it")
                else -> OpponentAnswer(b.opp[j].first, b.mine[best].first, Matchup.SPEED_TIE, "Speed tie: ${name(best)}")
            }
        }
        val slotsOf = { l: List<Int> -> l.map { b.mine[it].first } }
        val trickRoom = (b.trickRoom && set.any { it in b.setters }) || speedPlan(set.map { b.mine[it].second }) == SpeedPlan.TRICK_ROOM
        return BringPlan(slotsOf(set), slotsOf(lead), slotsOf(set.filter { it !in lead }), value, reasons, answers, alternatives, trickRoom = trickRoom)
    }

    private fun bring(b: Board, others: Int = 2, hold: RoleHold? = null): BringPlan {
        if (b.mine.isEmpty()) return BringPlan(emptyList(), emptyList(), emptyList(), 0.0, emptyList(), emptyList(), emptyList())
        // The fours with the plan in them come first where it can be played.
        val sets = ranked(b, hold).let { all -> if (b.planned.isEmpty() || hold != null) all else all.sortedByDescending { (set, _) -> set.containsAll(b.planned) } }
        val alternatives = sets.drop(1).take(others).map { (set, v) -> plan(b, set, v, emptyList(), hold) }
        val board = DuelBoard(b.mine.map { it.first }, b.opp.map { it.first }, b.cells.map { it.toList() })
        val foes = b.opp.map { it.second }
        val foeLead = if (foes.size > leadSize) brain.pairs?.likelyLeads(foes)?.firstOrNull().orEmpty() else emptyList()
        return plan(b, sets[0].first, sets[0].second, alternatives, hold).copy(
            board = board, foeLead = b.opp.filter { (_, m) -> foeLead.any { it.slot == m.slot } }.map { it.first }, foeLeadJobs = turnOneJobs(foeLead),
        )
    }

    /** What [lead] brings on turn 1, in a few words: Fake Out, speed control, the weather or terrain an ability sets, Intimidate. */
    private fun turnOneJobs(lead: List<Member>): List<String> = listOfNotNull(
        "Fake Out".takeIf { lead.any { Role.FAKE_OUT in it.roles } },
        "Trick Room".takeIf { lead.any { Role.TRICK_ROOM in it.roles } },
        "Tailwind".takeIf { lead.any { Role.TAILWIND in it.roles } },
    ) + lead.flatMap { m -> m.sets.filterValues { it >= 1.0 }.keys }.distinct().map { it.label } +
        listOfNotNull("Intimidate".takeIf { lead.any { Role.INTIMIDATE in it.roles } })

    /** [others]: how many next best sets come with the plan. */
    /** [hold]: the anchor starts where "Play it as" puts it. */
    internal fun bringFour(slots: List<TeamSlot>, opponents: List<TeamSlot>, others: Int = 2, hold: RoleHold? = null, checkCancel: () -> Unit): BringPlan =
        bring(board(slots, opponents, checkCancel), others, hold)

    fun metaCheck(slots: List<TeamSlot>, checkCancel: () -> Unit): List<MetaMatchup> = teamPlan(brain, slots).let { mine -> brain.context.metaTeams.mapIndexed { index, team ->
        checkCancel()
        val b = board(slots, team.slots, checkCancel, mine)
        val plan = bring(b)
        val set = plan.bring.map { s -> b.mine.indexOfFirst { it.first == s } }
        val meanS = if (b.opp.isEmpty() || set.isEmpty()) 0.0 else b.opp.indices.sumOf { b.s(set, it) } / b.opp.size
        val losers = set.filter { a -> b.opp.indices.count { b.m(a, it) == Matchup.LOSES } >= 3 }.map { b.mine[it].second }
        val value = meanS - 0.3 * if (set.isEmpty()) 0.0 else losers.size.toDouble() / set.size
        val verdict = when { value >= 0.70 -> MatchVerdict.GOOD; value >= 0.45 -> MatchVerdict.EVEN; else -> MatchVerdict.BAD }
        val unanswered = b.opp.indices.filter { set.isNotEmpty() && b.s(set, it) == 0.0 }.map {
            Reason("meta:none:${b.opp[it].second.id}", "Nothing in your best ${if (doubles) 4 else 3} beats ${b.opp[it].second.name}", 0.0, Tone.BAD)
        }
        // The other two things the value counts: foes with one sure answer (s 0.6) and members of the set that lose to 3 or more.
        val thin = b.opp.indices.filter { set.isNotEmpty() && b.s(set, it).let { s -> s > 0.0 && s < 1.0 } }.map { b.opp[it].second }
        val held = listOfNotNull(
            losers.takeIf { it.isNotEmpty() }?.let { l ->
                Reason("meta:loses:${l.joinToString("+") { it.id }}", "${inWords(l.map { it.name })} ${if (l.size == 1) "loses" else "lose"} to 3 or more of theirs", 0.0, Tone.WARN)
            },
            thin.takeIf { it.isNotEmpty() }?.let { t -> Reason("meta:thin:${t.joinToString("+") { it.id }}", "Only one sure answer to ${inWords(t.map { it.name })}", 0.0, Tone.WARN) },
        )
        val good = plan.reasons.filter { it.tone == Tone.GOOD }.take(2)
        // The card shows two lines: below Good they say what holds the verdict back, not only what goes well (it read Even
        // under two green lines while the Battle plan showed every foe beaten).
        val reasons = if (verdict == MatchVerdict.GOOD) good + unanswered + held else unanswered + held + good
        MetaMatchup(index, team, verdict, value, reasons, plan)
    } }
}

/** Every [k]-subset of [items], in lexicographic order (15 bring sets of 4 from 6, 20 of 3). */
internal fun <T> combinations(items: List<T>, k: Int): List<List<T>> {
    if (k == 0) return listOf(emptyList())
    if (items.size < k) return emptyList()
    val head = items.first()
    val rest = items.drop(1)
    return combinations(rest, k - 1).map { listOf(head) + it } + combinations(rest, k)
}
