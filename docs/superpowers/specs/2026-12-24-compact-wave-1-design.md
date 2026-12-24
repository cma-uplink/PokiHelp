# Compact look, wave 1: Vs the meta tidy + one-row Most used chips (0.22.0)

Owner, 2026-12-24, after 0.21.0: the open "How to read this" card should become a "?" that opens it; the threat rows look
"mashed together with no proper separation"; "Most used" chip lists should be one row with a drop-down arrow, not 2-3 rows;
the 0.21.0 slot-editor look (eyebrow labels, dividers, no nested cards, hide what does nothing) is wanted app-wide, in waves.
Owner picked: R2 rows + folded settings + waves. This is wave 1.

## Approaches (rows)
- R1 side-by-side You/Them columns: easiest compare, too tall and cramped at 360 dp × 1.3.
- **R2 (picked)**: each threat its own card, tone edge by verdict, damage and hits on one line.
- R3 one line, tap to expand: most compact but hides the numbers behind a tap.

## Part A: Vs the meta (`feature/prep/MassCalcScreen.kt`, `VsMetaWords.kt`)
1. **Guide behind a "?"**: the always-open `VsMetaGuide` card goes. The answer card's title row ("Garchomp vs the top 10")
   gets a "?" (no tile, 48 dp, the HelpGlyph "?", spoken "How to read this") as its `trailing`. Tapping opens a
   `PixelBottomSheet` titled "How to read this" with the `VS_META_GUIDE` pairs (sample in semibold, meaning dim under it).
   The `vs_meta_guide_closed` preference and its reads/writes/tests are removed (nothing to close any more).
2. **Folded settings**: the "Test against" card goes. In the answer card, under the Win/Even/Loss counts, a divider then one
   tappable row (48 dp min): a settings-like existing PixelIcon, a one-line summary, a chevron. Summary text from a pure
   `testAgainstSummary(top: Int, spreads: Int, intimidate: Boolean, enabledMoves: Int, totalMoves: Int): String`:
   `"Top 10 · 1 spread · Intimidate · 4 moves"`; `spreads == 3` gives `"3 spreads"`; no Intimidate gives `"No Intimidate"`;
   some moves left out gives `"3 of 4 moves"`; one move gives `"1 move"`. One line, shrink to caption, then "…". Tapping opens a
   `PixelBottomSheet` "Test against" with exactly today's controls (Top 10/20/30, the two switches with help lines, Moves to
   test with its hint and skipped-moves line). Changing them updates the list live behind the sheet.
3. **R2 rows**: the one big card with dividers goes. Each threat is its own tappable card (opens the calc as now), cards
   `Rhythm.block` apart (two per line on Expanded as now). A thin left edge (about 4 dp) in the verdict tone (`verdictStep`:
   green / neutral / red, never gold) runs the card's height. Inside: header (sprite, name + rank, verdict tag), then
   `You  <move> ……… 53–62% · 2 hits`, `Them  <move> ……… 96–114% · 75.0% for 1 hit`, then the speed line. Damage and hits share
   the right side of the move line; when the line can't hold both at the current width and text size, the right side drops
   under the move (never squeezes the move to a letter). Ranges in rows are whole numbers: pure
   `rowRange(minPercent: Double, maxPercent: Double): String` → `"53–62%"` (round half up each end; same en dash as
   `formatRange`). Short hit words: pure `koShort(cell: CalcCell): String`: guaranteed KO in n → `"1 hit"` / `"n hits"`,
   a chance → `"75.0% for 1 hit"` (chance via `percentText`, capped below 100% exactly as `koWords` does), no KO within 5 → `"5+ hits"`. TalkBack keeps
   the full `koWords` sentence and full ranges. The guide's sample lines are updated to the new row text.
4. Everything else stays: By usage / By trouble, the verdict filter chip, the source line and credit, the one-line note with More.

## Part B: Most used chips (`feature/teams/page/PokemonSheet.kt` `MostUsedChips`, pure parts in `MostUsed.kt`)
- Collapsed (default): one line only. Chips keep their order (most used first); as many as fit are shown, then an arrow
  button at the end of the line showing how many are hidden ("+5 ▾" look: count text + down chevron, 48 dp target, spoken
  "Show 5 more <what>"). Tapping expands to today's wrapped rows with an up arrow at the end ("Show fewer"). Expanded state is
  per field and survives rotation. When everything fits on one line there is no arrow.
- Applies to every Most used list in the editor (ability, item, nature, moves) since they share the composable.
- Measuring is in layout (no extra subcomposition per chip); the count of what fits is a pure function
  `chipsThatFit(widths: List<Int>, gap: Int, available: Int, arrow: Int): Int` (all fit → all, no arrow room needed; else the
  largest n whose widths + gaps + arrow fit; at least 0).

## Constraints
- One line, shrink to a floor, then ellipsis; one font face per row; 48 dp targets; fits at 360 dp × 1.3; one gold action per screen.
- No Row(IntrinsicSize.Min) around PixelButton/SpriteSlot; no fillMaxHeight in heightIn(min)-only or scrolling parents.
- No new libraries. Credit line and source/date stay where live data shows.
- CRLF working tree; Python edits with `encoding='utf-8'`.

## Left to the builder
Which existing icon reads as "settings"; exact paddings; how the left edge is drawn (inside the card's clip, not as the F1 hero band).
