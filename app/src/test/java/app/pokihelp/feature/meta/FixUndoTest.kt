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

    private fun check(option: FixOption, then: (MetaViewModel, MutableList<Team>, MutableList<MetaMessage>) -> Unit) {
        val saved = mutableListOf<Team>()
        val said = mutableListOf<MetaMessage>()
        val vm = MetaViewModel(
            RealData.data, flowOf(null), flowOf(null), flowOf(BattleFormat.DOUBLES), flowOf(TeamsState(listOf(team))), flowOf(emptyMap()), emptyFlow(),
            { UpdateResult.UP_TO_DATE }, { true }, { saved += it }, { null }, { _, _ -> }, { "id" }, work = Dispatchers.Unconfined,
        )
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch { vm.messages.collect { said += it } }
        vm.onFixes(row, team)
        assertNotNull(vm.fixes.value)
        vm.onApply(option)
        then(vm, saved, said)
        scope.cancel()
    }

    private fun option(apply: (Team) -> Applied?) = optionOf(null, RealData.data, listOf(before), listOf(after), 0.9, "Give Focus Sash", cost = null, apply = apply)!!

    @Test fun undoPutsTheTeamBack() = check(option { Applied(it.copy(slots = listOf(after)), "Fix applied") }) { vm, saved, said ->
        assertEquals(listOf(after), saved.single().slots)
        assertNull(vm.fixes.value)
        assertEquals("Fix applied" to team, said.single().text to said.single().undo)
        vm.onUndo(said.single().undo!!)
        assertEquals(team, saved.last())
    }

    @Test fun aFixThatNoLongerFitsChangesNothing() = check(option { null }) { _, saved, said ->
        assertEquals(emptyList<Team>(), saved)
        assertNull(said.single().undo)
    }
}
