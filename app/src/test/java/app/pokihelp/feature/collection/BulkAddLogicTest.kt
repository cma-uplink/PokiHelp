package app.pokihelp.feature.collection

import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkAddLogicTest {
    private val withBuild = OwnedEntry("garchomp", listOf(OwnedBuild("b", slot = TeamSlot("garchomp"))), 3)
    private val entries = listOf(withBuild, OwnedEntry("incineroar", addedAt = 1), OwnedEntry("gone", addedAt = 2))

    @Test fun applyTicksAddsRemovesAndKeepsAddedAt() {
        val out = applyTicks(entries, setOf("garchomp", "gone", "pelipper", "amoonguss"), 9)
        assertEquals(listOf(withBuild, OwnedEntry("gone", addedAt = 2), OwnedEntry("amoonguss", addedAt = 9), OwnedEntry("pelipper", addedAt = 9)), out)
        assertEquals(entries, applyTicks(entries, entries.map { it.speciesId }.toSet(), 9))
    }

    @Test fun changesAndRemovalQuestion() {
        val owned = entries.map { it.speciesId }.toSet()
        val ticked = owned - "garchomp" - "incineroar" + "pelipper"
        assertEquals(3, tickChanges(owned, ticked))
        assertEquals("Save 3 changes", changesLabel(3))
        assertEquals("No changes", changesLabel(0))
        assertEquals("1 change is not saved.", unsavedText(1)); assertEquals("14 changes are not saved.", unsavedText(14))
        val r = removal(entries, ticked)
        assertEquals(Removal(2, 1), r)
        assertEquals("Remove 2 Pokémon and their 1 build?", removalQuestion(r))
        assertEquals("Remove 1 Pokémon and its 3 builds?", removalQuestion(Removal(1, 3)))
    }

    @Test fun rowsFilterByTypesAndName() {
        val roster = teamRoster(RealData.data)
        val rows = bulkRows(roster, "", listOf("Dragon", "Ground"))
        assertTrue(rows.isNotEmpty() && rows.all { "Dragon" in it.types && "Ground" in it.types })
        assertEquals("garchomp", bulkRows(roster, "garchomp", emptyList()).first().id)
    }

    @Test fun buildEditsFollowTheEditorRules() {
        val e = BuildEdits(RealData.data)
        val s = TeamSlot("garchomp", "roughskin")
        assertEquals(s, e.ability(s, "intimidate")) // not Garchomp's
        assertEquals("sandveil", e.ability(s, "sandveil").ability)
        assertEquals(s, e.item(s, "nosuchitem"))
        assertEquals("lifeorb", e.item(s, "lifeorb").item)
        assertEquals(s, e.move(s, 0, "spore"))
        assertEquals("earthquake", e.move(s, 0, "earthquake").moves[0])
        assertEquals(Nature.JOLLY, e.nature(s, Nature.JOLLY).nature)
        val max = RealData.data.rules.maxSpPerStat
        assertEquals(Stats(0, max, 0, 0, 0, 0), e.sp(s, Stat.ATK, 999).sp)
    }
}
