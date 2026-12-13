Restyle PokiHelp, my native Android companion app for Pokémon Champions, into a "14-bit" pixel-art game look. This is a full visual redesign of the existing app, not a new app. The screens, navigation, components and behaviour stay the same as the current PokiHelp design (I'll attach the current handoff and screenshots). What changes is the visual language: type, color, shape, icons, sprites and motion. The new look replaces the old one completely; there is no theme switch between them.

The app is made by 14bitapps. The pixel style is our brand, so it should feel deliberate and premium: a polished game menu from the Game Boy Advance / Super Nintendo era, not a cheap retro filter and not childish. Hardcore players still need dense, readable data, so this must work as a serious competitive tool that happens to look like a great game UI.

Make everything original. Don't copy any existing app, website or official Pokémon game UI: no layouts, art, icons, logos or color schemes taken from them.

=== PLATFORM RULES (must be buildable in Jetpack Compose + Material 3) ===
- Phone portrait, 412×915dp frames. Light and dark theme for every screen.
- Keep the Material 3 component structure (NavigationBar, top app bar, TabRow, ModalBottomSheet, Slider, Snackbar, chips, segmented controls), restyled. Don't invent components that need a custom rendering engine.
- Draw all UI chrome in code: borders, stepped "pixel" corners, hard shadows, bevels and fills. Images are only for Pokémon sprites, the mascot, the seasonal banner and icons.
- No dynamic color. The brand palette is the identity.
- Accessibility (hard rules):
  - WCAG AA contrast on all text, chips and icons.
  - 48dp touch targets.
  - Body text at least 14sp. Nothing functional under 12sp.
  - Every status is shown with an icon plus a word, never color alone.
  - Every animation has a reduced-motion version.
- Fonts must be free for commercial apps (SIL Open Font License).
  - Candidates for the pixel display font: Pixelify Sans, Silkscreen, Tiny5, Press Start 2P (very wide, so use it sparingly if at all).
  - Candidate for pixel numbers: Departure Mono.
  - Pick one pixel display font and one readable body font. Numbers must use tabular (fixed-width) digits.
  - Pixel fonts must sit on their pixel grid. Give sizes that are whole multiples of the font's design grid, and say which multiples.

=== STYLE DIRECTION: "14-BIT" ===
- Type:
  - The pixel display font goes on screen titles, section headers, tab labels, button labels, badges and the big calc result number.
  - Body text, descriptions and long lists stay in a clean, readable sans.
  - Stats and numbers in tables use a tabular font: either a pixel mono (e.g. Departure Mono) or a regular mono. Choose, and show both in context.
- Shape:
  - Stepped pixel corners instead of round ones. Give the step size in dp (for example 2dp or 4dp steps) per component size.
  - Hard borders, for example 2dp.
  - Hard offset drop shadows: no blur, a few dp down and right.
  - A light bevel or highlight on raised surfaces.
  - Pressed state: the shadow collapses and the element shifts down, like a physical game button.
- Color:
  - Dark theme: a deep ink/navy base with bright, saturated accent tiles.
  - Light theme: a warm light base (for example parchment or cream) with the same accents. Both themes are equally first-class.
  - Keep the 18 Pokémon type colors as a main color source. Re-tune them for the pixel look if needed, AA-checked, with chip / onChip / tint / onTint / accent for each theme.
  - Keep green, yellow and red meanings for verdicts and stat changes, always paired with icons and words.
- Icons:
  - One consistent original pixel icon set on a 16×16 or 24×24 grid.
  - It covers the nav bar, top bar actions, Physical / Special / Status move categories, feature tiles, settings rows and empty states.
- Pokémon sprites:
  - Classic pixel sprites (about 96×96 source), scaled by whole numbers with nearest-neighbour scaling, never blurry.
  - Show them standing on a small pixel platform or pedestal tinted by type, in list rows, the detail hero and calc cards.
  - The placeholder while a sprite loads is a pixel silhouette.
- Mascot: design an original 14bitapps mascot, a small pixel creature that is not a Pokémon or a lookalike. It appears in empty states, onboarding, loading and the "no results" screen. Give 4–6 poses: idle, happy, thinking, sleeping/offline, error, celebrating.
- Seasonal banner: Home has a wide pixel-scene banner strip that changes by season (winter, spring, summer, autumn) and for special events. Show the winter one in the mocks and describe the others.
- Motion:
  - Snappy and game-like.
  - Menus open with quick stepped movement.
  - Sprites gently idle-bob.
  - Calc numbers count up like a score counter.
  - The list sprite morphs into the detail hero (a shared-element transition).
  - The back gesture is predictive-back friendly.
  - Describe the reduced-motion version of each.

=== GAME FACTS (unchanged; the design must still reflect them) ===
- All battles are level 50. Champions uses Stat Points (SP) instead of EVs, labelled "Stat Points (SP)" with a tap-to-explain "Champions' version of EVs".
- Formulas: HP = base + SP + 75; other stats = (base + SP + 20) × nature (±10%). Max 32 SP per stat, 66 in total.
- Mega Evolution is shown as a form switcher, and some species have several Megas (e.g. Base / Mega / Mega Z).
- Doubles (main focus) and Singles. A global Doubles/Singles toggle and a regulation chip ("M-D") sit in the top app bar.

=== SCREENS TO DELIVER (in priority order) ===
1. Design system and component sheet, restyled:
   - type chip, stat bar (base plus SP-gain segment), SP slider, Pokémon list row, move row, weakness group (×4 ×2 ×½ ×¼ ×0);
   - calc result card, KO verdict badge, threat matrix cell, team card, usage bar, trend chart, tabs, segmented control, filter chips;
   - buttons (primary, secondary, icon), cards, bottom sheet, snackbar, search bar, nav bar, top app bar;
   - skeleton loading, empty state with mascot.
2. App shell: bottom nav (Home, Dex, Calc, Teams, Meta), the top app bar with search, the format toggle and the regulation chip, and global search results.
3. Home:
   - seasonal banner, current regulation card, meta snapshot, daily quiz with streak, my teams;
   - new cards: Mystery Gift codes, Latest updates/patch notes, Latest tournament winner (6 sprites on platforms).
4. Pokémon detail:
   - Hero: back, favorite, compare and open-in-calc actions; sprite on a platform; number, name, type chips, the "Champions legal"/"Upcoming" badge; Normal/Shiny and Base/Mega controls.
   - Six tabs: Stats (with the SP card), Usage, Counters, Matchups, Moves, Abilities.
   - The move and ability bottom sheets.
   - The Mega + Shiny state, and the "Moves not announced yet" empty state.
5. Damage Calc:
   - the result card with the big pixel % number, KO verdict and HP bar with damage overlay;
   - attacker and defender cards, the item comparison strip, the field panel and the pickers.
6. Meta:
   - usage rankings with Usage / Wins / Ladder / Trending tabs and team share %;
   - tournament list with winning teams.
7. New feature screens:
   - Mystery Gift codes list (code, reward, expiry, tap to copy);
   - Updates feed (patch notes with before/after for changed stats and moves);
   - My Pokémon (saved builds, reusable in the calc and teams);
   - Team damage calculator (your 6 vs one threat, as a grid);
   - Speed tiers.
8. Dex list (list and grid), Team list and Team builder.
9. States: onboarding (3 screens), offline, error, data-updated snackbar. Settings: theme, default format, data version and check for update, credits/licenses, and the disclaimer "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."

=== SAMPLE DATA (real values) ===
- Garchomp #445, Dragon/Ground, base 108/130/95/80/85/102, BST 600.
  - Level-50, 0-SP stats: 183/150/115/100/105/122.
  - Abilities: Sand Veil, Rough Skin (Hidden).
  - Weak to Ice ×4, Dragon ×2, Fairy ×2. Resists Fire, Poison, Rock ×½. Immune to Electric.
  - Garchomp also has Mega Garchomp and Mega Garchomp Z forms.
- Reg M-D usage (sample): Rillaboom, Sneasler, Heatran at the top. Also use Incineroar, Garchomp, Pelipper and Greninja in teams and lists.
- Use made-up but clearly sample gift codes and patch notes, labelled as sample.

=== DELIVERABLES ===
1. Every screen above in light and dark, at 412×915dp. If you must order the work, do 1–5 first.
2. The component sheet in both themes, including pressed, disabled and selected states.
3. Design tokens, in the same structure as the current handoff so they drop straight into a Jetpack Compose theme:
   - color roles for light and dark (hex);
   - type colors (chip / onChip, plus tint / onTint / accent for each theme);
   - move category colors;
   - typography: font names, sizes and line heights, and which styles use the pixel font;
   - pixel shape spec: corner step sizes, border widths, shadow offsets, bevel colors and the pressed-state offset, per component size;
   - spacing;
   - motion: durations, easing, springs and the reduced-motion rules.
4. An art list for the pixel assets we'll produce separately: the app icon (adaptive icon foreground and background), mascot poses, seasonal banners (size and safe area), and every pixel icon with its grid size and where it's used.
5. A written handoff in the same sections as the current one: ground rules, design system, app shell, screens, game logic (unchanged), sample data, settings and legal.


=== ATTACHED: THE CURRENT PokiHelp HANDOFF (the design being restyled) ===
Everything below is the current design. Keep its screens, components, behaviour, game logic, sample data and accessibility rules. Replace its visual language (color scheme, type colors if re-tuned, typography, shapes, elevation, icons and motion) with the 14-bit style above. Where the two conflict on visuals, the 14-bit brief wins. Note that the app no longer uses Hilt or Room; ignore those library mentions.

# Current PokiHelp handoff

You are building **PokiHelp**, a native Android companion app for Pokémon Champions, in **Kotlin + Jetpack Compose + Material 3**. I have finished screen designs. Your job is to turn them into a clean, production-quality app that matches the designs as closely as possible. Reference PNGs of every screen are in `design/` (light and dark). Open them and match spacing, hierarchy and color before you write each screen.

## Ground rules
- Min SDK 26, target latest. Kotlin, Compose BOM (latest stable), Material 3, Navigation Compose, Hilt, Room, DataStore, kotlinx.serialization, Coil for sprites.
- Architecture: single-activity, MVVM + unidirectional data flow (`UiState` data classes, `StateFlow`), feature modules or clear packages: `core/designsystem`, `core/data`, `core/domain`, `feature/home`, `feature/dex`, `feature/calc`, `feature/teams`, `feature/meta`, `feature/settings`.
- Every screen ships in **light and dark**, supports **dynamic color** (Android 12+) with my brand palette as the fallback, and has `@Preview`s for both themes.
- Accessibility: WCAG AA text and chip contrast, 48dp touch targets, min body 14sp (nothing functional under 12sp), contentDescription on icon-only buttons, and no status shown by color alone (always icon + word).
- Use Material Symbols (Rounded) for icons. Sprites load from a URL via Coil. While a sprite isn't cached, show a clean silhouette placeholder in a type-tinted circle.
- Don't invent game data. Put sample data in `core/data/sample/` as JSON and load it through repositories so I can swap in live data later.
- Work in small steps: set up the theme, then build one screen at a time, build after each, and show me what you did before moving on.

## 1. Design system (`core/designsystem`)

### Color scheme (M3, seed #4F5BD5, tonal-spot)
Light: primary #545A92, onPrimary #FFFFFF, primaryContainer #E0E0FF, onPrimaryContainer #3D4279, secondary #5C5D72, secondaryContainer #E1E0F9, onSecondaryContainer #444559, tertiary #78536B, onTertiary #FFFFFF, tertiaryContainer #FFD7EF, onTertiaryContainer #5E3C53, error #BA1A1A, onError #FFFFFF, errorContainer #FFDAD6, onErrorContainer #93000A, surface #FBF8FF, onSurface #1B1B21, onSurfaceVariant #46464F, outline #777680, outlineVariant #C7C5D0, surfaceContainerLowest #FFFFFF, surfaceContainerLow #F5F2FA, surfaceContainer #EFEDF4, surfaceContainerHigh #EAE7EF, surfaceContainerHighest #E4E1E9, inverseSurface #303036, inverseOnSurface #F2EFF7, inversePrimary #BDC2FF.

Dark: primary #BDC2FF, onPrimary #262B61, primaryContainer #3D4279, onPrimaryContainer #E0E0FF, secondary #C4C4DD, secondaryContainer #444559, onSecondaryContainer #E1E0F9, tertiary #E7B9D5, onTertiary #45263C, tertiaryContainer #5E3C53, onTertiaryContainer #FFD7EF, error #FFB4AB, onError #690005, errorContainer #93000A, onErrorContainer #FFDAD6, surface #131318, onSurface #E4E1E9, onSurfaceVariant #C7C5D0, outline #91909A, outlineVariant #46464F, surfaceContainerLowest #0D0E13, surfaceContainerLow #1B1B21, surfaceContainer #1F1F25, surfaceContainerHigh #2A292F, surfaceContainerHighest #34343A, inverseSurface #E4E1E9, inverseOnSurface #303036, inversePrimary #545A92.

### Type colors (`PokiTypeColors`, provided via CompositionLocal)
Each type has: `chip` (fill), `onChip` (text, AA-checked), and per theme a `tint` (header/sprite disc background), `onTint` (text/icon on tint) and `accent` (stat bars, strong fills).
Format: type: chip / onChip | light tint / onTint / accent | dark tint / onTint / accent

- normal: #9FA19F / #1B1B1F | #E7E8E6 / #393C3B / #5C5F5D | #393C3B / #E1E3E0 / #B7B9B7
- fire: #E22527 / #FFFFFF | #FFE2DE / #5B2F2A / #84514B | #5B2F2A / #FFDAD6 / #EAA9A1
- water: #2D83F2 / #1B1B1F | #DFE8FF / #293C5B / #4D5F80 | #293C5B / #D6E3FF / #A7B9DF
- electric: #FAC000 / #1B1B1F | #FFE5B1 / #4B3909 / #715C29 | #4B3909 / #FDDFA0 / #D1B67A
- grass: #3FA129 / #1B1B1F | #D2F1C3 / #294121 / #4B6541 | #294121 / #CDEBBD / #A4C196
- ice: #3DCEF3 / #1B1B1F | #C3EFFF / #0E414E / #386472 | #0E414E / #BCEAFA / #93C0CF
- fighting: #FF8000 / #1B1B1F | #FFE3D3 / #583216 / #815436 | #583216 / #FFDCC7 / #E6AD88
- poison: #9141CB / #FFFFFF | #F6E1FF / #483356 / #6C567B | #483356 / #F3DAFF / #CAAFD9
- ground: #915121 / #FFFFFF | #FFE3D3 / #523521 / #795740 | #523521 / #FFDCC7 / #DCB095
- flying: #81B9EF / #1B1B1F | #D9EAFF / #293D50 / #4D6075 | #293D50 / #D0E5FD / #A6BBD2
- psychic: #EF4179 / #1B1B1F | #FFE1E5 / #5A2E38 / #82505B | #5A2E38 / #FFD9DF / #E6A8B4
- bug: #91A119 / #1B1B1F | #E6EDB1 / #393F13 / #5C6233 | #393F13 / #E1E7AC / #B7BD85
- rock: #AFA981 / #1B1B1F | #EFE9C8 / #3F3C25 / #635F45 | #3F3C25 / #E9E3C2 / #BFB99A
- ghost: #704170 / #FFFFFF | #FEDFF8 / #493548 / #6E576C | #493548 / #F8DAF3 / #CDB0C8
- dragon: #5060E1 / #FFFFFF | #E6E6FF / #35395C / #585C81 | #35395C / #DFE0FF / #B2B6E0
- dark: #624D4E / #FFFFFF | #FFE1E2 / #4E3537 / #735759 | #4E3537 / #FFDADB / #D3B0B2
- steel: #60A1B8 / #1B1B1F | #D3ECF7 / #283F47 / #4B626B | #283F47 / #CEE6F1 / #A4BDC7
- fairy: #EF70EF / #1B1B1F | #FFDFF8 / #50314E / #765372 | #50314E / #FFD6F8 / #D6ACCF

Move category colors: Physical #D9541E (starburst icon), Special #3D6FE0 (concentric circles), Status #7A7986 (half-filled circle).

### Typography
Roboto for UI, Roboto Flex for titles (weight 600–700), Roboto Mono for every stat and number (tabular). Scale: Display S 36/44, Headline M 28/36 (Flex 600), Headline S 24/32, Title L 22/28 (Flex 650), Title M 16/24 w500, Body L 16/24, Body M 14/20, Label L 14/20 w500, Label M 12/16 w600.

### Shape, spacing, elevation, motion
- Radii: chips 6–8dp, cells/tiles 12dp, cards 16–20dp, hero cards and sheets 24–28dp, buttons/search full.
- Spacing: 8dp grid, screen margin 16dp, card padding 12–20dp, section gap 16–24dp.
- Elevation: prefer tonal containers over shadows; nav bar uses level 2.
- Motion: standard easing (0.2, 0, 0, 1) at 300ms; emphasized decelerate (0.05, 0.7, 0.1, 1) at 400ms; shared sprite spring (damping 0.85, stiffness 400); chips and toggles spring (0.6, 1500); sheets spring (0.8, 380); calc numbers count up over 600ms.

### Reusable components (build these first, each with previews)
TypeChip (sm 22dp, md 28dp), StatBar (8dp track, base fill + tertiary SP-delta segment), SpSlider (16dp track, 4×44dp handle, value pill), PokemonListRow (72dp), MoveRow (60dp), WeaknessGroup (×4 ×2 ×½ ×¼ ×0 pills), CalcResultCard, KoVerdictBadge (Guaranteed OHKO = error, Guaranteed nHKO = primary, % chance = tertiary, survives = neutral; always icon + text), ThreatMatrixCell (✓ Survives / ✕ KO'd / » Outspeeds / ? Roll), TeamCard, UsageBar, TrendChart (3dp primary line, last point marked, 2 gridlines, no fill), SegmentedControl, ScoreRing, SkeletonBlock, EmptyState.

## 2. App shell
- Bottom NavigationBar with 5 destinations: Home, Dex, Calc, Teams, Meta (active item gets the 64×32 secondaryContainer pill).
- A shared top app bar on every main screen: title, global search icon, **Doubles/Singles segmented toggle** (stored in DataStore, observed app-wide, changes spread damage, usage and analysis), a regulation chip ("M-D") that opens the Regulation page, and a profile/settings avatar.
- Detail screens push over the shell, hide the nav bar, use predictive back, and use **SharedTransitionLayout**: the list sprite disc morphs into the detail hero disc, and the name into the title.

## 3. Screens to build (in this order)

1. **Home**: big search bar (one search across Pokémon/moves/abilities/items/teams/players, results grouped); active regulation card (tertiaryContainer); Meta snapshot card with a Tournament/Ladder toggle, the top 3 with usage bars, and a note when risers/fallers aren't available yet; Daily quiz card with streak (answers mark ✓/✗ and explain); My teams carousel plus a "New team" card; Learn grid (Doubles basics, Stat Points (SP), Natures, Mega Evolution, Speed control, Reading a calc) plus Glossary; Latest tournament card.
2. **Pokémon detail**: type-tinted hero (tint background, 0/0/28/28 corners), back/favorite/compare/open-in-calc actions, 120dp sprite disc, number + tier, name, type chips, "Champions legal"/"Upcoming" badge, Normal/Shiny and Base/Mega segmented controls (selected = type accent). Scrollable tabs: Stats, Usage, Counters, Matchups, Moves, Abilities.
   - Stats: level-50 values with StatBar, base column, BST, and a "Stat Points (SP)" card with an info button that expands "Champions' version of EVs…", a stat picker, SpSlider 0–32 and a nature picker (−10% / Neutral / +10%).
   - Usage: a plain-English answer on top, then a Ladder/Tournament toggle, % bars, the most common build, the spread, a trend chart (empty state until there's enough data) and teammates.
   - Counters: ranked list, each with a one-line reason and a Counter/Check tag, then "Common sets explained" cards.
   - Matchups: WeaknessGroups.
   - Moves (type/category filters) and Abilities (hidden marked) open ModalBottomSheets for move and ability detail.
3. **Damage Calc** (the flagship): Calc tool chips row (Damage, SP Optimizer, Speed tiers, Threat matrix, Benchmarks). The result card is on top in primaryContainer: headline "ATTACKER MOVE → DEFENDER", KO verdict badge, big mono % range (count-up), "x–y of HP · 16 rolls", HP bar (safe segment + hatched roll range + 50% Sitrus tick), a plain-English sentence, an optional combo block, and an expandable "All 16 damage rolls". Below it: a "Same hit, different item" horizontal strip; Attacker card (Auto-fill meta set, move selector, attack-boost stepper); round swap button; Defender card (Intimidate toggle, status); collapsible Field panel (weather, Reflect/Light Screen/Aurora Veil, Helping Hand, Friend Guard, crit, Tailwind); and Combo + Save benchmark buttons.
4. **SP Optimizer**: subject header with an item segmented control; solution card (primaryContainer when every goal passes, errorContainer when one fails) with 6 SP cells (SP + final stat), a 66-SP budget bar, and Apply / "Spend N spare" buttons; goal cards with a checkbox, kind label (SURVIVE / OHKO / OUTSPEED), details and a Pass/Fail badge; "+ Add goal".
5. **Team analysis** (Teams tab → Analysis): team name with a legality line, 6 member tiles (each with a corner badge in its second type's color), tabs Builder/Analysis/Suggestions/Prep; score card (ScoreRing, grade chip, one-line verdict, Defense/Offense/Roles sub-bars); Key insights (strength/warning rows with Fix); Weakness map (Risky / All 18 toggle, 6-member columns, 4×/2×/½/¼/0 cells, weak-count pill); Offensive coverage 6×3 type-tile grid (filled ✓ = covered, dashed — = gap); Roles 2-column tiles; Top threats cards (usage %, "hits 2×+" and "your answers" panels, Run calcs); Suggested fixes card.
6. Then, in this order: Dex list/grid, Type tools (18×18 chart with tap-a-type, coverage checker, dual-type lookup), Upcoming, Settings, onboarding (3 screens), and the states (skeleton loading, empty, offline with "last updated", error, "data updated" snackbar). The same design language continues into the remaining brief screens (Speed tools, Threat matrix, Benchmarks, Team builder/suggestions/battle prep, Meta pages, widgets).

## 4. Game logic (`core/domain`, unit-tested)
- Level 50, IVs fixed. **HP = base + SP + 75; other stats = floor((base + SP + 20) × nature)**, nature 1.1 / 1.0 / 0.9. SP: 66 total, max 32 per stat.
- Stat stages: +n = (2+n)/2, −n = 2/(2+n).
- Damage (Gen 9 order): `base = floor(floor(floor(2*50/5+2) * BP * A / D) / 50) + 2` → spread ×0.75 (doubles, multiple targets) → weather → crit ×1.5 → random rolls 85–100 (`floor(base*r/100)`) → STAB ×1.5 → type effectiveness → final modifiers (Life Orb 5324/4096, Expert Belt 4915/4096 on super-effective hits, Reflect 2732/4096 in doubles or 0.5 in singles, Friend Guard 0.75). Use pokeRound (round half down) where the games do. Helping Hand = BP × 1.5. Choice Band = Atk × 1.5. Grassy Terrain = ×1.3.
- KO chance: exact probability across the 16 rolls per hit (not an estimate), with Sitrus Berry healing 25% once the target drops to 50% HP or below. Verdict text: "Guaranteed OHKO", "Guaranteed 2HKO", "54.7% chance to 2HKO".
- SP Optimizer solver: for each OHKO goal, find the minimum Attack SP whose minimum roll is ≥ target HP; for outspeed goals, find the minimum Speed SP; then search HP/Def(/SpD) combos within the remaining budget for the smallest total where every survive goal's maximum roll is < HP (tie → more HP). Report Pass/Fail per goal and the spare SP.
- Team analysis: defensive multipliers per member per type, stacked weaknesses (3+ weak), 4× weaknesses, offensive coverage from move types, role checklist (Fake Out, speed control, Intimidate, redirection, spread, weather, pivoting, priority), and scores (Defense / Offense / Roles, weighted 40/30/30).
- Write unit tests for the stat formula, the damage rolls (e.g. Adamant 32-Atk Garchomp Earthquake (spread, Life Orb) into −1 Atk from Intimidate vs Impish 32 HP / 32 Def Incineroar = 94–112 damage of 202 HP, 7.8% chance to 2HKO with Sitrus), and the optimizer (Sneasler example below).

## 5. Sample data (real values; keep it in JSON)
- Garchomp #445 Dragon/Ground, base 108/130/95/80/85/102 (BST 600), Lv50 0-SP 183/150/115/100/105/122, abilities Sand Veil, Rough Skin (Hidden). Mega Garchomp 108/170/115/120/95/92, Sand Force.
- Reg M-D tournament usage: Rillaboom 63.8%, Sneasler 37.1%, Heatran 33.3%. Ladder: 50.2% / 33.2% / 33.0%.
- Garchomp ladder usage 18.7%, brought 54.6%, win rate when brought 48.8%; common build: Life Orb, Rough Skin, Dragon Claw, Rock Slide, Stomping Tantrum, Protect.
- Sample team "Rain Balance": Garchomp, Incineroar, Rillaboom, Sneasler, Pelipper, Greninja.
- Optimizer example: Sneasler (Jolly) with these goals — survive Garchomp Earthquake (spread, after Intimidate), survive Rillaboom Grassy Glide (terrain), OHKO 32-HP Heatran with Close Combat, outspeed max-Speed Garchomp (169) → 2 / 32 / 5 / 0 / 0 / 15, 12 SP spare.
- Placeholders I still need to fill: regulation end date, latest tournament. Show them as clearly marked empty states, not fake values.

## 6. Settings & legal
Theme (system/light/dark), dynamic color toggle, default format, notification opt-ins, backup/sync placeholder, data version + "Check for update", credits/licenses, and the disclaimer: "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."

Start with the design system and app shell, then show me Home, then the Damage Calc. Ask me before adding any dependency not listed above.
