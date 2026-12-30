package app.pokihelp.feature.dex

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

    @Test fun moveFiltersCountTypeAndCategories() {
        val s = previewDetailState(DetailTab.MOVES)
        assertEquals(0, moveFilterCount(s))
        assertEquals(3, moveFilterCount(s.copy(inputs = s.inputs.copy(moveTypes = setOf("Ground"), categories = setOf("Physical", "Special")))))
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

    /** The game's own table: Serious first, then every raised and lowered pair; the four neutral ones Champions lacks leave empty places. */
    @Test fun natureTableIsTheGames() {
        val cells = NATURE_STATS.flatMap { p -> NATURE_STATS.map { m -> natureAt(p, m) } }
        assertEquals(app.pokihelp.core.domain.CHAMPIONS_NATURES.toSet(), cells.filterNotNull().toSet())
        assertEquals(21, cells.filterNotNull().size)
        assertEquals(listOf(Nature.SERIOUS, null, null, null, null), NATURE_STATS.map { natureAt(it, it) })
        assertEquals(listOf(Nature.SERIOUS, Nature.LONELY, Nature.ADAMANT, Nature.NAUGHTY, Nature.BRAVE), NATURE_STATS.map { natureAt(Stat.ATK, it) })
        assertEquals(Nature.QUIET, natureAt(Stat.SPA, Stat.SPE))
    }
}
