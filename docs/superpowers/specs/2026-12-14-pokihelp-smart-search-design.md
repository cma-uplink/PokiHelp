# PokiHelp — smarter Pokédex search and recent searches (design)

Date: 2026-12-14. Release C. Goal: search forgives typos, understands filters typed into the box, and remembers recent searches. Applies to the Home search box and the Dex search.

## Data that exists (core/data/GameData.kt)
Species: `name`, `types`, `baseStats` (hp/atk/def/spa/spd/spe, `total`), `abilities` (ids in slot 0/1/H), `learnset` (move ids; Megas carry the full list), `status`. Moves and abilities have `id` and `name`. So type, stat, move and ability filters are all answerable offline.

## 1. Typo-tolerant matching (core/domain/SmartSearch.kt)
- Both sides go through `normalizeForSearch` (accents, case and punctuation dropped).
- `matchRank(name, q)`: 0 exact, 1 prefix, 2 substring, then 3 + d for a fuzzy match, where d is the edit distance (Damerau, so swapped letters cost 1) between q and the closest *prefix* of the name. Prefix distance lets "charizrd" find "Charizard-Mega-X" too.
- Allowed edits scale with query length: under 5 letters none, 5–7 letters 1, 8+ letters 2. Short queries stay exact so "char" does not pull in Chandelure.
- Cost: one small DP table per name (about 8 x 15 cells); the ~400 species, 525 moves and 232 abilities are scored in well under a millisecond per keystroke, so no debounce is needed in the Dex.
- Data names are normalized once and cached (`normalizedName`), so a keystroke only normalizes the query.
- The same matcher runs in the team and calc pickers (they share `rankByName`) and the Stat tiers search.
- Ranking: Home orders by rank, then name. The Dex keeps the user's sort (No., Name, BST, Speed) for direct matches (exact, prefix, substring) and puts typo matches after them, closest first.

## 2. Filters in the query (core/domain/SmartSearch.kt)
Plain-text tokens; everything else is the name text.
- `type:fire` — has that type (several allowed; all must match).
- Stat comparisons: `hp atk def spa spd spe bst`, also `attack defense defence spatk spdef speed total`, with `> >= < <= =`; spaces around the sign are fine (`speed > 100`, `spe>100`, `atk>=120`).
- `move:protect` — learns the move. `ability:intimidate` — has the ability. Multi-word names: `move:"close combat"` or `move:closecombat`. An unclosed quote takes one word, as if unquoted, so `move:"close com garchomp` never swallows the rest.
- A filter still being typed (`spe >` with no number, a bare `type:`) is left out. If nothing else is in the box, Home keeps its last results rather than showing "No results"; the Dex shows the whole list.
- Values are resolved with the same matcher (exact, prefix, then typo), so `move:protct` still means Protect and the chip shows what was understood.
- A value that matches nothing becomes an "Unknown" chip (warn icon + words) and is ignored, so the list never empties because of one typo.
- Filters are about Pokémon: on Home a query with filters shows Pokémon only, only those the Dex lists (legal, no battle-only formes), strongest (BST) first when there is no name text, else by match then name. The group title gives the true count ("Pokémon · 20 of 64") and an "Open in Dex" row carries the query to the Dex Pokémon tab; in the Dex they apply on the Pokémon tab (Moves/Abilities/Items tabs keep plain name search, now typo-tolerant).

## 3. UX
- Active-filter chips under the search field (Dex Pokémon tab and Home): "Fire type", "Speed > 100", "Learns Protect", "Has Intimidate". Each chip has a cross icon; tapping it removes that token from the text, cut at its own place (so `spe>100 spe>10` loses the right one). An unknown value keeps its chip even when nothing else is searched.
- Dex Pokémon tab: a "Filters" chip (bars icon + word, read as a button) at the start of the type chip row opens a sheet; while any filter is in the query it shows selected (gold + check), like other selected chips. The sheet that builds tokens for people who do not know the syntax: stat (segments) + At least / At most + a stepper value (steps of 5, BST 10) with one-tap presets (80/100/120, BST 500/550/600); Learns a move (search, best 4 matches); Has an ability (same). Types stay on the existing type chip row. Adding closes the sheet.
- Hint (one line, shown with the recent searches and in the sheet): "Try: type:fire speed>100 move:protect ability:intimidate".

## 4. Recent searches
- Preferences (additive): `recentSearches: Flow<List<String>>`, `addRecentSearch(q)`, `clearRecentSearches()`. Newest first, no duplicates ignoring case (the newest spelling wins), at most 8. Stored newline-separated (the field is single-line).
- A query is recorded when the keyboard Search key is pressed or a Pokémon is opened from a non-empty query.
- Shown when the search field is focused and empty (the Dex shows the newest 4, Home all 8; the Dex resets this when its field scrolls away): "Recent searches" with a Clear all button, each row 48dp with a clock icon; tapping fills the field.
- `PixelSearchBar` gets an optional `onFocusChange` (additive).

## Rules
House components only (PixelSearchBar, PixelFilterChip, PixelIconButton, SegmentedControl, PixelBottomSheet, PixelButton), no new dependency, 48dp targets, icon + word, works at 320dp and font 1.3. Unit tests: parser, fuzzy matcher, ranking, Dex and Home integration, preferences.
