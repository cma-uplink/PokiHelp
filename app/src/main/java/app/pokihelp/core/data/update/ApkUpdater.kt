package app.pokihelp.core.data.update

import android.annotation.SuppressLint
import app.pokihelp.AppIdentity
import app.pokihelp.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** The only package an update may carry: our own. */
const val APP_PACKAGE = BuildConfig.APPLICATION_ID

// File.usableSpace on purpose: the check only decides whether to try; allocateBytes is not used by the download.
@SuppressLint("UsableSpace")
private fun freeBytes(dir: java.io.File): Long = dir.usableSpace

private const val NOT_GENUINE = "This download isn't a genuine ${AppIdentity.APP_NAME} update"

/** Why an update stopped. [message] is the line the update dialog shows. */
sealed class UpdateFailure(val message: String) {
    data object HashMismatch : UpdateFailure(NOT_GENUINE)
    data object CertMismatch : UpdateFailure(NOT_GENUINE)
    data object PackageMismatch : UpdateFailure(NOT_GENUINE)
    data object NotNewer : UpdateFailure(NOT_GENUINE)
    /** A redirect left github.com and its download hosts. */
    data object Untrusted : UpdateFailure(NOT_GENUINE)
    /** The release states no SHA-256, so the file can't be checked: the release page is the way. */
    data object NoChecksum : UpdateFailure("This update can't be checked here. Open the release page instead.")
    /** The release has no trusted APK link. */
    data object NoDownload : UpdateFailure("This update can't download here. Open the release page instead.")
    /** The file is shorter or longer than the release says. */
    data object Damaged : UpdateFailure("The download was damaged. Try again.")
    data object Network : UpdateFailure("The download stopped. Check your connection and try again.")
    data object Storage : UpdateFailure("There isn't enough free space for the update.")
    /** PackageInstaller refused it; [detail] is the system's own text, for logs only. */
    data class InstallFailed(val detail: String?) : UpdateFailure("Android stopped the install. Try again.")
    /** The person backed out of Android's install screen. */
    data object Cancelled : UpdateFailure("Install cancelled.")
}

/** One in-app update, from download to install. */
sealed interface UpdateRun {
    data object Idle : UpdateRun
    /** [total] is -1 when unknown. */
    data class Downloading(val bytes: Long, val total: Long) : UpdateRun
    /** Downloaded and verified. */
    data class Ready(val file: File, val release: AppRelease) : UpdateRun
    data object Installing : UpdateRun
    /** [ready] is the verified file kept after Android rejected or cancelled the install, so "Try again" installs without downloading. */
    data class Failed(val reason: UpdateFailure, val ready: Ready? = null) : UpdateRun
    data object Installed : UpdateRun
}

/**
 * Null when the file may go to PackageInstaller. The hash is checked first: a file that doesn't match the release is never
 * read further. Certificates must be exactly the installed app's own (debug builds compare against the debug key).
 */
fun verifyUpdate(
    apkSha256: String,
    expectedSha256: String?,
    apkCertDigests: Set<String>,
    ownCertDigests: Set<String>,
    apkPackage: String?,
    apkVersionCode: Long,
    currentVersionCode: Long,
): UpdateFailure? = when {
    expectedSha256 == null -> UpdateFailure.NoChecksum
    expectedSha256.isBlank() || !apkSha256.equals(expectedSha256, ignoreCase = true) -> UpdateFailure.HashMismatch
    ownCertDigests.isEmpty() || apkCertDigests != ownCertDigests -> UpdateFailure.CertMismatch
    apkPackage != APP_PACKAGE -> UpdateFailure.PackageMismatch
    apkVersionCode <= currentVersionCode -> UpdateFailure.NotNewer
    else -> null
}

/** "12.4 of 18.5 MB"; the total is left out until it is known. */
fun progressLine(bytes: Long, total: Long): String = if (total <= 0) "${mb(bytes)} MB" else "${mb(bytes)} of ${mb(total)} MB"

/** Whole percent, 0..100. Null when the total is unknown. */
fun progressPercent(bytes: Long, total: Long): Int? =
    if (total <= 0) null else (bytes.coerceIn(0, total) * 100 / total).toInt()

