package app.pokihelp.feature.dex

import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.SearchStat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DexSmallLayoutTest {
    @Test fun buttonsReplaceTheBarsOnNarrowWindows() {
        assertTrue(dexHeaderIsTight(320f, 1.3f))
        assertTrue(dexHeaderIsTight(360f, 1f))
        assertFalse(dexHeaderIsTight(411f, 1f))
        assertFalse(dexHeaderIsTight(600f, 1.3f))
    }

    @Test fun filterCountAddsQueryTypesAndOwned() {
        val speed = QueryFilter.StatCompare("spe>100", SearchStat.SPE, ">", 100)
        assertEquals(0, dexFilterCount(emptyList(), DexFilters()))
        assertEquals(4, dexFilterCount(listOf(speed), DexFilters(pokemonTypes = listOf("Fire", "Water"), ownedOnly = true)))
    }

    @Test fun categoryButtonLabel() {
        assertEquals("Category", categoryLabel(emptyList()))
        assertEquals("Special", categoryLabel(listOf("Special")))
        assertEquals("Category: 2", categoryLabel(listOf("Physical", "Status")))
    }
}
