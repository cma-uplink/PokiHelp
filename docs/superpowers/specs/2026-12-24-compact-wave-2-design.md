# Compact look, wave 2: shared section pieces + Pokemon page; Meta event cards; Dex BST (0.23.0)

Follows wave 1 (2026-12-24-compact-wave-1-design.md). The owner wants the 0.21.0 slot-editor look app-wide, in waves,
with screenshots per wave; owner picked the recommendations (standing approval). Items refer to the audit
`2026-12-24-compact-waves-audit.md` in this folder: its text is the requirement for each item.

## Scope
- **Builder A (Pokemon page + shared):** F1 (shared `SectionLabel`), F2 ("?" allowed in a section's trailing; public
  no-tile `HelpButton`; update the F6 note), F4 (lift the one-row chips layout to `core/designsystem/components/OneRowChips.kt`,
  `chipsThatFit` moves with it, tests kept), then items 1, 2, 16, 14, 15.
- **Builder B (small rule fixes):** items 8 (Meta event cards: no gold Open; title row opens; quiet +N arrow row) and 17
  (Dex list: no BST/SPE label on every row; spoken value instead).
- Not in this wave: F3 glyph swap, items 3-7, 9-13, 18-23.

## Approaches
- One card per section kept, only restyled: least change, but the owner explicitly dislikes cards in cards.
- **Sections with eyebrow labels and dividers (picked)**: matches the slot editor the owner approved.
- Collapsible accordions per section: hides data the owner looks at every visit.

## Owner decisions taken (recommended)
Mascot row on Home stays; greyed Undo stays; Meta keeps its credit at the top; Dex keeps both searches.

## Constraints
One line text: shrink to a floor, then ellipsis. One font face per row. 48 dp targets. Fits at 360 dp x 1.3. One gold
action per screen state. Live credit "Battle data provided by Pokémon Champions Battle Data" + source/date stays visible
wherever live data shows (a footer line is fine on short pages). No new features, no new libraries. No
Row(IntrinsicSize.Min) around PixelButton/SpriteSlot; no fillMaxHeight in heightIn(min)-only or scrolling parents.
