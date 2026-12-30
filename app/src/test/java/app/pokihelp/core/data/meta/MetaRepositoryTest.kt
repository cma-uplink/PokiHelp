package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.tournamentFile
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.sample.SampleRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MetaRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var dir: File
    private var clock = 1_000_000_000L
    private val served = mutableMapOf<String, String?>()
    private val fetched = mutableListOf<String>()
    private val samples = SampleRepository { File("src/main/assets/sample/$it").readText() }

    private fun usageText(f: UsageFile) = GameJson.encodeToString(UsageFile.serializer(), f)
    private fun tourText(f: TournamentFile) = GameJson.encodeToString(TournamentFile.serializer(), f)
    private var bundledUsage = usageText(usageFile(label = "Sample", version = 1))
    private var bundledTours = tourText(tournamentFile(label = "Sample", version = 1))

    private val bundledLearn = mapOf(
        "regulations.json" to GameJson.encodeToString(RegulationFile.serializer(), MetaFixtures.regulationFile()),
        "effects.json" to GameJson.encodeToString(EffectFile.serializer(), MetaFixtures.effectFile()),
        "team-lists.json" to teamListText(1),
        "codes.json" to codeText(1),
    )
    private fun codeText(version: Long, code: String = "CHAMP10N") = """{"schema":1,"version":$version,"generatedAt":"","codes":[{"code":"$code","reward":"Machamp"}]}"""
    private fun teamListText(version: Long) = GameJson.encodeToString(TeamListFile.serializer(),
        MetaFixtures.teamListFile(listOf(MetaFixtures.Row(listOf("garchomp", "incineroar", "rillaboom", "sneasler", "pelipper", "basculegion"), 6, 2)), version = version))

    /** The name of every file load() fully parsed, in order. */
    private val parsed = mutableListOf<String>()

    private fun repo() = MetaRepository(
        bundled = { n -> when (n) { "usage.json" -> bundledUsage; "tournaments.json" -> bundledTours; else -> bundledLearn.getValue(n) } }, dir = dir,
        fetcher = { url -> fetched += url; served[url.substringAfterLast('/')] }, baseUrl = "https://example.test/data", now = { clock },
        onParse = { parsed += it },
    )

    @Before fun setUp() { dir = tmp.newFolder("meta"); served += bundledLearn }

    @Test fun loadsTheBundledFilesAndNeverThrowsOnABrokenOne() {
        val r = repo().apply { load() }
        assertEquals("Sample", r.usage.value!!.label)
        assertEquals(1L, r.tournaments.value!!.version)
        bundledUsage = "{broken"
        val broken = repo().apply { load() }
        assertNull(broken.usage.value)
        assertTrue(broken.metaSource.value.isSample)
    }

    @Test fun aDownloadedCopyWinsOnlyWithAHigherVersion() {
        dir.resolve("usage.json").writeText(usageText(usageFile(version = 5)))
        dir.resolve("tournaments.json").writeText(tourText(tournamentFile(version = 1)))
        val r = repo().apply { load() }
        assertEquals(5L, r.usage.value!!.version)
        assertEquals("Sample", r.tournaments.value!!.label) // same version: the bundled copy stays
    }

    @Test fun newerFilesAreFetchedFromBesideChampionsJsonSavedAtomicallyAndPublished() = runTest {
        val r = repo().apply { load() }
        served["usage.json"] = usageText(usageFile(version = 2))
        served["tournaments.json"] = tourText(tournamentFile(version = 2))
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate())
        assertEquals(listOf("usage", "tournaments", "regulations", "effects", "team-lists", "codes").map { "https://example.test/data/$it.json" }, fetched)
        assertEquals("Smogon", r.usage.value!!.label)
        assertEquals("Tournament", r.metaSource.value.label)
        assertFalse(dir.resolve("usage.json.tmp").exists())
        assertEquals(2L, repo().apply { load() }.usage.value!!.version) // survives a restart
    }

    @Test fun failedOrInvalidDownloadsLeaveTheDataAlone() = runTest {
        val r = repo().apply { load() }
        served["usage.json"] = "{not json"
        served["tournaments.json"] = null
        assertEquals(UpdateResult.FAILED, r.checkForUpdate())
        served["usage.json"] = usageText(usageFile(version = 9, doubles = format(mon("garchomp", 1, 1.5))))
        assertEquals(UpdateResult.FAILED, r.checkForUpdate(force = true))
        assertEquals("Sample", r.usage.value!!.label)
        assertFalse(dir.resolve("usage.json").exists())
    }

    @Test fun sameVersionIsUpToDate() = runTest {
        val r = repo().apply { load() }
        served["usage.json"] = bundledUsage
        served["tournaments.json"] = bundledTours
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate())
    }

    @Test fun checksAtMostEverySixHoursUnlessForced() = runTest {
        val r = repo().apply { load() }
        served["usage.json"] = bundledUsage
        served["tournaments.json"] = bundledTours
        r.checkForUpdate()
        clock += 60_000
        assertEquals(UpdateResult.SKIPPED_RECENT, r.checkForUpdate())
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate(force = true))
        clock += 7 * 60 * 60 * 1000L
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate())
    }

    @Test fun anOfflineCheckDoesNotStartTheSixHourWait() = runTest {
        val r = repo().apply { load() }
        served.clear()
        assertEquals(UpdateResult.FAILED, r.checkForUpdate()) // nothing served
        assertFalse(dir.resolve("last_check.txt").exists())
        served["usage.json"] = usageText(usageFile(version = 2))
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate()) // retried at once; usage updates although tournaments still fail
        assertEquals(2L, r.usage.value!!.version)
        assertEquals(UpdateResult.SKIPPED_RECENT, r.checkForUpdate())
    }

    @Test fun regulationsAndEffectsFollowTheSameRules() = runTest {
        val r = repo().apply { load() }
        assertEquals(listOf("Reg M-A", "Reg M-B"), r.regulations.value!!.regulations.map { it.name })
        assertEquals("Burn", r.effects.value!!.effects.single().name)
        served["regulations.json"] = GameJson.encodeToString(RegulationFile.serializer(), MetaFixtures.regulationFile(version = 2))
        served["effects.json"] = bundledLearn.getValue("effects.json").replace("\"status\"", "\"unknown kind\"").replace("\"version\":1", "\"version\":9")
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate())
        assertEquals(2L, r.regulations.value!!.version)
        assertEquals(1L, r.effects.value!!.version) // an unreadable newer file leaves the bundled copy
        assertEquals(2L, repo().apply { load() }.regulations.value!!.version)
    }

    @Test fun teamListsFollowTheSameRules() = runTest {
        val r = repo().apply { load() }
        assertEquals(1L, r.teamLists.value!!.version)
        served["team-lists.json"] = teamListText(2).replace("[0,1,2,3,4,5,", "[0,0,2,3,4,5,")
        r.checkForUpdate()
        assertEquals(1L, r.teamLists.value!!.version) // a team with a Pokémon twice: the whole download is refused
        served["team-lists.json"] = teamListText(2)
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate(force = true))
        assertEquals(2L, repo().apply { load() }.teamLists.value!!.version)
    }

    /** The Codes tab and the alert ask for the codes alone, without the 6 h pause but not at every glance. */
    @Test fun codesAreRefreshedOnTheirOwn() = runTest {
        val r = repo().apply { load() }
        served["codes.json"] = codeText(2, "10M1NTRNR")
        fetched.clear()
        r.refreshCodes()
        assertEquals("10M1NTRNR", r.codes.value!!.codes.single().code)
        assertEquals(listOf("https://example.test/data/codes.json"), fetched.toList())
        r.refreshCodes()
        assertEquals(1, fetched.size)
        served["codes.json"] = "{broken"
        assertEquals("10M1NTRNR", repo().apply { load() }.also { it.refreshCodes() }.codes.value!!.codes.single().code)
    }

    @Test fun missingTeamListsOnTheServerAreNotAFailedCheck() = runTest {
        val r = repo().apply { load() }
        served["usage.json"] = bundledUsage
        served["tournaments.json"] = bundledTours
        served["team-lists.json"] = null
        assertEquals(UpdateResult.UP_TO_DATE, r.checkForUpdate(force = true))
        assertEquals(1L, r.teamLists.value!!.version)
        served["team-lists.json"] = "{broken"
        assertEquals(UpdateResult.FAILED, r.checkForUpdate(force = true)) // there but unreadable: that is a failure
        served["team-lists.json"] = null
        served["usage.json"] = null
        assertEquals(UpdateResult.FAILED, r.checkForUpdate(force = true)) // another file missing still fails
    }

    @Test fun unsafeLinksInADownloadAreDropped() = runTest {
        val r = repo().apply { load() }
        served["usage.json"] = usageText(usageFile(version = 2)).replace("https://www.smogon.com/stats/2026-11/", "intent://evil")
        r.checkForUpdate()
        assertEquals("", r.usage.value!!.sourceUrl)
    }

    @Test fun threatIdsUseRealUsageRanksElseTheSampleOrder() = runTest {
        val data = RealData.data
        val r = repo().apply { load() }
        assertEquals(samples.threatIds().take(TOP_THREATS), r.threatIds(true, data, samples))
        served["usage.json"] = usageText(usageFile(version = 2, doubles = format(mon("incineroar", 2, 0.2), mon("notamon", 1, 0.3), mon("garchomp", 3, 0.1))))
        r.checkForUpdate()
        assertEquals(listOf("incineroar", "garchomp"), r.threatIds(true, data, samples))
        assertEquals(samples.threatIds().take(TOP_THREATS), r.threatIds(false, data, samples)) // no Singles format: the sample order
    }

    @Test fun threatListsTakeTheTeamPagesChosenSize() = runTest {
        val data = RealData.data
        val r = repo().apply { load() }
        assertEquals(samples.threatIds().take(10), r.threatIds(true, data, samples, 10))
        val ids = data.speciesById.keys.sorted().take(60)
        served["usage.json"] = usageText(usageFile(version = 2, doubles = format(*ids.mapIndexed { i, id -> mon(id, i + 1, 0.5 - i * 0.001) }.toTypedArray())))
        r.checkForUpdate()
        assertEquals(ids.take(50), r.threatIds(true, data, samples, 50))
        assertEquals(ids.take(TOP_THREATS), r.threatIds(true, data, samples)) // other screens keep the top 20
        assertEquals(ids.take(30), r.topThreats(true, data, samples, 30).ids)
        assertEquals(ids.take(10), r.topThreats(true, data, samples, 10).ids)
        assertEquals(ids.take(TOP_THREATS), r.topThreats(true, data, samples).ids)
    }

    @Test fun anyRealPipelineFileBeatsTheBundledSampleFixtures() = runTest {
        // PT0's Sample fixtures (kept as test resources): version 0, so the pipeline's first file (version >= 1) replaces them.
        bundledUsage = File("src/test/resources/meta/sample_usage.json").readText()
        bundledTours = File("src/test/resources/meta/sample_tournaments.json").readText()
        val r = repo().apply { load() }
        assertEquals("Sample", r.usage.value!!.label)
        served["usage.json"] = usageText(usageFile(label = "Smogon", version = 1))
        served["tournaments.json"] = tourText(tournamentFile(label = "Limitless", version = 1))
        assertEquals(UpdateResult.UPDATED, r.checkForUpdate())
        assertEquals("Smogon", r.usage.value!!.label)
        assertEquals("Limitless", r.tournaments.value!!.label)
        assertEquals("Smogon", repo().apply { load() }.usage.value!!.label) // a restart keeps the real file over the fixture
    }

    @Test fun brainMetaTeamsAreLiveSampleThenTournament() = runTest {
        val r = repo().apply { load() }
        val flow = r.brainMetaTeams(samples)
        assertEquals(samples.metaTeams(), flow.first())
        served["tournaments.json"] = tourText(tournamentFile(version = 2))
        r.checkForUpdate()
        assertEquals(listOf("1st · Cup a"), flow.first().map { it.name })
    }

    // 0.20 speed item 3: each copy's version is read first, and only the copy that wins is parsed.

    @Test fun eachFileIsParsedOnceWhenTheBundledCopyWins() {
        dir.resolve("usage.json").writeText(usageText(usageFile(version = 1)))
        dir.resolve("tournaments.json").writeText(tourText(tournamentFile(version = 0)))
        val r = repo().apply { load() }
        assertEquals("Sample", r.usage.value!!.label)
        assertEquals("Sample", r.tournaments.value!!.label)
        assertEquals(listOf("usage.json", "tournaments.json", "regulations.json", "effects.json", "team-lists.json", "codes.json"), parsed)
    }

    @Test fun aNewerDownloadIsTheOnlyCopyParsed() {
        dir.resolve("usage.json").writeText(usageText(usageFile(version = 5)))
        val r = repo().apply { load() }
        assertEquals(5L, r.usage.value!!.version)
        assertEquals(1, parsed.count { it == "usage.json" })
    }

    @Test fun aNewerButBrokenDownloadFallsBackToTheBundledCopy() {
        // Claims version 9 but fails the checks (a usage share past 100%).
        dir.resolve("usage.json").writeText(usageText(usageFile(version = 9, doubles = format(mon("garchomp", 1, 1.5)))))
        dir.resolve("tournaments.json").writeText(tourText(tournamentFile(version = 7)).substringBefore("\"tournaments\""))
        val r = repo().apply { load() }
        assertEquals("Sample", r.usage.value!!.label)
        assertEquals("Sample", r.tournaments.value!!.label)
    }

    @Test fun anOlderDownloadStillServesWhenTheBundledCopyIsBroken() {
        bundledUsage = usageText(usageFile(label = "Sample", version = 3, doubles = format(mon("garchomp", 1, 1.5))))
        dir.resolve("usage.json").writeText(usageText(usageFile(version = 2)))
        assertEquals(2L, repo().apply { load() }.usage.value!!.version)
    }
}
