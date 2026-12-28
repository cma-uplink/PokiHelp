# Smarter team engines: design

Date: 2026-12-28. Owner request: "what else can be added changed tweaked to make vs meta, best 6, build around all that better", then "do everything" on the ten ideas. The owner's standing approval (2026-12-23) covers this design; calls made on their behalf are marked **Call**.

## Why

Every engine judges a team from one-on-one duels added together (`Duel.kt`, `TeamScorer.kt`). VGC is 2v2 with four of six brought. A pick can win many duels and still fit badly beside its partners. The owner has rejected such picks before: "Most of what u are suggesting still dont make sense".

## What exists today

- `TeamScorer` totals 16 parts. Meta threats (26 points) uses duels against the Top N. Top teams (10 points) already takes the best four of six against each tournament team, again from duels.
- Each threat is one set: its first build in `BrainThreats.slots`.
- `BattlePlanner` picks bring 4 and leads from duel cells plus fixed bonuses.
- `TeamSearch` runs up to 9,000 full scores in 6 seconds. `BestTeam.alternatives` holds other cores.
- The match log (`MatchLog.kt`) stores results, previews, leads and who was brought. No engine reads it.

## Goals

1. Teams are judged on how pairs play together, on who really gets brought, on more than one foe set, and on what happens when the plan fails.
2. Results say more: distinct Best 6 choices, worst matchups first with a fix, and an answer to "why not this one?".
3. Suggestions learn from the owner's games and rejections.

## Non-goals

- A full battle simulator, switching AI or win-rate prediction. The app never shows a predicted win percentage.
- New libraries, network sources or accounts.
- Ads or billing.

## What would make this a failure

- Two screens showing different scores or grades for the same team.
- Slower screens: Best 6 stays inside its current time budget, and the team Summary shows its score as fast as today.
- A reason line that is not backed by a calculation, or an estimate presented as real data.
- Suggestions that break the mechanics rules, the speed plan or set coherence (`setProblems`).

## Approaches

1. **Full pair simulation for every team scored.** Most faithful. Far too slow: thousands of teams per search.
2. **Pair play as the last judge (chosen).** The search shortlists on today's score, then the leaders get the pair score. Every number shown to the user includes it, so screens agree.
3. **More fixed bonuses for good pairs.** Cheap, but it is the pasted-on reasoning the owner rejected.

## Release 1 (0.48.0): the judge

### Pair play (idea 1)

New `PairBattle.kt`: a deterministic 2v2 over three turns.

- State: each side's HP share, turn order, Trick Room, Tailwind, weather, terrain, screens, Intimidate, Fake Out availability, Protect use, Focus Sash and Sitrus Berry.
- Damage comes from the existing calc, precomputed per attacker, target and move, then cached. Turns only read the table.
- Each side picks its best joint action from: attack a target, spread move, Fake Out, Protect, redirection, set the speed mode, Taunt or Encore. Accuracy counts as expected damage. Priority blockers and Fake Out immunities follow the existing mechanics helpers.
- Value 0 to 1: the share of HP and Pokémon left on each side, plus who holds speed control after turn 3.
- Foe leads: we have no lead data for tournament teams. Use each team's two likeliest pairs from `BattlePlanner`'s lead value and call them "likely leads" in the text.

New score part **Pair play**: the mean value of the team's best lead against each top team's likely leads. Its points come out of Top teams, Turn-1 support and Spread moves, which it partly measures. The exact split is swept on `ScoreCalibrationTest` at Top 10, 20 and 50.

`BattlePlanner` picks leads by pair value too, so Bring 4, Game plan, Meta check and the score agree.

### Bring 4 (idea 2)

Bring 4 is already part of the score. Added: how often each member is in the best four against the top teams. A member brought to under 15% of them is flagged "Rarely brought: 1 of 20 top teams" and costs points in Top teams. Improve and Check gaps treat that slot as the first one to swap, except a locked member or the only speed setter.

### More than one foe set (idea 3)

