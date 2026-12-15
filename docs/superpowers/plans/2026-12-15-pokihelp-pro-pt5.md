# PT5 plan: Meta tab, tournament screen, watchlist, Pokémon page Usage tab

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` (4.3 P1/P2, 4.5 PT5, 6.11, 8.0, 8.2, 8.3, 10, 11).
Data: real `usage.json` (about 100 entries per format, Reg M-C, six trend months) and `tournaments.json` (18 events, top 7-8).

## Files (all new unless marked)
- `feature/meta/MetaLogic.kt`: pure models. Usage rows (rank, name, sprite, share, trend, mover), search filter, mover
  sections, regulation and compare notes, date and record words, tournament summaries, tournament team -> `Team` copy.
- `feature/meta/Watchlist.kt`: candidates (rising + new + top 12, each `topSet`), answers (the counter finder's duel with
  the usage build), watchlist order and cut, answer words, fix types and fix groups (`brain.weakness` for weak STAB types).
- `feature/meta/WatchlistStore.kt`: DataStore `watchlist`, `seen_<teamId>` (version) and `seen_ids_<teamId>`.
- `feature/meta/MetaViewModel.kt`: meta files + format + teams + brain -> screen state; Check now; copy; fixes.
- `feature/meta/MetaUi.kt`: shared rows (usage row, share row, sparkline, header card, tournament team row).
- `feature/meta/MetaScreen.kt` (stub replaced): tabs Usage | Movers | Teams | Watchlist.
- `feature/meta/WatchlistUi.kt`: watchlist tab and fixes sheet.
- `feature/meta/TournamentScreen.kt` (stub replaced).
- Edits: `feature/dex/DetailLogic.kt` (`UsageView` from real data, open-on-Usage request), `DetailTabs.kt` (`UsageTab`,
  `CountersTab`), `DetailScreen.kt` (meta flow, `onOpenCounters`), `DetailViewModel.kt`, `DetailPreviewData.kt`,
  `PokiHelpAppUi.kt` (one line: `onOpenCounters`).

## Tests (plain JVM, test-local fixtures, never the bundled assets)
- `MetaLogicTest`: usage rows (rank order, unknown ids skipped, percent and trend words, Mega names), filter, mover
  sections, notes, dates, records, tournament copy is a valid team (`validateTeam` no clause warnings) with note and folder.
- `WatchlistTest`: candidates, answers threshold and order (injected answers), fix groups call `weakness` only for weak STAB
  types (counting stub brain), real-data duel sanity, seen/new logic.
- `DetailLogicTest` / `DetailViewModelTest`: usage view from a fixture file, missing species, tournament presence.

## Order
1. Logic + tests. 2. ViewModel + store. 3. UI. 4. Detail tab. 5. Build, all tests, merge `pt0-scaffold`/`origin/main`,
flip `META_READY`, CHANGELOG, report.
