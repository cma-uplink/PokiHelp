package app.pokihelp.feature.dex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetailLayoutTest {
    @Test fun usageKeepsEveryPieceItemsFirst() = assertEquals(
        listOf(UsageCard.ITEMS, UsageCard.ABILITIES, UsageCard.MOVES, UsageCard.TREND, UsageCard.SPREADS, UsageCard.TEAMMATES), usageCardOrder(),
    )

    @Test fun onlyItemsSpreadsAndTeammatesAreCut() {
        assertEquals(6, usageCap(UsageCard.ITEMS)); assertEquals(5, usageCap(UsageCard.SPREADS)); assertEquals(8, usageCap(UsageCard.TEAMMATES))
        assertNull(usageCap(UsageCard.ABILITIES)); assertNull(usageCap(UsageCard.MOVES))
    }

    @Test fun liveNotesReadAsDecided() {
        assertEquals("Ladder rank only, no usage %. Shares below are each set's share.", LIVE_SHARES_NOTE)
        assertEquals("Not in the live top list.", NOT_IN_LIVE_LIST)
    }
}
