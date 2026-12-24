# Wave 2+ audit: making the app match the 0.21.0 slot-editor look

Read-only audit of `C:\Claude Projects\rd-int` (branch `redesign`, HEAD 9df8c27c). The target look is the slot editor
(`feature/teams/page/PokemonSheet.kt`, `SheetHeader.kt`, `SlotLook.kt`; screenshots e1/e2/e4). I skipped
`feature/prep/MassCalcScreen.kt` (wave 1) and the `MostUsedChips` one-row work (wave 1).

**Screenshot notes**
- `w2-calc.png` and `w2-teams.png` both show **Meta › Teams**, not Calc or the Teams list. For Calc I used the older
  `c1.png`, `o1.png` and `v5.png` (the same release look). For the Teams list I used `tm1.png`.
- `w2-dex.png` shows the **Home body under a selected Dex tab**. This is probably a mid-swipe capture, but please check it
  on device (Home › tap Dex). For the Dex I used `dx2.png`.
- `w2-mon2.png` and `w2-mon3.png` are the same frame. No Usage, Matchups or Moves tab was captured, so those items come
  from the code.

Every change below must respect these rules: one-line text shrinks to a floor, then ends in an ellipsis; one font face per
row; 48 dp targets; fits at 360 dp × 1.3; one gold action per screen state; the live credit "Battle data provided by
Pokémon Champions Battle Data" plus source and date stays visible wherever live data shows; no new features; no new
libraries.

---

## F. Shared pieces first (wave 2 day 1, half a day)

These make the later screen changes mechanical, so that each screen does not get its own copy.

| # | What | Where | Change |
|---|------|-------|--------|
| F1 | The target's section label is private to the sheet. Other screens use three different header styles: `SectionHeader` (wraps, never cuts), `EyebrowCard`'s `Box32` title, and `cardTitle` headings in cards. | `feature/teams/page/PokemonSheet.kt:399` `SheetLabel` | Move it to `core/designsystem/components/` as `SectionLabel(text, trailing)`: one line, eyebrow caps, heading semantics, optional trailing. The sheet then uses the shared one. Every "section instead of card" change below uses it, with `PixelDivider()` between sections, as at `PokemonSheet.kt:247/254`. |
| F2 | Wave 1 adds a "?" on a section title that opens a sheet (Vs the meta). `HelpButton` (`core/designsystem/components/HelpButton.kt:109`) is marked "Gallery only … never on a card (F6)". | `HelpButton.kt:109-117` | Change the F6 note: a section's `trailing` may now hold a "?" (HelpGlyph, no tile, 48 dp) that opens `HelpSheet`. Make `HelpButton` public with `boxed = false`. Reuse wave 1's composable if it is already general. |
| F3 | One help glyph. Today a filled blue info circle opens or expands help in some places, and a "?" does it in others. | `feature/dex/DetailTabs.kt:107`, `feature/meta/MetaSourceHeader.kt:71` and `:109`, `feature/teams/page/PokemonPicker.kt:209` | Where the button explains something, use the F2 "?" (same spoken label). The info glyph stays only for notes such as `NoteRow`, not for buttons. |
| F4 | Wave 1's one-row chips layout (`chipsThatFit`, plus an arrow showing "+N") lives inside `MostUsedChips`. | `feature/teams/page/PokemonSheet.kt:379` (after wave 1) | Lift the layout into `core/designsystem/components/OneRowChips.kt` with an `onMore` hook, for C3 and H4. Keep `chipsThatFit` pure and keep its tests. |

---

## Ranked items (by visible impact)

Impact: H = seen on every visit, M = seen often, L = small or rare.

### 1. Pokémon page › Stats tab: the Stat Points block is a boxed card, its help is a toggle that opens inline, and its labels repeat (H)
- **Owner's terms:** boxed; always-open help; duplicate labels; a control that does nothing. "Atk 102 → 102" at the top
  repeats the bar above it, and says nothing at 0 SP. "66 of 66 SP left" sits in its own row next to a big boxed info
  tile. Tapping that tile drops a paragraph into the card.
- **Where:** `feature/dex/DetailTabs.kt:87-111` (`StatsTab`: `PixelCard` at 87, header row 89-92, caption and info row
  105-108, inline `spInfo` at 109).
