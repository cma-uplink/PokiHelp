# PokiHelp: Release B, battle tools

## Why

Release B is the set of battle tools the user picked on 2026-12-14 (`docs/roadmap.md`, "Release B: battle tools"). The list is the user's; this spec decides how each one works and where it lives. Nothing is added beyond that list, and nothing on it is dropped.

| Roadmap item | Where it lives | Section |
|---|---|---|
| Special moves support: the 23 moves marked "Not supported yet" | Damage engine and the Calc's Damage tab | 1 |
| Saved calcs and history | Calc, new "Saved" tab and a Save button | 2 |
| Field presets: Trick Room, Sun, Rain, Tailwind and so on | Calc, a preset row on the Field card | 3 |
| Side-by-side compare of two moves or two attackers | Calc, a Compare button and a compare card | 4 |
| Reverse calc: the Stat Points needed to survive a hit, or to OHKO | Calc, new "Reverse calc" tab | 5 |
| Speed check against your team, with Tailwind, Trick Room, Scarf and paralysis toggles | Stat tiers screen, new "My team" mode | 6 |
| Counter finder: who on your team beats a given Pokémon | New Counters screen, opened from the Calc tools row and the team report | 7 |
| Team weakness report: shared weaknesses, coverage gaps and meta threats | Team editor, Overview tab | 8 |

## Binding rules

- No new dependency. No Hilt, no Room, no dynamic colour.
- The existing 14-bit HD pixel design system only: stair-cut shapes, no rounded corners, no blurred elevation, Departure Mono labels, Inter titles and body, 1dp `PixelLines`. Use the house components (`PixelButton`, `PixelIconButton`, `PixelFilterChip`, `SegmentedControl`, `SectionCard`, `PixelCard`, `PixelText`, `SpriteSlot`, `KoVerdictBadge`, `TypeChip`, `EmptyState`, `PixelBottomSheet`, `SkeletonBlock`) before any Material widget.
- Accessibility: AA contrast, 48dp touch targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion versions of any animation (reuse `pokiExpandEnter`/`pokiExpandExit`, which already have them; add no new animation).
- Professional and compact: no truncation and no mid-word breaks at 411dp/font 1.0 and 320dp/font 1.3, in light and dark, with the nav rail and in landscape.
- Responsive and safe-area aware: new screens sit inside the existing shell (which applies the insets) and use `screenPadding()`; lists end with bottom padding so the last row clears the gesture bar.
- Offline-first: every tool works with no network. All inputs are the bundled or cached `champions.json`, the saved teams and local DataStore.
- Game logic matches Showdown's Gen 9 damage formula as used by Champions, as the engine already does. New rules follow Showdown's `sim/battle-actions.ts` and `data/moves.ts` handlers named in section 1.
- Any sample data shows a "Sample" label.
- Tests are never deleted. A test that pins old behaviour (for example "Foul Play is unsupported") is updated to the new behaviour.

## 1. Special moves

`CalcLogic.kt` lists 23 move ids in `FORMULA_MOVES` and marks them "Not supported yet". All 23 become supported. (`psystrike` and `secretsword` are not in today's data; they are supported anyway, so an over-the-air data update that adds them just works.) Moves with base power 0 (Low Kick, Heavy Slam, Seismic Toss, Super Fang and the other 22 in today's data) are not part of the 23 and stay "Not supported yet".

The rules live in a new `core/domain/damage/SpecialMoves.kt` and in `calcDamage`, so every tool (calc, compare, reverse calc, counters, report) gets them.

