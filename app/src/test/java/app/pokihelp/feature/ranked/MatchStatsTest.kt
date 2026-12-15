package app.pokihelp.feature.ranked

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchResult.LOSS
import app.pokihelp.core.data.pro.MatchResult.TIE
import app.pokihelp.core.data.pro.MatchResult.WIN
import app.pokihelp.core.data.pro.teamHash
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class MatchStatsTest {
    private var n = 0
    private fun m(r: MatchResult, preview: List<String> = emptyList(), f: BattleFormat = BattleFormat.DOUBLES) =
        MatchRecord("m${n++}", n.toLong(), f, r, oppPreview = preview)

    @Test fun tiesAreCountedButLeaveTheRateAlone() {
        val w = winLoss(listOf(m(WIN), m(WIN), m(LOSS), m(TIE)))
        assertEquals(WinLoss(2, 1, 1), w)
        assertEquals(4, w.games)
        assertEquals(2.0 / 3, w.rate!!, 1e-9)
        assertEquals("66.7% (2-1)", rateText(w))
        assertEquals("4 matches · 2-1 · 66.7% · 1 tie", headerText(w))
        assertNull(winLoss(listOf(m(TIE))).rate)
        assertEquals("No rate (0-0)", rateText(WinLoss(ties = 1)))
        assertEquals("1 match · 0-0 · 1 tie", headerText(WinLoss(ties = 1)))
        assertEquals("42 matches · 26-16 · 61.9%", headerText(WinLoss(26, 16)))
        assertEquals("1,200 matches · 600-600 · 50.0%", headerText(WinLoss(600, 600)))
    }

    @Test fun formatFilterAndAll() {
        val list = listOf(m(WIN), m(LOSS, f = BattleFormat.SINGLES))
        assertEquals(1, inFormat(list, BattleFormat.SINGLES).size)
        assertEquals(2, inFormat(list, null).size)
    }

    @Test fun leadPairsAreUnorderedAndEachMatchCountsOncePerKey() {
        val a = m(WIN).copy(myLeads = listOf("pelipper", "barraskewda"), oppPreview = listOf("garchomp", "garchomp"))
        val b = m(LOSS).copy(myLeads = listOf("barraskewda", "pelipper"))
        val c = m(WIN).copy(myLeads = emptyList())
        val leads = byMyLeads(listOf(a, b, c))
        assertEquals(1, leads.size)
        assertEquals(listOf("barraskewda", "pelipper"), leads[0].ids)
        assertEquals(WinLoss(1, 1), leads[0].wl)
        assertEquals(WinLoss(1), byTheirPreview(listOf(a))[0].wl)
    }

    @Test fun groupsOrderByGamesThenKey() {
        val rows = byTheirPreview(listOf(m(WIN, listOf("b", "a")), m(LOSS, listOf("b"))))
        assertEquals(listOf("b", "a"), rows.map { it.key })
        val teams = byTeam(listOf(m(WIN).copy(teamId = "t1"), m(LOSS), m(WIN).copy(teamId = "t1")))
        assertEquals(listOf("t1", ""), teams.map { it.key })
    }

    @Test fun worstMatchupsNeedFiveGamesSortByRateThenGamesAndTagSmallSamples() {
        val list = buildList {
            repeat(4) { add(m(LOSS, listOf("four"))) } // under 5 games: left out
            repeat(5) { add(m(LOSS, listOf("bad5"))) }
            repeat(12) { add(m(LOSS, listOf("bad12"))) }
            repeat(6) { add(m(if (it < 3) WIN else LOSS, listOf("half"))) }
            repeat(5) { add(m(WIN, listOf("good"))) }
            repeat(5) { add(m(TIE, listOf("ties"))) } // no rate: counts as 50%
            repeat(5) { add(m(WIN, listOf("good2"))) }
        }
        val worst = worstMatchups(byTheirPreview(list))
        assertEquals(listOf("bad12", "bad5", "half", "ties", "good"), worst.map { it.key })
        assertFalse(worst[0].smallSample)
        assertTrue(worst[1].smallSample)
    }

    @Test fun versionLabelsComeFromTheHistoryByHash() {
        val v1 = Team("t", "Rain", listOf(TeamSlot("pelipper")))
        val v2 = Team("t", "Rain", listOf(TeamSlot("pelipper", item = "damprock")))
        val v3 = Team("t", "Rain", listOf(TeamSlot("kingdra")))
        val history = listOf(TeamVersion("a", 1_000, v1), TeamVersion("b", 2_000, v2, label = "Damp Rock"), TeamVersion("c", 3_000, v1))
        val time: (Long) -> String = { "T$it" }
        assertEquals("Current", versionLabel(teamHash(v3.slots), teamHash(v3.slots), history, time))
        assertEquals("Version from T3000", versionLabel(teamHash(v1.slots), teamHash(v3.slots), history, time))
        assertEquals("Damp Rock", versionLabel(teamHash(v2.slots), null, history, time))
        assertEquals("Earlier version", versionLabel("000000000000", null, history, time))
        assertEquals("Unknown version", versionLabel("", null, history, time))
        assertEquals("12 Dec, 14:32", versionTime(1_765_549_920_000, ZoneId.of("UTC"), true))
        assertEquals("12 Dec, 2:32 PM", versionTime(1_765_549_920_000, ZoneId.of("UTC"), false))
    }

    @Test fun smallSampleCountsWinsAndLossesNotTies() {
        assertTrue(StatRow("x", listOf("x"), WinLoss(4, 0, 6)).smallSample) // 10 games, but the rate rests on 4
        assertFalse(StatRow("x", listOf("x"), WinLoss(6, 4, 0)).smallSample)
    }

    @Test fun theSelectedTeamAlwaysHasAChip() {
        val rows = byTeam(listOf(m(WIN).copy(teamId = "t1")))
        assertEquals(listOf("t1"), teamChipKeys(rows, null))
        assertEquals(listOf("t1", "t9"), teamChipKeys(rows, "t9")) // opened from a team with no matches in this format
        assertEquals(listOf("t9"), teamChipKeys(emptyList(), "t9"))
        assertEquals("Rain", teamNameOf(emptyList(), "t9", saved = "Rain"))
    }

    @Test fun deletedTeamsKeepTheirStoredName() {
        val list = listOf(m(WIN).copy(teamId = "gone", teamName = "Old rain"), m(WIN))
        assertEquals("Old rain", teamNameOf(list, "gone"))
        assertEquals("No team", teamNameOf(list, ""))
    }
}
