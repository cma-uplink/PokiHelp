# Compact look, wave 3: team page Summary + Home (0.24.0)

Follows waves 1-2. Items refer to `2026-12-24-compact-waves-audit.md` in this folder; its text is the requirement for each
item (file:line refs there are from an older commit; re-find them). Shared pieces now exist: `SectionLabel`
(core/designsystem/components/SectionLabel.kt), `OneRowChips`/`MoreChip`/`chipsThatFit` (OneRowChips.kt), `HelpQuestion`
and public `HelpButton` (HelpButton.kt).

## Scope
- **Builder A, team page Summary:** items 3 (credit once, as the tab's footer), 4 (sections instead of cards: What your team
  brings, Left to do, Mega line as a plain note), 18 (check rows without the decorative icon).
- **Builder B, Home:** items 5 (one credit footer for the page, regulation warning kept), 6 (remove the extra Best 6 button on
  the team card; Open team is the one gold action, full width; FirstTeamCard keeps Best 6), 7 (Tools: a LinkHeader "Tools"
  opening All tools, then one row of tool tiles sized with `chipsThatFit` (Calc and All tools tiles dropped); Meta now: rows
  under the eyebrow with dividers, no inner titled card; its regulation note moves into the footer warning).
- Not in this wave: Calc (wave 4), F3, 19-23.

## Approaches
- Restyle cards in place: least change; keeps the boxed look the owner dislikes.
- **Sections + one footer credit (picked)**: matches the slot editor and the Pokémon page the owner approved.
- Collapse whole blocks behind expanders: hides content seen every visit.

## Owner decisions taken (recommended)
Home keeps its mascot row (the owner loved the walking scout); greyed Undo stays.

## Constraints
One line text: shrink to a floor, then ellipsis. One face per row. 48 dp targets. Fits at 360 dp x 1.3. One gold action per
screen state. Live credit "Battle data provided by Pokémon Champions Battle Data" + source/date stays visible wherever live
data shows (one footer line is fine on these short pages). No new features or libraries. No Row(IntrinsicSize.Min) around
PixelButton/SpriteSlot; no fillMaxHeight in heightIn(min)-only or scrolling parents.
