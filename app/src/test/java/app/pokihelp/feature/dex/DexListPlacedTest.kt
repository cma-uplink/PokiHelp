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
            "RecentSearches(", "SearchFilterChips(", "emptyStatRange(", "No Pokémon fits both", "With two types, a Pokémon has both.",
            "No Pokémon marked", "Tap the star on a Pokémon’s page to keep it here.", " found\", filtersOnText(", "Clear filters", "My Pokémon",
            "\"Filter Pokémon\"", "Owned only", "Favourites only", "By matchup", "TypePickerSheet(", "StatFilterSheet(",
            "NameFilterSheet(FilterGroup.MOVE", "NameFilterSheet(FilterGroup.ABILITY", "DexSortDialog(", "MovePart.CATEGORY", "championsCaption(", "ItemTile(",
            "GridCells.Fixed(columns)", "HelpInTopBar(dexHelp(f.tab))", "\"Show all\"", "SHOWN_VALUE", "focusRequests", "onOpenMatchFinder", "onOpenCollection",
            "onSearchUsed(", "onOpenMove(m.id)", "DexActiveChips(", "ownedKey(s) in owned",
        ) + (if (shinyMerged) listOf("shinySpecies") else emptyList())
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
    }

    @Test fun theOldBarsAreGone() {
        assertFalse(sources.any { "dexHeaderScrolls" in it })
        assertFalse(sources.any { "LazyRow(" in it && "TypeFilterButton" in it })
    }
}
