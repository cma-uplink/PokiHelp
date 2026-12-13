# PokiHelp design references

Exported from the PokiHelp design canvas. Every phone screen is 412×915 dp at 1×, in light (`_light`) and dark (`_dark`).

## Which design wins

Two passes of design are in this folder:

- **v2 "Tonal Pro" is the target.** That covers Home, Pokémon detail (Stats, Usage, Counters), Damage Calc, SP Optimizer, Team analysis and `00-design-system/components-v2-pro.png`.
  - Its app shell applies to every screen: a top app bar with search, a Doubles/Singles toggle, an `M-D` regulation chip and a profile button, plus a bottom nav with **Home, Dex, Calc, Teams, Meta**.
- **v1 screens still define their own content and layout.** These are Dex list/grid, Upcoming, the Moves/Abilities/Matchups tabs, the move and ability sheets, the Type tools, Settings, the states and `components-v1.png`.
  - Where a v1 screen shows the old bottom nav (Dex, Types, Calc, Meta, Team) or no top bar, use the v2 shell instead.
  - Type tools move under Dex.
- **Sprites** are shown as placeholder discs tinted with the type color. Real sprites go in those discs. The dashed grey disc on the offline screen is the "not cached yet" placeholder.

## Index

| Folder | Files | Notes |
|---|---|---|
| 00-design-system | components-v1, components-v2-pro | Tokens, type colors, type scale, components |
| 01-home | home | Meta snapshot, quiz, teams, learn |
| 02-pokemon-detail | detail-stats, detail-usage, detail-counters (v2) · detail-moves, detail-abilities, detail-matchups, detail-mega-shiny (v1) · sheet-move, sheet-ability | Tabs: Stats, Usage, Counters, Matchups, Moves, Abilities |
| 03-calc | damage-calc, damage-calc-field-and-combo, sp-optimizer, sp-optimizer-goal-fails | Flagship screens |
| 04-teams | team-analysis, team-analysis-full-scroll | The full-scroll file shows the whole page top to bottom |
| 05-dex | dex-list, dex-grid, upcoming | |
| 06-type-tools | type-chart, coverage-checker, dual-type-defense | |
| 07-settings | settings | |
| 08-coming-soon | calc-placeholder, meta, team-placeholder | Meta is still a placeholder; Calc and Teams are now real screens |
| 09-states | loading, empty-search, offline, data-updated-snackbar | |
