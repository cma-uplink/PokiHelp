# PokiHelp: My Pokémon and the team brain (design)

Date: 2026-12-15. Programme after Release C (0.10.0). Owner-picked features A1-A4, B5-B9, C10-C13, D14-D15, E16.

Goal: the app knows which Pokémon you own and gives team advice that fits your team: who to add, which item, moves, nature
and Stat Points (SP), which weak spot to fix and how, which 4 to bring, and how the team does against sample meta teams.
Every suggestion says why. Advice comes from what the team needs, never from usage rates.

Binding rules for every builder: the Release C rules file (house design system, PixelShapes, no rounded corners or blur,
no Hilt/Room, no new libraries, icon + word for every status, 48dp targets, body text 14sp or more, 320dp wide at font
scale 1.3 up to tablets, safe-area insets, reduced-motion versions, "Sample" label on sample data, CHANGELOG line under
`## Unreleased`, unit tests for new logic, no emulator, never push).

---

## 1. What exists and what is missing

### 1.1 Data (champions.json, schema 1, "Reg M-D")
- `rules`: level 50, `maxSpPerStat` 32, `maxSpTotal` 66. Read these; never hardcode them.
- No bring/pick numbers and no format field. The app's Doubles/Singles toggle (`Preferences.format`) is the format.
- 395 species (390 legal, 5 upcoming). 295 can sit in a team (`teamRoster`: legal, not battle-only, not Mega).
  93 Megas, each with `megaItem` and `baseSpecies`. Regional forms keep their own id; their `baseSpecies` is the base
  (`raichualola` -> `raichu`), so `baseSpecies` alone must not decide ownership.
