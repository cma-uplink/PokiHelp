package app.pokihelp.feature.ranked

import java.time.LocalDate
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.pro.versionKey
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

    @Test fun versionLabelsComeFromTheHistoryByKey() {
        val v1 = Team("t", "Rain", listOf(TeamSlot("pelipper")))
        val v2 = Team("t", "Rain", listOf(TeamSlot("pelipper", item = "damprock")))
        val v3 = Team("t", "Rain", listOf(TeamSlot("kingdra")))
        val history = listOf(TeamVersion("a", 1_000, v1), TeamVersion("b", 2_000, v2, label = "Damp Rock"), TeamVersion("c", 3_000, v1))
        fun label(key: String, current: String?) = versionLabel(key, current, history.filter { versionKey(it.team.slots) == key }) { "T$it" }
        assertEquals("This version", label(versionKey(v3.slots), versionKey(v3.slots)))
        assertEquals("Version from T3000", label(versionKey(v1.slots), versionKey(v3.slots)))
        assertEquals("Damp Rock", label(versionKey(v2.slots), null))
        assertEquals("Earlier version", label("000000000000", null))
        assertEquals("Unknown version", label("", null))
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

    // ---- Team versions (a new nature or spread is the same version) ----

    private val chomp = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null))
    private fun played(r: MatchResult, slots: List<TeamSlot>, key: Boolean, at: Long) =
        MatchRecord("v$at", at, BattleFormat.DOUBLES, r, teamId = "t", teamHash = teamHash(slots), versionKey = if (key) versionKey(slots) else "")

    @Test fun aNewSpreadKeepsTheRecordAndANewItemStartsOne() {
        val spread = listOf(chomp.copy(nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0)))
        val item = listOf(chomp.copy(item = "choicescarf"))
        val list = listOf(played(LOSS, item, true, 1), played(WIN, listOf(chomp), true, 2), played(WIN, spread, true, 3))
        val known = knownVersions(emptyList(), list)
        assertEquals(WinLoss(2) to WinLoss(0, 1), versionSplit(list, versionKey(spread), known))
        assertEquals("This version: 2-0. Before: 0-1", versionRecord(list, list[2]))
    }

    /** Matches saved before the key existed hold only the exact hash: they find their version through the team, its history or a newer match. */
    @Test fun oldMatchesJoinTheirVersion() {
        val before = listOf(chomp)
        val after = listOf(chomp.copy(sp = Stats(32, 32, 0, 0, 2, 0)))
        val old = List(3) { played(WIN, before, false, it.toLong()) }
        val new = listOf(played(LOSS, after, true, 10))
        val known = knownVersions(listOf(after, before), old + new)
        assertEquals(1, byVersion(old + new, known).size)
        assertEquals(WinLoss(3, 1), byVersion(old + new, known).single().wl)
        // Nothing knows that hash any more: its matches stay together under it, and none is lost.
        val alone = byVersion(old + new, knownVersions(emptyList(), new))
        assertEquals(listOf(WinLoss(3), WinLoss(0, 1)), alone.map { it.wl })
        assertEquals(teamHash(before), alone[0].key)
    }

    /** The after-loss sheet's note. An old match knows its version through the history; when nothing does, its exact hash still says "the same six". */
    @Test fun aLossKnowsWhenTheTeamChangedSince() {
        val spread = listOf(chomp.copy(sp = Stats(32, 32, 0, 0, 2, 0)))
        val item = listOf(chomp.copy(item = "choicescarf"))
        val new = played(LOSS, listOf(chomp), true, 1)
        assertEquals(listOf(false, false, true), listOf(listOf(chomp), spread, item).map { editedSince(new, it, emptyMap()) })
        val old = played(LOSS, listOf(chomp), false, 1)
        val known = knownVersions(listOf(listOf(chomp)), emptyList())
        assertEquals(listOf(false, false, true), listOf(listOf(chomp), spread, item).map { editedSince(old, it, known) })
        assertEquals(listOf(false, true), listOf(listOf(chomp), item).map { editedSince(old, it, emptyMap()) })
        assertFalse(editedSince(old.copy(teamHash = ""), item, emptyMap()))
    }

    /** Once the version a fix led to has played, the sheet shows that one's record. */
    @Test fun theRecordFollowsTheFix() {
        val fixed = listOf(chomp.copy(item = "choicescarf"))
        val loss = played(LOSS, listOf(chomp), true, 2).copy(fixedVersion = versionKey(fixed))
        val before = listOf(played(WIN, listOf(chomp), true, 1), loss)
        assertEquals("This version: 1-1", versionRecord(before, loss))
        assertEquals("This version: 2-0. Before: 1-1", versionRecord(before + played(WIN, fixed, true, 3) + played(WIN, fixed, true, 4), loss))
    }

    /** An open edit beside the log is only closed once the user said so. */
    @Test fun anUnsavedEditAsksBeforeItsPageGoes() {
        val g = PaneGuard()
        var page = "a"
        g.leave { page = "b" }
        assertEquals("b", page)
        g.unsaved = true
        g.leave { page = "stats" }
        assertEquals("b", page)
        g.keep()
        assertNull(g.waiting)
        assertTrue(g.unsaved)
        g.leave { page = "stats" }
        g.discard()
        assertEquals("stats", page)
        assertFalse(g.unsaved)
    }

    // ---- The log's rows ----

    @Test fun theRatingChangeIsAgainstTheMatchBeforeWithOne() {
        fun r(id: String, at: Long, rating: Int?, f: BattleFormat = BattleFormat.DOUBLES) = MatchRecord(id, at, f, WIN, rating = rating)
        val list = listOf(r("d", 4, 1_590), r("c", 3, null), r("s", 2, 1_200, BattleFormat.SINGLES), r("b", 2, 1_614), r("a", 1, 1_600))
        assertEquals(mapOf("b" to 14, "d" to -24), ratingChanges(list))
    }

    @Test fun daysAreGroupedNewestFirst() {
        val utc = ZoneId.of("UTC")
        val today = LocalDate.parse("2026-12-28")
        fun at(d: String) = LocalDate.parse(d).atTime(12, 0).atZone(utc).toInstant().toEpochMilli()
        val list = listOf("2026-12-28", "2026-12-28", "2026-12-27", "2025-12-27").mapIndexed { i, d -> MatchRecord("x$i", at(d) - i, BattleFormat.DOUBLES, WIN) }
        val days = byDay(list, utc)
        assertEquals(listOf(2, 1, 1), days.map { it.second.size })
        assertEquals(listOf("Today", "27 Dec", "27 Dec 2025"), days.map { dayHeading(it.first, today) })
    }

    @Test fun largeTextDropsTheWordMatches() {
        assertEquals("20 matches · 12-8 · 60.0%", summaryText(WinLoss(12, 8), short = false))
        assertEquals("20 · 12-8 · 60.0%", summaryText(WinLoss(12, 8), short = true))
        assertEquals("1 · 1-0 · 100.0%", summaryText(WinLoss(1), short = true))
    }
}
