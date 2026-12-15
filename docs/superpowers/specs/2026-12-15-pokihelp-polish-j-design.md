# PokiHelp: Release J polish (design)

Date: 2026-12-15. Source: the owner's phone screenshots and notes after 0.12.0, and their answers to the option list (all
choices below are theirs). Ships with the Meta tab as **0.13.0**. Runs in parallel with pro tools wave 1 (PT2, PT3, PT5,
PT8, PT9).

Binding rules: the Release C rules file and `pro-brief.md` (house design system, pixel stepped shapes, no rounded corners
or blur, no Hilt/Room/dynamic colour, no new libraries except the approved UI test library, an icon and a word for every
status, 48dp targets, body text 14sp or more, works at 320dp with font scale 1.3 and at 411dp with font scale 1.0, safe
area insets, reduced-motion versions, HD 2.5D voxel pixel art drawn in code, whole-number scaling with
FilterQuality.None, light font weights, no pills, no rows of 3+ wide text buttons).

---

## 1. Bugs (fix, no choice needed)
- B1. Calc "Auto-fill meta set" does nothing. Make it fill the top real-usage set (item, ability, nature, SP, moves) for
  the side's Pokémon, with a source line ("Showdown ladder, Nov 2026" or "Sample"). Disabled with a reason when no set exists.
- B2. Missing sprites for new Champions Megas (Scrafty-Mega, Falinks-Mega, Barbaracle-Mega, Scolipede-Mega and any other
  form whose sprite file is missing). Covered by J6.
- B3. Stat tier rows cannot be tapped. Covered by J3.
- B4. Calc allows statuses the game blocks. Covered by J1. Note: Grass types CAN sleep (only powder moves fail), so sleep
  is not blocked for Grass.

## 2. Tracks and file ownership

| Track | Branch | What | Owns | Allowed small edits |
|---|---|---|---|---|
| J0 | `j0-shared` | Shared parts (Section 3), first and alone | `core/designsystem/components/HelpButton.kt`, `TypePickerSheet.kt`, `core/designsystem/art/StatusIcons.kt`, `core/designsystem/art/OwnSprites.kt`, `core/domain/MetaSpeed.kt`, `core/domain/StatusRules.kt`, `core/domain/ShowdownSet.kt` (if no set parser exists; otherwise reuse `feature/teams/ShowdownText.kt`) | `SpriteSlot.kt` (consult `OwnSprites` when the file is missing) |
| J1 | `j1-calc` | Calc (Section 4) | `feature/calc/*` except `ReverseCalc.kt`'s `firstTrue` (PT3) | `PokiHelpAppUi.kt` one-line route args if needed |
| J2 | `j2-counters` | Counters threat (Section 5) | `feature/teams/CounterScreen.kt`, `TeamCounters.kt` | none |
| J3 | `j3-tiers` | Stat tiers (Section 6) | `feature/speed/*` | none |
| J4 | `j4-types` | Type chart and matchup finder (Section 7) | `feature/typechart/*`, `feature/teams/weakness/MatchFinderScreen.kt` (+ its logic file) | none |
| J5 | `j5-dex` | Dex, global search, report a problem (Section 8) | `feature/dex/DexScreen.kt`, `SearchUi.kt`, `DexListLogic.kt`, `DexViewModel.kt`, new `feature/dex/AbilityPage.kt`, `ItemPage.kt`, `feature/search/*`, `feature/settings/*` | `HomeScreen.kt` (search entry), `PokiHelpAppUi.kt` (new routes). Do NOT edit `DetailTabs.kt`, `DetailLogic.kt`, `DetailScreen.kt`, `DetailViewModel.kt` (PT5 owns them now) |
| J6 | `j6-art` | Pixel art (Section 9) | `core/designsystem/art/OwnSprites.kt` (body), `StatusIcons.kt` (body) | none |
| J7 | `j7-quality` | Quality pass (Section 10), after J1-J6 and wave 1 merge | tests, perf fixes, dark mode fixes anywhere | any, small |

Each track: unit tests for new logic, a CHANGELOG line under `## Unreleased`, its plan in
`docs/superpowers/plans/2026-12-15-pokihelp-polish-jN.md`, its report in the scratchpad. "?" help (Section 3) is added by
each track to its own screens.