- Moves: `id, name, type, category, power, accuracy, pp, priority, target, desc`. No flags (contact, sound), no
  secondary effects (Icy Wind's Speed drop), no drain or recoil numbers.
  - Spread: `target` in `SPREAD_TARGETS` (`allAdjacentFoes`, `allAdjacent`), already in Damage.kt. 40 moves have one.
  - Priority: `priority` (Fake Out +3, Follow Me +2, Trick Room -7).
  - Fake Out, Tailwind, Trick Room, Protect and friends exist by id (`fakeout`, `tailwind`, `trickroom`, `protect`,
    `detect`, `spikyshield`, `kingsshield`, `banefulbunker`). `silktrap`, `burningbulwark`, `obstruct` are absent.
  - Power-0 damaging moves (Low Kick, Heavy Slam...) are not supported by the calc.
- Abilities and items: `id, name, desc` only; effects are prose. All 18 resist berries exist. `clearamulet`,
  `covertcloak`, `safetygoggles`, `boosterenergy`, `loadeddice`, `throatspray` are absent. Release C (c-items) adds
  `GameData.notInChampionsItems`; the brain never suggests those.
- Usage: `assets/sample/pokemon_sample.json` holds one sample Pokémon (Garchomp). There are no sample teams.

Simplest correct source for each missing fact: a curated id table in `core/domain/brain/BrainTables.kt`
(Section 5.1). Every id in every table is checked against champions.json by a unit test, and the brain ignores table ids
missing from the loaded data at run time (a data update can rename one without a crash).

### 1.2 Code to reuse (do not copy or move)
| Need | Existing function |
|---|---|
| Battle form (Mega via stone) | `battleSpecies(data, slot)` (TeamLogic) |
| Level-50 stats, legal SP | `slotStats`, `legalSp`, `statsAt50`, `withSp` |
| Defensive types with abilities | `teamDefenders`, `abilityTypeModifier`, `teamDefense` (TeamCoverage) |
| Offensive coverage by single type | `teamOffense` (TeamReport) |
| One member vs one threat | `bestHit`, `matchupOf`, `Matchup`, `threatSide` (TeamCounters); `damageOf`, `Side`, `CalcInputs`, `CALC_ITEMS`, `moveOptions` (CalcLogic) |
| Speed | `effectiveSpeed`, `SpeedMods`, `orderOf`, `Order` (SpeedLogic) |
| KO chance (exact, for display) | `koByUse`, `koResultOf`, `verdictOf`, `shortVerdict` |
| Legality | `validateTeam` (Species Clause by `num`, Item Clause) |
| Pickers and rows | `SpeciesPickerSheet`, `ItemSheet`, `NatureSheet`, `MoveSheet`, `PokemonListRow`, `TeamPickerRow`, `StatusTag` |

### 1.3 Release C branches this work sits on
All five merge to main before this programme starts (Section 12). What changes for us:
- c-search: `DexFilters`/`legalSpecies` go through `parseQuery`/`matchSpecies`; Dex gets a "Filters" chip at the start
  of the type chip row; Preferences gains recent searches.
- c-compare: `Routes.COMPARE` (`compare/{a}/{b}`) for two Pokémon; DetailScreen gains `onCompare`; shortcuts.
- c-teams: `Team` gains `note` and `folder`; `TeamSaver.amend`; backup format `pokihelp-teams-backup` v1; incoming shares;
  Overview starts with `TeamNoteCard`.
- c-share: QR and image card buttons in the editor header.
- c-items: `GameData.notInChampionsItems`; greyed items in the item picker.
Our names avoid theirs: team history uses `TeamVersion`/`teamhistory`, never "compare" alone.

---

## 2. Architecture

```
core/data/Owned.kt            CollectionStore (DataStore "collection")      <- SP0
core/data/TeamHistory.kt      TeamHistoryStore (DataStore "team_history")   <- SP0 interface, SP6 body
core/data/sample/MetaSample.kt  sample meta teams (assets/sample/meta_sample.json)  <- SP0
core/domain/brain/            the engine, pure Kotlin, no Android imports   <- SP0 API + stub, SP2 body
feature/collection/           My Pokémon screens                            <- SP1
feature/teams/brainui/        editor suggestions, grade, Best 6             <- SP4
feature/teams/weakness/       weakness drill-down, matchup finder           <- SP3
feature/battle/               bring-4 planner, meta check                   <- SP5
feature/teams/history/        undo, versions, version diff                  <- SP6
```

The brain is created per (game data, owned list, format) by `BrainHub` and used from ViewModels on
`Dispatchers.Default`. UI never calls the brain on the main thread.

The engine lives in `core/domain/brain` and imports the reused functions from `feature.teams`, `feature.calc` and
`feature.speed` (same module). See Rulings.

---

## 3. Sub-projects, branches and file ownership

Seven sub-projects. SP0 runs first and alone; SP1 to SP6 then run in parallel, each in its own worktree, each touching
only its own files. SP0 pre-wires every shared file (routes, hooks, buttons, VM edit paths) so the parallel agents never
edit the same file.

| SP | Branch | What | Depends on |
|---|---|---|---|
| SP0 | `tb0-scaffold` | Contracts, stores, sample meta, stub brain, routes, hook call sites, entry buttons | Release C merged |
| SP1 | `tb1-owned` | Owned mark, Dex Owned filter and badge, builds, bulk add, add-from-teams, progress | SP0 |
| SP2 | `tb2-engine` | The real brain | SP0 |
| SP3 | `tb3-weakness` | Weakness drill-down screen, damage preview, fixes, matchup finder | SP0 (stub brain) |
| SP4 | `tb4-editor` | Grade + checklist, fill the gaps, slot tips, item suggestions, Best 6 screen | SP0 (stub brain) |
| SP5 | `tb5-battle` | Bring-4 planner, meta check | SP0 (stub brain) |
| SP6 | `tb6-versions` | Undo/redo, version history, restore, version diff | SP0 |

### 3.1 SP0 owns (new files)
- `core/data/Owned.kt`: `OwnedBuild`, `OwnedEntry`, `CollectionState`, `ownedKey`, `CollectionStore`, `collectionDataStore`.
- `core/data/TeamHistory.kt`: `TeamVersion`, `TeamHistoryRecorder` interface, `NoTeamHistory` object (no-op).
- `core/data/TeamEditBus.kt`: off-editor team changes (Section 4.4).
- `core/data/sample/MetaSample.kt` + `assets/sample/meta_sample.json` (Section 4.3).
- `core/domain/brain/BrainApi.kt` (Section 4.2, verbatim), `StubTeamBrain.kt`, `BrainFactory.kt`, `BrainHub.kt`.
- `feature/teams/brainui/BrainUi.kt`: `ReasonLine`, `ReasonList`, `NotOwnedTag`, `SampleTag` (shared look, Section 11).
- One stub file per hook (Section 3.3) with its `*_READY` flag set to `false`.
- Tests: `MetaSampleTest`, `CollectionStoreTest`, `StubTeamBrainTest`, `BrainHubTest`, `TeamEditBusTest`, `RoutesTest` additions.

### 3.2 SP0 edits to shared files (small, additive; nobody else edits these lines)
| File | Edit |
|---|---|
| `AppContainer.kt` | `val collection = CollectionStore(context.collectionDataStore)`, `val teamHistory: TeamHistoryRecorder = NoTeamHistory`, `val teamEdits = TeamEditBus(teamSaver)`, `val brainHub = BrainHub(collection.state, preferences.format, { samples.metaTeams() })` |
| `SampleRepository.kt` | `fun metaTeams(): List<MetaTeam>`; `threatIds()` becomes: Garchomp sample first, then meta-team species by count (desc), ties by first appearance, no duplicates |
| `PokiHelpAppUi.kt` | Route constants (Section 3.4), one `composable(...)` per route calling the hook screen, sub-top-bar titles |
| `TeamsScreen.kt` | Header buttons "My Pokémon" (gated by `COLLECTION_READY`) and "Best 6" (gated by `EDITOR_BRAIN_READY`) |
| `DetailScreen.kt` | `OwnedToggleButton(...)` call in the hero icon row, before the favourite star |
| `TeamEditorScreen.kt` | `TeamEditorContent` gains `data: GameData? = null` (previews pass null and the hooks are skipped); hook calls H5-H9, H14; weakness rows clickable (H11 entry); "Battle plan" card (H13 entry); passes the owned ids (collected from `container.collection.state`) to `SpeciesSheet` |
| `TeamEditorViewModel.kt` | `TeamEditorActions` gains `onApplySlot(slot: Int, value: TeamSlot)`, `onReplaceTeam(team: Team)`, `onUndo()`, `onRedo()`; `edit(key: String? = null, change)` calls `undo.record(now, next, key)` and `history.onEdited(next)` (keys: `sp:<slot>:<stat>` from `onSp`, `name` from `onRename`, `note` from c-teams' `onNote`, null otherwise); calls `history.onOpened` on the first Ready state; collects `TeamEditBus.edits` for its team; exposes `canUndo`/`canRedo`. `TeamEditorContent` gains `onOpenWeakness(type)`, `onOpenPlanner()`, `onOpenMetaCheck()`, `onOpenHistory()` callbacks, wired to routes in `PokiHelpAppUi` |
| `TeamSheets.kt` | `ItemSheet(..., suggested: @Composable ColumnScope.() -> Unit = {})` rendered above the sections; `SpeciesSheet(..., owned: Set<String> = emptySet())` passes through to rows (badge only) |
| `PokemonListRow.kt` | `owned: Boolean = false`: draws the owned badge (Section 6.3) and appends ", owned" to the row's spoken text |

### 3.3 Hooks (SP0 creates the stub; the owner fills it in)
Each stub composable renders nothing (or `ComingSoonScreen` for screens). Each flag gates its entry points so a
half-built feature never shows; the owner sets its flag to `true` in its last commit.

| Id | Called from | Stub file and signature | Flag | Owner |
|---|---|---|---|---|
| H1 | NavHost `COLLECTION` | `feature/collection/CollectionScreen.kt`: `CollectionScreen(data: GameData, onOpenPokemon: (String) -> Unit, onAdd: () -> Unit, onOpenBuild: (species: String, build: String?) -> Unit)` | `COLLECTION_READY` | SP1 |
| H2 | NavHost `COLLECTION_ADD` | `feature/collection/BulkAddScreen.kt`: `BulkAddScreen(data: GameData, onDone: () -> Unit)` | (same) | SP1 |
| H3 | NavHost `OWNED_BUILD` | `feature/collection/OwnedBuildScreen.kt`: `OwnedBuildScreen(data: GameData, speciesId: String, buildId: String?, onDone: () -> Unit)` | (same) | SP1 |
| H4 | DetailScreen hero | `feature/collection/OwnedToggle.kt`: `OwnedToggleButton(species: Species, tint: Color, onMessage: (String) -> Unit)` | (same) | SP1 |
| H5 | SlotEditor button row, after "Open in calc" | `feature/collection/OwnedBuildActions.kt`: `OwnedBuildActions(slot: TeamSlot, data: GameData, onApply: (TeamSlot) -> Unit, onMessage: (String) -> Unit)` | (same) | SP1 |
| H6 | Overview, after the note card | `feature/teams/brainui/EditorBrainOverview.kt`: `EditorBrainOverview(data: GameData, state: TeamEditorUiState, actions: TeamEditorActions, onOpenWeakness: (String) -> Unit, onOpenCounters: (String) -> Unit)` | `EDITOR_BRAIN_READY` | SP4 |
| H7 | SlotEditor, after the Stat Points card | `feature/teams/brainui/SlotTipsCard.kt`: `SlotTipsCard(data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions)` | (same) | SP4 |
| H8 | Empty-slot EmptyState action | `feature/teams/brainui/SuggestPokemon.kt`: `SuggestPokemonButton(data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions)` | (same) | SP4 |
| H9 | `ItemSheet` top | `feature/teams/brainui/SuggestedItems.kt`: `ColumnScope.SuggestedItems(data: GameData, state: TeamEditorUiState, index: Int, onPick: (String) -> Unit)` | (same) | SP4 |
| H10 | NavHost `BEST_SIX` | `feature/teams/brainui/BestSixScreen.kt`: `BestSixScreen(data: GameData, onOpenTeam: (String) -> Unit, onOpenCollection: () -> Unit)` | (same) | SP4 |
| H11 | NavHost `WEAKNESS`; editor weakness rows | `feature/teams/weakness/WeaknessScreen.kt`: `WeaknessScreen(data: GameData, teamId: String, type: String, onOpenMatchFinder: (types: List<String>, teamId: String) -> Unit, onOpenPokemon: (String) -> Unit)` | `WEAKNESS_READY` | SP3 |
| H12 | NavHost `MATCH_FINDER`; Dex "By matchup" chip | `feature/teams/weakness/MatchFinderScreen.kt`: `MatchFinderScreen(data: GameData, types: List<String>, mode: String?, teamId: String?, onOpenPokemon: (String) -> Unit)` | (same) | SP3 |
| H13 | NavHost `PLANNER`, `META_CHECK`; editor "Battle plan" card | `feature/battle/PlannerScreen.kt`: `PlannerScreen(data: GameData, teamId: String?, metaIndex: Int?)`; `feature/battle/MetaCheckScreen.kt`: `MetaCheckScreen(data: GameData, teamId: String, onPlan: (teamId: String, metaIndex: Int) -> Unit)` | `BATTLE_READY` | SP5 |
| H14 | Editor header row; VM | `feature/teams/history/HistoryBar.kt`: `EditorHistoryBar(canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit, onHistory: () -> Unit)`; `feature/teams/history/TeamUndo.kt`: `class TeamUndo { fun record(before: Team, after: Team, key: String?); fun undo(): Team?; fun redo(): Team?; val canUndo: StateFlow<Boolean>; val canRedo: StateFlow<Boolean> }` (stub keeps nothing, both flows false) | `HISTORY_READY` | SP6 |
| H15 | NavHost `TEAM_HISTORY`, `TEAM_DIFF` | `feature/teams/history/HistoryScreen.kt`: `HistoryScreen(data: GameData, teamId: String, onCompare: (a: String, b: String) -> Unit)`; `TeamDiffScreen(data: GameData, teamId: String, a: String, b: String)` | (same) | SP6 |

Flags are `const val` in the stub file of the first hook of each row group (`CollectionScreen.kt`,
`EditorBrainOverview.kt`, `WeaknessScreen.kt`, `PlannerScreen.kt`, `HistoryBar.kt`), so each owner edits only its file.
The Dex "By matchup" chip is added by SP1 (it owns the Dex) and is shown when `WEAKNESS_READY`.

### 3.4 Routes (SP0)
| Constant | Pattern | Builder | Title / voxel icon |
|---|---|---|---|
| `COLLECTION` | `collection` | `collection()` | My Pokémon / dex |
| `COLLECTION_ADD` | `collection/add` | | Add Pokémon / dex |
| `OWNED_BUILD` | `collection/build/{species}?build={build}` | `ownedBuild(species, build?)` | Build / teams |
| `BEST_SIX` | `bestsix` | | Best 6 / teams |
| `WEAKNESS` | `team/{id}/weakness/{type}` | `weakness(id, type)` | Weakness / shield |
| `MATCH_FINDER` | `matchfinder?types={types}&mode={mode}&team={team}` | `matchFinder(types, mode?, team?)`; types comma-joined | Find by matchup / types |
| `PLANNER` | `planner?team={team}&meta={meta}` | `planner(team?, meta?)` | Battle plan / meta |
| `META_CHECK` | `metacheck/{team}` | `metaCheck(team)` | Meta check / meta |
| `TEAM_HISTORY` | `teamhistory/{id}` | `teamHistory(id)` | History / teams |
| `TEAM_DIFF` | `teamdiff/{id}/{a}/{b}` | `teamDiff(id, a, b)`; `b` may be `now` | Compare versions / teams |

Every navigate call keeps the existing guard (`entry.lifecycle.currentState.isAtLeast(RESUMED)`).

### 3.5 Files each parallel sub-project owns
| SP | New files (all under `app/src/main/java/app/pokihelp/` unless shown) | Allowed edits to existing files |
|---|---|---|
| SP1 | `feature/collection/*` (H1-H5 stubs + `CollectionViewModel.kt`, `CollectionLogic.kt`, `BulkAddLogic.kt`), `core/designsystem/art/CollectionIcons.kt` | `feature/dex/DexListLogic.kt`, `DexScreen.kt`, `DexViewModel.kt` (Owned chip, badge, By matchup chip); `feature/teams/TeamSheets.kt` `SpeciesSheet` only; `feature/teams/TeamBackup.kt` (owned in backup); `feature/teams/TeamDataUi.kt` restore message |
| SP2 | `core/domain/brain/*` except `BrainApi.kt` | `BrainFactory.kt` (one line: stub to real). `BrainApi.kt` only additively, and only if a UI agent is told |
| SP3 | `feature/teams/weakness/*` | none |
| SP4 | `feature/teams/brainui/*` except `BrainUi.kt` | none |
| SP5 | `feature/battle/*` | none |
| SP6 | `feature/teams/history/*`, `core/data/TeamHistoryStore.kt`, `core/designsystem/art/HistoryIcons.kt` | `AppContainer.kt` one line (`teamHistory = TeamHistoryStore(...)`); `TeamsViewModel.kt` none (orphans are pruned by the store) |

Every SP adds its own `## Unreleased` CHANGELOG line and its own tests under `app/src/test/java/app/pokihelp/<same package>/`.
Icons that a SP needs are drawn in its own new art file (32-grid HD style via `PixelIconsHd.colourise`, ink outline,
lit top-left), never by editing `PixelIcons.kt`/`PixelIconsHd.kt`.

---

## 4. Contracts (SP0, verbatim)

### 4.1 Owned collection (`core/data/Owned.kt`)
```kotlin
package app.pokihelp.core.data

/** One saved build of an owned Pokémon. [slot] is a full team slot; slot.speciesId equals the entry's speciesId. */
@Serializable
data class OwnedBuild(val id: String, val label: String = "", val slot: TeamSlot)

/** A Pokémon the user owns. [speciesId] is always [ownedKey]: a team species, never a Mega or battle-only forme. */
@Serializable
data class OwnedEntry(val speciesId: String, val builds: List<OwnedBuild> = emptyList(), val addedAt: Long = 0L)

/** Megas and battle-only formes are owned through their base species; regional forms and Rotom forms are their own. */
fun ownedKey(species: Species): String = if (species.isMega || species.isBattleOnly) species.baseSpecies else species.id

/** Same shape as TeamsState: unreadable entries stay on disk untouched; [error] means nothing is shown or written. */
data class CollectionState(val entries: List<OwnedEntry>, val unreadable: Int = 0, val error: Boolean = false) {
    val ids: Set<String> = entries.mapTo(HashSet()) { it.speciesId }
}

val Context.collectionDataStore: DataStore<Prefs> by preferencesDataStore(name = "collection")

/** One JSON array under key "owned_json", each entry decoded on its own (TeamsStore pattern, same Json settings). */
class CollectionStore(store: DataStore<Prefs>) {
    val state: Flow<CollectionState>
    /** Read-change-write in one edit; never writes over a list it failed to read. False when nothing was saved. */
    suspend fun update(change: (List<OwnedEntry>) -> List<OwnedEntry>): Boolean
}
```

### 4.2 Brain API (`core/domain/brain/BrainApi.kt`)
```kotlin
package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.feature.teams.Matchup

/** Champions VGC: bring 6, pick 4, lead 2 in Doubles; pick 3, lead 1 in Singles. Not in the data, so fixed here. */
const val PICK_DOUBLES = 4
const val LEAD_DOUBLES = 2
const val PICK_SINGLES = 3
const val LEAD_SINGLES = 1

/** Everything a brain is built from. [metaTeams] are SAMPLE teams; they decide the threats, never a usage weight. */
data class BrainContext(
    val data: GameData,
    val doubles: Boolean,
    val owned: List<OwnedEntry>,
    val metaTeams: List<MetaTeam>,
)

enum class Tone { GOOD, WARN, BAD, INFO }

/**
 * One explainable line. [key] is stable for the same fact ("weak:Ground", "role:fakeout", "threat:kingambit"), so two
 * scores can be compared line by line. [points]: this line's effect on the score (0 for INFO).
 */
data class Reason(val key: String, val text: String, val points: Double = 0.0, val tone: Tone = Tone.INFO)

enum class Part(val label: String) {
    TYPE_BALANCE("Type balance"), COVERAGE("Coverage"), THREATS("Meta threats"), SPEED_CONTROL("Speed control"),
    FAKE_OUT("Fake Out"), INTIMIDATE("Intimidate"), REDIRECTION("Redirection"), PROTECT("Protect"),
    SPREAD("Spread moves"), FIELD("Weather and terrain"), POWER("Power"), MEGA("Mega Evolution"),
}

data class PartScore(val part: Part, val points: Double, val max: Double, val reasons: List<Reason>)

enum class Grade(val label: String, val min: Double) { S("S", 85.0), A("A", 75.0), B("B", 65.0), C("C", 50.0), D("D", 0.0) }

/** [grade] is null until all six slots are filled. [total] is 0..100. */
data class TeamScore(val total: Double, val parts: List<PartScore>, val grade: Grade?, val filled: Int)

enum class Role(val label: String) {
    FAKE_OUT("Fake Out"), INTIMIDATE("Intimidate"), REDIRECTION("Redirection"), TAILWIND("Tailwind"),
    TRICK_ROOM("Trick Room"), SPEED_DROP("Speed drop"), PARALYSIS("Paralysis"), PRIORITY("Priority"),
    SPREAD("Spread moves"), PROTECT("Protect"), WEATHER("Weather"), TERRAIN("Terrain"),
    PHYSICAL("Physical attacker"), SPECIAL("Special attacker"), SUPPORT("Support"),
}

enum class BuildSource { OWNED_BUILD, TEAM_SLOT, PROPOSED }

/** A Pokémon with a concrete build. [buildLabel]: the owned build's label, or null. */
data class Candidate(val slot: TeamSlot, val owned: Boolean, val source: BuildSource, val buildLabel: String? = null) {
    val speciesId: String get() = slot.speciesId!!
}

/** [gain]: score points the team gains with [candidate] (may be negative). [reasons]: at most 3, biggest first. */
data class Suggestion(val candidate: Candidate, val gain: Double, val reasons: List<Reason>)

/** [owned] first in the UI; [notOwned] are shown with the "Not owned" tag. [ownedCount]: size of the collection. */
data class GapFill(val owned: List<Suggestion>, val notOwned: List<Suggestion>, val ownedCount: Int)

data class BestSixOptions(
    val ownedOnly: Boolean = true,        // when fewer than 6 owned species exist, the rest is filled from all Pokémon
    val mustInclude: Set<String> = emptySet(), // species ids
    val exclude: Set<String> = emptySet(),     // species ids
    val budgetMs: Long = 1500,
)

data class MemberPick(val slotIndex: Int, val candidate: Candidate, val reasons: List<Reason>)

data class BestTeam(
    val slots: List<TeamSlot>,   // 6 slots, items assigned under Item Clause
    val score: TeamScore,
    val members: List<MemberPick>,
    val notOwnedCount: Int,
    val timedOut: Boolean,
    val evaluated: Int,          // teams scored, for the progress line
)

/** [takenBySlot]: another slot holds this item (Item Clause); such items are never in `suggested`. */
data class ItemSuggestion(val itemId: String, val value: Double, val reasons: List<Reason>, val takenBySlot: Int? = null)

/** Up to `limit` free items, best first; [betterButTaken]: a higher-valued item another slot holds, or null. */
data class ItemAdvice(val suggested: List<ItemSuggestion>, val betterButTaken: ItemSuggestion?)

/** [replaceIndex]: the move slot (0..3) to overwrite, or null when there is a free slot or it is already on the slot. */
data class MoveSuggestion(val moveId: String, val value: Double, val reasons: List<Reason>, val replaceIndex: Int? = null)

data class SpeedTarget(val threatId: String, val threatSpeed: Int, val mySpeed: Int, val spNeeded: Int)

data class BuildAdvice(
    val moves: List<MoveSuggestion>,     // the best 4, in pick order
    val changes: List<MoveSuggestion>,   // of [moves], those not on the slot now, each with replaceIndex
    val ability: String?, val abilityReasons: List<Reason>,
    val nature: Nature, val natureReasons: List<Reason>,
    val sp: Stats, val spReasons: List<Reason>,
    val speedTarget: SpeedTarget?,
    val items: ItemAdvice,
)

enum class CheckKind(val label: String) {
    SPEED_CONTROL("Speed control"), FAKE_OUT("Fake Out"), INTIMIDATE("Intimidate"), REDIRECTION("Redirection"),
    SPREAD("Spread moves"), PROTECT("Protect"), COVERAGE("Coverage"), WEAK_SPOTS("Weak spots"), THREATS("Meta threats"),
}
enum class CheckStatus(val label: String) { DONE("Done"), PARTIAL("Partly"), MISSING("Missing") }

sealed interface Fix {
    val reason: Reason
    data class AddMove(val slot: Int, val moveId: String, val replaceIndex: Int?, override val reason: Reason) : Fix
    data class SetAbility(val slot: Int, val abilityId: String, override val reason: Reason) : Fix
    data class SetItem(val slot: Int, val itemId: String, override val reason: Reason) : Fix
    /** [replaceSlot]: null puts it in the first empty slot. */
    data class AddPokemon(val suggestion: Suggestion, val replaceSlot: Int?, override val reason: Reason) : Fix
    data class OpenWeakness(val type: String, override val reason: Reason) : Fix
    data class OpenCounters(val threatId: String, override val reason: Reason) : Fix
}

data class CheckItem(val kind: CheckKind, val status: CheckStatus, val text: String, val fixes: List<Fix>)

/** [multiplier] counts the ability; [byAbility]: the ability's name when it changed the multiplier. */
data class MemberExposure(val slot: Int, val speciesId: String, val multiplier: Double, val byAbility: String?)

data class ThreatHit(val slot: Int, val minPercent: Double, val maxPercent: Double, val ko: KoResult?, val kind: VerdictKind, val text: String)

/** A sample threat that carries a move of the type, and what that move does to each member weak to it. */
data class ThreatUse(val threat: TeamSlot, val metaTeamName: String, val moveId: String, val hits: List<ThreatHit>)

data class Swap(val outSlot: Int, val incoming: Suggestion)

data class WeaknessFixes(
    val resisters: List<Suggestion>,          // owned first, then not owned; each resists or is immune
    val berries: List<Pair<Int, ItemSuggestion>>, // slot to resist berry
    val moves: List<Fix.AddMove>,
    val abilities: List<Fix.SetAbility>,
    val swaps: List<Swap>,
)

data class WeaknessDetail(
    val type: String,
    val teamWeakTypes: List<String>,   // the filter chips: only types the team is weak to (net > 0), grid order
    val members: List<MemberExposure>,
    val threats: List<ThreatUse>,
    val fixes: WeaknessFixes,
)

data class OpponentAnswer(val opponent: Int, val bestSlot: Int?, val outcome: Matchup?, val text: String)

/** Slot indices into the user's team: [bring] the picked members, [lead] the starters, [back] brought but not leading. */
data class BringPlan(
    val bring: List<Int>, val lead: List<Int>, val back: List<Int>, val value: Double,
    val reasons: List<Reason>, val answers: List<OpponentAnswer>, val alternatives: List<BringPlan>,
)

enum class MatchVerdict(val label: String) { GOOD("Good"), EVEN("Even"), BAD("Bad") }
data class MetaMatchup(val index: Int, val team: MetaTeam, val verdict: MatchVerdict, val value: Double, val reasons: List<Reason>, val plan: BringPlan)

/**
 * The team brain. Every function is CPU work: call it from Dispatchers.Default. Long ones take [checkCancel], called
 * between units of work (pass `{ ensureActive() }`). [slots] is always the team's 6 slots, empty ones included, so
 * slot indices match the editor.
 */
interface TeamBrain {
    val context: BrainContext
    fun score(slots: List<TeamSlot>): TeamScore
    fun checklist(slots: List<TeamSlot>): List<CheckItem>
    fun fillGaps(slots: List<TeamSlot>, role: Role? = null, limit: Int = 5, checkCancel: () -> Unit = {}): GapFill
    fun bestSix(options: BestSixOptions = BestSixOptions(), checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {}): BestTeam
    fun itemsFor(slots: List<TeamSlot>, slot: Int, limit: Int = 3): ItemAdvice
    fun buildFor(slots: List<TeamSlot>, slot: Int): BuildAdvice
    fun weakness(slots: List<TeamSlot>, type: String, checkCancel: () -> Unit = {}): WeaknessDetail
    /** [opponents]: up to 6 slots; a slot with no moves gets the sample build when the species is in a meta team, else a proposed build. */
    fun bringFour(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit = {}): BringPlan
    fun metaCheck(slots: List<TeamSlot>, checkCancel: () -> Unit = {}): List<MetaMatchup>
    /** Strong Pokémon for any team (not usage): for "Strong picks you don't have". Not-owned only. */
    fun strongPicks(limit: Int = 10, checkCancel: () -> Unit = {}): List<Suggestion>
}
```

`BrainFactory.kt`: `object BrainFactory { fun create(ctx: BrainContext): TeamBrain = StubTeamBrain(ctx) }`.
SP2 changes the body to `DefaultTeamBrain(ctx)` and adds a test that it does.

`StubTeamBrain` (SP0): deterministic, fast, believable, so UI agents can build and screenshot:
- `score`: TYPE_BALANCE from `teamDefense` weak spots (18 - 3 per weak spot), every other part at half its max, one INFO
  reason per part "Stub: real scoring arrives with the engine". Grade from the total when 6 are filled.
- `checklist`: all nine kinds; status from simple checks on move ids (`fakeout`, `tailwind`, `protect`...); each MISSING
  item has one `AddPokemon` fix from `fillGaps`.
- `fillGaps`: owned species not on the team by id order (max `limit`), then roster species by id order; gain 1.0 each.
- `bestSix`: first 6 owned species with different `num`, else padded from the roster.
- `itemsFor`: Sitrus Berry, Life Orb, Focus Sash minus items held by other slots.
- `buildFor`: the slot's own moves, nature and SP, each with one INFO reason.
- `weakness`: real member multipliers via `abilityTypeModifier`; one threat use from the first meta team with a move of
  that type, hits via `damageOf`; fixes from `fillGaps` filtered to resisters.
- `bringFour`: slots 0-3, lead 0-1. `metaCheck`: EVEN for every meta team. `strongPicks`: roster by BST, not owned.

`BrainHub.kt`:
```kotlin
class BrainHub(owned: Flow<CollectionState>, format: Flow<BattleFormat>, metaTeams: () -> List<MetaTeam>) {
    /** A brain for [data]; a new one when the owned list or format changes. Shared per data version (latest only). */
    fun brains(data: GameData): Flow<TeamBrain>
}
```
It combines `owned.map { it.entries }.distinctUntilChanged()` with `format.catch { emit(DOUBLES) }`, reads
`metaTeams` once (a failure gives an empty list), and emits `BrainFactory.create(...)`. Brains build their caches lazily
on first use, so creation is instant on any thread.

### 4.3 Sample meta teams
`core/data/sample/MetaSample.kt`:
```kotlin
@Serializable data class MetaTeam(val name: String, val slots: List<TeamSlot>)
@Serializable data class MetaSample(val label: String, val regulation: String, val teams: List<MetaTeam>)
```
`assets/sample/meta_sample.json` is `{"label":"Sample","regulation":"Reg M-D","teams":[...]}`, slots in the
TeamsStore JSON shape (`nature` by enum name, `sp` as an object). The six teams (names shown with "Sample" beside them):

| Team | Slots: species @ item, ability, nature, SP preset, moves |
|---|---|
| Sun | charizard @ charizarditey, solarpower, Timid FS, heatwave solarbeam airslash protect · venusaur @ lifeorb, chlorophyll, Modest S, sleeppowder leafstorm sludgebomb protect · incineroar @ sitrusberry, intimidate, Careful SD, fakeout flareblitz partingshot protect · whimsicott @ focussash, prankster, Calm SD, tailwind moonblast encore protect · garchomp @ choicescarf, roughskin, Jolly FA, earthquake dragonclaw rockslide stompingtantrum · kingambit @ blackglasses, defiant, Adamant A, kowtowcleave suckerpunch ironhead protect |
| Rain | pelipper @ damprock, drizzle, Modest S, hurricane weatherball tailwind protect · basculegion @ choiceband, swiftswim, Adamant A, wavecrash lastrespects aquajet flipturn · archaludon @ assaultvest, stamina, Modest S, electroshot flashcannon dracometeor thunderbolt · rillaboom @ lifeorb, grassysurge, Adamant A, fakeout grassyglide woodhammer uturn · rotomwash @ sitrusberry, levitate, Modest S, hydropump thunderbolt willowisp protect · garchomp @ yacheberry, roughskin, Jolly FA, earthquake dragonclaw rockslide protect |
| Trick Room | hatterene @ focussash, magicbounce, Quiet TS, trickroom expandingforce dazzlinggleam protect · indeedeef @ psychicseed, psychicsurge, Sassy TD, followme psychic helpinghand protect · torkoal @ charcoal, drought, Quiet TS, eruption heatwave earthpower protect · mamoswine @ lifeorb, thickfat, Brave TA, highhorsepower iciclecrash iceshard protect · farigiraf @ sitrusberry, armortail, Quiet TS, trickroom hypervoice psychic protect · incineroar @ shucaberry, intimidate, Careful SD, fakeout flareblitz partingshot protect |
| Tailwind | whimsicott @ mentalherb, prankster, Timid FS, tailwind moonblast encore protect · talonflame @ sharpbeak, galewings, Jolly FA, bravebird flareblitz tailwind protect · dragonite @ choiceband, multiscale, Adamant A, extremespeed scaleshot earthquake firepunch · gholdengo @ lifeorb, goodasgold, Modest S, makeitrain shadowball nastyplot protect · kingambit @ blackglasses, defiant, Adamant A, kowtowcleave suckerpunch ironhead protect · sneasler @ whiteherb, unburden, Jolly FA, closecombat direclaw fakeout protect |
| Sand | tyranitar @ tyranitarite, sandstream, Adamant A, rockslide knockoff icepunch protect · excadrill @ lifeorb, sandrush, Adamant A, highhorsepower ironhead rockslide protect · rotomwash @ sitrusberry, levitate, Modest S, hydropump thunderbolt willowisp protect · dragapult @ focussash, clearbody, Jolly FA, dragondarts phantomforce willowisp protect · sinistcha @ leftovers, hospitality, Bold TD, matchagotcha ragepowder trickroom strengthsap · arcaninehisui @ shucaberry, intimidate, Adamant A, rockslide flareblitz extremespeed protect |
| Snow | abomasnow @ abomasite, snowwarning, Modest S, blizzard gigadrain auroraveil protect · froslass @ lightclay, snowcloak, Timid FS, blizzard shadowball auroraveil protect · baxcalibur @ choiceband, thermalexchange, Adamant A, glaiverush iciclecrash iceshard earthquake · garchomp @ lifeorb, roughskin, Jolly FA, earthquake dragonclaw rockslide protect · incineroar @ sitrusberry, intimidate, Careful SD, fakeout flareblitz partingshot protect · annihilape @ leftovers, defiant, Adamant A, ragefist closecombat bulkup protect |

SP presets (HP/Atk/Def/SpA/SpD/Spe, total 66): A and FA = 2/32/0/0/0/32; S and FS = 2/0/0/32/0/32;
TA = 32/32/2/0/0/0; TS = 32/0/2/32/0/0; SD = 32/0/2/0/32/0; TD = 32/0/32/0/2/0.
Each team has at most one Mega Stone. `MetaSampleTest` runs `validateTeam` on every team and requires zero warnings,
every id in the data and every species legal.

Threats for the brain: distinct species of all meta teams, first build seen wins, ordered by count (desc) then first
appearance. Scoring uses the first 12 ("scored threats"); the weakness drill-down lists all of them.

### 4.4 Team edits from outside the editor (`core/data/TeamEditBus.kt`)
The weakness screen, history restore and fixes applied off the editor must not race the open editor's in-memory copy.
```kotlin
class TeamEditBus(private val saver: TeamSaver) {
    val edits: SharedFlow<Team>   // extraBufferCapacity 8, replay 0
    /** Saves through TeamSaver (so a closed editor reads it next time) and tells an open editor to apply it. */
    fun apply(team: Team)
}
```
`TeamEditorViewModel` collects `edits.filter { it.id == teamId }` and runs `edit { incoming }`, so the change gets
undo, history and the normal save path. While another screen is on top, the editor makes no edits of its own.

### 4.5 History contract (`core/data/TeamHistory.kt`)
```kotlin
@Serializable
data class TeamVersion(val id: String, val at: Long, val team: Team, val label: String? = null, val kind: String = "edit")
interface TeamHistoryRecorder {
    fun onEdited(team: Team)
    /** The editor's first Ready state; records an "opened" version when the team has no history yet. */
    fun onOpened(team: Team)
}
object NoTeamHistory : TeamHistoryRecorder { override fun onEdited(team: Team) {}; override fun onOpened(team: Team) {} }
```
`kind`: `"edit"`, `"opened"`, `"before-restore"`, `"restore"`. SP6 implements `TeamHistoryStore : TeamHistoryRecorder`
and changes the AppContainer line's declared type to `TeamHistoryStore`.

---

## 5. The engine (SP2)

Files: `BrainTables.kt`, `MemberFacts.kt`, `Duel.kt`, `Weights.kt`, `TeamScorer.kt`, `BuildAdvisor.kt`,
`ItemAdvisor.kt`, `Checklist.kt`, `GapFiller.kt`, `BestSix.kt`, `WeaknessAdvisor.kt`, `BattlePlanner.kt`,
`DefaultTeamBrain.kt`. No Android imports. Deterministic: no randomness, every tie broken by species id then move id.

### 5.1 Tables (`BrainTables.kt`)
- `PROTECT_MOVES` = protect, detect, spikyshield, kingsshield, banefulbunker.
- `FAKE_OUT` = fakeout. `REDIRECT_MOVES` = followme, ragepowder. `REDIRECT_ABILITIES` = lightningrod, stormdrain (half credit).
- Speed control, with credit: tailwind 1.0; trickroom 1.0 (0.5 when fewer than 2 slow members, Section 5.4);
  icywind, electroweb, bulldoze 0.6; rocktomb, lowsweep, scaryface 0.4; thunderwave, nuzzle, glare 0.4.
  Prankster on a member with tailwind or thunderwave adds 0.2. A Choice Scarf holder counts 0.3.
- Weather setters: abilities drought (sun), drizzle (rain), sandstream (sand), snowwarning (snow) at 1.0; moves sunnyday,
  raindance, sandstorm, snowscape, chillyreception at 0.5. Terrain setters: electricsurge, grassysurge, psychicsurge
  (1.0); electricterrain, grassyterrain, psychicterrain, mistyterrain (0.5).
- Weather/terrain users, with weight: sun: chlorophyll, solarpower 1.0; solarbeam, weatherball 0.5; Fire STAB attacker
  0.5. Rain: swiftswim 1.0; raindish, hydration 0.3; hurricane, thunder, weatherball 0.5; Water STAB attacker 0.5.
  Sand: sandrush, sandforce 1.0; sandveil 0.3; weatherball 0.5; Rock type 0.3. Snow: slushrush 1.0; icebody, snowcloak
  0.3; blizzard, auroraveil, weatherball 0.5; Ice type 0.3. Electric terrain: surgesurfer 1.0; risingvoltage,
  terrainpulse 0.7; grounded Electric STAB attacker 0.5. Grassy: grassyglide, terrainpulse 0.7; grounded Grass STAB 0.5.
  Psychic: expandingforce, terrainpulse 0.7; grounded Psychic STAB 0.5.
- Status move values (Section 5.6), setup moves (swordsdance, nastyplot, calmmind, dragondance, bulkup, quiverdance,
  shellsmash, bellydrum), pivot moves (uturn, voltswitch, flipturn, partingshot), recharge moves never picked
  (hyperbeam, gigaimpact, blastburn, frenzyplant, hydrocannon), `VARIABLE_POWER` reused from TeamReport (scored as 60
  power for move choice, left out of damage).
- Ability values (Section 5.6). Intimidate-proof abilities: clearbody, hypercutter, whitesmoke, mirrorarmor,
  innerfocus, owntempo, oblivious, scrappy, guarddog; Intimidate punishers: defiant, competitive, rattled.
- Power bonus abilities: hugepower, purepower +80 BST; adaptability, pixilate, aerilate, refrigerate, dragonsmaw,
  toughclaws, sharpness, technician, sheerforce, ironfist, strongjaw, megalauncher, supremeoverlord +20.
- `RESIST_BERRY`: type to berry for all 18 (occa Fire, passho Water, wacan Electric, rindo Grass, yache Ice, chople
  Fighting, kebia Poison, shuca Ground, coba Flying, payapa Psychic, tanga Bug, charti Rock, kasib Ghost, haban Dragon,
  colbur Dark, babiri Steel, roseli Fairy, chilan Normal).
- Status-spreading moves (for Lum Berry): willowisp, spore, sleeppowder, yawn, thunderwave, nuzzle, glare, toxic.
- Taunt users (for Mental Herb): taunt, encore.

### 5.2 Member facts (`MemberFacts.kt`)
For a (species, build) pair, computed once and cached by `(speciesId, slot)`:
battle form (via `battleSpecies`), types, ability (form's slot-0 for Megas, else build's, else slot-0), level-50 stats
(`slotStats`), damaging moves (supported for damage; `VARIABLE_POWER` for coverage), status moves, roles (from moves
and ability via the tables), speed-control credit, weather/terrain set and use, `physical` (Atk-based damaging moves
>= Sp. Atk ones; ties by higher stat), `bulk` = hp * (def + spd) / 2 / 1000 (frail below 14, bulky from 22),
effective BST (form BST + ability bonus), the multiplier taken from each of the 18 types (types times
`abilityTypeModifier`).

Owned builds are cleaned before use: moves the species cannot learn in this data are dropped, an ability it cannot have
becomes slot-0, SP goes through `legalSp`, items not in the data or in `notInChampionsItems` are dropped. Each drop adds
an INFO reason "Skipped Ice Beam: not learnable in this data".

### 5.3 Duel model (`Duel.kt`)
`duel(a, b, doubles)` for member a against member b, built on the calc's own path:
- a's best hit: every supported damaging move through `damageOf(data, CalcInputs(sideOf(a, move), sideOf(b), Field(doubles)))`,
  with `Side.item` only when in `CALC_ITEMS`, and `intimidate` set when the other side has Intimidate.
- Uses to KO = `ceil(hp / mean damage per use)`, `null` above `MAX_HITS` (5). Mean, not the exact KO program, because the
  search needs tens of thousands of duels; screens that show a verdict still use `koByUse`.
- Best move: fewest uses, then highest mean damage.
- Order: higher priority of the two best moves goes first; else `orderOf(effectiveSpeed(spe, SpeedMods(scarf)), ...)`.
  Trick Room is not applied in duels.
- Outcome: `matchupOf(myUses, theirUses, order)`. Cell value: WINS 1.0, SPEED_TIE 0.5, LOSES 0.0.
Duels against the scored threats are cached per candidate for the brain's lifetime.

### 5.4 Team score (`TeamScorer.kt`, `Weights.kt`)
Score = sum of part points, clamped to 0..100. Part maximums:

| Part | Doubles | Singles | In plain words |
|---|---|---|---|
| Type balance | 18 | 22 | Few shared weaknesses |
| Coverage | 14 | 18 | Your moves hit every type hard |
| Meta threats | 16 | 20 | Someone beats each sample threat |
| Speed control | 12 | 8 | Tailwind, Trick Room, speed drops |
| Fake Out | 5 | 0 | Flinch a foe on turn 1 |
| Intimidate | 5 | 3 | Weakens physical attackers |
| Redirection | 3 | 0 | Follow Me, Rage Powder |
| Protect | 5 | 2 | Most members can Protect |
| Spread moves | 5 | 0 | Moves that hit both foes |
| Weather and terrain | 7 | 7 | Setters with users, no clashes |
| Power | 10 | 20 | Strong base stats |
| Mega Evolution | 0 (penalty only) | 0 | One Mega per battle |

When there are no scored threats (broken or empty sample file), Meta threats has max 0 and every other max is scaled by
100 / (100 - its threat max). Parts with max 0 are left out of the list. `n` = filled slots.

**Type balance.** For each attacking type t, from each member's multiplier m (types and ability):
weak weight 2 for m >= 4, 1 for m > 1; answer weight 1 for m = 0, 0.75 for m <= 0.25, 0.5 for m < 1.
`net(t) = weak - answers`; `penalty(t) = max(0, net(t)) + (1 if 3 or more members are weak)`.
Points = max(0, max - (max / 6) * sum of penalty). One BAD reason per type with a penalty, key `weak:<type>`:
"Ground: 3 weak, 1 immune (Levitate)" (the counts in `countWords` style), points = -(max/6) * penalty. No penalty at all:
GOOD "No shared weak spot".

**Coverage.** From `teamOffense(data, slots)`: per single type, 1 if hit super-effectively, 0.5 if the best hit is
neutral, 0 if every move is resisted. Points = max * sum / 18. Reasons: WARN per gap "Nothing hits Steel
super-effectively" (key `gap:Steel`), BAD per fully resisted type "Every move is resisted by Fairy". No gaps: GOOD.

**Meta threats.** For each scored threat k: answers = members with WINS + 0.5 per SPEED_TIE;
s = 0 for 0 answers, 0.6 for under 2, 1.0 for 2 or more. Points = max * mean(s). Reasons, key `threat:<id>`:
BAD "No answer to Kingambit", WARN "One answer to Garchomp: Rotom-Wash", GOOD "Handled: Dragapult (3 answers)".
Threats are equal weight; usage numbers are never read.

**Speed control.** Each member's credit (5.1); slow member = battle-form base Speed 60 or less; Trick Room credit is 1.0
with 2 or more slow members on the team, else 0.5. s = min(1, best + 0.5 * second best). Fast team floor: with no
source and 3 or more members at 150 Speed or more (build stats), s = 0.5. Points = max * s. Reasons: GOOD "Tailwind:
Whimsicott", WARN "Trick Room with only 1 slow member", BAD "No speed control".

**Fake Out / Intimidate / Redirection.** 1 when any member has it (Redirection: moves 1.0, Lightning Rod or Storm Drain
0.5). Points = max * credit. GOOD "Fake Out: Incineroar" or BAD "No Fake Out".

**Protect.** need = ceil(n * 2 / 3) (4 of 6). Points = max * min(1, members with a Protect move / need).
WARN "Only 2 of 6 can Protect" when short.

**Spread.** Points = max * min(1, members with a damaging spread move / 2). GOOD "Spread moves: Heat Wave (Charizard),
Rock Slide (Garchomp)" or WARN.

**Weather and terrain.** base = max / 2 ("No weather or terrain: neutral" INFO). With setters for exactly one weather
and/or one terrain: + min(max / 2, (max / 4) * users) where users is the summed user weight for that field; a setter
with no users: + 0.5 ("Sets sun, but nothing uses it" WARN). Two different weathers set: - max / 3 ("Drought and Drizzle
cancel each other" BAD). Sun with 2 or more Water attackers, or rain with 2 or more Fire attackers: - 1 (WARN).
Clamp to 0..max.

**Power.** p = clamp((effective BST - 400) / 200, 0, 1) per member. With 2 or more Mega Stone holders only the one with
the biggest BST gain counts as Mega; the rest count as their base form. Points = max * mean(p). INFO "Average base
stats 541"; WARN per member with p < 0.25 "Pikachu has low base stats (BST 320)".
Unspent Stat Points count as missing stats (1 SP is 1 stat point at level 50): the points use p from effective BST minus
the SP left, with WARN "Garchomp has 66 Stat Points left" for the difference.

**Mega Evolution.** -4 per Mega Stone holder beyond the first: BAD "Only one Pokémon can Mega Evolve per battle:
Garchompite on Garchomp is wasted".

**Grade** (6 filled only): S 85+, A 75+, B 65+, C 50+, D below. Fewer than 6: grade null, UI shows "n of 6".

### 5.5 Explaining a change
`diffReasons(before, after)`: per part, (1) reasons in `after` whose key is not in `before` with positive points, as
is; (2) negative reasons in `before` whose key is gone from `after`, as GOOD with "Fixes: " + text; (3) new negative
reasons, as is. Sort by |points| and keep 3. This powers suggestions, swaps, Best 6 member reasons (the member's
reasons = diff of the team without it vs with it) and version comparison.

### 5.6 Proposed builds and build advice (`BuildAdvisor.kt`)
Team needs, from the other filled slots: missing roles, weak-spot types, gap types, Trick Room team (a TR setter on the
team, or 2 or more slow members including this one), field set, scored threats (speed, physical or special).

**Moves** (0-100 utility; greedy, 4 picks, every pick re-scored against the picks so far):
- Damaging: eff = power * STAB (1.5, Adaptability 2.0) * accuracy/100 * fit * spread * hits, where fit = form's
  attacking stat / its higher attacking stat (Body Press uses Def), spread = 1.15 in Doubles for spread moves, hits = the
  default hit count from `MULTI_HIT`. u = min(90, 0.45 * eff) + 6 per team gap type it hits super-effectively (cap 18)
  + 4 per scored threat it hits super-effectively that earlier picks do not (cap 12) + 8 for priority when the member is
  slower than half the threats + 10 for pivots. Same type as an earlier pick: -35. Recharge moves: never.
- Status, Doubles / Singles: Protect family 62 / 20 (one only); Fake Out 70 if the team has none else 40 / 10; Tailwind
  66 if no speed control and not a Trick Room team, 35 if it has some, 0 on a TR team / 30; Trick Room 66 on a TR team
  without a setter, 40 with one, 10 otherwise / 25; Icy Wind and Electroweb max(damage utility, 45 without speed control
  else 30); Thunder Wave, Nuzzle, Glare 30; Follow Me, Rage Powder 60 with no redirection and a setter or 2 frail
  attackers, else 35 / 0; Helping Hand 30 / 0; Wide Guard 40 when 3 or more threats carry spread moves, else 15 / 0;
  Quick Guard 15; Spore 55; Sleep Powder 40; Yawn 25; Will-O-Wisp 35, +10 when 3 or more threats are physical; Snarl
  35 or its damage utility; Parting Shot 35; Taunt 30; Encore 25; Haze, Clear Smog 20; Recover, Roost, Strength Sap 30 /
  45; setup moves 30 / 45, only once 2 damaging moves of that category are picked, one setup move at most; weather and
  terrain moves 40 when the team has users and no ability setter, else 5; Reflect, Light Screen 30, Aurora Veil 50 on a
  snow team else 0; Pollen Puff, Ally Switch 20; anything else 5.
- At least 2 damaging moves, or 1 for a support (Follow Me or Trick Room picked, or both attacking stats under 90 base).
- Reasons per pick: "STAB Ground, hits both foes", "Covers Steel and Fire, your team's gaps", "Your team has no Fake
  Out", "Blocks a turn of double attacks", "Your team has no speed control".
- `changes`: picks not on the slot now; `replaceIndex` = a free move slot, else the current move with the lowest utility.

**Ability**: value table: intimidate 10 (Doubles) / 6; drought, drizzle, sandstream, snowwarning 9 with users else 5;
the three surges 8; levitate 6; prankster 7 with a status speed-control move; multiscale 5; regenerator 4; defiant,
competitive 4; weather/terrain user abilities 6 when the team sets that field else 1; friendguard 3 (Doubles); innerfocus
3; the power bonus abilities 5; others 1. Megas keep the Mega's ability. Reason "Intimidate: your team has none" etc.

**Nature**: category from the chosen damaging moves (physical, special or mixed).
- Trick Room member (TR team and base Speed 60 or less): -Spe nature raising the attacking stat (Brave, Quiet) or, for a
  support, the weaker defence (Relaxed, Sassy). Reason "Trick Room: slower moves first".
- Support (fewer than 2 damaging moves): +Def if 3 or more scored threats are physical else +SpD; lower the unused
  attacking stat (Bold/Calm when it has no physical move, Impish/Careful otherwise; Fake Out counts as physical).
- Attacker: with 32 Speed SP, count scored threats it outspeeds with a +Spe nature but not with a neutral one. One or
  more: Jolly/Timid, reason "Jolly reaches 169 Speed: outspeeds Garchomp (Sample), which Adamant can't". None:
  Adamant/Modest, reason "Nothing extra to outspeed with Jolly, so take the power". Mixed: raise the higher attacking stat
  and lower Def (Lonely, Mild).
- Tailwind is not counted in speed targets (reason line: "Speed targets are without Tailwind").

**SP** (`rules.maxSpTotal`, `rules.maxSpPerStat`):
1. Speed: Trick Room member 0. Else the speed target = the fastest scored threat the member can strictly outspeed with
   at most the per-stat max and its nature, among threats faster than it at 0 SP; SP = the smallest value that beats it
   (`statsAt50`). No target in reach: 32 when 32 SP outspeeds more threats than 0 SP does, else 0. Reason
   "Speed 20 SP: 156 Speed, outspeeds Garchomp (155)" or "Can't outspeed Dragapult even at 32 SP: SP go to bulk".
2. Attack: 32 in the main attacking stat for attackers.
3. The rest: HP up to the cap, then the weaker defence (Def when 3 or more threats are physical), then the other.
   Reason "HP 14 SP and Sp. Def: takes special hits better".

### 5.7 Items (`ItemAdvisor.kt`)
Evaluators return (value 0-10, reasons) for a member in its team; items in `notInChampionsItems` or missing from the
data are skipped; items not listed are never suggested (still pickable).
- Mega Stone of this species: 4 + clamp((Mega BST - base BST) / 20, 0, 4) + change in type-balance penalty count;
  -6 when another slot holds a Mega Stone. "Mega Evolves: +100 base stats, gains Drought."
- Choice Scarf: attackers with 3 or more damaging moves, not a Trick Room member: 2 + 1 per scored threat with speed in
  [own speed, floor(own speed * 1.5)) (cap 7); halved with Protect or status moves ("Locks it into one move: Protect
  would be wasted"). "Scarf: 195 Speed, outspeeds Garchomp and Dragapult (Sample)."
- Choice Band / Specs (matching category): 6 with four damaging moves, else 2 with the same lock-in reason.
- Life Orb: attackers with 2 or more damaging moves: 5. "+30% damage, keeps Protect; costs 10% HP per hit."
- Expert Belt: 3 + 0.5 per scored threat it hits super-effectively (cap 5).
- Focus Sash: frail and (Trick Room or Tailwind setter or Fake Out user): 5; frail attacker: 3.
  "Survives one hit from full HP, so Trick Room goes up."
- Assault Vest: no status moves and bulk 14+: 5. "+50% Sp. Def; it has no status moves to lose."
- Sitrus Berry: bulk 14+: 4 for supports, 3 otherwise. Leftovers 2 / 4 (Singles). Rocky Helmet: bulk 22+ and Def >= SpD: 2.
- Light Clay with a screen move: 5. Weather rock (heatrock, damprock, smoothrock, icyrock) for its weather's setter: 5
  with users, else 2 ("Sun lasts 8 turns, not 5"). Terrain Extender for a terrain setter: 4. Terrain seeds
  (electricseed, grassyseed, psychicseed, mistyseed) for a grounded member when the team sets that terrain: 3.
- Resist berry for type T the member is weak to: 2, +2 when the team's net(T) > 0, +1 at x4, +1 when 2 or more threats
  carry T moves (cap 6). "Shuca Berry: halves one Ground hit; your team has 3 Ground weaknesses." Chilan Berry: 1.
- Weakness Policy: bulky attacker with 2 or more weaknesses: 3. Lum Berry: 2, +1 when 2 or more threats spread status.
  Mental Herb: Tailwind or Trick Room setter without Prankster when a threat carries Taunt or Encore: 3.
- Type boosters (charcoal, mysticwater, magnet, miracleseed, nevermeltice, blackbelt, poisonbarb, softsand, sharpbeak,
  twistedspoon, silverpowder, hardstone, spelltag, dragonfang, blackglasses, metalcoat, fairyfeather, silkscarf) for a
  matching STAB attacker: 2. Muscle Band (physical), Wise Glasses (special): 2.5. Light Ball on Pikachu: 6.
- `itemsFor`: rank all, drop items held by other slots (they become `betterButTaken` when higher than the top free
  one), keep `limit`. A slot from an owned build keeps its own item at the top when set, reason "On your saved build".
- `assignItems(team)`: owned-build items first (a clash keeps the earlier slot; the later one is reassigned with reason
  "Life Orb is taken by Garchomp (Item Clause)"), then greedy over all (slot, item, value) highest first.

### 5.8 Checklist and fixes (`Checklist.kt`)
| Kind | Done | Partly | Missing | Fixes (at most 3, best first) |
|---|---|---|---|---|
| Speed control | any source | - | none | AddMove for members that learn tailwind, trickroom, icywind, electroweb, thunderwave; AddPokemon via `fillGaps(role = TAILWIND or TRICK_ROOM)` |
| Fake Out | a member runs it | a member learns it | nobody learns it | AddMove(fakeout); AddPokemon(role FAKE_OUT) |
| Intimidate | a member has it | a member could (ability option) | none | SetAbility; AddPokemon(role INTIMIDATE) |
| Redirection | Follow Me / Rage Powder | Lightning Rod / Storm Drain only | none | AddMove; AddPokemon(role REDIRECTION) |
| Spread moves | 2+ members | 1 | 0 | AddMove of the best spread move per member |
| Protect | need met | 2 or more but short | 0-1 | AddMove(protect family) for members without it, free slot first |
| Coverage | no gaps | 1-2 gaps | 3+ gaps | AddMove of moves that hit a gap type super-effectively |
| Weak spots | no penalty | 1 type | 2+ types | OpenWeakness per type, worst first |
| Meta threats | all answered | some with one answer | any with none | OpenCounters per threat, worst first |
Singles hides Fake Out, Redirection and Spread moves. On a full team, AddPokemon fixes carry `replaceSlot` (5.9). Texts: "No speed control", "Fake Out: Incineroar",
"Incineroar learns Fake Out but doesn't run it", "Only 2 of 6 can Protect", "No answer to Kingambit".

### 5.9 Fill the gaps (`GapFiller.kt`)
Pool: every roster species not on the team (Species Clause by `num`), as owned variants (each owned build; a PROPOSED
build when it has none) and not-owned PROPOSED builds. Pass 1: context-free builds, gain = score(team + c) - score(team)
in the first empty slot. Pass 2: the top 20 get builds proposed for this team, items by `assignItems`, re-scored.
`role` keeps only candidates whose build has that role. Returns the top `limit` owned and top `limit` not owned, each
with 3 diff reasons. A full team (no empty slot) gets empty lists; swaps for a full team come from checklist fixes and
the weakness screen: each candidate is scored in place of each member, and the best pair becomes
`Fix.AddPokemon(replaceSlot = member)` or a `Swap`.

### 5.10 Best 6 (`BestSix.kt`)
1. Pool: owned variants (`ownedOnly`), minus `exclude`. Fewer than 6 distinct `num`: add the best not-owned PROPOSED
   candidates by solo value until 6 can be filled; `notOwnedCount` says how many.
2. Precompute member facts and threat duels for the pool (cached).
3. Shortlist at most 80: top 60 by solo value (Power part + role credits + threat wins / T), plus the top 3 per role
   (Fake Out, Intimidate, Redirection, Tailwind, Trick Room, each weather and terrain setter), plus `mustInclude`.
4. Beam search, width 12, depth 6: extend each partial team by every shortlist candidate that keeps Species Clause and at
   most one Mega Stone holder; score partial teams with the normal scorer; keep the best 12 distinct sets.
   `mustInclude` members are placed first.
5. Local search on the best team: try every (member, shortlist candidate) swap; take the best improving one; repeat
   until none improves or the budget runs out.
6. Propose builds in team context for PROPOSED members, `assignItems`, final score. Member reasons from 5.5.
7. `checkCancel` between beam rows and swap passes; `onProgress` 0..1 by phase (precompute 0-0.3, beam 0.3-0.8,
   local 0.8-1). Hitting `budgetMs` returns the best so far with `timedOut = true`.

### 5.11 Weakness detail (`WeaknessAdvisor.kt`)
- `members`: each filled slot's multiplier for the type with ability; `byAbility` when the ability changed it.
- `teamWeakTypes`: types with net > 0 (Section 5.4), in `sortedForGrid` order. The chosen type is always included.
- `threats`: every meta species (not only the 12 scored) whose build carries a damaging move of the type; per weak member
  the exact `damageOf` + `koByUse` (with Sitrus when held) and `shortVerdict` text. Ordered by the worst hit.
- `fixes`: resisters = `fillGaps` candidates whose battle form takes 0.5 or less from the type (owned first, 5 each);
  berries = the resist berry for each weak member, valued by 5.7, only when free; moves = AddMove of moves that hit the
  threats carrying the type super-effectively; abilities = SetAbility where another of the member's abilities makes it
  immune or resistant; swaps = for the 2 most exposed members, the best candidate that resists the type, scored in place.

### 5.12 Bring 4 and meta check (`BattlePlanner.kt`)
Opponent builds: given moves as is; none given: the first meta build of that species, else a PROPOSED build. Cells =
duels, my 6 x their 6.
- Bring sets (15 in Doubles, 20 in Singles): value = 10 * mean over opponents of s (0 / 0.6 / 1.0 by answers among the
  four, as in 5.4) + 2 with speed control when 2 or more opponents outspeed 2 or more of the four + 1.5 with Fake Out
  + 1.5 with Intimidate when 2 or more opponents are physical and fewer than 2 have Intimidate-proof or punishing
  abilities - 2 per type that 2 or more of the four are weak to and 2 or more opponents carry as STAB.
- Leads (6 pairs; 1 in Singles): mean cell value of the lead against all opponents * 4 + 2 for Fake Out + 2 for a
  Tailwind or Trick Room setter + 1 for Intimidate + 1 for a spread move - 1.5 per shared weakness of the pair.
- Reasons: "Bring Incineroar: beats Garchomp and Kingambit; Fake Out and Intimidate", "Lead Whimsicott and Dragonite:
  Tailwind on turn 1", "Leave Venusaur: weak to their Charizard and Talonflame". Two alternatives (next best sets).
- `answers`: per opponent, the best of the four and its outcome: "Rotom-Wash beats it", "No answer in your four".
- Meta check: per sample team, plan = `bringFour`; value = mean s over their six - 0.3 * (share of my four that lose to
  3 or more of their six). GOOD 0.70+, EVEN 0.45 to 0.70, BAD below 0.45. Reasons: the 2 strongest from the plan plus
  "Nothing in your best 4 beats Kingambit".

### 5.13 Performance targets
Measured on the JVM in tests with 3x headroom over the device target; device target is a mid-range phone (Pixel 4a class).

| Operation | Device target | JVM test limit |
|---|---|---|
| First use precompute (295 roster + 300 owned variants, 12 threats) | 600 ms | 1800 ms |
| `score` | 2 ms | 6 ms |
| `checklist`, `itemsFor`, `buildFor` | 20 ms | 60 ms |
| `fillGaps` (after precompute) | 150 ms | 450 ms |
| `weakness` | 120 ms | 360 ms |
| `bringFour` | 50 ms | 150 ms |
| `metaCheck` (6 teams) | 300 ms | 900 ms |
| `bestSix`, 295 owned species | 500 ms typical, 1500 ms hard budget | must finish within budget + 200 ms |

Caches are plain maps owned by one `DefaultTeamBrain`; a brain is built for one context, so no invalidation is needed.
Callers serialise use per screen with `mapLatest`; the brain is safe to read from one coroutine at a time and guards its
lazy caches with `synchronized`.

### 5.14 SP2 tests
- Every table id exists in champions.json (moves, abilities, items) with the right kind (protect moves are Status,
  spread table matches `SPREAD_TARGETS`).
- Member facts: Incineroar roles (Fake Out, Intimidate), Mega via stone, owned-build cleaning reasons.
- Duel agrees with `findCounters` on WINS/LOSES for 5 fixture pairs.
- Each part on hand-built teams with hand-computed points: type balance (three Ground-weak members and one Levitate),
  coverage, speed control (Trick Room with 1 vs 2 slow members), Protect need for n = 3 and 6, field clash, Mega penalty.
- Every `PartScore` has at least one reason; every suggestion has 1-3 reasons; property test over 200 seeded random
  legal teams.
- Speed SP: exact values for 3 fixtures (e.g. smallest SP to beat a 155-Speed target), Trick Room member gets 0.
- Items: Item Clause exclusion and `betterButTaken`; resist berry only when weak; Scarf reason names the outsped threat;
  `notInChampionsItems` never suggested.
- Checklist statuses and fixes for 4 teams; Singles hides the doubles-only kinds.
- Fill gaps: owned first; a Ground-weak team gets a Ground-immune top owned pick when one exists.
- Best 6: Species Clause (one Rotom), at most one Mega Stone, determinism (same output twice), timing with all 295 owned,
  cancellation throws `CancellationException` through `checkCancel`, fewer than 6 owned sets `notOwnedCount`.
- Bring four: 15 subsets in Doubles, 20 in Singles, lead within bring, deterministic.
- No usage: a test that `DefaultTeamBrain` output is identical when `ladderUsage`, `brought` and `winRate` of the sample
  change (the brain has no access to them: `BrainContext` has no usage field).
- `BrainFactory.create` returns `DefaultTeamBrain`.

---

## 6. SP1: My Pokémon (A1-A4)

### 6.1 Storage
`CollectionStore` (SP0). Order: `addedAt` ascending, then id. Backup (c-teams format): `encodeBackup` adds
`"owned": [OwnedEntry...]` beside `"teams"`; version stays 1 (older apps ignore unknown keys; older backups have no
`owned`). Restore merges by `speciesId`: new species are added; for a species already owned, builds are added when no
existing build has the same `slot`; build ids that clash get a new id. Restore message adds "Added 5 Pokémon and 2
builds." Unreadable entries are kept on disk, counted, never overwritten.

### 6.2 Owned mark on a Pokémon's page (A1)
`OwnedToggleButton` in the hero icon row, before the star: `plus` icon "Add to My Pokémon" when not owned, `check` icon
"In My Pokémon, remove" when owned (contentDescription carries the words; 48dp). Acts on `ownedKey(species)`, so a Mega
or Aegislash-Blade page marks the base. Hidden for upcoming species. Adding: snackbar "Added Garchomp to My Pokémon".
Removing an entry with builds asks first: dialog "Remove Garchomp and its 2 builds?" with "Remove" and "Keep".

### 6.3 Dex Owned filter and badge (A1)
- `DexFilters.ownedOnly: Boolean` and `dexRows(data, f, owned: Set<String> = emptySet())`; `legalSpecies` keeps a
  species when `ownedKey(it) in owned` (Megas of owned species show too). `active` counts it.
- An "Owned" chip (word only; selected chips already show their state) right after c-search's "Filters" chip, Pokémon tab only. With nothing owned, the
  chip still shows; the empty list says "You haven't marked any Pokémon yet." with a button "Open My Pokémon".
- A "By matchup" chip (shield glyph as `leading` + word) after "Owned", shown when `WEAKNESS_READY`, opens `MATCH_FINDER` empty.
- Badge (SP0 in `PokemonListRow`): a 20dp gold square with ink outline and stepped corners, `check` glyph 14dp in ink,
  overlapping the sprite's bottom-right corner by 4dp; drawn only when `owned`. Whole-number scale only. The row's
  merged text ends ", owned". Also used in the team species picker, matchup finder and bulk add.

### 6.4 My Pokémon screen (`COLLECTION`, A1/A3/A4)
Opened from the Teams header button "My Pokémon" and the Dex empty state. `PixelTabRow`: "Pokémon" | "Progress".
- **Pokémon tab**: line "42 Pokémon · 7 builds"; buttons (FlowRow, 40dp compact, `shorter` labels at 320dp):
  "Add Pokémon" (plus) -> `COLLECTION_ADD`, "Add from my teams" (teams glyph). Search field (`PixelSearchBar`, name
  match via `normalizeForSearch`). Rows: `PokemonListRow(owned = true)` with trailing "2 builds" / "No build". Tap: a
  `PixelBottomSheet` for that Pokémon: its builds (label or "Build 1", item icon + name, ability, nature, moves on wrapped
  lines), each with "Edit" and "Delete" (delete has a snackbar Undo); buttons "New build" -> `OWNED_BUILD`,
  "Open page" -> Pokémon detail, "Remove from My Pokémon" (confirm as 6.2).
  Empty: `EmptyState(Searching, "No Pokémon yet", "Mark the Pokémon you have. Team suggestions use them first.")`
  with "Add Pokémon".
- **Add from my teams**: every filled slot of every readable team (unsaved editor copies included via
  `TeamSaver.pending`): its species is added; its build is added unless blank (no moves, no item, Hardy, 0 SP) or an
  equal build exists (same `slot`). Message "Added 9 Pokémon and 12 builds from your teams." or "Everything in your
  teams is already here."
- **Progress tab** (cards, top to bottom):
  1. "Collection": "42 of 295 Pokémon" with a `BlockBar` meter (role progressbar, spoken "42 of 295"), then
     "7 builds saved".
  2. "Megas you can use": owned species with a legal Mega: sprite, "Garchomp: Mega Garchomp with Garchompite", one row
     per Mega form (Charizard has two). None: "None yet. Pokémon with a Mega Evolution show here once you add them."
  3. "Strong picks you don't have": `brain.strongPicks(10)`: rows with sprite, name, `NotOwnedTag`, 2 `ReasonLine`s,
     button "I have it" (adds). A line under the title: "Chosen for what they bring to a team, not for how often
     people use them."
  4. "In your teams but not marked": species in teams not owned, with "Mark all as owned".
  5. "By type" (collapsed by default): 18 rows "Fire 5 of 21".

### 6.5 Bulk add (`COLLECTION_ADD`, A3)
A tick list of every team species (`teamRoster`), mirroring ownership: ticked = owned. Search field and the type chip
row (same `ChipRow` look as the Dex). Each row: whole row is the toggle (48dp min, `Role.Checkbox`, state spoken),
checkbox glyph (drawn square with check, `CollectionIcons.box`/`boxChecked`), sprite, name, types, and the owned badge
semantics. Header: "Tick the Pokémon you have." and "Select all shown" / "Clear all shown" text buttons. Bottom bar
(above gesture inset, `navigationBarsPadding`): "Save 5 changes" (disabled with "No changes" when none). Untick of an
owned species with builds is allowed; Save then asks "Remove 2 Pokémon and their 3 builds?". Back with unsaved changes:
dialog "Discard 5 changes?" "Discard" / "Keep editing". Logic in `BulkAddLogic.kt`: `applyTicks(entries, ticked, now)`.

### 6.6 Owned builds (`OWNED_BUILD`, A2)
A one-slot editor reusing the team editor's pieces: ability chips, `ItemField` + `ItemSheet`, `NatureField` +
`NatureSheet`, `SpSlider` x 6 with the SP total line, four move fields + `MoveSheet`, plus a "Name" text field
(max 30 characters, hint "e.g. Scarf set"). Saves on every change (CollectionStore update). From the team editor:
`OwnedBuildActions` shows "Save as my build" (always, for a filled slot; message "Saved to My Pokémon") and, when the
species has builds, "Use my build" -> a sheet listing them; picking one replaces the slot (`onApplySlot`), keeping
nothing from the old slot, message "Used your Scarf set". When a team slot's species is not owned, "Save as my build"
also marks it owned.

### 6.7 Species picker in the team editor
`SpeciesSheet(..., owned)` shows the owned badge; when anything is owned, a "My Pokémon" chip at the top filters to owned
(default off). Order is unchanged.

### 6.8 SP1 edge cases
Owned id missing from the loaded data: kept on disk, not listed, Progress shows "2 Pokémon are not in this game data".
Upcoming species: not in bulk add, no toggle. Store unreadable: the screen shows the house error state ("My Pokémon
couldn't be read. Nothing was changed.") and toggles are disabled. 1,000 builds: lists are lazy.

### 6.9 SP1 tests
`ownedKey` (Mega, battle-only, regional, Rotom form); store round trip, bad entry isolation, unreadable kept, update
refused after a failed read; `applyTicks` adds/removes/keeps `addedAt`; add-from-teams dedupe; backup with and
without `owned`, restore merge rules; Dex `ownedOnly` with Megas; progress counts, Megas you can use (two Charizard
Megas), not-marked list.

---

## 7. SP3: Weakness drill-down and matchup finder (C10-C13)

### 7.1 Entry
In the Overview's "Team weaknesses" card, every row in "Weak to" and "Even" (SP0 makes them clickable with
`Role.Button`, the app's usual press feedback, 48dp, spoken "Ground, 3 weak, 1 immune. Open details") opens
`WEAKNESS(teamId, type)`. A trailing `chevronRight` glyph marks them.

### 7.2 Weakness screen
Loads the team like the editor (store + `TeamSaver.pending`), brain from `BrainHub`, `brain.weakness` on Default.
Layout (single column, `screenPadding`, max content width):
1. **Type chips**: only `teamWeakTypes` as `PixelFilterChip`s (type colour chip style), the open type selected.
   Switching re-runs. A single weak type shows one selected chip.
2. **Your team** card: per member row: sprite 40dp, name, then `StatusTag`: "x4 Weak" / "x2 Weak" (warn, BAD tone),
   "Neutral" (NEUTRAL), "x½ Resists" / "x¼ Resists" (GOOD), "Immune" (shield, GOOD) and "(Levitate)" after the word
   when `byAbility`. Row spoken "Heatran, takes 4 times damage, weak".
3. **Threats that use Ground** card with `SampleTag`: per threat: sprite, "Garchomp · Earthquake", "From the Sun sample
   team", then per weak member a line: name + `KoVerdictBadge(compact)` + "84-100%". Under 320dp the badge wraps under
   the name. None: "No sample threat carries a Ground move."
4. **How to fix** card, sub-sections each with its own small title and up to 3 rows:
   - "Pokémon that resist it": `Suggestion` rows (sprite, name, `NotOwnedTag` when not owned, gain "+6", 2
     `ReasonLine`s, "Add" or "Swap in" button applying `Fix.AddPokemon` through `TeamEditBus`).
   - "Berries": "Shuca Berry on Heatran: halves one Ground hit" + "Give" (applies via bus).
   - "Moves and abilities": AddMove / SetAbility rows with "Use".
   - "Swaps": "Swap Heatran for Rotom-Wash: +6 points" + reasons + "Swap".
   Applying shows a snackbar "Gave Shuca Berry to Heatran" and re-runs the analysis.
5. Button "Browse all Pokémon that resist Ground" -> `MATCH_FINDER(types = teamWeakTypes with the open type first,
   mode = resist, team = id)`.

### 7.3 Matchup finder (C13)
Title "Find by matchup". Controls: `SegmentedControl` "Resists" | "Immune" | "Weak to"; a "Your team's problems" chip
row (only when `team` is given: the team's weak types, pre-selected) and the full 18-type chip row; `PixelSwitch`
"Count abilities" (on). A species matches when it takes the mode's multiplier from every selected type (Resists: 0.5 or
less, immune included; Immune: 0; Weak to: 2 or more). "Count abilities" uses the best ability for the mode among the
species' abilities (`abilityTypeModifier`), and the row says which: "Immune with Levitate". Sort `SegmentedControl`:
"Owned first" (default) | "No." | "BST". Rows: `PokemonListRow(owned)` + one line of the matching multipliers
("Ground ×0, Ice ×½"). Empty: "No Pokémon fits all of these. Remove a type." Pure logic in `MatchFinderLogic.kt`.

Edge cases: team deleted -> `EmptyState(Error, "Team not found", "It may have been deleted.")`; type not in `ALL_TYPES`
-> the same state with "Unknown type"; no filled slot -> "Add Pokémon to your team first."; reached from an "Even" row
(net 0) -> the open type is the only chip besides the weak ones; no threats file -> the threats card says "No sample
teams to check." and the rest works.

### 7.4 SP3 tests
Exposure words incl. Levitate and Thick Fat; chips only weak types plus the open one; matchup finder modes, abilities
toggle and owned-first sort; route argument parsing (comma list, unknown types dropped); damage preview row text uses
`koByUse` (Sitrus considered).

---

## 8. SP4: Team brain in the editor and Best 6 (B5-B9)

One `EditorBrainViewModel` per team (`viewModel(key = "brain-$teamId")` from the editor's back-stack entry, shared by
H6-H9). Input: `setSlots(slots)` from a `LaunchedEffect(state.team.slots)`. Pipeline:
`combine(brainHub.brains(data), slots.debounce(250))` -> `mapLatest { withContext(Default) { ... } }` producing
`score`, `checklist`, and on demand `buildFor`, `itemsFor`, `fillGaps`. A loading state shows `SkeletonBlock` rows.

### 8.1 Grade card (H6, B9)
First card on Overview (after c-teams' note card). Header: `PixelText("Team grade")` + `SampleTag` only when the
Meta threats part is non-zero ("Meta threats use sample teams").
- A 56dp stepped square in the grade's colour (S/A success container, B/C warning container, D error container) with
  the letter in `number22`; beside it "Grade B · 68 of 100" and the strongest and weakest part as two `ReasonLine`s.
  Spoken "Grade B, 68 of 100". Fewer than 6: the square shows "4/6" and the text "Add 2 more Pokémon for a grade ·
  52 so far".
- **Checklist**: one row per `CheckItem`: status icon + word (`check` "Done" GOOD, `minus` "Partly" WARN, `warn`
  "Missing" BAD via `StatusTag`), the kind label and text (wraps), and a "Fix" button (40dp compact, 48dp target) when
  fixes exist. "Fix" opens a `PixelBottomSheet` "Fix: No speed control" listing the fixes, each with its reason and an
  action button: "Add move" / "Set ability" / "Give item" / "Add" / "Swap in" (apply through `TeamEditorActions`:
  `onMove`, `onAbility`, `onItem`, `onApplySlot`) or "Open" (weakness route / counters route). After apply: snackbar
  "Added Fake Out to Incineroar" and the sheet closes.
- "Score details" (collapsed, `chevronDown`): per part a row "Type balance 12 of 18" with a `BlockBar` and its reasons
  as `ReasonLine`s.

### 8.2 Fill the gaps (H8, B6)
On an empty slot, under "Choose Pokémon": "Suggest a Pokémon" (sparkle glyph). Opens a full-height sheet "Suggested for
slot 3": section "From My Pokémon" (owned suggestions) and section "Best overall" (not owned, each with `NotOwnedTag`).
Row: sprite, name, build label when owned ("Scarf set"), "+7.5" gain, up to 3 `ReasonLine`s, button "Add". Adding uses
`onApplySlot(index, candidate.slot)` (full build). Nothing owned: the first section is a note "Mark the Pokémon you
have to see them first." with "Open My Pokémon". When the team is full the editor's Overview checklist fixes cover swaps.

### 8.3 Slot tips (H7, B8)
Card "Tips for this slot" below Stat Points, collapsed by default to one line "3 tips for Garchomp's job on this team"
(`chevronDown`). Expanded:
- **Moves**: each `changes` entry: move name + type chip, "replaces Dragon Claw" when `replaceIndex` holds a move,
  `ReasonLine`s, button "Use". A "Use all 4" button when 2 or more changes.
- **Ability**: when it differs: "Intimidate", reason, "Use".
- **Nature**: when it differs: "Jolly (+Spe −SpA)", reason, "Use".
- **Stat Points**: when they differ: the spread "HP 2 · Atk 32 · Spe 32", reasons (e.g. "Speed 20 SP: 156 Speed,
  outspeeds Garchomp (155)"), "Use this spread" (applies through `onApplySlot` with the new `sp`).
- All match: GOOD line "This build already fits its job."

### 8.4 Item picker (H9, B7)
`SuggestedItems` at the top of `ItemSheet` before the search results' sections: title "Suggested for this team", up to
3 rows: item icon, name, first reason (second reason under it when present), whole row picks the item. When
`betterButTaken`: one INFO line "Choice Scarf would fit better, but Garchomp holds it (Item Clause)." Hidden while the
sheet's search text is not empty. Mega Stones are suggested only for their own species.

### 8.5 Best 6 (H10, B5)
Teams header "Best 6" (sparkle glyph) -> `BEST_SIX`. Screen:
- Intro: "Builds the strongest team from the Pokémon you have, and says why." Switch "Only my Pokémon" (on; off lets
  all Pokémon in). Fewer than 6 owned: note "You have 4 Pokémon. The rest are filled from all Pokémon and marked Not
  owned." with "Open My Pokémon".
- Button "Build my team". Running: `PixelProgressBar` with `onProgress` ("Checking 312 builds…"; reduced motion: the
  static bar with the number only), "Cancel".
- Result: grade square and total as 8.1; six member cards (sprite, name, `NotOwnedTag` when not owned, build summary
  line "Life Orb · Adamant · Earthquake, Rock Slide, Protect, Dragon Claw", 2-3 reasons); "Timed out: best found in
  1.5 s" INFO when `timedOut`. Buttons: "Save as new team" (TeamsStore add, name "Best 6", then opens it), "Try again
  without…" (multi-select sheet of the six -> `exclude`), "Keep one and rebuild" (pick members -> `mustInclude`).
- Empty collection: `EmptyState(Searching, "No Pokémon yet", "Mark the Pokémon you have first.")` + "Open My Pokémon";
  the switch off still allows a build from all Pokémon.

### 8.6 Errors and edge cases
Any exception from a brain call other than cancellation is caught in the ViewModel: the card shows one line "Suggestions
are unavailable right now." and the editor keeps working. Data update while the editor is open: the brain is rebuilt from
the new data (`BrainHub` keys on data). A fix whose target changed meanwhile (slot emptied, move no longer learnable) is
dropped with the snackbar "That fix no longer fits the team." Owned builds with illegal pieces are cleaned (5.2) and the
reason shows under the suggestion.

### 8.7 SP4 tests
VM: debounce (one run for a burst of edits), `mapLatest` cancels the stale run, apply fix calls the right action;
checklist row model (status word + icon); suggested-items model hides taken items and fills `betterButTaken` text;
Best 6 VM states (idle, running with progress, done, cancelled), save-as-team writes a valid team (`validateTeam` no
clause warnings). Stub brain is used in these tests so they stay fast and fixed.

---

## 9. SP5: Battle planning (D14-D15)

### 9.1 Entry
Overview card "Battle plan" (SP0, gated by `BATTLE_READY`): text "Pick your 4 against a team, or test against sample
meta teams." Buttons "Plan vs a team" -> `PLANNER(team)` and "Check vs meta" -> `META_CHECK(team)`.

### 9.2 Bring-4 planner (D14)
- "Your team": `TeamPickerRow` (preselected from the route; every saved team).
- "Their team": six 56dp `SpriteSlot` tiles (empty: plus glyph, spoken "Their slot 2, empty, choose"); tap opens
  `SpeciesPickerSheet` (calc roster without Megas). Long-press or a "Clear" button empties. Chip row "Load a sample team"
  (each meta team name + "Sample"). The opponent's builds are not editable: a line says "Their builds: sample sets when
  known, otherwise a typical build."
- Runs when 1+ opponent is set and the team has 4+ Pokémon (else "Add at least 4 Pokémon to your team.").
- Result card "Bring these 4": four member rows with sprite, name, 1-2 reasons; "Lead with": two names + reasons;
  "In the back": two names. "Leave at home": two names with the reason they sit out. "Against each of theirs": one row
  per opponent: their sprite + name + `StatusTag` ("Beaten by Rotom-Wash" GOOD, "Speed tie with Garchomp" WARN,
  "No answer" BAD). "Other options" (collapsed): the two alternatives with their bring line and value.
- Singles shows "Bring these 3" and "Lead with" one.

### 9.3 Meta check (D15)
Title row with `SampleTag`; intro "How your team does against sample teams. These are examples, not real usage."
One card per meta team: name + "Sample", verdict `StatusTag` ("Good" check GOOD, "Even" minus WARN, "Bad" warn BAD),
six 32dp sprites, 2 `ReasonLine`s, button "Plan this battle" -> `PLANNER(team, meta = index)`. Sorted Bad, Even, Good.
Header summary: "2 good, 3 even, 1 bad".

Edge cases: the opponent picker hides species that share a `num` with one already chosen (their team follows Species
Clause too); a team with fewer than 4 (Singles 3) Pokémon shows the message instead of a plan; team deleted -> "Team not
found"; meta index out of range -> no preset loaded; no sample file -> the meta check shows "No sample teams to check."

### 9.4 SP5 tests
Planner VM: opponent edits, sample load, minimum team size message, recompute on format change; verdict sorting and
summary text; route args (`meta` index out of range ignored).

---

## 10. SP6: Team versions (E16)

### 10.1 Storage (`core/data/TeamHistoryStore.kt`)
DataStore `team_history`, one key per team `h_<teamId>`: JSON array of `TeamVersion`, oldest first, each decoded on its
own (bad entries dropped on the next write, never crash). Keep the newest 40 unnamed versions plus every named one
(at most 20 named; naming a 21st asks to unname one). Orphans: on first collection after start, keys whose team id is
not in `TeamsStore.teams` (and the store read without error) are removed.

### 10.2 Recording
- `onEdited(team)`: per team, debounce 4 s on the app scope; then append when the team differs from the newest version
  (`kind = "edit"`). A process death inside the 4 s loses only that version (the team itself was saved by TeamSaver).
- The editor's first `Ready` state records an `"opened"` version when the history is empty, so the very first edit can
  be restored.
- Restore: append the current team as `"before-restore"` (when it differs), then send the chosen version's team (id
  forced to this team's id, current `folder` kept) through `TeamEditBus.apply`, which records a `"restore"` version
  through the normal path.

### 10.3 Undo and redo (in memory)
`TeamUndo` (stub in SP0, body in SP6): `record(before, after, key)`, `undo(): Team?`, `redo(): Team?`,
`canUndo`/`canRedo` StateFlows. 50 steps. Coalescing key from the edit: SP changes on the same slot and stat, renames,
and note edits within 1000 ms make one step. A new edit clears redo. Undo/redo go through `edit()` without recording
another undo step. The stack lives in the editor VM: it ends when the editor closes (history covers the rest).
`EditorHistoryBar` in the editor header row: "Undo" and "Redo" icon buttons (`HistoryIcons.undo`/`redo`, 48dp,
contentDescription "Undo" / "Redo", disabled at 38% alpha with "unavailable" in the description) and a "History" button
(clock glyph + word).

### 10.4 History screen (`TEAM_HISTORY`)
Newest first. Row: time ("Today 14:32", "Yesterday 09:10", "12 Dec, 14:32"; 12/24 h per device), label or kind word
("Edited", "Opened", "Before restore", "Restored"), and the change summary against the previous version
("Garchomp: item Life Orb → Choice Scarf", "+ 2 more changes"). Row actions (overflow-free, buttons wrap): "Restore",
"Compare", "Name" (text field dialog, 30 characters). "Compare" enters select mode: banner "Pick a version to compare
with, or compare with now", rows become selectable, plus a "Now" row at the top; choosing opens `TEAM_DIFF`.
Restore: snackbar "Restored the version from Today 14:32." The editor's Undo can take it back.
Empty: "No versions yet. Changes are saved here a few seconds after you stop editing."

### 10.5 Version diff (`TEAM_DIFF`)
`diffTeams(a, b, data): TeamDiff` (pure): name, note, folder changes; per slot: species added / removed / changed, and
for a kept species: item, ability, nature, SP per stat, moves added and removed. Layout: header "Version from Today
14:32 → Now"; when the brain is available (`BrainHub`): "Score 61 → 68" with the grade letters and the top 3 lines of
`diffReasons`; then one card per changed slot (sprite, name, change rows with `StatusTag` words "Added", "Removed",
"Changed" and "Life Orb → Choice Scarf" text; arrows are text "→", read as "to"); unchanged slots collapse into
"4 Pokémon unchanged".

Edge cases: team deleted while History is open -> "Team not found"; a version whose team no longer decodes is skipped in
the list; restoring a version with a species missing from today's data restores it as is and the editor's existing
warnings ("not in the game data") explain it; comparing a version with itself shows "No changes".

### 10.6 SP6 tests
Store: append/cap/named kept/bad entry/orphan prune; recorder debounce with a test scheduler (3 edits in 4 s = 1
version, identical team not appended); restore sequence (before-restore + restore); undo coalescing, redo cleared, 50
cap; `diffTeams` for each field; time labels with a fixed clock and zone.

---

## 11. Shared UI rules for this programme

- `ReasonLine(reason)`: one row, icon by tone (`check` GOOD in success colour, `warn` WARN/BAD in warning/error colour,
  `info` INFO in onSurfaceVariant) + body text 14sp that wraps by words; the icon is decorative because the text says
  it. `ReasonList(reasons, max)` stacks them with `Spacing.xs`.
- `NotOwnedTag()` = `StatusTag("Not owned", PixelIcons.info, NEUTRAL)`. `SampleTag()` = `StatusTag("Sample", PixelIcons.info, NEUTRAL)` (same as the report).
- Cards are `PixelCard`/`SectionCard`; sheets `PixelBottomSheet`; buttons `PixelButton` with `shorter` labels for 320dp;
  chips `PixelFilterChip`; lists lazy; no rounded corners, no blur, PixelShapes only.
- Every screen pads with `screenPadding()`, respects `WindowInsets.safeDrawing` via the shell, and caps content at
  `MaxContentWidth`; Expanded width uses two columns for card lists (Best 6 members, meta check cards).
- Numbers that change (gain, score) use `table14`/`number22`; no text is truncated; long names use `breakAfterHyphen`.
- Motion: only the existing press and dissolve motions; progress bars have the reduced-motion static form.
- Every status is icon + word; every icon-only button has a contentDescription; touch targets 48dp.
- Copy is plain and short. Words used everywhere: "My Pokémon", "Not owned", "Sample", "Suggested for this team",
  "Tips for this slot", "Team grade", "Fix", "Best 6", "Battle plan", "History".

---

## 12. Build order, merge order and releases

1. **Before**: Release C branches (c-search, c-compare, c-teams, c-share, c-items) merge to main and ship as 0.10.0.
2. **Wave 0 (one agent)**: SP0 on `tb0-scaffold` from main. Done when the app builds, all tests pass, every flag is
   false (the app looks like 0.10.0 except that the report's Meta threats card lists more sample threats), and
   `BrainApi.kt` matches Section 4.2. Merge to main.
3. **Wave 1 (six agents in parallel, six worktrees from main)**: SP1, SP2, SP3, SP4, SP5, SP6. UI agents build against
   `StubTeamBrain`. Nobody edits a file another SP owns (Section 3.5). An agent that needs an API change writes it in
   its report; the controller decides; `BrainApi.kt` changes are additive only.
4. **Merge order**: SP2 (engine; flips `BrainFactory`) -> SP1 -> SP6 -> SP4 -> SP3 -> SP5. Each merge: full test run,
   then the controller's device pass on that feature's screens at 320dp / font 1.3 and on a tablet, light and dark.
5. **Releases** (each SP sets its flag true only in its own branch's last commit):
   - **0.11.0 "My Pokémon"**: SP0, SP2, SP1, SP6 (owned mark, Dex filter and badge, builds, bulk add, progress with
     strong picks, undo and history).
   - **0.12.0 "Team brain"**: SP4 (grade and checklist with fixes, fill the gaps, slot tips, item suggestions, Best 6).
   - **0.13.0 "Weakness and battle plans"**: SP3 and SP5 (drill-down, damage preview, fixes, matchup finder, bring-4
     planner, meta check).
   If SP4 is late, 0.11.0 still ships (its flag stays false). The roadmap gets a "Release H: My Pokémon and the team
   brain" section listing these three versions.

CHANGELOG lines (one per SP, plain words), e.g. SP1: "My Pokémon: mark the Pokémon you have, save their builds, add
them in bulk or straight from your teams, and see what you're missing." SP4: "Team grade with a checklist: every
missing piece has a Fix button, and suggestions for Pokémon, items, moves, nature and Stat Points say why."

---

## 13. Test strategy (summary)
- Pure logic carries the weight: engine (SP2) has the largest suite, including the property test over seeded random
  legal teams, timing tests and the "no usage" test.
- Every SP tests its own pure logic and ViewModels with `RealData.data` and `TeamFixtures`, JUnit 4, existing style;
  coroutine tests use the test dispatcher patterns already in `TeamEditorViewModelTest`.
- UI agents test against `StubTeamBrain`, so their tests do not change when the engine changes.
- After each merge the controller runs `testDebugUnitTest assembleDebug` and the device pass listed in the SP's report.

---

## 14. Risks
| Risk | Mitigation |
|---|---|
| Suggestions feel wrong to a real player | Every number is one table or formula in one file; reasons show the reasoning so bad advice is visible; fixture tests pin sensible outcomes (Ground-weak team gets a Ground answer); owner check on device |
| Slow on low-end phones | Shortlist, beam width and budget are constants; precompute is lazy and cached; hard 1.5 s budget with best-so-far |
| Sample meta teams mislead | "Sample" on every screen that uses them; threats equal-weighted; replaced when Release D brings real data (same `MetaTeam` shape) |
| Champions rules differ from the assumptions (one Mega, bring 6 pick 4, Item Clause) | Constants in `BrainApi.kt` and one penalty line; a rule change is a one-line edit |
| SP0 hooks conflict with late Release C fixes | SP0 starts only after Release C is merged; hook edits are a few lines each |
| Editor overwrite races (weakness fixes, restore) | One path: `TeamEditBus.apply` -> editor `edit()`; covered by `TeamEditBusTest` |
| DataStore growth (history) | 40 + 20 versions per team, about 2 KB each; orphans pruned |
| Curated tables drift from data | Test that every id exists; unknown ids ignored at run time |

---

## 15. Rulings
- Ruling: SP0 scaffold runs first and alone, pre-wiring every shared file with stub hooks and flags — parallel agents then never touch the same file, which is the main merge risk with six branches — cost if wrong: one extra short sequential step.
- Ruling: the engine lives in `core/domain/brain` and imports existing functions from `feature.teams`, `feature.calc` and `feature.speed` instead of moving them — moving them would collide with Release C edits and gains nothing for a single-module app — cost if wrong: a later mechanical move of a dozen functions.
- Ruling: curated id tables, each id checked against champions.json by a test, are the source for move/ability/item effects — the data has no flags or effects, and descriptions are prose — cost if wrong: a new data move with a role is ignored until added to a table.
- Ruling: spread comes from `target` and priority from `priority`; Fake Out, Tailwind, Trick Room and Protect by id — these fields and ids exist in the data — cost if wrong: none expected.
- Ruling: bring 6 pick 4 lead 2 (Doubles) and pick 3 lead 1 (Singles) are constants in `BrainApi.kt` — the data has no format fields — cost if wrong: one-line change.
- Ruling: only one Mega Evolution per battle; extra Mega Stone holders get -4 each — Champions follows the one-Mega rule — cost if wrong: Best 6 avoids teams with two Mega users that would be legal and fine.
- Ruling: ownership is keyed by `ownedKey` (Megas and battle-only formes map to the base; regional and Rotom forms stay distinct) — you own a Pokémon, its Mega comes from a stone; forms are different Pokémon in a team — cost if wrong: users mark forms twice or not at all.
- Ruling: the collection has its own DataStore ("collection"), not a Preferences key — Preferences.kt is a hot shared file and entries need per-entry decoding like teams — cost if wrong: none.
- Ruling: an owned build is a full `TeamSlot` plus id and label — the slot type already round-trips, validates and applies to teams — cost if wrong: none.
- Ruling: suggestions use a species' owned builds when it has any, else a proposed build — the user's real Pokémon come first, and species without builds still get a fair build — cost if wrong: a weak saved build hides a better proposed one (the slot tips still show the better build).
- Ruling: threats come from sample meta teams, equal weight, top 12 for scoring and all for the drill-down; usage numbers never enter any score — the owner asked for needs-based advice, and opponents' sets are not usage rates — cost if wrong: threat list feels arbitrary until real data.
- Ruling: six sample meta teams (Sun, Rain, Trick Room, Tailwind, Sand, Snow) with full builds in `meta_sample.json`, validated by `validateTeam` in a test — gives threats, the matchup check and planner presets from one file — cost if wrong: a bad set misleads; it is labelled Sample.
- Ruling: `SampleRepository.threatIds()` switches to Garchomp first, then meta-team species by count — the report's Meta threats card gets more than one threat — cost if wrong: the card changes for existing users (still labelled Sample).
- Ruling: team score is 100 points over 11 parts with the weights in Section 5.4, plus a Mega penalty; Singles has its own weights — fixed weights are explainable and testable — cost if wrong: retuning one table.
- Ruling: duels use mean damage to count uses, the exact KO program only for displayed verdicts — tens of thousands of duels must run in well under a second — cost if wrong: rare off-by-one hit counts in scoring, never in what the user reads as a verdict.
- Ruling: duels ignore Trick Room and Tailwind; priority beats Speed — keeps duels one-on-one and cheap; Trick Room is valued in the speed-control part — cost if wrong: Trick Room teams' threat answers are understated.
- Ruling: Best 6 uses a shortlist (80) + beam search (width 12) + one-swap local search under a 1500 ms budget on Dispatchers.Default — fits ~300 owned species well inside the budget and is deterministic — cost if wrong: rare misses of a slightly better team.
- Ruling: items are assigned after the team is chosen (owned-build items first, then greedy) — Item Clause only bites at the end and greedy is explainable — cost if wrong: a slightly worse item spread than an optimal assignment.
- Ruling: items in `notInChampionsItems`, absent items and unlisted items are never suggested — only items we can explain and that exist in Champions — cost if wrong: a niche good item never shows in suggestions (still pickable).
- Ruling: Tailwind is not counted in speed targets for nature and SP — simpler, and the reason line says so — cost if wrong: some Tailwind teams get more Speed SP than needed.
- Ruling: grade letters S/A/B/C/D at 85/75/65/50, shown only for full teams — a partial team's grade would mislead — cost if wrong: thresholds retuned in one enum.
- Ruling: the weakness drill-down is a full-screen route, not a sheet — it holds four cards and must work at 320dp with font 1.3 — cost if wrong: one more back press.
- Ruling: off-editor changes go through `TeamEditBus` (TeamSaver save + editor apply) — the editor keeps an in-memory copy that would otherwise overwrite them — cost if wrong: none; the bus is tiny.
- Ruling: the whole-Dex type filter is its own "Find by matchup" screen with a Dex chip entry — the Dex filter code was just reworked by c-search, and a separate screen avoids clashing with it — cost if wrong: two places to filter by type.
- Ruling: the bulk-add tick list mirrors ownership and saves on "Save n changes" with confirmations for removals — one list does add and remove without surprises — cost if wrong: users expecting add-only see ticked rows.
- Ruling: "Add from my teams" also saves each non-blank, non-duplicate slot as an owned build — suggestions use builds, and those builds are the user's real sets — cost if wrong: a few unwanted builds, deletable.
- Ruling: owned Pokémon go into the teams backup file as an extra `owned` key with version kept at 1 — older apps ignore it and older backups still restore — cost if wrong: none.
- Ruling: undo is in memory (50 steps, coalesced) and history is persisted (versions after 4 s idle, 40 + 20 named per team) — per-tick persistence would flood storage; idle snapshots match how people think of versions — cost if wrong: an edit made seconds before the app is killed is not a version (the team itself is saved).
- Ruling: restore never destroys: the current team is saved as "Before restore" first, and undo can take the restore back — no confirm dialog is needed — cost if wrong: none.
- Ruling: route names `teamhistory`/`teamdiff` — c-compare owns `compare/{a}/{b}` for Pokémon — cost if wrong: none.
- Ruling: new icons go in per-feature art files (`CollectionIcons.kt`, `HistoryIcons.kt`) drawn on the HD 32-grid — keeps `PixelIcons*.kt` free of parallel edits — cost if wrong: two small art files to fold in later.
- Ruling: the Owned toggle uses the existing `plus` and `check` glyphs — clear meaning with words in the description, no new art needed — cost if wrong: a later custom icon swap.
- Ruling: Best 6 defaults to "Only my Pokémon" and fills with not-owned picks (tagged) when fewer than 6 are owned — the owner asked for a team from owned Pokémon, and a 4-member answer helps nobody — cost if wrong: users read not-owned picks as owned (mitigated by the tag).
- Ruling: three releases 0.11.0 (My Pokémon, engine, history), 0.12.0 (team brain in the editor), 0.13.0 (weakness and battle plans), gated by per-feature flags — ships value early while everything is built in parallel — cost if wrong: features wait behind flags a little longer.
- Ruling: UI sub-projects test against `StubTeamBrain` — their tests stay stable while engine weights are tuned — cost if wrong: an integration mismatch shows only on the device pass.
