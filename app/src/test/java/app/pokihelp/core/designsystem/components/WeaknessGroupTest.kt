package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WeaknessGroupTest {
    @Test fun labelsPairASymbolWithAWord() {
        assertEquals("×4" to "Weak", weaknessLabel(4.0))
        assertEquals("×2" to "Weak", weaknessLabel(2.0))
        assertEquals("×½" to "Resists", weaknessLabel(0.5))
        assertEquals("×¼" to "Resists", weaknessLabel(0.25))
        assertEquals("×0" to "Immune", weaknessLabel(0.0))
    }
    @Test fun unsupportedMultiplierThrows() {
        assertThrows(IllegalArgumentException::class.java) { weaknessLabel(1.0) }
    }

    @Test fun pillsUseTheMockText() {
        assertEquals(listOf("4×", "2×", "½", "¼", "0"), listOf(4.0, 2.0, 0.5, 0.25, 0.0).map { pillText(it) })
    }

    @Test fun multipliersAreSpokenAsWords() {
        assertEquals(listOf("4 times", "2 times", "1 time", "half", "quarter", "0 times"), listOf(4.0, 2.0, 1.0, 0.5, 0.25, 0.0).map { multiplierSpoken(it) })
    }
}
