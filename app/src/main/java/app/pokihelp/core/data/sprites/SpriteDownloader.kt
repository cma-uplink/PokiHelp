package app.pokihelp.core.data.sprites

import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.art.OwnSprites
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/** Offline-pictures status. [saved] counts pictures saved or recorded missing (both are done); [bytes] is the saved files' size. */
data class SpriteProgress(val saved: Int = 0, val total: Int = 0, val bytes: Long = 0, val running: Boolean = false)

enum class NetworkKind { None, Metered, Unmetered }

interface NetworkCheck {
    fun current(): NetworkKind
    /** Emits [current] at once and again whenever the default network changes. */
    fun changes(): Flow<NetworkKind>
}

sealed interface SpriteFetch {
    class Body(val bytes: ByteArray) : SpriteFetch
    /** HTTP 404: Showdown has no such picture. */
    data object NotFound : SpriteFetch
    /** Anything else (timeout, no network, 5xx): retried on a later pass. */
    data object Failed : SpriteFetch
}

fun interface SpriteFetcher { suspend fun fetch(url: String): SpriteFetch }

/** Polite to Showdown: two requests at a time, and a run gives up after this many failures in a row. */
internal const val MAX_IN_FLIGHT = 2
internal const val MAX_FAILURES_IN_A_ROW = 5

/** Pass rounds: the sprites, then the ani stills of forms found missing in the first round. */
internal const val MAX_ROUNDS = 2

/** The data's sprite ids plus the base forms the Mega stand-ins draw (some, like Darkrai, are not in the Champions data). */
internal fun neededIds(data: GameData): List<String> =
    spriteIds(data).let { ids -> (ids + ids.mapNotNull(OwnSprites::baseOf)).filter(::isSafeSpriteId).distinct() }

/**
 * Saves every picture the data needs by itself, from the app's own scope (no screen, no tap): automatically on unmetered
 * networks, on any network for Download now. Resumable: saved and recorded-missing pictures are never fetched again.
 */
class SpriteDownloader(
    private val store: SpriteStore,
    private val fetcher: SpriteFetcher,
    private val network: NetworkCheck,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _progress = MutableStateFlow(SpriteProgress())
    val progress: StateFlow<SpriteProgress> = _progress.asStateFlow()
    private val nowTaps = MutableStateFlow(0)
    private var handledTaps = 0

    /** Settings "Download now": the next pass may use a metered network. */
    fun downloadNow() = nowTaps.update { it + 1 }

    /** Collect for the app's lifetime: one pass per data change, network change or Download-now tap. Cancelling stops the pass. */
    suspend fun runInBackground(data: Flow<GameData?>) {
        // distinct: capability callbacks (signal strength and the like) fire often and must not restart passes
        combine(data.filterNotNull(), nowTaps, network.changes().distinctUntilChanged()) { d, taps, _ -> d to taps }.collectLatest { (d, taps) ->
            val manual = taps != handledTaps
            handledTaps = taps
            pass(d, manual)
        }
    }

    /** A recreated activity starts collecting before the old pass has finished; passes take turns instead of overlapping. */
    private val passLock = Mutex()

    internal suspend fun pass(data: GameData, manual: Boolean): Unit = passLock.withLock { passLocked(data, manual) }

    private suspend fun passLocked(data: GameData, manual: Boolean): Unit = withContext(io) {
        store.deleteParts()
        val ids = neededIds(data)
        val failuresInARow = AtomicInteger()
        // Rounds: a 404 recorded in one round makes that form's ani still wanted, fetched in the next round of the same pass.
        repeat(MAX_ROUNDS) {
            val todo = store.wanted(ids)
            val total = SpriteSet.entries.sumOf { store.candidates(it, ids).size }
            _progress.value = SpriteProgress(total - todo.size, total, store.bytesSaved())
            if (todo.isEmpty() || !allowed(manual) || failuresInARow.get() >= MAX_FAILURES_IN_A_ROW) return@withContext
            _progress.update { it.copy(running = true) }
            val queue = ConcurrentLinkedQueue(todo)
            try {
                coroutineScope {
                    repeat(MAX_IN_FLIGHT) {
                        launch {
                            while (failuresInARow.get() < MAX_FAILURES_IN_A_ROW && allowed(manual)) {
                                val (set, id) = queue.poll() ?: break
                                val done = when (val r = fetcher.fetch(set.url(id))) {
                                    is SpriteFetch.Body -> store.save(set, id, r.bytes).also { saved ->
                                        if (saved) _progress.update { p -> p.copy(saved = p.saved + 1, bytes = p.bytes + r.bytes.size) }
                                    }
                                    SpriteFetch.NotFound -> {
                                        store.recordMissing(set, id)
                                        _progress.update { p -> p.copy(saved = p.saved + 1) }
                                        true
                                    }
                                    SpriteFetch.Failed -> false
                                }
                                if (done) failuresInARow.set(0) else failuresInARow.incrementAndGet()
                            }
                        }
                    }
                }
            } finally {
                _progress.update { it.copy(running = false) }
            }
        }
    }

    /** Checked before every request, so a run stops quietly when the network turns metered or drops. */
    private fun allowed(manual: Boolean) = when (network.current()) {
        NetworkKind.Unmetered -> true
        NetworkKind.Metered -> manual
        NetworkKind.None -> false
    }
}
