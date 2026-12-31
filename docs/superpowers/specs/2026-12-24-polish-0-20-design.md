# 0.20.0 polish: speed, feel, fewer taps (design)

Approved by the owner on 2026-12-24 ("Do all" on the 38-item list). No new features: every item improves something that exists.

## Intent
Make Wardeko feel faster, more alive and less fiddly. Success = quicker launch and first screens, no stutter on lists/sliders/search, every touch answers with the app's own pixel motion and feedback, and the common flows lose needless taps.

## Constraints (all binding)
- Libraries: only `androidx.profileinstaller` (runtime) and the AndroidX baseline-profile Gradle plugin + `androidx.benchmark:benchmark-macro-junit4` / `androidx.test.uiautomator` in a build-time-only test module. Nothing else new.
- Pixel design system wins: stepped motion (PokiMotion tokens), `rememberReducedMotion()` snaps every new animation, feedback goes through `rememberFeedback()` (honours Haptics/Sounds settings).
- Text rule (one line, shrink to floor, then ellipsis), one face per row (LabelGroup), 48 dp targets, fits 360 dp × 1.3, one gold action per screen state.
- No Row(IntrinsicSize.Min) around PixelButton/SpriteSlot; no fillMaxHeight in heightIn(min)-only or scrolling parents.
- `${AppIdentity.APP_NAME}` instead of a literal "Wardeko" in code strings. CRLF in the working tree.
- Data behaviour unchanged: newest valid copy wins, bundled copy trusted, live data first, Smogon fallback, credits/dates unchanged.
- Lint stays at 0 errors; warnings do not grow past 17.

## The 38 items
Speed
1. Baseline profile: `:baselineprofile` module (com.android.test) whose generator walks Home → Dex (scroll) → a Pokémon page (each tab) → Calc → Teams; `profileinstaller` in the app so sideloaded installs get it. If the plugin can't run with AGP 9.5, ship a hand-written `app/src/main/baseline-prof.txt` (app package rules) plus profileinstaller.
2. Game data parses once per launch: read `dataVersion` cheaply (side file written on download, or a streaming peek) and parse only the winner; load starts in `PokiHelpApp.onCreate` on IO; `decodeFromStream`.
3. Same version-first load for the meta files.
4. List rows share one text measurer and one number-cell width per list; replace the per-row BoxWithConstraints with a custom Layout.
5. Sprite tile: shadow drawn from the same painter (one request); pixelSurface frame paths cached (`drawWithCache`).
6. No theme flash: read theme/format before first frame; hold the system splash until known. Sprite file checks move off the main thread (in-memory saved-id set).
7. Pokémon page opens without the per-open roster/default-move work: cache per GameData (also for Calc and Speed rosters).
8. Slider edits recompute on Dispatchers.Default with latest-wins (Detail, Calc, Speed).
9. Dex query parsing + row building move into DexViewModel on Default with a short debounce.
10. AppContainer: http, updaters, brainHub `by lazy`; WorkManager initialised on demand (remove the startup initializer).
Plus the small ones from the speed scan: remember top-bar measurements by width, `contentType` on mixed lazy lists, missing keys (SpeedScreen, SuggestPokemon), cache the dissolve clip path per frame/size.

Feel
11. Tab content steps in from the swipe/tap direction (shared wrapper used by the six tabbed screens; fade under reduced motion → snap).
12. Bars fill block by block (`barBlockMs`); Calc HP bar follows the counting %; scores count up.
13. `Modifier.animateItem()` on keyed lists (teams, saved calcs, watchlist, folders, collection).
14. Team slot drag: lift on pickup, others shift live, stepped settle, Step feedback per slot crossed, Success on drop, via rememberFeedback.
15. Sheets slide in stepped (`sheetInMs`/`sheetOutMs`); dialogs pop in 2–3 frames.
16. Calc swap: short stepped criss-cross of the two tiles.
17. Success/Reject feedback wherever a result snackbar shows (copy, save, import, failures).
18. Unboxed PixelIconButton fires Tap feedback.
19. Pixel press for list rows (flat stepped highlight + Tap) replacing the round ripple app-wide.
20. Skeletons shaped like their content on the screens that show a single slab.
21. Offline pose when there is no network; Searching pose / progress while checking.
22. Visual clean-up: PixelIconButton for back/close, PixelDivider everywhere, pokiType instead of MaterialTheme.typography.

Fewer taps
23. Clear (X) on every search bar listed in the QoL scan.
24. Re-tapping the current bottom tab scrolls to top; on Dex it also focuses search.
25. Keyboard hides on the Search action and when results are dragged.
26. Pokémon page opens on the last-used tab unless a tab was requested (saved in preferences).
27. Changing Pokémon-page tab while scrolled lands at the top of the new tab.
28. One scroll state per Dex tab.
29. Long pickers (Calc Pokémon/move, team picker) open with the search focused.
30. "From your teams" in the Calc Pokémon picker.
31. Undo snackbar for Calc "Clear recent", Planner "Clear", Counters "Clear", Field "Clear all".
32. Deleting a match: delete at once + Undo, no "can't be undone" dialog.
33. Meta Usage search text kept at screen level.
34. Dex search/filters/tab and the Pokémon-page tab survive process death (SavedStateHandle).
35. One word per action ("Try again" everywhere for retry; consistent Clear wording; full stops); "Search Pokémon" capital P.
36. Tracker search uses the shared typo-tolerant matcher.
37. Team editor remembers scroll per tab.
38. Long-press a team card opens its options sheet.

Share card (added 2026-12-24 after the owner showed another site's team card: "have our own style and feel as well")
39. Redesign "Share as image" in Wardeko's own style, not a copy: follows the app theme; header with the lantern mark, team name and format line; 2 × 3 grid of type-tinted stepped panels (sprite, name + type badges, item icon + item, ability, nature ▲/▼ in the stat-block colours, SP line, 4 move pills in move-type colours with type glyph and sword/hat/scroll category badge); footer "Made with Wardeko" + a QR of the team code ("Scan in Wardeko to copy this team").

## Approaches
- Ship as one release (0.20.0) built in parallel worktrees grouped by file area, merged in waves with a full gate per wave — chosen: fastest, keeps conflicts small.
- One release per group — rejected: six releases in a day means six update pop-ups for players.
- Pager rewrite for tabs — rejected: the Pokémon page's collapsing single-list header would break; a content wrapper gives the slide without that risk.

## Left to the builders
Exact animation curves within the PokiMotion tokens, debounce length (≈150 ms), Layout details, test shapes. Each item gets at least one JVM test where there is logic to pin.
