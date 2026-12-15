# J1: Calc polish (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-polish-j-design.md`, section 4, bugs B1 and B4.

1. Engine (one small shared edit in `core/domain/damage/Damage.kt`): `Field.fieldAbilities` (ally Battery, Power Spot,
   Steely Spirit; Fairy Aura, Dark Aura, Aura Break, the four Ruins on the field). Helping Hand, Friend Guard and screens get
   effect ids, so the Applied line lists them.
2. Status (B4): chips show the J0 `StatusIcon` and word; statuses `StatusRules` blocks are greyed with the reason; the view
   model ignores a blocked status and drops one that a species or ability change makes impossible.
3. Ability picker: own abilities; "Show all abilities" reveals the rest, marked "Not legal on this Pokémon"; picking one
   adds a warning line on the result card.
4. Meta set (B1): `metaSet` turns the top usage set (`topSet`) into a calc side (Mega Stone -> the Mega); "Meta set" on both
   cards, disabled with a reason line when there is none; the message names the source.
5. Showdown: one button per card opens Paste set / Copy as Showdown text (J0 `parseShowdownSet` / `formatShowdownSet`).
6. Doubles spread: `foe2` and `ally` in `CalcInputs`; a Spread hit card shows both rows (ally only when the move hits
   allies); a new partner gets its meta set.
7. Speed: "Outspeeds X% of the top N" (J0 `MetaSpeed`) under the speed line; tap for the list and the source.
8. Compare: "A · pinned" / "B · now", one-line explainer, what differs, "B vs A: +x% to +y%", HelpButton.
9. Reverse calc: four plain questions; a nature + SP/stat table per build with Use; closest result in words when
   impossible; "Open Spread optimizer" when `PREP_READY`. `firstTrue` untouched (PT3).
10. Share: one icon button shares the calc as a Smogon-style line. History stays the existing Recent list.
11. HelpButton at the end of the tools row with a topic per tool.

Tests: unit tests for each pure function (engine field abilities, status legality, meta set, Showdown round trip, share
line, compare diffs and delta, spread lines, reverse questions and closest line).
