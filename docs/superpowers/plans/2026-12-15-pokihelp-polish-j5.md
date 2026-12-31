# J5 plan: Dex filters, ability and item pages, item icons, global search, Report a problem

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-polish-j-design.md` section 8.

1. Filter chip bar (`DexScreen.kt`, `SearchUi.kt`, `DexViewModel.kt`): replace the 18 type chips and the big "Filters" sheet with one
   chip row: Type (shared `TypeFilterButton` + `TypePickerSheet`, max 2), "+ Stat", "+ Move", "+ Ability", Owned, By matchup.
   Each opens its own small sheet (stat: slim segmented row, at least/at most, number box with - and +; move/ability: focused
   search box and 6 matches). Added filters stay removable chips. Moves tab: Type button (any number) + category chips.
   HelpButton beside the search box. VM: `onTypes(Set)` replaces `onType`.
2. Ability page (`AbilityPage.kt`, route `ability/{id}`): description, Not-in-Champions tag, Champions holders via
   `legalHolders` (now with the slot), Hidden as the row's trailing word, tap opens the Pokémon.
3. Item page (`ItemPage.kt`, route `item/{id}`): HD tile, description, "Who runs it" from real usage only (`realUsage` drops
   Sample), ranked by usage x share, "% of sets", `SourceLine` with month. Hidden with no real data. HelpButton for the %.
4. Item icons: Dex Items rows lead with the team picker's `ItemTile` (HD `ItemIcons`), Mega Stones coloured.
5. Global search (`feature/search/GlobalSearch.kt`, `HomeScreen.kt`): Home's field adds Tools and Teams groups; moves,
   abilities and items open their pages (move page `move/{id}` reuses the Dex move sheet).
6. Report a problem (`feature/settings/ReportProblem.kt`, Settings About): browser link to a new issue on
   cma-uplink/PokiHelp with app version, Android version and device model only.

Tests: DexPagesTest (item users, real-only, share text, stat tokens), GlobalSearchTest, ReportProblemTest, DexListLogicTest updates.
