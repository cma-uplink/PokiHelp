# Pro tools PT2: battle engine (set inference, speed reads, live calcs, turn advisor)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` sections 5.7, 6.1-6.4, 10, 11. Branch `pt2-engine`.
No screen and no flag: the last commit swaps `BattleEngines.create` from the stub to `DefaultBattleEngine`.

## Steps (TDD: test first for each pure piece)
1. `core/domain/pro/BattleTables.kt`: Triage / Protect / Choice / speed-control tables, `priorityOf`, the speed of a
   build (`battleSpeed`), the battle form of a set, calc sides for their sets and my Pokémon, the field each side sees.
   Test: `BattleTablesTest` (table ids in the data, Prankster, Gale Wings at 100%, Triage, Grassy Glide, Scarf, Tailwind,
   paralysis, stage, Swift Swim, Unburden).
2. `core/domain/pro/infer/SetPrior.kt`: the factorised prior (forms x items + Other x abilities x spreads + 15 synthetic),
   the no-usage prior, pruning (1e-6, 1,000 sets). Test: prior shapes.
3. `core/domain/pro/infer/DefaultSetInference.kt`: likelihoods per observation with floors, the move marginal, the speed
   range, `evidence` (raw fit, for "these logs don't fit"). Test: each observation with hand-computed likelihoods, floors,
   Choice and Mega exclusion, move p' maths, Order in Trick Room, the Scarf Garchomp scenario.
4. `core/domain/pro/live/LiveMatchups.kt`: per-pair numbers over the top 8 sets. Test: KO chance equals the hand sum.
5. `core/domain/pro/advisor/`: foe model (6.3), candidates, plan values, risk, reasons. Test: advisor fixtures.
6. `core/domain/pro/live/DefaultBattleEngine.kt`; property tests (random beliefs and battles: sums, determinism, no
   throw), performance limits (11.2 JVM column), cancellation.
7. `BattleEngines.kt` one line + factory test; CHANGELOG line.
