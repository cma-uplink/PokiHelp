# Reverse calc: other ways to reach the goal

Date: 2026-12-22. Asked by the owner after a "Garchomp can't OHKO Incineroar: not possible" answer, which only meant "not possible with the item it holds now".

## Why

Reverse calc changes only Stat Points, and tries just one other nature: the one that boosts the stat. Item, ability, stat boosts and field stay as set. So "Not possible" reads as final when a different item would get the KO, or let the Pokémon survive. Examples: Choice Band or Life Orb for the KO; Assault Vest, a resist berry or a better ability to survive. Players need to see those options.

## What the player sees

Under the Reverse answer there is a new card, **Other ways**, with the caption "One change each; everything else stays as set."

- It shows only options that beat the current setup: either they reach the goal when the current setup can't, or they reach it with fewer SP.
- It shows for both goals:
  - **KO:** the attacker is searched.
  - **Survive:** the defender is searched.
- Each row reads: the change, then the same plan line Reverse already uses, then a short trade-off note when there is one. Examples:
  - "Choice Band · Adamant: 4 Atk SP → 177 Atk · locks you into one move"
  - "Assault Vest · Careful: 12 HP, 0 Sp. Def SP → … · no status moves"
  - "Multiscale (ability) · …: … · only at full HP"
- Each row has the same **Use** action as today's plans. Use applies the item or ability plus the nature and SP to that calc side.
- Sorting:
  - rows that reach the goal come first, fewest SP first;
  - ties go to single changes, then items before abilities before setup.
- At most 5 rows show, then "Show all (N)".
- When nothing reaches the goal, the card shows the best near miss using the existing "Closest" wording, prefixed by the change.

## What is tried

The searched side only. Each candidate runs the existing search (`powerToKo` / `bulkToSurvive`) with the current nature and with the boosting nature, exactly as today.

1. **Items:** every item in `calcItems(data)`, which is the Champions item list without Mega Stones. Skip this family when the side is a Mega or holds its stone: the stone can't change.
2. **Abilities:** the side's other legal abilities (`speciesAbilities`, minus the current one and minus `notInChampionsAbilities`).
3. **Setup:** when the side's learnset has a move that raises the searched stat (Swords Dance, Nasty Plot, Iron Defense, Calm Mind, Bulk Up, Dragon Dance and so on), try the boost that move gives once. Label it "After Swords Dance (+2 Atk)".
4. **Pairs:** item plus ability, only when no single change reaches the goal. Show at most the best 2 pairs.

## Honesty rules

- Show an item or ability only if the damage engine models it for this calc. A candidate that changes nothing is dropped. Never invent an effect the engine doesn't compute.
- **Focus Sash:** for Survive with hits = 1 only, and only if the engine models it. Note: "only from full HP; breaks after".
- **Trade-off notes**, only where true:
  - Choice items: "locks you into one move".
  - Assault Vest: "no status moves".
  - Life Orb: "loses 10% HP per attack".
  - One-use berries and gems: "one use".
  - Multiscale/Shadow Shield: "only at full HP".
  - Setup: "needs a turn".
- Existing rules hold: Doubles spread damage, Intimidate, Sitrus and screens come from the live calc state.

## Performance

The sweep runs inside the existing Reverse background job, calls `checkCancel` before every trial calc, and is cancelled when inputs change.

- Budget: the full sweep for a typical case (about 100 items, 3 abilities, 1 setup move, 2 natures) finishes in under 1.5 s in a JVM test.
- If it runs over budget, items that can't matter for the move's category are pruned first (for example, Choice Specs on a physical move). The engine still decides; this pruning is only an ordering shortcut, with a test that pruned items really do nothing.

## Out of scope

- Changing the other side, the field, moves or Tera.
- Combining more than one item with one ability.
