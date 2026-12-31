# Wardeko redesign, phase 1: foundations — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every shared piece of the app takes the Wardeko redesign's look: tokens, type, shapes, the slab, controls, bars, badges, the source line, cards, sheets, menus, shared rows, the top bar, the bottom bar and rail, and the new 16-px icons. Screen layouts are not changed.

**Architecture:**
- Almost everything lands in `core/designsystem` (tokens, `Slab.kt`, `PixelModifiers.kt`, `components/`, `art/`). Every screen picks it up at once.
- A few changes need a mechanical edit at each call site: icon lookups become theme-aware meanings, `DashedDivider` becomes a solid line, `ActionSheet` and `StatusTag` move into `ds`. Those are their own tasks.
- The shell (`ui/PokiHelpAppUi.kt`) gets the new top bar actions, the new bottom bar and rail, and loses the tab backdrops.
- Phases 2 to 10 rebuild screen layouts. Until its phase, a screen shows new pieces inside its old layout (list under "Half-old screens").

**Tech Stack:** Kotlin, Jetpack Compose with the app's own pixel design system, JUnit4 unit tests on the JVM, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-redesign-decisions.md` (the owner took every "Recommend" option, plus one change: Q9 below). Question numbers (Q1–Q25) and conflict ids (DS1–DS31) refer to it. The design itself is outside the repo, read-only: `C:\Users\Administrator\Downloads\wardeko-redesign\` (`TOKENS.md`, `icons/ICON-GRIDS.md`, `html/wardeko.css`, `png/00-design-system/*.png`). Read it, never run anything in it, never copy its files into the repo. Every value an implementer needs is copied into this plan.

**Paths:** `ds/` = `app/src/main/java/app/pokihelp/core/designsystem/`; `test/` = `app/src/test/java/app/pokihelp/`; `feature/`, `ui/` are under `app/src/main/java/app/pokihelp/`.

## Global Constraints

- **Branch:** work on `redesign`. Each task runs on its own branch off `redesign` (one git worktree per parallel task) and is merged back in wave order (see "Waves"). No push, merge to `main`, tag, release or version change.
- **Libraries:** no new libraries or dependencies. Fonts stay the system faces plus `res/font/app_pixel.ttf`. The design's Roboto maps to `AppFont.Body` (system default), its Roboto Mono to the app's `FontFamily.Monospace`.
- **Behaviour:** look and layout only. Calculations, data, storage, navigation targets and features stay as they are. Never drop information a screen shows today.
- **Live data:** every live-data surface names its source and date. The credit stays verbatim: `Battle data provided by Pokémon Champions Battle Data`, linked to `https://championsbattledata.com/`. Smogon, Limitless and "Sample" labels stay. Guesses stay labelled.
- **Legal:** the fan-app disclaimer stays word for word. No official logos, no Poké Ball shapes, no redrawn Pokémon sprites.
- **Colour meaning:** gold (`primaryContainer` `#FFC83D`) only for the current selection or the one main action. Teal (`value`) only for a set value. Status always has a glyph and a word.
- **Pixel font:** only short labels (≤ 2 words, ≤ 14 characters, `fitsPixelLabel`). Eyebrows keep today's rule (Q15): pixel face up to 1.15×, Inter 600 caps from 1.15× to 1.3×.
- **Touch and text:** touch targets ≥ 48 dp. Every new height is a minimum (`heightIn(min = …)`), never fixed, so text grows at 1.3× (Q22). Everything works at 360 dp, 1.3× text, light, dark, RTL and reduced motion.
- **Pro mode (Q4):** Pro keeps compact controls (chip 28, button and icon tile 36, segmented 36), dense rows, 32 dp sprites and tight gaps, with the new colours, icons and slab.
- **Kept as they are:** wide layouts and the side rail (Q8); the app's 18 Wardeko mascot poses, not the html stand-ins (Q13); loading, error, offline and empty states restyle through the new tokens only, the skeleton stays (Q23); Singles uses the same pieces and says "Singles" where the format shows (Q24); one redesign release after all phases, so nothing here is released (Q25).
- **Selection (Q5):** selected chips, segments and icon tiles keep the 2 dp `onPrimaryContainer` edge (`SelectedEdge`). No night glow, no card top edge (Q6).
- **Tests:** a test that pins the old look is changed on purpose, in the one task listed for it, with the design's values. Never weaken or delete a test to make it pass; a test of code that is deleted goes with that code and is named in the commit body. These guards stay green and unchanged: `TeamPageLogicTest.everyPieceOfTheOldEditorIsStillPlaced`, `everythingTheOldEditorHeldIsInAMenu`, `NoticesTest`, `LegalPagesTest`, `ToolSourcesTest`, `LiveEverywhereTest`, `LiveThreatsTest`, `TeamPartsTest`, `ProHubTest`, `BattleLogicTest`, `OfflineStatusTest`.
- **Line endings:** files are CRLF. Keep each file's endings; a scripted edit reads with `newline=''` and writes CRLF back.
- **Comments:** keep existing comments unless the code they describe changes. New comments are short and say why.
- **Gradle** (PowerShell, repo or worktree root):
  - one class: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.SlabTest" --console=plain`
  - in a worktree, add `"-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-<task>"` so parallel builds don't share a daemon. Never run a plain `gradlew --stop`.
  - at most 3 builders at once (RAM).
- **Commits:** at least one per task. Message style `Design system: one slab edge inside the box`, a short body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, plus `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (lint only in Task 11).

## Review Focus

- **1.3× text at 360 dp:** the bigger controls (chip 40, button 48, segmented 48) grow taller when Inter labels wrap; nothing clips. Owned by Task 7 (test `controlSizesAreMinimums`).
- **Pro mode on:** controls stay compact while standard mode grows. Owned by Task 7 (test `proKeepsCompactControls`).
- **Live data in Singles, or where the screen does not know the format:** the second line reads "Singles · updated 22 Dec 2026" or "updated 22 Dec 2026", never "null · …". Owned by Task 3 (test `liveSecondLineNamesTheFormatOrOnlyTheDate`).
- **Disabled controls without the 45% fade:** a disabled chip, switch or icon button still reads as disabled (quiet tile, `onSurfaceVariant` ink). Owned by Task 4 (test `disabledIsAQuietTile`).
- **RTL with the side rail:** the rail's gold trim sits on the edge that touches the content, on the left in RTL. Owned by Task 5 (test `railTrimSitsOnTheContentEdge`).

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Needs |
|---|---|---|
| A | 1 Tokens, scales, type, motion · 2 Icons · 3 Source line | `redesign` tip |
| B | 4 Slab, surfaces, cards · 5 Bottom bar, rail, backdrops · 6 Top bar | 4 after 1; 5 and 6 after 2 |
| C | 7 Controls · 8 Value bars and sliders · 9 Badges, rows, sheets, menus | 4 (all three); 8 also 1 |
| D | 10 Solid dividers, then 11 Full gate and pictures | everything before |

Merge a wave's branches into `redesign` one at a time (run the whole unit-test suite after each merge) before starting the next wave. Overlaps inside a wave are small and in different hunks: `Color.kt` (4 slab fields vs 5 nav fields), `PokiHelpAppUi.kt` (2 title icons, 3 format local, 5 tabs/nav, 6 top bar), `Tokens.kt` (1 `Motion` vs 2 `Dense.voxel`), `PixelIcons.kt` (2 `isColoured`, 3 `externalLink`, 6 `more`).

## Half-old screens after phase 1 (expected, fixed in their phase)

- Calc (phase 2): Stat tiers and Counters chips stay in the tools row; the result glide is 200 ms but the layout is old.
- Team page (3): 3×2 grid, old tabs; threat rows use the new `StatusBadge` look.
- Home (4): inline search field stays; the new header search still jumps to it (search page is phase 4).
- Dex (5): old chip bar; move lists have the 48 dp `MoveRow` but no column-head row yet.
- Meta (7): the "About this data" toggle stays; only its credit becomes the two-line link. Teams list keeps its layout; its More moves to the header.
- Settings (8), tools (9), folders (10): rows restyle through tokens only.
- Tappable cards get no chevron until a screen opts in (`PixelCard(chevron = true)`).

---

### Task 1: Tokens, named scales, type and motion

**Files:**
- Modify: `ds/Color.kt`, `ds/Scales.kt`, `ds/Type.kt`, `ds/Tokens.kt` (`Motion` only), `ds/PokiMotion.kt`, `ds/mascot/MascotTimeline.kt`, `feature/calc/CalcResultCard.kt` (one constant rename)
- Test: `test/core/designsystem/ColorSchemeTest.kt`, `ScalesTest.kt`, `TypographyTest.kt`, `test/core/designsystem/mascot/MascotTimelineTest.kt`

**Interfaces:**
- Produces: `PokiExtendedColors.value: Color`, `PokiExtendedColors.track: Color`; `PokiTypography.numberMid`, `.textBody`, `.textHeading`; `Motion.glideMs = 200`; `PokiMotion.tabFadeMs = 150`, `PokiMotion.sheetInMs = 250`, `PokiMotion.sheetOutMs = 200`; `MASCOT_LOOPS = 2`; `fun koChanceBand(hits: Int?): KoBand`.
- Leaves for Task 4: `slabStep1/2`, `accentStep1/2`, `slabFill`, `cardEdge`, `selectedGlow`. Leaves for Task 5: `navBorder`, `PokiNavAccents`. Leaves for Task 7: `PokiMotion.tabWipe*`. Leaves for Task 8: `statBand`.

Values (TOKENS.md):

| Token | Light | Dark |
|---|---|---|
| `outlineVariant` (scheme) | `#C4B48E` (same) | `#3E4580` → `#4A5190` |
| `warning` / `onWarning` | same | `#FFB870` / `#2E1700` |
| `warningContainer` / `onWarningContainer` | `#FFD2A1` / `#3A2000` | `#5E3810` / `#FFE4C4` |
| `value` (new) | `#00617F` | `#6EDAFF` |
| `track` (new) | `#D8CAA9` | `#3B4178` |

