package app.pokihelp.core.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

fun interface Fetcher {
    /** Returns the response body, or null on any network or HTTP failure. */
    suspend fun fetch(url: String): String?
}

enum class UpdateResult { UPDATED, UP_TO_DATE, SKIPPED_RECENT, FAILED }

class DataRepository(
    private val bundled: () -> String,
    private val dir: File,
    private val fetcher: Fetcher,
    private val url: String,
    private val now: () -> Long = System::currentTimeMillis,
    private val minLegal: Int = 300,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val file = File(dir, "champions.json")
    private val lastCheckFile = File(dir, "last_check.txt")
    private val checkLock = Mutex() // launch check and the Settings button must not interleave file writes
    private val _data = MutableStateFlow<GameData?>(null)
    val data: StateFlow<GameData?> = _data.asStateFlow()

    private fun parseValid(text: String): GameData? = runCatching { parseGameData(text) }.getOrNull()
        ?.takeIf { GameDataValidator.problems(it, minLegal).isEmpty() }

    /** Picks the newest valid copy (downloaded vs bundled). The bundled copy is trusted. */
    fun load(): GameData {
        val bundledData = parseGameData(bundled())
        val downloaded = if (file.exists()) parseValid(file.readText()) else null
        val chosen = if (downloaded != null && downloaded.dataVersion > bundledData.dataVersion) downloaded else bundledData
        _data.value = chosen
        return chosen
    }

    /** Never throws (other than cancellation): any I/O or fetcher error yields FAILED and leaves current data untouched. */
    suspend fun checkForUpdate(force: Boolean = false): UpdateResult = withContext(io) {
        try {
            checkLock.withLock { doCheck(force) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { File(dir, "champions.json.tmp").delete() }
            UpdateResult.FAILED
        }
    }

    private suspend fun doCheck(force: Boolean): UpdateResult {
        val last = lastCheckFile.takeIf { it.exists() }?.readText()?.toLongOrNull() ?: 0L
        if (!force && now() - last in 0 until CHECK_INTERVAL_MS) return UpdateResult.SKIPPED_RECENT
        dir.mkdirs()

        // The interval only starts once the server gave a usable answer: an offline start (or a broken file) must not
        // hold the next check back 6 hours, so the next launch tries again.
        val text = fetcher.fetch(url) ?: return UpdateResult.FAILED
        val fresh = parseValid(text) ?: return UpdateResult.FAILED
        lastCheckFile.writeText(now().toString())
        val current = _data.value ?: load()
        if (fresh.dataVersion <= current.dataVersion) return UpdateResult.UP_TO_DATE

        // Write to a temp file then atomically replace, so a partial file is never loaded.
        val tmp = File(dir, "champions.json.tmp")
        tmp.writeText(text)
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        _data.value = fresh
        return UpdateResult.UPDATED
    }

    companion object {
        const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    }
}
