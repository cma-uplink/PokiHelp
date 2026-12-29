# Wardeko new design: where the app differs from the boards

All 458 boards are built. This is every difference worth knowing, by part of the app. The full notes per board are in `design-0.51-progress.md`.

## Everywhere

- **Percentages:** live data has ranks and places only, so a "%" on a board is a rank in the app. Percentages show only on Smogon data, with its name beside them. How often one Pokémon's own sets use an item or move is known in both sources.
- **Tap areas:** everything you can tap is at least 48 dp high. Where a board draws 24 to 44 dp rows, the page is a little longer.
- **Mascot:** drawn in whole pixels, so on some screens it is slightly smaller than on the board. In dark mode it has a grey outline.
- **Font and icons:** the app's own pixel font, and the app's own icon wherever it already had one with the same meaning.
- **Titles** of sub pages start 4 to 8 dp further right.
- **Numbers, reasons and names** come from the app's own calculations, so they differ from the sample texts and are often longer.
- **Suggestions:** nothing is offered that lowers the team score, also where a board shows such an example. The only exception is "Other options" in Improve team: the loss is shown and the option starts unticked.

## Home, search, updates

- The mascot stays in the first team card on Home.
- Kept, on no board: "Back to" the last Pokémon, recent Pokémon and filters in Search, the exact reason when an update fails.
- Gone: the walking mascot in the update pop-up, the time left of a download, the names in the widget (still read aloud).

## Dex and Pokémon page

- Compare: "who is faster" and the abilities stand in a closed section at the end.
- "Popular" items are the 30 most held.
- Counters: "Show all" opens up to ten. Pokémon on your Don't suggest list stay out.
- My Pokémon: a build is saved only when you press Save. Leaving with changes asks first.
- Holding a type icon in a row shows the type's name only, no longer the Pokémon card.

## Calc

- Share, Meta set and Copy as Showdown are in the menu of the copy button.
- The preset chips of the closed Field row are gone; one line says what is on.
- The rules for win, even and loss stay the app's own, not the ones written on the board.
- KO odds: the big number leaves out critical hits and misses. The lines under it count them.

## Teams and team page

- Backup and Restore are in the menu of the Teams bar. Score details open with a tap on the grade.
- "Find fixes" on a type opens the weakness page.
- While a fix is searched, no "12 of 40" shows: the search does not know the total.
- Gone: the mascot on the Summary, and "Fairy cover" and the Terrain row in What your team brings.
- History: the first entry says "Team made", but its time is when the team was first opened.

## Slot editor

- Conditions have no Tailwind and no Burned: there they would change nothing for both sides alike.
- "Pick up to 3" goals, because the calculation reads three.
- A locked move must be unlocked before you replace it.
- A new nature or new Stat Points no longer start a new team record.
- Filters is hidden while you type a search.

## Best 6, Step by step, Improve, Optimize

- Best 6 keeps searching when you leave the page; a message says when it is ready.
- "Same as Strongest" can stand under Safest or Different, also when the time ran out before another team was found.
- The team being tried at that moment is not shown.
- "Auto the rest" is dimmed until a Pokémon is chosen.
- "Only my Pokémon" with none marked builds from all Pokémon and says so.
- Check gaps shows the points gained, not the grades before and after.

## Battle prep and sharing

- Paste shows a preview first; it no longer saves at once.
- "Open in Calc" from the Board leaves out the target's stat stages and says so when it matters.
- The Board's Clear resets everything, Intimidate too.
- Team sheet: a third page when the cheat sheet needs it; "Image" saves page 1 only.
- Pictures to share: item icons, type chips and nature arrows are gone, as drawn. Long tier lists end in "+N more".
- The QR code is denser than drawn.

## Meta

- The search button is on Usage only. The general search is on Home, Calc and Teams.
- Pull to refresh asks for live ranks at most once a day.
- The long-press menu is on Usage rows; other Pokémon rows keep the card, which shows more.
- Movers compares 7 days for live ranks and last month for Smogon.

## Tools and Train

- Stat tiers, My team opens with the team edited last.
- Type chart: one line of a result is one target that lists its types.
- Regulation: days left show only when the data has an end date, and none has a future one now.
- Daily quiz: ten questions, one try, which starts with the first answer.

## Tracker, match log, seasons

- The mascot is no longer in the tracker, as drawn.
- Defense, Sp. Atk and Sp. Def stages are logged, but the live numbers do not count them.
- Screen and weather turns follow Light Clay and rocks only where the app can know them. You can change them by hand.
- Limits stay: 3,000 matches, and win rate goals count from 20 matches.

## Settings and data

- Feedback and crash reports go to GitHub, not to a mail address.
- "Save the damaged file" writes one zip where you choose. Nothing is sent.
- The boxes around the groups in Settings are gone, as drawn.

## Loading, offline and error pages

- The offline line is on every page with live data, except the battle tracker (no room).
- On a Meta tab the error page stands under the tabs, not in the middle.
- On tablets the list is 420 dp wide and the top bar goes over both parts.

## Changed after trying the whole app

- Steel Roller now fails without a terrain, as in the game. This was wrong before the new design too.
- No other item is suggested to a Mega that holds its own stone.
- Best 6 members show different reasons where they have them.
- "Strongest: Intimidate" no longer shows on a team without Intimidate.
- Step 4 of Step by step says "All six are chosen" instead of being empty.
- The match log says "They led" when only their leads are known.
- The status bar icons can be read on "Edit its set".
- Turning the phone keeps the right tab marked.
