# Team page: one place to build and check a team

Chosen by the owner on 2026-12-15, after screenshots of another Champions site's team builder. It replaces the turn-by-turn game plan idea, which the owner dropped ("not a whole game plan like we were doing before but like this"). Planned as 0.14.0.

**Rule:** the same kind of tools, in our own pixel look, with our own words, art and numbers. Nothing is copied from that site: no layout, text, icons or data.

## 1. The page
Opening a team shows, top to bottom:
1. **Bar:** back, team name, undo, and one menu (share, history, notes, folder, print, delete). Changes save by themselves, as today.
2. **Your six:** two rows of three cards with sprite, name, item icon and an "unfinished" mark. Tap a card to edit that Pokémon, hold to reorder, tap an empty card to pick. When the page scrolls, the six shrink to one row of sprites that stays in view.
3. **Tabs:** Summary, Defense, Offense, Threats, Speed, Damage. Two rows of three on phones, one row on wide screens. The chosen tab is remembered per team.

Editing a Pokémon opens a full-height sheet: ability, item, nature, Stat Points, four moves, and "Most used" moves, items, abilities and natures with their percent, one tap each. "Fill from most used" fills only the empty parts. Every edit updates all tabs.

Today's Pokémon and Overview tabs go away. Everything they hold moves here; the table in section 7 says where, so nothing is lost.

## 2. Tabs
### Summary
- Three headline rows with icon, word and one sentence: Defense, Offense, Threats. A tap opens that tab.
- **Grade** with its strongest and weakest part.
- **What your team brings:** speed control, Fake Out, pivoting, redirection, Intimidate, Protect, spread moves, priority, weather or terrain, healing and support, physical and special balance. Each row names who does it and with which move or ability. Missing jobs come last, marked "Missing", with a reason when it matters for this team.
- **Left to do:** empty slots, missing moves, item, ability or nature, unspent Stat Points, rule breaks (Item Clause, illegal move). A tap jumps to the exact field.

### Defense
18 type tiles, each with our type symbol and three counts with words for TalkBack: weak, neutral, resists. Tiles that need attention come first in a short "Open to" line. A tap lists the six with their multiplier, counting abilities and items where the calc does, and shows who covers it.

### Offense
18 type tiles with how many of the six hit that type super effectively with a move they carry. A tap shows each Pokémon's best move. With no moves chosen, a Pokémon is counted by its own types and marked "guess".

### Threats
The top 20 Pokémon of the format. A headline: "3 of 20 have no answer". Each row: sprite, name, No answer / One answer / Handled, your best hit and its best hit with damage ranges. Unanswered first. A tap opens Damage for that pair. The rule for "answer" is stated in one line and uses the corrected duel, where a second mover acts with the HP it has left.

### Speed
Your six and the top threats in one list by real Speed, yours highlighted, with switches for Tailwind, Trick Room, weather and Choice Scarf. Below it, the six stat blocks: final stats, Stat Points, and what the nature raises and lowers.

### Damage
Pick one of yours and one foe. Both directions at once: every damaging move with its range, bar, hits to KO and effectiveness, and who moves first. Conditions (critical hit, Helping Hand, weather, terrain, screens) sit in one row. "Change its set" edits the foe. "Open in calc" carries everything over.

### Check against any team
On Threats, Speed and Damage, one control switches the foes: "Top 20" or a team (tournament team, saved team, pasted or scanned team). The choice is shared by the three tabs.

## 3. Fix it
Every problem row can have one Fix button. It opens a short list of changes that solve that problem, best first: a move, item or ability on a Pokémon already in the team, then a Pokémon the player owns, then one they don't (marked). Each says what it solves and what it costs ("Adds a Rock resist, loses Fake Out"). One tap applies it, with Undo. A fix that creates a worse problem is not offered. It builds on today's `Fix` and `GapFiller`.

## 4. Before and after
After an edit, a fix or a swap, a small strip shows up to three changes, better and worse: "Rock: 3 weak to 1 weak", "Lost Fake Out", "Grade B to A", with Undo. It leaves by itself, or at the next edit. TalkBack reads it once. It builds on `ReasonDiff`.

