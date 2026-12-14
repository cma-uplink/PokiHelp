# PokiHelp Home "Command Center" Revamp - Design

Date: 2026-12-13
Stage: 1 of the 4-stage look-and-feel programme (stage 1 = Home revamp + tighter pro layout).
Branch: part3-home-revamp (from part3-responsive-trial).

## 1. Goal

Home today shows sample and placeholder content (sample Meta card, a "Learn" grid whose every tile says
"Guides arrive soon", an empty tournament card). Replace it with a battle-prep command center: the
things a player reaches for before and between battles, built only from real data.

The user chose layout A ("Command center") from the brainstorm mockup.

## 2. Hard rules (unchanged, apply to every task)

- Visual redesign rules of the 14-bit restyle: no rounded corners, no blurred elevation (PixelShapes only);
  pixel art scales by whole numbers with `FilterQuality.None`.
- No Hilt, no Room, no dynamic color. No new dependencies (kotlinx.serialization and DataStore are already in).
- Accessibility: AA contrast, 48dp touch targets, body text >= 14sp, icon + word for every status,
  `contentDescription` on icon-only buttons, reduced-motion version of every animation.
- Responsive + safe area: every screen respects gesture, 3-button and cutout insets via WindowInsets and
  adapts to every width class (`LocalWidthClass`: Compact < 600dp, Medium 600-839dp, Expanded >= 840dp).
- Professional, compact look: no oversized chrome, no mid-word breaks, no truncated status words, no pills,
  checked at 320dp width with font scale 1.3 and at 411dp with font scale 1.0. Silkscreen chrome is already
  clamped to 1.15x by `withChromeScale`; body text scales fully.
- Sample data keeps a visible "Sample" label (none remains on Home after this change).

## 3. New Home layout (top to bottom)

All inside the existing Home `LazyColumn`; horizontal padding comes from the existing narrow-aware screen
padding (16dp, one step less under 360dp). Vertical gap between blocks: `Spacing.md` (12dp).

1. **Update banner** - existing `UpdateCard`, unchanged, only when `state.update.shownRelease() != null`.
   It stays the first item.
2. **Search bar** - existing live search, unchanged behaviour (top-bar Search icon still focuses it; results
   replace the rest of Home while a query is typed, exactly as today).
3. **Regulation strip** - replaces `RegulationCard` with one slim row (min height 48dp): regulation code chip
   + a one-line summary from `state.rules` (format, level), chevron; tap opens `Routes.REGULATION`.
   The summary may wrap to a second line on narrow/large-font screens; it never truncates a word.
4. **Continue last calc** card (new):
   - When a saved calc exists: attacker sprite, "Attacker · Move", "vs Defender", and the damage range
     ("85-100%") with the existing KO verdict badge (icon + word). Tap opens the Calc tab with that calc restored.
   - When none exists: an empty-state card "Start a damage calc" with a calculator icon; tap opens the Calc tab.
5. **Quick tools** - four square tiles, each icon + word, min 48dp, equal size:
   Damage calc (`goTop(Routes.CALC)`), Stat tiers (`navigate(Routes.SPEED)`), Team builder (`goTop(Routes.TEAMS)`),
   Type chart (`navigate(Routes.TYPE_CHART)`, new). 2x2 grid on Compact, one row of 4 on Medium/Expanded.
   Labels may wrap at whole words only (Team / builder); tiles in a row share the tallest height.
6. **My teams** - section header + horizontal `LazyRow` of the existing `TeamCard` (all teams, not just 3),
   ending with a "+ New team" tile that opens the Teams tab. Existing Loading / Error / empty states stay
   (empty = the existing "Create a team" prompt). Cards have a fixed width so the next card peeks.
7. **Recent & favourites** - section header with a two-option `SegmentedControl` (Recent / Favourites), then a
   horizontal `LazyRow` of Pokémon: sprite slot + name below (max 2 lines, `breakAfterHyphen`, start of
   line not centred mid-word). Tap opens `Routes.pokemon(id)`.
   Empty states: Recent "Pokémon you open show up here"; Favourites "Star a Pokémon to pin it here".
8. **Daily quiz** - the existing `QuizCard`, made compact (question + answers, no extra chrome), last item.
   Ruling: kept because it is real logic, not sample data; the user was asked and did not answer.

Removed from Home: `MetaCard` (the Meta tab already covers meta), `LearnGrid`, `TournamentCard`, and the
Home view model's meta loading. `SampleRepository` stays (the Meta tab uses it). Delete dead code and the
tests that only covered the removed cards.

## 4. New data (DataStore, `core/data/Preferences.kt`)

