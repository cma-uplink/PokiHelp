# PokiHelp 14-bit handoff

You are building **PokiHelp** by 14bitapps, a native Android companion app for Pokémon Champions, in **Kotlin + Jetpack Compose + Material 3**. This handoff restyles the existing PokiHelp design into the **14-bit** pixel-art look. The screens, navigation, components, behaviour and game logic stay the same as the previous handoff. Only the visual language changes, and the new look replaces the old one completely (there is no theme switch between them).

Reference PNGs of every 14-bit screen and system sheet are in `design/14bit/` (light and dark). Open them, and match spacing, hierarchy, pixel corners and color, before you write each screen. Where an older PNG in `design/` disagrees on visuals, the 14-bit PNGs win. Where a screen has no 14-bit PNG yet, use the older layout with the 14-bit tokens and components below.

## Ground rules
- Min SDK 26, target latest. Kotlin, Compose BOM (latest stable), Material 3, Navigation Compose, DataStore, kotlinx.serialization, Coil for sprites. No Hilt and no Room: keep the plain manual wiring the app already uses.
- Architecture: single-activity, MVVM + unidirectional data flow (`UiState` data classes, `StateFlow`), with clear packages: `core/designsystem`, `core/data`, `core/domain`, `feature/home`, `feature/dex`, `feature/calc`, `feature/teams`, `feature/meta`, `feature/settings`.
- Every screen ships in **light (Parchment) and dark (Ink navy)**, with `@Preview`s for both. **No dynamic color**: the brand palette is the identity on every device.
- Keep the Material 3 component structure (NavigationBar, TopAppBar, TabRow, ModalBottomSheet, Slider, Snackbar, FilterChip, SegmentedButton) and restyle it. Don't build a custom rendering engine.
- **Draw all chrome in code**: stepped corners, 2dp borders, hard shadows, bevels and fills. Images are only for Pokémon sprites, the mascot, seasonal banners and icons.
- Accessibility (hard rules): WCAG AA contrast on all text, chips and icons; 48dp touch targets (the visible tile may be 40–44dp inside a 48dp target); body text at least 14sp, nothing functional under 12sp; every status is an icon plus a word, never color alone; contentDescription on icon-only buttons; every animation has a reduced-motion version.
- **Pixel art stays sharp**: scale every pixel asset by whole numbers only, with nearest-neighbour filtering (`FilterQuality.None`). Pick the integer factor from physical pixels, `k = max(1, floor(targetDp × density / artPx))`, and centre the result, so a 16px icon never lands on a fractional scale.
- Don't invent game data. Sample data lives in `core/data/sample/` as JSON and loads through repositories. Gift codes and patch notes are **sample** data and must be labelled "Sample" in the UI.
- Work in small steps: theme first, then the component set, then one screen at a time. Build after each step and show me before moving on.

## 1. Design system (`core/designsystem`)

### Color scheme (brand palette, no dynamic color)
Map these to a Material 3 `ColorScheme` plus a `PokiExtendedColors` CompositionLocal for success, warning, shadow and bevel roles. Alpha colors are `#RRGGBBAA`.

Light · Parchment: background #F6ECD6, surface #F6ECD6, surfaceContainerLowest #FFF9EC, surfaceContainerLow #F1E4C8, surfaceContainer #EADBBB, surfaceContainerHigh #E2D0AC, surfaceContainerHighest #D8C49C, onSurface #2A1F35, onSurfaceVariant #5A4C62, outline #2A1F35, outlineVariant #B8A585, primary #8F4400, onPrimary #FFF9EC, primaryContainer #FFC83D, onPrimaryContainer #2A1F35, secondary #00617F, onSecondary #FFF9EC, secondaryContainer #8FE0FA, onSecondaryContainer #062A38, tertiary #A3204F, onTertiary #FFF9EC, tertiaryContainer #FFC1D4, onTertiaryContainer #3D0A1E, error #B42318, onError #FFF9EC, errorContainer #FFC7BF, onErrorContainer #410603, success #1C6E31, onSuccess #FFF9EC, successContainer #B6EBC1, onSuccessContainer #08300F, warning #7A5300, onWarning #FFF9EC, warningContainer #FFE07D, onWarningContainer #3A2900, inverseSurface #2A1F35, inverseOnSurface #F6ECD6, inversePrimary #FFC83D, shadow #2A1F35, cardShadow #C7B28A, bevelHi #FFFFFF8C, bevelLo #0000001F, scrim #2A1F35.

