# Build around a Pokémon + pro team checks: design

Date: 2026-12-25. Owner request: research how top VGC players build teams (cover weaknesses, fill gaps), use it to make
every suggestion more professional and adaptable, and add "build a team around my favourite Pokémon". Owner's standing
rule: no questions, take the recommendation, release with pictures. Calls marked **(call)** are mine.

Research: `scratchpad/research/vgc-teambuilding.md` (Wolfe Glick and Aaron Traylor, vgcguide.com: "How to Pull it all
Together", "How to Win (Sometimes) With Your Favorites"; Pikalytics and PikaChampions Champions guides for Reg M-D;
VantageVGC "How to Build Around a Core"; Victory Road's Champions regulations page). No transcripts of other named pros
were reachable, so the app never quotes or names pros. It says "common VGC practice" at most.

## Intent

A player picks the Pokémon they love. The app builds the strongest team it can around it, and is honest about what that
Pokémon struggles with. This follows Glick's favourites method:
1. List its strengths.
2. Find its place in the format.
3. List its bad matchups and find several answers to each.
4. Build a core around it.

Every team view also checks what pro guides check: every member deals damage, and the team has a plan against Trick Room.
Fits my team gains one more data-driven reason ("Often teamed with …").

## Goals

1. **Build around**: pick one Pokémon (base or Mega form). The app shows:
   - its profile: what it brings, what to watch out for, what partners should bring;
   - a built team of six that includes it, with partners chosen partly for how they support it.
   - Each partner says why it was picked "with <anchor>".
   - The result saves as "Built around <Name>".
2. **Entry points**:
   - the Best 6 screen: a "Build around a Pokémon" row that opens a species picker;
   - the Pokémon page: a "Build a team around it" button at the top of the Stats tab.
3. **Two new team checks** in Summary's "What your team brings":
   - "Every Pokémon attacks";
   - "Answer to Trick Room".
   - The Protect check counts Choice item and Assault Vest holders as not needing Protect.
4. **Fits my team**: a teammates reason, "Often teamed with Garchomp", with a small bonus, from the Smogon teammates
   data (the live data has none). It is never shown when there is no data.

## Non-goals (future list, not this release)

Bring-4/lead table, "any 4 of 6" robustness score, SP benchmark presets (survives X / outspeeds Y), change-one-slot journal,
archetype picker, Bo1/Bo3 toggle.

## Anti-goals

- Presenting heuristics as rules or quoting pros.
- A build-around that ignores the anchor's own needs. For example, it must not pair a slow anchor with a team that has no
  Trick Room or other speed control when one is available.
- Slower than Best 6 today: same budget, 1500 ms after precompute.
- Any new library.
- Breaking the text rules, which still hold:
  - one line, shrink to a floor, then ellipsis;
  - 48 dp touch targets;
  - one gold action per screen state;
  - compact look: section labels, help behind "?".

## Constraints

- Engine: `core/domain/brain`. Best 6 already supports `mustInclude` (BestSix.kt:100/125/133/158).
- Max one Mega per team stays (fits :130). The Item Clause stays.
- Data sources keep their labels. Live Champions data drives usage and Smogon is the fallback. The teammates reason exists
  only when the Smogon file supplies teammates.
- `${AppIdentity.APP_NAME}`, CRLF working tree, JUnit4 JVM tests, and the 360 dp × 1.3 fit rule.

## Approaches considered

1. **A new engine mode inside Best 6 (chosen).** Add `anchor` to `BestSixOptions`. The beam and local search maximise
   `score.total + ANCHOR_WEIGHT × support(team, anchor)`. The shown grade stays the plain TeamScorer grade.
   - Pros: reuses the search, the budget and the item assignment.
   - Pros: the anchor stays in (mustInclude), and partners are pulled toward covering it.
2. **Slot-by-slot fillGaps from a one-Pokémon team.** Simple, but greedy: five sequential picks miss combinations that
   beam search finds, and it takes five times the time.
3. **A curated archetype template per anchor.** Needs hand data per species. It goes stale every regulation and cannot
   cover 288 species.

## Design

### Engine (core/domain/brain)

- `BestSixOptions.anchor: String? = null`: a species id. The engine treats it as included in `mustInclude`. A Mega form id
  maps to its base species plus a required Mega Stone (`AnchorTarget(speciesId, megaStone: String?)`). The stone is fixed
  for the anchor in `ItemAdvisor.assign`, the way owned-build items are fixed, so no other Mega Stone is assigned.
- `support(team, anchor)` in 0..1, as a pure function in a new `AnchorSupport.kt` with tests. Weights are my **(call)**:
  - **0.40 cover**: for each type the anchor is weak to (2× or 4×), 1 if at least one partner resists or is immune
    (≤ 0.5×), else 0. Average over the anchor's weak types; 1 if it has none.
  - **0.35 roles**: the share of the anchor's *needs* that partners bring.
    - Needs: Fake Out, Intimidate, redirection (Follow Me / Rage Powder), and speed control that fits the plan below.
    - A need the anchor brings itself doesn't count.
  - **0.25 plan**:
    - Anchor base Speed ≤ 60: 1 if the team's `speedPlan` is TRICK_ROOM, 0.5 if it has any speed control, else 0.
    - Anchor base Speed ≥ 100: 1 unless the plan is TRICK_ROOM (0).
    - Otherwise: 1 if there is any speed control.
- `ANCHOR_WEIGHT = 10` points **(call)**. Tests pin direction, not exact team picks.
- `TeamBrain.anchorProfile(speciesId): AnchorProfile?` returns:
  - `strengths: List<Reason>` (GOOD, max 4):
    - roles it brings (Fake Out, Intimidate, Tailwind, Trick Room, redirection, spread, priority);
    - its usage place ("#3 in use", when known);
    - speed tier ("Faster than most", base Speed ≥ 100; "Slow: suits Trick Room", ≤ 60);
    - STAB types that hit the top threats super effectively.
  - `limits: List<Reason>` (WARN, max 4):
    - "Weak to Ice ×4" and "Weak to Fairy, Ice and Dragon";
    - top threats it loses to, from duels against `BrainThreats` ("Loses to Kingambit and Sneasler");
    - "Needs a Mega Stone, so no other item", for Mega anchors.
  - `needs: List<String>`: role words in priority order, such as "Trick Room or Tailwind", "Fake Out", "Covers Ice".
  - `megaStone: String?` and `speciesId`.
- `MemberPick.anchorReasons: List<Reason> = emptyList()` (max 2, GOOD) is filled for partners when there is an anchor:
  - "Covers its Ice weakness" (resists or is immune to an anchor weakness);
  - "Brings Fake Out" (a role in needs);
  - "Sets Trick Room for it" (TR setter with a slow anchor);
  - "Sets Tailwind for it" (fast or mid anchor, Tailwind plan).
- Anchor build: an owned build is kept as saved. Otherwise it is proposed with team context after the search (existing
  PROPOSED path), with the Mega Stone forced when the anchor is a Mega.

### Teams UI (feature/teams/brainui + routes)

- Route: `Routes.BEST_SIX` takes an optional `around` species id **(call: same screen, one more mode)**. With an anchor,
  the title is "Build around".
- Build-around idle state (compact look):
  1. Anchor row: sprite, name, type chips, and a "Change" text action that opens the species picker.
  2. Section **WHAT IT BRINGS**: strengths, one line each (ReasonLine, oneLine).
  3. Section **WATCH OUT FOR**: limits.
  4. Section **PARTNERS SHOULD BRING**: needs, joined in one line.
  5. "Only my Pokémon" switch (hidden when nothing is marked, as in 0.26.1).
  6. Gold bar: "Build team".
  7. Help "?" text: "Picks partners that cover its weak spots and bring what it lacks, using common VGC team-building
     practice. These are guides, not rules."
- Done: the existing result card and member cards. A partner card shows its `anchorReasons` first. The anchor's card shows
  "Your pick". The bar has Save team / Build again, then Open team once saved (0.26.1 behaviour).
  - Saved name: "Built around <Name>" **(call)**.
- Best 6 idle (no anchor): a row under the switch, "Build around a Pokémon", with a chevron and the teams icon. It opens a
  species picker sheet listing the legal roster with search, by reusing an existing species picker. Picking sets the anchor
  on the same screen.
- Picker for Change and Best 6: the same sheet.

### Pokémon page (feature/dex)

- Stats tab, first item: a secondary button "Build a team around it" with the teams icon, full width. It navigates to
  Best 6 with `around = species id`. A Mega form passes its own id, which the engine maps.
- The header keeps its four icons. A fifth won't fit 360 dp with the title.

### Team checks (feature/teams/page/TeamJobs.kt)

- "Every Pokémon attacks":
  - DONE when every member has at least one damaging move;
  - MISSING (BAD tone) "<Name> has no attacking move" (or "<A> and <B> have no attacking move");
  - not shown until 6 are filled.
- "Answer to Trick Room":
  - DONE: any member has Taunt, Imprison or Trick Room, or at least 2 members have base Speed ≤ 60;
  - PARTLY: exactly one such slow member, or only Roar / Whirlwind / Encore / Fake Out users;
  - MISSING: none of these.
  - Line: "Taunt: Whimsicott", the same line style as the other jobs.
  - Singles: hidden (Trick Room matters less there) **(call)**.
- Protect: members holding a Choice item or Assault Vest count as covered. The line says "Choice and Assault Vest holders
  don't need it" when that applies.
- Fits my team needs no new needMet lines for these checks in this release.

### Fits my team teammates reason (feature/teams/page/PickerSorts.kt)

- Data: Smogon `UsageMon.teammates` (top-10 species ids) for the current format. Not in SlotUsage today.
- A candidate pairs with a team member when the candidate's teammates list holds that member, or the member's list holds
  the candidate.
- Bonus: `min(1.0, 0.5 × pairs)` points, added to the gain.
- Reason (GOOD, lowest priority, so it shows only when a good line is free): "Often teamed with Garchomp" or
  "… with Garchomp and Rillaboom".
- With only live data (no Smogon teammates), it is neither shown nor scored.

## Review focus (what tests must pin)

1. A Mega form anchor: the team holds that Mega Stone on the anchor and no other Mega Stone.
2. A slow anchor (base Speed ≤ 60) with Trick Room setters available: the result includes a TR setter, and support scores
   higher than the same team without one.
3. An anchor weak to Ice ×4: some partner resists Ice when available. `anchorReasons` names it.
4. The anchor is never swapped out by local search, and an owned anchor build is kept as saved.
5. "Every Pokémon attacks" and "Answer to Trick Room" statuses at their boundaries (0, 1, 2 slow members; Taunt).
6. The teammates reason is absent without Smogon teammates data.
7. The Build-around screen fits 360 dp at 1.3× font, with one gold action per state.

## Left to the builder

Exact copy within the rules above; the species picker reused; layout spacing; the order of strengths; test species.
