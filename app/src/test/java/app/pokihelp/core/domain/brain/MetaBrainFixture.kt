package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.brainMetaTeams
import app.pokihelp.core.data.meta.brainThreats
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.battle.topTournamentTeams
import java.io.File

/**
 * A brain built the way the app builds it with live usage and the tournament library: the bundled usage file stands in for the live
 * ranks and sets (threats, swap pool, teammates), and a frozen Reg M-D tournament file gives the top teams. One brain per JVM.
 */
object MetaBrainFixture {
    val usageFile by lazy { parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()) }
    /** A frozen copy: the shipped file is refreshed every week, and tests that name its numbers must not change with it (MetaAssetsTest checks the shipped one). */
    val tournaments: TournamentFile by lazy { parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText()) }
    private val sample by lazy { SampleRepository { File("src/main/assets/sample/$it").readText() } }

    /** One duel cache for every fixture brain, as the app's BrainHub shares one across Top N changes. */
    val duels = DuelCache()

    /** A brain at Top [topN] (the user's setting); the threats are the bundled file's top [topN], read as live. */
    fun newBrain(owned: List<app.pokihelp.core.data.OwnedEntry> = emptyList(), topN: Int = SCORED_THREATS, cache: DuelCache = duels): DefaultTeamBrain {
        val best = BestUsage(usageFile.doubles, BATTLE_DATA_NAME, "2026-12-22")
        val threats = brainThreats(true, best, tournaments, sample.metaSample(), data, usageFile.doubles, topN)
        val usage = UsageInputs(usageFile, null, null)
        val meta = brainMetaTeams(tournaments, sample.metaSample()).first
        return DefaultTeamBrain(BrainContext(data, true, owned, meta, threats, SlotUsageLookup(usage, true, data), topN, library = topTournamentTeams(tournaments, data).map { it.team }, played = playedSlots(tournaments)), cache)
    }

    val brain: DefaultTeamBrain by lazy { newBrain() }

    private val byN = java.util.concurrent.ConcurrentHashMap<Int, DefaultTeamBrain>()

    /** The shared brain at Top [n] (Top 20 is [brain]). */
    fun brainAt(n: Int): DefaultTeamBrain = if (n == SCORED_THREATS) brain else byN.getOrPut(n) { newBrain(topN = n) }

    /** The usual set (most used moves, item, ability, spread) for each species id, from the bundled usage file; null when it has no row. */
    val usualSets: Map<String, TeamSlot> by lazy {
        threatSets(usageFile.doubles!!, data, 200).distinctBy { it.slot.speciesId }.associate { (it.slot.speciesId!!) to it.slot }
    }

    /** [ids] with their usual sets; a second holder of an item or a second Mega Stone loses its item. */
    fun usualTeam(vararg ids: String): List<TeamSlot> {
        val held = HashSet<String>()
        var mega = false
        return ids.map { id ->
            val s = usualSets[id] ?: BrainFixtures.mon(id)
            val stone = s.item != null && data.speciesById.values.any { it.megaItem == s.item }
            val keep = s.item != null && s.item !in held && !(stone && mega)
            if (keep) { held += s.item!!; if (stone) mega = true }
            if (keep) s else s.copy(item = null)
        }
    }
}
