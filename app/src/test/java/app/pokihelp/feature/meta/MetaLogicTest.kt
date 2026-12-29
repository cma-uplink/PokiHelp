package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.tournament
import app.pokihelp.core.data.meta.MetaFixtures.tournamentFile
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.pro.percentText
import app.pokihelp.feature.pro.trendText
import app.pokihelp.feature.teams.validateTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaLogicTest {
    private val data = RealData.data

    private val fmt = format(
        mon("rillaboom", 2, 0.349, prevUsage = 0.355),
        mon("sneasler", 1, 0.414, prevUsage = 0.356),
        mon("notapokemon", 3, 0.30, prevUsage = 0.10),
        mon("charizardmegay", 4, 0.195, prevUsage = 0.21, base = "charizard"),
        mon("kingambit", 5, 0.15, prevUsage = null),
    )

    @Test fun usageRowsGoByRankSkipUnknownIdsAndCarryTheirMover() {
        val rows = usageRows(fmt, data)
        assertEquals(listOf("sneasler", "rillaboom", "charizardmegay", "kingambit"), rows.map { it.id })
        assertEquals("Mega Charizard Y", rows[2].name) // Mega rows say Mega in the name line
        assertEquals(Mover.RISING, rows[0].mover?.kind)
        assertEquals("Up 5.8", trendText(rows[0].mover!!.kind, rows[0].mover!!.delta))
        assertEquals("41.4%", percentText(rows[0].mon.usage))
        assertEquals(Mover.FALLING, rows[1].mover?.kind) // -0.6 points passes the 0.5-point threshold
    }

    @Test fun smallChangesAreNotMoversAndTheSpokenRowReadsWell() {
        val rows = usageRows(format(mon("sneasler", 1, 0.414, prevUsage = 0.412), mon("rillaboom", 2, 0.30, prevUsage = 0.32)), data)
        assertNull(rows[0].mover) // +0.2 points: below the 0.5-point threshold
        assertEquals(Mover.FALLING, rows[1].mover?.kind)
        assertEquals("Rank 2, Rillaboom, 30.0 percent, down 2.0 points", rows[1].spoken)
    }

    @Test fun filterMatchesNamesAndIdsIgnoringCaseAndSpaces() {
        val rows = usageRows(fmt, data)
        assertEquals(listOf("charizardmegay"), filterRows(rows, "mega char").map { it.id })
        assertEquals(listOf("sneasler"), filterRows(rows, "SNEAS").map { it.id })
        assertEquals(rows, filterRows(rows, "  "))
    }

    @Test fun moverSectionsSplitAndOrder() {
        val s = moverSections(usageRows(fmt, data), fmt)
        assertEquals(listOf("sneasler"), s.rising.map { it.id })
        assertEquals(listOf("charizardmegay", "rillaboom"), s.falling.map { it.id }) // -1.5 before -0.6
        assertEquals(listOf("kingambit"), s.new.map { it.id })
    }

    @Test fun notesForAnOldRegulationAndACrossRegulationCompare() {
        val f = fmt.copy(regulation = "Reg M-C", months = listOf("2026-10", "2026-11"), regChanges = listOf("2026-11"))
        assertEquals("Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet.", regulationNote(f, "Reg M-D"))
        assertNull(regulationNote(f, "Reg M-C"))
        assertTrue(compareNote(f)!!.startsWith("Last month was a different regulation"))
        assertNull(compareNote(f.copy(regChanges = listOf("2026-09"))))
        assertEquals("Compared with Oct 2026", compareMonth(f))
        assertNull(compareMonth(f.copy(months = listOf("2026-11"))))
    }

    @Test fun datesRecordsAndTournamentLines() {
        assertEquals("14 Dec 2026", dateText("2026-12-14"))
        assertEquals("15 Dec 2026", dateText("2026-12-15T09:45:36.595Z"))
        assertEquals("soon", dateText("soon"))
        val team = TourTeam(1, 7, 1, 0, emptyList())
        assertEquals("7-1", recordText(team))
        assertEquals("7-1-1", recordText(team.copy(ties = 1)))
        assertEquals("7 wins, 1 loss", recordSpoken(team))
        val t = tournament("a", 101, date = "2026-12-13", teams = listOf(team))
        assertEquals("13 Dec · Doubles · ${t.regulation.removePrefix("Reg ")} · 101 players", tournamentFacts(t))
    }

    @Test fun aCopiedTournamentTeamIsValidWithItsNoteAndFolder() {
        val slots = listOf(
            TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(28, 0, 2, 0, 10, 26), listOf("fakeout", "partingshot", "throatchop", "flareblitz")),
            TeamSlot("rillaboom", "grassysurge", "assaultvest", Nature.ADAMANT, Stats(24, 32, 1, 0, 1, 8), listOf("fakeout", "woodhammer", "grassyglide", "highhorsepower")),
            TeamSlot("sneasler", "unburden", "whiteherb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("fakeout", "protect", "closecombat", "direclaw")),
            TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "stompingtantrum")),
        )
        val tour = tournament("abc", 64, teams = listOf(TourTeam(1, 7, 1, 0, slots)))
        val team = copiedTeam(tour, tour.teams[0], data, "id1")!!
        assertEquals("Cup abc · 1st", team.name)
        assertEquals(TOURNAMENT_FOLDER, team.folder)
        assertEquals("From Limitless. Stat Points are a common spread, not the player's.\nhttps://play.limitlesstcg.com/tournament/abc/standings", team.note)
        assertEquals(6, team.slots.size)
        assertEquals(listOf("incineroar", "rillaboom", "sneasler", "garchomp", null, null), team.slots.map { it.speciesId })
        val warnings = validateTeam(team, data).map { it.text }.filterNot { it.endsWith("is empty.") }
        assertEquals(emptyList<String>(), warnings) // no clause, ability, move or SP warnings; only the two empty slots
    }

    private val good = TeamSlot("sneasler", "unburden", "whiteherb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("fakeout", "protect", "closecombat", "direclaw"))

    @Test fun aLongTournamentNameIsCutButKeepsItsPlacing() {
        val tour = tournament("x", 8, teams = listOf(TourTeam(2, 1, 1, 0, listOf(good)))).copy(name = "N".repeat(200))
        val name = copiedTeam(tour, tour.teams[0], data, "i")!!.name
        assertEquals(100, name.length)
        assertTrue(name.endsWith(" · 2nd"))
    }

    @Test fun aTeamWithAnythingTheDataLacksIsNeverCopiedOrShown() {
        val badMove = good.copy(moves = listOf("fakeout", "notamove", null, null))
        val unknown = TeamSlot("notapokemon", "pressure", null, Nature.HARDY, Stats.ZERO, listOf("tackle"))
        val seven = TourTeam(3, 5, 2, 0, List(7) { good })
        val empty = TourTeam(4, 5, 2, 0, emptyList())
        val tour = tournament("t", 64, teams = listOf(
            TourTeam(2, 6, 1, 0, listOf(good, badMove)), TourTeam(1, 7, 0, 0, listOf(good)), TourTeam(5, 4, 3, 0, listOf(unknown)), seven, empty,
        ))
        tour.teams.filter { it.placing != 1 }.forEach { assertNull(copiedTeam(tour, it, data, "x")) } // never in part, never empty
        assertEquals(listOf(1), shownTeams(tour, data).map { it.placing })
        assertEquals("4 teams aren't shown: they use Pokémon, items or moves this app's data doesn't have yet.", hiddenTeamsNote(4))
        assertNull(hiddenTeamsNote(0))
        assertEquals("Copy 1st place team from Cup t to My teams", copySpoken(tour, tour.teams[1]))
    }

    /** Owner 2026-12-29: a list that goes from 1st to 3rd says what happened to the 2nd. */
    @Test fun aPlaceWithoutATeamIsNamed() {
        fun at(vararg places: Int) = places.map { TourTeam(it, 5, 2, 0, listOf(good)) }
        val t = tournament("t", 109, teams = emptyList())
        assertEquals(listOf(2), missingPlaces(t, at(1, 3, 4, 5, 6, 7, 8)))
        assertEquals(listOf(1, 8), missingPlaces(t, at(2, 3, 4, 5, 6, 7)))
        assertEquals(emptyList<Int>(), missingPlaces(t, at(1, 2, 3, 3, 5, 5, 5, 5))) // shared places leave no gap
    }

    @Test fun tiedPlacingsStillGetUniqueRowKeys() {
        // Placings can tie (two teams out in the same round); a duplicate LazyColumn key would crash the page.
        val teams = listOf(TourTeam(1, 7, 0, 0, listOf(good)), TourTeam(3, 5, 2, 0, listOf(good)), TourTeam(3, 5, 2, 0, listOf(good)))
        val rows = libraryTeams(listOf(tournament("t", 64, teams = teams)), data)
        assertEquals(3, rows.map(::foeKey).toSet().size)
    }

    @Test fun trendWordsAreNotCappedButTheMoversCardsAre() {
        val risers = (1..12).map { mon("r$it", it, 0.30, prevUsage = 0.30 - 0.006 - it * 0.001) }
        val ids = data.species.take(12).map { it.id }
        val f = format(*risers.mapIndexed { i, m -> m.copy(id = ids[i]) }.toTypedArray())
        val rows = usageRows(f, data)
        assertTrue(rows.all { it.mover?.kind == Mover.RISING }) // every row says "Up"
        assertEquals(10, moverSections(rows, f).rising.size)     // the card keeps the top 10
    }

    @Test fun trendPointsStartAtFirstUseAndCountGapsAsZero() {
        assertEquals(listOf(0.1, 0.0, 0.2), trendPoints(listOf(null, 0.1, null, 0.2)))
        assertNull(trendPoints(listOf(null, null, 0.2)))
    }

    @Test fun shortSource() {
        assertEquals("Smogon · M-C · Nov 2026", shortSourceText("Smogon", fmt.copy(regulation = "Reg M-C")))
    }

    @Test fun metaStateFollowsTheFormatAndSaysWhenTheRegulationDiffers() {
        val file = usageFile(doubles = fmt.copy(regulation = "Reg M-C"), singles = null)
        val d = buildMetaState(data, file, null, doubles = true)
        assertEquals(4, d.rows.size)
        assertEquals("Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet.", d.regulationNote)
        val s = buildMetaState(data, file, null, doubles = false)
        assertNull(s.format)
        assertTrue(s.rows.isEmpty())
    }

    @Test fun tournamentTeamsAreDoublesOnlySoSinglesShowsNone() {
        val file = tournamentFile()
        assertEquals(listOf("a"), buildMetaState(data, null, file, doubles = true).events.map { it.id })
        assertTrue(buildMetaState(data, null, file, doubles = false).events.isEmpty()) // never Doubles teams under 1v1
    }

    @Test fun checkNowWords() {
        assertEquals("Updated meta data", checkMessage(UpdateResult.UPDATED))
        assertEquals("Meta data is up to date", checkMessage(UpdateResult.UP_TO_DATE))
        assertEquals("Couldn't check. Try again later.", checkMessage(UpdateResult.FAILED))
    }
}
