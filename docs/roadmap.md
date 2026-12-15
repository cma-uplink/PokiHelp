# PokiHelp roadmap

The user picked these on 2026-12-14. Each release is a set of features. Every feature gets its own design (spec), plan and build, a review and an emulator check before it ships. The order is a ruling the user can change; the list of features is the user's.

## Release A: offline and HD look (in progress)
- Offline Pokémon pictures: every picture saved on the phone, downloaded on Wi-Fi.
- HD pixel look H1: modern titles with pixel labels, 1dp lines, softer shadows, finer corners and the cleaner bright cream palette.
- HD pixel look H2: HD icons, HD Bitto (app icon and splash follow), finer scenery and HD Pokémon renders on big slots.

## Release B: battle tools
- Calc:
  - Special moves support: the 23 moves marked "Not supported yet".
  - Saved calcs and history.
  - Field presets: Trick Room, Sun, Rain, Tailwind and so on.
  - Side-by-side compare of two moves or two attackers.
- Reverse calc: the Stat Points needed to survive a hit, or to OHKO.
- Speed check against your team, with Tailwind, Trick Room, Scarf and paralysis toggles.
- Counter finder: who on your team beats a given Pokémon.
- Team weakness report: shared weaknesses, coverage gaps and meta threats.

## Release C: teams and search
- Smarter search: typo-tolerant, with filters such as type, speed > 100, learns a move or has an ability.
- Recent searches.
- Compare two Pokémon, which fills in the existing Compare button.
- App icon shortcuts: Search, Calc and Teams.
- Teams:
  - Notes and folders.
  - Showdown export.
  - Share as a pixel image card.
  - Backup and restore to a file.
  - Open Showdown pastes and pokepast.es links shared to the app.
  - QR share.

## Release D: meta, data and news
- Real usage stats in the Meta tab: delivered by Release I (0.13.0).
- Real events and gift codes, and real patch notes, replacing the samples.
- A "What's new" sheet after a data update.
- Regulation alerts.
- Notifications, off by default: new data, app updates and a quiz reminder.
- Data update control: last updated, Check now and Wi-Fi only.

## Release I: Pro tools
Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md`. Built behind flags; a tool ships when its flag flips.
- 0.13.0 "Real meta": Meta tab with real usage (Smogon / Pokémon Showdown ladder stats), movers, top tournament teams you can copy and a threat watchlist; real usage on Pokémon pages; the team brain's meta check and threats use tournament teams.
- 0.14.0 "Prep lab": spread optimizer, vs the meta (mass calc), KO odds over two turns, pro drills, team sheet and cheat sheet.
- 0.15.0 "Battle and ranked": battle tracker with set prediction, live calcs and turn ideas, Bo3 notes; replay review; match log, stats and season goals; pro mode.

## Release E: learning and fun
- First-run setup: format, favourites, sounds and haptics.
- Quiz streaks and new quiz modes.
- Type trainer flashcards.
- Achievements: pixel badges with Bitto.

## Release F: personalise and devices
- Pure black dark mode.
- Accent colour choice.
- Custom Home: reorder and hide cards.
- Tablet and foldable two-pane layout.
- Home screen widget: daily quiz or a favourite team.

## Release G: speed, storage, updates and quality
- Faster app start (a startup profile).
- Smaller download (shrink unused code and resources).
- Smoother scrolling and a battery audit.
- Storage panel in Settings, including removing offline pictures.
- Android auto backup.
- Beta channel.
- A crash report the user chooses to send (no tracking).
- An in-app "What's new" after an app update.
- App updates auto-downloaded on Wi-Fi.
- TalkBack audit.
- Colour-blind mode.
- Large text pass.
- Automated UI tests.

## New libraries these features need

The rule is to ask before adding any library.
- Home screen widget: `androidx.glance`. The user picked the option that named it.
- Faster app start: `androidx.profileinstaller`. The user picked the option that named it.
- Automated UI tests: Compose UI test (test-only). Approved by the user on 2026-12-14.
- QR scanning: a camera barcode library (ML Kit or ZXing). Approved by the user on 2026-12-14. QR showing is drawn in our own code.

## Data sources to research
- Usage stats: found (Smogon monthly stats for the Champions formats, and Limitless tournament results); see Release I.
- Events, gift codes and patch notes need a public, allowed source for Pokémon Champions. The user chose research first: find a source and report it before building. Until a source is found, these keep the "Sample" label.
