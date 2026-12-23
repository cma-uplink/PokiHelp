# Owner feedback on 0.16.0: design

Date: 2026-12-23. Status: options chosen by the owner; awaiting approval of this doc.

## Intent

The owner used 0.16.0 on a phone and sent seven pieces of feedback. Each part below is what they picked from a set of
options. The goal is an app that matches how Pokémon Champions plays (free ability choice, natures picked by name),
shows the data it already has (old regulations), and works offline without waiting on pictures.

## Global constraints (unchanged house rules)

- Legal: no official logos, Poké Ball shapes, redrawn sprites, or copies of the game's own UI icons. Every icon here is
  our own drawing. Keep the fan-app disclaimer word for word. Live data keeps the exact credit
  "Battle data provided by Pokémon Champions Battle Data" linked to https://championsbattledata.com/.
- Every surface names its source and date; guesses are labelled; never drop information; never fabricate data.
- Text rule: one line, shrink to a floor, then ellipsis; never wrap mid-word. Full sentences may wrap at word breaks.
- One font face per chip row / segment / tab row; Inter wins when any label needs it.
- 48 dp touch targets; everything fits at 360 dp × 1.3 text size; one gold action per screen state.
- No new libraries without asking. Downloaded files are data, never executed.
- Speed rule: builders run targeted tests; the controller runs the full gate per batch; emulator for pictures only.

## Parts

### 1. Default battle format: first-run question + Settings row

Today: `Preferences.format` already defaults to `BattleFormat.DOUBLES` (`core/data/Preferences.kt`); the owner likely saw
Singles because the last pick is remembered. No first-run screen exists.

