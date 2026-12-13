# PokiHelp Part 2a: in-app updates, design system, app shell and Home

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship one signed APK that updates itself from GitHub Releases. It has the full PokiHelp design system, the app shell, and a working Home screen.

**Architecture:**
- A tag-triggered GitHub workflow builds a release APK signed with a permanent key and publishes it as a GitHub Release.
- The app checks the latest release, downloads the APK, verifies it, and installs it through `PackageInstaller`.
- The UI is Compose + Material 3. It follows `design/HANDOFF.md` and the reference PNGs.
- Wiring is manual through `AppContainer`. ViewModels are built with `viewModelFactory`. Preferences live in DataStore.

**Tech stack:** Kotlin, Jetpack Compose, Material 3, Navigation Compose, DataStore, Coil 3, OkHttp, kotlinx.serialization, JUnit 4. These are all already in `gradle/libs.versions.toml`.

**Spec:** `docs/superpowers/specs/2026-12-13-pokihelp-v1-design.md`. Section 13 (amendments for Part 2) is binding and overrides sections 6.3, 6.4 and 7.

## Global Constraints

- No new library dependencies. Use only the libraries already in `gradle/libs.versions.toml`.
- Fonts are bundled files in `app/src/main/res/font/`:
  - Roboto Flex and Roboto Mono, under SIL OFL 1.1.
  - Put the license text in `licenses/OFL-RobotoFlex.txt` and `licenses/OFL-RobotoMono.txt`.
- Icons are Material Symbols Rounded, converted to vector drawables in `app/src/main/res/drawable/` (Apache 2.0).
- Packages:
  - `app.pokihelp.core.designsystem`
  - `app.pokihelp.core.data` (existing)
  - `app.pokihelp.core.domain` (existing)
  - `app.pokihelp.core.data.update`
  - `app.pokihelp.feature.<name>`
- No Hilt and no Room.
- Visual source:
  - `design/HANDOFF.md` gives the exact tokens. Copy its color values verbatim.
  - The PNGs in `design/` set the layout. `design/README.md` says which design pass wins.
  - Open the relevant PNG (light and dark) before writing each screen.
- Every screen and component has `@Preview`s in light and dark.
- Accessibility:
  - WCAG AA contrast.
  - 48dp touch targets.
  - Body text at least 14sp. Nothing functional under 12sp.
  - `contentDescription` on every icon-only button.
  - Status is never shown by color alone. Always pair an icon with a word.
- Never invent game data. Data comes from `GameData`, from computations on it, or from `core/data/sample/*.json` (handoff values only). Placeholders (regulation end date, latest tournament) are clearly marked empty states.
- Disclaimer text, exact: "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."
- Signing key fingerprint (SHA-256), public: `DC:2C:07:F3:8B:F5:66:C2:C0:BD:A5:B0:31:17:BF:54:57:99:52:87:63:11:C8:DD:9B:60:F3:FF:07:1A:18:69`.
- The local keystore is in `C:/Claude Projects/PokiHelp-signing/`:
  - `pokihelp-release.p12`, alias `pokihelp`.
  - The password is on the `Store password:` line of `KEY-INFO.txt`.
  - Never print the password, commit it, or copy the keystore into the repo.
- Releases repo: `cma-uplink/PokiHelp`. The latest-release API URL is `https://api.github.com/repos/cma-uplink/PokiHelp/releases/latest`.
- Version: `versionCode = major*10000 + minor*100 + patch`. This plan ships `0.2.0`, which is versionCode 200.
- Local environment:
  - Always set `JAVA_HOME=C:/Java/jdk-17`. The `java` on PATH is 1.8.
  - Android SDK: `C:/Android/Sdk`.
  - Emulator: use the existing AVD `cma_16` only. Never create, modify, wipe or delete AVDs.
  - You may install and uninstall `app.pokihelp` on the emulator.
- Commits:
  - Plain English messages ending with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
  - Never push. Never create tags.
- Each task runs `./gradlew testDebugUnitTest assembleDebug` before committing. Tasks that touch release config also run `assembleRelease`.

---

### Task 1: Versioning, release signing and the release workflow

**Files:**
- Modify: `app/build.gradle.kts`
- Create: `.github/workflows/release.yml`
- Create: `CHANGELOG.md`

**Interfaces:**
- Produces:
  - `BuildConfig.VERSION_CODE` and `BuildConfig.VERSION_NAME` (standard).
  - `BuildConfig.UPDATER_ENABLED: Boolean`: true in release, false in debug.
  - `BuildConfig.RELEASES_URL: String`.

- [ ] **Step 1: Version from one string.** At the top of `app/build.gradle.kts`, after `plugins {}`:

```kotlin
// Bump this to publish an in-app update; the release tag must be "v" + this value.
val appVersionName = "0.2.0"
val appVersionCode = appVersionName.split(".").map(String::toInt).let { (a, b, c) ->
    require(b in 0..99 && c in 0..99) { "minor and patch must be 0..99" }
    a * 10000 + b * 100 + c
}
```

In `defaultConfig`, set `versionCode = appVersionCode` and `versionName = appVersionName`. Add:

```kotlin
buildConfigField(
    "String", "RELEASES_URL",
    "\"https://api.github.com/repos/cma-uplink/PokiHelp/releases/latest\""
)
```

- [ ] **Step 2: Release signing from environment variables.** Inside `android {}`:

```kotlin
val keystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")
signingConfigs {
    if (keystorePath != null) create("release") {
        storeFile = file(keystorePath)
        storeType = "pkcs12"
        storePassword = System.getenv("SIGNING_STORE_PASSWORD")
        keyAlias = System.getenv("SIGNING_KEY_ALIAS")
        keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
    }
}
buildTypes {
    debug {
        buildConfigField("boolean", "UPDATER_ENABLED", "false")
    }
    release {
        isMinifyEnabled = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        buildConfigField("boolean", "UPDATER_ENABLED", "true")
        // Unsigned when no key is provided (CI test builds); the release workflow always provides one.
        if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
    }
}
```

Replace the existing `buildTypes` block with this. Keep everything else.