- **Change:** take the `PixelCard` away and match the editor's Stat Points section:
  - A `PixelDivider()` goes above, then `SectionLabel("Stat Points") { Text("${total} of ${max} SP", numberDense) }`, as in
    `PokemonSheet.kt:315`. Show the SP spent, matching the editor; `spCaption` and the "left" wording go.
  - Drop `spHeader(selected)`. The stat block above already shows the Stat Points part and the new Lv 50 value
    (`statRows` is shared).
  - Next, the `SegmentedControl` and the `SpSlider`, unchanged.
  - Replace the nature `PixelButton` with the editor's `NatureField(nature, onClick, bare = true)`
    (`feature/teams/TeamSheets.kt:325`). It opens the same Nature sheet.
  - Put the F2 "?" in the label's trailing. It opens a sheet titled "Stat Points" with `spInfo(...)`. Remove the
    `info` state and the inline `Text`.

### 2. Pokémon page › Stats tab: Abilities is a card, and the Mega note is a loud cyan box that is always open (H)
- **Owner's terms:** boxed; always-open help. The cyan `InfoCallout` ("Mega Venusaur has Thick Fat. Switch to Mega above
  to see it.") is the loudest thing on the page.
- **Where:** `feature/dex/DetailMoves.kt:132-157` (`AbilitiesTab`: `EyebrowCard` at 139, `megaNotes.forEach { InfoCallout(it) }`
  at 155). `InfoCallout` is at 160.
- **Change:**
  - Use `PixelDivider()` and `SectionLabel("Ability")` (singular, the editor's wording), then today's rows with
    dividers between them. Keep each row's 48 dp tap that opens the ability.
  - Replace each Mega note with the editor's line: `megaAbilityLabel(ability)` ("After Mega Evolving: Thick Fat",
    `SlotLook.kt:21`). Draw it like `PokemonSheet.kt:226-231`: one line that shrinks to caption size, then "…", with the
    name in SemiBold. It goes under the label and above the base abilities. That needs the Mega's `Ability` rather than
    a sentence, so change `megaNotes()` (`feature/dex/DetailLogic.kt:208`) to return the Mega form's name and ability.
    Data only; nothing new is shown.
  - `InfoCallout` stays only for `MoveSheetContent.kt:102`.

### 3. Team page › Summary: the live credit shows twice, in the middle of the page (H)
- **Owner's terms:** busy; duplicate labels. The grade card ends with "Graded against Battle data provided by Pokémon
  Champions Battle Data · Doubles · updated 24 Dec 2026." Directly under the checks card come "Against Top 20" and the
  same credit again as a link.
- **Where:** `feature/teams/brainui/EditorBrainOverview.kt:115-118` (`TeamsRow` in `GradeCard`) and `:124-148`.
  `feature/teams/page/SummaryTab.kt:94-99` ("Against …" plus `FoesSource(foes)`).
- **Change:**
  - In `GradeCard`, draw the divider and `TeamsRow` only when `teamsRowOpens(...)` is true (graded against tournament
    teams, so the row opens a list) or the data is sample.
  - In `SummaryTab`, remove the "Against ${foesShort}" text. Move `FoesSource(foes)` to the very end of the tab, after
    `ScoreDetailsCard`, as the one footer line, as at `PokemonSheet.kt:327`.
  - The credit stays on the tab, and stays visible whenever the tab shows live data.

### 4. Team page › Summary: cards inside the page, and card-style headings instead of eyebrows (H)
- **Owner's terms:** boxed; cards in cards. Three plain cards hold "What your team brings", "Left to do" and the single
  Mega line. Each has its own `cardTitle` heading, and the Mega line is one line wrapped in a whole card.
- **Where:** `feature/teams/page/SummaryTab.kt:135-147` (`JobsCard`: `PixelCard` at 138, heading at 139), `:102`
  (`PixelCard { ReasonLine(... Tone.INFO) }`), and `:198-232` (`TodoCard`: `PixelCard` at 199, heading at 201).
