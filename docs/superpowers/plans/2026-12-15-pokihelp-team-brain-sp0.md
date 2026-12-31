# PokiHelp team brain SP0 (scaffold): implementation plan

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-team-brain-design.md` (binding). Pro tools spec
`2026-12-15-pokihelp-pro-tools-design.md` read for `Reason`, `BrainHub`, `TeamEditBus` and its PT0 edits to brain files.

Goal: contracts, stores, sample meta teams, stub brain, routes, hook stubs, entry points and VM edit paths, all wired in
the shared files, so SP1 to SP6 can each run in parallel touching only the files they own. Every feature flag is false:
the app looks like 0.10.0 except that the editor's Meta threats card lists more sample threats.

Build/test: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug` from the worktree. No emulator, no new
dependency, no push. Paths below are under `app/src/main/java/app/pokihelp/` (tests under `app/src/test/java/app/pokihelp/`).

## Rulings (changes from the spec, made on today's code)
- Ruling: work happens on branch `brain`, not `tb0-scaffold` — the controller created this worktree and branch for SP0 — cost if wrong: a rename before merge.
- Ruling: `BrainHub`'s third parameter is already `metaTeams: Flow<List<MetaTeam>>` (PT0's planned shape), not `() -> List<MetaTeam>`; AppContainer passes a one-shot flow that reads the asset once — PT0 then swaps the argument for `meta.brainMetaTeams(samples)` without touching `BrainHub` or its test — cost if wrong: none; a one-shot flow behaves like the lambda.
- Ruling: "Shared per data version (latest only)" is done by caching the last built brain by its context (data identity, owned entries, format, meta teams) inside `BrainHub`, not with `shareIn` — the spec's constructor has no scope; screens collecting the same inputs get the same brain and its lazy caches — cost if wrong: a second collector with a different format briefly evicts the cache.
- Ruling: the "My Pokémon" and "Best 6" header buttons join the existing Teams action row (New team, Paste team, Scan QR, More), before More — release C rebuilt the header as one wrapping row — cost if wrong: two more buttons in the row once the flags flip (it wraps).
- Ruling: `EditorHistoryBar` goes on its own line under the name + Share row, not inside it — release C's single row already switches Share to icon-only at narrow widths; three more buttons would squeeze the name at 320dp and font 1.3 — cost if wrong: one extra row of chrome in the editor header when `HISTORY_READY`.
- Ruling: "Even" types become clickable rows (the same `WeakToRow` as "Weak to", with a chevron) only when `WEAKNESS_READY`; while false the chip flow stays — chips are too small for a 48dp target and the flag keeps today's look — cost if wrong: SP3 may want a different Even layout (it can ask the controller).
- Ruling: `SuggestPokemonButton` gains `onOpenCollection: () -> Unit` — spec 8.2 needs an "Open My Pokémon" button there and SP4 may not edit the editor to wire navigation — cost if wrong: one unused parameter.
- Ruling: `DexScreen` gains `onOpenCollection` and `onOpenMatchFinder` parameters (unused until SP1), wired to routes in `PokiHelpAppUi` — SP1 owns the Dex files but not the NavHost; the Dex empty state and "By matchup" chip need both — cost if wrong: none.
- Ruling: `TeamsViewModel` gains `collection: CollectionStore? = null` (passed by `TeamsScreen`), and SP1 may edit `TeamsViewModel.kt`'s backup and restore functions — release C put backup encode/restore in that VM, so spec 6.1's `owned` backup key cannot be done from SP1's listed files — cost if wrong: SP1 and a later fix both touching one VM.
- Ruling: `ItemSheet(suggested = …)` is rendered as the first lazy row of the sheet and only while the search text is empty — spec 8.4 hides suggestions while searching, and only the sheet knows the query — cost if wrong: none.
- Ruling: the editor's Meta threats description changes "Top Pokémon by usage" to "Top Pokémon from the sample teams" — the threats now come from sample meta teams, not usage, and the old line would be untrue — cost if wrong: one string; PT0 rewrites the line when real usage arrives.
- Ruling: `metaThreats(teams)` (distinct species, first build wins, count desc then first appearance) lives in `MetaSample.kt` and is shared by `SampleRepository.threatIds()` and SP2 — one ordering rule in one tested place — cost if wrong: none.
- Ruling: hook call sites in shared files check the flag (`if (COLLECTION_READY) …`), and the stub composables render nothing (screens render `ComingSoonScreen`) — owners flip one `const` in their own file and never touch the call site — cost if wrong: none.
- Ruling: `TeamEditorViewModel` takes `history: TeamHistoryRecorder = NoTeamHistory` and `edits: Flow<Team> = emptyFlow()` (the bus's flow) as constructor parameters and owns a `TeamUndo()` — keeps the VM testable without Android — cost if wrong: none.

- Ruling: SP0 adds `diffReasons(before, after, limit = 3)` (spec 5.5) as a pure function in `core/domain/brain/ReasonDiff.kt` — SP6's version diff and SP4 need it, but it is not on `TeamBrain` and SP2 owns the engine files — cost if wrong: SP2 uses this one instead of writing its own.
- Ruling: SP0's tests do not assert that `BrainFactory` returns `StubTeamBrain` — SP2's one-line factory flip must not break SP0's tests; SP2 adds its own factory test — cost if wrong: none.
- Ruling: no unit test that the flags are false — each owner flips its own flag, and a shared test would make every SP edit it — cost if wrong: an accidental flip is caught on the device pass.

## Contradictions found in the spec (resolved as noted)
- 10.5 (SP6 diff) uses `diffReasons` from 5.5 (an engine part owned by SP2) while `TeamBrain` has no such function; SP0 provides it (Ruling above).
- 4.2 vs 5.9: the stub's `fillGaps` returns candidates even for a full team, while the engine returns empty lists for a full team. Kept the spec's stub rule (UI agents need rows to lay out); `Fix.AddPokemon.replaceSlot` is 5 when the team is full.
- 3.2 says `BrainHub(…, { samples.metaTeams() })` (a lambda) while the pro tools spec PT0 changes it to a Flow; SP0 takes the Flow now (Ruling above).
- 3.1 lists hook flags as `const val` "in the stub file of the first hook of each row group", but H14's group starts with `HistoryBar.kt` while the editor VM needs `TeamUndo.kt` from the same group; both live in `feature/teams/history/`, flag in `HistoryBar.kt` as written.
- 3.3 H13 gives `PlannerScreen(data, teamId: String?, metaIndex: Int?)` while 9.2 says "Your team: `TeamPickerRow` (preselected from the route)": consistent; the route's `team` may be absent (null).
- 6.3 says the badge is "SP0 in PokemonListRow" and 3.5 gives SP1 the Dex badge: SP0 draws the badge in `PokemonListRow(owned = …)`; SP1 passes `owned` from the Dex.

## Task list (TDD: write the test, see it fail, implement, see it pass, commit)

### Task 1: Sample meta teams
Files: `core/data/sample/MetaSample.kt`, `app/src/main/assets/sample/meta_sample.json`, `core/data/sample/SampleRepository.kt`;
tests `core/data/sample/MetaSampleTest.kt`, `SampleRepositoryTest.kt` (update `threatIds` expectation).
1. Test `MetaSampleTest`: file decodes; label "Sample", regulation "Reg M-D"; team names Sun, Rain, Trick Room, Tailwind,
   Sand, Snow; six slots each; every species in `teamRoster`; every item, ability and move id in the data and legal for
   the species; `validateTeam` returns no warnings; at most one Mega Stone per team; `metaThreats` order (incineroar,
   garchomp, whimsicott, kingambit, rotomwash, then count-1 species in first-appearance order), first build wins.
2. Write `MetaTeam`, `MetaSample` (spec 4.3, `@Serializable`), `fun metaThreats(teams: List<MetaTeam>): List<TeamSlot>`.
3. Write the JSON (TeamsStore shape: `nature` by enum name, `sp` as an object; SP presets from 4.3).
4. `SampleRepository.metaTeams()` (decode with `GameJson`) and `threatIds()` = Garchomp sample first, then
   `metaThreats(metaTeams())` species, no duplicates. Update `threatIdsAreSortedByUsage` to the new order.

### Task 2: Owned collection store
Files: `core/data/Owned.kt`; test `core/data/CollectionStoreTest.kt`.
1. Tests: `ownedKey` (garchompmega -> garchomp, aegislashblade -> aegislash, raichualola stays, rotomwash stays); round trip
   of entries with builds; a bad entry is skipped, counted in `unreadable`, and written back untouched; a non-array value
   gives `error = true` and `update` returns false without writing; an IOException read gives `error = true`.
2. Implement spec 4.1 with the TeamsStore pattern (key `owned_json`, `Json { ignoreUnknownKeys; encodeDefaults }`).

### Task 3: History contract and team edit bus
Files: `core/data/TeamHistory.kt` (spec 4.5 verbatim), `core/data/TeamEditBus.kt`; test `core/data/TeamEditBusTest.kt`.
1. Test: `apply(team)` saves through `TeamSaver` (store shows it) and emits on `edits`; with an open editor VM collecting
   the bus, `apply` changes the editor's state (and is not lost while the editor holds its own copy).
2. `TeamEditBus(saver)`: `MutableSharedFlow<Team>(replay = 0, extraBufferCapacity = 8)`; `apply` = `saver.save` + `tryEmit`.

### Task 4: Brain API, stub, factory, hub
Files: `core/domain/brain/BrainApi.kt` (spec 4.2 verbatim), `StubTeamBrain.kt`, `BrainFactory.kt`, `BrainHub.kt`;
tests `core/domain/brain/StubTeamBrainTest.kt`, `BrainHubTest.kt`.
1. `StubTeamBrainTest` (real data, sample meta teams): score parts and grade (null until six filled; Type balance =
   max - 3 per weak spot; other parts half max; parts with max 0 left out; every part has one INFO reason); checklist has
   all nine kinds, statuses from move ids (Fake Out done with Incineroar's fakeout), every MISSING item has one
   `AddPokemon` fix; `fillGaps` owned first by id, skips species on the team by `num`, gain 1.0, `ownedCount`;
   `bestSix` six distinct `num`, owned first, padded with `notOwnedCount`; `itemsFor` drops items held by other slots and
   reports `betterButTaken`; `buildFor` echoes the slot; `weakness` Rotom-Wash immune to Ground `byAbility = "Levitate"`,
   a threat use with hits, resisters all take 0.5 or less; `bringFour` picks 4/lead 2 (3/1 Singles) from filled slots;
   `metaCheck` one EVEN per meta team; `strongPicks` not owned, by BST desc; same input twice gives equal output.
2. `BrainHubTest`: a brain per (owned, format, meta teams) with the right context; the same brain object for repeated
   collection of unchanged inputs; a new brain when owned entries change; a failing format flow gives Doubles; a failing
   meta-teams flow gives an empty list; `BrainFactory.create` gives `StubTeamBrain`.
3. Implement (rules in spec 4.2 "StubTeamBrain" list). Part maximums from spec 5.4 (Doubles/Singles) inside the stub.

### Task 4b: Reason diff
File `core/domain/brain/ReasonDiff.kt`, test `ReasonDiffTest`: new gains, fixed losses as GOOD "Fixes: …", new losses,
biggest |points| first, limit kept; identical scores give nothing.

### Task 5: Shared brain UI bits
File: `feature/teams/brainui/BrainUi.kt`: `ReasonLine(reason)`, `ReasonList(reasons, max)`, `NotOwnedTag()`, `SampleTag()`
(spec 11). Pure layout with previews; no logic to unit-test (the project has no Compose UI test runner on the JVM).

### Task 6: Hook stubs and flags
New files (each stub renders nothing; screens render `ComingSoonScreen`):
- `feature/collection/CollectionScreen.kt` (`const val COLLECTION_READY = false`), `BulkAddScreen.kt`,
  `OwnedBuildScreen.kt`, `OwnedToggle.kt`, `OwnedBuildActions.kt`.
- `feature/teams/brainui/EditorBrainOverview.kt` (`EDITOR_BRAIN_READY = false`), `SlotTipsCard.kt`, `SuggestPokemon.kt`,
  `SuggestedItems.kt`, `BestSixScreen.kt`.
- `feature/teams/weakness/WeaknessScreen.kt` (`WEAKNESS_READY = false`), `MatchFinderScreen.kt`.
- `feature/battle/PlannerScreen.kt` (`BATTLE_READY = false`), `MetaCheckScreen.kt`.
- `feature/teams/history/HistoryBar.kt` (`HISTORY_READY = false`), `TeamUndo.kt` (stub keeps nothing, both flows false),
  `HistoryScreen.kt` (`HistoryScreen`, `TeamDiffScreen`).
No flag test: each owner flips its flag in its last commit, and a shared test would make every SP edit it.

### Task 7: Routes
`ui/PokiHelpAppUi.kt`: constants and builders (spec 3.4), `Routes.typesArg(s)` (comma list to types, blanks dropped),
one `composable` per route calling its hook screen with nav callbacks guarded by `isAtLeast(RESUMED)`, sub-top-bar
titles and voxel icons. Test `ui/RoutesTest.kt` additions: every builder's output and `typesArg`.

### Task 8: Editor VM edit paths
`feature/teams/TeamEditorViewModel.kt`: `TeamEditorActions` gains `onApplySlot`, `onReplaceTeam`, `onUndo`, `onRedo`;
constructor gains `history`, `edits`; `edit(key, record = true, change)` calls `undo.record(now, next, key)` and
`history.onEdited(saved)`; `onOpened` on the first Ready state; bus edits for this team run through `edit`;
`canUndo`/`canRedo` from `TeamUndo`. Tests in `TeamEditorViewModelTest`: `onApplySlot` replaces the slot whole and
rejects a non-roster species; `onReplaceTeam` keeps this team's id; recorder gets `onOpened` once and `onEdited` per
change; bus edits for another team are ignored; undo/redo are no-ops with the stub.

### Task 9: Shared UI call sites (all gated, look unchanged)
- `core/designsystem/components/PokemonListRow.kt`: `owned: Boolean = false` badge (20dp gold square, ink outline,
  stepped corners, 14dp ink check, overlapping the sprite's bottom-right by 4dp) and ", owned" in the spoken text.
- `feature/teams/TeamSheets.kt`: `SpeciesSheet(…, owned: Set<String> = emptySet())`;
  `ItemSheet(…, suggested: @Composable ColumnScope.() -> Unit = {})`.
- `feature/teams/TeamEditorScreen.kt`: `TeamEditorContent(data: GameData? = null, …)`; H5 after "Open in calc", H7 after
  the Stat Points card, H8 in the empty-slot action, H9 via `ItemSheet.suggested`, H6 after the note card, H14 under the
  header row, weakness rows clickable (H11), "Battle plan" card (H13), owned ids to `SpeciesSheet`; new nav callbacks
  `onOpenWeakness`, `onOpenPlanner`, `onOpenMetaCheck`, `onOpenHistory`, `onOpenCollection`.
- `feature/teams/TeamsScreen.kt`: "My Pokémon" and "Best 6" header buttons; `TeamsViewModel` gets the collection store.
- `feature/dex/DetailScreen.kt`: `OwnedToggleButton(species, tint, onMessage)` before the star.
- `feature/dex/DexScreen.kt`: `onOpenCollection`, `onOpenMatchFinder` parameters.
- `AppContainer.kt`: `collection`, `teamHistory`, `teamEdits`, `brainHub` (spec 3.2 line, with the Flow ruling).

### Task 10: Verify and hand off
Full `testDebugUnitTest assembleDebug`; CHANGELOG `## Unreleased` line for the only visible change (more sample threats
in the editor's Meta threats card); ownership table for SP1-SP6 in the controller's scratchpad report.

## Commits
1. Sample meta teams and threat order. 2. Owned collection store, history contract, team edit bus. 3. Brain API, stub
brain, factory and hub. 4. Hook stubs, flags and brain UI bits. 5. Routes and shared call sites (editor, teams, detail,
dex, list row, sheets, container). 6. Plan, changelog.
