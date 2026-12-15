package app.pokihelp.feature.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceLineTest {
    @Test fun `short source drops the battle count and the rating`() =
        assertEquals("Smogon · Reg M-C · Nov 2026", shortSource("Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles"))

    @Test fun `a source without a count stays whole`() = assertEquals("Day 1 · 8 top teams", shortSource("Day 1 · 8 top teams"))

    @Test fun `only a Smogon line explains Smogon, with its own rating`() {
        assertEquals(smogonNote("1630"), sourceNote("Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles"))
        assertEquals(null, sourceNote("Day 1 · 8 top teams"))
    }
}
