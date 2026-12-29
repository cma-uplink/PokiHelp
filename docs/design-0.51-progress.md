# Wardeko design 0.51: progress

Source: `C:\Claude Projects\PokiHelp-design\wardeko-0.51\designs` (BUILD-PROMPT.md, screens/HANDOFF.md, one picture and markup file per board).
Branch: `design-051`. Mapped on 2026-12-28 against 0.50.0 (0ef02f75). 458 boards: 277 change · 120 needs logic · 48 restyle · 13 new.

- **State:** restyle (same content, new look) · change (content, order or behaviour differs) · new (screen or state does not exist) · needs logic (a value, state or calculation is missing).
- **Done** becomes "yes" only after the app's screenshot was compared with the board. The states come from reading code and board texts; a note that starts with "unsure:" was not settled.
- Files are relative to `app/src/main/java/app/pokihelp`. Boards for 0.51.0 features (Draws in, move order) need branch `preview` merged first.

## Owner's answers (2026-12-28, fixed rules)

1. Live data has no usage %: show ranks and places. A % only on Smogon data, labelled as such.
2. A nature or Stat Point change no longer starts a new team record. Old matches stay (tested migration or a second key).
3. Rank goal: a number that ticks itself off.
4. Daily quiz: ten questions, one try.
5. Every feature no board shows stays, in a menu or behind an arrow.
6. Feedback and crash reports go to GitHub, not to a mail address.
7. My Pokémon builds get a Save button.
8. Best 6 keeps searching after the page is left, then a message says it is ready.
9. After a Best 6 is saved, the result stays on screen.
10. Don't suggest does not hide a Pokémon in the manual picker; it only marks it.
11. A locked move must be unlocked before it can be replaced by hand.
12. Pixel font: the app's own Wardeko Pixel, not Departure Mono.
13. Texts stay in code, word for word from the boards; no move to string resources.
14. The widget keeps its "Battle data provided by" credit.
15. T3e's Trick Room tip is corrected: one Speed point less on Farigiraf.

Everywhere else the app's own rules and limits stay (list below).

## Phases

| Phase | Content | State |
|---|---|---|
| 0 | Plan | done, answered on 2026-12-28 |
| 1 | Shared parts: tokens, type, shapes, icons, A9, the hand-off table, Z1 to Z14, debug preview screen | done |
| 2 | Batch 1, Home | done 2026-12-29: reviewed, fixed, merged; tested together with Settings |
| 3 | Batch 2, Dex | done 2026-12-28: reviewed, fixed, merged; 4,747 logic tests (0 failed, 1 skipped) and 560 picture tests (0 failed) on the merge |
| 4 | Batch 12, Settings | done 2026-12-29: 4,774 logic tests (one time-budget test failed on the busy machine, passed when repeated) and 560 picture tests (0 failed) on the merge |
| 5 | Batch 9, Meta | done 2026-12-29: 4,785 logic tests on the merge (1 failed: two tests set the main dispatcher at the same time; repeated on its own) and 566 picture tests (3 failed, one row too low, fixed, repeated: 999 tests, 0 failed) |
| 6 | Batch 11, Tracker | done 2026-12-29: 4,812 logic tests on the merge (1 failed: a time-limited Best 6 search on the busy machine, passed when repeated alone) and 590 picture tests (0 failed). To watch: the board test of K4l timed out once and then passed four times |
| 7 | Batch 3, Pokémon page | done 2026-12-29: reviewed, fixed, merged; 4,830 logic tests (0 failed, 1 skipped) and 590 picture tests (0 failed) on the merge |
| 8 | Batch 4, Calc | done 2026-12-29: reviewed, fixed, merged; 4,846 logic tests (0 failed, 1 skipped) and 590 picture tests (0 failed) on the merge |
| 9, 10 | Batch 10, Tools, and batch 5, Teams | done 2026-12-29: reviewed, fixed, merged together; 4,911 logic tests (0 failed, 1 skipped) and 590 picture tests (0 failed) on the merge |
| 11 | Batch 7a, Check gaps, Improve, Fit, Optimize | merged; 1,109 picture and team page tests (0 failed); logic tests with the next merge |
| 12 to 14 | Batches 6, 7b, 8 | merged, review findings fixed; 601 picture and board tests (0 failed) on the merge |
| Last | Whole-app walk-through | not started |

## Shared parts before phase 1

