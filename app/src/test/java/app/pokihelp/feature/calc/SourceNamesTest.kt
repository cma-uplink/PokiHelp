package app.pokihelp.feature.calc

import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.feature.speed.usageTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Review M4 and the Calc's fallback label: the speed lines name their source, and Smogon is named as on the other screens. */
class SourceNamesTest {
    private val live = BestUsage(format(mon("garchomp", 1, 0.0)).copy(rankOnly = true), BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE)
    private val smogon = BestUsage(format(mon("garchomp", 1, 0.3)), "Smogon")
    private val sample = BestUsage(format(mon("garchomp", 1, 0.3)), "Sample")

    @Test fun theSpeedLinesNameTheirSource() {
        assertEquals("Ladder", usageTag(live))
        assertEquals("Smogon", usageTag(smogon))
        assertEquals("Sample", usageTag(sample))
        assertNull(usageTag(null))
        assertNull(usageTag(BestUsage(null, null)))
    }

    @Test fun theSmogonFallbackIsNamedAsElsewhere() {
        assertEquals("Smogon, Nov 2026", metaSourceText(smogon))
        assertEquals("Sample", metaSourceText(sample))
        assertEquals("$BATTLE_DATA_NAME, updated 22 Dec 2026", metaSourceText(live))
    }
}
