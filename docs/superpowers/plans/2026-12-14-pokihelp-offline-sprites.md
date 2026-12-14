# Offline Pokémon Pictures Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every Pokémon picture (gen5 pixel and HOME, normal and shiny) is saved on the phone over Wi-Fi while the app is open, and every picture slot loads the saved file before the network, so the whole app works offline.

**Architecture:** A new package `core/data/sprites` holds four small pieces. `SpriteStore` owns `filesDir/sprites/<set>/<id>.png`, the `.part` write-then-rename, the per-set `missing.txt` and the wanted list (Task 1). `SpriteFileMapper` is a Coil `Mapper<String, File>` registered on the app's singleton `ImageLoader` through `PokiHelpApp`, and `SpriteSlot` gains a HOME-failed → gen5 fallback (Task 2). `SpriteDownloader` runs passes 2 at a time over the app's `OkHttpClient`. It obeys an unmetered rule that "Download now" overrides, publishes a `StateFlow<SpriteProgress>` and runs from `MainActivity` under `repeatOnLifecycle(STARTED)` (Task 3). Settings shows the status and the button (Task 4). Android-only pieces (`ConnectivityManager`, OkHttp) sit behind `NetworkCheck` and `SpriteFetcher`, so all the logic is tested on the JVM with fakes and temp folders.

**Tech Stack:** Kotlin, Jetpack Compose (BOM 2026.12.00), Coil 3.7.0 (`coil3.map.Mapper`, `SingletonImageLoader.Factory`), OkHttp 5.5.1, kotlinx-coroutines 1.11.0 (+ `kotlinx-coroutines-test`, already a test dependency), lifecycle 2.11.1 (`lifecycleScope`, `repeatOnLifecycle`, already on the classpath through `lifecycle-runtime-compose`), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-14-pokihelp-offline-sprites-design.md` (binding; read it before any task).

## Global Constraints

Spec "Binding rules", verbatim:

- No new dependency (WorkManager was offered and declined).
- Visual change only for the picture slots: no screen changes layout or look. Pixel pictures keep whole-number scaling with `FilterQuality.None`.
- Downloads run only while the app is in the foreground, and automatically only on an unmetered (Wi-Fi-like) network. The "Download now" button may use any network.
- Be polite to Showdown: at most 2 requests at a time, a generic user agent, and no retry storms.
- Never share the user's details in requests.
- Accessibility rules stay: the new Settings row has a 48dp touch target, body text ≥ 14sp, and status shown as an icon plus a word.
- Professional and compact: the Settings row fits at 320dp/font 1.3 without mid-word breaks or truncation.

Also from the spec: files live under `filesDir/sprites/<set>/<spriteId>.png` with `<set>` one of `gen5`, `gen5-shiny`, `home`, `home-shiny`. Download order is gen5 normal, gen5 shiny, home normal, home shiny. Progress is `StateFlow<SpriteProgress>(saved: Int, total: Int, bytes: Long, running: Boolean)`. Out of scope: animated pictures, a delete-pictures button, downloads after the app is closed, and bundling pictures in the APK.

Project rules for every task:

- Build/test (Git Bash, from the worktree root): `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`. 526 tests pass today and must stay green.
- Single test class: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "<fully.qualified.Class>"`.
- JVM unit tests cannot call Android framework methods (`Context`, `ConnectivityManager`). Logic stays in plain classes; the Android pieces are thin adapters with no logic worth testing.
- Unit tests run with `app/` as the working directory. Use JUnit's `TemporaryFolder` for files, as `DataRepositoryTest` does.
- When an edit leaves an import unused, delete it. Add the imports each snippet needs.
- Commit messages are plain English and end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Do not push.

All source paths below are under `app/src/main/java/app/pokihelp/`, test paths under `app/src/test/java/app/pokihelp/`.

## Rulings made while planning

The spec left these open or did not match the code. Each is a ruling the user can undo.

