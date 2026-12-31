# PokiHelp Stage 2: Pixel Basics + Compact Density - Design

Date: 2026-12-13
Stage: 2 of the 4-stage look-and-feel programme (stage 1 = Home command center, done).
Branch: part3-stage2-pixel-basics.

## 1. Goal

Finish the move to an all-pixel look and make every screen feel compact, dense and informative:

1. Every Material vector drawable is replaced by art drawn in code, and the drawables are deleted.
2. The three Material controls still on screen (switch, slider, progress bar) become pixel controls.
3. Every empty state shows a Bitto pose; loading skeletons step through frames.
4. Night mode gets deeper backgrounds, a top-edge highlight on cards, a hard outline glow on selected items
   and brighter secondary text.
5. The user's new feedback (binding, highest priority):
   - The four Home quick tools use the same colourful isometric voxel style as the bottom bar.
   - Feature and section-level icons are colourful voxel icons in the nav style; tiny utility glyphs stay
     crisp flat pixel glyphs, redrawn clean and consistent.
   - Quick tools become one compact row of four at every width (never 2x2).
   - A compact density pass across all screens.

## 2. Hard rules (unchanged, apply to every task)

- Visual redesign only: keep every screen's behaviour, navigation, data, view models and game logic.
- No Hilt, no Room, no dynamic color. No new dependencies.
- Never rounded corners or blurred elevation. Pixel art scales by whole numbers only, with FilterQuality.None.
- Accessibility: AA contrast, 48dp touch targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion version of every animation.
- All art is hand-drawn in code (PixelIcons / VoxelArt prisms / Bitto canvas). Never PixelLab or any generator or downloaded asset.
- Safe area + responsive: WindowInsets respected (SafeBarsInsets, consumeWindowInsets), WidthClass/LocalWidthClass, MaxContentWidth 840dp, screenPadding().
- Compact/professional: no oversized chrome, no mid-word breaks, no truncated words or ellipsis on names/labels, no pills, verified at 320dp + font 1.3 and 411dp + font 1.0.
- Known Compose pitfalls: never IntrinsicSize.Max; no intrinsic measurement of BoxWithConstraints/SubcomposeLayout/LazyRow; text measurement inside remember with complete keys using the same style the text renders with.
- Gift codes and patch notes are sample data and must show a "Sample" label. (No screen shows either today; the rule stands for later stages.)
- Build/test: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug` (Git Bash). 414 tests pass today.

## 3. Icons

### 3.1 Two families, one rule

| Family | What it is | Where it is used | Size |
|---|---|---|---|
| **Voxel icons** (`art/VoxelIcons.kt`) | Colourful isometric prisms (`VoxelArt`), 24x24 px art, 1px ink outline, three-shade `Ramp`s, the same style as the bottom bar | Feature and section identity: Home quick tools, section headers, Settings sections, Continue-calc start card, Home regulation strip and update card, sub-screen top-bar titles | 28dp target (`Dense.voxel`), drawn at the largest whole-number scale that fits (24dp to 27dp on common phones) |
| **Flat glyphs** (`art/PixelIcons.kt`) | Single-colour 16x16 grid art, tinted by the caller | Utility: back, close, chevrons, check, plus/minus, search glass, info, star, compare, swap, refresh, download, status icons | 16dp (`Dense.glyph`) in text rows, 24dp (`Dense.glyphButton`) inside 48dp buttons |
| **Bitto** (`art/Bitto.kt`) | The cartridge mascot, 24x24 multi-colour | Every empty state (§5) | 48dp (`Dense.emptyArt`) |

Voxel art is not used below 24dp: at 16-20dp its three shades blur into a blob, so utility glyphs stay flat.

**Whole-pixel rendering.** `PixelIcon` (flat glyphs) today draws a 16px grid at any dp size, so on a 2.625x phone
one art pixel is 2.625 screen pixels and edges look uneven. It changes to draw at the nearest whole-number scale
(`PixelArt.nearestScale`), centred in its layout box. Its layout size is unchanged, so nothing around it moves; the
art can overhang the box by at most half a pixel step into its own transparent margin. Voxel icons and Bitto use
`PixelImage` (largest whole scale that fits).

**Consistency.** Every flat glyph sits on the 16x16 grid with at least a 1px empty margin (live area ≤ 14x14) and
1px strokes, except where a 2px stroke is needed for weight (chevrons, check). New glyphs follow the same rule.

### 3.2 The 31 drawables and their replacements

| Drawable (`R.drawable.…`) | Replacement |
|---|---|
| `ic_check` | `PixelIcons.check` |
| `ic_search` | `PixelIcons.search` (glyph) or Bitto `NoResults` where it was empty-state art |
| `ic_expand_more` / `ic_expand_less` | `PixelIcons.chevronDown` / new `PixelIcons.chevronUp` |
| `ic_chevron_right` | `PixelIcons.chevronRight` |
| `ic_insights` | Bitto pose (empty states); Meta placeholder becomes a Bitto empty state |
| `ic_info` | `PixelIcons.info` (glyph) or Bitto `Sleeping` (Regulation schedule empty state) |
| `ic_groups` | Bitto `NoTeams` |
| `ic_system_update` | voxel `app` (Home update card), new glyph `PixelIcons.download` (Settings button) |
| `ic_schedule` | `PixelIcons.clock` (status badge) or Bitto `Sleeping` (moves not announced) |
| `ic_close`, `ic_cancel` | `PixelIcons.cross` |
| `ic_arrow_back` | `PixelIcons.back` |
| `ic_wifi_off` | Bitto `Offline` |
| `ic_warning` | Bitto `Error` |
| `ic_visibility_off` | new glyph `PixelIcons.eyeOff` |
| `ic_trophy` | Bitto `Sleeping` (tournament numbers not in yet) |
| `ic_swap_vert` | `PixelIcons.swap` |
| `ic_star`, `ic_star_fill1` | `PixelIcons.star`, `PixelIcons.starFilled` |
| `ic_shield` | Bitto `Thinking` (Counters empty state) |
| `ic_remove`, `ic_add` | `PixelIcons.minus`, `PixelIcons.plus` |
| `ic_refresh` | new glyph `PixelIcons.refresh` |
| `ic_flare`, `ic_radio_button_checked`, `ic_contrast` | `PixelIcons.physical`, `PixelIcons.special`, `PixelIcons.status` (the move category set `MoveCategoryTile` already uses) |
| `ic_compare_arrows` | `PixelIcons.compare` |
| `ic_calculate` | `PixelIcons.calc` (glyph in the detail hero's icon button) |
| `ic_auto_awesome` | `PixelIcons.sparkle` |

After the swap, all 34 files in `res/drawable/` (the 31 above plus the unused `ic_account_circle`, `ic_catalog`,
`ic_home`, `ic_settings`) are deleted, `IconsTest` (which only checked those XML files) is deleted, the
`EmptyState(icon: Int, …)` overload is deleted, and the Settings credit "Material Symbols (Apache 2.0)" is removed
because the app no longer ships them.

**Guard.** A unit test scans `src/main/java` and fails if any Kotlin file contains `R.drawable.ic_`; it also
asserts it is scanning the real tree (so a wrong working directory cannot pass vacuously).

### 3.3 New flat glyphs

16x16 grid, single colour, drawn as character rows (exact rows in the plan, Task 1):
`chevronUp` (mirror of `chevronDown`), `download` (arrow into a tray, 11x12), `refresh` (open ring with an arrow
head, 13x12), `eyeOff` (almond eye outline, pupil and a diagonal slash, 13x11). `PixelIcons.all` grows from 37 to 41.

### 3.4 Voxel icon catalogue

Existing (bottom bar): `home`, `dex`, `calc`, `teams`, `meta`. Twelve new ones, all 24x24, built from
`VoxelArt.Prism` lists with the existing ramps (RED, BLUE, GOLD, GREEN, PURPLE, cream CRT/CRM/CRL) plus new ramps:

| Ramp | High (top) | Mid (left face) | Low (right face) |
|---|---|---|---|
| TEAL | `#9BEFE6` | `#2EC4B6` | `#1A857B` |
| ORANGE | `#FFC59A` | `#FF8A3D` | `#C45A17` |
| STEEL | `#D9DDEA` | `#9AA3BF` | `#636C8A` |
| BROWN | `#D9A066` | `#A8692E` | `#6E4219` |
| INDIGO | `#8C90E0` | `#4F55B8` | `#2E327A` |
| SCREEN | `#3A4170` | `#2A2F5C` | `#1C2040` |

