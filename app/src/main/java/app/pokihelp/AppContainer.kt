package app.pokihelp

import app.pokihelp.feature.ranked.linkVersions
import android.util.Log
import app.pokihelp.core.data.update.DownloadNotice
import kotlinx.coroutines.CoroutineExceptionHandler
import android.content.Context
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.blocksDataStore
import app.pokihelp.core.data.CollectionStore
import app.pokihelp.core.data.DataRepository
import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.NoTeamHistory
import app.pokihelp.core.data.StoreFile
import app.pokihelp.core.data.TeamEditBus
import app.pokihelp.core.data.collectionDataStore
import app.pokihelp.core.data.meta.BattleDataSource
import app.pokihelp.core.data.meta.RankSnapshots
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.meta.refreshOnForeground
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.matchesDataStore
import app.pokihelp.core.domain.brain.BrainHub
import app.pokihelp.core.domain.builder.BuilderHub
import app.pokihelp.core.domain.brain.UsageInputs
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.brainui.BestSixSearch
import app.pokihelp.feature.teams.brainui.BestSixSession
import app.pokihelp.feature.teams.brainui.GuidedDrafts
import app.pokihelp.feature.teams.brainui.decodeDraft
import app.pokihelp.feature.teams.brainui.encodeDraft
import app.pokihelp.feature.teams.brainui.teamSpeciesOf
import app.pokihelp.feature.teams.brainui.topUsageIds
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.OkHttpFetcher
import app.pokihelp.feature.tracker.TrackerStore
import app.pokihelp.feature.tracker.trackerDataStore
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.TeamSaver
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.data.settingsDataStore
import app.pokihelp.core.data.alertsDataStore
import app.pokihelp.core.data.sprites.AndroidNetworkCheck
import app.pokihelp.core.data.sprites.OkHttpSpriteFetcher
import app.pokihelp.core.data.sprites.SpriteDownloader
import app.pokihelp.core.data.sprites.SpriteStore
import app.pokihelp.core.data.teamsDataStore
import app.pokihelp.core.data.update.AppUpdateChecker
import app.pokihelp.core.notify.NotifyJobs
import app.pokihelp.core.notify.NotifyKind
import app.pokihelp.core.notify.NotifyStateStore
import app.pokihelp.core.notify.Notifier
import app.pokihelp.core.notify.without
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.feature.drills.DrillScoreStore
import app.pokihelp.feature.drills.drillsDataStore
import app.pokihelp.feature.ranked.SeasonStore
import app.pokihelp.feature.ranked.seasonsDataStore
import app.pokihelp.feature.teams.BackupStores
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import app.pokihelp.core.data.update.AndroidApkPlatform
import app.pokihelp.core.data.update.ApkUpdater
import app.pokihelp.core.data.update.updateTestBase
import okhttp3.OkHttpClient
import app.pokihelp.core.data.sprites.PictureNotice
import app.pokihelp.feature.backup.BackupFlow
import app.pokihelp.feature.backup.BackupService
import app.pokihelp.feature.backup.DamageCheck
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import app.pokihelp.core.crash.CrashLogStore
import app.pokihelp.core.crash.LastCrashLog
import app.pokihelp.core.crash.crashDir
import app.pokihelp.core.data.damagedDir
import app.pokihelp.feature.backup.DamagedFiles
import app.pokihelp.feature.backup.DamagedPart
import androidx.datastore.preferences.preferencesDataStoreFile

/** The longest start-up housekeeping (alarms, the alert job) waits for the first frame before it runs anyway. */
const val HOUSEKEEPING_WAIT_MS = 5_000L

