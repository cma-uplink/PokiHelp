package app.pokihelp.core.data.meta

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.RealData
import app.pokihelp.core.data.meta.MetaFixtures.team
import app.pokihelp.core.data.meta.MetaFixtures.tournament
import app.pokihelp.core.data.meta.MetaFixtures.tournamentFile
import app.pokihelp.core.data.sample.MetaSample
import app.pokihelp.core.data.sample.MetaTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaTeamsSourceTest {
    private val sample = MetaSample("Sample", "Reg M-D", listOf(MetaTeam("Sun", emptyList()), MetaTeam("Rain", emptyList())))

    @Test fun sampleOrMissingFileFallsBackToTheSampleTeams() {
        listOf(null, tournamentFile(label = "Sample"), tournamentFile(tournaments = emptyList())).forEach { f ->
            val (teams, info) = brainMetaTeams(f, sample)
            assertEquals(listOf("Sun", "Rain"), teams.map { it.name })
            assertTrue(info.isSample)
            assertEquals("Sample", info.label)
        }
        assertEquals(emptyList<MetaTeam>(), brainMetaTeams(null, null).first)
    }

    @Test fun topFourOfTheThreeBiggestEventsComeFirstThenByPlacingThenPlayers() {
        val five = (1..6).map { team(it, "s$it") }
        val f = tournamentFile(tournaments = listOf(
            tournament("small", 8, teams = listOf(team(1, "x"))),
            tournament("big", 128, teams = five),
            tournament("mid", 64, teams = five.take(5)),
            tournament("third", 32, teams = five.take(2)),
        ))
        val (teams, info) = brainMetaTeams(f, sample)
        assertEquals(
            listOf(
                "1st · Cup big", "1st · Cup mid", "1st · Cup third", "2nd · Cup big", "2nd · Cup mid", "2nd · Cup third",
                "3rd · Cup big", "3rd · Cup mid", "4th · Cup big", "4th · Cup mid",
                "1st · Cup small", "5th · Cup big", // then by placing: small's 1st beats the 5ths
            ),
            teams.map { it.name },
        )
        assertFalse(info.isSample)
        assertEquals("Tournament", info.label)
        assertEquals(12, info.teams)
    }

    @Test fun copyLinesFollowTheSource() {
        val real = MetaSourceInfo("Tournament", false, "", 12)
        assertEquals("Meta threats use sample teams", metaThreatsLine(SampleMetaSource))
        assertEquals("Meta threats use 12 tournament teams", metaThreatsLine(real))
        assertEquals("Their builds: tournament sets when known, otherwise a typical build.", theirBuildsLine(real))
        assertEquals("Their builds: sample sets when known, otherwise a typical build.", theirBuildsLine(SampleMetaSource))
        assertEquals("How your team does against 12 top tournament teams from Limitless.", metaCheckIntro(real))
        assertEquals("How your team does against sample teams. These are examples, not real usage.", metaCheckIntro(SampleMetaSource))
    }

    @Test fun teamsWithUnknownIdsOrBadBuildsAreNotUsable() {
        val data = app.pokihelp.RealData.data
        val ok = app.pokihelp.core.data.TeamSlot("garchomp", "roughskin", "lifeorb", sp = app.pokihelp.core.data.Stats(2, 32, 0, 0, 0, 32), moves = listOf("earthquake", null, null, null))
        assertTrue(usableMetaTeam(MetaTeam("a", listOf(ok, app.pokihelp.core.data.TeamSlot())), data))
        listOf(
            ok.copy(speciesId = "missingno"), ok.copy(item = "notanitem"), ok.copy(ability = "notanability"), ok.copy(moves = listOf("earthquake", "x", null, null)),
            ok.copy(moves = List(5) { "earthquake" }), ok.copy(sp = app.pokihelp.core.data.Stats(33, 0, 0, 0, 0, 0)), ok.copy(sp = app.pokihelp.core.data.Stats(32, 32, 32, 0, 0, 0)),
        ).forEach { assertFalse(it.toString(), usableMetaTeam(MetaTeam("b", listOf(it)), data)) }
        assertFalse(usableMetaTeam(MetaTeam("seven", List(7) { ok }), data))
    }

    @Test fun ordinals() {
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd"), listOf(1, 2, 3, 4, 11, 12, 13, 21, 22).map(::ordinal))
    }

    private val sampleVgc = MetaSample("Sample", "Reg M-D", listOf(MetaTeam("Sun", listOf(TeamSlot("incineroar")))))

    @Test fun singlesThreatsNeverComeFromVgcTeams() { val data = RealData.data
        val vgc = tournamentFile(tournaments = listOf(tournament("big", 128, teams = listOf(team(1, "incineroar", "rillaboom")))))
        val s = brainThreats(false, BestUsage(format(mon("garchomp", 1, 0.3), mon("gholdengo", 2, 0.2)), "Smogon"), vgc, sampleVgc, data)
        assertEquals(listOf("garchomp", "gholdengo"), s.slots.map { it.speciesId })
        assertEquals("Smogon top 20", s.short); assertEquals("Smogon · Reg M-D · Nov 2026", s.line); assertFalse(s.isSample)
        val none = brainThreats(false, BestUsage(null, null), vgc, sampleVgc, data)
        assertEquals(emptyList<TeamSlot>(), none.slots); assertEquals("No Singles usage", none.short)
        for (t in listOf(s, none)) assertTrue(t.slots.none { it.speciesId in setOf("incineroar", "rillaboom") }) }

    @Test fun doublesThreatsAreLiveElseTournamentElseSample() { val data = RealData.data
        val live = brainThreats(true, BestUsage(format(mon("garchomp", 1, 0.0)), BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE), null, sampleVgc, data)
        assertEquals("Battle Data top 20", live.short); assertEquals("2026-12-22", live.liveUpdated)
        // 0.18.0: the line reaches source rows ("Threats: …", "Graded against …"), so it carries the exact credit.
        assertEquals("$BATTLE_DATA_CREDIT · Doubles · updated 22 Dec 2026", live.line)
        val liveSingles = brainThreats(false, BestUsage(format(mon("garchomp", 1, 0.0)), BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE), null, sampleVgc, data)
        assertEquals("$BATTLE_DATA_CREDIT · Singles · updated 22 Dec 2026", liveSingles.line); assertFalse("Smogon" in liveSingles.line)
        val tour = brainThreats(true, BestUsage(null, "Smogon"), tournamentFile(tournaments = listOf(
            tournament("a", 64, "2026-12-02", listOf(team(1, "incineroar"))), tournament("b", 32, "2026-12-21", listOf(team(1, "rillaboom"))))), sampleVgc, data)
        assertEquals("Limitless top 8", tour.short); assertEquals("Limitless top 8, 2–21 Dec", tour.line); assertTrue(tour.fromTeams)
        val sample = brainThreats(true, BestUsage(null, "Smogon"), null, sampleVgc, data)
        assertEquals("Sample", sample.short); assertTrue(sample.isSample) }

    @Test fun theSwapPoolIsTheLiveRanksElseSmogonElseNone() { val data = RealData.data
        val smogon = format(mon("garchomp", 1, 0.3), mon("gholdengo", 2, 0.2))
        // Live ranks first: every ranked species counts, sets or not.
        val ranks = format(mon("incineroar", 1, 0.0), mon("rillaboom", 2, 0.0))
        val live = brainThreats(true, BestUsage(format(mon("incineroar", 1, 0.0)), BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE), null, sampleVgc, data, ranks)
        assertEquals(listOf("incineroar", "rillaboom"), live.usageTop)
        // Live ranks while their sets still load: the threats come from Smogon, the pool from the live ranks.
        assertEquals(listOf("incineroar", "rillaboom"), brainThreats(true, BestUsage(smogon, "Smogon"), null, sampleVgc, data, ranks).usageTop)
        // No live ranks: Smogon's.
        assertEquals(listOf("garchomp", "gholdengo"), brainThreats(true, BestUsage(smogon, "Smogon"), null, sampleVgc, data).usageTop)
        // No real usage: no pool, so swaps keep today's behaviour.
        assertTrue(brainThreats(true, BestUsage(smogon, SAMPLE_LABEL), null, sampleVgc, data).usageTop.isEmpty())
        // At most the top SWAP_POOL_RANKS.
        val many = format(*RealData.data.species.filter { !it.isMega }.take(SWAP_POOL_RANKS + 20).mapIndexed { i, sp -> mon(sp.id, i + 1, 0.0) }.toTypedArray())
        assertEquals(SWAP_POOL_RANKS, usageTop(many, data).size) }

    @Test fun tournamentRangeText() {
        assertEquals("2–21 Dec", tournamentRange(listOf("2026-12-21", "2026-12-02"))); assertEquals("28 Nov–21 Dec", tournamentRange(listOf("2026-11-28", "2026-12-21")))
        assertEquals("21 Dec", tournamentRange(listOf("2026-12-21"))); assertEquals("28 Dec 2026–3 Jan 2027", tournamentRange(listOf("2026-12-28", "2027-01-03"))) }

    @Test fun brainThreatsFollowTheTopN() { val data = RealData.data
        val many = format(*data.species.filter { !it.isMega }.take(60).mapIndexed { i, sp -> mon(sp.id, i + 1, 0.0) }.toTypedArray())
        for (n in listOf(10, 20, 50)) {
            val live = brainThreats(true, BestUsage(many, BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE), null, sampleVgc, data, n = n)
            assertEquals("Battle Data top $n", live.short)
            assertTrue("${live.slots.size} slots for $n", live.slots.size <= n)
        }
        val smogon = brainThreats(true, BestUsage(many, "Smogon"), null, sampleVgc, data, n = 50)
        assertEquals("Smogon top 50", smogon.short)
        assertEquals(app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT, 20)
    }

    /** Data source policy: without live data the Doubles brain reads the Smogon file, as the Threats tab does, not the Limitless teams. */
    @Test fun doublesThreatsFallBackToSmogonBeforeTournamentTeams() { val data = RealData.data
        val file = tournamentFile(tournaments = listOf(tournament("a", 64, "2026-12-02", listOf(team(1, "incineroar")))))
        val s = brainThreats(true, BestUsage(format(mon("garchomp", 1, 0.3), mon("gholdengo", 2, 0.2)), "Smogon"), file, sampleVgc, data)
        assertEquals(listOf("garchomp", "gholdengo"), s.slots.map { it.speciesId })
        assertEquals("Smogon top 20", s.short); assertFalse(s.fromTeams)
    }
}