| Moves | Rule (Showdown) |
|---|---|
| Body Press | Uses the user's Defense and Defense stages in place of Attack (`overrideOffensiveStat: 'def'`). Attack modifiers still apply and Defense modifiers on the user do not: `getDamage` in `sim/battle-actions.ts` reads Def, then resets `attackStat` to `atk` by category before `runEvent('Modify' + statTable[attackStat])`, so `ModifyAtk` runs. Choice Band boosts it; Eviolite and Snow's Ice Defense boost on the user do not. Intimidate (Attack −1) does not change it. |
| Foul Play | Uses the target's Attack and the target's Attack stages (`overrideOffensivePokemon: 'target'`). The user's Choice Band, burn and crit rules still apply. |
| Psyshock (and Psystrike, Secret Sword) | Special, but hits the target's Defense (`overrideDefensiveStat: 'def'`). Light Screen applies (category). Sand's Rock Sp. Def boost does not; Snow's Ice Defense boost does. |
| Facade | Base power ×2 (chained, `onBasePower`) when the user has a status. The calc's only status is Burn, so Burned doubles it. Burn already doesn't halve Facade. |
| Weather Ball | Sun: Fire, Rain: Water, Sand: Rock, Snow: Ice, and base power ×2 (`move.basePower *= 2`). |
| Terrain Pulse | If the user is grounded and a terrain is up: Electric, Grass, Psychic or Fairy, and base power ×2. |
| Rising Voltage | Base power ×2 in Electric Terrain when the target is grounded (`basePowerCallback`). |
| Expanding Force | In Psychic Terrain with a grounded user: base power ×1.5 (chained) and it hits both foes (spread ×0.75 in Doubles). |
| Multi-hit (13 moves) | Each hit is its own damage roll; KO chance counts every hit, with Sitrus able to activate between hits. Hit counts below. |

Base power modifiers chain in Showdown's priority order: Helping Hand (priority 10), then terrain (6), then the move's own modifier (0). Accuracy is not modelled, as today: every hit lands.

| Move | Hits | Default |
|---|---|---|
| Double Hit, Dual Wingbeat, Dragon Darts, Twin Beam | 2 | 2 |
| Triple Axel (20, 40, 60 BP) | 1–3 | 3 |
| Population Bomb | 1–10 | 10 |
| Scale Shot, Bullet Seed, Rock Blast, Icicle Spear, Pin Missile, Bone Rush, Water Shuriken | 2–5 | 3 |

The defaults match the Smogon damage calculator (fixed moves at their count, multi-accuracy moves at their maximum, 2–5 moves at 3). Dragon Darts counts both darts on the one target.

**Damage and KO.** A move's result is a `MoveDamage`: one `DamageResult` per hit. The shown range is the sum of the per-hit minimums to the sum of the per-hit maximums. The KO chance is exact. A dynamic program over remaining HP (as today) runs every hit of every use, so "2HKO" means two uses of the move. Probabilities are kept as doubles, which are exact for the existing single-hit cases (powers of 1/16). A KO chance within 1e-9 of 1 reads as guaranteed.

**On screen.** Variable-hit moves get a "Hits" stepper on the attacker card. The rolls list shows each hit's 16 rolls ("Hit 1", "Hit 2"…), or one list when every hit is the same. The move row shows the resolved type and power (Weather Ball in Rain reads "Water · 100 BP"). Body Press's stepper and SP slider read "Defense"; Foul Play's stepper reads "Target Atk boost"; Psyshock's defender card shows Def. Special moves are never picked as a species' default move, because their listed power does not rank them. The footnote drops "Moves with special rules… are not supported yet" and says instead that multi-hit moves assume every hit lands and that moves whose power depends on weight or HP are not supported yet.

## 2. Saved calcs and history

- **Save.** The Damage tab's "Save benchmark" placeholder becomes "Save". It stores the whole calc (both sides, field, Tailwind, Trick Room, compare). Saving the same inputs again says "Already saved". At 100 saved calcs it says "Saved calcs are full (100). Delete one first."
- **History.** Every edited calc that settles (the existing 500ms debounce that writes the last calc) is pushed to history, newest first. A new entry with the same attacker, move and defender replaces the older one, so tweaking SP does not flood the list. History keeps 30.
- **Saved tab.** Two sections, "Saved" and "Recent". A row shows a title ("Garchomp Earthquake vs Incineroar") and a subtitle ("Adamant · Life Orb → Impish · Sitrus Berry"). Tapping a row loads it into the Damage tab, keeping the app's Doubles/Singles setting. Saved rows have a delete button (cross icon, "Delete saved calc …") with an Undo snackbar. "Recent" has "Clear recent". Empty sections show one line of guidance.
- **Storage.** Two DataStore string keys in the settings store, `saved_calcs` and `calc_history`, each a JSON array of `{id, savedAt, inputs}` where `inputs` is today's `CalcInputs` JSON. Writes are read-change-write inside one `DataStore.edit`. As in `TeamsStore`, each entry decodes on its own; saved entries that this version cannot read are written back untouched; a value that is not a JSON array is never overwritten. Entries naming a species, move or item the data no longer has are hidden, not deleted.