Dark · Ink navy: background #121430, surface #121430, surfaceContainerLowest #0B0C22, surfaceContainerLow #1A1D40, surfaceContainer #20244B, surfaceContainerHigh #282D58, surfaceContainerHighest #323866, onSurface #F6EEDA, onSurfaceVariant #B8BBDA, outline #04051A, outlineVariant #3E4580, primary #FFC83D, onPrimary #1C1405, primaryContainer #FFC83D, onPrimaryContainer #1C1405, secondary #6EDAFF, onSecondary #04212C, secondaryContainer #16496A, onSecondaryContainer #C8F2FF, tertiary #FF86B0, onTertiary #330716, tertiaryContainer #5E2040, onTertiaryContainer #FFD9E6, error #FF7466, onError #2B0402, errorContainer #621A14, onErrorContainer #FFDAD4, success #62E080, onSuccess #062B10, successContainer #17502A, onSuccessContainer #CFF7D7, warning #FFD447, onWarning #2A1F00, warningContainer #57440B, onWarningContainer #FFEFB5, inverseSurface #F6EEDA, inverseOnSurface #121430, inversePrimary #8F4400, shadow #04051A, cardShadow #04051A, bevelHi #FFFFFF24, bevelLo #00000059, scrim #04051A.

Rules of use:
- **primaryContainer (gold #FFC83D)** is the brand fill in both themes: primary buttons, the selected nav tile, the selected segment, the calc result card. Text on it is ink (onPrimaryContainer).
- **primary** is for accent text and icons on the background (#8F4400 on parchment, #FFC83D on navy).
- **outline** is the 2dp pixel border. **shadow** is the hard shadow behind buttons and controls; **cardShadow** is the one behind cards (tonal on parchment, ink on navy).
- Verdict colors keep their meaning: green = success/safe/buff, yellow = warning/% chance/roll, red = error/KO/nerf. Always pair them with an icon and a word.
- HP bar fixed colors (the bar sits on the gold card in both themes): track #3A2F4A, HP left #4CC764, roll range hatch #FFD447 / #B88A00 in 2dp stripes, ink #1C1428 border and 50% Sitrus tick.

### Type colors (`PokiTypeColors`, provided via CompositionLocal)
Format: type: chip / onChip / rim | light tint / onTint / accent | dark tint / onTint / accent.
- `chip` is the type chip fill, `onChip` its label (AA ≥ 4.5:1).
- `rim` is the chip's 2dp bottom bevel and the pedestal side.
- `tint` is the hero background and sprite-tile fill; `onTint` is text and icons on the tint (≥ 5:1).
- `accent` is stat bars, usage bars and the pedestal top (≥ 3:1 against the surface).

- normal: #9FA19F / #1C1428 / #676967 | #ECE7DD / #4D4852 / #838484 | #424456 / #E4E0D6 / #9FA19F
- fire: #E22527 / #FFFFFF / #931819 | #F9CFC5 / #661924 / #C42226 | #591A2D / #F7BEB5 / #E22527
- water: #2D83F2 / #1C1428 / #1D559D | #D5E1ED / #213D71 / #2A72D3 | #1B3A72 / #C4D8EE / #2D83F2
- electric: #FAC000 / #1C1428 / #A27D00 | #FEEEBD / #6F5415 / #A98205 | #614E20 / #FEE9AA / #FAC000
- grass: #3FA129 / #1C1428 / #29691B | #D9E7C5 / #284825 / #398C28 | #21442E / #C9E0B5 / #3FA129
- ice: #3DCEF3 / #1C1428 / #28869E | #D8F0ED / #275971 / #2C8BA5 | #215372 / #C9EDEE / #3DCEF3
- fighting: #FF8000 / #1C1428 / #A65300 | #FFE1BD / #713C15 / #D06805 | #633920 / #FFD7AA / #FF8000
- poison: #9141CB / #FFFFFF / #5E2A84 | #E9D4E5 / #472462 / #7F3AB2 | #3D2365 / #E0C5E3 / #9141CB
- ground: #915121 / #FFFFFF / #5E3515 | #E9D7C3 / #472A22 / #7F4821 | #3D292B / #E0CAB3 / #9A5F33
- flying: #81B9EF / #1C1428 / #54789B | #E6ECED / #415170 / #5F85AD | #384C71 / #DCE7ED / #81B9EF
- psychic: #EF4179 / #1C1428 / #9B2A4F | #FCD4D5 / #6B2443 / #CF3A6C | #5D2349 / #FBC5CC / #EF4179
- bug: #91A119 / #1C1428 / #5E6910 | #E9E7C2 / #47481F / #7F8C1A | #3D4428 / #E0E0B1 / #91A119
- rock: #AFA981 / #1C1428 / #726E54 | #EFE9D7 / #534B46 / #878166 | #47474C / #E9E3CE / #AFA981
- ghost: #704170 / #FFFFFF / #492A49 | #E2D4D3 / #3B2440 / #633A64 | #322346 / #D7C5C9 / #865E86
- dragon: #5060E1 / #FFFFFF / #343E92 | #DCDAEA / #2F306B / #4854C4 | #272E6C / #CECEE9 / #5060E1
- dark: #624D4E / #FFFFFF / #403233 | #E0D7CC / #352833 / #574447 | #2D273A / #D3C9C0 / #7B6869
- steel: #60A1B8 / #1C1428 / #3E6978 | #DFE7E2 / #35485B / #568CA2 | #2D445E / #D2E0DD / #60A1B8
- fairy: #EF70EF / #1C1428 / #9B499B | #FCDEED / #6B3670 / #C35CC4 | #5D3371 / #FBD3ED / #EF70EF

Move category colors (tile fill with an ink #1C1428 pixel icon): Physical #FF6A3D (burst icon), Special #4C8DFF (rings icon), Status #B0ABC2 (half-circle icon).

### Typography (all fonts are SIL Open Font License; bundle them in `res/font`)
- **Silkscreen** (Regular 400, Bold 700) is the pixel display font. It sits on an 8px design grid (1 pixel = 125 units of 1000), so use only whole multiples of 8sp: 16sp (2×), 24sp (3×), 32sp (4×) and 48sp (6×), with line height equal to size (titles 24/32). Never 12sp, and never fractional sizes. It goes on screen titles, section headers, tab labels, button labels, badges, chips, nav labels and the regulation chip.
- **Departure Mono** is the pixel number font. It sits on an 11px grid (1 pixel = 50 units of 550) and is tabular. Use 22sp (2×) for stat values, usage %, gift codes and scores, and 44sp (4×) for the big calc % result.
- **JetBrains Mono** 14/20 (tabular) is for dense tables: PWR/ACC/PP, base stats, damage rolls, SP spreads and patch before/after values.
- **Inter** is the readable body sans: card titles Bold 17/24, body large 16/24, body 14/20 (the minimum for body text), captions SemiBold 12/16 (captions only).
- Turn off font synthesis; use `fontFeatureSettings = "tnum"` wherever Inter shows numbers.

### Pixel shape spec
- Stepped corners, made from a `GenericShape` polygon (a `PixelCornerShape(stepDp, steps)`):
  - **c2**: 1 step × 2dp, for chips and tiles ≤ 32dp.
  - **c4**: 2 steps × 2dp, for buttons, fields, cells and icon buttons.
  - **c6**: 3 steps × 2dp, for cards and panels.
  - **c8**: 2 steps × 4dp, for the detail hero (bottom corners only), bottom sheets (top corners only) and the banner.
- Border: 2dp in `outline`, following the stepped shape (`Modifier.border(2.dp, outline, PixelCornerShape)`).
- Hard shadow: no blur. Draw the same shape offset behind the element, then the border on top:
  - 4dp / 4dp for cards, primary and secondary buttons, the swap button;
  - 2dp / 2dp for chips, segmented controls, icon buttons, search, the selected nav tile and small badges.
- Bevel: inset 2dp; a highlight on the top and left edges (`bevelHi`) and a shade on the bottom and right (`bevelLo`). Raised surfaces only.
- Pressed: translate by the shadow offset (+4/+4 or +2/+2), shadow 0, bevel inverted. Snap the press in over 60ms in 2 steps.
- Disabled: shadow 0, bevel off, 45% opacity.
- Selected: gold fill (primaryContainer) with ink label. For item cards, a 2dp primary border.
- Bars (stat, usage, SP slider): square-ended, 2dp border, fill split into 6dp blocks with 2dp gaps. The SP gain segment is `success`. Track heights: stat 12dp, usage 10dp, SP slider 16dp; the slider thumb is a 20×36dp raised block.
- Dashed separators: 2dp dashes in `outlineVariant` between list rows.

### Spacing
4dp base, layouts snap to 8dp. Screen margin 16dp. Card padding 14–16dp. Gap between cards 20dp, which leaves room for 4dp shadows. Gap between controls 10–14dp. Touch target 48dp. Pixel art at 1×, 2×, 3× or 4× only.

### Elevation
No soft M3 elevation. Depth comes only from the hard shadow, the border and the bevel. Ordered from lowest to highest: page surface → card (cardShadow 4dp) → control (shadow 2dp) → sheet (no shadow, sits over a 55% scrim).

### Motion (`PokiMotion`)
- Step easing: menus and sheets move in whole-dp steps. A sheet slides up in 4 steps of 16dp over 160ms; tab content swaps with a 3-frame wipe at 40ms per frame.
- Buttons: press 60ms in 2 steps; release 80ms.
- Sprite idle bob: 2dp up and down, 600ms per frame, 1.2s loop.
- Score count-up for calc %, usage % and the team score: digits tick every 30ms for 450ms, then the verdict badge stamps in (120% → 100% in 2 steps).
- Shared element: the list sprite and pedestal move to the hero in 4 whole-pixel steps (200ms), then scale 1× → 4× in integer jumps.
- Predictive back: the page scales from 100% to 92% in 2% steps as the gesture moves; the sprite returns to its row.
- Bars fill block by block, 30ms per block.
- Reduced motion (`Settings.Global.ANIMATOR_DURATION_SCALE == 0` or the in-app toggle): no bob, no snowfall, no count-up or bar fill (show final values), and a 100ms cross-fade instead of slides and wipes.

### Reusable components (build these first, each with previews in both themes and in rest / pressed / disabled / selected states)
TypeChip (24dp, c2, rim bevel), FilterChip (40dp, c2, 2dp shadow, check icon when selected), SegmentedControl (c4 track, c2 segments, gold selected), PixelTabRow (Silkscreen 16, 4dp gold underline block, 48dp tabs), PixelButton (primary gold / secondary lowest / icon 44dp), StatBar, SpSlider, PokemonListRow (72dp, sprite tile with pedestal), MoveRow (60dp, category tile, JetBrains Mono numbers), WeaknessGroup (56×40 Departure Mono pills: 4× error, 2× errorContainer, ½ successContainer, ¼ success, 0 inverseSurface), CalcResultCard, KoVerdictBadge (red OHKO with warn icon / yellow nHKO or % chance with clock icon / green "Safe" with shield icon), ThreatMatrixCell (Survives shield / KO'd cross / Faster bolt / Roll clock), TeamCard, UsageBar, TrendChart (stepped 4dp primary line, 2 gridlines, square end marker), PixelCard, PixelBottomSheet (c8 top, 3-dash handle), PixelSnackbar (inverseSurface, icon + text + action), PixelSearchBar (56dp), PixelTopAppBar, PixelNavigationBar, SpriteSlot (tint tile + pedestal + sprite or silhouette), Skeleton (blocks in surfaceContainerHighest), EmptyState (Bitto pose + Silkscreen title + body + one button).

## 2. App shell
- Bottom NavigationBar: 5 destinations, Home, Dex, Calc, Teams, Meta. It is 88dp tall on surfaceContainer, with a 2dp outline top border and a bevel. Each item has a 2× (32dp) pixel icon and a Silkscreen 16 label. The active item gets a gold 56×36 c4 tile with a 2dp shadow and an ink icon.
- Top app bar on every main screen, from left to right:
  - the title in Silkscreen Bold 24;
  - a search icon button (44dp tile, 2× icon) that opens global search, with results grouped by Pokémon, moves, abilities, items, teams and players;
  - a **Doubles/Singles segmented toggle** labelled "2v2" / "1v1" (content descriptions "Doubles" / "Singles"). It is stored in DataStore, observed app-wide, and changes spread damage, usage and analysis;
  - the **regulation chip "M-D"** (secondaryContainer), which opens the Regulation page;
  - a profile button showing Bitto at 1×.
- Detail screens push over the shell, hide the nav bar, use predictive back, and use **SharedTransitionLayout** for the sprite slot (list tile → hero) and the name.

## 3. Screens (designed in `design/14bit/`)
1. **Design system sheets**: `tokens`, `components_light`, `components_dark`, `pixel-art`.
2. **Home** (`home_*`, `home-full-scroll_*`), in this order:
   - Seasonal banner (190×56 px art at 2×, with the season tag and regulation label drawn in code).
   - Search bar.
   - Active regulation card (secondaryContainer; "Ends [END DATE]" stays a placeholder until real data exists).
   - Meta snapshot with a Tour/Ladder toggle and the top 3 with block usage bars.
   - Daily quiz with a flame streak badge (answers mark ✓/✗ with a word).
   - My teams.
   - **Mystery Gift** card (Sample label; code in Departure Mono 22; reward and expiry; Copy button that changes to "Copied" with ✓).
   - **Latest updates** (Sample label; before → after in JetBrains Mono with a ▲ Buff / ▼ Nerf tag).
   - **Latest winner** (6 sprites on pedestals; "[Event name] · [Player]" stays a placeholder until live data).
3. **Pokémon detail** (`detail-*`):
   - Hero: type tint with c8 bottom corners; back, favorite, compare and open-in-calc icon buttons; sprite at 4× on a 3× pedestal (idle bob); "#0445" in Departure Mono 22; name in Silkscreen Bold 32 (24 when longer than 10 characters); type chips; the "Legal" / "Upcoming" badge.
   - Controls: a form segmented control (Base / Mega / Mega Z) and a Shiny toggle button with a sparkle icon.
   - Six tabs: Stats, Usage, Counters, Matchups, Moves, Abilities.
   - Stats: rows with a Silkscreen label, a Departure Mono value, a block bar with the SP-gain segment, and the base value in JetBrains Mono; a total row; the **Stat Points (SP)** card with an info button that expands "Champions' version of EVs…", a 6-tile stat picker, the SP slider with a value tile, a "from → to" line and a nature control.
   - States: Mega + Shiny (the shiny sprite is tinted tertiary), and Mega Z, whose Stats and Moves show the "Moves not announced yet" / "Coming with the next update" empty state with Bitto thinking. Never show invented Mega Z numbers.
   - Move detail and ability detail open as PixelBottomSheets (`detail-move-sheet_*`).
4. **Damage Calc** (`calc-*`):
   - Tool chips: Damage, SP Optimizer, Speed tiers, Team calc, Threats, Benchmarks.
   - Result card on gold:
     - headline in Silkscreen 16;
     - KO verdict badge;
     - big % range in Departure Mono 44, counting up;
     - "x–y of HP · 16 rolls" line in JetBrains Mono;
     - the HP bar with an "HP" ink tag;
     - legend (HP left / Roll range);
     - the plain-English sentence;
     - an expandable list of all 16 rolls.
   - "Same hit, other item" strip.
   - Attacker card: sprite slot, "Meta set" auto-fill, move selector field that opens the move picker sheet, Atk boost stepper.
   - Swap button.
   - Defender card: Intimidate toggle and status chip.
   - Collapsible Field panel.
   - Combo and Benchmark buttons.
5. Next, using the same system: Meta (usage rankings with Usage / Wins / Ladder / Trending tabs and team share %, tournament list), Mystery Gift codes list, Updates feed, My Pokémon (saved builds), Team damage calculator (6 vs one threat grid), Speed tiers, SP Optimizer, Team analysis, Dex list and grid, Team list and builder, onboarding (3 screens with Bitto), offline (Bitto sleeping, "last updated" stamp), error (Bitto error) and the data-updated snackbar. Use the older PNGs in `design/` for these layouts until 14-bit versions exist.

## 4. Game logic (`core/domain`, unit-tested; unchanged)
- Level 50, IVs fixed. **HP = base + SP + 75; other stats = floor((base + SP + 20) × nature)**, nature 1.1 / 1.0 / 0.9. SP: 66 total, max 32 per stat.
- Stat stages: +n = (2+n)/2, −n = 2/(2+n).
- Damage (Gen 9 order): `base = floor(floor(floor(2*50/5+2) * BP * A / D) / 50) + 2` → spread ×0.75 (doubles, multiple targets) → weather → crit ×1.5 → random rolls 85–100 (`floor(base*r/100)`) → STAB ×1.5 → type effectiveness → final modifiers (Life Orb 5324/4096, Expert Belt 4915/4096 on super-effective hits, Reflect 2732/4096 in doubles or 0.5 in singles, Friend Guard 0.75). Use pokeRound (round half down) where the games do. Helping Hand = BP × 1.5. Choice Band = Atk × 1.5. Grassy Terrain = ×1.3.
- KO chance: exact probability across the 16 rolls per hit, with Sitrus Berry healing 25% once the target drops to 50% HP or below. Verdict text: "Guaranteed OHKO", "Guaranteed 2HKO", "7.8% chance to 2HKO". Badge text: "OHKO", "2HKO", "7.8% 2HKO", "Safe".
- SP Optimizer solver, team analysis and scores: unchanged from the previous handoff.
- Unit tests: the stat formula; the damage rolls (Adamant 32-Atk Garchomp Earthquake, spread, Life Orb, into −1 Atk from Intimidate vs Impish 32 HP / 32 Def Incineroar = 94–112 of 202 HP, 7.8% chance to 2HKO with Sitrus); the optimizer (Sneasler → 2 / 32 / 5 / 0 / 0 / 15, 12 SP spare).

## 5. Sample data (keep it in JSON)
- Garchomp #445 Dragon/Ground, base 108/130/95/80/85/102 (BST 600), Lv50 0-SP 183/150/115/100/105/122, abilities Sand Veil, Rough Skin (Hidden). Weak to Ice ×4, Dragon ×2, Fairy ×2; resists Fire, Poison, Rock ×½; immune to Electric.
- Mega Garchomp 108/170/115/120/95/92 (BST 700), Sand Force. Mega Garchomp Z: form exists, stats and moves not in the data yet (empty states).
- Reg M-D tournament usage: Rillaboom 63.8%, Sneasler 37.1%, Heatran 33.3%. Ladder: 50.2% / 33.2% / 33.0%. Garchomp ladder usage 18.7%, brought 54.6%, win rate when brought 48.8%.
- Sample team "Rain Balance": Garchomp, Incineroar, Rillaboom, Sneasler, Pelipper, Greninja (score 89).
- Sample gift codes (fake, labelled Sample): SNOWBIT-14 ("Sample reward: 3 Ability Capsules", ends Jan 4), PKHLP-2V2CUP ("Sample reward: 1 Mint of choice", ends Jan 18).
- Sample patch notes (fake, labelled Sample): Rillaboom Grassy Glide power 55 → 50 (▼ Nerf), Garchomp Speed 102 → 104 (▲ Buff).
- Placeholders still to fill: regulation end date, latest tournament event and player.

## 6. Settings & legal
Theme (system / light / dark), default format (Doubles / Singles), reduced motion, notification opt-ins, data version + "Check for update", credits/licenses (list the four OFL fonts and their copyright lines), and the disclaimer: "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company." The dynamic color toggle is removed.

Start with the design system and component set, then the app shell, then Home, Pokémon detail and the Damage Calc. Ask me before adding any dependency not listed above.
