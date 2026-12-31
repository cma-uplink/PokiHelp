# Wardeko redesign, phase 8: Settings and Credits — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Settings takes the 07-settings layouts of the Wardeko redesign (grouped cards, switches and buttons at the row's end, one Coming later note, a Credits card with a row per license group) without dropping anything it shows today.

**Architecture:**
- Phase 1 already restyled every shared control (`SegmentedControl`, `PixelSwitch`, `PixelButton`, `SectionHeader` art icons, sheets). This phase changes **layouts** in `feature/settings` only.
- One new file, `feature/settings/SettingsRows.kt`, holds the settings row kinds (group, choice, switch, action, link, Coming later) and the pure fit rule for an action row. `SettingsScreen.kt` is rebuilt from them; `CreditsSection.kt` becomes one card. Every text keeps its wording except where the spec merges lines (SE2, Q102).
- Material typography goes (SE5): every text uses `MaterialTheme.pokiType`.

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, JUnit4 JVM tests, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option). This plan covers frames 07-settings 60, 61, 62 (light and dark); conflicts SE1–SE6; questions Q101–Q104; and the general Q8, Q22, Q23, Q24. Phase 1 plan: `docs/superpowers/plans/2026-12-22-redesign-phase-1-foundations.md`. The design is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`html/07-settings/*.html`, `png/07-settings/*.png`, `html/wardeko.css`). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied here.

**Paths:** `settings/` = `app/src/main/java/app/pokihelp/feature/settings/`; `ds/` = `…/core/designsystem/`; `test/` = `app/src/test/java/app/pokihelp/`.

**Checked against the code (2026-12-22):** every path, symbol, signature and test name below was checked on `redesign` at `0b120298`. Line numbers are from that commit. Phase 1 names used as built: `SegmentedControl(options, selected, onSelect, modifier, …, allowStack, enabled)`, `PixelSwitch(checked, onCheckedChange, modifier, enabled)` (44×26), `PixelButton(text, onClick, modifier, style, icon, enabled, pressed, maxLines, shorter, spokenText, disabledReason, size)` (Regular is 48 dp tall, 14 dp side padding, 10 on a narrow window), `PixelSurface(…, shape, color, border, depth, onClick, …)`, `AppIcon(meaning, contentDescription, modifier, size)`, `AppIconSize.tile = 24.dp`, `IconMeaning.Appearance/GameData/App/Backup/Credits`, `PixelIcon(icon, contentDescription, modifier, size, tint)`, `PixelIcons.check/download/clock/chevronRight`, `PixelDivider()`, `PixelBottomSheet(onDismissRequest, modifier, title, content)`, `MaterialTheme.pokiType.body/eyebrow/label/title/caption`, `MaterialTheme.pokiColors.cardFill`, `Dense.cardPad = 12.dp`, `MaxContentWidth = 840.dp`, `screenPadding()`. Lint baseline: 0 errors, 17 warnings, 4 hints.

## Shared files

- **Only `feature/settings` changes**, plus one line in `settings/ReportProblem.kt` (`ISSUES_URL` becomes `internal`) and the deletion of the now-unused `LegalRow` from `settings/LegalScreen.kt` (nothing else in that file changes; the legal pages themselves are phase 10).
- Read-only: `feature/teams/TeamDataUi.kt` (`StartFreshButton(what, removes, onStartFresh)` line 239, `PixelTextBox(value, onValueChange, label, placeholder, modifier, singleLine, keyboardOptions)` line 75; phase 7 Task 6 edits only `FolderHeader` in that file), `feature/home/HomeCards.kt` (`UPDATE_HOW_TO` line 162), `core/data/meta/SourceAttribution.kt` (`BATTLE_DATA_CREDIT`, `BATTLE_DATA_SITE`, `BATTLE_DATA_LINK_LABEL`), `settings/Notices.kt`, `settings/SettingsViewModel.kt` (`OfflineStatus`, `offlineStatus`), `ui/PokiHelpAppUi.kt` (`SettingsScreen(vm, data, modifier, onOpenTerms, onOpenPrivacy)` keeps its signature).
- **Phase 7 shares no file with this plan,** so phase 8 tasks can fill phase 7's free builder slot (at most 3 builders in all).