- **Change:** make these page sections:
  - `PixelDivider()`, then `SectionLabel("What your team brings")`, then the job rows with dividers between them
    (no card).
  - `SectionLabel("Left to do") { count or the Ready badge }`, then its rows.
  - The Mega line becomes a plain `NoteRow`/`ReasonLine` under the checks, with no card.
  - The grade card (hero) and the checks list stay as they are. `ScoreDetailsCard` stays folded.

### 5. Home: the credit sits in the middle of the page, under three different blocks (H)
- **Owner's terms:** busy. A credit block sits under the team card. Another `SourceLine` sits under the ladder card, and
  a third under the winner card.
- **Where:** `feature/home/HomeCards.kt:357` (`glance?.let { GlanceSource(it) }`, defined at `:320`) and
  `feature/home/HomeScreen.kt:223` and `:227`.
- **Change:**
  - Remove the three in-place credit lines.
  - Add one `item(key = "credit")` at the end of `home(...)`. It holds one live credit line (`BATTLE_DATA_NAME`, format,
    newest date) whenever the glance or the ladder is live, then the Limitless or Smogon line only if that data is on
    screen, each written once.
  - Keep the regulation warning: pass `dataRegulation`/`selectedRegulation` to that line (`DataSourceLine` already
    draws the warn form). This also replaces item 7's `HonestyNote`.
  - The credit stays visible on Home whenever live data shows. Home is a short page, so the footer is a short scroll.

### 6. Home: the team card has a second button that repeats a label and isn't about this team (H)
- **Owner's terms:** duplicate labels; busy. The card titled "Best 6" (the team's name) carries a crowned "Best 6" button
  next to "Open team". That button opens the Best 6 tool, which has nothing to do with this team. Teams › Best 6 and
  All tools already reach it.
- **Where:** `feature/home/HomeCards.kt:354-355` (`YourTeamCard` buttons).
- **Change:** remove the "Best 6" `PixelButton`. "Open team" stays the one gold action, full width.
  `FirstTeamCard` (`:406`) keeps its Best 6, because with no team it is a real starting point.

### 7. Home: Tools is a 2×3 grid of boxed tiles, and Meta now has a title inside a card inside a section (H)
- **Owner's terms:** busy; boxed; cards in cards; always-open help.
  - Six raised tiles in two rows. "Calc" repeats the bottom nav and the pick-up row right above it. "All tools" is a
    tile, though it is the way to everything else.
  - Under "META NOW" sits a card titled "Top of the ladder" with an always-open `HonestyNote`.
- **Where:** `feature/home/HomeCards.kt:443-451` (`HOME_TOOLS`), `:463-495` (`HomeTools`), and `:504-518` (`LadderCard`:
  `PixelCard` at 507, title at 509, `HonestyNote` at 510). The order is in `feature/home/HomeScreen.kt:213-231`.
- **Change:**
  - Tools: `LinkHeader("Tools", IconMeaning.AllTools, "Open all tools") { open Routes.PRO }`, the same pattern as
    "META NOW". Under it, one row of tiles (Stat tiers, Type chart, Counters, Tracker), laid out with F4's
    `chipsThatFit`. Tiles that don't fit go behind the header's chevron, so no arrow tile is needed. Drop the "Calc" and
    "All tools" tiles; both stay reachable (nav bar, header).
  - Meta now: drop the `LadderCard` `PixelCard` and its title. The three ladder rows sit under the eyebrow with
    `PixelDivider`s between them, as Meta's Usage rows do. Keep `moversTitle` only when the rows are movers, as a
    caption in the header's trailing. The regulation note moves into the footer warn (item 5).
- **Check:** one row of four tiles at 360 dp × 1.3 must hold whole labels, or fewer show. That is the reason for using
  `chipsThatFit`.

### 8. Meta › Teams: a gold "Open" on every event card (H, it breaks the rules)
- **Owner's terms:** busy; it breaks "one gold action per screen". Each event card ends with "Show all 7" plus a gold
  "Open", and the list shows several gold buttons at once.
- **Where:** `feature/meta/EventCard.kt:128-138` (button row: `Show all` at 135, gold `Open` at 137).
- **Change:**
  - Make the card's title block the open target: a 48 dp row, the name, the date and players line, and a trailing
    chevron, spoken "Open ${t.name}". Remove the "Open" button.
  - Replace "Show all 7 / Show top 4" with a quiet end-of-card row in the wave 1 arrow style: "+3 ▾", spoken "Show 3
    more teams" (up arrow when open). Nothing is gold on this tab.
  - The card per event stays: that is the clear separation the owner wants.

