# Wardeko 0.18.0: in-app updates, alerts, widget and fixes

Owner picks, 2026-12-23. The owner's standing rule is to never ask, take the recommended choice and finish through to the release, so this spec is approved by that rule. The detailed recon lives in `2026-12-23-next-round/` beside this file and is part of this spec:
- `recon-updates-notifs.md` covers the update dialog, the notifications and the job.
- `recon-data-setbuilder.md` covers the data gaps and the set builder bugs.
- `recon-labels-widget.md` covers the source labels and the widget.

Where this file and a recon file disagree, this file wins.

## Why
The owner tried 0.16.0 on their phone:
- "Check app" said "Couldn't check for updates".
- When an update was found, the app sent them to the GitHub app.
- The offline pictures crawled, with no progress bar.
- "Check data" stayed on "Checking…".

They want updates done inside the app, with a moving percentage, a restart and an install, so users never visit GitHub. They also want:
- a custom update pop-up;
- four kinds of notifications;
- set builder fixes;
- cleaner source labels;
- a home-screen widget.

## Decisions

### 1. Update check that works on phone networks
- Today the check calls `api.github.com`, which allows 60 checks an hour per IP. Phones behind carrier NAT share IPs, so the limit fails often.
- New primary source: a release asset `update.json` at `https://github.com/cma-uplink/PokiHelp/releases/latest/download/update.json`. It is served by github.com's CDN redirect and has no API quota. Fields: `{versionName, versionCode, notes, apkUrl, apkSize, sha256}`.
- `.github/workflows/release.yml` writes and uploads `update.json` next to the APK:
  - `notes` is the CHANGELOG section;
  - `sha256` comes from `sha256sum` of the signed APK;
  - `versionCode` is computed the same way `app/build.gradle.kts` does.
- The checker tries `update.json` first and falls back to the API. Old clients (0.16 and 0.17) keep using the API.
- The trust rules stay strict:
  - `apkUrl` must pass an `isTrustedApkUrl` check: https, github.com:443, path `/cma-uplink/PokiHelp/releases/download/v<versionName>/<name>.apk`.
  - Following redirects to `*.githubusercontent.com` is allowed.

### 2. Full in-app updater (owner's pick)
- **Download:** our own OkHttp streaming download into `cacheDir/updates/Wardeko-<v>.apk`, not DownloadManager.
  - Progress shows the percentage, "12.4 of 18.5 MB" and a time-left estimate (moving average).
  - Cancel works.
  - A failed or damaged download offers a retry, with "Open release page" as the last fallback.
  - State lives in the container, so closing the dialog does not stop the download.
- **Verify before installing:**
  1. The SHA-256 must equal `update.json.sha256`, or GitHub's asset `digest` when it is present.
  2. The APK's signing certificate must equal the installed app's own certificate. Use `getPackageArchiveInfo(GET_SIGNING_CERTIFICATES)` compared with our own `PackageInfo`, so debug builds compare against the debug key.
  3. The package name must be `app.pokihelp`.
  4. The `versionCode` must be higher than the current one.
  A mismatch deletes the file and shows "This download isn't a genuine Wardeko update".
- **Install:**
  - Use a `PackageInstaller` session with `MODE_FULL_INSTALL` and `setAppPackageName`.
  - On API 31+, call `setRequireUserAction(USER_ACTION_NOT_REQUIRED)`. Once Wardeko is the installer of record, updates then install without a prompt.
  - Status comes back through a non-exported `BroadcastReceiver` (PendingIntent, FLAG_MUTABLE as the installer requires).
  - On `STATUS_PENDING_USER_ACTION`, start `EXTRA_INTENT` with NEW_TASK.
  - On failure, show the message and offer "Open release page".
- **Permission:**
  - Add `REQUEST_INSTALL_PACKAGES` to the manifest. Update `ManifestPermissionsTest` deliberately: it allows exactly this permission, and still bans `INSTALL_PACKAGES`, `DELETE_PACKAGES` and any installer service.
  - Before installing, check `packageManager.canRequestPackageInstalls()`. If it is false, show a one-time explainer ("Android will ask once to let Wardeko install its own updates") and open `ACTION_MANAGE_UNKNOWN_APP_SOURCES` for our package. On return, carry on.
- **After the update:** a manifest receiver for `MY_PACKAGE_REPLACED` posts "Wardeko updated to <v>. Tap to open" on the UPDATE channel, when notifications are allowed. Debug builds can install, which lets us test on the emulator; the certificate check keeps that safe. A debug-only test base URL lets the emulator serve a local `update.json` (plan Task 2).
- **API 26-28** works the same way, because there is no public storage.