## Global Constraints

- **Start point:** the `redesign` tip. If a name below differs on the tip you start from, use the merged name and say so in the commit body.
- **Branch:** phase branch `redesign-p8` off `redesign`; each task on its own branch and git worktree off `redesign-p8`, merged back in wave order. No push, merge to `main`, tag, release or version change.
- **Libraries:** none added.
- **Behaviour:** look and layout only. Preferences, the updater, the offline download, the report link, the legal pages and every route stay. **Never drop information the screen shows today:** each row is placed as this plan says, and Task 2's and Task 3's guard tests list them.
- **Credits and links:** the credit stays verbatim `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`, written only through `BATTLE_DATA_CREDIT`, `BATTLE_DATA_SITE`, `BATTLE_DATA_LINK_LABEL` (NoticesTest forbids the literal host in `CreditsSection.kt`). The disclaimer, `SPRITE_CREDIT`, every license group and its sheet stay. The word "open source" never appears in `CreditsSection.kt`; no font credit appears in `SettingsScreen.kt` (NoticesTest).
- **Colour meaning:** gold (`primaryContainer`) only for the current selection (the segmented controls) or the one main action ("Download" when an app update is available). Teal (`pokiColors.value`) is the switch's on fill (phase 1). Status has a glyph and a word (Q101: the offline status keeps its glyph).
- **Touch and text:** targets ≥ 48 dp. Every height from the design is a minimum (`heightIn(min = …)`): switch rows 48 inside 4 dp padding, action rows 64, link rows 56, license rows 48, group headers 36 (Q22). Everything works at 360 dp, 1.3× text, light, dark, RTL, reduced motion, Pro mode (controls read `LocalDenseTokens.current`) and wide windows (Q8: the column is capped at `MaxContentWidth` and centred).
- **Layout (phase 1 lesson):** never `fillMaxHeight()` inside a parent whose height is only `heightIn(min = …)` or that scrolls: there it does nothing or takes the whole screen (phase 1's bottom bar blanked the page this way, and side-by-side segments shrank to a thin bar). To make siblings share the tallest height, give the Row `height(IntrinsicSize.Min)` and then `fillMaxHeight()` on the children, or give each child the same `heightIn(min = …)`. This applies to the action rows' button (Task 1) and the segmented rows. JVM tests cannot see layout, so Task 4's emulator smoke check is part of the gate.
- **States (Q23):** the damaged-settings card, the updater's states, the offline download's states and the license sheet keep today's wording and restyle through phase-1 tokens.
- **Tests:** no test pins the old Settings look (spec phase table: "none"). Guards that stay green and unchanged: `NoticesTest`, `LegalPagesTest`, `OfflineStatusTest`, `MascotRowTest`, `StartFreshTextTest`, `ReportProblemTest`, `LiveEverywhereTest`, `LiveThreatsTest`; phase 1's `ControlSizesTest`, `DividerTest`, `BadgesAndMenusTest`. Never weaken or delete a test to make it pass.
- **Line endings:** files are CRLF; keep each file's endings (scripted edits read with `newline=''` and write CRLF back). New files are CRLF; never write `\r\r\n`.
- **Comments:** keep existing comments unless the code they describe changes; new comments are short and say why.
- **Gradle** (PowerShell, worktree root): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.settings.SettingsRowsTest" "-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-p8-<task>" --console=plain`. Never a plain `gradlew --stop`. At most 3 builders at once across all running work (RAM), phase 7 included.
- **Commits:** at least one per task, message style `Settings: grouped cards with switches and buttons at the row's end`, a body naming every test changed on purpose ("No test changed on purpose." when none), then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, then `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (lint only in Task 4). Run integration tests in a separate detached worktree, never in the worktree being merged into.

## Review Focus

- **360 dp at 1.3× text with a long button ("Download now", "Report bug"):** the button moves under the text instead of squeezing the subtitle to a sliver; the text keeps at least 160 sp. Owned by Task 1 (`buttonGoesUnderWhenTheTextWouldShrink`).
- **Release build with an update, an up-to-date check, or a failed check:** "Check app" sits at the row's end and the state line appears under the version; Download is the one gold button; Retry works. Owned by Task 2 (`SettingsEverythingPlacedTest`) and checked in Task 4 (preview or release build).
- **Settings or saved calcs that cannot be read:** the damaged card shows first, with its words and the Start fresh button. Owned by Task 2 (`SettingsEverythingPlacedTest`).
- **No browser on the phone:** the Questions link and Report bug fail quietly (Report bug copies its link as today; the Questions row does nothing but never crashes). Owned by Task 3 (`runCatching` around `openUri`, pinned by `CreditsPlacedTest`).
- **A license group added later (more than the 4 there today):** every group gets its own row and sheet, none dropped. Owned by Task 3 (`groups.forEach` in `CreditsPlacedTest`).
- **Pages that look fine in tests but not on a phone:** blank areas, a switch or segment squashed to a sliver. Owned by Task 4's smoke check.

## Waves

| Wave | Tasks (parallel, separate worktrees) | Files (disjoint inside a wave) |
|---|---|---|
| A | 1 Settings rows | `settings/SettingsRows.kt` (new) |
| B | 2 Settings screen · 3 Credits card | 2: `settings/SettingsScreen.kt`, `settings/LegalScreen.kt` (`LegalRow` deleted) · 3: `settings/CreditsSection.kt`, `settings/ReportProblem.kt` (line 5) |
| C | 4 Full gate and pictures | none |

Task 1 can run beside phase 7's wave A (two builders there). Merge a wave's branches into `redesign-p8` one at a time (whole unit-test suite after each) before the next wave. Task 3's `creditsItems()` draws the "Credits" group header; Task 2 drops today's "Credits and licenses" section header, so between the two merges the Credits card briefly has no header.

## Tests that pin the old look

None (checked: `MascotRowTest`, `StartFreshTextTest`, `ReportProblemTest`, `OfflineStatusTest` pin texts and values, which stay; `NoticesTest` and `LegalPagesTest` pin rules this plan keeps).

---

### Task 1: Settings rows (frames 60–62; SE5)

**Files:**
- Create: `settings/SettingsRows.kt`
- Test: create `test/feature/settings/SettingsRowsTest.kt`

**Interfaces:**
- Produces (all `internal`; the names avoid the private `SwitchRow` that `SettingsScreen.kt` still has until Task 2):
  - `@Composable fun SettingsGroup(title: String, icon: IconMeaning, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)`: Column gap 4: header Row min 36, gap 8, vertical centre: `AppIcon(icon, null, size = AppIconSize.tile)` and the title in `pokiType.eyebrow` with `semantics { heading() }`; then `SettingsCard(content = content)`.
  - `@Composable fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)`: the design's flat `.box` (c8, `pokiColors.cardFill`, 1 dp `outlineVariant` edge, `PixelSurface` with no depth), content padded 12 dp left and right (`Dense.cardPad`), 4 dp top and bottom. Callers put a `PixelDivider()` between rows (the design's 1 dp `outlineVariant` line under every row but the last).
  - `@Composable fun ChoiceSettingRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, subtitle: String? = null)`: Column, gap 6, padding 8 top and bottom: label in body; subtitle in body `onSurfaceVariant`; `SegmentedControl(options, selected, onSelect, Modifier.fillMaxWidth())`.
  - `@Composable fun SwitchSettingRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit)`: padding 4 top and bottom; Row min 48, gap 12, vertical centre: Column (weight 1) of title (body) and subtitle (body `onSurfaceVariant`), then `PixelSwitch(checked, null)`. The whole row is `toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) }` (today's feedback, `rememberFeedback()`).
  - `internal data class SettingButton(val text: String, val onClick: () -> Unit, val enabled: Boolean = true, val shorter: List<String> = emptyList(), val spokenText: String? = null, val primary: Boolean = false)`
  - `internal fun actionBeside(rowDp: Float, labelDp: Float, fontScale: Float): Boolean` = `rowDp - (labelDp + 2 * 14f + 2f) - 10f >= 160f * fontScale` (button = label + 14 dp padding each side + 1 dp edges; 10 dp gap; the text keeps 160 sp).
  - `@Composable fun ActionSettingRow(title: String, subtitle: String?, button: SettingButton?, modifier: Modifier = Modifier, status: (@Composable () -> Unit)? = null, below: (@Composable ColumnScope.() -> Unit)? = null)`: Row min 64, gap 10, padding 8 top and bottom: Column (weight 1) of title (body), subtitle (body `onSurfaceVariant`) and [status]; the button at the end when `actionBeside(rowWidth, measured label, fontScale)` (measure `button.text` in `pokiType.label` with `forLabel`, as `TeamPicker.kt` does), else under the text, start-aligned, 8 dp under it. [below] follows under the whole row (gap 8, 8 dp bottom padding). The button is `PixelButton(text, onClick, style = if (primary) Primary else Secondary, enabled, shorter, spokenText)`, Regular size (48 dp; the design's "padding 0 10" is the Compact size, 40 dp tall), no icon (the design draws none).
  - `@Composable fun LinkSettingRow(title: String, subtitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier, minHeight: Dp = 56.dp, onClickLabel: String? = null)`: Row min [minHeight], gap 8, vertical centre, whole row `clickable(role = Role.Button, onClickLabel = onClickLabel)`: Column (weight 1) of title (body) and subtitle (body `onSurfaceVariant`), then `PixelIcon(PixelIcons.chevronRight, null)` 16 dp in `onSurfaceVariant`, mirrored in RTL.
  - `internal val COMING_LATER_LINES = listOf("Notifications: regulation and data alerts", "Backup & sync: keep your teams across devices")` (SE2: today's two disabled rows merged)
  - `@Composable fun ComingLaterNote(lines: List<String> = COMING_LATER_LINES)`: Column padding 8 top and bottom, gap 2: Row gap 6, vertical centre: `PixelIcon(PixelIcons.clock, null, size = 12.dp)` and "Coming later" (body); each line in body `onSurfaceVariant`.
  - `internal fun aboutLine(versionName: String, updaterEnabled: Boolean): String` = `"Version $versionName. Updates are only available in release builds"` when the updater is off, else `"Version $versionName"` (Q102: the release note merges into the version line, frame 61).

- [ ] **Step 1: Write the failing tests**
```kotlin
@Test fun aboutLineMergesTheReleaseNote() {
    assertEquals("Version 0.14.1. Updates are only available in release builds", aboutLine("0.14.1", updaterEnabled = false))
    assertEquals("Version 0.14.1", aboutLine("0.14.1", updaterEnabled = true))
}
@Test fun buttonSitsBesideTheTextWhenTheTextKeeps160() {
    assertTrue(actionBeside(355f, 80f, 1f))    // 411dp phone: card inner 355
    assertTrue(actionBeside(304f, 100f, 1f))   // 360dp, "Download now"
}
@Test fun buttonGoesUnderWhenTheTextWouldShrink() {
    assertFalse(actionBeside(304f, 110f, 1f))
    assertFalse(actionBeside(304f, 92f, 1.3f))
}
@Test fun comingLaterKeepsBothFeatures() = assertEquals(
    listOf("Notifications: regulation and data alerts", "Backup & sync: keep your teams across devices"), COMING_LATER_LINES)
