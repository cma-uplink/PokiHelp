# Team brain SP2: the real engine

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-team-brain-design.md`, section 5. API: `BrainApi.kt` (unchanged).

## Goal

Replace `StubTeamBrain` with `DefaultTeamBrain` behind `BrainFactory`. Pure Kotlin, no Android imports, no new dependencies.

## Files (all new, in `core/domain/brain/`)

1. `BrainTables.kt`: curated move, ability and item id tables (Protect, Fake Out, redirection, speed control, field setters and users, setup, awkward moves, resist berries, advised items).
2. `MemberFacts.kt`: `Member` facts for one slot (types, offense, roles, speed sources, cached battlers) and `cleanBuild` (drops moves and abilities the data does not allow, with INFO notes).
3. `Duel.kt`: one-on-one duel value from the existing damage calc and speed order.
4. `Weights.kt`: part maximums, grades, answer levels.
5. `TeamScorer.kt`: the eleven score parts with reasons (spec 5.2 to 5.4), plus a fast no-reasons path for search.
6. `BuildAdvisor.kt`: team needs, move picks, ability, nature and stat points with a speed target (5.6).
7. `ItemAdvisor.kt`: item values, Item Clause, one Mega Stone per team, `assign` for whole teams (5.7).
8. `Checklist.kt`: the nine checklist kinds with fixes (5.8).
9. `GapFiller.kt`: two-pass ranking of owned and not-owned candidates with Species Clause (5.5).
10. `WeaknessAdvisor.kt`: per-type exposure, threat hits with Sitrus, and all five fix kinds (5.9).
11. `BattlePlanner.kt`: bring four, leads, answers per opponent and meta check (5.10).
12. `BestSix.kt`: shortlist, beam search, local swaps, cancellation and progress (5.11).
13. `DefaultTeamBrain.kt`: the `TeamBrain` implementation with caches.

Shared edit: one line in `BrainFactory.kt`.

## Tests (TDD)

- `BrainTablesTest`, `TeamScorerTest` (hand-computed parts), `AdvisorTest` (duels against `findCounters`, speed targets, builds, items), `TeamBrainTest` (every API call, clauses, compact opponent lists, cancellation), `BrainPropertyTest` (200 seeded random legal teams and the spec's JVM time limits).

## Checks

`./gradlew testDebugUnitTest assembleDebug` with 0 failures.
