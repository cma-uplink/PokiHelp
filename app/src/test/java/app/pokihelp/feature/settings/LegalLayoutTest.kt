package app.pokihelp.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalLayoutTest {
    @Test fun theScreenSkipsOnlyTheTitle() {
        val blocks = parseLegal("# Terms\n\nEffective 21 December 2026\n\n## Not affiliated\n\n- one\n")
        assertEquals(
            listOf(LegalBlock.Paragraph("Effective 21 December 2026"), LegalBlock.Heading(2, "Not affiliated"), LegalBlock.Bullet("one")),
            shownLegalBlocks(blocks),
        )
    }

    @Test fun theDateLineIsQuiet() {
        assertTrue(isEffectiveLine("Effective 21 December 2026"))
        assertFalse(isEffectiveLine("Wardeko is free and unofficial."))
    }
}
