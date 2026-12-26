package app.pokihelp.feature.dex

import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.NATURE_STATS
import app.pokihelp.core.designsystem.components.natureAt
import app.pokihelp.core.designsystem.components.natureButtonLabel
import app.pokihelp.core.designsystem.components.natureSpoken
import app.pokihelp.core.designsystem.components.statMark
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailTabsTest {
    @Test fun multiplierWordsKeepNumberWordAndColour() {
        assertEquals(listOf("Weak", "Weak", "Resists", "Resists", "Immune"), listOf(4.0, 2.0, 0.5, 0.25, 0.0).map(::multiplierWord))
    }

    @Test fun theTopShareRowIsBigger() {
        assertEquals(ShareRowStyle(40.dp, 12.dp, true), shareRowStyle(top = true))
        assertEquals(ShareRowStyle(32.dp, 8.dp, false), shareRowStyle(top = false))
    }

    @Test fun moveFiltersCountTypeAndCategories() {
        val s = previewDetailState(DetailTab.MOVES)
        assertEquals(0, moveFilterCount(s))
        assertEquals(3, moveFilterCount(s.copy(inputs = s.inputs.copy(moveType = "Ground", categories = setOf("Physical", "Special")))))
    }

    @Test fun natureButtonSaysTheNatureAndItsStats() {
        assertEquals("Nature: Adamant · +Atk −SpA", natureButtonLabel(Nature.ADAMANT))
        assertEquals("Nature: Serious · neutral", natureButtonLabel(null))
        assertEquals("Nature: Quirky · neutral", natureButtonLabel(Nature.QUIRKY))
    }

    @Test fun natureCellsSayTheirStats() {
        assertEquals("Adamant, raises Atk, lowers SpA", natureSpoken(Nature.ADAMANT))
        assertEquals("Hardy, neutral, not in Champions", natureSpoken(Nature.HARDY))
        assertEquals("Serious, neutral", natureSpoken(Nature.SERIOUS))
    }

    @Test fun statMarksShowRaisedAndLowered() {
        assertEquals("▲", statMark(Stat.ATK, Stat.ATK, Stat.SPA))
        assertEquals("▼", statMark(Stat.SPA, Stat.ATK, Stat.SPA))
        assertEquals("", statMark(Stat.HP, Stat.ATK, Stat.SPA))
        assertEquals("", statMark(Stat.ATK, null, null))
    }

    @Test fun natureGridHoldsAll25NaturesOnce() {
        val cells = NATURE_STATS.flatMap { p -> NATURE_STATS.map { m -> natureAt(p, m) } }
        assertEquals(25, cells.size)
        assertEquals(Nature.entries.toSet(), cells.toSet())
        NATURE_STATS.forEach { assertEquals(null, natureAt(it, it).plus) } // diagonal is neutral
        assertEquals(Nature.ADAMANT, natureAt(Stat.ATK, Stat.SPA))
        assertEquals(listOf(Nature.HARDY, Nature.DOCILE, Nature.BASHFUL, Nature.QUIRKY, Nature.SERIOUS), NATURE_STATS.map { natureAt(it, it) })
    }
}
