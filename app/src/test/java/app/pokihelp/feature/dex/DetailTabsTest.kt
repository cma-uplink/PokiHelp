package app.pokihelp.feature.dex

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailTabsTest {
    @Test fun multiplierWordsKeepNumberWordAndColour() {
        assertEquals(listOf("Weak", "Weak", "Resists", "Resists", "Immune"), listOf(4.0, 2.0, 0.5, 0.25, 0.0).map(::multiplierWord))
    }

    @Test fun theTopShareRowIsBigger() {
        assertEquals(ShareRowStyle(48.dp, 12.dp, true), shareRowStyle(top = true))
        assertEquals(ShareRowStyle(36.dp, 8.dp, false), shareRowStyle(top = false))
    }

    @Test fun moveFiltersCountTypeAndCategories() {
        val s = previewDetailState(DetailTab.MOVES)
        assertEquals(0, moveFilterCount(s))
        assertEquals(3, moveFilterCount(s.copy(inputs = s.inputs.copy(moveType = "Ground", categories = setOf("Physical", "Special")))))
    }
}