- [ ] **Step 3: R8 rules.** Make sure `app/proguard-rules.pro` keeps the kotlinx.serialization classes. Most rules ship with the library. Add only what a failing release run proves is needed. For example, `-keepclassmembers` rules for `@Serializable` classes in `app.pokihelp.**`:

```
-keep,includedescriptorclasses class app.pokihelp.**$$serializer { *; }
-keepclassmembers class app.pokihelp.** { *** Companion; }
-keepclasseswithmembers class app.pokihelp.** { kotlinx.serialization.KSerializer serializer(...); }
```

- [ ] **Step 4: `CHANGELOG.md`.** The release workflow uses the section under each `## <version>` heading as the release notes.

```markdown
# Changelog

## 0.2.0
- New look: PokiHelp design system, light and dark themes, dynamic color.
- Home screen: search everything, regulation card, meta snapshot, daily type quiz, learn topics.
- In-app updates: new versions download and install from inside the app.
```

- [ ] **Step 5: `.github/workflows/release.yml`.** Pin actions to the same SHAs used in `app.yml`. Pass every `${{ }}` value through `env:`, never inline in `run:`.

```yaml
name: Release
on:
  push:
    tags: ['v*.*.*']
permissions:
  contents: write
jobs:
  release:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7.0.1
        with:
          persist-credentials: false
      - uses: actions/setup-java@d1374f8ac74474200d16ef8ecee22c7ae7a51880 # v6.3.0
        with:
          distribution: temurin
          java-version: 17
      - name: Install Android platform 37.1
        run: yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "platforms;android-37.1" > /dev/null
      - uses: gradle/actions/setup-gradle@e8fca55a592a1b6a1217db26eec54c8faaf5aceb # v6.5.0
      - name: Check tag matches versionName
        env:
          TAG: ${{ github.ref_name }}
        run: |
          V=$(sed -n 's/^val appVersionName = "\(.*\)"$/\1/p' app/build.gradle.kts)
          if [ "$TAG" != "v$V" ]; then echo "Tag $TAG does not match versionName $V"; exit 1; fi
          grep -q "^## $V\$" CHANGELOG.md || { echo "CHANGELOG.md has no '## $V' section"; exit 1; }
      - name: Decode signing key
        env:
          SIGNING_KEYSTORE_BASE64: ${{ secrets.SIGNING_KEYSTORE_BASE64 }}
        run: printf '%s' "$SIGNING_KEYSTORE_BASE64" | base64 -d > "$RUNNER_TEMP/release.p12"
      - name: Test and build signed release
        env:
          SIGNING_STORE_PASSWORD: ${{ secrets.SIGNING_STORE_PASSWORD }}
          SIGNING_KEY_ALIAS: ${{ secrets.SIGNING_KEY_ALIAS }}
          SIGNING_KEY_PASSWORD: ${{ secrets.SIGNING_KEY_PASSWORD }}
        run: SIGNING_KEYSTORE_PATH="$RUNNER_TEMP/release.p12" ./gradlew testReleaseUnitTest assembleRelease
      - name: Verify signing certificate
        run: |
          APKSIGNER="$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)/apksigner"
          "$APKSIGNER" verify --print-certs app/build/outputs/apk/release/app-release.apk | tee certs.txt
          grep -qi "SHA-256 digest: dc2c07f38bf566c2c0bda5b03117bf54579952876311c8dd9b60f3ff071a1869" certs.txt
      - name: Publish GitHub release
        env:
          GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
          TAG: ${{ github.ref_name }}
          REPO: ${{ github.repository }}
        run: |
          V="${TAG#v}"
          cp app/build/outputs/apk/release/app-release.apk "PokiHelp-$V.apk"
          awk -v v="$V" '/^## /{p=($2==v); next} p' CHANGELOG.md > notes.md
          gh release create "$TAG" "PokiHelp-$V.apk" --repo "$REPO" --title "PokiHelp $V" --notes-file notes.md
          rm -f "$RUNNER_TEMP/release.p12"
```

`apksigner` prints the digest as lowercase hex with no colons. This is the global-constraint fingerprint with the colons removed. Confirm the exact output format on the local run in Step 7, and adjust the pattern if `apksigner` prints it differently.

- [ ] **Step 6: Verify the YAML parses.** Run `node -e "require('yaml').parse(require('fs').readFileSync('.github/workflows/release.yml','utf8'))"`. The `yaml` package is in `<scratchpad-dir>/node_modules`, so set `NODE_PATH` to that folder.

- [ ] **Step 7: Build a signed release locally and check it.**
  - Read the password from `KEY-INFO.txt` into a shell variable without echoing it.
  - Export `SIGNING_KEYSTORE_PATH="C:/Claude Projects/PokiHelp-signing/pokihelp-release.p12"`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_PASSWORD` and `SIGNING_KEY_ALIAS=pokihelp`.
  - Run `./gradlew assembleRelease`.
  - Run `apksigner verify --print-certs` from `C:/Android/Sdk/build-tools/<latest>`. The SHA-256 must match the fingerprint.
  - Boot `cma_16`.
  - Run `adb uninstall app.pokihelp`. A debug install has a different key, so this uninstall is expected.
  - Install the release APK, launch it, and confirm it doesn't crash: the status screen shows the data counts. This proves R8 didn't break serialization.

- [ ] **Step 8: Run tests, build, and commit.** Run `./gradlew testDebugUnitTest assembleDebug`, then commit.

---

### Task 2: App update checker (pure Kotlin)

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/data/update/AppRelease.kt`
- Create: `app/src/main/java/app/pokihelp/core/data/update/AppUpdateChecker.kt`
- Test: `app/src/test/java/app/pokihelp/core/data/update/AppUpdateCheckerTest.kt`

**Interfaces:**
- Consumes: `Fetcher` (`suspend fun fetch(url: String): String?`) and `GameJson` from `app.pokihelp.core.data`.
- Produces:
  - `data class AppRelease(versionName: String, versionCode: Int, notes: String, apkUrl: String, apkSize: Long, sha256: String?)`
  - `fun versionCodeOf(tag: String): Int?`
  - `fun parseRelease(json: String): AppRelease?`
  - `sealed interface AppUpdateResult { data class Available(val release: AppRelease); data object UpToDate; data object Failed }`
  - `class AppUpdateChecker(fetcher, url, currentVersionCode, dir, now)` with `suspend fun check(force: Boolean = false): AppUpdateResult`

