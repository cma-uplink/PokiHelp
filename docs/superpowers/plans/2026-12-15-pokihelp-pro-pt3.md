# PT3 plan: KO odds, spread optimizer, vs the meta

Branch `pt3-prep`. Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` 5.8, 6.5-6.7, 8.6, 11.

## Engines (`core/domain/pro/prep/`, plain Kotlin, tests first)
1. `KoOdds.kt` (6.5): `koOdds` DP over (HP, Sitrus, Focus Sash, not yet hit). One use = miss mixture, then per hit a crit
   mixture over the calc's own rolls (`damageOf`, normal and `crit = true`). First landed hit uses the first-use rolls, later
   ones the later-use rolls (Multiscale, resist berries), as `koByUse`. End of turn: sand, Grassy heal, Leftovers.
   `critRate` table (ids tested), `oddsHit` builds a hit from a calc side. `koByUse` is not touched.
2. `SpreadOptimizer.kt` (6.6): per goal and nature effect the least SP (Outspeed closed form, Ko by `firstTrue`, Survive
   HP frontier), then natures x HP x goal subsets, leftovers, three distinct plans, result texts from a real recheck.
   `ReverseCalc.firstTrue` becomes `internal`.
3. `DefaultMassCalc.kt` (6.7): move picked on the most common spread, then share-weighted KO over 1 or 3 spreads both ways;
   speed with Scarf. `MassCalcs.create()` returns it.

## Screens (`feature/prep/`)
- `OptimizerScreen`: my set header + Change, goal cards, Add goal sheet (top threats or custom), Find spread, up to 3 plans,
  leftover chips, Use this spread (team slot via `TeamEditBus`; calc via an optional callback).
- `MassCalcScreen`: source line, Top 10/20/30, My hits/Their hits, spreads chips, Count Intimidate, lazy rows, tap -> Calc.
- `KoOddsScreen`: from LastCalc, turn 1 hits + partner, turn 2 same or own, toggles, Intimidate and HP steppers,
  end-of-turn chips, result card with block bars and honest lines.
- Flip `PREP_READY` last.

## Tests
`KoOddsTest`, `SpreadOptimizerTest`, `DefaultMassCalcTest` (test-local usage fixtures), `PrepTextTest` for screen text helpers.
Timing on warm runs with 3x slack over the spec's JVM limits.
