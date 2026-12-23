package app.pokihelp.feature.teams.weakness

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchFinderStillPlacedTest {
    // Code only: import lines and comment lines don't count as "placed".
    private val finder = File("src/main/java/app/pokihelp/feature/teams/weakness/MatchFinderScreen.kt").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")

    @Test fun theFinderKeepsEveryPart() {
        for (piece in listOf("HelpInTopBar(MatchFinderHelp)", "typesPhrase(", "Your team is weak to", "Owned first", "Count abilities",
            "Pick a Pokémon above, or tap one of today's top threats.", "Which Pokémon gives you trouble?", "From your teams", "Pick types instead", "SpeciesPickerSheet(", "No matches", "best matches first", "stickyHeader(", "finderReason(", "Show Pokémon that"))
            assertTrue("MatchFinderScreen lost $piece", piece in finder)
    }
}
