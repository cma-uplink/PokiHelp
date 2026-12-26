package app.pokihelp.feature.datastatus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameDataFileStatus
import app.pokihelp.core.data.UpdateResult
import app.pokihelp.core.data.meta.LiveCacheInfo
import app.pokihelp.core.data.meta.MetaFileOrigin
import app.pokihelp.feature.settings.DataCheckController
import app.pokihelp.feature.settings.DataCheckState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What the page reads from disk, all at once (never a request). */
data class DataStatusFiles(
    val now: Long,
    val live: Map<Boolean, LiveCacheInfo?> = emptyMap(), // doubles -> its cache
    val backoffUntil: Long? = null,
    val origins: List<MetaFileOrigin> = emptyList(),
    val metaCheckAt: Long? = null,
    val game: GameDataFileStatus = GameDataFileStatus(null, null),
) {
    fun origin(name: String): MetaFileOrigin? = origins.firstOrNull { it.name == name }
}

/** A live row's Retry: running, or how the last one ended (shown under the row). */
data class LiveRetryState(val running: Boolean = false, val result: String? = null)

/** The everything-together check for our own files: Updated if any updated, Failed if any failed, else Up to date. */
internal fun mergeChecks(results: List<UpdateResult>): UpdateResult = when {
    UpdateResult.UPDATED in results -> UpdateResult.UPDATED
    UpdateResult.FAILED in results -> UpdateResult.FAILED
    else -> UpdateResult.UP_TO_DATE
}

/**
 * The data status page. Reads every source's files once a minute while open (never a request), and sends only when asked:
 * Retry on a live row goes through [liveRetry] first, so it never breaks the load limits (once a day, the back-off), and then
 * through the repository's own limits again; Check data checks our own files, as Settings does.
 */
class DataStatusViewModel(
    private val now: () -> Long,
    private val liveInfo: suspend (Boolean) -> LiveCacheInfo?,
    private val backoffUntil: suspend () -> Long?,
    private val refreshLive: suspend (Boolean) -> Boolean,
    private val origins: suspend () -> List<MetaFileOrigin>,
    private val metaCheckAt: suspend () -> Long?,
    private val gameFile: suspend () -> GameDataFileStatus,
    checkFiles: suspend () -> UpdateResult,
    private val tickMs: Long = 60_000L, // how often the ages are read again while the page is open; 0 reads once
) : ViewModel() {
    private val _files = MutableStateFlow(DataStatusFiles(now()))
    val files: StateFlow<DataStatusFiles> = _files.asStateFlow()
    private val _retry = MutableStateFlow(mapOf(true to LiveRetryState(), false to LiveRetryState()))
    val retry: StateFlow<Map<Boolean, LiveRetryState>> = _retry.asStateFlow()
    private val checks = DataCheckController(viewModelScope, check = checkFiles)
    /** Check data for our own files: ends in Up to date, Updated or Failed. */
    val fileCheck: StateFlow<DataCheckState> = checks.state

    init {
        viewModelScope.launch {
            reload()
            while (tickMs > 0 && isActive) { delay(tickMs); reload() } // 0: read once (tests)
        }
        // A finished file check changes the ages shown: read again.
        viewModelScope.launch { checks.state.collect { if (it != DataCheckState.Checking && it != DataCheckState.Idle) reload() } }
    }

    /** Reads every source's files again. Never throws (but cancellation): a failing read keeps the last value. */
    suspend fun reload() {
        val before = _files.value
        suspend fun <T> safe(old: T, read: suspend () -> T): T = try { read() } catch (e: CancellationException) { throw e } catch (e: Exception) { old }
        _files.value = DataStatusFiles(
            now = now(),
            live = mapOf(true to safe(before.live[true]) { liveInfo(true) }, false to safe(before.live[false]) { liveInfo(false) }),
            backoffUntil = safe(before.backoffUntil) { backoffUntil() },
            origins = safe(before.origins) { origins() },
            metaCheckAt = safe(before.metaCheckAt) { metaCheckAt() },
            game = safe(before.game) { gameFile() },
        )
    }

    /** What Retry would do for [doubles] now. */
    fun gate(doubles: Boolean): LiveRetry = _files.value.let { f -> liveRetry(f.live[doubles]?.rankingsFetchedAt, f.backoffUntil, f.now) }

    /**
     * Retry for the live ladder of [doubles]: only when [gate] allows it (a held-back tap sends nothing and says when it may), one at
     * a time per format. Never forced, so the repository's own day cache and back-off apply on top.
     */
    fun retryLive(doubles: Boolean) {
        if (_retry.value[doubles]?.running == true) return
        set(doubles, LiveRetryState(running = true)) // at once, so a second tap before the coroutine starts is ignored too
        viewModelScope.launch {
            reload()
            val g = gate(doubles)
            if (g != LiveRetry.Allowed) { set(doubles, LiveRetryState(result = liveRetryNote(g))); return@launch }
            val ok = try { refreshLive(doubles) } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            reload()
            val fetchedNow = _files.value.live[doubles]?.rankingsFetchedAt?.let { _files.value.now - it in 0 until 60_000L } == true
            set(doubles, LiveRetryState(result = when {
                ok && fetchedNow -> "Fetched just now."
                ok -> "Nothing new to fetch."
                else -> liveRetryNote(gate(doubles))?.let { "Couldn't reach the live data. ${it.substringAfter(". ")}" } ?: "Couldn't reach the live data."
            }))
        }
    }

    private fun set(doubles: Boolean, s: LiveRetryState) = _retry.update { it + (doubles to s) }

    /** Check data for our own files (forced, as the Settings button is). */
    fun checkFiles() = checks.check()
}
