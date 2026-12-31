# First minutes, Today card, hold pop-up, tap a word (0.70.0)

**Why:** a new user meets six setup questions and an almost empty Home, and nothing asks them back. They should own a good team within
minutes and find something worth opening the app for the next day. Picture of the beginner: knows Pokémon, new to competitive battles.

**Not in this release:** new tools or tiles, reminders, battle tracker changes, mascot voice, ads. No predicted win percentage. No new library.

## Approaches
1. Team question early, search runs behind the other questions (chosen by us; the owner said "do all"). The wait is hidden by the setup.
2. Team question last: simpler, but the user waits at the worst moment.
3. Ready-made starter teams: instant, but not about the Pokémon the user likes.

## A. A real team in the first minute
- Setup: battles, **"Pick a Pokémon you like"**, light or dark, detail, **one page for sounds, notifications and offline pictures**, then **the team**.
- The pick page: search, and a grid of well-known popular Pokémon. "I have a team already" and "Skip" lead on without a team.
- The existing builder ("Finish it for me") runs in the background from the pick. The last page shows its best team: the six, the grade, and
  three lines on how to play it (how it plays, who starts, what to watch out for), all from the builder's own answer.
- Ways on: "Keep this team" (saved, opens it), "Show me around" (saved, starts the guide), and for people new to Pokémon "Learn the basics".
- Without a pick the old question about the tour stays. If the search fails or finds nothing, say so and go on to Home; never block the start.
- Killed in the middle: the setup goes on where it stood, and the search starts again.
- Users who update see none of this.

## B. Today card on Home
- One compact card under the team: the daily quiz (not played / continue / score, days in a row) and at most one line that matters to the
  shown team: a popular Pokémon that moved up and that the team has trouble with. The numbers come from the team page's own judge.
- Nothing true to say: no line. No teams: the quiz alone. A tap opens the quiz or the team's Threats tab.

## C. Hold pop-up
- Added: weaknesses (×4 marked), and the usual set (item, ability, four moves) from the usage the app shows. No usage: no set, no guess.
- Held on your own team's Pokémon: your set instead, named as yours.
- Works on every Pokémon picture whose hold does nothing yet. Where a hold already drags, clears or compares, it stays that way.
- A hint, once: "Hold any Pokémon for a quick look". It goes for good once closed or once someone has held one.

## D. Tap a word
- Words such as Tailwind, Trick Room, STAB, OHKO, priority or spread move carry a dotted underline in the app's own sentences. A tap shows
  one or two plain sentences. One list of words in one place; only in explaining text, never inside a control.

## Always
Compact, 48 dp targets, visible edges, large text and 320 dp work, dark mode, TalkBack. Each change updates its own guide card only.
