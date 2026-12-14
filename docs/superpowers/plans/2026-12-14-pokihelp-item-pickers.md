# Item icons and clear pickers — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:subagent-driven-development.

**Goal:** HD pixel icons for every item, and item/nature pickers that explain each choice, shared by the team editor and the Damage Calc.
**Architecture:** New `ItemIcons` art object (family masks tinted via `PixelIconsHd.colourise`, own staples, fallback). Upgrade `ItemSheet`/`NatureSheet` in feature/teams/TeamSheets.kt and use them from feature/calc/CalcCards.kt instead of `MenuField` DropdownMenus.
**Tech Stack:** Kotlin, Compose, existing pixel art system (core/designsystem/art).
**Spec:** docs/superpowers/specs/2026-12-14-pokihelp-pickers-weakness-design.md (§1–3)

## Global Constraints
- Own pixel art in code only; never generators or image files. 32x32 HD grid, top-left light, 1px ink outline, like PixelIconsHd.
- Pixel art scales by whole numbers only, FilterQuality.None.
- No rounded corners, no blurred elevation, no Hilt/Room/dynamic colour, no new dependency.
- AA contrast; 48dp touch targets; body ≥ 14sp; icon + word for every status; contentDescription on icon-only buttons; reduced-motion respected.
- No truncation or mid-word breaks at 320dp/font 1.3; works light and dark.
- Tests updated, never deleted. Build: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`.

### Task 1: ItemIcons — HD art for all 182 items
**Files:** Create `app/src/main/java/app/pokihelp/core/designsystem/art/ItemIcons.kt`; test `app/src/test/java/app/pokihelp/core/designsystem/art/ItemIconsTest.kt`.
**Produces:** `ItemIcons.forItem(id: String, megaTypes: List<String>? = null)` returning the same art type `PixelImage` already draws (read PixelArt.kt/PixelIconsHd.kt and match), plus `ItemIcons.FALLBACK`.
- Families per spec §1 (Mega Stone two-colour swirl from the Mega's types via species.megaItem; Z stones marked; berry; seed; rock; orb; herb; gem; type booster), own drawings for every staple listed in spec §1 that exists in champions.json, fallback for unknown ids.
- Type colours: reuse the app's type colour source (PokiTypeColors) for tints; derive h/m/l ramps consistently.
- Tests: load app/src/main/assets/champions.json (as other tests do); every item id resolves to a non-FALLBACK icon; every grid is 32x32 with an ink outline; two different type-resist berries differ; two Mega Stones of different types differ.
- Also render a review sheet PNG of all icons at x2 on light and dark backgrounds via the existing preview/render path if one exists (see how earlier HD batches produced review sheets; search the test sources for a PNG writer), output to `app/build/item-icons-sheet.png` behind the same opt-in property the earlier sheets used. Do not commit the PNG.

### Task 2: Item and nature pickers in team editor and calc
**Files:** Modify `feature/teams/TeamSheets.kt`, `feature/teams/TeamEditorScreen.kt` (fields), `feature/calc/CalcCards.kt` (replace item/nature `MenuField`s with fields that open the shared sheets), plus any view-model/state needed for "selected". New pure helpers (grouping, nature hints) in a small file with unit tests, e.g. `feature/teams/PickerLogic.kt` + `PickerLogicTest.kt`.
**Consumes:** `ItemIcons.forItem` from Task 1.
- ItemSheet per spec §2: icon tile 40dp, name, full description (no maxLines cut), check + selected look on the current item, "No item" clear action, sections when query empty (Popular in staples order, Berries, Boosts and orbs, Mega Stones, Other), flat ranked list with a query.
- NatureSheet per spec §3: grouped by raised stat (Attack, Sp. Atk, Speed, Defense, Sp. Def, No change), row = name + "▲ Attack ▼ Sp. Atk" line using pixel up/down arrow icons (add small HD arrow glyphs if none exist) and words, hint line from a table, check on current nature.
- Field values: item field shows the item icon beside the name; nature field reads e.g. "Adamant (▲Atk ▼SpA)" — keep `keepParensTogether`.
- Calc: Mega species keeps item locked (today `enabled = !species.isMega`) — the field shows disabled and does not open the sheet.
- Tests: grouping order and membership; every nature has a hint; neutral natures say "No stat change"; Popular order matches the staples list filtered to present ids.
