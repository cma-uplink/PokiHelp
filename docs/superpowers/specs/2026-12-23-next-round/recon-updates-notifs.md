# Wardeko: update dialog + 4 notification types. Recon and design

Repo `C:/Claude Projects/rd-int`, branch `redesign`, HEAD 4501531f. App code root: `app/src/main/java/app/pokihelp/` (written `~/`). Tests: `app/src/test/java/app/pokihelp/`. Current version 0.17.0 (`app/build.gradle.kts:8`), minSdk 26, targetSdk 37.

Read-only recon. No code was edited.

---
## A. What exists today (findings)

### A1. Update checker
- `~/core/data/update/AppUpdateChecker.kt`
  - `check(force=false): AppUpdateResult` (:27). Sealed `AppUpdateResult { Available(release), UpToDate, Failed }` (:11-15). Never throws, one `Mutex`.
  - Cache: `filesDir/app-update/app_release.json` (raw GitHub JSON) + `app_update_check.txt` (epoch ms stamp). A network check only when `force` or older than `CHECK_INTERVAL_MS` = 6 h (:54). Newer = `release.versionCode > currentVersionCode`.
  - URL: `BuildConfig.RELEASES_URL` = `https://api.github.com/repos/cma-uplink/PokiHelp/releases/latest` (`app/build.gradle.kts:31`). `BuildConfig.UPDATER_ENABLED` is false in debug, true in release (:47, :52).
- `~/core/data/update/AppRelease.kt`
  - `data class AppRelease(versionName, versionCode, notes, pageUrl)` (:19-24). **No APK url, size or digest yet.**
  - `GhAsset` only has `name` (:27). `GhRelease` has `tag_name, html_url, body, draft, prerelease, assets` (:30-37).
  - `parseRelease` (:47) refuses drafts, prereleases, bad tags (`versionCodeOf`: `a*10000+b*100+c`, :41), untrusted page url (`isTrustedReleaseUrl`, :12, https github.com `/cma-uplink/PokiHelp/releases/...`), and releases with no `.apk` asset (:52).
  - Notes = GitHub `body`, trimmed (:56). `.github/workflows/release.yml:51-52` builds the body from the CHANGELOG.md section of that version. So notes are **long markdown bullets**: 1-3 sentences each, 7+ bullets (see CHANGELOG 0.17.0).
- `~/core/data/update/UpdateController.kt`
  - `UpdateState { Idle, Checking, UpToDate, Available(release), Failed(message) }` (:9-16). `state: StateFlow` (:24). `check(force)` (:26) is a no-op when `!enabled` or already Checking. `dismiss()` (:38) sets Idle.
  - Comment on `Available` (:13) says "Bitto never downloads or installs APKs itself". Update that comment.
- Wiring: `~/AppContainer.kt:137-141` builds `updateChecker` (own `OkHttpFetcher`, 60 s, dir `filesDir/app-update`) and `val updates = UpdateController(...)` with `appScope`. `:142-145` deletes the old `cacheDir/updates`.
- Launch check: `~/ui/PokiHelpAppUi.kt:364` creates `AppViewModel(..., launchAppUpdateCheck = { container.updates.check(force = false) })`. `~/ui/AppViewModel.kt` runs it once in `init` (~:44-47), after `repo.load()`.
- Home card: `~/feature/home/HomeViewModel.kt:84` `HomeUiState(update)`, `:119` takes `updates`, `:216` collects `updates.state` into the state, `:221` `onDismissUpdate = updates.dismiss()`. `~/feature/home/HomeScreen.kt:180` `if (state.update.shownRelease() != null) item(key="update") { UpdateCard(...) }`. `~/feature/home/HomeCards.kt:136` `shownRelease()`, `:140-160` `UpdateCard` (PixelCard, notes clamped to 3 lines with a "What's new" toggle, "Open download page" button, `UPDATE_HOW_TO` text at :162).
- Settings: `~/feature/settings/SettingsScreen.kt:74` `val update by vm.updates.state.collectAsStateWithLifecycle()`, `:85` `onCheckApp = { vm.updates.check(force = true) }`, `:219-251` `AppUpdateRow`. Its `Available` branch (:231-237) has a gold "Download" `PixelButton` that opens `pageUrl`, plus `UPDATE_HOW_TO`. `SettingsViewModel.kt:24` holds `val updates`.

