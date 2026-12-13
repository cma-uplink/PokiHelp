Design a native Android app called PokiHelp: a free companion app for the game Pokémon Champions. It serves every level of player. Casual players get a clean Pokédex with plain-English help. Hardcore players who want to go pro get damage calcs, Stat Point spread optimizers, tournament meta data and team analysis. The app must feel premium and polished, like a first-party Google app, never cheap or cluttered. Hardcore density must never overwhelm casual users: use progressive disclosure, with simple answers on top and details behind a tap.

=== PLATFORM RULES (must be buildable in Jetpack Compose + Material 3) ===
- Material 3 / Material You: tonal surfaces, M3 type scale, 8dp grid. Use M3 components: NavigationBar, SearchBar, FilterChips, SegmentedButtons, Cards, TabRow, ModalBottomSheet, ListItem, Sliders, Snackbar.
- Light and dark themes. Dynamic color support, plus a fixed brand palette fallback.
- The 18 Pokémon type colors as accents (type chips, stat bars, headers). WCAG AA contrast on all text and chips. Minimum body text 14sp; nothing functional under 12sp.
- Phone portrait, 412×915dp frames. Large touch targets (48dp).
- Motion: describe it per screen. Shared-element transition from list sprite to detail header, predictive-back friendly, spring-based micro-interactions, number count-up on calc results.

