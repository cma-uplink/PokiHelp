package app.pokihelp.feature.datastatus

import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.LIVE_FRESH_MS
import app.pokihelp.core.data.meta.LiveCacheInfo
import app.pokihelp.core.data.meta.MetaFileOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import app.pokihelp.core.data.sprites.SpriteProgress

class DataStatusLogicTest {
    private val utc = ZoneOffset.UTC
    private val now = 1_798_286_400_000L // 26 Dec 2026 12:00 UTC
    private val min = 60_000L
    private val hour = 60 * min
    private val day = 24 * hour

    @Test fun ageWording() {
        assertEquals("just now", ageText(now - 30_000, now, utc))
        assertEquals("just now", ageText(now + hour, now, utc)) // a clock that went back never says "-1 min"
        assertEquals("1 min ago", ageText(now - min, now, utc))
        assertEquals("59 min ago", ageText(now - 59 * min, now, utc))
        assertEquals("1 h ago", ageText(now - hour, now, utc))
        assertEquals("23 h ago", ageText(now - 23 * hour - 59 * min, now, utc))
        assertEquals("yesterday", ageText(now - 30 * hour, now, utc))
        assertEquals("2 days ago", ageText(now - 2 * day, now, utc))
        assertEquals("6 days ago", ageText(now - 6 * day - hour, now, utc))
        assertEquals("12 Dec", ageText(now - 14 * day, now, utc))
        assertEquals("26 Dec 2025", ageText(now - 365 * day, now, utc))
    }

    @Test fun waitWordingRoundsUpAndNeverSaysZero() {
        assertEquals("in 1 min", waitText(0))
        assertEquals("in 1 min", waitText(1))
        assertEquals("in 25 min", waitText(25 * min - 10))
        assertEquals("in 1 h", waitText(hour))
        assertEquals("in 2 h", waitText(hour + min))
        assertEquals("in 21 h", waitText(21 * hour))
        assertEquals("in 1 day", waitText(day))
        assertEquals("in 2 days", waitText(day + min))
    }

    /** One rankings fetch a day: a ladder fetched 3 h ago may not be fetched again for 21 h, whatever the back-off says. */
    @Test fun retryWaitsADayAfterAFetch() {
        val r = liveRetry(fetchedAt = now - 3 * hour, backoffUntil = null, now = now)
        assertEquals(LiveRetry.FetchedToday(LIVE_FRESH_MS - 3 * hour), r)
        assertEquals("Fetched once today. Next check in 21 h.", liveRetryNote(r))
    }

    /** After a failure no request goes out until the back-off ends. */
    @Test fun retryWaitsForTheBackOff() {
        val r = liveRetry(fetchedAt = now - 2 * day, backoffUntil = now + 25 * min, now = now)
        assertEquals(LiveRetry.BackingOff(25 * min), r)
        assertEquals("The last try failed. Next try in 25 min.", liveRetryNote(r))
    }

    @Test fun retryIsAllowedOnlyWhenBothLimitsHavePassed() {
        assertEquals(LiveRetry.Allowed, liveRetry(null, null, now)) // never fetched
        assertEquals(LiveRetry.Allowed, liveRetry(now - day, null, now)) // exactly a day: may fetch
        assertEquals(LiveRetry.Allowed, liveRetry(now - 2 * day, now - min, now)) // back-off over
        assertEquals(LiveRetry.Allowed, liveRetry(now + 5 * day, null, now)) // stamped ahead (clock went back): not "today"
        assertNull(liveRetryNote(LiveRetry.Allowed))
    }

    @Test fun liveRankingsStates() {
        assertEquals(SourceState.NONE, liveRankingsStatus("Doubles", null, now).state)
        assertEquals(SourceState.NONE, liveRankingsStatus("Doubles", LiveCacheInfo(null, null, 0, null), now).state)
        val fresh = liveRankingsStatus("Doubles", LiveCacheInfo(now - 3 * hour, now - 10 * hour, 0, null), now)
        assertEquals(SourceState.LIVE, fresh.state)
        assertEquals("Live rankings · Doubles", fresh.title)
        assertEquals("3 h ago", fresh.tail)
        assertEquals(listOf("Used for" to "Ranks, no usage percentages", "Built" to "26 Dec 2026"), fresh.facts.take(2))
        assertEquals(SourceState.SAVED, liveRankingsStatus("Singles", LiveCacheInfo(now - 2 * day, now - 2 * day, 0, null), now).state)
        val old = liveRankingsStatus("Doubles", LiveCacheInfo(now - 8 * day, now - 9 * day, 0, null), now)
        assertEquals(SourceState.OLD, old.state)
        assertTrue(old.note!!.contains("Smogon"))
    }

    /** Live data is ranks only: no live line ever offers a usage percent. */
    @Test fun liveLinesNeverShowAPercent() {
        val lines = listOf(
            liveRankingsStatus("Doubles", LiveCacheInfo(now - hour, now - hour, 5, now - hour), now),
            liveSetsStatus("Doubles", LiveCacheInfo(now - hour, now - hour, 5, now - hour), now),
        ).flatMap { it.facts.map { (k, v) -> "$k $v" } + listOfNotNull(it.tail, it.note) }
        assertFalse(lines.toString(), lines.any { '%' in it })
    }

