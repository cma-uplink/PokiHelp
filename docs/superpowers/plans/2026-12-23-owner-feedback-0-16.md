# Owner feedback on 0.16.0 — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** First-run format + picture offer, regulation history, no "Hidden" ability label, nature grid on the Stat Points card, move "Kind" filter, shaded category badges.

**Architecture:** Each part lives in its own feature files; four worktrees run in parallel (A: Tasks 1, B: Task 2, C: Tasks 3+5, D: Tasks 4+6) and merge into `redesign`. Pure logic goes in `*Logic.kt` files with JVM tests; Compose layout checks use the existing Robolectric test style (see `feature/dex/DetailTabsTest.kt`).

**Tech Stack:** Kotlin, Jetpack Compose, DataStore Preferences, JUnit4 + Robolectric (existing). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-23-owner-feedback-0-16-design.md`

## Global Constraints

- No official logos, Poké Ball shapes, redrawn sprites, or copies of the game's own UI/category icons; every icon is our own drawing.
- Every surface names its source and date; never fabricate data; never drop information.
- Text: one line, shrink to a floor (`FitText` in feature.calc / `OneLineText` in feature.ranked/RankedRows.kt), then ellipsis; never wrap mid-word. Full sentences may wrap at word breaks.
- One font face per chip row / segment / tab row; Inter wins when any label needs it.
- 48 dp touch targets; fits at 360 dp × fontScale 1.3; one gold action per screen state.
- Never `Row(IntrinsicSize.Min)` around PixelButton/SpriteSlot; never fillMaxHeight inside a heightIn(min)-only or scrolling parent.
- No new libraries. CRLF working tree / LF index — keep each file's existing line endings.
- Builders run only targeted tests: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat :app:testDebugUnitTest --tests "<FQN>" --console=plain "-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8" "-Pkotlin.compiler.execution.strategy=in-process" "-Dorg.gradle.daemon.registry.base=C:\Users\Administrator\AppData\Local\Temp\claude\s\964607959542\scratchpad\gradle-<worktree>"`. The controller runs the full gate.

## Review Focus

1. An existing user updating to this version must never see the first-run screens, even though no `formatAsked` key exists yet → Task 1 test `upgradeSkipsFirstRun`.
2. App killed after the format screen → next launch opens the picture offer, not Home → Task 1 test `formatAnsweredOfferPendingStartsAtOffer`.
3. A selected Kind chip whose count drops to 0 after a Type/Category change must stay visible so it can be unselected → Task 5 test `selectedKindWithZeroCountStillShown`.
4. Species whose ability slots repeat the same ability (e.g. `"0"` and `"H"` equal) must list it once now that slots aren't labelled → Task 3 test `repeatedAbilityListedOnce`.
5. Changing nature must keep every stat's SP and the SP-left count → Task 4 test `pickingNatureKeepsSp`.

---

