package app.pokihelp.feature.dex

import app.pokihelp.core.domain.QueryFilter
import app.pokihelp.core.domain.SearchStat
import org.junit.Assert.assertEquals
import org.junit.Test

class DexSmallLayoutTest {
    @Test fun filterCountAddsQueryTypesAndOwned() {
        val speed = QueryFilter.StatCompare("spe>100", SearchStat.SPE, ">", 100)
        assertEquals(0, dexFilterCount(emptyList(), DexFilters()))
        assertEquals(4, dexFilterCount(listOf(speed), DexFilters(pokemonTypes = listOf("Fire", "Water"), ownedOnly = true)))
    }
}