- [ ] **Step 1: Write the failing tests.**

```kotlin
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
    assetName: String = "PokiHelp-0.3.0.apk",
    url: String = "${PREFIX}v0.3.0/PokiHelp-0.3.0.apk",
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
        assertNull(parseRelease(releaseJson(url = "https://evil.example/PokiHelp.apk")))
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
        val calls = IntArray(1)
        checker(releaseJson(), calls = calls).check(force = false)
        assertEquals(1, calls[0])
    }
}
```

- [ ] **Step 2: Run the tests and confirm they fail.** Command: `./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.update.*"`. Expected: compilation fails.

- [ ] **Step 3: Implement `AppRelease.kt`.**

```kotlin
package app.pokihelp.core.data.update

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Only APKs from this repo's own releases are ever downloaded (trust boundary). */
const val RELEASE_DOWNLOAD_PREFIX = "https://github.com/cma-uplink/PokiHelp/releases/download/"

data class AppRelease(
    val versionName: String,
    val versionCode: Int,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val sha256: String?,
)

@Serializable
private data class GhAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
    val size: Long = 0,
    val digest: String? = null,
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tag: String,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GhAsset> = emptyList(),
)

private val VERSION = Regex("""^v?(\d+)\.(\d+)\.(\d+)$""")

fun versionCodeOf(tag: String): Int? {
    val (a, b, c) = VERSION.matchEntire(tag.trim())?.destructured?.toList()?.map(String::toInt) ?: return null
    if (b > 99 || c > 99) return null
    return a * 10000 + b * 100 + c
}

fun parseRelease(json: String): AppRelease? {
    val r = runCatching { GameJson.decodeFromString<GhRelease>(json) }.getOrNull() ?: return null
    if (r.draft || r.prerelease) return null
    val code = versionCodeOf(r.tag) ?: return null
    val apk = r.assets.firstOrNull { it.name.endsWith(".apk") && it.url.startsWith(RELEASE_DOWNLOAD_PREFIX) }
        ?: return null
    return AppRelease(
        versionName = r.tag.trim().removePrefix("v"),
        versionCode = code,
        notes = r.body.orEmpty().trim(),
        apkUrl = apk.url,
        apkSize = apk.size,
        sha256 = apk.digest?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase(),
    )
}
```

- [ ] **Step 4: Implement `AppUpdateChecker.kt`.**

```kotlin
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
                    fetcher.fetch(url)?.also {
                        dir.mkdirs()
                        cache.writeText(it)
                        stamp.writeText(now().toString())
                    }
                }
                val release = body?.let(::parseRelease) ?: return@withContext AppUpdateResult.Failed
                if (release.versionCode > currentVersionCode) AppUpdateResult.Available(release)
                else AppUpdateResult.UpToDate
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppUpdateResult.Failed
            }
        }
    }

    companion object { const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L }
}
```

- [ ] **Step 5: Run the tests and confirm they pass.** Use the same command as Step 2. Expected: all pass.

- [ ] **Step 6: Run the full test suite and build, then commit.**

---

### Task 3: Download, verify and install, plus the update state machine

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/data/update/UpdateController.kt` (pure, testable)
- Create: `app/src/main/java/app/pokihelp/core/data/update/ApkDownloader.kt`
- Create: `app/src/main/java/app/pokihelp/core/data/update/ApkInstaller.kt` (Android)
- Create: `app/src/main/java/app/pokihelp/core/data/update/InstallResultReceiver.kt` (Android)
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/app/pokihelp/AppContainer.kt`
- Test: `app/src/test/java/app/pokihelp/core/data/update/UpdateControllerTest.kt` and `ApkDownloaderTest.kt`

**Interfaces:**
- Consumes: `AppUpdateChecker`, `AppRelease`, `AppUpdateResult` (Task 2).
- Produces:
  - `sealed interface UpdateState { Idle, Checking, UpToDate, Available(release), Downloading(release, progress: Float), Installing(release), Failed(release: AppRelease?, message: String) }`
  - `class UpdateController(enabled: Boolean, check: suspend (Boolean) -> AppUpdateResult, download: suspend (AppRelease, (Float) -> Unit) -> File, install: (File) -> Unit, scope: CoroutineScope)`. It exposes `state: StateFlow<UpdateState>`, `fun check(force: Boolean)`, `fun startUpdate()`, `fun installFailed(message: String)` and `fun dismiss()`.
  - `fun sha256Hex(file: File): String`
  - `class ApkDownloader(http: OkHttpClient, dir: File)` with `suspend fun download(release, onProgress): File`. It throws `IOException` on an HTTP error, a size mismatch or a digest mismatch.
  - `AppContainer.updates: UpdateController`

- [ ] **Step 1: Write the failing tests.**

`UpdateControllerTest`:
  - Use `StandardTestDispatcher` with `TestScope`.
  - Disabled controller: `check()` stays `Idle` and never calls the checker.
  - `Available` comes from the checker, then `startUpdate()` goes through `Downloading(p)` to `Installing`, and `install` is called with the downloaded file.
  - A download that throws `IOException("disk full")` gives `Failed(release, "Download failed: disk full")`, and `startUpdate()` from `Failed` retries.
  - `check()` with a `Failed` result from the checker gives `Failed(null, "Couldn't check for updates")`, but only when `force = true`. A silent launch check that fails returns to `Idle`, so Home doesn't show an error nobody asked for.
  - `installFailed("Install blocked")` gives `Failed(release, "Install blocked")`.

`ApkDownloaderTest`:
  - Test only `sha256Hex` on a temp file holding `"abc"`. Expected: `ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad`.
  - Network download is covered on the device in Task 8.

- [ ] **Step 2: Run the tests and confirm they fail.**

- [ ] **Step 3: Implement `UpdateController.kt`.**

