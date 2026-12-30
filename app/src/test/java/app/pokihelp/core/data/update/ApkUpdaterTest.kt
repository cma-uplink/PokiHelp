package app.pokihelp.core.data.update

import app.pokihelp.AppIdentity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The download, verify and install steps with a fake network and a fake PackageManager (review focus 1). */
class ApkUpdaterTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After fun tearDown() = scope.cancel()

    private val apk = ByteArray(300_000) { (it % 251).toByte() }
    private val apkSha = MessageDigest.getInstance("SHA-256").digest(apk).toHex()
    private val url = "https://github.com/cma-uplink/PokiHelp/releases/download/v0.18.0/Wardeko-0.18.0.apk"
    private fun release(sha: String? = apkSha, size: Long = apk.size.toLong(), apkUrl: String? = url) =
        AppRelease("0.18.0", 1800, "", "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.18.0", apkUrl, size, sha)

    private class FakePlatform(var facts: ApkFacts? = ApkFacts("app.pokihelp", 1800, setOf("ours")), var allowed: Boolean = true) : ApkPlatform {
        val opened = mutableListOf<File>()
        val committed = CopyOnWriteArrayList<Int>()
        val abandoned = CopyOnWriteArrayList<Int>()
        val commitCalled = CountDownLatch(1)
        /** Runs inside commit(), before it returns: a status that arrives that early. */
        var duringCommit: (Int) -> Unit = {}
        override fun inspect(file: File) = facts
        override fun ownCertDigests() = setOf("ours")
        override fun canInstall() = allowed
        override fun openSession(file: File): Int { opened += file; return 42 }
        override fun commit(sessionId: Int) {
            committed += sessionId
            duringCommit(sessionId)
            commitCalled.countDown()
        }
        override fun abandon(sessionId: Int) { abandoned += sessionId }
    }

    /** Answers every call without a network: [code], and a body that is [bytes] (read slowly when [slow]). */
    private fun client(code: Int = 200, bytes: ByteArray = apk, slow: Boolean = false) = OkHttpClient.Builder()
        .addInterceptor(Interceptor { chain ->
            val body: ResponseBody = if (!slow) bytes.toResponseBody("application/octet-stream".toMediaType()) else object : ResponseBody() {
                override fun contentType() = null
                override fun contentLength() = bytes.size.toLong()
                override fun source(): BufferedSource = object : Source {
                    var at = 0
                    override fun read(sink: Buffer, byteCount: Long): Long {
                        if (at >= bytes.size) return -1
                        Thread.sleep(5)
                        val n = minOf(1000, bytes.size - at)
                        sink.write(bytes, at, n)
                        at += n
                        return n.toLong()
                    }
                    override fun timeout() = Timeout.NONE
                    override fun close() = Unit
                }.buffer()
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("x").body(body).build()
        })
        .build()

    private val dir get() = File(tmp.root, "updates")

    private fun updater(platform: ApkPlatform = FakePlatform(), client: OkHttpClient = client(), installTimeoutMs: Long = 60_000) =
        ApkUpdater(client, dir, currentVersionCode = 1700, platform = platform, scope = scope, testBase = null, installTimeoutMs = installTimeoutMs)

    /** Every file under the updates folder, run folders included. */
    private fun files(): List<File> = dir.walkTopDown().filter { it.isFile }.toList()

    private fun ApkUpdater.settle(): UpdateRun = runBlocking {
        withTimeout(10_000) { state.first { it !is UpdateRun.Downloading && it != UpdateRun.Installing } }
    }

    private fun waitForNoFiles() = runBlocking {
        withTimeout(5_000) { while (files().isNotEmpty()) kotlinx.coroutines.delay(20) }
    }

    /** The session id is recorded before commit(), so once commit has run every status for it counts. */
    private fun awaitCommit(platform: FakePlatform) = assertTrue(platform.commitCalled.await(5, TimeUnit.SECONDS))

    private fun ApkUpdater.awaitState(want: (UpdateRun) -> Boolean): UpdateRun = runBlocking { withTimeout(5_000) { state.first(want) } }

    @Test fun aGoodDownloadIsReadyAndInstalls() {
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        val ready = u.settle() as UpdateRun.Ready
        assertEquals("Wardeko-0.18.0.apk", ready.file.name)
        assertEquals(listOf(ready.file), files()) // no .part left
        assertTrue(u.install())
        awaitCommit(platform)
        assertEquals(UpdateRun.Installing, u.state.value)
        u.onInstallResult(7, InstallOutcome.Success) // another session: ignored
        assertEquals(UpdateRun.Installing, u.state.value)
        u.onInstallResult(42, InstallOutcome.Success)
        assertEquals(UpdateRun.Installed, u.state.value)
    }

    @Test fun aForgedFileIsDeletedAndNeverInstalled() {
        for ((facts, expected) in listOf(
            ApkFacts("app.pokihelp", 1800, setOf("theirs")) to UpdateFailure.CertMismatch,
            ApkFacts("app.evil", 1800, setOf("ours")) to UpdateFailure.PackageMismatch,
            ApkFacts("app.pokihelp", 1700, setOf("ours")) to UpdateFailure.NotNewer,
            null to UpdateFailure.CertMismatch, // not a readable APK
        )) {
            val platform = FakePlatform(facts)
            val u = updater(platform)
            u.start(release())
            assertEquals(UpdateRun.Failed(expected), u.settle())
            assertEquals(expected.toString(), emptyList<File>(), files())
            assertFalse(u.install())
            assertTrue(platform.opened.isEmpty())
        }
    }

    @Test fun aWrongHashIsDeleted() {
        val u = updater()
        u.start(release(sha = "0".repeat(64)))
        assertEquals(UpdateRun.Failed(UpdateFailure.HashMismatch), u.settle())
        assertEquals(emptyList<File>(), files())
    }

    @Test fun aShortOrLongFileIsDamaged() {
        val short = updater(client = client(bytes = apk.copyOf(1000)))
        short.start(release())
        assertEquals(UpdateRun.Failed(UpdateFailure.Damaged), short.settle())
        val long = updater(client = client(bytes = apk + byteArrayOf(1)))
        long.start(release())
        assertEquals(UpdateRun.Failed(UpdateFailure.Damaged), long.settle())
        assertEquals(emptyList<File>(), files())
    }

    @Test fun anHttpErrorIsANetworkFailureWithNoFile() {
        val u = updater(client = client(code = 404))
        u.start(release())
        assertEquals(UpdateRun.Failed(UpdateFailure.Network), u.settle())
        assertEquals(emptyList<File>(), files())
    }

    @Test fun noLinkOrNoHashNeverDownloads() {
        val u = updater()
        u.start(release(apkUrl = null))
        assertEquals(UpdateRun.Failed(UpdateFailure.NoDownload), u.state.value)
        u.start(release(apkUrl = "https://evil.example/Wardeko.apk"))
        assertEquals(UpdateRun.Failed(UpdateFailure.NoDownload), u.state.value)
        u.start(release(sha = null))
        assertEquals(UpdateRun.Failed(UpdateFailure.NoChecksum), u.state.value)
    }

    @Test fun cancelStopsTheDownloadAndDeletesThePart() {
        val u = updater(client = client(slow = true))
        u.start(release())
        runBlocking { withTimeout(5_000) { u.state.first { it is UpdateRun.Downloading && it.bytes > 0 } } }
        val d = u.state.value as UpdateRun.Downloading
        assertEquals(apk.size.toLong(), d.total)
        u.cancel()
        assertEquals(UpdateRun.Idle, u.state.value)
        waitForNoFiles()
        Thread.sleep(100)
        assertEquals(UpdateRun.Idle, u.state.value) // the stopped run never writes a late state
    }

    @Test fun backingOutOfTheConfirmScreenFailsAsCancelledAndKeepsTheFile() {
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        val ready = u.settle() as UpdateRun.Ready
        assertTrue(u.install())
        awaitCommit(platform)
        u.onInstallResult(42, InstallOutcome.Aborted)
        assertEquals(UpdateRun.Failed(UpdateFailure.Cancelled, ready), u.state.value)
        assertTrue(ready.file.exists())
    }

    @Test fun aRejectedInstallFailsWithTheReasonAndTryAgainInstallsWithoutDownloading() {
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        val ready = u.settle() as UpdateRun.Ready
        assertTrue(u.install())
        awaitCommit(platform)
        u.onInstallResult(42, InstallOutcome.Failure(UpdateFailure.InstallFailed("INSTALL_FAILED_VERIFICATION_FAILURE")))
        assertEquals(UpdateRun.Failed(UpdateFailure.InstallFailed("INSTALL_FAILED_VERIFICATION_FAILURE"), ready), u.state.value)
        assertTrue(ready.file.exists())
        u.start(release()) // Try again
        u.awaitState { it == UpdateRun.Installing }
        runBlocking { withTimeout(5_000) { while (platform.committed.size < 2) kotlinx.coroutines.delay(10) } }
        assertEquals(listOf(ready.file, ready.file), platform.opened.toList()) // the same verified file, no second download
    }

    @Test fun cancelAfterARejectedInstallDropsTheKeptFile() {
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        val ready = u.settle() as UpdateRun.Ready
        assertTrue(u.install())
        awaitCommit(platform)
        u.onInstallResult(42, InstallOutcome.Aborted)
        u.cancel()
        assertEquals(UpdateRun.Idle, u.state.value)
        assertFalse(ready.file.exists())
    }

    @Test fun withoutInstallPermissionNothingChanges() {
        val platform = FakePlatform(allowed = false)
        val u = updater(platform)
        u.start(release())
        val ready = u.settle()
        assertFalse(u.install())
        assertEquals(ready, u.state.value)
    }

    @Test fun aFileChangedAfterDownloadIsCaughtBeforeTheSession() {
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        val ready = u.settle() as UpdateRun.Ready
        ready.file.writeBytes(byteArrayOf(1, 2, 3))
        assertTrue(u.install())
        assertEquals(UpdateRun.Failed(UpdateFailure.HashMismatch), u.settle())
        assertTrue(platform.opened.isEmpty())
        assertFalse(ready.file.exists())
    }

    @Test fun aStatusThatArrivesBeforeCommitReturnsCounts() {
        val platform = FakePlatform()
        val u = updater(platform)
        platform.duringCommit = { id -> u.onInstallResult(id, InstallOutcome.Success) }
        u.start(release())
        u.settle()
        assertTrue(u.install())
        assertEquals(UpdateRun.Installed, u.awaitState { it == UpdateRun.Installed })
        assertEquals(listOf(42), platform.committed.toList())
    }

    @Test fun anInstallThatHearsNothingTimesOutAndAbandonsItsSession() {
        val platform = FakePlatform()
        val u = updater(platform, installTimeoutMs = 50)
        u.start(release())
        u.settle()
        assertTrue(u.install())
        val failed = u.awaitState { it is UpdateRun.Failed } as UpdateRun.Failed
        assertTrue(failed.reason is UpdateFailure.InstallFailed)
        runBlocking { withTimeout(5_000) { while (42 !in platform.abandoned) kotlinx.coroutines.delay(10) } }
        waitForNoFiles()
    }

    @Test fun cancelAbandonsAnInstallInProgress() {
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        u.settle()
        assertTrue(u.install())
        awaitCommit(platform)
        u.cancel()
        assertEquals(UpdateRun.Idle, u.state.value)
        runBlocking { withTimeout(5_000) { while (42 !in platform.abandoned) kotlinx.coroutines.delay(10) } }
        u.onInstallResult(42, InstallOutcome.Success) // a late status for the abandoned session changes nothing
        assertEquals(UpdateRun.Idle, u.state.value)
        waitForNoFiles()
    }

    @Test fun aConfirmScreenThatFailsToOpenFailsTheInstall() {
        val platform = FakePlatform()
        val u = updater(platform)
        platform.duringCommit = { id -> u.onConfirm(id, opened = false) }
        u.start(release())
        u.settle()
        assertTrue(u.install())
        val failed = u.awaitState { it is UpdateRun.Failed } as UpdateRun.Failed
        assertTrue(failed.reason is UpdateFailure.InstallFailed)
        runBlocking { withTimeout(5_000) { while (42 !in platform.abandoned) kotlinx.coroutines.delay(10) } }
    }

    @Test fun anOpenConfirmScreenStopsTheTimeout() {
        val platform = FakePlatform()
        val u = updater(platform, installTimeoutMs = 50)
        platform.duringCommit = { id -> u.onConfirm(id, opened = true) }
        u.start(release())
        u.settle()
        assertTrue(u.install())
        awaitCommit(platform)
        runBlocking { kotlinx.coroutines.delay(300) } // well past the 50 ms timeout: it must not fire
        assertEquals(UpdateRun.Installing, u.state.value)
        u.onInstallResult(42, InstallOutcome.Success)
        assertEquals(UpdateRun.Installed, u.state.value)
    }

    @Test fun aRetryRightAfterCancelKeepsItsOwnFiles() {
        val u = updater(client = client(slow = true))
        u.start(release())
        u.awaitState { it is UpdateRun.Downloading && it.bytes > 0 }
        u.cancel()
        u.start(release()) // the cancelled run is still closing
        val ready = u.settle() as UpdateRun.Ready
        assertTrue(ready.file.exists())
        assertEquals(listOf(ready.file), files())
    }

    // ---- 0.61.0: the update that gets ready by itself ----

    @Test fun aQuietDownloadIsReadyWithoutAnyoneAsking() {
        val u = updater()
        u.startQuietly(release(), fetch = true)
        assertTrue(u.settle() is UpdateRun.Ready)
    }

    @Test fun aQuietFailureSaysNothingUnlessSomeoneWatches() {
        val u = updater(client = client(code = 500))
        u.startQuietly(release(), fetch = true)
        assertEquals(UpdateRun.Idle, u.settle())
        u.start(release())
        assertEquals("asked for: it says why", UpdateRun.Failed(UpdateFailure.Network), u.settle())
        val watched = updater(client = client(slow = true, bytes = ByteArray(apk.size)))
        watched.startQuietly(release(), fetch = true)
        watched.watched()
        assertEquals(UpdateRun.Failed(UpdateFailure.HashMismatch), watched.settle())
    }

    @Test fun onMobileDataNothingIsDownloadedQuietly() {
        val u = updater(client = OkHttpClient.Builder().addInterceptor(Interceptor { error("no call may go out") }).build())
        u.startQuietly(release(), fetch = false)
        assertEquals(UpdateRun.Idle, u.settle())
    }

    @Test fun aFinishedDownloadIsThereAtTheNextLaunchWithoutDownloading() {
        updater().run { start(release()); settle() }
        val next = updater(client = OkHttpClient.Builder().addInterceptor(Interceptor { error("no call may go out") }).build())
        next.startQuietly(release(), fetch = false)
        val ready = next.settle() as UpdateRun.Ready
        assertEquals(listOf(ready.file), files())
    }

    @Test fun anInstalledUpdateLeavesNoFileBehind() {
        updater().run { start(release()); settle() }
        ApkUpdater(client(), dir, currentVersionCode = 1800, platform = FakePlatform(), scope = scope, testBase = null)
        waitForNoFiles()
    }

    @Test fun downloadsGoOnlyToGitHubHosts() {
        for (ok in listOf(
            "https://github.com/cma-uplink/PokiHelp/releases/download/v0.18.0/W.apk",
            "https://objects.githubusercontent.com/github-production-release-asset/1?x=y",
            "https://release-assets.githubusercontent.com/x",
        )) assertTrue(ok, isTrustedHop(ok.toHttpUrl(), null))
        for (bad in listOf(
            "http://objects.githubusercontent.com/x", // downgrade
            "https://evil.example/x",
            "https://githubusercontent.com.evil.example/x",
            "https://evilgithubusercontent.com/x",
            "https://objects.githubusercontent.com:8443/x",
            "http://127.0.0.1:8765/W.apk", // no test base
        )) assertFalse(bad, isTrustedHop(bad.toHttpUrl(), null))
        assertTrue(isTrustedHop("http://127.0.0.1:8765/W.apk".toHttpUrl(), "http://127.0.0.1:8765/"))
        assertFalse(isTrustedHop("http://127.0.0.1:9999/W.apk".toHttpUrl(), "http://127.0.0.1:8765/"))
        assertFalse(isTrustedHop("http://evil.example/W.apk".toHttpUrl(), "http://evil.example/")) // only a loopback base
    }

    @Test fun theRedirectFilterRunsOnEveryHop() {
        val u = updater()
        val hops = u.client.networkInterceptors.filterIsInstance<TrustedHops>()
        assertEquals(1, hops.size)
        val chain = FakeChain("https://evil.example/W.apk")
        assertThrows(UntrustedHop::class.java) { hops[0].intercept(chain.chain) }
        assertEquals(0, chain.proceeded)
        val good = FakeChain("https://objects.githubusercontent.com/x")
        hops[0].intercept(good.chain)
        assertEquals(1, good.proceeded)
    }

    /** Just enough of a network chain to call the interceptor (any other member throws): proceed() counts and answers 200. */
    private class FakeChain(url: String) {
        private val req = okhttp3.Request.Builder().url(url).build()
        var proceeded = 0
        val chain: Interceptor.Chain = java.lang.reflect.Proxy.newProxyInstance(
            Interceptor.Chain::class.java.classLoader, arrayOf(Interceptor.Chain::class.java),
        ) { _, method, args ->
            when (method.name) {
                "request" -> req
                "proceed" -> {
                    proceeded++
                    Response.Builder().request(args[0] as okhttp3.Request).protocol(Protocol.HTTP_1_1).code(200).message("ok")
                        .body(ByteArray(0).toResponseBody()).build()
                }
                else -> throw UnsupportedOperationException(method.name)
            }
        } as Interceptor.Chain
    }

    @Test fun aConfirmScreenKeepsTheInstallRunningUntilTheFinalStatus() {
        // The first update (Wardeko not yet the installer of record) can still ask: the receiver opens Android's screen.
        assertEquals(InstallStep.Confirm, installStep(android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION, null))
        assertEquals(
            InstallStep.Done(InstallOutcome.Success),
            installStep(android.content.pm.PackageInstaller.STATUS_SUCCESS, null),
        )
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        u.settle()
        assertTrue(u.install())
        awaitCommit(platform)
        assertEquals(UpdateRun.Installing, u.state.value) // while the confirm screen shows, nothing changes
        u.onInstallResult(42, InstallOutcome.Success)
        assertEquals(UpdateRun.Installed, u.state.value)
    }

    @Test fun installStatusMapping() {
        assertEquals(InstallOutcome.Success, installOutcome(android.content.pm.PackageInstaller.STATUS_SUCCESS, null))
        assertEquals(InstallOutcome.Aborted, installOutcome(android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED, null))
        assertEquals(InstallOutcome.Failure(UpdateFailure.Storage), installOutcome(android.content.pm.PackageInstaller.STATUS_FAILURE_STORAGE, null))
        assertEquals(
            InstallOutcome.Failure(UpdateFailure.InstallFailed("x")),
            installOutcome(android.content.pm.PackageInstaller.STATUS_FAILURE_CONFLICT, "x"),
        )
        assertEquals("Updated to 0.18.0", updatedTitle("0.18.0"))
        assertEquals("Tap to open ${AppIdentity.APP_NAME}.", updatedText())
    }

    @Test fun everyInstallerStatusMapsToAStepAndALine() {
        val pi = android.content.pm.PackageInstaller::class.java
        fun c(n: String) = pi.getField(n).getInt(null)
        assertEquals(InstallStep.Confirm, installStep(c("STATUS_PENDING_USER_ACTION"), null))
        assertEquals(InstallStep.Done(InstallOutcome.Success), installStep(c("STATUS_SUCCESS"), null))
        assertEquals(InstallStep.Done(InstallOutcome.Aborted), installStep(c("STATUS_FAILURE_ABORTED"), null))
        for (n in listOf("STATUS_FAILURE", "STATUS_FAILURE_BLOCKED", "STATUS_FAILURE_INVALID", "STATUS_FAILURE_CONFLICT", "STATUS_FAILURE_INCOMPATIBLE")) {
            val step = installStep(c(n), "INSTALL_FAILED_VERIFICATION_FAILURE") as InstallStep.Done
            assertEquals(n, InstallOutcome.Failure(UpdateFailure.InstallFailed("INSTALL_FAILED_VERIFICATION_FAILURE")), step.outcome)
        }
        assertEquals("Android stopped the install. Try again.", UpdateFailure.InstallFailed(null).message)
        assertEquals("Install cancelled.", UpdateFailure.Cancelled.message)
    }

    @Test fun theUpdatedNoticeOnlyFollowsAnIncrease() {
        assertTrue(shouldPostUpdated(1700, 1800))
        assertTrue(shouldPostUpdated(null, 1800))
        assertFalse(shouldPostUpdated(1800, 1800)) // a reinstall
        assertFalse(shouldPostUpdated(1900, 1800)) // a downgrade
    }
}
