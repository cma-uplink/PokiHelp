package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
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

    @Test fun labelListsTypesInChartOrder() {
        assertEquals("All types", typeFilterLabel(emptySet()))
        assertEquals("Types: Fire, Water", typeFilterLabel(setOf("Water", "Fire")))
    }
}