```kotlin
package app.pokihelp.core.data.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    data class Installing(val release: AppRelease) : UpdateState
    data class Failed(val release: AppRelease?, val message: String) : UpdateState
}

class UpdateController(
    private val enabled: Boolean,
    private val check: suspend (force: Boolean) -> AppUpdateResult,
    private val download: suspend (AppRelease, (Float) -> Unit) -> File,
    private val install: (File) -> Unit,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    fun check(force: Boolean = false) {
        if (!enabled) return
        val s = _state.value
        if (s is UpdateState.Downloading || s is UpdateState.Installing || s is UpdateState.Checking) return
        _state.value = UpdateState.Checking
        scope.launch {
            _state.value = when (val r = check.invoke(force)) {
                is AppUpdateResult.Available -> UpdateState.Available(r.release)
                AppUpdateResult.UpToDate -> if (force) UpdateState.UpToDate else UpdateState.Idle
                AppUpdateResult.Failed -> if (force) UpdateState.Failed(null, "Couldn't check for updates") else UpdateState.Idle
            }
        }
    }

    fun startUpdate() {
        val release = when (val s = _state.value) {
            is UpdateState.Available -> s.release
            is UpdateState.Failed -> s.release ?: return check(force = true)
            else -> return
        }
        _state.value = UpdateState.Downloading(release, 0f)
        scope.launch {
            try {
                val apk = download(release) { p -> _state.value = UpdateState.Downloading(release, p) }
                _state.value = UpdateState.Installing(release)
                install(apk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UpdateState.Failed(release, "Download failed: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun installFailed(message: String) {
        val release = (_state.value as? UpdateState.Installing)?.release
        _state.value = UpdateState.Failed(release, message)
    }

    fun dismiss() { _state.value = UpdateState.Idle }
}
```

- [ ] **Step 4: Implement `ApkDownloader.kt`.**

```kotlin
package app.pokihelp.core.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest

fun sha256Hex(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) { val n = input.read(buf); if (n < 0) break; md.update(buf, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

class ApkDownloader(private val http: OkHttpClient, private val dir: File) {
    suspend fun download(release: AppRelease, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        require(release.apkUrl.startsWith(RELEASE_DOWNLOAD_PREFIX))
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() } // only one pending update at a time
        val part = File(dir, "PokiHelp-${release.versionName}.apk.part")
        http.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            val total = r.body.contentLength().takeIf { it > 0 } ?: release.apkSize
            r.body.byteStream().use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        out.write(buf, 0, n); done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
        if (release.apkSize > 0 && part.length() != release.apkSize) throw IOException("size mismatch")
        release.sha256?.let { if (sha256Hex(part) != it) { part.delete(); throw IOException("checksum mismatch") } }
        File(dir, "PokiHelp-${release.versionName}.apk").also { part.renameTo(it) }
    }
}
```

- [ ] **Step 5: Implement `ApkInstaller.kt` and `InstallResultReceiver.kt`.**

```kotlin
package app.pokihelp.core.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File

class ApkInstaller(private val context: Context) {
    fun install(apk: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(context, InstallResultReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, sessionId, intent, flags).intentSender)
        }
    }
}
```

```kotlin
package app.pokihelp.core.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import app.pokihelp.PokiHelpApp

class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // the process is replaced by the new version
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Install failed"
                (context.applicationContext as PokiHelpApp).container.updates.installFailed(msg)
            }
        }
    }
}
```

Check how `PokiHelpApp` exposes the container, and adapt `container` to the real property name.

- [ ] **Step 6: Manifest.** Inside `<manifest>`:

```xml
<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />
<uses-permission android:name="android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION" />
```

Inside `<application>`:

```xml
<receiver android:name=".core.data.update.InstallResultReceiver" android:exported="false" />
```

- [ ] **Step 7: Wire it in `AppContainer`.** Give the container an app-wide `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)`.

```kotlin
val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
private val updateChecker = AppUpdateChecker(
    fetcher = OkHttpFetcher(http), url = BuildConfig.RELEASES_URL,
    currentVersionCode = BuildConfig.VERSION_CODE, dir = File(context.filesDir, "app-update"),
)
private val downloader = ApkDownloader(http, File(context.cacheDir, "updates"))
private val installer = ApkInstaller(context)
val updates = UpdateController(
    enabled = BuildConfig.UPDATER_ENABLED,
    check = updateChecker::check,
    download = downloader::download,
    install = installer::install,
    scope = appScope,
)
```

- [ ] **Step 8: Run the focused tests, the full suite, `assembleDebug` and `assembleRelease` (unsigned), then commit.**

---

### Task 4: Design system tokens and theme

**Files:**
- Create in `app/src/main/java/app/pokihelp/core/designsystem/`:
  - `Color.kt`
  - `TypeColors.kt`
  - `Type.kt`
  - `Shape.kt`
  - `Tokens.kt` (spacing and motion)
  - `Theme.kt`
- Create: `app/src/main/res/font/roboto_flex.ttf`
- Create: `app/src/main/res/font/roboto_mono.ttf`
- Create: `licenses/OFL-RobotoFlex.txt`
- Create: `licenses/OFL-RobotoMono.txt`
- Modify: `app/src/main/AndroidManifest.xml` (theme). Add `res/values/themes.xml` with `Theme.PokiHelp`, whose parent is `android:Theme.Material.NoActionBar`. Use transparent system bars, and `windowBackground` set to `#131318` in night mode and `#FBF8FF` otherwise. `values-night/themes.xml` sets the dark background.
- Test: `app/src/test/java/app/pokihelp/core/designsystem/TypeColorsTest.kt`

**Interfaces:**
- Produces:
  - `PokiLightColors: ColorScheme` and `PokiDarkColors: ColorScheme`.
  - `data class TypeColor(chip, onChip, tint, onTint, accent: Color)`.
  - `class PokiTypeColors(private val map: Map<String, TypeColor>)` with `operator fun get(type: String): TypeColor`. Lookup is case-insensitive and falls back to `normal`.
  - `fun pokiTypeColors(dark: Boolean): PokiTypeColors` and `val LocalPokiTypeColors`.
  - `object MoveCategoryColors { Physical, Special, Status }`.
  - `val PokiTypography: Typography`, plus `val MonoFamily: FontFamily` and `val FlexFamily: FontFamily`.
  - `val PokiShapes: Shapes`, with radii chips 8dp, cells 12dp, cards 16dp, hero 28dp.
  - `object Spacing { xs=4.dp, sm=8.dp, md=12.dp, lg=16.dp, xl=24.dp, screen=16.dp }`.
  - `object Motion { standard = CubicBezierEasing(0.2f,0f,0f,1f), standardMs = 300, emphasizedDecelerate = CubicBezierEasing(0.05f,0.7f,0.1f,1f), emphasizedMs = 400, countUpMs = 600 }`. Also add the spring specs from handoff §1 "Motion".
  - `@Composable fun PokiHelpTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicColor: Boolean = true, content: @Composable () -> Unit)`. Dynamic color applies on API 31+ only. Type colors never change with dynamic color.

