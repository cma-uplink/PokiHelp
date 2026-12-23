package app.pokihelp.feature.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 10 Task 2: the "Team sheet for" picker names each team's Pokémon and keeps its choices. */
class TeamSheetPickerTest {
    private val src = File("src/main/java/app/pokihelp/feature/pro/ProHubScreen.kt").readLines()
        .filterNot { val t = it.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
        .joinToString("\n")

    @Test fun eachTeamRowNamesItsPokemon() {
        assertEquals("Rain Balance: Pelipper, Archaludon", teamSheetRowSpoken("Rain Balance", listOf("Pelipper", "Archaludon")))
        assertEquals("Team 1: no Pokémon yet", teamSheetRowSpoken("Team 1", emptyList()))
    }

    @Test fun thePickerKeepsItsChoices() {
        for (piece in listOf("Team sheet for", "Make a team first", "Team sheets print a saved team.", "Routes.teamSheet(", "Routes.TEAMS", "OneLineText(team.name"))
            assertTrue("ProHubScreen lost $piece", piece in src)
    }
}