### 3. Update dialog (pixel style)
Use `PixelDialog`, plus `UpdateDialog` with these parts:
- the mascot;
- "Wardeko <v> is here";
- "What's new" bullets from `whatsNew(notes)`;
- the state area:
  - Idle: gold "Update now", "Later" (3 days) and "Skip this version";
  - Downloading: a progress bar, "67%", "12.4 of 18.5 MB · 8s left" and Cancel;
  - Ready: gold "Restart & update";
  - Installing: a spinner and "Installing… Wardeko will close and reopen";
  - Failed: the reason, with gold "Try again" and a link to the release page.

Rules:
- It shows once per launch when `shouldShowUpdateDialog` says so. It never shows over first run or before data is ready.
- The Home card and the Settings "Check app" button open the same dialog.
- The "Check app" result is shown clearly: Up to date, Available, or Failed with Retry.

### 4. Notifications and background job
Build `recon-updates-notifs.md` sections B to F as written, with these changes:
- The update step's tap opens the dialog, which now offers the in-app update.
- Switches default to off. The permission is asked when a switch is turned on.
- One periodic `NotifyJobService` runs every 12 h with 4 h flex. It is scheduled when any switch is on, or when a widget is placed (decision 7).
- Rulings:
  - Watched Pokémon are favourites plus team members.
  - "New regulation" means a new active id in `regulations.json`.
  - A background fetch of rankings only is allowed, about 30 KB a day. Never fetch sets in the background.

### 5. Offline pictures progress and the "Check data" fix
- The Settings Offline pictures row shows:
  - a progress bar, the percentage, "835 of 1600" and the MB so far;
  - a time-left estimate while it runs;
  - a "Download now" button that uses any network and says it uses mobile data when on mobile data;
  - Stop.
- The background pass stays Wi-Fi only, and its row says "Waiting for Wi-Fi" when it is paused on mobile data. Find out why the count crawled on LTE (835 to 840 in 2 minutes) and fix the cause.
- "Check data" stuck on "Checking…": find the root cause and fix it. It must always end in Up to date, Updated or Failed with Retry, with a 20 s timeout.

### 6. Set builder fixes and labels
- B1 to B4 as in `recon-data-setbuilder.md`:
  - ability usage share is added to the score;
  - the nature is picked by usage share first;
  - empty sets read real moves only;
  - "Fits my team" is sorted by the shown points.
- The four label sites from `recon-labels-widget.md` Part A are fixed.
- Data gaps A1 to A3 (Origin Pulse for Clawitzer, Mega Clawitzer, Throat Spray, High Horsepower for Garchomp): none is in Pokémon Champions, according to the cited sources in the recon. No data change.

### 7. Home-screen widget (Glance 1.2.0, owner-approved library)
- Build "Meta now" as in `recon-labels-widget.md` Part B:
  - the regulation and format;
  - the top 5 with sprites when they are cached;
  - an updated date;
  - the source line with the exact credit when live data is used;
  - taps open the Pokémon or Meta.
- Minimum size is 3x2, with light and dark colours from the app palette.
- It refreshes after the live refresh, from the background job, and through `updatePeriodMillis`.

### 8. First run: Default or Pro view (owner request, 2026-12-23)
- Add a first-run step after the format question and before the pictures offer: "How much detail do you want?"
- Two stacked choices, like the format step:
  - "Default": clean screens, the key numbers;
  - "Pro": denser screens with more numbers.
  Each shows a thumbnail above its label.
- Thumbnails are live miniatures, not image files: the same sample block (e.g. a Pokémon stats card with fixed sample data) is rendered once with Pro mode off and once with it on, scaled down with `graphicsLayer`. This keeps them true to the current design.
- Default is pre-selected. The pick writes the existing Pro mode preference. Upgrades skip the step, like the format step.
- Back counts as Continue with the current pick.

## Constraints
- The global project rules apply: they are in the plan header.
- Ask before adding any library other than Glance. Add none.
- Keep the exact credit "Battle data provided by Pokémon Champions Battle Data" linked to https://championsbattledata.com/. Keep the fan disclaimer word for word.
- Don't fabricate data.

## Non-goals
- Play Store distribution.
- Silent first install.
- A dedicated watch-list UI.
- Adding Champions-absent moves or items.
