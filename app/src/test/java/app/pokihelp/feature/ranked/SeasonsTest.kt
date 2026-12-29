package app.pokihelp.feature.ranked

import org.junit.Assert.assertNotNull
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pokihelp.FlakyStore
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SeasonsTest {
    private val zone = ZoneId.of("Europe/London")
    private val dec = Season("s", "Season Dec 2026", "2026-12-01", "2026-12-31")
    private fun at(d: String, h: Int = 12) = LocalDateTime.parse("${d}T%02d:00".format(h)).atZone(zone).toInstant().toEpochMilli()
    private var n = 0
    private fun m(r: MatchResult, day: String, rating: Int? = null) = MatchRecord("m${n++}", at(day), BattleFormat.DOUBLES, r, rating = rating)

    @Test fun seasonWindowIncludesBothDaysInLocalTime() {
        val list = listOf(m(MatchResult.WIN, "2026-11-30", 23), m(MatchResult.WIN, "2026-12-01", 0), m(MatchResult.WIN, "2026-12-31", 23), m(MatchResult.WIN, "2027-01-01", 0))
        assertEquals(listOf("m1", "m2"), seasonMatches(dec, list, zone).map { it.id })
    }

    @Test fun currentSeasonAndDefault() {
        val today = LocalDate.parse("2026-12-15")
        assertEquals(dec, currentSeason(listOf(dec, dec.copy(id = "old", start = "2026-11-01", end = "2026-11-30")), today))
        assertNull(currentSeason(listOf(dec), LocalDate.parse("2027-01-01")))
        // The calendar month it is named for, from the 1st: not from the day the screen was first opened.
        assertEquals(Season("x", "Season Dec 2026", "2026-12-01", "2026-12-31"), defaultSeason(today, "x"))
        assertEquals(Season("x", "Season Feb 2027", "2027-02-01", "2027-02-28"), defaultSeason(LocalDate.parse("2027-02-03"), "x"))
    }

    @Test fun aSeasonWithGoalsOrRatingsIsCurrentOverALaterEmptyOne() {
        val today = LocalDate.parse("2026-12-15")
        val empty = defaultSeason(today, "z")
        val used = dec.copy(id = "used", start = "2026-12-01", goals = listOf(Goal("g", GoalKind.WINS, 30)), reminder = true)
        val rated = used.copy(id = "rated", goals = emptyList(), ratings = listOf(RatingPoint(1, 1_500)))
        assertEquals(used, currentSeason(listOf(empty, used), today))
        assertEquals(rated, currentSeason(listOf(rated, empty), today))
        assertEquals(used, reminderSeason(listOf(empty, used), today))
        val reminded = dec.copy(id = "reminded", start = "2026-12-01", reminder = true)
        assertEquals(reminded, currentSeason(listOf(empty, reminded), today))
        assertEquals(reminded, reminderSeason(listOf(empty, reminded), today))
    }

    @Test fun seasonsWithImpossibleDatesCountAsUnreadable() = runBlocking<Unit> {
        fun e(id: String, start: String, end: String) = """{"id":"$id","name":"S","start":"$start","end":"$end"}"""
        val ds = MemoryPrefsStore()
        ds.edit { it[stringPreferencesKey("seasons_json")] = "[" + listOf(
            e("far", "2026-01-01", "+999999999-12-31"), e("farther", "+300000000-01-01", "+300000001-01-01"), e("back", "2026-02-01", "2026-01-01"), e("ok", "2000-01-01", "2100-12-31"),
        ).joinToString(",") + "]" }
        val s = SeasonStore(ds).state.first()
        assertEquals(listOf("ok"), s.seasons.map { it.id })
        assertEquals(3, s.unreadable)
        assertNotNull("the editor never saves such dates", seasonDatesProblem(LocalDate.parse("1999-12-31"), LocalDate.parse("2026-01-01")))
        assertNotNull(seasonDatesProblem(LocalDate.parse("2026-01-01"), LocalDate.parse("2101-01-01")))
    }

    @Test fun goalProgressPerKind() {
        val inSeason = buildList {
            repeat(18) { add(m(MatchResult.WIN, "2026-12-02")) }
            repeat(13) { add(m(MatchResult.LOSS, "2026-12-03")) }
            add(m(MatchResult.TIE, "2026-12-04", rating = 1_520))
        }
        val s = dec.copy(ratings = listOf(RatingPoint(at("2026-12-05"), 1_540), RatingPoint(at("2026-12-01"), 1_400)))
        fun p(g: Goal) = goalProgress(g, s, inSeason)

        val rating = p(Goal("1", GoalKind.RATING, 1_700))
        assertEquals("Rating 1,540 of 1,700", rating.text)
        assertEquals("160 points to go", rating.toGo)
        assertEquals(1_540f / 1_700, rating.fraction, 1e-6f)
        assertTrue(p(Goal("1", GoalKind.RATING, 1_500)).done)
        assertEquals("Rating not logged of 1,700", goalProgress(Goal("1", GoalKind.RATING, 1_700), dec, emptyList()).text)

        val wins = p(Goal("2", GoalKind.WINS, 30))
        assertEquals("Wins 18 of 30", wins.text)
        assertEquals("12 wins to go", wins.toGo)

        val matches = p(Goal("3", GoalKind.MATCHES, 32))
        assertEquals("Matches 32 of 32", matches.text)
        assertTrue(matches.done)
        assertNull(matches.toGo)

        val rate = p(Goal("4", GoalKind.WIN_RATE, 60))
        assertEquals("Win rate 58.1% of 60% (needs 20 matches, 31 played)", rate.text)
        assertFalse(rate.done)
        assertEquals("win rate up to 60%", rate.toGo)
        assertTrue(p(Goal("4", GoalKind.WIN_RATE, 55)).done)
        val few = goalProgress(Goal("4", GoalKind.WIN_RATE, 50), dec, inSeason.take(10))
        assertFalse(few.done) // 100% but only 10 played
        assertEquals("10 matches to go for a win rate", few.toGo)

        assertEquals("reach Master", p(Goal("5", GoalKind.RANK, label = "Master")).toGo)
        assertTrue(p(Goal("5", GoalKind.RANK, label = "Master", done = true)).done)
    }

    @Test fun winRateGoalComparesUnroundedAndShowsStatsText() {
        val list = buildList {
            repeat(28) { add(m(MatchResult.WIN, "2026-12-02")) }
            repeat(19) { add(m(MatchResult.LOSS, "2026-12-03")) }
        }
        val p = goalProgress(Goal("r", GoalKind.WIN_RATE, 60), dec, list) // 59.57%: rounds to 60 but is not 60
        assertFalse(p.done)
        assertEquals("Win rate 59.6% of 60% (needs 20 matches, 47 played)", p.text)
        assertEquals(percent1(28.0 / 47), "59.6%") // the same text Stats shows
        assertTrue(goalProgress(Goal("r", GoalKind.WIN_RATE, 59), dec, list).done)
    }

    @Test fun aFailedReadPostsNothingButKeepsTheAlarm() {
        val today = LocalDate.parse("2026-12-20")
        val on = dec.copy(reminder = true)
        assertEquals(ReminderPlan(null, arm = true), reminderPlan(null, today)) // the read threw
        assertEquals(ReminderPlan(null, arm = true), reminderPlan(SeasonsState(emptyList(), error = true), today))
        assertEquals(ReminderPlan(on, arm = true), reminderPlan(SeasonsState(listOf(on)), today))
        assertEquals(ReminderPlan(null, arm = false), reminderPlan(SeasonsState(listOf(dec)), today)) // every reminder off
        assertEquals(ReminderPlan(null, arm = false), reminderPlan(SeasonsState(listOf(on)), LocalDate.parse("2027-01-01"))) // ended
    }

    @Test fun theDefaultSeasonIsSeededOnceAndNeverAfterADelete() = runBlocking {
        val ds = MemoryPrefsStore()
        val store = SeasonStore(ds)
        assertTrue(store.seedOnce { dec })
        assertEquals(listOf(dec), store.state.first().seasons)
        assertTrue(store.update { emptyList() }) // the user deletes the only season
        assertFalse(store.seedOnce { dec })
        assertEquals(emptyList<Season>(), store.state.first().seasons)
        // A user who already had seasons is marked seeded without a new one.
        val other = SeasonStore(MemoryPrefsStore()).apply { update { listOf(dec) } }
        assertFalse(other.seedOnce { dec.copy(id = "x") })
        assertEquals(listOf("s"), other.state.first().seasons.map { it.id })
        // An unreadable store is left alone.
        val broken = MemoryPrefsStore().apply { edit { it[key] = "{oops" } }
        assertFalse(SeasonStore(broken).seedOnce { dec })
        assertEquals("{oops", broken.data.first()[key])
    }

    @Test fun daysLeftAndDateChecks() {
        assertEquals("16 days left", daysLeftText(dec, LocalDate.parse("2026-12-15")))
        assertEquals("1 day left", daysLeftText(dec, LocalDate.parse("2026-12-30")))
        assertEquals("Last day", daysLeftText(dec, LocalDate.parse("2026-12-31")))
        assertEquals("Ended 31 Dec 2026", daysLeftText(dec, LocalDate.parse("2027-01-02")))
        assertEquals("Starts in 3 days", daysLeftText(dec, LocalDate.parse("2026-11-28")))
        assertEquals(END_BEFORE_START, seasonDatesProblem(LocalDate.parse("2026-12-02"), LocalDate.parse("2026-12-01")))
        assertNull(seasonDatesProblem(LocalDate.parse("2026-12-02"), LocalDate.parse("2026-12-02")))
    }

    @Test fun reminderTextAndWhichSeason() {
        val today = LocalDate.parse("2026-12-27")
        val s = dec.copy(goals = listOf(Goal("a", GoalKind.MATCHES, 1), Goal("b", GoalKind.WINS, 13)), reminder = true)
        assertEquals("4 days left in Season Dec 2026: 12 wins to go.", reminderText(s, listOf(m(MatchResult.WIN, "2026-12-02")), today))
        assertEquals("Wins 1 of 13", reminderGoal(s, listOf(m(MatchResult.WIN, "2026-12-02"))))
        assertNull(reminderGoal(dec, emptyList()))
        assertEquals("Last day of Season Dec 2026.", reminderText(dec, emptyList(), LocalDate.parse("2026-12-31")))
        assertEquals("4 days left in Season Dec 2026: every goal done.", reminderText(s.copy(goals = s.goals.take(1)), listOf(m(MatchResult.WIN, "2026-12-02")), today))
        assertEquals(s, reminderSeason(listOf(s), today))
        assertNull(reminderSeason(listOf(dec), today)) // reminder off
        assertNull(reminderSeason(listOf(s), LocalDate.parse("2027-01-01"))) // past season skipped
        assertTrue(needsAlarm(listOf(s), today))
        assertFalse(needsAlarm(listOf(s), LocalDate.parse("2027-01-01")))
    }

    @Test fun nextReminderIsSunday1800LocalAcrossDst() {
        fun next(local: String, z: ZoneId) = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nextReminderAt(LocalDateTime.parse(local).atZone(z).toInstant().toEpochMilli(), z)), z).toLocalDateTime().toString()
        val ny = ZoneId.of("America/New_York")
        assertEquals("2026-12-20T18:00", next("2026-12-15T09:00", ny)) // Tuesday -> Sunday
        assertEquals("2026-12-20T18:00", next("2026-12-20T17:59", ny)) // Sunday before 18:00 -> today
        assertEquals("2026-12-27T18:00", next("2026-12-20T18:00", ny)) // at 18:00 -> next week
        assertEquals("2027-03-14T18:00", next("2027-03-10T12:00", ny)) // DST starts 14 Mar 02:00: still 18:00 local
        assertEquals("2027-11-07T18:00", next("2027-11-06T12:00", ny)) // DST ends 7 Nov
        val london = ZoneId.of("Europe/London")
        val before = LocalDateTime.parse("2027-03-27T12:00").atZone(london).toInstant().toEpochMilli()
        assertEquals(LocalDateTime.parse("2027-03-28T18:00").atZone(london).toInstant().toEpochMilli() - before, nextReminderAt(before, london) - before)
        assertEquals(29L * 3_600_000, nextReminderAt(before, london) - before) // a 23-hour day: 29 h, not 30
    }

    private val key = stringPreferencesKey("seasons_json")

    @Test fun storeRoundTripsAndKeepsUnreadableEntries() = runBlocking {
        val ds = MemoryPrefsStore()
        val store = SeasonStore(ds)
        assertEquals(SeasonsState(emptyList()), store.state.first())
        val full = dec.copy(goals = listOf(Goal("g", GoalKind.RANK, label = "Master", done = true)), ratings = listOf(RatingPoint(5, 1_500)), reminder = true)
        assertTrue(store.update { it + full })
        assertEquals(listOf(full), store.state.first().seasons)

        ds.edit { it[key] = """[{"id":"a","name":"A","start":"2026-12-01","end":"2026-12-31"},{"id":"b","name":"B","start":"not a date","end":"2026-12-31"}]""" }
        assertEquals(1, store.state.first().unreadable)
        assertTrue(store.update { it.map { s -> s.copy(name = "A2") } })
        assertEquals(listOf("A2"), store.state.first().seasons.map { it.name })
        assertTrue("not a date" in ds.data.first()[key]!!)
    }

    @Test fun anUnreadableListIsNeverOverwritten() = runBlocking {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = "{oops" }
        val store = SeasonStore(ds)
        assertTrue(store.state.first().error)
        assertFalse(store.update { it + dec })
        assertEquals("{oops", ds.data.first()[key])
        assertTrue(SeasonStore(FlakyStore(failReads = true)).state.first().error)
    }

    // ---- The rank goal is a number ----

    private fun ranked(vararg v: Int, goal: Goal = Goal("r", GoalKind.RANK, 500)) =
        goalProgress(goal, dec.copy(ranks = v.mapIndexed { i, r -> RatingPoint(i.toLong(), r) }), emptyList())

    @Test fun aRankGoalTicksItselfOff() {
        val none = ranked()
        assertEquals("Rank not logged to 500", none.text)
        assertEquals("reach rank 500", none.toGo)
        assertFalse(none.done)
        val on = ranked(2_500, 1_500)
        assertEquals("Rank 1,500 to 500", on.text)
        assertEquals(0.5f, on.fraction, 1e-6f)
        assertFalse(on.done)
        assertTrue(ranked(2_500, 500).done)
        assertTrue(ranked(2_500, 12).let { it.done && it.fraction == 1f && it.toGo == null })
        assertFalse("the newest place counts, not the best", ranked(400, 900).done)
    }

    @Test fun theBarOfARankRunsFromTheFirstPlaceLogged() {
        fun f(target: Int, vararg v: Int) = rankFraction(v.mapIndexed { i, r -> RatingPoint(i.toLong(), r) }, target)
        assertEquals(0f, f(500), 0f)
        assertEquals(0f, f(500, 2_000), 0f)
        assertEquals(0f, f(500, 2_000, 3_000), 0f) // further away than at the start
        assertEquals(0f, f(500, 400, 900), 0f)
        assertEquals(1f, f(500, 2_000, 499), 0f)
    }

    /** Only a text that is one number is a number: anything else would turn a finished "Master Ball 3" into rank 3. */
    @Test fun aRankTextIsANumberOnlyWhenItIsNothingElse() {
        fun of(text: String) = rankTarget(Goal("r", GoalKind.RANK, label = text))
        mapOf("500" to 500, "5,000" to 5_000, "1,000,000" to 1_000_000, "Top 5,000" to 5_000, "top 500" to 500, "Rank 12" to 12, "#500" to 500, "Top #500" to 500, " Top 100 " to 100)
            .forEach { (text, n) -> assertEquals(text, n, of(text)) }
        listOf("Master Ball 3", "Top 5k", "Top 10-50", "Top 50%", "5,00", "500 or better", "Master", "", "0", "99999999999").forEach { assertNull(it, of(it)) }
    }

    @Test fun aStoredTickStaysTicked() {
        val old = Goal("r", GoalKind.RANK, label = "Top 5,000", done = true)
        assertTrue(ranked(goal = old).done)
        assertTrue("a worse place logged since takes nothing away", ranked(9_000, goal = old).let { it.done && it.fraction == 1f && it.toGo == null })
        assertTrue(ranked(9_000, goal = old.copy(label = "Master Ball 3")).done)
        assertFalse(ranked(9_000, goal = old.copy(done = false)).done)
    }

    @Test fun anotherSeasonSaysWhenItEndedAndWhatItReached() {
        val nov = dec.copy(id = "n", name = "Season Nov 2026", start = "2026-11-01", end = "2026-11-30")
        val today = LocalDate.parse("2026-12-19")
        assertEquals("Ended 30 Nov · 0 matches · 0-0", otherSeasonText(nov.copy(goals = emptyList()), emptyList(), today))
        val goals = listOf(Goal("a", GoalKind.WINS, 30), Goal("b", GoalKind.RANK, label = "Master", done = true))
        assertEquals("Ended 30 Nov · 0 matches · 0-0 · 1 of 2 goals done", otherSeasonText(nov.copy(goals = goals), emptyList(), today))
    }

    /** A season as 0.51 saved it: the goal's text was free, and no ranks were kept. */
    @Test fun oldRankGoalsStillLoad() = runBlocking<Unit> {
        val ds = MemoryPrefsStore()
        ds.edit { it[key] = """[{"id":"s","name":"Season Dec 2026","start":"2026-12-01","end":"2026-12-31","goals":[
            {"id":"a","kind":"RANK","target":0,"label":"Master","done":true},{"id":"b","kind":"RANK","target":0,"label":"Top 5,000","done":false},
            {"id":"c","kind":"RATING","target":1700,"label":"","done":false}],"ratings":[{"at":5,"value":1500}],"reminder":true}]""" }
        val store = SeasonStore(ds)
        val s = store.state.first().seasons.single()
        assertEquals(0, store.state.first().unreadable)
        assertEquals(listOf(null, 5_000), s.goals.take(2).map(::rankTarget))
        assertEquals(listOf(true, false), s.goals.take(2).map { goalProgress(it, s, emptyList()).done })
        assertEquals("Rank Master", goalProgress(s.goals[0], s, emptyList()).text)
        val logged = s.copy(ranks = listOf(RatingPoint(9, 4_800)))
        assertTrue(goalProgress(s.goals[1], logged, emptyList()).done)
        assertTrue(store.update { listOf(logged) })
        assertEquals(logged, SeasonStore(ds).state.first().seasons.single()) // goals, rating and reminder all kept
    }

    @Test fun oneGoalOfEachKindAndAllReached() {
        assertEquals(GoalKind.entries - GoalKind.WINS, freeGoalKinds(listOf(Goal("a", GoalKind.WINS, 3))))
        val s = dec.copy(goals = listOf(Goal("a", GoalKind.MATCHES, 1), Goal("b", GoalKind.WINS, 1)))
        assertEquals(listOf(GoalKind.WINS, GoalKind.MATCHES), goalsInOrder(s.goals).map { it.kind })
        assertFalse(allGoalsReached(dec, emptyList())) // no goals is not "all"
        assertFalse(allGoalsReached(s, listOf(m(MatchResult.LOSS, "2026-12-02"))))
        assertTrue(allGoalsReached(s, listOf(m(MatchResult.WIN, "2026-12-02"))))
    }
}
