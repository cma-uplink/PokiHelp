package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.WidthClass
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickToolColumnsTest {
    @Test fun compactIsTwoByTwoAndWiderIsOneRow() {
        assertEquals(2, quickToolColumns(WidthClass.Compact))
        assertEquals(4, quickToolColumns(WidthClass.Medium))
        assertEquals(4, quickToolColumns(WidthClass.Expanded))
    }
}
