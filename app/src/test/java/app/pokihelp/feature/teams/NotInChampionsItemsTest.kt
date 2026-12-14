package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotInChampionsItemsTest {
    private val data = RealData.data

    @Test fun onlyStonesOfUpcomingMegasAreOut() {
        assertEquals(setOf("darkranite", "magearnite", "zeraorite", "zygardite"), data.notInChampionsItems)
    }

    @Test fun legalStonesAndStaplesStayIn() {
        listOf("garchompite", "charizarditex", "lifeorb", "choicescarf", "sitrusberry").forEach {
            assertTrue(it, it in data.itemsById && it !in data.notInChampionsItems)
        }
    }

    @Test fun holdingOneIsAWarning() {
        val team = teamOf(snorlaxSlot.copy(item = "zeraorite"))
        assertTrue(validateTeam(team, data).any { "Zeraorite, which is not in Champions yet" in it.text })
    }

    @Test fun editorStateCarriesTheSet() {
        assertEquals(data.notInChampionsItems, buildEditorState(teamOf(TeamSlot()), data).notInChampionsItems)
    }
}