=== STYLE DIRECTION ===
Dark pro tool. Dark first: near-black tonal surfaces (around #0E0F13 base, #15161C containers), dense but well-spaced data, sharp accent color (periwinkle ~#8FA2FF as brand primary), type colors as the main color source, and green/yellow/red stat and verdict semantics. It should feel like a competitive analytics tool, closer to a trading or esports stats app than a toy. Light theme still required, as a derived "light pro" version with the same density and accents.

=== GAME FACTS THE DESIGN MUST REFLECT ===
- All battles are level 50. IVs are fixed. Champions uses Stat Points (SP) instead of EVs. Label them "Stat Points (SP)", with a tap-to-explain note "Champions' version of EVs". Formula: HP = base + SP + 75; other stats = base + SP + 20; nature ±10%.
- Mega Evolution exists; show Mega forms as a form switcher.
- Two formats: Doubles (VGC, main focus) and Singles. A global Doubles/Singles segmented toggle in the top app bar changes calcs, usage data and analysis everywhere.
- Regulations (e.g. "Reg M-D") define legal Pokémon; show the active regulation as a chip in the top bar.

=== INFORMATION ARCHITECTURE ===
Bottom NavigationBar, 5 destinations: Home, Dex, Calc, Teams, Meta.
Top app bar on every main screen: global search icon, Doubles/Singles toggle, regulation chip, profile/settings icon.

--- 1. HOME ---
- Dashboard: meta snapshot (top 5 usage + biggest risers/fallers this week), latest tournament winner's team, my teams (quick open), current regulation card with end date, upcoming tracker card.
- Daily quiz card: type matchup or speed tier question, with a streak counter.
- Learn section: beginner guides (doubles basics, Stat Points, natures, Megas, speed control, how to read a calc) as clean reading pages. Glossary page.
- Global search: one search across Pokémon, moves, abilities, items, teams and players, with grouped results.

--- 2. DEX ---
- Pokémon list: search, filter chips (type, Mega, Upcoming, Favorites), sort (number, name, BST, Speed, usage %), list/grid toggle. Row: sprite, number, name, type chips, BST, usage %. About 370 Pokémon.
- Pokémon detail: large sprite header with Normal/Shiny toggle, favorite star, "Champions legal" or "Upcoming" badge, Mega form switcher. Tabs:
  - Stats: level-50 values with bars, BST, and an interactive SP slider preview with nature picker.
  - Moves: learnable moves with type, category icon, power, accuracy, PP; filters.
  - Abilities: descriptions; hidden ability marked.
  - Matchups: defensive weakness groups ×4 ×2 ×½ ×¼ ×0.
  - Usage: usage %, then the most common moves, items, abilities, natures, SP spreads and teammates, each as % bars. Usage trend line chart. Source toggle (Tournament / Ladder).
  - Counters: checks & counters ranked by meta relevance, each with a one-line reason. Plus "Common sets explained": plain-English summary per common set.
- Move detail and Ability detail as bottom sheets: stats, description, who learns it.
- Items list + detail.
- Type tools: interactive 18×18 type chart (tap-a-type mode for phones), coverage checker (pick up to 4 move types and see what they hit), dual-type defense lookup.
- Compare: two Pokémon side by side (stats, typing, abilities, movepool overlap).
- Shiny gallery: grid of normal/shiny pairs, animated where available.
- Upcoming: announced/not-yet-legal Pokémon and forms, with dates.

--- 3. CALC ---
- Damage calculator. The flagship screen, so design it with extra care:
  - Attacker card and Defender card, each with Pokémon, form, ability, item, nature, SP spread, stat boosts and status. "Auto-fill meta set" button loads the most common tournament set.
  - Field panel (collapsible): weather, terrain, Reflect/Light Screen/Aurora Veil, Helping Hand, Friend Guard, spread move, crit, Tailwind.
  - Result: big damage % range, KO verdict ("Guaranteed 2HKO", "37.5% chance to OHKO"), HP bar with damage range overlay, plus a plain-English sentence ("Your Garchomp survives this 94% of the time unless it's a crit").
  - "With vs without item" comparison strip: the same hit across item options.
  - Combo mode: add a second attacker/move and chip damage (sand, Rocky Helmet), with Sitrus healing between hits.
  - Save as benchmark.
- SP Optimizer: add goals ("Survive Garchomp Earthquake + Rillaboom Grassy Glide", "OHKO Incineroar with Close Combat", "Outspeed Sneasler under Tailwind"). Output: one spread meeting all goals, a pass/fail badge per goal, leftover SP, with/without item toggle. Must feel like a satisfying puzzle solver.
- Speed tools: meta speed tier list (toggles: Tailwind, Trick Room order, Scarf, +1, paralysis), head-to-head speed compare, priority move list by bracket, speed control lookup (who has Tailwind, Trick Room, Icy Wind and so on).
- Threat matrix: my Pokémon vs the top 30-50 meta threats as a scrollable grid. Cells show survives / KOs / outspeeds, using clear colored icons plus text, never color alone.
- Saved benchmarks list: re-checks automatically when a spread changes; pass/fail states.

--- 4. TEAMS ---
- Team list: folders (by regulation), team cards with 6 sprites, archetype tags, win rate. Duplicate, import (Showdown/PokePaste text), export, share-as-image card.
- Team builder: 6 slots; full set editor per slot (Pokémon, Mega, ability, item, nature, 4 moves, SP spread with live final stats). Only legal choices offered. Legality warnings inline.
- Team analysis:
  - Defensive grid: 6 members × 18 types; stacked weaknesses flagged.
  - Offensive coverage: types hit super-effectively; holes nobody hits well.
  - Role checklist: Fake Out, speed control, redirection, Intimidate, spread damage, Protect, and so on.
  - Team score + plain-English summary of strengths and weaknesses.
  - Top threats to this team, ranked by usage × danger.
- Suggestions: teammates that patch holes, moves that fix coverage or turn likely KOs into guaranteed KOs, item/SP fixes ("Assault Vest survives X"). Swap comparison: before/after preview of score, threats and coverage.
- Battle prep:
  - Matchup planner: pick or enter an opposing team. Suggested bring-4, leads, key threats, calcs vs their likely sets.
  - Game plan notes per team and per matchup.
  - Win/loss tracker: log matches; charts of win rate by archetype and worst matchups.
  - Team preview practice: random meta team, you pick bring-4 and leads, then compare with the app's suggestion. A training mode.
- Starter teams: curated easy teams with a how-to-play note.

--- 5. META ---
- Usage rankings: list with usage %, trend arrows, source toggle (Tournament / Ladder), regulation filter.
- Meta tier list: S/A/B/C tiers auto-generated from usage and win rate.
- Tournaments: recent events (name, date, players, winner). Event detail: top cut with full team sheets. "Copy team to builder" button.
- Archetypes: Trick Room, Tailwind, Sun, Rain, Sand, Hyper Offense and so on, with usage and win rate, example teams.
- Common cores: popular pairs and what each core is weak to.
- Player search: player profile with tournament history and teams used.
- Regulation page: legal Pokémon, banned items, clauses, dates.
- Balance patches: before/after diff views for stat, move and ability changes.

--- SETTINGS ---
Theme (system/light/dark), dynamic color, default format, notifications (new regulation, patch, major tournament results; opt-in toggles), cloud backup & sync (Google sign-in) plus local backup export, data version + "check for update", home screen widget picker, credits/licenses, and the disclaimer "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."

--- WIDGETS ---
Android home screen widgets: (1) top 5 usage, (2) quick type-matchup lookup. Design them in Material 3 widget style.

=== STATES ===
Skeleton loading, empty states (no teams yet, no search results), offline (uncached sprite = clean silhouette placeholder; meta data shows "last updated" timestamp), error, "data updated" snackbar, first-launch onboarding (3 screens: what the app does, pick format, pick theme).

=== SAMPLE DATA (use real values) ===
Garchomp #445, Dragon/Ground, base 108/130/95/80/85/102 (BST 600). Champions Lv50 0-SP stats: 183/150/115/100/105/122. Abilities: Sand Veil, Rough Skin (Hidden). Weak: Ice ×4, Dragon ×2, Fairy ×2. Resists: Fire, Poison, Rock ×½. Immune: Electric.
Current Reg M-D tournament usage top 3: Rillaboom 63.8%, Sneasler 37.1%, Heatran 33.3%. Also use Incineroar, Garchomp, Pelipper, Greninja in teams and lists.

=== DELIVERABLES ===
1. Every screen above in light and dark. Prioritize Pokémon detail, Damage Calc, SP Optimizer, Team analysis and Home if you must order the work.
2. A component sheet: type chip, stat bar, SP slider, Pokémon list row, move row, weakness group, calc result card, KO verdict badge, threat matrix cell, team card, usage % bar, trend chart style, tab style, empty/loading states.
3. Design tokens: color roles (M3 scheme), type colors, typography scale, spacing, corner radii, elevation, motion durations and easing. These will be turned into a Jetpack Compose theme.