| Scale step (fill / ink / band) | Light | Dark |
|---|---|---|
| KO OHKO | `#B42318` / `#FFF9EC` / `#B42318` | `#FF7466` / `#2B0402` / `#FF7466` |
| KO 2HKO | `#F0A060` / `#341500` / `#C2570F` | `#E8924A` / `#261000` / `#E8924A` |
| KO 3HKO+ | `#F3DDB4` / `#3F2C00` / `#8F7236` | `#5A4526` / `#FFE8C6` / `#B8925A` |
| KO Safe | `#B6EBC1` / `#08300F` / `#1C6E31` | `#17502A` / `#CFF7D7` / `#62E080` |
| ×4 | `#B42318` / `#FFF9EC` | `#FF7466` / `#2B0402` |
| ×2 | `#FFC7BF` / `#410603` | `#621A14` / `#FFDAD4` |
| ×1 | `#E8DCC2` / `#2A1F35` | `#323866` / `#F6EEDA` |
| ×½ | `#B6EBC1` / `#08300F` | `#17502A` / `#CFF7D7` |
| ×¼ | `#1C6E31` / `#FFF9EC` | `#62E080` / `#062B10` |
| ×0 | `#2A1F35` / `#FBF6EA` | `#F6EEDA` / `#0C0D26` |
| Speed Tie (c-found html) | `#E8DCC2` / `#2A1F35` | `#282D58` / `#F6EEDA` |

Type (wardeko.css): `numberHero` mono 600 28/32, tracking −0.03 em; `numberMid` mono 600 20/24, tracking −0.03 em; `textBody` body 400 16/24; `textHeading` body 600 18/24. All other roles already match.

- [ ] **Step 1: Change the pinned tests to the design values (Q3 restates F2 as "OHKO and ×4 are the only solid reds; the strongest stands out")**

In `ColorSchemeTest.alphaColorsAreConvertedFromRrggbbaa` replace the warning line:
```kotlin
assertEquals(Color(0xFFFFB870), PokiDarkExtended.warning)
```
Add `valueAndTrackMatchTheDesign`: light `value` `#00617F`, `track` `#D8CAA9`; dark `#6EDAFF`, `#3B4178`; `contrast(value, track) >= 3.0` and `contrast(value, cardFill) >= 3.0` in both themes (measured 4.29/6.84 light, 5.93/10.15 dark).

