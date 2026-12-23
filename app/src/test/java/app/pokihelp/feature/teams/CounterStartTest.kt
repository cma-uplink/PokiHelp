package app.pokihelp.feature.teams

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 9 (Counters start): the start state keeps every choice it offered. */
class CounterStartTest {
    private val src = File("src/main/java/app/pokihelp/feature/teams/CounterScreen.kt").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")

    @Test fun theStartStillHoldsEveryChoice() {
        for (piece in listOf("Pick the Pokémon you worry about", "It gets its most used real set, and you can change any part.", "Pick threat",
            "Pick a threat", "BittoPose.Thinking", "No teams yet", "Build a quick team here to test it now, or make a full team in Teams.",
            "Quick team", "Build a quick team", "New team", "Create a team", "TeamPickerRow(", "Each Pokémon in the quick team uses its most used real set.",
            "Clear the quick team", "HelpInTopBar(COUNTERS_HELP)"))
            assertTrue("CounterScreen lost $piece", piece in src)
    }
}
