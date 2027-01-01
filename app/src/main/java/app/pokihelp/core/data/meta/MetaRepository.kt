package app.pokihelp.core.data.meta

import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.peekTopLevelLong
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.data.sample.SampleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** How many of the most used Pokémon a team is checked against. */
const val TOP_THREATS = 20

private const val CODES_INTERVAL_MS = 10 * 60_000L

/** One meta file for the data status page: [downloaded] true when the copy in use is the downloaded one, saved at [savedAt]; [bytes] is that copy's size. */
data class MetaFileOrigin(val name: String, val loaded: Boolean, val downloaded: Boolean, val savedAt: Long?, val bytes: Long? = null)

/** What a meta screen shows for one format: live ladder data when usable ([updated] "2026-12-22", the day the site built it), else the Smogon file's format. */
data class ShownUsage(val format: UsageFormat?, val live: Boolean, val updated: String?)

/** The files beside champions.json (spec 5.2; regulations and effects from Release K, team lists from 0.14.0): DataRepository's bundled / downloaded / atomic-replace pattern. */
class MetaRepository(
    private val bundled: (String) -> String,   // file name -> text, from assets/meta/
    private val dir: File,
    private val fetcher: Fetcher,
    private val baseUrl: String,               // DATA_URL without "/champions.json"
    private val now: () -> Long = System::currentTimeMillis,
    private val live: BattleDataSource? = null, // Pokémon Champions Battle Data; null = the Smogon file only
    private val snapshots: RankSnapshots? = null, // the phone's own daily live ranks, for live movers; null = Smogon movers only
    private val onLiveRefreshed: () -> Unit = {}, // after a refresh that holds live data: the home-screen widget redraws
    private val onParse: (String) -> Unit = {}, // called with the file name before each full parse; tests count them
) {
    /** One meta file: how to parse it, when it is usable, and its version. */
    private inner class Slot<T : Any>(val name: String, val parse: (String) -> T, val problems: (T) -> List<String>, val optional: Boolean = false, val version: (T) -> Long) {
        val state = MutableStateFlow<T?>(null)
        val file = File(dir, name)
        val tmp = File(dir, "$name.tmp")
        fun valid(text: String): T? = runCatching { onParse(name); parse(text) }.getOrNull()?.takeIf { problems(it).isEmpty() }

        /**
         * The rule: a valid download wins over the bundled copy only with a higher version, and a broken bundled copy loses to any
         * valid download. Both versions are read first (a quick pass, no parse), so usually only the winner is parsed.
         */
        fun load() {
            val bundledText = runCatching { bundled(name) }.getOrNull()
            val downloadedText = runCatching { if (file.exists()) file.readText() else null }.getOrNull()
            val b by lazy { bundledText?.let(::valid) }
            val d by lazy { downloadedText?.let(::valid) }
            val bv = bundledText?.let { peekTopLevelLong(it, "version") }
            val dv = downloadedText?.let { peekTopLevelLong(it, "version") }
            fun either(): T? {
                val down = d
                val bund = b
                return if (down != null && (bund == null || version(down) > version(bund))) down else bund
            }
            state.value = when {
                downloadedText == null -> b
                bundledText == null -> d
                bv == null || dv == null -> either() // a version the quick read cannot find never decides
                dv <= bv -> b ?: d
                else -> d?.takeIf { version(it) > bv } ?: either()
            }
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

        /** The built-in copy's size, read once, when the data status page asks. */
        private val bundledBytes: Long? by lazy { runCatching { bundled(name).toByteArray().size.toLong() }.getOrNull() }

        /** Where the copy in use came from: the downloaded file (with when it was saved) or the copy built into the app. Never throws. */
        fun origin(): MetaFileOrigin {
            val current = state.value?.let(version)
            val downloaded = runCatching { file.takeIf { it.exists() }?.let { f -> peekTopLevelLong(f.readText(), "version") } }.getOrNull()
            val inUse = current != null && downloaded != null && downloaded == current
            return MetaFileOrigin(
                name, loaded = current != null, downloaded = inUse, savedAt = if (inUse) runCatching { file.lastModified() }.getOrNull()?.takeIf { it > 0 } else null,
                bytes = if (inUse) runCatching { file.length() }.getOrNull() else bundledBytes,
            )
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
    private val codeSlot = Slot("codes.json", ::parseCodeFile, ::codeProblems, optional = true) { it.version }
    private val slots = listOf(usageSlot, tournamentSlot, regulationSlot, effectSlot, teamListSlot, codeSlot)
    private val lastCheckFile = File(dir, "last_check.txt")
    private val checkLock = Mutex() // launch check and the Meta tab's Check now must not interleave file writes (held for writes only)

    val usage: StateFlow<UsageFile?> = usageSlot.state.asStateFlow()
    /** The monthly Smogon file's stamp (generatedAt), for the "new meta" greeting on Home. Not display data: shown usage comes from [shownUsage]. */
    val usageStamp: Flow<String?> = usage.map { it?.generatedAt }
    val tournaments: StateFlow<TournamentFile?> = tournamentSlot.state.asStateFlow()
    val regulations: StateFlow<RegulationFile?> = regulationSlot.state.asStateFlow()
    val effects: StateFlow<EffectFile?> = effectSlot.state.asStateFlow()
    /** Team lists from recent online tournaments, for the picker's Most used and Win rate (core/domain/TeamListStats.kt). */
    val teamLists: StateFlow<TeamListFile?> = teamListSlot.state.asStateFlow()

    /** Mystery Gift codes, for the Dex's Codes tab and the alert. */
    val codes: StateFlow<CodeFile?> = codeSlot.state.asStateFlow()
    @Volatile private var codesAskedAt = 0L

    /** The codes file alone (1 KB), at most every ten minutes: a code can be short-lived, so it does not wait for the 6 h check. Never throws. */
    suspend fun refreshCodes() = withContext(Dispatchers.IO) {
        if (now() - codesAskedAt in 0 until CODES_INTERVAL_MS) return@withContext
        if (codes.value == null) codeSlot.load()
        if (codeSlot.check().let { it != null && it != UpdateResult.FAILED }) codesAskedAt = now()
    }

    private val _loaded = MutableStateFlow(false)
    /** True once [load] has read the files, so a still-null [usage] then means there is none (Home's new-data check). */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _metaSource = MutableStateFlow(SampleMetaSource)
    val metaSource: StateFlow<MetaSourceInfo> = _metaSource.asStateFlow()

    /** Newest valid copy of each file (downloaded beats bundled only with a higher version). Never throws. */
    fun load() {
        slots.forEach { it.load() }
        _metaSource.value = brainMetaTeams(tournaments.value, null).second
        _loaded.value = true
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

    private val liveRankings = mapOf(true to MutableStateFlow<LiveRankings?>(null), false to MutableStateFlow<LiveRankings?>(null))

    /**
     * Live ladder data for [doubles] when usable, else the Smogon file's format; the source line reads [ShownUsage.live] and
     * [ShownUsage.updated]. Ranks for showing, sets or not: the Meta usage list, Home's Meta now and the Pokémon page's Usage
     * tab. Every feature that needs sets (Calc, Drills, TeamSheet, set inference, MetaSpeed, itemUsers, threats) reads
     * [bestUsage], which is live only once the sets it needs are held.
     */
    fun shownUsage(doubles: Boolean): Flow<ShownUsage> = combine(usage, liveRankings.getValue(doubles)) { f, all ->
        val l = all?.takeIf { it.usableAt(now()) } // held data can pass 7 days inside one long-lived process
        if (l != null) ShownUsage(l.format, live = true, updated = l.updated) else ShownUsage(if (doubles) f?.doubles else f?.singles, live = false, updated = null)
    }

    /**
     * The Smogon file's format for the app toggle, whatever live data says. Features read [bestUsage]; this is for the few
     * places that must name the monthly file itself. Null when the file has none.
     */
    fun usageFor(doubles: Boolean): Flow<UsageFormat?> = usage.map { f -> if (doubles) f?.doubles else f?.singles }

    /**
     * Live rankings for one format (BattleDataSource's cache and load limits apply); null live data shows the Smogon file again.
     * Sets already merged by [liveDetails] stay. Never throws (but cancellation). True when live data is shown afterwards.
     */
    suspend fun refreshLive(doubles: Boolean, force: Boolean = false): Boolean {
        val source = live ?: return false
        val before = withContext(Dispatchers.IO) { source.cachedLiveRankings(doubles) }?.builtAt
        val fresh = withContext(Dispatchers.IO) { source.liveRankings(doubles, force) }
        fresh?.let { snapshots?.record(doubles, it) } // today's ranks, kept on the phone for the movers
        liveRankings.getValue(doubles).update { old ->
            val sets = old?.format?.pokemon.orEmpty().associateBy { it.id }
            fresh?.let { l -> l.copy(format = l.format.copy(pokemon = l.format.pokemon.map { m -> sets[m.id]?.copy(rank = m.rank) ?: m })) }
        }
        if (fresh != null && fresh.builtAt != before) runCatching { onLiveRefreshed() } // a real refresh, not a cache hit
        return fresh != null
    }

    /**
     * Fetches [ids]' sets into the live format: only when a screen needs them (cached a day, at most 4 requests at once). The
     * Pokémon page's Usage tab and the team page's threat list ask. [fetch] false takes only what is cached, with no request.
     */
    suspend fun liveDetails(doubles: Boolean, ids: Collection<String>, fetch: Boolean = true) {
        val source = live ?: return
        val got = withContext(Dispatchers.IO) { coroutineScope { ids.distinct().map { async { source.details(doubles, it, fetch) } }.awaitAll() } }
            .filterNotNull().associateBy { it.id }
        if (got.isEmpty()) return
        liveRankings.getValue(doubles).update { l -> l?.copy(format = l.format.copy(pokemon = l.format.pokemon.map { m -> got[m.id]?.copy(rank = m.rank) ?: m })) }
    }

    /** The ladder cached on disk for [doubles] while usable; never a request (the widget draws from it). */
    suspend fun cachedLive(doubles: Boolean): LiveRankings? =
        withContext(Dispatchers.IO) { live?.cachedLiveRankings(doubles) }?.takeIf { it.usableAt(now()) }

    /** Live rankings for [doubles] while still fit to show (built under 7 days ago), with the sets merged so far; null otherwise. */
    fun liveNow(doubles: Boolean): LiveRankings? = liveRankings.getValue(doubles).value?.takeIf { it.usableAt(now()) }

    /**
     * Live movers for [doubles]: rank changes since the newest of the phone's own snapshots at least 7 days old, while live ranks are shown;
     * null until a snapshot 7 days old exists, so the movers stay on Smogon. Reads local files only, never a request.
     */
    suspend fun liveMovers(doubles: Boolean): LiveMovers? {
        val l = liveNow(doubles) ?: return null
        return app.pokihelp.core.data.meta.liveMovers(l, snapshots?.all(doubles) ?: return null)
    }

    /** The phone's own daily rank snapshots for [doubles], oldest first (local files only); empty when none are kept. */
    suspend fun rankSnapshots(doubles: Boolean): List<RankSnapshot> = snapshots?.all(doubles).orEmpty()

    /** The data status page: where each meta file in use came from, and when the last check reached the server. Files only. */
    suspend fun fileOrigins(): List<MetaFileOrigin> = withContext(Dispatchers.IO) { slots.map { it.origin() } }

    /** When a check of the meta files last reached the server (epoch ms); null before the first. Files only. */
    suspend fun lastFileCheck(): Long? = withContext(Dispatchers.IO) {
        runCatching { lastCheckFile.takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() }.getOrNull()
    }

    /** What the live cache holds for [doubles] (null with no live source). Files only, never a request. */
    suspend fun liveCacheInfo(doubles: Boolean): LiveCacheInfo? = live?.cacheInfo(doubles)

    /** When the live data's back-off ends, or null when requests may go out. Files only. */
    suspend fun liveBackoffUntil(): Long? = live?.backoffUntil()

    /** Emits when live rankings or their sets change, in either format: threat lists read [topThreats] again. */
    val liveChanges: Flow<Any?> = combine(liveRankings.getValue(true), liveRankings.getValue(false)) { d, s -> d to s }

    /**
     * The usage maths should read for [doubles], for any consumer: live ranks with their most common sets once the top [n]
     * all have sets ([liveUsage]), else the Smogon file's format under its label. Never a request: a screen that needs live sets
     * calls [loadLiveSets] when it opens (or [cachedBestUsage] where it must not fetch), then reads this again on [liveChanges].
     */
    fun bestUsage(doubles: Boolean, data: GameData, n: Int = TOP_THREATS): BestUsage {
        val file = usage.value
        val format = if (doubles) file?.doubles else file?.singles
        return liveUsage(liveNow(doubles), format, data, n) ?: file.asBest(doubles)
    }

    /**
     * The usage the speed tiers read ([liveSpeedUsage]): live as soon as the ladder's ranks are shown, a Pokémon whose sets are not
     * held yet on its typical spread; the Smogon file only without live ranks. Never a request.
     */
    fun speedUsage(doubles: Boolean, data: GameData, n: Int): BestUsage {
        val file = usage.value
        val smogon = file.asBest(doubles)
        return liveSpeedUsage(liveNow(doubles), smogon.format, data, n)?.copy(fallback = smogon.takeIf { it.format != null && it.label != SAMPLE_LABEL })
            ?: smogon
    }

    /** [speedUsage] for both formats, read again whenever the usage file, live ranks or live sets change (as [bestUsageFlow]). */
    fun speedUsageFlow(data: GameData, n: Int): Flow<BestUsagePair> =
        combine(usage, liveChanges) { _, _ -> BestUsagePair(speedUsage(true, data, n), speedUsage(false, data, n)) }.distinctUntilChanged().flowOn(Dispatchers.Default)

    /** [bestUsage] for both formats. */
    fun bestUsagePair(data: GameData, n: Int = TOP_THREATS): BestUsagePair = BestUsagePair(bestUsage(true, data, n), bestUsage(false, data, n))

    /**
     * [bestUsagePair], read again whenever the usage file, live ranks or live sets change. Never a request: a screen that wants
     * live sets also calls [loadLiveSets] when it opens. Worked out off the main thread (it pairs a spread for every live
     * species). Live data ageing past 7 days is noticed at the next change, not on the hour.
     */
    fun bestUsageFlow(data: GameData, n: Int = TOP_THREATS): Flow<BestUsagePair> =
        combine(usage, liveChanges) { _, _ -> bestUsagePair(data, n) }.distinctUntilChanged().flowOn(Dispatchers.Default)

    /** The live top [n] whose sets are not held yet; empty when live ranks are not shown. */
    private fun setsMissing(doubles: Boolean, data: GameData, n: Int): List<String> {
        val f = liveNow(doubles)?.format ?: return emptyList()
        val byId = f.pokemon.associateBy { it.id }
        return liveThreatIds(f, data, n).filter { byId[it]?.let(::hasSets) != true }
    }

    /**
     * Asks for the sets of the live top [n] that have none yet, when live ranks are shown. A screen calls this when the user
     * opens it, never in the background; BattleDataSource's daily cache, 4-at-once limit and back-off decide whether each
     * request goes out, and sets already held are not asked for again in this process. True when live ranks were shown, so
     * the ask could be made; false means nothing was asked, and a later call (once ranks arrive) should try again.
     */
    suspend fun loadLiveSets(doubles: Boolean, data: GameData, n: Int = TOP_THREATS): Boolean {
        if (liveNow(doubles) == null) return false
        setsMissing(doubles, data, n).takeIf { it.isNotEmpty() }?.let { liveDetails(doubles, it) }
        return true
    }

    /**
     * Asks for [ids]' sets when live ranks are shown and they have none yet: a screen that judges particular Pokémon (a team sheet's
     * teams, the counter finder's threat) calls this when the user opens it. The same limits as [loadLiveSets] apply.
     */
    suspend fun loadLiveSetsOf(doubles: Boolean, ids: Collection<String>) {
        val f = liveNow(doubles)?.format ?: return
        val byId = f.pokemon.associateBy { it.id }
        ids.filter { id -> byId[id]?.let { !hasSets(it) } == true }.takeIf { it.isNotEmpty() }?.let { liveDetails(doubles, it) }
    }

    /** [bestUsage] after taking live sets from the cache alone: never a request (Home's grade at app start). */
    suspend fun cachedBestUsage(doubles: Boolean, data: GameData, n: Int = TOP_THREATS): BestUsage {
        setsMissing(doubles, data, n).takeIf { it.isNotEmpty() }?.let { liveDetails(doubles, it, fetch = false) }
        return bestUsage(doubles, data, n)
    }

    /**
     * The threat list, on [bestUsage]: the live ladder's top [n] when live (all [n] with sets), else the Smogon list as [threatIds]
     * gives it, under the Smogon file's label (null for the sample file). Never a request. The team page passes its chosen size.
     */
    fun topThreats(doubles: Boolean, data: GameData, samples: SampleRepository, n: Int = TOP_THREATS): TopThreats =
        threatsOf(bestUsage(doubles, data, n), doubles, data, samples, n)

    /** For Home's grade: the live threat list from sets already cached, with no request; null when it is not live. */
    suspend fun cachedLiveThreats(doubles: Boolean, data: GameData, n: Int = TOP_THREATS): TopThreats? =
        cachedBestUsage(doubles, data, n).takeIf { it.live }?.let { threatsOf(it, doubles, data, null, n) }

    private fun threatsOf(best: BestUsage, doubles: Boolean, data: GameData, samples: SampleRepository?, n: Int): TopThreats = when {
        best.live -> TopThreats(liveThreatIds(best.format!!, data, n), best.format, best.label, best.updated)
        else -> TopThreats(samples?.let { threatIds(doubles, data, it, n) }.orEmpty(), best.format, best.label.takeIf { it != SAMPLE_LABEL && best.format != null })
    }

    /** The Smogon threat list ([topThreats] without live data): usage ids by rank (the first [n], ids in [data]) when the usage file is not "Sample"; else the brain's sample order. */
    fun threatIds(doubles: Boolean, data: GameData, samples: SampleRepository, n: Int = TOP_THREATS): List<String> {
        val f = usage.value?.takeIf { it.label != SAMPLE_LABEL }
        val format = if (doubles) f?.doubles else f?.singles
        if (format != null) {
            return liveThreatIds(format, data, n)
        }
        return runCatching { samples.threatIds().take(n) }.getOrDefault(emptyList()) // a broken sample file only hides the threats
    }

    /**
     * The brain's top [n] threats for one format (the user's Top N), read again when the usage file, live ranks or the tournament file
     * change. Reads [bestUsage] for the same [n] as [topThreats], so the brain and the Threats tab agree on the source. Never a request.
     */
    fun brainThreats(data: GameData, doubles: Boolean, samples: SampleRepository, n: Int = TOP_THREATS): Flow<BrainThreats> {
        val sample = runCatching { samples.metaSample() }.getOrNull() // a broken sample file only hides the sample teams
        return combine(usage, liveChanges, tournaments) { _, _, file -> brainThreats(doubles, bestUsage(doubles, data, n), file, sample, data, liveNow(doubles)?.format, n) }
            .distinctUntilChanged().flowOn(Dispatchers.Default)
    }

    /** The sets of the top [n] as they are now, from the same source as [brainThreats]. Never a request: [loadLiveSets] asks for them. */
    fun topFoeSets(data: GameData, doubles: Boolean, samples: SampleRepository, n: Int): List<TeamSlot> =
        brainThreats(doubles, bestUsage(doubles, data, n), tournaments.value, runCatching { samples.metaSample() }.getOrNull(), data, liveNow(doubles)?.format, n).slots

    /**
     * The most used usable set of each of [ids] (team species) that has one, for foes outside the top list: the live ladder's when its
     * set is held, else the Smogon file's (never the sample file's). A species with neither, or with no damaging move, is left out.
     * Never a request.
     */
    fun foeSets(data: GameData, doubles: Boolean, ids: Collection<String>): List<TeamSlot> {
        val smogon = usage.value.asBest(doubles).takeIf { it.label != SAMPLE_LABEL }?.format
        val formats = listOfNotNull(liveSpeedUsage(liveNow(doubles), smogon, data, 1)?.format, smogon)
        return ids.mapNotNull { id ->
            formats.firstNotNullOfOrNull { f ->
                previewGroup(f, id).sortedBy { it.rank }.firstNotNullOfOrNull { m ->
                    topSet(m, data)?.takeIf { s -> s.moves.any { mv -> mv != null && (data.movesById[mv]?.power ?: 0) > 0 } }
                }
            }
        }
    }

    /** Brain meta teams and their label, live (Section 5.4). */
    fun brainMetaTeams(samples: SampleRepository): Flow<List<MetaTeam>> = flow {
        val sample = runCatching { samples.metaSample() }.getOrNull() // read once per collector; a broken file means no sample teams
        emitAll(tournaments.map { brainMetaTeams(it, sample).first })
    }
}

/**
 * Calls [refresh] with the selected format each time the app comes on screen ([open] turns true) and when the format
 * changes while it is open. BattleDataSource's daily cache and back-off decide whether a request goes out.
 */
suspend fun refreshOnForeground(open: Flow<Boolean>, doubles: Flow<Boolean>, refresh: suspend (Boolean) -> Unit) {
    combine(open, doubles) { o, d -> if (o) d else null }.collect { d -> if (d != null) refresh(d) }
}
