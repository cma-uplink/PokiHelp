package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.art.IconMeaning
import org.junit.Assert.assertEquals
import org.junit.Test

class CalcToolsTest {
    @Test fun proToolsAlwaysHoldStatTiersAndCounters() =
        assertEquals(listOf("Stat tiers", "Counters"), proToolRows(prepReady = false).map { it.label })

    @Test fun prepToolsFollowInTheDesignOrder() {
        val rows = proToolRows(prepReady = true)
        assertEquals(listOf("Stat tiers", "Counters", "Optimize SP", "Vs the meta", "KO odds"), rows.map { it.label })
        assertEquals(listOf("Who outspeeds whom", "Who beats a Pokémon", "Stat Points that meet your goals", "This attacker against the top threats", "KO chances over two turns"), rows.map { it.detail })
        assertEquals(ProToolTarget.entries, rows.map { it.target })
        assertEquals(listOf(IconMeaning.StatTiers, IconMeaning.Counters, IconMeaning.Optimizer, IconMeaning.VsMeta, IconMeaning.KoOdds), rows.map { it.icon })
    }
}
