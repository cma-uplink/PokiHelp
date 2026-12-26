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
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

fun interface Fetcher {
    /** Returns the response body, or null on any network or HTTP failure. */
    suspend fun fetch(url: String): String?
}

enum class UpdateResult { UPDATED, UP_TO_DATE, SKIPPED_RECENT, FAILED }

/** [lastCheckAt]: when a check last reached the server; [downloadSavedAt]: when the downloaded copy in use was saved, null for the built-in copy. */
data class GameDataFileStatus(val lastCheckAt: Long?, val downloadSavedAt: Long?)

class DataRepository(
    /** Opens the bundled champions.json; [load] closes it. */
    private val bundled: () -> InputStream,
    private val dir: File,
    private val fetcher: Fetcher,
    private val url: String,
    private val now: () -> Long = System::currentTimeMillis,
    private val minLegal: Int = 300,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** The full parse [load] uses (closes the stream); tests count calls through it. */
    private val parse: (InputStream) -> GameData = ::parseGameData,
) {
    private val file = File(dir, "champions.json")
    private val lastCheckFile = File(dir, "last_check.txt")
    private val checkLock = Mutex() // launch check and the Settings button must not interleave file writes
    private val loadLock = Any() // the app start, the view model, the widget and the alert job may all ask at once
    private val _data = MutableStateFlow<GameData?>(null)
    val data: StateFlow<GameData?> = _data.asStateFlow()

    private fun parseValid(text: String): GameData? = runCatching { parseGameData(text) }.getOrNull()
        ?.takeIf { GameDataValidator.problems(it, minLegal).isEmpty() }

    private fun valid(data: GameData): GameData? = data.takeIf { GameDataValidator.problems(it, minLegal).isEmpty() }

    /**
     * Picks the newest valid copy (downloaded vs bundled). The bundled copy is trusted. Done once: later calls (and calls that
     * wait while the first one runs) get the copy already chosen, or the newer one a check has published since.
     */
    fun load(): GameData = synchronized(loadLock) {
        _data.value ?: pick().also { _data.value = it }
    }

    /**
     * Each copy's dataVersion is read first (a quick pass, no parse) and only the copy that wins is parsed, so a launch parses
     * champions.json once. A version the quick read cannot find never decides: that copy is fully parsed, as before.
     */
    private fun pick(): GameData {
        var bundledData: GameData? = null
        fun bundledCopy(): GameData = bundledData ?: parse(bundled()).also { bundledData = it }
        val bundledVersion = runCatching { peekTopLevelLong(bundled(), "dataVersion") }.getOrNull() ?: bundledCopy().dataVersion
        if (file.exists()) {
            val downloadedVersion = runCatching { peekTopLevelLong(file.inputStream(), "dataVersion") }.getOrNull()
            // Only a download that may be newer is parsed and checked; a broken one falls back to the bundled copy.
            if (downloadedVersion == null || downloadedVersion > bundledVersion) {
                val downloaded = runCatching { parse(file.inputStream()) }.getOrNull()?.let(::valid)
                if (downloaded != null && downloaded.dataVersion > bundledVersion) return downloaded
            }
        }
        return bundledCopy()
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

    /**
     * The data status page: when a check last reached the server, and when the downloaded copy in use was saved (null: the copy
     * built into the app is in use). Files only, never a request or a parse; never throws.
     */
    suspend fun fileStatus(): GameDataFileStatus = withContext(io) {
        val checked = runCatching { lastCheckFile.takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() }.getOrNull()
        val current = _data.value?.dataVersion
        val downloaded = runCatching { file.takeIf { it.exists() }?.inputStream()?.let { peekTopLevelLong(it, "dataVersion") } }.getOrNull()
        val saved = if (current != null && downloaded == current) runCatching { file.lastModified() }.getOrNull()?.takeIf { it > 0 } else null
        GameDataFileStatus(checked, saved)
    }

    companion object {
        const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    }
}
