package app.pokihelp.core.notify

import app.pokihelp.core.data.meta.CodeFile
import app.pokihelp.core.data.meta.GiftCode
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Regulation
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.LegalIds
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.ui.LaunchTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

private class Posted(val kind: NotifyKind, val title: String, val text: String, val target: LaunchTarget?, val id: Int, val source: String?)

private class FakeEnv(var now: ZonedDateTime = ZonedDateTime.of(2026, 12, 23, 10, 0, 0, 0, ZoneId.of("UTC"))) : NotifyEnv {
    var switches = NotifySwitches()
    var can = true
    var state = NotifyState()
    var release: AppRelease? = null
    var skipped: Int? = null
    var regs: RegulationFile? = null
    var current: Map<String, Int>? = null
    var snaps: List<RankSnapshot> = emptyList()
    var rows: List<MoverRow> = emptyList()
    var watch: Set<String> = emptySet()
    var teams: List<TeamNow>? = emptyList()
    var source: String? = "Live data · 23 Dec"
    var refreshFails = false
    var failUpdate = false
    var cancelUpdate = false
    var failRegulation = false
    var failWatch = false
    val posts = mutableListOf<Posted>()
    var refreshCalls = 0
    var updateCalls = 0
    var regulationCalls = 0
    var teamCalls = 0
    var placed = false
    var widgetRefreshes = 0
    override fun widgetPlaced() = placed
    override fun rankingsRefreshed() { widgetRefreshes++ }

    override fun now() = now
    override suspend fun switches() = switches
    override fun canNotify() = can
    override suspend fun readState() = state
    override suspend fun writeState(s: NotifyState) { state = s }
    override fun nameOf(id: String) = id.replaceFirstChar { it.uppercase() }
    override val currentVersionCode = 1800
    override suspend fun checkUpdate(): AppRelease? { updateCalls++; if (cancelUpdate) throw CancellationException("stopped"); if (failUpdate) throw java.io.IOException("offline"); return release }
    override suspend fun skippedUpdate() = skipped
    override suspend fun regulationFile(): RegulationFile? { regulationCalls++; if (failRegulation) throw IllegalStateException("bad file"); return regs }
    var gifts: CodeFile? = null
    var saved: List<Team> = emptyList()
    override suspend fun savedTeams() = saved
    override suspend fun codeFile() = gifts
    override suspend fun doubles() = true
    override suspend fun refreshRankings(doubles: Boolean): Map<String, Int>? { refreshCalls++; if (refreshFails) throw java.io.IOException("offline"); if (failWatch) throw java.io.IOException("offline"); return current }
    override suspend fun snapshots(doubles: Boolean) = snaps
    override suspend fun weeklyRows(doubles: Boolean) = rows
    override suspend fun watched() = watch
    override suspend fun rankingsSource(doubles: Boolean) = source
    override suspend fun teamsNow(doubles: Boolean): List<TeamNow>? { teamCalls++; return teams }
    override fun post(kind: NotifyKind, title: String, text: String, target: LaunchTarget?, id: Int, source: String?) { posts += Posted(kind, title, text, target, id, source) }
}