- **Colours:** 34 of the 35 colour tokens that have an app role match in both themes; on-watch-fill differs in light (app #3A2000, design #341500). To add or map: KO colours, selected-value, scrim.
- **Type:** same scale, except title (app 17/22, design 18/22). Chrome text stopped growing at font 1.15; since phase 1 it grows to 1.3 as on the boards.
- **Shapes:** the 2, 4, 6 and 8 dp pixel cuts exist. The bottom step is 2 dp in buttons and chips today, 3 dp in the design.
- **Components:** nearly every A9 part exists in `core/designsystem/components` and is updated in place, not added a second time.
- **Text:** screens keep their text in code; `strings.xml` has 11 entries for the system, none used by screens.
- **Picture tests:** Roborazzi, in `app/src/test/java/app/pokihelp/screenshots`.

## Shared parts: result of phase 1

Built in `core/designsystem`, shown in the debug gallery, with one picture per part in light, dark and font 1.3 (`app/src/test/screenshots/parts`). A separate reviewer compared all 40 sheets with the designs on 2026-12-28; what it found is fixed, except this:

- **Mascot:** drawn in whole pixels, so on a screen of exactly 2x it is 64 dp, not 74. At 2.625x it is 73 dp, at 3x 75.
- **Icon art:** where the app already has an icon with the same meaning (long-press menu, category badges) its own art stays, as BUILD-PROMPT asks.
- **Pixel font:** Wardeko Pixel instead of Departure Mono (answer 12).
- **Message bar:** up to three lines, so no long message is cut; the design shows one.
- **Error page:** A9-20 and Z3 have different words; Z3 is used.
- **Small loading button:** it keeps its width when dots and a wording fit, else it grows to fit them, as drawn.
- **Rank arrow:** the Usage board draws it 10x6 with a 6 dp gap, the component sheet 7x4 with 2 dp; the board is used.

For the screen batches:

- Number box hint "0 to 32" (Z10b) is ready (`hint`) but no screen passes it yet: batch 6.
- `SeasonsScreen` shows its error while typing; Z10a forbids that: batch 10 or 11, with its board.
- 0.51.0 (`redesign` 6d529ade) is merged in.
- Text now grows to 1.3x everywhere (labels, tabs, titles stopped at 1.15x before). Screens that are not rebuilt yet can be tight at 1.3x until their batch.
- Slot editor at 1.3x: the Shiny, Change, Calc row is wider than the screen and scrolls sideways, so Calc starts cut off: batch 6.
- Not looked at yet: a message over the keyboard (Z5c), the focused number box, TalkBack and motion on a device.

## Engine rules that stay as they are (design value in brackets)

- Win, Even, Loss: fewest hits to a likely KO, then Speed, over a foe's common sets [lowest rolls against highest rolls]. Matchup grid: 5 tones [3 marks].
- Vs the meta: average of the top 3 spreads [worst].
- Open type: 2 or more weak, and more weak than resist and immune together [also nobody immune, and 3 of the top 20 attack with it].
- Defense colour from 2 that resist [nobody weak, or 4]. Offense colour from 2 that hit [3].
- Match log 3,000 [2,000]. History 40 unnamed and 20 named [50, all named kept]. Recent calcs 30 [20]. Optimizer goals 6 [4]. Make spread goals 3 [4], spare points never go to Speed [Speed first].
- A team's record splits when nature or Stat Points change [it does not].
- Live movers compare 7 days, Smogon last month [last month]. Movers from 0.5 points or 2 places [1 point].
- Watchlist: top 12 and risers [risers only]. Other picks 4 [3]. Guided needs 5 [3].
- Field turns fixed at 5, 4 and 5 [own extenders count]. Win-rate goal counts from 20 games. Update "Later" is 3 days [once per version].
- Grade A starts at 75; the sample "B 75" is only a sample.
- Regulation dates come from the data.

## In the app, on no board

All of it stays (answer 5), tucked into menus or behind arrows.

- **Home, search, updates:** Back to the last Pokémon, winner record and Copy team, recent Pokémon in Search, Open in Dex, installing state and exact failure reason of an update.
- **Dex, Pokémon page:** owned-only empty state, base stat total filter, column choice, most of 15 move kinds, "Not in Champions yet" tags; Compare's abilities and who is faster; stat colours legend, Trick Room line in a matchup.
- **Counters, My Pokémon:** Quick team, Showdown copy and paste, draw verdict; Add from my teams, shiny mark, Mark all, sort by date, unreadable file with Start fresh.
- **Calc and pro tools:** Share calc, Meta set, Copy as Showdown, Spread hit, Max damage into this defender, Show all abilities, attacker's Intimidate, Pro mode layouts; KO odds start HP, Grassy Terrain and chance per turn; Optimizer rolls and KO chance choices, threats grid.
- **Teams:** Backup and Restore entry, Fit whole team entry, switch loops, score details and sources, turn notes on Threats, compare two old versions, failed state of Fix.
- **Slot editor:** most used chips under item, nature and moves; KO goals in Make spread; tournament sets; Rebuild from scratch; some item categories.
- **Engines:** gap check from 3 members with the next Pokémon to cover, Improve's verdict and plan line, Optimize's Auto reason, guided Support lane and "Walls it".
- **Battle prep:** matchup answers card, leads and stay-home in Meta check, Board's speed chart, ties and Intimidate on entry, cheat sheet's extra speeds and foe hits, Paste not found.
- **Meta:** Movers' New section and trend lines, New on list badge, Find counters, empty team state.
- **Tools:** Stat tiers' base stat total tab, Trick Room, type filter and sort direction; Find by matchup's extra groups; Train's Practice as; team sheet's team choice.
- **Tracker, stats, settings:** Doubles/Singles switch, Clear, Speed range in guesses, warnings, moves first mark, plan reasons; All formats in stats; Don't suggest for moves and items; backup failure messages.

## Mistakes and contradictions in the sources

- T3e: "1 Speed point less on Terrakion makes Farigiraf move first under Trick Room" is backwards. The slower one moves first, so it must be one point less on Farigiraf.
- S5, S7a and the hand-off send feedback by mail; the app, its help and its texts use GitHub.
- The hand-off names Departure Mono; the app replaced it with its own font on 2026-12-21.
- P1c offers Have it for upcoming Pokémon; the app hides it on purpose.
- P9 opens P5 "with both items", which P5 does not draw. D15's board leaves out the abilities the master prompt asks for.
- V7b wants the name of the list; usage tiers have none.
- T12f hides Don't suggest entries in the manual picker; the app only leaves them out of suggestions.
- T10b shows an empty nature; the app always has one. T16 lists four natures that are not in Champions.
- T10e dims locked moves; T13 swaps a move held in another place. The app allows the first and refuses the second.

## 1. Home, first run, search, launch (31)

18 change · 5 restyle · 7 needs logic · 1 new

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| H1 | H1-home | feature/home/HomeScreen.kt, feature/home/HomeCards.kt, feature/home/HomeLogic.kt | change | Movers show the rank and the places moved; a percent only with labelled Smogon data. The credit keeps its full wording, so it takes two lines. In the app the mascot stands in the header of the first team card, about 58 dp wide, and once per start a bubble lies over the sprites for 4 seconds; the card is as high as drawn. The mascot goes at large text. | yes |
| H1 | H1-home-font-1.3 | feature/home/HomeScreen.kt, feature/home/HomeCards.kt, feature/home/HomeLogic.kt | change | The grade letter keeps its size at large text. | yes |
| H1 | H1-home-tablet | feature/home/HomeScreen.kt, feature/home/HomeCards.kt, feature/home/HomeLogic.kt, ui/PokiHelpAppUi.kt | change | A row opens its page full width beside the rail, not in the right pane. | yes |
| H1a | H1a-home-no-team | feature/home/HomeScreen.kt, feature/home/HomeCards.kt, feature/home/HomeLogic.kt | change | Same; the mascot is drawn at a whole pixel scale, 64 dp in its 74 dp box. | yes |
| H1b | H1b-home-one-team | feature/home/HomeScreen.kt, feature/home/HomeCards.kt, feature/home/HomeLogic.kt | restyle | Same, the mascot too. | yes |
| H1c | H1c-home-loading | feature/home/HomeScreen.kt, feature/home/HomeCards.kt, feature/home/HomeLogic.kt | change | Same. The blocks fade between full and 55% strength; at full strength they match. | yes |
| H1d | H1d-home-teams-error | feature/home/HomeScreen.kt, feature/home/HomeViewModel.kt | needs logic | Same. "Try again" reads the team store again. | yes |
| H1e | H1e-home-offline | feature/home/HomeScreen.kt, core/designsystem/Online.kt | new | Same. | yes |
| H2 | H2-whats-new | feature/home/WhatsNewSheet.kt, core/data/Changelog.kt | needs logic | "Send feedback" stays as a link at the end of the sheet, so the sheet is taller. | yes |
| H2a | H2a-whats-new-version-open | feature/home/WhatsNewSheet.kt, core/data/Changelog.kt | needs logic | Same as H2. | yes |
| H2b | H2b-whats-new-no-notes | feature/home/WhatsNewSheet.kt, core/data/Changelog.kt | change | Same as H2. | yes |
| H3 | H3-format | ui/PokiHelpAppUi.kt, feature/regulation/RegulationLogic.kt | change | The page behind follows H1. The dates come from the data and are left out when it has none. | yes |
| H4 | H4-search | feature/search/SearchScreen.kt, feature/search/GlobalSearch.kt, feature/dex/SearchUi.kt | change | Recent Pokémon stays, under the tips. | yes |
| H4a | H4a-search-results | feature/search/SearchScreen.kt, feature/search/GlobalSearch.kt, feature/dex/SearchUi.kt, feature/dex/DexViewModel.kt | needs logic | The value is the live rank, not a percent. "Show all" for moves, abilities, items, tools and teams opens the rest in place. Descriptions are the app's own, longer ones, on up to two lines. | yes |
| H4b | H4b-search-nothing | feature/search/SearchScreen.kt, feature/search/GlobalSearch.kt, feature/dex/SearchUi.kt | restyle | Same; mascot 64 dp. | yes |
| H5a | H5a-first-run-format | feature/firstrun/FirstRunScreens.kt, feature/firstrun/FirstRunLogic.kt | change | Same; mascot 64 dp. | yes |
| H5b | H5b-first-run-detail | feature/firstrun/ViewChoiceScreen.kt, feature/firstrun/FirstRunScreens.kt, feature/firstrun/FirstRunLogic.kt | change | The samples show rank and places instead of percent. | yes |
| H5c | H5c-first-run-pictures | feature/firstrun/FirstRunScreens.kt, feature/firstrun/FirstRunLogic.kt | change | 18 MB, the measured size, where the board has 16 MB. | yes |
| H6a | H6a-tour-best-6 | feature/firstrun/FirstRunTour.kt, feature/firstrun/TourLogic.kt | change | The card stands about 2 dp lower. With a team saved there is no Best 6 button on Home, so the card points at "All tools". | yes |
| H6b | H6b-tour-check-gaps | feature/firstrun/FirstRunTour.kt, feature/firstrun/TourLogic.kt | needs logic | The page behind belongs to the team batch. | yes |
| H6c | H6c-tour-calc | feature/firstrun/FirstRunTour.kt, feature/firstrun/TourLogic.kt | change | Same as drawn, the card about 1 dp lower. | yes |
| H7a | H7a-update-available | feature/update/UpdateDialog.kt, feature/update/UpdateDialogState.kt, core/data/update/UpdatePrompt.kt | change | "Later" stays 3 days (owner's rule). | yes |
| H7b | H7b-update-downloading | feature/update/UpdateDialog.kt, feature/update/UpdateDialogState.kt, core/data/update/ApkUpdater.kt | needs logic | Same; no time left any more. While hidden, a silent notification shows the progress. | yes |
| H7c | H7c-update-ready | feature/update/UpdateDialog.kt, feature/update/UpdateDialogState.kt | restyle | Same. The step "Installing" has no board and stays. | yes |
| H7d | H7d-update-permission | feature/update/UpdateDialog.kt, feature/update/UpdateDialogState.kt | restyle | Same. | yes |
| H7e | H7e-update-failed | feature/update/UpdateDialog.kt, feature/update/UpdateDialogState.kt | change | The exact reason stays above "Your version still works". Without a retry only a gold "Release page" is shown. | yes |
| H8 | H8-crash-notice | core/crash/CrashNotice.kt, feature/settings/ReportProblem.kt | change | "Report bug" opens the Last crash page (S6), where the log can be read and sent as a GitHub issue (owner's rule), not mail. | yes |
| H9a | H9a-launch | ../../../res/values/themes.xml, ../../../res/drawable | change | Same drawing as the app icon. | yes |
| H9b | H9b-app-icon | ../../../res/drawable/ic_launcher_background.xml, ../../../res/mipmap-anydpi-v26/ic_launcher.xml | restyle | Text and picture of H9b disagree: the text says orb 72 of 108, the picture draws it at 48 of the 72 a launcher shows. The app follows the picture, because it is what the owner saw. Compared in app/build/boards/icon-compare.png, not on a phone. | yes |
| H9c | H9c-widget | widget/MetaNowWidget.kt, widget/WidgetLogic.kt | needs logic | The credit line stays, so the pictures stand higher. Changes are places. The loading picture is one layout for both sizes: at 4 × 1 the blocks are smaller with the bar under them, and a grey bar stands for the format, which is not known yet. | yes |
| H9d | H9d-notifications | core/notify/NotifyRun.kt, core/notify/Notifier.kt, feature/ranked/SeasonReminderReceiver.kt | change | Texts done and tested, with the small orb of the board; Android draws the notification itself, so there is no picture to compare. | no |

### Batch 1: differences and notes

Compared: 30 of 31. H9d has no picture of its own.

General
- The mascot is always drawn at a whole pixel scale: 64 dp where a board has 74 dp. In dark mode it has a grey outline.
- Live data has ranks and places only, so every percent of a board is a rank or places in the app.

Kept, on no board
- The mascot in the header of the first team card on Home. The board tests leave it out; extra pictures show it (H1-home-mascot, H1b-home-one-team-mascot, also at 1.3x and 320 dp).
- "Back to" the last Pokémon on Home, when there is neither a battle nor a calculation to go back to.
- The winner's record and "Copy team": on the tournament page, one tap from Home.
- Search: recent Pokémon, the filter chips, "Open in Dex" and "Pokémon with" an ability.
- Updates: the installing step and the exact reason of a failure. The cross on a failure means "Later".
- "Send feedback": at the end of What's new.

Gone
- The walking mascot in the update pop-up, the format question as a bottom sheet, the time left of a download, the names in the widget (still spoken).

Widget and notifications
- A tap on an old date in the widget loads new data there ("Loading…" while it does). A fresh date opens Data status, as before; anywhere else opens Movers.
- A taller widget shows more rows of five. Some launchers round its corners.
- A watchlist alert and the widget open Meta on Movers.

For other batches
- `HideBottomBar()` (ui/PokiHelpAppUi.kt) hides the bar on a full page. The slot editor uses it; the foe set page of the Damage tab does not yet.
- "Show all" in Search can open the Dex lists once batch 2 is merged.
- Search opens a move with the Dex's sheet; batch 2 makes its own callable from there.
- The share cards carry the new app icon at one or two pixels a cell; the V7 boards draw a small orb: batch 8.

Not checked
- Nothing was run on a device or emulator: the launch picture on a real start, the widget in a launcher, real notifications and a real update.

## 2. Dex, lists, filters (31)

19 change · 1 new · 8 needs logic · 3 restyle

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| D1 | D1-dex-pokemon | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt | change | Data only. | yes |
| D1 | D1-dex-pokemon-font-1.3 | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt | change | The mode button reads "Doubles" and the tabs are 8 dp taller at this size (shell). | yes |
| D1 | D1-dex-pokemon-tablet | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt, ui/Panes.kt | change | One list column, 440 wide, ink row for the open Pokémon. The top bar still spans both panes (shell); the page pane is batch 3 and was not drawn. | yes |
| D1a | D1a-dex-filtered | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt | change | Data only. Every filter chip can be removed; the ones that do not fit are behind "+N". | yes |
| D1b | D1b-dex-pro-mode | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt | new | Data only. | yes |
| D1c | D1c-dex-nothing-found | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt | change | The mascot art is a little smaller inside its 74 dp box. | yes |
| D1d | D1d-dex-favourites-empty | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt | change | As D1c. The app's "Show all" button stands under the text; the board has none. | yes |
| D1e | D1e-dex-loading | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt | change | The hint has no count before the data is read. | yes |
| D2 | D2-dex-moves | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt, feature/dex/MoveKinds.kt | change | Data only: every move, A to Z. | yes |
| D3 | D3-dex-abilities | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt, feature/dex/DexListLogic.kt | change | Captions are the game data's own text; one not in Champions says so there. | yes |
| D4 | D4-dex-items | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt, feature/teams/page/ItemCategories.kt | needs logic | A percentage only with Smogon data; live data shows the place ("#4") under "Rank". | yes |
| D5 | D5-dex-sort | feature/dex/DexListLogic.kt, feature/dex/DexControls.kt, feature/dex/DexSheets.kt | needs logic | One closed line at the end, "Shown value", keeps the app's own choice of the right column; the pop-up is that much taller. | yes |
| D6 | D6-dex-filter-sheet | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt | change | Data only. | yes |
| D7 | D7-dex-stat-filter | feature/dex/DexControls.kt, feature/dex/SearchUi.kt | change | A "Total" link beside the X keeps the base stat total filter; stat filters already set are chips at the top. | yes |
| D8 | D8-dex-name-filter | feature/dex/DexControls.kt, feature/dex/SearchUi.kt | needs logic | The list goes on past six moves and scrolls. Percentages only with Smogon data, else places. | yes |
| D8a | D8a-dex-name-filter-results | feature/dex/DexControls.kt, feature/dex/SearchUi.kt | needs logic | As D8. | yes |
| D9a | D9a-type-picker-one | core/designsystem/components/TypePickerSheet.kt | change | Data only. | yes |
| D9b | D9b-type-picker-two | core/designsystem/components/TypePickerSheet.kt | restyle | Data only. | yes |
| D10 | D10-move-filter-sheet | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt, feature/dex/MoveKinds.kt | change | Data only. | yes |
| D10a | D10a-move-filter-type-open | feature/dex/DexScreen.kt, feature/dex/DexRows.kt, feature/dex/DexControls.kt, core/designsystem/components/TypePickerSheet.kt | change | Data only. | yes |
| D10b | D10b-move-filter-kind-open | feature/dex/MoveKinds.kt, feature/dex/DexScreen.kt | needs logic | One part is open at a time, as the board says; the app's other kinds follow the six drawn. A kind without a move is disabled. | yes |
| D11 | D11-move-page | feature/dex/MoveSheetContent.kt, feature/dex/DexScreen.kt | needs logic | The description is the game data's own text. Shares name their source under the list. | yes |
| D11a | D11a-move-half-sheet | feature/dex/MoveSheetContent.kt, feature/dex/DexScreen.kt | needs logic | As D11. The page behind it is batch 5. | yes |
| D12 | D12-ability-page | feature/dex/AbilityPage.kt, feature/dex/DexListLogic.kt | needs logic | As D11. | yes |
| D12a | D12a-ability-no-holders | feature/dex/AbilityPage.kt | restyle | Data only. | yes |
| D13 | D13-item-page | feature/dex/ItemPage.kt | change | As D11. A "?" in the bar, which the board lacks: it explains where the percentages come from, and no board says that. | yes |
| D14 | D14-compare-choose | feature/dex/CompareScreen.kt, feature/dex/CompareLogic.kt | change | Data only. The list and its number are the Dex's own. | yes |
| D15 | D15-compare-result | feature/dex/CompareScreen.kt, feature/dex/CompareLogic.kt | change | Damage rows stay sorted worst first; the type column is 108 wide instead of 112, so both words fit at 360. "Abilities and change" is a closed section at the end. | yes |
| D15 | D15-compare-result-tablet | feature/dex/CompareScreen.kt, feature/dex/CompareLogic.kt | change | As D15. | yes |
| D16 | D16-picture-viewer | feature/dex/SpriteViewer.kt | change | Garchomp has no separate female picture in the data, so that row is absent, and it has a third form. The type chips of the form shown stand over the frame. | yes |
| D16a | D16a-picture-viewer-no-shiny | feature/dex/SpriteViewer.kt, core/designsystem/components/ShinySprite.kt | restyle | As D16. | yes |

**Batch 2: differences and notes**

- Everywhere: the type and category pictures are the app's own drawings, shaded a little differently from the boards; a sub page's title starts 4 dp further right (shell).
- Usage: live data has only ranks and places, so a format-wide percentage shows only with Smogon data. How often a Pokémon's own sets run a move, ability or item is in both sources; the source is named under the list.
- Filters set in the pop-ups live in their own saved field, not in the search text. Filters typed in the search ("spe>100") still work, count and show as chips. "Clear" keeps a typed name.
- Sort: a stat or usage order also picks the right column; Dex number and Name keep the last one. "Shown value" in the Sort pop-up picks the column on its own.
- Items: "Popular" is the 30 most held items; a typed name finds any item, and the chip is disabled while one is typed. Without usage every item shows.
- New move kinds: Spread, Pivoting, Redirection, Speed control. All 15 older kinds stay after them.
- Kept, and where it is now: base stat total filter (link "Total" in the stat pop-up); Compare's change buttons, "who is faster" sentence and abilities (closed section "Abilities and change"); how two types combine (help); "Not in Champions yet" for abilities and items (first words of the caption, and on their pages); "Upcoming" note (picture viewer and rows).
- Compare: types that hit both alike, but not for normal damage, are told in words under the list.
- Picture viewer: pinch, drag, double tap, swipe down. "Male / Female" shows only for Pokémon with two forms in the data. More than four forms become a chip row. The type chips stand over the frame.
- Wide windows: the chips of the Pokémon and Moves tabs stand beside the search field when it keeps 200 dp. No board shows it; the list pane of D1 is too narrow for it.
- Small windows with large text: a row's tag and value take their short form ("+2", "31%") before a name is cut.
- Compare lists the same Pokémon as the Dex. One that is not in Champions yet can no longer be chosen there, but Compare still opens from its own page.
- Expanding Force counts as Spread; its note says "on Psychic Terrain". A status move's spread note names no power.
- While the game data loads, the Dex is one screen with the loaded one: the search, the keyboard and an open sheet stay.
- Not checked: a real phone, TalkBack by ear, live data on a device.

## 3. Pokémon page (36)

26 change · 10 needs logic

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| P1 | P1-pokemon-header | feature/dex/DetailHeader.kt, feature/dex/DetailScreen.kt | change | Garchomp has three forms in the data, so the form control is a "Form" select instead of two segments. | yes |
| P1a | P1a-pokemon-header-small | feature/dex/DetailHeader.kt, feature/dex/DetailScreen.kt | change | A More button at the end keeps Add, Save, Compare and Calc within reach. The small bar replaces the header in one step. | yes |
| P1b | P1b-pokemon-header-forms | feature/dex/DetailHeader.kt, feature/dex/DetailScreen.kt | change | Data only. | yes |
| P1c | P1c-pokemon-header-upcoming | feature/dex/DetailHeader.kt, feature/dex/DetailScreen.kt | change | Data only: the data knows Mega Zeraora, not its base form. | yes |
| P2 | P2-pokemon-stats | feature/dex/DetailTabs.kt, feature/dex/StatBlock.kt, ui/PokiHelpAppUi.kt | change | The ability effect is the game data's own sentence, on up to two lines. Garchomp has two Megas in the data, so four abilities show. | yes |
| P2 | P2-pokemon-stats-font-1.3 | feature/dex/DetailTabs.kt, feature/dex/StatBlock.kt | change | Data only. | yes |
| P2 | P2-pokemon-stats-tablet | feature/dex/DetailTabs.kt, feature/dex/StatBlock.kt, ui/Panes.kt | change | Garchomp has three forms in the data, so a select row stands where the board has Base and Mega. The app's top bar spans both panes (shell). A "?" beside the Stat Points count. | yes |
| P2a | P2a-pokemon-stats-spread | feature/dex/DetailTabs.kt, feature/dex/DetailViewModel.kt | change | A "?" beside the Stat Points count explains the limits. | yes |
| P3 | P3-pokemon-usage | feature/dex/DetailUsage.kt, feature/dex/DetailLogic.kt, feature/dex/RankTrend.kt | change | Data only. "Best places" and the rank trend are extra sections of the app. | yes |
| P3a | P3a-pokemon-usage-none | feature/dex/DetailUsage.kt, feature/dex/DetailLogic.kt | change | The source line is kept. A Pokémon missing from the live list says so instead; with tournament teams the Tournament view is offered. The mascot is a little smaller (whole pixels). | yes |
| P3b | P3b-pokemon-usage-tournament | feature/dex/DetailUsage.kt, feature/dex/DetailLogic.kt | needs logic | Abilities, moves and best places follow the two lists drawn. | yes |
| P3c | P3c-pokemon-usage-rank-only | feature/dex/DetailUsage.kt, feature/dex/DetailLogic.kt | change | Abilities, spreads and teammates are listed too, in order and without a percentage. | yes |
| P4 | P4-pokemon-matchups | feature/dex/DetailTabs.kt, feature/dex/MetaTargets.kt, feature/dex/DetailLogic.kt | change | A "?" at both section labels explains the numbers. The mark and word are centred in their tag (shared badge). | yes |
| P4a | P4a-pokemon-matchups-threatened | feature/dex/DetailTabs.kt, feature/dex/MetaTargets.kt, feature/dex/DetailLogic.kt | needs logic | As P4. | yes |
| P5 | P5-matchup-detail | feature/dex/MatchupDetail.kt, feature/dex/MatchupDetailSheet.kt | change | The verdict sentence is the app's own, from its duel judge. | yes |
| P6 | P6-pokemon-moves | feature/dex/DetailMoves.kt, feature/dex/DetailLogic.kt | needs logic | Sort "Power" puts same-type moves first, as the app always did. | yes |
| P6a | P6a-pokemon-moves-filtered | feature/dex/DetailMoves.kt, feature/dex/DetailLogic.kt | needs logic | As P6. | yes |
| P6b | P6b-pokemon-moves-none | feature/dex/DetailMoves.kt, feature/dex/DetailLogic.kt | change | The mascot is a little smaller. | yes |
| P7 | P7-peek | feature/dex/PokemonPeek.kt, feature/settings/DontSuggest.kt | change | A Shiny button in the title and the source line are kept. The Speeds count 32 SP, and the label says so. | yes |
| P8 | P8-add-to-team | feature/dex/AddToTeam.kt | needs logic | Data only. | yes |
| P8a | P8a-add-to-team-done | feature/dex/AddToTeam.kt, feature/dex/DetailScreen.kt | needs logic | Data only. | yes |
| P9 | P9-counters | feature/teams/CounterScreen.kt, feature/teams/TeamCounters.kt | needs logic | Data only. The start without a threat and the quick team are in the notes. | yes |
| P9d | P9d-counters-two-items | feature/teams/CounterScreen.kt, feature/teams/TeamCounters.kt | change | Data only. | yes |
| P9a | P9a-counters-choose | feature/teams/CounterScreen.kt, feature/teams/TeamCounters.kt | needs logic | The list goes on with all other Pokémon. | yes |
| P9b | P9b-counters-edit-set | feature/teams/CounterScreen.kt, feature/teams/TeamCounters.kt | change | A More button in the title holds the Showdown copy and paste. | yes |
| P9c | P9c-counters-sp | feature/teams/CounterScreen.kt, feature/teams/TeamCounters.kt | change | A "?" beside the Stat Points count. | yes |
| P10 | P10-my-pokemon | feature/collection/CollectionScreen.kt, feature/collection/CollectionLogic.kt | change | Sort, "Add from my teams" and the counts stand under the list. | yes |
| P10 | P10-my-pokemon-tablet | feature/collection/CollectionScreen.kt, feature/collection/CollectionLogic.kt, ui/Panes.kt | change | The top bar spans both panes (shell), so "Add" is at its far end. A Shiny button beside the name. | yes |
| P10a | P10a-my-pokemon-empty | feature/collection/CollectionScreen.kt, feature/collection/CollectionLogic.kt | change | "Add from my teams" under the button; the mascot is a little smaller. | yes |
| P10b | P10b-my-pokemon-progress | feature/collection/CollectionViewModel.kt, feature/collection/CollectionScreen.kt, feature/collection/CollectionLogic.kt | needs logic | Usable Megas opens a list. "In your teams, not marked" and "Strong picks for teams" are closed rows. | yes |
| P10c | P10c-my-pokemon-entry | feature/collection/CollectionScreen.kt, feature/collection/CollectionLogic.kt | change | A Shiny button in the title. | yes |
| P10d | P10d-my-pokemon-remove | feature/collection/CollectionScreen.kt, feature/collection/CollectionLogic.kt, feature/collection/OwnedToggle.kt | change | Data only. | yes |
| P11 | P11-add-many | feature/collection/BulkAddScreen.kt, feature/collection/BulkAddLogic.kt | change | Data only. | yes |
| P11a | P11a-add-many-leave | feature/collection/BulkAddScreen.kt, feature/collection/BulkAddLogic.kt | change | Data only. | yes |
| P12 | P12-my-build-editor | feature/collection/OwnedBuildScreen.kt, feature/collection/OwnedBuildViewModel.kt | needs logic | The ability effect is the game data's own sentence, on two lines. Move rows are 52 high instead of 48 (whole-pixel type pictures). | yes |
| P12a | P12a-use-my-build | feature/collection/OwnedBuildActions.kt | change | Data only. | yes |

**Batch 3: differences and notes**

- Everywhere: the type and category pictures are the app's own drawings; a sub page's title starts 4 dp further right, and the bottom bar and the bar over two panes are the shell's (batch 1). Possessives use the straight apostrophe.
- Percentages: shares of sets and teams are whole ("49%"), the share of all teams keeps one decimal ("17.3%"). With live data no percentage and no change in points shows, only the rank, the order and places moved.
- Usage: tournament shares are counted from the top teams of the stored tournaments. A tab with too few teams says so.
- Kept, and where it is now: Add, Save, Compare and Calc from the small header (More); Trick Room line and field notes of a matchup (under its numbers); rank trend, usage trend and best places (end of the Usage tab); "Common" as a tag, a sort order and a filter; the start of Counters without a threat, the quick team (behind "Your team"), Showdown copy and paste (More in the set sheet), the verdict "Draw"; My Pokémon: sort, "Add from my teams" and counts (under the list), shiny mark (title of the entry), "Mark all" and strong picks (closed rows on Progress), an unreadable file with "Start fresh".
- Best counters: every allowed Pokémon with its most used set, judged as the team's rows are. A Pokémon whose best hit lands 30% of the time or less is tested again with its other moves. Pokémon marked "Don't suggest" for every team stay out. Three show; "Show all" opens up to ten.
- Counters: while the Stat Points sheet is open the set sheet is away, and it returns after "Done".
- My builds: nothing is stored before "Save build". A draft survives a rotation and the app being closed by the system. Leaving with changes asks "Leave" or "Save". This page and Add Pokémon have no tab bar (they are in NO_BOTTOM_BAR), so a tap on a tab cannot drop a draft. When new game data arrives the draft stays, without what the new data no longer allows. A build without a name goes by its item; no name is stored for it.
- Add Pokémon opens the team on the new slot through "Open"; teams last opened come first.
- Not checked: a real phone, TalkBack by ear, live data on a device.

## 4. Calc (41)

25 change · 3 new · 11 needs logic · 2 restyle

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| C1 | C1-damage | feature/calc/CalcScreen.kt, feature/calc/CalcResultCard.kt, feature/calc/SidePanel.kt, feature/calc/SideSwitch.kt, feature/calc/ItemSwaps.kt, feature/calc/CalcActionRow.kt | change | | yes |
| C1 | C1-damage-font-1.3 | feature/calc/CalcScreen.kt, feature/calc/CalcTools.kt | change | | yes |
| C1 | C1-damage-tablet | feature/calc/CalcScreen.kt, ui/Panes.kt | new | | yes |
| C1a | C1a-damage-defender | feature/calc/SidePanel.kt, feature/calc/CalcLogic.kt, feature/calc/CalcExtrasUi.kt | needs logic | | yes |
| C1b | C1b-damage-pinned | feature/calc/PinnedVerdict.kt | change | | yes |
| C1c | C1c-damage-immune | feature/calc/CalcResultCard.kt, feature/calc/CalcLogic.kt | change | | yes |
| C1d | C1d-damage-no-move | feature/calc/CalcScreen.kt, feature/calc/CalcLogic.kt | new | | yes |
| C1e | C1e-damage-rolls | feature/calc/CalcResultCard.kt | change | | yes |
| C1f | C1f-damage-multi-hit | feature/calc/CalcCards.kt | change | | yes |
| C1g | C1g-damage-other-ways | feature/calc/OtherWays.kt, feature/calc/OtherWaysCard.kt | needs logic | More kinds of change than drawn (Helping Hand, another own move). | yes |
| C2 | C2-field | feature/calc/FieldPanel.kt | change | Field pictures stand at a whole pixel scale. | yes |
| C3 | C3-more-conditions | feature/calc/CalcCards.kt, feature/calc/CalcLogic.kt | needs logic | | yes |
| C3a | C3a-more-conditions-special | feature/calc/SidePanel.kt, feature/calc/CalcCards.kt | change | | yes |
| C4 | C4-choose-pokemon | feature/calc/CalcPickers.kt | change | | yes |
| C5 | C5-choose-move | feature/calc/CalcPickers.kt | needs logic | | yes |
| C6 | C6-choose-ability | feature/calc/CalcExtrasUi.kt | change | "Show all abilities" added under the list. | yes |
| C7 | C7-choose-item | feature/teams/TeamSheets.kt, feature/teams/page/ItemPicker.kt | change | Live data has no item shares per format; the row says where the share is from. | yes |
| C8 | C8-choose-nature | feature/teams/TeamSheets.kt, feature/teams/page/NaturePicker.kt | change | | yes |
| C9 | C9-max-damage | feature/calc/MaxDamageCard.kt, feature/calc/MaxDamage.kt, feature/calc/OptimizeViews.kt | change | "Into <defender>" row added for the older Max damage into this defender. | yes |
| C9a | C9a-max-damage-checking | feature/calc/MaxDamageCard.kt, feature/calc/OptimizeViews.kt | change | | yes |
| C9b | C9b-max-damage-best | feature/calc/MaxDamageCard.kt, feature/calc/OptimizeViews.kt | change | | yes |
| C9c | C9c-max-damage-failed | feature/calc/MaxDamageCard.kt | change | | yes |
| C10 | C10-reverse | feature/calc/ReverseTab.kt, feature/calc/ReverseTradeUi.kt, feature/calc/ReverseCalc.kt, feature/calc/LiveAndHit.kt | needs logic | | yes |
| C10a | C10a-reverse-not-possible | feature/calc/ReverseTab.kt | change | The closest build is the engine's: when no split of SP helps it names the first one. | yes |
| C11 | C11-saved | feature/calc/SavedTab.kt, feature/calc/SavedCalcs.kt | needs logic | Recent keeps 30, not 20. | yes |
| C11a | C11a-saved-empty | feature/calc/SavedTab.kt | change | Mascot 64 dp, board 74 (whole pixel scale). | yes |
| C12 | C12-compare | feature/calc/CompareCard.kt, feature/calc/CompareLogic.kt | change | Verdict words follow the app's rule. | yes |
| C12a | C12a-compare-different | feature/calc/CompareCard.kt, feature/calc/CompareLogic.kt | change | | yes |
| C13 | C13-pro-tools | feature/calc/CalcTools.kt | restyle | Optimize SP, Vs the meta and KO odds keep their own tool pictures, the ones board X1 draws. | yes |
| C14 | C14-vs-meta | feature/prep/MassCalcScreen.kt, feature/prep/VsMetaWords.kt | change | Verdicts keep the app's rule, over all common sets. | yes |
| C14 | C14-vs-meta-tablet | feature/prep/MassCalcScreen.kt, ui/Panes.kt | new | The shell's top bar spans both panes. | yes |
| C14a | C14a-vs-meta-test | feature/prep/MassCalcScreen.kt | needs logic | Row "Worst matchups first" added; three spreads are averaged as before, not the worst one. | yes |
| C14b | C14b-vs-meta-line | feature/prep/VsMetaSheet.kt, core/designsystem/components/DamageLine.kt | change | Sprites overlap when many foes stand close. | yes |
| C14c | C14c-vs-meta-help | feature/prep/MassCalcScreen.kt | restyle | "Even" is explained by the app's rule: a Speed tie, or no KO either way. Rows 49 dp (shared help sheet), board 53. | yes |
| C14d | C14d-vs-meta-none | feature/prep/MassCalcScreen.kt | change | Mascot 64 dp, board 74 (whole pixel scale). | yes |
| C15 | C15-ko-odds | feature/prep/KoOddsScreen.kt, core/domain/pro/prep/KoOdds.kt | needs logic | "Same as turn 1" shows once turn 2 differs. | yes |
| C16 | C16-optimizer | feature/prep/OptimizerScreen.kt, core/domain/pro/prep/SpreadOptimizer.kt | change | An arrow on each plan opens its numbers. Six goals and several leftover stats stay. | yes |
| C16c | C16c-optimizer-start | feature/prep/OptimizerScreen.kt | change | | yes |
| C16a | C16a-optimizer-add-goal | feature/prep/OptimizerScreen.kt, core/domain/pro/prep/SpreadOptimizer.kt | needs logic | Row "More" added for the rarer choices. | yes |
| C16a2 | C16a2-optimizer-goal-fields | feature/prep/OptimizerScreen.kt, core/domain/pro/prep/SpreadOptimizer.kt | needs logic | Row "More" added for the rarer choices. | yes |
| C16b | C16b-optimizer-none | feature/prep/OptimizerScreen.kt, core/domain/pro/prep/SpreadOptimizer.kt | needs logic | An arrow on the plan opens its numbers. | yes |

**Batch 4: differences and notes**

- Everywhere: type and category pictures are the app's own drawings; a sub page's title starts 4 dp further right and its bottom bar follows the shell. Live data has ranks and places only, so a percentage shows only with Smogon data or inside one Pokémon's own sets, with its source named.
- Damage: the attacker keeps its attack stage in the field it always had, the other stages are new fields that are not in old saved calcs. "Share calc", "Meta set" and "Copy as Showdown" are in the menu of the copy button. "Spread hit" is a row under the result. "Show all abilities" is under the ability list. The attacker's Intimidate and the Pro mode layouts stay.
- Field: the preset chips of the closed row are gone, its line of words says what is on. Friend Guard, Armor Tail and the abilities on the field stay.
- Max damage: "Into" the defender of the calc stays, as a row under the search over the foes.
- Reverse: the other side's tile switches between Survive and KO; the table of plans is replaced by the three nature rows; other ways and what hits back are behind one arrow.
- Saved: a long press renames. Recent keeps 30 calcs. The Pokémon picker names its percentages ("Share of teams · Smogon"). Compare: the full verdict, Speed and what can miss are behind "What's different".
- Vs the meta: the verdict rule, the average over three spreads and the weight of a foe's common sets are the engine's and stay. New: Icy Wind and Parting Shot, Top 40 and 50. "On Both, You or Them" shows once a stat drop is on, so a drop can still be for one side. Who moves first, the foe's other sets and moves that can miss are in the detail of a row. Where the sets are from is at the end of the list.
- KO odds: the critical hit switch of the calc is not taken along. The big number leaves out critical hits and misses; the lines under it count them ("With both" only when a move can miss). Toxic from the calc shows as a chip and can be cleared. New at the end of a turn: Leech Seed, poison, bad poison and burn. Grassy Terrain and sand follow Conditions, which also holds start HP, Intimidate and "Spread moves hit one target". The chance by turn 1 stands beside "Turn 1" when there is one. Turn 2 repeats turn 1 until it is changed.
- Optimize SP: a goal opens again with a tap. "More" in its sheet holds the foe's build and item, the roll, my Choice Scarf, Trick Room and the grid of top foes. A set that is not from a team has only "To calc", because there is no slot to save to. The closest plan is the same search with every Must switched off.
- Shared parts changed: select row (a picture may be wider than 20 dp), field panel (other title, own rows), switch row (bold title), action sheet (lines between its rows), top bar (a page can put buttons in it), damage ruler (now only the lanes the Speed line uses). New: damage line, best hit block, the line between two panes. Changed after the review: type and field pictures can be held to their box, a one-colour "i" before a source line, two lines of effect in the item pickers, the picker's line under the chosen row only once the list moves, 48 dp targets on the two-to-a-line steppers, one column at most 840 dp wide on a page that owns the whole width.
- Between one and two panes (841 to 959 dp) Damage and Vs the meta are one centred column; only a phone on its side gives the wide damage line more than 840 dp. The boards show no such width.
- At large text "94–112 of 202 HP" grows with the reader's setting like all text; the font 1.3 board leaves it at 13 px.
- Not checked: a real phone, TalkBack by ear, live data on a device.

## 5. Teams and team page (56)

10 needs logic · 35 change · 9 restyle · 2 new

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| T1 | T1-teams | feature/teams/TeamsScreen.kt, feature/teams/TeamsViewModel.kt | needs logic | Only data and real sprites differ. Folders are sorted by name. | yes |
| T1 | T1-teams-font-1.3 | feature/teams/TeamsScreen.kt, feature/teams/TeamsViewModel.kt | needs logic | As T1; rows are 2dp taller because the sprites keep their size. | yes |
| T1 | T1-teams-tablet | feature/teams/TeamsScreen.kt, feature/teams/TeamsViewModel.kt, ui/Panes.kt | needs logic | As T1; one more folder chip fits. | yes |
| T1a | T1a-teams-empty | feature/teams/TeamsScreen.kt, feature/teams/TeamsViewModel.kt | change | The mascot is the shared 64dp size, 74 on the board. | yes |
| T1b | T1b-teams-unread | feature/teams/TeamsScreen.kt, feature/teams/TeamsViewModel.kt | restyle | Only data differs. | yes |
| T1c | T1c-teams-row-menu | feature/teams/TeamsScreen.kt, feature/teams/TeamsViewModel.kt | change | Battle plan, Meta check and Compare keep the icons the app already has. | yes |
| T1d | T1d-teams-folder-menu | feature/teams/TeamsScreen.kt, feature/teams/TeamsViewModel.kt, feature/teams/TeamDataUi.kt | change | "Its 5 teams stay" stands right under "Delete folder", as in every menu. | yes |
| T1e | T1e-teams-deleted | feature/teams/TeamsScreen.kt, feature/teams/TeamsViewModel.kt | restyle | The message stays about 10 seconds, as every Undo message. | yes |
| T2 | T2-team-header | feature/teams/page/TeamPage.kt, feature/teams/page/TeamCards.kt, feature/teams/page/TeamTabs.kt | change | Real items and sprites; the title starts 8dp further right, as on every sub page. | yes |
| T2f | T2f-team-header-empty-slots | feature/teams/page/TeamCards.kt | restyle | The plus is the app's own green one. | yes |
| T2a | T2a-team-header-small | feature/teams/page/TeamPage.kt, feature/teams/page/TeamCards.kt | change | Only data differs. | yes |
| T2b | T2b-team-header-drag | feature/teams/page/TeamCards.kt | restyle | Only data differs. | yes |
| T2c | T2c-team-header-save-failed | feature/teams/page/TeamPage.kt | change | Only data differs. | yes |
| T3 | T3-summary | feature/teams/page/SummaryTab.kt, feature/teams/page/SummaryPart.kt, feature/teams/page/LearnRow.kt, feature/teams/page/SetCheckCard.kt | change | Weather and Terrain are one row and there is no "Fairy cover": the score has no such part. The cells of What your team brings are 48dp high, 40 on the board, for the touch target. The sources stay at the end. | yes |
| T3 | T3-summary-font-1.3 | feature/teams/page/TeamTabs.kt, feature/teams/page/SummaryTab.kt, feature/teams/page/SummaryPart.kt | change | As T3; the tab row is 56dp at large text, as everywhere. | yes |
| T3 | T3-summary-tablet | feature/teams/page/SummaryTab.kt, feature/teams/page/SummaryPart.kt, ui/Panes.kt | new | As T3; the app's own plan texts are longer, so the right pane scrolls. | yes |
| T3a | T3a-summary-game-plan | feature/teams/page/GamePlanSection.kt, feature/teams/page/SummaryTab.kt | change | The engine's texts are longer than the samples; Draws in and Keeps home count the top teams that have it. | yes |
| T3e | T3e-summary-game-plan-warning | feature/teams/page/GamePlanSection.kt, feature/teams/page/SpeedTab.kt, core/domain/brain/OwnOrder.kt | change | As T3a. | yes |
| T3f | T3f-summary-learn-states | feature/teams/page/LearnRow.kt | change | Only data differs. | yes |
| T3g | T3g-summary-checks-open | feature/teams/page/MetaShiftCard.kt, feature/teams/page/SetCheckCard.kt, core/domain/brain/SetCheck.kt | needs logic | The gain is the team score with the fix; it can be below zero. | yes |
| T3h | T3h-summary-switch-ins-open | feature/teams/page/SwitchInsRow.kt | change | "takes up to 46%": the engine works out the highest hit only. Switch loops stay below. | yes |
| T3i | T3i-summary-left-to-do | feature/teams/page/SummaryTab.kt | restyle | Only data differs. | yes |
| T3b | T3b-summary-not-complete | feature/teams/page/SummaryTab.kt, feature/teams/page/SummaryPart.kt, feature/teams/brainui/SuggestPokemon.kt | change | "Open to 3+" and "3+ gaps" for three or more; the other blocks stay below. | yes |
| T3c | T3c-summary-calculating | feature/teams/page/SummaryTab.kt, feature/teams/page/SummaryPart.kt | change | Only the placeholder shade differs. | yes |
| T3d | T3d-summary-unavailable | feature/teams/page/SummaryTab.kt, feature/teams/page/SummaryPart.kt, feature/teams/brainui/EditorBrainLogic.kt | change | Only data differs. | yes |
| T4 | T4-defense | feature/teams/page/DefenseTab.kt, feature/teams/page/DefensePart.kt, feature/teams/TeamCoverage.kt | needs logic | A type counts as open by the app's rule (weak members against resisting ones), so two weak alone is red without the word "open". | yes |
| T4a | T4a-defense-type | feature/teams/page/DefenseTab.kt, feature/teams/page/DefensePart.kt, feature/teams/page/MatchupFixSheet.kt | change | Find fixes opens the app's weakness page. | yes |
| T5 | T5-offense | feature/teams/page/OffenseTab.kt | change | Teal from two hitters, the app's rule. | yes |
| T5a | T5a-offense-type | feature/teams/page/OffenseTab.kt | change | Only data differs. | yes |
| T6 | T6-threats | feature/teams/page/ThreatsTab.kt, feature/teams/page/ThreatsPart.kt | change | Fix shows for foes the engine can judge; the sample data has no Megas. The source line stays at the end. | yes |
| T6 | T6-threats-font-1.3 | feature/teams/page/ThreatsTab.kt, feature/teams/page/ThreatsPart.kt | change | As T6. | yes |
| T6a | T6a-threats-open | feature/teams/page/ThreatsTab.kt, feature/teams/page/ThreatsPart.kt | needs logic | Only data differs. | yes |
| T6 | T6-threats-tablet | feature/teams/page/ThreatsTab.kt, feature/teams/page/ThreatsPart.kt, ui/Panes.kt | new | As T6. | yes |
| T7a | T7a-fix-looking | feature/teams/page/MatchupFixSheet.kt, core/domain/brain/WorstMatchups.kt | needs logic | No "12 of 40": the search does not know how many it will try, so the bar moves without a value. | yes |
| T7b | T7b-fix-found | feature/teams/page/MatchupFixSheet.kt, core/domain/brain/WorstMatchups.kt | needs logic | One line more: "Beats" and the foe's name. | yes |
| T7c | T7c-fix-none | feature/teams/page/MatchupFixSheet.kt | change | Only data differs. | yes |
| T7d | T7d-fix-timeout | feature/teams/page/MatchupFixSheet.kt | restyle | Only data differs. The failed state has no board and looks like this one. | yes |
| T8 | T8-speed | feature/teams/page/SpeedTab.kt, feature/teams/page/SpeedPart.kt, feature/teams/page/SpeedLineChart.kt | needs logic | Rows of your own Pokémon are 48dp high for the touch target, 44 on the board. | yes |
| T8a | T8a-speed-conditions | feature/teams/page/SpeedTab.kt, feature/teams/page/SpeedPart.kt | needs logic | More rows: terrain, who to check against and the turn 1 notes. | yes |
| T8b | T8b-speed-full | feature/teams/page/SpeedLineSheet.kt | change | Only data differs. | yes |
| T8c | T8c-speed-tapped | feature/teams/page/SpeedLineChart.kt, feature/teams/page/SpeedLineSheet.kt | change | Only data differs. | yes |
| T9 | T9-damage | feature/teams/page/DamageTab.kt, feature/teams/page/DamageMoves.kt | change | More conditions behind the "+" chip; "5+ hits" when more than four are needed. | yes |
| T9a | T9a-damage-foe-set | feature/teams/page/DamageTab.kt | change | No bottom bar, as on every editor page; the board draws one. | yes |
| T-Ma | TMa-menu | feature/teams/page/TeamMenu.kt | restyle | The app's own icons. | yes |
| T-Mb | TMb-menu-tools | feature/teams/page/TeamMenu.kt | restyle | The app's own icons. | yes |
| T-Mc | TMc-menu-rename | feature/teams/TeamSheets.kt | change | The field opens with its text selected. | yes |
| T-Md | TMd-menu-notes | feature/teams/TeamDataUi.kt | change | The app also shows the number of characters and a Standings link when there is one. | yes |
| T-Me | TMe-menu-move | feature/teams/TeamDataUi.kt | change | Folders are sorted by name. | yes |
| T-Me2 | TMe2-menu-new-folder | feature/teams/TeamDataUi.kt | change | Only data differs. | yes |
| T-Mf | TMf-menu-check-against | feature/teams/page/FoesControl.kt, feature/teams/page/LearnRow.kt | change | "A tournament team" shows only when tournament teams are loaded. | yes |
| T-E | TE-team-empty | feature/teams/page/TeamPage.kt | change | The mascot is the shared 64dp size. | yes |
| T-H | TH-history | feature/teams/history/HistoryScreen.kt, feature/teams/history/HistoryViewModel.kt, core/data/TeamHistoryStore.kt | change | Keeps 40 unnamed and 20 named versions, the app's limits. Rows are under 1dp taller. | yes |
| T-H2 | TH2-history-row-menu | feature/teams/history/HistoryScreen.kt | change | One row more: "Compare with another version". | yes |
| T-Ha | THa-history-compare | feature/teams/history/TeamDiffScreen.kt | change | "Why the score changed" is an extra closed row. | yes |
| T-Hb | THb-history-name | feature/teams/history/HistoryScreen.kt | change | The field opens with its text selected. | yes |
| T-Hc | THc-history-empty | feature/teams/history/HistoryScreen.kt | restyle | The mascot is the shared 64dp size. | yes |

### Batch 5: differences and notes

Differences on several boards
- Numbers, names, sprites and items are the app's own. The app writes straight apostrophes.
- The title of a team page starts 8dp further right than on the boards, as on every sub page of the shell.
- At large text the tab row is 56dp high, as in the other batches.
- What can be tapped is 48dp high where the board draws rows of 34 to 44dp right under each other: the two rows of Learn from my games, the GAME PLAN line and the pairs in Conditions (T8a).
- The six small sprites of the shrunk header (T2a) are one 48dp target back to the top: no board gives one of them a tap of its own.
- In the charts of the Speed line sprites can stand closer than 48dp. Each target takes the room its neighbours leave, and a tap goes to the nearest sprite. Every one of yours also has its row under the chart.
- Menus use the icon the app already has for a function: Battle plan, Meta check, Match stats and Team sheet are drawn with the icons of Season goals, Type chart, Stat tiers and so on, and one icon has one meaning in the app.
- Types count as open, resisted and hit hard by the app's own rules. A tile on Defense is red only for a type the line above the grid counts as open, and teal only when fewer than two are weak to it.
- A side that has no room for its whole line says a shorter one instead of ending in dots: "Open to Rock, Ice +2", the closed plan's "Win" line.
- "Find fixes" on a type (T4a) opens the weakness page. The fix search works against one foe, not against a type, and that page has the changes for a type.
- The team page uses the whole width where it draws two panes, by the rule of the shell (fillsWindow). The slot editor, the foe's set and the Speed line stay one column.
- "Edited 2 h ago", format and regulation of a team stand at the head of its row menu (T1c).
- T3a, T3c to T3i show one block alone. The page around it is drawn as extra pictures (T3a-…-page and so on); the Meta shift row needs live ranks and stays a sample.

Controls and pictures left out or changed
- "12 of 40" while a fix is looked for: the search does not know how many changes it will try.
- "Fairy cover" and a Terrain row of its own in What your team brings: the score has no such parts.
- The mascot no longer stands on the Summary; the "?" of Learn from my games is in the foes choice only.
- The bar at the bottom is hidden on the foe's set page.

Features no board shows, and where they are
- Back up and Restore: in the menu of the Teams bar.
- Score details, with Fit whole team: a tap on the grade.
- Switch loops: under the open Switch-ins row. Sources: at the end of Summary and Threats.
- The needs, sets and turn 1 notes of a foe: in its opened row on Threats.
- Terrain, who to check against and turn 1 notes for Speed: in the Conditions sheet.
- A foe's page and the Calc from Damage: hold a foe, or tap an attack.
- Compare two older versions: last row of a version's menu.

New logic
- One warning per team for the list, worked out off the main thread (ListWarning.kt).
- Fix can look for the next change and names other foes the same change answers (WorstMatchups.kt); its limits are unchanged.
- The points a set check fix is worth are the difference of two team scores.
- Every member's duel per foe, the count of common sets beaten and the count of pairs in which you move first are kept for the screen.
- Icy Wind and paralysis on Speed respect the abilities and items that block them.
- A change that could not be saved can be tried again at once (TeamSaver.retryNow), also while an attempt is running.
- A suggested change that would lower the team score is not offered: set check, meta shift, ties on Speed and in the plan, moves against a type.
- Moves against a type (T5a) leave out who already hits it hard, moves that cost their user HP, and moves on the weaker attacking stat.
- A deleted team comes back between its old neighbours, and a renamed folder stays chosen.

Not checked
- On a phone or emulator, and with TalkBack itself.
- At 320 dp wide and sideways only the list, Summary, Defense, Threats, Speed and Damage are drawn; the grade's "vs Top 20" button then stands under the grade.
- "A tournament team" in the Check against sheet with real teams: its picture uses a sample team.

## 6. Slot editor and pickers (38)

27 change · 7 needs logic · 4 restyle

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| T10 | T10-slot-editor | feature/teams/page/PokemonSheet.kt, feature/teams/page/SlotEditorParts.kt, feature/teams/SetParts.kt, feature/teams/page/SlotHints.kt | change | Rows are 48 dp, not 44 (tap rule), so the page is a little longer. The Speed line compares with the app's top 50. The ability line is a shortened data sentence. | yes |
| T10 | T10-slot-editor-font-1.3 | feature/teams/page/PokemonSheet.kt, feature/teams/page/SlotEditorParts.kt, feature/teams/SetParts.kt | change | Same as T10. The Set check row is not in the picture, because the app's set has nothing to check at that moment. | yes |
| T10 | T10-slot-editor-tablet | feature/teams/page/PokemonSheet.kt, feature/teams/page/SlotEditorParts.kt, feature/teams/SetParts.kt, feature/teams/brainui/SlotTipsCard.kt | needs logic | Same as T10. Only tips that raise the score are listed, so there are fewer rows. | yes |
| T10a | T10a-slot-editor-stat | feature/teams/SetParts.kt, core/designsystem/components/SpSlider.kt | change | The picture shows the page's small header on top, because the page is scrolled there. | yes |
| T10b | T10b-slot-editor-empty | feature/teams/page/PokemonSheet.kt, feature/teams/page/SlotEditorParts.kt, feature/teams/SetParts.kt, feature/collection/OwnedBuildActions.kt | change | Only data differs. | yes |
| T10c | T10c-slot-editor-which-mega | feature/teams/page/PokemonSheet.kt, feature/teams/page/SheetHeader.kt | change | Only data differs in the pop-up. The second Mega message with Undo was not compared in a picture. | yes |
| T10d | T10d-slot-editor-menu | feature/teams/page/PokemonSheet.kt, feature/teams/page/TeamMenu.kt, feature/collection/OwnedBuildActions.kt | change | Vs the meta keeps the app's own icon, as in Pro tools. Shiny and Mega join the menu while the header is small. | yes |
| T10e | T10e-slot-editor-replace-move | feature/teams/page/PokemonSheet.kt | change | Only data differs. | yes |
| T10f | T10f-slot-editor-item-held | feature/teams/page/PokemonSheet.kt, feature/teams/page/SetCheckCard.kt, core/domain/brain/SetCheck.kt | needs logic | The Held by line is a 48 dp row that opens Move item. It shows only for older or pasted teams. A fix also shows its reason and cost. | yes |
| T11 | T11-slot-tips | feature/teams/brainui/SlotTipsCard.kt, core/domain/brain/BuildAdvisor.kt, core/domain/brain/BrainApi.kt | needs logic | Only tips that raise the score are offered, and Use all only when they gain together. An extra row, All options and sources, holds the older parts. | yes |
| T12 | T12-choose-pokemon-slot | feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt | change | Reasons may take two lines. The explanation behind the old ? stands at the end of the list. | yes |
| T12 | T12-choose-pokemon-slot-font-1.3 | feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt | change | Same as T12. | yes |
| T12a | T12a-choose-pokemon-why | feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt | change | Stands over the picker. More parts have a row. The share is marked Smogon. | yes |
| T12b | T12b-choose-pokemon-filters | feature/teams/page/PickerFilters.kt, feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt | needs logic | Stands over the picker. Only data differs. | yes |
| T12c | T12c-choose-pokemon-order | feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt | needs logic | Stands over the picker. Only data differs. | yes |
| T12d | T12d-choose-pokemon-taken | feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt | change | The Mega forms are listed too, each with its own sentence, so the count is higher. | yes |
| T12e | T12e-choose-pokemon-working | feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt | change | Only data differs. | yes |
| T12f | T12f-choose-pokemon-few-left | feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt, feature/teams/brainui/FewPicksNote.kt, core/domain/brain/BlockRules.kt | change | Pokémon on the Don't suggest list stay in the list with a mark (owner's answer 10), so the count is the full one. | yes |
| T12g | T12g-choose-pokemon-end | feature/teams/page/PokemonPicker.kt, feature/teams/page/PickerSorts.kt, feature/teams/brainui/WhyNotSheet.kt | change | The explanation stands under Why not this one?. | yes |
| T13 | T13-choose-move-slot | feature/teams/page/MovePicker.kt, feature/teams/page/MovePickerLogic.kt | change | A row may name a teammate that has the move, and the weaker attack stat. The caption Share of its sets · Smogon is new. | yes |
| T13 | T13-choose-move-slot-font-1.3 | feature/teams/page/MovePicker.kt, feature/teams/page/MovePickerLogic.kt | change | Same as T13. | yes |
| T13a | T13a-choose-move-filters | feature/teams/page/MovePicker.kt, feature/teams/page/MovePickerLogic.kt | restyle | The app has more marks behind +N. The same four rows. | yes |
| T13b | T13b-choose-move-coverage | feature/teams/page/MovePicker.kt, feature/teams/page/MovePickerLogic.kt | change | The coverage line is 48 dp, not 40 (tap rule). | yes |
| T14 | T14-choose-item-slot | feature/teams/page/ItemPicker.kt, feature/teams/page/ItemCategories.kt | change | Three categories more than drawn. Boosting is the app's word for Type boost. The Smogon caption is new. | yes |
| T15 | T15-move-item | feature/teams/page/ItemMoveDialog.kt, feature/teams/page/ItemMove.kt | change | Only data differs. | yes |
| T15a | T15a-move-item-other | feature/teams/page/ItemMoveDialog.kt, feature/teams/page/ItemMove.kt | change | The list is in the order of the app's advice. | yes |
| T16 | T16-choose-nature-slot | feature/teams/page/NaturePicker.kt | change | Neutral has only Serious, with the line Not in Champions for the other four. | yes |
| T17 | T17-choose-ability-slot | feature/teams/page/AbilityChooser.kt, feature/teams/page/AbilityCards.kt | change | Opens for four or more abilities or when the chips do not fit. Recommended means most used. The Smogon line is new. | yes |
| T18 | T18-options-types | core/designsystem/components/OptionsDialog.kt, core/designsystem/components/CompactFilterRow.kt | restyle | Lists only the types the Pokémon's moves have. Stands over the picker. | yes |
| T18a | T18a-options-items | core/designsystem/components/OptionsDialog.kt, feature/teams/page/ItemCategories.kt | change | Three categories more, and Boosting instead of Type boost. | yes |
| T18b | T18b-options-conditions | core/designsystem/components/OptionsDialog.kt, feature/teams/page/DamageTab.kt | change | The app has more conditions (screens, terrains, Trick Room). Burned is not a condition of this tab. | yes |
| T18c | T18c-options-screens | core/designsystem/components/OptionsDialog.kt, feature/calc/FieldPanel.kt | restyle | Only data differs. | yes |
| T19 | T19-make-spread | feature/teams/page/MakeSpreadSection.kt, core/domain/brain/SpreadMaker.kt | change | The engine reads three goals, not four. KO goals, Top N and the source are behind KO goals and foes. | yes |
| T19a | T19a-make-spread-goals | feature/teams/page/MakeSpreadSection.kt, core/domain/brain/SpreadMaker.kt | change | Three goals, not four. Rows are 48 dp. | yes |
| T19b | T19b-make-spread-hit-back | feature/teams/page/MakeSpreadSection.kt, core/domain/brain/SpreadMaker.kt, core/domain/brain/SpreadTrade.kt, feature/calc/LiveAndHit.kt | needs logic | Only data differs. | yes |
| T19c | T19c-make-spread-two-hits | feature/teams/page/MakeSpreadSection.kt, core/domain/brain/SpreadMaker.kt, core/domain/brain/SpreadTrade.kt, feature/calc/LiveAndHit.kt | needs logic | Intimidate is not part of the counted goal, and a note says so when it is on. | yes |
| T19d | T19d-make-spread-near-miss | feature/teams/page/MakeSpreadSection.kt, core/domain/brain/SpreadMaker.kt | change | Drawn with another Pokémon of the team, because it needs a goal missed by little. | yes |
| T19e | T19e-make-spread-no-goal | feature/teams/page/MakeSpreadSection.kt, core/domain/brain/SpreadMaker.kt | restyle | Only data differs. | yes |

**Batch 6: differences and notes**

- Rows that react to a tap are 48 dp high, also where a board draws 44 or 40: moves, stat cells, the coverage line, goal rows. The goal lines under Make spread open together as one target.
- Percentages are shares of Smogon sets and always have the word Smogon beside them. Live data shows ranks only.
- The Speed line compares with the app's top 50, the board with a top 20.
- Goals: the engine reads three, so the page says "Pick up to 3". Points that are left over go where the engine puts them.
- Tips and set check fixes are offered only when they raise the team's score. Without such a fix the check says "No safe one-tap fix: change it by hand."
- A locked move must be unlocked before it can be replaced by hand. A change of nature or Stat Points starts no new team record.
- Undo in the slot editor puts back only what the last change touched in this slot.
- Closing the picker when "Move item?" opens: Cancel goes back to the page, not to the picker.
- Forms of one Pokémon fold into its Why pop-up, and the count over the whole list counts every form. A second good reason stands there too.
- Neighbouring rows of Choose Pokémon give different reasons where they have one. "!" before the reason marks a Pokémon that also costs the team something; the Why pop-up says what.
- Tips never put a status move on a Choice item or Assault Vest holder. Trick and Switcheroo stay possible with a Choice item.
- T18b: no Tailwind and no Burned chip. The Damage tab's conditions count for both sides alike, so Tailwind would change neither the damage nor who moves first. Burn belongs to one Pokémon and is set in the Calc. Trick Room, Reflect, Light Screen and the terrains are extra.
- T18b and T18c: the condition pictures are pixel art on a 32 grid and draw at whole steps only. So the size depends on the screen: 24 dp at 420 dpi, 21 dp at 480 dpi and 32 dp in the test pictures (320 dpi).
- Filters is hidden while a search is typed.

Features no board shows, and where they are now:

- Fit team stands in the menu while the set is untouched, because the page shows Autofill there.
- The most used chips for item, nature and moves are under Tips, first in All options and sources, one line each with "+N" for the rest.
- What the points in Choose Pokémon mean is behind the "?" at the end of its list.
- A Pokémon without usage numbers has the "No usage data" line with its "?" at the end of the editor.
- The help for Stat Points is behind the points count. An ability's share and team notes are in its hold text and in the list.
- Popular set, tournament lines, all move options, Rebuild from scratch and the sources are behind All options and sources, under Tips.
- KO goals, the number of foes and the source are behind KO goals and foes, under Make spread.
- The small header while scrolling stays.

Not checked: a real phone or emulator, TalkBack by ear, and the second Mega message in a picture.

## 7. Team engines (54)

30 change · 16 needs logic · 8 restyle

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| B1 | B1-check-gaps | feature/teams/page/GapsSheet.kt, core/domain/brain/CheckGaps.kt | change | Built. "?" kept beside the X. | yes |
| B1a | B1a-check-gaps-open | feature/teams/page/GapsSheet.kt, core/domain/brain/CheckGaps.kt | needs logic | Built. "?" kept. What the change costs shows when the engine knows a cost. | yes |
| B1b | B1b-check-gaps-searching | feature/teams/page/GapsSheet.kt, core/domain/brain/CheckGaps.kt | needs logic | Built. "?" kept. | yes |
| B1c | B1c-check-gaps-none | feature/teams/page/GapsSheet.kt, core/domain/brain/CheckGaps.kt | change | Built. "?" kept. | yes |
| B1d | B1d-check-gaps-no-fix | feature/teams/page/GapsSheet.kt, core/domain/brain/CheckGaps.kt | change | Built. "?" kept. | yes |
| B1e | B1e-check-gaps-timeout | feature/teams/page/GapsSheet.kt, core/domain/brain/CheckGaps.kt | change | Built. "?" kept. | yes |
| B2 | B2-improve-team | feature/teams/page/ImproveSheet.kt, core/domain/brain/TeamImprover.kt | change | Built. "?" and the Set check fixes kept under the changes. Options that raise the score but were not chosen stand unticked. | yes |
| B2 | B2-improve-team-font-1.3 | feature/teams/page/ImproveSheet.kt, core/domain/brain/TeamImprover.kt | change | As B2. | yes |
| B2a | B2a-improve-team-searching | feature/teams/page/ImproveSheet.kt, core/domain/brain/TeamImprover.kt | needs logic | Built. "?" kept. The bar follows the time used, as the engine does not know how many tries are left. | yes |
| B2b | B2b-improve-team-none | feature/teams/page/ImproveSheet.kt, core/domain/brain/TeamImprover.kt | change | Built. "?" kept. Shows only when the Set check has nothing either. | yes |
| B2c | B2c-improve-team-timeout | feature/teams/page/ImproveSheet.kt, core/domain/brain/TeamImprover.kt | change | Built. "?" kept. "Keep looking" runs the search again with warm caches; it does not go on from the stop. "Why not this one?" stands under it. | yes |
| B2d | B2d-improve-team-cannot-run | feature/teams/page/ImproveSheet.kt, core/domain/brain/TeamImprover.kt | change | Built. "?" kept. | yes |
| B3 | B3-fit-team | feature/teams/page/FitPreviewSheet.kt, feature/teams/page/FitWholeTeam.kt, core/domain/brain/FitPreview.kt | needs logic | Built. "?" kept. Stat Points show the whole spread, not only the stats that change. | yes |
| B3a | B3a-fit-one | feature/teams/page/PokemonSheet.kt, feature/teams/page/FitPreviewSheet.kt | change | Built. As B3. | yes |
| B3b | B3b-fit-progress | feature/teams/page/FitPreviewSheet.kt, feature/teams/page/FitWholeTeam.kt, core/domain/brain/FitPreview.kt | needs logic | Built. "?" kept. | yes |
| B4 | B4-optimize-setup | feature/teams/page/OptimizeTeam.kt, core/domain/pro/prep/TeamOptimize.kt | change | Built. "Auto: Hyper offense" takes two lines in its button. On narrow screens and with large text the role stands under the name. The reason for the Auto role shows in the preview, behind the details. | yes |
| B4a | B4a-optimize-role | feature/teams/page/OptimizeTeam.kt, core/domain/pro/prep/TeamOptimize.kt | restyle | Built. | yes |
| B5 | B5-optimize-preview | feature/teams/page/OptimizeTeam.kt, core/domain/pro/prep/TeamOptimize.kt | change | Built. Stat Points show the whole spread. The second count line is behind the details. | yes |
| B5a | B5a-optimize-preview-survives | feature/teams/page/OptimizeTeam.kt, core/domain/pro/prep/TeamOptimize.kt | change | Built. As B5. | yes |
| B6 | B6-best6-setup | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | change | Only data differs. | yes |
| B6 | B6-best6-setup-font-1.3 | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | change | Only data differs. | yes |
| B6a | B6a-best6-setup-none-owned | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | change | Build team stays gold and the line says that the team then comes from all Pokémon: the app builds without a mark, and that rule wins. | yes |
| B7 | B7-best6-working | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | needs logic | The places show who is in for sure, not the team that is tried right now: the search only reports how far it is. The line names a Pokémon only when one is fixed. | yes |
| B8 | B8-best6-result | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | needs logic | The three teams are put together in the test, see the note below. That test engine also hides Why not this one? in the picture. | yes |
| B8 | B8-best6-result-font-1.3 | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | needs logic | As B8. | yes |
| B8 | B8-best6-result-tablet | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | needs logic | As B8. No Other picks are open in the picture; the bar at the bottom stands 4dp lower. | yes |
| B8a | B8a-best6-result-safest | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | restyle | As B8. The board is a cut-out; the app picture is the whole page. | yes |
| B8b | B8b-best6-result-same | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | restyle | As B8a. | yes |
| B8c | B8c-best6-result-saved | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | change | The worst matchup moves into Watch out for once the team is saved. The team is named after what is free. | yes |
| B8d | B8d-best6-result-other-picks | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | change | Only data differs. | yes |
| B9 | B9-best6-without | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | change | Only data differs. | yes |
| B9a | B9a-best6-keep | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BestSixViewModel.kt | change | Only data differs. | yes |
| B10 | B10-build-around | feature/teams/brainui/BestSixScreen.kt, feature/teams/brainui/BuildAroundParts.kt, core/domain/brain/AnchorRoles.kt | needs logic | More needs than on the board. Strengths and limits and More choices stand above Build team (features kept). | yes |
| B11 | B11-why-not | feature/teams/brainui/WhyNotSheet.kt, core/domain/brain/WhyNot.kt | change | Longer win and loss lines: they name the attack and the hits it needs. The set that is tried stands under them (feature kept). | yes |
| B11a | B11a-why-not-choose | feature/teams/brainui/WhyNotSheet.kt, core/domain/brain/WhyNot.kt | change | A line names Smogon as the source of the shares. | yes |
| B11b | B11b-why-not-working | feature/teams/brainui/WhyNotSheet.kt, core/domain/brain/WhyNot.kt | restyle | The bar runs without a share: the engine does not report how far this check is. | yes |
| B11c | B11c-why-not-taken | feature/teams/brainui/WhyNotSheet.kt, core/domain/brain/WhyNot.kt | change | Only data differs. | yes |
| B11d | B11d-why-not-better | feature/teams/brainui/WhyNotSheet.kt, core/domain/brain/WhyNot.kt | restyle | Longer win and loss lines and the set, as B11. In this low cut-out Use it is therefore reached by scrolling. | yes |
| B11e | B11e-why-not-rules | feature/teams/brainui/WhyNotSheet.kt, core/domain/brain/WhyNot.kt | change | Only data differs. | yes |
| B12a | B12a-steps-start | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | change | Auto the rest is dimmed until a Pokémon is chosen: it keeps your picks, and Best 6 is the page that chooses all six. A line names Smogon as the source of the shares. | yes |
| B12b | B12b-steps-anchor | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | needs logic | Only data differs. | yes |
| B12c | B12c-steps-covers | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | needs logic | "One against one" under the title says how it is counted. Rows of 48dp. | yes |
| B12d | B12d-steps-weak | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | needs logic | All its weak spots folds under the threats (feature kept). Longer reasons, with the damage they come from. | yes |
| B12e | B12e-steps-mode | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | needs logic | Longer reasons, as B12d. | yes |
| B12e | B12e-steps-mode-font-1.3 | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | needs logic | Longer reasons, as B12d. The plus is a 48dp tile. | yes |
| B12f | B12f-steps-fill | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | needs logic | Next is dimmed until all six are chosen. More than three open points fold behind "+N more". | yes |
| B12g | B12g-steps-complete | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | change | Only data differs. | yes |
| B12h | B12h-steps-added | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | change | The board is a cut-out; the app picture is the whole page. | yes |
| B12i | B12i-steps-filling | feature/teams/brainui/GuidedBuildScreen.kt, core/domain/brain/GuidedBuild.kt | restyle | Only data differs. | yes |
| B13 | B13-score-details | feature/teams/brainui/EditorBrainOverview.kt, feature/teams/page/SummaryTab.kt | change | Built. The engine's own reasons are longer than the samples and wrap. "Not final" line, all reasons, Fit whole team and the tournament team row kept. | yes |
| B14 | B14-suggest | feature/teams/brainui/SuggestPokemon.kt | change | Built. "Why not this one?" row kept under "Show all". | yes |
| B15 | B15-proven-cores | feature/teams/page/ProvenCoresSection.kt, core/domain/brain/ProvenCores.kt | change | Built. Source line kept. | yes |
| B16 | B16-dont-suggest | feature/settings/DontSuggest.kt | restyle | Built. The page icon is the app's own note icon. | yes |
| B16a | B16a-dont-suggest-done | feature/settings/DontSuggest.kt | restyle | Built, with the message on the Suggest rows. The board draws the Pokémon picker, which is batch 6. | yes |

### Batch 7a: differences and notes

Boards B1 to B5a and B13 to B16a, compared in light and dark. Sample numbers and names differ from the app's test team.

Kept although no board draws it:
- "?" in the sheets Check gaps, Improve team and Fit whole team.
- The Set check fixes in Improve team, under the changes.
- "Why not this one?" in Suggest a Pokémon. The row has the look of the other link rows (`WhyNotLine`, also used by part two).
- In Score details: the "Not final" line, "Every reason", Fit whole team and the tournament team row.
- The source line of the proven cores.

Left out:
- The Top N footer in the sheets. The Summary's "vs Top 20" sets it and the Summary's footer names the source.
- The hint "Mark the Pokémon you have" and its button in Suggest a Pokémon, when My Pokémon is not used.
- The caption "Its usual sets go in" of the proven cores.
- The attack tables of members that do not change, in Optimize vs meta.
- The grades before and after in the rows of Check gaps. The gain in points stands there.

What works differently now:
- Every sheet states the real score of exactly the ticked changes, worked out off the main thread.
- No sheet offers a change that adds nothing. Fit whole team drops a new set worth less than 0.1 as shown, unless its old set would break a team rule beside the others. The Fit engine itself is unchanged.
- "Other options" in Improve team may lower the score. The loss is shown and they start unticked.
- Optimize vs meta stops and drops its result when the team changes, and stops when the Summary tab is left. Its result does not survive a rotation, as before.
- Undo takes back only what Apply changed, and only where nobody changed it since.
- Forms with the same types and stats take one row in Suggest a Pokémon.

Texts not on a board: "Stopped before every change was tried.", "Stopping…", "No change closes this gap without costing team score.", "No Pokémon raises the score of this team.", "The team changed meanwhile. Run it again.", "Auto chose …", "Fit again", "Every reason", "Changed N Pokémon", "Optimized N Pokémon" and the gap badges Missing, Thin, 1 answer, Speed plan, Tie, No strong hit and Few.

Shared parts: `EngineParts.kt` is new and shared with part two. In `PixelButton` with `opensList`, words that wrap leave the arrow its room.

### Batch 7b: differences and notes

Differences on several boards
- Numbers, names, sprites and items are the app's own. Reasons are the engine's own words, so they run longer than on the boards.
- What can be tapped is 48dp high where a board draws 36, 40 or 44dp. On Step by step the row of six therefore starts 4dp lower.
- The title starts 8dp further right, as on every sub page of the shell.
- The folded rows (What it brings, Watch out for, Show all, More choices) use the calc's ExpandRow. Batch 4 gives it the heavier title and the small arrow; this branch still has the old one.
- On the sheets and pop-ups the page behind is left empty in the app pictures.
- "Can OHKO" stands where only the higher rolls knock out.

Controls left out
- The team that is tried right now, while Best 6 works (B7): the search does not report it.

Features no board shows, and where they are
- Strengths and limits of the Pokémon you build around, and Must have, Leave out and the switches for it: folded rows on Build around.
- A member's whole set and its other reasons: a tap on the member. How many teams were checked, and how many you own: under What it brings.
- What its attacks do, All its weak spots: folded rows on steps 2 and 3. A partner goes out with a tap in the row of six, not on the finished team.
- The Support picks on step 4 of Step by step. The note about a long Don't suggest list: on the setup and on the steps.

Best 6 chooser
- With the bundled usage data the engine finds no second team close enough to Strongest, so Safest and Different say "Same as Strongest" (BestThreeTest says the same). For B8, B8a and B8b the test therefore shows three real engine teams, each built without the picks of the others, in the order of their scores. The labels Safest and Different are the test's there.
- "Same as Strongest" also stands where the search ran out of time before it found another team. The engine does not say which of the two it was.

New logic
- A Best 6 search lives in the app, one at a time. It goes on after leaving the page and through a rotation; Cancel ends it. A message says when it is ready, and Open shows that team, also from a Best 6 around another Pokémon (BestSixSearch.kt).
- Step by step keeps a draft in the preferences (key guided_draft). It is checked against the game data when it is read, and Save or Start over removes it (GuidedDraft.kt).
- Edit its set opens the slot editor on the first Pokémon, in a window of its own because the shell draws this page's top bar. "Play it as" gives the Pokémon the set of that role; going back to a role brings back the set you left there. A Mega Stone put on or taken off changes the Pokémon named at the top.
- A team that was changed while it was being written is not shown as saved.
- What to watch out for, the reasons of each need, the "Fast instead" and "Switch loop" picks and the damage ranges come from the engine's own duels and damage calcs.
- Lists to choose from say "On your Don't suggest list" at such a Pokémon. It can still be chosen. The team's own picker uses the same words (ON_DONT_SUGGEST).

Notes for the merge
- usesWholeWidth in ui/Panes.kt also names BEST_SIX here; other branches name CALC in the same function. Both belong in it.
- SlotEditorPage is called with the parameters that this branch and batch 6 share.

Not checked
- Nothing was run on a phone or an emulator. The slot editor opened from Step by step has tests for its edits but was not looked at as a picture.

## 8. Battle prep, board, sharing (28)

9 needs logic · 17 change · 1 new · 1 restyle

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| V1 | V1-battle-plan | feature/battle/PlannerScreen.kt, core/domain/brain/BattlePlanner.kt | needs logic | The likely lead and its reason come from the pair judge. "Other options" and "Answers to their team" stay, closed. Every row opens its whole reasons. | yes |
| V1 | V1-battle-plan-font-1.3 | feature/battle/PlannerScreen.kt, core/domain/brain/BattlePlanner.kt | needs logic | As V1. | yes |
| V1 | V1-battle-plan-tablet | feature/battle/PlannerScreen.kt, core/domain/brain/BattlePlanner.kt | needs logic | As V1; the left pane is 480 dp at most and keeps "Other options". | yes |
| V1a | V1a-battle-plan-no-foe | feature/battle/PlannerScreen.kt, core/domain/brain/BattlePlanner.kt | change | Data only. | yes |
| V1b | V1b-battle-plan-clipboard | feature/battle/PlannerScreen.kt, feature/battle/TheirPaste.kt | change | Data only. | yes |
| V2 | V2-matchup-grid | feature/battle/MatchupGridCard.kt, core/domain/brain/MatchupGrid.kt | needs logic | Opens in place in Battle plan. Five tones: a doubled mark is a clear win or loss. Squares are under 44 dp at 320 dp. | yes |
| V2a | V2a-matchup-grid-trick-room | feature/battle/MatchupGridCard.kt, core/domain/brain/MatchupGrid.kt | needs logic | As V2. The changed squares blink once, not with Reduce motion. | yes |
| V3 | V3-meta-check | feature/battle/MetaCheckScreen.kt, feature/battle/TopTeams.kt | needs logic | A tap on a team opens who leads, who stays home and all reasons; a tap on the answer line lists all such foes. | yes |
| V4 | V4-compare-teams | feature/battle/CompareTeamsScreen.kt, feature/battle/CompareTeamsLogic.kt | change | Rows are 26 dp and explained as a group on a tap; hyphens in names don't break. | yes |
| V5 | V5-board | feature/board/BoardScreen.kt, feature/board/BoardLogic.kt | change | Rows of a card are one target. The chosen moves, ties and the speed chart are under "Turn order". | yes |
| V5 | V5-board-tablet | feature/board/BoardScreen.kt, feature/board/BoardLogic.kt | needs logic | The field's groups are "Your side", "Foes' side" and "On the field", because both sides attack here. | yes |
| V5a | V5a-board-pokemon | feature/board/BoardScreen.kt, feature/board/BoardLogic.kt | needs logic | Shows where the set comes from. | yes |
| V5b | V5b-board-move | feature/board/BoardScreen.kt, feature/board/BoardLogic.kt | new | Says when the Calc can't take a stage of the target. | yes |
| V5c | V5c-board-empty | feature/board/BoardScreen.kt, feature/board/BoardLogic.kt, feature/board/BoardViewModel.kt | change | Shown after "Clear": the app still fills the board on the first visit. | yes |
| V6 | V6-share-sheet | feature/teams/TeamDataUi.kt, feature/teams/share/TeamShareUi.kt | change | The picture, QR and copy icons are the app's own. | yes |
| V7 | V7-share-picture-team | feature/teams/share/ShareCardLayout.kt, feature/teams/share/ShareCardRenderer.kt | change | The orb is 16 dp, not 20, so its pixels stay whole. The code is larger than the sample one: a team needs more modules. | yes |
| V7a | V7a-share-picture-preview | feature/teams/share/TeamShareUi.kt | restyle | Data only. | yes |
| V7b | V7b-share-picture-tiers | feature/meta/TierCard.kt | change | Source and date beside the format; no regulation on live ranks, which have none. A long list gets sprites of 24 dp, then smaller gaps, and "+N more". | yes |
| V7c | V7c-share-picture-meta | feature/meta/MetaWeekCard.kt | needs logic | Live data shows ranks and places, no percent. Two source lines make the rows a little lower. | yes |
| V7d | V7d-share-picture-build-around | feature/teams/brainui/AroundCard.kt | change | The grade stands at the end, and "also ..." names the two other partners. | yes |
| V8 | V8-qr-sheet | feature/teams/share/TeamShareUi.kt, core/qr/QrCode.kt | change | The code is as large as the sheet allows. | yes |
| V8a | V8a-qr-too-big | feature/teams/share/TeamShareUi.kt | change | A name over 60 letters is cut in the title. | yes |
| V9 | V9-import-sheet | feature/teams/IncomingTeamSheet.kt, feature/teams/IncomingTeam.kt, feature/teams/TeamsViewModel.kt | change | The name row is 48 dp high. Paste, scan, share and links all come here. | yes |
| V9a | V9a-import-loading | feature/teams/IncomingTeamSheet.kt, feature/teams/IncomingTeam.kt | change | Only a link loads, so only a link shows it. | yes |
| V9b | V9b-import-not-a-team | feature/teams/IncomingTeamSheet.kt, feature/teams/IncomingTeam.kt, feature/teams/TeamsScreen.kt | change | Also names Pokémon that are not in the game, and says when a text is too long. | yes |
| V9c | V9c-import-no-connection | feature/teams/IncomingTeamSheet.kt, feature/teams/IncomingTeam.kt | change | "Paste not found" stays, without "Try again". | yes |
| V10 | V10-team-sheet | feature/export/TeamSheetScreen.kt, feature/export/SheetLayout.kt, feature/export/CheatSheet.kt | change | Three pages, not two: their best hits have a page. The pinned bar keeps the app's line above it. | yes |
| V10a | V10a-team-sheet-pages | feature/export/TeamSheetScreen.kt, feature/export/SheetLayout.kt, feature/export/CheatSheet.kt | change | Adds page numbers, the source line, a second Speed with Tailwind, eight foes, not six, and a third page with their best hits. "Notes" stands on the last page when page 2 is full. | yes |

### Batch 8: differences and notes

Compared: 28 of 28, light and dark, on pictures made by the tests.

General
- Bring 4, leads, matchups and verdicts are the planner's and the pair judge's own; no win percentage is shown.
- Rows that can be tapped are 48 dp where a board has 44 dp. The rows of Compare teams (26 dp) and of a card on the Board (24 dp) share one target.
- At 320 dp the squares of the matchup grid are smaller than 44 dp, because six of them stand on one line.
- A move name on the Board gets smaller before it is cut.

Kept, on no board
- Battle plan: "Other options", "Answers to their team", all reasons behind a tap.
- Board: the source of a set, "Intimidate on entry", the chosen moves, ties and the speed chart under "Turn order", the first fill, the "?".
- Import: the other messages (paste not found, too long, Pokémon not in the game), the notes on what changed.
- Team sheet: a tap shows a page large; each foe's best hit on yours with the KO; the Speeds with Tailwind; eight foes.

Gone
- Team picture: item icons, type chips, nature arrows, the date. Meta picture: rising, falling and new as lists, now the first ten. Build around picture: the strengths. Tier picture: its own letter colours. Sheet: the sprites. QR: the tip on brightness, now the screen is made bright.
- Teams: "Paste" no longer saves at once; it opens the preview, with its notes, first.

New logic, tested
- Battle plan: their likely lead with a reason (pair judge), both Speeds in a square, "Only one sure answer" across all teams (read under Trick Room when the plan is).
- Battle plan and Meta check: another team shows at once with a loading sign, never with the results of the one before.
- Board: all stages, Aurora Veil, Helping Hand, Friend Guard, auras and critical hits, all through the Calc's engine. The saved board moved to version 3, with a tested migration. Weather Ball shows its type and power in the weather.
- Import: a note when a level or EVs were changed.
- Pictures are 1080 x 1350. A test reads the QR code's modules back out of the drawn picture.

Not taken over
- "Open in Calc" leaves the target's stages behind, because the Calc has none for the defender. The sheet says so when it matters.
- "Image" on the team sheet is page 1 only.

Not checked
- A real phone, a camera on the QR code, a printed page, TalkBack by ear.

## 9. Meta (25)

5 needs logic · 13 change · 6 restyle · 1 new

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| M1 | M1-usage | feature/meta/UsageTab.kt, feature/meta/UsageRows.kt | needs logic | Live rows show the rank and the places moved, no percent or points: the live data has none. | yes |
| M1 | M1-usage-font-1.3 | feature/meta/UsageTab.kt, feature/meta/UsageRows.kt | needs logic | As M1. The format pill is shorter and the tabs are taller (app shell). | yes |
| M1 | M1-usage-tablet | feature/meta/UsageTab.kt, feature/meta/UsageRows.kt, ui/Panes.kt | needs logic | As M1. List pane 420 dp instead of 480, top bar over both panes (shared shell). The page beside opens with its short header (batch 3). | yes |
| M1a | M1a-usage-search | feature/meta/UsageTab.kt, feature/meta/UsageRows.kt | change | As M1: no percent on live rows. | yes |
| M1b | M1b-usage-smogon | feature/meta/UsageTab.kt, feature/meta/UsageRows.kt | restyle | At 320 dp a long name takes a second line, or its types go under it. | yes |
| M1c | M1c-usage-ranks-only | feature/meta/UsageTab.kt, feature/meta/UsageRows.kt | change | "Percentages are not available" shows only while there is no 7-day history; after that the arrows show. | yes |
| M1d | M1d-usage-offline | feature/meta/UsageTab.kt, feature/meta/UsageRows.kt | new | As M1: no percent on live rows. | yes |
| M1d2 | M1d2-usage-offline-empty | feature/meta/MetaScreen.kt | change | Mascot a little smaller (shared empty state). | yes |
| M1e | M1e-usage-loading | feature/meta/MetaScreen.kt | change | | yes |
| M2 | M2-tiers | feature/meta/TierViews.kt, feature/meta/TierLogic.kt | change | Arrows compare 7 days for live ranks. Sprites stand 8 dp apart, 7 on the board, so each is a 48 dp touch target. | yes |
| M2a | M2a-tiers-names | feature/meta/TierViews.kt, feature/meta/TierLogic.kt | change | | yes |
| M3 | M3-movers | feature/meta/MetaScreen.kt, feature/meta/MoverRows.kt | needs logic | New and Trend lines stay, folded, above the source line. The source line names the real source (Smogon); live ranks say "Compared with the ladder on <date>" and show places. | yes |
| M3a | M3a-movers-too-early | feature/meta/MetaScreen.kt, feature/meta/MoverRows.kt | change | Shows only when live ranks have no 7-day history and there are no two monthly files. | yes |
| M3b | M3b-movers-none | feature/meta/MetaScreen.kt, feature/meta/MoverRows.kt | restyle | The source line names the real source (Smogon). | yes |
| M4 | M4-teams | feature/meta/TourLibraryUi.kt, feature/meta/TourLibrary.kt | change | | yes |
| M4a | M4a-teams-filters | feature/meta/TourLibraryUi.kt, feature/meta/TourLibrary.kt | change | | yes |
| M4b | M4b-teams-none | feature/meta/TourLibraryUi.kt, feature/meta/TourLibrary.kt | restyle | Mascot a little smaller (shared empty state). | yes |
| M4c | M4c-teams-row-menu | feature/meta/MetaScreen.kt | restyle | | yes |
| M5 | M5-tournament | feature/meta/TournamentScreen.kt | change | The top bar is 4 dp taller (shared). No bottom bar on this page (app shell). | yes |
| M5a | M5a-tournament-text | feature/meta/TournamentScreen.kt | restyle | Text uses the phone's own monospace font. Guessed Stat Points and natures are left out. | yes |
| M6 | M6-watchlist | feature/meta/WatchlistUi.kt, feature/meta/Watchlist.kt | change | Contents follow the app: top 12 and risers. "New on list" badge stays. Live change is in places. | yes |
| M6a | M6a-watchlist-none | feature/meta/WatchlistUi.kt, feature/meta/Watchlist.kt | change | Mascot a little smaller (shared empty state). | yes |
| M6b | M6b-watchlist-fixes | feature/meta/WatchlistUi.kt, feature/meta/Watchlist.kt | needs logic | "Find counters" stays under the options. One line below it says whether the longer search still runs; a change it finds joins the list, by gain, when "Show" is tapped. | yes |
| M6c | M6c-watchlist-no-team | feature/meta/WatchlistUi.kt, feature/meta/Watchlist.kt | restyle | Mascot a little smaller (shared empty state). | yes |
| M7 | M7-about-data | feature/meta/MetaSourceHeader.kt | change | Usage says "Percentages are not available" and Change says "Places since <date>" for live ranks. "More about these numbers" keeps the longer notes behind an arrow. | yes |

### Batch 9: differences and notes

Differences on several boards
- Live "Battle data" shows ranks and places only, never a percentage. Percentages show only where the list is labelled Smogon.
- Movers compares 7 days for live ranks (from 2 places) and last month for Smogon (from 0.5 points). The line at the top of the tab says which.
- The amber notice about an older regulation stays above Smogon's months.
- The search icon in the top bar belongs to the app shell; the Meta boards draw none.

Controls and pictures left out or changed
- The watchlist row opens the team's Threats tab; it cannot scroll to that Pokémon there.

Features no board shows, and where they are
- New Pokémon and trend lines: folded at the end of Movers. The Smogon usage list also shows each trend line where the row has room: phones from about 411 dp wide at the normal text size, and one-pane tablets. Not at 360 dp and not beside an open page, where the boards draw none.
- "New on list" badge: on the watchlist row. "Also watch": under the list.
- "Find counters": last row of the Fix sheet.
- Empty team: its own state on the Watchlist tab.
- Long notes, credits and the Data status link: in the "?" sheet behind "More about these numbers".

New logic
- Fix options show what goes, what comes, the score gained and what the team gives up (WatchFixes.kt). Only changes that raise the score and pass the rules of Improve team are offered.
- Undo puts back only the slot the fix changed, on the newest copy of the team. When that slot changed since, it says so and changes nothing.
- Back closes the Usage search first.
- A tournament page opens on the team that was tapped (tournament/{id}?team=n).

Movers and "Also watch" rows are 48 dp high instead of 36 and 40: rows right under each other cannot reach a 48 dp touch height otherwise, and the rule for 48 dp targets wins.

Not checked
- On a phone or emulator, and with a real lost connection.
- The Showdown text sheet (M5a) in landscape. The other screens were looked at in light at 320 dp with font 1.3 and at 800 x 360.

## 10. Tools (29)

12 change · 16 needs logic · 1 restyle

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| X1 | X1-all-tools | feature/pro/ProHubScreen.kt | change | Icons are the app's own. | yes |
| X1 | X1-all-tools-tablet | feature/pro/ProHubScreen.kt | change | Icons are the app's own. | yes |
| X2 | X2-stat-tiers | feature/speed/SpeedScreen.kt, feature/speed/SpeedLogic.kt | needs logic | Data only. | yes |
| X2 | X2-stat-tiers-font-1.3 | feature/speed/SpeedScreen.kt, feature/speed/SpeedLogic.kt | change | Data only. | yes |
| X2 | X2-stat-tiers-tablet | feature/speed/SpeedScreen.kt, feature/speed/SpeedLogic.kt | change | The pane starts under the top bar and "?" stands at the end of the whole bar. "Only <name>" and "More" added. | yes |
| X2a | X2a-stat-tiers-modifiers | feature/speed/SpeedScreen.kt, feature/speed/SpeedLogic.kt | needs logic | "More" added (Trick Room). The stepper tiles are 40 wide as everywhere in the app, not 48. | yes |
| X2b | X2b-stat-tiers-adjust | feature/speed/SpeedScreen.kt, feature/speed/SpeedLogic.kt | change | "Only <name>" added (Scarf, paralysis and stage of it alone). | yes |
| X2c | X2c-stat-tiers-my-team | feature/speed/SpeedScreen.kt, feature/speed/SpeedLogic.kt | needs logic | No search icon: there is nothing to search in a team. | yes |
| X2d | X2d-stat-tiers-choose | feature/speed/SpeedSheets.kt, feature/speed/SpeedViewModel.kt | needs logic | "Show more" when the teams have more than three. | yes |
| X2e | X2e-stat-tiers-not-pinned | feature/speed/SpeedScreen.kt, feature/speed/SpeedLogic.kt | change | Data only. | yes |
| X3 | X3-type-chart | feature/typechart/TypeChartScreen.kt, feature/typechart/TypeChartLogic.kt | change | Data only. | yes |
| X3a | X3a-type-chart-attacking | feature/typechart/TypeChartScreen.kt, feature/typechart/TypeChartLogic.kt | needs logic | ×½ and ×0 stay as lines under ×2. | yes |
| X3b | X3b-type-chart-full | feature/typechart/TypeChartScreen.kt, feature/typechart/TypeChartLogic.kt | change | Data only. | yes |
| X3c | X3c-type-chart-empty | feature/typechart/TypeChartScreen.kt, feature/typechart/TypeChartLogic.kt | restyle | Nothing. | yes |
| X4 | X4-find-by-matchup | feature/teams/weakness/MatchFinderScreen.kt, feature/teams/weakness/MatchFinderLogic.kt | needs logic | More kinds of answers (see notes). | yes |
| X4a | X4a-find-by-matchup-types | core/designsystem/components/TypePickerSheet.kt, feature/teams/weakness/MatchFinderScreen.kt, feature/teams/weakness/MatchFinderLogic.kt | change | Data only. | yes |
| X4a2 | X4a2-find-by-matchup-verb | feature/teams/weakness/MatchFinderLogic.kt | needs logic | Nothing. | yes |
| X4b | X4b-find-by-matchup-none | feature/teams/weakness/MatchFinderScreen.kt, feature/teams/weakness/MatchFinderLogic.kt | change | The mascot has the size of all empty pages, so the lines stand up to 8 dp higher. The source is under it. | yes |
| X5 | X5-weakness-page | feature/teams/weakness/WeaknessScreen.kt, feature/teams/weakness/WeaknessLogic.kt | needs logic | No swaps that lower the score (see notes). ×4 and ×0 stand under their sprite. Lists longer than two get "Show more". | yes |
| X6 | X6-regulation | feature/regulation/RegulationScreen.kt, feature/regulation/RegulationLogic.kt | needs logic | No days left or bar: the data has no end date. | yes |
| X6a | X6a-regulation-detail | feature/regulation/RegulationDetailScreen.kt | change | Same; "Added" is longer. | yes |
| X6b | X6b-regulation-no-end | feature/regulation/RegulationScreen.kt | change | Nothing. | yes |
| X7 | X7-rules-guide | feature/rules/RulesScreen.kt, feature/rules/RulesLogic.kt, assets/rules.json | needs logic | Has a "?" and an arrow for the whole text; link words differ (see notes). | yes |
| X8 | X8-train | feature/drills/DrillsScreen.kt, feature/drills/DrillPages.kt, core/domain/drills/Drills.kt | needs logic | "Practice as" and the source under the drills. | yes |
| X8a | X8a-train-question | feature/drills/DrillsScreen.kt, feature/drills/DrillPages.kt | needs logic | Nothing. | yes |
| X8b | X8b-train-right | feature/drills/DrillsScreen.kt, feature/drills/DrillPages.kt | needs logic | Nothing. | yes |
| X8c | X8c-train-wrong | feature/drills/DrillsScreen.kt, feature/drills/DrillPages.kt | needs logic | "Sometimes" added; the sentence names damage and chance only. | yes |
| X8d | X8d-train-end | feature/drills/DrillsScreen.kt, feature/drills/DrillPages.kt, feature/drills/DrillScoreStore.kt | needs logic | The mascot has the size of all empty pages, so the lines stand up to 8 dp lower. | yes |
| X8e | X8e-train-lead | feature/drills/DrillsScreen.kt, core/domain/drills/Drills.kt | needs logic | Data only. | yes |

**Batch 10: differences and notes**

- Everywhere: live data has ranks and places only, so a "%" of a board is a place ("#7") unless the Smogon file is in use; the source then stands under the list. Sprites and type pictures are the app's own.
- All tools: the same tools as before. "Team sheet" still asks for a team first.
- Stat tiers: the table starts under the bar on a tablet, as the pane beside it does. "Base stat total" is the seventh line of "Rank by", which also has "Lowest first" and the type filter.
- Stat tiers, Modifiers: they count for every Pokémon. "Field" takes Tailwind and one weather or terrain together. "More" keeps Trick Room and, for My team, My and Their Tailwind.
- Stat tiers, Tailwind: turned on for all it counts for both sides in My team, and it stays on for all afterwards only when both sides have it. A new pin starts with none of the last one's own modifiers; Clear in Modifiers leaves the pin's own alone.
- Stat tiers, Adjust: the closed line "Only Garchomp" keeps the Choice Scarf, paralysis and stage of that Pokémon alone, and "Outspeeds X% of top 50" with its source.
- Stat tiers, My team: opens with the team edited last, because the app does not store which one was opened last. Hold "My team" to choose another.
- Type chart: a line of a result is one target, because its tags are small: it lists its types, and each opens its moves (a single type opens at once). In Attacking ×½ is called "Resisted", so "Weak" always means ×2 or more. The types of a result keep their pictures also when that takes one more line, as on the board.
- Find by matchup: "Stomping Tantrum OHKOs it" comes from the calc: the ranked Pokémon with their most used real set against the foe's, a sure KO in one hit by the one that wins the duel. It is worked out after the list shows. A Pokémon that resists the foe's most used attack of its own types is an answer too, when it is not weak to the foe's other type. "Hits with" (take away a type the picked Pokémon hits with), where its types come from, and the source stand at the end of the list. Opened from a team, its weak types are chips under the sentence.
- Weakness page: a tap on a threat opens what the move does to the team, a tap on a fix opens why. "Also weak to" and "All Pokémon that resist" stand at the end. Undo takes back only what the fix changed.
- Weakness page, fixes: the board shows swaps that lower the score; the app offers nothing that does not raise it, sorted by gain. The Mega and its stone, the only Trick Room, Tailwind or weather setter, and the moves a set is built on always stay; a new move fits the set's attacking stat and OHKOs or 2HKOs a threat the set did not beat as fast. The reasons are the calc's. With nothing left one line says so.
- Tap areas: everything on these pages is 48 x 48 or more (ToolsTouchTest, at 360 and 320dp). So the marks at the end of a quiz, the types of a result and "Used by" in the rules are one target each that opens a list, and some rows are a little higher than on the boards.
- Regulation: the days left and the bar show only when the data has an end date; no regulation in the data has a future one yet, so no board shows them. The words behind "?" are new, because the board has the sign but no text. The sources stand before the legal list, not under all of it. Only the current regulation shows usage.
- Rules guide: the arrow that opens the whole text stands at the title. A link to a regulations page is called "Regulation rules".
- Train: the daily quiz has two type questions, three OHKO and five Speed questions. It has one try, which begins with the first answer: every answer is saved at once, leaving asks first, and a quiz closed half way goes on with "Continue" where it was. The streak of the old one-question quiz goes on. A daily drill also has one try now.
- Train, OHKO: the drills know three answers, so "Sometimes" stands under Yes and No. The sentence says the damage and the chance; the drill hits one target, so the board's line about two targets is not true for it.
- Train, Speed: what is up on the field (Tailwind, Trick Room, a Scarf, paralysis) is one line under the question.
- Train, Lead: after "Check" the best pair, why, and the names of both teams stand in its place. "Practice as" (one of the player's own teams) is under the drills while Practice is chosen.
- Train: the source of the questions stands on the start page and under the score.

## 11. Tracker, match log, seasons (45)

27 change · 15 needs logic · 2 restyle · 1 new

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| K1 | K1-tracker-set-up | feature/tracker/TrackerSetup.kt | change | Built. The Doubles/Singles switch and Clear stay; the board does not show them. The plus of an empty place has no dark edge (shared EmptySlot). | yes |
| K1a | K1a-tracker-in-progress | feature/tracker/TrackerSetup.kt | change | Built. End opens the end sheet; in team preview, before anything is logged, it leaves the battle. | yes |
| K2 | K2-tracker-team-preview | feature/tracker/TrackerSetup.kt | change | Built. Start names what is still missing. The reasons of the plan open with a tap on "Suggested". | yes |
| K2a | K2a-tracker-guess | feature/tracker/TrackerMon.kt | change | Built. Extra: the Speed range and "All guesses" at the end. | yes |
| K3 | K3-tracker-battle | feature/tracker/TrackerBattle.kt | change | Built. Turns of the field: see K4i. | yes |
| K3 | K3-tracker-battle-font-1.3 | feature/tracker/TrackerBattle.kt | change | Built. | yes |
| K3 | K3-tracker-battle-tablet | feature/tracker/TrackerBattle.kt | needs logic | Built. Extra: "Change" at the log, the data line under the live calcs, "How turn ideas work". | yes |
| K3a | K3a-tracker-live-calcs | feature/tracker/TrackerBattle.kt | change | Built. The warnings and the data line stay under the rows. | yes |
| K3b | K3b-tracker-turn-ideas | feature/tracker/TrackerBattle.kt | change | Built. In Doubles an idea is for both of yours, so a row has two sprites and two moves. A tap opens the other reasons and the risk. | yes |
| K3c | K3c-tracker-earlier-games | feature/tracker/TrackerBattle.kt | change | Built. A row can also name an ability and a Speed that was seen. Only the games before this one count, not a pasted team. | yes |
| K4a | K4a-log-move-who | feature/tracker/TrackerLog.kt | change | Built. | yes |
| K4b | K4b-log-move-which | feature/tracker/TrackerLog.kt | change | Built. | yes |
| K4c | K4c-log-move-target | feature/tracker/TrackerLog.kt | change | Built. | yes |
| K4d | K4d-log-move-hp | feature/tracker/TrackerLog.kt | needs logic | Built. Your own Pokémon shows its real HP ("0 / 185"), a foe a percent. A number you did not touch follows Crit. | yes |
| K4e | K4e-log-item | feature/tracker/TrackerLog.kt | change | Built. | yes |
| K4f | K4f-log-ability | feature/tracker/TrackerLog.kt | change | Built. Only the foes are in the strip: your own abilities are known. | yes |
| K4g | K4g-log-switch | feature/tracker/TrackerLog.kt | change | Built. | yes |
| K4h | K4h-log-fainted | feature/tracker/TrackerLog.kt | change | Built. | yes |
| K4i | K4i-log-field | feature/tracker/TrackerLog.kt | needs logic | Built. Turns can be set by hand. Your own rocks and Light Clay are counted; see the notes for when the app cannot tell who set the weather. | yes |
| K4j | K4j-log-more | feature/tracker/TrackerLog.kt | needs logic | Built. Extra: "End without saving". The shared sheet draws its icons in its own way. | yes |
| K4k | K4k-log-pokemon | feature/tracker/TrackerMon.kt | needs logic | Built. The live numbers count Speed and your own Attack stages; the other stages are noted only, and the card says so. The card is as high as drawn and scrolls. | yes |
| K4l | K4l-log-matchup | feature/tracker/TrackerBattle.kt, core/domain/pro/live/PairNumbers.kt | needs logic | Built. Extra: a line that says what the numbers stand for. A move that has no room beside its numbers gets its own line. | yes |
| K4m | K4m-log-paste-team | feature/tracker/TrackerPaste.kt | needs logic | Built. | yes |
| K5 | K5-end-game | feature/tracker/TrackerEnd.kt | needs logic | Built. | yes |
| K5a | K5a-end-game-saved | feature/tracker/TrackerEnd.kt | change | Built. | yes |
| K5b | K5b-end-set-saved | feature/tracker/TrackerEnd.kt | needs logic | Built. | yes |
| K5c | K5c-end-log-full | feature/tracker/TrackerEnd.kt | change | Built. Extra: "Replace the oldest match", when the oldest one may go. Limit 3,000 as in the app. | yes |
| R1 | R1-match-log | feature/ranked/MatchLogScreen.kt | needs logic | Built. | yes |
| R1 | R1-match-log-font-1.3 | feature/ranked/MatchLogScreen.kt | change | Built. | yes |
| R1 | R1-match-log-tablet | feature/ranked/MatchLogScreen.kt | change | Built. | yes |
| R1a | R1a-match-log-empty | feature/ranked/MatchLogScreen.kt | change | Built. The mascot is a little smaller than on the board (shared picture). | yes |
| R1b | R1b-match-log-filtered | feature/ranked/MatchLogScreen.kt | change | Built. The page bar stays while the list scrolls. | yes |
| R2 | R2-fix-what-beat-you | feature/ranked/AfterLossSheet.kt, core/domain/brain/AfterLoss.kt | needs logic | Built. The line under the foe says how many of yours it beats; the app does not know which hits did it. Open team opens the team page. Extra: the record of the version, and a note when the team has changed since. After Apply the match keeps the key of the new version and shows its record. | yes |
| R2a | R2a-fix-what-beat-you-working | feature/ranked/AfterLossSheet.kt | needs logic | Built. | yes |
| R2b | R2b-fix-what-beat-you-none | feature/ranked/AfterLossSheet.kt | needs logic | Built. | yes |
| R3 | R3-match-edit | feature/ranked/MatchEditScreen.kt | change | Built. The time follows the phone (12 or 24 hours). | yes |
| R3a | R3a-match-discard | feature/ranked/MatchEditScreen.kt | restyle | Built. The dim behind a dialog is the shared one of PixelDialog. | yes |
| R3b | R3b-match-deleted | feature/ranked/MatchLogScreen.kt, ui/PokiHelpAppUi.kt | change | Built. Swipe, long press or the bin deletes. | yes |
| R4 | R4-match-stats | feature/ranked/MatchStatsScreen.kt, feature/ranked/MatchStats.kt | needs logic | Built. Format is Doubles, Singles or All: a match does not store its regulation. Extra: "Show the N versions". | yes |
| R5 | R5-season-goals | feature/ranked/SeasonsScreen.kt, feature/ranked/Seasons.kt | needs logic | Built. "Add goal" goes once every kind has a goal (R5a hides used kinds). Extra rows: New season, Match log. Another season also says when it ended and how many goals were done. | yes |
| R5a | R5a-goal-type | feature/ranked/SeasonsScreen.kt | change | Built. | yes |
| R5b | R5b-goal-number | feature/ranked/SeasonsScreen.kt | change | Built. | yes |
| R5c | R5c-season-edit | feature/ranked/SeasonsScreen.kt | change | Built. | yes |
| R5d | R5d-season-none | feature/ranked/SeasonsScreen.kt | restyle | Built. Mascot as in R1a. | yes |
| R5e | R5e-season-all-done | feature/ranked/SeasonsScreen.kt, feature/ranked/Seasons.kt | new | Built. Shown once; mascot as in R1a. Under the goals the edit row, the reminder, the other seasons, New season and Match log stay. | yes |

### Batch 11: differences and notes

- Team records (answer 2): a match stores a second key made of Pokémon, moves, items and abilities. A nature or Stat Point change keeps the record. The order of Pokémon and moves does not matter. Old matches have no such key: after an update the app looks it up once in the saved versions of the team and writes it into the match, so the record stays when that version is gone. No other field changes. Tested with 0.51.0 data. A match whose version is gone already keeps counting under "Before".
- Rank goal (answer 3): a number that ticks itself off with the ranks you log. An old goal with a word ("Master") stays, is ticked by hand and can be given a number.
- Turns with an item: a move of yours counts its rock or Light Clay. Weather or terrain ticked by hand counts it when one of yours with that ability came in this turn and no foe out could have set it; a screen ticked by hand when everyone of yours out who knows the move holds Light Clay. In every other case, and always for a foe, the short time counts and can be changed by hand.
- A spread move keeps for each target whether you set its HP or the app calculated it. Only what you set teaches the app something about their set.
- The match log beside a second pane asks before an unsaved match closes. The team filter leaves an open match alone.
- Limits stay: 3,000 matches; a win rate goal counts from 20 matches; weather and terrain 5 turns, Tailwind 4, screens 5.
- Defense, Sp. Atk and Sp. Def stages are logged and shown; the live numbers do not count them (no change to the calculations).
- The tracker has no mascot on the boards, so its lines and moments are no longer used by the app. The shared mascot code and its tests stay.
- Every row that reacts to a tap is a real 48dp, line included. The boards draw less: K3 live calc rows and part heads 40dp, K4l move rows 36dp (a tap shows hit and KO chance), R4 rows 40 and 44dp. So these pages are longer than drawn. On a window lower than 776dp the battle page takes the height back from its gaps (top line, tiles, log bar), so tiles, live calcs, both part heads and the log bar fit 360 by 740 without a scroll. The accessibility test has no exception for low rows.
- The bottom bar under the R pages and its absence in the tracker are the shell's (batch 1).
- The board tests are `boards/TrackerBoardsTest.kt` and `boards/RankedBoardsTest.kt`; their sample is a real battle, so numbers and orders differ from the boards.

## 12. Settings, data, shared states (44)

28 change · 3 new · 6 needs logic · 7 restyle

| ID | Board | App file | State | What changes or is missing | Done |
|---|---|---|---|---|---|
| S1 | S1-settings | feature/settings/SettingsScreen.kt, feature/settings/SettingsRows.kt, feature/settings/SettingsPage.kt | change | The "?" with the help stays in the top bar. The section icons are the app's own art. | yes |
| S1 | S1-settings-font-1.3 | feature/settings/SettingsScreen.kt, feature/settings/SettingsRows.kt | change | Same as S1; the space under a section label is a few dp larger. | yes |
| S1 | S1-settings-tablet | feature/settings/SettingsScreen.kt, feature/settings/SettingsRows.kt, ui/Panes.kt | new | Same as S1. | yes |
| S1a | S1a-settings-pictures-running | feature/settings/PictureProgress.kt, core/data/sprites/PictureNotice.kt | needs logic | Same. A quiet notification shows the progress while the app is in the background. | yes |
| S1b | S1b-settings-update-found | feature/settings/SettingsScreen.kt, feature/settings/DataCheck.kt | needs logic | Same. After Load the row says "Up to date". Only the button in Settings asks first; the check every 6 hours still loads by itself. | yes |
| S1c | S1c-settings-check-states | feature/settings/SettingsScreen.kt | restyle | Same. | yes |
| S1d | S1d-settings-alerts-off | feature/settings/SettingsScreen.kt | change | Same. The switches keep the choice while Android blocks. | yes |
| S2 | S2-dont-suggest-list | feature/settings/DontSuggest.kt | change | Moves and items keep their own groups in the list. | yes |
| S2a | S2a-dont-suggest-empty | feature/settings/DontSuggest.kt | change | Same; the mascot is 64 dp. | yes |
| S2b | S2b-dont-suggest-too-many | feature/settings/DontSuggest.kt, feature/teams/brainui/FewPicksNote.kt | change | Same. The note on the team builders opens this list. | yes |
| S2c | S2c-dont-suggest-removed | feature/settings/DontSuggest.kt | change | Same. | yes |
| S2d | S2d-dont-suggest-clear | feature/settings/DontSuggest.kt | restyle | Same. | yes |
| S3 | S3-data-status | feature/datastatus/DataStatusScreen.kt, feature/datastatus/DataStatusLogic.kt | change | No "Tournament results" row under Live data: the app has no such live source. Tournament teams are under the app data files. | yes |
| S3a | S3a-data-status-open | feature/datastatus/DataStatusScreen.kt, feature/datastatus/DataStatusLogic.kt | needs logic | Same. | yes |
| S3b | S3b-data-status-fetched | feature/datastatus/DataStatusScreen.kt, feature/datastatus/DataStatusLogic.kt | change | The open row also shows its facts. | yes |
| S4 | S4-backup | feature/backup/BackupHost.kt, feature/backup/BackupFlow.kt | change | One caption more under the rows: what the file has, and that Restore removes nothing. With a damaged file on the phone there is a third row, "Save the damaged file". | yes |
| S4a | S4a-backup-restored | feature/backup/BackupHost.kt, feature/backup/RestoreRows.kt, feature/teams/BackupExtras.kt | needs logic | A file from an older version has no date and says "Backup restored". | yes |
| S4b | S4b-backup-wrong-file | feature/backup/BackupHost.kt | change | Same. | yes |
| S4c | S4c-data-damaged | feature/backup/BackupHost.kt, feature/backup/Damage.kt | needs logic | Same; behind it is the loading picture of Home. Under the two buttons there is the link "Save the damaged file", and the "Start fresh" question says where to save it later. | yes |
| S5 | S5-send-feedback | feature/settings/FeedbackSheet.kt, feature/settings/ReportProblem.kt | needs logic | Opens a GitHub issue, not a mail (owner answer 6). A caption says that it opens a public issue and that Problem adds the Android version and phone model. The crash log switch shows only when there is a log. | yes |
| S6 | S6-last-crash | feature/settings/LastCrash.kt, core/crash/CrashNotice.kt | change | No "?": a caption under the log says that it stays on the phone and that "Report bug" opens a public GitHub issue. | yes |
| S7 | S7-terms | feature/settings/LegalScreen.kt, assets/legal/terms.md | restyle | The app's real text, which is longer and has bullets. | yes |
| S7a | S7a-privacy | feature/settings/LegalScreen.kt, assets/legal/privacy.md | restyle | The app's real text, which is longer and has bullets. | yes |
| S8 | S8-credits | feature/settings/CreditsScreen.kt, feature/settings/Notices.kt, assets/licenses/notices.json | change | Lists the real notices, the own pixel font among them, with the full licence texts. | yes |
| Z1a | Z1a-loading-list | core/designsystem/components/SkeletonShapes.kt, core/designsystem/components/SkeletonBlock.kt | change | Same; the board shows a paler moment of the pulse. | yes |
| Z1b | Z1b-loading-card | core/designsystem/components/SkeletonShapes.kt | change | Same; the board shows a paler moment of the pulse. On the Teams tab: three cards. The frame waits as long as its blocks. | yes |
| Z1c | Z1c-loading-pop-up | core/designsystem/components/PixelBottomSheet.kt, core/designsystem/components/PickerDialog.kt | change | Same. In the Proven cores pop-up. | yes |
| Z2 | Z2-offline | core/designsystem/Online.kt, feature/meta/MetaScreen.kt | change | Same. On every page with live data, see "After all batches". | yes |
| Z3 | Z3-could-not-read | core/designsystem/components/EmptyState.kt | change | Same; the mascot is 64 dp. On a tab it stands under the tabs, not in the middle of the page. | yes |
| Z4 | Z4-not-found | core/designsystem/components/EmptyState.kt | change | Same; the mascot is 64 dp. | yes |
| Z5a | Z5a-message | core/designsystem/components/PixelSnackbar.kt | change | Same. | yes |
| Z5b | Z5b-message-action | core/designsystem/components/PixelSnackbar.kt | change | Same. | yes |
| Z5c | Z5c-message-keyboard | core/designsystem/components/PixelSnackbar.kt, ui/PokiHelpAppUi.kt | change | The keyboard is the phone's own. | yes |
| Z6 | Z6-help-sheet | core/designsystem/components/HelpButton.kt | change | Same; the sheet is a few dp taller. | yes |
| Z7a | Z7a-dialog-confirm | core/designsystem/components/PixelDialog.kt, core/designsystem/components/ActionSheet.kt | change | Same; other page behind it. | yes |
| Z7b | Z7b-dialog-delete | core/designsystem/components/PixelDialog.kt, core/designsystem/components/ActionSheet.kt | change | Same; other page behind it. | yes |
| Z8 | Z8-long-press-menu | feature/dex/PokemonPeek.kt, core/designsystem/components/ActionSheet.kt | new | The icons are the app's own. On the rows of Meta Usage. | yes |
| Z9 | Z9-pull-to-refresh | core/designsystem/components/PullToRefresh.kt, feature/meta/MetaScreen.kt, feature/meta/MetaViewModel.kt | new | Same. On all four tabs of Meta, within the once-a-day limit. | yes |
| Z10a | Z10a-field-error | feature/teams/TeamDataUi.kt | change | Same. | yes |
| Z10b | Z10b-field-number | core/designsystem/components/SpSlider.kt, core/designsystem/components/PixelNumber.kt | change | The keyboard is the phone's own. | yes |
| Z11 | Z11-disabled-reason | core/designsystem/components/PixelButton.kt | restyle | Same. | yes |
| Z12 | Z12-landscape-phone | ui/PokiHelpAppUi.kt, ui/Panes.kt | change | Live rows have no percent. On all five tabs. | yes |
| Z13 | Z13-nothing-selected-tablet | ui/Panes.kt, ui/PokiHelpAppUi.kt | restyle | Same; the mascot is 64 dp. | yes |
| Z14 | Z14-type-tip | core/designsystem/components/TypeNameTip.kt, core/designsystem/art/TypeIcons.kt | restyle | Same. | yes |

### Batch 12: differences and notes

Compared: 44 of 44.

General
- The mascot is always drawn at a whole pixel scale: 64 dp where a board has 74 dp. In dark mode it has a grey outline.
- The Z boards are shared parts. Their pictures are drawn from those parts with sample rows, not from the finished pages.
- The gap between the back arrow and the title is 4 dp wider than on the boards. It is the shared top bar.

Kept, on no board
- The help behind the "?" on Settings (five short lines) and Data status. What a report opens and sends stands on S5 and S6, and what a backup holds on S4.
- Blocked moves and items in the "Don't suggest" list.
- Alerts that Android blocks keep the user's choice and start again when Android allows them.
- Credits: "Open the site", the disclaimer and the link for questions and removal requests at the end.
- "Report bug" in the crash notice opens the Last crash page first. "Copy" is there.

Gone
- The boxes around the settings groups, the "Don't suggest" and "Last crash" pop-ups, the credits inside Settings, the megabytes in the picture progress line.

Backup
- The file keeps version 1 and has one new field, `savedAt`. Older files restore as before and older apps can read new files.
- Teams and Settings use the same backup and restore.
- Damaged data (S4c) is asked about once per app start, before the first-run questions. Back or a tap outside asks again at the next start.
- "Start fresh" empties the damaged parts and keeps a copy of each damaged file. The "Start fresh" buttons on Teams, My Pokémon, Seasons, Matches, Settings and Don't suggest ask with the same dialog.
- "Restore a backup" empties only the damaged parts that the file has. The other parts stay as they are and the question comes back. A restore from Teams or Settings does the same.
- A part that could not be emptied is named in the message.
- "Save the damaged file" writes one zip with all damaged files to a place the user picks. Nothing is sent: the files hold personal data.
- A damaged file of team versions or drill scores starts over by itself, as before, but now keeps a copy first.
- After a damaged settings file is emptied, the first-run questions come once more; after a restore they do not.

For other batches
- `NumberBox` and `PixelTextField` are shared parts, ready for the pages of the other batches. For the shared states see "After all batches".

Not checked
- Nothing was run on a device or emulator: the file picker, a real download notification, real Android alert settings, TalkBack.

## After all batches: put the shared states on their pages

Done. Drawn on the real pages by `StatePageBoardsTest` in light and dark, also at 320 dp with font 1.3, and Z4, Z8 and Z12 in landscape.

- Could not be read (Z3): Meta Usage, Movers and Watchlist, Meta Teams, and the Usage tab of a Pokémon. "Try again" shows dots while it runs. With no network Meta keeps its own words from M1d2, and a Pokémon says "No connection". Home and Vs meta keep the one-row form (H1d). Pages with damaged user data keep "Start fresh" and their own words; "Your teams are safe" is not on them.
- Not found (Z4): Pokémon, Compare, ability, item, move, team editor, team sheet, history, compare versions, tournament, regulation, match, owned build and the weakness page. The title is then Wardeko. Meta check keeps its "Team not found" message, because the page still works with another team.
- Pull to refresh (Z9): all four Meta tabs. A pull asks for the monthly files, and for the live ranks only when their limits allow it: once a day, and after a failed try the wait. It never forces them. A message says how it ended.
- Long-press menu (Z8): the rows of Meta Usage. Other Pokémon rows keep the peek card, which shows more. T1c, T1d, TH2 and M4c are drawn as sheets from the bottom and stay so. The menu ends at the row's right edge, also beside a second pane. A long press on a type icon in a row shows only the type's name; before, it opened the peek card too.
- One-line top bar (Z12): all five tabs when the window is wide and lower than 480 dp. On Meta and the Dex the tabs stand in it. On Usage the search and the "?" are in it too and the source shares the row with List and Tiers. Pushed pages keep their own bar.
- Offline line (Z2): under the top bar of Calc, stat tiers, counters, ability, item, move, regulation, weakness, match finder, battle planner, Meta check, tournament, optimizer, mass calc, rules, Board, Best 6, Step by step, drills, team sheet and My Pokémon. Under their tabs: Dex, Meta, the team page, and Usage and Matchups of a Pokémon. Tournament, Meta check and Meta Teams show the day of the tournament file. It shows only when there is no network and saved data with a day.
- No offline line: the battle tracker, where every line of the page counts and guesses name their source; Compare, which shows no live data; settings, type chart and the user's own lists.
- Open row on Meta (tablet): a filled row, as on the board.
- Meta's search: the one in the row under the tabs stays, the one in the top bar is gone. The "?" also stands in that row only. Movers, Teams and Watchlist have no search button now; the general search is on Home, Calc and Teams.
- Loading: three team cards on the Teams tab, and the Proven cores pop-up. Other pop-ups have their content at once or show progress, and the rest are sheets.

Not checked
- Nothing was run on a device or emulator: the feel of the pull, a real loss of network, TalkBack.
- The reference pictures `slot_editor` still show the slot editor from before its batch. They were not recorded again here.
