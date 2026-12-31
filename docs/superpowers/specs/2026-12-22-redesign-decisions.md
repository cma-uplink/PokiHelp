> **Owner's answer, 22 Dec 2026:** "recommended for all, go". Every question below takes the option marked Recommend. The design itself lives outside the repo (read-only) at C:\Users\Administrator\Downloads\wardeko-redesign and is not committed.

# Wardeko redesign: study report

Code studied: branch `live-threats` (`cd1d544a`, then `4aeec4e9`), now merged into `main` as v0.15.0. Line numbers are from that code (CounterScreen.kt lines are about +34 at `4aeec4e9`). `ds/` = `core/designsystem/`; other paths under `app/src/main/java/app/pokihelp/`. Checked: all 28 icon grids match their SVGs; the design font equals `res/font/app_pixel.ttf`; type tints need no change.

## 0. Starting state

- Design folder: opened in full (535 files: README, START-PROMPT, CHANGE-NOTES, TOKENS, ICON-GRIDS, 61 icon SVGs, html, 240 png frames in light and dark). Nothing was missing or unreadable. The folder was not changed, copied or committed.
- Branch and version: `main` at `4d43baf9`, tagged `v0.15.0` (app version 0.15.0), pushed to GitHub on 22 Dec 2026. The studies read the same code on `live-threats` (`4aeec4e9`), which is now merged into main; the only extra change on main is the data refresh plus a test fix.
- Tests and build on main: 2244 unit tests, 0 failures; debug APK builds; lint 0 errors, 18 warnings, 4 hints (the same as before).
- No code has been changed for the redesign. Building starts on a new branch `redesign` from main, after your answers and your "go".

## 1. Screen map

