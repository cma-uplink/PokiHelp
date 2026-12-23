# Wardeko 0.18.0 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** In-app updates that work on phone networks, a pixel update dialog, four notification kinds with a background job, offline-picture progress, the Check data fix, a Default/Pro first-run choice, set builder fixes, label cleanup and a Glance home-screen widget.

**Architecture:** Five parallel streams on worktrees from `redesign`:
- A: update, then notify.
- B: pure notify logic.
- C: first run, pictures and Check data.
- D: set builder and labels.
- E: widget.

Stream A merges B before A5. The controller integrates into `nr-int` and runs Task 9 (wiring).

**Tech Stack:** Kotlin, Compose, DataStore, OkHttp, JobScheduler, PackageInstaller, Glance 1.2.0 (the only new library, owner-approved).

**Spec:** `docs/superpowers/specs/2026-12-23-next-round-design.md`, with its recon appendices in `docs/superpowers/specs/2026-12-23-next-round/`. Read the spec section and the recon section your task names; they hold the exact names, signatures and tests.

## Global Constraints

- No official logos, Poké Ball shapes, redrawn sprites, or copies of the game's own UI or category icons. Every icon is our own drawing.
- Every surface names its source and date. Never fabricate data and never drop information.
- Text rule: keep it on one line, shrink to a floor (`FitText` in feature.calc, `OneLineText` in feature.ranked/RankedRows.kt), then ellipsize. Never wrap mid-word. Full sentences may wrap at word breaks.
- One font face per chip row, segment or tab row. Inter wins when any label needs it.
- Touch targets are 48 dp. Everything fits at 360 dp × fontScale 1.3. One gold action per screen state.
- Never use `Row(IntrinsicSize.Min)` around PixelButton or SpriteSlot. Never use fillMaxHeight inside a heightIn(min)-only or scrolling parent.
- No new libraries except `androidx.glance:glance-appwidget:1.2.0` (Task 8 only). Keep each file's existing line endings: CRLF in the working tree, LF in the index.
- Exact credit wherever live data shows: "Battle data provided by Pokémon Champions Battle Data", linked to https://championsbattledata.com/.
- Downloaded files are untrusted: verify them, never execute them.
- Builders run only targeted tests: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat :app:testDebugUnitTest --tests "<FQN>" --console=plain "-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8" "-Pkotlin.compiler.execution.strategy=in-process" "-Dorg.gradle.daemon.registry.base=C:\Users\Administrator\AppData\Local\Temp\claude\s\964607959542\scratchpad\gradle-<worktree>"`. The controller runs the full gate.

## Review Focus

1. **Update flow on a real device.** A forged or damaged APK (wrong hash, wrong cert, wrong package, lower versionCode) must never reach PackageInstaller. Expected: deleted, plus a clear message. Pinned by the `UpdateVerifyTest` cases in Task 2.
2. **Phone networks.** The update check must not depend on api.github.com. Expected: `update.json` first, API fallback. Pinned by `AppUpdateCheckerTest` (update.json parse, fallback on 403) in Task 1.
3. **Dialog timing.** No dialog over first run, before data loads, or twice per launch. Pinned by `UpdatePromptTest` in Task 1.
4. **Check data.** It never stays on "Checking…". Pinned by a timeout test in Task 6.
5. **Notification noise.** Baselines are silent and source flips are silent. Pinned by `ThreatAlertTest` and `WatchMovesTest` in Task 4.

---

### Task 1 (stream A, worktree `nr-a`): update.json check and dialog logic
**Spec:** §1, §3 rules. **Recon:** updates-notifs C1 (AppRelease, `whatsNew`, UpdatePrompt).
**Files:**
- `.github/workflows/release.yml` writes `update.json`: versionCode computed like build.gradle.kts, notes from the CHANGELOG section, `sha256sum` of the APK, `apkUrl` = `https://github.com/<repo>/releases/download/<tag>/Wardeko-<v>.apk`, apkSize. Upload it as a second release asset. Validate it with `jq` in the workflow.
- `core/data/update/AppRelease.kt` gets `apkUrl`, `apkSize`, `sha256`, plus `isTrustedApkUrl`, `parseUpdateJson` and `whatsNew`.
- `AppUpdateChecker`: `update.json` first; API fallback on any failure.
- `AppContainer` gets the new URL constant via a BuildConfig field next to the existing one.
- `UpdatePrompt.kt` gets `shouldShowUpdateDialog` and `shouldNotifyUpdate`.
**Tests:**
- `AppUpdateCheckerTest`: parses update.json; untrusted apkUrl becomes null; 403 from update.json falls back to the API; both failing gives Failed.
- `AppReleaseTest`: `whatsNew` on the real 0.17.0 section; `isTrustedApkUrl` rejects `..`, `%2e`, http, other host, other repo, non-.apk.
- `UpdatePromptTest`: the recon F cases.

