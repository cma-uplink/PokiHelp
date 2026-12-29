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

    @Test fun sectionsStandApartAndTheirTextIsCloseToTheHeading() {
        val blocks = shownLegalBlocks(parseLegal("# T\n\nEffective 21 December 2026\n\n## One\n\na\n\n- b\n- c\n\n## Two\n\nd\n"))
        assertEquals(listOf(0, 12, 4, 8, 8, 16, 4), blocks.indices.map { legalGap(blocks, it) })
    }

    @Test fun theDateLineIsQuiet() {
        assertTrue(isEffectiveLine("Effective 21 December 2026"))
        assertFalse(isEffectiveLine("Wardeko is free and unofficial."))
    }
}