| Icon | Silhouette (prisms listed in the plan, Task 1) | Placement |
|---|---|---|
| `tiers` | Teal three-step ziggurat with a gold cap | Home quick tool "Tiers"; Stat tiers top-bar title |
| `types` | Four cubes (red, blue, green, gold) in a 2x2 checker on a cream base | Home quick tool "Types"; Type chart top-bar title and picker header; Home "Daily quiz" header |
| `shield` | Blue upright plaque with a gold cross | Type chart results header ("Damage taken" / "Damage dealt") |
| `regulation` | Red rule book with cream pages and a gold ribbon | Regulation top-bar title and screen header; Home regulation strip; Detail Usage tab regulation header |
| `settings` | Steel cross-shaped cog with a gold hub | Settings top-bar title |
| `theme` | Cube split gold (day) and indigo (night) | Settings "Appearance" |
| `data` | Blue disc stack with cream bands | Settings "Data" |
| `app` | Purple PokiHelp cartridge with gold label and dark screen | Settings "About"; Home update card |
| `backup` | Cream cloud with a blue block on top | Settings "Notifications & backup" |
| `credits` | Two cream pages with a red seal | Settings "Credits & licenses" |
| `bag` | Brown bag with an orange flap and gold clasp | Calc "Same hit, different item" header |
| `calendar` | Cream page with a red header and two steel rings | Regulation "Schedule" card title |

