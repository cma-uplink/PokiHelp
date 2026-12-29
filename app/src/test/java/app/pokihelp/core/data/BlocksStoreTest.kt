package app.pokihelp.core.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.RealData
import app.pokihelp.feature.settings.BlockTarget
import app.pokihelp.feature.settings.EVERY_TEAM
import app.pokihelp.feature.settings.SUGGEST_AGAIN
import app.pokihelp.feature.settings.THIS_TEAM
import app.pokihelp.feature.settings.blockChoices
import app.pokihelp.feature.settings.blockRows
import app.pokihelp.feature.settings.blockTargets
import app.pokihelp.feature.settings.blocksLine
import app.pokihelp.feature.settings.putBack
import app.pokihelp.feature.settings.suggestedAgain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocksStoreTest {
    private val ds = MemoryPrefsStore()
    private val store = BlocksStore(ds, io = Dispatchers.Unconfined)
    private val key = stringPreferencesKey("blocks_json")
    private val chomp = Block(BlockKind.POKEMON, "garchomp")
    private val protectT1 = Block(BlockKind.MOVE, "protect", "t1")

    @Test fun savesReadsAndNeverDuplicates() = runBlocking<Unit> {
        assertEquals(BlocksState(emptyList()), store.state.first())
        assertTrue(store.update { it + chomp + protectT1 + chomp })
        assertEquals(listOf(chomp, protectT1), store.state.first().blocks)
        assertTrue(store.update { it - chomp })
        assertEquals(listOf(protectT1), store.state.first().blocks)
    }

    @Test fun anUnreadableEntryIsKeptAndAnUnreadableListIsNeverOverwritten() = runBlocking<Unit> {
        ds.edit { it[key] = """[{"kind":"POKEMON","id":"garchomp"},{"kind":"FUTURE","id":"x"}]""" }
        assertEquals(BlocksState(listOf(chomp), unreadable = 1), store.state.first())
        assertTrue(store.update { it + protectT1 })
        assertTrue("FUTURE" in ds.data.first()[key]!!)
        ds.edit { it[key] = "not json" }
        assertTrue(store.state.first().error)
        assertFalse(store.update { it + chomp })
        assertEquals("not json", ds.data.first()[key])
    }

    @Test fun everyTeamTakesThePlaceOfTeamBlocks() {
        val wide = protectT1.copy(teamId = null)
        assertEquals(listOf(chomp, wide), withBlock(listOf(protectT1, chomp), wide))
        assertEquals("already covered", listOf(wide), withBlock(listOf(wide), protectT1))
        assertEquals(listOf(protectT1, protectT1.copy(teamId = "t2")), withBlock(listOf(protectT1), protectT1.copy(teamId = "t2")))
    }

    // The menu and the Settings list

    private val protect = BlockTarget(BlockKind.MOVE, "protect", "Protect")

    @Test fun theMenuOffersOnlyWhatChangesSomething() {
        assertEquals(listOf(THIS_TEAM, EVERY_TEAM), blockChoices(emptyList(), protect, "t1"))
        assertEquals(listOf(EVERY_TEAM), blockChoices(emptyList(), protect, null))
        assertEquals(listOf(EVERY_TEAM, SUGGEST_AGAIN), blockChoices(listOf(protectT1), protect, "t1"))
        assertEquals(listOf(THIS_TEAM, EVERY_TEAM), blockChoices(listOf(protectT1), protect, "t2"))
        assertEquals(listOf(SUGGEST_AGAIN), blockChoices(listOf(protectT1.copy(teamId = null)), protect, "t1"))
    }

    @Test fun undoPutsBackOnlyThatThing() {
        val before = listOf(protectT1)
        val after = withBlock(before, protectT1.copy(teamId = null)) + chomp
        assertEquals(listOf(chomp, protectT1), putBack(after, before, protect))
        assertEquals(listOf(chomp), putBack(after, emptyList(), protect))
        assertEquals(listOf(protectT1.copy(teamId = "t2")), suggestedAgain(listOf(protectT1, protectT1.copy(teamId = "t2")), protect, "t1"))
    }

    @Test fun theListNamesThingsAndTeams() {
        val rows = blockRows(RealData.data, listOf(chomp, protectT1, protectT1.copy(teamId = "gone"), Block(BlockKind.ITEM, "nosuchitem")), mapOf("t1" to "Rain"))
        assertEquals(listOf(BlockKind.POKEMON, BlockKind.MOVE, BlockKind.ITEM), rows.map { it.first })
        assertEquals(listOf("Garchomp" to EVERY_TEAM, "Protect" to "Deleted team", "Protect" to "Rain", "nosuchitem" to EVERY_TEAM), rows.flatMap { it.second }.map { it.name to it.where })
        assertEquals("1 Pokémon and 1 move blocked", blocksLine(BlocksState(listOf(chomp, protectT1, protectT1.copy(teamId = "t2")))))
        val targets = blockTargets(RealData.data, TeamSlot("garchomp", item = "lifeorb", moves = listOf("protect", null, null, null)))
        assertEquals(listOf("Garchomp", "Life Orb", "Protect"), targets.map { it.name })
    }
}
