package app.pokihelp.core.data.update

import app.pokihelp.core.data.Fetcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val PREFIX = "https://github.com/cma-uplink/PokiHelp/releases/download/"

private fun releaseJson(
    tag: String = "v0.3.0",
    assetName: String = "Bitto-0.3.0.apk",
    url: String = "${PREFIX}v0.3.0/Bitto-0.3.0.apk",
    page: String = "https://github.com/cma-uplink/PokiHelp/releases/tag/v0.3.0",
    draft: Boolean = false,
    prerelease: Boolean = false,
) = """{"tag_name":"$tag","html_url":"$page","body":"- New calc\n","draft":$draft,"prerelease":$prerelease,
  "assets":[{"name":"$assetName","browser_download_url":"$url","size":1234,"digest":"sha256:ABCDEF"}]}"""

class AppUpdateCheckerTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun versionCodes() {
        assertEquals(200, versionCodeOf("v0.2.0"))
        assertEquals(10203, versionCodeOf("1.2.3"))
        assertNull(versionCodeOf("v1.2"))
        assertNull(versionCodeOf("v1.100.0"))
        assertNull(versionCodeOf("latest"))
    }

    @Test fun parsesRelease() {
        val r = parseRelease(releaseJson())!!
        assertEquals("0.3.0", r.versionName)
        assertEquals(300, r.versionCode)
        assertEquals("- New calc", r.notes)
        assertEquals("https://github.com/cma-uplink/PokiHelp/releases/tag/v0.3.0", r.pageUrl)
    }

    @Test fun rejectsUnsafeOrUnusableReleases() {
        assertNull(parseRelease(releaseJson(draft = true)))
        assertNull(parseRelease(releaseJson(prerelease = true)))
        assertNull(parseRelease(releaseJson(assetName = "notes.txt")))
        assertNull(parseRelease("not json"))
    }

    @Test fun refusesADownloadPageOutsideTheRepo() {
        for (page in listOf(
            "https://evil.example/cma-uplink/PokiHelp/releases/tag/v0.3.0",
            "http://github.com/cma-uplink/PokiHelp/releases/tag/v0.3.0",
            "https://github.com/someone/PokiHelp/releases/tag/v0.3.0",
            "https://github.com/cma-uplink/PokiHelp/issues/1",
            "https://github.com/cma-uplink/PokiHelp/releases/../../other/repo",
            "https://github.com/cma-uplink/PokiHelp/releases/%2e%2e/%2e%2e/x",
            "https://github.com:8443/cma-uplink/PokiHelp/releases/tag/v0.3.0",
            "https://github.com/cma-uplink/PokiHelp/releases",
            "",
        )) assertNull(page, parseRelease(releaseJson(page = page)))
        assertNull(parseRelease(releaseJson().replace(Regex(""""html_url":"[^"]*","""), ""))) // no page at all
    }

    private fun checker(body: String?, current: Int = 200, now: Long = 1_000_000L, calls: IntArray = IntArray(1)) =
        AppUpdateChecker(
            fetcher = Fetcher { calls[0]++; body },
            url = "u", currentVersionCode = current, dir = tmp.root, now = { now },
        )

    @Test fun availableWhenNewer() = runTest {
        assertTrue(checker(releaseJson()).check(force = true) is AppUpdateResult.Available)
    }

    @Test fun upToDateWhenSameOrOlder() = runTest {
        assertEquals(AppUpdateResult.UpToDate, checker(releaseJson(), current = 300).check(force = true))
        assertEquals(AppUpdateResult.UpToDate, checker(releaseJson(), current = 400).check(force = true))
    }

    @Test fun failedWhenOfflineOrGarbage() = runTest {
        assertEquals(AppUpdateResult.Failed, checker(null).check(force = true))
        assertEquals(AppUpdateResult.Failed, checker("garbage").check(force = true))
    }

    @Test fun throttledCheckReusesCachedRelease() = runTest {
        val calls = IntArray(1)
        checker(releaseJson(), calls = calls).check(force = false)
        val again = checker(releaseJson(), now = 1_000_000L + 60_000, calls = calls).check(force = false)
        assertEquals(1, calls[0])
        assertTrue(again is AppUpdateResult.Available)
    }

    @Test fun futureStampDoesNotBlock() = runTest {
        java.io.File(tmp.root, "app_update_check.txt").writeText((1_000_000L + 10_000_000L).toString())
        java.io.File(tmp.root, "app_release.json").writeText(releaseJson())
        val calls = IntArray(1)
        checker(releaseJson(), calls = calls).check(force = false)
        assertEquals(1, calls[0])
    }

    private val updateJson = """{"versionName":"0.3.0","versionCode":300,"notes":"- New calc","apkUrl":"${PREFIX}v0.3.0/Wardeko-0.3.0.apk","apkSize":1234,"sha256":"${"ab".repeat(32)}"}"""

    private fun twoSource(json: String?, api: String?, calls: MutableList<String> = mutableListOf()) = AppUpdateChecker(
        fetcher = Fetcher { calls += it; if (it == "json") json else api },
        url = "api", updateJsonUrl = "json", currentVersionCode = 200, dir = tmp.root, now = { 1_000_000L },
    )

    @Test fun parsesUpdateJson() = runTest {
        val calls = mutableListOf<String>()
        val r = (twoSource(updateJson, releaseJson(), calls).check(force = true) as AppUpdateResult.Available).release
        assertEquals(listOf("json"), calls)
        assertEquals("0.3.0", r.versionName)
        assertEquals(300, r.versionCode)
        assertEquals("${PREFIX}v0.3.0/Wardeko-0.3.0.apk", r.apkUrl)
        assertEquals(1234L, r.apkSize)
        assertEquals("ab".repeat(32), r.sha256)
        assertEquals("https://github.com/cma-uplink/PokiHelp/releases/tag/v0.3.0", r.pageUrl)
    }

    @Test fun untrustedApkUrlBecomesNull() = runTest {
        val bad = updateJson.replace("github.com/cma-uplink", "evil.example/cma-uplink")
        val r = (twoSource(bad, null).check(force = true) as AppUpdateResult.Available).release
        assertNull(r.apkUrl)
        assertNull(r.sha256)
        assertEquals(0L, r.apkSize)
    }

    @Test fun forbiddenUpdateJsonFallsBackToTheApi() = runTest {
        val calls = mutableListOf<String>()
        val r = (twoSource(null, releaseJson(), calls).check(force = true) as AppUpdateResult.Available).release // 403 -> null body
        assertEquals(listOf("json", "api"), calls)
        assertEquals("0.3.0", r.versionName)
    }

    @Test fun garbageUpdateJsonFallsBackToTheApi() = runTest {
        assertTrue(twoSource("<html>", releaseJson()).check(force = true) is AppUpdateResult.Available)
        assertTrue(twoSource(updateJson.replace("300", "999"), releaseJson()).check(force = true) is AppUpdateResult.Available)
    }

    @Test fun bothFailingIsFailed() = runTest {
        assertEquals(AppUpdateResult.Failed, twoSource(null, null).check(force = true))
    }

    @Test fun cachedUpdateJsonIsReused() = runTest {
        val calls = mutableListOf<String>()
        twoSource(updateJson, null, calls).check(force = true)
        assertTrue(twoSource(null, null, calls).check(force = false) is AppUpdateResult.Available)
        assertEquals(1, calls.size)
    }
}
