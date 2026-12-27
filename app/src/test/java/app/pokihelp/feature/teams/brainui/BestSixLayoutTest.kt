package app.pokihelp.feature.teams.brainui

import app.pokihelp.ui.Routes
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BestSixLayoutTest {
    // Code only: import lines and comment lines don't count as "placed".
    private fun code(name: String) = File("src/main/java/app/pokihelp/feature/teams/brainui/$name").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")
    private val src = code("BestSixScreen.kt")
    private val around = code("BuildAroundParts.kt")

    @Test fun oneGoldActionPerPhase() {
        assertEquals(listOf("Build team"), bestSixBar(BestSixPhase.IDLE)); assertEquals(listOf("Build team"), bestSixBar(BestSixPhase.FAILED))
        assertEquals(emptyList<String>(), bestSixBar(BestSixPhase.RUNNING)); assertEquals(listOf("Save team", "Build again"), bestSixBar(BestSixPhase.DONE))
        // Saved once: the gold action opens that team, so a second tap never saves a copy.
        assertEquals(listOf("Open team", "Build again"), bestSixBar(BestSixPhase.DONE, saved = true))
    }

    @Test fun nothingMarkedSaysBuildUsesAllPokemonAndHidesTheSwitch() {
        assertTrue("all Pokémon" in NO_OWNED_BODY)
        assertTrue("if (count != 0) OwnedOnlyRow(" in src)
        // After a build, one line instead of the big empty state above the result.
        assertTrue("ReasonLine(Reason(\"none-marked\", noOwnedLine(pick != null)))" in src)
        assertEquals("No Pokémon marked, so its partners come from all Pokémon.", noOwnedLine(true))
        assertEquals(NO_OWNED_LINE, noOwnedLine(false))
    }

    @Test fun bestSixKeepsEveryPart() {
        for (piece in listOf("Builds the strongest team from the Pokémon you have, and says why.", "Only my Pokémon", "Off lets all Pokémon in.", "NO_OWNED_TITLE, NO_OWNED_BODY", "Open team",
            "The rest are filled from all Pokémon and marked Not owned.", "Checking teams…", "Cancel", "BrainUnavailable()", "GradeBlock(",
            // UI wave B31: owned count and time-out merged into one line with the teams checked.
            "bestSixInfoLine(", "none owned", "stopped at ", "Checked ", "Try without…", "Keep…", "Couldn't save the team. Try again.", "Pick the Pokémon to leave out.", "BottomActionBar("))
            assertTrue("BestSixScreen lost $piece", piece in src)
    }

    /** "Not owned" only on a team that mixes owned and not owned picks: with none owned the info line says so once. */
    @Test fun notOwnedShowsOnlyOnAMixedTeam() {
        assertEquals(listOf(false, true, true, false), listOf(0, 1, 5, 6).map(::notOwnedTagShown))
        assertTrue(src.contains("if (!pick.candidate.owned && notOwnedTagShown(team.notOwnedCount)) NotOwnedTag()"))
        assertEquals("Checked 1,200 teams · none owned", bestSixInfoLine(1200, 6).replace('\u00A0', ' '))
    }

    @Test fun buildAroundKeepsEveryPart() {
        val both = src + "\n" + around
        // SectionLabel draws its text in capitals: "What it brings" shows as WHAT IT BRINGS.
        assertEquals("WHAT IT BRINGS", "What it brings".uppercase())
        for (piece in listOf(
            "\"Build around\"", "SectionLabel(\"What it brings\")", "SectionLabel(\"Watch out for\")", "SectionLabel(\"Partners should bring\")",
            "\"Build around a Pokémon\"", "\"Your pick\"", "\"Change\"", "PixelIcons.teams", "chevron = true", "SpeciesPickerSheet(",
            "Picks partners that cover its weak spots and bring what it lacks, using common VGC team-building practice. These are guides, not rules.",
            "oneLine = true", "pick.anchorReasons", "HelpInTopBar(", "TitleInTopBar(",
        )) assertTrue("Build around lost $piece", piece in both)
    }

    @Test fun oneGoldActionPerPhaseWithAnchor() {
        // The anchor changes the page, never the bar: still one gold action per phase.
        assertTrue("val bar = bestSixBar(phase, saved = savedId != null)" in src)
        assertEquals(listOf("Build team"), bestSixBar(BestSixPhase.IDLE))
        assertEquals(listOf("Save team", "Build again"), bestSixBar(BestSixPhase.DONE))
        assertEquals(listOf("Open team", "Build again"), bestSixBar(BestSixPhase.DONE, saved = true))
        assertEquals("Build around", bestSixTitle("garchomp"))
        assertEquals("Best 6", bestSixTitle(null))
    }

    @Test fun needsFoldIntoOneLine() {
        assertEquals("Trick Room, Fake Out, Covers Ice and Fairy", needsLine(listOf("Trick Room", "Fake Out", "Covers Ice", "Covers Fairy")))
        assertEquals("Tailwind, Covers Ground", needsLine(listOf("Tailwind", "Covers Ground")))
        assertEquals("Covers Ice, Fairy and Dragon", needsLine(listOf("Covers Ice", "Covers Fairy", "Covers Dragon")))
        assertEquals("Intimidate", needsLine(listOf("Intimidate")))
    }

    @Test fun buildAroundRoute() {
        assertEquals("bestsix", Routes.bestSix())
        assertEquals("bestsix?around=garchomp", Routes.bestSix("garchomp"))
        assertEquals("bestsix?around={around}", Routes.BEST_SIX)
    }

    @Test fun controlsCopyAndPlacement() {
        val both = src + "\n" + around
        for (piece in listOf("\"Leave out\"", "\"Must have\"", "\"Skip the 10 most used\"", "\"Up to 5\"", "OneRowChips(", "PixelFilterChip(", "PixelSwitch(")) assertTrue("controls lost $piece", piece in both)
        // Idle only (idle covers a failed build too), and the bar still has its one gold action.
        assertTrue("if (idle) BestSixControls(" in src)
        assertEquals("Leave out", LEAVE_OUT)
        assertEquals("Must have", MUST_HAVE)
        assertEquals("Skip the 10 most used", SKIP_TOP)
        assertEquals("Up to 5", MUST_HAVE_LIMIT)
    }

    @Test fun controlChipsShowTheirCount() {
        assertEquals("Leave out", choiceChipLabel(LEAVE_OUT, 0))
        assertEquals("Leave out · 2", choiceChipLabel(LEAVE_OUT, 2))
        assertEquals("Must have · 5", choiceChipLabel(MUST_HAVE, 5))
    }

    @Test fun controlPickersOfferNoMegaAndNeverTheAnchor() {
        val roster = choiceRoster(app.pokihelp.RealData.data, anchor = "charizardmegay")
        assertTrue(roster.none { it.isMega })
        assertTrue(roster.none { it.id == "charizard" })
        assertTrue(roster.any { it.id == "garchomp" })
    }

    @Test fun otherPicksCopyAndPlacement() {
        assertEquals("Other picks", OTHER_PICKS)
        assertEquals("Your swap", YOUR_SWAP)
        assertEquals("No other pick fits this slot", NO_OTHER_PICK)
        // Inside each member card except the anchor's, as one 48 dp row with a chevron; the bar keeps its one gold action.
        assertTrue("if (!(anchored && pick.slotIndex == 0)) OtherPicks(" in src)
        assertTrue("if (swappedIn) YourSwapTag()" in src)
        assertTrue("ExpandRow(OTHER_PICKS" in around)
        assertTrue("SkeletonRows(" in around)
        assertTrue("heightIn(min = 48.dp)" in around)
        assertTrue("val bar = bestSixBar(phase, saved = savedId != null)" in src)
    }
}