Build:
- A first-run screen shown once, before Home: title "Which battles do you play most?", a two-option choice
  "2v2 Doubles" (pre-selected) / "1v1 Singles", the line "You can change this in Settings any time.", and Continue
  (the screen's gold action). Choosing saves `format` and a new `firstRunDone` flag in Preferences.
- Back/system-back on the first-run screen counts as Continue with the pre-selected choice; it never shows again.
- Two flags, `formatAsked` and `picturesOffered` (part 4), so a process death between the screens still shows the
  second one next launch. Gate decided before the first frame (keep the splash until Preferences load); it is the nav
  start destination when a flag is unset, else Home. *(builder-check call)*
- Existing installs skip both: on first launch of this version, if `PackageInfo.firstInstallTime <
  lastUpdateTime` (an upgrade) set both flags. Fresh installs always see them, whatever startup writes. *(call)*
- Settings gets a "Default format" row (Doubles / Singles) bound to the same `format` preference. The Home switch keeps
  working and writes the same value (one source of truth; no separate "default" vs "current").

### 2. Regulations: full history page

Today: `assets/meta/regulations.json` (source "Pokémon Showdown formats") has Reg M-A, M-B, M-C, M-D with start/end
dates, `added`/`removed` and full `legal` lists. `feature/regulation/RegulationScreen.kt` shows only level and SP limits.

Build `RegulationScreen` as:
- Rules block on top (level, SP per stat, SP total) as now.
- "All regulations", newest first. Each row: name, "Current" or "Ended", date range ("Since 2 Dec 2026" /
  "9 Sep – 2 Dec 2026" / "Until 17 Jun 2026" when start is null), legal species count, and "+N added · −N removed"
  computed from the file (omit for the first regulation, whose `added` is null). Counts are species only; items listed
  separately on the detail page.
- "Current" = the newest row (file is oldest first) when its `end` is null. Both dates null: "Dates not known".
  New nav route + small ViewModel for the detail page. Item names use `RegulationFile.nameOf` like species. *(call)*
- Tapping a row opens a detail page: added species, removed species, added/removed items, then the full legal species
  list (sprite rows, tap opens the Dex page). Ids not in champions.json show by `RegulationFile.nameOf` and are never
  shown as legal-now.
- Footer: "Source: Pokémon Showdown formats · updated <generatedAt date>".
- "Mayhem": not in the data and not found online. Not built. Add only if the owner gives a source.

### 3. Abilities: no "Hidden" anywhere

Owner ruling: in Champions every ability of a species is a free choice, so "Hidden" misleads.

Build:
- Remove the "Hidden" label, the eye-off icon and the "Hidden for X" chip from: Dex detail ability list
  (`DetailMoves.kt`), ability page holders (`AbilityPage.kt`), ability sheet (`AbilitySheetBody`). Abilities list as
  equal choices in data order. `AbilitySlot` may stay internally (the data keeps `"H"`) but no user-visible text names
  a slot. The CalcLogic comment wording may stay (code comment, not UI).
- Accuracy check: the ability lists come from Showdown's Champions data (`champions.json`, `showdownCommit`). Write a
  JVM test that every species has ≥1 ability and every ability id resolves in `abilities`. Then a one-off audit
  script (scratchpad, not shipped) that compares each legal species' abilities in our snapshot (`showdownCommit`) with
  Showdown's current master Champions data (github.com/smogon/pokemon-showdown, the same files the data build reads),
  and spot-checks every mismatch against Serebii's Champions Pokédex. Deliverable: a report for the owner. Mismatches
  confirmed by both sources get fixed through the normal data build, citing them. *(call)*

### 4. Pictures: first-launch download offer

Today: `SpriteDownloader` saves all pixel sprites (normal and shiny) in the background on unmetered networks only;
Settings has "Offline pictures" with Download now (any network).

Build: right after the first-run format question (part 1), a second first-run screen: "Save all Pokémon pictures for
offline use?", the picture count from `SpriteProgress.total`, and an approximate size labelled "about". The controller
measures a full download on the emulator and supplies the constant; until then the screen shows the count only. *(call)* Buttons: "Download now" (gold; calls
`downloadNow()`, any network) and "Later — Wi-Fi only" (keeps today's behaviour). Existing installs don't see it.
Nothing else in the downloader changes.

### 5. Stat Points card: nature button + 25-nature grid

Today: `DetailTabs.kt` Stat Points preview has a −10% / Neutral / +10% segment per selected stat. Team editor already
has `feature/teams/page/NaturePicker.kt`.

Build:
- The nature is one value for the whole preview (applies to all stats at once), kept for the screen session, not
  saved and not carried to other Pokémon. All five neutral natures sit on the diagonal. *(call)*
- Replace the segment with one button: "Nature: Adamant · +Atk −SpA" (neutral natures: "Nature: Hardy · neutral").
- Tap opens a sheet with a 5×5 grid: rows = raised stat (+Atk…+Spe), columns = lowered stat (−Atk…−Spe), neutral
  natures on the diagonal, current one highlighted. Reuse or extend `NaturePicker` so the team editor and this card share
  one grid component. The team editor keeps its current picker this round (no usage-hint redesign). *(call)*
- Stat tabs show ▲ on the raised stat and ▼ on the lowered one; the bars/numbers use the nature. SP slider, SP count
  and the explanation text stay as they are. Still "This preview isn't saved."
- Grid fits at 360 dp × 1.3: names use the one-line shrink rule; the grid may scroll horizontally only if it can't fit.

### 6. Move filters: "Kind"

Today: move filter sheet has Type and Category (`DetailMoves.kt`, `DexScreen.kt`). Move data has `flags` and
`priority`.

Build a third filter "Kind" in both sheets, multi-select chips: Priority (priority > 0), Contact, Sound, Punch, Bite,
Slicing, Pulse, Bullet, Wind, Dance, Powder, Healing, Two-turn — all from the move's `flags` (`heal`, `charge`, …) —
plus two Doubles-only chips matching `MovePickerLogic.kt` wording: "Hits both foes" (target `allAdjacentFoes`) and
"Hits everyone" (target `allAdjacent`, e.g. Earthquake). Doubles = the `format` preference. Counts reflect the list
after the Type and Category filters; chips with 0 hide. *(call)* Multiple kinds = match any. The summary line on the Kind row lists picks like Category does.
`noparentalbond` is never shown.

### 7. Physical / Special / Status icons: shaded pixel badges

Today: flat coloured squares with a glyph (`MoveRow.kt`, `categoryIcon` in `DetailMoves.kt`, `MoveCategoryColors`).

Build: redraw the three as our own pixel badges in the type-icon style: 1 px outline, lighter top edge, darker bottom
edge, softer fill. Glyphs: Physical = burst, Special = ringed orb, Status = half-filled circle. Keep the current red /
blue / grey hues so meaning carries over; check contrast in light and dark. Not modelled on the game's category art.
Content descriptions stay "Physical" / "Special" / "Status". Used everywhere the old ones were.

## Approaches considered (owner picked the first in each)

1. Format: first-run + Settings / Settings only / keep.
2. Regulations: full history / dates only / history + filter Dex by old reg (bigger).
3. Abilities: owner overrode all three label options; remove the slot label entirely.
4. Pictures: first-launch offer (picked) / mobile-data switch / prefetch shiny / clearer Settings row.
5. Nature: 25 grid / searchable list / raise-lower chips.
6. Kinds: all data kinds / battle subset / kinds + sort.
7. Icons: shaded badges / icon + word pill / bare glyph.

## Non-goals

Mayhem format; Dex filtering by old regulation; prefetching shiny; mobile-data background switch; move sort; any
monetization.

## Left to the builder

Screen file layout, exact pixel drawings within the stated style, test names. Lines marked *(call)* were settled by
the controller after a builder check, not by the owner.
