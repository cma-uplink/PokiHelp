package app.pokihelp

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * HD spec §1: chrome shows words as written in code. Only short codes (type chips, KO verdict badge) and
 * eyebrow section headers keep caps. Counts `.uppercase()` calls, not the `{ it.uppercase() }` of replaceFirstChar.
 */
class ChromeCaseTest {
    private val root = File("src/main/java/app/pokihelp")
    private val upper = Regex("""(?<!\{ it)\.uppercase\(\)""")
    private val ds = "core/designsystem/components"
    private val expected = mapOf(
        "$ds/PixelText.kt" to 0, "$ds/PixelTopAppBar.kt" to 0, "$ds/PixelTabRow.kt" to 0, "$ds/PixelNavigationBar.kt" to 0,
        "$ds/PixelButton.kt" to 0, "$ds/SegmentedControl.kt" to 0, "$ds/PixelSnackbar.kt" to 0, "$ds/EmptyState.kt" to 0,
        "$ds/WeaknessGroup.kt" to 0,
        "$ds/PokemonListRow.kt" to 0,
        "$ds/SectionCard.kt" to 1, "$ds/SectionLabel.kt" to 1, // eyebrows
        "$ds/TypeChip.kt" to 1, // short codes
        "$ds/KoVerdictBadge.kt" to 0, // "2 hits", "Survives"; the KO codes are written in capitals
        "feature/home/HomeCards.kt" to 0, "feature/dex/DexScreen.kt" to 0, "feature/dex/DetailTabs.kt" to 0,
        "feature/teams/TeamSheets.kt" to 0, "ui/PokiHelpAppUi.kt" to 0,
    )

    @Test fun chromeShowsWordsAsWritten() {
        assertTrue("wrong working directory", root.isDirectory)
        val actual = expected.keys.associateWith { upper.findAll(File(root, it).readText()).count() }
        assertEquals(expected, actual)
    }

    @Test fun sheetHeadingsAreSentenceCase() {
        val sheets = listOf("TeamSheets.kt", "NameDialog.kt", "IncomingTeamSheet.kt").joinToString("\n") { File(root, "feature/teams/$it").readText() }
        assertTrue("Rename team" in sheets && "Imported with notes" in sheets)
        assertFalse("RENAME TEAM" in sheets || "IMPORTED WITH NOTES" in sheets)
    }

    @Test fun noPixelFontNamedInMainSources() {
        val offenders = root.walkTopDown().filter { it.extension == "kt" && "Silkscreen" in it.readText() }.map { it.name }.toList()
        assertTrue("Silkscreen is gone (H1); update the comments in $offenders", offenders.isEmpty())
    }
}