In `ScalesTest`, add a helper and rewrite the three order tests (the design's own colours break saturation order; dark 2HKO even out-contrasts OHKO on the card, 6.68 vs 6.14, so contrast order is checked in light only):
```kotlin
/** Hue within 10° of red, saturated, mid lightness: the badge reads as "red", not pink or maroon. */
private fun solidRed(c: Color): Boolean { val (h, s, l) = hsl(c); return (h <= 10f || h >= 350f) && s >= 0.7f && l in 0.3f..0.75f }

@Test fun koScaleFollowsTheRedRule() { for (dark in themes) { val s = koScale(dark)
    assertTrue(solidRed(s.getValue(KoBand.OHKO).fill))
    (KoBand.entries - KoBand.OHKO).forEach { assertFalse("$it dark=$dark", solidRed(s.getValue(it).fill) || solidRed(s.getValue(it).band)) }
    assertTrue(contrast(s.getValue(KoBand.OHKO).fill, card(dark)) >= 6.0)
    assertEquals(KoBand.entries.toSet(), s.keys) }
  val l = koScale(false).mapValues { contrast(it.value.fill, card(false)) }
  assertTrue(l.getValue(KoBand.OHKO) > l.getValue(KoBand.TWO_HKO) && l.getValue(KoBand.TWO_HKO) > l.getValue(KoBand.THREE_PLUS)) }
```
`koBandReadsOnTheHeroFill`: keep "every band ≥ 3.0 on the hero fill" and "4 distinct bands"; replace the OHKO-strongest and saturation-order lines with "only the OHKO band is a solid red". `multiplierScaleKeepsOrderInBothThemes` → `multiplierScaleFollowsTheRedRule`: ×4 is the only solid red fill; keep ×¼ saturation ≥ ×½, ×4 contrast > ×2 and ×¼ contrast > ×½ (all hold). Add `speedTieIsNeutral`: Tie fill/ink equal `surfaceContainerHigh`/`onSurface` per theme. Add `chanceBorderFollowsHits`: `koChanceBand(1) == OHKO`, `koChanceBand(2) == TWO_HKO`, `koChanceBand(3) == THREE_PLUS`, `koChanceBand(null) == TWO_HKO`. Keep `everyStepReads` unchanged (every ink ≥ 6:1 is measured to hold; the lowest is ×¼ light at 6.02).

In `TypographyTest.numbersUseOneFace` replace the numberHero line and add numberMid:
```kotlin
assertEquals(28f, poki.numberHero.fontSize.value); assertEquals(32f, poki.numberHero.lineHeight.value); assertEquals(-0.03f, poki.numberHero.letterSpacing.value, 0.0001f)
assertEquals(20f, poki.numberMid.fontSize.value); assertEquals(24f, poki.numberMid.lineHeight.value); assertEquals(FontWeight.SemiBold, poki.numberMid.fontWeight)
```
Add the three new roles to the role map in `check` so `pokiTypographyUsesOnlyTheBundledFonts` covers them, and add `textPageStyles`: `textBody` 16/24 weight 400, `textHeading` 18/24 weight 600, both `AppFont.Body`.

In `MascotTimelineTest`: rename `reactionPlaysThreeLoopsThenSettles` → `reactionPlaysTwiceThenSettles` and use `2L * n * 160` in place of `3L * n * 160`; in `tapPlaysAreShort` the Dizzy duration becomes `assertEquals(960L, MascotAct.DIZZY.durationMs)` and its message "two loops". `timingValuesMatchThePlan` stays unchanged (frame 160 ms and bubble 4 s are not in the design's motion table).

- [ ] **Step 2: Run them, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.ColorSchemeTest" --tests "app.pokihelp.core.designsystem.ScalesTest" --tests "app.pokihelp.core.designsystem.TypographyTest" --tests "app.pokihelp.core.designsystem.mascot.MascotTimelineTest" --console=plain`
Expected: compile errors (`value`, `numberMid`, `koChanceBand` unknown), then FAIL on the old values.

- [ ] **Step 3: Change the tokens**

- `Color.kt`: the table above; `value` and `track` go into `PokiExtendedColors` and both instances.
- `Scales.kt`: the scale table; `fun koChanceBand(hits: Int?): KoBand` = OHKO when `hits == 1`, else `koBandOf(VerdictKind.CHANCE, hits)` (the outlined chance badge takes this band as its border; `koBandOf` itself is unchanged). Update the comment above `LightKo` to the new rule.
- `Type.kt`: `numberHero = mono(600, 28, 32).copy(letterSpacing = (-0.03).em)`, new `numberMid = mono(600, 20, 24).copy(letterSpacing = (-0.03).em)`, `textBody = bodyFace(400, 16, 24)`, `textHeading = bodyFace(600, 18, 24)`.
- `Tokens.kt`: rename `Motion.countUpMs` to `glideMs = 200` (design: number, bar and roll band glide in 200 ms) and update its one user in `feature/calc/CalcResultCard.kt`.
- `PokiMotion.kt`: add `tabFadeMs = 150`, `sheetInMs = 250`, `sheetOutMs = 200`; delete the unused `countUpTickMs`, `countUpTotalMs`, `badgeStamp*`, `sheetSteps`, `sheetStepDp`, `sheetMs` (grep first: each has no user outside `PokiMotion.kt` today).
- `MascotTimeline.kt`: `MASCOT_LOOPS = 2` ("a 2 to 4 frame reaction plays twice, then idle").

- [ ] **Step 4: Run the four classes again, expect PASS; then the whole suite**

Run the Step 2 command, then `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`. Expected: all green. `ContrastTest.cardEdgesShow` still passes (dark `outlineVariant` on the page is 2.61:1).

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main/java/app/pokihelp/core/designsystem app/src/main/java/app/pokihelp/feature/calc/CalcResultCard.kt app/src/test/java/app/pokihelp/core/designsystem
git commit -m "Design system: Wardeko tokens, KO and multiplier scales, number styles, motion"
```

---

### Task 2: The new icons through `AppIcon(meaning, size)`, plus our Regulation icon

**Files:**
- Create: `ds/art/WardekoIcons.kt` (29 grids, 3 palettes), `ds/components/AppIcon.kt`, `test/core/designsystem/art/WardekoIconsTest.kt`
- Modify: `ds/art/AppIcons.kt`, `ds/art/PixelIcons.kt` (`isColoured`), `ds/art/VoxelIcons.kt` (delete the 26 non-nav icon vals, their prisms, `all` and `prisms`; keep the 5 nav vals and their `*Prisms` for Task 5, and every colour ramp), `ds/Tokens.kt` (`Dense.voxel` → `AppIconSize`), `ds/components/PixelTopAppBar.kt`, `SectionHeader.kt`, `SectionCard.kt`; delete `ds/components/VoxelIcon.kt`
- Modify call sites: every `AppIcons[…]` user (`feature/calc/CalcScreen.kt`, `ReverseTab.kt`, `feature/dex/DexScreen.kt`, `feature/home/HomeCards.kt`, `HomeScreen.kt`, `feature/pro/ProHubScreen.kt`, `feature/promode/ProSwitchBar.kt`, `feature/ranked/MatchLogScreen.kt`, `feature/search/GlobalSearch.kt`, `feature/settings/SettingsScreen.kt`, `feature/teams/TeamDataUi.kt`, `TeamsScreen.kt`, `history/HistoryScreen.kt`, `page/TeamMenu.kt`, `ui/PokiHelpAppUi.kt`), every `VoxelIcon(…)` user and the direct `VoxelIcons.x` uses (`SectionHeader.kt`, `DexScreen.kt:219`, `page/SummaryTab.kt:99`, `feature/regulation/RegulationScreen.kt:35`)
- Regenerate: `app/src/main/res/drawable/ic_shortcut_calc_foreground.xml`, `ic_shortcut_teams_foreground.xml`
- Test: `test/core/designsystem/art/AppIconsTest.kt`, `VoxelArtTest.kt`, `HdTwinsTest.kt`, `FieldIconsTest.kt`, `ShortcutIconTest.kt`, `ArtPreviewTest.kt`, `test/core/designsystem/DenseTokensTest.kt`

**Interfaces:**
- Produces:
  - `enum class IconColouring { Light, Dark, Unlit }` (`Dark` = ICON-GRIDS' "on dark pages, and lit in the bottom bar").
  - `object WardekoIcons { val grids: Map<String, List<String>>; fun palette(c: IconColouring): Map<Char, Color>; fun vector(grid: String, c: IconColouring): ImageVector; fun nav(m: IconMeaning, lit: Boolean): ImageVector; val all: List<ImageVector> }` — vectors are lazy, cached, named `"icon-<grid>-<light|dark|unlit>"`.
  - `fun gridFor(m: IconMeaning): String?` (null for `Add`, `Update`, `Restore`, which stay `PixelIcons.plus/refresh/restore`).
  - `object AppIcons { fun get(m: IconMeaning, dark: Boolean): ImageVector }` (the theme-blind `AppIcons[m]` and `AppIcons.all` go).
  - `object AppIconSize { val header = 32.dp; val menu = 28.dp; val tile = 24.dp; val button = 20.dp }` (c-tools "Sizes").
  - `@Composable fun AppIcon(meaning: IconMeaning, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = AppIconSize.header)` — draws `AppIcons.get(meaning, dark)` with `PixelImage` (whole-pixel scale, F5); `dark` = `LocalPokiExtendedColors.current == PokiDarkExtended`. `Add/Update/Restore` draw with `PixelIcon` in `LocalContentColor`.
  - `val ProTool.meaning: IconMeaning` (replaces `ProTool.icon`); `internal fun titleIconFor(route: String?): IconMeaning?`; `PixelTopAppBar(titleIcon: IconMeaning? = null, …)`; `SectionHeader(icon: IconMeaning? = null, …)` and `SectionCard(icon: IconMeaning? = null, …)` drawn at `AppIconSize.tile`.

Palettes (ICON-GRIDS.md):

| Key | Light | Dark (and lit) | Unlit |
|---|---|---|---|
| `o` outline | `#2A1F35` | `#A6ABDC` | `#9A9FD0` |
| `n` hood navy | `#3A4C88` | `#465AA2` | `#3A4C88` |
| `d` dark navy | `#24305C` | `#2C3A70` | `#24305C` |
| `g` lantern gold | `#FFC83D` | `#FFC83D` | `#24305C` |
| `y` light gold | `#FFE38A` | `#FFE38A` | `#2F3E74` |
| `c` cream | `#FFF4D8` | `#FFF4D8` | `#8A8FC4` |
| `k` ink | `#2A1F35` | `#2A1F35` | `#24305C` |
| `p` cheek pink | `#FF86B0` | `#FF86B0` | (not used: map it to `#24305C` so every palette has all 8 keys) |

Meanings to grids (transcribe each 16×16 grid from `icons/ICON-GRIDS.md` character for character into `WardekoIcons.grids`, keyed by its heading name):

| IconMeaning | grid | IconMeaning | grid |
|---|---|---|---|
| Home | `nav-home` | Tracker | `tool-battle-tracker` |
| Dex | `nav-dex` | Replay | `tool-replay-review` |
| Calc | `nav-calc` | Optimizer | `tool-spread-optimizer` |
| Teams | `nav-teams` | VsMeta | `tool-vs-the-meta` |
| Meta | `nav-meta` | KoOdds | `tool-ko-odds` |
| Settings | `tool-settings` | TeamSheet | `tool-team-sheet` |
| Regulation | `tool-regulation` (ours, below) | MatchLog | `tool-match-log` |
| AllTools | `tool-all-tools` | MatchStats | `tool-match-stats` |
| StatTiers | `tool-stat-tiers` | Seasons | `tool-season-goals` |
| TypeChart | `tool-type-chart` | Train | `tool-train` |
| Counters | `tool-counters` | Appearance | `tool-appearance` |
| BestSix | `tool-best-6` | GameData | `tool-data` |
| Collection | `tool-my-pokemon` | App | `tool-about` |
| Matchup | `tool-find-by-matchup` | Backup | `tool-alerts-backup` |
| | | Credits | `tool-credits` |

**Regulation (Q9, changed by the owner: we draw it).** A rule scroll: navy rods with gold end caps above and below, a cream sheet with dark rule lines, and a square gold seal. Not a calendar (that is another meaning), not a book (Dex, Match log), not round (no Poké Ball look). Same grid, keys and 1-px outline weight as the design grids:
```
.oooooooooooooo.
ogonnnnnnnnnnogo
ogoddddddddddogo
.oooooooooooooo.
..occcccccccco..
..ocddddddddco..
..occcccccccco..
..ocddddddccco..
..ocdddcoooooo..
..occcccoggggo..
..ocdddcogyygo..
..occcccogyygo..
..ocdddcoggggo..
.oooooooooooooo.
ogoddddddddddogo
.oooooooooooooo.
```

- [ ] **Step 1: Write `WardekoIconsTest` (failing)**

```kotlin
@Test fun everyGridIs16By16WithOnlyDesignKeys() = WardekoIcons.grids.forEach { (n, rows) ->
    assertEquals(n, 16, rows.size); rows.forEach { assertEquals(n, 16, it.length) }
    assertTrue(n, rows.joinToString("").all { it in ".ondgyckp" }) }
@Test fun twentyEightDesignGridsPlusRegulation() { assertEquals(29, WardekoIcons.grids.size); assertTrue("tool-regulation" in WardekoIcons.grids) }
@Test fun regulationUsesTheDesignPaletteAndOutline() { val r = WardekoIcons.grids.getValue("tool-regulation")
    assertEquals(setOf('o', 'n', 'd', 'g', 'y', 'c'), r.joinToString("").toSet() - '.')
    // 1-px outline: every opaque pixel on the grid edge or next to transparency is 'o'
    for (y in 0..15) for (x in 0..15) { val ch = r[y][x]; if (ch == '.') continue
        val edge = listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (a, b) -> a !in 0..15 || b !in 0..15 || r[b][a] == '.' }
        if (edge) assertEquals("($x,$y)", 'o', ch) } }
@Test fun everyPaletteHasAllEightKeys() = IconColouring.entries.forEach { assertEquals(setOf('o','n','d','g','y','c','k','p'), WardekoIcons.palette(it).keys) }
@Test fun paletteValuesMatchIconGrids() { assertEquals(Color(0xFF2A1F35), WardekoIcons.palette(IconColouring.Light).getValue('o'))
    assertEquals(Color(0xFFA6ABDC), WardekoIcons.palette(IconColouring.Dark).getValue('o')); assertEquals(Color(0xFF9A9FD0), WardekoIcons.palette(IconColouring.Unlit).getValue('o'))
    assertEquals(Color(0xFF24305C), WardekoIcons.palette(IconColouring.Unlit).getValue('g')) }
@Test fun everyGridIsDistinct() = assertEquals(29, WardekoIcons.grids.values.toSet().size)
@Test fun navIconsHaveThreeColouringsAndToolsTwo() { /* nav(m, lit) differs from nav(m, !lit); vector names end -light/-dark/-unlit */ }
```
Also add `designGridsKeepTheOneOutline`: the same outline check over every grid except `nav-meta` and `tool-settings` (measured: the design draws those two with a few open edge pixels, `nav-meta` at (13,4), (8,7), (3,11) and `tool-settings` at (4,12), (11,12); transcribe them as drawn, do not "fix" them).

- [ ] **Step 2: Change the pinned icon tests**

- `AppIconsTest`: `everyMeaningHasAnIcon` → every `IconMeaning` resolves with `AppIcons.get(m, false)` and `get(m, true)`; `oneIconPerMeaning` checks the light map; `everyToolHasItsOwnIcon` uses `ProTool.meaning`; `voxelsKeepTheirColoursAsGlyphs` → `newIconsKeepTheirColoursAsGlyphs`: `WardekoIcons.all.forEach { assertTrue(PixelIcons.isColoured(it)) }`; `toolsDontBorrowTabIcons`: `assertEquals(IconMeaning.Calc, ProTool.CALC.meaning)` and no other tool's meaning is a tab meaning; `everyToolIsAVoxel` → `everyToolHasADrawnGrid`: `gridFor(t.meaning) != null`; `lookupReadsTheRegistry` → `lightAndDarkAreTheirOwnArt`: for every meaning with a grid, `get(m,false) !== get(m,true)` and the names end `-light` / `-dark`; `toolScreensShowTheirOwnIcon`: `assertEquals(route, tool.meaning, titleIconFor(route))` and the meaning list for the rest; `detailScreensHaveNoTitleIcon` unchanged.
- `VoxelArtTest.everyVoxelIconIs24ColourfulAndDistinct`: delete with the 26 voxel icons (`navIconsAre24AndColourful` stays until Task 5; the engine tests `cubeShowsThreeFacesAndAnOutline`, `topFaceSitsAboveTheSideFaces`, `outlineSurroundsTheSilhouette` stay: `VoxelArt` still draws `OwnSprites`, `StatusArt`, `StatusIcons`).
- `HdTwinsTest.artWithoutATwinIsKept`: use `WardekoIcons.nav(IconMeaning.Home, lit = false)` and `AppIcons.get(IconMeaning.Calc, false)` in place of `VoxelIcons.home` / `calc`.
- `FieldIconsTest.previewSheet`: draw `WardekoIcons.vector("nav-home", Light)`, `nav-calc`, `nav-meta` in place of the voxel ones.
- `ShortcutIconTest`: icons become `Icon("ic_shortcut_calc_foreground", WardekoIcons.vector("nav-calc", IconColouring.Light), 3)` and the same for `nav-teams` (16 px × 3 dp = 48 dp, Q11); the search icon is unchanged.
- `ArtPreviewTest`: `registrySheets` draws every meaning in light and dark, plus the 5 nav icons lit and unlit, so the preview PNGs show the new set.
- `DenseTokensTest.voxelIconsStayAboveGlyphSize` → `appIconSizesAreTheDesignSteps`: `assertEquals(listOf(32.dp, 28.dp, 24.dp, 20.dp), listOf(AppIconSize.header, AppIconSize.menu, AppIconSize.tile, AppIconSize.button))` and `AppIconSize.button > Dense.glyph`.

- [ ] **Step 3: Run, expect compile failures and FAIL**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.*" --tests "app.pokihelp.core.designsystem.DenseTokensTest" --console=plain`

- [ ] **Step 4: Build the icons and move every call site**

- `WardekoIcons.vector` = `PixelArt.grid(name, rows, palette(c))`.
- `PixelIcons.isColoured`: `WardekoIcons.all` in place of `VoxelIcons.all`.
- Call sites: `VoxelIcon(AppIcons[m], cd, size = s)` → `AppIcon(m, cd, size = s)`; titles and headers use `AppIconSize.header` (32), menu rows `menu` (28), Home tiles and section titles `tile` (24), buttons `button` (20). `ProSwitchBar` uses `AppIcon(meaningOf(route), …)`. `RegulationScreen.kt:35`, the BattleSetup row in `PokiHelpAppUi.kt` and `GlobalSearch` use `IconMeaning.Regulation`.
- The Home header gear in `MainTopBar` becomes `PixelIcon(PixelIcons.settings, …)` (the existing one-colour sliders glyph, Q12) at `Dense.glyphButton`; Task 6 restyles the header itself.
- `Tab` in `PokiHelpAppUi.kt` keeps passing the 5 voxel nav icons to `PixelNavItem`, now as `VoxelIcons.home` … `VoxelIcons.meta` directly since `AppIcons[…]` is gone (Task 5 replaces the bar and deletes them). Other one-colour glyphs in buttons (`PixelIcons.dex`, `calc`, `teams`, `meta`) stay (Q10).
- Regenerate the shortcuts: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.ShortcutIconTest" -PregenIcons --console=plain`, then rerun without `-PregenIcons`: `checkedInIconsMatchTheGenerator` and `foregroundsStayInsideTheSafeCircle` pass (corner pixels ≤ 31.9 dp from centre, limit 33).

- [ ] **Step 5: Run the Step 3 command, expect PASS; then the whole suite and `assembleDebug`**

`ProHubTest` must pass unchanged.

- [ ] **Step 6: Commit**

```powershell
git add -A -- app/src/main app/src/test
git commit -m "Icons: the 16-px Wardeko set and our Regulation scroll through AppIcon"
```

---

### Task 3: The source line: credit as the link, then "Doubles · updated <date>"

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/data/meta/SourceAttribution.kt`, `ds/components/DataSourceLine.kt`, `ds/art/PixelIcons.kt` (new `externalLink` glyph), `feature/pro/ProUi.kt` (`SourceLine`), `feature/meta/BestUsageUi.kt` (`BestSourceLine`), `feature/meta/MetaLogic.kt` (`liveHeaderText`), `feature/meta/MetaUi.kt` (`LiveSourceHeader` credit block), `feature/meta/MetaScreen.kt` (its caller), `ui/PokiHelpAppUi.kt` (provide `LocalFormatName`)
- Create: `LocalFormatName` in `ds/components/DataSourceLine.kt`
- Test: `test/core/data/meta/SourceAttributionTest.kt`, `test/feature/meta/LiveUsageScreensTest.kt`, `test/core/designsystem/components/SharedPiecesTest.kt`

**Interfaces:**
- Produces:
  - `data class LiveSourceLines(val credit: String, val detail: String)` and `fun liveSourceLines(source: String, format: String?): LiveSourceLines?` in `SourceAttribution.kt`: non-null only when `source` starts with `"$BATTLE_DATA_CREDIT · updated "`; `credit` = `BATTLE_DATA_CREDIT`; `detail` = `"$format · updated $date"`, or `"updated $date"` when `format` is null (Q16: no regulation).
  - `val LocalFormatName = staticCompositionLocalOf<String?> { null }` ("Doubles" or "Singles"), provided in `PokiHelpAppUi` from `FORMAT_TOGGLE[format.ordinal].second`.
  - `DataSourceLine(…, format: String? = LocalFormatName.current)`; `SourceLine(…, format: String? = LocalFormatName.current)`; `BestSourceLine` passes `"Doubles"`/`"Singles"` when `BestUsage` knows its format, else leaves the default.
  - `fun liveHeaderLines(updated: String, doubles: Boolean): LiveSourceLines` (replaces `liveHeaderText`).
  - `internal fun sourceTextIsBody(warn: Boolean, open: Boolean, live: Boolean = false): Boolean` — live lines are always captions.
- Keeps unchanged: `sourceLabel(live, updated)` (TalkBack and the data models; `LiveEverywhereTest` pins it), `BATTLE_DATA_*` constants.

Look (c-data, wardeko.css `.src`): row min 48 dp, 6 dp vertical padding, glyph 16 dp + 8 dp gap, both lines `caption` (12/16, 500) in `onSurfaceVariant`. Live: `PixelIcons.externalLink` glyph; line 1 the credit, underlined (1 dp, 2 dp offset is Compose's default); line 2 the detail. The whole block is one link to `BATTLE_DATA_SITE`; TalkBack hears "Battle data provided by Pokémon Champions Battle Data, Doubles · updated 22 Dec 2026", action label `BATTLE_DATA_LINK_LABEL`. The separate "Source" link goes for live lines only. Smogon and Limitless lines keep today's info glyph, one line, and their expand and "Source" behaviour. Sample keeps the Sample tag (Q17).

`externalLink` glyph (one colour, `b(…)` style like `search`, add to `PixelIcons.all`):
```
......######
..........##
#####....#.#
#.......#..#
#......#...#
#.....#....#
#....#......
#........#..
#........#..
#........#..
#........#..
##########..
```

- [ ] **Step 1: Change the pinned tests**

`SourceAttributionTest.liveDataNamesItsSource`: keep every assertion, add
```kotlin
val lines = liveSourceLines(sourceLabel(live = true, updated = "22 Dec 2026"), "Doubles")!!
assertEquals("Battle data provided by Pokémon Champions Battle Data", lines.credit)
assertEquals("Doubles · updated 22 Dec 2026", lines.detail)
assertNull(liveSourceLines(sourceLabel(live = false, updated = "Nov 2026"), "Doubles"))
```
New `liveSecondLineNamesTheFormatOrOnlyTheDate`: `"Singles · updated 22 Dec 2026"` for `"Singles"`, `"updated 22 Dec 2026"` for `null`, and no detail ever contains `"Reg"`.

`LiveUsageScreensTest.liveHeaderShowsTheVerbatimCredit`:
```kotlin
assertEquals(LiveSourceLines("Battle data provided by Pokémon Champions Battle Data", "Doubles · updated 22 Dec 2026"), liveHeaderLines("2026-12-22", doubles = true))
assertEquals("Singles · updated 22 Dec 2026", liveHeaderLines("2026-12-22", doubles = false).detail)
assertFalse("liveSourceShorts" in src("feature/meta/MetaLogic.kt") || "liveSourceShorts" in src("feature/meta/MetaScreen.kt"))
```
`liveCreditFitsTwoLinesOnASmallPhone` → `liveCreditAndDateFitASmallPhone`: room is now 328 − 24 (glyph + gap) = 304 dp at 360 dp and 355 dp at 411 dp; `lines(credit, 304f, 1.3f) <= 2`, `lines(credit, 304f, 1f) <= 2`, `lines(detail, 304f, 1.3f) == 1`, `lines(credit, 355f, 1.3f) <= 2`.

`SharedPiecesTest.onlyTheClosedPlainSourceIsACaption`: keep the three lines, add `assertFalse(sourceTextIsBody(warn = false, open = true, live = true))`.

`LiveEverywhereTest` stays unchanged.

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.data.meta.SourceAttributionTest" --tests "app.pokihelp.feature.meta.LiveUsageScreensTest" --tests "app.pokihelp.core.designsystem.components.SharedPiecesTest" --console=plain`

- [ ] **Step 3: Implement**

`DataSourceLine` draws the live form when `liveSourceLines(source, format)` is non-null (so `DetailLogic`, `HomeLogic`, `FoesControl` and `bestSourceText` producers switch without logic changes); `LiveSourceHeader` draws its credit with the same private composable from `liveHeaderLines(updated, doubles)` and keeps its "About this data" toggle (phase 7, Q95). Where a screen renders its live source with plain `Text` instead of `DataSourceLine`, leave it for that screen's phase and list it in the commit body.

- [ ] **Step 4: Run the Step 2 command, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main app/src/test
git commit -m "Source line: the credit is the link, the second line names format and date"
```

---

### Task 4: One slab edge inside the box, quiet disabled tiles, c8 cards

**Files:**
- Modify: `ds/Color.kt` (slab tokens only), `ds/Slab.kt`, `ds/PixelModifiers.kt`, `ds/components/PixelSurface.kt`, `ds/components/CardStyle.kt`, `ds/components/SectionCard.kt` (40 dp header), `ds/PixelPreview.kt`, `ds/PokiMotion.kt` (press constants)
- Modify callers of removed parameters or tokens (compiler-guided): `SlabDepth.Low/High` in `CardStyle.kt`, `SpriteSlot.kt`, `TypeChip.kt`, `feature/typechart/MultiplierBadge.kt`; `slabFill` in `TeamCard.kt`, `WeaknessGroup.kt`, `feature/home/HomeCards.kt`, `TypeTiles.kt`; `glow =`, `edge =`, `bevel =`, `shadowColor =`, `shadowOffset =` in the 28 files that pass them (all of `ds/components` that do, plus `feature/dex/SearchUi.kt`, `home/HomeCards.kt`, `promode/ProSwitchBar.kt`, `teams/brainui/EditorBrainParts.kt`, `teams/history/HistoryScreen.kt`, `teams/StatusTag.kt`, `teams/TeamDataUi.kt`, `teams/TeamSheets.kt`, `tracker/TrackerMatchups.kt`, `TrackerMons.kt`, `TrackerScreen.kt`, `typechart/MultiplierBadge.kt`, `TypeChartScreen.kt`, `mascot/MascotSpot.kt`)
- Test: `test/core/designsystem/SlabTest.kt`, `components/SlabDepthMappingTest.kt`, `components/CardStyleTest.kt`, `ContrastTest.kt`, `NightGlowTest.kt`

**Interfaces:**
- Consumes: Task 1 tokens.
- Produces:
  - `enum class SlabDepth { None, Raised }`; `fun depthForShadow(shadow: Dp): SlabDepth` = `Raised` when `shadow > 0` (so the 22 `PixelSurface(shadow = 2.dp)` callers need no edit).
  - `@Immutable data class SlabRamp(val hi: Color, val step: Color, val outline: Color)`; `fun derivedSlabRamp(fill: Color, outline: Color, hi: Color): SlabRamp` (`step = lerp(fill, outline, 0.30f)`).
  - `enum class SlabRole { Highlight, Face, Line, Step }`; `data class SlabBand(val top: Float, val bottom: Float, val role: SlabRole)` (dp from the box top); `fun slabBands(heightDp: Float, pressed: Boolean): List<SlabBand>`; `object Slab { val edge = 3.dp }`.
  - `fun Modifier.pixelSurface(shape, fill, borderColor, pressed: Boolean = false, enabled: Boolean = true, depth: SlabDepth = SlabDepth.None, ramp: SlabRamp? = null)` and the `@Composable` overload `pixelSurface(shape, fill = surface, pressed = false, enabled = true, depth = None)`; `@Composable fun rememberPixelPressed(interaction: InteractionSource): Boolean` (no press animation: the band swaps at once).
  - `data class SurfaceLook(val fill: Color, val border: Color, val content: Color)`; `internal fun disabledLook(c: ColorScheme): SurfaceLook` = `surfaceContainerHigh` / `outlineVariant` / `onSurfaceVariant` (wardeko.css `.off`).
  - `PixelSurface(…)` without `shadowColor`, `bevel`, `edge`, `glow`; when `!enabled` it draws `disabledLook` (no slab, no alpha).
  - `data class CardLook(val depth: SlabDepth, val bandWidth: Dp)`; `PixelCard(…, chevron: Boolean = false, …)`: c8; Flat `outlineVariant` edge; Tappable raised with `outline` edge, trailing `PixelIcons.chevronRight` when `chevron`; Hero flat `surfaceContainer` fill, `outline` edge, 5 dp band, content starts 18 dp in.
  - `@Composable fun CardHeader(title: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {})`: min height 40 dp, eyebrow left, actions right; `SectionCard` uses it.

Tokens (TOKENS.md): light `slabHi #FFFFFF`, `slabStep #D9C9A6`, `accentHi #FFE38A`, `accentStep #C99418`; dark `slabHi #363C78` → `#3D4482`, `slabStep #3A4078`, `accentHi #FFE38A`, `accentStep #C99418`. Remove `slabStep1`, `slabStep2`, `accentStep1`, `accentStep2`, `slabFill` (its users take `raisedFill`; dark `#262A58` was not `raisedFill #282D58`, DS3), `cardEdge`, `selectedGlow` (Q6). `bevelHi/bevelLo/shadow/cardShadow` stay as tokens (derived ramps and the snackbar still read them).

The slab (wardeko.css `.slab`): inside a 1 dp `outline` border, from the top: 1 dp `hi`, the face, 1 dp `outline` line, 3 dp `step`. Content gets 3 dp bottom padding. Pressed (`.press`): the step turns the outline colour and the content gets 3 dp more top padding. Nothing is drawn outside the box.

- [ ] **Step 1: Rewrite the pinned slab tests**

`SlabTest`: replace `highAtRestHasFourLayersBackToFront`, `lowAtRestHasThreeLayers`, `fullyPressedKeepsOnlyTheLinesUnderTheSurface`, `halfPressedKeepsOnlyLayersStillBelowTheSurface`, `everySlabLineIsOneDp`, `noneHasNoLayersAndNoTravel`, `travelMatchesSpec` with:
```kotlin
@Test fun restingSlabIsHighlightFaceLineStep() = assertEquals(listOf(
    SlabBand(1f, 2f, SlabRole.Highlight), SlabBand(2f, 43f, SlabRole.Face), SlabBand(43f, 44f, SlabRole.Line), SlabBand(44f, 47f, SlabRole.Step)),
    slabBands(48f, pressed = false))
@Test fun pressedStepTakesTheLineColour() = assertEquals(listOf(
    SlabBand(1f, 2f, SlabRole.Highlight), SlabBand(2f, 43f, SlabRole.Face), SlabBand(43f, 47f, SlabRole.Line)), slabBands(48f, pressed = true))
@Test fun theEdgeIsThreeDpAndInsideTheBox() { assertEquals(3.dp, Slab.edge); assertTrue(slabBands(40f, false).all { it.top >= 1f && it.bottom <= 39f }) }
```
`slabTokensMatchSpec`: the token values above, one `slabStep` and one `accentStep` per theme. `cardFillMapsToSpecCardRampInLightAndDark` → `raisedFillMapsToTheSlabRamp`: `SlabRamp(p.slabHi, p.slabStep, c.outline) == slabRampFor(p.raisedFill, p, c)`. `goldMapsToAccentRamp`: `SlabRamp(p.accentHi, p.accentStep, c.outline)`. `derivedRampDarkensTowardsOutline`: `r.step.red < 1f`. `otherColoursGetTheDerivedRamp` unchanged. Add `disabledIsAQuietTile`: `disabledLook(PokiLightColors) == SurfaceLook(Color(0xFFE8DCC2), Color(0xFFC4B48E), Color(0xFF5A4C62))` and the dark one `#282D58 / #4A5190 / #CACDEB`.

`SlabDepthMappingTest.shadowOffsetsMapToDepthLevels`: `0.dp → None`, `1.dp`, `2.dp`, `4.dp → Raised`.

`CardStyleTest.onlyTappableCardsAreRaised`: `CardLook(SlabDepth.None, 0.dp)`, `CardLook(SlabDepth.Raised, 0.dp)`; `heroHasABand`: `CardLook(SlabDepth.None, 5.dp)`. `bandIsInsetByTheBorderAndMirrors` unchanged.

`ContrastTest.slabSideStaysOffThePage`: for both themes `contrast(slabStep, background) >= 1.4` (1.51 light, 1.98 dark) and `contrast(slabStep, raisedFill) >= 1.3` (1.61, 1.36).

`NightGlowTest.edgeAndGlowAreNightOnly` → `noNightEdgeOrGlow`: `"cardEdge"` and `"selectedGlow"` appear in neither `ds/Color.kt` nor `ds/components/PixelSurface.kt` (source check, the same `File("src/main/java/…")` pattern as `SelectionCueTest`).

- [ ] **Step 2: Run, expect compile failures and FAIL**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.SlabTest" --tests "app.pokihelp.core.designsystem.components.SlabDepthMappingTest" --tests "app.pokihelp.core.designsystem.components.CardStyleTest" --tests "app.pokihelp.core.designsystem.ContrastTest" --tests "app.pokihelp.core.designsystem.NightGlowTest" --console=plain`

- [ ] **Step 3: Implement the slab and surfaces**

In `PixelModifiers.kt` delete `drawShadow`, `drawSlab` (layers), `drawTopHighlight` (3 dp), `drawTopEdge`, `drawBevel`, `hardShadow`, `pixelBevel`, the press translation and the 45% alpha; draw fill, the `slabBands` rects clipped to the shape inset by the border, then `drawBorder`. Update `PixelPreview.kt`'s two hard-shadow/bevel samples to show flat, slab and pressed. Delete `PokiMotion.pressInMs/pressSteps/releaseMs` once unused. Fix the callers the compiler lists.

- [ ] **Step 4: Run the Step 2 command, expect PASS; then the whole suite and `assembleDebug`**

`ControlStatesTest` must stay green unchanged.

- [ ] **Step 5: Commit**

```powershell
git add -A -- app/src/main app/src/test
git commit -m "Design system: one 3 dp slab edge inside the box, quiet disabled tiles, c8 cards"
```

---

### Task 5: Bottom bar and side rail with lit and unlit icons; tab backdrops removed

**Files:**
- Modify: `ds/components/PixelNavigationBar.kt`, `ui/PokiHelpAppUi.kt` (`Tab`, `tabs`, `navItems`, `backdropFor`, `sceneBackdrop` use, previews), `ds/Color.kt` (drop `navBorder`, `PokiNavAccents`), `ds/PokiMotion.kt` (drop `navHop*`, `navLiftDp`), `ds/art/VoxelIcons.kt` (drop the 5 nav vals), `ds/art/SpriteSlotArt.kt` (drop `pedestal`/`PedestalSize` if no user is left)
- Delete: `ds/Scenery.kt`, `test/core/designsystem/SceneryTest.kt`, `test/ui/BackdropRoutesTest.kt`
- Test: `test/core/designsystem/components/NavIconScaleTest.kt`, `test/core/designsystem/NavColorsTest.kt`, `test/core/designsystem/art/VoxelArtTest.kt`, `test/core/designsystem/SceneryPreviewTest.kt`

**Interfaces:**
- Consumes: `WardekoIcons.nav(m, lit)` (Task 2).
- Produces: `class PixelNavItem(val label: String, val meaning: IconMeaning)`; `NavKey(item, on, onClick, modifier, labelStyle)` (no `iconScale`); `internal fun navKeyHeightDp(labelLineDp: Float): Float`; `internal fun railTrimEdge(rtl: Boolean): HorizontalEdge` (`enum class HorizontalEdge { Left, Right }`); `private class Tab(val route: String, val label: String, val meaning: IconMeaning, val title: String)`.

Bar (wardeko.css `.nav`, c-nav, c-ctrl): 64 dp plus the gesture inset. From the top: `navTrim #FFC83D` 2 dp, `navTrimDark` 1 dp (light `#7A3E00`, dark `#6B4A00`), `navTop` to 32 dp (light `#3A2414`, dark `#2E2560`), then `navBottom` (light `#2A190C`, dark `#231C4C`) through the inset. Content starts 5 dp from the top. Each key is bottom-aligned: icon 32 dp (16-px art via `PixelImage`, never smaller at large text), 3 dp gap, a 30×4 dp bar with 1 dp stepped corners (`PixelCornerShape(1.dp, 1)`) pulled up 3 dp, 3 dp gap, the label. Lit: `nav(m, lit = true)` (dark-or-lit palette), bar `primaryContainer #FFC83D`, label `navLabelActive #FFE38A`. Unlit: `nav(m, lit = false)`, bar `navPedestal` (light `#140C06`, dark `#1A1440`, as the css draws it), label `navLabel` (light `#C9A878`, dark `#B9B0E8`). No pedestal, hop or alpha. Labels keep `NAV_LABEL_STEPS` and the 1.15× chrome cap.

Rail (Q7): the same `NavKey`; fill `navBottom`; trim on the edge touching the content: 2 dp `navTrim` outermost, then 1 dp `navTrimDark`; min width 80 dp; mirrored in RTL.

- [ ] **Step 1: Rewrite the pinned nav tests**

`NavIconScaleTest`: replace `everyKeyFitsTheBarContentAtWholeScales`, `keyHeightMatchesTheArt`, `overflowingKeyFloorsAtOne` with
```kotlin
@Test fun keyIsIconGapBarGapLabel() = assertEquals(32f + 3f + 1f + 3f + 16f, navKeyHeightDp(16f), 0f)
@Test fun everyKeyFitsTheBarAtTheLabelCap() = assertTrue(navKeyHeightDp(16f * ChromeMaxFontScale) <= 64f - 5f)
@Test fun railTrimSitsOnTheContentEdge() { assertEquals(HorizontalEdge.Right, railTrimEdge(rtl = false)); assertEquals(HorizontalEdge.Left, railTrimEdge(rtl = true)) }
```
`NavColorsTest.navTokensMatchSpec`: drop the `navBorder` line, keep the rest. `tabAccentsMatchSpec`: delete with `PokiNavAccents` (README: "The five separate tab accent colours are gone"). Add `litBarIsGoldAndUnlitIsQuiet`: `primaryContainer == Color(0xFFFFC83D)` and `contrast(navPedestal, navBottom) < 1.5` in both themes. `navLabelsPassAaOnBothHalvesOfTheBar` unchanged.
`VoxelArtTest.navIconsAre24AndColourful`: delete with the voxel nav icons.
`BackdropRoutesTest` (`eachTabHasItsScene`, `subScreensAndDetailStayPlain`), the 14 `SceneryTest` tests and `SceneryPreviewTest.backdropSheets`: delete with `Scenery.kt` (Q18). `SceneryPreviewTest.heroBandSheets` stays.

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.NavIconScaleTest" --tests "app.pokihelp.core.designsystem.NavColorsTest" --tests "app.pokihelp.core.designsystem.components.NavColumnWidthsTest" --console=plain`

- [ ] **Step 3: Implement the bar, the rail and the backdrop removal** (`NavColumnWidthsTest` stays unchanged).

- [ ] **Step 4: Run the Step 2 command and `app.pokihelp.core.designsystem.art.*`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -A -- app/src/main app/src/test
git commit -m "Shell: lit and unlit nav icons with the gold bar, same keys on the rail, no backdrops"
```

---

### Task 6: Top bar: 56 dp, unboxed actions, Home gets search, Teams gets More

**Files:**
- Modify: `ui/PokiHelpAppUi.kt` (`TopBarGeometry`, `barActions`, `topBarSpecs`, `MainTopBar`, `SubTopBar`), `ds/components/PixelTopAppBar.kt`, `ds/components/PixelButton.kt` (`PixelIconButton(boxed)` only), `ds/components/HelpButton.kt` (top bar More holder), `ds/art/PixelIcons.kt` (`more` moves here), `feature/teams/share/ShareIcons.kt` (`more` delegates), `feature/teams/TeamsScreen.kt` (its More goes to the header)
- Test: `test/ui/TopBarFitTest.kt`

**Interfaces:**
- Consumes: `AppIcon`, `AppIconSize.header` (Task 2).
- Produces:
  - `internal enum class BarTab { Home, Dex, Calc, Teams, Meta }`; `internal fun barActions(tab: BarTab, help: Boolean = true): List<String>` = Home `["search", "settings"]`; Teams `["search", "more"]`; Dex, Calc, Meta `listOfNotNull("help".takeIf { help }, "search")`.
  - `data class MoreAction(val spoken: String, val onOpen: () -> Unit)`; `class TopBarMore { var current: MoreAction? }`; `val LocalTopBarMore`; `@Composable fun MoreInTopBar(action: MoreAction)` (same `DisposableEffect` pattern as `HelpInTopBar`).
  - `PixelIconButton(…, boxed: Boolean = true)`: `boxed = false` is the design's "Icon, bar": no tile, 24 dp glyph centred in the 48 dp target.
  - `PixelIcons.more` (the three-dot grid now in `ShareIcons.more`; `ShareIcons.more = PixelIcons.more`).

Header (c-ctrl "App header · 56 dp"): title, format pill, then at most two actions and a More (F6). Every header action is unboxed (`boxed = false`): "?" (`PixelIcons` help as today), search (`PixelIcons.search`), Home's Settings (`PixelIcons.settings`, the sliders glyph, Q12, spoken "Settings"), Teams' More (`PixelIcons.more`, spoken from `MoreAction.spoken`). Home's search does what the other tabs' search does today (focus Home's field); the search page is phase 4. Sub-screens: back, 32 dp `AppIcon`, title, "?". `TopBarGeometry`: `TILE_INSET = 6` and `GLYPH_INSET = 10` become one `BAR_INSET = 12` (24 dp glyph in a 48 dp target).

- [ ] **Step 1: Rewrite the pinned top-bar tests**

```kotlin
@Test fun noBarHasMoreThanTwoActionsPlusMoreAndSettingsIsOnlyOnHome() {
    assertEquals(listOf("search", "settings"), barActions(BarTab.Home))
    assertEquals(listOf("search", "more"), barActions(BarTab.Teams))
    assertEquals(listOf("help", "search"), barActions(BarTab.Calc))
    for (t in BarTab.entries) for (help in listOf(true, false)) { val a = barActions(t, help)
        assertTrue(a.filter { it != "more" }.size <= 2); assertEquals(t == BarTab.Home, "settings" in a) } }
@Test fun theBarListCountsWhatEachTabDraws() { assertEquals(listOf(2, 2, 2, 2, 2), bars(1f).map { it.actions })
    for ((i, spec) in bars(1f).withIndex()) assertEquals(barActions(BarTab.entries[i]).size, spec.actions) }
@Test fun geometryPieces() { assertEquals(48f, TopBarGeometry.pill(10f)); assertEquals(4f + 50 + 4 + 16 + 4, TopBarGeometry.pill(50f))
    assertEquals(4f + 50 + 4, TopBarGeometry.pill(50f, chevron = false)); assertEquals(0f, TopBarGeometry.spacer(16f)) } // 16 - 12 - M3's 4
```
`noTabOverflowsAtAnyWidthOrFontScale`: same loops (320..700 dp, scales 1, 1.15, 1.3, 2), with `barActions(BarTab.entries[i]).size`. The other `TopBarFitTest` tests stay unchanged.

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.ui.TopBarFitTest" --console=plain`

- [ ] **Step 3: Implement** (`TeamsScreen` calls `MoreInTopBar(MoreAction("More: " + menu.joinToString { it.label }) { more = true })` and drops its body More button; the same sheet opens). If `noTabOverflowsAtAnyWidthOrFontScale` fails at 320 dp, the pill drops its regulation then its chevron (existing `pillFor` order); do not drop an action.

- [ ] **Step 4: Run the Step 2 command, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main app/src/test
git commit -m "Shell: 56 dp header with unboxed actions; Home search and Settings, Teams More"
```

---

### Task 7: Controls at the design sizes, compact in Pro

**Files:**
- Modify: `ds/Tokens.kt` (`Dense`), `ds/ProDensity.kt`, `ds/components/PixelButton.kt`, `PixelFilterChip.kt`, `SegmentedControl.kt`, `PixelSwitch.kt`, `PixelSearchBar.kt`, `PixelTabRow.kt`, `ds/PokiMotion.kt` (drop `tabWipe*`)
- Test: `test/core/designsystem/SelectionCueTest.kt`, `components/PixelControlsTest.kt`, `DenseTokensTest.kt`, new `components/ControlSizesTest.kt`

**Interfaces:**
- Consumes: Task 4 surface API.
- Produces: `DenseTokens` gains `buttonTile: Dp` and `segmentTrack: Dp` (appended after `topBar`); `StandardDense` chip 40, icon 48, button 48, segment 48; `ProDense` chip 28, icon 36, button 36, segment 36 (Q4); `Dense.chipTile = 40.dp`, `Dense.iconTile = 48.dp`, `Dense.buttonTile = 48.dp`, `Dense.buttonCompact = 40.dp`, `Dense.segmentTrack = 48.dp`; `enum class PixelButtonSize { Regular, Compact }` and `PixelButton(…, size: PixelButtonSize = Regular)`. Controls read sizes from `LocalDenseTokens.current`, not `Dense`.

Sizes (wardeko.css, c-ctrl; all minimums):
- Button: 48 dp, padding 0 14, gap 8, c4, raised; Compact (`.btn.sm`, card headers) 40 dp, padding 0 10, gap 6; primary gold, secondary `raisedFill`; disabled = quiet tile with the reason caption (already built). Leading utility glyph stays 16 dp (`Dense.glyph`); an `AppIcon` in a button is 20 dp (`AppIconSize.button`).
- Icon button: 48×48, c4, raised, 24 dp glyph (`Dense.glyphButton`); selected gold + `SelectedEdge(c4)`.
- Chip: 40 dp, padding 0 10, gap 6, c4 (was c2), raised; selected gold + `SelectedEdge(PixelShapes.c4)`; no glow. A chip that opens a list ends with `PixelIcons.chevronDown` (`opensList: Boolean = false`).
- Segmented: 48 dp track, c6, 1 dp `outline`, `raisedFill`, 3 dp inner padding (`TRACK_PADDING = 3.dp`); the selected segment is a raised gold c4 slab with `SelectedEdge(PixelShapes.c4)`; the others flat `onSurfaceVariant` text.
- Switch: 44×26, 1 dp `outline`, knob 18 dp inset 3 dp inside the border; off: track `surfaceContainerHigh`, knob `onSurfaceVariant`; on: track `value`, knob `cardFill`; no slab.
- Search bar: min 48 dp, c6, raised, leading 24 dp search glyph, placeholder `onSurfaceVariant`.
- Tab row: same look (4 dp gold block, 1 dp `outlineVariant` rule); the gold moves at once (no wipe). Content fade (150 ms, `PokiMotion.tabFadeMs`) is added by each tabbed screen in its phase.
- Disabled chip, switch, segmented and icon button: the quiet tile (`disabledLook`), never alpha.

- [ ] **Step 1: Change the pinned control tests**

`SelectionCueTest.selectedSegmentHasATwoDpEdge`: Q5 keeps the rule; the drawing changes, so assert `"SelectedEdge(PixelShapes.c4)" in read("core/designsystem/components/SegmentedControl.kt")` and the same in `PixelFilterChip.kt`. `switchKnobStaysSixteenDp` → `switchKnobIsEighteenDp` (26 dp track − 2 × (1 dp outline + 3 dp gap)): assert `"Modifier.size(44.dp, 26.dp)"` and `"val inset = b + round(3.dp.toPx())"` in `PixelSwitch.kt`.
`PixelControlsTest.switchKnobSitsAtEitherEnd`: `assertEquals(4f, switchKnobX(false, 44f, 18f, 4f), 0f)`, `assertEquals(22f, switchKnobX(true, 44f, 18f, 4f), 0f)`; `switchKnobMirrorsInRtl`: `22f` off, `4f` on with `rtl = true`.
New `DenseTokensTest.proKeepsCompactControls`: `assertEquals(listOf(40.dp, 48.dp, 48.dp, 48.dp), with(StandardDense) { listOf(chipTile, iconTile, buttonTile, segmentTrack) })` and `listOf(28.dp, 36.dp, 36.dp, 36.dp)` for `ProDense`. `visibleTilesFitInsideTheTouchTarget` stays unchanged (48 ≤ 48).
New `ControlSizesTest.controlSizesAreMinimums`: in every file of `ds/components`, no `Modifier.height(` or `.size(` takes `chipTile`, `iconTile`, `buttonTile`, `buttonCompact` or `segmentTrack` (regex over the source); they appear only inside `heightIn(min =` or `tileHeight =`.

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.SelectionCueTest" --tests "app.pokihelp.core.designsystem.components.PixelControlsTest" --tests "app.pokihelp.core.designsystem.DenseTokensTest" --tests "app.pokihelp.core.designsystem.components.ControlSizesTest" --console=plain`

- [ ] **Step 3: Implement the controls and density**

- [ ] **Step 4: Run Step 2, then the fit tests that measure shipped sizes: `SegmentedFitTest`, `TabSqueezeTest`, `TopBarFitTest`, `TypeChipLayoutTest`, `RowPlacementTest`, `ControlStatesTest` — all unchanged and green; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -A -- app/src/main app/src/test
git commit -m "Design system: 48 dp buttons and segments, 40 dp chips, 44x26 teal switch; Pro stays compact"
```

---

### Task 8: One teal value bar; sliders on the teal track

**Files:**
- Modify: `ds/components/BlockBar.kt` (becomes the value bar), `StatBar.kt`, `UsageBar.kt`, `PixelProgressBar.kt`, `PixelSlider.kt`, `SpSlider.kt`, `ds/Scales.kt` (drop `statBand`), `feature/meta/MetaUi.kt` (its bar), the `statBand` callers `feature/.../CompareScreen.kt` and `feature/dex/DetailTabs.kt` (drop the colour argument)
- Test: `test/core/designsystem/components/FinalFixFitTest.kt`, `test/core/designsystem/ScalesTest.kt`

**Interfaces:**
- Consumes: `value`, `track` (Task 1).
- Produces: `internal fun valueBarFill(fraction: Float, trackPx: Float): Float` (whole px, any fill above 0 shows at least 1 px, clamped to the track); `fun DrawScope.drawValueBar(fill: Float, gainEnd: Float, value: Color, gain: Color, track: Color, border: Color)` (replaces `drawBlockBar`); `StatBar(base, value, modifier, max)` and `UsageBar(label, percent, modifier)` without a colour parameter.

Look (c-data, wardeko.css): one continuous `value` fill over `track`, 1 dp `outline` border, "no stripes"; the number always beside it (callers already show it). Stat bar 12 dp tall; usage bar 12 dp; progress 12 dp (indeterminate keeps a 3-step chunk walking, `progressChunkStart` unchanged). SP gain beyond `base` uses `success`. Slider: 48 dp control, 12 dp track with 1 dp `outline`, `value` fill over `track`, a 1 dp `cardFill` tick every 7 dp (css: transparent 0–6, tick 6–7), thumb 12×24 `onSurface` with a 1 dp `background` border, focus ring 2 dp as today. `SpSlider` value box: plain boxed number (flat, c4, 1 dp `outline`, `numberDense`, min 36×28).

- [ ] **Step 1: Change the pinned bar tests**

`FinalFixFitTest`: replace `noFillNoBlocks`, `anyFillShowsOneBlock`, `blockShowsWhenHalfCovered`, `fullTrackIsEveryBlock` (they test `wholeBlocks`, which goes) with
```kotlin
@Test fun noFillNoBar() = assertEquals(0f, valueBarFill(0f, 78f), 0f)
@Test fun anyFillShowsAPixel() = assertEquals(1f, valueBarFill(0.001f, 78f), 0f)
@Test fun fillIsWholePixels() = assertEquals(39f, valueBarFill(0.5f, 78f), 0f)
@Test fun fillNeverPassesTheTrack() = assertEquals(78f, valueBarFill(1.4f, 78f), 0f)
```
`ScalesTest.statBandsRise`: delete with `statBand` ("Stat bars use one colour, because length already carries the value", c-data; DS14).
`PixelControlsTest` slider and progress tests stay unchanged.

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.FinalFixFitTest" --tests "app.pokihelp.core.designsystem.components.PixelControlsTest" --tests "app.pokihelp.core.designsystem.ScalesTest" --console=plain`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -A -- app/src/main app/src/test
git commit -m "Design system: one teal value bar, teal slider track with 7 dp ticks"
```

---

### Task 9: Badges, guess tag, shared rows, sheets and menus

**Files:**
- Modify: `ds/components/KoVerdictBadge.kt`, `PixelBottomSheet.kt`, `EmptyState.kt`, `MoveRow.kt`, `PokemonListRow.kt`, `feature/typechart/MultiplierBadge.kt` (flat c2 badge)
- Move: `feature/teams/StatusTag.kt` → `ds/components/StatusBadge.kt` (`StatusTag` → `StatusBadge`, `StatusTone` keeps its name; update the 28 users); `feature/teams/ActionSheet.kt` → `ds/components/ActionSheet.kt` (public; update the 24 users)
- Create: `ds/components/GuessTag.kt`
- Test: create `test/core/designsystem/components/BadgesAndMenusTest.kt`; `KoVerdictFeedbackTest`, `RowPlacementTest` and `TeamPageLogicTest` stay unchanged

**Interfaces:**
- Consumes: Task 4 surfaces, Task 1 `koChanceBand`, `PokiMotion.sheetInMs/sheetOutMs`.
- Produces:
  - `KoVerdictBadge(text, kind, modifier, compact, announceKo, hits)` (same signature): flat c2, min height 28 (compact 24), padding 0 8 (compact 0 6), gap 6 (compact 5), glyph 16 dp. Sure KO (`OHKO`, `GUARANTEED`, `SURVIVES`): scale fill and ink, 1 dp `outline` border. `CHANCE`: `cardFill` fill, 1 dp border and glyph in `koScale[koChanceBand(hits)].band`, text `onSurface` (the text already carries the %, `badgeText`). Glyphs: `PixelIcons.warn` (OHKO), `clock` (2HKO, 3HKO+), `shield` (Safe), tinted. No stamp animation: the badge swaps at once.
  - `@Composable fun GuessTag(modifier: Modifier = Modifier)`: "? Guess" in `label`, min height 20 dp, padding 0 6, gap 4, 1 dp dashed `onSurfaceVariant` border (2 dp dash, 2 dp gap), text `onSurfaceVariant`; `internal const val GUESS_TAG_TEXT = "? Guess"`. The only dashed thing in the app (Q14).
  - `StatusBadge(text, icon, tone, modifier)` and `StatusBadge(text, icon, step, modifier)`: flat c2, min height 28, padding 0 8, gap 6, glyph + word + container fill, 1 dp `outline` border.
  - `class SheetAction(val label: String, val icon: ImageVector, val detail: String?, val selected: Boolean?, val opensList: Boolean = false, val destructive: Boolean = false, val onClick: () -> Unit)`; `fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit)`; `internal fun menuOrder(actions: List<SheetAction>): List<SheetAction>` (destructive rows last, others in their given order).
  - `PixelBottomSheet(onDismissRequest, modifier, title: String? = null, content)`: with `title`, a header row of `title` style text and a close X (`PixelIconButton(PixelIcons.cross, "Close", boxed = false)`).
  - `@Composable fun MoveListHeader(modifier: Modifier = Modifier)`: the "BP Acc PP" column heads in `caption` `onSurfaceVariant`, right-aligned over 36 dp columns (screens add it in their phase).

Menu row (c-more, c-surf sheet): min 56 dp, a 28 dp icon column (`AppIcon` at `AppIconSize.menu` when the action has a meaning, else the 24 dp glyph centred in 28), label `cardTitle`, optional `detail` `body` `onSurfaceVariant` under it, `chevronRight` only when `opensList`, 1 dp `outlineVariant` line between rows, destructive rows in `error` and last. Mark today's "Delete" and "Remove" actions `destructive = true` where they are built (labels and order unchanged; the guard test pins them).

Sheet motion (Q21): opens in 250 ms, closes in 200 ms with `Motion.standard` easing; reduced motion appears in place (today's `rememberStillSheetState`). If the Material 3 version in use has no hook for the sheet's animation spec, keep its default motion and say so in the commit body; do not add a library.

`EmptyState` (Q20): no card of its own (already true; keep it); title in `cardTitle` (body face 600, c-surf), body `body` `onSurfaceVariant`, one gold action.

`MoveRow` (c-data): min 48 dp; category tile, name (`bodyLarge` 600) followed by the 16 dp type symbol on the same line, then BP / Acc / PP in 36 dp right-aligned `numberDense` columns (BP `onSurface` 600, Acc and PP `onSurfaceVariant`); "—" when none; the spoken label is unchanged.

`PokemonListRow` (c-data, Q67): sprite frame keeps the type tint with a 2 dp type-colour bottom edge; the owned mark is a green check (`success` fill, `onSuccess` glyph) on the sprite's top-end corner, not gold; ", owned" stays in the spoken row.

- [ ] **Step 1: Write `BadgesAndMenusTest` (failing)**

```kotlin
@Test fun destructiveRowsGoLast() { val a = SheetAction("Delete", PixelIcons.cross, null, null, destructive = true) {}; val b = SheetAction("Rename", PixelIcons.plus, null, null) {}
    assertEquals(listOf("Rename", "Delete"), menuOrder(listOf(a, b)).map { it.label }) }
@Test fun orderIsKeptWithoutDestructiveRows() { /* three plain actions keep their order */ }
@Test fun guessTagSaysGuess() = assertEquals("? Guess", GUESS_TAG_TEXT)
@Test fun chanceBadgeBorderFollowsHits() { assertEquals(KoBand.OHKO, koChanceBand(1)); assertEquals(KoBand.TWO_HKO, koChanceBand(2)) }
@Test fun onlyTheGuessTagIsDashed() // source check: "PathEffect.dashPathEffect" appears in ds/components only in GuessTag.kt
```

- [ ] **Step 2: Run, expect failures**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.BadgesAndMenusTest" --console=plain`

- [ ] **Step 3: Implement and move the files** (the compiler lists every import to update).

- [ ] **Step 4: Run Step 2 plus `KoVerdictFeedbackTest`, `RowPlacementTest`, `app.pokihelp.feature.teams.page.TeamPageLogicTest`, expect PASS; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -A -- app/src/main app/src/test
git commit -m "Design system: flat KO and status badges, guess tag, 48 dp move row, menus and sheets in ds"
```

---

### Task 10: Dashes only for guesses: solid dividers

**Files:**
- Modify: `ds/components/DashedDivider.kt` → rename the file and composable to `PixelDivider.kt` / `PixelDivider`; the 37 files that call `DashedDivider`
- Test: create `test/core/designsystem/components/DividerTest.kt`

**Interfaces:**
- Produces: `@Composable fun PixelDivider(modifier: Modifier = Modifier)`: a solid 1 dp `outlineVariant` line, full width ("one thin line instead of stripes", c-data, Q14).

- [ ] **Step 1: Write `DividerTest.noDashedDividersLeft` (failing)**: no file under `src/main/java` contains `DashedDivider`.
- [ ] **Step 2: Run it, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.DividerTest" --console=plain`
- [ ] **Step 3: Rename** (file, composable, every import and call; where a divider sat between groups that already have 12 dp or more of space, a divider is still drawn: keep each call, change only the look).
- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**
- [ ] **Step 5: Commit**

```powershell
git add -A -- app/src/main app/src/test
git commit -m "Design system: solid 1 dp dividers; dashes mean a guess only"
```

---

### Task 11: Full gate and the phase-1 pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit).

- [ ] **Step 1: Run the full gate on `redesign` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (the count moves by the tests added and deleted above; list them in the report); debug APK builds; lint 0 errors, ≤ 18 warnings, ≤ 4 hints (today's baseline). A new warning is fixed, not suppressed.

- [ ] **Step 2: Check the guards and the pinned list**

`git diff main -- app/src/test` shows no change to the 11 guard tests in Global Constraints. Every test this plan names as changed on purpose appears in exactly one task's commit body.

- [ ] **Step 3: Take the pictures on the emulator** (the controller's helpers can do each step)

1. Install: `adb install -r app\build\outputs\apk\debug\app-debug.apk`; start: `adb shell am start -n app.pokihelp/.MainActivity`.
2. Make sure one saved team exists (paste a sample team on Teams if the emulator has none).
3. For each of 4 setups — light; dark (`adb shell cmd uimode night yes`, back with `no`); 360 dp (`adb shell wm density <px width × 160 / 360>`, back with `adb shell wm density reset`); 1.3× text (`adb shell settings put system font_scale 1.3`, back with `1.0`) — capture Home, Dex, Calc, a Team page, Meta and Settings with `adb exec-out screencap -p > <scratchpad>\p1\<screen>-<setup>.png`. Open screens by tapping the bottom bar; Settings from Home's sliders icon; the Team page from the Teams list.
4. Also capture the Regulation page (Home's format pill → Regulation) in light and dark, so the owner sees the new Regulation icon, and one Teams list shot showing the header More.
5. Reset every setting changed above.

- [ ] **Step 4: Report** to the owner: what changed, what still looks old and why (the "Half-old screens" list), the tests changed on purpose (per task), test and lint counts, and the pictures. Do not claim a setup was checked if its picture was not taken.
