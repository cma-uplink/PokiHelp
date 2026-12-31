# J2: Counters threat builder (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-polish-j-design.md` section 5. Files: `feature/teams/TeamCounters.kt`, `CounterScreen.kt`.

1. Logic (`TeamCounters.kt`): a `Threat` (calc side, moves, Speed). `threatOf(slot)` reads a full build; `defaultThreat` keeps the old
   hard-hitting build, so `findCounters(species)` (team report, brain) is unchanged. `countersAgainst` is the one finder loop.
   `usageItems`, `defaultBuild`, `prefillBuild` (top real set via `topSet`, else the default build), `calcInputsFor` (row to calc).
2. State (`CounterScreen.kt`): the user's choice holds threat, team, build edits, item B, quick-team ids. The build starts as the
   top real set; "Use top set" drops the edits. Compare runs the finder again with item B and pairs rows by slot.
3. UI: threat card with item (most used first, with %), ability chips, nature, SP sheet, moves; Showdown copy/paste in one sheet;
   source line; "Compare 2 items"; verdict rows ("Survives Heat Wave 62.1–73.4% · 2HKO", "OHKOs back with ...", Speed); a tap
   opens the calc with both sides. Help button. Empty state: quick team here, or create one in Teams.
4. Tests: wording, prefill, threat build, compare pairing, calc inputs, quick team.
