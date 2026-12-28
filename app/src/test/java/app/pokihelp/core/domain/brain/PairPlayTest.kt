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
            assertEquals(a.brought, b.brought)
        }
    }

    /** The figure read by [MetaTeamRef] is the Top teams part's own, so "Rarely brought" speaks of the same four. */
    @Test fun theBestFourIsTheTopTeamsParts() {
        for (team in teams) {
            val tr = team.any { Role.TRICK_ROOM in it.roles }
            val cells = team.map { proof.cellsOn(it, team, tr) }
            assertEquals(brain.scorer.metaProofValue(team), refs.sumOf { bestFour(team, cells, it).value } / refs.size, 1e-9)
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

    /** One definition of a lead's worth: with a team of four, the Battle plan's lead is the best by [leadValue]. */
    @Test fun leadValueIsTheBattlePlans() {
        val planner = BattlePlanner(brain)
        var checked = 0
        for (t in teams) for (o in teams.take(6)) {
            val four = t.take(4)
            // The Battle plan's board also counts drawbacks and speed weather; this test keeps to plain duels.
            if (four.any { it.drawback != null || it.speedWeather != null } || o.any { it.drawback != null || it.speedWeather != null }) continue
            val lead = planner.bringFour(four.map { it.slot }, o.map { it.slot }) {}.lead.map { four[it] }
            fun worth(p: List<Member>) = leadValue(p, o, p.sumOf { a -> o.sumOf { brain.duels.cells(data, a, it, true)[0] } } / (p.size * o.size))
            assertEquals(combinations(four, 2).maxOf(::worth), worth(lead), 1e-9)
            checked++
        }
        assertTrue("$checked", checked >= 10)
    }

    /** Leads that can't catch the best are dropped early; that must never change the answer. */
    @Test fun droppingLeadsEarlyIsExact() {
        for (team in teams.take(6)) for (ref in refs) {
            val four = team.take(4)
            val theirs = play.likelyLeads(foes(ref))
            val (lead, outcome) = play.bestLead(four, foes(ref))
            fun mean(p: List<Member>) = theirs.sumOf { shared.play(data, p, it).value } / theirs.size
            assertEquals(combinations(four, 2).maxOf(::mean), outcome.value, 1e-9)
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
        // Kingambit's team against the twelve, with Sinistcha in no best four.
        val team = teams.first { t -> t.any { it.id == "sinistcha" } && t.any { it.id == "kingambit" } }
        val cells = team.map { proof.cellsOn(it, team, team.any { m -> Role.TRICK_ROOM in m.roles }) }
        val rates = play.bringRates(team)
        val rare = play.rarelyBrought(team)
        for ((i, m) in team.withIndex()) {
            // Counted here from the cells: the teams where no four without it is better than every four with it.
            val n = refs.count { ref ->
                fun v(set: List<Int>): Double {
                    val answers = ref.members.sumOf { j -> answerLevel(set.sumOf { cells[it][j] }) } / ref.members.size
                    val losers = set.count { a -> ref.members.count { j -> cells[a][j] == 0.0 } >= (ref.members.size + 1) / 2 }
                    return maxOf(0.0, answers - 0.3 * losers / set.size)
                }
                val all = combinations(team.indices.toList(), 4)
                all.filter { i in it }.maxOf(::v) >= all.maxOf(::v) - 1e-6
            }
            assertEquals(m.name, n.toDouble() / refs.size, rates.getValue(m.id), 1e-9)
            val line = rare.firstOrNull { it.key == "rare:${m.id}" }
            assertEquals(m.name, n.toDouble() / refs.size < RARELY_BROUGHT, line != null)
            if (line != null) assertEquals("Rarely brought: ${m.name}, $n of ${refs.size} top teams", line.text)
        }
        assertEquals(listOf("rare:sinistcha"), rare.map { it.key })
    }

    @Test fun equallyGoodFoursBringEveryoneInThem() {
        val team = teams[0].take(5)
        // Members 4 and 5 are the same against this team, so either makes the four.
        val cells = listOf(doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(0.0, 1.0, 1.0), doubleArrayOf(0.0, 1.0, 1.0))
        val pick = bestFour(team, cells, MetaTeamRef("x", intArrayOf(0, 1, 2)))
        assertEquals(1.0, pick.value, 1e-9)
        for (i in team.indices) assertTrue(team[i].name, pick.near.any { i in it })
        assertTrue(pick.set in pick.near)
    }

    @Test fun smallAndEmptyTeamsWork() {
        for (n in 1..3) {
            val team = teams[0].take(n)
            assertTrue(play.value(team) in 0.0..1.0)
            assertEquals(List(n) { 1.0 }, play.bringRates(team).values.toList())
            assertTrue(play.rarelyBrought(team).isEmpty())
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
            assertTrue(p.bringRates(team).isEmpty() && p.rarelyBrought(team).isEmpty())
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
