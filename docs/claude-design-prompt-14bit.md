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