- [ ] **Step 1: Write the failing test.** `TypeColorsTest`:
  - For both `pokiTypeColors(false)` and `pokiTypeColors(true)`, every type in `ALL_TYPES` (`app.pokihelp.core.domain`) has an entry.
  - The WCAG contrast ratio of `chip` vs `onChip`, and of `tint` vs `onTint`, is ≥ 4.5. Compute it in the test with relative luminance from `Color.red/green/blue`. `androidx.compose.ui.graphics.Color` is plain JVM, so this runs in unit tests.
  - Lookup is case-insensitive (`"Fire"` == `"fire"`).
  - An unknown type returns `normal`.

  All 18 pairs from the handoff pass 4.5. The lowest is fire chip at 4.61. If one fails, the transcription is wrong.

- [ ] **Step 2: Run the test and confirm it fails.**

- [ ] **Step 3: Implement `Color.kt`.** Build `lightColorScheme(...)` and `darkColorScheme(...)` from handoff §1 "Color scheme". Copy every listed role verbatim; roles the handoff doesn't list use M3 defaults. Fill the dark scheme's `background`/`onBackground` from `surface`/`onSurface`.

- [ ] **Step 4: Implement `TypeColors.kt`.** Transcribe all 18 rows from handoff §1 "Type colors" into two maps, light and dark. Each row's `chip`/`onChip` is shared by both themes, while `tint`/`onTint`/`accent` come from the matching theme columns. Add `MoveCategoryColors`: Physical `#D9541E`, Special `#3D6FE0`, Status `#7A7986`.

- [ ] **Step 5: Fonts.**
  - Download from the google/fonts GitHub repo:
    - `https://github.com/google/fonts/raw/main/ofl/robotoflex/RobotoFlex%5BGRAD,XOPQ,XTRA,YOPQ,YTAS,YTDE,YTFI,YTLC,YTUC,opsz,slnt,wdth,wght%5D.ttf` → `res/font/roboto_flex.ttf`
    - `https://github.com/google/fonts/raw/main/ofl/robotomono/RobotoMono%5Bwght%5D.ttf` → `res/font/roboto_mono.ttf`
    - The `OFL.txt` from each folder → `licenses/`.
  - If a path has moved, list the folder through the GitHub API (`https://api.github.com/repos/google/fonts/contents/ofl/robotoflex`) and use the variable `.ttf` found there.
  - Variable fonts need `Font(R.font.roboto_flex, weight = FontWeight(650), variationSettings = FontVariation.Settings(FontVariation.weight(650)))`.
  - `FlexFamily` provides weights 600, 650 and 700. `MonoFamily` provides 400, 500 and 600. UI text uses `FontFamily.Default` (Roboto).

- [ ] **Step 6: Implement `Type.kt`.** Use the handoff scale:

| Style | Size / line height | Weight | Family |
|---|---|---|---|
| displaySmall | 36/44 | default | — |
| headlineMedium | 28/36 | 600 | Flex |
| headlineSmall | 24/32 | default | — |
| titleLarge | 22/28 | 650 | Flex |
| titleMedium | 16/24 | 500 | — |
| bodyLarge | 16/24 | default | — |
| bodyMedium | 14/20 | default | — |
| labelLarge | 14/20 | 500 | — |
| labelMedium | 12/16 | 600 | — |

  Also add `val NumberStyle = TextStyle(fontFamily = MonoFamily, fontFeatureSettings = "tnum")` for stats and numbers.

- [ ] **Step 7: Implement `Shape.kt`, `Tokens.kt` and `Theme.kt`.** `PokiHelpTheme` provides `LocalPokiTypeColors` and wraps `MaterialTheme(colorScheme, PokiTypography, PokiShapes)`.

- [ ] **Step 8: Add a preview file.** `DesignSystemPreview.kt` shows the color roles, the 18 type chips and the type scale in light and dark.

- [ ] **Step 9: Run the test, the full suite and the build, then commit.**

---

### Task 5: Icons and the core components

**Files:**
- Create: vector drawables in `app/src/main/res/drawable/`, named `ic_<name>.xml`. Icons needed: `home`, `catalog` (Dex), `calculate`, `groups`, `insights` (Meta), `search`, `account_circle`, `arrow_back`, `close`, `check`, `cancel`, `info`, `chevron_right`, `system_update`, `school`, `quiz`, `bolt`, `add`, `settings`, `wifi_off`, `refresh`, `trophy`, `menu_book`.
- Create in `app/src/main/java/app/pokihelp/core/designsystem/components/`:
  - `TypeChip.kt`
  - `SegmentedControl.kt`
  - `UsageBar.kt`
  - `SkeletonBlock.kt`
  - `EmptyState.kt`
  - `SpriteDisc.kt`
  - `SectionCard.kt`

