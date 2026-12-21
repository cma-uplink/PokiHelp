# Bitto visual foundations (redesign phase 1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Change Bitto's shared tokens, theme and design-system components so every screen follows the redesign's rules F1–F9: flat cards with one hero, colour with one meaning, three fonts with three jobs, a 4dp grid, one icon per meaning, a chrome budget, working dark mode and clear states.

**Architecture:**
- Most rules land in `core/designsystem`: tokens, colour roles, named scales, type roles and the shared components. Every screen picks them up at once.
- A few rules need a mechanical change at each call site. Examples are text style swaps, help-button moves and display names. Those are swept in their own tasks.
- Per-screen layout rebuilds are phase 2 and are not in this plan.

**Tech Stack:** Kotlin 2.5, Jetpack Compose with the app's own pixel design system, JUnit4 unit tests on the JVM, Gradle 9.9 with AGP 9.5. No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-21-bitto-visual-foundations-design.md`. Read it before any task. Section names such as "F1" refer to it.

## Global Constraints

- **Start point:** start only after the ~35 broken-item fixes are merged into `review-fixes`. Branch `foundations` from `review-fixes` at that point.
- **Libraries:** no new libraries or dependencies.
- **Behaviour:** no change to what any screen does or computes. All unit tests stay green after every task.
- **Accessibility:**
  - touch targets stay 48dp;
  - body text stays ≥14sp at font scale 1.0;
  - the system font scale is still respected;
  - reduce motion keeps working.
- **Identity elements stay:** pixel art, voxel tab icons, pixel type symbols, Bitto, the cream light theme, the navy dark theme and the chip sounds.
- **Line endings:** keep each file's line endings. Many files are CRLF, so a scripted edit must read with `newline=''` and restore CRLF.
- **Comments:** keep existing comments. New comments are short and say why.
- **Commits:** one per task, or more. Message style: `Design system: cards are flat unless they are the hero`, plus a short body. End with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Don't push.
- **Gradle** (PowerShell, repo root):
  - `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "<pattern>" --console=plain`
  - When other builds may be running, add `"-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-foundations"`.
  - Never run a plain `gradlew --stop`.
- **Spacing:** 4, 8, 12, 16, 24 only (F4).
- **Pixel font (Departure Mono):** only on labels of ≤2 words and ≤14 characters (F3).
- **Gold (`primaryContainer`):** only for the current selection and the single primary action (F2).
- **Contrast:**
  - text on its surface ≥4.5:1;
  - control edges (`outline`) ≥3:1 against the page and card fills, in both themes;
  - card edges (`outlineVariant`) ≥1.8:1 against the page.
- **Decided values:**
  - dark `outline` is `#7479AE`. Measured: 4.6:1 on the page, 3.6:1 on `surfaceContainer`, 3.2:1 on `surfaceContainerHigh`. The spec's #5A5F8A fails at 2.4:1.
  - dark card fill is `surfaceContainerLow` `#1A1D40`.

## Review Focus