### Task 2 (stream A): in-app installer engine
**Spec:** §2. **Files:**
- `core/data/update/ApkUpdater.kt`:
  - `state: StateFlow<UpdateRun>`, where `UpdateRun` is Idle, `Downloading(bytes, total, bytesPerSec)`, `Ready(file, release)`, `Installing`, `Failed(reason: UpdateFailure)` or `Installed`;
  - `start(release)`, `cancel()`, `install()`.
- OkHttp streaming to `cacheDir/updates/`.
- Pure helpers:
  - `progressLine(bytes, total, bytesPerSec): String` gives "12.4 of 18.5 MB · 8s left";
  - `etaSeconds`;
  - `verifyUpdate(apkSha256, expectedSha256, apkCertDigests, ownCertDigests, apkPackage, apkVersionCode, currentVersionCode): UpdateFailure?`.
- `InstallStatusReceiver` (not exported) and `UpdatedReceiver` (`MY_PACKAGE_REPLACED`, posts "Wardeko updated to <v>. Tap to open" through a small local notification helper; Task 4 later moves it onto `Notifier`).
- Manifest:
  - `REQUEST_INSTALL_PACKAGES`;
  - both receivers;
  - update `ManifestPermissionsTest` to allow exactly that permission and keep banning `INSTALL_PACKAGES`, `DELETE_PACKAGES` and installer services;
  - update `ManifestReceiversTest`.
- `canInstallUpdates()` and `installPermissionIntent()`.
- Debug builds can install, so the flow can be tested on the emulator. The certificate check against the app's own (debug) certificate keeps that safe. `UPDATER_ENABLED` keeps its current meaning.
- Debug-only test hook: Gradle property `-PupdateTestBase=http://127.0.0.1:8765/` sets `BuildConfig.UPDATE_TEST_BASE`. Only when `BuildConfig.DEBUG` is true and that base is set, the checker reads `<base>update.json` and `isTrustedApkUrl` also accepts `<base>*.apk`. The debug network config allows cleartext to 127.0.0.1 only. Release builds have no hook (a test asserts that).
**Tests:**
- `UpdateVerifyTest`: hash mismatch; cert mismatch; package mismatch; same or lower versionCode; all good gives null.
- `ProgressLineTest`: unknown total; zero speed; rounding.
- Manifest tests.

### Task 3 (stream A): update dialog, hosting and Home/Settings rewire
**Spec:** §3. **Recon:** C2 (`PixelDialog`, hosting in `PokiHelpAppUi`, preferences `updateLastPrompt`/`updateSkipped`).
- States map from `UpdateRun`:
  - Idle: gold "Update now";
  - Downloading: `PixelProgressBar`, "67%", `progressLine` and Cancel;
  - Ready: gold "Restart & update". If `!canInstallUpdates()`, first show the one-line explainer and the button "Allow updates", which opens `installPermissionIntent()`. Re-check on resume.
  - Installing: "Installing… Wardeko will close and reopen";
  - Failed: reason, gold "Try again" and a "Release page" link.
- Home card and Settings "Check app" open the dialog. "Check app" shows Up to date, Available or Failed with Retry.
- Add previews: light, dark, 360 dp × 1.3, each state.
**Tests:** a dialog-state mapping test (`updateDialogState(run, canInstall)`), plus the updated Settings and Home placement tests.

### Task 4 (stream B, worktree `nr-b`): pure notify logic
**Recon:** C5 and C3 `NotifyStateStore`, D refactors.
**Files:** under `core/notify/`:
- `newRegulation`, `regulationText`;
- `placesMoved` (extracted from RankSnapshots so both share one rule);
- `dailyWatchMoves`, `watchText`, `weeklyDue`, `weeklySummary`, `watchedSet`;
- `TeamThreatMemory`, `threatAlerts`, `threatText`;
- `NotifyState`, `format/parse`, `NotifyStateStore`.
Also add the `unansweredThreats` extraction in `HomeLogic` (teamGlance calls it) and `MetaRepository.rankSnapshots(doubles)`.
**Tests:** `RegulationAlertTest`, `WatchMovesTest`, `ThreatAlertTest`, `NotifyStateStoreTest`, as in recon F. The existing HomeLogic and RankSnapshots tests must stay green.

