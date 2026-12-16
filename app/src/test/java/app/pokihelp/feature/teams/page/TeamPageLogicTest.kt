package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.weavileSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamPageLogicTest {
    private val rules = RealData.data.rules
    private val done = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 2, 0, 0, 32, 0), listOf("fakeout", "flareblitz", "partingshot", "protect"))

    @Test fun aCardIsUnfinishedUntilEveryPartIsSet() {
        assertFalse(isUnfinished(done, rules))
        assertTrue(isUnfinished(done.copy(item = null), rules))
        assertTrue(isUnfinished(done.copy(ability = null), rules))
        assertTrue(isUnfinished(done.copy(moves = listOf("fakeout", null, "protect", "flareblitz")), rules))
        assertTrue(isUnfinished(done.copy(sp = Stats(32, 1, 0, 0, 32, 0)), rules)) // 65 of 66
        assertFalse(isUnfinished(TeamSlot(), rules)) // empty is empty, not unfinished
    }

    @Test fun theCardsWordsNameEverythingShown() {
        assertEquals("Slot 1, empty. Pick a Pokémon", cardWords(0, null, null, false))
        assertEquals("Slot 2, Incineroar, Sitrus Berry", cardWords(1, "Incineroar", "Sitrus Berry", false))
        assertEquals("Slot 3, Weavile, no item, unfinished", cardWords(2, "Weavile", null, true))
    }

    @Test fun cardNamesStepDownToFontSizeOneAndNoFurther() {
        assertEquals(listOf(1f), nameScales(1f))
        assertEquals(listOf(1f), nameScales(0.85f)) // a small font is never made smaller
        assertEquals(listOf(1f, 0.75f, 0.5f), nameScales(2f))
    }

    @Test fun aCardDropsOnTheCellUnderIt() {
        assertEquals(0, dropTarget(0, 20f, 10f, cellW = 100f, cellH = 80f)) // hardly moved
        assertEquals(1, dropTarget(0, 60f, 0f, 100f, 80f))
        assertEquals(5, dropTarget(0, 210f, 90f, 100f, 80f))
        assertEquals(2, dropTarget(5, 30f, -70f, 100f, 80f))
        assertEquals(3, dropTarget(0, -300f, 900f, 100f, 80f)) // past the edge: the nearest cell
    }

    @Test fun swappingTwoSlotsKeepsTheRest() {
        val t = teamOf(weavileSlot, snorlaxSlot)
        assertEquals(listOf("weavile", null, null, "snorlax"), t.withSlotsSwapped(1, 3).slots.take(4).map { it.speciesId })
        assertEquals(t, t.withSlotsSwapped(2, 2))
    }

    @Test fun tabsAreTwoRowsOfThreeOnPhonesAndOneRowOnWideScreens() {
        assertEquals(listOf(listOf("Summary", "Defense", "Offense"), listOf("Threats", "Speed", "Damage")), tabRows(wide = false).map { r -> r.map { it.label } })
        assertEquals(1, tabRows(wide = true).size)
    }

    /** Spec section 7: nothing the old editor held may become unreachable. The tabs hold the rest. */
    @Test fun everythingTheOldEditorHeldIsInAMenu() {
        val opened = mutableListOf<String>()
        val menu = teamMenu(canRedo = true, note = "", folder = null) { opened += it.name }
        assertEquals(listOf("Redo", "Rename", "Share", "Notes", "History", "Tools", "Move to folder", "Print", "Delete"), menu.map { it.label })
        menu.forEach { it.onClick() }
        assertEquals(TeamMenuPick.entries.map { it.name }, opened)
        assertEquals("Rename", teamMenu(canRedo = false, note = "", folder = null) {}.first().label)
        val routes = mutableListOf<String>()
        val tools = toolsMenu("t1", onPlan = { routes += "plan" }, onMetaCheck = { routes += "meta" }, onOpen = { routes += it })
        assertEquals(listOf("Battle plan", "Meta check", "Team sheet", "Track a battle", "Match stats"), tools.map { it.label })
        tools.forEach { it.onClick() }
        assertEquals(5, routes.distinct().size)
        assertEquals(listOf("Optimize SP", "Vs the meta", "Remove"), slotMenu("t1", 2, {}, {}).map { it.label })
    }
}
