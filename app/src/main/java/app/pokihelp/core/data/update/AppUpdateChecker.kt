package app.pokihelp.core.data.update

import app.pokihelp.core.data.Fetcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

sealed interface AppUpdateResult {
    data class Available(val release: AppRelease) : AppUpdateResult
    data object UpToDate : AppUpdateResult
    data object Failed : AppUpdateResult
}

class AppUpdateChecker(
    private val fetcher: Fetcher,
    private val url: String,
    private val currentVersionCode: Int,
    private val dir: File,
    /** The release's `update.json` (no API quota, so it works on phone networks); tried first. Null = API only. */
    private val updateJsonUrl: String? = null,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()

    /** Never throws. Within 6 hours of the last network check it answers from the cached release. */
    suspend fun check(force: Boolean = false): AppUpdateResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val stamp = File(dir, "app_update_check.txt")
                val cache = File(dir, "app_release.json")
                val last = stamp.takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() ?: 0L
                val recent = now() - last in 0 until CHECK_INTERVAL_MS
                val body = if (!force && recent && cache.exists()) {
                    cache.readText()
                } else {
                    fetchBody()?.also {
                        dir.mkdirs()
                        cache.writeText(it)
                        stamp.writeText(now().toString())
                    }
                }
                val release = body?.let(::parseAny) ?: return@withContext AppUpdateResult.Failed
                if (release.versionCode > currentVersionCode) AppUpdateResult.Available(release)
                else AppUpdateResult.UpToDate
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppUpdateResult.Failed
            }
        }
    }

    /** The release the last network check cached, however old, when it is newer than this build; null when none. For a tap while offline. Never throws. */
    suspend fun cachedNewer(): AppRelease? = withContext(Dispatchers.IO) {
        runCatching { File(dir, "app_release.json").takeIf { it.exists() }?.readText()?.let(::parseAny)?.takeIf { it.versionCode > currentVersionCode } }.getOrNull()
    }

    /** `update.json` first; the GitHub API on any failure (network, 403, garbage). Only a body that parses is returned. */
    private suspend fun fetchBody(): String? {
        updateJsonUrl?.let { u ->
            val b = try { fetcher.fetch(u) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
            if (b != null && parseUpdateJson(b) != null) return b
        }
        return fetcher.fetch(url)
    }

    /** Cached bodies may be either shape. */
    private fun parseAny(body: String): AppRelease? = parseUpdateJson(body) ?: parseRelease(body)

    companion object { const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L }
}
