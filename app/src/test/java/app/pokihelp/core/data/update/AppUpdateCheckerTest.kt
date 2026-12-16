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
    assetName: String = "14bit-Arena-0.3.0.apk",
    url: String = "${PREFIX}v0.3.0/14bit-Arena-0.3.0.apk",
    digest: String? = "sha256:ABCDEF",
    draft: Boolean = false,
    prerelease: Boolean = false,
) = """{"tag_name":"$tag","body":"- New calc\n","draft":$draft,"prerelease":$prerelease,
  "assets":[{"name":"$assetName","browser_download_url":"$url","size":1234${digest?.let { ",\"digest\":\"$it\"" } ?: ""}}]}"""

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
        assertEquals(1234L, r.apkSize)
        assertEquals("abcdef", r.sha256)
    }

    @Test fun rejectsUnsafeOrUnusableReleases() {
        assertNull(parseRelease(releaseJson(draft = true)))
        assertNull(parseRelease(releaseJson(prerelease = true)))
        assertNull(parseRelease(releaseJson(assetName = "notes.txt")))
        assertNull(parseRelease(releaseJson(url = "https://evil.example/14bit-Arena.apk")))
        assertNull(parseRelease("not json"))
        assertNull(parseRelease(releaseJson(digest = "md5:123"))?.sha256)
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
}
