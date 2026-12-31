# 0.13.1: the app is called Bitto, and Home starts with your team

Chosen by the owner on 2026-12-15. They found "14bit Arena" too long and heavy to say, and wanted Home revamped with the daily quiz moved off it.

## 1. Name: Bitto
- Bitto (BIT-oh) is the robot already in the app. The launcher label, titles, messages, share pictures, backup file names, notification text, README, release title and the APK file name (`Bitto-x.y.z.apk`) say Bitto. Settings, About says "Bitto by 14bit".
- **Unchanged:** package id `app.pokihelp`, repository name and URLs, signing, backup format id, team code prefix, saved data. Updates from 0.12.0 and 0.13.0 install in place, and old backups and codes still open.
- **Launcher icon:** Bitto's face, drawn in code in the app's HD pixel style: readable at 48dp, adaptive with background and foreground, safe inside every mask, with a one-colour version for themed icons. The splash uses the same face. No Poké Ball and no official art.
- The "not affiliated" line stays in Settings.
- CHANGELOG says plainly that 14bit Arena is now Bitto.

## 2. Home
Top to bottom, with 12dp between blocks and 20dp above a section:
1. **Top bar:** as today.
2. **Search:** as today, with its results, recents and filters. While search is open, the rest of Home is hidden.
3. **Update card:** only when there is an update.
4. **Your team:** one card, swipe between teams (most recently edited first, up to 5, then "All teams"). It shows the name, grade, six sprites, and up to two things that need attention, worst first: "Weak to Rock: 3 of 6", "No answer to Garchomp", "2 slots empty". Each opens the place that fixes it. Buttons: **Open team** and **Best 6**. With no teams it says what a team gives you and offers New team, Paste and Best 6. The numbers come from the same code as the team editor, worked out off the main thread; until they are ready the card shows the team without them and keeps its height.
5. **Pick up where you left off:** one row, only when there is something: a battle being tracked first, else the last calc, else the last Pokémon opened. Icon, one line, chevron.
6. **Tools:** two rows of three: Calc, Stat tiers, Type chart, Battle tracker, Counters, All tools (the Pro hub, which lists everything). Same size, icon and whole word.
7. **Meta now:** one card. The three biggest movers of the month with sprite, percent and change, then one line for the newest tournament winner with its six small sprites and a Copy button. Header links to Meta. Source line as elsewhere; Sample data keeps its label. Hidden if there is no data.
8. **My season:** only after at least one logged match this season: record, win rate and the nearest goal with its progress. Opens Season goals.

Moved or removed:
- **Daily quiz:** to Train (section 3).
- **Regulation strip:** gone from Home. The M-D control in the top bar opens the same page.
- **Recent and favourites:** recents show in Search when it opens, favourites in the Dex (a "Favourites" filter). Nobody loses a saved favourite. Say in the report where each one now lives.
- **Quick tiles and the last-calc card:** replaced by 5 and 6.

Home must not feel long: at 411dp, the team card, the pick-up row and Tools fit the first screen with no scrolling. At 320dp with font 1.3, the team card and the first tool row do.

## 3. Train
"Pro drills" becomes **Train**: the daily quiz first (its streak and today's answer are kept), then the drills. It is in All tools, and search finds it for "quiz", "drill", "practice" and "train". The old route still opens it.

## 4. Quality
- The small-screen standard (small-brief.md), AA contrast in both themes, 48dp targets, TalkBack: the team card reads as one summary with its actions, and paging says "Team 2 of 4".
- Reduced motion: the pager snaps without animation.
- Tests: what shows with 0, 1 and 6 teams, a broken teams store, no meta data, no matches; the order and wording of attention lines; quiz streak survives the move; every old Home destination is still reachable.
- Home opens no slower than in 0.13.0: compare a release build's cold start before and after.