- Each threat gets up to two more variants from its usage row: its top set with another item that at least 15% of sets hold and that changes play (Choice items, Focus Sash, Assault Vest, Life Orb, a resist Berry, Covert Cloak), or a second Mega form.
- Item shares are independent of the other choices, so a variant is the top set with that item. The text says "with Choice Scarf (22% of sets)", never "their Scarf set".
- A duel cell becomes the share-weighted mean. Vs meta and Matchups show "Beats 80% of its sets" with the item that turns it.

### Plan B (idea 4)

For a team with a Trick Room or Tailwind plan, the judge also scores its best four with the plan stopped: the setter KO'd or Taunted on turn 1. The drop costs Speed control points and gives one line, such as "If Farigiraf is Taunted: Kingambit and Rillaboom still beat 11 of the top 20". Armor Tail, Mental Herb, a second setter and strong priority soften it only through the real mechanics.

### Gate for release 1

- Real top teams still score above random teams by at least today's margin at Top 10, 20 and 50.
- The owner's team changes only for reasons its own lines name.
- `VgcSanityTest` and the mechanics tests pass unchanged. New tests cover double targeting, Fake Out plus set-up, redirection, Protect, spread damage and Trick Room order.
- If pair play cannot meet the calibration margin at any split, it ships as a reason and a tie-breaker with 0 points, and the release notes say so.

## Release 2 (0.49.0): the results

### Best 6: three teams (idea 5)

Three cards: **Safest** (best worst matchup), **Strongest** (highest score) and **Different** (the best team that shares at most three Pokémon with Strongest and leans on less-used Pokémon). Each shows its grade and its worst matchup. When two would be the same team, show fewer cards.

### Build around: how to play it (idea 6)

One compact row, "Play it as": Auto, Sweep late, Lead hard, Support. It sets the anchor's role, its set, the partners' needs and which positions the pair judge tries it in (back, lead). A choice that does not suit the anchor stays pickable with a short warning. Step by step uses the same choice. **Call:** Auto is the default.

### Vs meta: worst first (idea 7)

Meta check and the Threats tab sort by worst matchup, weighted by usage. Each bad matchup offers one fix from the existing Improve and Check gaps rules, with what it costs elsewhere: "Heatran: Flash Cannon over Protect. Fixes Sylveon; you lose Protect". When nothing helps, say so.

### Why not this one? (idea 8)

A row under the picks in Best 6, Build around, Improve and slot picks. Pick any Pokémon and see the best team or slot result with it: score before and after, what it wins, what it loses, and the first rule it broke if it was never allowed ("Second Mega", "Too fast for your Trick Room"). A button uses it anyway.

## Release 3 (0.50.0): yours

### Learn from the match log (idea 9)

- For each foe species seen in at least 3 logged games in the current format, compare the loss rate with it present to the overall loss rate, smoothed toward the overall rate. Its usage weight is multiplied by 1 to 2. It never lowers a weight.
- Needs 10 logged games. Only the last 60 days count.
- A foe outside the Top N that beats the owner often is added to the scored foes.
- One switch, "Learn from my games", on by default (**Call**), beside Top N. A line names the effect: "Your games: Sneasler counts 1.6×". The same weights apply to every engine and to the score, so screens agree.
- All of it stays on the phone.

### Say no once (idea 10)

- "Don't suggest" on any suggested Pokémon, move or item (long-press and overflow). It applies to every engine, for this team or everywhere.
- Settings › Suggestions lists the blocked entries, with remove and clear. A blocked Pokémon can still be added by hand. Undo shows right after blocking.
- Included in backups.
- When blocks leave fewer than six legal picks, the engine says which blocks to lift.

## Rules for every part

- One judge: `TeamScorer` and `gradeOf` produce every shown score. Search shortlists may use the cheap score, but never display it.
- Every proposed set passes `setProblems` from 0.47.3.
- Wording is professional and short. Help sits behind the "?". Compact rows, one gold action, 48 dp targets, no sideways scrolling.
- Live Champions data first, Smogon as the labelled fallback.
- Release gate: full tests, lint, goldens, an R8 release build smoke-tested on the emulator, then tag.

## Left to the builder

The turn policy's internals, cache sizes, the calibrated point split and golden layouts.
