# Team brain SP5: bring-4 planner and meta check (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-team-brain-design.md` sections 5.12 and 9. Flag `BATTLE_READY`.
Files (all new or SP5-owned, under `feature/battle/`): `BattleLogic.kt`, `PlannerViewModel.kt`, `MetaCheckViewModel.kt`,
`PlannerScreen.kt`, `MetaCheckScreen.kt`; tests in `app/src/test/.../feature/battle/`. No shared-file edits.

## Tasks
1. `BattleLogic.kt` (pure, tested): pick/lead counts and the "Add at least n Pokémon" message; opponent choices under
   Species Clause; sample preset by index (out of range = null); answer tag (Beaten by / Speed tie with / No answer);
   plan view (reasons sorted into Bring / Lead / Leave and attached to members by key part or "Bring X"/"Leave X" text);
   meta matchups sorted Bad, Even, Good and the "2 good, 3 even, 1 bad" summary.
2. `PlannerViewModel` (tested with `StubTeamBrain` and flows): team choice (route id, else first), opponent set/clear/
   clear all, sample load, preset from the route's `meta` index, minimum team size message, recompute on a new brain
   (format change). Runs `bringFour` on `Dispatchers.Default` with `mapLatest` and `ensureActive`.
3. `MetaCheckViewModel` (tested): "Team not found", "No sample teams to check.", too-few message, sorted matchups, summary.
4. Screens: house components only (SectionCard, PixelButton, PixelFilterChip, SpriteSlot, StatusTag, SampleTag,
   ReasonLine, SpeciesPickerSheet, TeamPickerRow, EmptyState, SkeletonBlock); 320dp at font 1.3; 48dp targets.
5. Flip `BATTLE_READY`, CHANGELOG line, report.