### 9. Calc: the credit sits under the hero, in the middle of the page (H)
- **Owner's terms:** busy. The credit or Smogon line sits between the result and the inputs (`c1`/`o1`: "Smogon · Reg M-C ·
  Nov 2026", or the live block).
- **Where:** `feature/calc/CalcResultCard.kt:138-139` (`HeroSource(state, …)` under the card) and
  `feature/calc/CalcScreen.kt:254-257` (Pro path `HeroSource`). The comment at `CalcScreen.kt:251` reflects the older
  Q17 rule.
- **Change:** remove both in-place calls. Draw `HeroSource(state, card)` once at the end of the Damage tab, after
  `CalcActionRow`, where `CalcFootnote` is now (see item 13). Update the Q17 comment. The pinned verdict carries no
  credit, as today.

### 10. Calc: the inputs are a stack of cards, with a box inside a box in Item swaps (H)
- **Owner's terms:** boxed; cards in cards. Side panel card, Item swaps card (its selected row is a framed box inside the
  card, `v5`), Spread hit card, Field card, and Compare card, one after another.
- **Where:**
  - `feature/calc/SidePanel.kt:74` (`SectionCard(title = null)`)
  - `feature/calc/ItemSwaps.kt:85` (`PixelSurface(... cardFill, border)`) and `:44` (`PickedRowFrame`)
  - `feature/calc/CalcExtrasUi.kt:272` (`SectionCard("Spread hit")`)
  - `feature/calc/FieldPanel.kt:51` (`SectionCard(title = null)`)
  - `feature/calc/CompareCard.kt:93`
- **Change:**
  - Keep the hero card and the Attacker/Defender switch as they are.
  - Put the side panel straight on the page, under the switch. The switch is its header.
  - Then sections, each starting with `PixelDivider()` and a `SectionLabel`: "Item swaps" (caption in the trailing or
    under it), "Spread hit", "Field" (its summary and chevron in the trailing, the whole row a 48 dp toggle, as now).
  - In Item swaps, the selected row keeps only its leading gold edge and fill. It drops the outer frame, since there is
    no longer a card around it.
  - Compare, when on, stays a card: it is a temporary pinned state.
- **Size:** this is the biggest single item, about 1 day.

### 11. Calc › Field: the preset chips wrap to three rows while the panel is closed (M)
- **Owner's terms:** wrapped chip lists. "Sun Rain Sand Snow / Tailwind Trick Room / Screens" takes three rows (`v5`).
- **Where:** `feature/calc/FieldPanel.kt:66-70` (`if (!open) FlowRow { … COLLAPSED_PRESETS … }`).
- **Change:** use F4's `OneRowChips`: as many presets as fit, then "+N ▾", which opens the panel (`open = true`). The
  open panel stays as it is: it is the "rest".

### 12. Calc: "Meta set" shows greyed out with a note explaining why, even when it can't do anything (M)
- **Owner's terms:** a control that does nothing.
- **Where:** `feature/calc/CalcExtrasUi.kt:144-148` (`PixelButton("Meta set", enabled = reason == null)`) and `:179-187`
  (`MetaSetNote` prints the reason).
- **Change:** `if (reason == null) PixelButton(...)`. `MetaSetNote` shows only the live-set `note`, never the reason. The
  Showdown copy button always works, so it stays.

### 13. Calc: "What the calc doesn't count" is folded help text on the page (M)
- **Owner's terms:** help on the screen instead of behind the "?".
- **Where:** `feature/calc/CalcScreen.kt:272` (call) and `:312-321` (`CalcFootnote`). Topics are in
  `feature/calc/CalcExtrasUi.kt:117` (`helpFor`).
- **Change:** add a second topic, `HelpTopic(FOOTNOTE_TITLE, CALC_FOOTNOTE split into lines, example)`, through
  `HelpInTopBar(…, order = 2)` while the Damage tab is shown. `mergeHelp` puts it under the top bar's "?". Remove
  `CalcFootnote`. The credit (item 9) takes its place at the bottom.