class NotifyRunTest {
    private fun release(code: Int = 1900) = AppRelease("0.19.0", code, "- Faster updates.\n- More", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.19.0")
    private fun regFile(vararg ids: String) = RegulationFile(
        1, 1, "2026-12-01", "src", "https://example.invalid",
        ids.mapIndexed { i, id -> Regulation(id, "Reg ${id.uppercase()}", end = if (i < ids.lastIndex) "2026-01-01" else null, added = LegalIds(listOf("a", "b")), removed = LegalIds(listOf("c"))) },
    )
    private fun ranks(vararg ids: String) = ids.mapIndexed { i, id -> id to i + 1 }.toMap()
    private fun team(id: String, top: List<String>, unanswered: Set<String>, live: Boolean = true) = TeamNow(id, "Rain", TeamThreatMemory(top, unanswered, live))

    @Test fun nothingOnMeansNothingAsked() = runTest {
        val env = FakeEnv().apply { release = release() }
        NotifyRun(env).runAll()
        assertEquals(0, env.updateCalls + env.regulationCalls + env.refreshCalls + env.teamCalls)
        assertTrue(env.posts.isEmpty())
    }

    @Test fun aSwitchOffSkipsItsStepAndItsFetch() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(update = true); release = release() }
        NotifyRun(env).runAll()
        assertEquals(1, env.updateCalls)
        assertEquals(0, env.regulationCalls + env.refreshCalls + env.teamCalls) // no rankings fetch for an update-only user
    }

    @Test fun oneStepThrowingDoesNotStopTheOthers() = runTest {
        val env = FakeEnv().apply {
            switches = NotifySwitches(update = true, regulation = true, watchlist = true, teams = true)
            failUpdate = true; failRegulation = true; failWatch = true
            state = NotifyState(lastRegulation = "regm")
            teams = listOf(team("t1", listOf("a"), setOf("z"))); state = state.copy(teams = mapOf("t1" to TeamThreatMemory(listOf("a"), emptySet(), true)))
        }
        NotifyRun(env).runAll()
        assertEquals(listOf(NotifyKind.TEAMS), env.posts.map { it.kind })
    }

    private val old = GiftCode("CHAMP10N", "Machamp", end = "2026-08-31")
    private val quick = GiftCode("10M1NTRNR", "100 Quick Coupons", end = "2026-12-31")
    private fun codes(vararg c: GiftCode) = CodeFile(1, 1, "2026-12-23T10:00:00Z", c.toList())

    @Test fun aNewCodeIsAnnouncedOnceAfterASilentBaseline() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(codes = true); gifts = codes(old) }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty()); assertEquals(setOf("CHAMP10N"), env.state.codes)
        env.gifts = codes(old, quick)
        repeat(2) { NotifyRun(env).runAll() }
        val p = env.posts.single()
        assertEquals("New code: 10M1NTRNR", p.title); assertEquals("100 Quick Coupons, until 31 Dec 2026", p.text); assertEquals(LaunchTarget.Codes, p.target)
        assertEquals(env.state, parseNotifyState(formatNotifyState(env.state)))
    }

    @Test fun anEndedCodeIsNoNewsAndOneWithoutPermissionWaits() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(codes = true); state = NotifyState(codes = setOf("X23456")); gifts = codes(old) }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty()); assertEquals(setOf("X23456", "CHAMP10N"), env.state.codes)
        env.gifts = codes(old, quick); env.can = false
        NotifyRun(env).runAll()
        assertFalse("10M1NTRNR" in env.state.codes!!)
        env.can = true
        NotifyRun(env).runAll()
        assertEquals(1, env.posts.size)
    }

    @Test fun cancellationStillCancels() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(update = true); cancelUpdate = true }
        try { NotifyRun(env).runAll(); fail("should be cancelled") } catch (e: CancellationException) { }
    }

    @Test fun updateIsAnnouncedOncePerVersion() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(update = true); release = release() }
        NotifyRun(env).runAll()
        val p = env.posts.single()
        assertEquals(NotifyKind.UPDATE, p.kind); assertEquals("OneO 0.19.0 is available", p.title); assertEquals("What’s new", p.text)
        assertEquals(LaunchTarget.UpdateDialog(1900), p.target); assertEquals(7101, p.id)
        assertEquals(1900, env.state.lastNotifiedUpdate)
        NotifyRun(env).runAll()
        assertEquals(1, env.posts.size)
    }

    @Test fun aSkippedVersionIsNotAnnounced() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(update = true); release = release(); skipped = 1900 }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty())
    }

    @Test fun noPermissionMeansSwitchesCountAsOff() = runTest {
        val env = FakeEnv().apply {
            switches = NotifySwitches(update = true, regulation = true, watchlist = true, teams = true); release = release(); can = false
            regs = regFile("regm"); current = ranks("a"); teams = listOf(team("t1", listOf("a"), setOf("b")))
        }
        NotifyRun(env).runAll()
        assertEquals(0, env.updateCalls + env.regulationCalls + env.refreshCalls + env.teamCalls) // nothing fetched, nothing judged
        assertTrue(env.posts.isEmpty()); assertEquals(NotifyState(), env.state) // and no baseline recorded
        env.can = true
        NotifyRun(env).runAll()
        assertEquals(1, env.posts.size)
    }

    @Test fun aNewRegulationSaysWhichTeamNeedsAChange() = runTest {
        val file = regFile("regmd", "regme").let { f -> f.copy(regulations = listOf(f.regulations[0].copy(legal = LegalIds(listOf("a", "c"))), f.regulations[1].copy(legal = LegalIds(listOf("a", "b"))))) }
        val env = FakeEnv().apply {
            switches = NotifySwitches(regulation = true); regs = file; state = NotifyState(lastRegulation = "regmd")
            saved = listOf(Team("t", "Rain", listOf(TeamSlot("a"), TeamSlot("c"))))
        }
        NotifyRun(env).runAll()
        assertEquals("Rain needs a change: C.", env.posts.single().text)
    }

    @Test fun regulationBaselineIsSilentThenANewIdIsAnnounced() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(regulation = true); regs = regFile("regm", "regmd") }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty()); assertEquals("regmd", env.state.lastRegulation)
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty())
        env.regs = regFile("regm", "regmd", "regme")
        NotifyRun(env).runAll()
        val p = env.posts.single()
        assertEquals(NotifyKind.REGULATION, p.kind); assertEquals("New regulation: REGME", p.title); assertEquals("Rules and schedule", p.text); assertEquals(LaunchTarget.Regulation, p.target)
        assertEquals("Reg REGME is live: 2 Pokémon added, 1 removed.\nsrc · 1 Dec 2026", p.source) // opened: what changed, its source and date
        assertEquals("regme", env.state.lastRegulation)
        NotifyRun(env).runAll()
        assertEquals(1, env.posts.size)
    }

    @Test fun watchlistPostsBigMovesOnceThenRepeatsAreHeldBack() = runTest {
        val env = FakeEnv().apply {
            switches = NotifySwitches(watchlist = true); state = NotifyState(weeklySentWeek = "2026-W52")
            snaps = listOf(RankSnapshot("2026-12-20", ranks("a", "b", "c", "d", "e", "f"))); current = ranks("d", "a", "b", "c", "e", "f"); watch = setOf("d")
        }
        NotifyRun(env).runAll()
        val p = env.posts.single()
        assertEquals(NotifyKind.WATCHLIST, p.kind); assertEquals("Watchlist: D", p.title); assertEquals("#1, up 3 places", p.text); assertEquals(LaunchTarget.Meta, p.target)
        assertEquals("2026-12-23", env.state.watchSent["d:up"])
        NotifyRun(env).runAll()
        assertEquals(1, env.posts.size)
    }

    @Test fun noRankingsMeansNoWatchlistPost() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(watchlist = true); state = NotifyState(weeklySentWeek = "2026-W52"); current = null }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty())
    }

    @Test fun theFirstWeeklyRunStoresTheWeekAndStaysSilent() = runTest {
        val monday = ZonedDateTime.of(2026, 12, 21, 10, 0, 0, 0, ZoneId.of("UTC"))
        val env = FakeEnv(monday).apply { switches = NotifySwitches(watchlist = true); current = ranks("a", "b") }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty())
        assertEquals(isoWeek(monday), env.state.weeklySentWeek)
    }

    @Test fun weeklyDueFromMondayNineIsSentOnceAWeek() = runTest {
        val monday = ZonedDateTime.of(2026, 12, 28, 9, 30, 0, 0, ZoneId.of("UTC"))
        val rows = listOf(MoverRow(app.pokihelp.core.data.meta.MetaFixtures.mon("garchomp", 1, 0.3), app.pokihelp.core.data.meta.Mover.RISING, 4.0, places = true))
        val env = FakeEnv(monday).apply { switches = NotifySwitches(watchlist = true); state = NotifyState(weeklySentWeek = "2026-W52"); current = ranks("a", "b"); this.rows = rows }
        NotifyRun(env).runAll()
        val p = env.posts.single()
        assertEquals("Watchlist: this week", p.title); assertEquals("Garchomp +4", p.text)
        assertEquals(isoWeek(monday), env.state.weeklySentWeek)
        NotifyRun(env).runAll()
        assertEquals(1, env.posts.size)
    }

    @Test fun teamBaselineThenANewUnansweredThreatAlerts() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(teams = true); teams = listOf(team("t1", listOf("a", "b"), setOf("b"))) }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty()); assertEquals(setOf("t1"), env.state.teams.keys) // baseline
        env.teams = listOf(team("t1", listOf("kingambit", "a"), setOf("kingambit")))
        NotifyRun(env).runAll()
        val p = env.posts.single()
        assertEquals(NotifyKind.TEAMS, p.kind); assertEquals("Rain", p.title); assertEquals("No answer to Kingambit", p.text)
        assertEquals(LaunchTarget.Team("t1", "kingambit"), p.target); assertEquals(teamNotificationId("t1"), p.id)
        NotifyRun(env).runAll()
        assertEquals(1, env.posts.size)
    }

    /** threatText throws on an empty list: the run must only call it with something to say. */
    @Test fun noNewThreatNeverReachesThreatText() = runTest {
        val env = FakeEnv().apply {
            switches = NotifySwitches(teams = true); teams = listOf(team("t1", listOf("a", "b"), setOf("b"))) // b was already in the top list
            state = NotifyState(teams = mapOf("t1" to TeamThreatMemory(listOf("a", "b"), emptySet(), true)))
        }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty())
        // And the call site's guard is the only thing keeping threatText safe:
        try { threatText(emptyList()); fail("threatText must reject an empty list") } catch (e: NoSuchElementException) { }
    }

    @Test fun aSourceFlipIsSilent() = runTest {
        val env = FakeEnv().apply {
            switches = NotifySwitches(teams = true); teams = listOf(team("t1", listOf("x"), setOf("x"), live = false))
            state = NotifyState(teams = mapOf("t1" to TeamThreatMemory(listOf("a"), emptySet(), true)))
        }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty()); assertEquals(false, env.state.teams.getValue("t1").live)
    }

    @Test fun deletedTeamsAreForgotten() = runTest {
        val old = TeamThreatMemory(listOf("a"), emptySet(), true)
        val env = FakeEnv().apply { switches = NotifySwitches(teams = true); state = NotifyState(teams = mapOf("gone" to old, "t1" to old)); teams = listOf(team("t1", listOf("a"), emptySet())) }
        NotifyRun(env).runAll()
        assertEquals(setOf("t1"), env.state.teams.keys)
    }

    @Test fun noRealDataSkipsTheTeamStepAndKeepsTheBaseline() = runTest {
        val old = TeamThreatMemory(listOf("a"), emptySet(), true)
        val env = FakeEnv().apply { switches = NotifySwitches(teams = true); state = NotifyState(teams = mapOf("t1" to old)); teams = null }
        NotifyRun(env).runAll()
        assertTrue(env.posts.isEmpty()); assertEquals(mapOf("t1" to old), env.state.teams)
    }

    @Test fun teamAlertsNameTheirSource() = runTest {
        val env = FakeEnv().apply {
            switches = NotifySwitches(teams = true); state = NotifyState(teams = mapOf("t1" to TeamThreatMemory(listOf("a"), emptySet(), false)))
            teams = listOf(TeamNow("t1", "Rain", TeamThreatMemory(listOf("k", "a"), setOf("k"), false), "Smogon · Dec 2026"))
        }
        NotifyRun(env).runAll()
        assertEquals("Smogon · Dec 2026", env.posts.single().source)
    }

    @Test fun watchlistNamesItsSource() = runTest {
        val env = FakeEnv().apply {
            switches = NotifySwitches(watchlist = true); state = NotifyState(weeklySentWeek = "2026-W52")
            snaps = listOf(RankSnapshot("2026-12-20", ranks("a", "b", "c", "d", "e", "f"))); current = ranks("d", "a", "b", "c", "e", "f"); watch = setOf("d")
        }
        NotifyRun(env).runAll()
        assertEquals("Live data · 23 Dec", env.posts.single().source)
    }

    @Test fun teamsStillRunWhenTheRankingsFetchFailsAndWatchlistIsOff() = runTest {
        val env = FakeEnv().apply {
            switches = NotifySwitches(teams = true); refreshFails = true
            state = NotifyState(teams = mapOf("t1" to TeamThreatMemory(listOf("a"), emptySet(), true))); teams = listOf(team("t1", listOf("k", "a"), setOf("k")))
        }
        NotifyRun(env).runAll()
        assertEquals(1, env.posts.size)
    }

    @Test fun aSwitchTurnedOnStartsFromASilentBaseline() {
        val s = NotifyState(
            lastNotifiedUpdate = 1900, lastRegulation = "regm", weeklySentWeek = "2026-W40", watchSent = mapOf("a:up" to "2026-10-01"),
            teams = mapOf("t1" to TeamThreatMemory(listOf("a"), emptySet(), true)),
        )
        assertEquals(s.copy(lastRegulation = null), s.without(NotifyKind.REGULATION))
        assertEquals(s.copy(weeklySentWeek = null, watchSent = emptyMap()), s.without(NotifyKind.WATCHLIST))
        assertEquals(s.copy(teams = emptyMap()), s.without(NotifyKind.TEAMS))
        assertEquals(s, s.without(NotifyKind.UPDATE)) // an update that is out is news once per version
    }

    @Test fun rankingsAreFetchedOncePerRunForWatchlistAndTeams() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(watchlist = true, teams = true); state = NotifyState(weeklySentWeek = "2026-W52"); current = ranks("a") }
        NotifyRun(env).runAll()
        assertEquals(1, env.refreshCalls)
    }
    @Test fun aSuccessfulRankingsFetchRefreshesTheWidgetOnce() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(watchlist = true, teams = true); state = NotifyState(weeklySentWeek = "2026-W52"); current = ranks("a") }
        NotifyRun(env).runAll()
        assertEquals(1, env.widgetRefreshes)
    }

    @Test fun aFailedOrEmptyFetchLeavesTheWidgetAlone() = runTest {
        val env = FakeEnv().apply { switches = NotifySwitches(watchlist = true); state = NotifyState(weeklySentWeek = "2026-W52"); current = null }
        NotifyRun(env).runAll()
        assertEquals(0, env.widgetRefreshes)
    }

    @Test fun aPlacedWidgetKeepsRanksFreshEvenWithEveryAlertOff() = runTest {
        val env = FakeEnv().apply { placed = true; current = ranks("a") }
        NotifyRun(env).runAll()
        assertEquals(1, env.refreshCalls)
        assertEquals(1, env.widgetRefreshes)
        assertTrue(env.posts.isEmpty())
    }

    @Test fun aPlacedWidgetStillGetsRanksWhenOnlyUpdateAndRegulationAreOn() = runTest {
        val env = FakeEnv().apply { placed = true; switches = NotifySwitches(update = true, regulation = true); current = ranks("a") }
        NotifyRun(env).runAll()
        assertEquals(1, env.refreshCalls)
        assertEquals(1, env.widgetRefreshes)
    }

    @Test fun noExtraFetchWhenAWatchlistStepAlreadyFetched() = runTest {
        val env = FakeEnv().apply { placed = true; switches = NotifySwitches(watchlist = true, update = true); state = NotifyState(weeklySentWeek = "2026-W52"); current = ranks("a") }
        NotifyRun(env).runAll()
        assertEquals(1, env.refreshCalls)
    }

    @Test fun noWidgetAndNoAlertsStillMeansNothingAsked() = runTest {
        val env = FakeEnv().apply { current = ranks("a") }
        NotifyRun(env).runAll()
        assertEquals(0, env.refreshCalls + env.widgetRefreshes)
    }
}
