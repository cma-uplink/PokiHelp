package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Compact wave 2, F1/F2/F4: the slot editor's section pieces are shared, and the editor uses the shared ones. */
class SharedSectionPiecesTest {
    private fun src(p: String) = File("src/main/java/app/pokihelp/$p").readText()

    @Test fun theEditorUsesTheSharedPieces() {
        val sheet = src("feature/teams/page/PokemonSheet.kt")
        assertEquals(5, Regex("""SectionLabel\("(Ability|Item|Nature|Moves|Stat Points)"\)""").findAll(sheet).count())
        assertTrue("OneRowChips(" in sheet)
        assertTrue("MoreChip(null, true," in sheet)
        for (gone in listOf("fun SheetLabel(", "fun OneLineChips(", "fun MoreChip(")) assertFalse(gone, gone in sheet)
        assertFalse("fun chipsThatFit(" in src("feature/teams/page/MostUsed.kt"))
    }

    @Test fun aSectionMayHoldANoTileQuestionMark() {
        val help = src("core/designsystem/components/HelpButton.kt")
        assertTrue("fun HelpButton(topic: HelpTopic, modifier: Modifier = Modifier, boxed: Boolean = true)" in help)
        assertFalse("Gallery only" in help)
        assertTrue("HelpQuestion(" in src("feature/prep/MassCalcScreen.kt"))
    }
}