### 14. Pokémon page › Usage tab: the source and an always-open note sit at the top, and every list is a card (M, no screenshot)
- **Owner's terms:** always-open help; boxed. The source line and the `HonestyNote` sit above the cards. Then come five
  `EyebrowCard`s (Items, Abilities, Moves, Spreads, Teammates) plus the trend card.
- **Where:** `feature/dex/DetailUsage.kt:125-127` (`SourceLine` and `HonestyNote(note)`), `:103-107` (the no-entry case),
  `:136-143` (the cards), `:173-180` (`ShareCard` uses `EyebrowCard` at `:62`), and `:217-221` (`TournamentUse` plus its
  `HonestyNote`).
- **Change:**
  - Move `SourceLine(usage.label, usage.source, usage.url)` to the end of the tab as the footer.
  - Hand the note text to the line's details (`DataSourceLine(details = …)` already opens on tap) instead of drawing
    `HonestyNote`. For live data, `LiveSourceBlock` has no details, so put the note behind F2's "?" in the Ladder or
    Tournament row's trailing.
  - `ShareCard` becomes `PixelDivider()`, then `SectionLabel(title)`, then its rows (no card).
  - `TournamentUse`'s note goes into the same footer or details.
  - The rank or "Used on" headline and the Ladder/Tournament toggle stay on top.

### 15. Pokémon page › Matchups tab: a promo card for the counter finder and an always-open rules sentence (M, no screenshot)
- **Owner's terms:** busy; boxed; always-open help. A card with the mascot, the title "Who beats X?", a two-line
  paragraph, and a full-width button. The damage card ends with "Neutral … from the other N types. <ability rule>".
- **Where:** `feature/dex/DetailTabs.kt:137-148` (promo card), `:131-136` (damage card with title and note).
- **Change:**
  - `SectionLabel("Damage taken") { F2 "?" }`. The "?" sheet holds the neutral count and `ABILITY_RULE_NOTE`. The
    `MatchupRow`s follow straight on the page, with no card.
  - Replace the promo card with one secondary `PixelButton("Find counters", …, Modifier.fillMaxWidth(), icon = Counters)`
    under a divider. No mascot, no paragraph.

### 16. Pokémon page and slot editor: the stat block says "Level 50" twice, and the Total row says "total" twice (M, cheap)
- **Owner's terms:** duplicate labels. Header: "Base · Level 50 · Champions · Lv 50". Total row: "Total 525 Base stat total".
- **Where:** `feature/dex/StatBlock.kt:41-42` (shared with the editor at `PokemonSheet.kt:316`) and
  `feature/dex/DetailTabs.kt:81-85`.
- **Change:**
  - Replace the middle header cell with "Champions", or leave it empty. Keep "Base" and "Lv 50".
  - In the Total row, drop the "Base stat total" caption. Put "Base stat total" in the row's spoken text.
  - Both screens benefit.

### 17. Dex › Pokémon list: "BST" is printed on every row, under a column head that already says BST (M, cheap)
- **Owner's terms:** duplicate labels; busy rows ("525 BST" × the whole list).
- **Where:** `feature/dex/DexScreen.kt:291` (passes `"SPE"`/`"BST"` as `trailingLabel`) and `feature/dex/DexRows.kt:60-66`
  (`DexPokemonRow` into `PokemonListRow(trailingLabel = …)`).
- **Change:** pass `trailingLabel = null` for the Dex list. Give the row's spoken text "BST 525"/"Speed 102" instead
  (add a `spokenValue` parameter to `PokemonListRow`, or set `contentDescription` in `DexPokemonRow`). The column head
  (`DexRows.kt:40`, `dexValueHead`) stays the one visible label. The number column also gains room.

### 18. Team page › Summary: the check rows are cramped (icon, two lines of text, status badge, chevron) (M)
- **Owner's terms:** cramped or mashed. The sentence wraps to two lines between a 40 dp icon and a status badge plus a
  chevron.
- **Where:** `feature/teams/page/SummaryTab.kt:120-132` (`HeadlineRow`: `AppIcon` at 125).
- **Change:** drop the decorative `AppIcon`. The badge already carries the tone and the label names the check. The
  sentence gets about 50 dp back and fits one line far more often. Keep up to two lines, and keep the badge and chevron.