## 3. Shared parts (J0)
- `HelpButton(topic: HelpTopic)`: a 48dp `PixelIconButton` with an HD "?" glyph, contentDescription "Help: <title>",
  opening a small `PixelBottomSheet`: title, three plain lines, one worked example. `HelpTopic(title, lines, example)`;
  each track defines its topics next to its screen.
- `TypePickerSheet(selected: Set<String>, max: Int, onDone: (Set<String>) -> Unit)`: grid of 18 type tiles with the
  weakness-chart HD type icons and names, multi-select up to `max`, a "Clear" and a "Done" button. Plus
  `TypeFilterButton(selected, onClick)`: one compact chip showing "Types: Fire, Water" or "All types".
- `StatusIcons`: HD voxel glyphs `burn`, `poison`, `toxic`, `paralysis`, `sleep`, `freeze` (J0 draws simple correct
  versions; J6 refines them). Each status has a fixed colour and word.
- `StatusRules.blockReason(status, types, ability): String?`: Fire cannot burn; Electric cannot be paralysed; Poison and
  Steel cannot be poisoned or badly poisoned (no Corrosion modelled); Ice cannot freeze; abilities Water Veil / Water
  Bubble / Thermal Exchange (burn), Limber (paralysis), Immunity / Pastel Veil (poison), Insomnia / Vital Spirit / Sweet
  Veil (sleep), Magma Armor (freeze), Comatose / Purifying Salt (all). Returns e.g. "Fire types can't be burned".
- `MetaSpeed.outspeedShare(speed, doubles, data, usage, top = 50)`: share of the top-N usage Pokémon (their most used
  nature and Speed SP) that this speed outspeeds, plus the lists (outspeeds, ties, slower).
