# Team brain SP3: weakness drill-down and matchup finder (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-team-brain-design.md` section 7. Flag `WEAKNESS_READY`.
Only files in `feature/teams/weakness/` (plus their tests) change, and `CHANGELOG.md` gets one line.

## Files
- `WeaknessLogic.kt` (pure): multiplier words (`×4 Weak`, `Immune (Levitate)`) and their spoken form, status tone,
  the chip list (team weak types plus the open type), the most exposed member, `applyFix(data, team, fix)` that turns
  a brain fix into a new team plus the snackbar text (and refuses anything that breaks Species or Item Clause), the
  screen state (`weaknessState`: team missing, unknown type, no Pokémon, ready).
- `WeaknessViewModel.kt`: team from the store plus `TeamSaver.pending`, brain from `BrainHub`, `brain.weakness` on
  Default with `mapLatest` and `ensureActive`; the chosen type; `apply(fix)` goes through `TeamEditBus.apply` and emits
  the message. The saved copy flows back through `pending`, so the analysis re-runs by itself.
- `WeaknessScreen.kt`: type chips, "Your team", "Threats that use X" (Sample), "How to fix" (resisters, berries,
  moves and abilities, swaps; up to 3 rows each), the "Browse all Pokémon that resist X" button, a local snackbar host.
- `MatchFinderLogic.kt` (pure): mode and type parsing, `findByMatchup` (modes, Count abilities, sorts).
- `MatchFinderScreen.kt` + its small view model: mode, problem chips (team given), 18 type chips, Count abilities
  switch, sort, a lazy list of `PokemonListRow(owned)` with the multiplier line.

## Tests (TDD, `feature/teams/weakness/`)
Exposure words incl. Levitate and Thick Fat; chips are weak types plus the open one (StubTeamBrain); applyFix for each
kind and its refusals; screen states; finder modes, abilities toggle, owned-first / number / BST sorts; route argument
parsing (comma list, case, unknown types dropped, unknown mode); damage row text from the brain's `ThreatHit`
(Sitrus counted by the brain's KO).
