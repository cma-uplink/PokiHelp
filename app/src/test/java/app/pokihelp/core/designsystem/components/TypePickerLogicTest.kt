package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypePickerLogicTest {
    @Test fun toggleRespectsTheLimit() {
        assertEquals(setOf("Fire"), toggleType(emptySet(), "Fire", 2))
        assertEquals(setOf("Fire", "Water"), toggleType(setOf("Fire"), "Water", 2))
        assertEquals(setOf("Fire", "Water"), toggleType(setOf("Fire", "Water"), "Grass", 2))
        assertEquals(setOf("Water"), toggleType(setOf("Fire", "Water"), "Fire", 2))
    }

    @Test fun maxOneSwapsThePick() {
        assertEquals(setOf("Water"), toggleType(setOf("Fire"), "Water", 1))
        assertEquals(emptySet<String>(), toggleType(setOf("Fire"), "Fire", 1))
    }

    /** Six tiles a row (three with large text), 4dp apart, 16dp of page at each side: every name fits its tile at the smallest size it may shrink to. */
    @Test fun noTypeNameIsCut() {
        for ((width, scale, columns) in listOf(Triple(320, 1f, 6), Triple(360, 1f, 6), Triple(360, 1.15f, 6), Triple(320, 1.3f, 3))) {
            val room = (width - 32f - 4f * (columns - 1)) / columns - 2f
            for (type in ALL_TYPES) assertTrue("$type at $width x$scale", AppFonts.roboto(typeTipLabel(type), 8f, scale) <= room)
        }
    }

    @Test fun labelListsTypesInChartOrder() {
        assertEquals("All types", typeFilterLabel(emptySet()))
        assertEquals("Types: Fire, Water", typeFilterLabel(setOf("Water", "Fire")))
    }
}