### A2. Notifications today
- Channel: only one, `SEASON_CHANNEL = "season_goals"` (`~/feature/ranked/SeasonReminderReceiver.kt:26`), `IMPORTANCE_LOW`, created lazily at each post (:77-81). Notification id 7001 (:27).
- Icon: `R.drawable.ic_stat_season` (:85), `res/drawable/ic_stat_season.xml`. It is **generated** by `SeasonIconTest` ("Do not edit": regen with `-PregenIcons`). There is no other stat icon.
- `SeasonReminders` object (:46-95): weekly inexact alarm (`AlarmManager.setAndAllowWhileIdle`, :54) for Sun 18:00. `needsPermission(ctx)` (:68, API 33+ and not granted), `canNotify` (:71), `post(ctx, text)` (:73).
- `SeasonAlarmReceiver` (:98, not exported), `SeasonBootReceiver` (:120, exported; answers only `REARM_ACTIONS` :30 = BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_CHANGED, TIMEZONE_CHANGED). Both use `goAsync()` + `CoroutineScope(Dispatchers.IO)`. They read stores directly with no container.
- Alarm re-armed at each start: `AppContainer.kt:127` `SeasonReminders.syncStored(context)`.
- **"Season" here = the user's own ranked season goals** (`~/feature/ranked/SeasonStore.kt:35 data class Season`, `Seasons.kt:115 defaultSeason`). It is NOT a game regulation or ladder season. So item (b) has no existing "new regulation" detector. It only borrows the channel/permission/boot pattern.
- Manifest `app/src/main/AndroidManifest.xml`: permissions INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS (:6), RECEIVE_BOOT_COMPLETED (:7). Receivers :36-44. Activity `.MainActivity` exported, `singleTask` (:17). No services yet.
- **Guard tests that will need updating**: `app/src/test/java/app/pokihelp/ManifestPermissionsTest.kt` asserts the exact permission list (:13-22) and bans `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, `INSTALL_PACKAGES`, `InstallResultReceiver` in both manifests (:26). The plan must keep these banned. `feature/ranked/ManifestReceiversTest.kt` checks the receivers (boot actions must stay exactly `REARM_ACTIONS`).
- Permission-ask pattern to copy: `~/feature/ranked/SeasonsScreen.kt:152-176` (`rememberLauncherForActivityResult(RequestPermission())`, then `SeasonReminders.canNotify`, "notifications are off" message, `openNotificationSettings(context)` at ~:182).

### A3. Settings screen and preferences
- `~/feature/settings/SettingsScreen.kt`
  - `SettingsScreen(vm, data, ...)` (:65) collects each pref with `vm.prefs.x.collectAsStateWithLifecycle(default)` and passes plain values into the stateless `SettingsContent(...)` (:97-). `SettingsContent` is one `LazyColumn` of `SettingsGroup("Title", IconMeaning.X, wide) { rows }` items.
  - Groups: Appearance (:132), Data (:157), About (:166), and **`"Alerts, backup"` with only `ComingLaterNote()` at :176**. `SettingsRows.kt:164` `COMING_LATER_LINES` already promises "Notifications: regulation and data alerts".
- `~/feature/settings/SettingsRows.kt`: `SwitchSettingRow(title, subtitle, checked, onChange)` (:80, toggleable + `PixelSwitch`), `ChoiceSettingRow` (:71), `ActionSettingRow(title, subtitle, SettingButton?, below=..., status=...)` (:105), `LinkSettingRow` (:144), `SettingsGroup` (:49), `PixelDivider()` between rows.
- To add a switch row: (1) key + `Flow` + `setX` in `Preferences`; (2) `val x by vm.prefs.x.collectAsStateWithLifecycle(false)` in `SettingsScreen`; (3) add `x`/`onX` params to `SettingsContent`; (4) `SwitchSettingRow(...)` inside a group; (5) `fun setX(v) = save { prefs.setX(v) }` in `SettingsViewModel` (:36 `save` shows "Couldn't save that setting" on failure). Tests to adjust: `SettingsEverythingPlacedTest`, `SettingsRowsTest`.
- Preferences pattern, `~/core/data/Preferences.kt`: ctor `(DataStore<Prefs>, StoreFile?, io)` (:41); keys are private vals (:46-64, e.g. `booleanPreferencesKey("haptics")`). Reads are `val haptics: Flow<Boolean> = data.map { it[hapticsKey] ?: true }` (:72). Writes are `suspend fun setHaptics(v) = edit { ... }` (:147), where `edit` returns Boolean (:174). Backup whitelist `switchSettings` (:192) and `textSettings` (:189). Instance: `AppContainer.kt:72` `Preferences(context.settingsDataStore, StoreFile(context, "settings"))`.
  - Imports at :8-11 have boolean/string/stringSet keys only; add `longPreferencesKey`, `intPreferencesKey`.
  - Do NOT add the new keys to `switchSettings` (permission-bound, device-specific).

### A4. Watchlist and rank history
- **"Watchlist" in this code is not a list of watched Pokémon.** `~/feature/meta/Watchlist.kt` = per team, the usage threats the team has at most 1 answer to (`watchlistFor`, `watchCandidates`, `answersTo`; consts `WATCH_TOP=12`, `WATCH_MAX=10`). `WatchlistStore.kt` is a DataStore `watchlist` holding only "seen" marks for a New badge. **There is no user-watched species list.** The closest existing sets are `Preferences.favoriteSpecies` (`favorite_species`, :81) and the species on saved teams. Decision in C3.
- Rank history: `~/core/data/meta/RankSnapshots.kt`. One file per format in `noBackupFilesDir/rank-snapshots/ranks-{doubles,singles}.txt`, a line per day `"2026-12-22 id:rank,..."`, 30 days kept (`SNAPSHOT_KEEP_DAYS`, :21). `record(doubles, live)` once per day (:42). `all(doubles): List<RankSnapshot(day, ranks)>` (:59). Pure `liveMovers(current: LiveRankings, snapshots)` (:86): needs a snapshot at least 7 days older (`LIVE_MOVER_DAYS`, :19); min move 2 places, top 50, 10 per kind. It compares **places among the species both days list** (:92-93), which handles renumbering when new species are added. **Reuse that normalisation.**
- Snapshots are written only by `MetaRepository.refreshLive(doubles)` (`~/core/data/meta/MetaRepository.kt:~178-186`), which `AppContainer.kt:119-125` triggers via `refreshOnForeground` (only while `appOpen`). So snapshots only advance on days the user opens the app. A background job must call `refreshLive` itself.
- Live data has **ranks only, no usage share** (`BattleData.kt` header). So "usage jumps/drops" must mean ladder places.
- `MetaRepository.liveMovers(doubles)` (:~193) = local files only, never a request. `BattleDataSource` limits: rankings cached a day, details a day, back-off after failures. Rankings ~30 KB.
- Headless: **yes**, movers need no UI. Inputs: `meta.refreshLive(doubles)` (network, daily cache), `snapshots.all(doubles)`, `meta.liveNow(doubles)`. All live in `AppContainer.meta`.

### A5. Team threats ("No answer to X")
- Judge: `~/feature/home/HomeLogic.kt:132-` `teamGlance(team, data, doubles, brain, threatIds, checkCancel, usage, label, updated)`. Unanswered = `threatsPart(AnalysisInput(data, emptySet(), team.slots, doubles, brain, Foes.Top(threats, null, usage))).rows.filter { it.level == ThreatLevel.DANGER }.map { it.species }` (:138-140), over the **top `HOME_THREATS = 6`** (:131). Lines built by `attentionLines` (:107-122, "No answer to ${name}", route `Routes.counters(it.id, teamId)`).
- Threat ids: `MetaRepository.cachedLiveThreats(doubles, data)` (live ladder top list, with live sets only from cache, no request; null when not live) else `meta.threatIds(doubles, data, samples)` (Smogon). See `HomeViewModel.kt:164-166` and the wiring in `HomeScreen.kt:92-101`.
- Headless inputs: `GameData` (`container.repository.load()`, sync, or `.data.value`), `meta.load()`, teams (`container.teams.teams.first()`: `TeamsStore`, `Team(id, name, slots)`), format (`preferences.format.first()`), brain (`container.brainHub.brains(data).first()`, built from collection + format + meta + usage, no UI), `AppContainer.samples`. All reachable from `AppContainer`. No Compose, no ViewModel needed. It is CPU-heavy: run on `Dispatchers.Default`, with a `checkCancel` that calls `ensureActive()`.
- Gotcha: `cachedLiveThreats` only returns live when the top-N live sets are already cached. In a background run it may fall back to the Smogon list and back again. The diff must record the source kind (see C5).

### A6. Container / Application
- `~/PokiHelpApp.kt:16-` `class PokiHelpApp : Application` with `lateinit var container: AppContainer` created in `onCreate` (:23). So a JobService gets it via `(application as PokiHelpApp).container`. `AppContainer.init` blocks already fire `meta.load(); meta.checkForUpdate()` (:119) and the sprite loop; `appOpen` is false when only a job woke the process, so sprites/live refresh stay quiet.
- `appScope` is `Dispatchers.Main.immediate` (:79). A job should use its own `CoroutineScope(SupervisorJob() + Dispatchers.Default)`.
- `AppContainer.meta.load()` runs async in init, so a job must call `repository.load()` and `meta.load()` itself (both idempotent) before reading.

### A7. Mascot and dialogs
- Mascot to reuse: `BittoImage(pose: BittoPose, targetDp: Dp, modifier, shut=false, frame=0)` at `~/core/designsystem/art/Bitto.kt:71`. Poses `Wave`, `Happy`, `Cheering`, `Celebrating` (:23-28). Decorative (null content description); picks the 48/96 px frame and the dark rim by itself. `EmptyState.kt:46` shows the usual use. `MascotSpot/MascotState` (`mascot/MascotSpot.kt:126`) is the Home talking spot and hides under Mascot=Off/Pro mode (:133). **Use `BittoImage` directly with a still frame** (no timeline, so reduced motion needs nothing).
- **There is no `PixelDialog`.** Components: `PixelBottomSheet` (`core/designsystem/components/PixelBottomSheet.kt:60`), `ActionSheet` (`ActionSheet.kt:62`), `HelpSheet`. The only centred dialog is `feature/dex/SpriteViewer.kt:73` (`Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth=false))`, `window.setWindowAnimations(0)`, `Surface(Modifier.pixelBorder(c.outline, PixelShapes.c8), shape=PixelShapes.c8, color=c.surfaceContainerLow)`). New `PixelDialog` = that chrome extracted.
- Parts to reuse: `PixelButton(text, onClick, modifier, style=PixelButtonStyle.Primary|Secondary, size)` (`PixelButton.kt:97`; Primary = gold), `PixelProgressBar(progress: Float?)` (`PixelProgressBar.kt:36`; null = indeterminate, semantics already set), `PixelCard`, `PixelIconButton(PixelIcons.cross, ...)`, `MaterialTheme.pokiType.title/body`, `Spacing`, `Rhythm`.

### A8. MainActivity intents
- `~/MainActivity.kt`: `launchMode=singleTask`. `onNewIntent` (:18) does `setIntent`, `incomingText(intent)` into `container.incoming`, and `Shortcut.fromLaunch(action, flags)` into a CONFLATED `Channel<Shortcut>` (:16, :22). `onCreate` does the same only when `savedInstanceState == null` (:31, :33), then `PokiHelpAppUi(container, shortcutFlow, firstInstall, lastUpdate)` (:39).
- `~/ui/Shortcuts.kt`: enum `Shortcut(action, route)`; `fromLaunch` ignores `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` replays.
- `~/ui/PokiHelpAppUi.kt:424-428`: `LaunchedEffect(shortcuts, externalNav) { if (!externalNav) return; nav.currentBackStackEntryFlow.first(); shortcuts.collect { ... goTop / navigate } }`. `externalNav = shouldHandleExternalNav(step)` is false during first run. Routes: `object Routes` at `:224`. `Routes.team(id)` (:~239) and `Routes.counters(threat, team)` (:~240) exist.
- MainActivity is exported, so extras can come from any app. Treat them as untrusted (validate ids; never trust a url or text from an extra).

---
## B. Design decisions (one approach per part)

1. **Update dialog** = new centred `PixelDialog` + `UpdateDialog` composable, hosted once in `PokiHelpAppUi` (above the NavHost, after first run is DONE). Home card stays untouched except its button copy.
2. **Download** = `ApkDownloader` wrapping `DownloadManager` into public Downloads, progress by polling `DownloadManager.query` every 500 ms while the dialog is open. State is held in the container, so it survives dialog dismiss and rotation. No install code anywhere.
3. **Background** = ONE `JobService` (`NotifyJobService`) with ONE periodic `JobInfo` (12 h period, 4 h flex, `NETWORK_TYPE_ANY`, persisted, battery-not-low). It runs the 4 checks in order, each gated by its Settings switch. Scheduled when any switch is on, cancelled when all are off. No WorkManager, no new library, no new permission.
4. **Notifications** = new `Notifier` object (4 channels, permission helpers, `post`). The existing `SeasonReminders` keeps its own channel and delegates `needsPermission/canNotify` to `Notifier`.
5. **Taps** = explicit `PendingIntent` to `MainActivity` with our own action + extras, parsed by a new `LaunchTarget` into a second CONFLATED channel.
6. **Watched Pokémon** = favourites ∪ species on saved teams (no new watch UI this release). The Settings subtitle says so.
7. **"New regulation or season"** = the newest regulation id in `regulations.json` (`end == null`) differs from the last one announced. Also covers a new `GameData.regulation` name. Not the user's own goal seasons.
8. **Persistence of notify memory** = one small text file `noBackupFilesDir/notify/state.txt` (`NotifyStateStore`), atomic write like `RankSnapshots`. Prefs hold only switches and update-prompt memory.

---
## C. Files to create / modify

### C1. Update data layer
**Modify `~/core/data/update/AppRelease.kt`**
```kotlin
data class AppRelease(
    val versionName: String, val versionCode: Int, val notes: String, val pageUrl: String,
    val apkUrl: String? = null, val apkName: String? = null, val apkSize: Long = 0L,
)
@Serializable private data class GhAsset(val name: String, @SerialName("browser_download_url") val url: String = "", val size: Long = 0L)
fun isTrustedApkUrl(url: String, tag: String): Boolean   // https, github.com:443, path = cma-uplink/PokiHelp/releases/download/<tag>/<name>.apk
fun whatsNew(notes: String, maxLines: Int = 5, maxChars: Int = 420): List<String>
```
- In `parseRelease`: pick the first `.apk` asset whose url passes `isTrustedApkUrl`. If its url is untrusted or empty, keep `apkUrl = null`; the dialog then offers the page only (no hard fail, since the page URL is the fallback).
- `whatsNew`: pure. Strips `#` headings, `**`, `` ` ``, `[t](u)`→`t`; one entry per bullet; keeps the **first sentence** of each bullet (CHANGELOG bullets are paragraphs); caps lines and chars. Empty notes → `emptyList()` (dialog shows "Bug fixes and improvements." never; shows just the version).
- GitHub assets also carry `digest: "sha256:..."`. Parse it as `apkSha256: String?` and verify after download if present (optional; see risks R6).

