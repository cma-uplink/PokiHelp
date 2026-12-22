package app.pokihelp.feature.dex

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DexListPlacedTest {
    // Declarations, imports and comments are not placements: strip them so a piece must be drawn or called.
    private val sources: List<String> = (File("src/main/java/app/pokihelp/feature/dex").listFiles { f -> f.name.startsWith("Dex") && f.extension == "kt" }!!.toList() +
        File("src/main/java/app/pokihelp/feature/dex/SearchUi.kt")).map { f ->
        f.readText().lines().filterNot { l ->
            val t = l.trim()
            t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") || Regex("""^(internal |private |public )?(@Composable )?fun """).containsMatchIn(t)
        }.joinToString("\n")
    }
    private val shinyMerged = "shinySpecies" in File("src/main/java/app/pokihelp/core/data/Preferences.kt").readText()

    @Test fun everyPieceOfTheOldDexListIsStillPlaced() {
        val pieces = listOf(
            "RecentSearches(", "SearchFilterChips(", "emptyStatRange(", "No Pokémon fits both", "Has all selected types",
            "No Pokémon marked", "No favourites yet", "Nothing found", "Clear filters", "Show all",
            "\"Filter Pokémon\"", "Owned only", "Favourites only", "By matchup", "TypePickerSheet(", "StatFilterSheet(",
            "\"Learns a move\"", "\"Has an ability\"", "PickSheet(\"Sort by\"", "\"Move category\"", "NotInChampionsTag(", "ItemTile(",
            "GridCells.Fixed(columns)", "HelpInTopBar(DEX_HELP)", "focusRequests", "onOpenMatchFinder", "onOpenCollection",
            "onSearchUsed(", "MoveSheet(m, legalLearners(", "ownedKey(s) in owned",
        ) + (if (shinyMerged) listOf("shinySpecies") else emptyList())
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
    }

    @Test fun theOldBarsAreGone() {
        assertFalse(sources.any { "dexHeaderScrolls" in it })
        assertFalse(sources.any { "LazyRow(" in it && "TypeFilterButton" in it })
    }
}