@Test fun rowsUseTheAppTypography() =
    assertFalse("MaterialTheme.typography" in File("src/main/java/app/pokihelp/feature/settings/SettingsRows.kt").readText())
```

- [ ] **Step 2: Run, expect failures** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.settings.SettingsRowsTest" --console=plain`; compile errors.

- [ ] **Step 3: Implement `SettingsRows.kt`**

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Settings: row kinds for the grouped settings cards` (body: "No test changed on purpose.").

---

### Task 2: Settings screen (frames 60, 61, 62; SE1, SE2, SE5, SE6, Q101, Q102)

**Files:**
- Modify: `settings/SettingsScreen.kt` (`SettingsContent` 110–195, `ShowdownNameRow` 207, `OfflinePicturesRow` 234, `AppUpdateRow` 278, `ReportProblemRow` 309; delete `section` 201, `SwitchRow` 218, `DisabledRow` 258, `StatusLine` 334, `ActionLine` 340), `settings/LegalScreen.kt` (delete `LegalRow` 96 only; no other caller)
- Test: create `test/feature/settings/SettingsEverythingPlacedTest.kt`

Today (code): a full-width `LazyColumn` of sections (`SectionHeader` with art icon), Material `bodyLarge`/`bodyMedium` texts, switch rows with the description under them, a divider between sections; the offline row (glyph + status, note, "Download now"); Data version with "Check data" under it; the updater (version, "Updates are only available in release builds" or "Check app" with Checking…, Up to date, "X is available" + Download + `UPDATE_HOW_TO`, or the error + Retry); Report a problem; Terms and Privacy rows; two disabled rows with "Coming later"; then "Credits and licenses".

**Interfaces:**
- Consumes: Task 1's `SettingsGroup`, `SettingsCard`, `ChoiceSettingRow`, `SwitchSettingRow`, `ActionSettingRow`, `SettingButton`, `LinkSettingRow`, `ComingLaterNote`, `aboutLine`; `creditsItems()` (Task 3 draws its own "Credits" group); `settingsFreshRemoves(d)`, `mascotLabels`, `MASCOT_ROW_SUBTITLE`, `themeLabels`, `PRO_MODE_READY`, `REPLAY_READY`, `SHOWDOWN_NAME_MAX`, `reportProblemUrl(…)`, `copyText(…)`, `UPDATE_HOW_TO`, `AppIdentity.APP_NAME`.
- Produces: `SettingsContent(…)` and `SettingsScreen(…)` keep their signatures.

Look (html 60-settings, 61-settings-scrolled, 62-settings-bottom):
- `LazyColumn(modifier, contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), top = 4.dp, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = CenterHorizontally)`; every item `Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()`. One item per group.
- Damaged settings first (when `settingsFreshRemoves(damage)` is not null): `SettingsCard` with today's sentence ("Your saved calcs can't be read, so calcs can't be saved." / "Your settings can't be read, so changes can't be saved.") in body, then today's `StartFreshButton(…)`, gap 8, 8 dp top and bottom padding.
- **Appearance** (`IconMeaning.Appearance`), rows in this order with a `PixelDivider` between: `ChoiceSettingRow("Theme", themeLabels, …)`; `ChoiceSettingRow("Default format", listOf("Doubles", "Singles"), …)`; `SwitchSettingRow("Reduce motion", "Off: animations on. On: no bobbing, count-up or slides", …)`; `SwitchSettingRow("Haptics", "Short taps when you press, switch or pick", …)`; `SwitchSettingRow("Sounds", "8-bit blips. Follows silent mode", …)`; `ChoiceSettingRow("Mascot", mascotLabels, …, subtitle = MASCOT_ROW_SUBTITLE)`; Offline pictures: `ActionSettingRow("Offline pictures", null, if (status.canDownload) SettingButton("Download now", onDownload, shorter = listOf("Download")) else null, status = { Row(gap 8) { PixelIcon(check / download / clock as today, null, tint = onSurfaceVariant); Text(status.text, body, onSurfaceVariant) }; status.note?.let { Text(it, body, onSurfaceVariant) } })` (Q101 keeps the glyph the frame dropped); then, when `PRO_MODE_READY`, `SwitchSettingRow("Pro mode", "Denser screens with more numbers. Text and buttons keep their size.", …)`; then, when `REPLAY_READY && showdownName != null`, the Showdown name row: Column gap 6, padding 8 top and bottom: "Showdown name" (body), today's `PixelTextBox(text, …, "Showdown name", "Your name on Showdown")` (min 48; its look is phase 1's), "Your name on Showdown, to find your side in replays" (body `onSurfaceVariant`).
- **Data** (`IconMeaning.GameData`): `ActionSettingRow("Data version", dataText, SettingButton(if (checkingData) "Checking…" else "Check data", onCheckData, enabled = !checkingData, spokenText = if (checkingData) "Checking…" else "Check for data update"))`.
- **About** (`IconMeaning.App`), with dividers: the app row `ActionSettingRow("${AppIdentity.APP_NAME} by 14bit", aboutLine(versionName, updaterEnabled), if (updaterEnabled) SettingButton("Check app", onCheckApp, enabled = update !is UpdateState.Checking, spokenText = "Check for app update") else null, below = state lines)` where the state lines are: Checking → "Checking…" (body `onSurfaceVariant`); UpToDate → Row gap 8 of `PixelIcon(PixelIcons.check, null)` and "Up to date" (body); Available → "${AppIdentity.APP_NAME} ${release.versionName} is available" (body), `PixelButton("Download", { runCatching { uri.openUri(release.pageUrl) } }, style = Primary, spokenText = "Open download page")` (gold: the one main action), `UPDATE_HOW_TO` (body `onSurfaceVariant`); Failed → the message (body) and `PixelButton("Retry", onCheckApp, style = Secondary)`; Idle → nothing (Q102 a). Then `ActionSettingRow("Report a problem", "Opens a GitHub issue in your browser with the app version, Android version and phone model. You check it and send it. Needs a GitHub account.", SettingButton("Report bug", onReport, shorter = listOf("Report"), spokenText = "Report a problem"))` with today's no-browser copy and message ("No browser found. The report link is copied: paste it into a browser."). Then `LinkSettingRow("Terms", "Plain-language terms of use", onOpenTerms)` and `LinkSettingRow("Privacy", "What the app sends, and to whom", onOpenPrivacy)`.
- **Alerts, backup** (`IconMeaning.Backup`): `ComingLaterNote()` (SE2).
- Then `creditsItems()` (Task 3).
- Every text uses `pokiType` (SE5): body for titles and subtitles, eyebrow for group titles. No `MaterialTheme.typography` and no `HorizontalDivider` left in the file.
- `SettingsPreview` keeps compiling against the new rows.

- [ ] **Step 1: Write `SettingsEverythingPlacedTest` (failing)**

Read `SettingsScreen.kt` + `SettingsRows.kt` as `src`. Assert each is in `src`: `"Appearance"`, `"Theme"`, `"Default format"`, `"Doubles"`, `"Singles"`, `"Reduce motion"`, `"Off: animations on. On: no bobbing, count-up or slides"`, `"Haptics"`, `"Short taps when you press, switch or pick"`, `"Sounds"`, `"8-bit blips. Follows silent mode"`, `"Mascot"`, `"MASCOT_ROW_SUBTITLE"`, `"Offline pictures"`, `"Download now"`, `"status.text"`, `"status.note"`, `"PixelIcons.check"`, `"PixelIcons.download"`, `"PixelIcons.clock"`, `"Pro mode"`, `"Denser screens with more numbers. Text and buttons keep their size."`, `"Showdown name"`, `"Your name on Showdown"`, `"Your name on Showdown, to find your side in replays"`, `"Data version"`, `"Check data"`, `"Checking…"`, `"Check for data update"`, `"About"`, `" by 14bit"`, `"aboutLine("`, `"Updates are only available in release builds"`, `"Check app"`, `"Check for app update"`, `"Up to date"`, `" is available"`, `"\"Download\""`, `"Open download page"`, `"UPDATE_HOW_TO"`, `"Retry"`, `"Report a problem"`, `"Opens a GitHub issue in your browser with the app version, Android version and phone model. You check it and send it. Needs a GitHub account."`, `"Report bug"`, `"No browser found. The report link is copied: paste it into a browser."`, `"Terms"`, `"Plain-language terms of use"`, `"Privacy"`, `"What the app sends, and to whom"`, `"Alerts, backup"`, `"Coming later"`, `"COMING_LATER_LINES"`, `"Your saved calcs can't be read, so calcs can't be saved."`, `"Your settings can't be read, so changes can't be saved."`, `"StartFreshButton("`, `"creditsItems()"`, `"MaxContentWidth"`. Assert none of these is in `SettingsScreen.kt`: `"MaterialTheme.typography"`, `"HorizontalDivider"`, `"DisabledRow"`, `"Credits and licenses"`. Assert `"fun LegalRow"` is not in `LegalScreen.kt`.

- [ ] **Step 2: Run, expect FAIL** — `--tests "app.pokihelp.feature.settings.SettingsEverythingPlacedTest"` (typography, `DisabledRow`, `aboutLine(`).

- [ ] **Step 3: Rebuild `SettingsContent` from the Task 1 rows; delete the old private rows and `LegalRow`**

- [ ] **Step 4: Run Step 2 plus `NoticesTest`, `MascotRowTest`, `StartFreshTextTest`, `OfflineStatusTest`, `ReportProblemTest`, `LegalPagesTest` (unchanged); expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Settings: grouped cards, switches and buttons at the row's end, one Coming later note` (body: "No test changed on purpose. The two Coming later rows are one note (SE2); the release-build note joins the version line (Q102).").

---

### Task 3: Credits card (frame 62; SE3, SE4, Q103, Q104)

**Files:**
- Modify: `settings/CreditsSection.kt` (`creditsItems` 42, `CreditLink` 66, `LicenseRows` 81), `settings/ReportProblem.kt` (line 5: `private const val ISSUES_URL` → `internal const val ISSUES_URL`)
- Test: create `test/feature/settings/CreditsPlacedTest.kt`

Today (code): a tinted `Surface` card with "Fan-made app" (titleSmall), the disclaimer (muted) and the plain text "Questions or removal requests: https://github.com/cma-uplink/PokiHelp/issues/new"; then `SPRITE_CREDIT`; then `CreditLink` (credit, the site underlined in `primary`, the whole 48 dp row opens it); then one Secondary `PixelButton` per license group (`licenseGroupLabel`), each opening a `PixelBottomSheet` with the group's names and URLs, "License: … / Terms: …" and the license text.

**Interfaces:**
- Consumes: Task 1's `SettingsGroup`, `LinkSettingRow`; `disclaimer(AppIdentity.APP_NAME)`, `SPRITE_CREDIT`, `parseNotices`, `noticesByLicense`, `licenseGroupLabel`, `licenseFile`, `licenseTermsUrl` (`Notices.kt`); `ISSUES_URL` (now internal).
- Produces: `internal fun LazyListScope.creditsItems()` (same name; now one item holding the whole group).

Look (html 62-settings-bottom):
- `item { SettingsGroup("Credits", IconMeaning.Credits) { … } }` (SE2 title).
- Block 1 (padding 8 top and bottom, gap 4), then a `PixelDivider`: "Fan-made app" (body `SemiBold`, `heading()`); the disclaimer (body, `onSurface`, not muted); the Questions row (Q103 a, SE4): a Column `heightIn(min = 48.dp)` (vertical centre), `clickable(role = Role.Button, onClickLabel = "Open the issues page") { runCatching { uri.openUri(ISSUES_URL) } }`, holding one body text built as an `AnnotatedString`: "Questions or removal requests: " then `ISSUES_URL` underlined in the same colour (the design's link is `color: inherit`); it may break anywhere in the URL (long word).
- Block 2 (padding 8 top and bottom), then a `PixelDivider`: `SPRITE_CREDIT` (body); then `CreditLink(BATTLE_DATA_CREDIT, BATTLE_DATA_SITE, BATTLE_DATA_LINK_LABEL)` restyled: min 48, the credit (body) and the site (body, underlined, `onSurface`), the whole row opens the site in `runCatching` as today.
- One `LinkSettingRow(licenseGroupLabel(license, group), null, { open = license }, minHeight = 48.dp)` per group, every group (Q104 a: 4 today, "Apache 2.0 · 11 libraries", "ML Kit Terms of Service · 1 library" and the others), a `PixelDivider` between them.
- The sheet keeps its content with `pokiType`: the label in `pokiType.title` (`heading()`), names and URLs and "License: $license\nTerms: $terms" in body, the license text in `pokiType.caption`.
- No `MaterialTheme.typography`, no literal `https://` host and no "open source" in the file.

- [ ] **Step 1: Write `CreditsPlacedTest` (failing)**
```kotlin
private val src = File("src/main/java/app/pokihelp/feature/settings/CreditsSection.kt").readText()
@Test fun everyCreditStaysInTheCard() {
    for (s in listOf("SettingsGroup(\"Credits\"", "Fan-made app", "disclaimer(AppIdentity.APP_NAME)", "Questions or removal requests: ", "ISSUES_URL",
        "SPRITE_CREDIT", "BATTLE_DATA_CREDIT", "BATTLE_DATA_SITE", "BATTLE_DATA_LINK_LABEL", "groups.forEach", "licenseGroupLabel(", "licenseFile(",
        "licenseTermsUrl(", "License: ", "Terms: ", "runCatching { uri.openUri(ISSUES_URL) }"))
        assertTrue(s, s in src)
}
@Test fun linksComeFromConstants() {
    assertFalse("https://" in src)
    assertFalse("MaterialTheme.typography" in src)
}
@Test fun theIssuesLinkIsTheReportLink() = assertEquals("https://github.com/cma-uplink/PokiHelp/issues/new", ISSUES_URL)
```

- [ ] **Step 2: Run, expect FAIL** — `--tests "app.pokihelp.feature.settings.CreditsPlacedTest"` (`ISSUES_URL` is private; `https://` literal present).

- [ ] **Step 3: Implement the card; make `ISSUES_URL` internal**

- [ ] **Step 4: Run Step 2 plus `NoticesTest`, `LegalPagesTest`, `ReportProblemTest` (unchanged); expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** — `Settings: one Credits card with a real issues link and a row per license group` (body: "No test changed on purpose.").

---

### Task 4: Full gate and the 07-settings pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit on `redesign-p8`).

- [ ] **Step 1: Run the full gate on `redesign-p8` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (list the tests added above); the debug APK builds; lint 0 errors and no warning or hint beyond the baseline of 17 warnings and 4 hints (compare `app/build/reports/lint-results-debug.txt` with the last gate's report; if another phase merged into `redesign` meanwhile, its gate's counts are the baseline). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards**

`git diff redesign -- app/src/test` shows new test files only. `git diff redesign --stat` lists no file outside `feature/settings` and its tests.

- [ ] **Step 3: Take the pictures on the emulator** (the controller's helpers can do each step)

1. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; `adb shell am start -n app.pokihelp/.MainActivity`; open Settings.
2. For each of 4 setups — 411 dp light; 411 dp dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`) — capture to `<scratchpad>\p8\<frame>-<setup>.png` (`adb exec-out screencap -p`): `60-settings` (top), `61-settings-scrolled` (Pro mode to About), `62-settings-bottom` (Alerts and Credits; `adb shell input swipe` up).
3. Undrawn states, 411 dp light and dark only: the offline download running (tap Download now); a license sheet open; Pro mode on; the Showdown name row if `REPLAY_READY`; a wide window (`adb shell wm size 1280x800`, back with `wm size reset`). The updater's states and the damaged-settings card cannot be reached in a debug build: capture `SettingsPreview` renders instead if Android Studio is available to the controller, else say they were not checked.
4. Reset every setting changed above.

- [ ] **Step 4: Emulator smoke check (gate; JVM tests cannot see layout)**

Before `redesign-p8` merges into `redesign`, open every picture from Step 3 and look for: a blank area where content should be; a switch, segment or button squashed to a sliver; a subtitle squeezed beside a button instead of the button moving under it; text cut off or overlapping (the long Report a problem text, the Questions link, the disclaimer); a 48 dp target that drew smaller. Scroll Settings to its end once at 360 dp × 1.3×. Any finding is fixed in the task that owns the file (new commit, then the gate and this check again). The source of every finding goes in the report.

- [ ] **Step 5: Report** to the owner: what changed; what differs from the frames and why (offline glyph kept, Q101; Regular 48 dp buttons instead of the 40 dp drawn; updater states placed under the version, Q102; four license rows, Q104); test and lint counts; the smoke check's findings and fixes; the pictures and which states were not reachable. Do not claim a setup was checked if its picture was not taken.
