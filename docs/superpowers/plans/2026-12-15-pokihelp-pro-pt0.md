# PokiHelp pro tools PT0 (scaffold): implementation plan

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` sections 4.1-4.4, 5, 8.0, 8.1, 9, 11.1, 12 step 2.
Branch `pt0-scaffold` from main at 0.12.0. Every flag false; the app looks like 0.12.0. No new dependency, no emulator.

## Tasks (TDD: test, see it fail, implement, see it pass)
1. Meta files: `core/data/meta/MetaFiles.kt` (5.1 shapes, parsers, problem lists); `MetaFilesTest`.
2. Usage sets: `UsageSets.kt` (`parseSpread`, `topSet`, `threatSets`, `previewGroup`, `movers`); `UsageSetsTest`.
3. Brain source: `MetaTeamsSource.kt` (`brainMetaTeams`, copy helpers, `LocalMetaSource`); `MetaTeamsSourceTest`.
4. Repository: `MetaRepository.kt` (DataRepository pattern for two files, `threatIds`, `brainMetaTeams` flow, `metaSource`);
   `MetaRepositoryTest`.
5. Fixtures: `assets/meta/usage.json`, `tournaments.json` (label "Sample", built from the six sample meta teams; three small
   sample tournaments); `MetaAssetsTest`.
6. Match log: `core/data/pro/MatchLog.kt` (TeamsStore pattern, cap 3000, `teamHash`); `MatchLogTest`, `TeamHashTest`.
7. Contracts: `BattleApi.kt` and `MassCalcApi.kt` verbatim; `StubBattleEngine`, `BattleEngines`, `StubMassCalc`, `MassCalcs`;
   `StubBattleEngineTest`, `StubMassCalcTest`.
8. `ReplayLink.kt` + `ReplayLinkTest`; `ProDensity.kt`.
9. UI: `ProIcons.kt` (10 HD glyphs), `ProUi.kt` (SourceLine, RiskTag, HonestyNote, TrendWord, PercentText), `ProHubScreen.kt`
   (rows by flags, `ProHubTest`); one stub per hook (4.3) with its flag.
10. Shared edits (4.2): AppContainer, BrainHub test, BrainUi SampleTag, brain copy lines, Preferences, PokiHelpAppUi routes +
    providers + incoming replay links, CalcScreen, SpeedScreen, TeamEditorScreen, Home, Settings; `RoutesTest` additions.
11. Roadmap "Release I", CHANGELOG, full build and tests, report.