Reused: `calc` (quick tool "Calc", Continue-calc start card), `teams` (quick tool "Teams", Home "My teams" header,
Team editor top-bar title), `dex` (Home "Recent & favourites" header).

Accents for quick tools follow the nav: Calc gold `PokiNavAccents.calc`, Teams green `PokiNavAccents.teams`, and two
new ones in `PokiToolAccents`: Tiers teal `#2EC4B6`, Types orange `#FF8A3D`. Accents are decorative (a 3dp band);
labels stay `onSurface` so contrast never depends on them.

Identity icons are decorative (`contentDescription = null`): the header or title text next to them is the label.

**Scope of "section headers".** Headers between blocks on a screen (`SectionHeader`) and `SectionCard` titles that
name a whole card (Regulation Schedule/Rules) get icons. Small labels inside a card (Calc ATTACKER/DEFENDER, Team
editor Ability/Moves, Detail SP card) and bottom-sheet titles stay text only, matching the stage-1 header ruling.
Main tabs (Home, Dex, Calc, Teams, Meta) do not repeat their nav icon in the top bar.

## 4. Pixel controls

All three live in `core/designsystem/components/`, honour reduced motion, and keep the semantics of the control
they replace.

- **PixelSwitch** (`PixelSwitch(checked, onCheckedChange: ((Boolean) -> Unit)?, modifier, enabled)`): the word
  ON / OFF (Silkscreen) beside a square 40x24dp track with a 2dp outline and a blocky 16dp knob. Off: track
  `surfaceContainerHighest`, knob `onSurfaceVariant` (4.6:1 light, 7.1:1 dark). On: track gold `primaryContainer`,
  knob `onPrimaryContainer` (10:1+). The knob moves in two steps over 80ms; instantly under reduced motion. Both words
  are laid out with one hidden, so the track never shifts. With `onCheckedChange == null` it is display only (the row
  owns `toggleable(role = Role.Switch)`, exactly as the M3 `Switch(onCheckedChange = null)` it replaces) and the word
  is hidden from TalkBack so the state is not read twice. Replaces M3 `Switch` in `feature/calc/CalcCards.kt`
  (`SwitchRow`) and `feature/settings/SettingsScreen.kt` (`SwitchRow`).
- **PixelSlider** (internal, used by `SpSlider`): a 48dp-tall control with a 16dp block track (`drawBlockBar`,
  6dp blocks, 2dp gaps), three notches at the quarter marks, and a square 16x28dp thumb that lands on whole values.
  Tap or drag sets the value. Semantics match today's `SpSlider`: `contentDescription = label`,
  `stateDescription = "$value of $max SP"`, a stepped `progressBarRangeInfo` (0..max) and a `setProgress` action, so
  TalkBack swipe-to-adjust keeps working. RTL mirrors the track. `SpSlider`'s public API is unchanged.
