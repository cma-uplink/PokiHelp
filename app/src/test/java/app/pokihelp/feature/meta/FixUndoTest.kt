package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.feature.teams.weakness.Applied
import app.pokihelp.releaseMain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Applying a fix from the watchlist's sheet: it goes through the edit bus, closes the sheet, and its message can put the team back. */
class FixUndoTest {
    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)
    @After fun tearDown() = releaseMain()

    private val before = TeamSlot("pelipper", "drizzle", "damprock", moves = listOf("hurricane", "protect"))
    private val after = before.copy(item = "focussash")
    private val team = Team("t1", "Rain", listOf(before))
    private val row = WatchRow(WatchCandidate(ThreatSet(mon("sneasler", 1, 0.1), TeamSlot("sneasler"), "Sneasler"), null, 0.0), emptyList())

    private val teams = MutableStateFlow(TeamsState(listOf(team)))
    private fun newest() = teams.value.teams.single()
    private fun edit(change: (List<TeamSlot>) -> List<TeamSlot>) { teams.value = TeamsState(listOf(newest().let { it.copy(slots = change(it.slots)) })) }

    private fun check(option: FixOption, then: (MetaViewModel, MutableList<Team>, MutableList<MetaMessage>) -> Unit) {
        val saved = mutableListOf<Team>()
        val asked = mutableListOf<String>()
        val said = mutableListOf<MetaMessage>()
        val vm = MetaViewModel(
            RealData.data, flowOf(null), flowOf(null), flowOf(BattleFormat.DOUBLES), teams, flowOf(emptyMap()), { asked += it; emptyFlow() },
            { UpdateResult.UP_TO_DATE }, { true }, { saved += it; teams.value = TeamsState(listOf(it)) }, { null }, { _, _ -> }, { "id" }, work = Dispatchers.Unconfined,
        )
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { vm.messages.collect { said += it } }
        vm.onFixes(row, team)
        assertNotNull(vm.fixes.value)
        assertEquals("the team's own brain: its Don't suggest list holds", setOf("t1"), asked.toSet())
        vm.onApply(option)
        then(vm, saved, said)
        scope.cancel()
    }

    private fun option(apply: (Team) -> Applied?) = optionOf(null, RealData.data, listOf(before), listOf(after), 0.9, "Give Focus Sash", cost = null, apply = apply)!!

    @Test fun undoPutsTheTeamBack() = check(option { Applied(it.copy(slots = listOf(after)), "Fix applied") }) { vm, saved, said ->
        assertEquals(listOf(after), saved.single().slots)
        assertNull(vm.fixes.value)
        assertEquals("Fix applied" to FixUndo("t1", 0, before, after), said.single().text to said.single().undo)
        vm.onUndo(said.single().undo!!)
        assertEquals(team, saved.last())
    }

    private val garchomp = TeamSlot("garchomp", item = "lifeorb")
    private val sash = option { t -> Applied(t.copy(slots = listOf(after) + t.slots.drop(1)), "Fix applied") }

    @Test fun undoKeepsAnEditMadeInBetween() = check(sash) { vm, _, said ->
        edit { it + garchomp }
        vm.onUndo(said.single().undo!!)
        assertEquals(listOf(before, garchomp), newest().slots)
        assertEquals(1, said.size)
    }

    @Test fun undoSaysSoWhenItsSlotChangedSince() = check(sash) { vm, saved, said ->
        val edited = after.copy(ability = "keeneye")
        edit { listOf(edited) }
        vm.onUndo(said.single().undo!!)
        assertEquals(listOf(edited), newest().slots)
        assertEquals(1, saved.size)
        assertEquals(UNDO_STALE, said.last().text)
    }

    @Test fun undoNeverBreaksATeamRule() = check(sash) { vm, _, said ->
        edit { it + garchomp.copy(item = "damprock") } // the item the old set held is in use now
        vm.onUndo(said.single().undo!!)
        assertEquals(after, newest().slots.first())
        assertEquals(UNDO_STALE, said.last().text)
    }

    @Test fun eachOfTwoFixesUndoesOnlyItself() = check(sash) { vm, _, said ->
        vm.onFixes(row, newest())
        vm.onApply(optionOf(null, RealData.data, listOf(after), listOf(after, garchomp), 0.5, "Add Garchomp", cost = null) { Applied(it.copy(slots = it.slots + garchomp), "Added") }!!)
        val (first, second) = said.map { it.undo!! }
        vm.onUndo(first)
        assertEquals(listOf(before, garchomp), newest().slots)
        vm.onUndo(second)
        assertEquals(listOf(before, TeamSlot()), newest().slots)
        assertEquals(2, said.size)
    }

    @Test fun aFixThatNoLongerFitsChangesNothing() = check(option { null }) { _, saved, said ->
        assertEquals(emptyList<Team>(), saved)
        assertNull(said.single().undo)
    }
}