## 5. Picking a Pokémon
The picker for a slot sorts by:
- **Fits my team** (default): what the team still needs, with the top reason on each row.
- **Most used**, and **Most used with these**: how often it appears on tournament teams that share Pokémon with yours. It says how many teams that is, and says "few teams" under 10.
- **Win rate**: from the same tournament results, hidden under 20 teams or 100 matches, with both numbers shown, and compared with the average of all teams (which is not 50%).
Owned Pokémon carry a mark and a "My Pokémon" filter; type, move and ability filters are there too. Nothing is hidden without a "Show all".

Usage and win rate never drive advice. Fits my team, Fix it and Best 6 use what the team needs. **Exception (coordinator ruling, 2026-12-16):** in the picker's Fits my team order only, ladder usage may move a Pokémon that already fills a need ahead of rarer ones, by at most half its own points; the number shown never includes usage.

**Data:** the pipeline already downloads the full standings of each tournament and keeps only the top 8. Add one compact file with the team lists of those same tournaments: six species ids, wins, losses, ties. No player names, ids or links, and all teams in one pool, so none can be traced to its tournament page by date or size. Show the source and dates.

## 6. Best 6
- **Build all six:** the plan picker (Best overall, Trick Room, Tailwind, Sun, Rain, Sand, Snow, All-out attack, Bulky, Around a Pokémon), then **three teams** that differ by at least two Pokémon, side by side with grade, jobs and weak spots. Choosing one opens it on the team page as a new team.
- **One slot at a time:** an empty slot offers the best picks for it (the Fits my team order), under the same plan and rules.
- **Rules:** must have (up to 5), never use, and required jobs. If they can't be met, it names the rule that fails and the smallest change. Remembered.
- **Strong pairs I own:** pairs that help each other by rule (weather with Speed abilities, redirection beside a setter, a spread move the partner ignores), one line each. A tap builds around the pair. "One away" pairs name the missing half.
- **What should I get next?** The one Pokémon not owned that helps this team or plan most, plus two runners-up, with the gain in plain words. "I have it" adds it to My Pokémon.
- No lead or turn advice anywhere.

## 7. Where today's content goes
| Today | New place |
|---|---|
| Slot editor, item and nature pickers, SP sliders, My builds, Optimize SP, Vs the meta | The Pokémon sheet |
| Grade and checklist | Summary |
| Weakness list, "who walls it", whole-Dex type filter | Defense, opened tile |
| Coverage | Offense |
| Meta threats, Counters | Threats and Damage |
| Suggestions and Fixes | Fix it |
| Battle plan, Meta check, Team sheet, Track a battle | Bar menu, "Tools" |
| History, undo, notes, folder, share | Bar and bar menu |

## 8. How it is built
- **`TeamAnalysis`:** one pure result for a team, format and foe list, with a part per tab. Worked out off the main thread, the open tab first. A new edit cancels the old run; the last answer stays on screen until the new one is ready.
- It calls what exists: `TeamCoverage`, `WeaknessLogic`, `TeamReport`, the checklist, the calc, `GapFiller`, `ReasonDiff`. No second set of type or damage rules. Every tab reads the same result, so two tabs never disagree.
- Each tab, the Pokémon sheet and the picker is its own file with plain inputs, so they can be built at the same time.
- Saved teams, backups and shares keep their format.

## 9. Order of work
0. **T0:** `TeamAnalysis` model, page shell, card strip, tabs, move today's content over without loss. Interfaces fixed here.
1. **T1, in parallel:** (a) Summary, Left to do; (b) Defense and Offense; (c) Threats, Damage, any-team check; (d) Speed and stats; (e) the picker and the tournament team file.
2. **T2, in parallel:** (a) Fix it, Before and after; (b) Best 6 with rules, three teams, pairs, get next.
3. Review, phone pass at 411, 360 and 320dp in both themes, release.

## 10. Quality bar
- The small-screen standard: 12/20/8 spacing, one value column, whole words, 48dp targets, text at least 14sp, icon and word for every state, AA contrast, reduced motion.
- Changing a move updates the open tab within 300 ms on a mid-range phone.
- Tests: a fixture team with every number on every tab worked out by hand; nothing from section 7 unreachable; fixes solve what they claim; before-and-after lines match two fresh analyses; the picker says how many teams its numbers rest on.
- Sample data keeps its Sample label. Estimates say they are estimates.
