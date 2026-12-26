package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Q90, Q91: the Usage row's set line and stacked value text. */
class UsageRowsTest {
    private val data = RealData.data

    // UI wave A10: the share reads as a share of its sets; the move shows only without an item (one line, no cut).
    @Test fun setLineNamesTheTopItemAndItsShareOfSets() =
        assertEquals("Sitrus Berry 50% of its sets", usageSetLine(mon("incineroar", 1, 0.4, items = listOf(Share("sitrusberry", 0.5)), moves = listOf(Share("fakeout", 0.9))), data))

    @Test fun setLineWithOnlyAnItemOrOnlyAMove() {
        assertEquals("Life Orb 20% of its sets", usageSetLine(mon("garchomp", 2, 0.3, items = listOf(Share("lifeorb", 0.2))), data))
        assertEquals("Earthquake 90% of its sets", usageSetLine(mon("garchomp", 2, 0.3, moves = listOf(Share("earthquake", 0.9))), data))
    }

    @Test fun rowWithoutSetsHasNoSetLine() = assertNull(usageSetLine(mon("garchomp", 4, 0.0, null), data))

    @Test fun stackedRowKeepsRankAndShare() {
        val row = usageRows(format(mon("garchomp", 12, 0.414, 0.40)), data).single()
        assertEquals("#12", stackedRankText(row))
        assertEquals("41.4%", stackedShareText(row))
        val live = usageRows(format(mon("garchomp", 1, 0.0, null)).copy(rankOnly = true), data).first()
        assertEquals("#1", stackedRankText(live))
        assertNull(stackedShareText(live)) // a live row has no share, so no made-up 0%
    }
}
