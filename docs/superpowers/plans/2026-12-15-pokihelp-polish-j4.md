# J4: type chart and matchup finder (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-polish-j-design.md` section 7. Files: `feature/typechart/*`,
`feature/teams/weakness/MatchFinderScreen.kt`, `MatchFinderLogic.kt`.

## Type chart
1. Logic (tested): `gridColumns` (picker columns from the widest name), `defendWord`, `typeAbbr`, `rowSummary`,
   `columnSummary`, neutral-safe `attackWord`.
2. `MultiplierBadge.kt`: one HD multiplier badge (pixel numerals, fixed colour per multiplier) shared by both screens.
3. Screen, one LazyColumn:
   - Defending/Attacking switch and a HelpButton.
   - A measured type grid (columns from the widest name, so no name is ever cut). Picked tiles are full colour,
     pressed in, with a check badge.
   - One results card with rows ×4 / ×2 / ½ / ¼ / ×0: badge, word and count, type chips.
   - The 18×18 matrix. The column axis and a readout sit in a sticky header. Every row shares one horizontal
     ScrollState, so the row axis stays put while the cells pan.
   - Tapping a cell, row or column traces it: everything else is dimmed and the readout explains the result.

## Matchup finder
1. Logic (tested): `FinderRow.changed` (the types the ability changed), `finderReason` ("Levitate: immune to
   Ground"), `groupFinderRows` (resist and immune: best first; weak: ×4 first), `ownedFirst` in place of the 3-way
   sort, `modePhrase`, `typesPhrase`.
2. Screen:
   - The sentence "Show Pokémon that [resist] [Fire and Water]". The blanks open an ActionSheet and the
     TypePickerSheet (max 4).
   - The team's weak types as quick picks.
   - "Owned first" and "Count abilities" chips.
   - Results in groups, each under a sticky header with a badge and a count. Each row has a badge and its reason.
   - The route arguments are unchanged.