/** Megabytes (10^6) with one decimal, half up, in whole-number maths so 12.45 never rounds down. */
private fun mb(bytes: Long): String {
    val tenths = (bytes.coerceAtLeast(0) + 50_000) / 100_000
    return "${tenths / 10}.${tenths % 10}"
}

/** What an APK says about itself, as the platform reads it. */
data class ApkFacts(val packageName: String?, val versionCode: Long, val certDigests: Set<String>)

/** How PackageInstaller answered a commit (the confirm screen is handled by the receiver, not here). */
sealed interface InstallOutcome {
    data object Success : InstallOutcome
    /** The person backed out of Android's confirm screen: the dialog says so, and the verified file is kept for Try again. */
    data object Aborted : InstallOutcome
    data class Failure(val reason: UpdateFailure) : InstallOutcome
}

/** The platform side of an update: [AndroidApkPlatform] in the app, a fake in tests. */
interface ApkPlatform {
    /** Null when the file isn't a readable APK. */
    fun inspect(file: File): ApkFacts?
    fun ownCertDigests(): Set<String>
    fun canInstall(): Boolean
    /** Creates a PackageInstaller session and writes [file] into it, not yet committed. Returns its id; throws on failure. */
    fun openSession(file: File): Int
    /** Commits [sessionId]. Its status comes back through the receiver, possibly before this returns. Throws on failure. */
    fun commit(sessionId: Int)
    /** Abandons [sessionId]. Never throws. */
    fun abandon(sessionId: Int)
}

/**
 * Downloads, verifies and installs an update. Lives in the container, so closing the dialog doesn't stop a download.
 * Downloads stream into [dir] (cacheDir/updates) and restart from zero on retry: GitHub's signed download links expire,
 * so a resume would often fail anyway. A finished download stays for the next launch. A failed, cancelled or rejected download leaves no file behind. Each run writes
 * into its own `run-<n>` folder, so a cancelled run that is still closing can never delete the next run's files.
 * An install that hears nothing back within [installTimeoutMs] (and shows no confirm screen) fails, so it never hangs.
 */