### Task 1: First-run screens + Default format setting (worktree A)

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/data/Preferences.kt` (keys `format_asked`, `pictures_offered`; flows + setters)
- Create: `app/src/main/java/app/pokihelp/feature/firstrun/FirstRunLogic.kt`, `FirstRunScreens.kt`
- Modify: `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt` (start destination), `app/src/main/java/app/pokihelp/MainActivity.kt` (upgrade check, splash hold if needed)
- Modify: `app/src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt`, `SettingsViewModel.kt` ("Default format" row)
- Test: `app/src/test/java/app/pokihelp/feature/firstrun/FirstRunLogicTest.kt`, `app/src/test/java/app/pokihelp/core/data/PreferencesFirstRunTest.kt`

**Interfaces:**
- Produces: `enum class FirstRunStep { FORMAT, PICTURES, DONE }`; `fun firstRunStep(formatAsked: Boolean, picturesOffered: Boolean): FirstRunStep`; `fun isUpgrade(firstInstallTime: Long, lastUpdateTime: Long): Boolean` (= `firstInstallTime < lastUpdateTime`); `Preferences.formatAsked: Flow<Boolean>`, `Preferences.picturesOffered: Flow<Boolean>`, `suspend fun setFormatAsked()`, `suspend fun setPicturesOffered()`, `suspend fun markFirstRunDoneForUpgrade()` (sets both, only when neither key exists).
- Consumes: `SpriteDownloader.downloadNow()`, `SpriteDownloader.progress: StateFlow<SpriteProgress>` (`total`).

- [ ] **Step 1: Failing tests** — `FirstRunLogicTest`: `firstRunStep(false,false)==FORMAT`; `formatAnsweredOfferPendingStartsAtOffer`: `firstRunStep(true,false)==PICTURES`; `firstRunStep(true,true)==DONE`; `isUpgrade(1000,2000)==true`, `isUpgrade(1000,1000)==false`. `PreferencesFirstRunTest` (tempPrefsStore as in `PreferencesFeelTest`): fresh store → both flows false; `upgradeSkipsFirstRun`: `markFirstRunDoneForUpgrade()` → both true; after `setFormatAsked()` only, `markFirstRunDoneForUpgrade()` changes nothing (picturesOffered stays false).
- [ ] **Step 2: Run, expect FAIL** (unresolved references).
- [ ] **Step 3: Implement logic + Preferences.** Add the two keys to the import/export key map at `Preferences.kt:171` only if that map lists booleans; otherwise leave it.
- [ ] **Step 4: Screens.** `FirstRunFormatScreen(onPick: (BattleFormat) -> Unit)`: title "Which battles do you play most?", two full-width choices "2v2 Doubles" (pre-selected) / "1v1 Singles" reusing `FORMAT_TOGGLE` labels, body "You can change this in Settings any time.", gold "Continue". `FirstRunPicturesScreen(total: Int, approxMb: Int?, onDownload: () -> Unit, onLater: () -> Unit)`: title "Save all Pokémon pictures for offline use?", line "$total pictures" plus " · about $approxMb MB" when non-null, gold "Download now", secondary "Later — Wi-Fi only". Constant `const val OFFLINE_PICTURES_APPROX_MB: Int? = null` in `FirstRunLogic.kt` (controller fills it after measuring). System back = Continue with the shown choice (format) / Later (pictures). Mascot art optional; no new assets.
- [ ] **Step 5: Gate.** In `MainActivity.onCreate` before `setContent`: if `isUpgrade(packageInfo.firstInstallTime, packageInfo.lastUpdateTime)` launch `preferences.markFirstRunDoneForUpgrade()`. In `PokiHelpAppUi`, hold the first frame (existing splash or `LoadingSkeleton`) until both flags have loaded once, then pick `startDestination`: `Routes.FIRST_RUN_FORMAT`, `Routes.FIRST_RUN_PICTURES` or `Routes.HOME`; no bottom bar on first-run routes; finishing pops the first-run route off the stack (back from Home never returns to it).
- [ ] **Step 6: Settings row.** `ChoiceSettingRow("Default format", listOf("Doubles","Singles"), format.ordinal, …)` next to Theme, bound to `Preferences.format` / `setFormat` (same value the Home switch writes).
- [ ] **Step 7: Run tests** `app.pokihelp.feature.firstrun.*`, `app.pokihelp.core.data.PreferencesFirstRunTest`, `app.pokihelp.feature.settings.*` → PASS.
- [ ] **Step 8: Commit** `First run: format question, offline-pictures offer, Default format setting`.

### Task 2: Regulation history (worktree B)

**Files:**
- Create: `app/src/main/java/app/pokihelp/feature/regulation/RegulationLogic.kt`, `RegulationDetailScreen.kt`
- Modify: `app/src/main/java/app/pokihelp/feature/regulation/RegulationScreen.kt`, `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt` (route `Routes.REGULATION_DETAIL` with arg `id`; pass `MetaRepository.regulations` to both screens)
- Test: `app/src/test/java/app/pokihelp/feature/regulation/RegulationLogicTest.kt`

**Interfaces:**
- Consumes: `RegulationFile`, `Regulation`, `LegalIds`, `RegulationFile.nameOf(id, data)` (`core/data/meta/LearnFiles.kt`).
- Produces: `data class RegRow(val id: String, val name: String, val current: Boolean, val dates: String, val legalCount: Int, val added: Int?, val removed: Int?)`; `fun regulationRows(file: RegulationFile): List<RegRow>` (newest first); `fun regulationDates(start: String?, end: String?): String`.

- [ ] **Step 1: Failing tests** on the bundled shape (build a small `RegulationFile` in the test): `regulationDates("2026-12-02", null)=="Since 2 Dec 2026"`; `regulationDates("2026-09-09","2026-12-02")=="9 Sep – 2 Dec 2026"`; `regulationDates("2026-06-17","2026-09-09")=="17 Jun – 9 Sep 2026"`; `regulationDates(null,"2026-06-17")=="Until 17 Jun 2026"`; `regulationDates(null,null)=="Dates not known"`; a range across years shows both years (`"20 Dec 2026 – 3 Jan 2027"`). `regulationRows`: newest first; only the last file entry with `end == null` is `current`; first regulation (added == null) → `added == null && removed == null`; counts = species sizes.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** with `java.time.LocalDate` + `Locale.ENGLISH` short month.
- [ ] **Step 4: Screens.** `RegulationScreen(regulation, rules, file: RegulationFile?, onOpen: (String) -> Unit)`: rules block unchanged, then heading "All regulations", rows: name + "Current"/"Ended" on line 1, `dates · N legal` on line 2, `+N added · −N removed` (omitted when null), chevron, 48 dp, `OneLineText`. Footer "Source: ${file.source} · updated ${generatedAt day}". `file == null` → rules block only. `RegulationDetailScreen(reg, file, data, onOpenSpecies)`: sections "Added", "Removed", "Items added", "Items removed" (each hidden when empty), then "Legal Pokémon (N)" as existing sprite list rows that open the Dex page; ids missing from `data` show `file.nameOf` text without a link and never as legal-now.
- [ ] **Step 5: Run** `app.pokihelp.feature.regulation.*` → PASS.
- [ ] **Step 6: Commit** `Regulation page: history of every regulation with added, removed and legal lists`.

### Task 3: Abilities without "Hidden" (worktree C, first)

**Files:**
- Modify: `app/src/main/java/app/pokihelp/feature/dex/DetailLogic.kt` (ability list), `DetailMoves.kt` (ability rows lines ~170–185, `AbilitySheetBody` `hiddenFor`/`HiddenChip`), `AbilityPage.kt` (lines 62–63)
- Test: `app/src/test/java/app/pokihelp/feature/dex/DetailLogicTest.kt`, new `app/src/test/java/app/pokihelp/core/data/AbilityDataTest.kt`

**Interfaces:**
- Produces: `fun abilityIds(abilities: Abilities): List<String>` in `DetailLogic.kt` — slot order 0, 1, H, distinct. `AbilitySheetBody(name, desc, holders: List<Species>, notInChampions)` (no `hiddenFor`). `AbilitySlot` may stay for internal callers; no UI string uses `AbilitySlot.label`.

- [ ] **Step 1: Failing tests** — `repeatedAbilityListedOnce`: abilities `0="levitate", H="levitate"` → `["levitate"]`; `0=a,1=b,H=c` → `[a,b,c]`. `AbilityDataTest` (loads `assets/champions.json` the way existing data tests do): every species has ≥1 ability; every ability id exists in `abilities`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement**: rows/holders use `abilityIds`; remove the eye-off icon, "Hidden" text, `trailingValue`/`trailingIcon` on holders, and the "Hidden for X" chip. Content descriptions read "<name>. Open". Delete `HiddenChip` if unused.
- [ ] **Step 4: Run** `app.pokihelp.feature.dex.DetailLogicTest`, `app.pokihelp.core.data.AbilityDataTest`, plus any test that asserted "Hidden" (grep `src/test` for `"Hidden"` and update those asserts to the new wording) → PASS.
- [ ] **Step 5: Commit** `Abilities: every ability is an equal choice, no Hidden label`.

### Task 4: Nature button + 25-nature grid on the Stat Points card (worktree D, first)

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/NatureGrid.kt`
- Modify: `app/src/main/java/app/pokihelp/feature/dex/DetailTabs.kt` (lines ~88–95), `DetailViewModel.kt` / actions interface (`onNature(n: Nature)` replacing `onNatureMod`), `DetailLogic.kt` (stat-tab marks)
- Test: `app/src/test/java/app/pokihelp/feature/dex/DetailLogicTest.kt`, `DetailViewModelTest.kt`, `DetailTabsTest.kt`

