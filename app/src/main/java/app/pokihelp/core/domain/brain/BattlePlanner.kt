package app.pokihelp.core.domain.brain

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
    private class Board(val mine: List<Pair<Int, Member>>, val opp: List<Pair<Int, Member>>, val cells: Array<Array<DuelResult>>) {
        fun s(set: List<Int>, j: Int) = answerLevel(set.sumOf { cells[it][j].value })
    }

    /** Given moves as is; none: the first sample build of that species, else a proposed build. */
    fun opponentSlot(o: TeamSlot): TeamSlot {
        if (o.moves.any { it != null }) return o
        brain.allThreats.firstOrNull { it.speciesId == o.speciesId }?.let { return it }
        return data.speciesById[o.speciesId]?.let { brain.proposed(it).copy(item = o.item) } ?: o
    }

    private fun board(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit): Board {
        val mine = slots.indices.mapNotNull { i -> brain.member(slots[i])?.let { i to it } }
        val opp = opponents.indices.mapNotNull { j -> opponents[j].takeIf { it.speciesId != null }?.let { memberFacts(data, opponentSlot(it)) }?.let { j to it } }
        // A drawback (Slow Start, Truant) holds in a duel unless a teammate on that side removes it.
        fun hampered(side: List<Member>): BooleanArray = BooleanArray(side.size) { side[it].drawback?.inDuels == true && !drawbackLifted(side[it], side, doubles) }
        val mineH = hampered(mine.map { it.second })
        val oppH = hampered(opp.map { it.second })
        val cells = Array(mine.size) { a -> checkCancel(); Array(opp.size) { b -> duel(data, mine[a].second, opp[b].second, doubles, mineH[a], oppH[b]) } }
        return Board(mine, opp, cells)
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

    private fun leadValue(b: Board, lead: List<Int>): Double {
        val ms = lead.map { b.mine[it].second }
        var v = if (b.opp.isEmpty()) 0.0 else lead.sumOf { a -> b.opp.indices.sumOf { b.cells[a][it].value } } / (lead.size * b.opp.size) * 4
        // A Fake Out lead is worth it only into foes it makes flinch (fakeOutWorth): never into Armor Tail, Psychic Terrain or Inner Focus.
        v += 2 * fakeOutWorth(ms, b.opp.map { it.second })
        if (ms.any { Role.TAILWIND in it.roles || Role.TRICK_ROOM in it.roles }) v += 2
        if (ms.any { Role.INTIMIDATE in it.roles }) v += 1
        if (ms.any { it.spreadMoves.isNotEmpty() }) v += 1
        if (ms.size == 2) v -= 1.5 * ALL_TYPES.indices.count { t -> ms.all { it.takes[t] > 1.0 } }
        return v
    }

    /**
     * The lead's Fake Out line: "Fake Out pressure" when it makes most of their Pokémon flinch, the foes it can't when some stop it
     * ("Fake Out pressure, not on Gengar"), and the partner that stops it beside them ("..., unless their Farigiraf leads"). Null
     * with no Fake Out or nothing it makes flinch.
     */
    private fun fakeOutReason(lead: List<Member>, opp: List<Member>): String? {
        val faker = lead.firstOrNull { Role.FAKE_OUT in it.roles } ?: return null
        if (opp.isEmpty()) return "Fake Out pressure"
        val works = fakeOutTargets(lead, opp)
        if (works.isEmpty()) return null
        val not = opp.filter { it !in works }
        val side = fakeOutSideStop(faker, opp)
        return "Fake Out pressure" + when {
            side != null -> ", unless their ${side.name} leads"
            not.isNotEmpty() -> ", not on ${inWords(not.take(2).map { it.name })}"
            else -> ""
        }
    }

    private val byIndices = Comparator<List<Int>> { a, b -> a.zip(b).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 } ?: 0 }

    private fun ranked(b: Board): List<Pair<List<Int>, Double>> =
        combinations(b.mine.indices.toList(), minOf(pick, b.mine.size)).map { it to setValue(b, it) }
            .sortedWith(compareBy<Pair<List<Int>, Double>> { -it.second }.thenComparing({ it.first }, byIndices))

    private fun plan(b: Board, set: List<Int>, value: Double, alternatives: List<BringPlan>): BringPlan {
        val lead = combinations(set, minOf(leadSize, set.size)).map { it to leadValue(b, it) }
            .sortedWith(compareBy<Pair<List<Int>, Double>> { -it.second }.thenComparing({ it.first }, byIndices)).first().first
        val name = { a: Int -> b.mine[a].second.name }
        val oppName = { j: Int -> b.opp[j].second.name }
        val reasons = mutableListOf<Reason>()
        for (a in set) {
            val m = b.mine[a].second
            val beats = b.opp.indices.filter { b.cells[a][it].matchup == Matchup.WINS }.take(2).map(oppName)
            val roles = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.TAILWIND, Role.TRICK_ROOM, Role.REDIRECTION).filter { it in m.roles }.map { it.label }
            val parts = listOfNotNull(beats.takeIf { it.isNotEmpty() }?.let { "beats ${it.joinToString(" and ")}" }, roles.takeIf { it.isNotEmpty() }?.joinToString(" and "))
            reasons += Reason("bring:${m.id}", "Bring ${m.name}: " + parts.ifEmpty { listOf("fits best against their team") }.joinToString("; "), 0.0, Tone.GOOD)
        }
        val leadMs = lead.map { b.mine[it].second }
        val why = listOfNotNull(
            leadMs.firstOrNull { Role.TAILWIND in it.roles }?.let { "Tailwind on turn 1" },
            leadMs.firstOrNull { Role.TRICK_ROOM in it.roles }?.let { "Trick Room on turn 1" },
            fakeOutReason(leadMs, b.opp.map { it.second }),
            leadMs.firstOrNull { Role.INTIMIDATE in it.roles }?.let { "Intimidate on entry" },
        ).ifEmpty { listOf("the best start against their team") }
        reasons += Reason("lead:${leadMs.joinToString("+") { it.id }}", "Lead ${lead.joinToString(" and ") { name(it) }}: ${why.joinToString(", ")}", 0.0, Tone.GOOD)
        for (a in b.mine.indices.filter { it !in set }) {
            val by = b.opp.indices.filter { b.cells[a][it].matchup == Matchup.LOSES && b.cells[a][it].theirs?.uses != null }.take(2).map(oppName)
            val text = if (by.isEmpty()) "Leave ${name(a)}: the others fit better" else "Leave ${name(a)}: weak to their ${by.joinToString(" and ")}"
            reasons += Reason("leave:${b.mine[a].second.id}", text, 0.0, Tone.INFO)
        }
        val answers = b.opp.indices.map { j ->
            val best = set.minWithOrNull(compareBy({ -b.cells[it][j].value }, { b.cells[it][j].mine?.uses ?: Int.MAX_VALUE }, { b.mine[it].first }))
            val cell = best?.let { b.cells[it][j] }
            when {
                best == null || cell!!.value <= 0.0 -> OpponentAnswer(b.opp[j].first, null, Matchup.LOSES, "No answer in your ${if (doubles) "four" else "three"}")
                cell.matchup == Matchup.WINS -> OpponentAnswer(b.opp[j].first, b.mine[best].first, Matchup.WINS, "${name(best)} beats it")
                else -> OpponentAnswer(b.opp[j].first, b.mine[best].first, Matchup.SPEED_TIE, "Speed tie: ${name(best)}")
            }
        }
        val slotsOf = { l: List<Int> -> l.map { b.mine[it].first } }
        val trickRoom = speedPlan(set.map { b.mine[it].second }) == SpeedPlan.TRICK_ROOM
        return BringPlan(slotsOf(set), slotsOf(lead), slotsOf(set.filter { it !in lead }), value, reasons, answers, alternatives, trickRoom = trickRoom)
    }

    private fun bring(b: Board): BringPlan {
        if (b.mine.isEmpty()) return BringPlan(emptyList(), emptyList(), emptyList(), 0.0, emptyList(), emptyList(), emptyList())
        val sets = ranked(b)
        val alternatives = sets.drop(1).take(2).map { (set, v) -> plan(b, set, v, emptyList()) }
        val board = DuelBoard(b.mine.map { it.first }, b.opp.map { it.first }, b.cells.map { it.toList() })
        return plan(b, sets[0].first, sets[0].second, alternatives).copy(board = board)
    }

    fun bringFour(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit): BringPlan = bring(board(slots, opponents, checkCancel))

    fun metaCheck(slots: List<TeamSlot>, checkCancel: () -> Unit): List<MetaMatchup> = brain.context.metaTeams.mapIndexed { index, team ->
        checkCancel()
        val b = board(slots, team.slots, checkCancel)
        val plan = bring(b)
        val set = plan.bring.map { s -> b.mine.indexOfFirst { it.first == s } }
        val meanS = if (b.opp.isEmpty() || set.isEmpty()) 0.0 else b.opp.indices.sumOf { b.s(set, it) } / b.opp.size
        val losers = set.filter { a -> b.opp.indices.count { b.cells[a][it].matchup == Matchup.LOSES } >= 3 }.map { b.mine[it].second }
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
    }
}

/** Every [k]-subset of [items], in lexicographic order (15 bring sets of 4 from 6, 20 of 3). */
internal fun <T> combinations(items: List<T>, k: Int): List<List<T>> {
    if (k == 0) return listOf(emptyList())
    if (items.size < k) return emptyList()
    val head = items.first()
    val rest = items.drop(1)
    return combinations(rest, k - 1).map { listOf(head) + it } + combinations(rest, k)
}