- **Recently viewed Pokémon** - key `recent_species` (string; ids joined by `,`). Most recent first, de-duplicated,
  capped at 10. API: `val recentSpecies: Flow<List<String>>`, `suspend fun addRecent(id: String)`.
  Written when the Pokémon detail screen opens (the id that was opened, form included). Pure helper
  `pushRecent(list, id, cap = 10)` with unit tests.
- **Last calc** - key `last_calc` (string; JSON of a `@Serializable` snapshot of `CalcInputs`: both `Side`s,
  `field`, `tailwind`). API: `val lastCalc: Flow<String?>`, `suspend fun setLastCalc(json: String)`.
  `CalcViewModel` saves whenever inputs change (debounced ~500ms, skipping the initial default state) and, on
  creation, restores the saved inputs if present and every referenced species/move/item id still exists in
  `GameData`; otherwise it starts from defaults (bad or stale JSON never crashes - decode failures fall back).
  The battle format stays owned by the existing `format` preference: on restore, `field.doubles` follows it.
  Round-trip encode/decode and stale-id fallback get unit tests.
- **Favourites** - already exist (`favoriteSpecies`, base-form ids). Home reads them; no change.

`HomeViewModel` combines: game data, update state, teams, `recentSpecies`, `favoriteSpecies`, `lastCalc`
(decoded + damage computed with the existing damage domain for the card's range and verdict), quiz.

## 5. Type chart screen (new route `Routes.TYPE_CHART = "typechart"`)

A sub-screen (SubTopBar title "Type chart", back arrow), built from `GameData.typeChart` and
`core/domain/Matchups.kt` - no new data.

- Top: two-option `SegmentedControl` - Defending / Attacking.
- **Defending**: pick 1 or 2 types from a wrapping grid of `TypeChip`s (tap toggles; a third tap replaces the
  oldest). Below, `WeaknessGroup` rows for ×4, ×2, ×½, ×¼, ×0 (from `dualTypeDefense`), each with its
  multiplier as icon + word. Empty groups hidden. Default selection: none, with a prompt "Pick up to 2 types".
- **Attacking**: pick 1 type. Below, groups "Super effective ×2", "Not very effective ×½", "No effect ×0"
  listing defending types (from `multiplier`).
- Phone-first: no 18x18 grid (it cannot meet 48dp targets on a phone). Content capped at `MaxContentWidth`;
  on Medium/Expanded the picker and the results sit side by side.
- Selection survives rotation (`rememberSaveable`). Pure logic (grouping, selection rules) lives in a plain
  function with unit tests.

## 6. Navigation wiring (`ui/PokiHelpAppUi.kt`)

- Add `Routes.TYPE_CHART` with `composable(...)` and SubTopBar title "Type chart", following the existing
  `Routes.SPEED` pattern (lifecycle-guarded `nav.navigate`, `launchSingleTop`).
- `HomeScreen` gains callbacks: `onOpenCalc`, `onOpenSpeed`, `onOpenTypeChart` (Team builder reuses `onOpenTeams`).
- "Continue last calc" opens the Calc tab; the restored state comes from `CalcViewModel`'s own restore, so no
  arguments are passed through navigation.

## 7. Tighter pro layout (stage-1 sweep, all screens)

Concrete, checkable rules - apply to Home, Dex, Detail, Calc, Speed, Teams, Team editor, Meta, Settings,
Regulation, Type chart:

- One shared `SectionHeader` composable in the design system (Silkscreen 16sp via the theme's chrome style,
  `heading()` semantics, `Spacing.sm` below); replace per-screen ad-hoc headers.
- Card-to-card vertical gap `Spacing.md`; inner card padding from the existing narrow-aware card padding;
  no screen uses raw `dp` literals for these where a `Spacing` token exists.
- No block wider than `MaxContentWidth`; no stray double padding (screen padding + card margin stacking).
- Remove decorative text that repeats what the top bar already says.

## 8. Testing and verification

- Unit tests: `pushRecent`, last-calc JSON round trip + stale-id fallback, type-chart grouping and selection
  rules, Home tile column count per width class. Existing tests keep passing
  (`JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`).
- Device screenshots on emulator cma_16: Home at 411dp/1.0, 320dp/1.3, landscape rail, dark mode; Home with
  and without a saved calc, recents and favourites; Type chart both modes; one before/after shot per screen
  touched by the layout sweep. Settings restored after capture.

## 9. Out of scope (later stages)

All-pixel icons, pixel controls (incl. the M3 Switch), empty/loading art, night glow-up (stage 2); tactile
buttons, screen wipes, living sprites, haptics/sounds (stage 3); backdrops, type-tinted detail, app icon and
splash (stage 4). Home tiles use the existing icons until stage 2 replaces them.