**Interfaces:**
- Consumes: Task 4 theme, plus `Sprites.home(spriteId, shiny)` from `app.pokihelp.core.domain` (check its exact signature in `Sprites.kt`).
- Produces:
  - `TypeChip(type: String, size: ChipSize = ChipSize.Md)`. Heights: Sm 22dp, Md 28dp. It shows the type name text (never color alone) and uses `chip`/`onChip`.
  - `SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier)`. Each segment is at least 48dp tall. Selected = `secondaryContainer`, with a check icon and the text. Use the M3 `SingleChoiceSegmentedButtonRow` styled to match `components-v2-pro.png`.
  - `UsageBar(label: String, percent: Double, modifier)`. Shows the label, a mono percent, and a 8dp rounded bar in `primary`.
  - `SkeletonBlock(modifier)`. A shimmer is fine, but respect the system's reduced motion setting by using a static block.
  - `EmptyState(icon: Int, title: String, body: String, action: (@Composable () -> Unit)? = null)`.
  - `SpriteDisc(spriteId: String?, primaryType: String, size: Dp, shiny: Boolean = false, contentDescription: String?)`:
    - A Coil `AsyncImage` inside a circle tinted with `tint`.
    - While loading or on error: a neutral silhouette (the `ic_catalog` glyph at 40% alpha in `onTint`).
    - A null `spriteId` gives a dashed grey disc (the not-cached placeholder from `09-states/offline`).
  - `SectionCard(title: String?, modifier, trailing: (@Composable () -> Unit)? = null, content)`. A tonal `surfaceContainer` card with 16dp radius and 16dp padding.

- [ ] **Step 1: Icons.**
  - Fetch each Material Symbols Rounded SVG. The weight-400, unfilled, 24px variant is at `https://raw.githubusercontent.com/google/material-design-icons/master/symbols/web/<name>/materialsymbolsrounded/<name>_24px.svg`.
  - Convert each to a vector drawable: `viewportWidth/Height = 960`, `width/height = 24dp`, `pathData` = the SVG `d`, and `fillColor="@android:color/black"`. Tint it in Compose.
  - The SVG viewBox is `0 -960 960 960`. Wrap the path in `<group android:translateY="960">`.
  - Write a small throwaway script in the scratchpad for the conversion. Don't commit the script.
  - If a name doesn't exist, pick the closest Material Symbol and note it in the report.

- [ ] **Step 2: Build each component with light and dark previews, matching `design/00-design-system/components-v2-pro.png`.**

- [ ] **Step 3: Write a unit test for `UsageBar`'s percent formatting.** Make it a pure helper, `formatPercent(63.8) == "63.8%"` and `formatPercent(0.0) == "0%"`, kept in `components/Format.kt`.

- [ ] **Step 4: Run the full suite and the build, then commit.**

---

