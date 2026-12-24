# Compact look, waves 4-5: Calc + small consistency fixes (0.25.0)

Follows waves 1-3. Items refer to `2026-12-24-compact-waves-audit.md` in this folder; its text is the requirement for each
item (file:line refs there are from an older commit; re-find them). Shared pieces: `SectionLabel`, `OneRowChips`/`MoreChip`/
`chipsThatFit`, `HelpQuestion`/public `HelpButton`, `HelpInTopBar`.

## Scope
- **Builder A, Calc (wave 4):** items 9 (credit once at the end of the Damage tab), 10 (side panel on the page, then sections
  Item swaps / Spread hit / Field; no box inside a box; Compare stays a card), 11 (Field presets on one row via `OneRowChips`;
  +N opens the panel), 12 (Meta set button only when it can act; note never prints the reason), 13 ("What the calc doesn't
  count" behind the top bar ? via `HelpInTopBar(order = 2)`; `CalcFootnote` removed).
- **Builder B, small fixes (wave 5):** item 21 (Teams list group header uses `SectionLabel`), F3 (one help glyph: buttons that
  open or expand help use the "?" (`HelpQuestion`) instead of the blue info circle: Meta source header, Pokémon picker, and any
  remaining info-circle button; the info glyph stays only on plain notes like `NoteRow`/`HonestyNote`). Item 23: Meta keeps its
  credit at the top (no move); only its info button becomes the "?".
- Not in scope (owner decisions taken as recommended): 19 mascot row stays, 20 greyed Undo stays, 22 both Dex searches stay.

## Approaches
- Restyle cards in place: least change; keeps the boxed look.
- **Sections + one footer credit + help behind ? (picked)**: matches the screens the owner approved.
- Tabs per Calc input group: more taps for inputs used together.

## Constraints
One line text: shrink to a floor, then ellipsis. One face per row. 48 dp targets. Fits at 360 dp x 1.3. One gold action per
screen state. Live credit "Battle data provided by Pokémon Champions Battle Data" + source/date stays visible wherever live
data shows. No new features or libraries. No Row(IntrinsicSize.Min) around PixelButton/SpriteSlot; no fillMaxHeight in
heightIn(min)-only or scrolling parents. Calc keeps its pinned verdict and Attacker/Defender switch behaviour (pinState,
onPlaced edges) working.
