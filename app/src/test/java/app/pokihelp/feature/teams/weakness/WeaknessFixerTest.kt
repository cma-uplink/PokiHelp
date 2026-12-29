package app.pokihelp.feature.teams.weakness

import app.pokihelp.RealData
import app.pokihelp.boards.ToolsFixtures
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.keyMoveGroup
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.releaseMain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The weakness page's fixes on real teams: what a player would do, never a loss, with the reason from the calc. */
class WeaknessFixerTest {
    private val data = RealData.data
    private val brain: DefaultTeamBrain = MetaBrainFixture.brain
    private val why = Reason("t", "test")
    private val rain = ToolsFixtures.rain.slots
    private val real = MetaBrainFixture.tournaments.tournaments.flatMap { it.teams }.map { it.slots }.filter { it.size == 6 }.take(2)
    private val teams = real + listOf(ImproveOwnerTeamTest.ownerTeam, rain)

    private fun found(slots: List<TeamSlot>, type: String): FoundFixes = runBlocking { findFixes(brain, data, Team("t", "Team", slots), brain.weakness(slots, type)) }
    private fun setters(slots: List<TeamSlot>, i: Int): Set<String> = slots[i].let { s ->
        s.moves.filterNotNull().filter { it == "trickroom" || it == "tailwind" }.toSet() + listOfNotNull(FIELD_SETTER_ABILITIES[s.ability]?.takeIf { it.weather }?.name)
    }

    @Test fun everyFixGainsKeepsTheRolesAndSaysWhatTheCalcSays() {
        var seen = 0
        for (slots in teams) for (type in ALL_TYPES) {
            val f = found(slots, type)
            assertTrue(f.done)
            for (group in listOf(f.lines.berries, f.lines.moves, f.lines.swaps)) {
                val gains = group.mapNotNull { it.fix }.map { f.gains.getValue(it) }
                assertEquals("most gained first", gains.sortedDescending(), gains)
            }
            for (l in f.lines.all) {
                val fix = l.fix ?: continue
                seen++
                val next = applyFix(data, Team("t", "Team", slots), fix)!!.team.slots
                val i = next.indices.single { next[it] != slots[it] }
                val old = slots[i]
                println("$type: ${l.spoken}, ${"%.1f".format(f.gains.getValue(fix))}, ${l.reasons.map { it.text }}")
                assertTrue("${l.spoken} gains", f.gains.getValue(fix) >= 0.05)
                assertEquals("${l.spoken}: the gain is the score's", brain.score(next).total - brain.score(slots).total, f.gains.getValue(fix), 0.05)
                if (battleSpecies(data, old)?.isMega == true) assertTrue("${l.spoken} keeps the Mega", next[i].speciesId == old.speciesId && next[i].item == old.item)
                val mine = setters(slots, i)
                val others = slots.indices.filter { it != i }.flatMap { setters(slots, it) }
                if (next[i].speciesId != old.speciesId) assertTrue("${l.spoken} takes the only setter", (mine - others.toSet()).isEmpty())
                if (fix is Fix.AddMove) {
                    val gone = old.moves[fix.replaceIndex ?: old.moves.indexOf(null)]
                    assertTrue("${l.spoken} drops $gone", gone == null || keyMoveGroup(gone) == null)
                    assertTrue(l.reasons.single().text, Regex(" (2HKOs|OHKOs) ").containsMatchIn(l.reasons.single().text))
                }
                assertTrue("a reason for ${l.spoken}", l.reasons.isNotEmpty() && l.reasons.none { it.key.startsWith("weak:") })
            }
        }
        println("weakness fixes seen: $seen")
        assertTrue("some team gets a fix", seen > 0)
    }

    @Test fun theMegaStoneIsNoFreeItem() {
        val mega = data.species.first { it.isMega && it.megaItem != null }
        val team = teamOf(TeamSlot(speciesId = mega.baseSpecies, item = mega.megaItem))
        assertNull(applyFix(data, team, Fix.SetItem(0, "shucaberry", why)))
        assertEquals("shucaberry", applyFix(data, teamOf(team.slots[0].copy(item = null)), Fix.SetItem(0, "shucaberry", why))!!.team.slots[0].item)
    }

    @Test fun movesFitTheSetAndTheMovesItIsBuiltOnStay() {
        val sense = FixSense(data, Team("t", "Team", rain), brain.weakness(rain, "Ground"), true)
        fun ok(i: Int, move: String, over: String) = sense.fits(Fix.AddMove(i, move, rain[i].moves.indexOf(over), why), i)
        assertTrue(ok(0, "stompingtantrum", "rockslide"))
        assertFalse("special on a physical set", ok(0, "earthpower", "rockslide"))
        assertFalse("Protect", ok(0, "stompingtantrum", "protect"))
        assertFalse("its only Dragon attack", ok(0, "stompingtantrum", "dragonclaw"))
        assertFalse("rain is there for it", ok(1, "psychicfangs", "wavecrash"))
        assertFalse("Grassy Terrain is there for it", ok(3, "drainpunch", "grassyglide"))
        assertFalse("Fake Out", ok(3, "drainpunch", "fakeout"))
        assertFalse("Tailwind", ok(4, "icebeam", "tailwind"))
        assertFalse("Weather Ball in rain", ok(4, "icebeam", "weatherball"))
        assertEquals("Pelipper brings the only rain and the only Tailwind", setOf(4), sense.onlySetters)
        assertFalse(sense.fits(Fix.SetAbility(4, "keeneye", why), 4))
    }

    @Test fun aStaleFixIsLeftAlone() {
        val seen = Team("t", "Team", rain)
        val move = Fix.AddMove(0, "stompingtantrum", 2, why)
        val item = Fix.SetItem(0, "shucaberry", why)
        fun with(s: TeamSlot) = seen.copy(slots = listOf(s) + rain.drop(1))
        assertTrue(stillFits(move, seen, with(rain[0].copy(item = "shucaberry")))) // another part of the set
        assertFalse(stillFits(move, seen, with(rain[0].copy(moves = listOf("earthquake", "dragonclaw", "swordsdance", "protect")))))
        assertFalse(stillFits(item, seen, with(rain[0].copy(item = "leftovers"))))
        assertFalse(stillFits(item, seen, with(rain[5])))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun twoQuickTapsBothCount() = runTest(UnconfinedTestDispatcher()) {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val team = Team("t", "Team", rain)
            val saved = mutableListOf<Team>()
            // The store never answers: the second tap must still see the first.
            val vm = WeaknessViewModel(data, flowOf(TeamsState(listOf(team))), MutableStateFlow(emptyMap()), flowOf(brain), "t", "Ground", { saved += it }, Dispatchers.Unconfined)
            val job = launch { vm.state.collect {} }
            assertTrue(vm.state.value is WeaknessUi.Ready)
            vm.apply(Fix.SetItem(0, "shucaberry", why))
            vm.apply(Fix.AddMove(0, "stompingtantrum", 2, why))
            assertEquals("shucaberry", saved.last().slots[0].item)
            assertEquals("stompingtantrum", saved.last().slots[0].moves[2])
            job.cancel()
        } finally {
            releaseMain()
        }
    }
}
