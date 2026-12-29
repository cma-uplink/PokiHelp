package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import org.junit.Test

/** The Usage row's set line, and the line between the header and the list. */
class UsageRowsTest {
    private val data = RealData.data

    // The move shows only without an item (one line, no cut).
    @Test fun setLineNamesTheTopItemAndItsShareOfSets() =
        assertEquals("Sitrus Berry 50%", usageSetLine(mon("incineroar", 1, 0.4, items = listOf(Share("sitrusberry", 0.5)), moves = listOf(Share("fakeout", 0.9))), data))

    @Test fun setLineWithOnlyAnItemOrOnlyAMove() {
        assertEquals("Life Orb 20%", usageSetLine(mon("garchomp", 2, 0.3, items = listOf(Share("lifeorb", 0.2))), data))
        assertEquals("Earthquake 90%", usageSetLine(mon("garchomp", 2, 0.3, moves = listOf(Share("earthquake", 0.9))), data))
    }

    @Test fun rowWithoutSetsHasNoSetLine() = assertNull(usageSetLine(mon("garchomp", 4, 0.0, null), data))

    private val file = usageFile(doubles = format(mon("garchomp", 1, 0.3), mon("incineroar", 2, 0.2)))
    private val ranks = format(mon("garchomp", 1, 0.0, null), mon("incineroar", 2, 0.0, null)).copy(rankOnly = true)
    private fun live(movers: LiveMovers? = null) = buildMetaState(data, file, null, doubles = true, ShownUsage(ranks, live = true, updated = "2026-12-26"), movers)

    @Test fun theLineSaysWhatIsMissingAndElseTheSource() {
        val week = live(LiveMovers("2026-12-19", "2026-12-26", emptyList(), mapOf("garchomp" to 2, "incineroar" to 1)))
        assertEquals(UsageLine.SOURCE, usageLine(week, online = true))
        assertEquals(UsageLine.RANKS_ONLY, usageLine(live(), online = true)) // the first days: no shares and no changes
        assertEquals(UsageLine.SMOGON, usageLine(buildMetaState(data, file, null, doubles = true), online = true))
        assertEquals(UsageLine.OFFLINE, usageLine(week, online = false)) // offline is said first
    }

    @Test fun theSheetSaysWhatTheShareIsOf() {
        assertTrue("share of that Pokémon's own sets" in SET_SHARE_NOTE)
        assertTrue("listOfNotNull(SET_SHARE_NOTE," in java.io.File("src/main/java/app/pokihelp/feature/meta/UsageTab.kt").readText())
    }

    @Test fun offlineNamesTheDayOfTheSavedList() = assertEquals("Offline · saved 26 Dec 2026", offlineText(live()))

    @Test fun offlineWithoutLiveRanksNamesSmogon() {
        val s = buildMetaState(data, file, null, doubles = true)
        assertTrue(offlineText(s), offlineText(s).startsWith("Offline · ${s.file!!.label} · saved ") && "Smogon" in offlineText(s))
    }

    @Test fun trendLinesNeedAWidePhone() {
        assertTrue(trendFits(379f, 1f)) // 411dp
        assertFalse(trendFits(328f, 1f)) // 360dp
        assertFalse(trendFits(379f, 1.3f))
    }
}
