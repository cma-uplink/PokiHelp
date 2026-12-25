package app.pokihelp.feature.teams.brainui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BestSixLayoutTest {
    // Code only: import lines and comment lines don't count as "placed".
    private val src = File("src/main/java/app/pokihelp/feature/teams/brainui/BestSixScreen.kt").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")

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
        assertTrue("ReasonLine(Reason(\"none-marked\", NO_OWNED_LINE))" in src)
    }

    @Test fun bestSixKeepsEveryPart() {
        for (piece in listOf("Builds the strongest team from the Pokémon you have, and says why.", "Only my Pokémon", "Off lets all Pokémon in.", "NO_OWNED_TITLE, NO_OWNED_BODY", "Open team",
            "The rest are filled from all Pokémon and marked Not owned.", "Checking teams…", "Cancel", "BrainUnavailable()", "GradeBlock(", "are not owned.",
            "Timed out: best found in", "Checked ", "Try without…", "Keep…", "Couldn't save the team. Try again.", "Pick the Pokémon to leave out.", "BottomActionBar("))
            assertTrue("BestSixScreen lost $piece", piece in src)
    }
}
