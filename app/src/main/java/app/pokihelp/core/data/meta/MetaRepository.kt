package app.pokihelp.core.data.meta

import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.data.sample.SampleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** How many of the most used Pokémon a team is checked against. */
const val TOP_THREATS = 20

/** The files beside champions.json (spec 5.2; regulations and effects from Release K, team lists from 0.14.0): DataRepository's bundled / downloaded / atomic-replace pattern. */
class MetaRepository(
    private val bundled: (String) -> String,   // file name -> text, from assets/meta/
    private val dir: File,
    private val fetcher: Fetcher,
    private val baseUrl: String,               // DATA_URL without "/champions.json"
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** One meta file: how to parse it, when it is usable, and its version. */
    private inner class Slot<T : Any>(val name: String, val parse: (String) -> T, val problems: (T) -> List<String>, val optional: Boolean = false, val version: (T) -> Long) {
        val state = MutableStateFlow<T?>(null)
        val file = File(dir, name)
        val tmp = File(dir, "$name.tmp")
        fun valid(text: String): T? = runCatching { parse(text) }.getOrNull()?.takeIf { problems(it).isEmpty() }

        fun load() {
            val b = runCatching { valid(bundled(name)) }.getOrNull()
            val d = runCatching { if (file.exists()) valid(file.readText()) else null }.getOrNull()
            state.value = if (d != null && (b == null || version(d) > version(b))) d else b
        }

        /**
         * UPDATED, UP_TO_DATE or FAILED for this file alone; never throws (but cancellation). The download runs outside
         * [checkLock], so a slow body never blocks the other file or a second check; only the compare-and-write is locked.
         * Null: an [optional] file that did not arrive, which says nothing about the check.
         */
        suspend fun check(): UpdateResult? = try {
            val text = fetcher.fetch("$baseUrl/$name")
            val fresh = text?.let(::valid)
            if (text == null && optional) null else if (text == null || fresh == null) UpdateResult.FAILED else checkLock.withLock { write(text, fresh) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            UpdateResult.FAILED
        }

        private fun write(text: String, fresh: T): UpdateResult {
            val current = state.value
            if (current != null && version(fresh) <= version(current)) return UpdateResult.UP_TO_DATE
            // Temp file then atomic replace, so a partial file is never loaded.
            dir.mkdirs()
            tmp.writeText(text)
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            state.value = fresh
            return UpdateResult.UPDATED
        }
    }

    private val usageSlot = Slot("usage.json", ::parseUsageFile, ::usageProblems) { it.version }
    private val tournamentSlot = Slot("tournaments.json", ::parseTournamentFile, ::tournamentProblems) { it.version }
    private val regulationSlot = Slot("regulations.json", ::parseRegulationFile, ::regulationProblems) { it.version }
    private val effectSlot = Slot("effects.json", ::parseEffectFile, ::effectProblems) { it.version }
    private val teamListSlot = Slot("team-lists.json", ::parseTeamListFile, ::teamListProblems, optional = true) { it.version }
    private val slots = listOf(usageSlot, tournamentSlot, regulationSlot, effectSlot, teamListSlot)
    private val lastCheckFile = File(dir, "last_check.txt")
    private val checkLock = Mutex() // launch check and the Meta tab's Check now must not interleave file writes (held for writes only)

    val usage: StateFlow<UsageFile?> = usageSlot.state.asStateFlow()
    val tournaments: StateFlow<TournamentFile?> = tournamentSlot.state.asStateFlow()
    val regulations: StateFlow<RegulationFile?> = regulationSlot.state.asStateFlow()
    val effects: StateFlow<EffectFile?> = effectSlot.state.asStateFlow()
    /** Team lists from recent online tournaments, for the picker's Most used and Win rate (core/domain/TeamListStats.kt). */
    val teamLists: StateFlow<TeamListFile?> = teamListSlot.state.asStateFlow()

    private val _metaSource = MutableStateFlow(SampleMetaSource)
    val metaSource: StateFlow<MetaSourceInfo> = _metaSource.asStateFlow()

    /** Newest valid copy of each file (downloaded beats bundled only with a higher version). Never throws. */
    fun load() {
        slots.forEach { it.load() }
        _metaSource.value = brainMetaTeams(tournaments.value, null).second
    }

    /**
     * Every file, DataRepository rules: 6 h interval unless [force], temp file + atomic move, FAILED leaves data alone. The
     * files are checked independently, and the interval only starts once a check reached the server, so an offline start
     * retries next time.
     */
    suspend fun checkForUpdate(force: Boolean = false): UpdateResult = withContext(Dispatchers.IO) {
        val last = runCatching { lastCheckFile.takeIf { it.exists() }?.readText()?.toLongOrNull() }.getOrNull() ?: 0L
        if (!force && now() - last in 0 until DataRepository.CHECK_INTERVAL_MS) return@withContext UpdateResult.SKIPPED_RECENT
        if (usage.value == null && tournaments.value == null) load()
        val results = slots.mapNotNull { it.check() }
        _metaSource.value = brainMetaTeams(tournaments.value, null).second
        if (results.any { it != UpdateResult.FAILED }) runCatching { dir.mkdirs(); lastCheckFile.writeText(now().toString()) }
        when {
            UpdateResult.UPDATED in results -> UpdateResult.UPDATED
            UpdateResult.FAILED in results -> UpdateResult.FAILED
            else -> UpdateResult.UP_TO_DATE
        }
    }

    /** The format for the app toggle; null when the file has none. */
    fun usageFor(doubles: Boolean): Flow<UsageFormat?> = usage.map { f -> if (doubles) f?.doubles else f?.singles }

    /** The team page's top foes: usage ids by rank (the first [TOP_THREATS], ids in [data]) when the usage file is not "Sample"; else the brain's sample order. */
    fun threatIds(doubles: Boolean, data: GameData, samples: SampleRepository): List<String> {
        val f = usage.value?.takeIf { it.label != SAMPLE_LABEL }
        val format = if (doubles) f?.doubles else f?.singles
        if (format != null) {
            return format.pokemon.sortedWith(compareBy({ it.rank }, { it.id })).map { it.id }.filter { it in data.speciesById }.distinct().take(TOP_THREATS)
        }
        return runCatching { samples.threatIds().take(TOP_THREATS) }.getOrDefault(emptyList()) // a broken sample file only hides the threats
    }

    /** Brain meta teams and their label, live (Section 5.4). */
    fun brainMetaTeams(samples: SampleRepository): Flow<List<MetaTeam>> = flow {
        val sample = runCatching { samples.metaSample() }.getOrNull() // read once per collector; a broken file means no sample teams
        emitAll(tournaments.map { brainMetaTeams(it, sample).first })
    }
}