## 3. Field presets

A scrolling chip row at the top of the Field card, visible when the card is collapsed: Sun, Rain, Sand, Snow, Electric Terrain, Grassy Terrain, Psychic Terrain, Misty Terrain, Tailwind, Trick Room, Screens (Reflect and Light Screen) and Clear all. A chip shows as selected when the field already matches it; tapping a selected chip turns it off. Weather chips replace each other, as do terrain chips. "Clear all" resets the field (keeping Doubles/Singles), Tailwind and Trick Room.

Trick Room is new in the calc (`CalcInputs.trickRoom`, default off). To make Tailwind and Trick Room mean something in a damage calc, the result card gets one speed line: "Garchomp moves first: 169 vs 80 Speed", "Speed tie at 100", "Incineroar moves first: 80 vs 169 Speed in Trick Room", or "Garchomp moves first: priority move." The calc's Tailwind is the attacker's side (it doubles the attacker's Speed). The field switch is relabelled "Tailwind: Attacker's side doubles its Speed", and a "Trick Room: Slower Pokémon move first" switch joins it.

## 4. Compare

The Damage tab's "Combo" placeholder becomes "Compare". Compare pins the current attacker (species, build, move, hits) as A. The live calc is B. Both are calculated against the live defender and field, which is what "two moves or two attackers" needs: change B's move or species and read both lines. A compare card above the result card shows one line per side: label (A or B), attacker and move, damage range and the KO badge. It is two rows on Compact widths and two columns on Medium and wider. Its buttons are "Swap A and B" (swaps the pinned and live attackers) and an icon button "Close compare". The pinned side is saved with the calc (`CalcInputs.compare`).

## 5. Reverse calc

A "Reverse calc" tab in the Calc tools row (it replaces the "SP Optimizer" placeholder). It works on the live calc and answers two questions.

- **Defender bulk:** the fewest extra SP in HP plus the stat the move hits (Def or Sp. Def; Def for Psyshock) for the defender to survive 1 hit, or 2 hits, every time (KO chance 0). The defender's other SP stay as they are, and the budget is what the rules leave. Among equal totals, more HP wins (HP helps against both kinds of hit). Sitrus Berry counts.
- **Attacker power:** the fewest SP in the attacking stat (Atk, Sp. Atk, or Def for Body Press) for a guaranteed OHKO, or 2HKO. Foul Play reads "Foul Play uses the target's Attack: your SP can't change it." An immune target reads "No effect."

Each answer is given with the current nature and, when the current nature does not boost that stat, also with the nature that does (its minus is whichever of Atk and Sp. Atk has the lower base, keeping the other attacking stat). The nature option shows only if it saves SP or is the only way. A row reads "Impish: 20 HP, 12 Def SP" with the resulting stats, and a "Use this build" button that applies the nature and SP to the calc. If the build already meets the goal, the card says so ("Already survives") and still shows the minimum. If no build within the budget does it, it says "Not possible within 32 SP per stat and 66 in total" (with the live rule numbers).

The search is exact (same damage path and KO program as the result card), using a binary search over the second stat for each HP value. It runs on `Dispatchers.Default` while a skeleton shows.

## 6. Speed check against your team

The Stat tiers screen gets a mode switch at the top: "All Pokémon" (today's screen) and "My team". My team mode:

- A row of team chips picks the team (first team by default). With no teams: an empty state, "Make a team in Teams first".
- The pinned Pokémon is the opponent, picked and adjusted with today's picker and Adjust sheet: SP, nature, stage, Choice Scarf and Paralysis.
- Toggles: "My Tailwind", "Their Tailwind" and "Trick Room".
- One row per team member with its Speed from its saved build (SP, nature, Choice Scarf when it holds one; My Tailwind doubles it) and its verdict against the opponent with icon and word: "Moves first", "Moves after" or "Speed tie". Rows are in turn order (fastest first, slowest first in Trick Room).
- Stat kind chips, search, type filters and the order switch hide in this mode, because it is Speed only.

## 7. Counter finder

A Counters screen (route `counters`, with an optional threat and team, title "Counters"), opened from a "Counters" chip in the Calc tools row (it replaces the "Threat matrix" placeholder) and from the team report's meta threat rows.

- Pick the threat (species picker) and the team (team chips).
- **Threat build:** a +nature and 32 SP on its better attacking stat (Adamant, or Modest when Sp. Atk is higher), 32 Speed SP, 2 HP SP, no item. It is assumed to use its strongest supported damaging move against each member (any move it learns).
- **Members:** their saved builds; their damaging moves the calc supports; held item when the calc models it. Each member's best move is the one with the highest max damage against the threat.
- **Uses to KO** is the first use count with at least a 50% KO chance (looking 5 ahead). A member **wins** when it needs fewer uses than the threat, or the same number and it moves first. Same uses and a speed tie is a **speed tie**. Anything else **loses**. A member with no supported damaging move loses.
- Each row shows the sprite, name, verdict (icon + word: check "Wins", compare "Speed tie", cross "Loses"), "Earthquake: 46–55% · 2HKO" for what it deals, and "Takes 60–71% from Dragon Claw · 2HKO" for what it takes, plus "Moves first/after". Rows sort wins first, then fewer uses to KO, then more uses to be KO'd, then Speed.
- The format (Doubles/Singles) follows the app setting, as in the calc.
- A note line says what the threat build is and that abilities other than the calc's are not modelled.

## 8. Team weakness report

The team editor's Overview tab grows from "Team weaknesses" into the report:

1. **Shared weaknesses:** today's per-type defense card, unchanged.
2. **Coverage gaps:** for each of the 18 types, the best multiplier any member's damaging move reaches against a Pokémon of that single type, and how many members have a super-effective move. Types nothing hits super-effectively are gaps; "Resists all" (best below 1) is marked with the warn icon and word. Any damaging move counts, supported in the calc or not; move type only (Weather Ball counts as Normal).
3. **Meta threats:** the top usage Pokémon (up to 6) run through the counter finder. A row shows the threat and "No answer" (warn, error colours), "One answer" (clock, warning colours) or "Handled, N answers" (check, success colours). Tapping a row opens Counters for it. Until real usage data arrives (Release D), the list comes from `assets/sample/pokemon_sample.json` and the section carries a "Sample" label.

## Rulings

Each ruling is a decision the user can undo; the cost of undoing it is given.

1. **Where each tool lives.** Damage, Reverse calc and Saved are Calc tabs (they work on the live calc). Stat tiers and Counters are their own screens opened from the same tools row, as Stat tiers is today. Speed check is a mode of Stat tiers. The weakness report is the team editor's Overview tab. No Home quick tool changes. *If wrong:* moving a composable to another host; the logic does not move.
2. **Tools row labels.** "SP Optimizer" → "Reverse calc", "Benchmarks" → "Saved", "Threat matrix" → "Counters". Order: Damage, Reverse calc, Saved, Stat tiers, Counters. *If wrong:* one list.
3. **All 23 special moves are supported**, because each has an exact Showdown rule the engine can follow. Base-power-0 moves stay unsupported (not in the 23). *If wrong:* put ids back in an unsupported set.
4. **Body Press takes Choice Band and ignores Def modifiers on the user.** Checked in the local Showdown source (commit 24c80ee, `sim/battle-actions.ts` `getDamage`): after reading the Def stat and its stages, the line `attackStat = (category === 'Physical' ? 'atk' : 'spa');` runs before the Modify event, so the event is `ModifyAtk`. The Champions mod does not override `getDamage`. *If wrong:* one condition in `calcDamage`.
5. **Multi-hit defaults** are 3 for 2–5 moves, 10 for Population Bomb and 3 for Triple Axel, as the Smogon calc does; accuracy is not modelled. *If wrong:* one table.
6. **Facade doubles only from Burn**, because Burn is the calc's only status. *If wrong:* add a status picker to the calc.
7. **KO probabilities move from exact counts to doubles**, so multi-hit moves cannot overflow. Single-hit results are unchanged (dyadic fractions are exact). *If wrong:* a BigInteger count, slower.
8. **Saved calcs: 100, no custom names** (title and subtitle come from the inputs, so a data update renames them correctly). **History: 30**, one entry per attacker/move/defender. *If wrong:* a name field and two constants.
9. **History records settled edits** (the existing 500ms debounce), not every tap. *If wrong:* one constant.
10. **Unreadable history entries are dropped**, unreadable saved entries are kept. *If wrong:* the same keep-raw code for history.
11. **Presets are built in, not user-made**, and include terrains and Clear all. Saved calcs cover custom setups. *If wrong:* a preset store.
12. **Trick Room and Tailwind drive a speed line in the calc.** Tailwind is the attacker's side; Choice Scarf and paralysis are not in the calc (they are in Speed check); a priority move always moves first, and the defender's move is assumed to have priority 0. *If wrong:* remove one line from the result card.
13. **Compare pins the attacker only**; A and B share the live defender and field. *If wrong:* pin the whole inputs and add a second defender.
14. **Reverse calc keeps the other SP fixed** and only spends what the budget leaves; it offers the current nature plus at most one boosting nature, whose minus is the lower base attacking stat. Survive means a 0% KO chance; KO means a 100% KO chance. *If wrong:* the search functions take a target chance.
15. **Speed check:** a member's Scarf comes from its held item; paralysis and stage are opponent-only toggles; My team mode is Speed only. *If wrong:* per-member toggles in the row.
16. **Counter finder threat build** is +attack nature, 32/32 attack and Speed, 2 HP, no item, and any move it learns. This overstates some threats (no real set data until Release D). *If wrong:* a threat build sheet like the calc's.
17. **"Uses to KO" means at least a 50% chance**, so a 6% 2HKO counts as a 3HKO. *If wrong:* one threshold.
18. **Coverage gaps use single types only** (18 rows), not every dual-type combination. *If wrong:* run it over the roster's type pairs.
19. **Meta threats use the sample usage file** (Garchomp only today), labelled "Sample", capped at 6. *If wrong:* the source changes in Release D; the scoring stays.
20. **The meta threat rows follow the Doubles/Singles setting live and are worked out on a background thread** after each edit (they run many damage calcs); the rest of the report is instant. *If wrong:* compute them with the editor state, which slows slider drags.
21. **The package import cycle between `feature/teams` and `feature/speed`** (teams uses `effectiveSpeed`; speed uses team stats) is accepted; it is one module, so it builds. *If wrong:* move the speed math to `core/domain`.

## Testing

- Unit tests first for every pure piece: special-move rules (by equivalence with plain moves, plus hand-computed values), hit tables, KO by use, the calc state, presets and the speed line, compare, saved and history codecs and caps, reverse calc minimality (brute force check that one SP less fails), team speed rows, counters, coverage and threat levels, view model actions.
- `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug` stays green after every task (593 tests at the base, more after).
- Emulator check at the end: every new screen and tab at 411dp/font 1.0 and 320dp/font 1.3, light and dark, nav rail and landscape, TalkBack reading every verdict, airplane mode.

## Out of scope

Anything not in the roadmap list: abilities beyond Intimidate, accuracy, base-power-0 moves, custom presets, combo calcs (the "Combo" placeholder is replaced by Compare), real usage data (Release D), Dex detail entry points for the new tools.
