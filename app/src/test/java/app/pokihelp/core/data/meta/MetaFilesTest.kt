package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.tournamentFile
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaFilesTest {
    @Test fun usageFileRoundTripsAndIgnoresUnknownKeys() {
        val f = usageFile()
        val text = GameJson.encodeToString(UsageFile.serializer(), f).replace("{\"schema\"", "{\"extra\":1,\"schema\"")
        assertEquals(f, parseUsageFile(text))
    }

    @Test fun tournamentFileRoundTrips() {
        val f = tournamentFile()
        assertEquals(f, parseTournamentFile(GameJson.encodeToString(TournamentFile.serializer(), f)))
    }

    @Test fun goodFilesHaveNoProblems() {
        assertEquals(emptyList<String>(), usageProblems(usageFile()))
        assertEquals(emptyList<String>(), tournamentProblems(tournamentFile()))
    }

    @Test fun filesWithoutTheReleaseKFieldsStillDecode() {
        val text = """{"schema":1,"version":1,"generatedAt":"","label":"Smogon","source":"s","sourceUrl":"","doubles":{"format":"f","regulation":"Reg M-C",
            "month":"2026-11","cutoff":1630,"battles":5,"months":["2026-11"],"pokemon":[{"id":"garchomp","rank":1,"usage":0.3,"abilities":[],"items":[],
            "moves":[],"spreads":[],"teammates":[]}]}}"""
        val f = parseUsageFile(text)
        assertEquals(emptyList<String>(), usageProblems(f))
        assertTrue(f.doubles!!.let { it.itemUsage.isEmpty() && it.abilityUsage.isEmpty() && it.moveUsage.isEmpty() })
    }

    @Test fun overallSharesOutsideTheRangeAreProblems() {
        assertTrue(usageProblems(usageFile(doubles = format(mon("garchomp", 1, 0.3)).copy(itemUsage = listOf(OverallShare("lifeorb", 12.0))))).isNotEmpty())
    }

    @Test fun regulationAndEffectFilesRoundTripAndAreChecked() {
        val r = MetaFixtures.regulationFile()
        assertEquals(r, parseRegulationFile(GameJson.encodeToString(RegulationFile.serializer(), r)))
        assertEquals(emptyList<String>(), regulationProblems(r))
        assertTrue(regulationProblems(r.copy(schema = 2)).isNotEmpty())
        assertTrue(regulationProblems(r.copy(regulations = emptyList())).isNotEmpty())
        assertTrue(regulationProblems(r.copy(regulations = listOf(r.regulations[1].copy(start = "June")))).isNotEmpty())
        val e = MetaFixtures.effectFile()
        assertEquals(e, parseEffectFile(GameJson.encodeToString(EffectFile.serializer(), e)))
        assertEquals(emptyList<String>(), effectProblems(e))
        assertTrue(effectProblems(e.copy(effects = e.effects + e.effects)).isNotEmpty())
        assertEquals("", parseEffectFile(GameJson.encodeToString(EffectFile.serializer(), e.copy(sourceUrl = "intent://x"))).sourceUrl)
    }

    @Test fun badSchemaNoFormatAndShareOverOneAreProblems() {
        assertTrue(usageProblems(usageFile().copy(schema = 2)).isNotEmpty())
        assertTrue(usageProblems(usageFile(doubles = null)).isNotEmpty())
        assertTrue(usageProblems(usageFile(doubles = format(mon("garchomp", 1, 1.2)))).isNotEmpty())
        assertTrue(usageProblems(usageFile(doubles = format(mon("garchomp", 1, 0.3, items = listOf(Share("lifeorb", 1.5)))))).isNotEmpty())
        assertTrue(usageProblems(usageFile(doubles = format(mon("garchomp", 1, 0.3, spreads = listOf(SpreadShare("Jolly:0/32/0/0/0/32", -0.1)))))).isNotEmpty())
        assertTrue(tournamentProblems(tournamentFile().copy(schema = 0)).isNotEmpty())
    }

    @Test fun onlyHttpsLinksToKnownHostsAreKept() {
        listOf(
            "https://www.smogon.com/stats/2026-11/", "https://smogon.com/stats/", "https://play.limitlesstcg.com/tournament/x/standings",
            "https://replay.pokemonshowdown.com/gen9-1",
        ).forEach { assertEquals(it, it, safeLink(it)) }
        listOf(
            "http://www.smogon.com/stats/", "intent://smogon.com#Intent;end", "javascript:alert(1)", "https://smogon.com.evil.com/",
            "https://evilsmogon.com/", "https://user@smogon.com/", "https://smogon.com:8443/", "", "not a url",
        ).forEach { assertEquals(it, null, safeLink(it)) }
        assertEquals(null, safeLink(null))
    }

    @Test fun parsingDropsUnsafeLinks() {
        val f = tournamentFile().let { it.copy(sourceUrl = "http://phish.example/", tournaments = it.tournaments.map { t -> t.copy(url = "intent://x") }) }
        val parsed = parseTournamentFile(GameJson.encodeToString(TournamentFile.serializer(), f))
        assertEquals("", parsed.sourceUrl)
        assertEquals("", parsed.tournaments.single().url)
        assertEquals(usageFile().sourceUrl, parseUsageFile(GameJson.encodeToString(UsageFile.serializer(), usageFile())).sourceUrl)
    }

    @Test fun aTeamWithSevenSlotsIsAProblem() {
        val seven = MetaFixtures.team(1, "a", "b", "c", "d", "e", "f", "g")
        assertTrue(tournamentProblems(tournamentFile(tournaments = listOf(MetaFixtures.tournament("x", 8, teams = listOf(seven))))).isNotEmpty())
    }
}
