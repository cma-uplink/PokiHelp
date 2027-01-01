package app.pokihelp.core.data.sprites

import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.art.OwnSprites
import app.pokihelp.core.domain.Sprites
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Offline-pictures status. [saved] of [total] counts forms, normal and shiny (see [SpriteShelf.progress]); [bytes] is the saved
 * files' size; [extraBytes] is about what the HOME renders not saved yet would add, which only Download now fetches.
 * [bytesPerSec]: the running pass's speed, 0 when unknown or stopped. [waitingForWifi]: the automatic pass has work left but
 * waits because the network is metered. [metered]: the network was metered when this was shown (Download now uses mobile data).
 */
data class SpriteProgress(
    val saved: Int = 0, val total: Int = 0, val bytes: Long = 0, val running: Boolean = false, val extraBytes: Long = 0,
    val bytesPerSec: Long = 0, val waitingForWifi: Boolean = false, val metered: Boolean = false,
)

enum class NetworkKind { None, Metered, Unmetered }

/** [validated]: Android reached the internet through it, so it is not a sign-in page. */
data class NetworkState(val kind: NetworkKind, val validated: Boolean)

interface NetworkCheck {
    fun current(): NetworkState
    /** Emits [current] at once and again whenever the default network changes. */
    fun changes(): Flow<NetworkState>
}

sealed interface SpriteFetch {
    class Body(val bytes: ByteArray) : SpriteFetch
    /** HTTP 404: Showdown has no such picture. */
    data object NotFound : SpriteFetch
    /** Anything else (timeout, no network, 5xx): retried on a later pass. */
    data object Failed : SpriteFetch
}

fun interface SpriteFetcher { suspend fun fetch(url: String): SpriteFetch }

/** Polite to Showdown: the silent pass sends two requests at a time, and gives up after [MAX_FAILURES_IN_A_ROW]. */
internal const val MAX_IN_FLIGHT = 2
/** Download now: someone is waiting, and nearly all of that wait is for answers to about 1,500 small requests. As many failures in a row end it. */
internal const val MAX_IN_FLIGHT_NOW = 10
internal const val MAX_FAILURES_IN_A_ROW = 5

/** A picture Showdown has always had: a 404 counts only when this one still loads. */
internal const val KNOWN_ID = "pikachu"

/** Waits between passes that stopped early while the app stays open: this long, doubling up to the cap. */
internal const val FIRST_RETRY_MS = 30_000L
internal const val MAX_RETRY_MS = 30 * 60_000L

/**
 * The wait after a pass that stopped early but saved at least [QUICK_RETRY_MIN_SAVED] pictures: the server answers, so a short
 * drop on a phone network ends soon. A pass that saved fewer (a server letting one request through now and then) waits as
 * usual, so the quick retries never send more failures than pictures.
 */
internal const val QUICK_RETRY_MS = 5_000L
internal const val QUICK_RETRY_MIN_SAVED = MAX_FAILURES_IN_A_ROW

/** The speed shows once a pass has run this long, so the first picture or two don't swing the time left. */
internal const val SPEED_AFTER_MS = 1_000L

/**
 * How a pass ended. [Stopped]: the network, the failure cap or an error cut it short, so it isn't finished. [WaitingForWifi]:
 * the automatic pass has work left on a metered network; only a network change (or the app opening again) starts it.
 */
internal enum class PassEnd { Complete, SomeFailed, Stopped, WaitingForWifi }

/** The data's sprite ids plus the base forms the Mega stand-ins draw (some, like Darkrai, are not in the Champions data). */
internal fun neededIds(data: GameData): List<String> =
    spriteIds(data).let { ids -> (ids + ids.mapNotNull(OwnSprites::baseOf)).filter(::isSafeSpriteId).distinct() }

/** The total Download now's progress counts for [data] (every form, HOME renders included), known before any pass runs. */
fun offlinePictureCount(data: GameData): Int = neededIds(data).size * FULL_PICTURES_PER_FORM