class ApkUpdater(
    client: OkHttpClient,
    private val dir: File,
    private val currentVersionCode: Long,
    private val platform: ApkPlatform,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val testBase: String? = updateTestBase,
    private val installTimeoutMs: Long = INSTALL_TIMEOUT_MS,
) {
    internal val client = client.newBuilder()
        .addNetworkInterceptor(TrustedHops(testBase))
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS) // a large file on a slow line; the read timeout ends a stall
        .build()

    private val _state = MutableStateFlow<UpdateRun>(UpdateRun.Idle)
    val state: StateFlow<UpdateRun> = _state.asStateFlow()

    private val lock = Any()
    private var generation = 0
    private var job: Job? = null
    @Volatile private var call: Call? = null
    private var session = NO_SESSION
    private var installing: UpdateRun.Ready? = null
    private var timeout: Job? = null

    /** The run nobody asked for: when it fails it goes back to Idle and says nothing. */
    @Volatile private var quiet = false
    /** False: only a file that is already here may be used, nothing is downloaded. */
    @Volatile private var fetch = true

    /**
     * What an earlier launch left: a finished download newer than this app stays, to be used without downloading again. The rest (an
     * update that is installed by now, a run the system ended) goes.
     */
    private val earlier = scope.async(io) {
        runCatching {
            val files = dir.walkTopDown().filter { it.isFile }.toList()
            val keep = files.filter { f -> f.extension == "apk" && (platform.inspect(f)?.versionCode ?: -1) > currentVersionCode }
            files.filterNot { it in keep }.forEach { it.delete() }
            keep
        }.getOrDefault(emptyList())
    }

    /** Starts downloading [release]. Ignored while a download or install runs, or when this release is already ready. */
    fun start(release: AppRelease) = begin(release, quiet = false, fetch = true)

    /**
     * Gets [release] ready without anyone asking (0.61.0): a file an earlier launch finished, or with [fetch] (Wi-Fi) a download. Only from
     * Idle, and a failure leaves Idle, so the pop-up then offers the update as before.
     */
    fun startQuietly(release: AppRelease, fetch: Boolean) = begin(release, quiet = true, fetch = fetch)

    /** Someone is watching now: a quiet run says so when it fails. */
    fun watched() { quiet = false }

    private fun begin(release: AppRelease, quiet: Boolean, fetch: Boolean) {
        synchronized(lock) {
            if (quiet && _state.value != UpdateRun.Idle) return
            this.quiet = quiet
            this.fetch = fetch
            when (val s = _state.value) {
                is UpdateRun.Downloading, UpdateRun.Installing, UpdateRun.Installed -> return
                is UpdateRun.Ready -> if (s.release.versionCode == release.versionCode) return else drop(s.file)
                is UpdateRun.Failed -> s.ready?.let { kept ->
                    if (kept.release.versionCode == release.versionCode && kept.file.exists()) {
                        // The install was rejected or cancelled: the verified file goes straight to the installer again.
                        _state.value = kept
                        scope.launch(io) { install() }
                        return
                    }
                    drop(kept.file)
                }
                else -> Unit
            }
            val gen = ++generation
            val url = release.apkUrl?.takeIf { isTrustedApkUrl(it, "v${release.versionName}", testBase) }
            _state.value = when {
                quiet && (url == null || release.sha256 == null) -> UpdateRun.Idle
                url == null -> UpdateRun.Failed(UpdateFailure.NoDownload)
                release.sha256 == null -> UpdateRun.Failed(UpdateFailure.NoChecksum)
                else -> UpdateRun.Downloading(0, if (release.apkSize > 0) release.apkSize else -1)
            }
            if (url == null || release.sha256 == null) return
            job = scope.launch(io) { download(gen, url, release) }
        }
    }

    /** Stops a download (its partial file is deleted), drops a ready file, or abandons an install still in progress. */
    fun cancel() {
        synchronized(lock) {
            val s = _state.value
            if (s == UpdateRun.Installed) return
            generation++
            job?.cancel()
            call?.cancel()
            if (s == UpdateRun.Installing) endSession()
            if (s is UpdateRun.Ready) drop(s.file)
            if (s is UpdateRun.Failed) s.ready?.let { drop(it.file) }
            _state.value = UpdateRun.Idle
        }
    }

    /**
     * Installs the ready file. False (and nothing changes) when there is no ready file or Android doesn't yet let Wardeko
     * install: the dialog then explains and opens [installPermissionIntent]. The file is verified again before the session.
     */
    fun install(): Boolean {
        val gen: Int
        val ready: UpdateRun.Ready
        synchronized(lock) {
            ready = _state.value as? UpdateRun.Ready ?: return false
            if (!platform.canInstall()) return false
            gen = ++generation
            installing = ready
            _state.value = UpdateRun.Installing
        }
        job = scope.launch(io) {
            val failure = try { verifyFile(ready.file, ready.release) } catch (e: IOException) { UpdateFailure.Damaged }
            if (failure != null) {
                failBeforeSession(gen, ready, failure)
                return@launch
            }
            var id = NO_SESSION
            try {
                id = platform.openSession(ready.file)
                // Recorded before the commit: a status can arrive before commit() returns.
                synchronized(lock) {
                    if (gen != generation) {
                        platform.abandon(id)
                        return@launch
                    }
                    session = id
                    timeout = scope.launch(io) {
                        delay(installTimeoutMs)
                        failInstall(id, UpdateFailure.InstallFailed("no answer from the installer"))
                    }
                }
                platform.commit(id)
            } catch (e: CancellationException) {
                if (id != NO_SESSION) platform.abandon(id)
                throw e
            } catch (e: Exception) {
                if (id == NO_SESSION) {
                    failBeforeSession(gen, ready, UpdateFailure.InstallFailed(e.message))
                } else {
                    failInstall(id, UpdateFailure.InstallFailed(e.message))
                }
            }
        }
        return true
    }

    /**
     * The receiver's report on Android's confirm screen for [sessionId]. Shown: the person decides, so the timeout stops
     * (Cancel still works). Not shown: nothing can finish the install, so it fails.
     */
    fun onConfirm(sessionId: Int, opened: Boolean) {
        if (opened) {
            synchronized(lock) { if (sessionId != NO_SESSION && sessionId == session) timeout?.cancel() }
        } else {
            failInstall(sessionId, UpdateFailure.InstallFailed("the confirm screen didn't open"))
        }
    }

    /** The install of [ready] stopped before any session existed. */
    private fun failBeforeSession(gen: Int, ready: UpdateRun.Ready, reason: UpdateFailure) {
        drop(ready.file)
        synchronized(lock) {
            if (gen != generation) return
            installing = null
            _state.value = UpdateRun.Failed(reason)
        }
    }

    /** Ends the install of [sessionId] as Failed, if it is still the one running. */
    private fun failInstall(sessionId: Int, reason: UpdateFailure) {
        synchronized(lock) {
            if (sessionId == NO_SESSION || sessionId != session || _state.value != UpdateRun.Installing) return
            generation++
            endSession()
            _state.value = UpdateRun.Failed(reason)
        }
    }

    /** Under [lock]: abandons the running session, stops its timeout and drops its file. */
    private fun endSession() {
        timeout?.cancel()
        timeout = null
        val id = session
        session = NO_SESSION
        if (id != NO_SESSION) scope.launch(io) { platform.abandon(id) }
        installing?.file?.let(::drop)
        installing = null
    }

    /** Deletes an update file and its run folder. */
    private fun drop(file: File) {
        file.delete()
        file.parentFile?.takeIf { it.name.startsWith(RUN_PREFIX) }?.deleteRecursively()
    }

    /** The install status receiver's answer for [sessionId]. Answers for any other session are ignored. */
    fun onInstallResult(sessionId: Int, outcome: InstallOutcome) {
        synchronized(lock) {
            if (sessionId == NO_SESSION || sessionId != session || _state.value != UpdateRun.Installing) return
            session = NO_SESSION
            timeout?.cancel()
            timeout = null
            val ready = installing
            installing = null
            _state.value = when (outcome) {
                InstallOutcome.Success -> UpdateRun.Installed
                InstallOutcome.Aborted -> if (ready != null) UpdateRun.Failed(UpdateFailure.Cancelled, ready) else UpdateRun.Idle
                is InstallOutcome.Failure -> UpdateRun.Failed(outcome.reason, ready)
            }
        }
    }

    private fun set(gen: Int, s: UpdateRun) {
        synchronized(lock) { if (gen == generation) _state.value = if (quiet && s is UpdateRun.Failed) UpdateRun.Idle else s }
    }

    private suspend fun download(gen: Int, url: String, release: AppRelease) {
        val name = "${AppIdentity.APP_NAME}-${release.versionName}.apk"
        val here = earlier.await().firstOrNull { it.name == name && it.exists() }
        if (here != null && runCatching { verifyFile(here, release) }.getOrDefault(UpdateFailure.Damaged) == null) {
            synchronized(lock) { if (gen == generation) _state.value = UpdateRun.Ready(here, release) }
            return
        }
        if (!fetch) return set(gen, UpdateRun.Idle)
        val runDir = File(dir, "$RUN_PREFIX$gen")
        val part = File(runDir, "$name.part")
        val apk = File(runDir, name)
        var kept = false
        var failure: UpdateFailure? = null
        var c: Call? = null
        try {
            dir.mkdirs()
            dir.listFiles()?.forEach { it.deleteRecursively() } // one update at a time: older runs go
            runDir.mkdirs()
            if (release.apkSize > 0 && freeBytes(dir) in 1 until release.apkSize + SPACE_MARGIN) throw Stop(UpdateFailure.Storage)
            val newCall = client.newCall(Request.Builder().url(url).build())
            c = newCall
            synchronized(lock) { if (gen == generation) call = newCall else return }
            newCall.execute().use { r -> save(gen, r, release, part) }
            if (!part.renameTo(apk)) throw IOException("rename failed")
            verifyFile(apk, release)?.let { throw Stop(it) }
            synchronized(lock) {
                if (gen == generation) {
                    _state.value = UpdateRun.Ready(apk, release)
                    kept = true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Stop) {
            failure = e.reason
        } catch (e: UntrustedHop) {
            failure = UpdateFailure.Untrusted
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive() // a cancel closes the socket: that is not a network failure
            failure = if (freeBytes(dir) in 1 until SPACE_MARGIN) UpdateFailure.Storage else UpdateFailure.Network
        } finally {
            synchronized(lock) { if (call === c) call = null }
            part.delete()
            if (!kept) runDir.deleteRecursively() // this run's folder only
        }
        // Set after the files are gone, so a failed state never has a file behind it.
        failure?.let { set(gen, UpdateRun.Failed(it)) }
    }

    private suspend fun save(gen: Int, r: Response, release: AppRelease, part: File) {
        if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
        val body = r.body
        val total = if (release.apkSize > 0) release.apkSize else body.contentLength().takeIf { it > 0 } ?: -1
        val limit = if (release.apkSize > 0) release.apkSize else MAX_APK_BYTES
        var bytes = 0L
        var lastEmit = 0L
        set(gen, UpdateRun.Downloading(0, total))
        body.byteStream().use { input ->
            part.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buf)
                    if (n < 0) break
                    bytes += n
                    if (bytes > limit) throw Stop(UpdateFailure.Damaged)
                    out.write(buf, 0, n)
                    val now = System.nanoTime() / 1_000_000
                    if (now - lastEmit >= EMIT_MS) {
                        lastEmit = now
                        set(gen, UpdateRun.Downloading(bytes, total))
                    }
                }
            }
        }
        if (release.apkSize > 0 && bytes != release.apkSize) throw Stop(UpdateFailure.Damaged)
        set(gen, UpdateRun.Downloading(bytes, total))
    }

    /** Hash, then what the platform reads from the APK. An unreadable APK has no package and no certificates, so it fails. */
    private fun verifyFile(file: File, release: AppRelease): UpdateFailure? {
        val sha = sha256Hex(file)
        val facts = if (release.sha256 != null && sha.equals(release.sha256, ignoreCase = true)) platform.inspect(file) else null
        val f = facts ?: ApkFacts(null, -1, emptySet())
        return verifyUpdate(sha, release.sha256, f.certDigests, platform.ownCertDigests(), f.packageName, f.versionCode, currentVersionCode)
    }

    private class Stop(val reason: UpdateFailure) : Exception(reason.message)

    companion object {
        const val NO_SESSION = -1
        const val INSTALL_TIMEOUT_MS = 2 * 60 * 1000L
        private const val RUN_PREFIX = "run-"
        private const val MAX_APK_BYTES = 200L * 1024 * 1024
        private const val SPACE_MARGIN = 20L * 1024 * 1024
        private const val EMIT_MS = 200L
    }
}