    @Test fun liveSetsSayHowManyAndHowOld() {
        assertEquals(SourceState.NONE, liveSetsStatus("Doubles", LiveCacheInfo(now, now, 0, null), now).state)
        val s = liveSetsStatus("Doubles", LiveCacheInfo(now, now, 18, now - 2 * hour), now)
        assertEquals(SourceState.LIVE, s.state)
        assertEquals("2 h ago", s.tail)
        assertTrue("Holds" to "18 Pokémon" in s.facts)
        assertEquals(SourceState.SAVED, liveSetsStatus("Doubles", LiveCacheInfo(now, now, 3, now - 2 * day), now).state)
    }

    @Test fun gameDataSaysDownloadedOrBuiltIn() {
        val built = gameDataStatus(202612132, "Reg M-D", downloadSavedAt = null, lastCheckAt = now - hour, now = now)
        assertEquals(SourceState.BUILT_IN, built.state)
        assertEquals("Reg M-D", built.tail)
        assertEquals(listOf("Version" to "202612132", "Newest" to "Built into this version", "Checked" to "1 h ago"), built.facts.drop(1))
        val down = gameDataStatus(202612140, "Reg M-D", downloadSavedAt = now - 2 * day, lastCheckAt = null, now = now)
        assertEquals(SourceState.SAVED, down.state)
        assertEquals(dayAndTime(now - 2 * day, now), down.facts.toMap()["Newest"])
        assertEquals(SourceState.NONE, gameDataStatus(null, null, null, null, now).state)
    }

    @Test fun sizesAndTimes() {
        assertEquals("1 KB", sizeText(200))
        assertEquals("40 KB", sizeText(40_960))
        assertEquals("1.2 MB", sizeText(1_258_291))
        assertEquals("26 Dec, 12:00", dayAndTime(now, now, utc))
        assertEquals("26 Dec 2025, 12:00", dayAndTime(now - 365 * day, now, utc))
    }

    @Test fun theSizeIsShownWhenKnown() {
        assertEquals("40 KB", liveRankingsStatus("Doubles", LiveCacheInfo(now - hour, now - hour, 0, null, rankingsBytes = 40_960), now).facts.toMap()["Size"])
        assertNull(liveRankingsStatus("Doubles", LiveCacheInfo(now - hour, now - hour, 0, null), now).facts.toMap()["Size"])
    }

    /** Settings › Data status: what the app shows now, in one line. */
    @Test fun theSettingsLineNamesTheLadderElseTheFile() {
        assertEquals("Live, updated 26 Dec 2026", dataStatusLine(LiveCacheInfo(now - hour, now - 2 * hour, 0, null), null, true, now))
        assertEquals("Saved, updated 24 Dec 2026", dataStatusLine(LiveCacheInfo(now - 2 * day, now - 2 * day, 0, null), null, true, now))
        assertEquals("Not loaded", dataStatusLine(null, null, true, now))
        assertEquals("too old to show: the file", "Not loaded", dataStatusLine(LiveCacheInfo(now - 9 * day, now - 9 * day, 0, null), null, true, now))
    }

    @Test fun picturesAreTwoSources() {
        fun states(p: SpriteProgress) = pictureStatus(p).map { Triple(it.title, it.state, it.tail) }
        assertEquals(listOf(Triple("Pixel sprites", SourceState.NONE, "Checking…")), states(SpriteProgress()))
        assertEquals(listOf(Triple("Pixel sprites", SourceState.NONE, "612 of 800 saved")), states(SpriteProgress(612, 800, 1_000_000, running = false)))
        assertEquals(
            listOf(Triple("Pixel sprites", SourceState.SAVED, "2 MB"), Triple("Large pictures", SourceState.NONE, "16 MB")),
            states(SpriteProgress(800, 800, 1_334_603, running = false, extraBytes = 16_000_000)),
        )
        assertEquals(listOf(SourceState.SAVED, SourceState.SAVED), pictureStatus(SpriteProgress(800, 800, 18_000_000, running = false)).map { it.state })
    }

    @Test fun smogonAndTournamentsWithoutFilesAreNotLoaded() {
        assertEquals(SourceState.NONE, smogonStatus(null, null, true, now).state)
        assertEquals(SourceState.NONE, tournamentStatus(null, null, null, now).state)
    }

    @Test fun mergedFileCheck() {
        assertEquals(UpdateResult.UPDATED, mergeChecks(listOf(UpdateResult.FAILED, UpdateResult.UPDATED)))
        assertEquals(UpdateResult.FAILED, mergeChecks(listOf(UpdateResult.UP_TO_DATE, UpdateResult.FAILED)))
        assertEquals(UpdateResult.UP_TO_DATE, mergeChecks(listOf(UpdateResult.UP_TO_DATE, UpdateResult.SKIPPED_RECENT)))
    }

    @Test fun originLookupByName() {
        val f = DataStatusFiles(now, origins = listOf(MetaFileOrigin("usage.json", true, true, now)))
        assertEquals(true, f.origin("usage.json")?.downloaded)
        assertNull(f.origin("tournaments.json"))
    }
}