- `ShowdownSet`: parse and print one Showdown set (reuse the team importer's parser; expose single-set helpers).
- `OwnSprites.forId(id): PixelArt?`: null in J0; `SpriteSlot` draws it, whole-number scaled, when the sprite file is
  missing; else today's fallback.

## 4. Calc (J1)
- Ability picker: only the Pokémon's own abilities; a small "Show all abilities" link at the bottom reveals the rest,
  greyed, each labelled "Not legal on this Pokémon" (still selectable, with the existing warning style).
- Status: HD status icons on the chips; impossible statuses greyed with the reason from `StatusRules` (not selectable);
  add "Badly poisoned" (Toxic; counted where the calc models poison damage, Toxic Boost, Poison Heal, Guts, Facade).
- Auto-fill meta set fixed (B1).
- Compare: label "A · pinned" and "B · now", a one-line explainer, the list of what differs ("Life Orb → Choice Band"),
  and the difference in damage % between A and B. `HelpButton`.
- Reverse calc: plain questions ("How much bulk does Incineroar need to survive 2 Earthquakes?", "How much power does
  Garchomp need to OHKO Incineroar?"); results as a compact table (nature, SP per stat, final stats, "Use"); when
  impossible, the closest result in words ("Survives 1 hit always; 2 hits 61%"). A link "Open Spread optimizer" shown
  when `PREP_READY`.
- Doubles spread: for spread moves in doubles, show the hit on both foes (foe 2 picker, defaults to the last used) and on
  the ally when the move hits allies (Earthquake, Surf, Discharge...).
- Field effects as compact HD toggles: Reflect, Light Screen, Aurora Veil, Helping Hand, Friend Guard, Tailwind (speed
  line), Trick Room (speed line), Fairy Aura, Dark Aura, Aura Break, Ruin abilities (Tablets, Sword, Vessel, Beads),
  Battery, Power Spot, Steely Spirit. Counted in damage and listed on the Applied line.
- Speed line: "Outspeeds 71% of the top 50" from `MetaSpeed`, tap for the list.
- History: last 20 calcs kept automatically (own DataStore), a History tab or sheet; share a calc as text (Smogon calc
  style line) or image.
- Showdown paste: paste a set into attacker or defender; copy a side out as Showdown text.

## 5. Counters (J2)
- Threat build editor: item (real usage top items first with %), ability, nature, SP, moves; prefilled with the most
  used real set; "Use top meta set" button; Showdown paste.
- Per-member verdict table: for each team member, a row with "Survives Heat Wave 62-73%", "OHKOs back with Rock Slide
  87%" or "2HKO", "Outspeeds"/"Slower"; HD status words; tap a row to open the full calc with both sides set.
- Compare 2 items: pick item B; each row shows results with item A and item B side by side.

## 6. Stat tiers (J3)
- Type filter: `TypeFilterButton` + `TypePickerSheet` replace the long type row.
- Tap a row to open the Pokémon page; long-press to pin it as "You".
- Pro compare: a slim pinned row and a compact difference column (+12 / −5 with HD arrows), no big yellow card, no
  "+ You have more" lines.
- Speed modifiers (Speed tab): chips Sun/Rain/Sand/Snow (with the matching abilities doubled), Choice Scarf, Paralysis,
  stage −1/+1/+2, Tailwind, Trick Room; applied to the pinned Pokémon and the list; weather speed logic already exists
  (`doublesSpeedIn`).
- "Outspeeds X% of the top 50" for the pinned Pokémon (from `MetaSpeed`).

## 7. Type chart and matchup finder (J4)
- Type chart: top part, a compact HD type grid to pick 1-2 types (Defending) or 1 type (Attacking); results as clean rows
  ×4 / ×2 / ½ / ¼ / ×0 using the HD multiplier glyphs. Below, a full 18×18 matrix you can pan, colour-coded, with
  row/column highlight on tap and HD type icons on both axes. Works at 320dp/1.3 (horizontal pan, sticky axes).
- Matchup finder: one sentence you fill in: "Show Pokémon that [resist / are immune to / are weak to] [types]", types via
  `TypePickerSheet`; results grouped (immune, ¼, ½ or ×2, ×4), each row with an HD badge and the reason ("Levitate:
  immune to Ground"); "Owned first" toggle; `HelpButton`.

## 8. Dex, search, report (J5)
- Filter: a compact chip bar under search (Type, Stat, Move, Ability, Owned); each chip opens a compact sheet (stat:
  slim segmented row + number field with stepper; type: `TypePickerSheet`); active filters as removable chips.
- Ability page: what it does, plus every Champions Pokémon that can have it (sprites, hidden ability marked), tap to open.
- Item page: what it does, plus Pokémon that run it with % from real usage (labelled source and month); hidden when no
  real data.
- HD item icons next to every item in the Dex Items list.
- Global search on Home: one field finding Pokémon, moves, abilities, items, teams and tools.
- Settings "Report a problem": opens a GitHub issue page (browser intent) prefilled with app version, Android version
  and device model only; the user sees and sends it themselves. No personal data, no email address.

## 9. Pixel art (J6)
- Own sprites for every Champions form with no sprite file (list them from `champions.json` against the sprite index),
  drawn in code as HD pixel art in the style of the existing sprites (same canvas size, outline, palette discipline),
  registered in `OwnSprites`.
- Refine the six status icons to full HD 2.5D voxel quality.

## 10. Quality (J7, after merges)
- Startup and scroll: measure cold start and Dex/tiers list scrolling (the existing profileinstaller); fix jank found.
- Crash-safe saves audit: every store (teams, owned, history, matches, calc history, drills) survives process death and
  bad data; tests.
- UI tests (approved UI test library) for key flows: calc auto-fill, ability picker, team editor add/save, Dex filter.
- Dark mode pass: every screen at 320dp/1.3 in dark mode; fix contrast, borders, art.

## 11. Rulings
- Ruling: polish ships with the Meta tab as 0.13.0 — the owner's choice — cost if wrong: a later 0.13.0.
- Ruling: shared parts go in a small J0 first so J1-J6 never edit the same file — same method as the brain and pro tools — cost if wrong: one short sequential step.
- Ruling: status blocking follows the game's type and ability immunities only; Corrosion, Safeguard and Misty Terrain are not modelled — rarely relevant to a calc — cost if wrong: a greyed status a user wanted.
- Ruling: the Pokémon page's common items, abilities, moves and spreads come from PT5's Usage tab — already in progress — cost if wrong: none.
- Ruling: "Report a problem" uses a browser link, not email — no personal address involved — cost if wrong: users without a GitHub account cannot send.
- Ruling: own sprites only for forms with no sprite file; they are replaced automatically when a real sprite appears — the owner chose drawn sprites — cost if wrong: two art styles side by side.