/** Lower-case hex SHA-256 of a file. */
fun sha256Hex(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            md.update(buf, 0, n)
        }
    }
    return md.digest().toHex()
}

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/** Thrown by [TrustedHops]; an IOException so OkHttp ends the call cleanly. */
internal class UntrustedHop(url: String) : IOException("untrusted download host: $url")

/**
 * Every request of a download, redirects included, must go to github.com or GitHub's download hosts over https
 * (or to the debug test base). The hash check would catch a swapped file anyway; this keeps the bytes from coming from elsewhere.
 */
internal class TrustedHops(private val testBase: String?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val u = chain.request().url
        if (!isTrustedHop(u, testBase)) throw UntrustedHop(u.toString())
        return chain.proceed(chain.request())
    }
}

/** One request of a download: https github.com or *.githubusercontent.com on 443, or the debug test base's host and port. */
internal fun isTrustedHop(u: HttpUrl, testBase: String?): Boolean {
    val github = u.scheme == "https" && u.port == 443 &&
        (u.host == "github.com" || u.host == "githubusercontent.com" || u.host.endsWith(".githubusercontent.com"))
    val test = testBase?.takeIf(::isLoopbackBase)?.toHttpUrlOrNull()?.let {
        u.scheme == it.scheme && u.host == it.host && u.port == it.port
    } ?: false
    return github || test
}
