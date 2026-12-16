# Best 6 for what? (Best 6 plans)

Asked for by the owner: someone with many Pokémon should not get one flat "best 6". They choose what the six should be best at (overall, Trick Room, Tailwind, Sun, Rain, Snow, Sand and similar), the engine still weighs the whole meta, and the result says why these six are the best for that choice.

## 1. Flow
1. Teams, then Best 6, opens a first step titled **"Best 6 for what?"**.
2. A grid of plan cards: icon, name, one plain line, and a readiness line for the user's own Pokémon. **Best overall** is first, marked "Default" and already selected, so one tap on **Build my team** gives today's behaviour.
3. Building runs as today (progress, Cancel). The result has the plan's name in its heading and a **Change plan** button that goes back to step 2 with the choice kept.
4. "Only my Pokémon" stays, on the first step. Changing it updates the readiness lines.
5. "Try again without…" and "Keep and rebuild" keep the chosen plan.

## 2. Plans
| Plan | Card line | Must have | Wants |
|---|---|---|---|
| Best overall | The strongest six for the current meta | nothing | today's scoring, unchanged |
| Trick Room | Slow, hard hitters move first | a Trick Room setter, a second when possible | slow strong attackers, Fake Out or redirection to protect the setter, no need for speed |
| Tailwind | Double your team's Speed | a Tailwind setter | attackers that outspeed the top threats with Tailwind up but not without it |
| Sun, Rain, Sand, Snow | Built around that weather | an ability or move that sets it | Pokémon whose abilities, moves or types gain from it |
| All-out attack | Win before they can set up | nothing | high damage into the top threats, speed, priority |
| Bulky | Outlast the other team | nothing | survives the top threats' hits, recovery, Intimidate and other support |
| Around a Pokémon | Built to help the one you choose | the chosen Pokémon (picker, owned ones first) | today's `mustInclude` search |

Weather benefit comes from the app's own data (abilities such as Chlorophyll, Swift Swim, Sand Rush, Slush Rush and Solar Power, boosted and weakened types, moves whose accuracy or power changes, the Sand and Snow defence boosts). Reuse the tables in `BrainTables.kt` and the damage engine's weather rules; do not write a second set of rules. A plan whose setter does not exist in the current regulation is shown disabled with the reason, never hidden.

