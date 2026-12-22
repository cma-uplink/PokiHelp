# Bitto visual foundations (redesign phase 1)

Date: 2026-12-21. Status: draft for the owner's approval.

## Intent

The owner wants every screen of Bitto to feel clean, modern, professional, compact and stylish, while staying informative and easy to read, and while keeping Bitto's own identity: pixel art, voxel tab icons, pixel type symbols, Bitto the robot, the cream light theme, the navy dark theme and the chip sounds. They left the screen-by-screen calls to us, based on screenshots of the app and on how the best comparable apps look.

This is phase 1 of the redesign. It sets the rules every screen follows and changes the shared tokens and components, so that every screen improves at once. Phase 2 redesigns the screens one by one: Calc, team page, Home, Dex and Pokémon page, battle tracker, Meta, then the rest. Each screen gets its own short design.

Inputs, in the session scratchpad (`redesign/`):
- `reference-brief.md`: the web research (Pikalytics, the Showdown calc, FotMob, Sofascore, op.gg, Balatro, Celeste, Material 3).
- `shots/`: 304 screenshots of every screen, in light, dark and 1.3× text, with an index.
- `critique-1..5-*.md`: five design reviews, one per area.

## What the reviews found (app-wide)

All five reviews found the same problems:

1. **Nothing stands out.** Every card, tile and button has the same hard slab shadow, and gold is everywhere, so no screen has one main element.
2. **Too much chrome before the answer.**
   - The calc runs about 4.5 screens, and its result scrolls away.
   - The team-page header takes 42% of the screen.
   - The Dex has 3 rows of controls before the first Pokémon.
   - Tools show their settings before their results.
3. **Colours and icons have too many meanings.**
   - Yellow means selected, primary action, warning, "One answer" and the usage hero.
   - ✓ has 4 meanings.
   - Six icons each mean two things.
   - Stat bars and HP bars borrow type colours.
4. **Fonts are misused.**
   - The pixel font (Departure Mono) sits on long buttons, form labels, warnings and Pokémon names.
   - Small pixel-font "titles" sit above larger body text.
   - Numbers appear in 3 fonts.