### Task 6: App shell, preferences, Settings and Part 1 carry-overs

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/data/Preferences.kt` (DataStore)
- Create: `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt` (scaffold: top bar, bottom nav, NavHost)
- Create: `app/src/main/java/app/pokihelp/ui/AppViewModel.kt`
- Create: `app/src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt` (+ `SettingsViewModel.kt`)
- Create: `app/src/main/java/app/pokihelp/feature/placeholder/ComingSoonScreen.kt`
- Create: `app/src/main/java/app/pokihelp/feature/home/HomeScreen.kt` (a stub that Task 7 fills in)
- Modify: `MainActivity.kt` (replace the status screen), `AppContainer.kt`, `PokiHelpApp.kt`
- Test: `app/src/test/java/app/pokihelp/ui/AppViewModelTest.kt`

**Interfaces:**
- Consumes: `DataRepository` (`load()`, `checkForUpdate(force)`, `data: StateFlow<GameData?>`; check the real names in `DataRepository.kt`), `UpdateController`, `PokiHelpTheme`, and the components.
- Produces:
  - `enum class BattleFormat { DOUBLES, SINGLES }`
  - `enum class ThemeMode { SYSTEM, LIGHT, DARK }`
  - `class Preferences(dataStore)` with flows `format`, `themeMode`, `dynamicColor` and suspend setters.
  - `AppContainer.preferences`
  - Routes: `home`, `dex`, `calc`, `teams`, `meta`, `settings`, `regulation`.

- [ ] **Step 1: Preferences.** Back them with a `preferencesDataStore(name = "settings")` on the application `Context`. Defaults: DOUBLES, SYSTEM, dynamicColor = true.

- [ ] **Step 2: Carry-overs from the Part 1 review.** All of these are required:
  1. `DataRepository.load()` runs off the main thread. Call it from `AppViewModel` in `viewModelScope` with `Dispatchers.IO`, and show `SkeletonBlock`s until data is present.
  2. The launch data check uses `checkForUpdate(force = false)`. Only the Settings button uses `force = true`.
  3. Wrap the body of `DataRepository.checkForUpdate` in a `Mutex`, because the Settings button now exists. Add a test where two concurrent calls both finish and the result is not a false `FAILED`.
  4. When a launch check returns `UPDATED`, show the "Data updated" snackbar (`design/09-states/data-updated-snackbar_*.png`).
  5. Also call `updates.check(force = false)` once at launch.

- [ ] **Step 3: Test `AppViewModel`.** Use fake inputs. A `DataRepository` built on a temp dir with `TestData`/`RealData` JSON is fine. Check that:
  - Loading flips the state from `Loading` to `Ready(data)`.
  - The launch check is called with `force = false`.
  - `UPDATED` emits a one-shot "Data updated" message.

  Don't use Android framework classes in the ViewModel. Pass in `Preferences` as an interface, or test only the repo-facing parts.

- [ ] **Step 4: Shell UI.** Match `design/01-home/home_*.png` for the shell chrome.
  - **Top app bar** on every main destination:
    - The screen title (Flex titleLarge).
    - A search icon button (`contentDescription = "Search"`), which navigates to Home and focuses search.
    - A `SegmentedControl` with Doubles and Singles, bound to `Preferences.format`.
    - The regulation chip, whose text comes from `GameData.regulation` with "Reg " stripped, for example "M-D". It opens the `regulation` route: a simple page showing the regulation name, an empty state "End date not announced yet", and the rules (level 50, 32 per stat, 66 total).
    - An avatar icon button (`contentDescription = "Settings"`), which opens `settings`.
  - **Bottom `NavigationBar`**:
    - Home, Dex, Calc, Teams, Meta, with their icons.
    - The active item gets the `secondaryContainer` indicator (64×32).
    - Tonal elevation level 2.
  - **Dex, Calc, Teams, Meta** use `ComingSoonScreen`, matching `design/08-coming-soon/*`. Each one names what's coming: "Damage calc arrives next", "Dex arrives soon", "Teams arrive soon", "Meta stats arrive soon".
  - **Edge to edge:** call `enableEdgeToEdge()` in `MainActivity` and use `Scaffold` insets.
  - **Theme:** apply the theme from `Preferences` (`themeMode`, `dynamicColor`).

- [ ] **Step 5: Settings screen (first version).** Match `design/07-settings/settings_*.png`. Rows:
  - Theme: System / Light / Dark.
  - Dynamic color switch (hidden below API 31).
  - Default format.
  - Data version: `dataVersion` · regulation, plus a "Check for data update" button. The button shows a snackbar with the result: "Data updated", "Already up to date", "Couldn't check — try again later" or "Checked recently". With `force = true`, "Checked recently" never happens.
  - App version: `VERSION_NAME`, plus a "Check for app update" button that calls `updates.check(force = true)`, and the update state shown inline:
    - Up to date ✓
    - Available, with an Update button
    - Downloading NN%
    - Installing…
    - Failed, with the message and Retry
    - In debug builds: "Updates are only available in release builds".
  - Credits & licenses: a static list. Pokémon Showdown data (MIT), Roboto Flex and Roboto Mono (SIL OFL 1.1), Material Symbols (Apache 2.0).
  - The disclaimer, using the exact text.
  - Notification opt-ins and backup/sync show as disabled rows with a "Coming later" label.

- [ ] **Step 6: Run on `cma_16` (debug build).**
  - Take screenshots of Home (stub), Settings and one Coming Soon screen, in light and dark. Toggle the system dark mode with `adb shell cmd uimode night yes|no`.
  - Save the screenshots to the scratchpad and list their paths in the report.

- [ ] **Step 7: Run the full suite and the build, then commit.**

---

### Task 7: Home screen

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/data/sample/meta_sample.json`
- Create: `app/src/main/java/app/pokihelp/core/data/sample/team_sample.json` (put both under `app/src/main/assets/sample/` so they load with `context.assets`; the package path in the spec is satisfied by the `SampleRepository` class living in `core.data.sample`)
- Create: `app/src/main/java/app/pokihelp/core/data/sample/SampleRepository.kt`
- Create: `app/src/main/java/app/pokihelp/core/domain/Quiz.kt`
- Create: `app/src/main/java/app/pokihelp/feature/home/HomeViewModel.kt`, `HomeScreen.kt` (replace the stub), `HomeCards.kt`
- Test: `app/src/test/java/app/pokihelp/core/domain/QuizTest.kt`, `app/src/test/java/app/pokihelp/core/data/sample/SampleRepositoryTest.kt`

**Interfaces:**
- Consumes: `search(query, data)` and `SearchResults` from `core.domain`, `GameData`, `UpdateController.state`, `Preferences.format`, and the components.
- Produces:
  - `data class QuizQuestion(attackType: String, defender: Species, answer: Double, options: List<Double>, explanation: String)`
  - `fun dailyQuiz(data: GameData, epochDay: Long): QuizQuestion`
  - `data class UsageEntry(speciesId: String, percent: Double)`
  - `data class MetaSnapshot(regulation: String, tournament: List<UsageEntry>, ladder: List<UsageEntry>)`
  - `class SampleRepository(readAsset: (String) -> String)` with `fun meta(): MetaSnapshot` and `fun team(): SampleTeam`
  - `data class SampleTeam(name: String, members: List<String>)`

- [ ] **Step 1: Sample JSON.** Use the handoff §5 values exactly:

`meta_sample.json`:

```json
{
  "regulation": "Reg M-D",
  "tournament": [
    {"speciesId": "rillaboom", "percent": 63.8},
    {"speciesId": "sneasler", "percent": 37.1},
    {"speciesId": "heatran", "percent": 33.3}
  ],
  "ladder": [
    {"speciesId": "rillaboom", "percent": 50.2},
    {"speciesId": "sneasler", "percent": 33.2},
    {"speciesId": "heatran", "percent": 33.0}
  ]
}
```

`team_sample.json`:

```json
{"name": "Rain Balance", "members": ["garchomp", "incineroar", "rillaboom", "sneasler", "pelipper", "greninja"]}
```

`SampleRepositoryTest`:
  - Parse both files from `app/src/main/assets/sample/`. In unit tests, read them through `File("src/main/assets/sample/...")`, the same way `RealData.kt` reads the bundled JSON. Check how it resolves the path.
  - Assert that every `speciesId` exists in the real `champions.json`.

- [ ] **Step 2: Write the failing quiz tests.** `QuizTest`, using `RealData`:
  - `dailyQuiz(data, day)` is deterministic: the same day gives the same question.
  - Different days give different questions for at least 25 of 30 consecutive days.
  - `answer` equals `defensiveMatchups(defender.types, data.typeChart)[attackType]`, using whatever signature `Matchups.kt` actually has.
  - `options` is exactly `[0.0, 0.25, 0.5, 1.0, 2.0, 4.0]` minus the values that are impossible for the defender's type count. For a single type, ×4 and ×¼ are excluded.
  - `answer` is in `options`.
  - The defender is always a legal (non-upcoming), non-Mega species.
  - The explanation names both types and the multiplier, for example "Water is 2× against Ground, and 1× against Dragon, so 2× total."

- [ ] **Step 3: Implement `Quiz.kt`.**
  - Seed `kotlin.random.Random(epochDay)`.
  - Pick a defender from the legal, non-Mega species, sorted by id for stability.
  - Pick an attack type from `ALL_TYPES`.
  - Prefer a non-1× answer about two days in three, so questions stay interesting. Use the seeded random for this, so it stays deterministic.
  - Compute the answer from the type chart.
  - Build the explanation with one clause per defender type.

- [ ] **Step 4: Run the tests and confirm they pass.**

- [ ] **Step 5: `HomeViewModel`.** It exposes `StateFlow<HomeUiState>`:

```kotlin
data class HomeUiState(
    val loading: Boolean = true,
    val query: String = "",
    val results: SearchResults? = null,
    val regulation: String = "",
    val meta: MetaSnapshot? = null,
    val metaSource: MetaSource = MetaSource.TOURNAMENT,
    val quiz: QuizQuestion? = null,
    val quizAnswer: Double? = null,
    val sampleTeam: SampleTeam? = null,
    val update: UpdateState = UpdateState.Idle,
)
enum class MetaSource { TOURNAMENT, LADDER }
```

Actions: `onQuery(String)`, `onMetaSource(MetaSource)`, `onQuizAnswer(Double)`, `onUpdate()` (which calls `updates.startUpdate()`) and `onDismissUpdate()`. Search runs on `Dispatchers.Default` with a 150ms debounce.

- [ ] **Step 6: `HomeScreen`.** Match `design/01-home/home_light.png` and `home_dark.png` closely, top to bottom:
  1. **Update card.** Shown only when `update` is `Available`, `Downloading`, `Installing` or `Failed` with a release.
     - Layout: a `primaryContainer` card with the `system_update` icon, "PokiHelp X.Y.Z is available", the first 3 lines of the notes plus "What's new" to expand, and an Update button.
     - Downloading shows a `LinearProgressIndicator` with the percent.
     - Failed shows the message and Retry.
     - It has a dismiss icon button (`contentDescription = "Dismiss"`).
  2. **Big search bar.**
     - Full radius, placeholder "Search Pokémon, moves, abilities, items".
     - Typing replaces the cards below with grouped results: Pokémon (sprite disc, name, type chips), Moves (type chip, category), Abilities, Items. Each group has a header and a count.
     - Teams/players show nothing yet.
     - No results gives `EmptyState` ("No results for “q”", matching `09-states/empty-search`).
     - Tapping a result does nothing yet (no detail screens). Show a snackbar "Details arrive with the Dex".
  3. **Active regulation card.** A `tertiaryContainer` card with the regulation name, "Champions · Level 50 · 66 SP", and an end date line "End date not announced yet" (a marked empty state, with an `info` icon).
  4. **Meta snapshot card.**
     - Header "Meta snapshot", with a "Sample data" label chip, because these are handoff sample values and not live data.
     - A Tournament/Ladder `SegmentedControl`.
     - The top 3 as rows: `SpriteDisc` (with the species' primary type), the name, then `UsageBar`.
     - Then the note: "Risers and fallers appear once live meta data is connected."
  5. **Daily quiz card.**
     - "Daily quiz", with a streak chip. Streak tracking needs persistence, so keep it out of this plan: show the `quiz` icon and "Today" instead of a streak count.
     - The question: "How effective is **{Type}** against **{Defender}** ({types})?"
     - The options as chips (×0, ×¼, ×½, ×1, ×2, ×4).
     - After answering, the chosen chip shows ✓ "Correct" or ✕ "Not quite" (icon + word), the correct chip is highlighted, and the explanation appears.
  6. **My teams carousel.** A horizontal row with the sample team card: the name "Rain Balance", a "Sample" label, and 6 small sprite discs. Then a "New team" card with the `add` icon. Tapping either shows a snackbar "Team builder arrives soon".
  7. **Learn grid.** A 2-column grid of tiles: Doubles basics, Stat Points (SP), Natures, Mega Evolution, Speed control, Reading a calc. Then a full-width Glossary tile. Each tile has an icon and a title. Tapping shows a snackbar "Guides arrive soon".
  8. **Latest tournament card.** An `EmptyState`-style card with the `trophy` icon: "No tournament results yet" / "Live tournament results arrive with the Meta tab." It is a marked placeholder, never fake data.
- Loading uses `SkeletonBlock` cards. Spacing: 16dp screen margin, 16–24dp gaps between sections.

- [ ] **Step 7: Run on `cma_16` (debug).**
  - Screenshot Home in light and dark, at the top and scrolled to the bottom.
  - Screenshot a search for "char".
  - Screenshot an answered quiz.
  - Compare against `design/01-home/home_*.png`, and list any visible differences in the report, with reasons.

- [ ] **Step 8: Run the full suite and the build, then commit.**

---

### Task 8: Release candidate 0.2.0 on a device

**Files:**
- Modify: `README.md` (create it if missing). Cover:
  - What the app is.
  - Install: download the latest `PokiHelp-x.y.z.apk` from Releases once. After that, the app updates itself.
  - The one-time "allow installs from PokiHelp" prompt.
  - The disclaimer.
  - Credits.
- Verify: `CHANGELOG.md` has `## 0.2.0`, and `appVersionName = "0.2.0"`.

- [ ] **Step 1: Build the signed release locally** (Task 1, Step 7 method). Then:
  - Uninstall `app.pokihelp` from `cma_16`, install the release APK, and launch it.
  - Confirm Home renders with real data, Settings shows "App version 0.2.0", and "Check for app update" shows "Couldn't check for updates". No release exists yet, so the API returns 404, and the app must not crash.
  - Screenshot Home in light and dark from the release build, and list the paths.

- [ ] **Step 2: Run the R8 smoke test on the release build.** Open every bottom-nav destination, Settings and the regulation page, and run a search. Then run `adb logcat -d | grep -i "FATAL\|AndroidRuntime"` and confirm it prints nothing.

- [ ] **Step 3: Commit.** Do not tag and do not push. The controller asks the user before publishing.

---

## Self-review notes (plan author)

- **Spec 13.2 coverage:**
  - Release workflow: Task 1.
  - Checker, throttle, digest and the trust-boundary prefix: Tasks 2 and 3.
  - `PackageInstaller` with `USER_ACTION_NOT_REQUIRED`, the permissions, and never crashing: Task 3.
  - Release-only updater: Tasks 1 and 3.
  - Settings manual check: Task 6.
  - Home update card: Task 7.
- **Spec 13.1 coverage:**
  - Tokens and fonts: Task 4.
  - Icons and components: Task 5.
  - Shell, the Doubles/Singles DataStore setting, and the app opening on Home: Task 6.
  - Sample data through a repository, and marked placeholders: Task 7.
- **Part 1 carry-overs that land here:** load off main, launch `force = false`, the `Mutex`, and the data-updated snackbar (Task 6).
- **Deferred to later Part 2 plans:** `battleOnly` (calc pickers), logging rejected downloads, the Stat/Stats package move, the weekly no-op version bump, the validator extras, and the upcoming empty-learnset state (Dex).
- **End-to-end self-update test:** after v0.2.0 is published, the controller installs a locally built 0.1.9 release on `cma_16` and confirms that it updates itself to 0.2.0.