1. Everything new lives in package `app.pokihelp.core.data.sprites`, in four files: `SpriteStore.kt`, `SpriteFileMapper.kt`, `SpriteDownloader.kt` and `SpriteNetwork.kt` (the OkHttp and `ConnectivityManager` adapters).
2. There is no `ImageLoader` configured today (Coil's default singleton). Its default factory is `ImageLoader.Builder(context).build()` (checked in the 3.7.0 bytecode). `PokiHelpApp` becomes a `SingletonImageLoader.Factory` that builds the same thing plus one `components { add(SpriteFileMapper(...)) }`. Other image behaviour is unchanged, including Coil's own OkHttp client, caches and the `HttpException` 404 handling. User-added mappers run before Coil's built-in `StringMapper`.
3. The mapper returns a `java.io.File`, which Coil's built-in `FileMapper` and file fetcher already handle. It checks `isFile` directly on every request and keeps no in-memory index. Cost if wrong: one file stat per image request on the calling thread. If StrictMode or jank shows it, add an index.
4. The mapper's unit tests go through `SpriteStore.localFile(url)`, because Coil's `Options` needs an Android `Context` that JVM tests cannot build. The mapper itself is a one-line delegate. Cost if wrong: a registration mistake is only caught on the emulator (Acceptance covers it).
5. The `SpriteSlot` saved-gen5 fallback has no "is it saved?" check in the composable. When HOME fails and gen5 has not failed, the slot tries gen5. Through the mapper a saved file loads from disk; otherwise it fails as before and the silhouette stays. Boxes too small for a whole-number pixel scale (`pixelScale == 0`) keep the silhouette, so the binding whole-number rule holds. Cost if wrong: one extra failing gen5 request offline when neither picture is saved. Online, a HOME 404 now shows the gen5 art instead of the silhouette.
6. Only bodies that start with the PNG signature are saved. Otherwise a captive-portal page fetched on a manual run would be stored as a picture forever. Cost: none expected; Showdown serves PNG.
7. "No retry storms": a run stops after 5 failures in a row (`MAX_FAILURES_IN_A_ROW`). Failures are not retried within a run. Saved pictures and 404s reset the count. "Download now" reappears so the user can retry. Cost: a flaky network ends a run early, and the next start or tap resumes it.
8. The network is checked before each request (`NetworkCheck.current()`), not through a `NetworkCallback`. Cost: at most one more request per worker after the network turns metered or drops.
9. `NetworkKind` is `None`, `Metered` or `Unmetered`. `Unmetered` needs both `NET_CAPABILITY_NOT_METERED` and `NET_CAPABILITY_VALIDATED`. A manual run accepts `Metered`, meaning any active network, validated or not, but never `None`. This needs `ACCESS_NETWORK_STATE` in the manifest, a normal permission with no prompt.
10. `MainActivity` collects `sprites.runWhileStarted(repository.data)` under `repeatOnLifecycle(STARTED)`. That gives one pass per data change or "Download now" tap (`collectLatest`). "Download now" bumps a counter, and only the pass it starts ignores the unmetered rule. Joining Wi-Fi mid-session does not start a pass until the next start or data change. Cost if wrong: such a user must reopen the app or tap "Download now".
11. The fetcher reads the whole body into memory (sprites are tens of KB) inside `runInterruptible(Dispatchers.IO)`, so cancellation interrupts the OkHttp call. There is no body-size cap. The app's existing `http` client is reused with OkHttp's default user agent (`okhttp/<version>`) and no added headers.
12. Sprite ids that are not `[a-z0-9-]+` are skipped and not counted, because ids become file names and data updates come from the network. All 395 bundled ids pass, so the total is 1580.
13. Gen5 404s recorded by the downloader also go straight into `Sprites.isGen5Missing`. Startup seeding runs from `AppContainer`'s `init` in `appScope` on `Dispatchers.IO`. Cost: a slot drawn before seeding finishes may re-request one known 404.
14. `SpriteProgress.saved` counts pictures saved or recorded missing (the spec says missing counts as done). `bytes` counts saved files only. The status reads "Checking…" before the first pass. MB is rounded up: 0 bytes is "0 MB", 300 KB is "1 MB". Icons: check for "All saved", download for "Downloading", clock otherwise.
15. The Settings row goes directly after "Sounds" in Appearance, the last of the existing switches. "Download now" is a Secondary `PixelButton` with the download icon and the shorter fallback "Download". The status text takes `weight(1f)`, so at 320dp/font 1.3 it wraps between words instead of truncating.
16. `SettingsViewModel` receives `StateFlow<SpriteProgress>` and a `() -> Unit`, not the downloader. The status mapping is a pure top-level `offlineStatus(SpriteProgress)` in `SettingsViewModel.kt`, and that is what the tests cover.

## File Structure

| File | Change | Task |
|---|---|---|
| `core/data/sprites/SpriteStore.kt` | Create: `SpriteSet`, `spriteIds`, `isSafeSpriteId`, `SpriteStore` (1); `localFile` (2) | 1, 2 |
| `core/data/sprites/SpriteFileMapper.kt` | Create: Coil `Mapper<String, File>` | 2 |
| `PokiHelpApp.kt` | Implements `SingletonImageLoader.Factory` | 2 |
| `AppContainer.kt` | `spriteStore` + gen5 seeding (2); `sprites` downloader (3) | 2, 3 |
| `core/designsystem/components/SpriteSlot.kt` | `SlotSource`, `slotSource`, HOME-failed → gen5 | 2 |
| `core/data/sprites/SpriteDownloader.kt` | Create: `SpriteProgress`, `NetworkKind`, `NetworkCheck`, `SpriteFetch`, `SpriteFetcher`, `SpriteDownloader` | 3 |
| `core/data/sprites/SpriteNetwork.kt` | Create: `OkHttpSpriteFetcher`, `AndroidNetworkCheck` | 3 |
| `MainActivity.kt` | `repeatOnLifecycle(STARTED)` runs the downloader | 3 |
| `app/src/main/AndroidManifest.xml` | `ACCESS_NETWORK_STATE` | 3 |
| `feature/settings/SettingsViewModel.kt` | `OfflineIcon`, `OfflineStatus`, `offlineStatus`, `megabytes`; new constructor params | 4 |
| `feature/settings/SettingsScreen.kt` | `OfflinePicturesRow` under the switches | 4 |
| `ui/PokiHelpAppUi.kt` | Passes progress and `downloadNow` to the view model | 4 |
| Tests (create) | `core/data/sprites/SpriteStoreTest.kt` (1), `SpriteFileMapperTest.kt` (2), `core/designsystem/components/SlotSourceTest.kt` (2), `core/data/sprites/SpriteDownloaderTest.kt` + `OkHttpSpriteFetcherTest.kt` (3), `feature/settings/OfflineStatusTest.kt` (4) | 1–4 |

---

### Task 1: Picture store, wanted list and missing records

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/data/sprites/SpriteStore.kt`
- Test (create): `app/src/test/java/app/pokihelp/core/data/sprites/SpriteStoreTest.kt`

**Interfaces:**
- Consumes: `Sprites.BASE`, `Sprites.gen5`, `Sprites.home`, `Sprites.markGen5Missing(url: String)`, `Sprites.isGen5Missing(url: String)` (`core/domain/Sprites.kt`); `GameData.species[].spriteId` (`core/data/GameData.kt`); `TestData.data(species)` and `TestData.garchomp/gardevoir/flabebe/garchompMega` (tests).
- Produces (package `app.pokihelp.core.data.sprites`):
  - `enum class SpriteSet(val folder: String) { Gen5, Gen5Shiny, Home, HomeShiny }` with `fun url(id: String): String`; entry order is download order.
  - `fun spriteIds(data: GameData): List<String>`
  - `internal fun isSafeSpriteId(id: String): Boolean`
  - `class SpriteStore(dir: File)` with `fun file(set, id): File`, `fun savedIds(set): Set<String>`, `fun missingIds(set): Set<String>`, `fun save(set, id, bytes: ByteArray): Boolean`, `fun recordMissing(set, id)`, `fun seedGen5Missing()`, `fun deleteParts()`, `fun bytesSaved(): Long`, `fun wanted(ids: List<String>): List<Pair<SpriteSet, String>>`
  - Test side: `internal val PNG: ByteArray` (top level in `SpriteStoreTest.kt`, reused by Tasks 2 and 3).

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/core/data/sprites/SpriteStoreTest.kt`:

```kotlin
package app.pokihelp.core.data.sprites

import app.pokihelp.TestData
import app.pokihelp.core.domain.Sprites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The smallest body that passes the PNG signature check. Shared by the sprite tests in this package. */
internal val PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)

class SpriteStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var dir: File
    private lateinit var store: SpriteStore

    @Before fun setUp() { dir = tmp.newFolder("sprites"); store = SpriteStore(dir) }

    @Test fun setUrlsAreTheOnesSpritesBuilds() {
        assertEquals(Sprites.gen5("garchomp", shiny = false), SpriteSet.Gen5.url("garchomp"))
        assertEquals(Sprites.gen5("garchomp", shiny = true), SpriteSet.Gen5Shiny.url("garchomp"))
        assertEquals(Sprites.home("garchomp", shiny = false), SpriteSet.Home.url("garchomp"))
        assertEquals(Sprites.home("garchomp", shiny = true), SpriteSet.HomeShiny.url("garchomp"))
    }

    @Test fun spriteIdsAreDistinctAndSafe() {
        val data = TestData.data(listOf(
            TestData.garchomp, TestData.gardevoir.copy(spriteId = "garchomp"),
            TestData.flabebe.copy(spriteId = "../evil"), TestData.garchompMega.copy(spriteId = "Garchomp"),
        ))
        assertEquals(listOf("garchomp"), spriteIds(data))
    }

    @Test fun wantedIsFourSetsPerIdInDownloadOrder() {
        assertEquals(
            listOf(
                SpriteSet.Gen5 to "a", SpriteSet.Gen5 to "b", SpriteSet.Gen5Shiny to "a", SpriteSet.Gen5Shiny to "b",
                SpriteSet.Home to "a", SpriteSet.Home to "b", SpriteSet.HomeShiny to "a", SpriteSet.HomeShiny to "b",
            ),
            store.wanted(listOf("a", "b")),
        )
    }

    @Test fun wantedSkipsSavedAndMissing() {
        assertTrue(store.save(SpriteSet.Gen5, "a", PNG))
        store.recordMissing(SpriteSet.Home, "b")
        val wanted = store.wanted(listOf("a", "b"))
        assertFalse(SpriteSet.Gen5 to "a" in wanted)
        assertFalse(SpriteSet.Home to "b" in wanted)
        assertEquals(6, wanted.size)
    }

    @Test fun saveLeavesOnlyTheFinishedFile() {
        assertTrue(store.save(SpriteSet.Home, "a", PNG))
        assertEquals(listOf("a.png"), File(dir, "home").list()!!.toList())
        assertEquals(setOf("a"), store.savedIds(SpriteSet.Home))
        assertTrue(PNG.contentEquals(store.file(SpriteSet.Home, "a").readBytes()))
    }

    @Test fun nonPngIsNotSaved() {
        assertFalse(store.save(SpriteSet.Home, "a", "<html>sign in</html>".toByteArray()))
        assertTrue(store.savedIds(SpriteSet.Home).isEmpty())
    }

    @Test fun partFileIsNeverSavedAndIsCleanedUp() {
        File(dir, "gen5").mkdirs()
        val part = File(dir, "gen5/a.png.part").apply { writeBytes(PNG) }
        assertTrue(store.savedIds(SpriteSet.Gen5).isEmpty())
        assertTrue(SpriteSet.Gen5 to "a" in store.wanted(listOf("a")))
        store.deleteParts()
        assertFalse(part.exists())
    }

    @Test fun missingIsPersistedAndMarksGen5() {
        store.recordMissing(SpriteSet.Gen5, "zz-store-test")
        assertEquals(setOf("zz-store-test"), SpriteStore(dir).missingIds(SpriteSet.Gen5))
        assertTrue(Sprites.isGen5Missing(Sprites.gen5("zz-store-test", shiny = false)))
    }

    @Test fun seedingReadsTheGen5MissingFiles() {
        File(dir, "gen5-shiny").mkdirs()
        File(dir, "gen5-shiny/missing.txt").writeText("zz-seed-test\n")
        assertFalse(Sprites.isGen5Missing(Sprites.gen5("zz-seed-test", shiny = true)))
        store.seedGen5Missing()
        assertTrue(Sprites.isGen5Missing(Sprites.gen5("zz-seed-test", shiny = true)))
    }

    @Test fun bytesCountSavedPicturesOnly() {
        store.save(SpriteSet.Gen5, "a", PNG)
        store.save(SpriteSet.HomeShiny, "b", PNG)
        File(dir, "home").mkdirs()
        File(dir, "home/c.png.part").writeBytes(ByteArray(100))
        store.recordMissing(SpriteSet.Home, "d")
        assertEquals(2L * PNG.size, store.bytesSaved())
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.sprites.SpriteStoreTest"`
Expected: compilation FAILS with "Unresolved reference 'SpriteStore'" (and `SpriteSet`, `spriteIds`).

- [ ] **Step 3: Write the implementation**

Create `app/src/main/java/app/pokihelp/core/data/sprites/SpriteStore.kt`:

```kotlin
package app.pokihelp.core.data.sprites

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Sprites
import java.io.File
import java.io.IOException

/** The four Showdown sprite folders. Entry order is download order: the small pixel sets first. */
enum class SpriteSet(val folder: String) {
    Gen5("gen5"), Gen5Shiny("gen5-shiny"), Home("home"), HomeShiny("home-shiny");

    /** The same URL [Sprites.gen5] and [Sprites.home] build. */
    fun url(id: String): String = "${Sprites.BASE}/$folder/$id.png"
}

private val SAFE_ID = Regex("[a-z0-9-]+")

/** Ids become file names and data updates come from the network, so only plain `a-z0-9-` ids are stored. */
internal fun isSafeSpriteId(id: String): Boolean = SAFE_ID.matches(id)

/** The sprite ids the data needs, once each, unsafe ids dropped. */
fun spriteIds(data: GameData): List<String> = data.species.map { it.spriteId }.filter(::isSafeSpriteId).distinct()

private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

/** Saved Pokémon pictures under [dir] (`filesDir/sprites`, which the system never clears): `<set>/<id>.png` plus `<set>/missing.txt`. */
class SpriteStore(private val dir: File) {
    fun file(set: SpriteSet, id: String): File = File(dir, "${set.folder}/$id.png")
    private fun folder(set: SpriteSet) = File(dir, set.folder)
    private fun missingFile(set: SpriteSet) = File(dir, "${set.folder}/missing.txt")

    /** Finished pictures only: a `.png.part` file never counts. */
    fun savedIds(set: SpriteSet): Set<String> =
        folder(set).list()?.filter { it.endsWith(".png") }?.map { it.removeSuffix(".png") }?.toSet().orEmpty()

    /** Ids Showdown answered 404 for. */
    fun missingIds(set: SpriteSet): Set<String> =
        missingFile(set).takeIf { it.isFile }?.readLines()?.filter { it.isNotBlank() }?.toSet().orEmpty()

    /** Writes `<id>.png.part`, then renames it. False, with nothing saved, when [bytes] is not a PNG or the disk write fails. */
    fun save(set: SpriteSet, id: String, bytes: ByteArray): Boolean {
        if (bytes.size < PNG_SIGNATURE.size || !bytes.copyOf(PNG_SIGNATURE.size).contentEquals(PNG_SIGNATURE)) return false
        val target = file(set, id)
        val part = File(target.path + ".part")
        return try {
            target.parentFile?.mkdirs()
            part.writeBytes(bytes)
            part.renameTo(target).also { if (!it) part.delete() }
        } catch (e: IOException) {
            part.delete()
            false
        }
    }

    /** A 404: never asked for again. Gen5 ids also join [Sprites.isGen5Missing] at once. */
    @Synchronized
    fun recordMissing(set: SpriteSet, id: String) {
        try {
            missingFile(set).apply { parentFile?.mkdirs() }.appendText("$id\n")
        } catch (e: IOException) {
            // Not recorded: the next pass asks again and gets the same 404.
        }
        if (set == SpriteSet.Gen5 || set == SpriteSet.Gen5Shiny) Sprites.markGen5Missing(set.url(id))
    }

    /** Startup: known gen5 404s from earlier runs, so slots go straight to the HOME picture. */
    fun seedGen5Missing() {
        for (set in listOf(SpriteSet.Gen5, SpriteSet.Gen5Shiny)) missingIds(set).forEach { Sprites.markGen5Missing(set.url(it)) }
    }

    /** Leftovers from an interrupted write. */
    fun deleteParts() {
        for (set in SpriteSet.entries) folder(set).listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
    }

    fun bytesSaved(): Long = SpriteSet.entries.sumOf { set ->
        folder(set).listFiles { f -> f.name.endsWith(".png") }?.sumOf { it.length() } ?: 0L
    }

    /** What is still to fetch for [ids], in download order. Saved and recorded-missing pictures are done. */
    fun wanted(ids: List<String>): List<Pair<SpriteSet, String>> = SpriteSet.entries.flatMap { set ->
        val done = savedIds(set) + missingIds(set)
        ids.filterNot { it in done }.map { set to it }
    }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.sprites.SpriteStoreTest"`
Expected: PASS (10 tests).

- [ ] **Step 5: Run the full suite and build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 536 tests, 0 failures.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/data/sprites/SpriteStore.kt app/src/test/java/app/pokihelp/core/data/sprites/SpriteStoreTest.kt
git commit -m "Add the offline picture store: saved files per sprite set, safe write-then-rename, 404 records and the wanted list

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Load saved pictures first (Coil mapper, image loader, slot fallback, gen5 seeding)

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/data/sprites/SpriteStore.kt` (add `localFile`)
- Create: `app/src/main/java/app/pokihelp/core/data/sprites/SpriteFileMapper.kt`
- Modify: `app/src/main/java/app/pokihelp/PokiHelpApp.kt`
- Modify: `app/src/main/java/app/pokihelp/AppContainer.kt`
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/components/SpriteSlot.kt` (the `smooth`/`useHome` block, about lines 100–115, plus two new declarations at the end of the file)
- Test (create): `app/src/test/java/app/pokihelp/core/data/sprites/SpriteFileMapperTest.kt`
- Test (create): `app/src/test/java/app/pokihelp/core/designsystem/components/SlotSourceTest.kt`

**Interfaces:**
- Consumes: `SpriteStore`, `SpriteSet`, `isSafeSpriteId`, `SpriteStore.seedGen5Missing()` (Task 1); test-side `PNG` (Task 1); `coil3.map.Mapper<T, V>` (`fun map(data: T, options: Options): V?`), `coil3.SingletonImageLoader.Factory` (`fun newImageLoader(context: PlatformContext): ImageLoader`).
- Produces:
  - `fun SpriteStore.localFile(url: String): File?` (member)
  - `class SpriteFileMapper(store: SpriteStore) : Mapper<String, File>`
  - `AppContainer.spriteStore: SpriteStore`
  - `internal enum class SlotSource { Gen5, Home }` and `internal fun slotSource(smooth: Boolean, scale: Int, gen5Failed: Boolean, homeFailed: Boolean): SlotSource` (package `app.pokihelp.core.designsystem.components`)

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/data/sprites/SpriteFileMapperTest.kt`:

```kotlin
package app.pokihelp.core.data.sprites

import app.pokihelp.core.domain.Sprites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** SpriteFileMapper is a one-line delegate to SpriteStore.localFile (Coil's Options needs an Android Context), so this is its test. */
class SpriteFileMapperTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var dir: File
    private lateinit var store: SpriteStore

    @Before fun setUp() {
        dir = tmp.newFolder("sprites")
        store = SpriteStore(dir)
        store.save(SpriteSet.Gen5Shiny, "garchomp", PNG)
    }

    @Test fun savedSpriteUrlMapsToItsFile() =
        assertEquals(store.file(SpriteSet.Gen5Shiny, "garchomp"), store.localFile(Sprites.gen5("garchomp", shiny = true)))

    @Test fun unsavedSpriteUrlStaysOnTheNetwork() {
        assertNull(store.localFile(Sprites.gen5("garchomp", shiny = false)))
        assertNull(store.localFile(Sprites.home("garchomp", shiny = true)))
    }

    @Test fun partFileDoesNotMap() {
        File(dir, "home").mkdirs()
        File(dir, "home/gardevoir.png.part").writeBytes(PNG)
        assertNull(store.localFile(Sprites.home("gardevoir", shiny = false)))
    }

    @Test fun otherUrlsAreUntouched() {
        listOf(
            Sprites.animated("garchomp", shiny = true),
            "https://example.com/sprites/gen5-shiny/garchomp.png",
            "${Sprites.BASE}/gen5-shiny/../gen5-shiny/garchomp.png",
            "${Sprites.BASE}/gen5-shiny/garchomp.gif",
            "${Sprites.BASE}/gen5-shiny",
            "${Sprites.BASE}/trainers/garchomp.png",
        ).forEach { assertNull(it, store.localFile(it)) }
    }
}
```

Create `app/src/test/java/app/pokihelp/core/designsystem/components/SlotSourceTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SlotSourceTest {
    @Test fun pixelStyleDrawsGen5() = assertEquals(SlotSource.Gen5, slotSource(smooth = false, scale = 1, gen5Failed = false, homeFailed = false))

    @Test fun failedGen5FallsBackToHome() = assertEquals(SlotSource.Home, slotSource(smooth = false, scale = 1, gen5Failed = true, homeFailed = false))

    @Test fun smoothStyleDrawsHome() = assertEquals(SlotSource.Home, slotSource(smooth = true, scale = 2, gen5Failed = false, homeFailed = false))

    @Test fun failedHomeTriesTheSavedGen5() = assertEquals(SlotSource.Gen5, slotSource(smooth = true, scale = 2, gen5Failed = false, homeFailed = true))

    @Test fun bothFailedEndsOnHomeAndItsSilhouette() =
        assertEquals(SlotSource.Home, slotSource(smooth = true, scale = 2, gen5Failed = true, homeFailed = true))

    @Test fun boxTooSmallForWholePixelsNeverDrawsGen5() {
        assertEquals(SlotSource.Home, slotSource(smooth = false, scale = 0, gen5Failed = false, homeFailed = false))
        assertEquals(SlotSource.Home, slotSource(smooth = true, scale = 0, gen5Failed = false, homeFailed = true))
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.sprites.SpriteFileMapperTest" --tests "app.pokihelp.core.designsystem.components.SlotSourceTest"`
Expected: compilation FAILS with "Unresolved reference 'localFile'" and "Unresolved reference 'slotSource'".

- [ ] **Step 3: Add `localFile` to `SpriteStore`**

In `SpriteStore.kt`, add this member right after `fun file(...)`:

```kotlin
    /** The saved file for a Showdown sprite URL ([SpriteSet.url]); null when it isn't saved or isn't a sprite URL. */
    fun localFile(url: String): File? {
        val prefix = "${Sprites.BASE}/"
        if (!url.startsWith(prefix)) return null
        val parts = url.removePrefix(prefix).split('/', limit = 2)
        if (parts.size != 2) return null
        val set = SpriteSet.entries.firstOrNull { it.folder == parts[0] } ?: return null
        val id = parts[1].removeSuffix(".png").takeIf { it != parts[1] && isSafeSpriteId(it) } ?: return null
        return file(set, id).takeIf { it.isFile }
    }
```

- [ ] **Step 4: Add `slotSource` and use it in `SpriteSlot`**

At the end of `SpriteSlot.kt` (before the `SpriteSlotSamples` preview helper), add:

```kotlin
internal enum class SlotSource { Gen5, Home }

/**
 * Which picture a slot draws. Gen5 pixel art when it fits at a whole-number scale and hasn't failed; HOME for the Smooth style,
 * small boxes or failed gen5. When HOME fails (offline, not saved) a slot tries gen5, which loads if it was saved (spec §2).
 */
internal fun slotSource(smooth: Boolean, scale: Int, gen5Failed: Boolean, homeFailed: Boolean): SlotSource = when {
    scale == 0 || gen5Failed -> SlotSource.Home
    smooth && !homeFailed -> SlotSource.Home
    else -> SlotSource.Gen5
}
```

In `SpriteSlot`, replace this block:

```kotlin
            if (spriteId == null) { silhouette(); return@Box }
            val smooth: @Composable () -> Unit = {
                SpriteLayers(
                    Sprites.home(spriteId, shiny), Modifier.size(size * 0.8f), ContentScale.Fit, FilterQuality.Low, shadow,
                    dxPx = with(LocalDensity.current) { (size * 0.03f).toPx() }, castShadow = bobUp == null,
                    onLoaded = {}, onError = {}, loadingContent = { silhouette() },
                )
            }
            val boxPx = with(LocalDensity.current) { (size * 0.8f).roundToPx() }
            val scale = Sprites.pixelScale(Sprites.GEN5_PX, boxPx)
            val url = Sprites.gen5(spriteId, shiny)
            var useHome by remember(url) { mutableStateOf(Sprites.isGen5Missing(url)) }
            var loaded by remember(url) { mutableStateOf(false) }
            // Smooth style, tiles too small to crop safely, or no gen5 art (e.g. new Champions forms) -> HOME render.
            if (style == SpriteStyle.Smooth || scale == 0 || useHome) smooth() else {
```

with:

```kotlin
            if (spriteId == null) { silhouette(); return@Box }
            val url = Sprites.gen5(spriteId, shiny)
            var homeFailed by remember(url) { mutableStateOf(false) }
            val smooth: @Composable () -> Unit = {
                SpriteLayers(
                    Sprites.home(spriteId, shiny), Modifier.size(size * 0.8f), ContentScale.Fit, FilterQuality.Low, shadow,
                    dxPx = with(LocalDensity.current) { (size * 0.03f).toPx() }, castShadow = bobUp == null,
                    onLoaded = {}, onError = { homeFailed = true }, loadingContent = { silhouette() },
                )
            }
            val boxPx = with(LocalDensity.current) { (size * 0.8f).roundToPx() }
            val scale = Sprites.pixelScale(Sprites.GEN5_PX, boxPx)
            var useHome by remember(url) { mutableStateOf(Sprites.isGen5Missing(url)) }
            var loaded by remember(url) { mutableStateOf(false) }
            // Smooth style, tiles too small to crop safely, or no gen5 art (e.g. new Champions forms) -> HOME render;
            // a failed HOME (offline, not saved) tries the gen5 picture, which loads from disk once saved.
            if (slotSource(style == SpriteStyle.Smooth, scale, gen5Failed = useHome, homeFailed = homeFailed) == SlotSource.Home) smooth() else {
```

The rest of the gen5 branch (whole-number `drawDp`, `FilterQuality.None`, the 404 `onError`) stays as it is.

- [ ] **Step 5: Create the mapper**

Create `app/src/main/java/app/pokihelp/core/data/sprites/SpriteFileMapper.kt`:

```kotlin
package app.pokihelp.core.data.sprites

import coil3.map.Mapper
import coil3.request.Options
import java.io.File

/** Sends a Showdown sprite URL to its saved file, so Coil reads the disk instead of the network. Anything else passes through. */
class SpriteFileMapper(private val store: SpriteStore) : Mapper<String, File> {
    override fun map(data: String, options: Options): File? = store.localFile(data)
}
```

- [ ] **Step 6: Wire the store and the image loader**

In `AppContainer.kt`, add after `val teams = TeamsStore(context.teamsDataStore)`:

```kotlin
    val spriteStore = SpriteStore(File(context.filesDir, "sprites"))
```

and add after the `val appScope = ...` line:

```kotlin
    init {
        // Known gen5 404s from earlier runs, so slots go straight to the HOME picture.
        appScope.launch(Dispatchers.IO) { spriteStore.seedGen5Missing() }
    }
```

Imports: `app.pokihelp.core.data.sprites.SpriteStore`, `kotlinx.coroutines.launch`.

Replace `PokiHelpApp.kt` with:

```kotlin
package app.pokihelp

import android.app.Activity
import android.app.Application
import android.os.Bundle
import app.pokihelp.core.data.sprites.SpriteFileMapper
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader

class PokiHelpApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    private var resumedCount = 0
    val isInForeground: Boolean get() = resumedCount > 0

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) { resumedCount++ }
            override fun onActivityPaused(activity: Activity) { resumedCount-- }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    /** Coil's default loader plus one mapper: saved Pokémon pictures load from disk before the network. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context).components { add(SpriteFileMapper(container.spriteStore)) }.build()
}
```

- [ ] **Step 7: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.sprites.SpriteFileMapperTest" --tests "app.pokihelp.core.designsystem.components.SlotSourceTest"`
Expected: PASS (4 + 6 tests).

- [ ] **Step 8: Run the full suite and build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 546 tests, 0 failures.

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/data/sprites app/src/main/java/app/pokihelp/PokiHelpApp.kt app/src/main/java/app/pokihelp/AppContainer.kt app/src/main/java/app/pokihelp/core/designsystem/components/SpriteSlot.kt app/src/test/java/app/pokihelp/core/data/sprites/SpriteFileMapperTest.kt app/src/test/java/app/pokihelp/core/designsystem/components/SlotSourceTest.kt
git commit -m "Load saved Pokémon pictures before the network, and show the saved pixel picture when the big one is missing

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Background downloader, network check and lifecycle hookup

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/data/sprites/SpriteDownloader.kt`
- Create: `app/src/main/java/app/pokihelp/core/data/sprites/SpriteNetwork.kt`
- Modify: `app/src/main/java/app/pokihelp/AppContainer.kt`
- Modify: `app/src/main/java/app/pokihelp/MainActivity.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Test (create): `app/src/test/java/app/pokihelp/core/data/sprites/SpriteDownloaderTest.kt`
- Test (create): `app/src/test/java/app/pokihelp/core/data/sprites/OkHttpSpriteFetcherTest.kt`

**Interfaces:**
- Consumes: `SpriteStore` (`wanted`, `save`, `recordMissing`, `deleteParts`, `bytesSaved`), `SpriteSet.url`, `spriteIds` (Task 1); `AppContainer.spriteStore` (Task 2); test-side `PNG` (Task 1); `DataRepository.data: StateFlow<GameData?>`; `AppContainer.http: OkHttpClient`.
- Produces (package `app.pokihelp.core.data.sprites`):
  - `data class SpriteProgress(val saved: Int = 0, val total: Int = 0, val bytes: Long = 0, val running: Boolean = false)`
  - `enum class NetworkKind { None, Metered, Unmetered }`, `fun interface NetworkCheck { fun current(): NetworkKind }`
  - `sealed interface SpriteFetch { class Body(val bytes: ByteArray); data object NotFound; data object Failed }`, `fun interface SpriteFetcher { suspend fun fetch(url: String): SpriteFetch }`
  - `internal const val MAX_IN_FLIGHT = 2`, `internal const val MAX_FAILURES_IN_A_ROW = 5`
  - `class SpriteDownloader(store, fetcher, network, io: CoroutineDispatcher = Dispatchers.IO)` with `val progress: StateFlow<SpriteProgress>`, `fun downloadNow()`, `suspend fun runWhileStarted(data: Flow<GameData?>)`, `internal suspend fun pass(data: GameData, manual: Boolean)`
  - `class OkHttpSpriteFetcher(client: OkHttpClient) : SpriteFetcher`, `class AndroidNetworkCheck(context: Context) : NetworkCheck`
  - `AppContainer.sprites: SpriteDownloader`

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/data/sprites/SpriteDownloaderTest.kt`:

```kotlin
package app.pokihelp.core.data.sprites

import app.pokihelp.TestData
import app.pokihelp.core.data.GameData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SpriteDownloaderTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var store: SpriteStore
    private var net = NetworkKind.Unmetered
    private val urls = mutableListOf<String>()
    private var inFlight = 0
    private var maxInFlight = 0
    private var answer: (String) -> SpriteFetch = { SpriteFetch.Body(PNG) }
    private var onCall: (Int) -> Unit = {}

    /** Every request takes 10ms of virtual time; records order and how many run at once. */
    private val fetcher = SpriteFetcher { url ->
        urls += url
        onCall(urls.size)
        inFlight++
        maxInFlight = maxOf(maxInFlight, inFlight)
        try { delay(10); answer(url) } finally { inFlight-- }
    }

    private val two = TestData.data(listOf(TestData.garchomp, TestData.gardevoir)) // 8 pictures
    private val five = TestData.data() // 5 species, 20 pictures

    @Before fun setUp() { store = SpriteStore(tmp.newFolder("sprites")) }

    private fun TestScope.downloader() = SpriteDownloader(store, fetcher, { net }, StandardTestDispatcher(testScheduler))

    @Test fun automaticRunWaitsForUnmetered() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        d.pass(two, manual = false)
        assertEquals(0, urls.size)
        assertEquals(SpriteProgress(saved = 0, total = 8, bytes = 0, running = false), d.progress.value)
    }

    @Test fun downloadNowMayUseMeteredButNeedsANetwork() = runTest {
        val d = downloader()
        net = NetworkKind.None
        d.pass(two, manual = true)
        assertEquals(0, urls.size)
        net = NetworkKind.Metered
        d.pass(two, manual = true)
        assertEquals(8, urls.size)
        assertEquals(SpriteProgress(8, 8, 8L * PNG.size, running = false), d.progress.value)
    }

    @Test fun smallPixelSetsComeFirst() = runTest {
        downloader().pass(two, manual = false)
        val ids = listOf("garchomp", "gardevoir")
        assertEquals(SpriteSet.entries.flatMap { set -> ids.map(set::url) }, urls)
    }

    @Test fun atMostTwoInFlight() = runTest {
        downloader().pass(five, manual = false)
        assertEquals(20, urls.size)
        assertEquals(MAX_IN_FLIGHT, maxInFlight)
    }

    @Test fun only404IsRecordedMissing() = runTest {
        answer = { url ->
            when (url) {
                SpriteSet.Gen5.url("garchomp") -> SpriteFetch.NotFound
                SpriteSet.Gen5.url("gardevoir") -> SpriteFetch.Failed
                else -> SpriteFetch.Body(PNG)
            }
        }
        val d = downloader()
        d.pass(two, manual = false)
        assertEquals(setOf("garchomp"), store.missingIds(SpriteSet.Gen5))
        assertTrue(store.savedIds(SpriteSet.Gen5).isEmpty())
        assertEquals(7, d.progress.value.saved) // 6 saved + 1 missing count as done
        urls.clear()
        answer = { SpriteFetch.Body(PNG) }
        d.pass(two, manual = false)
        assertEquals(listOf(SpriteSet.Gen5.url("gardevoir")), urls) // the failure is retried on a later pass, the 404 is not
        assertEquals(8, d.progress.value.saved)
    }

    @Test fun progressStartsFromWhatIsAlreadyDone() = runTest {
        store.save(SpriteSet.Gen5, "garchomp", PNG)
        store.recordMissing(SpriteSet.HomeShiny, "gardevoir")
        val d = downloader()
        net = NetworkKind.None
        d.pass(two, manual = false)
        assertEquals(SpriteProgress(2, 8, PNG.size.toLong(), running = false), d.progress.value)
        net = NetworkKind.Unmetered
        d.pass(two, manual = false)
        assertEquals(6, urls.size)
        assertEquals(SpriteProgress(8, 8, 7L * PNG.size, running = false), d.progress.value)
    }

    @Test fun stopsQuietlyWhenTheNetworkDrops() = runTest {
        onCall = { if (it == 3) net = NetworkKind.None }
        val d = downloader()
        d.pass(five, manual = false)
        assertTrue("${urls.size} requests", urls.size in 3..4)
        assertFalse(d.progress.value.running)
    }

    @Test fun stopsAfterFailuresInARow() = runTest {
        answer = { SpriteFetch.Failed }
        val d = downloader()
        d.pass(five, manual = false)
        assertTrue("${urls.size} requests", urls.size <= MAX_FAILURES_IN_A_ROW + 1)
        assertFalse(d.progress.value.running)
    }

    @Test fun cancellingStopsWithoutHalfFiles() = runTest {
        val d = downloader()
        val job = launch { d.pass(five, manual = false) }
        advanceTimeBy(15) // two finished at 10ms, two more in flight
        assertTrue(d.progress.value.running)
        job.cancel()
        advanceUntilIdle()
        assertEquals(4, urls.size)
        assertEquals(2, SpriteSet.entries.sumOf { store.savedIds(it).size })
        assertFalse(d.progress.value.running)
        assertTrue(tmp.root.walk().none { it.name.endsWith(".part") })
    }

    @Test fun newSpeciesAndDownloadNowStartPasses() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        val data = MutableStateFlow<GameData?>(null)
        val job = launch { d.runWhileStarted(data) }
        data.value = TestData.data(listOf(TestData.garchomp))
        advanceUntilIdle()
        assertEquals(0, urls.size) // automatic run on a metered network
        d.downloadNow()
        advanceUntilIdle()
        assertEquals(4, urls.size) // Download now ignores the unmetered rule
        net = NetworkKind.Unmetered
        data.value = two
        advanceUntilIdle()
        assertEquals(8, urls.size) // a data update: only the new species' four pictures
        assertEquals(SpriteProgress(8, 8, 8L * PNG.size, running = false), d.progress.value)
        job.cancel()
    }

    @Test fun downloadNowOverrideLastsOneRun() = runTest {
        net = NetworkKind.Metered
        val d = downloader()
        val data = MutableStateFlow<GameData?>(TestData.data(listOf(TestData.garchomp)))
        val job = launch { d.runWhileStarted(data) }
        d.downloadNow()
        advanceUntilIdle()
        assertEquals(4, urls.size)
        data.value = two
        advanceUntilIdle()
        assertEquals(4, urls.size) // the data change is an automatic run again, still metered
        job.cancel()
    }
}
```

Create `app/src/test/java/app/pokihelp/core/data/sprites/OkHttpSpriteFetcherTest.kt`:

```kotlin
package app.pokihelp.core.data.sprites

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** An application interceptor answers every call, so no request leaves the machine. */
class OkHttpSpriteFetcherTest {
    private val url = SpriteSet.Gen5.url("garchomp")