**Interfaces:**
- Consumes: `enum class Nature(val plus: Stat?, val minus: Stat?)` (`core/domain/Stats.kt`), `natureOf(plus, minus)`, `DetailInputs.plus/minus`.
- Produces: `@Composable fun NatureGrid(current: Nature, onPick: (Nature) -> Unit, modifier: Modifier = Modifier)` — rows +Atk,+Def,+SpA,+SpD,+Spe; columns −Atk…−Spe; cell (r,c) = the nature with plus=r, minus=c, neutral natures on the diagonal (Hardy, Docile, Bashful, Quirky, Serious per `Nature` entries). `fun natureButtonLabel(n: Nature?): String` → `"Nature: Adamant · +Atk −SpA"`, neutral/null → `"Nature: Hardy · neutral"` (null treated as Hardy). `fun statMark(stat: Stat, plus: Stat?, minus: Stat?): String` → `"▲"`, `"▼"` or `""`.

- [ ] **Step 1: Failing tests** — `natureButtonLabel(Nature.ADAMANT)=="Nature: Adamant · +Atk −SpA"`; `natureButtonLabel(null)=="Nature: Hardy · neutral"`; `statMark(ATK, ATK, SPA)=="▲"`, `statMark(SPA, ATK, SPA)=="▼"`, `statMark(HP, ATK, SPA)==""`. Grid: every one of the 25 natures appears exactly once; diagonal cells are neutral. `pickingNatureKeepsSp` (ViewModel): set SP Atk 32, Spe 2, then `onNature(JOLLY)` → sp unchanged, spLeft unchanged, plus=SPE, minus=SPA.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.** Card: replace the −10%/Neutral/+10% segment and the "Natures never change HP." line with one full-width secondary `PixelButton(natureButtonLabel(...))` (FitText) under the SP slider, opening `PixelBottomSheet` titled "Nature" with `NatureGrid`; pick closes the sheet. Stat segment labels append `statMark` (e.g. "Atk▲"). Nature is screen-session state (already in `DetailInputs`), not persisted. Grid cells ≥48 dp tall, names via `FitText`; header row/column use the stat shorts; fits 360 dp × 1.3 (horizontal scroll only if measured overflow).
- [ ] **Step 4: Run** `app.pokihelp.feature.dex.DetailLogicTest`, `DetailViewModelTest`, `DetailTabsTest` (add a 360 dp × 1.3 layout check that the button and grid don't clip) → PASS.
- [ ] **Step 5: Commit** `Stat Points: pick a nature from a 25-nature grid`.

### Task 5: Move "Kind" filter (worktree C, after Task 3)

**Files:**
- Create: `app/src/main/java/app/pokihelp/feature/dex/MoveKinds.kt`
- Modify: `DetailLogic.kt` (`filterMoves`, `DetailInputs.kinds`), `DetailViewModel.kt` (`onMoveKind`), `DetailMoves.kt` (sheet ~lines 116–134), `DexListLogic.kt` (`DexFilters.kinds`, line ~98), `DexViewModel.kt` (`onKind`, `clearFilters`), `DexScreen.kt` (FilterKind `KIND`, ~line 298)
- Test: new `app/src/test/java/app/pokihelp/feature/dex/MoveKindsTest.kt`, `DexListLogicTest.kt`

**Interfaces:**
- Produces: `enum class MoveKind(val label: String)` in order: `PRIORITY("Priority"), CONTACT("Contact"), SOUND("Sound"), PUNCH("Punch"), BITE("Bite"), SLICING("Slicing"), PULSE("Pulse"), BULLET("Bullet"), WIND("Wind"), DANCE("Dance"), POWDER("Powder"), HEALING("Healing"), TWO_TURN("Two-turn"), HITS_BOTH_FOES("Hits both foes"), HITS_EVERYONE("Hits everyone")`; `fun MoveKind.matches(m: Move): Boolean` (PRIORITY: `priority > 0`; flags `contact, sound, punch, bite, slicing, pulse, bullet, wind, dance, powder, heal, charge`; HITS_BOTH_FOES: `target == "allAdjacentFoes"`; HITS_EVERYONE: `target == "allAdjacent"`); `fun kindChips(moves: List<Move>, selected: Set<MoveKind>, doubles: Boolean): List<Pair<MoveKind, Int>>`; `filterMoves(moves, type, categories, kinds: Set<MoveKind> = emptySet())` — kinds match ANY.

- [ ] **Step 1: Failing tests** — matches: a move with `flags=["sound"]` matches SOUND only among flag kinds; `priority=1` matches PRIORITY; Earthquake-like `target="allAdjacent"` → HITS_EVERYONE not HITS_BOTH_FOES. `kindChips`: counts per kind over the given (already Type/Category-filtered) list; zero-count kinds omitted; `doubles=false` omits both spread kinds; `selectedKindWithZeroCountStillShown`: selected kind with 0 → present with count 0. `filterMoves` with kinds {SOUND, PULSE} keeps moves with either. `noparentalbond` never produces a chip. DexListLogic: `DexFilters(kinds=…)` filters the Moves tab and counts toward its active-filter state.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.** Both "Filter moves" sheets get `SheetAction("Kind", PixelIcons.plus, picked labels joined or null)` opening `PickSheet("Move kind", chips as "Label N", …)` multi-select. Chip counts come from the list after Type+Category filters. `doubles` from the `format` preference already used on each screen. Active kind chips also show in the filter-chip row like categories (tap removes).
- [ ] **Step 4: Run** `app.pokihelp.feature.dex.MoveKindsTest`, `DexListLogicTest`, `DetailLogicTest`, `DetailViewModelTest` → PASS.
- [ ] **Step 5: Commit** `Move filters: Kind (priority, contact, sound, slicing, pulse, spread and more)`.

### Task 6: Shaded category badges (worktree D, after Task 4)

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/components/MoveRow.kt` (`MoveCategoryTile`), `core/designsystem/TypeColors.kt` (`MoveCategoryColors`), `core/designsystem/art/PixelIcons.kt` / `PixelIconsHd.kt` (glyphs) — follow how `core/designsystem/art/TypeIcons.kt` draws its shaded icons
- Test: existing tests touching `MoveCategoryTile` + new `app/src/test/java/app/pokihelp/core/designsystem/CategoryBadgeTest.kt`

**Interfaces:**
- Produces: same signature `MoveCategoryTile(category: String, modifier: Modifier = Modifier, size: Dp = 32.dp)`; new `MoveCategoryColors` entries per category: `fill`, `light` (top edge), `dark` (bottom edge + 1 px outline) — hues stay red/blue/grey (current `Physical 0xFFFF6A3D`, `Special 0xFF4C8DFF`, `Status 0xFFB0ABC2` are the mid tones).

- [ ] **Step 1: Failing test** `CategoryBadgeTest`: for each category, glyph ink vs fill contrast ≥ 3:1 and outline vs page background (light `background` and dark `background` from the theme) ≥ 3:1; `light` is lighter and `dark` darker than `fill` (relative luminance).
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** the badge: rounded pixel square (`PixelShapes.c2`), 1 px dark outline, 2 px light top band, 2 px dark bottom band, glyph centred: Physical burst, Special ringed orb, Status half-filled circle — redraw the glyphs pixel-clean at the badge size; contentDescription unchanged. Applies everywhere `MoveCategoryTile` / `categoryIcon` are used.
- [ ] **Step 4: Run** `app.pokihelp.core.designsystem.*` and `app.pokihelp.feature.dex.MoveSheetTest` → PASS.
- [ ] **Step 5: Commit** `Move category badges: shaded pixel style`.

### Task 7: Ability accuracy audit (controller, parallel, no app code)

- [ ] Script in the scratchpad (own folder; downloads in a separate empty folder; Python `-I`): read `assets/champions.json` species abilities for legal species; fetch Showdown master Champions data the data build reads (the files `data-pipeline/src/build.ts` reads; it records `showdownCommit`); list species whose ability sets differ. For each mismatch, check Serebii's Champions Pokédex page. Write `scratchpad/ability-audit.md`: species, ours, Showdown master, Serebii, verdict. Data fixes only for mismatches both sources confirm, through the normal data build, as a separate commit.

### Final (controller)

- [ ] Merge worktrees A–D into `redesign`, full gate (tests + assembleDebug + lintDebug, baseline 0E/17W/4H).
- [ ] Emulator: measure a full picture download, set `OFFLINE_PICTURES_APPROX_MB`, commit.
- [ ] Pictures for the owner: first-run format, picture offer, Settings row, regulation list + detail, abilities without Hidden, Stat Points nature button + grid, Kind filter sheet, category badges (light + dark).