- **Font scale 1.3× and 2.0×:** tab rows, segmented controls and the new header pill stay readable. Eyebrows stop growing at 1.3×. Owned by Task 4 (test `eyebrowStopsAtOnePointThree`) and Task 8 (header pill check at 2.0× in Task 11's capture list).
- **Pro mode on:** pro screens use the snapped `ProDense` and the same flat cards. Owned by Task 1 (test `proDenseIsOnTheGrid`).
- **A disabled primary button in dark:** it reads as disabled, not as a muddy olive glitch, and says what's missing. Owned by Task 6 (test `disabledPrimaryIsNotGold`).
- **Long Pokémon, move and item names in buttons and chips:** they fall back to Inter instead of a letter-spaced pixel font. Owned by Task 4 (test `longLabelsUseInter`).
- **Multiplier scale in dark:** ×4 stays the strongest colour, with no lightness flip between themes. Owned by Task 3 (test `multiplierScaleKeepsOrderInBothThemes`).

---

### Task 1: Spacing and density on the 4dp grid

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/Tokens.kt`, `Rhythm.kt`, `ProDensity.kt`
- Test: `app/src/test/java/app/pokihelp/core/designsystem/DenseTokensTest.kt`

**Interfaces:**
- Produces:
  - `Spacing.md = 12.dp`, `Spacing.lg = 16.dp`, `Spacing.xl = 24.dp`;
  - `Rhythm.section = 24.dp`;
  - `Dense.cardPad = 12.dp`, `Dense.rowTall = 72.dp` (new);
  - `ProDense` = `DenseTokens(8.dp, 8.dp, 4.dp, 4.dp, 48.dp, 48.dp, 32.dp, 28.dp, 36.dp, 40.dp, 48.dp)`;
  - sprite tokens `Sprites.inline = 32.dp`, `Sprites.row = 40.dp`, `Sprites.hero = 56.dp` (new object in `Tokens.kt`). `Dense.listSprite` stays `40.dp`.

- [ ] **Step 1: Write the failing tests** in `DenseTokensTest`:
  ```kotlin
  @Test fun spacingIsOnTheGrid() { for (d in listOf(Spacing.xs, Spacing.sm, Spacing.md, Spacing.lg, Spacing.xl, Spacing.screen, Rhythm.block, Rhythm.section, Rhythm.header, Rhythm.item, Dense.cardPad, Dense.cardPadNarrow, Dense.cardGap, Dense.headerGap)) assertEquals("$d", 0f, d.value % 4f, 0f) }
  @Test fun proDenseIsOnTheGrid() { with(ProDense) { for (d in listOf(cardPad, cardPadNarrow, cardGap, headerGap)) assertEquals("$d", 0f, d.value % 4f, 0f) } }
  @Test fun threeSpriteSizes() { assertEquals(listOf(32.dp, 40.dp, 56.dp), listOf(Sprites.inline, Sprites.row, Sprites.hero)) }
  @Test fun rowHeights() { assertEquals(listOf(48.dp, 56.dp, 72.dp), listOf(Dense.rowMin, Dense.spriteRowMin, Dense.rowTall)) }
  ```
- [ ] **Step 2: Run** `--tests "app.pokihelp.core.designsystem.DenseTokensTest"`. Expected: FAIL (md 10, lg 14 and others are off the grid; `Sprites` and `rowTall` are unresolved).
- [ ] **Step 3: Set the values listed under Produces.** Update the `Spacing` comment ("Density pass: ...") to say it's on the 4dp grid per the redesign spec.
- [ ] **Step 4: Run the test, then the full suite.** Expected: PASS. Fix any test that pinned an old spacing value by updating it to the new value.
- [ ] **Step 5: Commit.** `Design system: spacing, rows and sprites sit on the 4dp grid`

### Task 2: Dark-mode edges, raised surfaces and the card fill role

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/Color.kt`
- Create: `app/src/test/java/app/pokihelp/core/designsystem/ContrastTest.kt`
- Modify: `app/src/test/java/app/pokihelp/core/designsystem/ColorSchemeTest.kt` (the dark `outline` value)

**Interfaces:**
- Produces new `PokiExtendedColors` fields:
  - `cardFill: Color`. Light = `surfaceContainerLowest` (#FFFDF7). Dark = `surfaceContainerLow` (#1A1D40).
  - `raisedFill: Color`. Light = `surfaceContainerLowest`. Dark = `surfaceContainerHigh` (#282D58). Used by inputs, secondary buttons, icon buttons and the switch track.
  - `tileFill: Color`. Light = `surfaceContainerLowest`. Dark = `surfaceContainerHighest` (#323866). Used by item and icon tiles, replacing white.
- Produces `internal fun contrast(a: Color, b: Color): Double` in `Color.kt`. It returns the WCAG 2 contrast ratio and is used by later tests.
- Produces `fun spriteFrameFill(type: String, dark: Boolean): Color` in `TypeColors.kt`:
  - light: today's type tint;
  - dark: the type's colour at 25% over `surfaceContainerHigh`.
  Every sprite frame that tints by type uses it.
- Changes `PokiDarkColors.outline` to `#7479AE`. `PokiDarkExtended.slabStep2`, the secondary slab side, must stay visibly different from the page.

- [ ] **Step 1: Write the failing tests** in `ContrastTest`:
  - `darkOutlineIsVisible`: `contrast(dark.outline, x) >= 3.0` for `x` in background, `cardFill`, `surfaceContainer`, `surfaceContainerHigh`.
  - `lightOutlineIsVisible`: the same pairs in light.
  - `cardsAreLighterThanThePage`: `luminance(cardFill) > luminance(background)` in both themes.
  - `raisedIsLighterThanCardInDark`: `luminance(dark.raisedFill) > luminance(dark.cardFill)`.
  - `textReadsOnEverySurface`: `onSurface` and `onSurfaceVariant` ≥4.5:1 on background, `cardFill`, `raisedFill` and `surfaceContainer`, in both themes.
  - `cardEdgesShow`: `contrast(outlineVariant, background) >= 1.8` in both themes.
  - `darkSpriteFramesAreLight`: for every type in `ALL_TYPES`, `luminance(spriteFrameFill(t, dark = true)) > luminance(PokiDarkColors.surfaceContainer)`.
- [ ] **Step 2: Run** `--tests "*ContrastTest"`. Expected: FAIL (unresolved `cardFill` and `contrast`, and the dark outline fails).
- [ ] **Step 3: Add the fields and values.** Tune `outlineVariant` only if `cardEdgesShow` fails, keeping the hue. Update `ColorSchemeTest.darkSchemeMatchesHandoff` to `#7479AE`.
- [ ] **Step 4: Run the test, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `Design system: dark mode keeps its edges and raised things are lighter`

### Task 3: Named scales (KO, multiplier, speed, confidence) and deltas

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/Scales.kt`
- Create: `app/src/test/java/app/pokihelp/core/designsystem/ScalesTest.kt`
- Modify:
  - `feature/typechart/MultiplierBadge.kt` (`multiplierColors` reads the scale);
  - `core/designsystem/components/KoVerdictBadge.kt`;
  - `feature/tracker/TrackerText.kt` (`sureWord` thresholds). Skip this part if the broken-items work already set them to the values below.

**Interfaces:**
- Produces:
  ```kotlin
  data class ScaleStep(val fill: Color, val ink: Color)
  enum class KoBand { OHKO, TWO_HKO, THREE_PLUS, SURVIVES }
  enum class Confidence(val dots: String, val word: String) { VERY_LIKELY("●●●", "very likely"), LIKELY("●●○", "likely"), MAYBE("●○○", "maybe"), UNLIKELY("○○○", "unlikely") }
  fun confidenceOf(p: Double): Confidence          // on the shown percent: ≥85, 60–84, 35–59, <35
  fun koScale(dark: Boolean): Map<KoBand, ScaleStep>
  fun multiplierScale(dark: Boolean): Map<Double, ScaleStep>   // keys 4.0, 2.0, 1.0, 0.5, 0.25, 0.0
  enum class SpeedOutcome { FASTER, TIE, SLOWER }
  fun speedScale(dark: Boolean): Map<SpeedOutcome, ScaleStep>
  fun deltaText(d: Double): String                 // "▲ +5.8", "▼ −0.6" (U+2212 minus), "0.0" for |d| < 0.05; one decimal
  fun percentText(p: Double): String               // "100%", "34.8%": one decimal only below 100
  fun statBand(base: Int, dark: Boolean = false): Color   // 5 bands: <30, 30–59, 60–89, 90–119, ≥120; one hue ramp, not type colours
  val MaterialTheme.scales  // @Composable accessor picking light or dark from LocalPokiExtendedColors
  ```
- `sureWord(p)` returns `confidenceOf(p).word`.
- `VerdictKind` maps to `KoBand`: OHKO → OHKO; GUARANTEED or CHANCE at 2 hits → TWO_HKO; more hits → THREE_PLUS; SURVIVES → SURVIVES. The badge reads its fill and ink from `koScale`.

- [ ] **Step 1: Write the failing tests** in `ScalesTest`:
  - `multiplierScaleKeepsOrderInBothThemes`: for each theme, the HSL saturation of `fill` is non-increasing from ×4 to ×2, and from ×¼ to ×½. ×4 contrasts more against `cardFill` than ×2 does.
  - `koScaleKeepsOrderInBothThemes`: the same check from OHKO to TWO_HKO to THREE_PLUS.
  - `everyStepReads`: `contrast(ink, fill) >= 4.5` for every step of every scale, in both themes.
  - `confidenceBands`: it judges the shown (rounded) percent, so 0.849 shows as 85%. Check `confidenceOf(0.849)==VERY_LIKELY`, `confidenceOf(0.844)==LIKELY`, `confidenceOf(0.60)==LIKELY`, `confidenceOf(0.594)==MAYBE`, `confidenceOf(0.35)==MAYBE`, `confidenceOf(0.344)==UNLIKELY`.
  - `statBandsRise`: `statBand(29)`, `statBand(60)`, `statBand(90)`, `statBand(120)` and `statBand(150)` are 5 distinct steps in that order. No step equals a type colour from `pokiTypeColors`.
  - `deltas`: `deltaText(5.8)=="▲ +5.8"`, `deltaText(-0.6)=="▼ −0.6"`, `deltaText(0.01)=="0.0"`.
  - `percents`: `percentText(100.0)=="100%"`, `percentText(34.84)=="34.8%"`.
- [ ] **Step 2: Run** `--tests "*ScalesTest"`. Expected: FAIL (unresolved symbols).
- [ ] **Step 3: Implement `Scales.kt`.**
  - Start from today's colours: `multiplierColors` and the KO badge's error, warning and success containers.
  - Re-pick the dark values so the strongest step is the most saturated.
  - Point `multiplierColors`, `KoVerdictBadge` and `sureWord` at the scales.
  - Stat bars (the Pokémon page base stats and Compare) and Matchups text take `statBand` or the scales, never type colours. Find them with `grep -rn "typeColor\|pokiTypeColors" app/src/main/java/app/pokihelp/feature` and keep type colours only on type chips and symbols, sprite frames and the Pokémon page header tint (F2).
  - Fix any existing test that pinned an old `sureWord` threshold to the spec's ≥85, 60–84, 35–59 and <35.
- [ ] **Step 4: Run the test, then the full suite.** Expected: PASS.
- [ ] **Step 5: Commit.** `Design system: KO, multiplier, speed and confidence scales are defined once`

### Task 4: Type roles: pixel labels short, numbers in one face, eyebrows that grow

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/Type.kt`
- Modify: `components/PixelText.kt`, `PixelButton.kt`, `PixelFilterChip.kt`, `SegmentedControl.kt`, `PixelTabRow.kt`, `SectionHeader.kt`, `SectionCard.kt`
- Modify all call sites of `number22`, `number44` and `table14`: sed rename across `app/src/main`
- Test: `app/src/test/java/app/pokihelp/core/designsystem/TypographyTest.kt`, `ChromeTextScaleTest.kt`

**Interfaces:**
- Produces in `PokiTypography`:
  - `numberDense`: JetBrains Mono 500, 14sp/20, tnum. Replaces `table14` and `number22`.
  - `numberHero`: JetBrains Mono 600, 24sp/28, tnum. Replaces `number44`.
  - The three old fields are removed.
  - `label` goes from 13sp to 14sp, and `LabelSp = 14f`.
- Produces `fun fitsPixelLabel(text: String): Boolean`: true when `text.trim().length <= 14` and the text has ≤2 space-separated words.
- Produces `@Composable fun TextStyle.forLabel(text: String): TextStyle`. It returns the receiver when `fitsPixelLabel(text)`; otherwise Inter 600 at the same size.
- Produces `const val EyebrowMaxFontScale = 1.3f`.
- Produces `fun eyebrowStyle(fontScale: Float, base: TextStyle): TextStyle`:
  - scales `base` up to 1.3× and stops there;
  - above 1.15× it switches to Inter 600, in caps, at the same size.
- `withChromeScale` applies the 1.15× cap to `label` and `title` only, not to `eyebrow`.

- [ ] **Step 1: Write the failing tests:**
  - `TypographyTest.longLabelsUseInter`: `fitsPixelLabel("Best 6")`, `fitsPixelLabel("Check data")`, `!fitsPixelLabel("Check for data update")`, `!fitsPixelLabel("Charizard-Mega-Y")` (16 characters), `!fitsPixelLabel("Sitrus Berry 61%")`.
  - `TypographyTest.numbersUseOneFace`: `numberDense.fontFamily == PokiFonts.JetBrainsMono`, the same for `numberHero`, and both carry `fontFeatureSettings == "tnum"`.
  - `TypographyTest.pixelLabelsAreAtLeast14`: `label.fontSize == 14.sp`.
  - `ChromeTextScaleTest.eyebrowStopsAtOnePointThree`: at fontScale 2.0, `eyebrowStyle(2.0f, eyebrow).fontSize == eyebrow.fontSize * 1.3f`.
  - `ChromeTextScaleTest.eyebrowSwitchesFaceAboveChromeCap`: Departure at 1.15f, Inter at 1.2f.
- [ ] **Step 2: Run** `--tests "*TypographyTest" --tests "*ChromeTextScaleTest"`. Expected: FAIL.
- [ ] **Step 3: Implement the roles.** Then:
  - rename the call sites (`table14`/`number22` → `numberDense`, `number44` → `numberHero`);
  - make `PixelButton`, `PixelFilterChip`, `SegmentedControl` and `PixelTabRow` measure and draw with `label.forLabel(text)`. `PixelButton`'s `pickButtonLabel` must measure with the style each label will be drawn in;
  - route `SectionHeader` and `SectionCard` eyebrows through `eyebrowStyle`.
- [ ] **Step 4: Run the tests, then the full suite plus `assembleDebug`.** Expected: PASS and BUILD SUCCESSFUL.
- [ ] **Step 5: Commit.** `Design system: pixel font only on short labels; numbers in one face; eyebrows grow to 1.3x`

### Task 5: Flat cards, one hero, the calc result as a hero

**Files:**
- Modify: `components/PixelSurface.kt` (`PixelCard`), `components/SectionCard.kt`, `components/CalcResultCard.kt`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/CardStyle.kt`
- Create: `app/src/test/java/app/pokihelp/core/designsystem/components/CardStyleTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  enum class CardKind { Flat, Tappable, Hero }
  data class CardLook(val depth: SlabDepth, val shadow: Dp, val bandWidth: Dp)
  fun cardLook(kind: CardKind): CardLook
  ```
  - `Flat` → `(SlabDepth.None, 0.dp, 0.dp)`.
  - `Tappable` → `(SlabDepth.Low, 2.dp, 0.dp)`.
  - `Hero` → `(SlabDepth.None, 0.dp, 4.dp)`.
- `PixelCard` gains `kind: CardKind = if (onClick != null) CardKind.Tappable else CardKind.Flat` and `band: Color = Color.Unspecified`.
  - Its fill is `pokiColors.cardFill`.
  - A Flat card has a 1dp `outlineVariant` border. Tappable and Hero cards keep `outline`.
  - A Hero card uses `surfaceContainer` fill with a `band`-coloured 4dp leading edge.
- `SectionCard` gains `hero: Boolean = false` and `band: Color = Color.Unspecified`.
- `CalcResultCard` becomes a Hero card. Its band is `koScale` for the verdict. The gold fill is gone. `HpBar` and `HpBarColors` stay as they are, including the roll band.

- [ ] **Step 1: Write the failing test** `CardStyleTest.onlyTappableCardsAreRaised`. It asserts the three `cardLook` values above. A second test, `heroHasABand`, asserts `cardLook(Hero).bandWidth == 4.dp`.
- [ ] **Step 2: Run** `--tests "*CardStyleTest"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
  - Draw the band inside the border, from top to bottom on the leading edge, respecting RTL.
  - Don't touch call sites that pass `onClick`: they become Tappable automatically.
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected: PASS. Install on the emulator and check the light and dark Calc result card and one Home card. Compare with shots 077–082 and 182 in the scratchpad `redesign/shots/`.
- [ ] **Step 5: Commit.** `Design system: cards are flat unless tappable; the calc result is the hero with a KO band`

### Task 6: Buttons, chips, switches and disabled states

**Files:**
- Modify: `components/PixelButton.kt` (`PixelButton`, `PixelIconButton`), `PixelFilterChip.kt`, `SegmentedControl.kt`, `PixelSwitch.kt`, `PixelSearchBar.kt`, and the text fields in `PixelText.kt` if they live there
- Modify every `PixelIconButton(..., container = <colour>)` call site that passes a decorative colour. Find them with `grep -rn "container =" app/src/main --include=*.kt`. Keep the red container only for delete.
- Create: `app/src/test/java/app/pokihelp/core/designsystem/components/ControlStatesTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  data class ButtonColors(val fill: Color, val ink: Color, val border: Color)
  fun buttonColors(style: PixelButtonStyle, enabled: Boolean, scheme: ColorScheme, ext: PokiExtendedColors): ButtonColors
  ```
  - Primary enabled: `primaryContainer` and `onPrimaryContainer`.
  - Secondary: `ext.raisedFill` and `onSurface`.
  - Any disabled button: `surfaceContainerHigh` and `onSurfaceVariant`, with no 45% alpha.
- `PixelButton` gains `disabledReason: String? = null`. When the button is disabled and the reason is set, the reason shows as a caption under the button and is part of the spoken label.
- Selected chips and segments get a 2dp border: ink in light, gold in dark. The ✓ in `SegmentedControl` goes away (`showCheck` is removed).
- `PixelSwitch` drops its "On" and "Off" text and sets `stateDescription` to "On" or "Off". Its track uses `raisedFill`.
- Search and text fields use `raisedFill` with the `outline` border.

- [ ] **Step 1: Write the failing tests** in `ControlStatesTest`:
  - `disabledPrimaryIsNotGold`: in both themes, `buttonColors(Primary, enabled=false).fill != primaryContainer` and `contrast(ink, fill) >= 3.0`.
  - `secondaryIsRaisedInDark`: dark secondary fill == `PokiDarkExtended.raisedFill`.
  - `enabledPrimaryIsGold`.
- [ ] **Step 2: Run** `--tests "*ControlStatesTest"`. Expected: FAIL.
- [ ] **Step 3: Implement**, then sweep the `container =` call sites.
  - Remove `showCheck` arguments at callers.
  - Pass `disabledReason` wherever a primary button is disabled with a known reason. At minimum:
    - the tracker's Start battle ("Pick your 4");
    - the team page's Fill from most used, using the missing step the screen already knows.
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected: PASS. On the emulator in dark, check Home (Best 6 and Download now), the tracker setup and the team page.
- [ ] **Step 5: Commit.** `Design system: neutral icon buttons, readable disabled buttons, no On/Off text`

### Task 7: Icon registry, one meaning per icon

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/art/AppIcons.kt`
- Modify:
  - `feature/pro/ProHubScreen.kt`: `ProTool.icon` becomes public and reads from `AppIcons`;
  - `feature/home/HomeCards.kt`, `feature/search/GlobalSearch.kt`, `ui/PokiHelpAppUi.kt`;
  - every tool screen's `PixelTopAppBar(titleIcon = …)`.
- Modify: `art/VoxelArt.kt` and `art/VoxelIcons.kt` (new voxel icons), `art/PixelIcons.kt` (flat replacements)
- Create: `app/src/test/java/app/pokihelp/core/designsystem/art/AppIconsTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  enum class IconMeaning { /* one entry per meaning; see Step 3 */ }
  object AppIcons { val all: Map<IconMeaning, ImageVector>; operator fun get(m: IconMeaning): ImageVector }
  ```
- `ProTool.icon` returns `AppIcons[tool.meaning]`. Every `ProTool` gets its own `IconMeaning`.

- [ ] **Step 1: Write the failing tests** in `AppIconsTest`:
  - `oneIconPerMeaning`: `AppIcons.all.values` has no duplicates by identity.
  - `everyToolHasItsOwnIcon`: `ProTool.entries.map { it.icon }.toSet().size == ProTool.entries.size`.
  - `toolsDontBorrowTabIcons`: no `ProTool.icon` equals `VoxelIcons.home`, `dex`, `calc`, `teams` or `meta`. The exception is `ProTool.CALC`, whose own tab is Calc.
- [ ] **Step 2: Run** `--tests "*AppIconsTest"`. Expected: FAIL (today `TYPE_CHART` and `MATCHUP` share `types`, `MASS_CALC` and `KO_ODDS` share `target`, `BEST_SIX` uses `teams`, and `MY_POKEMON` uses `dex`).
- [ ] **Step 3: Draw the missing art** with the existing prism and voxel helpers, on the same art grid and palette ramps.
  - New voxel icons: `matchup`, `koOdds`, `bestSix`, `collection`, `matchStats`, `seasons`.
  - The six double meanings from critique 1 each get their own icon: calc tab vs All tools, brick, refresh, plus, target, type tiles.
  - Replace the glossy info, close, check and arrow icons with flat pixel ones.
  - List the meanings in `IconMeaning`, with a one-line KDoc each.
- [ ] **Step 4: Point every user at `AppIcons`.**
  - Drop `titleIcon` from detail screens (Pokémon, move, ability, item pages).
  - Tool screens use their own tool icon.
  - `SectionHeader` icons only on Home and Settings.
  - Run the full suite, `ArtPreviewTest` and `assembleDebug`. Expected: PASS.
- [ ] **Step 5: Commit.** `Design system: one icon per meaning, every tool its own voxel`

### Task 8: Chrome: format pill, settings gear, one "?" in the top bar

**Files:**
- Modify: `ui/PokiHelpAppUi.kt` (the header at about line 819: `FORMAT_TOGGLE`, the Bitto settings tile, `BattleSetupSheet`)
- Modify: `components/PixelTopAppBar.kt`, `components/HelpButton.kt`
- Modify the 19 `HelpButton(` call sites under `feature/` (list them with `grep -rn "HelpButton(" app/src/main/java/app/pokihelp/feature`)
- Test: `app/src/test/java/app/pokihelp/ui/` (new `HeaderTextTest.kt`)

**Interfaces:**
- Produces `fun formatPillText(format: BattleFormat, regulation: String?): String`. It returns "Doubles · M-D", or "Doubles" while data loads. `FORMAT_TOGGLE`'s "2v2" and "1v1" go away from the header.
- `PixelTopAppBar` gains `help: HelpTopic? = null`. When set, it shows an unboxed "?" action with a 48dp target, counted within the bar's 2 actions.
- `HelpButton` stays for sheets, but is no longer allowed in tab rows or card headers.

- [ ] **Step 1: Write the failing test** `HeaderTextTest.pillSaysTheFormatInWords`. It checks `formatPillText(DOUBLES, "M-D") == "Doubles · M-D"`, `formatPillText(SINGLES, null) == "Singles"`, and that no result contains "2v2" or "1v1".
- [ ] **Step 2: Run** it. Expected: FAIL.
- [ ] **Step 3: Implement the header.**
  - A single pill reading `formatPillText(...) ▾` opens the existing `BattleSetupSheet`.
  - A gear icon (`AppIcons[Settings]`, content description "Settings") replaces the Bitto settings tile. Bitto stays only for state art.
  - Move each screen's `HelpButton(topic)` into that screen's `PixelTopAppBar(help = topic)`. Where a screen shows several card-level "?" buttons, merge their topics into one `HelpTopic` with sections, in the screen's top-to-bottom order.
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected: PASS. On the emulator, check the Calc tab row: "Saved" isn't clipped and no "?" sits at the end of a tab row. Check Home at 1.3× and 2.0× text.
- [ ] **Step 5: Commit.** `App header: one Doubles pill and a settings gear; help lives in the top bar`

### Task 9: Shared pieces: type chip sizes, list row, display names, delta, confidence, source line

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/domain/DisplayNames.kt`
- Move `displayName(species)` from `feature/dex/DetailLogic.kt` into it. Keep a forwarding call in `DetailLogic.kt` only if the move would touch more than the 12 call sites.
- Modify: `components/TypeChip.kt` (two sizes), `components/PokemonListRow.kt` (becomes the one list row)
- Create: `components/DeltaText.kt`, `components/ConfidenceDots.kt`, `components/DataSourceLine.kt`
- Test: `app/src/test/java/app/pokihelp/core/domain/DisplayNamesTest.kt`, `app/src/test/java/app/pokihelp/core/designsystem/components/SharedPiecesTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  fun displayName(species: Species): String      // "Mega Charizard X", "Alolan Persian", "Paldean Tauros (Combat)"
  fun displayName(data: GameData, speciesId: String): String
  enum class ChipSize { Full, Symbol }           // Full = today's Md (24dp, 16dp symbol); Symbol = 16dp symbol only
  fun sourceLineText(source: String, dataRegulation: String?, selectedRegulation: String?): Pair<String, Boolean>  // text, warn
  ```
- Composables: `DeltaText(d: Double)` (uses `deltaText` with success or error colour), `ConfidenceDots(c: Confidence, showWord: Boolean = false)`, `DataSourceLine(source, dataRegulation, selectedRegulation)` (one collapsed caption line with a warning glyph when `warn`).
- `PokemonListRow` takes `size: RowSize = RowSize.Row`. `RowSize.Row` is 48dp with a 32dp sprite; `RowSize.Sprite` is 56dp with a 40dp sprite. The row has type symbols inline after the name and one trailing value slot.

- [ ] **Step 1: Write the failing tests:**
  - `DisplayNamesTest` with real data: the app's game-data test fixture used by `DexPagesTest`. Check:
    - "charizardmegax" → "Mega Charizard X";
    - an Alolan form → "Alolan …";
    - a Paldean Tauros form → "Paldean Tauros (Combat)";
    - "Pokémon" text keeps é.
  - `SharedPiecesTest`:
    - `sourceLineText("Tournaments", "M-C", "M-D")` has `warn == true` and its text contains "M-C";
    - matching regulations give `warn == false`.
- [ ] **Step 2: Run** them. Expected: FAIL.
- [ ] **Step 3: Implement**, then route through the new pieces:
  - every UI place that shows a species name through `displayName`. Find them with `grep -rn "\.name\b" feature | grep -i species` and review each;
  - every movers, usage and watchlist delta through `DeltaText`;
  - every tracker confidence through `ConfidenceDots`;
  - the existing source lines through `DataSourceLine`, removing the copies inside live cards (Live calcs, Preview, Train).
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected: PASS.
- [ ] **Step 5: Commit.** `Design system: one display name, type chip in two sizes, shared delta, confidence and source line`

### Task 10: Mechanical sweep: long pixel text, sprite and glyph sizes

**Files:**
- Modify the feature files found by the greps below.

**Interfaces:**
- Consumes:
  - `forLabel` and `numberDense`/`numberHero` (Task 4);
  - `Sprites` (Task 1);
  - `Dense.glyph` and `Dense.glyphButton` (existing).

- [ ] **Step 1: List the offenders** into the scratchpad file `redesign/sweep.md`:
  - `grep -rn "pokiType.label\|pokiType.eyebrow" app/src/main/java/app/pokihelp/feature` where the text is a sentence, a warning, a form label or a Pokémon, move or item name;
  - `grep -rnE "size\((32|36|40|44|48|56)\.dp\)" feature` for sprites;
  - glyph sizes larger than 24dp in rows or chips.
- [ ] **Step 2: Fix each:**
  - such text → `pokiType.caption`, `body` or `cardTitle`;
  - sprite sizes → `Sprites.inline`, `row` or `hero`, picking the nearest by role (a 36 inline sprite becomes 32; a 48 board sprite becomes 56);
  - glyphs → 16 in text, 24 in buttons.
- [ ] **Step 3: Shorten button copy to two words where the meaning holds** (F3), keeping the full words as `spokenText`. Examples: "Check for data update" becomes "Check data", "Copy to My teams" becomes "Copy team", "Report a problem" becomes "Report bug". Labels that can't shorten fall back to Inter through `forLabel` (Task 4).
- [ ] **Step 4: Run the full suite plus `assembleDebug lintDebug`.** Expected: PASS, lint 0 errors, no new warnings compared with the `review-fixes` baseline. Update any test that pinned an old button label.
- [ ] **Step 5: Commit.** `Screens: pixel font only on short labels; two-word buttons; three sprite sizes; glyphs to size`

### Task 11: Verification on the emulator

**Files:**
- Create: the scratchpad folder `redesign/shots-after/` and `redesign/compare.md`

- [ ] **Step 1: Build and install.** `assembleDebug`, then `adb install -r app/build/outputs/apk/debug/app-debug.apk`. Start the emulator first if it's down: `emulator.exe -avd medium_phone -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot-save`.
- [ ] **Step 2: Recapture the ~40 key screens** from `redesign/shots/index.md`, plus pro-mode Calc, Home and Pro hub, in light, dark and 1.3× text. Capture Home and Calc at 2.0× too. Use `adb shell screencap -p /sdcard/x.png` then `adb pull`. Never use a shell redirect for binary output.
- [ ] **Step 3: Check each new shot against its old shot and the rules.** Write `compare.md` with one line per screen: which rules hold, and any regression. Fix regressions in the task that owns them and recapture.
- [ ] **Step 4: Run the full gate.** `testDebugUnitTest assembleDebug lintDebug`. Expected: all tests pass, BUILD SUCCESSFUL, lint 0 errors.
- [ ] **Step 5: Report to the owner** with 6–8 before/after pairs. Phase 2 (Calc first) starts after their look.
