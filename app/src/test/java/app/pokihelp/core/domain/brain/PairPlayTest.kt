package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Random

/** Pair play (pair judge 2026-12-28): the best four's best lead against each top team's likely leads, and who really gets brought. */
class PairPlayTest {
    private val brain = MetaBrainFixture.brain
    private val data = brain.data
    private val proof = brain.metaProof!!
    private val refs = brain.metaTeamRefs
    private fun newPlay(cache: PairCache = PairCache()) = PairPlay(data, proof, refs, cache, brain.duels)
    private val play = newPlay(shared)
    private val teams: List<List<Member>> = brain.context.metaTeams.map { brain.membersOf(it.slots) }
    private fun foes(ref: MetaTeamRef) = ref.members.map { proof.foes[it] }
    private fun ids(ms: List<Member>) = ms.map { it.id }

    @Test fun theSlotOrderNeverMatters() {
        val r = Random(3)
        for (team in teams.take(4)) {
            val a = newPlay(shared).read(team)
            val b = newPlay(shared).read(team.shuffled(r))
            assertEquals(a.value, b.value, 0.0)
            assertEquals(a.matches.map { ids(it.lead) }, b.matches.map { ids(it.lead) })
            assertEquals(newPlay(shared).bringRates(team), newPlay(shared).bringRates(team.reversed()))
        }
    }

    @Test fun likelyLeadsAreAtMostTwoOfTheirOwnPairs() {
        for (ref in refs) {
            val leads = play.likelyLeads(foes(ref))
            assertEquals(2, leads.size)
            assertNotEquals(ids(leads[0]).toSet(), ids(leads[1]).toSet())
            leads.forEach { l -> assertEquals(2, l.size); assertTrue(l.all { it in foes(ref) }) }
            assertEquals(leads.map(::ids), play.likelyLeads(foes(ref).reversed()).map(::ids))
        }
        assertEquals(1, play.likelyLeads(teams[0].take(2)).size)
        assertEquals(1, play.likelyLeads(teams[0].take(1)).single().size)
        assertTrue(play.likelyLeads(emptyList()).isEmpty())
    }

    /** The Battle plan sends the pair the Pair play part counts on. */
    @Test fun planAndScoreAgreeOnTheLead() {
        val planner = BattlePlanner(brain)
        for (t in teams.take(5)) for (o in teams.take(6)) {
            val plan = planner.bringFour(t.map { it.slot }, o.map { it.slot }) {}
            for (p in listOf(plan) + plan.alternatives) assertEquals(ids(play.bestLead(p.bring.map { t[it] }, o, speedPlan(t) == SpeedPlan.TRICK_ROOM).first).toSet(), ids(p.lead.map { t[it] }).toSet())
        }
        // Without top teams there are no likely leads to play: the best by jobs and duels, by the one [leadValue].
        val plain = BrainFixtures.brain(withMeta = false)
        val lead = BattlePlanner(plain).bringFour(BrainFixtures.sun, BrainFixtures.sun.reversed()) {}.lead
        assertEquals(2, lead.size)
    }

    @Test fun partsSumTo100() {
        for (n in listOf(10, 20, 50)) assertEquals(100.0, MetaBrainFixture.brainAt(n).score(teams[0].map { it.slot }).parts.sumOf { it.max }, 1e-9)
        for (doubles in listOf(true, false)) for (threats in listOf(true, false)) for (meta in listOf(true, false)) for (switches in listOf(true, false)) {
            val max = Part.entries.associateWith { partMax(it, doubles, threats, threats && meta, threats && switches) }
            assertEquals(100.0, max.values.sum(), 1e-9)
            if (!doubles || !threats || !meta) assertEquals(0.0, max.getValue(Part.PAIR_PLAY), 0.0) else assertTrue(max.getValue(Part.PAIR_PLAY) >= 0.0)
        }
        for (b in listOf(BrainFixtures.brain(doubles = false), BrainFixtures.brain(withMeta = false))) {
            val s = b.score(BrainFixtures.sun)
            assertEquals(100.0, s.parts.sumOf { it.max }, 1e-9)
            assertTrue(s.parts.none { it.part == Part.PAIR_PLAY })
        }
    }