- **PixelProgressBar** (`PixelProgressBar(progress: Float?, modifier, color, trackColor)`): 12dp tall, 2dp outline,
  fills in whole 6dp blocks. `null` = indeterminate: a 3-block chunk steps one block every 120ms and wraps; under
  reduced motion it sits still in the middle (the card's "Installing…" title carries the status in words).
  Announced through `progressBarRangeInfo` (indeterminate or 0..1). Replaces both `LinearProgressIndicator`s in
  `feature/home/HomeCards.kt` (`UpdateCard`), drawn in `onPrimaryContainer` on `surfaceContainerLowest` because the
  card is gold.

## 5. Empty and loading art

**New Bitto poses** (24x24, drawn on the existing Bitto canvas; exact pixels in the plan, Task 2):

| Pose | Drawing |
|---|---|
| `Searching` | Eyes glance right, right arm raised holding a magnifier (ink ring, cyan lens, gold handle) |
| `NoResults` | Flat eyes, small frown, arms lowered, an empty magnifier lying by the feet |
| `Offline` | Antenna spark off, dim eyes, flat mouth, a small cream cloud crossed by a red slash |
| `NoTeams` | Happy face, right arm out offering a red-and-cream ball |

`Bitto.all` grows from 6 to 10. `EmptyState` keeps one API (`pose`, title, body, optional action) and gets compact:
art 48dp (was 72), padding 16dp (was 24), gaps 8dp (was 12). Idle still bobs (2 frames, 600ms), static under
reduced motion.

**Every empty state and its pose:**

| Where | Text (unchanged) | Pose |
|---|---|---|
| Home search | No results for "…" | NoResults |
| Home teams row | Couldn't load teams / No teams yet | Error / NoTeams |
| Dex list | Nothing found | NoResults |
| Detail not found | Pokémon not found | NoResults |
| Detail Moves | Moves not announced yet / No moves in the data | Sleeping |
| Detail Moves filter | No moves match | NoResults |
| Detail Usage | No usage stats…, No tournament numbers yet | Sleeping |
| Detail Usage trend / teammates | Not enough data yet / Teammates arrive with Meta | Thinking / NoTeams |
| Detail Counters | Counters arrive with Meta data | Thinking |
| Regulation schedule | End date not announced yet | Sleeping |
| Stat tiers | No Pokémon match | NoResults |
| Teams | No teams yet / Teams couldn't be read | NoTeams / Error (unchanged) |
| Team editor | Team not found, Teams couldn't be read / Slot N is empty | Error (unchanged) / Searching |
| Meta tab (coming soon) | Meta stats arrive soon | Sleeping, with a status line clock glyph + "Arrives soon" |
| Design-system sample | You're offline | Offline |

`ComingSoonScreen` drops its 180dp rotated art box (a rotation also breaks the pixel grid) and becomes a centred
`EmptyState`. Its signature loses the drawable parameter.

**SkeletonBlock** steps through 4 frames: a lighter band one quarter of the block wide jumps one quarter to the right
every 150ms and wraps. Reduced motion: a static block with no band.

## 6. Compact density

### 6.1 Tokens (`core/designsystem/Tokens.kt`, new `object Dense`)

| Token | Value | Was | Used by |
|---|---|---|---|
| `cardPad` / `cardPadNarrow` | 12dp / 8dp | 16 / 12 | `PixelCard` (so `SectionCard`), `TeamCard` |
| `cardGap` | 8dp | 12 (`PixelCard`), 10 (`TeamCard`) | children inside a card |
| `headerGap` | 4dp | 8 | `SectionHeader` to its content |
| `rowMin` | 48dp | 56-60 | text and move list rows |
| `spriteRowMin` | 56dp | 64-72 | rows with a sprite |
| `listSprite` | 48dp | 56 | `PokemonListRow`, Home shelf and Continue-calc sprites |
| `chipTile` | 32dp | 40 | `PixelFilterChip` visible tile (touch target stays 48dp) |
| `iconTile` | 40dp | 44 | `PixelIconButton` visible tile (touch target stays 48dp) |
| `glyph` | 16dp | 16 | flat glyphs in text rows |
| `glyphButton` | 24dp | 32 / 24 mixed | glyphs inside icon buttons and search fields |
| `voxel` | 28dp | - | every in-screen voxel icon |
| `emptyArt` | 48dp | 72 | Bitto in `EmptyState` |
| `searchHeight` | 48dp min | 56 fixed | `PixelSearchBar` |
| `topBar` | 56dp | 64 (M3 default) | `PixelTopAppBar` `expandedHeight` |

Unchanged: screen padding (`screenPadding()`: 16dp, 12dp under 360dp), block-to-block gap `Spacing.md` (12dp),
48dp touch targets, body text 14sp minimum, Silkscreen chrome clamp 1.15x.

### 6.2 Chunky offenders found in the code, and the fix

| # | File | Today | Change |
|---|---|---|---|
| 1 | `feature/home/HomeCards.kt` `QuickTools` | 2x2 grid on phones, tiles ≥72dp, 32dp flat icons, `IntrinsicSize.Min` row | One row of 4 at every width, ≤64dp at font 1.0, voxel icons (§7) |
| 2 | `HomeCards.kt` `ContinueCalcCard` | 32dp flat calc icon, 56dp sprite, 104dp skeleton | 28dp voxel `calc`, 48dp sprite, 88dp skeleton |
| 3 | `HomeCards.kt` `UpdateCard` | M3 progress bars, Material icons | `PixelProgressBar`, voxel `app`, glyph close |
| 4 | `components/PixelSurface.kt` `PixelCard` | 16dp padding (12 narrow), 12dp gaps | `Dense.cardPad`/`cardPadNarrow`, `Dense.cardGap` |
| 5 | `components/TeamCard.kt` | 14dp padding, 10dp gaps | `Dense.cardPad`, `Dense.cardGap` |
| 6 | `components/EmptyState.kt` | 72dp art, 24dp padding, 12dp gaps | 48dp art, 16dp padding, 8dp gaps |
| 7 | `feature/placeholder/ComingSoonScreen.kt` | 180dp rotated art block, headlineMedium | Centred `EmptyState` |
| 8 | `components/PokemonListRow.kt` | 72dp rows, 56dp sprite, 8dp vertical padding | 56dp rows, 48dp sprite, 4dp padding |
| 9 | `components/PixelSearchBar.kt` | 56dp fixed, 32dp glyph | 48dp minimum (grows with large text), 24dp glyph |
| 10 | `components/PixelButton.kt` `PixelIconButton` | 44dp tile, 32dp glyph | 40dp tile, 24dp glyph |
| 11 | `PixelButton.kt` `PixelButton` | 14dp vertical padding | 8dp (height still ≥48dp) |
| 12 | `components/PixelFilterChip.kt` | 40dp tile | 32dp tile |
| 13 | `components/PixelTopAppBar.kt` | 64dp bar | 56dp bar (the 52dp format toggle still fits) |
| 14 | `components/SectionHeader.kt` | 8dp below | 4dp below, optional voxel icon |
| 15 | `feature/dex/DexScreen.kt` `TextRow` | 56dp min, 10dp padding | 48dp min, 6dp padding; filter rows 12dp → 8dp top gap |
| 16 | `feature/dex/DetailScreen.kt` `Hero` | 120dp sprite, 12-16dp gaps, 16dp bottom | 96dp sprite, 8-12dp gaps, 12dp bottom |
| 17 | `feature/dex/DetailMoves.kt` | 40dp category disc, 22dp icon, 60dp rows; abilities rows 16dp padding | 32dp disc, 16dp glyph, 48dp rows; abilities 12dp padding, 48dp min |
| 18 | `feature/calc/CalcCards.kt` | 56dp species and move rows, 48dp sprite, M3 outlined +/- buttons | 48dp rows, 40dp sprite, `PixelIconButton` +/- and swap |
| 19 | `feature/calc/CalcResultCard.kt` `ResultCard` | 20dp padding (14 narrow), 10dp gaps | 16dp (12 narrow), 8dp gaps |
| 20 | `feature/settings/SettingsScreen.kt` | 16dp divider margins | 8dp |
| 21 | `feature/teams/TeamsScreen.kt`, `TeamEditorScreen.kt` | 10-12dp button gaps, 64dp editor sprite, 32dp plus glyph in slot tiles | 8dp gaps, 56dp sprite, 24dp glyph |
| 22 | `feature/speed/SpeedScreen.kt` `TierRow` | 64dp rows | 56dp rows (sprite stays 48dp: `tierNumbersBeside` is calibrated to it) |
| 23 | `feature/typechart/TypeChartScreen.kt` | 8dp row gaps between 48dp chip targets | 4dp (the targets already add 8dp of air around 32dp tiles) |

Calc's species name today is `maxLines = 1` with an ellipsis; it becomes a wrapping real name
(`breakAfterHyphen` + `realName`), per the no-ellipsis rule. Bottom sheets stay out of the density sweep, as in stage 1;
they only get their icon swaps.

## 7. Home quick tools

- One row of four tiles at every width, never 2x2. Tiles share the row width equally with 6dp gaps.
- Each tile: `PixelSurface` (card fill, Low depth), a 3dp accent band inside the top border, the voxel icon
  (`Dense.voxel`), and a one-word label below it: **Calc**, **Tiers**, **Teams**, **Types**. TalkBack hears the full
  names: "Damage calc", "Stat tiers", "Team builder", "Type chart".
- Height: about 60dp at font 1.0 on a 2.625x phone (never above 64dp at font 1.0); grows only by the label line at
  large text. Minimum 48dp touch target.
- **Measure and fallback:** inside `remember` (keys: tools, styles, tile width, density, measurer) measure each label
  in the style it renders with, stepping down: Silkscreen upper-case at 16, 14, 12 and 11sp, then Inter 12 bold
  sentence case. Use the first style whose widest label fits the tile's inner width; all four tiles share it. If neither fits (extreme font scales), tiles take their natural
  width and the row scrolls sideways: no wrap, no mid-word break, no ellipsis, still one row.
- Pure helper `quickToolFit(widestLabelPx, labelRoomPx): Pair<Int, Boolean>` (style index, scroll) with unit tests;
  `quickToolColumns` and its test are deleted.
- **Bottom-bar labels** step the same way: Silkscreen upper-case at 16, 14, 12 and 11sp (11sp is the floor), the
  first size whose widest label fits a slot with a 4dp gap either side; all five labels share it.

## 8. Night-mode glow-up

| Token (dark theme) | Today | Stage 2 |
|---|---|---|
| `background`, `surface`, `surfaceTint`, `inverseOnSurface` | `#121430` | `#0C0D26` (deeper ink) |
| `surfaceContainerLowest` | `#0B0C22` | `#07081C` |
| `onSurfaceVariant` (secondary text) | `#B8BBDA` | `#CACDEB` (brighter) |
| `PokiExtendedColors.cardEdge` (new) | - | `#5C64C0`; light: unspecified (no line) |
| `PokiExtendedColors.selectedGlow` (new) | - | `#FFE38A`; light: unspecified (no glow) |
| `values-night/themes.xml` window background | `#131318` | `#0C0D26` (no colour flash at launch) |

Cards stay `#262A58`, so the deeper page makes them stand out more.

Contrast on the new page and every dark surface (WCAG ratio, AA needs 4.5):
`onSurface #F6EEDA` 16.5 on the page, 9.6 on `surfaceContainerHighest`; `onSurfaceVariant #CACDEB` 12.2 on the page,
8.6 on cards, 7.1 on `surfaceContainerHighest`; gold `primary` 12.3 on the page; `tertiary #FF86B0` 4.9 at worst.
The glow is 15:1 against the page.

- **Top-edge highlight:** cards (`PixelCard`, so `SectionCard`, and `TeamCard`) draw a 1dp line in `cardEdge` just
  inside the 2dp top border, over the existing 3dp slab highlight. Hidden while pressed.
- **Selected glow:** selected items draw a hard 1dp ring in `selectedGlow` just outside their 2dp border, following the
  stepped corners. No blur. Applies to `PixelCard(selected = true)`, selected `PixelFilterChip`, selected
  `PixelIconButton` and the selected Team editor slot tile. Selection still also shows by fill and check icon, so it is
  never colour alone.
- "Brighter type colours" is read as text colours (the secondary text role); Pokémon type colours are unchanged.

## 9. Testing

Unit tests (JUnit, JVM):
- `PixelIcons.all` is 41 icons, each 16x16 with paths; `PixelArt.nearestScale` cases.
- Every `VoxelIcons.all` entry is a 24x24 vector with paths; every prism list rasterises to at least 4 colours
  including the ink outline; no two icons rasterise to the same grid.
- `Bitto.all` is 10 poses, each 24x24, all pairwise different.
- `Dense` keeps the touch-target and type rules (tiles ≤ 48dp, rows ≥ 48dp).
- Pure control helpers: switch knob position, slider value from a touch and thumb position (LTR and RTL, clamped),
  progress chunk stepping, skeleton band frames.
- `quickToolFit` picks the first fitting style and scrolls only when none fits.
- Dark-theme contrast: `onSurface` and `onSurfaceVariant` ≥ 4.5:1 on the page, cards and every surface container;
  glow tokens set in dark and unspecified in light.
- Guard: no `R.drawable.ic_` in `src/main/java`.
- All existing tests keep passing (some assertions move with the new values: dark surface colour, icon and pose counts).

Device captures (done by the controller, not part of the tasks): Home at 411dp/1.0, 320dp/1.3, landscape rail and dark;
one before/after per screen; Settings, Calc and the update card for the three controls; empty states; reduced motion.

## 10. Out of scope (later stages)

Tactile buttons, screen wipes, living sprites, haptics/sounds (stage 3); backdrops, type-tinted detail, app icon and
splash (stage 4). Bottom-sheet density. New data, screens or behaviour.