/**
 * Saves the pictures the app needs offline by itself (no screen, no tap), on unmetered networks: the pixel sprites, and for
 * forms with none their ani still and HOME render. Download now also saves every other HOME render, on any network.
 * Resumable: saved pictures are never fetched again, and 404s only when due.
 */
class SpriteDownloader(
    private val store: SpriteStore,
    private val fetcher: SpriteFetcher,
    private val network: NetworkCheck,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** A clock that only goes forward, in ms, for the speed. */
    private val ticks: () -> Long = { System.nanoTime() / 1_000_000 },
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _progress = MutableStateFlow(SpriteProgress())
    val progress: StateFlow<SpriteProgress> = _progress.asStateFlow()
    private val nowTaps = MutableStateFlow(0)
    private var handledTaps = 0
    private val stopped = MutableStateFlow(false)
    /** Pictures the last pass saved: a pass that stopped early after saving some tries again soon. */
    private val savedLastPass = AtomicInteger()

    /** Settings "Download now": passes take everything on any network until one finishes. Also ends a [stop]. */
    fun downloadNow() {
        stopped.value = false
        nowTaps.update { it + 1 }
    }

    /** Settings "Stop": ends the running pass, Download now's included; nothing more is fetched until Download now or the app opens again. */
    fun stop() { stopped.value = true }

    /**
     * Collect for the app's lifetime. Starts when the app first comes to the foreground ([open]); then one pass per data
     * change, network change (becoming validated too) or Download-now tap. A pass that stopped early runs again when the
     * app comes back, or after a growing delay while it stays open (a short one when it saved pictures). An error ends the
     * pass, never the loop. [stop] holds everything until Download now or the app opens again.
     */
    suspend fun runInBackground(data: Flow<GameData?>, open: StateFlow<Boolean>) {
        open.first { it }
        // Download now was asked for and the app closed before it was done: carry on.
        if (withContext(io) { store.askedForAll }) nowTaps.update { it + 1 }
        // distinct: capability callbacks (signal strength and the like) fire often and must not restart passes
        combine(data.filterNotNull(), nowTaps, network.changes().distinctUntilChanged(), stopped) { d, taps, _, stop -> Triple(d, taps, stop) }.collectLatest { (d, taps, stop) ->
            if (stop) {
                handledTaps = taps // Stop ends Download now too
                withContext(io) { store.askedForAll = false }
                open.first { !it }
                open.first { it }
                stopped.value = false // reopened: this restarts the loop
                return@collectLatest
            }
            var wait = FIRST_RETRY_MS
            while (true) {
                if (network.current().kind != NetworkKind.None) Sprites.retries.update { it + 1 }
                val manual = taps != handledTaps
                if (manual) withContext(io) { store.askedForAll = true }
                val end = try {
                    pass(d, manual)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    PassEnd.Stopped
                }
                // Only a pass that ran to its end uses the tap up: a network change or a stop leaves it manual.
                if (manual && end != PassEnd.Stopped) {
                    handledTaps = taps
                    withContext(io) { store.askedForAll = false }
                }
                if (end == PassEnd.Complete || end == PassEnd.WaitingForWifi) {
                    // Waiting for Wi-Fi: no retries on a timer; the network change that brings Wi-Fi restarts this loop.
                    open.first { !it }
                    open.first { it } // reopened: 404s may be due by now
                    wait = FIRST_RETRY_MS
                } else {
                    // A pass that saved pictures met a short drop, not a dead server: try again soon, and the wait starts over.
                    val quick = savedLastPass.get() >= QUICK_RETRY_MIN_SAVED
                    wait = if (cameBack(open, if (quick) QUICK_RETRY_MS else wait) || quick) FIRST_RETRY_MS else minOf(wait * 2, MAX_RETRY_MS)
                }
            }
        }
    }

    /** False once [wait] has passed with the app open; true when the app was left (or not open) and came back. */
    private suspend fun cameBack(open: StateFlow<Boolean>, wait: Long): Boolean {
        if (open.value && withTimeoutOrNull(wait) { open.first { !it } } == null) return false
        open.first { it }
        return true
    }

    /** Passes take turns instead of overlapping. */
    private val passLock = Mutex()

    internal suspend fun pass(data: GameData, manual: Boolean): PassEnd = passLock.withLock { passLocked(data, manual) }

    private suspend fun passLocked(data: GameData, manual: Boolean): PassEnd = withContext(io) {
        savedLastPass.set(0)
        store.deleteParts()
        val shelf = store.shelf(neededIds(data), data.dataVersion, now())
        val savedBytes = AtomicLong()
        val startedAt = AtomicLong(-1) // the first show(true), before any worker starts
        fun show(running: Boolean) {
            val metered = network.current().kind == NetworkKind.Metered
            if (running) startedAt.compareAndSet(-1, ticks())
            val ran = if (running) ticks() - startedAt.get() else 0L
            val speed = if (ran >= SPEED_AFTER_MS) savedBytes.get() * 1000 / ran else 0L
            _progress.value = shelf.progress(full = manual, running = running).copy(bytesPerSec = speed, metered = metered)
        }
        show(false)
        if (shelf.done(manual)) return@withContext PassEnd.Complete
        if (!manual && network.current().kind == NetworkKind.Metered) {
            // The automatic pass is Wi-Fi only: say so, and leave mobile data to Download now.
            _progress.update { it.copy(waitingForWifi = true) }
            return@withContext PassEnd.WaitingForWifi
        }
        val failuresInARow = AtomicInteger()
        val lanes = if (manual) MAX_IN_FLIGHT_NOW else MAX_IN_FLIGHT
        fun goOn() = failuresInARow.get() < maxOf(MAX_FAILURES_IN_A_ROW, if (manual) MAX_IN_FLIGHT_NOW else 0) && allowed(manual)
        val showdown = KnownFile()
        try {
            // Set by set: a set's 404s decide what its stand-in sets fetch.
            for (set in SpriteSet.entries) {
                if (!goOn()) return@withContext PassEnd.Stopped
                val queue = ConcurrentLinkedQueue(shelf.wanted(set, manual))
                if (queue.isEmpty()) continue
                show(true)
                coroutineScope {
                    repeat(lanes) {
                        launch {
                            while (goOn()) {
                                val id = queue.poll() ?: break
                                val r = fetcher.fetch(set.url(id))
                                if (r is SpriteFetch.Body && store.save(set, id, r.bytes)) {
                                    shelf.onSaved(set, id, r.bytes.size)
                                    savedBytes.addAndGet(r.bytes.size.toLong())
                                    savedLastPass.incrementAndGet()
                                    failuresInARow.set(0)
                                } else if (r is SpriteFetch.NotFound && showdown.answers()) {
                                    // Says nothing about the connection, so it leaves the failure count alone.
                                    store.recordMissing(set, id, data.dataVersion, now())
                                    shelf.onMissing(set, id)
                                } else failuresInARow.incrementAndGet()
                                show(true)
                            }
                        }
                    }
                }
            }
            if (!goOn()) PassEnd.Stopped else if (shelf.done(manual)) PassEnd.Complete else PassEnd.SomeFailed
        } finally {
            show(false)
        }
    }

    /** Whether a 404 can be believed: a validated network, and a server that still has [KNOWN_ID] (asked once a pass, at the first 404). */
    private inner class KnownFile {
        private val lock = Mutex()
        private var loads: Boolean? = null

        suspend fun answers(): Boolean = network.current().validated && lock.withLock {
            loads ?: ((fetcher.fetch(SpriteSet.Gen5.url(KNOWN_ID)) as? SpriteFetch.Body)?.bytes?.isPng() == true).also { loads = it }
        }
    }

    /** Checked before every request, so a run stops quietly when the network turns metered or drops. */
    private fun allowed(manual: Boolean) = when (network.current().kind) {
        NetworkKind.Unmetered -> true
        NetworkKind.Metered -> manual
        NetworkKind.None -> false
    }
}