    private fun answering(code: Int, body: ByteArray = ByteArray(0)) = OkHttpSpriteFetcher(
        OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("test")
                .body(body.toResponseBody()).build()
        }.build(),
    )

    @Test fun okIsTheWholeBody() = runTest {
        val r = answering(200, PNG).fetch(url)
        assertTrue(r is SpriteFetch.Body && r.bytes.contentEquals(PNG))
    }

    @Test fun only404IsNotFound() = runTest {
        assertEquals(SpriteFetch.NotFound, answering(404).fetch(url))
        assertEquals(SpriteFetch.Failed, answering(500).fetch(url))
        assertEquals(SpriteFetch.Failed, answering(403).fetch(url))
    }

    @Test fun networkErrorIsFailed() = runTest {
        val f = OkHttpSpriteFetcher(OkHttpClient.Builder().addInterceptor { throw IOException("offline") }.build())
        assertEquals(SpriteFetch.Failed, f.fetch(url))
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.sprites.SpriteDownloaderTest" --tests "app.pokihelp.core.data.sprites.OkHttpSpriteFetcherTest"`
Expected: compilation FAILS with "Unresolved reference 'SpriteFetcher'" (and `SpriteDownloader`, `NetworkKind`, `OkHttpSpriteFetcher`).

- [ ] **Step 3: Write the downloader**

Create `app/src/main/java/app/pokihelp/core/data/sprites/SpriteDownloader.kt`:

```kotlin
package app.pokihelp.core.data.sprites

import app.pokihelp.core.data.GameData
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/** Offline-pictures status. [saved] counts pictures saved or recorded missing (both are done); [bytes] is the saved files' size. */
data class SpriteProgress(val saved: Int = 0, val total: Int = 0, val bytes: Long = 0, val running: Boolean = false)

enum class NetworkKind { None, Metered, Unmetered }

fun interface NetworkCheck { fun current(): NetworkKind }

sealed interface SpriteFetch {
    class Body(val bytes: ByteArray) : SpriteFetch
    /** HTTP 404: Showdown has no such picture. */
    data object NotFound : SpriteFetch
    /** Anything else (timeout, no network, 5xx): retried on a later pass. */
    data object Failed : SpriteFetch
}

fun interface SpriteFetcher { suspend fun fetch(url: String): SpriteFetch }

/** Polite to Showdown: two requests at a time, and a run gives up after this many failures in a row. */
internal const val MAX_IN_FLIGHT = 2
internal const val MAX_FAILURES_IN_A_ROW = 5

/** Saves every picture the data needs while the app is on screen: automatically on unmetered networks, on any network for Download now. */
class SpriteDownloader(
    private val store: SpriteStore,
    private val fetcher: SpriteFetcher,
    private val network: NetworkCheck,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _progress = MutableStateFlow(SpriteProgress())
    val progress: StateFlow<SpriteProgress> = _progress.asStateFlow()
    private val nowTaps = MutableStateFlow(0)
    private var handledTaps = 0

    /** Settings "Download now": the next pass may use a metered network. */
    fun downloadNow() = nowTaps.update { it + 1 }

    /** Collect while the activity is at least STARTED: one pass per data change or Download-now tap. Cancelling stops the pass. */
    suspend fun runWhileStarted(data: Flow<GameData?>) {
        combine(data.filterNotNull(), nowTaps) { d, taps -> d to taps }.collectLatest { (d, taps) ->
            val manual = taps != handledTaps
            handledTaps = taps
            pass(d, manual)
        }
    }

    internal suspend fun pass(data: GameData, manual: Boolean): Unit = withContext(io) {
        store.deleteParts()
        val ids = spriteIds(data)
        val todo = store.wanted(ids)
        val total = ids.size * SpriteSet.entries.size
        _progress.value = SpriteProgress(total - todo.size, total, store.bytesSaved())
        if (todo.isEmpty() || !allowed(manual)) return@withContext
        _progress.update { it.copy(running = true) }
        val queue = ConcurrentLinkedQueue(todo)
        val failuresInARow = AtomicInteger()
        try {
            coroutineScope {
                repeat(MAX_IN_FLIGHT) {
                    launch {
                        while (failuresInARow.get() < MAX_FAILURES_IN_A_ROW && allowed(manual)) {
                            val (set, id) = queue.poll() ?: break
                            val done = when (val r = fetcher.fetch(set.url(id))) {
                                is SpriteFetch.Body -> store.save(set, id, r.bytes).also { saved ->
                                    if (saved) _progress.update { p -> p.copy(saved = p.saved + 1, bytes = p.bytes + r.bytes.size) }
                                }
                                SpriteFetch.NotFound -> {
                                    store.recordMissing(set, id)
                                    _progress.update { p -> p.copy(saved = p.saved + 1) }
                                    true
                                }
                                SpriteFetch.Failed -> false
                            }
                            if (done) failuresInARow.set(0) else failuresInARow.incrementAndGet()
                        }
                    }
                }
            }
        } finally {
            _progress.update { it.copy(running = false) }
        }
    }

    /** Checked before every request, so a run stops quietly when the network turns metered or drops. */
    private fun allowed(manual: Boolean) = when (network.current()) {
        NetworkKind.Unmetered -> true
        NetworkKind.Metered -> manual
        NetworkKind.None -> false
    }
}
```

- [ ] **Step 4: Write the Android adapters**

Create `app/src/main/java/app/pokihelp/core/data/sprites/SpriteNetwork.kt`:

```kotlin
package app.pokihelp.core.data.sprites

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** One plain GET over the app's client: OkHttp's default user agent, no other headers, nothing about the user. */
class OkHttpSpriteFetcher(private val client: OkHttpClient) : SpriteFetcher {
    override suspend fun fetch(url: String): SpriteFetch = try {
        // Interruptible, so leaving the app cancels the call instead of waiting for the timeout.
        runInterruptible(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                when {
                    r.isSuccessful -> SpriteFetch.Body(r.body.bytes())
                    r.code == 404 -> SpriteFetch.NotFound
                    else -> SpriteFetch.Failed
                }
            }
        }
    } catch (e: IOException) {
        currentCoroutineContext().ensureActive() // an interrupted call is a cancellation, not a failure
        SpriteFetch.Failed
    }
}

/** Unmetered means Wi-Fi-like and validated (spec §3); any other active network is Metered. Needs ACCESS_NETWORK_STATE. */
class AndroidNetworkCheck(context: Context) : NetworkCheck {
    private val cm = context.getSystemService(ConnectivityManager::class.java)

    override fun current(): NetworkKind {
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetworkKind.None
        val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return if (unmetered) NetworkKind.Unmetered else NetworkKind.Metered
    }
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.sprites.SpriteDownloaderTest" --tests "app.pokihelp.core.data.sprites.OkHttpSpriteFetcherTest"`
Expected: PASS (11 + 3 tests).

- [ ] **Step 6: Wire it into the app**

In `AppContainer.kt`, add after the `val spriteStore = ...` line from Task 2:

```kotlin
    val sprites = SpriteDownloader(spriteStore, OkHttpSpriteFetcher(http), AndroidNetworkCheck(context))
```

Imports: `app.pokihelp.core.data.sprites.AndroidNetworkCheck`, `app.pokihelp.core.data.sprites.OkHttpSpriteFetcher`, `app.pokihelp.core.data.sprites.SpriteDownloader`.

In `MainActivity.onCreate`, after `setContent { PokiHelpAppUi(container) }`, add:

```kotlin
        // Offline pictures download only while the app is on screen; stopping cancels the pass and the next start resumes it.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { container.sprites.runWhileStarted(container.repository.data) }
        }
```

Imports: `androidx.lifecycle.Lifecycle`, `androidx.lifecycle.lifecycleScope`, `androidx.lifecycle.repeatOnLifecycle`, `kotlinx.coroutines.launch`.

In `app/src/main/AndroidManifest.xml`, add after the `INTERNET` permission:

```xml
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

- [ ] **Step 7: Run the full suite and build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 560 tests, 0 failures.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/data/sprites app/src/main/java/app/pokihelp/AppContainer.kt app/src/main/java/app/pokihelp/MainActivity.kt app/src/main/AndroidManifest.xml app/src/test/java/app/pokihelp/core/data/sprites
git commit -m "Download every Pokémon picture while the app is open on Wi-Fi, two at a time, stopping quietly when the network changes

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Settings row "Offline pictures"

**Files:**
- Modify: `app/src/main/java/app/pokihelp/feature/settings/SettingsViewModel.kt`
- Modify: `app/src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt:205-207`
- Test (create): `app/src/test/java/app/pokihelp/feature/settings/OfflineStatusTest.kt`

**Interfaces:**
- Consumes: `SpriteProgress`, `SpriteDownloader.progress`, `SpriteDownloader.downloadNow()`, `AppContainer.sprites` (Task 3); `PixelIcons.check/download/clock`, `PixelIcon(icon, contentDescription, modifier, size, tint)`, `PixelButton(text, onClick, modifier, style, icon, enabled, pressed, maxLines, shorter)`.
- Produces (package `app.pokihelp.feature.settings`):
  - `enum class OfflineIcon { Saved, Downloading, Waiting }`
  - `data class OfflineStatus(val icon: OfflineIcon, val text: String, val canDownload: Boolean)`
  - `fun offlineStatus(p: SpriteProgress): OfflineStatus`, `internal fun megabytes(bytes: Long): String`
  - `SettingsViewModel(repo, prefs, updates, offlinePictures: StateFlow<SpriteProgress>, downloadPictures: () -> Unit)` with `fun downloadPicturesNow()`
  - `SettingsContent(..., pictures: OfflineStatus, onDownloadPictures: () -> Unit, modifier)`

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/feature/settings/OfflineStatusTest.kt`:

```kotlin
package app.pokihelp.feature.settings

import app.pokihelp.core.data.sprites.SpriteProgress
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineStatusTest {
    private val mb = 1_048_576L

    @Test fun partlySaved() = assertEquals(
        OfflineStatus(OfflineIcon.Waiting, "612 of 1580 saved · 31 MB", canDownload = true),
        offlineStatus(SpriteProgress(saved = 612, total = 1580, bytes = 31 * mb, running = false)),
    )

    @Test fun downloading() = assertEquals(
        OfflineStatus(OfflineIcon.Downloading, "Downloading · 612 of 1580", canDownload = false),
        offlineStatus(SpriteProgress(612, 1580, 31 * mb, running = true)),
    )

    @Test fun allSaved() = assertEquals(
        OfflineStatus(OfflineIcon.Saved, "All saved · 58 MB", canDownload = false),
        offlineStatus(SpriteProgress(1580, 1580, 58 * mb, running = false)),
    )

    @Test fun allSavedWinsWhileThePassWindsDown() =
        assertEquals(OfflineIcon.Saved, offlineStatus(SpriteProgress(1580, 1580, 58 * mb, running = true)).icon)

    @Test fun beforeTheFirstPass() = assertEquals(
        OfflineStatus(OfflineIcon.Waiting, "Checking…", canDownload = false),
        offlineStatus(SpriteProgress()),
    )

    @Test fun megabytesRoundUp() {
        assertEquals("0 MB", megabytes(0))
        assertEquals("1 MB", megabytes(300_000))
        assertEquals("1 MB", megabytes(mb))
        assertEquals("2 MB", megabytes(mb + 1))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.settings.OfflineStatusTest"`
Expected: compilation FAILS with "Unresolved reference 'offlineStatus'".

- [ ] **Step 3: View model and status mapping**

In `SettingsViewModel.kt`, change the constructor to:

```kotlin
class SettingsViewModel(
    private val repo: DataRepository,
    val prefs: Preferences,
    val updates: UpdateController,
    /** Offline-pictures progress (SpriteDownloader.progress). */
    val offlinePictures: StateFlow<SpriteProgress>,
    private val downloadPictures: () -> Unit,
) : ViewModel() {
```

add inside the class, after `setFormat`:

```kotlin
    fun downloadPicturesNow() = downloadPictures()
```

and add at the end of the file:

```kotlin
enum class OfflineIcon { Saved, Downloading, Waiting }

/** The Offline pictures row: an icon plus words, never colour alone; Download now only when some are missing and no pass runs. */
data class OfflineStatus(val icon: OfflineIcon, val text: String, val canDownload: Boolean)

fun offlineStatus(p: SpriteProgress): OfflineStatus = when {
    p.total == 0 -> OfflineStatus(OfflineIcon.Waiting, "Checking…", canDownload = false)
    p.saved >= p.total -> OfflineStatus(OfflineIcon.Saved, "All saved · ${megabytes(p.bytes)}", canDownload = false)
    p.running -> OfflineStatus(OfflineIcon.Downloading, "Downloading · ${p.saved} of ${p.total}", canDownload = false)
    else -> OfflineStatus(OfflineIcon.Waiting, "${p.saved} of ${p.total} saved · ${megabytes(p.bytes)}", canDownload = true)
}

/** Whole megabytes, rounded up so a few saved pictures never read "0 MB". */
internal fun megabytes(bytes: Long): String = "${(bytes + 1_048_575) / 1_048_576} MB"
```

Import: `app.pokihelp.core.data.sprites.SpriteProgress`.

- [ ] **Step 4: Wire the view model** (the new constructor parameters break the main source set until this is done)

In `ui/PokiHelpAppUi.kt`, replace:

```kotlin
        factory = viewModelFactory { initializer { SettingsViewModel(container.repository, prefs, container.updates) } },
```

with:

```kotlin
        factory = viewModelFactory {
            initializer { SettingsViewModel(container.repository, prefs, container.updates, container.sprites.progress, container.sprites::downloadNow) }
        },
```

- [ ] **Step 5: Run test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.settings.OfflineStatusTest"`
Expected: PASS (6 tests).

- [ ] **Step 6: The Settings row**

In `SettingsScreen.kt`:

1. In `SettingsScreen`, after `val update by vm.updates.state.collectAsStateWithLifecycle()`, add:

```kotlin
    val pictures by vm.offlinePictures.collectAsStateWithLifecycle()
```

and in its `SettingsContent(...)` call, after `haptics = haptics, onHaptics = vm::setHaptics, sounds = sounds, onSounds = vm::setSounds,`, add:

```kotlin
        pictures = offlineStatus(pictures), onDownloadPictures = vm::downloadPicturesNow,
```

2. In the `SettingsContent` parameter list, replace `haptics: Boolean, onHaptics: (Boolean) -> Unit, sounds: Boolean, onSounds: (Boolean) -> Unit,` with:

```kotlin
    haptics: Boolean, onHaptics: (Boolean) -> Unit, sounds: Boolean, onSounds: (Boolean) -> Unit,
    pictures: OfflineStatus, onDownloadPictures: () -> Unit,
```

3. After `item { SwitchRow("Sounds", "8-bit blips. Follows silent mode", sounds, onSounds) }`, add:

```kotlin
        item { OfflinePicturesRow(pictures, onDownloadPictures) }
```

4. After the `SwitchRow` composable, add:

```kotlin
/** Status as an icon plus words; the text wraps between words at 320dp/font 1.3 instead of truncating. */
@Composable
private fun OfflinePicturesRow(status: OfflineStatus, onDownload: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = screenPadding(), vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text("Offline pictures", style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val icon = when (status.icon) {
                OfflineIcon.Saved -> PixelIcons.check
                OfflineIcon.Downloading -> PixelIcons.download
                OfflineIcon.Waiting -> PixelIcons.clock
            }
            PixelIcon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(status.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (status.canDownload) PixelButton(
            "Download now", onDownload, Modifier.padding(top = Spacing.xs), style = PixelButtonStyle.Secondary,
            icon = PixelIcons.download, shorter = listOf("Download"),
        )
    }
}
```

5. In `SettingsPreview`, after `haptics = true, onHaptics = {}, sounds = false, onSounds = {},`, add:

```kotlin
            pictures = offlineStatus(SpriteProgress(612, 1580, 31L * 1_048_576, running = false)), onDownloadPictures = {},
```

Import: `app.pokihelp.core.data.sprites.SpriteProgress`.

- [ ] **Step 7: Run the full suite and build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 566 tests, 0 failures.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/feature/settings app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/feature/settings/OfflineStatusTest.kt
git commit -m "Show offline picture progress in Settings, with a Download now button while some are missing

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

## Acceptance (spec "Testing", after Task 4)

- Unit tests:
  - Wanted list, `.part` handling, 404 records and seeding (`SpriteStoreTest`).
  - Saved-only mapping and untouched other URLs (`SpriteFileMapperTest`), plus the slot fallback (`SlotSourceTest`).
  - Unmetered rule and its override, 2 in flight, download order, cancellation, stopping on network loss or failures, and progress counting (`SpriteDownloaderTest`). 200, 404 and other mapping (`OkHttpSpriteFetcherTest`).
  - Status strings (`OfflineStatusTest`).
  - The existing 526 tests stay green (about 566 in total).
- Emulator check on cma_16 only, with screenshots:
  - Fresh install on Wi-Fi: the download finishes, and Settings shows "All saved · N MB" with the check icon.
  - Airplane mode, force-stop and reopen. Home, the Dex list (scroll it), Calc, Teams and Pokémon detail (normal and shiny, a Mega) all show pictures. Pixel pictures still look crisp (whole-number scale, no filtering).
  - Background the app mid-download and reopen: it resumes, and the count never goes past the total (no duplicates).
  - On mobile data (emulator: `adb shell svc wifi disable` with cellular on): no automatic download, and "Download now" starts one.
  - Settings row at 411dp/font 1.0 and 320dp/font 1.3, light and dark: no mid-word breaks or truncation, and the button is at least 48dp tall.
  - No FATAL or ANR in logcat.
