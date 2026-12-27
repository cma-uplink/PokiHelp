package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.feature.calc.liveSpreadGuessed
import app.pokihelp.feature.teams.page.TYPICAL_SPREADS
import app.pokihelp.feature.teams.page.speedSourceLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Data policy (live first): the speed tiers (team page hint line, Speed screen, Calc) read the live ladder as soon as its ranks are
 * shown. The bug: they asked [liveUsage] for the top 50, which is null until all 50 have sets, so the slot page's line said
 * "Meta: Smogon" under a live footer.
 */
class SpeedUsageLiveTest {
    private val data = RealData.data
    private val withSets = mon("garchomp", 1, 0.0, moves = listOf(Share("earthquake", 0.9)), items = listOf(Share("lifeorb", 0.5)))
    private val live = LiveRankings(
        format(withSets, mon("incineroar", 2, 0.0), mon("sneasler", 3, 0.0), mon("amoonguss", 4, 0.0)).copy(rankOnly = true),
        "2026-12-27", 0L,
    )
    private val smogon = format(mon("garchomp", 1, 0.3, spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.4))))

    @Test fun theOldReadFellBackWhileSetsWereMissing() = assertNull(liveUsage(live, smogon, data, 3))

    @Test fun speedTiersAreLiveAsSoonAsRanksShow() {
        val best = liveSpeedUsage(live, smogon, data, 3)
        assertNotNull(best); best!!
        assertTrue(best.live)
        assertEquals(BATTLE_DATA_NAME, best.label)
        val share = MetaSpeed.outspeedShare(200, data, best.format, 3)!!
        val ids = (share.outspeeds + share.ties + share.outspedBy).map { it.id }
        assertEquals(setOf("garchomp", "incineroar", "sneasler"), ids.toSet()) // the ladder's own top 3, rank 4 left out
        // The ones whose sets are not held yet run a typical spread, and the line's source says so.
        assertTrue(liveSpreadGuessed(data, best, listOf("incineroar")))
        assertEquals("Battle Data · $TYPICAL_SPREADS", speedSourceLabel("Battle Data", data, best, share))
    }

    @Test fun withoutLiveRanksItIsSmogon() = assertNull(liveSpeedUsage(null, smogon, data, 3))

    @Test fun allSetsHeldNeedsNoNote() {
        // The ladder's own nature and SP rows: the spread is live, not typical.
        val own = withSets.copy(natures = listOf(Share("jolly", 0.6)), statPoints = listOf(SpShare(listOf(2, 32, 0, 0, 0, 32), 0.5)))
        val full = LiveRankings(format(own).copy(rankOnly = true), "2026-12-27", 0L)
        val best = liveSpeedUsage(full, smogon, data, 1)!!
        val share = MetaSpeed.outspeedShare(200, data, best.format, 1)
        assertFalse(speedSourceLabel("Battle Data", data, best, share).contains(TYPICAL_SPREADS))
    }
}