/** Manual dependency wiring for the whole app. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppContainer(context: Context) {
    private val appContext = context.applicationContext ?: context

    /** Whether a Meta now widget is placed (it needs the periodic job too): any widget id for its receiver. */
    @Volatile var widgetPlaced: () -> Boolean = { app.pokihelp.widget.WidgetRefresh.placed(appContext) }

    /** What the alert job remembers (no-backup storage). */
    val notifyState = NotifyStateStore(File(appContext.noBackupFilesDir, "notify"))

    /** A switch turned on starts from a silent baseline: forget what this kind remembered from the last time it was on. */
    suspend fun resetAlertState(kind: NotifyKind) {
        runCatching { notifyState.write(notifyState.read().without(kind)) }
    }

    /**
     * Schedules or cancels the periodic alert job to match the switches and the widget. Switches that are on while notifications
     * are not allowed count as off: nothing could be posted. Never throws.
     */
    suspend fun syncNotifyJobs() {
        runCatching { NotifyJobs.sync(appContext, (preferences.anyNotifyOn() && Notifier.canNotify(appContext)) || widgetPlaced()) }
    }

    // Built on first use, not at app start: an OkHttpClient sets up TLS, which the first frame never needs. Fetchers made
    // with [lazyFetcher] build theirs at their first request, so nothing here creates a client while the app starts.
    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private fun lazyFetcher(make: () -> Fetcher): Fetcher {
        val fetcher by lazy(make)
        return Fetcher { url -> fetcher.fetch(url) }
    }

    val repository = DataRepository(
        bundled = { context.assets.open("champions.json") },
        dir = File(context.filesDir, "data"),
        // About 600 KB: 90 s for the whole download still allows a slow connection, and a stalled server ends as FAILED.
        fetcher = lazyFetcher { OkHttpFetcher(http, callTimeout = 90.seconds) },
        url = BuildConfig.DATA_URL,
    )

    val preferences = Preferences(context.settingsDataStore, StoreFile(context, "settings"), alerts = context.alertsDataStore)
    private val teamsFile = StoreFile(context, "teams")
    val teams = TeamsStore(context.teamsDataStore, teamsFile)
    val samples = SampleRepository { name -> context.assets.open("sample/$name").bufferedReader().use { it.readText() } }
    val spriteStore = SpriteStore(File(context.noBackupFilesDir, "sprites")) // out of Auto Backup: up to 17 MB of its 25 MB quota
    private val spriteFetcher by lazy { OkHttpSpriteFetcher(http) }
    val sprites = SpriteDownloader(spriteStore, { url -> spriteFetcher.fetch(url) }, AndroidNetworkCheck(context))

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Whether an activity is on screen; PokiHelpApp keeps it. */
    val appOpen = MutableStateFlow(false)

    /** The saved theme and format, kept current off the main thread; null until first read. MainActivity's first frame waits for it. */
    val look = MutableStateFlow<StartupLook?>(null)

    /** Completed by MainActivity when its first frame draws. Start-up housekeeping that no screen waits for runs after it. */
    val firstFrame = CompletableDeferred<Unit>()

    /** Waits for [firstFrame], at most [HOUSEKEEPING_WAIT_MS]: a receiver that wakes the process draws no frame. */
    private suspend fun afterFirstFrame() { withTimeoutOrNull(HOUSEKEEPING_WAIT_MS) { firstFrame.await() } }

    init {
        // Pictures are extras: whatever goes wrong with them is logged, never a crash.
        val quiet = CoroutineExceptionHandler { _, e -> Log.w("Sprites", "Offline pictures stopped until the next start", e) }
        // Known gen5 404s from earlier runs, so slots go straight to their fallback.
        appScope.launch(Dispatchers.IO + quiet) { spriteStore.seedGen5Missing() }
        // Saved-picture ids into memory before the first sprite asks, so Coil's main-thread lookups never touch the disk.
        appScope.launch(Dispatchers.IO + quiet) { spriteStore.warm() }
        // The pixel sprites download by themselves (owner ruling), from when the app first opens: a receiver waking the process fetches nothing.
        // Off the main thread: when the app opens, it reads the network and registers a callback (binder calls), which the
        // trace showed on the main thread between the activity start and its first frame.
        appScope.launch(Dispatchers.IO + quiet) { sprites.runInBackground(repository.data, appOpen) }
    }
    val teamSaver = TeamSaver(teams, appScope)
    /** The Board's one writer: the newest board goes to settings, so it comes back on the next visit. */
    val boardSaver by lazy { app.pokihelp.feature.board.BoardSaver(appScope) { preferences.setLastBoard(it) } }
    /** Step by step's one writer, as the Board's; blank forgets the draft. */
    private val guidedSaver by lazy { app.pokihelp.feature.board.BoardSaver(appScope) { preferences.setGuidedDraft(it) } }
    val guidedDrafts by lazy {
        GuidedDrafts(
            read = { decodeDraft(guidedSaver.pending ?: preferences.guidedDraft.catch { emit(null) }.first(), repository.data.filterNotNull().first()) },
            save = { guidedSaver.save(it?.let(::encodeDraft).orEmpty()) },
        )
    }
    private val buildSaver by lazy { app.pokihelp.feature.board.BoardSaver(appScope) { preferences.setBuildDraft(it) } }
    /** Building around a Pokémon: its one kept draft; the old Step by step's opens here until there is a new one. */
    val buildDrafts by lazy {
        app.pokihelp.feature.builder.BuildDrafts(
            read = {
                val old = preferences.guidedDraft.catch { emit(null) }.first()
                app.pokihelp.feature.builder.decodeBuildDraft(buildSaver.pending ?: preferences.buildDraft.catch { emit(null) }.first(), old, repository.data.filterNotNull().first())
            },
            save = { buildSaver.save(it?.let { d -> app.pokihelp.feature.builder.encodeBuildDraft(d) }.orEmpty()) },
        )
    }
    // Team brain (spec 3.2). SP6 swaps NoTeamHistory for its TeamHistoryStore.
    val collection = CollectionStore(context.collectionDataStore, StoreFile(context, "collection"))
    /** Whether older matches got their team version ([linkVersions]). The versions of deleted teams stay until then: they name some of them. */
    private val versionsLinked = CompletableDeferred<Boolean>()
    val teamHistory = app.pokihelp.core.data.TeamHistoryStore(context, teams.teams, appScope) { !versionsLinked.await() || teamsFile.keepLostVersions() }
    val teamEdits = TeamEditBus(teamSaver)
    // Pro tools (pro spec 4.2): usage, tournament, regulation and effect files, fetched beside champions.json; the match log.
    val meta = MetaRepository(
        bundled = { n -> context.assets.open("meta/$n").bufferedReader().use { it.readText() } },
        dir = File(context.filesDir, "meta"),
        // A whole-call limit and a 2 MB cap (spec: usage <= 600 KB): a slow or huge body can't hang or fill memory.
        fetcher = lazyFetcher { OkHttpFetcher(http, maxBytes = 2_000_000, callTimeout = 60.seconds) },
        baseUrl = BuildConfig.DATA_URL.substringBeforeLast('/'),
        // Live ladder usage, fetched by the phone only. Out of Auto Backup, so no copy of their data leaves the device.
        live = BattleDataSource(
            fetcher = lazyFetcher { OkHttpFetcher(http, maxBytes = 1_000_000, callTimeout = 30.seconds) }, // rankings are about 30 KB
            store = File(context.noBackupFilesDir, "battle-data"),
            clock = System::currentTimeMillis,
            gameData = { withTimeoutOrNull(60.seconds) { repository.data.filterNotNull().first() } },
        ),
        // The phone's own daily live ranks, for live movers: no-backup files, so they never leave the device.
        snapshots = RankSnapshots(File(context.noBackupFilesDir, "rank-snapshots")),
        onLiveRefreshed = { app.pokihelp.widget.WidgetRefresh.request(context) },
    )
    val matches = MatchLogStore(context.matchesDataStore, StoreFile(context, "matches"))
    val seasons = SeasonStore(context.seasonsDataStore, StoreFile(context, "seasons"))
    /** The "Don't suggest" list (Settings › Suggestions). */
    val blocks = BlocksStore(context.blocksDataStore, StoreFile(context, "blocks"))
    private val backupStores = BackupStores(preferences, matches, seasons, DrillScoreStore(context.drillsDataStore), teamHistory, blocks)
    /** Backup and restore, one for the whole app: Settings, the Teams menu and the damaged-data pop-up. A restore outlives its screen. */
    val backup by lazy {
        val files = mapOf(
            DamagedPart.Teams to "teams", DamagedPart.Matches to "matches", DamagedPart.MyPokemon to "collection", DamagedPart.Seasons to "seasons",
            DamagedPart.Blocks to "blocks", DamagedPart.SavedCalcs to "settings", DamagedPart.Settings to "settings",
        ).mapValues { context.preferencesDataStoreFile(it.value) }
        BackupFlow(
            BackupService(teams, teamSaver, collection, backupStores), DamageCheck(teams, matches, collection, seasons, blocks, preferences), DamagedFiles(damagedDir(context), files), appScope,
        )
    }
    /** The newest crash log, the same for every screen that shows or sends it. */
    val lastCrash by lazy { LastCrashLog(CrashLogStore(crashDir(context))) }
    /** What a tap on Download fetches goes on as a notification. */
    val pictureNotice by lazy { PictureNotice(context, sprites, appScope) }
    fun downloadPictures() { sprites.downloadNow(); pictureNotice.follow() }
    fun stopPictures() { sprites.stop(); pictureNotice.stop() }
    init {
        appScope.launch(Dispatchers.IO) { combine(preferences.themeMode, preferences.format, ::StartupLook).collect { look.value = it } }
        // The meta files are the biggest parse at start, and Home's first picture needs none of them (its Meta now card comes
        // later): they parse at background priority, so the game data and the main thread get the cores first.
        appScope.launch(Dispatchers.IO) { atBackgroundPriority { meta.load() }; meta.checkForUpdate() }
        // Home's pick-up row reads the battle tracker's store: read now, beside the game data, so it is in memory by Home's first page.
        appScope.launch(Dispatchers.IO) { runCatching { TrackerStore(appContext.trackerDataStore).session.first() } }
        // Live rankings for the selected format only, each time the app comes on screen and when the toggle changes (a day apart at most).
        val liveQuiet = CoroutineExceptionHandler { _, e -> Log.w("Meta", "Live ladder data stopped until the next start", e) }
        appScope.launch(Dispatchers.IO + liveQuiet) {
            val doubles = preferences.format.catch { }.map { it == BattleFormat.DOUBLES }.distinctUntilChanged()
            refreshOnForeground(appOpen, doubles) { meta.refreshLive(it) }
        }
        // Season reminders: a force stop clears alarms, so each start sets the weekly one again when a reminder is on.
        // After the first frame, as is the alert job below: on a busy phone the start-up threads took the cores from the main thread.
        appScope.launch(Dispatchers.IO) { afterFirstFrame(); app.pokihelp.feature.ranked.SeasonReminders.syncStored(context) }
        // Matches of older app versions learn which team version they were played with, while the team's history still knows it.
        appScope.launch(Dispatchers.IO) { afterFirstFrame(); versionsLinked.complete(linkVersions(matches, teams.teams, teamHistory)) }
        // The alert job: an update cancels jobs, so each start puts it back when a switch is on.
        appScope.launch(Dispatchers.IO) { afterFirstFrame(); syncNotifyJobs() }
    }
    /** What players run on each Pokémon, live before Smogon: the team engines and every picker's shares read this one flow. */
    val usageInputs = combine(meta.usage, meta.liveChanges) { f, _ -> UsageInputs(f, meta.liveNow(true), meta.liveNow(false)) }
    // Live: tournament teams once real files load, else the sample teams (BrainHub turns a failing flow into no meta teams).
    // Lazy: built by the first screen that asks, not during the app start.
    val brainHub by lazy {
        BrainHub(
            collection.state, preferences.format, meta.brainMetaTeams(samples),
            threats = { data, doubles, n -> meta.brainThreats(data, doubles, samples, n) },
            usage = usageInputs,
            // The Threats tab's Top N: every brain feature scores against the same list.
            foeCount = preferences.teamFoeCount,
            // A log that can't be read teaches nothing: the scores stay the plain ones.
            games = combine(preferences.learnFromGames, matches.state) { on, log -> if (on && !log.error) log.matches else emptyList() },
            foeSets = { data, doubles, ids -> meta.foeSets(data, doubles, ids) },
            blocks = blocks.state.map { it.blocks.toSet() },
            library = { meta.tournaments.value },
        )
    }
    /** The one builder, for every screen that asks it. */
    val builderHub by lazy { BuilderHub({ data, teamId -> brainHub.brains(data, teamId) }) }
    /** The Best 6 searches: they go on when their page is left, so they live here. */
    val bestSixSearch by lazy {
        val data = repository.data
        fun team(id: String) = data.value?.let { teamSpeciesOf(it, id) } ?: id
        BestSixSearch(appScope) { around, scope, onStart, onEnd ->
            BestSixSession(
                scope, data.filterNotNull().flatMapLatest { brainHub.brains(it) }, collection.state, teams,
                initialAnchor = around?.takeIf { data.value?.speciesById?.containsKey(it) != false }, nameOf = { id -> data.value?.let { displayName(it, id) } ?: id },
                // "Skip the 10 most used": the usage the other screens read, for the format in Settings, Megas as their team species.
                usageIds = data.filterNotNull().flatMapLatest { d ->
                    combine(meta.bestUsageFlow(d), preferences.format) { pair, f -> topUsageIds(pair.of(f == BattleFormat.DOUBLES).format, { teamSpeciesOf(d, it) }) }
                },
                baseOf = ::team, known = { data.value?.speciesById?.containsKey(it) != false }, onStart = onStart, onEnd = onEnd,
            )
        }
    }
    /** Text shared into the app or a pokepast.es link, set by MainActivity; the import preview takes it and sets it back to null. */
    val incoming = MutableStateFlow<String?>(null)
    // The updaters are lazy too: the first screen or receiver that needs one builds it.
    private val updateChecker by lazy {
        AppUpdateChecker(
            fetcher = lazyFetcher { OkHttpFetcher(http, callTimeout = 60.seconds) }, url = BuildConfig.RELEASES_URL, // a small JSON, not the APK
            currentVersionCode = BuildConfig.VERSION_CODE, dir = File(context.filesDir, "app-update"),
            // Debug builds with -PupdateTestBase read the local update.json instead.
            updateJsonUrl = updateTestBase?.let { it + "update.json" } ?: BuildConfig.UPDATE_JSON_URL,
        )
    }
    val updates by lazy {
        UpdateController(enabled = BuildConfig.UPDATER_ENABLED, checkForUpdate = updateChecker::check, scope = appScope, cachedRelease = updateChecker::cachedNewer)
    }
    /** The in-app updater (spec 2). It clears cacheDir/updates of earlier runs before its first download. */
    val apkUpdater by lazy {
        ApkUpdater(
            client = http, dir = File(context.cacheDir, "updates"), currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
            platform = AndroidApkPlatform(context), scope = appScope,
        )
    }

    /** The download's notification while the update pop-up is hidden. */
    val downloadNotice by lazy { DownloadNotice(context, apkUpdater, appScope) }
}
