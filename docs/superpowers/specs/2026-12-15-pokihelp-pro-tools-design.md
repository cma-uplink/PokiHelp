# PokiHelp: Pro tools (design)

Date: 2026-12-15. Programme after the team brain (0.11.0 to 0.13.0). The owner picked all 16 features: in battle 1-4,
prep 5-8, meta 9-12, ranked 13-16.

Goal (the owner's words): make the app "100x better", good enough for professionals at tournaments and for reaching
Champions rank. Every number on screen says where it comes from, every guess says how sure it is, and every tool that
cannot be exact says so in plain words.

Binding rules for every builder: the Release C rules file (house design system, PixelShapes, no rounded corners or blur,
no Hilt/Room, no new libraries, icon + word for every status, 48dp targets, body text 14sp or more, 320dp wide at font
scale 1.3 up to tablets, safe-area insets, reduced-motion versions, "Sample" label on sample data, CHANGELOG line under
`## Unreleased`, unit tests for new logic, no emulator, never push). Everything in the team-brain spec
(`2026-12-15-pokihelp-team-brain-design.md`) is in place before this programme starts; this spec builds on its engine
(`core/domain/brain`), its contracts (`Reason`, `Tone`, `TeamBrain`, `BrainHub`, `MetaTeam`, `TeamEditBus`,
`TeamHistoryStore`), its scaffold-then-parallel method and its file-ownership rules.

---

## 1. What exists and what is missing

### 1.1 Code to reuse (do not copy or move)
| Need | Existing function or type |
|---|---|
| Damage, 16 rolls, multi-hit | `calcDamage`, `calcMoveDamage`, `MoveDamage`, `Field` (has `crit`, `spreadHitsMultiple`), `SPREAD_TARGETS`, `MULTI_HIT`, `hitPowers` (core/domain/damage) |
| KO chance (exact DP over HP, Sitrus) | `koByUse`, `koResultOf`, `koChanceHits`, `verdict`, `badgeText`, `verdictKind`, `SURE_KO` (KoChance.kt) |
| Calc sides | `Side`, `CalcInputs`, `damageOf`, `koOf`, `verdictOf`, `shortVerdict`, `CALC_ITEMS`, `moveOptions`, `defaultMoveId`, `withSp`, `calcRoster` (CalcLogic.kt) |
| Reverse calc | `koWithin`, `bulkToSurvive`, `powerToKo`, `boostingNature`, `firstTrue` (ReverseCalc.kt; `firstTrue` is private today, PT3 makes it `internal`) |
| Saved and last calc | `SavedCalc`, `LastCalc` JSON in `Preferences.lastCalc` |
| Stats | `statsAt50`, `Nature`, `Stat` (core/domain/Stats.kt) |
| Speed | `effectiveSpeed`, `SpeedMods`, `orderOf`, `Order`, `statValue` (SpeedLogic.kt) |
| Teams | `Team`, `TeamSlot`, `TeamsStore.update`, `TeamSaver`, `battleSpecies`, `slotStats`, `slotToCalcSide`, `legalSp`, `teamRoster`, `validateTeam`, `parseShowdownTeam`, `formatShowdownTeam`, `bestHit`, `matchupOf`, `threatSide`, `findCounters` |
| Networking | `Fetcher`, `OkHttpFetcher`, `DataRepository` update pattern (bundled asset, downloaded file, 6 h check interval, atomic replace), `fetchPaste` (no redirects, size cap, cancellable) |
| Quiz | `QuizQuestion`, `dailyQuiz`, `QuizCard` (Home) |
| UI | `PixelCard`/`SectionCard`, `PixelTabRow`, `SegmentedControl`, `PixelFilterChip`, `PixelBottomSheet`, `PixelButton`, `PixelSwitch`, `PixelSearchBar`, `PokemonListRow`, `TeamPickerRow`, `SpeciesPickerSheet`, `ItemSheet`, `NatureSheet`, `MoveSheet`, `SpSlider`, `UsageBar`, `BlockBar`, `TrendChart`, `KoVerdictBadge(compact)`, `StatusTag`, `EmptyState`, `SkeletonBlock`, `PixelProgressBar`, `Dense`, `Spacing`, `screenPadding()`, `MaxContentWidth`, `breakAfterHyphen`; brain: `ReasonLine`, `ReasonList`, `SampleTag`, `NotOwnedTag` |
| Brain | `TeamBrain.bringFour`, `weakness`, `fillGaps`, `checklist`; `BrainHub.brains(data)`; `TeamHistoryStore` versions |

### 1.2 What the calc models, and what it does not
`calcDamage` models stages, Choice Band/Specs, Life Orb, Expert Belt, screens, Friend Guard, Helping Hand, weather and
terrain power, spread (x0.75), crit (x1.5, ignores bad stages and screens), burn, STAB, type chart, Sitrus via `koByUse`,
Intimidate via `Side.intimidate`. It does not model most abilities (Adaptability, Tough Claws, Levitate, Multiscale...),
other items, or power-0 moves (Low Kick...). Every pro tool inherits these limits and says so where it matters:
"Abilities that change damage are not counted."

### 1.3 Data gaps this programme fills
- Usage: `assets/sample/pokemon_sample.json` holds one sample Pokémon (Garchomp); the Meta tab is `ComingSoonScreen`;
  the Pokémon page's Usage tab shows the sample. The brain's threats come from six sample meta teams.
- No match history, no battle state, no replay reader, no export, no dense layout.

---

## 2. External sources (verified 2026-12-14)

### 2.1 Smogon monthly usage stats (Pokémon Showdown ladder)
- Index: `https://www.smogon.com/stats/` (newest folder `2026-11/`, posted 2026-12-01 16:32 GMT).
- Robots: `https://www.smogon.com/robots.txt` holds only `User-agent: Amazonbot / Allow: /`. Nothing is disallowed. No
  terms or licence for the stats were found: we attribute "Smogon / Pokémon Showdown usage stats" with a link.
- Champions format ids per month (checked 2026-04 to 2026-11): doubles `gen9championsvgc2026reg<x>` (`regma`, `regmb`,
  `regmc`), best-of-3 `gen9championsvgc2026reg<x>bo3`, singles `gen9championsbssreg<x>`. Reg M-D's id is
  `gen9championsvgc2026regmd` (seen in today's Showdown replays); its first stats folder is expected as `2026-12/`
  around 2027-01-01. Cutoffs: 0, 1500, 1630, 1760.
- Files per format and cutoff:
  - `<month>/chaos/<format>-<cutoff>.json` (12.0 MB at 1760, 14.5 MB at 1500 for Reg M-C).
  - `<month>/<format>-<cutoff>.txt` usage table (`| Rank | Pokemon | Usage % | Raw | % | Real | % |`).
  - `<month>/leads/<format>-<cutoff>.txt` (per-Pokémon lead share; VGC included).
- Chaos JSON shape (verified on `2026-11/chaos/gen9championsvgc2026regmc-1760.json` and `-1500.json`):
  `info`: `{metagame, cutoff, "cutoff deviation", "team type", "number of battles"}` (1,063,949 battles).
  `data`: object keyed by Showdown display name (`"Sneasler"`, `"Charizard-Mega-Y"`, `"Indeedee-F"`; 281 keys), each:
  - `"Raw count"` (int), `"Viability Ceiling"` (array, ignored), `"Tera Types"` (`{"nothing": w}`), `"Happiness"` (ignored).
  - `Abilities`, `Items`, `Moves`, `Teammates`: `{id or name: weight}`. Ability, item and move keys are ids; teammates are
    display names; `Items` has `"nothing"` for no item; `Moves` has `""` for an empty slot.
  - `Spreads`: `{"Adamant:2/32/0/0/0/32": weight}`: nature and Stat Points (HP/Atk/Def/SpA/SpD/Spe), already in SP.
  - `"Checks and Counters"`: `{name: {n, p, d}}` (empty at 1760; not used).
  - `usage`: weighted share of teams, 0..1 (`0.4942` = 49.42%; all entries sum to 6).
  - Shares: item, ability and spread share = weight / sum of ability weights for that Pokémon; move and teammate share
    the same way (moves sum to about 4).
  - Megas are their own entries (`Charizard-Mega-Y`, `Garchomp-Mega-Z`); their `Items` is the stone. 86 entries have
    usage >= 1% and 126 >= 0.5% (1500 cutoff).
- Name to id: Showdown `toID` (lower-case, drop non-alphanumerics): `Charizard-Mega-Y` -> `charizardmegay`, matching
  champions.json ids.

### 2.2 Limitless tournament API
- Docs: `https://docs.limitlesstcg.com/developer.html`, `https://docs.limitlesstcg.com/developer/tournaments`. Base
  `https://play.limitlesstcg.com/api`. No key needed except for `/games/{id}/decks`; keys are for public projects that need
  higher limits. Header seen: `RateLimit-Policy: "50-in-5min"`, `RateLimit: "50-in-5min"; r=49; t=300`.
- Robots: `https://play.limitlesstcg.com/robots.txt` is a 404 page (no rules). Terms
  (`https://play.limitlesstcg.com/tos`, 2021) say nothing about the API or reuse of tournament data.
- `GET /games`: VGC formats `M-A`, `M-B`, `M-C` (no `M-D` yet), plus older SV ids.
- `GET /tournaments?game=VGC&limit=<n>&page=<p>`: `[{id, game, format, name, date, players, organizerId}]`, newest
  first. Reg M-D events today appear as `format: "CUSTOM"` ("Sketch Academy Sunday Regulation M-D Tournament") or even
  `"M-C"` ("VGC Trainer School; champions M/D #2"). The format field alone is not reliable.
- `GET /tournaments/{id}/details`: adds `organizer`, `platform`, `decklists` (bool), `isPublic`, `isOnline`, `phases`
  (`[{phase, type, rounds, mode: "BO1"|"BO3"}]`).
- `GET /tournaments/{id}/standings`: `[{name, country, player, placing (null when dropped), record {wins, losses, ties},
  drop, deck, decklist}]`. VGC `decklist`: six `{id, name, item, ability, attacks[4], nature, tera}`; `id` is a hyphenated
  form id (`ninetales-alola`, `indeedee-f`, `floette-eternal`, `tatsugiri-droopy`); `item`, `ability`, `attacks` are
  display names (`"Raichunite Y"`, `"Lightning Rod"`, `"Fake Out"`); `tera` is null; no Stat Points. `toID` maps all of them.

### 2.3 Pokémon Showdown replays
- `https://replay.pokemonshowdown.com/<id>.json` -> `{id, format, formatid, players[2], log, uploadtime, views, rating,
  private, password, p1, p2, p1id, p2id}`; `Content-Type: application/json`, `Access-Control-Allow-Origin: *`.
- `https://replay.pokemonshowdown.com/<id>.log` -> the same `log` as plain text (protocol lines).
- Ids: `gen9championsvgc2026regmd-1000000001`; private replays end `-<password>pw`.
- Search (not used by the app): `https://replay.pokemonshowdown.com/search.json?format=gen9championsvgc2026regmd`
  (51 per page). Robots: 404 page (no rules).
- Log lines used (all verified in a Reg M-D replay): `|gametype|doubles`, `|tier|`, `|rule|`, `|poke|p1|Species, L50, M|`,
  `|teampreview|4`, `|teamsize|p1|4`, `|start`, `|switch|p1a: Name|Species, L50, M|100/100`, `|turn|N`,
  `|move|p2a: X|Move|p1b: Y` (+ `|[spread] p2a,p2b`, `|[miss]`, `|[still]`), `|-damage|p1a: X|22/100` (opponent HP is a
  percentage; `0 fnt`), `|-heal|...|[from] Grassy Terrain`, `|faint|`, `|-supereffective|`, `|-resisted|`, `|-immune|`,
  `|-crit|`, `|-miss|`, `|-ability|p2b: X|Intimidate|boost`, `|-item|`, `|-enditem|p2b: X|Mirror Herb`,
  `|[from] item: Mirror Herb`, `|detailschange|p2a: Floette|Floette-Mega, L50, F`, `|-mega|p2a: Floette|Floette|Floettite`,
  `|-boost|`, `|-unboost|`, `|-sidestart|p1: name|move: Tailwind`, `|-sideend|`, `|-fieldstart|move: Grassy Terrain`,
  `|-weather|`, `|cant|p1b: X|flinch`, `|-singleturn|X|Protect`, `|-activate|X|move: Protect`, `|win|name`.
- Open team sheets: when both accept, `|showteam|p1|<packed team>`; packed entry
  `Sneasler||WhiteHerb|Unburden|FakeOut,CloseCombat,DireClaw,Protect|Adamant||F|||50|` = nickname, species (empty = same
  as nickname), item, ability, moves, nature, EVs (empty: Stat Points are hidden), gender, IVs, shiny, level, extras;
  entries split by `]`. When refused, the log says "<name> rejected open team sheets."

### 2.4 Not used
- Pikalytics: no licence and no permission yet; not used (Ruling).
- Serebii and Bulbapedia: need credit; nothing in this programme needs them.
- pokemon.com and champions.pokemon.com: never fetched or scraped; links only.

### 2.5 What runs where
| Job | Where | When | Calls |
|---|---|---|---|
| Smogon chaos + txt + leads -> `usage.json` | `data-pipeline` (GitHub Actions) | 07:00 UTC on days 1-5 of each month and every Monday | 2 chaos (about 30 MB) + 2 leads + up to 12 txt per run |
| Limitless -> `tournaments.json` | `data-pipeline` (GitHub Actions) | every Monday 07:30 UTC | at most 40, 7 s apart |
| `usage.json`, `tournaments.json` | app, from `raw.githubusercontent.com` (same host and path as `champions.json`) | app start, at most every 6 h; Meta tab "Check now" | 2 small files |
| Showdown replay | app, only when the user pastes or shares a link | on demand | 1 per replay |
The app never calls Smogon or Limitless.

---

## 3. Architecture

```
data-pipeline/src/meta/            usage + tournament jobs (TypeScript)             <- PT1
core/data/meta/                    meta files, repository, usage sets, brain source  <- PT0
core/data/pro/MatchLog.kt          match records + store                             <- PT0
core/domain/pro/                   BattleApi (inference, advisor, live calcs) stub    <- PT0 API + stub, PT2 body
core/domain/pro/prep/              mass calc API + stub (PT0); KO odds, optimizer     <- PT3
core/domain/replay/                ReplayLink (PT0); parser, moments                 <- PT6
core/domain/drills/                drill generators                                  <- PT8
core/designsystem/ProDensity.kt    DenseTokens, LocalProMode                         <- PT0
feature/pro/                       Pro tools hub, shared pro UI bits                 <- PT0
feature/meta/                      Meta tab, tournament screen, watchlist            <- PT5
feature/prep/                      optimizer, mass calc, KO odds screens             <- PT3
feature/tracker/                   battle tracker, Bo3 notes, turn ideas             <- PT4
feature/replay/                    replay review                                     <- PT6
feature/ranked/                    match log, stats, season goals                    <- PT7
feature/drills/                    pro drills                                        <- PT8
feature/export/                    team sheet and cheat sheet                        <- PT9
feature/promode/                   pro mode switch bar                               <- PT10
```
All engines are pure Kotlin with no Android imports, deterministic (ties by id), and run on `Dispatchers.Default` with
`checkCancel` between units of work. Names avoid the brain's (`planner`, `metacheck`, `teamhistory`, `feature/battle`)
and Release C's (`compare`).

---

## 4. Sub-projects, branches and file ownership

| PT | Branch | What | Wave | Depends on |
|---|---|---|---|---|
| PT0 | `pt0-scaffold` | Contracts, meta repository + fixtures, match log store, stubs, routes, hooks, entry points, pro hub, brain switch | 0 | brain 0.13.0 merged |
| PT1 | `pt1-pipeline` | Smogon + Limitless jobs, workflow, real `usage.json` and `tournaments.json` | 1 | PT0 (file shapes) |
| PT2 | `pt2-engine` | Set inference, speed reads, live calcs, turn advisor | 1 | PT0 |
| PT3 | `pt3-prep` | KO odds, spread optimizer, mass calc (engines and screens) | 1 | PT0 |
| PT5 | `pt5-meta` | Meta tab (usage, movers, teams, watchlist), tournament screen, Pokémon page Usage tab | 1 | PT0 (fixtures) |
| PT8 | `pt8-drills` | Pro drills | 1 | PT0 |
| PT9 | `pt9-export` | Team sheet and cheat sheet (PDF, image) | 1 | PT0 (stub mass calc) |
| PT4 | `pt4-tracker` | Battle tracker, Bo3 notes, set prediction display, turn ideas UI | 2 | PT2 merged |
| PT6 | `pt6-replay` | Replay parser and review screen | 2 | PT2 merged |
| PT7 | `pt7-ranked` | Match log, stats, season goals, reminders | 2 | PT0 |
| PT10 | `pt10-promode` | Pro mode: dense layout, switch bar, dense calc and tiers | 2 | PT0 |

Wave 2 starts after wave 1 is merged, so the tracker and replay screens build on the real engine and real data.

### 4.1 PT0 owns (new files, all under `app/src/main/java/app/pokihelp/` unless shown)
- `core/data/meta/MetaFiles.kt`, `MetaRepository.kt`, `UsageSets.kt`, `MetaTeamsSource.kt` (Section 5.1-5.4).
- `app/src/main/assets/meta/usage.json` and `tournaments.json`: fixtures labelled `"Sample"` (Section 5.5).
- `core/data/pro/MatchLog.kt` (Section 5.6), full implementation.
- `core/domain/pro/BattleApi.kt` (Section 5.7, verbatim), `StubBattleEngine.kt`, `BattleEngines.kt`.
- `core/domain/pro/prep/MassCalcApi.kt` (Section 5.8, verbatim), `StubMassCalc.kt`, `MassCalcs.kt`.
- `core/domain/replay/ReplayLink.kt` (Section 5.9).
- `core/designsystem/ProDensity.kt` (Section 5.10).
- `core/designsystem/art/ProIcons.kt`: 32-grid HD glyphs `tracker`, `replay`, `sheet`, `drill`, `trophy`, `optimize`,
  `target`, `trendUp`, `trendDown`, `newMark` via `PixelIconsHd.colourise`, ink outline, lit top-left.
- `feature/pro/ProHubScreen.kt` (Section 8.1, real), `feature/pro/ProUi.kt`: `SourceLine`, `RiskTag`, `HonestyNote`,
  `TrendWord`, `PercentText` (Section 8.0).
- One stub file per hook (Section 4.3) with its `*_READY` flag `false`.
- `docs/roadmap.md`: a "Release I: Pro tools" section (Section 12) and the Release D usage line marked "delivered by
  Release I (0.14.0)".
- Tests: `MetaFilesTest`, `MetaRepositoryTest`, `UsageSetsTest`, `MetaTeamsSourceTest`, `MatchLogTest`, `TeamHashTest`,
  `StubBattleEngineTest`, `StubMassCalcTest`, `ReplayLinkTest`, `ProHubTest`, `RoutesTest` additions,
  `MetaAssetsTest` (bundled fixtures decode; every id is in champions.json).

### 4.2 PT0 edits to shared files (small, additive; nobody else edits these lines)
| File | Edit |
|---|---|
| `AppContainer.kt` | `val meta = MetaRepository(bundled = { n -> context.assets.open("meta/$n")... }, dir = File(context.filesDir, "meta"), fetcher = OkHttpFetcher(http), baseUrl = BuildConfig.DATA_URL.substringBeforeLast('/'))`; `val matches = MatchLogStore(context.matchesDataStore)`; the brain hub's meta-teams argument becomes `meta.brainMetaTeams(samples)` (a `Flow`); in `init`: `appScope.launch(Dispatchers.IO) { meta.load(); meta.checkForUpdate() }` |
| `core/domain/brain/BrainHub.kt` | Third parameter `metaTeams: () -> List<MetaTeam>` becomes `metaTeams: Flow<List<MetaTeam>>`, combined with the other two (`distinctUntilChanged`); `BrainHubTest` updated |
| `feature/teams/brainui/BrainUi.kt` | `SampleTag()` shows `LocalMetaSource.current.label` (`"Sample"` or `"Tournament"`) |
| Brain copy lines | String literals only: `EditorBrainOverview.kt` ("Meta threats use sample teams" -> `metaThreatsLine()`), `WeaknessScreen.kt` ("From the Sun sample team" -> "From " + team name), `PlannerScreen.kt` ("Load a sample team" -> "Load a meta team", "Their builds: sample sets when known..." -> `theirBuildsLine()`), `MetaCheckScreen.kt` (intro -> `metaCheckIntro()`). The helpers live in `MetaTeamsSource.kt` and read `MetaSourceInfo` |
| `Preferences.kt` | `proMode: Flow<Boolean>` (default false), `setProMode`; `showdownName: Flow<String>` (default ""), `setShowdownName` (trimmed, max 18 characters, Showdown's limit) |
| `PokiHelpAppUi.kt` | Route constants (4.4); one `composable` per route; Meta tab shows `MetaScreen` when `META_READY` else today's `ComingSoonScreen`; providers `LocalProMode`, `LocalDenseTokens`, `LocalMetaSource`; backdrop `if (proMode) null else backdropFor(route)`; a conflated `calcMatchups: Channel<CalcInputs>` passed to `CalcScreen`; incoming text that `replayIdOf` accepts navigates to `REPLAY` instead of the team import |
| `CalcScreen.kt` | New param `matchups: ReceiveChannel<CalcInputs>?` collected into the view model's set-inputs path; a "Pro tools" `FlowRow` under the tabs with "Optimize SP", "Vs the meta", "KO odds" (`PREP_READY`), and `ProSwitchBar(Routes.CALC, ...)` at the top |
| `SpeedScreen.kt` | `ProSwitchBar(Routes.SPEED, ...)` at the top |
| `TeamEditorScreen.kt` | SlotEditor buttons "Optimize SP" and "Vs the meta" after the brain's H5 (`PREP_READY`); one Overview card "Pro tools" after the brain's Battle plan card with "Track a battle" (`TRACKER_READY`), "Team sheet" (`SHEET_READY`), "Match stats" (`RANKED_READY`); hidden when all three flags are false; the threat ids line uses `container.meta.threatIds(doubles, data, container.samples)` |
| `HomeScreen.kt`, `HomeCards.kt` | `QuickTool("Pro", "Pro tools", ...)` after "Teams" when any flag is true; `QuizCard(..., onDrills: (() -> Unit)? = null)` adds a "Pro drills" text button (`DRILLS_READY`) |
| `SettingsScreen.kt` | "Pro mode" `PixelSwitch` row (`PRO_MODE_READY`); "Showdown name" text field row (`REPLAY_READY`), hint "Your name on Showdown, to find your side in replays" |
| `ReverseCalc.kt` | none (PT3 edits `firstTrue` visibility) |

### 4.3 Hooks (PT0 creates the stub; the owner fills it in)
Stubs render `ComingSoonScreen` (screens) or nothing (bars). Flags are `const val` in the first file of each group.

| Id | Route or call site | Stub file and signature | Flag | Owner |
|---|---|---|---|---|
| P1 | Meta tab | `feature/meta/MetaScreen.kt`: `MetaScreen(data: GameData, onOpenPokemon: (String) -> Unit, onOpenTournament: (String) -> Unit, onOpenTeam: (String) -> Unit, onOpenCounters: (threat: String, team: String) -> Unit)` | `META_READY` | PT5 |
| P2 | `TOURNAMENT` | `feature/meta/TournamentScreen.kt`: `TournamentScreen(data: GameData, id: String, onOpenTeam: (String) -> Unit, onOpenPokemon: (String) -> Unit)` | (same) | PT5 |
| P3 | `OPTIMIZER` | `feature/prep/OptimizerScreen.kt`: `OptimizerScreen(data: GameData, teamId: String?, slot: Int?)` | `PREP_READY` | PT3 |
| P4 | `MASS_CALC` | `feature/prep/MassCalcScreen.kt`: `MassCalcScreen(data: GameData, teamId: String?, slot: Int?, onOpenCalc: (CalcInputs) -> Unit)` | (same) | PT3 |
| P5 | `KO_ODDS` | `feature/prep/KoOddsScreen.kt`: `KoOddsScreen(data: GameData)` | (same) | PT3 |
| P6 | `TRACKER` | `feature/tracker/TrackerScreen.kt`: `TrackerScreen(data: GameData, teamId: String?, onOpenPokemon: (String) -> Unit, onOpenMatch: (String) -> Unit, onSwitchTool: (String) -> Unit)` | `TRACKER_READY` | PT4 |
| P7 | `REPLAY` | `feature/replay/ReplayScreen.kt`: `ReplayScreen(data: GameData, link: String?, onOpenMatch: (String) -> Unit, onOpenPokemon: (String) -> Unit)` | `REPLAY_READY` | PT6 |
| P8 | `MATCHES`, `MATCH_EDIT`, `MATCH_STATS`, `SEASONS` | `feature/ranked/MatchLogScreen.kt`: `MatchLogScreen(data: GameData, teamId: String?, onOpenMatch: (String) -> Unit, onOpenStats: (String?) -> Unit, onOpenSeasons: () -> Unit, onTrack: () -> Unit)`; `MatchEditScreen(data: GameData, id: String, onDone: () -> Unit)`; `MatchStatsScreen(data: GameData, teamId: String?, onOpenPokemon: (String) -> Unit)`; `feature/ranked/SeasonsScreen.kt`: `SeasonsScreen(data: GameData, onOpenMatches: () -> Unit)` | `RANKED_READY` | PT7 |
| P9 | `DRILLS`; Home quiz card | `feature/drills/DrillsScreen.kt`: `DrillsScreen(data: GameData, mode: String?)` | `DRILLS_READY` | PT8 |
| P10 | `TEAM_SHEET` | `feature/export/TeamSheetScreen.kt`: `TeamSheetScreen(data: GameData, teamId: String)` | `SHEET_READY` | PT9 |
| P11 | Calc, Stat tiers, Tracker tops | `feature/promode/ProSwitchBar.kt`: `ProSwitchBar(current: String, onGo: (String) -> Unit)` (stub draws nothing) | `PRO_MODE_READY` | PT10 |

### 4.4 Routes (PT0)
| Constant | Pattern | Builder | Title / voxel icon |
|---|---|---|---|
| `PRO` | `pro` | | Pro tools / calc |
| `TOURNAMENT` | `tournament/{id}` | `tournament(id)` | Tournament / meta |
| `OPTIMIZER` | `optimizer?team={team}&slot={slot}` | `optimizer(team?, slot?)` | Spread optimizer / tiers |
| `MASS_CALC` | `masscalc?team={team}&slot={slot}` | `massCalc(team?, slot?)` | Vs the meta / calc |
| `KO_ODDS` | `koodds` | | KO odds / calc |
| `TRACKER` | `tracker?team={team}` | `tracker(team?)` | Battle tracker / teams |
| `REPLAY` | `replay?link={link}` | `replay(link?)` (URL-encoded) | Replay review / meta |
| `MATCHES` | `matches?team={team}` | `matches(team?)` | Match log / teams |
| `MATCH_EDIT` | `match/{id}` | `match(id)`; `id` = `new` to add | Match / teams |
| `MATCH_STATS` | `matchstats?team={team}` | `matchStats(team?)` | Match stats / meta |
| `SEASONS` | `seasons` | | Season goals / meta |
| `DRILLS` | `drills?mode={mode}` | `drills(mode?)` | Pro drills / tiers |
| `TEAM_SHEET` | `teamsheet/{team}` | `teamSheet(team)` | Team sheet / teams |
Every navigate keeps the existing `RESUMED` guard. `ProSwitchBar` navigates single-top with `saveState`/`restoreState`,
so each tool keeps its state.

### 4.5 Files each parallel sub-project owns
| PT | New files | Allowed edits to existing files |
|---|---|---|
| PT1 | `data-pipeline/src/meta/*`, `data-pipeline/test/meta-*.test.ts`, `data-pipeline/test/fixtures/meta/*`, `.github/workflows/meta.yml`, `data/usage.json`, `data/tournaments.json` | `data-pipeline/package.json` (two scripts); `app/src/main/assets/meta/*.json` (replaces PT0 fixtures in its last commit) |
| PT2 | `core/domain/pro/infer/*`, `core/domain/pro/advisor/*`, `core/domain/pro/live/*`, `core/domain/pro/BattleTables.kt` | `BattleEngines.kt` (one line: stub to real) |
| PT3 | `core/domain/pro/prep/*` except `MassCalcApi.kt`, `feature/prep/*` (P3-P5 stubs included), `core/designsystem/art/PrepIcons.kt` | `MassCalcs.kt` (one line); `ReverseCalc.kt` (`firstTrue` private -> internal) |
| PT4 | `feature/tracker/*` (incl. `TrackerStore.kt`, DataStore `tracker`), `core/designsystem/art/TrackerIcons.kt` | none |
| PT5 | `feature/meta/*`, `core/designsystem/art/MetaIcons.kt` | `feature/dex/DetailTabs.kt` (`UsageTab`, `CountersTab`), `DetailLogic.kt` (`UsageView`, `usageView`), `DetailScreen.kt` (usage source, `onOpenCounters` callback), `DetailViewModel.kt`, `PokiHelpAppUi.kt` one line (pass `onOpenCounters` to `DetailScreen`) |
| PT6 | `core/domain/replay/*` except `ReplayLink.kt`, `feature/replay/*` | none |
| PT7 | `feature/ranked/*` (incl. `SeasonStore.kt`, DataStore `seasons`; `SeasonReminderReceiver.kt`) | `AndroidManifest.xml` (`POST_NOTIFICATIONS` permission and one `<receiver>`) |
| PT8 | `core/domain/drills/*`, `feature/drills/*` (DataStore `drills`) | none |
| PT9 | `feature/export/*` | `AndroidManifest.xml` and `res/xml/file_paths.xml` only if no `FileProvider` is registered when PT9 starts (Section 8.8) |
| PT10 | `feature/promode/*` | `feature/calc/CalcScreen.kt`, `CalcResultCard.kt`, `CalcCards.kt`, `feature/speed/SpeedScreen.kt` (dense layouts only, Section 8.10); `core/designsystem/components/EmptyState.kt` (art hidden in pro mode) |
Each PT adds its own `## Unreleased` CHANGELOG line and its tests under `app/src/test/java/app/pokihelp/<same package>/`.

---

## 5. Contracts (PT0, verbatim)

### 5.1 Meta files (`core/data/meta/MetaFiles.kt`)
```kotlin
package app.pokihelp.core.data.meta

/** One option and its share of this Pokémon's teams, 0..1. [id] "" = no item. */
@Serializable data class Share(val id: String, val p: Double)

/** [spread] is Smogon's "Adamant:2/32/0/0/0/32" (nature, then SP HP/Atk/Def/SpA/SpD/Spe). */
@Serializable data class SpreadShare(val spread: String, val p: Double)

@Serializable
data class UsageMon(
    val id: String,                    // champions.json species id; Megas are their own entries
    val rank: Int,                     // 1 = most used, in this format
    val usage: Double,                 // share of teams, 0..1
    val prevUsage: Double? = null,     // last month, same family; null = not in last month's data
    val prevRank: Int? = null,
    val lead: Double? = null,          // share of leads, 0..1
    val base: String? = null,          // Mega entries: the team species id ("charizard")
    val trend: List<Double?> = emptyList(), // usage per UsageFormat.months, oldest first; null = absent that month
    val abilities: List<Share>,
    val items: List<Share>,            // top 8; Mega entries hold the stone
    val moves: List<Share>,            // top 12; shares sum to about 4
    val spreads: List<SpreadShare>,    // top 8
    val teammates: List<Share>,        // top 10, species ids
    val otherItems: Double = 0.0,      // share not in [items]
    val otherSpreads: Double = 0.0,    // share not in [spreads]
)

@Serializable
data class UsageFormat(
    val format: String,        // "gen9championsvgc2026regmc"
    val regulation: String,    // "Reg M-C"
    val month: String,         // "2026-11"
    val cutoff: Int,           // 1630
    val battles: Long,
    val months: List<String>,  // trend months, oldest first, newest == month
    val regChanges: List<String> = emptyList(), // months whose regulation differs from the month before
    val pokemon: List<UsageMon>,
)

@Serializable
data class UsageFile(
    val schema: Int,           // 1
    val version: Long,         // pipeline nextDataVersion; newer wins
    val generatedAt: String,
    val label: String,         // "Sample" (fixture) or "Smogon"
    val source: String,        // "Smogon / Pokémon Showdown usage stats"
    val sourceUrl: String,     // "https://www.smogon.com/stats/2026-11/"
    val doubles: UsageFormat? = null,
    val singles: UsageFormat? = null,
)

@Serializable
data class TourTeam(val placing: Int, val wins: Int, val losses: Int, val ties: Int, val slots: List<TeamSlot>, val spGuessed: Boolean = true)

@Serializable
data class Tournament(
    val id: String, val name: String, val date: String /* yyyy-MM-dd */, val players: Int,
    val url: String,           // "https://play.limitlesstcg.com/tournament/<id>/standings"
    val regulation: String,    // "Reg M-D"
    val bestOf: Int,           // 1 or 3, from the last phase
    val teams: List<TourTeam>, // top 8 that validated, by placing
)

@Serializable
data class TournamentFile(
    val schema: Int, val version: Long, val generatedAt: String,
    val label: String,         // "Sample" or "Limitless"
    val source: String,        // "Limitless tournament results"
    val sourceUrl: String,     // "https://play.limitlesstcg.com/tournaments/completed?game=VGC"
    val regulation: String,
    val tournaments: List<Tournament>, // newest first
)

fun parseUsageFile(text: String): UsageFile
fun parseTournamentFile(text: String): TournamentFile
/** Problems that make a downloaded file unusable (schema != 1, no format, a share outside 0..1); empty = fine. */
fun usageProblems(f: UsageFile): List<String>
fun tournamentProblems(f: TournamentFile): List<String>
```
Json: `GameJson` settings (`ignoreUnknownKeys = true`). `TeamSlot` is the TeamsStore shape (nature by enum name, `sp` object).

### 5.2 Repository (`core/data/meta/MetaRepository.kt`)
```kotlin
class MetaRepository(
    private val bundled: (String) -> String,   // "usage.json" | "tournaments.json" from assets/meta/
    private val dir: File,
    private val fetcher: Fetcher,
    private val baseUrl: String,               // DATA_URL without "/champions.json"
    private val now: () -> Long = System::currentTimeMillis,
) {
    val usage: StateFlow<UsageFile?>
    val tournaments: StateFlow<TournamentFile?>
    /** Newest valid copy of each file (downloaded beats bundled only with a higher version). Never throws. */
    fun load()
    /** Both files, DataRepository rules: 6 h interval unless [force], temp file + atomic move, FAILED leaves data alone. */
    suspend fun checkForUpdate(force: Boolean = false): UpdateResult
    /** The format for the app toggle; null when the file has none. */
    fun usageFor(doubles: Boolean): Flow<UsageFormat?>
    /** Report threats: usage ids by rank (top 12, ids in [data]) when the usage file is not "Sample"; else the brain's sample order. */
    fun threatIds(doubles: Boolean, data: GameData, samples: SampleRepository): List<String>
    /** Brain meta teams and their label, live (Section 5.4). */
    fun brainMetaTeams(samples: SampleRepository): Flow<List<MetaTeam>>
    val metaSource: StateFlow<MetaSourceInfo>
}
```
One `checkLock` mutex; `last_check.txt` in `dir`; each file is fetched from `"$baseUrl/usage.json"` and
`"$baseUrl/tournaments.json"`. A file is valid when it parses and its `*Problems` list is empty.

### 5.3 Usage sets (`core/data/meta/UsageSets.kt`)
```kotlin
/** "Adamant:2/32/0/0/0/32" -> (ADAMANT, Stats); null when malformed, a nature is unknown or SP break the data rules. */
fun parseSpread(s: String, rules: Rules): Pair<Nature, Stats>?

/** A usage entry as a team slot: species = [UsageMon.base] ?: id; item = top item (the stone for Megas; skipped when
 *  missing from data or in notInChampionsItems); ability = top ability legal for the battle form; moves = top 4 by share,
 *  then while fewer than 2 are supported damaging moves the lowest-share status move is swapped for the next damaging one;
 *  nature + SP = top parseable spread (legalSp), else Hardy and 0 SP. Null when the species is not in [data]. */
fun topSet(mon: UsageMon, data: GameData): TeamSlot?

data class ThreatSet(val mon: UsageMon, val slot: TeamSlot, val label: String) // label "Charizard-Mega-Y" display name via battleSpecies

/** The [n] most used entries that resolve in [data], by rank, Megas as their own rows. */
fun threatSets(format: UsageFormat, data: GameData, n: Int): List<ThreatSet>

/** A team-preview species and its Mega entries (base first), e.g. charizard -> [charizard, charizardmegax, charizardmegay]. */
fun previewGroup(format: UsageFormat, baseId: String): List<UsageMon>

enum class Mover { RISING, FALLING, NEW }
data class MoverRow(val mon: UsageMon, val kind: Mover, val delta: Double) // delta in share points (0.031 = +3.1)
/** Rising: delta >= +0.005, top 10 by delta. Falling: delta <= -0.005, top 10 by -delta. New: prevUsage null and usage >= 0.01. */
fun movers(format: UsageFormat): List<MoverRow>
```

### 5.4 Brain source (`core/data/meta/MetaTeamsSource.kt`)
```kotlin
data class MetaSourceInfo(val label: String, val isSample: Boolean, val line: String)

/** Up to 12 teams: placings 1-4 of the three tournaments with most players, then more teams by placing, then players.
 *  Name "1st · <tournament name>". Falls back to the sample teams (label "Sample") when the file is "Sample" or empty. */
fun brainMetaTeams(file: TournamentFile?, sample: MetaSample?): Pair<List<MetaTeam>, MetaSourceInfo>

fun metaThreatsLine(info: MetaSourceInfo): String   // "Meta threats use sample teams" | "Meta threats use 12 tournament teams"
fun theirBuildsLine(info: MetaSourceInfo): String   // "Their builds: tournament sets when known, otherwise a typical build."
fun metaCheckIntro(info: MetaSourceInfo): String    // "How your team does against 12 top tournament teams from Limitless."
val LocalMetaSource: ProvidableCompositionLocal<MetaSourceInfo>
```
The brain's rules do not change: threats are meta-team species ordered by count, no usage numbers enter a score.

### 5.5 Fixtures (PT0)
- `assets/meta/usage.json`: `label "Sample"`, `doubles` and `singles` with the species of the six brain sample teams
  (rank by count, usage 0.30 for rank 1 and 0.008 less per rank, each with its sample-team build as the only item, ability,
  moves and spread at p 1.0, `trend` of 3 months, two `prevUsage` changes so Movers has rows). Clearly fake, labelled.
- `assets/meta/tournaments.json`: `label "Sample"`, one tournament "Sample Cup" (64 players, BO3) whose top 6 are the
  six sample teams.
PT1 replaces both with real files in its last commit; `MetaAssetsTest` keeps passing on either.

### 5.6 Match log (`core/data/pro/MatchLog.kt`)
```kotlin
package app.pokihelp.core.data.pro

enum class MatchResult(val label: String) { WIN("Win"), LOSS("Loss"), TIE("Tie") }
enum class MatchSource { MANUAL, TRACKER, REPLAY }

/** What was seen of one opposing Pokémon. Speeds are the narrowed range when known. */
@Serializable
data class Reveal(val speciesId: String, val item: String? = null, val ability: String? = null,
                  val moves: List<String> = emptyList(), val speedMin: Int? = null, val speedMax: Int? = null)

@Serializable
data class MatchRecord(
    val id: String,
    val at: Long,                          // epoch ms, the battle's start
    val format: BattleFormat,
    val result: MatchResult,
    val teamId: String? = null,            // a saved team, or null
    val teamName: String = "",
    val teamHash: String = "",             // teamHash(slots) at the time; groups team versions
    val myBrought: List<String> = emptyList(),   // species ids
    val myLeads: List<String> = emptyList(),
    val oppPreview: List<String> = emptyList(),  // up to 6 species ids
    val oppBrought: List<String> = emptyList(),
    val oppLeads: List<String> = emptyList(),
    val reveals: List<Reveal> = emptyList(),
    val oppName: String = "",              // optional, typed by the user; stays on the phone
    val rating: Int? = null,               // the user's rating after the battle, optional
    val note: String = "",
    val source: MatchSource = MatchSource.MANUAL,
    val setId: String? = null,             // Bo3: same id for games of one set
    val game: Int? = null,                 // Bo3: 1..3
    val replayId: String? = null,
)

/** Short content hash of a team's six slots: SHA-1 of their canonical JSON (GameJson, encodeDefaults), first 12 hex chars. */
fun teamHash(slots: List<TeamSlot>): String

const val MAX_MATCHES = 3000
data class MatchLogState(val matches: List<MatchRecord>, val unreadable: Int = 0, val error: Boolean = false)
val Context.matchesDataStore: DataStore<Prefs> by preferencesDataStore(name = "matches")

/** TeamsStore pattern: key "matches_json", each entry decoded on its own, unreadable kept, never written after a failed read.
 *  Newest first. Adding past MAX_MATCHES drops the oldest readable entries. */
class MatchLogStore(store: DataStore<Prefs>) {
    val state: Flow<MatchLogState>
    suspend fun update(change: (List<MatchRecord>) -> List<MatchRecord>): Boolean
}
```

### 5.7 Battle engine (`core/domain/pro/BattleApi.kt`)
```kotlin
package app.pokihelp.core.domain.pro

import app.pokihelp.core.domain.brain.Reason

/** One full guess at an opposing Pokémon's set. [formId]: the battle form (a Mega entry's id, or the species). */
data class SetGuess(val formId: String, val item: String?, val ability: String, val nature: Nature, val sp: Stats, val synthetic: Boolean)
data class Weighted<T>(val value: T, val p: Double)

/** Speed conditions on the opposing Pokémon at the moment of an observation. */
data class TheirSpeedState(val stage: Int = 0, val tailwind: Boolean = false, val paralyzed: Boolean = false,
                           val itemGone: Boolean = false, val hpPercent: Double = 100.0, val mega: Boolean = false)
data class FieldState(
    val doubles: Boolean, val weather: Weather = Weather.NONE, val terrain: Terrain = Terrain.NONE,
    val trickRoom: Boolean = false, val myTailwind: Boolean = false, val theirTailwind: Boolean = false,
    val myReflect: Boolean = false, val myLightScreen: Boolean = false, val myAuroraVeil: Boolean = false,
    val theirReflect: Boolean = false, val theirLightScreen: Boolean = false, val theirAuroraVeil: Boolean = false,
)

/** My Pokémon exactly as built; [stage] is its Speed stage, [hp] its current HP (we see our own numbers). */
data class MyMon(val slot: TeamSlot, val mega: Boolean, val hp: Int, val maxHp: Int, val speedStage: Int = 0,
                 val paralyzed: Boolean = false, val atkStage: Int = 0, val firstTurnOut: Boolean = false, val protectedLastTurn: Boolean = false)

sealed interface Observation {
    data class MoveSeen(val moveId: String) : Observation
    data class ItemSeen(val itemId: String?) : Observation            // null = it holds nothing
    data class AbilitySeen(val abilityId: String) : Observation
    data class MegaEvolved(val formId: String) : Observation
    data object NotChoiceLocked : Observation                          // used two different moves without switching out
    data class ItemTaken(val itemId: String) : Observation             // another opposing Pokémon holds it (Item Clause)
    data object MegaElsewhere : Observation                            // another opposing Pokémon Mega Evolved
    /** My attack hit it: its HP went from [before] to [after] percent (0 = fainted). */
    data class TookHit(val attacker: MyMon, val moveId: String, val field: FieldState, val crit: Boolean, val spread: Boolean,
                       val before: Double, val after: Double, val state: TheirSpeedState) : Observation
    /** Its attack hit my Pokémon for [hpLost] HP (exact). */
    data class DealtHit(val defender: MyMon, val moveId: String, val field: FieldState, val crit: Boolean, val spread: Boolean,
                        val hpLost: Int, val state: TheirSpeedState) : Observation
    /** In one turn, my [mine] and this Pokémon both used a move; [theyFirst] = it moved first. */
    data class Order(val mine: MyMon, val myMoveId: String, val theirMoveId: String, val theyFirst: Boolean,
                     val field: FieldState, val state: TheirSpeedState) : Observation
}

data class SpeedRange(val min: Int, val max: Int, val likely: Int, val likelyP: Double)
data class MoveGuess(val moveId: String, val p: Double, val revealed: Boolean)

/** Posterior over [sets] (sum 1) plus move guesses. [noUsage]: the species has no usage entry; only revealed facts and wide spreads. */
data class Belief(
    val speciesId: String,
    val sets: List<Weighted<SetGuess>>,
    val moves: List<MoveGuess>,
    val observations: List<Observation>,
    val noUsage: Boolean,
)
/** Marginals, biggest first, and the most likely set (PT0 implements these three; pure). */
fun Belief.itemShares(): List<Weighted<String?>>
fun Belief.abilityShares(): List<Weighted<String>>
fun Belief.topGuess(): SetGuess

interface SetInference {
    /** Team-preview prior for [speciesId] (a team species; its Mega entries are folded in). */
    fun prior(speciesId: String): Belief
    fun update(belief: Belief, obs: Observation): Belief
    fun speed(belief: Belief, state: TheirSpeedState, field: FieldState): SpeedRange
}

/** One matchup's numbers. [likely]: the top set's range; [min]/[max]: across sets with p >= 0.02; [koChance]: this use, weighted. */
data class LiveHit(val moveId: String, val likelyMin: Double, val likelyMax: Double, val min: Double, val max: Double,
                   val koChance: Double, val accuracy: Double)
data class LiveMatchup(val mine: Int, val theirs: Int, val myBest: LiveHit?, val theirBest: LiveHit?, val theyFirstChance: Double)

data class TheirMon(val speciesId: String, val belief: Belief, val hpPercent: Double, val state: TheirSpeedState,
                    val firstTurnOut: Boolean = false, val protectedLastTurn: Boolean = false)
/** Active slots by position (index 0, 1 in Doubles; 0 in Singles); null = empty. [bench]: my Pokémon not active and not fainted. */
data class BattleView(val mine: List<MyMon?>, val theirs: List<TheirMon?>, val bench: List<MyMon>, val field: FieldState, val turn: Int)

sealed interface Action {
    val user: Int
    data class UseMove(override val user: Int, val moveId: String, val target: Int?) : Action // target: their position; null = no target choice
    data class Switch(override val user: Int, val benchIndex: Int) : Action
}
enum class Risk(val label: String) { LOW("Low risk"), MEDIUM("Medium risk"), HIGH("High risk") }
/** [lossChance]: chance one of mine faints before acting this turn, under the foe model (Section 6.4). */
data class TurnIdea(val actions: List<Action>, val score: Double, val risk: Risk, val lossChance: Double, val reasons: List<Reason>)

interface BattleEngine {
    val inference: SetInference
    fun matchups(view: BattleView): List<LiveMatchup>
    /** Best first, at most [limit]; empty when nothing is active. */
    fun turnIdeas(view: BattleView, limit: Int = 3, checkCancel: () -> Unit = {}): List<TurnIdea>
}
```
`BattleEngines.kt`: `object BattleEngines { fun create(data: GameData, usage: UsageFormat?): BattleEngine = StubBattleEngine(data, usage) }`.
PT2 changes the body to `DefaultBattleEngine(data, usage)` and adds a test that it does.

`StubBattleEngine` (PT0), deterministic and believable:
- `prior`: from `previewGroup`: the top 3 items x top ability x top 3 spreads as sets, weights = product of shares,
  normalised; moves = usage moves with their shares; no usage: one set from `defaultMoveId`, Hardy, 0 SP.
- `update`: keeps sets matching `ItemSeen`, `AbilitySeen`, `MegaEvolved`; marks `MoveSeen` revealed; ignores the rest.
- `speed`: min/max of `effectiveSpeed` over the sets. `matchups`: `damageOf` with the top set. `turnIdeas`: one idea,
  each of mine uses its first supported damaging move on position 0, `Risk.MEDIUM`, reason INFO "Stub: real turn ideas
  arrive with the battle engine".

### 5.8 Mass calc (`core/domain/pro/prep/MassCalcApi.kt`)
```kotlin
data class CalcCell(val moveId: String, val minPercent: Double, val maxPercent: Double, val ko: KoResult?, val badge: String, val kind: VerdictKind)
data class SpeedCompare(val mine: Int, val theirs: Int, val order: Order) // Order from SpeedLogic, Trick Room off
/** [myHit]: my best move into the threat; [theirHit]: its best of its usage moves into me; ranges over its top 3 spreads when asked. */
data class MassRow(val threat: ThreatSet, val myHit: CalcCell?, val theirHit: CalcCell?, val speed: SpeedCompare)
data class MassOptions(val doubles: Boolean, val spreads: Int = 1, val countIntimidate: Boolean = true)
interface MassCalc { fun run(data: GameData, mine: TeamSlot, threats: List<ThreatSet>, options: MassOptions, checkCancel: () -> Unit = {}): List<MassRow> }
```
`MassCalcs.kt`: `object MassCalcs { fun create(): MassCalc = StubMassCalc }`. The stub: `bestHit` both ways with the
threat's `topSet`, one spread. PT3 flips it to `DefaultMassCalc`.

### 5.9 Replay link (`core/domain/replay/ReplayLink.kt`)
```kotlin
/** The replay id in [text] (a pasted or shared link, with or without https, .json, .log or a query); null otherwise.
 *  Host must be exactly replay.pokemonshowdown.com; id = [a-z0-9]+-[0-9]+ with an optional -[a-z0-9]+pw suffix. */
fun replayIdOf(text: String): String?
fun replayJsonUrl(id: String): String = "https://replay.pokemonshowdown.com/$id.json"
```

### 5.10 Pro density (`core/designsystem/ProDensity.kt`)
```kotlin
data class DenseTokens(val cardPad: Dp, val cardPadNarrow: Dp, val cardGap: Dp, val headerGap: Dp, val rowMin: Dp,
                       val spriteRowMin: Dp, val listSprite: Dp, val chipTile: Dp, val iconTile: Dp, val emptyArt: Dp, val topBar: Dp)
val StandardDense = DenseTokens(12.dp, 8.dp, 8.dp, 4.dp, 48.dp, 56.dp, 48.dp, 32.dp, 40.dp, 48.dp, 56.dp) // = Dense today
val ProDense      = DenseTokens( 8.dp, 6.dp, 4.dp, 2.dp, 48.dp, 48.dp, 32.dp, 28.dp, 36.dp, 40.dp, 48.dp)
val LocalProMode = staticCompositionLocalOf { false }
val LocalDenseTokens = staticCompositionLocalOf { StandardDense }
```
Every new screen in this programme reads `LocalDenseTokens.current` instead of `Dense`. Touch targets stay 48dp and body
text stays 14sp in both.

---

## 6. Algorithms

### 6.1 Set inference (PT2, `core/domain/pro/infer/`)
**Hypothesis space.** For a team-preview species s, the group G = `previewGroup(s)` (base entry first, then Mega entries).
For each entry f with weight w_f = usage_f / sum of usage in G:
- items I_f = `items` (top 8) plus one "Other item" (`null` item id marked `synthetic`) with share `otherItems`. For a
  Mega entry the item is the stone only.
- abilities A_f = `abilities` with shares (Megas: the Mega's slot-0 ability).
- spreads S_f = parseable `spreads` (top 8) plus synthetic spreads carrying `otherSpreads`: 15 points = Speed SP in
  {0, 8, 16, 24, 32} x Speed nature {+, neutral, -}; the nature raises or keeps the higher attacking stat (physical:
  Jolly / Adamant / Brave; special: Timid / Modest / Quiet); Attack SP 32 in that stat; HP takes what is left up to 32,
  then the weaker defence. Each synthetic spread gets `otherSpreads / 15`.
- prior p(f, i, a, x) = w_f * p(i) * p(a) * p(x). Sets below 1e-6 of the largest are dropped; at most 1,000 kept.
No usage entry: items = CALC_ITEMS plus focussash, sitrusberry, leftovers, assaultvest, choicescarf at equal share; abilities
= the species' abilities at equal share; spreads = the 15 synthetic ones; moves = none (`noUsage = true`).

**Moves** (a separate marginal, not in the joint): per entry the usage shares, mixed by the posterior form weights.
With k revealed moves, an unrevealed listed move gets p' = min(0.99, p * (4 - k) / sum of unrevealed listed p); k = 4 sets
all others to 0. A revealed move not in the list is added as revealed.

**Updates.** Each observation multiplies every set's weight by a likelihood L, then the weights are renormalised. A set
whose weight is 0 is removed, but no likelihood is ever below its floor, so one wrong tap cannot empty the belief:
| Observation | L for a set |
|---|---|
| `ItemSeen(i)` | 1 if the set's item is i, 0 otherwise ("Other item" sets get 1 when i is not in I_f) |
| `AbilitySeen(a)` | 1 if equal, else 0 |
| `MegaEvolved(f)` | 1 if the set's form is f, else 0 |
| `MegaElsewhere` | 0 for Mega forms (one Mega per battle), else 1 |
| `ItemTaken(i)` | 0 if the set's item is i (Item Clause), else 1 |
| `NotChoiceLocked` | 0 for choiceband, choicespecs, choicescarf |
| `MoveSeen(m)`, m a Status move | 0 for assaultvest (also derived automatically) |
| `TookHit` | fraction of the 16 rolls (crit rolls when `crit`) where the damage, as a percent of the set's max HP, is within 5 points of before - after; for after = 0: rolls with damage percent >= before - 5. Floor 0.05 |
| `DealtHit` | fraction of the 16 rolls (crit rolls when `crit`) within 1 HP of `hpLost`; floor 0.05 |
| `Order` | 1 when the set's effective speed and priority agree with who moved first, 0.5 on an exact speed tie, floor 0.02 otherwise |
`TookHit` and `DealtHit` with a multi-hit move are ignored (hit count unknown). Damage uses `damageOf` with a `Side` built
from the set (item only when in CALC_ITEMS; Intimidate from my side's ability as the calc does), the observation's field
(weather, terrain, the defending side's screens, `spread` -> `spreadHitsMultiple`) and stages from `MyMon.atkStage`.

**Effective speed of a set** (`speedOf(set, state, field)`): `statsAt50` of the form (the Mega form only once
`state.mega`, else the base form) -> `effectiveSpeed(spe, SpeedMods(stage, tailwind, scarf = item == choicescarf && !itemGone, paralyzed))`,
then x2 (chained in 4096ths like Tailwind) for swiftswim in rain, chlorophyll in sun, sandrush in sand, slushrush in
snow, and unburden when `itemGone`. Mine: the same function on my exact build.

**Priority of a move under a set** (`BattleTables.kt`): data `priority`; +1 for a Status move with prankster; +1 for a
Flying move with galewings at 100% HP; +3 for a healing move with triage (table: drainpunch, drainingkiss, gigadrain,
hornleech, leechlife, paraboliccharge, oblivionwing, absorb, megadrain, strengthsap, recover, roost, synthesis, moonlight,
morningsun, slackoff, softboiled, milkdrink, shoreup, floralhealing, healpulse, lifedew, junglehealing); grassyglide +1 in
Grassy Terrain. My priority: the same rules on my known ability. `Order` compares priority first; same priority -> speed
(Trick Room reverses). The table ids are checked against champions.json by a test; missing ids are ignored at run time.

**Speed range** for the UI: sets with p >= 0.01: min, max, and the speed with the largest summed p ("likely") with that p.

**Item Clause and one Mega** across the opposing team are applied by the tracker as `ItemTaken` and `MegaElsewhere`
observations when an item is confirmed or a Mega happens (no joint inference over six Pokémon).

### 6.2 Live matchups (PT2, `core/domain/pro/live/`, `LiveMatchup`)
For each pair (my active i, their active j):
- `myBest`: over my supported damaging moves, the move with the highest weighted KO chance, ties by weighted mean
  damage. Damage per set for the top 8 sets (renormalised). `koChance` = sum p_H * KO chance of one use against their
  current HP (HP = ceil(hpPercent * maxHp_H / 100); Sitrus when the set holds it and it is not gone), times accuracy.
  `likelyMin/Max` = the top set's percent range; `min/max` over sets with p >= 0.02.
- `theirBest`: over their revealed damaging moves plus listed moves with p' >= 0.3, the same into my exact build and my
  current HP.
- `theyFirstChance` = sum p_H [their speed > mine] + 0.5 [equal], with priority of the two best moves, reversed in Trick Room.

### 6.3 Opponent model shared by the advisor
Each active foe acts once: it uses its best move by expected damage percent into the target where its KO chance is
highest (ties: higher expected percent, then lower position); with probability 0.25 it uses Protect instead when Protect is
revealed or its listed p' >= 0.5 (0 when it protected last turn). Fake Out from a foe on its first turn out is assumed into
the target it would hit hardest, and only when Fake Out is revealed or p' >= 0.5. Switches, status and support moves of the
foe are not modelled. This is stated on screen (Section 8.4).

### 6.4 Turn advisor (PT2, `core/domain/pro/advisor/`)
**Candidates per my active Pokémon**: each known move with each legal target (single-target: each foe; spread: once;
ally-target moves on the partner), Protect if known (once), each bench member as a Switch only when its P(fainted this
turn) >= 0.4, Fake Out only when `firstTurnOut`. Plans = the product over my actives (Doubles at most about 121 pairs).

**Value of a plan** = sum of action values - risk penalty. Damage numbers use the top 8 sets per foe.
- Attack into foe j: progress = accuracy * expected min(1, damage% / hp%_j). KO = P(KO j this turn) where both my attacks on
  j are combined by convolving their roll distributions per set (so double-targeting is valued as a whole). Threat_j =
  0.5 + min(1, j's expected best damage fraction into my actives). Value = (30 * progress + 50 * KO * threat_j) *
  P(I act) * (1 - P(j protects)), where P(I act) = 1 - P(I faint before moving) from 6.3 and `theyFirstChance`.
  Overkill: an attack into a target the partner already KOs with >= 0.9 gets x0.3 unless it is a spread move.
  Spread moves sum over foes; `allAdjacent` moves also hit the partner: - (40 * P(partner faints) + 15 * expected damage
  fraction) unless the partner is immune (type or ability via `abilityTypeModifier`) or protecting.
- Protect: 35 * P(this mon faints this turn otherwise) + 10 when the partner's KO chance this turn >= 0.5; x1/3 when it
  protected last turn (consecutive Protect works 1 time in 3).
- Fake Out on j: 45 * threat_j, 0 when the target is immune or has innerfocus with p >= 0.5; the target is the foe with the
  highest threat.
- Speed control: Tailwind (mine not up) or Icy Wind / Electroweb / Thunder Wave: 20 * (number of my-vs-their pairs that
  flip to me moving first) / pairs; Trick Room: 20 * (pairs flipping to me minus pairs flipping to them), computed with
  `speedOf` and the setting turned on (Trick Room set while up ends it).
- Switch to bench k: 25 * (P(i faints this turn) - P(k faints on entry from the foes' chosen attacks)) + 10 when k takes
  half or less from both foes' best moves - 10 tempo.
- Other status moves: 5.
Risk penalty: 40 * lossChance, where lossChance = P(at least one of mine faints before acting) under 6.3 with my
Protects applied. Risk labels: LOW < 0.15, MEDIUM < 0.40, HIGH >= 0.40.

**Reasons** (at most 3, by value): "Fake Out on Floette: it can't attack this turn", "Rock Slide hits both: 46% to KO
Charizard", "Double into Kingambit: 81% KO together", "Protect: Garchomp is 72% likely to faint first", "Tailwind: you
move first in 3 of 4 matchups", "Switch to Rotom-Wash: immune to Earthquake (Levitate)", "Risky: Dragapult is likely
faster (88%) and can KO Garchomp". Tones: GOOD for gains, WARN/BAD for risk lines. Output: top `limit` distinct plans by
value; ties by fewer switches, then action order.

### 6.5 KO odds over two turns (PT3, `core/domain/pro/prep/KoOdds.kt`)
```kotlin
data class OddsHit(val attacker: Side, val field: Field, val accuracy: Double /* 0..1 */, val critRate: Double, val perHitAccuracy: Boolean)
data class EndOfTurn(val leftovers: Boolean, val grassyHeal: Boolean, val sandChip: Boolean)
data class OddsTurn(val hits: List<OddsHit>, val end: EndOfTurn)
data class OddsInput(val defender: Side, val startHpPercent: Double, val turns: List<OddsTurn>, val countCrits: Boolean, val countAccuracy: Boolean)
data class KoOdds(val byTurn: List<Double>, val noCrits: List<Double>, val alwaysHit: List<Double>)
fun koOdds(data: GameData, input: OddsInput, checkCancel: () -> Unit = {}): KoOdds
```
- DP over (remaining HP, Sitrus held) like `koByUse`. Start HP = ceil(maxHp * startHpPercent / 100).
- A hit (one use of a move) is a mixture: miss with 1 - accuracy (no change); otherwise per hit of the move (`hitPowers`):
  crit with `critRate` -> crit rolls (`damageOf` with `field.crit = true`), else normal rolls; 16 rolls equally likely.
  `perHitAccuracy` (tripleaxel, populationbomb): each hit checks accuracy and a miss ends the move.
- Crit rate: 1/24; 1/8 for the high-crit table (aircutter, aquacutter, attackorder, blazekick, crabhammer, crosschop,
  crosspoison, drillrun, esperwing, ivycudgel, karatechop, leafblade, nightslash, poisontail, psychocut, razorleaf,
  shadowclaw, slash, snipeshot, spacialrend, stoneedge, triplearrows, aeroblast), also with scopelens held (+1 stage:
  1/8 -> 1/2, 1/24 -> 1/8); 1 for flowertrick, wickedblow, surgingstrikes. Ids checked by test.
- Sitrus as `koByUse`. End of turn (in order): sand chip -floor(maxHp/16) unless Rock/Ground/Steel; Grassy Terrain
  +floor(maxHp/16) when grounded; Leftovers +floor(maxHp/16); a state at 0 HP after chip is a KO.
- Intimidate: the screen sets the attacker's Atk stage (0, -1, -2) through `Side.boost` for physical moves.
- `byTurn[t]` = P(KO by the end of turn t+1); `noCrits` with critRate 0; `alwaysHit` with accuracy 1.
- Exact (doubles): 16-way splits and rational mixtures; states merge by HP.

### 6.6 Spread optimizer (PT3, `core/domain/pro/prep/SpreadOptimizer.kt`)
```kotlin
sealed interface Goal {
    val must: Boolean
    /** Survive [hits] uses of the attacker's move: KO chance <= [maxKoChance] (0 = always survives). */
    data class Survive(val attacker: Side, val hits: Int, val field: Field, val maxKoChance: Double, override val must: Boolean) : Goal
    /** KO the defender with my [moveId] within [hits] uses: chance >= [minKoChance] (1 = guaranteed). */
    data class Ko(val defender: Side, val moveId: String, val hits: Int, val field: Field, val minKoChance: Double, override val must: Boolean) : Goal
    /** Effective speed strictly above [target] (or below, [under], for Trick Room), with [mods] on my side. */
    data class Outspeed(val target: Int, val label: String, val mods: SpeedMods, val under: Boolean, override val must: Boolean) : Goal
}
data class GoalResult(val goal: Goal, val met: Boolean, val text: String)
data class SpreadPlan(val nature: Nature, val sp: Stats, val results: List<GoalResult>, val used: Int)
fun optimizeSpread(data: GameData, me: Side, goals: List<Goal>, leftoverOrder: List<Stat>, checkCancel: () -> Unit = {}): List<SpreadPlan>
```
1. Each goal touches one stat besides HP: Survive -> `defenseStat(move)` and HP; Ko -> `offenseStat(move)`; Outspeed -> Spe.
   Foul Play KO goals and immune matchups are marked "SP can't change this" and are met or missed as they stand.
2. For each goal and each of the three nature effects on its stat (+, neutral, -), precompute:
   Outspeed: the smallest Spe SP s in 0..32 that meets it (`statsAt50` + `effectiveSpeed`), or none.
   Ko: the smallest attack SP a (binary search with `koWithin`, monotone), or none.
   Survive: the frontier d(h) for h = 0..32: the smallest defence SP with KO chance <= maxKoChance; computed by walking h
   up from 0 and lowering d from d(h-1) while it still holds (about 70 calcs per frontier).
3. For each distinct nature effect (Hardy plus the 20 non-neutral natures), each h in 0..32 and each subset of goals that
   contains every `must` goal: needs per stat = max over the subset's goals; feasible when each stat <= 32 and the sum
   with h <= maxSpTotal. Score = (goals met, then -SP used, then keeping the current nature, then nature id).
4. Leftover SP go by `leftoverOrder` (default HP, the weaker defence, the other defence), each capped at 32.
5. Return up to 3 plans: the best; the best with a different nature; the best meeting a different set of goals.
   Every plan lists every goal with its result text: "Survives Garchomp Earthquake: 0% KO chance (needs HP 20, Def 6)",
   "Missed: outspeed Dragapult needs 36 Spe SP", "OHKOs Kingambit 100% with Close Combat".
At most 6 goals (64 subsets). JVM limit 300 ms for 6 goals.

### 6.7 Mass calc (PT3, `DefaultMassCalc`)
For each threat (`threatSets`, n = 10, 20 or 30, in the app's format):
- `myHit`: `bestHit` of my supported damaging moves into each of the threat's spreads (1 or top 3 by share; the
  threat's top item and ability; Intimidate applied to my physical moves when the ability is intimidate and
  `countIntimidate`). Range = min of mins to max of maxes; `ko` = KO result of the share-weighted kill probability per use
  count (`koByUse` per spread, weighted, then `koResultOf`).
- `theirHit`: the same in reverse with the threat's usage moves (top 6 listed, supported, damaging).
- `speed`: my speed vs the threat's top-spread speed (`effectiveSpeed`, Scarf when it is the threat's top item).
Rows keep the input order (by usage). JVM limit 150 ms for 30 threats and 3 spreads.

### 6.8 Drills (PT8, `core/domain/drills/`)
```kotlin
enum class DrillMode(val label: String) { SPEED("Who moves first?"), OHKO("Does it OHKO?"), LEAD("Best lead") }
data class Drill(val mode: DrillMode, val prompt: String, val options: List<String>, val answer: Int, val explanation: String, val sprites: List<String>)
fun drillSet(data: GameData, usage: UsageFormat?, tournaments: TournamentFile?, brain: TeamBrain?, mode: DrillMode, seed: Long, count: Int = 10): List<Drill>
```
`Random(seed)`; the daily set uses `seed = epochDay * 31 + mode.ordinal`. Pool: the top 40 `threatSets`.
- SPEED: two different species; each uses its top spread (70%) or second spread (30%). Modifier: none 50%, Tailwind on
  one side 15%, Trick Room 15%, Choice Scarf on one side 10% (only when it is in that Pokémon's items), paralysis on one
  side 10%. Options: "<A> moves first", "<B> moves first", "Speed tie". Explanation: "Garchomp: Jolly, 32 Spe SP = 169.
  Dragapult: Timid, 32 Spe SP = 213. Dragapult moves first."
- OHKO: attacker and defender with top sets; the attacker's most used supported damaging move; immune pairs skipped.
  Options: "Always", "Sometimes", "Never" (one hit, no crit). Answer quotas: each option 3 or 4 times in a set of 10
  (re-draw at most 50 times, then accept). Explanation: "Earthquake: 84.2-99.5% (Life Orb, Adamant 32 Atk into 32 HP
  Impish). Never OHKOs without a crit."
- LEAD (Doubles only; hidden in Singles): two different tournament teams (or the user's chosen team vs a tournament
  team); answer = `brain.bringFour(mine, theirs).lead`; two other options = the lead pairs of `alternatives`, else other
  pairs from the bring four, ordered by id. Explanation = the plan's lead reasons. Shown with the line "Answers follow the
  team brain's lead rating."
Without usage data, SPEED and OHKO use `teamRoster` with `defaultMoveId` builds and the label "Sample".

### 6.9 Replay review (PT6, `core/domain/replay/`)
```kotlin
data class ReplayMon(val side: Int, val speciesId: String?, val nickname: String, val brought: Boolean, val led: Boolean,
                     val moves: List<String>, val item: String?, val itemGone: Boolean, val ability: String?, val megaForm: String?,
                     val fainted: Boolean, val hpEnd: Double, val fromSheet: Boolean)
data class ReplayEvent(val turn: Int, val text: String, val kind: EventKind)
enum class EventKind { MOVE, DAMAGE, KO, CRIT, MISS, MEGA, FIELD, SWITCH, OTHER }
data class KeyMoment(val turn: Int, val text: String, val tone: Tone)
data class SpeedFact(val turn: Int, val faster: String, val slower: String, val conditions: String)
data class ReplayReview(val id: String, val formatId: String, val doubles: Boolean, val players: List<String>, val rating: Int?,
                        val uploadedAt: Long, val winner: Int?, val mons: List<ReplayMon>, val turns: List<List<ReplayEvent>>,
                        val moments: List<KeyMoment>, val speedFacts: List<SpeedFact>, val openSheets: Boolean, val notChampions: Boolean)
fun parseReplay(json: String, data: GameData): ReplayReview?   // null when not a replay JSON
fun parseReplayLog(log: String, meta: ReplayMeta, data: GameData): ReplayReview
```
- Names to ids with `toID`; `Species, L50, M` details -> species; `p1a: Name` -> side and nickname; a nickname maps to the
  species of its first switch-in. Mega via `detailschange`/`-mega`. Items from `-item`, `-enditem` and
  `[from] item: X`; abilities from `-ability` and `[from] ability: X`. `|showteam|` fills item, ability, moves and nature
  (`fromSheet`).
- Turn text: "Floette used Moonblast on Basculegion (-78%)"; spread: "Floette used Dazzling Gleam: Rillaboom -32%,
  Garchomp fainted".
- Key moments: every KO ("Turn 3: Basculegion's Wave Crash KO'd Incineroar"), crits, misses, hits of 50% or more, Mega
  Evolution, Tailwind / Trick Room / weather / terrain set, a Protect that blocked a move, the turning point (the last turn
  where the side with more Pokémon left changed to the eventual winner), and the result ("You won 2-0" when the side is
  known). Tones: GOOD for my side's gains, BAD for losses, INFO otherwise.
- Speed facts: within a turn, for every pair of moves by different sides with the same data priority, outside Trick Room
  and with no Speed change earlier that turn: "Floette (Mega) moved before Basculegion (their Tailwind)".
- "Likely rest" for the other side: `BattleEngine.inference.prior` + `MoveSeen`, `ItemSeen`, `AbilitySeen`, `MegaEvolved`
  observations (no damage or speed likelihoods unless "Link my team" is set, then `Order` facts are added for my linked
  builds; damage is not, as SP of both sides are unknown in the log).

### 6.10 Match stats (PT7, `feature/ranked/MatchStats.kt`)
- Win rate = wins / (wins + losses); ties are counted and shown but leave the rate alone.
- Groups: overall; per team id; per team version (`teamHash`, labelled by the brain's `TeamHistoryStore` version with the
  same hash: its label or "Version from 12 Dec, 14:32"; no match: "Earlier version"; the current slots' hash: "Current");
  per opponent Pokémon seen at preview; per opponent Pokémon brought (when known); per my lead pair; per opponent lead pair.
- Worst matchups: opponent preview species with 5 or more games, by win rate ascending, ties by games descending, top 5;
  rows under 10 games carry `StatusTag("Small sample", info, NEUTRAL)`.
- Format: the app toggle filters; "All" chip shows both.

### 6.11 Threat watchlist (PT5, `feature/meta/Watchlist.kt`)
For the picked team and the app format:
1. Candidates: `movers()` RISING and NEW, plus the top 12 by usage; each as `topSet`.
2. Answers: for each candidate, my members whose `matchupOf(bestHit...)` is WINS (0.5 for SPEED_TIE), using its top set
   (the duel of the counter finder, with the usage build instead of `threatSide`).
3. Watchlist = candidates with answers <= 1, sorted by (rising delta desc, usage desc), at most 10.
4. Fixes (sheet): `brain.weakness(slots, type)` for each STAB type of the threat's top two damaging moves that the team is
   weak to (net > 0): its resisters, berries and swaps; plus "Open counter finder" (`counters(threat, team)`).
5. "New" badge: the usage `version` last seen per team (DataStore `watchlist`, key `seen_<teamId>`, PT5's own) vs the
   current one; rows added since then show `TrendWord(NEW)`.

---

## 7. The pipeline job (PT1)

### 7.1 Files
`data-pipeline/src/meta/types.ts` (mirrors 5.1), `http.ts` (fetch with User-Agent
`PokiHelp-data-pipeline (+https://github.com/cma-uplink/PokiHelp)`, timeout 120 s, 2 retries with 30 s backoff),
`smogon.ts`, `build-usage.ts`, `limitless.ts`, `build-tournaments.ts`, `validate-meta.ts`. Node 22 global `fetch`, no new
npm dependency. Scripts: `"build-usage": "tsx src/meta/build-usage.ts"`, `"build-tournaments": "tsx src/meta/build-tournaments.ts"`.

### 7.2 Usage (`build-usage.ts`)
1. Read `data/champions.json`: legal ids, `regulation` ("Reg M-D" -> letter `d`).
2. List `https://www.smogon.com/stats/`; months = `YYYY-MM/` folders, newest first.
3. For each kind (doubles `gen9championsvgc2026reg`, singles `gen9championsbssreg`): pick the newest month whose folder
   lists `<prefix>m<letter>-1630.txt` for the current letter; if none in the newest 3 months, the newest month with any
   `<prefix>m[a-z]-1630.txt` (newest letter; never `bo3`). That (month, format) is current.
4. Download `chaos/<format>-1630.json` and `leads/<format>-1630.txt`; parse; drop entries whose `toID(name)` is not in
   champions.json (counted in the log); keep entries with usage >= 0.005, at most 120, by usage.
5. Per entry: shares as in 2.1, rounded to 4 decimals; items top 8 (`nothing` -> `""`), `otherItems` = 1 - sum;
   abilities all; moves top 12 (drop `""`); spreads top 8 whose SP pass the data rules, `otherSpreads` = 1 - sum;
   teammates top 10 (names -> ids, unknown dropped); `lead` from the leads table (`Usage %` / 100); Mega entries get
   `base` = the base species id from champions.json.
6. Trend: for each of the 5 months before current, the newest same-kind format in that folder (`.txt` at 1630); parse
   the table; `trend` per entry (null when absent); `months`; `regChanges` where the format letter changes.
7. `prevUsage`/`prevRank` from the month just before current (any letter).
8. `version` = `nextDataVersion(old version, now)`; `label "Smogon"`; `sourceUrl` = the current month folder.
9. Validate (`validate-meta.ts`): schema, shares in 0..1, ranks 1..n unique, every id in champions.json, file <= 600 KB.
   Write `data/usage.json` and `app/src/main/assets/meta/usage.json` only when the content (minus `version`,
   `generatedAt`) changed.

### 7.3 Tournaments (`build-tournaments.ts`)
1. Current letter as above; window = the last 35 days.
2. `GET /tournaments?game=VGC&limit=100&page=p` for p = 1.. until a page's last date is older than the window, max 5 pages.
3. Regulation of a tournament: a name match of `/\bM\s*[-/]?\s*([A-E])\b/i` wins; else `format` `M-X`; else skipped
   (`CUSTOM` without a name hint is unknown).
4. Keep: current letter, `players >= 16`. Sort by players desc, date desc; at most 20.
5. `GET /tournaments/{id}/standings` (and `/details` for `bestOf` from the last phase's `mode`). Teams = entries with
   `placing` 1..8 and a 6-Pokémon `decklist`. Map with `toID`; validate: species legal in the team roster, item, ability
   and moves in champions.json and learnable, Species and Item Clause. Invalid teams are dropped (counted).
6. Keep tournaments with 4 or more valid teams. SP: the most used `usage.json` spread for that species with the same
   nature, else its most used spread (`legalSp`), else the preset for the nature (+Spe: 2 HP / 32 attack / 32 Spe; -Spe:
   32 HP / 32 attack / 2 Def; other: 32 HP / 32 attack / 2 Spe); `spGuessed = true`. No player names or ids are stored.
7. If no tournament qualifies for the current letter, run steps 3-6 for the previous letter and set `regulation`
   accordingly ("Reg M-C").
8. Pace: 7 s between calls; when the `RateLimit` header's `r` <= 2, wait `t` seconds. A 429 waits 300 s once and retries;
   a second failure fails the job (nothing written). Calls per run <= 40.

### 7.4 Workflow (`.github/workflows/meta.yml`)
Same pinned actions as `data.yml`. Schedules: `0 7 1-5 * *` and `0 7 * * 1` run `build-usage`; `30 7 * * 1` runs
`build-tournaments`; `workflow_dispatch` with a choice input. Each job: `npm ci`, `npm test`, build, commit
`data/*.json` and `app/src/main/assets/meta/*.json` when changed ("Refresh meta data"), push with `GITHUB_TOKEN`.

### 7.5 PT1 tests (no network)
Fixtures (hand-made, a few entries each): a chaos JSON, a usage txt, a leads txt, a stats index HTML, a Limitless
tournaments page, a standings response. Tests: name to id; share maths and rounding; `nothing` and `""` handling; Mega
`base`; month and format choice incl. fallback letter and `bo3` skipped; trend nulls and `regChanges`; movers inputs;
size cap; tournament regulation detection ("Regulation M-D Tournament", "champions M/D #2" tagged M-C, "Invitational
10- MD", "CHAMPS M-D TOUR #2", a CUSTOM name with no hint); team validation and SP fill; pacing logic with a
fake clock; deterministic output (same input, same bytes).

---

## 8. UI per screen

### 8.0 Shared rules (all PTs)
- House components only (Section 1.1); PixelShapes stepped corners; hard shadows; no blur; no rounded corners.
- Every screen pads with `screenPadding()`, respects safe-drawing insets via the shell, caps content at
  `MaxContentWidth`, reads `LocalDenseTokens.current`, and works at 320dp with font scale 1.3: rows wrap into two lines,
  numbers use `table14`, names use `breakAfterHyphen`, buttons use `shorter` labels, no text is truncated.
  Expanded width: two columns for card lists (tournaments, watchlist, matchups, drills results).
- Every status is icon + word (`StatusTag`); icon-only buttons have a contentDescription; targets 48dp; body 14sp.
- Motion: only the existing press and dissolve motions; progress bars have the reduced-motion static form.
- `SourceLine(label, source, url)`: info glyph + "Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles" + a
  "Source" text button opening the URL (ACTION_VIEW). Sample data shows `SampleTag()` instead of the source.
- `RiskTag(risk)`: LOW `check` GOOD, MEDIUM `minus` WARN, HIGH `warn` BAD, words from `Risk.label`.
- `HonestyNote(text)`: info glyph + body text in onSurfaceVariant, always visible (never collapsed).
- `TrendWord(kind, delta)`: `trendUp` "Up 3.1", `trendDown` "Down 1.2", `newMark` "New"; spoken "up 3.1 points".
- `PercentText(p)`: "49.4%" (one decimal; under 0.1% -> "<0.1%").

### 8.1 Pro tools hub (`PRO`, PT0)
Title "Pro tools". Sections (titles via `SectionHeader`), each row: ProIcons glyph, title, one line, chevron; whole row a
48dp button: **Battle**: "Battle tracker" ("Track a live battle and narrow their sets"), "Replay review" ("Read a
Showdown replay"). **Prep**: "Spread optimizer", "Vs the meta", "KO odds", "Team sheet" (opens a team picker sheet).
**Ranked**: "Match log", "Season goals". **Practice**: "Pro drills". Rows show only when their flag is true; a section
with no rows is hidden.

### 8.2 Meta tab (`MetaScreen`, PT5)
`PixelTabRow` (scrollable): "Usage" | "Movers" | "Teams" | "Watchlist". Format follows the top bar toggle.
- Header card: `SourceLine`; under it "From Pokémon Showdown ladder battles, not in-game ranked." When the regulation is
  not the app's: "Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet." A "Check now" text button runs
  `meta.checkForUpdate(force = true)` with a snackbar ("Meta data is up to date" / "Updated meta data" / "Couldn't check.
  Try again later.").
- **Usage**: `PixelSearchBar`; lazy rows: rank (`table14`, 3 digits wide), sprite (`listSprite`), name, `UsageBar`
  with `PercentText`, `TrendWord`. Tap -> Pokémon page on its Usage tab. Mega rows say "Mega" in the name line.
- **Movers**: three `SectionCard`s "Rising", "Falling", "New this month", rows as Usage with the delta. A `regChanges`
  note when the previous month was another regulation: "Compared with Reg M-C, the regulation before."
- **Teams**: tournament cards (newest first): name (wraps), "13 Dec 2026 · 101 players · Best of 3", top 4 rows (placing
  word "1st", six 32dp sprites, record "7-1"), "Show all 8" and "Open" -> `TOURNAMENT`. `SourceLine` for Limitless.
  Singles: "Tournament teams are Doubles only."
- **Watchlist**: `TeamPickerRow`; HonestyNote "Rising and popular Pokémon your team has one answer or none to."; rows:
  sprite, name, `PercentText`, `TrendWord`, answer line `StatusTag` ("No answer" BAD, "1 answer: Rotom-Wash" WARN), a
  "Fixes" button (sheet per 6.11; actions apply through `TeamEditBus`, snackbar "Gave Shuca Berry to Heatran"). Empty:
  "Your team has 2 or more answers to every rising threat." No team: "Make a team to see its watchlist." + "Open Teams".
- Empty file / error: `EmptyState(Error, "Meta data couldn't load", "Check your connection, then tap Check now.")`.

### 8.3 Tournament screen (`TOURNAMENT`, PT5)
Header: name, date, players, best-of, "Open on Limitless". Eight team cards: placing word, record, six sprites with item
icons, the four moves per Pokémon on wrapped lines (expand "Show sets"), a line "Stat Points: a common spread, not the
player's." Buttons: "Copy to My teams" (TeamsStore add: name "<tournament> · 1st", folder "Tournament teams", note
"From Limitless: <url>. Stat Points are a common spread, not the player's."; snackbar "Copied to My teams" with "Open"),
"Showdown text" (sheet with `formatShowdownTeam`, "Copy").

### 8.4 Battle tracker (`TRACKER`, PT4)
One screen with three stages, the state in `TrackerViewModel`, saved to DataStore `tracker` after every change.
1. **Set up**: `TeamPickerRow` (my team; 4 or more Pokémon required, Singles 3), "Their team": six `SpriteSlot`s
   (`SpeciesPickerSheet`, Species Clause enforced), "Paste their team" (Showdown text or open team sheet; fills species
   and marks the given items, abilities and moves as seen), `PixelSwitch` "Best of 3" with a set name field. "Start".
2. **Preview**: their six with prediction rows: sprite, name, "Choice Scarf 46% · Life Orb 21%", "Intimidate 92%",
   "Speed 135-203, likely 169". "Suggested 4" from `brain.bringFour` with its reasons; multi-select my four and my two
   leads (defaults from the plan); "Their leads" pickers (any time later too). Bo3 game 2 and 3 show "From game 1"
   facts (Section 8.5) at the top.
3. **Battle**: `ProSwitchBar` at the top. Field strip (`FlowRow` of `PixelFilterChip`s): "Tailwind (you)", "Tailwind
   (them)", "Trick Room", weather chips, terrain chips, screens per side; each chip toggles and shows turns left as text.
   Four active cards (2 x 2 grid; at 320dp one column, theirs first). My card: sprite, name, HP `table14` "142/175" with
   - / + steppers and a number field, status chips "Par", "Brn", Speed stage stepper. Their card: sprite, name, HP percent
   with quick chips 100 / 75 / 50 / 25 / 10 / 0 and a fine stepper (1%), seen item / ability / moves as chips, "Likely:"
   line from the belief, speed range line, status chips, Speed stage stepper, "Mega" button for their stone holders.
   **Log bar** (bottom, above the gesture inset): "Move", "Item", "Ability", "Switch", "Fainted", "Next turn".
   "Move" sheet: pick who (four chips), then the move (their revealed and likely moves first with p', then all learnable
   via search; mine from the build), then the target, then "Crit" / "Missed" toggles, "Done". After my damaging move,
   the target's HP chips appear inline ("Their HP now?"); after theirs, my HP field ("HP lost"). Order: moves are logged
   in the order they happened; the tracker turns each turn's sequence into `Order` observations for every
   (mine, theirs) pair, using the conditions at that moment. Using two different moves without switching emits
   `NotChoiceLocked`; a confirmed item emits `ItemTaken` to the other five; a Mega emits `MegaElsewhere`.
   **Live calcs** card (collapsible, open by default): per pair "Garchomp -> Floette: Earthquake 62-74% (up to 81%) ·
   KO 0%" and "Floette -> Garchomp: Moonblast 48-57% · KO 0%", "You move first: 92% likely". Pro mode shows them as a
   dense table.
   **Turn ideas** card (collapsed by default, "Show turn ideas"): HonestyNote "Ideas, not a simulator. They assume each
   foe uses its strongest likely move on the target it hurts most, and Protects 1 time in 4 when it can. Switches,
   status and most abilities are not counted." Up to 3 ideas: actions line "Garchomp: Rock Slide · Incineroar: Fake Out
   -> Floette", `RiskTag`, up to 3 `ReasonLine`s.
   "End game": result chips "Win" / "Loss" / "Tie", note field, "Save" -> `MatchRecord` (source TRACKER, reveals from
   the beliefs: revealed facts plus the narrowed speed range when its width < 40) via `container.matches`; Bo3 asks
   "Next game" or "End set".
- Undo: an "Undo" button in the log bar removes the last logged event and recomputes.
- Recompute: beliefs are `prior` + fold of observations, on `Dispatchers.Default`, `mapLatest`.

### 8.5 Bo3 notes (PT4)
A set keeps: opponent preview, every observation per opposing species (replayed into game 2's priors), their leads and
brought per game, my notes per game. Game 2 header card "From game 1": per species the seen facts ("Garchomp: Choice
Scarf, Earthquake, Rock Slide · Speed 196-203") and "They led Floette + Incineroar; brought Garchomp, Rillaboom", plus the
game 1 note. HP and field reset; observations do not. The set ends with "End set"; each game is its own `MatchRecord`
with the same `setId`.

### 8.6 Prep screens (PT3)
- **Spread optimizer** (`OPTIMIZER`): header row with my set (from the team slot, else the calc attacker from
  `LastCalc`) and "Change"; goal cards (icon + text, "Must" switch, delete); "Add goal" sheet: "Survive a hit", "KO a
  Pokémon", "Outspeed". Opponents come from "Top threats" (usage `threatSets` rows, their top set) or "Custom" (species,
  item, nature, SP preset chips "Max Atk", "Max SpA", "Bulky", "Custom", move). Survive / KO add hits (1 or 2) and
  "Always" / "15 of 16 rolls" (Survive) or "Guaranteed" / "50% or more" (KO). Outspeed: target from threats (its top
  spread speed), "Max speed" (+nature 32 SP), or a number; mods chips Tailwind, Scarf, Trick Room (underspeed). "Find
  spread" -> up to 3 plan cards: nature + SP line "HP 20 · Atk 32 · Def 6 · Spe 8 (66 of 66)", goal rows with
  `StatusTag` "Met" (check GOOD) / "Missed" (warn BAD) and text, "Leftover to" chips, "Use this spread" (team slot via
  `TeamEditBus`; calc via `calcMatchups`). At most 6 goals ("Remove a goal to add another").
- **Vs the meta** (`MASS_CALC`): my set header; `SegmentedControl` "Top 10" | "Top 20" | "Top 30"; "My hits" |
  "Their hits"; chips "Most common spread" | "Top 3 spreads"; `PixelSwitch` "Count Intimidate". Lazy rows: sprite, name,
  `PercentText` usage; move name, "62-74%", `KoVerdictBadge(compact)`, speed word "Faster 169-155" / "Slower" / "Tie".
  320dp: two lines. Tap -> Calc with that matchup. `SourceLine` at the top.
- **KO odds** (`KO_ODDS`): prefilled from `LastCalc` (attacker, move, defender, field). Turn 1 hits list (each: attacker
  chip, move, "Crit" and "Accuracy" counted per the toggles), "Add partner attack" (species from my teams or calc
  roster, its move), Turn 2 (default "Same as turn 1", editable), toggles "Count crits", "Count accuracy", Intimidate
  stepper 0 / -1 / -2, defender start HP stepper, end-of-turn chips (Leftovers from item, Grassy Terrain, Sand). Result
  card: "KO by end of turn 1: 12.5%" and "by end of turn 2: 87.9%" with `BlockBar`s (spoken), lines "Crits add 4.1%",
  "Misses cost 9.8% (Rock Slide, 90% accuracy)". HonestyNote "Abilities that change damage are not counted."

### 8.7 Replay review (`REPLAY`, PT6)
Input card: text field "Showdown replay link", "Paste", "Read". Fetch with the `fetchPaste` pattern (no redirects,
`replay.pokemonshowdown.com` only, 2 MB cap, cancellable). States: Loading (skeleton), Problem ("Replay not found. It may
be private or deleted." / "Couldn't reach Showdown. Check your connection, then try again." with "Try again" / "That
isn't a Showdown replay link."). Not Champions: WARN line "This isn't a Champions battle. Sets and calcs may not match."
Result: header (format, rating, date, players as "Side 1" / "Side 2" names), "You were:" chips with both names (default
from `showdownName`), "Link my team" (`TeamPickerRow`, optional). Tabs: "Key moments" | "Turns" | "Their sets" |
"Speed". Key moments: rows with turn number, `ReasonLine`-style tone icon and text. Turns: one card per turn, events in
order. Their sets: per opposing Pokémon: seen moves / item / ability ("From open team sheet" tag when `fromSheet`),
"Likely rest" lines from the belief. Speed: the facts list. "Save to match log" (`RANKED_READY`): builds a
`MatchRecord` (source REPLAY, replayId, preview/brought/leads from the log, result from `|win|` for the chosen side,
reveals) and opens it in `MATCH_EDIT` to add a note.

### 8.8 Team sheet (`TEAM_SHEET`, PT9)
Options: `SegmentedControl` "Open sheet" (species, item, ability, moves) | "Full sheet" (+ nature and SP); `PixelSwitch`
"Add cheat sheet page"; optional "Name on sheet" field (local only, not saved). Preview: page 1 rendered to a Bitmap at
screen width (scrollable, pinch-free). Buttons: "Save PDF" (`ActivityResultContracts.CreateDocument("application/pdf")`,
name "<team>.pdf"), "Save image" (PNG of page 1, `CreateDocument("image/png")`), "Share image" (`ACTION_SEND` through a
`FileProvider`: reuse the authority c-share registered; when none is registered at PT9 start, PT9 adds
`androidx.core.content.FileProvider` with authority `app.pokihelp.files` and `res/xml/file_paths.xml` exposing
`cache/share/`).
- PDF: `android.graphics.pdf.PdfDocument` (platform API since 19; minSdk 26; no dependency). A4 595 x 842 pt, 36 pt
  margins, fonts `inter` and `departure_mono` via `Resources.getFont`. Page 1: title, regulation, format, six blocks
  (2 x 3) with sprite (offline file from `SpriteStore` when present, drawn at a whole-number scale with
  `Paint.isFilterBitmap = false`; else the name only), name, item, ability, moves (and nature + SP on the full sheet).
  Page 2 cheat sheet: "Speed tiers" (my six at their speeds, Scarf versions when held, interleaved with the top 20 threats'
  top-spread speeds and their Scarf speed when Scarf share >= 15%, sorted, Tailwind column x2) and "Key calcs" (for each of
  my six: best hit on the top 8 threats and their best hit on it, from `MassCalcs.create()`), footer with the data source
  and date.
- Pure layout (`SheetLayout.kt`: blocks, lines, positions in points) is unit tested; the Canvas renderer is a thin loop.

### 8.9 Ranked (PT7)
- **Match log** (`MATCHES`): header counts "42 matches · 26-16 · 61.9%"; chips "All" / team names; rows: `StatusTag`
  result (Win check GOOD / Loss warn BAD / Tie minus NEUTRAL), date ("Today 14:32"), team name, opponent preview six
  32dp sprites (wrap to 2 rows at 320dp), leads line. Buttons "Add match" (`MATCH_EDIT(new)`), "Stats", "Season goals",
  "Track a battle" (`TRACKER_READY`). Empty: `EmptyState(NoTeams, "No matches yet", "Log a match after you play, or use
  the battle tracker.")`.
- **Match** (`MATCH_EDIT`): result chips, date/time pickers (platform dialogs), team (`TeamPickerRow`), their six
  (`SpriteSlot` + picker), brought / leads multi-select chips for both sides, rating number field, opponent name field
  (hint "Optional. Stays on this phone."), note; "Delete" with confirm. Saves on "Save".
- **Stats** (`MATCH_STATS`): cards per 6.10: Overall, By team, By team version, Worst matchups, Their Pokémon (table: seen,
  W-L, rate), My leads, Their leads. Rates as "61.9% (26-16)".
- **Season goals** (`SEASONS`): current season card: name, "Ends in 12 days" (local dates), goals with `BlockBar`s
  ("Rating 1,540 of 1,700", "Wins 18 of 30", "Win rate 58% of 60% (needs 20 matches, 31 played)"), "Log rating", "Add
  goal" (kinds: Reach rating, Reach rank (text target, done tick), Wins, Matches, Win rate), "New season", history of past
  seasons (collapsed). Store `seasons` (TeamsStore pattern). Default season: name "Season Dec 2026", start today, end the
  last day of this month, editable. Reminder `PixelSwitch` "Weekly reminder" (off by default; on Android 13+ asks
  `POST_NOTIFICATIONS`; denied -> switch back off with "Notifications are off for PokiHelp."). Reminder: `AlarmManager`
  inexact `setAndAllowWhileIdle` for Sundays 18:00 local, receiver re-arms, channel "season_goals"; text "4 days left in
  Season Dec 2026: 12 wins to go." Next-time maths is pure and tested.

### 8.10 Pro mode (PT10)
Settings "Pro mode" switch, line "Denser screens with more numbers. Text and buttons keep their size." When on:
`LocalDenseTokens = ProDense`, no backdrop scenery (PT0), empty states without Bitto art (`EmptyState` reads `LocalProMode`),
`ProSwitchBar`: a `SegmentedControl` "Calc" | "Tiers" | "Tracker" (icons + words) at the top of those three screens
(Tracker only when `TRACKER_READY`), keeping each tool's state. Calc in pro mode: both sides' level-50 stats in one
compact table, the result card as one row (range, badge, speed line) with the 16 rolls always visible, the item strip as a
table. Stat tiers in pro mode: rows at `spriteRowMin` 48dp with 32dp sprites, benchmark columns always visible. All
other screens follow the tokens only.

### 8.11 Pro drills (`DRILLS`, PT8)
Mode chips "Who moves first?", "Does it OHKO?", "Best lead" (Doubles); "Daily drill" and "Practice" buttons. Question
card: sprites, prompt, options as 48dp `PixelButton`s (full width, wrap), after answering: check / warn + "Right" /
"Not quite" and the explanation. Progress "3 of 10". End card: "8 of 10", best score per mode ("Best: 9 of 10"), "Again".
Usage data label shown (`SourceLine` or `SampleTag`).

---

## 9. Storage formats
| Data | Where | Shape | Owner |
|---|---|---|---|
| Usage | `assets/meta/usage.json`, `filesDir/meta/usage.json` | `UsageFile` (5.1) | PT0 read, PT1 write |
| Tournaments | `assets/meta/tournaments.json`, `filesDir/meta/tournaments.json` | `TournamentFile` (5.1) | PT0 read, PT1 write |
| Matches | DataStore `matches`, key `matches_json` | JSON array of `MatchRecord`, newest first | PT0 |
| Tracker session | DataStore `tracker`, key `session_json` | `TrackerSession { id, startedAt, format, teamId, slots, oppPreview, setId, game, setName, games: [GameLog { myBrought, myLeads, oppLeads, oppBrought, turns: [[LoggedEvent]], note, result }], field }`; `LoggedEvent` is a sealed serialisable mirror of `Observation` plus switches, faints, HP and field edits | PT4 |
| Seasons | DataStore `seasons`, key `seasons_json` | `[Season { id, name, start, end (yyyy-MM-dd), goals: [Goal { id, kind, target, label, done }], ratings: [{at, value}], reminder }]` | PT7 |
| Drill scores | DataStore `drills`, keys `best_<MODE>` (int), `daily_<epochDay>_<MODE>` (int) | | PT8 |
| Watch seen | DataStore `watchlist`, key `seen_<teamId>` (long version) | | PT5 |
| Pro prefs | `settings`: `pro_mode` (bool), `showdown_name` (string) | | PT0 |
All JSON stores decode each entry on its own, keep unreadable entries, and never write after a failed read (TeamsStore
pattern). Sizes: usage <= 600 KB, tournaments about 150 KB, 3,000 matches about 2 MB.

---

## 10. Edge cases
- **Data ids**: usage or tournament ids missing from the loaded game data are skipped; screens show what resolves.
  A data update re-resolves at next read.
- **Regulation gap**: usage from the previous regulation is labelled (8.2); M-D-only Pokémon show "No usage data yet"
  on their page and get wide priors in the tracker.
- **No network**: bundled files are used; "Check now" says it couldn't check; replay shows its Problem state.
- **Mega at preview**: their Charizard's prior covers Charizard, Mega X and Mega Y; "Mega" logs fix the form; a Mega
  elsewhere removes the others' Mega sets.
- **Unknown or unusual sets**: floors keep beliefs alive; when the top set's p < 0.2 the card says "Hard to read: many
  sets fit."
- **Contradicting taps**: the user can undo the last log; a belief whose top weight came only from floors shows "These
  logs don't fit any usual set. Check the last one." (sum of raw likelihoods below 1e-6 before renormalising).
- **Speed ties and Trick Room**: ties weigh 0.5; Trick Room flips the order test; priority differences give no speed info.
- **Singles**: one active per side; advisor plans single actions; Fake Out etc. still valid; LEAD drill hidden.
- **Doubles spread**: spread damage observations use x0.75 only when two targets were hit (`spread` flag set by the
  move sheet when the user picked both or the move is spread and both foes were active).
- **Tracker process death**: the session is restored from DataStore on next open ("Battle in progress: Resume / End").
- **Team edited during a battle**: the session keeps its own slots copy.
- **Replay**: private (password) ids accepted; 2 MB cap; turn 0 events (leads, Intimidate) belong to "Start"; forfeits
  ("|-message|X forfeited.") end with that text; ties ("|tie|") give `winner = null`.
- **Match log**: deleted teams keep their records (team name stored); `teamHash` of a team with fewer than 6 slots still
  works (empty slots included).
- **Season dates**: end before start is refused ("End date must be after the start."); reminders skip past seasons.
- **Export**: species without a sprite file print names only; very long move names wrap; CreateDocument cancelled ->
  nothing happens; write failure -> "Couldn't save the file."
- **Pro mode at 320dp / font 1.3**: tokens shrink padding only; tables fall back to two-line rows (same rules as normal).

---

## 11. Tests and performance

### 11.1 Per sub-project
- **PT0**: file parsing and problems (bad schema, share > 1), repository choose-newest, atomic replace, FAILED keeps
  data, 6 h interval; `parseSpread` (valid, bad nature, SP over cap); `topSet` (Mega stone, damaging-move swap,
  notInChampions item skipped); `threatSets` order; `previewGroup`; `movers` thresholds; `brainMetaTeams` order and
  fallback; `MatchLogStore` round trip, bad entry kept, cap; `teamHash` stable and order-sensitive; stubs deterministic;
  `replayIdOf` (with/without scheme, `.json`, `.log`, query, `pw` suffix, wrong host, `replay.pokemonshowdown.com.evil.com`);
  routes; `BrainHubTest` with a meta-teams flow; hub rows by flags.
- **PT2**: prior shapes (form weights, synthetic spreads count, Other item); each observation type with hand-computed
  likelihoods; floors (a wrong tap never empties a belief); Choice exclusion; Mega exclusion; move p' maths; speed of a set
  with Scarf, Tailwind, paralysis, stage, Swift Swim, Unburden; priority table (Prankster, Gale Wings at 100%, Triage,
  Grassy Glide); `Order` in Trick Room; scenario: Garchomp with prior Scarf 40% outspeeding a 180-Speed mon makes Scarf
  > 90%; live matchup KO chance equals hand sum for 2 sets; advisor fixtures: Fake Out offered only on the first turn,
  double-target valued as combined KO, Protect after Protect valued x1/3, spread hitting an Ally penalised unless immune,
  risk labels at thresholds; determinism; table ids exist; `BattleEngines.create` returns `DefaultBattleEngine`.
- **PT3**: `koOdds` equals `koByUse` with crits and accuracy off; crit and miss mixtures against a hand-computed 2-roll
  example; Triple Axel per-hit accuracy; end-of-turn order (sand then Grassy then Leftovers); optimizer: single Outspeed
  equals the closed form; single Survive equals `bulkToSurvive`'s total; Ko equals `powerToKo`; must goals respected;
  nature trade-off fixture (Jolly meets Outspeed but loses Ko); leftover order; 3 distinct plans; timing; mass calc
  weighted KO with 3 spreads; Intimidate toggle; `firstTrue` visibility change compiles only.
- **PT4**: event-to-observation derivation (order pairs from a 4-move turn; `NotChoiceLocked`; `ItemTaken` broadcast);
  undo; Bo3 carry-over replays game 1 observations; session JSON round trip and restore; VM states; save builds a valid
  `MatchRecord`.
- **PT5**: watchlist answers and order; fixes call `brain.weakness` for weak STAB types only (stub brain); usage row
  model (rank, percent text, trend words); movers sections; tournament copy creates a valid team (`validateTeam` no clause
  warnings) with the note and folder; Detail usage view from real data.
- **PT6**: parse the verified replay text (fixture saved under test resources with player names replaced by "Alice" and
  "Bob"): teams, brought, leads, turns, KOs, Mega, items, abilities, `|win|`; `showteam` packed parsing; spread events;
  key moments incl. turning point; speed facts excluding priority and Trick Room; not-Champions flag; match record build.
- **PT7**: stats maths (ties excluded from rate, small-sample tag, worst matchups min 5); version labels by hash with a fake
  history; season goal progress per kind; next reminder time across DST with a fixed zone; store round trips.
- **PT8**: determinism by seed; quotas in OHKO; speed explanation numbers; lead answers equal the stub brain's lead; Singles
  hides LEAD.
- **PT9**: `SheetLayout` positions stay inside margins for 6 long-named Pokémon; cheat sheet order and Scarf rows; open
  vs full sheet fields.
- **PT10**: tokens switch with the preference; switch bar routes; dense calc row text fits 320dp at font 1.3 (fit tests in
  the style of `TitleFitTest`).
- **PT1**: Section 7.5.

### 11.2 Performance (JVM test limits are 3x the device target, Pixel 4a class)
| Operation | Device | JVM limit |
|---|---|---|
| `prior` (1,000 sets) | 5 ms | 15 ms |
| `update` with a damage observation | 15 ms | 45 ms |
| Recompute a belief from 60 observations | 120 ms | 360 ms |
| `matchups` (2 x 2) | 20 ms | 60 ms |
| `turnIdeas` (Doubles) | 60 ms | 180 ms |
| `koOdds` (2 turns, 3 hits each) | 20 ms | 60 ms |
| `optimizeSpread` (6 goals) | 100 ms | 300 ms |
| Mass calc (30 threats, 3 spreads) | 50 ms | 150 ms |
| Replay parse (300 turns) | 50 ms | 150 ms |
| Drill set of 10 | 30 ms | 90 ms |

### 11.3 Device pass (controller, after each merge)
320dp + font 1.3 and a tablet, light and dark, pro mode on and off, TalkBack on the tracker log bar and the Meta tab rows.

---

## 12. Build order, merge order and releases
1. **Before**: the brain programme is merged and 0.13.0 is out.
2. **Wave 0**: PT0 on `pt0-scaffold` from main. Done when the app builds, all tests pass, every flag is false, the brain
   reads meta teams through the flow (still the sample teams, labelled "Sample"), and `BattleApi.kt` and `MassCalcApi.kt`
   match Section 5. Merge.
3. **Wave 1** (six agents, six worktrees from main): PT1, PT2, PT3, PT5, PT8, PT9. Merge order: PT1 -> PT5 -> PT2 -> PT3
   -> PT8 -> PT9. PT1's merge switches the brain to real tournament teams (label "Tournament").
4. **Wave 2** (four agents, from main after wave 1): PT4, PT6, PT7, PT10. Merge order: PT4 -> PT6 -> PT7 -> PT10.
5. API changes: an agent that needs one writes it in its report; the controller decides; `BattleApi.kt` and
   `MassCalcApi.kt` change additively only.
6. **Releases** (each PT sets its flag true in its branch's last commit):
   - **0.14.0 "Real meta"**: PT0, PT1, PT5 (Meta tab with real usage, movers, tournament teams with copy, watchlist;
     real Usage tab on Pokémon pages; the brain's meta check and threats use tournament teams).
   - **0.15.0 "Prep lab"**: PT3, PT8, PT9 (spread optimizer, vs the meta, KO odds, pro drills, team sheet and cheat sheet).
   - **0.16.0 "Battle and ranked"**: PT2, PT4, PT6, PT7, PT10 (battle tracker with set prediction, live calcs, turn
     ideas, Bo3 notes; replay review; match log, stats and season goals; pro mode).
   If a PT is late its flag stays false and the release ships without it.
7. Roadmap: "Release I: Pro tools" lists these three versions; Release D's "Real usage stats in the Meta tab" points to
   0.14.0.

CHANGELOG lines (one per PT), e.g. PT5: "Meta tab: real usage from Showdown ladder stats, who is rising and falling,
top tournament teams you can copy in one tap, and a watchlist of threats your team struggles with." PT4: "Battle
tracker: enter their six, tap what you see each turn, and it narrows their items, abilities and Speed, shows live calcs
and turn ideas, and carries game 1 notes into game 2."

---

## 13. Risks
| Risk | Mitigation |
|---|---|
| Smogon renames formats or stops Champions stats | Format chosen by prefix and newest letter; fallback month; the job fails loudly and the app keeps the last file |
| Reg M-D numbers missing until about 1 January | Previous regulation used and labelled; new Pokémon get wide priors |
| Showdown ladder differs from in-game ranked and tournaments | Source line on every usage screen; tournament teams as a second view; tracker floors and observations override priors fast |
| Limitless format tags unreliable (`CUSTOM`, wrong `M-C`) | Name rule first, then format; teams validated against the current legal roster |
| Limitless rate limit or policy change | 40 calls a week, paced; no key needed; on 429 the job stops without writing |
| Predictions read as certainties | Every guess shows its percent; HonestyNotes on turn ideas and KO odds; "Hard to read" state |
| Tracker too slow to use mid-battle | Order comes from log order (no extra taps); quick HP chips; likely moves first; undo; pro mode density |
| Engine slow on old phones | Top-8 sets for calcs, caps on sets, timing tests with headroom |
| Unmodelled abilities and items skew damage likelihoods | Floors; "Abilities that change damage are not counted" note; multi-hit observations skipped |
| Privacy | No player names in committed files; Showdown and opponent names typed by the user stay on the phone; the app sends no personal data anywhere |
| Data size growth | Caps (120 entries, top-N lists, 600 KB) checked by the pipeline test |
| Merge collisions with 10 branches | PT0 pre-wires every shared file; per-PT ownership; two waves |
| Reminder reliability (inexact alarms, OEM killers) | Inexact weekly reminder is enough for goals; off by default |

---

## 14. Rulings
- Ruling: PT0 scaffold runs first and alone, pre-wiring routes, hooks, flags, entry points and stores — parallel agents then never edit the same file — cost if wrong: one short sequential step.
- Ruling: the programme starts after the brain's 0.13.0 merge and may make small listed edits to brain files (`BrainHub`, `BrainUi`, four copy lines) — the brain's ownership rules ended with its merge, and the brain must use real teams — cost if wrong: a few lines to re-merge if a brain fix lands late.
- Ruling: Smogon chaos stats are the usage source, processed in the pipeline into one small `usage.json` — robots allow it, it has Champions formats with items, abilities, moves, SP spreads and teammates, and the raw files are 12-15 MB each — cost if wrong: switching the parser to another source.
- Ruling: Pikalytics is not used — no licence and no permission — cost if wrong: December shows Reg M-C numbers that Pikalytics already has for M-D.
- Ruling: the usage cutoff is 1630 for both formats — closer to top play than 1500 with more data than 1760 — cost if wrong: one constant.
- Ruling: best-of-3 ladder formats are not used; the main ladder format is — far more battles — cost if wrong: slightly different set shares.
- Ruling: when the current regulation has no stats yet, the newest previous regulation is used and labelled — M-D keeps every M-C Pokémon, so M-C sets are the best prior — cost if wrong: December predictions miss M-D trends.
- Ruling: Megas stay separate usage entries with a `base` link, and team-preview priors fold them in — that is how Smogon counts them, and preview shows the base form — cost if wrong: none.
- Ruling: Checks and Counters from chaos are dropped — empty at high cutoffs, and the app computes counters itself — cost if wrong: one more field later.
- Ruling: Limitless runs in the pipeline only, weekly, paced 7 s apart, no API key — 50 calls per 5 minutes without a key is plenty for 40 calls, and the app then needs no third-party calls — cost if wrong: apply for a key and lower the pace.
- Ruling: a tournament's regulation comes from its name first, then its format field — Reg M-D events are tagged `CUSTOM` or even `M-C` today — cost if wrong: a mis-tagged event slips in; team validation limits the damage.
- Ruling: tournament teams store no player names or ids, only placing and record — the rules keep real names out of committed files — cost if wrong: less credit to players; the standings link gives it.
- Ruling: tournament Stat Points are filled from the most used spread for that species and nature and marked as guessed — Limitless has no SP — cost if wrong: a copied team's SP differ from the player's (said on screen and in the team note).
- Ruling: the brain's meta teams become the top placings of the three biggest recent tournaments (12 teams), live through a Flow — real teams keep the brain's needs-based scoring and equal-weight threats — cost if wrong: threat lists shift each week.
- Ruling: the report's Meta threats list switches to real usage ranks (top 12) when real usage is loaded — the old sample order was a placeholder — cost if wrong: the card changes for users.
- Ruling: the app fetches `usage.json` and `tournaments.json` from the same GitHub raw folder as `champions.json`, URL derived from `DATA_URL` — no new build config field and one update channel — cost if wrong: one new BuildConfig field.
- Ruling: meta files get their own `MetaRepository` copying DataRepository's 40-line pattern rather than generalising DataRepository — DataRepository is shared and tested as is — cost if wrong: two similar classes.
- Ruling: replays are fetched by the app on user request only, from `replay.pokemonshowdown.com/<id>.json`, with the pokepast.es fetch rules — one call per paste, open CORS, no robots rules — cost if wrong: none.
- Ruling: set inference is a factorised usage prior (form x item x ability x spread) with likelihood updates and floors, moves as a separate marginal — chaos stats give marginals only, and floors survive taps that are wrong or unmodelled — cost if wrong: posteriors that are less sharp than a joint model.
- Ruling: spreads outside the top 8 are modelled by 15 synthetic Speed points — Speed is what observations narrow most and it keeps the space small — cost if wrong: unusual bulk spreads read as nearby ones.
- Ruling: HP tolerance is 5 percentage points for their side and 1 HP for ours — the opponent's HP is read off a bar; our own numbers are exact — cost if wrong: slower or overconfident narrowing.
- Ruling: speed order comes from the order the user logs moves in a turn — no extra taps, and order is what players already see — cost if wrong: a user who logs out of order gets floored likelihoods and can undo.
- Ruling: only mine-vs-theirs order pairs are used, and Item Clause and one Mega are applied as broadcast observations — keeps inference per Pokémon — cost if wrong: some team-level information is unused.
- Ruling: the turn advisor is a one-turn heuristic over all action pairs with a fixed foe model, never a search tree, and says so on screen — the owner asked for heuristics and honesty — cost if wrong: weaker ideas in complex positions.
- Ruling: KO odds is a new DP that generalises `koByUse` with miss and crit mixtures and end-of-turn effects, keeping `koByUse` untouched — the calc's verdicts must not change — cost if wrong: two similar functions.
- Ruling: the spread optimizer precomputes per-goal minimal SP (and the HP frontier) per nature effect, then enumerates natures x HP x goal subsets — exact for these goals and well under 300 ms — cost if wrong: none expected.
- Ruling: the mass calc threat set is each threat's most used item, ability, top moves and spread, with an option for the top 3 spreads — simple and explainable — cost if wrong: unusual sets are missed (the tracker covers live play).
- Ruling: drills reuse the calc, usage sets and the brain's lead rating; lead answers say they follow the brain — real scenarios without a hand-written answer key — cost if wrong: a debatable lead answer.
- Ruling: drills are this programme's pro quiz modes; Release E's streaks will count them — avoids two quiz systems — cost if wrong: Release E adapts one enum.
- Ruling: matches live in their own DataStore with per-entry decoding, capped at 3,000 — the TeamsStore pattern is proven and 3,000 matches is about 2 MB — cost if wrong: older matches pruned for heavy users.
- Ruling: team versions in stats are grouped by a content hash and labelled from the brain's history — no extra history store and works for any team — cost if wrong: an edited-then-reverted team groups with its earlier self (which is correct).
- Ruling: season goals are user-defined (name, dates, rating or rank text) — Champions season dates and rank names are not in any verified data — cost if wrong: users type what the game shows.
- Ruling: season reminders use AlarmManager inexact weekly alarms and a notification channel of PT7's own, off by default — no WorkManager dependency is allowed — cost if wrong: a reminder arrives late.
- Ruling: the team sheet PDF uses `android.graphics.pdf.PdfDocument` and saving uses `CreateDocument` — platform APIs, no permission, no dependency — cost if wrong: none.
- Ruling: the PDF draws sprites only from the offline sprite files at whole-number scale without filtering — no network at export time and pixel art stays crisp — cost if wrong: names-only blocks before sprites are downloaded.
- Ruling: Pro mode changes spacing, sprite sizes and chrome only, never text size or touch targets — accessibility rules are hard rules — cost if wrong: less density than some pros want.
- Ruling: quick switching is a switch bar on Calc, Stat tiers and Tracker with saved navigation state — the three tools pros flip between, without a new nav tab — cost if wrong: one more tap to reach other tools.
- Ruling: a "Pro tools" hub and a Home tile, not a sixth bottom tab — the bar is full at five and must fit 320dp — cost if wrong: one more tap.
- Ruling: Release D's "Real usage stats in the Meta tab" is delivered by this programme in 0.14.0 — same data, built once — cost if wrong: Release D's plan loses one item.
- Ruling: wave 2 (tracker, replay, ranked, pro mode) starts after wave 1 merges — the tracker and replay need the real engine and real data to be judged — cost if wrong: about one wave of extra time.
- Ruling: releases 0.14.0 Real meta, 0.15.0 Prep lab, 0.16.0 Battle and ranked, gated by flags — ships value early while work runs in parallel — cost if wrong: features wait behind flags.
