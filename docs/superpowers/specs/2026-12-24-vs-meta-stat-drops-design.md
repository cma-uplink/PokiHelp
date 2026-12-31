# Vs the meta: clear stat drops (Intimidate, Snarl) and "attacks" wording (0.23.0)

Owner, 2026-12-24, on 0.22.0: unsure what "3 moves" means, and what "Count Intimidate" does. Wants the plain matchup as
the default, with the choice of who is hit by Intimidate (them or us), and Snarl (Sp. Atk) as an option too.

## How it works today (the confusion)
`MassOptions.countIntimidate` (default on) keeps each side's own Intimidate ability: a Pokémon with Intimidate lowers the
other side's Attack by 1 when it comes in (`Side.intimidate`, `intimidateBoosts(ability)` handles Defiant, Competitive,
Clear Body etc.). So the toggle silently depends on abilities, both ways. The summary's "3 moves" counts only the set's
damaging moves; status moves (Protect, Tailwind) are never tested, which isn't said on the main screen.

## Approaches
- Keep the switch, rewrite its help line only: cheapest, but still ability-dependent and invisible per row.
- **Four plain drop switches, all off by default (picked)**: "Your Attack −1 (Intimidate)", "Their Attack −1
  (Intimidate)", "Your Sp. Atk −1 (Snarl)", "Their Sp. Atk −1 (Snarl)". What you see is what is applied, to every row.
- A per-side stage stepper (−6..+6) for Atk and Sp. Atk: most flexible, but more controls than the owner asked for.

## Design
1. `MassOptions` loses `countIntimidate`; gains the four drops (e.g. `myAtkDrop`, `theirAtkDrop`, `mySpaDrop`,
   `theirSpaDrop: Boolean`, all false). Ability-based Intimidate is no longer applied in Vs the meta (`intimidate = false`
   on both sides), so the default is the plain matchup.
2. A drop applies a −1 stage to that side's attacking stat for every row and both spreads. Ability reactions stay right:
   an Intimidate drop on a side goes through `intimidateBoosts(<that side's ability>)` (Defiant +1, Competitive +2 Sp. Atk,
   Clear Body none…); a Snarl drop uses the same blockers and reactions where they apply to any stat drop (Defiant +2 Atk,
   Competitive +2 Sp. Atk, Clear Body/White Smoke/Full Metal Body block, Contrary raises, Simple doubles). Put that rule
   in a pure, tested function next to `intimidateBoosts`. "You" is the picked Pokémon; "Their" is each threat with its
   own ability.
3. Test against sheet: the "Count Intimidate" switch is replaced by a "Stat drops" group (an eyebrow `SectionLabel`, then the
   four `SwitchRow`s). Help lines: "Intimidate lowers Attack by 1 stage." / "Snarl lowers Sp. Atk by 1 stage." Abilities
   that block or react are counted (one line under the group: "Abilities like Defiant or Clear Body still react.").
4. Wording: "Moves to test" becomes "Attacks to test" with the caption "Tap one to leave it out. Status moves like
   Protect aren't tested." (keep `skippedMovesLine` for anything else it explains). The summary says "attacks":
   `"Top 10 · 1 spread · 4 attacks"`, `"3 of 4 attacks"`, `"1 attack"`, `"No attacks"`; each drop that is on is appended in
   order: `" · Your Atk −1"`, `" · Their Atk −1"`, `" · Your SpA −1"`, `" · Their SpA −1"`. "Intimidate"/"No Intimidate" leave
   the summary. One line, shrink, then "…" as now.
5. The "How to read this" guide and TalkBack text stay true (no Intimidate mention left that no longer applies).
6. The calc opened from a row (`massCalcInputs(..., intimidate)`) receives the same drops, so the numbers match.
7. Saved state: the options are `rememberSaveable` like today.

## Constraints
One line text: shrink to a floor, then ellipsis; one face per row; 48 dp targets; 360 dp × 1.3; one gold action; no new
libraries; CRLF tree; Python edits with encoding='utf-8'.
