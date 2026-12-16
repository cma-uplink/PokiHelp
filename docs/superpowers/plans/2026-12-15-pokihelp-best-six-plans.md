# Best 6 plans: plan

Spec: `docs/superpowers/specs/2026-12-15-best-six-plans-design.md`.

1. Engine (test first): `TeamPlan` and `BestSixOptions.plan`/`around`; OVERALL stays byte-identical (`BestSixTodayTest` against a recorded result).
2. `PlanJudge`: per member, bouts with the top threats with the plan up and without it (damage engine, weather and Trick Room/Tailwind turn order), setter value, gain, harm; team fit 0..100; search value = team score with the Meta threats part judged 65% up / 35% down, plus fit x `PLAN_WEIGHT`.
3. `BestSix`: plan builds proposed for the best setters and gainers (setter move forced, setter ability kept), beam seeded from setters so every team keeps one, a not-owned setter only when none is owned, items checked against the plan.
4. `PlanReady` (readiness lines, no damage runs) and `PlanWriter` (fit reason, steps, jobs, compare, watch-outs, all from computed facts).
5. View model: plan choice, remembered plan, readiness off the main thread, plan-named saves. Screen: plan cards (radio group, 2 columns from 360dp), result sections, Change plan, Rebuild sheet.
6. Judge the printed teams from real data (large and 12-Pokémon pools), fix nonsense, measure CPU per plan.