    /** One judge: every score a screen shows is the brain's full score of the team it shows, never the search's estimate. */
    @Test fun everyShownScoreIsDeep() {
        val owner = ImproveOwnerTeamTest.ownerTeam
        fun full(slots: List<TeamSlot>) = brain.score(slots).total
        assertNotEquals(full(owner), brain.estimate(owner).total, 1e-6)
        for (anchor in listOf(null, "cameruptmega", "kingambit", "pelipper")) {
            val best = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = anchor))
            for (t in listOf(best) + best.alternatives) assertEquals("$anchor", full(t.slots), t.score.total, 1e-9)
        }
        val improved = improveTeam(brain, owner, emptySet(), null) {}
        assertEquals(full(owner), improved.before, 1e-9)
        assertEquals(full(applyChanges(owner, improved.changes)), improved.after, 1e-9)
        val end = applyChanges(owner, improved.changes)
        improved.options.forEach { assertEquals(it.to, full(applyChanges(end, listOf(it))) - full(end), it.gain, 1e-9) }
        val fit = fitTeam(brain, owner, 3)!!
        assertEquals(full(owner), fit.before, 1e-9)
        assertEquals(full(owner.toMutableList().also { it[3] = fit.slot }), fit.after, 1e-9)
        val whole = wholeFit(brain, owner)!!
        assertEquals(full(whole.slots), whole.after, 1e-9)
        val gaps = checkGaps(brain, owner)
        assertEquals(full(owner), gaps.before, 1e-9)
        assertTrue(gaps.gaps.any { it.fixes.isNotEmpty() })
        for (f in gaps.gaps.flatMap { it.fixes }) assertEquals(f.line, full(applyChanges(owner, listOf(f.change))) - full(owner), f.gain, 1e-9)
        val open = owner.toMutableList().also { it[5] = TeamSlot() }
        for (s in brain.fillGaps(open).let { it.owned + it.notOwned }) assertEquals(full(open.toMutableList().also { it[5] = s.candidate.slot }) - full(open), s.gain, 1e-9)
    }

    @Test fun fewerThanFourMembersScore() {
        for (n in 1..3) {
            val s = brain.score(teams[0].take(n).map { it.slot })
            assertTrue("$n: ${s.total}", s.total in 0.0..100.0)
            assertEquals(null, s.grade)
        }
        assertTrue(brain.score(teams[0].take(5).map { it.slot } + mon("garchomp")).total in 0.0..100.0)
        assertTrue(brain.score(listOf(mon("garchomp"))).total in 0.0..100.0)
        assertEquals(0.0, brain.score(emptyList()).total, 0.0)
    }

    @Test fun scoringStopsWhenCancelled() {
        class Stop : RuntimeException()
        val fresh = MetaBrainFixture.newBrain()
        val team = teams[2].map { it.slot }
        fun stops(what: String, run: (() -> Unit) -> Unit) {
            var calls = 0
            try { run { if (++calls > 2) throw Stop() }; fail("$what not cancelled") } catch (_: Stop) { }
        }
        stops("score") { fresh.score(team, it) }
        stops("bringFour") { fresh.bringFour(team, teams[0].map { m -> m.slot }, it) }
        stops("metaCheck") { fresh.metaCheck(team, it) }
        // Nothing half worked out stays behind.
        assertEquals(brain.score(team), fresh.score(team))
    }

    /** As a player leads: a Trick Room team with its setter, and never two Fake Out users. */
    @Test fun leadsKeepThePlan() {
        for (team in teams) {
            val trickRoom = speedPlan(team) == SpeedPlan.TRICK_ROOM
            for (m in play.read(team).matches) {
                val names = m.lead.joinToString { it.name }
                if (trickRoom) assertTrue(names, m.lead.any { Role.TRICK_ROOM in it.roles })
                assertTrue(names, m.lead.count { Role.FAKE_OUT in it.roles } < 2)
            }
        }
        assertTrue(teams.any { speedPlan(it) == SpeedPlan.TRICK_ROOM })
        // Two Fake Out users alone still lead.
        val two = teams.flatten().filter { Role.FAKE_OUT in it.roles }.distinctBy { it.id }.take(2)
        assertEquals(1, leadPairs(two, false).size)
    }

    /** Leads that can't catch the best are dropped early; that must never change the answer. */
    @Test fun droppingLeadsEarlyIsExact() {
        for (team in teams.take(6)) for (ref in refs) {
            val four = team.take(4)
            val theirs = play.likelyLeads(foes(ref))
            val (lead, outcome) = play.bestLead(four, foes(ref), false)
            fun mean(p: List<Member>) = theirs.sumOf { shared.play(data, p, it).value } / theirs.size
            assertEquals(leadPairs(four, false).maxOf(::mean), outcome.value, 1e-9)
            assertEquals(outcome.value, mean(lead), 1e-9)
        }
    }

    @Test fun playsAreSharedAndCounted() {
        val cache = PairCache()
        val cold = newPlay(cache)
        val value = cold.value(teams[0])
        val first = cache.plays
        cold.value(teams[0].reversed())
        assertEquals("the same team plays nothing", first, cache.plays)
        // Another brain with the same cache: every play is there.
        assertEquals(value, newPlay(cache).value(teams[0]), 0.0)
        assertEquals(first, cache.plays)
        val other = teams[0].dropLast(1) + teams[1].first { x -> teams[0].none { it.id == x.id } }
        cold.value(other)
        assertTrue("one change costs less than a new team: ${cache.plays - first} of $first", cache.plays - first < first)
        // The count is a property of the team, never of the clock.
        val again = PairCache()
        newPlay(again).value(teams[0])
        assertEquals(first, again.plays)
        // 15 pairs against two leads each of twelve teams is the ceiling.
        assertTrue("$first plays", first <= 15L * 2 * refs.size)
    }

    /** [PairTable] leaves out damage it takes to be the same or unused; a row wrongly left out moves a value here. */
    @Test fun skippedRowsChangeNothing() {
        val library = MetaBrainFixture.tournaments.tournaments.flatMap { t -> t.teams.filter { it.placing <= 4 } }.map { it.slots }
            .filter { s -> s.count { it.speciesId != null } == 6 }.distinct()
        assertTrue("${library.size}", library.size >= 60)
        val every = newPlay(PairCache(everyRow = true))
        for (slots in library) {
            val team = brain.membersOf(slots)
            val a = every.read(team)
            val b = play.read(team)
            assertEquals(team.joinToString { it.name }, a.value, b.value, 0.0)
            assertEquals(a.matches.map { ids(it.lead) }, b.matches.map { ids(it.lead) })
        }
    }

    @Test fun foeLeadsCostFewDuels() {
        val duels = DuelCache()
        val p = PairPlay(data, proof, refs, shared, duels)
        refs.forEach { p.likelyLeads(foes(it)) }
        assertTrue("${duels.misses}", duels.misses <= 6L * proof.foes.size)
    }

    @Test fun rarelyBroughtMemberIsNamed() {
        // A Trick Room team: Farigiraf sets it, so every four has it, and Rillaboom is in the best four against one top team.
        val team = teams.first { t -> t.any { it.id == "rillaboom" } && t.any { it.id == "farigiraf" } }
        assertEquals(SpeedPlan.TRICK_ROOM, speedPlan(team))
        val cells = team.map { proof.cellsOn(it, team, team.any { m -> Role.TRICK_ROOM in m.roles }) }
        val rates = play.bringRates(team)
        val rare = brain.scorer.score(team).parts.flatMap { it.reasons }.filter { it.key.startsWith("rare:") }
        for ((i, m) in team.withIndex()) {
            // Counted here from the cells: the teams where no four without it is better than every four with it.
            val n = refs.count { ref ->
                fun v(set: List<Int>): Double {
                    val answers = ref.members.sumOf { j -> answerLevel(set.sumOf { cells[it][j] }) } / ref.members.size
                    val losers = set.count { a -> ref.members.count { j -> cells[a][j] == 0.0 } >= (ref.members.size + 1) / 2 }
                    return maxOf(0.0, answers - 0.3 * losers / set.size)
                }
                val all = combinations(team.indices.toList(), 4).filter { four -> four.any { Role.TRICK_ROOM in team[it].roles } }
                all.filter { i in it }.maxOf(::v) >= all.maxOf(::v) - 1e-6
            }
            assertEquals(m.name, n.toDouble() / refs.size, rates.getValue(m.id), 1e-9)
            val line = rare.firstOrNull { it.key == "rare:${m.id}" }
            assertEquals(m.name, n.toDouble() / refs.size < RARELY_BROUGHT, line != null)
            if (line != null) assertEquals("Rarely brought: ${m.name}, $n of ${refs.size} top teams", line.text)
        }
        assertEquals(listOf("rare:rillaboom"), rare.map { it.key })
    }

    @Test fun equallyGoodFoursBringEveryoneInThem() {
        val team = teams[0].take(5)
        // Members 4 and 5 are the same against this team, so either makes the four.
        val cells = listOf(doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(0.0, 1.0, 1.0), doubleArrayOf(0.0, 1.0, 1.0))
        val pick = Fours(team).best(cells, MetaTeamRef("x", intArrayOf(0, 1, 2)))
        assertEquals(1.0, pick.value, 1e-9)
        for (i in team.indices) assertTrue(team[i].name, pick.brings(i))
    }

    @Test fun smallAndEmptyTeamsWork() {
        for (n in 1..3) {
            val team = teams[0].take(n)
            assertTrue(play.value(team) in 0.0..1.0)
            assertEquals(List(n) { 1.0 }, play.bringRates(team).values.toList())
        }
        assertEquals(0.0, play.value(emptyList()), 0.0)
        assertTrue(play.bringRates(emptyList()).isEmpty())
        val blank = brain.member(mon("garchomp"))!!
        assertTrue(blank.moves.isEmpty())
        assertTrue(play.value(teams[0].take(3) + blank) in 0.0..1.0)
        assertTrue(play.value(listOf(blank)) in 0.0..0.5)
    }

    @Test fun noTopTeamsAndSinglesAreEven() {
        val singles = BrainFixtures.brain(doubles = false)
        for (b in listOf(singles, BrainFixtures.brain(withMeta = false))) {
            val p = PairPlay(b.data, b.metaProof, b.metaTeamRefs)
            val team = b.membersOf(BrainFixtures.sun)
            assertEquals(0.5, p.value(team), 0.0)
            assertTrue(p.bringRates(team).isEmpty())
            assertEquals(0.0, p.value(emptyList()), 0.0)
        }
    }

    @Test fun aCancelStopsAndKeepsNothing() {
        class Stop : RuntimeException()
        val p = newPlay()
        var calls = 0
        try { p.value(teams[1]) { if (++calls > 3) throw Stop() }; fail("not cancelled") } catch (_: Stop) { }
        assertEquals(play.value(teams[1]), p.value(teams[1]), 0.0)
        assertEquals(refs.size, p.read(teams[1]).matches.size)
    }

    private companion object {
        /** The plays every test here shares. */
        val shared = PairCache()
    }
}
