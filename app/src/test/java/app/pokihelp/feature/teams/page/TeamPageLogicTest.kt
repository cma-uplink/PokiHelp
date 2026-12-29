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
        assertEquals("Slot 2, Incineroar, Sitrus Berry, its set has something to check", cardWords(1, "Incineroar", "Sitrus Berry", false, check = true))
    }

    @Test fun theTabsAreOneRowInTabOrder() =
        assertEquals(listOf("Summary", "Defense", "Offense", "Threats", "Speed", "Damage"), teamTabLabels())

    @Test fun aMemberDropsOnTheColumnUnderIt() {
        assertEquals(0, dropTarget(0, 20f, 60f))   // hardly moved
        assertEquals(1, dropTarget(0, 31f, 60f))
        assertEquals(3, dropTarget(0, 200f, 60f))
        assertEquals(3, dropTarget(5, -130f, 60f))
        assertEquals(0, dropTarget(0, -50f, 60f))  // past the edge: the nearest
        assertEquals(5, dropTarget(0, 900f, 60f))
        assertEquals(1, dropTarget(2, 60f, 60f, rtl = true)) // right is towards slot 1 in RTL
        assertEquals(4, dropTarget(2, -120f, 60f, rtl = true))
    }

    @Test fun theStripFillsAPhoneAndGivesWayOnANarrowOne() {
        assertEquals(48, stripSprite(328f, StripPlace.ROW)) // six of 48 and five gaps of 8: a 360dp phone's page exactly
        assertEquals(42, stripSprite(296f, StripPlace.ROW))
        assertEquals(48, stripSprite(900f, StripPlace.ROW))
        assertEquals(32, stripSprite(212f, StripPlace.BAR))
    }

    @Test fun theShrinkKnowsItsSavingBeforeTheCompactHeaderIsMeasured() {
        assertEquals(60, savedHeight(fullPx = 300, compactPx = 240, estimatePx = 200))
        assertEquals(100, savedHeight(300, 0, 200)) // unmeasured: the estimate
        assertEquals(0, savedHeight(150, 0, 200))
        assertFalse(compactHeader(scroll = 30, maxScroll = 110, wasCompact = false, startPx = 24, savedPx = savedHeight(300, 0, 200))) // a short page stays full
    }

    @Test fun swappingTwoSlotsKeepsTheRest() {
        val t = teamOf(weavileSlot, snorlaxSlot)
        assertEquals(listOf("weavile", null, null, "snorlax"), t.withSlotsSwapped(1, 3).slots.take(4).map { it.speciesId })
        assertEquals(t, t.withSlotsSwapped(2, 2))
    }

    /** Spec section 7: nothing the old editor held may become unreachable. The tabs hold the rest. */
    @Test fun everythingTheOldEditorHeldIsInAMenu() {
        val opened = mutableListOf<String>()
        val menu = teamMenu(canRedo = true, build = IMPROVE_TEAM) { opened += it.name }
        assertEquals(listOf("Redo", "Improve this team", "Rename", "Share", "Notes", "History", "Tools", "Move to folder", "Print", "Delete"), menu.map { it.label })
        menu.forEach { it.onClick() }
        assertEquals(TeamMenuPick.entries.map { it.name }, opened)
        assertEquals("Rename", teamMenu(canRedo = false) {}.first().label)
        val routes = mutableListOf<String>()
        val tools = toolsMenu("t1", onPlan = { routes += "plan" }, onMetaCheck = { routes += "meta" }, onOpen = { routes += it })
        assertEquals(listOf("Battle plan", "Meta check", "Compare teams", "Team sheet", "Track a battle", "Match stats"), tools.map { it.label })
        tools.forEach { it.onClick() }
        assertEquals(6, routes.distinct().size)
        assertTrue("compare opens with this team", "teamcompare?a=t1" in routes)
        assertEquals(listOf("Optimize SP", "Vs the meta", "Remove"), slotMenu("t1", 2, {}, {}).map { it.label })
    }

    /** The other half of section 7: each piece the old editor held is still placed by the page, not only defined somewhere. */
    @Test fun everyPieceOfTheOldEditorIsStillPlaced() {
        val sources = File("src/main/java/app/pokihelp/feature/teams/page").listFiles()!!.filter { it.extension == "kt" }
            .flatMap { f -> f.readLines().map { it.trim() } }.filterNot { it.startsWith("import ") || it.startsWith("*") || it.startsWith("/") || "fun " in it.substringBefore("(") }
        val pieces = listOf(
            "ItemSheet(", "NatureSheet(", "MoveSheet(", "StatPointsGrid(", "SlotTipsBody(", "SuggestedItems(", "ownedBuildActions(", "slotMenu(", // the sheet
            "GradeRow(", "Fixes(", "BuilderButtons(", "onOpenWeakness", "TypeCountGrid(", "SpeciesPickerSheet(", "MoveSection(", // the tabs (Offense's pips became the shared type grid); the counter cards became Damage's two attack lists, any foe its "+"
            "toolsMenu(", "TeamNotesSheet(", "RenameDialog(", "MoveToFolderSheet(", "shareActions", "actions::onUndo", "onRedo()", "onOpenHistory()", "onDelete()", // the bar
        )
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
        assertTrue("SpSlider(" in File("src/main/java/app/pokihelp/feature/teams/SetParts.kt").readText()) // the slider of [StatPointsGrid]
    }
}