| Frame(s) | Kotlin file(s) | Main composable(s) | Size |
|---|---|---|---|
| 00 c-tokens, c-found | ds/Color, Scales, Type, Tokens, Slab, PixelModifiers | colour schemes, `koScale`, `PokiTypography`, `pixelSurface` | L |
| 00 c-ctrl | ds/components (buttons, chip, segmented, tabs, switch, sliders, search, top bar); ui/PokiHelpAppUi | `PixelButton`, `PixelFilterChip`, `SegmentedControl`, `MainTopBar` | L |
| 00 c-data | ds/components PokemonListRow, MoveRow, StatBar, UsageBar, DataSourceLine, TeamCard; pro/ProUi; meta/BestUsageUi; teams/StatusTag | `SourceLine`, `BestSourceLine`, `StatusTag` | M |
| 00 c-surf | PixelSurface, CardStyle, SectionCard, PixelBottomSheet, EmptyState, mascot/*, teams/ActionSheet | `PixelCard`, `EmptyState`, `MascotSpot` | M |
| 00 c-more | no ds equivalent (search, ActionSheet, QuizCard, history, legal, export, `PickerField`) | new shared pieces | L |
| 00 c-nav, c-tools | PixelNavigationBar; art/VoxelIcons, VoxelArt, AppIcons; VoxelIcon (10 call files), `AppIcons[…]` (15) | `PixelNavigationBar`, `PixelNavigationRail`, `NavKey`, `AppIcons` | L |
| 01 20-calc-top, 21-mid | calc/CalcScreen, CalcResultCard, CalcCards, CalcExtrasUi | `CalcContent`, `ToolsRow`, `ResultCard`, `MetaSpeedRow`, `AttackerCard`, `ItemStrip` | L |
| 01 22-lower, 23-bottom, opened | calc/CalcCards, CalcExtrasUi, FieldPanel, CalcScreen | `DefenderCard`, `SpreadCard`, `FieldPanel`, `RollsList` | M |
| 01 24-reverse / 25-saved | calc/ReverseTab / SavedTab | `ReverseAnswer` / `SavedRow` | M / S |
| 01 26-stat-tiers | speed/SpeedScreen | `SpeedContent`, `TierRow`, `PinnedHeader` | M |
| 01 27-pro-tools | calc/CalcScreen, teams/ActionSheet | `CalcProTools` | S |
| 02 31/32 summary | teams/page/TeamPage, TeamCards, TeamTabs, SummaryTab; brainui/EditorBrainOverview | `TeamCards`, `TeamStrip`, `GradeCard`, `JobsCard` | L |
| 02 34/35 threats | page/ThreatsTab, ThreatsPart, FoesControl | `ThreatsTab`, `FoesControl` | M |
| 02 36 defense / 37 offense | page/DefenseTab, DefensePart, TypeTiles / OffenseTab | `TileGrid`, `CountCells` / `HitPips` | M |
| 02 38 speed | page/SpeedTab, FoesControl | `Conditions`, `SpeedRowView` | M |
| 02 39 damage | page/DamageTab | `Choice`, `Attacks`, `FoeSetSheet` | L |
| 02 40/41 editor | page/PokemonSheet, ds MoveRow, TeamEditorScreen | `PokemonSheetContent` | M |
| 03 01-home-top | home/HomeScreen, HomeCards; ui/PokiHelpAppUi | `HomeContent`, `MascotRow`, `TeamPager`, `HomeTools`, `barActions` | L |
| 03 02-mid / 03-bottom | home/HomeCards, HomeLogic | `MetaNowCard` (split) / `SeasonCard` | M / S |
| 04 10/11 dex list | dex/DexScreen; ds PokemonListRow, PixelTabRow | `DexContent` | L |
| 04 17 moves / 18 items | dex/DexScreen; ds MoveRow | `MoveRow` / `TextRow` | M / S |
| 04 12, 106, 107 Pokémon page | dex/DetailScreen, DetailTabs, DetailMoves, DetailLogic | `Hero`, `FormControl`, `ShinyToggle`, `StatsTab` | L |
| 04 14 / 15-16 / 54-55 | dex/DetailTabs, DetailScreen | `UsageTab` / `MatchupsTab`+`CountersTab` / `UsageTab`, `Hero` collapse | M / M / M–L |
| 05 74 / 76 / 77 tracker | tracker/TrackerScreen, TrackerMons, TrackerMatchups, TrackerLogBar, TrackerLayout, TrackerCards | `ResumeCard` / `BattleContent`, `LiveCard`, `LogBar` / `IdeasCard` | M / L / M |
| 06 50 usage, 51 movers | meta/MetaScreen, MetaUi, MetaLogic | `UsageRowItem`, `LiveSourceHeader`, `moverCard`, `Sparkline` | L |
| 06 52 teams / 53 watchlist | meta/MetaScreen, MetaUi / WatchlistUi; teams/TeamPicker | `EventCard` / `WatchCard`, `TeamChoiceRow` | M |
| 06 30 teams list | teams/TeamsScreen, TeamDataUi; ds TeamCard | `TeamCard`, `FolderHeader` | M |
| 07 60/61 / 62 settings | settings/SettingsScreen / CreditsSection | `SettingsContent` / `creditsItems` | L / M |
| 08 70 type chart | typechart/TypeChartScreen, TypeChartLogic | `TypeGrid`, `ResultsCard`, `MatrixRow` | L |
| 08 71 / 72-73 / 78 | teams/CounterScreen / pro/ProHubScreen / replay/ReplayScreen | `CounterContent` / `ProToolRow` / `InputCard` | S |
| 08 79 / 79c | prep/OptimizerScreen, PrepUi / MassCalcScreen | `SetHeader` / `MassRowCard` | M |
| 09 100, 100b, 100c search | home/HomeScreen, HomeViewModel, dex/SearchUi, ui/PokiHelpAppUi | new screen + route | L |
| 09 101 / 102 / 103 | dex/DexScreen / AbilityPage / ItemPage | `TextRow` / `AbilityPage` / `ItemContent` | S |
| 09 105 move | dex/DexScreen, DetailMoves | `MoveSheet`, `MoveSheetBody` | M |
| 10 110, 113 menus | page/TeamMenu, teams/ActionSheet | `ActionSheet` | S–M |
| 10 112 history | teams/history/HistoryScreen, TeamDiff | `VersionRow` | M |
| 10 115 / 116 | battle/PlannerScreen / MetaCheckScreen | `PlannerContent` / `MatchupCard` | M |
| 10 117, 136 | page/DefenseTab, TeamCards | `TypeSheet`, slot card | S |
| 10 118 / 119 | export/TeamSheetScreen / ranked/MatchStatsScreen | `Preview` / `MatchStatsContent` | M |
| 10 120 / 137 | page/TeamPage / PokemonPicker | `TeamBar` / `PokemonPicker` | S / L |
| 11 121 / 122 / 123 | weakness/MatchFinderScreen / brainui/BestSixScreen / collection/CollectionScreen | content composables | S–M / M / S–M |
| 11 124 KO odds | prep/KoOddsScreen, PrepLogic | `KoOddsContent` | L |
| 11 125, 138 / 126 | ranked/MatchLogScreen / SeasonsScreen | `MatchLogContent`, `MatchEditContent` / `SeasonsContent` | M–L / M |
| 11 127 drills | drills/DrillsScreen, QuizCard; core/domain/Quiz | `QuizCard` | M |
| 11 128 / 130-131 / 133 | pro/ProHubScreen / settings/LegalScreen / meta/MetaScreen | "Team sheet for" sheet / `LegalContent` / `EventCard` | S |
| 11 135 / 139 | teams/CounterScreen, FoesControl / prep/OptimizerScreen | `CounterContent` / `AddGoalSheet` | L / M–L |

Frames with no screen: none. New states only: pinned calc verdict, side switch, collapsing headers, Stat tiers bottom bar, search route.

**App screens and states with no frame:**
- Shell: side rail, Pro mode, disabled controls, focus ring, snackbar, skeleton, progress, format and help sheets, under 360 dp, transitions, 14 of 18 mascot poses.
- Calc: Pro calc, Compare on, hero accuracy/setter/warning lines, multi-hit and other inputs, Spread partners, pickers, speed sheet, Singles, Reverse edge cases, Saved empty.
- Stat tiers: pinned You row, My team, non-Speed stats, its sheets, empty states.
- Team page: drag, save failed, loading, Left to do, Find fixes, brain states, Handled threats, sheets, Speed member cards, Damage attack lists, editor Autofill on, Stat Points, Level card, Slot tips, foe's set.
- Home: update card, no team, error, loading, partial team, 6+ teams, other pick-ups, Smogon/live movers, Sample, no meta, season edge cases, mascot Quiet/Off.
- Search: no results, active filters, Open in Dex, Abilities/Items groups, Recent searches, cut count.
- Dex: unscrolled Moves/Items rows, Filters and Sort sheets, active filters, empty states, sort by Speed, wide list.
- Pokémon page: whole Moves tab, Usage loading/Tournament/Smogon, SP info, Upcoming, Mega notes, shiny, not found, sheets, 4-form species.
- Tracker: Set up, Team preview, Bo3, messages, small and 1.3× layouts, stale, ideas opened, sheets, Pro bar, foe KO.
- Meta: loading, problem, no match, Smogon header, Falling/New, live movers, Singles, Watchlist states, `TournamentScreen`.
- Teams list: empty, unreadable, error, sheets, no folders, wide grid.
- Settings: damaged-settings card, release updater, offline progress, license sheet.
- Tools: type chart picked/traced/Attacking/wide; Counters No teams; Replay review; Optimizer goals/plans; Vs the meta states.
- Folders 10/11: TeamDiff, Weakness, Tournament, BulkAdd, OwnedBuild screens; Best 6 running/result; Battle plan result; History compare; filled Match stats and log; Drills question/end/6 answers; KO odds turn 2; picker sheets; Match finder results.

## 2. Component map

**Shared components the design changes**
- Slab (PixelModifiers.kt:112, Slab.kt:23-27): one 3 dp inner edge, 1 dp highlight, one step; disabled = quiet tile.
- `PixelCard`/`CardStyle`: c8, hero band 5 dp, no night edge or glow.
- `PixelButton`/`PixelIconButton` 48 (compact 40), 20 dp icons. `PixelFilterChip` 40, c4, slab, Inter/% variants. `SegmentedControl` 48. `PixelTabRow` fixed tabs, fade.
- `PixelSwitch`, `PixelSlider`, `SpSlider`: teal. `StatBar`, `UsageBar`, `PixelProgressBar`, `BlockBar`: one teal bar.
- `KoVerdictBadge`: flat; chance outlined with %.
- Source lines `DataSourceLine`, `SourceLine` (ProUi.kt:102), `BestSourceLine` (BestUsageUi.kt:46), `LiveSourceHeader` (MetaUi.kt:258): two lines, credit is the link.
- `PokemonListRow`: 40 dp sprite, number column, column-head value, green owned tick. `MoveRow`: 48 dp one line with BP/Acc/PP.
- `PixelTopAppBar`/`MainTopBar`/`SubTopBar`; `PixelNavigationBar`/`Rail`/`NavKey`: lit/unlit icons, gold bar.
- `PixelBottomSheet` title + close; `ActionSheet` (teams/ActionSheet.kt): close, lines, chevron rule, red delete last; move into ds.
- `SectionHeader`/`SectionCard`; `EmptyState` (no own card); `MascotRow`/`MascotSpot`.
- `StatusTag` → ds `StatusBadge`. `TeamChoiceRow` → dropdown. `PickerField`, text fields: label above.
- `TeamCard`, `UsageRowItem`, `Sparkline`, `TourTeamRow`, `MetaHeader`, `HonestyNote`, `SpriteSlot`, `MultiplierBadge`, `ProToolRow`, `SetHeader`.
- `VoxelIcon`/`AppIcons` → theme-aware `AppIcon(meaning, size)`. Unchanged: `TypeChip`, `ConfidenceDots`, `DeltaText`, HP bar.

**New components**
- `AppIcon` + 28 grids (61 vectors) via `PixelArt.grid`; glyphs sliders, share, pencil, folder, more, external link.
- `GuessTag`; outlined KO badge; numberHero 28/32, numberMid, text-page styles; eyebrow group header; 40 dp card header and compact button.
- `BottomActionBar` (88 dp); collapsing headers (Pokémon page, editor, Dex row).
- Calc: `PinnedVerdict`, `SideSwitch`, `ItemSwapTable`, two-up expander. Team: `TeamStrip`, threat groups, `DefenseCell`, `StepBar`, grade box.
- Home: `MascotLine`, `HomeToolTile`, `LadderCard`, `TournamentWinnerCard`. Search/Dex: `GlobalSearchScreen`, tip chips, `DexControlRow` + column heads, `DexFiltersSheet`, `FormSwitch`, `AbilitiesCard`, `WhoBeatsCard`.
- Tracker: resume hero, who-first badge + calc row, fixed log bar. Meta: riser hero, mover row, source info sheet, 64 dp usage row.
- Settings group card; type matrix and picker tile; order chip; start state; tally strip; history day card; sticky KO bar; threat tile grid; collapsible set; quiz answer tile; picker filter sheet.

**Become unused**
- `VoxelArt.kt`, voxel prisms (keep colour ramps), `VoxelIcons.bag/calendar`, nav pedestal and scale helpers, `PokiNavAccents`, `navBorder`, `navPedestal`.
- `slabStep1/2`, `accentStep1/2`, `SlabDepth`, `depthForShadow`, `slabFill`, bevel/shadow paths; `cardEdge`, `selectedGlow` (Q6); `statBand` ramps; `Scenery.kt` (Q18); `DashedDivider` (Q14); `SpriteDisc`.
- Calc: `CalcTool.TIERS/COUNTERS`, chip `ToolsRow`, `SwapButton`, `ItemStrip`, `CardLabel`. Team: 3×2 grid, `tabRows` split, `CountCells`, Speed `foesLabel` tag.
- Home/Dex: inline Home search, `CountersTab`/`AbilitiesTab` tabs, `HiddenChip`, Dex chip bar, `MoveFilterChips`, `dexHeaderIsTight`, hero bands.
- Meta/tracker/settings/tools: usage row plan helpers, `ShareBar` in rows, `logBarFit` (Q80), calcs table (Q82), `DisabledRow`, license buttons, `typeAbbr`, matrix scroll. Folders: picker `AddFilterChip`, MatchFinder gold blank, quiz result row.

## 3. Conflicts

Kind: code, test, data (what the app really has), rules (owner or repo rule). "Qn" = question.

**Design system and shell**
- DS1 Light tokens: warning pair, merged slab/accent steps, new `value`, `track`. Color.kt:57-64. code.
- DS2 Dark tokens: outlineVariant, orange warning set, slabHi, lighter step. Color.kt:96,113-121; ColorSchemeTest:38. code, test.
- DS3 Dark `slabFill` ≠ `raisedFill`. Slab.kt:56. code.
- DS4 KO, multiplier and Speed Tie recoloured. Scales.kt:48-87. code.
- DS5 New scales break F2. ScalesTest (3). test, rules (Q3).
- DS6 Design fonts Roboto/Mono; app uses system faces (licensing). Type.kt:20-24. rules, no change.
- DS7 numberHero 28/32; new numberMid and text styles. Type.kt:61; TypographyTest:93. code, test.
- DS8 Eyebrows over 1.15×: html pixel 1.15×, code Inter 1.3×. Type.kt:94. code (Q15). Calc study thought 73ccb522 missing; ds study found it on lt-int.
- DS9 Slab model and 3 dp inner edge. Slab.kt; SlabTest (8), SlabDepthMappingTest, CardStyleTest. code, test (Q2).
- DS10 Disabled = quiet tile, not 45% alpha. PixelModifiers.kt:141. code.
- DS11 No 2 dp selection edge, no glow. F8; SelectionCueTest:17; NightGlowTest:36. rules, test (Q5, Q6).
- DS12 Larger controls undo the density pass. Tokens.kt:29,31; SelectionCueTest.switchKnobStaysSixteenDp; PixelControlsTest. code, test (Q1).
- DS13 Card c8, chip c4, band 5 dp. PixelSurface.kt:138; CardStyleTest.heroHasABand; F1. code, test, rules.
- DS14 Teal values; gold switch/slider, type-accent stat bars today. PixelSwitch.kt:70; StatBar.kt:20; F2. code, rules.
- DS15 Dashed = estimated vs `DashedDivider` in 36 files. rules (Q14).
- DS16 Backdrops gone. PokiHelpAppUi.kt:426; BackdropRoutesTest, SceneryTest. code, test (Q18).
- DS17 Header actions change. PokiHelpAppUi.kt:815-832; TopBarFitTest (4); F6. code, test (Q19).
- DS18 Sliders glyph vs F5 one icon per meaning. rules (Q12).
- DS19 Live line "Reg M-D": live data has no regulation. BestUsageUi.kt:44-48; MetaLogic.kt:113; BattleData.kt:106. data (Q16).
- DS20 Source strings pinned: SourceAttributionTest, LiveEverywhereTest, LiveUsageScreensTest (2), SharedPiecesTest. test.
- DS21 KO chance outlined vs filled. KoVerdictBadge.kt:64-66. code.
- DS22 Motion timings and 2 vs 3 mascot loops. Tokens.kt:54; MascotTimelineTest. code, test (Q21).
- DS23 Nav bar redrawn. PixelNavigationBar.kt:70-234; NavIconScaleTest, NavColorsTest, VoxelArtTest, AppIconsTest, HdTwinsTest, ShortcutIconTest. code, test.
- DS24 Icon sizes vs F5 voxel 28; button icons 16. DenseTokensTest.voxelIconsStayAboveGlyphSize. rules, test.
- DS25 Icon lookups are theme-blind. AppIcons; ProHubScreen.kt:101-116; PokiHelpAppUi.kt:968. code.
- DS26 No new Regulation icon. RegulationScreen.kt:35. code (Q9).
- DS27 html mascot 4 poses vs app 18. BittoFrames.kt. code (Q13).
- DS28 States drawn in cards; `EmptyState` has none. EmptyState.kt:63. code (Q20).
- DS29 Standard becomes taller than Pro; Pro undrawn. ProDensity.kt:284. code, rules (Q4).
- DS30 Fixed css heights vs 1.3× in every folder. PixelSurface.kt:175. rules (Q22).
- DS31 Search becomes a page; icon jumps to Home today. PokiHelpAppUi.kt:405,445; Shortcuts.kt:7. code (Q55, Q56).

**Calc**
- C1 Stat tiers/Counters move to Pro tools; routes differ. PokiHelpAppUi.kt:543-544; CalcScreen.kt:129. code (Q26).
- C2 Chip labels pinned. CalcControlsTest.toolsAndReverseChoicesReadPlainly:135. test.
- C3 Pro tools gated by `PREP_READY`. CalcScreen.kt:130. code (Q27).
- C4 Accuracy, setter and ability-warning lines not placed. CalcResultCard.kt:131-140. rules (Q32).
- C5 Speed row loses "· Ladder"; fallback lines needed. CalcExtrasUi.kt:332. rules (Q17).
- C6 New order and sticky parts; Compare position undefined. CalcScreen.kt:229-264. code (Q28).
- C7 Item swaps hidden with Defender. CalcScreen.kt:238. rules (Q29).
- C8 Hits, toggles, Foul Play, Mega lock, status reasons, set note not placed. CalcCards.kt:17-34,203-212,323; CalcExtrasUi.kt:180. rules; keep in panel.
- C9 Item · nature line under the name goes. CalcCards.kt:120. code, no data loss.
- C10 Swap always drawn; needs disabled look. CalcScreen.kt:242. code.
- C11 Terrains and Clear all one tap deeper. FieldPanel.kt:67. code.
- C12 Two Reverse plans vs one gold Use. ReverseCalc.kt:113-117. rules (Q31).
- C13 Pro calc undrawn. ProCalc.kt:94-189. code (Q30).
- C14 Compare-on and Save both gold. CalcScreen.kt:251-259. rules (Q33).
- C15 Speed row variants (priority, tie, Trick Room). CalcLogic.kt:456-465. code.
- C16 Inter chips vs `PixelFilterChip` pixel rule. SpeedTab.kt:75. code.

**Stat tiers**
- ST1 "No credit", yet pinned row shows live data. SpeedScreen.kt:446-448,715. rules (Q35).
- ST2 Pinned row and "Pick opponent" undefined with bottom bar. SpeedScreen.kt:249-257,610. code (Q36).
- ST3 One filter row vs Speed-only Modifiers and My team. SpeedScreen.kt:222-224,322. code.
- ST4 Zebra to lines. SpeedScreen.kt:513,679. code.

**Team page**
- TP1 One-row tabs and strip. TeamPageLogicTest (3 layout tests). test.
- TP2 Guard test needs pieces the design drops. TeamPageLogicTest.everyPieceOfTheOldEditorIsStillPlaced:98-106. test.
- TP3 Drag built for 3×2. TeamCards.kt:46-97. code (Q37).
- TP4 "To do" word becomes a mark. TeamCards.kt:131. rules (Q38).
- TP5 Left to do dropped. SummaryTab.kt:113-150. rules (Q39).
- TP6 Summary order; grade behind a flag. SummaryTab.kt:15-23; EditorBrainOverview.kt:75-96. code (Q40).
- TP7 Defense sort by most weak. DefensePart.kt:31; DefensePartTest. code, test (Q41).
- TP8 Defense 2 columns. TypeTilesTest. test.
- TP9 Ability note and Open rule dropped. DefenseTab.kt:27,37,71. rules (Q42).
- TP10 Offense steps; Guess row undrawn. OffenseTab.kt:15. code (Q44).
- TP11 Speed member cards dropped; Against moves. SpeedTab.kt:24,35-50. rules (Q45, Q46).
- TP12 Damage drops lists, notes, Open calc, Undo. DamageTab.kt:43-61. rules (Q47).
- TP13 Threat rows lose answer count and notes. ThreatsPart.kt:96; ThreatsTab.kt:17. rules (Q43).
- TP14 "Top 20" loses its Smogon label. FoesControl.kt:49-55. rules (Q17).
- TP15 Summary credit needs a url. SummaryPart.kt:68; LiveThreatsTest:305. code.
- TP16 Editor credit needs live flag/url/date; must not fetch. TeamEditorScreen.kt:173; LiveEverywhereTest. code, test.
- TP17 Per-move errors need per-move `breaksIn`. PokemonSheet.kt:103; SummaryPartTest. code.
- TP18 Autofill drawn as text. PokemonSheet.kt:78. code (Q48).
- TP19 Scrolled strip tiles 40 dp. TeamCards.kt:150. rules.

**Home**
- H1 Fixed mascot line vs mascot spec. MascotRow.kt:43; living-mascot spec :64-92. rules (Q50, Q51).
- H2 Tournament Limitless source not in `MetaNow`. HomeLogic.kt:154-188. data, code.
- H3 Smogon movers undrawn. HomeCards.kt:464. rules (Q53).
- H4 Glance source outside the card. HomeCards.kt:315; HomeViewModelTest.theSmogonGlanceNamesItsSourceToo. rules (Q17).
- H5 44 px lines. HomeCards.kt:164. rules (Q52).
- H6 Tool tiles Inter, "Tracker". HomeToolsTest (2). test (Q54).
- H7 Pips, season bar leave gold. HomeCards.kt:245. code.
- H8 Meta-now titles. HomeLogicTest.theMoversSay…. test.

**Dex and Pokémon page**
- D1 One control row; sort two taps on wide. DexScreen.kt:127,238-266; DexSmallLayoutTest. code, test (Q61-Q63).
- D2 Control row hides, tabs stay. DexScreen.kt:124,277; DexHeaderScrollsTest (3). code, test.
- D3 "BST" head; Speed sort needs "Spe". DexScreen.kt:307. code.
- D4 `PokemonListRow` change ripples app-wide. PokemonListRow.kt:64,130. code.
- D5 Owned gold to green. PokemonListRow.kt:130. rules (Q67).
- D6 Number position: before name in 123 and code, after types in 137. PokemonListRow.kt ~90. code; frames disagree (Q66).
- D7 Full item text vs 2-line cap. DexScreen.kt:418. code.
- D8 `DEX_HELP` describes old bar. SearchUi.kt:145. code (Q65).
- D9 6 tabs to 4. DetailLogic.kt:34-36. code (Q68).
- D10 Abilities lose tap cue. DetailMoves.kt:301-314. rules (Q69).
- D11 Two move sheets; search opens a page. DexScreen.kt:448-463; DetailMoves.kt:391-417. code (Q60, Q78).
- D12 Collapsing header vs shared elements. DetailScreen.kt:199,290. code (Q75).
- D13 Name placement; Mega title differs 12 vs 107. DetailScreen.kt:280-310. code.
- D14 Two-type bands to flat tint. DetailScreen.kt:249. code (Q76).
- D15 "Champions legal" loses chip. DetailScreen.kt:349. code.
- D16 Hidden without eye icon. AbilityPage.kt:53. rules (Q79).
- D17 Tatsugiri 4 forms don't fit. DetailLogic.kt:135. data (Q74).
- D18 Smogon Usage pieces dropped. DetailTabs.kt:183-206; DetailLogicTest:149. rules (Q70).
- D19 "In full" vs silent caps. DetailTabs.kt:202. code (Q71).
- D20 "Without percentages" above shares. MetaScreen.kt:89. data (Q72).
- D21 Per-species Smogon while live. DetailLogic.kt ~262; LiveUsageScreensTest.detailShowsSmogonUntilLiveSetsArrive. rules (Q73).

**Search**
- S1 Recent searches dropped. SearchUi.kt:120-142. rules (Q57).
- S2 Groups lose "· 20 of 64". HomeScreen.kt:359; HomeViewModelTest.filteredCountShowsHowManyWereCut. test (Q59).
- S3 Pokémon rows with number/BST in 100, without in 100c. code; frames disagree (Q58).
- S4 Search state in `HomeViewModel`; Open in Dex must stay. PokiHelpAppUi.kt:519. code, test.

**Battle tracker**
- BT1 Log bar fixed, reordered, wide Next. TrackerLayout.kt:41-79; TrackerLayoutTest (3). code, test (Q80).
- BT2 No longer fits at 411. TrackerLayoutTest (2). test (Q81).
- BT3 Calc rows; foe KO, stale, table undrawn. TrackerMatchups.kt:111-237. code (Q82, Q83).
- BT4 Theirs/Yours prefix and confidence word dropped. TrackerMons.kt:215,332. rules (Q84).
- BT5 Advisor note behind info vs "always shown". TrackerCards.kt:36-61; ProUi.kt:121. rules (Q85).
- BT6 Mascot inside resume card. TrackerScreen.kt:200,247. code (Q86).
- BT7 Field tile 36 dp. TrackerScreen.kt:562. rules.

**Meta and Teams list**
- M1 Usage row drops share, bar, trend; shown % is the item's. MetaUi.kt:139-168. rules (Q91).
- M2 Item and move need unloaded sets. MetaRepository.kt:162-177; WatchlistUi.kt:80. data (Q89).
- M3 No look for rows without sets. README. data (Q90).
- M4 Two-line header + info button. MetaUi.kt:258-291; LiveUsageScreensTest (2). test (Q95).
- M5 Fixed vs scrolling tabs. MetaScreen.kt:141. code.
- M6 Live movers have no % or trend. RankSnapshots.kt:16. data (Q92).
- M7 Sparkline always shown. MetaLogic.kt:137. code (Q93).
- M8 Chevron on Teams header, not Movers. MetaUi.kt:208. code; frames disagree (Q95).
- M9 Six sprites don't fit 360. MetaUi.kt:307. code (Q98).
- M10 Watchlist drops value, trend, tag, rule. WatchlistUi.kt:112,142. rules (Q96).
- M11 Dropdown vs chips (119 draws chips). TeamPicker.kt:41. code (Q97).
- M12 Answer as glyph text; "No answer" undrawn. WatchlistUi.kt:152. code.
- M13 "+" tiles look tappable (30, 128). TeamCard.kt:42; ProHubScreen.kt:124. code (Q100).
- M14 Crown for Best 6; Inter folders. TeamsScreen.kt:208. code.
- M15 Event buttons both white; copy under 48. MetaScreen.kt:333-351. rules (Q99).

**Settings**
- SE1 Offline status loses glyph. SettingsScreen.kt:240. rules (Q101).
- SE2 Coming-later merged; "Credits" title. SettingsScreen.kt:187-191. code.
- SE3 2 license rows vs 4 groups. CreditsSection.kt:81. data (Q104).
- SE4 Questions URL as link via constants. CreditsSection.kt:54; NoticesTest. test (Q103).
- SE5 Material typography: every row restyles. code.
- SE6 Release updater undrawn. SettingsScreen.kt:283. code (Q102).

**Tools**
- T1 Matrix cells 17-20 dp. TypeChartScreen.kt:99-105. rules (Q106).
- T2 Picker 4 columns don't fit. TypeChartLogicTest.pickerColumnsNeverCutAName. test (Q105).
- T3 Optimizer frame lacks source; it stays. OptimizerScreen.kt:200; ToolSourcesTest. rules, test.
- T4 Two gold Optimizer buttons. OptimizerScreen.kt:197,212. rules (Q108).
- T5 Order chips 44 dp at 360. OptimizerScreen.kt:203. rules.
- T6 Vs the meta drops move and %. MassCalcScreen.kt:175-179. rules (Q109, Q110).
- T7 Vs the meta drops notes. MassCalcScreen.kt:145; ToolSourcesTest. rules, test (Q111).
- T8 Badges can't share a line at 360. MassCalcScreen.kt:186. code.
- T9 Replay layout and idle mascot. ReplayScreen.kt:145,186. code.
- T10 Counters start state. CounterScreen.kt:437. code.

**Folders 10 and 11**
- X1 Add goal drops source and set note. OptimizerScreen.kt ~360; ToolSourcesTest. rules, test (Q113).
- X2 "Most used set" on live. FoesControl.kt:65; LiveEverywhereTest:203, LiveThreatsTest, TeamPartsTest. data, test (Q114).
- X3 Closed set hides source. CounterScreen.kt ~520. rules (Q114).
- X4 Picker source behind info. PokemonPicker.kt ~200. rules (Q115).
- X5 Best fit always pinned. PokemonPicker.kt ~170. code (Q116).
- X6 Order moves into undrawn sheet. PokemonPicker.kt. code (Q117).
- X7 Legal apostrophes, H1. LegalPagesTest.assetsMatchDocs. test (Q120).
- X8 Paper shorter than A4. SheetLayout.kt:42. code, illustrative.
- X9 Placeholders in 120, 135, 139. README. data.
- X10 History tags dropped; time split. TeamDiff.kt:92; TeamDiffTest. rules, test (Q119, Q121).
- X11 Type sheet note, Immune dropped. DefenseTab.kt:43-88. rules (Q122).
- X12 Outspeed chip speed no room. OptimizerScreen.kt:284. rules.
- X13 Drills credit moves (allowed). code.
- X14 Season text split. SeasonsTest:87. test (Q119).
- X15 KO odds text split. PrepLogicTest:85. test (Q119).
- X16 Match edit labels moved. MatchLogScreen.kt. code.
- X17 Quiz 4 vs 6 answers. Quiz.kt. data (Q118).
- X18 Quiz words and edges. QuizCard.kt. code (Q118).
- X19 Plan empty text shorter. PlannerViewModel.kt:53. code (Q127).
- X20 Tally order vs card order. BattleLogicTest. code.
- X21 Best 6 two primaries. rules (Q123).
- X22 Compare 2 items toggle vs button. CounterScreen.kt ~600. code (Q124).
- X23 Full-name line trigger. MetaLogic.kt:181. code (Q125).
- X24 KO result sticky; Turn 2 folds. KoOddsScreen.kt. code (Q126).

**Tests that pin the old look** (change on purpose, report each):
- Design system: ColorSchemeTest.alphaColorsAreConvertedFromRrggbbaa; SlabTest (8); SlabDepthMappingTest; CardStyleTest (2); ContrastTest.slabSideStaysOffThePage; ScalesTest (3); TypographyTest; SelectionCueTest (knob; edge only if Q5 b); NightGlowTest; PixelControlsTest (2); FinalFixFitTest bars; DenseTokensTest.voxelIconsStayAboveGlyphSize; MascotTimelineTest (3).
- Shell/icons: NavIconScaleTest (3); NavColorsTest (2); VoxelArtTest; AppIconsTest (5); HdTwinsTest; FieldIconsTest; ShortcutIconTest; TopBarFitTest (4); BackdropRoutesTest; SceneryTest; ArtPreviewTest.
- Source line: SourceAttributionTest; LiveUsageScreensTest.liveHeaderShowsTheVerbatimCredit, liveCreditFitsTwoLinesOnASmallPhone; SharedPiecesTest.onlyTheClosedPlainSourceIsACaption.
- Screens: CalcControlsTest.toolsAndReverseChoicesReadPlainly; TeamPageLogicTest (3 layout); TypeTilesTest; HomeToolsTest (2); HomeViewModelTest search tests; HomeLogicTest titles; DexSmallLayoutTest; DexHeaderScrollsTest (3); TrackerLayoutTest (5+); UsageRowFitTest (2); TypeChartLogicTest.pickerColumnsNeverCutAName; SeasonsTest, PrepLogicTest, TeamDiffTest (per Q119).
- Guards to keep green unchanged: everyPieceOfTheOldEditorIsStillPlaced, everythingTheOldEditorHeldIsInAMenu, NoticesTest, LegalPagesTest, ToolSourcesTest, LiveEverywhereTest, LiveThreatsTest, TeamPartsTest, ProHubTest, BattleLogicTest, OfflineStatusTest.

## 4. Plan

Rules: new branch; one phase at a time; stop after each with what changed, what differs and why, tests changed, open items; tests + debug build pass; compare 411 dp light/dark, 360 dp, 1.3× (or say it wasn't checked); no merge, tag, release or version change unless asked; ask before any library.

| Phase | Main files | Tests changed on purpose | Risk | Blocked by |
|---|---|---|---|---|
| 1 Foundations | ds tokens, Slab, ProDensity; ds/components (controls, bars, badges, source line, cards, sheets, rows, nav, top bar, new pieces); ActionSheet; art icons; ui/PokiHelpAppUi; SourceAttribution | design-system, shell/icon, source-line groups | High: every control redraws; fit tests re-measure | Q1, Q2, Q3, Q4, Q5, Q7, Q16 |
| 2 Calc | calc/*, promode/ProCalc, speed/SpeedScreen | CalcControlsTest (1) | High: sticky verdict, undrawn states | Q28, Q30, Q36 |
| 3 Team page | teams/page/*, TeamEditorScreen, EditorBrainOverview | TeamPageLogicTest (3), TypeTilesTest | High: sticky strip, drag, credit plumbing | Q39, Q47 |
| 4 Home | home/*, MascotRow, Seasons, search route | HomeToolsTest, HomeViewModelTest search, HomeLogicTest | Medium–High: new route, mascot rules | Q50, Q51, Q53, Q55 |
| 5 Dex and Pokémon page | dex/DexScreen, Detail*, SearchUi | DexSmallLayoutTest, DexHeaderScrollsTest | High: collapsing header, tab merge | Q61, Q62, Q68, Q69, Q70, Q74 |
| 6 Battle tracker | tracker/* | TrackerLayoutTest (5+) | High: measured layout, undrawn stages | Q80, Q81, Q87 |
| 7 Meta and Teams list | meta/*, teams/TeamsScreen, TeamDataUi, TeamPicker, TeamCard | UsageRowFitTest, LiveUsageScreensTest (2); new once-a-day test | High: new data loading | Q89, Q90, Q91, Q92, Q95 |
| 8 Settings | settings/SettingsScreen, CreditsSection | none | Low–Medium: many rows | none |
| 9 Tools | typechart/*, CounterScreen, ProHubScreen, ReplayScreen, prep/* | TypeChartLogicTest (1) | Medium–High: chart fit | Q105 |
| 10 Folders 09/10/11 | search page, dex pages, TeamMenu, PokemonPicker, history, battle, export, ranked, weakness, BestSix, collection, KoOdds, drills, LegalScreen, CounterScreen, Optimizer add goal | HomeViewModelTest.filteredCount…, SeasonsTest, PrepLogicTest, TeamDiffTest | High: picker, KO odds, live labels | Q113, Q114, Q115, Q117, Q118, Q126 |

## 5. Questions

### General and shell

**Q1.** Controls grow (chip 40, button 48/compact 40, segmented 48, switch 44×26); screens get taller.
(a) adopt. (b) keep compact.
Recommend (a): frames are measured at these sizes. (b) frames never match. **BLOCKING (phase 1)**

**Q2.** Slab: one 3 dp inner edge, 1 dp highlight, one step colour.
(a) replace today's diagonal slab. (b) recolour only.
Recommend (a): it is the design; slab tests rewritten. (b) keeps today's look. **BLOCKING (phase 1)**

**Q3.** New KO/multiplier colours break F2 "strongest most saturated".
(a) take them; F2 becomes "strongest has most contrast; OHKO and ×4 the only solid reds". (b) tune colours to F2.
Recommend (a): ink stays ≥6:1. (b) not exact. **BLOCKING (phase 1)**

**Q4.** Pro mode is not drawn on any screen.
(a) Pro keeps compact controls and dense rows/sprites/gaps, with new colours, icons, slab. (b) Pro uses new sizes, tighter padding. (c) ask for a Pro frame.
Recommend (a): Pro stays denser, no new design. (b) Pro looks like standard. (c) delays phase 1. See Q30, Q88. **BLOCKING (phase 1; all phases)**

**Q5.** Design drops the 2 dp edge on selected chips/segments (F8).
(a) keep it. (b) gold + 1 dp border.
Recommend (a): else chips differ by colour only. (b) rewrites F8 and SelectionCueTest. **BLOCKING (phase 1)**

**Q6.** Dark frames show no glow and no card top edge.
(a) drop both. (b) keep.
Recommend (a): matches frames. (b) small mismatch.

**Q7.** Side rail on wide screens is not drawn.
(a) same keys as the bar: lit icon, gold bar under it, 2+1 dp inner trim. (b) vertical gold bar at the edge.
Recommend (a): one `NavKey` for both. (b) differs from the bar. **BLOCKING (phase 1)**

**Q8.** Wide layouts (two-per-row grids, type chart side by side, Dex 2 columns) are not drawn.
(a) keep them. (b) one column.
Recommend (a): no loss. (b) wastes tablet width.

**Q9.** No new Regulation icon.
(a) ask for one more 16-px icon. (b) calendar glyph. (c) none.
Recommend (a): one style. (b) mixed styles. (c) icon test must allow none.

**Q10.** One-colour tab glyphs in buttons ("Open calc") have no new drawing.
(a) keep as utility glyphs. (b) coloured nav icons at 20 dp.
Recommend (a): design shows none in buttons. (b) colour noise.

**Q11.** Launcher shortcut icons.
(a) regenerate from new nav icons. (b) keep voxel ones.
Recommend (a): in step. (b) two voxel icons kept for shortcuts only.

**Q12.** Home Settings is a sliders glyph, not the gear (F5).
(a) sliders as a header glyph. (b) gear at 24 dp.
Recommend (a): matches frame. (b) keeps F5 strict.

**Q13.** html mascot is 4 simple drawings; app has 18 poses.
(a) keep app frames. (b) replace.
Recommend (a): html art is a stand-in. (b) 14 poses to redraw.

**Q14.** Dashed means "estimated", but `DashedDivider` is in 36 files.
(a) solid line or space; dashes only for guesses. (b) keep.
Recommend (a): one meaning. (b) dashes mean two things.

**Q15.** Eyebrows above 1.15×: html pixel 1.15×, code Inter 1.3×.
(a) keep code. (b) cap at 1.15×.
Recommend (a): matches c-found and F3. (b) smaller labels.

**Q16.** Live credit line 2 reads "Doubles · Reg M-D · updated …"; live data has no regulation.
(a) "Doubles · updated 22 Dec 2026". (b) app's regulation, labelled as the app's. (c) as drawn.
Recommend (a): no unsourced claim. (b)/(c) may name the wrong regulation. Credit stays verbatim as the link in all. **BLOCKING (phase 1)**

**Q17.** Where only the live credit is drawn (calc, glance, Against, Summary, editor, Usage), what shows on fallback?
(a) Smogon line or Sample tag in the same spot; pickers read "Top 20". (b) long picker labels.
Recommend (a): one named source. (b) cramped.

**Q18.** Tab backdrops appear in no frame.
(a) remove (Scenery tests go). (b) keep.
Recommend (a): notes remove them. (b) mismatch.

**Q19.** Teams header gets "More".
(a) add it (max two + More, F6) with today's More sheet. (b) keep header.
Recommend (a). (b) loses the drawn menu.

**Q20.** Empty/error/offline drawn inside cards.
(a) `EmptyState` without its own card. (b) built-in card.
Recommend (a): no card in a card. (b) double frames.

**Q21.** Motion timings.
(a) design table (200 ms glide, instant tab gold + fade, 250/200 ms sheet, mascot twice). (b) today's stepped timings.
Recommend (a); MascotTimelineTest 3→2. (b) differs from design.

**Q22.** Fixed heights at 1.3× (verdict 80, tiles 60/48, strip 72, rows 48/56/64/72, picker 44, quiz 56, bar 88).
(a) all minimums; chart rows scale. (b) fixed, smaller text.
Recommend (a): 1.3× rule; code uses minimums. (b) clips. Mascot line: Q51.

**Q23.** Loading, error, offline, empty states mostly undrawn (e.g. Home update card, no team, error, skeleton, 6+ teams). Grey bars are not a loading style.
(a) restyle today's states with new tokens (keep skeleton; `EmptyState`); show pictures per phase. (b) wait for frames.
Recommend (a). (b) blocks phases. See Q40, Q87, Q112.

**Q24.** Singles has no frames.
(a) same layouts, Doubles-only parts hidden as today; credit says "Singles". (b) wait.
Recommend (a): no conflict found. (b) Singles unchecked.

**Q25.** One release or steps?
(a) one redesign release after all phases. (b) a release after groups of phases.
Recommend (a), with a beta/debug APK per phase for review: one consistent look; search and Dex rows depend on each other. (b) mixed old and new screens.

### Calc

**Q26.** Stat tiers and Counters move from chips to Pro tools (one more tap).
(a) accept; keep today's routes. (b) accept; route like prep tools. (c) keep chips.
Recommend (a): back stack unchanged. (b) changes back stack. (c) breaks the 3-way control.

**Q27.** Pro tools shows only with `PREP_READY`.
(a) always show; gate the 3 prep rows. (b) keep gate.
Recommend (a). (b) can hide Stat tiers and Counters.

**Q28.** Compare card with the pinned verdict.
(a) under the switch; verdict shows B. (b) verdict shows A vs B. (c) Compare replaces hero.
Recommend (a). (b) new layout. (c) hides the result. **BLOCKING (phase 2)**

**Q29.** Item swaps hidden with Defender.
(a) always show. (b) Attacker only.
Recommend (a): shown today. (b) hides a row.

**Q30.** Pro calc.
(a) keep Pro cards (16 rolls) restyled + side switch, no pinned verdict. (b) pinned verdict, rolls when expanded. (c) both.
Recommend (a): least change. (b)/(c) new layouts. **BLOCKING (phase 2)**

**Q31.** Reverse has up to two plans; design shows one gold Use.
(a) first gold, second secondary. (b) one plan. (c) both secondary.
Recommend (a). (b) drops info. (c) against design. Confirm badges ✓ Survives / ✓ KOs / Not yet / ⚠ Not possible.

**Q32.** Accuracy, setter and ability-warning lines not drawn.
(a) in the expanded hero; ⚠ on pinned verdict. (b) expanded only.
Recommend (a). (b) warning hidden while pinned.

**Q33.** Compare-on gold beside gold Save.
(a) both gold looks. (b) Compare-on teal; only Save gold.
Recommend (b): one gold. (a) two golds.

**Q34.** "Pro tools" turns into an icon at 360 dp and 1.3×.
(a) whenever the label doesn't fit. (b) only at 360 dp.
Recommend (a). (b) clips at 1.3×.

### Stat tiers

**Q35.** Pinned Pokémon shows live data, but notes say no credit.
(a) credit under pinned row or in bottom bar. (b) Adjust sheet only.
Recommend (a): policy. (b) today's gap.

**Q36.** Stat tiers with a pinned Pokémon.
(a) You row sticky under the column head; bar shows Change · Adjust · Unpin; My team keeps "Pick opponent". (b) pinned row in the bottom bar.
Recommend (a): lines up with the table. (b) splits reference from numbers. **BLOCKING (phase 2)**

### Team page

**Q37.** Drag-to-swap in a one-row strip.
(a) drag along 6 columns + TalkBack. (b) menu reorder.
Recommend (a). (b) loses a gesture.

**Q38.** Strip mark without the word "To do".
(a) mark; word in TalkBack; count in grade. (b) word under name.
Recommend (a): no room. (b) follows your symbol+word rule literally.

**Q39.** Summary "Left to do" card not drawn.
(a) keep before Score details, styled like Jobs. (b) open from "Not final" as a sheet. (c) drop.
Recommend (a). (b) extra tap. (c) drops a feature; guard test fails. **BLOCKING (phase 3)**

**Q40.** Grade card with brain flag off, loading or unavailable.
(a) grade shows its state line in place; flag off puts headlines first. (b) headlines always first.
Recommend (a): keeps design order.

**Q41.** Defense sorts other types by most weak.
(a) sort; update test. (b) keep type order.
Recommend (b): cells "always in the same place". (a) logic change.

**Q42.** Defense drops the ability note and Open rule (also 136).
(a) muted line under the grid. (b) rule into "?" help.
Recommend (a): nothing hidden. (b) one tap away.

**Q43.** Handled threats, answer counts, onlyAnswer and assumed lines not drawn.
(a) "✓ Handled" group with counts; lines under headline. (b) collapsed handled row.
Recommend (a). (b) hides duels.

**Q44.** Offense steps with under 6 Pokémon.
(a) always 6; Guess row stays. (b) per member.
Recommend (a): comparable bars.

**Q45.** Speed member cards not drawn.
(a) keep after Speed order. (b) drop.
Recommend (a). (b) loses "moves before".

**Q46.** Against sits differently per tab.
(a) one place under the headline, credit below. (b) per tab.
Recommend (a): consistent. (b) matches frames.

**Q47.** Damage drops attack lists, speed sentence, setters, notes, Open calc, Undo.
(a) keep all after Foe set; Undo beside Change set. (b) keep only Open calc.
Recommend (a). (b) removes main content; guard test fails. **BLOCKING (phase 3)**

**Q48.** Editor Autofill when enabled is not drawn.
(a) button when enabled, text when not. (b) always a button.
Recommend (a): matches the note.

**Q49.** Stat Points, Level stats, Slot tips not drawn.
(a) keep after Moves, today's order. (b) other.
Recommend (a).

### Home

**Q50.** What fills the 48 dp mascot line when Wardeko is quiet?
(a) mascot alone. (b) a standing line. (c) collapse.
Recommend (a). (b) bubble never closes. (c) page jumps. **BLOCKING (phase 4)**

**Q51.** Mascot line under Off/Pro and when text wraps at 1.3×.
(a) Off/Pro remove it; row grows (min 48). (b) remove; lines kept short, fixed 48.
Recommend (a): no clipping. (b) every line re-checked. **BLOCKING (phase 4)**

**Q52.** Glance rows 44 dp in html, 48 by rule.
(a) 48. (b) 44.
Recommend (a): touch rule.

**Q53.** Meta now on Smogon fallback (movers, bars, trend, warning).
(a) ladder card layout titled "Biggest movers", % + trend, Smogon line. (b) tournament card only.
Recommend (a). (b) drops info. **BLOCKING (phase 4)**

**Q54.** Tile says "Tracker"; today "Battle tracker".
(a) short on tile, full for TalkBack. (b) full.
Recommend (a); update HomeToolsTest. (b) may wrap.

### Search

**Q55.** Where search lives.
(a) full-screen route without bottom bar, from every tab's icon; built in phase 4, restyled in 10. (b) stays in Home.
Recommend (a): as drawn. (b) keeps "jump to Home". **BLOCKING (phase 4)**

**Q56.** Launcher "Search" opens the Dex today.
(a) open the search page. (b) keep Dex.
Recommend (a): one entry.

**Q57.** Recent searches not drawn.
(a) keep under Recent Pokémon. (b) drop.
Recommend (a). (b) loses a feature.

**Q58.** Pokémon rows with (100) or without (100c) number/BST.
(a) with. (b) without.
Recommend (a): one Dex row.

**Q59.** Undrawn groups (Abilities, Items, "Pokémon with X", Open in Dex, filters, cut count, no results).
(a) keep all; "POKÉMON 20 of 64". (b) drawn only.
Recommend (a). (b) drops results.

**Q60.** Move from search: page today, sheet in 105.
(a) Dex sheet over search. (b) page.
Recommend (a): back stays in search.

### Dex and Pokémon page

**Q61.** Dex Filters sheet not drawn.
(a) reuse today's narrow sheet, restyled; Sort separate. (b) one inline sheet.
Recommend (a): exists, tested. (b) new design. **BLOCKING (phase 5)**

**Q62.** Where active filters show.
(a) chip row under controls; "Filters: 2". (b) sheet only.
Recommend (a). (b) hides why rows are missing. **BLOCKING (phase 5)**

**Q63.** Wide screens: one control row or today's bars?
(a) one row. (b) bars.
Recommend (a): simpler. (b) one-tap sort.

**Q64.** Unscrolled Moves/Items rows not drawn.
(a) Moves search + Filters; Items, Abilities search only. (b) other.
Recommend (a).

**Q65.** Dex "?" on every tab (frames) or Pokémon only?
(a) Pokémon only, text rewritten. (b) all tabs.
Recommend (a) unless you supply text.

**Q66.** Number before name (123) or after types (137)?
(a) before. (b) after.
Recommend (a).

**Q67.** Owned badge gold to green.
(a) everywhere. (b) picker only.
Recommend (a): gold = selection.

**Q68.** 6 tabs to 4: Counters into Matchups, Abilities a card on Stats. No links use those tabs.
(a) as drawn. (b) keep 6.
Recommend (a): nothing dropped. (b) scrolling tabs stay. **BLOCKING (phase 5)**

**Q69.** Abilities card rows tappable?
(a) yes, with chevron. (b) text only.
Recommend (a). (b) loses the path to the Ability page. **BLOCKING (phase 5)**

**Q70.** Smogon Usage tab (%, summary, trend, chart, spreads, teammates).
(a) keep all below Moves. (b) live frame only.
Recommend (a). (b) drops info. **BLOCKING (phase 5)**

**Q71.** "Moves in full" vs today's caps.
(a) all moves; items 6 + Other. (b) keep caps.
Recommend (a).

**Q72.** "Without percentages" note sits above shares.
(a) reword to "Ladder rank only, no usage %. Shares below are each set's share." (b) separate line as today.
Recommend (a).

**Q73.** Unranked Pokémon while live is on.
(a) live credit + "Not in the live top list". (b) per-Pokémon Smogon.
Recommend (a): whole fallback. (b) mixes sources.

**Q74.** Tatsugiri's 4 forms at 360 dp / 1.3×.
(a) forms take their own row when needed. (b) one row, shortened.
Recommend (a). (b) cuts names. **BLOCKING (phase 5)**

**Q75.** Collapsing header with pinned tabs.
(a) build it; reduced motion snaps. (b) scroll away.
Recommend (a); shared elements must land.

**Q76.** Two-type bands to flat tint.
(a) flat. (b) bands.
Recommend (a).

**Q77.** Pokémon Moves tab not drawn.
(a) like the Dex moves list. (b) today's chips.
Recommend (a): one pattern.

**Q78.** Two move sheets.
(a) merge; Priority, Target, notes as small lines. (b) keep two.
Recommend (a). Dropping extras loses info.

**Q79.** Hidden ability without eye icon.
(a) keep icon + word. (b) word.
Recommend (a): symbol + word.

### Battle tracker

**Q80.** Log bar fixed at 6 with wide gold Next.
(a) always 6. (b) design order; tablets keep Ability and Fainted.
Recommend (b). (a) hides tiles on tablets. Tests change either way. **BLOCKING (phase 6)**

**Q81.** Battle no longer fits at 411 dp.
(a) accept scrolling; update fit tests. (b) compact cells.
Recommend (a): 77 scrolls on purpose. **BLOCKING (phase 6)**

**Q82.** Small phones and 1.3×.
(a) list tiles; new calc rows everywhere; drop table. (b) keep both.
Recommend (a).

**Q83.** Both sides can KO.
(a) two badges on line 1, wrap if needed; "charges first" under its line. (b) other.
Recommend (a).

**Q84.** Confidence word dropped.
(a) drop; TalkBack keeps it. (b) keep.
Recommend (a).

**Q85.** Advisor limits behind an info button ("always visible" rule).
(a) as designed; full note in the sheet. (b) keep visible.
Recommend (a), but it changes your rule: confirm.

**Q86.** Resume hero for other stages.
(a) "Team preview" or "Game 2 · Turn 3", sprites, mascot. (b) battle only.
Recommend (a).

**Q87.** Set up and Team preview have no frames.
(a) restyle with existing patterns. (b) wait.
Recommend (a). (b) blocks the phase. **BLOCKING (phase 6)**

**Q88.** Pro quick-switch bar above the battle.
(a) keep. (b) remove.
Recommend (a).

### Meta and Teams list

**Q89.** Usage rows need top item and move; the tab loads no sets.
(a) cache only. (b) live top 20 on open (≤20 requests/day/format). (c) top 50.
Recommend (b) + once-a-day test. (a) blank rows. (c) double requests. **BLOCKING (phase 7)**

**Q90.** Row without sets.
(a) name line only. (b) "Sets not loaded". (c) type names.
Recommend (a). (b) noise. **BLOCKING (phase 7)**

**Q91.** Row drops species share and trend.
(a) drop. (b) value column: Smogon "41.4% ▲ +0.7", live "▲ 4". (c) Smogon only.
Recommend (b): never drop info. (a) loses the tab's point. **BLOCKING (phase 7)**

**Q92.** Live Movers hero has no % or trend.
(a) "#4 · ▲ 6 places", no line. (b) line from on-phone snapshots. (c) no hero.
Recommend (a) now, (b) later: data plumbing. **BLOCKING (phase 7)**

**Q93.** Movers rows at 360 dp / 1.3×.
(a) drop sparkline when narrow. (b) always; names wrap.
Recommend (a).

**Q94.** Falling, New, empty Movers.
(a) hero = top riser, removed from list; same rows; no riser, no hero. (b) hero repeats.
Recommend (a).

**Q95.** Live credit as two lines + info button (sheet with notes, Check now). Reg: Q16.
(a) as drawn; same form on all Meta headers; update 2 tests. (b) today's string and toggle.
Recommend (a). Check now one tap deeper. **BLOCKING (phase 7)**

**Q96.** Watchlist drops share, trend, "New on list", rule.
(a) as drawn. (b) keep rank, trend, tag; rule in info sheet.
Recommend (b).

**Q97.** Team picker as dropdown everywhere?
(a) everywhere. (b) where drawn.
Recommend (a): one look.

**Q98.** Six sprites at 360 dp.
(a) 28 dp sprites; wrap at 1.3×. (b) wrap. (c) copy below.
Recommend (a).

**Q99.** Event card (133) buttons both white.
(a) Open gold, other secondary; 48 dp copy target. (b) both secondary.
Recommend (a): one main action.

**Q100.** "+" empty-slot tiles (30, 128) look tappable.
(a) decorative; tap opens team. (b) "+" opens slot picker. (c) no "+".
Recommend (a). (b) new feature. (c) off-design; not dashed (dashed = guess).

### Settings

**Q101.** Offline status loses its glyph.
(a) keep glyph. (b) drop.
Recommend (a): symbol + word.

**Q102.** Release updater not drawn.
(a) Check app button at right; state line under version. (b) other.
Recommend (a).

**Q103.** Questions URL drawn as a link.
(a) real link, 48 dp row. (b) plain.
Recommend (a).

**Q104.** 2 license rows drawn, 4 groups exist.
(a) rows for all 4. (b) other.
Recommend (a): nothing dropped.

### Tools

**Q105.** Type picker 4 columns don't fit at 360 / 1.3×.
(a) 4 always. (b) 4 if names fit, else 3; 48 dp tiles. (c) symbol above short name.
Recommend (b). (a) cuts names. **BLOCKING (phase 9)**

**Q106.** Matrix with 17-20 dp cells.
(a) accept; keep readout and legend. (b) 40 dp + scroll.
Recommend (a); quick lookup keeps 48 dp targets.

**Q107.** Results above picker on phones, side by side on wide.
(a) yes. (b) today's order.
Recommend (a).

**Q108.** Two gold Optimizer buttons.
(a) Add goal gold until a goal exists, then Find spread. (b) as drawn.
Recommend (a): one gold.

**Q109.** Vs the meta drops move and "charges first".
(a) muted line under name. (b) drop.
Recommend (a).

**Q110.** Smogon share in Vs the meta and Watchlist.
(a) "#1". (b) "#1 · 41.4%" Smogon, "#1" live.
Recommend (b): keeps today's number.

**Q111.** Vs the meta notes not drawn.
(a) keep under Compare. (b) drop.
Recommend (a); ToolSourcesTest needs them.

**Q112.** Replay review states not drawn.
(a) restyle in phase 9. (b) wait.
Recommend (a).

### Folders 10 and 11

**Q113.** Add goal (139) drops set note and credit.
(a) keep under the grid. (b) drop.
Recommend (a). (b) breaks policy and ToolSourcesTest. **BLOCKING (phase 10)**

**Q114.** Counters (135) says "Most used set:" for live; closed set hides source.
(a) today's live notes and guess label; source visible when closed. (b) "Most used set" everywhere.
Recommend (a). (b) false claim; 3 tests fail. **BLOCKING (phase 10)**

**Q115.** Picker (137) source behind info.
(a) short visible source line; details behind info. (b) all behind info.
Recommend (a): policy. **BLOCKING (phase 10)**

**Q116.** Best fit always pinned.
(a) conditional, as today. (b) always.
Recommend (a). (b) idle button.

**Q117.** Picker Filters sheet not drawn.
(a) one sheet: Order, My Pokémon, Type, Move, Ability; chips under search. (b) menu of today's sheets.
Recommend (a). (b) extra tap. **BLOCKING (phase 10)**

**Q118.** Quiz after an answer is tapped (words only); dual-type has 6 answers.
(a) wrong: red edge, ✕, "Wrong"; right: green, tick, "Right"; keep explanation; 2×3 grid; one word pair. (b) whole-card fill.
Recommend (a). (b) off-design. **BLOCKING (phase 10)**

**Q119.** Split texts (season, KO odds, history time).
(a) split in UI; old strings for TalkBack; tests added. (b) single strings.
Recommend (a).

**Q120.** Legal: curly quotes, no H1.
(a) assets unchanged; style only; drop on-screen H1. (b) copy design text.
Recommend (a): LegalPagesTest.

**Q121.** History drops star and restore tags.
(a) keep. (b) drop.
Recommend (a).

**Q122.** Type sheet (117) drops note and Immune.
(a) note line, Immune tag. (b) drop.
Recommend (a).

**Q123.** Best 6 result has two primaries.
(a) Save gold, Build again secondary. (b) both.
Recommend (a).

**Q124.** Compare 2 items: toggle vs button.
(a) toggle. (b) button + remove ✕.
Recommend (b): as drawn.

**Q125.** Full-name line (120) trigger.
(a) tournament copies only. (b) whenever title is cut.
Recommend (b).

**Q126.** KO odds (124): sticky result; Turn 2 folded.
(a) as drawn; keep "Same as turn 1" and spread-only switch. (b) result at bottom.
Recommend (a). **BLOCKING (phase 10)**

**Q127.** Shorter Battle plan empty text.
(a) design text. (b) today's.
Recommend (a): shared constant.

**BLOCKING:** Q1, Q2, Q3, Q4, Q5, Q7, Q16, Q28, Q30, Q36, Q39, Q47, Q50, Q51, Q53, Q55, Q61, Q62, Q68, Q69, Q70, Q74, Q80, Q81, Q87, Q89, Q90, Q91, Q92, Q95, Q105, Q113, Q114, Q115, Q117, Q118, Q126.
