package app.pokihelp.feature.dex

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PokemonPagePlacedTest {
    private val shinyMerged = "shinySpecies" in File("src/main/java/app/pokihelp/core/data/Preferences.kt").readText()

    // Declarations, imports and comments are not placements: strip them so a piece must be drawn or called.
    private val sources: List<String> = (File("src/main/java/app/pokihelp/feature/dex").listFiles { f -> f.name.startsWith("Detail") && f.extension == "kt" }!!.toList() +
        File("src/main/java/app/pokihelp/feature/dex/MoveSheetContent.kt") + File("src/main/java/app/pokihelp/feature/dex/StatBlock.kt")).map { f ->
        f.readText().lines().filterNot { l ->
            val t = l.trim()
            t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") || Regex("""^(internal |private |public )?(@Composable )?fun """).containsMatchIn(t)
        }.joinToString("\n")
    }

    @Test fun everyPieceOfTheOldTabsIsStillPlaced() {
        val pieces = listOf(
            "STAT_BLOCK_HEAD", "totalSpoken(", "Stat Points", "SpSlider(", "spHelp(", "spSpent(",
            "NatureGrid(", "NatureField(", "megaNotes.forEach", "onOpenAbility",
            "LoadProblem.Unreadable", "LoadProblem.Offline", "No usage data yet", "NotFoundPage(", " ladder", "::usageSummary", "rankMoveText(",
            "SourceLine(", "LADDER_NOTE", "LIVE_SHARES_NOTE", "TournamentUse(", "No tournament numbers here", "UsageTrend(",
            "Other items", "Other spreads", "Teammates", "\"Ladder\"", "\"Tournament\"",
            "SectionLabel(\"Damage taken\")", "matchupHelp(", "Neutral (×1) from the other", "ABILITY_RULE_NOTE", "Find counters", "Open counter finder",
            "usageNotes(", "notesInSourceLine(", "TOUR_NOTE",
            "Moves not announced yet", "No moves in the data", "No moves match", "\"Clear filters\"", "MoveListHeader(",
            "No description in the game data yet.", "spreadNote(", "calcSupportNote(", "Learned by", "NotInChampionsTag(",
        )
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
    }

    @Test fun everyPieceOfTheOldHeaderIsStillPlaced() {
        val pieces = listOf(
            "OwnedToggleButton(", "toggleFeedback", "can't be used in the Damage Calc yet", "sharedPokemon(\"sprite-", "sharedPokemon(\"name-",
            "SpriteViewer(", "dexNumber(", "NotInChampionsNote(", "Upcoming", "Champions legal", "onShiny(", "\"Shiny\"", "formLabel(",
            "onCompare", "onOpenInCalc", "windowInsetsTopHeight(WindowInsets.safeDrawing)",
        ) + (if (shinyMerged) listOf("IconMeaning.Shiny") else emptyList())
        assertEquals(emptyList<String>(), pieces.filter { piece -> sources.none { piece in it } })
    }

    // Compact wave 2 (items 1, 2, 14, 15): the Pokémon page's sections sit on the page, the team slot editor's look; help is behind a "?".
    @Test fun thePagesSectionsAreNotCards() {
        val all = sources.joinToString("\n")
        for (gone in listOf("EyebrowCard(", "PixelCard(", "megaNotes.forEach { InfoCallout", "HonestyNote(note)", "spInfo", "spCaption", "spHeader", "Who beats", "BittoImage(")) assertFalse(gone, gone in all)
        assertTrue("STAT_BLOCK_HEAD" in all && "SectionLabel(\"Ability\"" in all)
        assertEquals(2, Regex("""HelpButton\((spHelp|matchupHelp)\(""").findAll(all).count())
        assertTrue("NatureField(" in all) // B10: the field names itself, "Nature" (no longer bare)
        assertTrue("InfoCallout(it)" in File("src/main/java/app/pokihelp/feature/dex/MoveSheetContent.kt").readText()) // its one remaining place
    }

    @Test fun theHeaderIsAFlatTint() = assertFalse(sources.any { "heroBands(" in it })

    /** The collapsed overlay draws its own tab row over the list's: the list's hides from TalkBack meanwhile. */
    @Test fun talkBackFindsOneTabRowWhileCollapsed() {
        val screen = File("src/main/java/app/pokihelp/feature/dex/DetailScreen.kt").readText()
        assertTrue(Regex("""item(\(contentType = "tabs"\))? \{ Box\(if \(collapsed\) Modifier\.clearAndSetSemantics \{\} else Modifier(\.tourSpot\(TourSpot\.PokemonTabs\))?\) \{ SideInsets \{ DetailTabRow\(""").containsMatchIn(screen))
    }
}