## 3. Readiness line
Counted from the user's My Pokémon before they choose, with an icon and words, never colour alone:
- "Ready: 2 setters, 6 that gain from it"
- "Thin: 1 setter, 2 that gain from it"
- "No setter yet: Torkoal or Ninetales would fix it" (best legal setters by the engine's own value)

It must be fast: worked out off the main thread, cards drawn at once and lines filled in. With nothing marked as owned, the lines are left out and today's empty state shows.

## 4. Engine
- `BestSixOptions` gains `plan: TeamPlan = TeamPlan.OVERALL`. With OVERALL the result must be identical to today's for the same input (test it on fixtures).
- A plan does three things. It **adds candidates** (a build proposed for that plan: for example a setter with Trick Room in its moves and a lowering Speed nature; the user's saved build is never edited, and a pick that differs from it says what to change). It **requires** its must-haves: the beam search keeps at least one setter in every full team when one exists. It **scores**: plan fit is added to the normal team score, so the meta matchups, coverage, defence and roles still count and a gimmick team that loses to the top threats does not win.
- Matchups are judged under the plan's field: with the weather up, under Trick Room or Tailwind, and also without it at a lower weight, because it will not always be up.
- Plan weights sit in `Weights.kt` with the others. Same time budget, deterministic order, and the same cancel and progress calls.
- If "Only my Pokémon" is on and the user owns no setter, do not swap in another plan silently. Fill the setter from all Pokémon, marked Not owned, and say it first: "You have no Sun setter. Torkoal is added so the plan works."

## 5. Why these six
The result shows, in this order:
1. **Grade and plan fit:** today's grade, plus "Trick Room fit: Strong / Good / Thin" with one reason.
2. **How this team works:** 3 to 4 short steps in plain words, built from the actual six. Example: "Lead Hatterene and Incineroar. Fake Out protects the turn Trick Room goes up. Then Torkoal moves before 43 of the top 50."
3. **Each Pokémon's job:** a job label on every card (Setter, Backup setter, Attacker, Protects the setter, Covers a weakness, Works without it) and up to 3 reasons with real numbers from the engine.
4. **Compared with your best overall six:** what the plan gains and what it gives up, in at most 3 lines, and who was swapped. Say it plainly when the overall team grades higher.
5. **Watch out for:** up to 3 real weaknesses of the plan, such as opposing weather setters, Taunt on the setter, or too few turns.

Every sentence must come from a computed fact. No filler, no claim the engine did not check. Sample usage data keeps its "Sample" label.

## 6. Saving
"Save as new team" names the team after the plan ("Trick Room 1"). The chosen plan is remembered for next time.

## 7. Quality bar
- Plain words for a casual player; terms the app has a help topic for link to it.
- Icons are the app's own HD pixel art, drawn in code. Reuse the existing weather, Trick Room and Tailwind art if there is any.
- Layout follows `small-brief.md`: two columns of plan cards at 360dp and up, one column at 320dp with large text, rhythm tokens, nothing cut in the middle of a word.
- TalkBack reads each card as one item with its state. Plan choice is a radio group.
- Tests: OVERALL equals today's result; every must-have plan contains a setter whenever one exists; a plan team's fit is at least the overall team's fit for that plan; determinism; budget and cancel; readiness counts; reasons match the facts; one-column and two-column layout rule.

## 8. Play it like a Doubles player (added after the owner's review; overrides sections 4 and 5 where they differ)

The owner, about the first Sun result: "it seems like u just putting things together". They are right. Adding up one-on-one duels does not build a Doubles team. Their example of a plan that makes sense: lead Charizard and Venusaur, Mega Evolve to get the sun, Heat Wave, and Venusaur moves at double Speed.

Evidence from our own tournaments.json (137 top teams, Reg M-D): 28 use Charizardite Y, 0 use Torkoal. Those Charizard run Protect (28), Heat Wave (27), Weather Ball (27), Solar Beam (13). The engine had picked Fire Blast and Air Slash. Venusaur (5): Sludge Bomb and Protect (5), Leaf Storm (4), Sleep Powder (3), Focus Sash (4). Share of all teams with a move: Protect 100%, Fake Out 74%, Tailwind 56%, Trick Room 30%, Helping Hand 25%, Follow Me 13%, Rage Powder 7%.

### 8.1 Openings
A new, separately tested part of the brain plays the first 3 turns of a Doubles battle for a lead pair and its two back Pokémon, against strong foe leads taken from the top tournament teams. Reuse the pro engine's pieces (FoeModel, Odds, TurnAdvisor) where they fit; do not write a second damage path. It must handle:
- **Turn order:** real Speed with items, Tailwind, Trick Room, weather Speed abilities and priority. Mega Evolution happens before moves, so Charizard-Mega-Y's sun already boosts that turn's Heat Wave and, under the current generation's rule that Speed changes count at once, Venusaur's Chlorophyll. Check that rule against Showdown's code before relying on it.
- **Entry effects:** weather and terrain, which side's weather stays, Intimidate, Defiant and Competitive.
- **Support moves as real choices:** Fake Out (first turn out only; blocked by Ghost, Inner Focus, Psychic Terrain, Armor Tail and similar), Follow Me and Rage Powder (who they pull, and who ignores them), Tailwind, Trick Room, Protect, Helping Hand, Wide Guard, Quick Guard, Taunt, Icy Wind and Electroweb, Sleep Powder and Spore, Parting Shot and U-turn, After You.
- **Attacks:** spread moves hit both foes at reduced power, both allies can focus one foe, HP-scaled moves use the HP left, a move that hits the ally counts against itself.
- **The foes act too:** they use their own Fake Out, redirection, Protect, speed control and best attacks, and aim at the setter when that is their best play.

Search my sensible action pairs per turn with a small beam, and keep the line that holds up best against the mix of foe leads, not the best case.

### 8.2 What it decides
- **Leads and back two:** the best opening decides, not the setter's name.
- **Moves in Doubles:** judged by what they do in openings. A spread attack such as Heat Wave is valued for hitting both foes. Nearly every attacker wants Protect. Accuracy counts.
- **Who makes the six:** the search's best few teams are replayed through openings, and the winner is the team with the best openings and matchups together. The support a plan needs (Fake Out, redirection, speed control) earns its place by making openings work, never through a flat bonus.
- **Mega choice:** one Mega per battle, chosen for the plan.

### 8.3 What the player reads
"How this team works" is the winning opening in plain words, with who does what on turns 1 and 2, then what to do when the foe stops it. The shape: "Lead Charizard and Venusaur. Turn 1: Mega Evolve for sun and use Heat Wave; Venusaur now moves first and puts one foe to sleep. If they have Fake Out, Protect Charizard first. Bring Incineroar in when..." Every clause must come from the simulated line. Add one line on the second-best lead and when to use it.

### 8.4 Acceptance
The feature does not ship until all of these hold:
1. A pool with Charizard (Charizardite Y), Venusaur, Torkoal, Whimsicott, Incineroar and Garchomp opens Sun with Charizard, never Torkoal without Trick Room, and Charizard has Heat Wave and Protect.
2. With Trick Room support in the pool, Torkoal with Eruption becomes a real option, and the text says why.
3. Tailwind, Trick Room, Rain, Sand and Snow fixtures each open the way a strong player would. Write the expected line first, then test it.
4. **Benchmark:** give the engine the six of each top tournament team. Its opening score must rank those real teams clearly above random legal teams and above its own old picks, and its chosen sets should overlap strongly with the real ones. Report the numbers and explain the biggest differences. This is a test of the engine only: the app never says "because it is popular".
5. Speed: the openings step runs off the main thread within 2 seconds more on a mid-range phone, can be cancelled, and reports progress.

State the limits on screen in one line: "Played out for 3 turns against common leads. Real opponents can surprise you."

## 9. Analysis, not a game plan (the owner's final scope for 0.13.0; overrides sections 4, 5 and 8 where they differ)

Best 6 and the team builder work as clear analysis: weaknesses, coverage, what the team brings, threats, speed, damage. They never tell the player whom to lead or what to click. The played-out openings of section 8 are parked on branch `b6-opening-parked`.

1. **Jobs build the team.** Each plan, Best overall included, has a blueprint of weighted jobs: its setter; up to three Pokémon that really gain from it; Fake Out; speed control; pivoting (U-turn, Volt Switch, Flip Turn, Parting Shot); Intimidate; redirection; one or two that work without the plan; one Mega. On top come offensive coverage, no pile-up of shared weaknesses without a partner that resists, spread damage, Protect on attackers and the Item Clause. One Pokémon can fill several jobs; no job but the setter is required.
2. **Pairs matter,** from rules and never from popularity: weather with Speed abilities or boosted moves, Fake Out or redirection beside a setter that needs its turn, Intimidate beside a frail partner, a move that hits its own partner beside one that is immune.
3. **Damage is honest.** Duels trade turn by turn with the HP that is left, so without Trick Room a slow Eruption user wins neither a place nor the move on full-HP damage.
4. **The result shows,** as data from the engine: the six with their jobs, "Why these six", a job checklist with icons and words ("Pivot: Incineroar (Parting Shot)", "Missing: redirection"), each Pokémon's reasons, "Compared with your best overall six" and "Watch out for". One line says that matchups are one-on-one estimates.
5. **Acceptance:** the Sun, Rain, Sand, Snow, Trick Room and Tailwind sixes and sets hold up to a strong player; in the Sun fixture Charizard holds Charizardite Y with Heat Wave and Protect, and Torkoal is no attacker; real top teams score clearly above random legal teams on the checklist.
