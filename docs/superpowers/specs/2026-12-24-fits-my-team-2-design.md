# "Fits my team" 2.0: Pokémon suggestions that read the team

Owner request (2026-12-24, with a screenshot of the Choose Pokémon sheet sorted by "Fits my team" on a Trick Room team:
Farigiraf, Clawitzer, Meganium, Incineroar, Mega Slowbro): "When suggesting pokemon should also take into consideration
current team u can clearly see my team is slow and trick room u can suggest things that are good and fits my team based of
speed also and type coverage filling the gap and switch ins that take reduced dmg to things that other pokemon on the team
are weak or very weak to and things like that consider all that ... how to make it better by 100x".

Standing rule: the owner takes the recommended option; these are the recommended picks.

## What is wrong today (found in code)

- `TeamScorer.speedScore` (core/domain/brain/TeamScorer.kt) adds speed sources: the best source gives 0.75 × credit and a
  second adds 0.5 × credit, whatever the sources are. On a Trick Room team Icy Wind, Tailwind, Electroweb and Choice Scarf
  still add points, so the top suggestions were Tatsugiri (×3 forms), Spiritomb, Milotic and Persian for "Brings speed
  control: Icy Wind". Under Trick Room, lowering the foe's Speed makes them move first: it works against the team.
- The candidate's own Speed never counts. A base 130 Pokémon fits a Trick Room team as well as a base 30 one.
- Defence: `typeBalance` penalises stacked shared weaknesses, but the picker never names a candidate as a switch-in for
  the types that hit the team.
- Forms of one species (Tatsugiri, -Droopy, -Stretchy) take three rows with identical reasons.

## Goals

1. Speed plan. Work out the team's speed plan from the other five (the slot being filled excluded):
   - `TRICK_ROOM`: a member sets Trick Room (`Role.TRICK_ROOM` / move "trickroom") and at least 2 members are slow
     (`SLOW_BASE_SPEED = 60`, existing).
   - `TAILWIND`: a member sets Tailwind and no Trick Room setter.
   - `NONE` otherwise (also when both setters exist: mixed, keep today's behaviour).
   Under `TRICK_ROOM`:
   - Speed control sources that make the team faster or the foe slower (Tailwind, Icy Wind, Electroweb, Thunder Wave and
     other speed drops, Choice Scarf, priority is unaffected) give no speed-control credit. A second Trick Room setter
     counts as backup speed control (keeps today's 0.5 second-source weight).
   - A candidate with base Speed ≤ `SLOW_BASE_SPEED` gets a "slow fit" credit; one with base Speed ≥ 100 gets a warning
     and no credit. Between: neutral.
   - Reason lines: "Slow: moves first under Trick Room" (good), "Too fast for Trick Room" (warning),
     "Backup Trick Room" (good). Never "Brings speed control: Icy Wind" on a Trick Room team.
   Under `TAILWIND`: the mirror. Base Speed ≥ 80 gets "Fast: makes the most of Tailwind"; a second Tailwind setter is backup;
   Trick Room gives no credit and reads "Trick Room clashes with Tailwind" (warning).
   The team score (`TeamScorer.speedControl`) uses the same plan rules, so the team's own grade agrees with the picker.
2. Switch-ins. For each type that hits 2 or more of the other members super-effectively, or hits any member 4×, a
   candidate that resists or is immune to it (ability immunities the brain already knows, e.g. Levitate, Flash Fire, count)
   earns credit, scaled by how many members it covers. Reason: "Takes Fire and Ground for 3 of your team" (names the top
   two types; the count is members helped). A candidate weak to such a stacked type gets a warning: "Also weak to Ground
   (4 of 6)". Fold this into the type-balance part so points stay in one place.
3. Coverage gaps by name. When the candidate's set hits types nothing on the team hits super-effectively, the reason names
   them: "Hits Electric and Flying, your two gaps" (or "your gap" for one). A STAB move covering the gap counts more than a
   coverage move (weight 1.0 vs 0.6). Replace the vaguer "Hits Flying super effectively" wording.
4. Reasons per row: at most three lines: the two strongest good reasons, then the strongest warning if any (warning style:
   existing WARN tone, not a green tick). Keep today's threat lines ("A second answer to Heatran").
5. One row per species. Forms with the same base species and the same reasons fold into the best-scoring one; the row shows
   "+2 forms" (tapping it lists the forms to pick from). Megas stay their own rows (they are a different pick).
6. Breakdown: tapping the "+7.4" opens a small sheet "Why +7.4" listing the parts that changed with their deltas
   (Speed control +2.1, Type balance +1.8, Coverage +1.5, Meta threats +2.0) from the existing `PartScore` diff.

## Non-goals / later

- Quick filter chips ("Trick Room", "Covers weak spots", "Fills gaps"): later.
- No new data sources, no network calls, no libraries.

## Constraints

- Pure Kotlin brain logic in `core/domain/brain/` with JVM unit tests; the picker UI in `feature/teams/page/`
  (`PokemonPicker.kt`, `PickerSorts.kt`, `PickerFilters.kt`).
- Text rule: one line, shrink to a floor, then ellipsis; one font per row; 48 dp targets; fits 360 dp × 1.3.
- Existing tests that pin old wording or old speed scores are updated, not deleted, with the new expectation explained.
- Performance: the picker scores ~290 candidates; keep it off the main thread as today and no slower than 1.5× today
  (measure with an existing or new JVM benchmark-style test on the owner's team; report numbers).

## Test team (owner's)

Farigiraf (Trick Room), Clawitzer, Meganium, Incineroar, Mega Slowbro, slot 2 empty. Expected: Icy Wind users lose their
speed-control credit; slow Pokémon that resist the team's stacked weaknesses and/or hit Electric or Flying rise; no fast
Tailwind-only Pokémon in the top 10; Tatsugiri appears once with "+2 forms".