**Modify `~/core/data/update/UpdateController.kt`** — fix the `Available` comment only. No behaviour change.

**Create `~/core/data/update/UpdatePrompt.kt`** (pure)
```kotlin
const val UPDATE_LATER_MS = 3 * 24 * 60 * 60 * 1000L
fun shouldShowUpdateDialog(now: Long, lastPrompt: Long?, skippedCode: Int?, latest: AppRelease?, currentCode: Int, laterMs: Long = UPDATE_LATER_MS): Boolean
fun shouldNotifyUpdate(latest: AppRelease?, currentCode: Int, skippedCode: Int?, lastNotifiedCode: Int?): Boolean
```
- `shouldShowUpdateDialog`: false if `latest == null`, `latest.versionCode <= currentCode`, or `latest.versionCode == skippedCode`. Else true when `lastPrompt == null` or `now - lastPrompt >= laterMs` (a clock set back, `now < lastPrompt`, counts as due, so it can't lock the dialog for years). A **notification tap bypasses `lastPrompt`** (but not a skip) via a `forced` call site, not a parameter.
- "Skip this version" stores the code. A newer version than the skipped one prompts again.

**Create `~/core/data/update/ApkDownloader.kt`**
```kotlin
sealed interface ApkDownload {
    data object Idle : ApkDownload
    data class Running(val percent: Int?) : ApkDownload       // null = size unknown
    data object Done : ApkDownload
    data class Failed(val reason: String) : ApkDownload
}
class ApkDownloader(private val context: Context, private val scope: CoroutineScope, private val prefs: Preferences) {
    val state: StateFlow<ApkDownload>
    fun start(release: AppRelease)       // enqueue; stores the download id; begins polling
    fun cancel()
    fun resume()                         // dialog reopened: re-attach to a stored id still running/finished
    fun openDownloads(): Boolean         // startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(NEW_TASK)); false on ActivityNotFoundException
}
fun downloadFileName(release: AppRelease): String                     // "Wardeko-0.17.1.apk", sanitised
fun progressPercent(soFar: Long, total: Long): Int?                   // null when total <= 0; clamped 0..100
fun mapDownloadStatus(status: Int, reason: Int, soFar: Long, total: Long): ApkDownload   // pure over DownloadManager.STATUS_*
```
- Request: `DownloadManager.Request(Uri.parse(apkUrl)).setTitle("Wardeko ${versionName}").setMimeType("application/vnd.android.package-archive").setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name).setNotificationVisibility(VISIBILITY_VISIBLE_NOTIFY_COMPLETED)`. **Do not** call `setRequiresCharging`/etc. Remove the previous stored id first (`dm.remove(id)`) so retries don't pile up files.
- Only `apkUrl` from `AppRelease` is ever passed (already trusted by `isTrustedApkUrl`). Redirects to `*.githubusercontent.com` are followed by the system downloader.
- API 26-28 caveat: see R3.
- The system shows its own "Download complete" notification, which opens Downloads. So even if Wardeko is killed mid-download, nothing is lost and **no receiver or permission is added**.
- On `Failed`: dialog shows "Download failed" + gold "Open release page" (`LocalUriHandler.openUri(pageUrl)` guarded by `isTrustedReleaseUrl`) and also covers `apkUrl == null`, `ActivityNotFound`, and an exception thrown from `enqueue`.

**Modify `~/AppContainer.kt`**
- after `updates` (:141): `val apkDownloader = ApkDownloader(context, appScope, preferences)`.
- `val notifyState = NotifyStateStore(File(context.noBackupFilesDir, "notify"))`.
- at `:127` area: `NotifyJobs.sync(context, preferences)` on `Dispatchers.IO` (see C4).

**Modify `~/core/data/Preferences.kt`** (keys + flows + setters, follow :46-64 / :72 / :147)
```kotlin
val notifyUpdate: Flow<Boolean>;     suspend fun setNotifyUpdate(v: Boolean)
val notifyRegulation: Flow<Boolean>; suspend fun setNotifyRegulation(v: Boolean)
val notifyWatchlist: Flow<Boolean>;  suspend fun setNotifyWatchlist(v: Boolean)
val notifyTeams: Flow<Boolean>;      suspend fun setNotifyTeams(v: Boolean)
val updateLastPrompt: Flow<Long?>;   val updateSkipped: Flow<Int?>
suspend fun setUpdateLater(now: Long); suspend fun setUpdateSkipped(code: Int)
val anyNotifyOn: Flow<Boolean>   // combine of the four
```
All four switches default **false** (opt-in; the permission is asked when one is turned on).

### C2. Dialog UI
**Create `~/core/designsystem/components/PixelDialog.kt`**
```kotlin
@Composable fun PixelDialog(onDismissRequest: () -> Unit, modifier: Modifier = Modifier, dismissOnOutside: Boolean = true, content: @Composable ColumnScope.() -> Unit)
```
Extracted chrome from `SpriteViewer.kt:73-90` (Dialog, `windowAnimations 0`, `pixelBorder`, `c8`, `surfaceContainerLow`), width ≤ 420 dp, content scrolls (`verticalScroll`) so 1.3× text and landscape work. Back press = `onDismissRequest`.

**Create `~/feature/update/UpdateDialog.kt`**
```kotlin
@Composable fun UpdateDialog(
    release: AppRelease, download: ApkDownload,
    onUpdateNow: () -> Unit, onLater: () -> Unit, onSkip: () -> Unit,
    onOpenDownloads: () -> Unit, onOpenPage: () -> Unit, onClose: () -> Unit,
)
```
Layout: `BittoImage(BittoPose.Wave, 96.dp)` + title "Wardeko ${versionName} is here" (`pokiType.title`, heading semantics) + "What's new" bullets from `whatsNew(release.notes)` + the state area:
- `Idle`: gold `PixelButton("Update now", Primary)`, `PixelButton("Later", Secondary)`, `PixelButton("Skip this version", Secondary, Compact)`.
- `Running`: `PixelProgressBar(percent/100f)` + "Downloading… 42%"; Update now disabled; Later closes without recording a 3-day wait (the download continues).
- `Done`: "Downloaded. Open Downloads and tap the file to install." + gold `"Open Downloads"`; on `openDownloads() == false` → snackbar "Open your Downloads app and tap the Wardeko file".
- `Failed`: reason + gold "Open release page".
Previews: light/dark, 320 dp @ 1.3 font, each state (house pattern: `@Preview` like `SettingsPreview`).

**Modify `~/ui/PokiHelpAppUi.kt`** (near :364 / :424)
- Collect `container.updates.state`, `prefs.updateLastPrompt`, `prefs.updateSkipped`, `container.apkDownloader.state`.
- `val due = remember(...) { shouldShowUpdateDialog(now, last, skipped, release, BuildConfig.VERSION_CODE) }`.
- `var shownThisLaunch by rememberSaveable { mutableStateOf(false) }` so it appears **once per process start**, not on each recomposition or rotation; a `forced` flag from the notification channel overrides `lastPrompt`.
- Only when `step == FirstRunStep.DONE` (`externalNav`) and `dataState is Ready`.
- Handlers: Later → `prefs.setUpdateLater(now)` + close; Skip → `prefs.setUpdateSkipped(code)` + close; Update now → `apkDownloader.start(release)`; close without answer (back/outside) = same as Later.
- Collect the new `LaunchTarget` channel next to the shortcuts effect (:424).

**Modify `~/feature/home/HomeCards.kt:140-162` and `SettingsScreen.kt:231-237`**: keep card + row. Change `UPDATE_HOW_TO` text to match the new flow ("Update now downloads it here. Then open Downloads and tap the file."), and make the card's button open the same dialog (`onOpenUpdate` hoisted through `HomeContent`), falling back to the page. Keep "Open download page" as the secondary action on the card. Gold stays only for the dialog's button (the card is deliberately neutral, HomeCards.kt:145).

### C3. Notifications core
**Create `~/core/notify/Notifier.kt`**
```kotlin
enum class NotifyKind(val channelId: String, val title: String, val notificationId: Int) { UPDATE("app_update", "App updates", 7101), REGULATION("regulation", "New regulation", 7102), WATCHLIST("watchlist", "Watchlist", 7103), TEAMS("team_alerts", "Team alerts", 7104) }
object Notifier {
    fun needsPermission(context: Context): Boolean      // moved from SeasonReminders.needsPermission
    fun canNotify(context: Context): Boolean
    fun ensureChannels(context: Context)                // idempotent, called before every post
    fun post(context: Context, kind: NotifyKind, title: String, text: String, tap: PendingIntent, id: Int = kind.notificationId)
    fun tapIntent(context: Context, target: LaunchTarget, requestCode: Int): PendingIntent
}
```
- Importance: UPDATE and REGULATION `IMPORTANCE_DEFAULT` (rare, wanted); WATCHLIST and TEAMS `IMPORTANCE_LOW` (silent nudge, matches the existing season style). `setAutoCancel(true)`, `BigTextStyle`.
- `SeasonReminders.needsPermission/canNotify` (:68-71) become one-line delegates so `SeasonsScreen` and the receivers keep working.
- `tapIntent`: `Intent(context, MainActivity::class.java).setAction(...).putExtra(...)`, `PendingIntent.getActivity(ctx, requestCode, intent, FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT)`. Distinct request codes per kind (and per team id hash) or the extras get overwritten.
- Icon: **create `res/drawable/ic_stat_wardeko.xml`**, a 24 dp white-only lantern vector, hand-written (NOT via the `SeasonIconTest` generator). Used by all four new kinds. `ic_stat_season` stays for goals.

**Create `~/ui/LaunchTarget.kt`**
```kotlin
sealed interface LaunchTarget {
    data object UpdateDialog : LaunchTarget
    data class Team(val teamId: String, val threatId: String?) : LaunchTarget
    data object Meta : LaunchTarget
    data object Regulation : LaunchTarget
    companion object {
        const val ACTION_UPDATE = "app.pokihelp.action.OPEN_UPDATE"   // + ACTION_TEAM, ACTION_META, ACTION_REGULATION
        fun fromLaunch(action: String?, flags: Int, teamId: String?, threatId: String?): LaunchTarget?   // pure; ignores LAUNCHED_FROM_HISTORY; blank/oversized ids -> null (or Team(id,null))
    }
}
```
**Modify `~/MainActivity.kt`**: second `Channel<LaunchTarget>(CONFLATED)`, fed in `onNewIntent` (:22) and in `onCreate` when `savedInstanceState == null` (:31), passed into `PokiHelpAppUi(..., targets = ...)`.
**Modify `PokiHelpAppUi.kt`**: `LaunchedEffect(targets, externalNav)` after `nav.currentBackStackEntryFlow.first()`: `Team` → `open(Routes.counters(threat, team))` when the team exists in `container.teams` (else `Routes.TEAMS`); `Meta` → `goTop(Routes.META)`; `Regulation` → `Routes.REGULATION`; `UpdateDialog` → sets `forceUpdateDialog = true`. If `UpdateState` is still Idle (cold start), the effect calls `container.updates.check(force = false)` first (cache answers within 6 h), then shows when `Available`.

**Modify `AndroidManifest.xml`** (and test strings)
```xml
<service android:name=".core.notify.NotifyJobService" android:exported="false" android:permission="android.permission.BIND_JOB_SERVICE" />
```
- No new `uses-permission`. DownloadManager into public Downloads needs none on API 29+. `ManifestPermissionsTest.onlyTheNeededPermissions` stays unchanged (unless R3 option is taken). `noInstallPermissionOrInstallerAnywhere` stays and must keep passing.
- Add a manifest test: the service is not exported and requires `BIND_JOB_SERVICE` (copy `ManifestReceiversTest` approach).

### C4. JobScheduler
**Create `~/core/notify/NotifyJobService.kt`**
```kotlin
class NotifyJobService : JobService() {
    private var work: Job? = null
    override fun onStartJob(p: JobParameters): Boolean   // true: launch work on CoroutineScope(SupervisorJob()+Dispatchers.Default); jobFinished(p, false) at the end
    override fun onStopJob(p: JobParameters): Boolean    // cancel work; return true (reschedule)
}
object NotifyJobs {
    const val JOB_ID = 7100
    const val PERIOD_MS = 12 * 60 * 60 * 1000L; const val FLEX_MS = 4 * 60 * 60 * 1000L
    fun sync(context: Context, anyOn: Boolean)           // schedule if anyOn && not already pending with same spec; cancel if !anyOn
    fun spec(context: Context): JobInfo                  // ComponentName(ctx, NotifyJobService), setPeriodic(PERIOD, FLEX), setRequiredNetworkType(NETWORK_TYPE_ANY), setRequiresBatteryNotLow(true), setPersisted(true)
}
```
- `sync` is called at app start (`AppContainer`, beside :127) and from `SettingsViewModel` after any notify switch changes. **No boot receiver change**: persisted periodic jobs survive reboot (RECEIVE_BOOT_COMPLETED already declared). `MY_PACKAGE_REPLACED` cancels jobs, so the start-time `sync` (`getPendingJob(JOB_ID) == null` → schedule) re-creates it on first launch after an update. A note in Settings: "Checks run about twice a day while Wardeko is installed."
- `setPeriodic` min period is 15 min and flex ≥ 5 min on API 26+; our values are fine. The system may defer in Doze, so "about twice a day" is a target, not a promise.

**Create `~/core/notify/NotifyRun.kt`** — the headless runner (testable seam, takes lambdas, not the container)
```kotlin
class NotifyRun(private val env: NotifyEnv) { suspend fun runAll() }
interface NotifyEnv { /* clock, prefs switches, canNotify, post, checkUpdate(), loadData(), regulations(), refreshLive(), snapshots(), favourites, teams, threats(...), state store */ }
```
Order inside one run (each step is wrapped in `runCatching` so one failure never blocks the rest, and each only runs when its switch is on AND `Notifier.canNotify`):
1. **Update**: `container.updates`' checker is in-process → call `updateChecker.check(force = false)`; on `Available` and `shouldNotifyUpdate(...)` → post `UPDATE` "Wardeko ${v} is available" / first `whatsNew` line, tap = `LaunchTarget.UpdateDialog`; store `lastNotifiedCode`. (The checker's 6 h cache means 2 runs/day each hit the network at most once.) Expose `container.updateChecker` (currently private, AppContainer.kt:137) or add `suspend fun checkQuiet()` on `UpdateController`.
2. **Regulation**: `repository.load()`, `meta.load()`, `meta.checkForUpdate()` (6 h throttle inside). `newRegulationId(lastAnnounced, file)`; first ever run records the baseline silently. Post `REGULATION`, tap = `LaunchTarget.Regulation`.
3. **Watchlist**: `meta.refreshLive(doubles)` for the selected format (this is what writes the day's snapshot), then `dailyWatchMoves` and `weeklyMoversDue`.
4. **Teams**: `unansweredFor(team)` per saved team, then `threatAlerts`.

### C5. Pure logic (put in `~/core/notify/`, each with a test)
```kotlin
// (a) update
fun shouldShowUpdateDialog(...); fun shouldNotifyUpdate(...)               // C1

// (b) regulation
fun newRegulation(lastAnnouncedId: String?, file: RegulationFile?): Regulation?
   // newest = last entry with end == null (else last entry). null if file null/empty, or same id. lastAnnouncedId == null -> returns null (baseline, caller stores it).
fun regulationText(r: Regulation, addedSpecies: Int, removedSpecies: Int): String   // "Reg M-D is live: 4 Pokémon added, 2 removed." from Regulation.added/removed (LearnFiles.kt:16-24)

// (c) watchlist
const val WATCH_MIN_PLACES = 3        // places among species both days list
const val WATCH_BASE_DAYS = 2         // compare with the newest snapshot at least 2 days older
const val WATCH_REPEAT_DAYS = 3       // same species+direction not repeated within 3 days
const val WATCH_MAX_NAMES = 3
data class WatchMove(val id: String, val places: Int)                       // + = up
fun placesMoved(current: Map<String,Int>, base: Map<String,Int>): Map<String,Int>   // extract from RankSnapshots.kt:92-93 so liveMovers and this share one rule
fun dailyWatchMoves(current: Map<String,Int>, snapshots: List<RankSnapshot>, today: LocalDate, watched: Set<String>, alreadySent: Map<String,LocalDate>): List<WatchMove>
   // base = newest snapshot with day <= today-2; keep watched ids with |places| >= 3; drop ids whose same-direction move was sent within 3 days; sort by |places| desc then id; null/empty base -> empty
fun watchText(moves: List<WatchMove>, nameOf: (String)->String): String    // "Garchomp up 4 places, Rillaboom down 3 and 1 more"
fun weeklyDue(now: ZonedDateTime, lastSentWeek: String?): Boolean          // Monday-or-later 09:00 local, once per ISO week ("2026-W52"); first run after enabling waits for the next week
fun weeklySummary(rows: List<MoverRow>, nameOf: (String)->String, perKind: Int = 3): String?   // from existing liveMovers rows: top 3 rising + top 3 falling; null when there are none
fun watchedSet(favourites: Set<String>, teams: List<Team>): Set<String>

// (d) teams
data class TeamThreatMemory(val top: List<String>, val unanswered: Set<String>, val live: Boolean)
fun threatAlerts(prev: TeamThreatMemory?, now: TeamThreatMemory): List<String>
   // prev == null -> empty (baseline). prev.live != now.live -> empty (source switched; only store).
   // else ids in now.unanswered that are NOT in prev.top  (a threat that newly entered the top list and has no answer)
fun threatText(teamName: String, names: List<String>): String               // "Rain has no answer to Kingambit" / "... to Kingambit and 1 other"
```
- `unansweredFor` needs one small refactor in `~/feature/home/HomeLogic.kt:137-140`: extract
  ```kotlin
  fun unansweredThreats(team: Team, data: GameData, doubles: Boolean, brain: TeamBrain, threatIds: List<String>, checkCancel: () -> Unit = {}, usage: UsageFormat? = null): List<Species>
  ```
  and have `teamGlance` call it, so the Home line and the alert can never disagree. Teams with 0 filled slots or fewer than 6 Pokémon are skipped. Cap at 10 teams per run.
- Per-team memory + per-species "last sent" dates live in `NotifyStateStore` (below). Teams deleted since the last run are dropped from the file.

**Create `~/core/notify/NotifyStateStore.kt`**
```kotlin
data class NotifyState(
    val lastNotifiedUpdate: Int? = null, val lastRegulation: String? = null,
    val weeklySentWeek: String? = null, val watchSent: Map<String, String> = emptyMap(),   // "id:up|down" -> yyyy-MM-dd
    val teams: Map<String, TeamThreatMemory> = emptyMap(),
)
fun formatNotifyState(s: NotifyState): String; fun parseNotifyState(text: String?): NotifyState   // pure, tolerant: garbled -> empty state (never throws)
class NotifyStateStore(private val dir: File) { suspend fun read(): NotifyState; suspend fun write(s: NotifyState) }  // temp file + atomic move
```

---
## D. Headless inputs for items 3 and 4 (exact recipe for `NotifyRun`)
```kotlin
val app = (application as PokiHelpApp).container
val data  = app.repository.data.value ?: app.repository.load()
app.meta.load()
val doubles = app.preferences.format.first() == BattleFormat.DOUBLES
app.meta.refreshLive(doubles)                                 // network, daily cache; writes the snapshot
val snaps = app.meta.snapshots.all(doubles)                   // make RankSnapshots reachable (private ctor arg today): add `val rankSnapshots` or a MetaRepository.snapshotsFor(doubles)
val live  = app.meta.liveNow(doubles)                         // LiveRankings?  ranks: live.format.pokemon.associate { it.id to it.rank }
val brain = app.brainHub.brains(data).first()
val threats = app.meta.cachedLiveThreats(doubles, data)       // else TopThreats(app.meta.threatIds(doubles, data, app.samples), usageFormat, label)
val teams = app.teams.teams.first().teams
```
- `MetaRepository.snapshots` is a private constructor argument (`MetaRepository.kt:~48`); add a small `suspend fun rankSnapshots(doubles): List<RankSnapshot>` there. Do NOT fetch live **sets** (details) in the background (the existing rule at MetaRepository.kt `loadLiveSets`: "never in the background").
- Brain build is lazy and CPU heavy; run on `Dispatchers.Default`, pass `ensureActive()` as `checkCancel`.

---
## E. Settings UI
**Modify `SettingsScreen.kt:176`** — replace `SettingsGroup("Alerts, backup", ..., ComingLaterNote())` with:
```kotlin
item { SettingsGroup("Alerts", IconMeaning.Backup /* or a new bell icon if one exists */, wide) {
    SwitchSettingRow("New version", "When a new Wardeko is out. Tap to update", notifyUpdate, onNotifyUpdate); PixelDivider()
    SwitchSettingRow("New regulation", "When a new regulation starts", notifyRegulation, onNotifyRegulation); PixelDivider()
    SwitchSettingRow("Watchlist", "Big rank moves of your favourites and team Pokémon, plus a Monday summary", notifyWatchlist, onNotifyWatchlist); PixelDivider()
    SwitchSettingRow("Team alerts", "When a saved team gets a new top threat it has no answer to", notifyTeams, onNotifyTeams)
    notifyBlockedNote?.let { /* "Notifications are off for Wardeko" + SettingButton("Open settings") */ }
} }
item { SettingsGroup("Backup", ...) { ComingLaterNote(listOf("Backup & sync: keep your teams across devices")) } }
```
- Permission: the Settings composable owns `rememberLauncherForActivityResult(RequestPermission())` (pattern `SeasonsScreen.kt:152`). Turning a switch on: `Notifier.needsPermission` → remember which switch asked, launch `POST_NOTIFICATIONS`; granted → set pref; denied → leave off + show the blocked note with an "Open notification settings" button (reuse `openNotificationSettings`, make it `internal`). `Notifier.canNotify == false` without needing permission (user blocked in system settings) → same note.
- ViewModel: `setNotifyUpdate(v) = save { prefs.setNotifyUpdate(v) }` etc., then `NotifyJobs.sync(context, anyOn)`. The sync call goes through a lambda injected into `SettingsViewModel` (like `downloadPictures`) so tests don't need a Context.
- Update `COMING_LATER_LINES` (`SettingsRows.kt:164`) → drop the notifications line.
- About group: `AppUpdateRow` Available branch (:231-237): replace the "Download" button with "Update now" that opens the dialog (shared handler), keep the page link as secondary.
- Tests to touch: `SettingsEverythingPlacedTest`, `SettingsRowsTest`, add a Preferences test for the new keys (follow `PreferencesFeelTest`).

---
## F. Unit tests (JVM, no Android)
| Test file | Covers |
|---|---|
| `core/data/update/UpdatePromptTest` | `shouldShowUpdateDialog`: first time, within 3 days (false), exactly 3 days (true), clock set back (true), skipped == latest (false), skipped < latest (true), latest <= current (false), null latest. `shouldNotifyUpdate`: same version twice, skipped, newer after skipped |
| `core/data/update/AppReleaseTest` (extend `AppUpdateCheckerTest`) | `isTrustedApkUrl` (wrong host, `..`, `%2e%2e`, wrong tag, http, non-apk), `parseRelease` fills `apkUrl/apkName/apkSize`, untrusted asset url → null apkUrl, `whatsNew` on the real 0.17.0 and 0.16.0 CHANGELOG sections (first sentence, markdown stripped, caps), empty notes |
| `core/data/update/ApkDownloaderTest` | `downloadFileName`, `progressPercent` (0 total, over 100, negative), `mapDownloadStatus` for PENDING/RUNNING/PAUSED/SUCCESSFUL/FAILED + reasons |
| `core/notify/RegulationAlertTest` | `newRegulation`: baseline (null last), same id, new id, `end==null` pick, empty file |
| `core/notify/WatchMovesTest` | `placesMoved` renumbering (a species added to the data doesn't push others), 2 vs 3 places, base too young (<2 days), no base, repeat suppression (3 days, same direction only), cap 3 names, watched filter; `weeklyDue` (Sunday no, Monday 08:59 no, 09:00 yes, same ISO week twice no, year boundary W53/W01) |
| `core/notify/ThreatAlertTest` | `threatAlerts`: baseline, source flip, a threat newly in top and unanswered (alert), unanswered but already in previous top (no alert; e.g. the user removed a member), answered new threat (no alert), several; `threatText` plurals |
| `core/notify/NotifyStateStoreTest` | format/parse round trip, garbled lines dropped, deleted-team pruning |
| `ui/LaunchTargetTest` | `fromLaunch`: each action, `LAUNCHED_FROM_HISTORY` ignored, unknown action null, blank/oversized/odd-char ids rejected |
| `ManifestPermissionsTest` (existing) | still the same four permissions, still no install permission; add service-not-exported + `BIND_JOB_SERVICE` check |
| `core/notify/NotifyJobsSpecTest` | `spec()` pure parts only (constants: 12 h, flex 4 h ≤ period, id 7100) |
| `core/notify/NotifyRunTest` | `NotifyRun` with a fake `NotifyEnv` + `runTest`: one step throwing doesn't stop the others; switch off = no fetch; `canNotify=false` = no post, state still advances for baselines |
Android-bound parts (`DownloadManager`, `JobScheduler`, `Notifier.post`, the dialog) are thin wrappers over the pure functions above; verify them with Compose previews + one manual device pass.

---
## G. Risks (ordered by seriousness)
1. **R1 Play Protect / install behaviour.** Even without `REQUEST_INSTALL_PACKAGES`, a Wardeko-made download of an APK and a prompt to "open Downloads and install" can still trip store or device heuristics, and Android 14+ may show its own "install unknown apps" prompt for the **Files/Downloads app**, not for Wardeko (this is the expected path). Mitigation: keep `ManifestPermissionsTest.noInstallPermissionOrInstallerAnywhere` as a hard gate; never call `ACTION_VIEW` on the APK; never add a `FileProvider` path for it; keep the page fallback. Sideloaded builds only (debug has `UPDATER_ENABLED=false`).
2. **R2 `WRITE_EXTERNAL_STORAGE` and public Downloads on API 26-28.** `setDestinationInExternalPublicDir` is allowed without a permission on 29+ (the system downloader writes the file), but on 26-28 it may be refused without `WRITE_EXTERNAL_STORAGE`. Decision: do **not** add that permission (it would change the guarded permission list and add a prompt). On API < 29, if `enqueue` throws or the first status is FAILED with an access reason, go straight to the page fallback. Needs a check on an API 26/28 emulator. (If the owner wants old phones in-app, the alternative is `maxSdkVersion="28"` + a runtime ask: not recommended.)
3. **R3 Background work policy and reliability.** (a) The existing code says live details "never" load in the background, and snapshots are written only while the app is open. This design makes a background **rankings** fetch (about 30 KB, once a day per format, through the existing cache/back-off). That is within the Battle Data cache rules but is a **policy change** the owner should be aware of; sets are still not fetched. (b) JobScheduler periodic jobs are deferred by Doze/battery saver/App Standby buckets; "twice a day" is best-effort, and a rarely opened app may get far fewer runs. (c) `MY_PACKAGE_REPLACED` cancels jobs; the start-time `sync` re-adds them, so alerts pause until the first launch after an update. Say so in the release notes.
4. **R4 Team alerts can be noisy or flap.** `cachedLiveThreats` returns live only when the live sets are cached; the job can flip between the live list and the Smogon list. Mitigation is in `threatAlerts` (source flip = no alert) and "new top threat" (id absent from the previous top list), a baseline run (no alert), a 10-team cap, and one notification per team per run. Compute cost: several teams × the brain; keep it off the main thread and inside the JobService time limit (cancel on `onStopJob`).
5. **R5 "Watchlist" naming mismatch.** The owner said "watched Pokémon", but the code's `Watchlist` is a per-team threat list and no species watch list exists. This design uses favourites + team members and says so in the Settings text. A real "watch this Pokémon" control (Dex page star) is a separate feature. Confirm if favourites are acceptable.
6. **R6 APK integrity.** The download has no hash check unless GitHub's asset `digest` (`sha256:`) is present. Android still rejects an APK signed with another key at install, so the risk is low, but for a corrupted download the user sees a late install error. Option: verify `digest` when present, show "Download is damaged, try again". Not in the minimum scope.
7. **R7 Intent trust.** `MainActivity` is exported, so any app can send our actions. `LaunchTarget` only carries ids; team ids must exist in `container.teams` before navigating; the update dialog only shows from the checker's own state, never from extras. A forged `ACTION_UPDATE` can at most open the dialog when an update really is available.
8. **R8 Dialog timing.** The dialog must not appear over first-run screens, a crash-loop of "ask again" (use `shownThisLaunch`), or before data loads. "Later" is 3 days, stored as an absolute time; "Skip" stores the version code.
9. **R9 Notes quality.** Release notes are long CHANGELOG paragraphs. Without `whatsNew` trimming the dialog would be a wall of text. The test with the real CHANGELOG sections guards this.
10. **R10 Existing tests and backups.** New prefs must stay out of `switchSettings` (:192) so a backup restore never switches notifications on without permission. `ManifestReceiversTest` must still pass (no new receivers; the boot receiver is unchanged). `SettingsEverythingPlacedTest` fails until the new group is placed.

---
## H. Build order (smallest safe slices)
1. `AppRelease` fields + `isTrustedApkUrl` + `whatsNew` + `UpdatePrompt` + tests.
2. `PixelDialog` + `UpdateDialog` + `ApkDownloader` + host in `PokiHelpAppUi` + Preferences keys. Settings/Home buttons rewired.
3. `Notifier`, channels, icon, `LaunchTarget`, `MainActivity` channel, manifest service, Settings switches + permission flow.
4. `NotifyJobs`/`NotifyJobService`/`NotifyRun` with the update + regulation steps.
5. Watchlist step (extract `placesMoved`; `rankSnapshots` accessor).
6. Team alerts step (extract `unansweredThreats`).
7. CHANGELOG entry; update `UPDATE_HOW_TO`; manual device pass on API 26/28 and 34+.
