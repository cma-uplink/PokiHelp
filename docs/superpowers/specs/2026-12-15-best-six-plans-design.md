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