5. **Dark mode loses its edges.**
   - `outline` (#04051A) is almost the background (#0C0D26).
   - Inputs and secondary buttons are darker than their cards, so they look like holes.
   - Item tiles glare white.
   - The disabled primary looks like a muddy olive glitch.
6. **Uneven rhythm and sizes.**
   - Spacing tokens are off the 4dp grid (`Spacing.md` 10, `lg` 14).
   - Rows run 150–270px.
   - Sprites come in 5 sizes, glyphs in mixed sizes.
   - There are 3 TypeChip styles.

## Goals

- **Rules set once:** every screen follows one written set of visual rules, and the shared tokens and components enforce them, so later screens can't drift.
- **Visible win from phase 1 alone:** calmer surfaces, readable type, honest colour and working dark mode on every screen.
- **Room for parallel work:** phase 2 can redesign screens in parallel without each screen re-deciding the basics.

## Non-goals

- New features, or changes to what any screen does or computes.
- The phase 2 layout rebuilds. Examples: the sticky calc verdict, the team-page header strip, the 4-tab Pokémon page, the tracker board. Phase 1 only provides what they need.
- Monetization: no ads, billing or paywall (the owner's standing rule: money comes last).
- New libraries. The roadmap rule is to ask first; none are needed.

## Anti-goals (failure even if it "works")

- Losing the identity: a generic Material app with the pixel art stripped out.
- Breaking accessibility. Touch targets stay 48dp, body text stays ≥14sp at 1.0, and the system font size is still respected.
- Changing behaviour or numbers. All 1,957+ unit tests stay green.
- A half-migrated look, where old and new card styles sit side by side for long. Each token or component rule lands everywhere it applies in one step (see Scope of phase 1).

## Constraints

- **Stack:** Jetpack Compose, with the app's own design system in `core/designsystem` (`PixelSurface`, `PixelCard`, `SectionCard`, `pixelSurface()`, `Slab`, `PixelButton` (Primary/Secondary), `TypeChip`, `SectionHeader`, `PixelIcons`, `VoxelIcons`, `PokiTypography`, `Spacing`, `Dense`, `Rhythm`, `PokiLightColors`, `PokiDarkColors`, `pokiColors`, `HpBarColors`, `NumberStyle`).
- **Call sites:** about 120 places use `pixelSurface()`, `SectionCard` or `PixelCard` directly.
- **Testing:** there are no Compose UI tests on the JVM (no Robolectric) and no androidTest folder. Visual checks happen on the emulator: there is a running AVD and a screenshot index to compare against.
- **Line endings:** many files are CRLF, and edits must keep each file's line endings.
- **Accessibility:** the reduce-motion setting already exists and must keep working.

## Approaches considered

- **A: foundations first, then screen by screen.** Chosen by the owner, with the broken items fixed first.
  - Rules and tokens change once, and every screen improves together.
  - Phase 2 then rebuilds screens in priority order, in parallel.
  - Trade-off: the look changes everywhere before any single screen is fully redone.
- **B: one screen at a time, fully finished.**
  - The first finished screen arrives fastest.
  - But shared parts get re-decided on every screen, the screens drift apart, and parallel agents would clash.
- **C: everything at once on one branch.**
  - One big reveal.
  - But it's the riskiest, nothing is usable until the end, and it's hard to review.

Order agreed: fix the ~35 broken items found in the reviews first, in parallel; then phase 1; then phase 2.

## Scope of phase 1 (builder's call, recorded here)

The rules F1–F9 are the rules for the whole redesign. Phase 1 does two kinds of work with them:

- **Applied everywhere in phase 1:** anything a token, theme value or shared component can carry.
  - F1 flat default and the opt-in hero.
  - F2 named scales, deltas, neutral icon buttons.
  - F3 type roles and number styles.
  - F4 spacing tokens and sprite and glyph sizes.
  - F5 the icon registry and one-meaning icons.
  - F6 the app header pill and the "?" placement, both shared chrome.
  - F7 dark colours and F8 states.
  - F9 the shared pieces.
- **Swept in phase 1 where the change is mechanical:** Departure Mono swapped for Inter on long labels, names, warnings and form labels; "On/Off" text dropped beside switches; display names. These need a text-style or string change at each call site, not a new layout.
- **Phase 2, screen by screen:** the rules that need a screen's layout rebuilt. These are no cards inside cards, the row heights with inline expand, 40dp card headers, at most one control row, results before controls, and one caption line. Each phase 2 screen design must meet them.

A screen can break a phase 2 rule at the end of phase 1. It can't break a phase 1 rule.

## The rules (phase 1)

### F1. Elevation: one level, one hero

- **Flat by default.** Cards and sections are flat: fill `surfaceContainerLowest`, a 1dp `outlineVariant` border, no slab or shadow. `SectionCard` and `PixelCard` default to flat.
- **Card fill by theme:** a card must be lighter than the page in both themes. In light that is `surfaceContainerLowest`. Dark `surfaceContainerLowest` (#07081C) is darker than the page, so dark cards use `surfaceContainerLow` (#1A1D40). Builder's call: a `cardFill` role in `pokiColors` carries this.
- **The hero card** (builder's call; the owner left the look to us): a tonal `surfaceContainer` fill with a 4dp band on the leading edge in the meaning's colour. On the calc result, that colour is the KO outcome. Gold stays off the result surface in both themes. The dark gold container in F7 is dropped in favour of this.
- **The slab stays only on:**
  - pressable controls (buttons, segmented controls, chips, switches);
  - tappable cards (a team card that opens the team);
  - at most one hero card per screen, through an explicit opt-in (`SectionCard(hero = true)` or similar).
- **No cards inside cards.** Inner groups are rows separated by spacing or a 1px `outlineVariant` line. `DashedDivider` is only for separating unrelated groups.
- **Bevel step:** one only.

### F2. Colour means one thing

- **Gold (`primaryContainer`):** the current selection and the single primary action on a screen. Nothing else: no warnings, no status, no "result" surfaces.
- **Status:** `success`, `warning` and `error` containers, always paired with a glyph or word (never colour alone).
- **Type colours:** only on type chips and symbols, sprite frames and the Pokémon-page header tint.
  - Stat bars use one value-band scale, defined once as tokens.
  - HP bars keep `HpBarColors` as they are today, including the hatched yellow damage-roll band in the calc result. The rule only stops type colours appearing on HP bars.
- **Named scales in `Color.kt`**, each with light and dark values. Strongest is most saturated in both themes; the dark multiplier scale must not flip:
  - KO outcome: OHKO, 2HKO, 3HKO+, survives;
  - type multiplier: ×4, ×2, ×1, ×½, ×¼, ×0;
  - speed outcome: faster, tie, slower;
  - confidence: very likely ≥85, likely 60–84, maybe 35–59, unlikely <35, shown as ●●● ●●○ ●○○ ○○○ dots.
- **Deltas:** ▲ or ▼ with a signed number ("+5.8", "−0.6") in success or error colour, everywhere. Never "Up 6.8".
- **Icon buttons:** neutral. Today's pink, purple, blue and cyan tiles go away. Red only for delete or error.

### F3. Type: three fonts, three jobs

- **Departure Mono (pixel font):** only for labels of up to 2 words or about 14 characters: tabs, eyebrows, badges, short chips and short button labels.
  - Never for sentences, warnings, form labels, Pokémon/move/item names, or "(very likely)".
  - Never below 14sp for inactive or secondary labels, with contrast ≥4.5:1.
- **Inter:** headings, body text, form labels, names, and button labels longer than 2 words.
  - Card headings use `cardTitle`.
  - A heading is never smaller than the text under it.
- **JetBrains Mono with tabular figures (`NumberStyle`):** every number, in two sizes: dense (table/row) and hero.
  - `number22`, `number44` and `table14` fold into these two.
  - Every numeric column gets a header or a unit.
- **Large text:** eyebrows and tab labels follow the font scale up to 1.3× and stop there. Above 1.15× they switch from Departure to Inter 600 caps. Button and chip labels (`label`) and `title` keep today's 1.15× cap. Builder's call: scrolling tab rows already scroll, so no new overflow handling is needed.
- **Button copy:** 2 words where possible ("Check data", "Copy team"). Otherwise use the Inter label.

### F4. Spacing and sizes on a 4dp grid

- **Spacing:** 4, 8, 12, 16, 24. `Spacing.md` changes from 10 to 12, `lg` from 14 to 16, and `Rhythm.section` from 20 to 24. `Rhythm.item` 8 and `block` 12 stay.
- **Rows:** 48, 56 or 72dp (`Dense.rowMin`, `spriteRowMin`, plus a 72 token). A longer row expands inline on tap.
- **Setting rows:** 48dp, with a one-line description inside the row.
- **Sprites:** three sizes: 32 inline, 40 rows, 56 board/hero, drawn at whole-pixel art scale.
- **Glyphs:** 16dp in text, 24dp in buttons, never larger than about 1.5× the cap height.
- **Card headers:** 40dp, eyebrow on the left, actions on the right.

### F5. Icons: one meaning each

- **One registry** (e.g. `AppIcons` plus `ToolIcon(tool)`) is the only source for screen titles, All tools, Home, sheets and search.
  - Each meaning has exactly one icon, and no icon has two meanings.
  - A unit test enforces it.
- **Families:**
  - voxel at 28dp for destinations and tools;
  - flat pixel at 16 or 24dp for actions and states;
  - no line icons;
  - replace the glossy info, close, check and arrow icons with flat pixel ones.
- **Screen titles:** a detail screen's title shows no voxel. A tool's title uses that tool's own icon, never its tab's icon.
- **Checkmarks:** ✓ means "done/owned" only. Selection is shown by fill and border, not a check icon.

### F6. Chrome budget

- **Top bar:** title, at most 2 actions, then ⋯.
  - The app header becomes one "Doubles · M-D ▾" pill (the existing `BattleSetupSheet`) plus a gear for Settings.
  - Today the Bitto tile silently opens Settings, and the header says "2v2" while Settings says "Doubles".
- **Help:** one "?" per screen, in the top bar or ⋯. Never at the end of a scrolling tab row, which clips the last tab, as "Saved" is clipped today. Never on every card.
- **Rows of chrome:** at most the top bar plus one tab or control row before content. More options go in one sheet.
- **Overflow and back:** unboxed icons with a 48dp target. The bevel is for real buttons only.
- **Data source:** one collapsed line per screen, under the top bar, never inside cards. It warns when the data's regulation differs from the selected one.
- **No standing paragraphs:** at most one caption line. Explanations go in the help sheet.

### F7. Dark mode

- **Borders:** `outline` becomes a visible edge, about #5A5F8A (tuned to ≥3:1 against `surfaceContainer`).
- **Raised is lighter:**
  - inputs, secondary buttons and the switch track use `surfaceContainerHigh`;
  - item and icon tiles use `surfaceContainerHighest`, not white.
- **Result and hero surfaces:** the F1 hero style. The full-gold result slab, which glares in dark, goes away.
- **Type-tinted sprite frames:** type colour at about 25% over `surfaceContainerHigh`, so sprites keep their contrast.

### F8. States

- **Disabled primary:** `surfaceContainerHigh` fill, `onSurfaceVariant` text at ≥3:1, and the missing step written on or under the button. Never pale yellow.
- **Selected chips and tiles:** a fill plus a 2dp ink or gold border, in both themes.
- **Switches:** no "On/Off" text beside them. The state goes to accessibility through `stateDescription`.

### F9. Shared pieces phase 2 will lean on (built in phase 1)

- **`TypeChip` in two sizes:** full, and a 16dp symbol for dense rows. One style; fixed minimum width in lists.
- **One list row component:** 48 or 56dp, with leading sprite/icon, name, inline type symbols and one trailing value.
- **One display-name formatter** used everywhere ("Mega Charizard X", "Alolan Persian"). No data ids or "Charizard-Mega-X" in the UI. "Pokémon" keeps its é.
- **A delta component, a confidence-dots component and a data-source line component.**

## Pro mode

Pro mode stays: it is a feature, and features don't change here. Builder's call:
- `ProDense` keeps its denser set, snapped to the 4dp grid: 6dp padding becomes 8, and the 2dp header gap becomes 4.
- Pro rows may use the 32dp inline sprite in a 48dp row.
- Pro-mode Calc, Home and Pro hub join the screenshot recapture.

## Status of the broken items

About 35 functional problems from the reviews are being fixed first, on the `review-fixes` branch, by parallel agents. Phase 1 starts from `review-fixes` after they merge.

Overlap:
- "Saved" clipped under "?" in the calc tab row is in the bug-fix work, as a local fix. F6 later moves "?" out of tab rows app-wide.
- The app header ("2v2" vs "Doubles", and the Bitto tile silently opening Settings) is not in the bug-fix work. It belongs to phase 1 (F6).

## Verification

- All unit tests stay green after each step.
- **New unit tests for:**
  - the named scales (order and both themes);
  - the contrast of key token pairs (light and dark: text on surfaces ≥4.5:1, borders ≥3:1, computed in a JVM test);
  - the icon registry (one meaning per icon);
  - the display-name formatter;
  - the delta and confidence formatting.
- **On the emulator:** recapture the same ~40 key screens in light, dark and 1.3× text, and compare them side by side with the old shots before calling phase 1 done.
- `lintDebug`: 0 errors, no new warnings.

## What's decided vs left to the builder

**Decided:**
- the rules F1–F9 above;
- the order (broken items, then phase 1, then phase 2 by priority);
- no new libraries;
- identity elements stay.

**Left to the builder:**
- exact colour values within the stated contrast targets;
- the component APIs (names and parameters);
- how to sweep the ~120 surface call sites (mechanical change vs per-site), as long as each rule lands everywhere in one step;
- the commit breakdown.

**Phase 2 screen designs** each get their own short design. Their main ideas, from the reviews:
- **Calc:** a sticky verdict-first result, set details in an "Edit set" sheet, and move rows showing damage.
- **Team page:** a 72dp strip header, a "Team check" hero, a defense matrix, and grouped threats.
- **Home:** a team hero card, one row of tools, and "Biggest movers".
- **Dex:** one control row and one-line rows with type symbols.
- **Pokémon page:** a pinned slim header and 4 tabs.
- **Tracker:** the stacked board from the large-text layout at every size, and tap-to-cycle preview.
- **Meta:** rows with deltas, and format-correct data.
- **Logs:** the match log, seasons and replay show results first.