### Task 5 (stream A, after merging `nr-b` into `nr-a`): notifier, switches, job and runner
**Recon:** C3, C4, D, E, with the overrides in spec §4.
- `Notifier`, the 4 channels and the `ic_stat_wardeko` vector.
- `LaunchTarget` and the MainActivity channel. An UpdateDialog target opens the Task 3 dialog.
- Preferences switches, all defaulting off.
- Settings "Alerts" group with the permission flow.
- `NotifyJobs` (12 h period, 4 h flex) and `NotifyJobService`.
- `NotifyRun` with the steps update, regulation, watchlist, teams.
- `UpdatedReceiver` posts via `Notifier`.
- `NotifyJobs.sync(context, anyOn || widgetPlaced)`. `widgetPlaced` is a lambda that defaults to false and is wired in Task 9.
**Tests:** `LaunchTargetTest`, `NotifyJobsSpecTest`, `NotifyRunTest` (fake env), the Preferences key test, the Settings placement tests and the manifest service test.

### Task 6 (stream C, worktree `nr-c`): offline pictures progress and Check data
**Spec:** §5.
- Find the root cause of the crawl and of "Checking…" sticking. Write the cause in the report.
- Offline pictures row:
  - `PixelProgressBar`;
  - "52% · 835 of 1600 · 9.8 MB";
  - time left while running;
  - "Download now" (any network; the subtitle notes mobile data when metered);
  - Stop;
  - "Waiting for Wi-Fi" when the background pass is paused.
- Pure `pictureProgressLine(done, total, bytes, bytesPerSec, waitingForWifi)`.
- Check data: a 20 s timeout, and it always ends in Up to date, Updated or Failed with Retry.
**Tests:** `PictureProgressLineTest`; a Check data controller test with a fake that never returns, which must end Failed after the timeout (virtual time); a test for the crawl root-cause fix.

### Task 7 (stream C, after Task 6): first-run Default/Pro view choice
**Spec:** §8.
- Add a `FirstRunStep` (format, then view, then pictures) in `FirstRunLogic` and its upgrade skip.
- `ViewChoiceScreen` with two stacked choices. Each has a live miniature: a sample stats block rendered under Pro on and Pro off, scaled with `graphicsLayer` and not interactive (`clearAndSetSemantics` with a description).
- Default is pre-selected. Back counts as Continue. The pick writes the existing Pro mode preference.
**Tests:** `FirstRunLogicTest` covers the step order and the upgrade skip of the new key; a placement test at 360 dp × 1.3.

### Task 8 (stream E, worktree `nr-e`): Glance widget
**Spec:** §7. **Recon:** labels-widget Part B.
- Add `glance-appwidget:1.2.0` to libs.versions.toml and the app.
- Add the `MetaNowWidget`, its receiver, `xml/meta_now_widget_info` (3x2 minimum, `updatePeriodMillis`), a preview layout and the manifest receiver.
- Pure `widgetRows(ladder, format, max)` and `widgetUpdatedLine`.
- Show sprites only when the cached file exists. Decode at the target size off the main thread.
- Add `WidgetRefresh.request(context)`, called after a successful live refresh in MetaRepository, and `WidgetRefresh.placed(context): Boolean`.
**Tests:** `WidgetRowsTest`; the manifest receiver test.

### Task 9 (stream D, worktree `nr-d`): set builder fixes and labels
**Recon:** data-setbuilder Part B, labels-widget Part A.
- B1: ability score adds `10 × usage share`.
- B2: nature by usage share first.
- B3: `slotTrTeam` and its callers read real moves only.
- B4: "Fits my team" sorted by the shown points, with ties broken by the old terms.
- Fix the four label sites.
**Tests:**
- B1: Kingambit Singles gives Supreme Overlord; Doubles gives Defiant.
- B2: Farigiraf gives Bold.
- B3: an empty set is not scored as a Trick Room team.
- B4: the shown points are non-increasing down the list.
- The label tests listed in the recon.

### Integration (controller, `nr-int` from `redesign`)
1. Merge `nr-b` into `nr-a` before Task 5.
2. Merge a, c, d and e into `nr-int`, resolving the Settings, Manifest, Preferences and PokiHelpAppUi conflicts.
3. Wire `widgetPlaced` and `WidgetRefresh.request` into `NotifyRun`.
4. Run the full gate.
5. Device checks: update dialog states, using a local `update.json` served by a test hook in debug; Settings rows; first run; widget.
6. Final opus review and fix wave.
7. Pictures to the owner.
8. Release 0.18.0. The first release that ships `update.json` lets 0.18+ update in the app. 0.16 and 0.17 still see the old flow, once.
