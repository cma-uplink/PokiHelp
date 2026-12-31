# PT8 Pro drills: plan

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` 6.8, 8.11, 9 (`drills`), 10, 11.

1. `core/domain/drills/Drills.kt` (pure Kotlin): `DrillMode`, `Drill`, `drillSet(...)`, `dailySeed(epochDay, mode)`.
   - Pool: top 40 `threatSets` (usage) or `teamRoster` with `defaultMoveId` builds (no usage, label "Sample").
   - SPEED: two species, top spread 70% / second 30%, one modifier (none / Tailwind / Trick Room / Scarf / paralysis),
     speeds via `slotStats` + `effectiveSpeed`, order via `orderOf`.
   - OHKO: attacker's most used supported damaging move into the defender's top set through `damageOf`, one hit via
     `koByUse(1)`; immune pairs skipped; Always / Sometimes / Never quotas (3 or 4 each in 10, 50 re-draws).
   - LEAD (Doubles brain only): two tournament teams of six, answer `brain.bringFour(mine, theirs).lead`.
2. `feature/drills/DrillScoreStore.kt`: DataStore `drills`, `best_<MODE>`, `daily_<epochDay>_<MODE>`.
3. `feature/drills/DrillsScreen.kt`: mode chips, Daily drill / Practice, question card, end card, source line.
4. Tests: determinism, quotas, speed explanation numbers, stub-brain lead, Singles hides LEAD, timing, store.
5. Last commit flips `DRILLS_READY` and adds the CHANGELOG line.
