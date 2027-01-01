package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.meta.BattleDataSource
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.brainMetaTeams
import app.pokihelp.core.data.meta.brainThreats
import app.pokihelp.core.data.meta.liveUsage
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.battle.topTournamentTeams
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.nio.file.Files
import java.time.Instant

/**
 * Local only: the sample file is not in the repo (their terms allow a cache, not a dump), so tests read it only when [present].
 *
 * A brain on a small frozen sample of the live ladder (28 Dec 2026, see battledata/README.md), read through the app's own
 * [BattleDataSource] and built as BrainHub builds it: the live top 20 with their sets, the bundled Smogon file for every other species,
 * the bundled tournament teams. [MetaBrainFixture] reads the Smogon file as live, so a team only the real ladder brings out is missed there.
 */
object LiveBrainFixture {
    private val recorded = File("src/test/resources/battledata/live-doubles-top20.json")
    val present: Boolean get() = recorded.exists()

    private val sample by lazy { SampleRepository { File("src/main/assets/sample/$it").readText() } }

    private val live: LiveRankings by lazy {
        val root = GameJson.parseToJsonElement(recorded.readText()).jsonObject
        val battles = root.getValue("battles").jsonObject
        val files = Fetcher { url -> (if ("/rankings" in url) root["rankings"] else battles[url.substringAfterLast('/')])?.toString() }
        val store = Files.createTempDirectory("live").toFile()
        try {
            runBlocking {
                val source = BattleDataSource(files, store, { Instant.parse("2026-12-28T05:00:00Z").toEpochMilli() }, { data })
                val ranks = source.liveRankings(true)!!
                val sets = battles.keys.associateWith { source.details(true, it) }
                ranks.copy(format = ranks.format.copy(pokemon = ranks.format.pokemon.map { m -> sets[m.id]?.copy(rank = m.rank) ?: m }))
            }
        } finally {
            store.deleteRecursively()
        }
    }

    /** A new brain with cold caches unless [cache] is given; Top 20, the sample's size. */
    fun newBrain(cache: DuelCache = DuelCache()): DefaultTeamBrain {
        val file = MetaBrainFixture.usageFile
        val best = liveUsage(live, file.doubles, data, SCORED_THREATS)!!
        val threats = brainThreats(true, best, MetaBrainFixture.tournaments, sample.metaSample(), data, live.format, SCORED_THREATS)
        val meta = brainMetaTeams(MetaBrainFixture.tournaments, sample.metaSample()).first
        return DefaultTeamBrain(BrainContext(data, true, emptyList(), meta, threats, SlotUsageLookup(UsageInputs(file, live, null), true, data), SCORED_THREATS, library = topTournamentTeams(MetaBrainFixture.tournaments, data).map { it.team }, played = playedSlots(MetaBrainFixture.tournaments)), cache)
    }
}