### 19. Home: the mascot takes a whole empty row above the team card (M, owner decision)
- **Owner's terms:** wasted space; a band that does nothing until the mascot speaks.
- **Where:** `feature/home/HomeScreen.kt:193` and `feature/home/HomeMascotLine.kt:63-88` (`MascotLine`, `MASCOT_LINE_MIN`).
- **Change (pick one):**
  - (a) Draw the row only when there is a line to say, or for the walking entrance. Otherwise the scout sits in the
    team card's header the way `GradeCard` uses `MascotRow` (`EditorBrainOverview.kt:103`).
  - (b) Leave it.
  - The owner loved the walking scout (0.19.2), so ask before changing it.

### 20. Team page and slot editor: Undo shows as a greyed tile when there is nothing to undo (L, owner decision)
- **Owner's terms:** a control that does nothing. The reference sheet itself still shows it greyed (`e1`), so the owner
  has seen it and accepted it there.
- **Where:** `feature/teams/page/TeamPage.kt:159`, `feature/teams/page/SheetHeader.kt:121` and `:132`. The button is in
  `feature/teams/history/HistoryBar.kt:35`.
- **Change:** `if (canUndo) UndoButton(…)` in all three places. The compact header's `compactName` count must drop the
  slot when Undo is hidden (`SheetHeader.kt:104`, `if (own) 3`). Do it in both places or neither.

### 21. Teams list: "My teams" uses a different heading style from the rest of the app (L)
- **Owner's terms:** inconsistent; a heading that doesn't read as a section.
- **Where:** `feature/teams/TeamDataUi.kt:141-154` (`TeamsGroupHeader`: semibold body via `FitText`), used at
  `feature/teams/TeamsScreen.kt:274` and by folders.
- **Change:** use `SectionLabel(title) { count and options }` (eyebrow caps, one line, trailing as today). Team cards stay
  as separate cards: that is good separation.

### 22. Dex: two searches on one screen (L, owner decision)
- **Owner's terms:** busy; two controls for one job. The top bar has a search icon and the body has a "Search Pokémon"
  box, both on the Pokémon tab.
- **Where:** `feature/dex/DexControls.kt` (body `PixelSearchBar`) and the shell's top bar actions for the Dex route.
- **Change:** on the Dex tab, hide the top-bar search icon (the box and the four tabs cover it). Keep it on other tabs.
  Ask the owner first: the global search also finds moves and items from anywhere.

### 23. Meta: keep the credit at the top (a decision, no change)
- Meta's tabs are long lazy lists (288 rows). A bottom footer would hide the live credit for most of the scroll, which
  breaks the "credit visible wherever live data shows" rule.
- Keep `LiveMetaHeader`/`FileMetaHeader` (`feature/meta/MetaSourceHeader.kt:63`, `:85`) at the top. Swap only its info
  circle for the "?" (F3).
- Usage rows already have clear dividers and need nothing.

---

## Proposed waves (about 1–2 builder-days each)

- **Wave 2: Pokémon page, plus the shared pieces (about 2 days).** F1–F4, then items 1, 2, 16, 14 and 15. The Pokémon page
  sits next to the slot editor (its picture opens the page), so the contrast shows most there. Stats is the default
  tab. Tests: the `megaNotes` shape change, the `StatBlock` header test or preview, and `DetailTabs` previews at
  360 × 1.3.
- **Wave 3: Team page Summary and Home (about 2 days).** Items 3, 4, 18, 5, 6 and 7. Both screens need the same two
  moves: credit to the footer, and cards to sections. Home's first screen and the team page are where the owner lands.
- **Wave 4: Calc (about 2 days).** Items 9, 10, 11, 12 and 13. Item 10 is about one day on its own. Calc has the most
  pinned-scroll logic (`pinState`, `onPlaced` edges), so test the pinned verdict and switch after the cards go.
- **Wave 5: small fixes and owner decisions (about 1 day).** Items 8, 17, 21 and 23 (F3 swap). Then 19, 20 and 22 only if
  the owner says yes.

Do **8** (gold "Open" on every Meta event card) and **17** (BST on every row) early if a wave has spare hours. Both are
small, and 8 breaks the one-gold-action rule today.
