package app.pokihelp.core.data.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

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
        val committed = mutableListOf<File>()
        override fun inspect(file: File) = facts
        override fun ownCertDigests() = setOf("ours")
        override fun canInstall() = allowed
        override fun commit(file: File, release: AppRelease): Int { committed += file; return 42 }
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

    private fun updater(platform: ApkPlatform = FakePlatform(), client: OkHttpClient = client()) =
        ApkUpdater(client, dir, currentVersionCode = 1700, platform = platform, scope = scope, testBase = null)

    private fun ApkUpdater.settle(): UpdateRun = runBlocking {
        withTimeout(10_000) { state.first { it !is UpdateRun.Downloading && it != UpdateRun.Installing } }
    }

    private fun waitForEmptyDir() = runBlocking {
        withTimeout(5_000) { while (dir.listFiles().orEmpty().isNotEmpty()) kotlinx.coroutines.delay(20) }
    }

    private fun awaitCommit(platform: FakePlatform) {
        runBlocking { withTimeout(5_000) { while (platform.committed.isEmpty()) kotlinx.coroutines.delay(10) } }
        Thread.sleep(100) // the commit returns, then the updater records its session
    }

    @Test fun aGoodDownloadIsReadyAndInstalls() {
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        val ready = u.settle() as UpdateRun.Ready
        assertEquals("Wardeko-0.18.0.apk", ready.file.name)
        assertEquals(listOf(ready.file), dir.listFiles()!!.toList()) // no .part left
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
            assertEquals(expected.toString(), emptyList<File>(), dir.listFiles().orEmpty().toList())
            assertFalse(u.install())
            assertTrue(platform.committed.isEmpty())
        }
    }

    @Test fun aWrongHashIsDeleted() {
        val u = updater()
        u.start(release(sha = "0".repeat(64)))
        assertEquals(UpdateRun.Failed(UpdateFailure.HashMismatch), u.settle())
        assertEquals(emptyList<File>(), dir.listFiles().orEmpty().toList())
    }

    @Test fun aShortOrLongFileIsDamaged() {
        val short = updater(client = client(bytes = apk.copyOf(1000)))
        short.start(release())
        assertEquals(UpdateRun.Failed(UpdateFailure.Damaged), short.settle())
        val long = updater(client = client(bytes = apk + byteArrayOf(1)))
        long.start(release())
        assertEquals(UpdateRun.Failed(UpdateFailure.Damaged), long.settle())
        assertEquals(emptyList<File>(), dir.listFiles().orEmpty().toList())
    }

    @Test fun anHttpErrorIsANetworkFailureWithNoFile() {
        val u = updater(client = client(code = 404))
        u.start(release())
        assertEquals(UpdateRun.Failed(UpdateFailure.Network), u.settle())
        assertEquals(emptyList<File>(), dir.listFiles().orEmpty().toList())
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
        waitForEmptyDir()
        Thread.sleep(100)
        assertEquals(UpdateRun.Idle, u.state.value) // the stopped run never writes a late state
    }

    @Test fun backingOutOfTheConfirmScreenKeepsTheFileReady() {
        val platform = FakePlatform()
        val u = updater(platform)
        u.start(release())
        val ready = u.settle() as UpdateRun.Ready
        assertTrue(u.install())
        awaitCommit(platform)
        u.onInstallResult(42, InstallOutcome.Aborted)
        assertEquals(ready, u.state.value)
        assertTrue(ready.file.exists())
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
        assertTrue(platform.committed.isEmpty())
        assertFalse(ready.file.exists())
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
        assertEquals("Wardeko updated to 0.18.0. Tap to open", updatedText("0.18.0"))
    }
}
