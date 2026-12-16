package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.weavileSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TeamPageLogicTest {
    private val rules = RealData.data.rules
    private val done = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 2, 0, 0, 32, 0), listOf("fakeout", "flareblitz", "partingshot", "protect"))

    private fun view(slot: TeamSlot) = buildEditorState(teamOf(slot), RealData.data).slots[0]

    @Test fun aCardIsUnfinishedUntilEveryPartIsSet() {
        fun unfinished(slot: TeamSlot) = isUnfinished(view(slot), rules)
        assertFalse(unfinished(done))
        assertTrue(unfinished(done.copy(item = null)))
        assertTrue(unfinished(done.copy(ability = null)))
        assertTrue(unfinished(done.copy(moves = listOf("fakeout", null, "protect", "flareblitz"))))
        assertTrue(unfinished(done.copy(sp = Stats(32, 1, 0, 0, 32, 0)))) // 65 of 66
        assertFalse(unfinished(TeamSlot())) // empty is empty, not unfinished
    }

    /** Ditto learns one move: with it, nothing is left to do. */
    @Test fun aPokemonWithFewMovesNeedsOnlyThose() {
        val ditto = TeamSlot("ditto", "imposter", "choicescarf", Nature.RELAXED, Stats(32, 0, 32, 0, 2, 0), listOf("transform", null, null, null))
        assertEquals(1, view(ditto).learnable.size)
        assertFalse(isUnfinished(view(ditto), rules))
        assertTrue(isUnfinished(view(ditto.copy(moves = List(4) { null })), rules))
    }

    @Test fun theChosenMemberIsFollowedThroughSwapsAndStaysThroughEdits() {
        val t = teamOf(weavileSlot, snorlaxSlot).slots
        val swapped = teamOf(weavileSlot, snorlaxSlot).withSlotsSwapped(0, 1).slots
        assertEquals(1, followed(0, t, swapped)) // Weavile went to slot 2
        assertEquals(0, followed(1, swapped, t)) // and back, as Undo does
        assertEquals(0, followed(0, t, listOf(weavileSlot.copy(item = "lifeorb")) + t.drop(1))) // edited in place
        assertEquals(0, followed(0, t, listOf(TeamSlot()) + t.drop(1))) // removed: the slot stays chosen
        assertEquals(3, followed(3, t, swapped)) // an empty slot follows nobody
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

    /** The other half of section 7: each piece the old editor held is still placed by the page, not only defined somewhere. */
    @Test fun everyPieceOfTheOldEditorIsStillPlaced() {
        val sources = File("src/main/java/app/pokihelp/feature/teams/page").listFiles()!!.filter { it.extension == "kt" }
            .flatMap { f -> f.readLines().map { it.trim() } }.filterNot { it.startsWith("import ") || it.startsWith("*") || it.startsWith("/") || "fun " in it.substringBefore("(") }
        val pieces = listOf(
            "ItemSheet(", "NatureSheet(", "MoveSheet(", "SpSlider(", "StatGrid(", "SlotTipsCard(", "SuggestedItems(", "ownedBuildActions(", "slotMenu(", // the sheet
            "GradeCard(", "FixItSheet(", "FixButton(", "SuggestPokemonButton(", "onOpenWeakness", "HitPips(", "onOpenCounters(", "Attacks(", // the tabs; the counter cards became the two lists on Damage
            "toolsMenu(", "TeamNoteCard(", "RenameSheet(", "MoveToFolderSheet(", "shareActions", "UndoButton(", "onRedo()", "onOpenHistory()", "onDelete()", // the bar
        )
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
    }

    @Test fun theStripMarksUnfinishedPokemonAndTabsStayBelowIt() {
        assertFalse(stripShown(scroll = 0, cardsEnd = 600, tabsHeight = 250))
        assertFalse(stripShown(scroll = 600, cardsEnd = 600, tabsHeight = 250)) // the tabs have just reached the top
        assertTrue(stripShown(scroll = 850, cardsEnd = 600, tabsHeight = 250))
    }
}
