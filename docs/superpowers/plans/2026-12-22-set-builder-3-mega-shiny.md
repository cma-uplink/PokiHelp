# Set builder, plan 3: Mega and shiny — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Holding a Mega Stone shows the Mega everywhere the set editor draws the Pokémon, "Open calc" keeps the Mega, all 4 moves and shiny, stones make sense, and shiny is saved for the user's own Pokémon (team slots, My Pokémon, Dex) and never for anyone else's.

**Architecture:**
- `TeamSlot` gains `shiny` and `keep` as its last two fields (Task 1, first, because plan 2 waits on it). Everything that serialises a slot (teams, history, backup, owned builds, tracker sessions) carries them for free; Showdown text, diff and backup clean-up are taught them explicitly.
- The editor's `SlotView` gets the battle form from the existing `battleSpecies` (`feature/teams/TeamLogic.kt:46`). A new pure `slotLook(view, own)` (name, sprite id, types, shiny) is the one thing every team-page sprite reads, so phase 3 can move the pieces without re-deriving them.
- Shiny inside the team page flows through one `LocalSlotShiny` lookup provided by `TeamPage`; outside it, each own-team surface reads `TeamSlot.shiny` (or `TeamMember.shiny`, `OwnedEntry.shiny`, the Dex shiny set). Opponent, usage, threat, meta and tool sprites never read any shiny flag.
- "Open calc" goes through `calcSideFromSlot` (`feature/calc/CalcSets.kt:39`) via a new `calcAttackerFromSlot`; the calc `Side` gains `shiny` and `setMoves` (defaulted, last).

**Tech Stack:** Kotlin, Jetpack Compose with the app's pixel design system, kotlinx-serialization, DataStore, JUnit4 on the JVM, Gradle (AGP). No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-22-set-builder-design.md` (binding). This plan covers D 18–21 and E 22–23 and owns the `TeamSlot` change. Background review with file:line findings: `C:\Users\Administrator\AppData\Local\Temp\claude\s\964607959542\scratchpad\redesign\setreview-editor.md` (read-only).

**Paths:** `main/` = `app/src/main/java/app/pokihelp/`; `test/` = `app/src/test/java/app/pokihelp/`; `ds/` = `main/core/designsystem/`.

## Global Constraints

- **Branch:** work on `redesign`. Each task runs on its own branch off `redesign` (one git worktree per parallel task) and is merged back in wave order. No push, merge to `main`, tag, release or version change. Owner Q2 = (a): ships with the single redesign release.
- **Libraries and data:** no new library, no new data source. Sprites come from the existing source only (`Sprites`, `SpriteStore`); shiny files are the same host's `gen5-shiny` / `home-shiny` / `ani-shiny`. No redrawn Pokémon sprites. The fan-app disclaimer stays word for word.
- **Saved data:** `TeamSlot` keeps today's six fields in order; `shiny: Boolean = false` then `keep: Set<Int> = emptySet()` are appended. `OwnedEntry.shiny`, `Side.shiny`, `Side.setMoves`, `SlotDiff.shiny`, `TeamMember.shiny`, `BackupExtras.shinySpecies`, `SettingsBackup.shinySpecies` are appended last with defaults. A team stays "base species + item": a Mega is never saved as the species.
- **Shiny scope (spec 23):** shiny shows only for the user's own Pokémon: team slots (`TeamSlot.shiny`), My Pokémon (`OwnedEntry.shiny`, builds' own `TeamSlot.shiny`), the Dex shiny set. Never because of these flags: opponents, usage and meta lists, threats, tracker and ranked opponents, the calc foe (defender card), drills, suggestions and tool lists. The exact per-call-site list is "Sprite call sites" below; a site not marked "pass" stays as it is.
- **Mega (spec 18–21):** the editor's sprite, title, types, stat grid, ability row and team cards follow the held stone; removing it switches back. 2+ Megas is legal: one info line "Only one can Mega Evolve per battle", never a validation problem, a Left-to-do item or a grade cost.
- **UI placement (phase 3 rebuilds the sheet):** no new layout system. The shiny toggle sits in the sheet's existing header row; everything else changes a value inside an existing piece. Use the design-system pieces that exist: `PixelIconButton`, `PixelFilterChip`, `AppIcon`/`appIconVector`/`IconMeaning`, `SelectedEdge` (via `selected = true`), `StatusBadge`, `ReasonLine`/`NoteRow`.
- **Text:** pixel font only for short labels (≤ 2 words, ≤ 14 characters, `fitsPixelLabel`). Touch targets ≥ 48 dp; heights are minimums. Everything works at 360 dp, 1.3× text, light/dark, RTL and Pro mode.
- **Line endings:** files are CRLF in the working tree, LF in the index. Keep each file's endings; new files are CRLF; a scripted edit reads with `newline=''` and writes CRLF back; never write `\r\r\n`.
- **Comments:** keep existing comments unless the code they describe changes (the "Shiny … ignored" notes in `ShowdownText.kt` do change). New comments are short and say why.
- **Tests:** a test that pins old behaviour is changed on purpose only in the task that lists it, and named in that commit body. Never weaken or delete a test to make it pass; a test of deleted code goes with that code and is named. These guards stay green and unchanged: `TeamPageLogicTest.everyPieceOfTheOldEditorIsStillPlaced`, `everythingTheOldEditorHeldIsInAMenu`, `LiveThreatsTest`, `LiveEverywhereTest` (its `passiveSurfacesDoNotFetch` changes only in plan 2, never here), `NoticesTest`, `LegalPagesTest`, `ToolSourcesTest`, `TeamPartsTest`, `ProHubTest`, `BattleLogicTest`, `OfflineStatusTest`.
- **Gradle** (PowerShell, repo or worktree root):
  - one class: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.ShowdownTextTest" --console=plain`
  - in a worktree, add `"-Dorg.gradle.daemon.registry.base=<scratchpad>\gradle-<task>"` so parallel builds don't share a daemon. Never run a plain `gradlew --stop`.
  - at most 3 builders at once **across plans 1, 2 and 3** (RAM).
- **Commits:** at least one per task. Message style `Teams: shiny and kept moves are saved with each slot`, a short body naming every test changed on purpose, then a blank line and `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- **End of every task:** its targeted tests pass, plus `.\gradlew.bat testDebugUnitTest assembleDebug` on the task branch (lint only in Task 9).

## Review Focus

- **A species with two Megas** (Charizard X/Y, Garchomp and Garchomp-Z): the form follows the exact stone held, and the item list offers both of its own stones. Owned by Task 2 (`charizardFollowsTheStoneItHolds`) and Task 3 (`garchompIsOfferedBothOwnStones`).
- **"Change" on a shiny slot with kept moves:** the new Pokémon starts plain and unlocked; only the held item stays. Owned by Task 1 (`changingSpeciesStartsPlainAndUnlocked`).
- **Shiny leaking to someone else's Pokémon:** a calc Swap, the calc's Meta set, or a pasted set with "Shiny: Yes" (calc, Counters, tracker) never draws a shiny foe. Owned by Task 4 (`pastedAndMetaSetsAreNeverShiny`, `onlyTheAttackerCardIsShiny`).
- **Hand-edited or older files:** `keep` values outside 0–3 in a backup, backups and owned entries written before `shiny` existed, backups without the Dex shiny set: all load, cleaned. Owned by Task 1 (`handEditedKeepIsCleaned`), Task 7 (`ownedSavedBeforeShinyStillLoads`), Task 8 (`backupsWithoutShinySpeciesStillRestore`).
- **Undo and history of the shiny toggle:** Undo brings the plain sprite back; the history diff says "shiny off → on". Owned by Task 5 (`shinyToggleIsSavedAndUndone`) and Task 1 (`shinyAndKeptMovesAreListed`).

## Waves (what can run in parallel)

| Wave | Tasks (parallel, separate worktrees) | Needs |
|---|---|---|
| A | 1 `TeamSlot` shiny + keep · 2 Editor shows the Mega | `redesign` tip. **Merge Task 1 the moment it passes**: plan 2 starts from that merge. |
| B | 3 Stone sanity and 2+ Megas · 4 "Open calc" via `calcSideFromSlot` · 5 Shiny on the team page | 3 and 5 after 2; 4 and 5 after 1 |
| C | 6 Shiny on other own-team surfaces · 7 My Pokémon shiny | 6 after 1; 7 after 1 and 5 (`IconMeaning.Shiny`) |
| D | 8 Dex shiny set, then 9 Full gate and pictures | 8 after 7 (`PokemonListRow(shiny)`); 9 after everything |

Merge a wave's branches into `redesign` one at a time (whole unit-test suite after each merge) before starting the next wave. Overlaps inside a wave are small and in different hunks: `TeamLogic.kt` (3 adds `ownStones`/`unusableStoneNote`, 4 deletes `slotToCalcSide`), `PokemonSheet.kt` (3 item field and `ItemSheet` call, 5 header row and sprite), `SummaryTab.kt` (3 info line, 5 sprite), `TeamEditorViewModel.kt` (3 `SlotView.stones`/`stoneNote`, 5 `onShiny`). Cross-plan overlaps: plan 1 edits `core/domain/brain/*` (Task 3 touches only `TeamScorer.megaPart` and `Weights.MEGA_PENALTY`); plan 2 edits `PokemonSheet.kt` (moves card, Keep toggles, tips) and `TeamEditorViewModel.kt` (`onKeep`): rebase on whichever merges first.

## Sprite call sites (inventory: every `SpriteSlot`, `SpriteDisc` and `PokemonListRow` call plus the two bitmap renderers, components and previews included)

"pass" = the site passes `shiny` (and, for Mega, the form); "never" = unchanged, by spec 23. Task in brackets.

**Components**
- `ds/components/SpriteSlot.kt:90` definition (already has `shiny`), `:325-327` previews — unchanged.
- `ds/components/SpriteDisc.kt:20` — already forwards `shiny`.
- `ds/components/PokemonListRow.kt:100` — pass: new `shiny: Boolean = false` parameter, spoken row adds ", shiny" [7]. Previews `:209/:211/:213` unchanged.
- `ds/components/TeamCard.kt:77` — pass `TeamMember.shiny` [6].

**Team page** (form from `slotLook` [2]; shiny [5])
- `feature/teams/page/PokemonSheet.kt:142` — pass `slotLook(view, own)`: form sprite; shiny only when `own`.
- `page/TeamCards.kt:177` (card), `:207` (strip) — pass `slotLook(v)`.
- `page/SummaryTab.kt:184` — pass `slotLook(state.slots[slot])`.
- `page/TypeTiles.kt:146` `MemberRow` — pass new `shiny` parameter; `DefenseTab.kt:83` gives `LocalSlotShiny.current(h.slot)`, `OffenseTab.kt:81` gives `LocalSlotShiny.current(r.slot)`.
- `page/DamageTab.kt:196` `Choice` — pass new `shiny` parameter: "Yours" (`:99`) `LocalSlotShiny.current(mine.slot)`; "Foe" (`:102`) never.
- `page/SpeedTab.kt:91` — pass `LocalSlotShiny.current(m.slot)`; `:186` — pass `LocalSlotShiny.current(r.line.slot)` (null for foes, so false).
- `page/ThreatsTab.kt:98` — never (threat).
- `page/PokemonPicker.kt:197` — never (species picker).

**Other team screens** [6]
- `feature/teams/TeamsScreen.kt:83` `teamListItems` — pass `slot.shiny` into `TeamMember` (feeds `TeamCard.kt:77` and Home's `HomeCards.kt:278`).
- `history/TeamDiffScreen.kt:112` — pass `slot.shiny` (`SlotDiff.shiny`, Task 1).
- `brainui/BestSixScreen.kt:177` — pass `slot.shiny`.
- `weakness/WeaknessScreen.kt:178` `SpeciesRow` — new `shiny` parameter; the member row (`:200`) passes `s.team.slots.any { it.speciesId == m.speciesId && it.shiny }` (Species Clause makes it unique); threat (`:213`) and suggestion (`:311`) rows never.
- `share/ShareCardRenderer.kt:121-123` — pass slot shiny to `Sprites.gen5/home(id, shiny)`.
- `feature/export/SheetRenderer.kt:73` `loadSheetSprites` — pass: shiny slots use `Gen5Shiny`/`HomeShiny`.
- `brainui/SuggestPokemon.kt:103`, `CounterScreen.kt:448, :673`, `IncomingTeamSheet.kt:97` (a preview, not yet the user's team), `weakness/MatchFinderScreen.kt:209` — never.

**Battle, prep, tracker** [6]
- `feature/battle/PlannerScreen.kt:199` own `MemberRow(slot)` — pass `slot.shiny`; `:187` their slot, `:242` opponent — never.
- `feature/tracker/TrackerScreen.kt:371, :441` own `s.slots[i]` — pass `.shiny`; `:328, :419, :497` theirs — never.
- `feature/tracker/TrackerMons.kt:211, :281` — pass `r.mine && st.session.slots.getOrNull(r.index)?.shiny == true`.
- `feature/tracker/TrackerMatchups.kt:176` — pass for the first sprite (mine) only when the `MyMon` behind `live.view.mine[mu.mine]` carries its session slot index; if it doesn't, leave unchanged and name it in the commit body. Second sprite never.
- `feature/battle/MetaCheckScreen.kt:118`, `feature/prep/PrepUi.kt:71`, `KoOddsScreen.kt:286`, `MassCalcScreen.kt:173`, `TrackerSheets.kt:104` — never.

**Calc** [4]
- `feature/calc/CalcCards.kt:192` `SpeciesRow` — pass `shownShiny(side, s)`: the attacker card only.
- `CalcExtrasUi.kt:299, :362`, `CompareCard.kt:132, :201, :331`, `CalcPickers.kt:57` — never.

**My Pokémon** [7]
- `feature/collection/CollectionScreen.kt:158` owned list — pass `e.shiny`; `:193` entry sheet header — pass `e.shiny` (and the toggle lives here); `:266` Usable Megas — pass the owning entry's `shiny`; `OwnedBuildScreen.kt:109` — pass `build.slot.shiny`.
- `CollectionScreen.kt:306` suggestions, `BulkAddScreen.kt:160` — never.

**Dex** [8]
- `feature/dex/DexScreen.kt:304, :441` — pass `s.id in shinySpecies`; `DetailScreen.kt:289` — already passes `state.inputs.shiny`, now saved; `SpriteViewer.kt:104` — unchanged (opens with the detail's flag).
- `DetailMoves.kt:372`, `CompareScreen.kt:192, :194, :318, :326, :406`, `AbilityPage.kt:51`, `ItemPage.kt:133` — never.

**Everything else — never:** `feature/home/HomeCards.kt:388, :560`, `HomeScreen.kt:371`; `feature/meta/MetaUi.kt:160, :197, :307`, `TournamentScreen.kt:223`, `WatchlistUi.kt:138`; `feature/ranked/MatchLogScreen.kt:312, :488`, `MatchStatsScreen.kt:193`; `feature/speed/SpeedScreen.kt:520, :633, :684, :738`; `feature/drills/DrillsScreen.kt:365`.

---

### Task 1: `TeamSlot` gets `shiny` and `keep` (persistence, backup, history, diff, Showdown text)

**Files:**
- Modify: `main/core/data/TeamsStore.kt` (`TeamSlot`), `main/feature/teams/ShowdownText.kt`, `main/feature/teams/TeamBackup.kt` (`normalizeTeam`, `normalizeOwned`), `main/feature/teams/history/TeamDiff.kt`
- Test: `test/core/data/TeamsStoreCompatTest.kt`, `test/core/data/TeamHistoryStoreTest.kt`, `test/feature/teams/ShowdownTextTest.kt`, `test/feature/teams/TeamBackupTest.kt`, `test/feature/teams/history/TeamDiffTest.kt`, `test/feature/teams/TeamLogicTest.kt`

**Interfaces:**
- Produces (plans 2 and 3 rely on these exact names):
  - `data class TeamSlot(speciesId, ability, item, nature, sp, moves, val shiny: Boolean = false, val keep: Set<Int> = emptySet())` — `keep` holds kept move places, each in `0 until MOVES_PER_SLOT`. Plan 2 owns what Keep means; this task only stores and cleans it.
  - `data class SlotDiff(val index: Int, val speciesId: String, val name: String, val changes: List<Change>, val shiny: Boolean = false)` — `shiny` is the newer slot's flag.
  - Showdown export writes `Shiny: Yes` on its own line right after `Level:` when `shiny`; import sets `shiny = true` for a `Shiny:` line whose value is `yes` (any case), false otherwise. `keep` is never written to Showdown text.
- Unchanged behaviour: `slotWithSpecies` (`TeamLogic.kt:30`) already builds a fresh `TeamSlot`, so Change resets `shiny` and `keep` (ruling); every positional `TeamSlot(...)` with ≤ 6 arguments still compiles.

- [ ] **Step 1: Write the failing tests**

```kotlin
// TeamsStoreCompatTest
@Test fun teamsSavedBeforeShinyAndKeepStillLoad() = runBlocking<Unit> {
    // the same 0.9.0 JSON as teamsSavedBeforeNotesAndFoldersStillLoad
    val slot = TeamsStore(ds).teams.first().teams.single().slots[0]
    assertFalse(slot.shiny); assertEquals(emptySet<Int>(), slot.keep) }
@Test fun shinyAndKeepRoundTrip() = runBlocking<Unit> {
    val t = Team("a", "Rain", listOf(TeamSlot("garchomp", shiny = true, keep = setOf(0, 2))))
    assertTrue(store.update { listOf(t) }); assertEquals(t, store.teams.first().teams.single()) }

// TeamHistoryStoreTest (its history(...) and settle() helpers)
@Test fun versionsKeepShinyAndKeep() // a team whose slot 0 has shiny = true, keep = setOf(3) is recorded; list().last().team equals it

// ShowdownTextTest
@Test fun shinyRoundTripsThroughShowdownText() {
    val slot = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "protect", "rockslide"), shiny = true)
    val text = formatShowdownSet(slot, data)
    assertTrue("Level: 50\nShiny: Yes\nEVs: " in text)
    assertEquals(slot, parseShowdownSet(text, data).slot)
    assertFalse("Shiny" in formatShowdownSet(slot.copy(shiny = false), data))
    assertFalse(parseShowdownSet(text.replace("Shiny: Yes", "Shiny: No"), data).slot!!.shiny) }

// TeamBackupTest
@Test fun shinyAndKeepSurviveBackup() { val t = rain.copy(slots = rain.slots.mapIndexed { i, s -> if (i == 0) s.copy(shiny = true, keep = setOf(1)) else s })
    assertEquals(listOf(t), ok(encodeBackup(listOf(t))).teams) }
@Test fun backupsMadeBeforeShinyStillLoad() { val old = encodeBackup(listOf(rain)).replace(",\"shiny\":false,\"keep\":[]", "")
    assertFalse("shiny" in old); assertEquals(listOf(rain), ok(old).teams) }
@Test fun handEditedKeepIsCleaned() { val text = encodeBackup(listOf(rain.copy(slots = rain.slots.mapIndexed { i, s -> if (i == 0) s.copy(keep = setOf(0, 7, -1)) else s })))
    assertEquals(setOf(0), ok(text).teams.single().slots[0].keep) }

// TeamDiffTest
@Test fun shinyAndKeptMovesAreListed() {
    val a = Team("t", "T", listOf(TeamSlot("garchomp", moves = listOf("earthquake", "protect", null, null))))
    val b = a.copy(slots = listOf(a.slots[0].copy(shiny = true, keep = setOf(1))))
    val d = diffTeams(a, b, data).slots.single()
    assertEquals(listOf(Change(ChangeKind.CHANGED, "shiny", "off → on"), Change(ChangeKind.CHANGED, "kept moves", "none → Protect")), d.changes)
    assertTrue(d.shiny) }

// TeamLogicTest
@Test fun changingSpeciesStartsPlainAndUnlocked() {
    val s = slotWithSpecies(TeamSlot("garchomp", "roughskin", "lifeorb", shiny = true, keep = setOf(0)), data.speciesById.getValue("golurk"))
    assertEquals("lifeorb", s.item); assertFalse(s.shiny); assertEquals(emptySet<Int>(), s.keep) }
```

- [ ] **Step 2: Run, expect compile failures, then FAIL**

Run: `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.data.TeamsStoreCompatTest" --tests "app.pokihelp.core.data.TeamHistoryStoreTest" --tests "app.pokihelp.feature.teams.ShowdownTextTest" --tests "app.pokihelp.feature.teams.TeamBackupTest" --tests "app.pokihelp.feature.teams.history.TeamDiffTest" --tests "app.pokihelp.feature.teams.TeamLogicTest" --console=plain`

- [ ] **Step 3: Implement**

- `TeamSlot`: the two fields last, KDoc line "[shiny]: the user's own Pokémon is shiny. [keep]: move places (0-3) the user locked; tips and Use all leave them alone."
- `normalizeTeam` and `normalizeOwned`: `keep = s.keep.filterTo(HashSet()) { it in 0 until MOVES_PER_SLOT }` beside the existing move-list fix.
- `ShowdownText.kt`: export and import as in Interfaces; update the header comment and the in-loop comment so Shiny is no longer listed as ignored.
- `TeamDiff.kt`, in the same-species branch after the moves: `if (x.shiny != y.shiny) add(Change(CHANGED, "shiny", "${onOff(x.shiny)} → ${onOff(y.shiny)}"))` (`"on"`/`"off"`), then `kept moves` when `x.keep != y.keep`: each side is the move names at its kept places in that slot, joined `", "`, or `"none"`. `SlotDiff(..., shiny = y.shiny)`.

- [ ] **Step 4: Run Step 2, expect PASS; then the whole suite and `assembleDebug`**

`TeamBackupTest.roundTripKeepsEveryField`, `mergeAddsNewSkipsIdenticalAndCopiesClashes` and every `TeamsStoreTest` stay unchanged and green.

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main app/src/test
git commit -m "Teams: shiny and kept moves are saved with each slot, in backups, history and Showdown text"
```

---

### Task 2: The editor shows the Mega its stone makes

**Files:**
- Create: `main/feature/teams/page/SlotLook.kt`
- Modify: `main/feature/teams/TeamEditorViewModel.kt` (`SlotView`, `buildEditorState`), `main/feature/teams/page/PokemonSheet.kt` (header card, ability card), `page/TeamCards.kt` (`SlotCard`, `TeamStrip`), `page/SummaryTab.kt:184`
- Test: `test/feature/teams/page/SlotLookTest.kt` (new)

**Interfaces:**
- Consumes: `battleSpecies(data, slot)` (`TeamLogic.kt:46`), `slotStats(data, slot, species)` (`TeamLogic.kt:37`), `displayName(species)`.
- Produces:
  - `SlotView(..., val form: Species? = null, val megaAbility: Ability? = null)` appended: `form` = `battleSpecies(data, s)` (equals `species` without a usable stone; null for an empty slot); `megaAbility` = the form's `abilities.slot0` ability when `form.isMega`, else null. `stats` becomes `slotStats(data, s, form)`. `abilities` and `learnable` stay the base species' (the base choice is kept for when the stone goes).
  - `data class SlotLook(val name: String, val spriteId: String, val types: List<String>, val shiny: Boolean = false)` and `fun slotLook(view: SlotView, own: Boolean = true): SlotLook?` in `SlotLook.kt`: from `form ?: species`; null for an empty slot. `shiny` stays false here (Task 5 fills it), so Task 5 changes no assertion of this task.
  - `fun megaAbilityLabel(ability: Ability): String` = `"${ability.name} (Mega)"`.

UI (values only, inside existing pieces):
- Sheet header: sprite, title (`displayName(form)`, e.g. "Mega Golurk") and type chips from `slotLook(view)`. "Change …" and "More for …" spoken labels keep the base name.
- Ability card, when `megaAbility != null`: first a locked chip `PixelFilterChip(megaAbilityLabel(it), selected = true, onClick = {}, enabled = false, role = Role.RadioButton)`, then a `body` `onSurfaceVariant` line "Before it Mega Evolves", then today's base chips unchanged.
- Level card: `StatGrid(view.stats, …)` now shows the Mega's stats (no code change past `stats`).
- `TeamCards.kt:177, :207` and `SummaryTab.kt:184`: sprite id and primary type from `slotLook`. Card names keep `displayName(species)` (one word fits the card; the stone tile already sits beside the sprite).

- [ ] **Step 1: Write `SlotLookTest` (failing)**

```kotlin
private val data = RealData.data
private fun view(slot: TeamSlot) = buildEditorState(Team("t", "T", listOf(slot) + List(5) { TeamSlot() }), data).slots[0]
private val golurk = TeamSlot("golurk", "ironfist", "golurkite", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), listOf("highhorsepower", "poltergeist", "drainpunch", "protect"))

@Test fun golurkHoldingGolurkiteShowsMegaGolurk() { val v = view(golurk)
    assertEquals("golurk", v.species!!.id); assertEquals("golurkmega", v.form!!.id)
    assertEquals(SlotLook("Mega Golurk", "golurk-mega", listOf("Ground", "Ghost")), slotLook(v))
    assertEquals("unseenfist", v.megaAbility!!.id); assertEquals("Unseen Fist (Mega)", megaAbilityLabel(v.megaAbility!!))
    assertEquals(statsAt50(Stats(89, 159, 105, 70, 105, 55), golurk.sp, Nature.ADAMANT, data.rules.maxSpPerStat), v.stats)
    assertEquals(listOf("ironfist", "klutz", "noguard"), v.abilities.map { it.id })
    assertEquals("golurk", v.slot.speciesId); assertEquals("ironfist", v.slot.ability) }
@Test fun removingTheStoneSwitchesBack() { val v = view(golurk.copy(item = null))
    assertEquals(SlotLook("Golurk", "golurk", listOf("Ground", "Ghost")), slotLook(v)); assertNull(v.megaAbility)
    assertEquals(slotStats(data, golurk), v.stats) }
@Test fun charizardFollowsTheStoneItHolds() {
    val c = TeamSlot("charizard", "blaze", "charizarditex")
    assertEquals(listOf("Fire", "Dragon"), slotLook(view(c))!!.types); assertEquals("toughclaws", view(c).megaAbility!!.id)
    assertEquals(listOf("Fire", "Flying"), slotLook(view(c.copy(item = "charizarditey")))!!.types) }
@Test fun emptySlotHasNoLook() = assertNull(slotLook(view(TeamSlot())))
```

- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.page.SlotLookTest" --console=plain`

- [ ] **Step 3: Implement `SlotView` fields, `slotLook`, `megaAbilityLabel`, and the sheet/card/summary changes above**

- [ ] **Step 4: Run Step 2, then `TeamEditorViewModelTest`, `TeamPageLogicTest`, `StatGridFitTest` — all green; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main app/src/test
git commit -m "Teams: the sheet, stats, ability and team cards show the Mega its stone makes"
```

---

### Task 3: Stone sanity, the 2+ Megas info line, no grade cost

**Files:**
- Modify: `main/feature/teams/TeamLogic.kt` (add helpers), `main/feature/teams/PickerLogic.kt`, `main/feature/teams/TeamValidation.kt`, `main/feature/teams/TeamEditorViewModel.kt` (`SlotView.stones`, `stoneNote`), `main/feature/teams/page/PokemonSheet.kt` (item field note, `ItemSheet` list), `main/feature/teams/page/SummaryTab.kt` (info line), `main/core/domain/brain/TeamScorer.kt` (`megaPart`), `main/core/domain/brain/Weights.kt` (`MEGA_PENALTY`)
- Test: `test/feature/teams/PickerLogicTest.kt`, `test/feature/teams/TeamLogicTest.kt`, `test/feature/teams/page/SummaryPartTest.kt`, `test/core/domain/brain/TeamScorerTest.kt`

**Interfaces:**
- Consumes: Task 2's `SlotView`; `megaTeamForm`, `battleSpecies`, `megaStones(data)` (`CalcLogic.kt:52`).
- Produces:
  - `fun ownStones(data: GameData, species: Species): Set<String>` (TeamLogic): `megaItem` of every Mega whose `megaTeamForm(data, it) == species.id`.
  - `fun unusableStoneNote(data: GameData, slot: TeamSlot): String?` (TeamLogic): non-null when `slot.item` is a Mega Stone and `battleSpecies(data, slot)` is not a Mega; text `"<Name> can't use <Stone>: it is <Owner>'s Mega Stone."` where Owner is `displayName` of the stone's `megaTeamForm` species.
  - `const val MEGA_INFO = "Only one can Mega Evolve per battle"` and `fun megaInfo(data: GameData, slots: List<TeamSlot>): String?` = `MEGA_INFO` when ≥ 2 slots' `battleSpecies(...)?.isMega == true`, else null (TeamLogic).
  - `internal fun itemsForSlot(items: List<Item>, stones: Set<String>, own: Set<String>, held: String?): List<Item>` (PickerLogic): every non-stone item plus `own` stones plus `held`, in `items` order.
  - `SlotView(..., val stones: Set<String> = emptySet(), val stoneNote: String? = null)` appended, filled by `buildEditorState` from the two helpers.

Wiring: `PokemonSheet` passes `itemsForSlot(state.items, state.megaTypes.keys, view.stones, slot.item)` to `ItemSheet` and shows `view.stoneNote?.let { NoteRow(it) }` right under `ItemField`. `validateTeam` adds `TeamWarning(i, note, SheetField.ITEM)` from `unusableStoneNote` (so Left to do lists it as a break). `SummaryTab` shows `megaInfo(...)` as `ReasonLine(Reason("mega:info", it, 0.0, Tone.INFO))` in its own row directly before the Left-to-do card, never inside the Left-to-do list. `TeamScorer`: delete `megaPart` and its call; delete `MEGA_PENALTY` if nothing else reads it. `Part.MEGA` stays in the enum (`Weights`, `StubTeamBrain` read it). The power part's "the second Mega counts at base stats" stays: it is the stats the team fights with, not a cost (ruling).

- [ ] **Step 1: Write the failing tests and change the pinned one**

```kotlin
// PickerLogicTest
@Test fun golurkIsOfferedOnlyItsOwnStone() { val own = ownStones(data, data.speciesById.getValue("golurk"))
    val ids = itemsForSlot(data.items, megaStones(data), own, held = null).map { it.id }
    assertTrue("golurkite" in ids); assertFalse("garchompite" in ids); assertTrue("leftovers" in ids)
    assertEquals(data.items.count { it.id !in megaStones(data) } + 1, ids.size) }
@Test fun garchompIsOfferedBothOwnStones() = assertEquals(setOf("garchompite", "garchompitez"), ownStones(data, data.speciesById.getValue("garchomp")))
@Test fun aHeldForeignStoneStaysInTheList() = assertTrue("golurkite" in itemsForSlot(data.items, megaStones(data), emptySet(), "golurkite").map { it.id })

// TeamLogicTest
@Test fun aStoneTheNewPokemonCantUseIsWarned() { val s = TeamSlot("garchomp", "roughskin", "golurkite")
    assertEquals("Garchomp can't use Golurkite: it is Golurk's Mega Stone.", unusableStoneNote(data, s))
    assertTrue(validateTeam(Team("t", "T", listOf(s)), data).any { it.field == SheetField.ITEM && it.text == unusableStoneNote(data, s) })
    assertNull(unusableStoneNote(data, s.copy(item = "garchompite"))); assertNull(unusableStoneNote(data, s.copy(item = "lifeorb"))) }
@Test fun twoMegasAreNeverAProblem() {
    val slots = listOf(TeamSlot("golurk", "ironfist", "golurkite", moves = listOf("highhorsepower", null, null, null)),
        TeamSlot("garchomp", "roughskin", "garchompite", moves = listOf("earthquake", null, null, null))) + List(4) { TeamSlot() }
    assertTrue(validateTeam(Team("t", "T", slots), data).none { "Mega" in it.text })
    assertTrue(leftToDo(data, teamRoster(data).mapTo(HashSet()) { it.id }, slots).none { "Mega" in it.label })
    assertEquals(MEGA_INFO, megaInfo(data, slots)); assertNull(megaInfo(data, slots.take(1))) }

// TeamScorerTest: aSecondMegaStoneIsPenalised -> aSecondMegaStoneCostsNothing (same team as today)
assertTrue(s.parts.none { it.part == Part.MEGA })
assertTrue(s.parts.flatMap { it.reasons }.none { "Mega Evolve" in it.text })
```

- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.PickerLogicTest" --tests "app.pokihelp.feature.teams.TeamLogicTest" --tests "app.pokihelp.core.domain.brain.TeamScorerTest" --console=plain`

- [ ] **Step 3: Implement the helpers, the wiring and the scorer change**

- [ ] **Step 4: Run Step 2 plus `SummaryPartTest`, `StubTeamBrainTest`, `NotInChampionsItemsTest`, `TeamPageLogicTest` — green; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** (body names `TeamScorerTest.aSecondMegaStoneIsPenalised` → `aSecondMegaStoneCostsNothing`, changed on purpose: spec 20 builder check)

```powershell
git add -- app/src/main app/src/test
git commit -m "Teams: only a Pokemon's own stones offered, unusable stones warned, two Megas cost nothing"
```

---

### Task 4: "Open calc" keeps the Mega, all 4 moves and shiny

**Files:**
- Modify: `main/feature/calc/CalcLogic.kt` (`Side`, `withSpecies`), `main/feature/calc/CalcSets.kt`, `main/feature/teams/TeamLogic.kt` (delete `slotToCalcSide`), `main/ui/PokiHelpAppUi.kt:559` (and its import at `:158`), `main/feature/calc/CalcPickers.kt` (`MovePickerSheet`), `main/feature/calc/CalcScreen.kt:271` (passes `setMoves`), `main/feature/calc/CalcCards.kt:192`
- Test: `test/feature/teams/TeamToCalcTest.kt`, `test/feature/calc/CalcViewModelTest.kt` (import only), new `test/feature/calc/CalcHandOffTest.kt`

**Interfaces:**
- Consumes: Task 1 `TeamSlot.shiny`.
- Produces:
  - `Side(..., val shiny: Boolean = false, val setMoves: List<String> = emptyList())` appended. `withSpecies` resets both.
  - `calcSideFromSlot` (unchanged signature) sets `shiny = false, setMoves = emptyList()` in its copy, so the Meta set, pasted sets and Counters never carry shiny.
  - `fun calcAttackerFromSlot(data: GameData, slot: TeamSlot): Side?` (CalcSets.kt) = `calcSideFromSlot(data, slot)` when its species is in `attackerRoster(data, calcRoster(data))`, copied with `intimidate = false` (the old hand-off's rule), `shiny = slot.shiny`, `setMoves = slot.moves.filterNotNull()`; else null.
  - `slotToCalcSide` is deleted; `PokiHelpAppUi` calls `calcAttackerFromSlot(it, slot)`, same snackbar when null.
  - `internal fun movePickerGroups(moves: List<MoveOption>, setMoves: List<String>): Pair<List<MoveOption>, List<MoveOption>>` = (the set's moves in set order, the rest in today's order). `MovePickerSheet(..., setMoves: List<String> = emptyList())` shows the first group under a `caption` heading "This set" when non-empty, then the rest. Unsupported moves keep today's dim row.
  - `internal fun shownShiny(side: CalcSide, s: Side): Boolean = side == CalcSide.ATTACKER && s.shiny`; `SpeciesRow` takes `shiny: Boolean` and passes it to `SpriteDisc`.

- [ ] **Step 1: Write the failing tests and move the pinned ones**

```kotlin
// CalcHandOffTest
private val golurk = TeamSlot("golurk", "ironfist", "golurkite", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), listOf("highhorsepower", "poltergeist", "drainpunch", "protect"), shiny = true)
@Test fun openCalcCarriesTheMegaAllFourMovesAndShiny() { val s = calcAttackerFromSlot(data, golurk)!!
    assertEquals("golurkmega", s.speciesId); assertEquals("golurkite", s.item); assertNull(s.ability)
    assertEquals(listOf("highhorsepower", "poltergeist", "drainpunch", "protect"), s.setMoves)
    assertEquals("highhorsepower", s.moveId); assertTrue(s.shiny); assertFalse(s.intimidate) }
@Test fun pastedAndMetaSetsAreNeverShiny() { assertFalse(calcSideFromSlot(data, golurk)!!.shiny)
    assertEquals(emptyList<String>(), calcSideFromSlot(data, golurk, base = calcAttackerFromSlot(data, golurk))!!.setMoves) }
@Test fun aNewSpeciesDropsShinyAndTheSet() { val s = withSpecies(calcAttackerFromSlot(data, golurk)!!, data.speciesById.getValue("garchomp"), data)
    assertFalse(s.shiny); assertEquals(emptyList<String>(), s.setMoves) }
@Test fun onlyTheAttackerCardIsShiny() { val s = calcAttackerFromSlot(data, golurk)!!
    assertTrue(shownShiny(CalcSide.ATTACKER, s)); assertFalse(shownShiny(CalcSide.DEFENDER, s)) }
@Test fun theSetsMovesComeFirst() { /* movePickerGroups(moveOptions(data, golurkmega), s.setMoves).first.map { it.move.id } == the 4 ids */ }
@Test fun theTeamPageUsesTheMegaHandOff() { val src = File("src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt").readText()
    assertTrue("calcAttackerFromSlot(" in src); assertFalse("slotToCalcSide" in src) }
```
Plus in `CalcViewModelTest`, beside the existing hand-off test: `vm.onAttackerSide(calcAttackerFromSlot(data, golurk)!!)`, then `vm.state.value!!.attacker.species.id == "golurkmega"` and `vm.state.value!!.inputs.attacker.setMoves.size == 4`.

`TeamToCalcTest`: every `slotToCalcSide(` becomes `calcAttackerFromSlot(`; `itemsCarryOverButNotMegaStonesAndEmptySlotIsNull` → `megaStoneMakesTheMegaAndEmptySlotIsNull`: `chomp.copy(item = "garchompite")` gives `speciesId == "garchompmega"` and `item == "garchompite"`; the other three lines stay. `CalcViewModelTest` swaps its import and call only.

- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.calc.CalcHandOffTest" --tests "app.pokihelp.feature.teams.TeamToCalcTest" --tests "app.pokihelp.feature.calc.CalcViewModelTest" --console=plain`

- [ ] **Step 3: Implement** (the calc's damage maths is not touched; `LastCalc` and saved calcs read older JSON through the defaults)

- [ ] **Step 4: Run Step 2 plus `CalcPolishTest` and `app.pokihelp.feature.calc.*` — green; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** (body: `slotToCalcSide` deleted with it; `TeamToCalcTest.itemsCarryOverButNotMegaStonesAndEmptySlotIsNull` → `megaStoneMakesTheMegaAndEmptySlotIsNull` on purpose, spec 19)

```powershell
git add -- app/src/main app/src/test
git commit -m "Calc: Open calc from a team keeps the Mega, all four moves and shiny"
```

---

### Task 5: Shiny on the team page (toggle, sheet, cards, tabs)

**Files:**
- Modify: `ds/art/WardekoIcons.kt` (one grid), `ds/art/AppIcons.kt` (`IconMeaning.Shiny`), `main/feature/teams/TeamEditorViewModel.kt` (`onShiny`), `main/feature/teams/page/SlotLook.kt`, `page/TeamPage.kt` (provide `LocalSlotShiny`), `page/PokemonSheet.kt`, `page/TeamCards.kt`, `page/SummaryTab.kt`, `page/TypeTiles.kt`, `page/DefenseTab.kt`, `page/OffenseTab.kt`, `page/DamageTab.kt`, `page/SpeedTab.kt`
- Test: `test/core/designsystem/art/WardekoIconsTest.kt`, `test/feature/teams/page/SlotLookTest.kt`, `test/feature/teams/TeamEditorViewModelTest.kt`

**Interfaces:**
- Consumes: Task 1 `TeamSlot.shiny`; Task 2 `SlotLook`, `slotLook`.
- Produces:
  - `IconMeaning.Shiny` (KDoc "Mark: the user's own Pokémon is shiny."), `gridFor(Shiny) = "mark-shiny"`. Drawn with `appIconVector(IconMeaning.Shiny)` in buttons and `AppIcon(IconMeaning.Shiny, …)` elsewhere. Tasks 7 and 8 use it.
  - `TeamEditorActions.onShiny(slot: Int, on: Boolean) {}`; the view model's `editSlot(slot) { if (it.speciesId == null) it else it.copy(shiny = on) }` (recorded for Undo like every edit).
  - `slotLook(view, own)` (Task 2's signature) now sets `shiny = own && view.slot.shiny`.
  - `val LocalSlotShiny = compositionLocalOf<(Int?) -> Boolean> { { false } }` in `SlotLook.kt`; `TeamPage` provides `{ i -> i != null && state.team.slots.getOrNull(i)?.shiny == true }` around its tabs.
  - `MemberRow(form, note, value, icon, tone, spoken, shiny: Boolean = false)`; `DamageTab.Choice(label, species, shiny: Boolean, onClick)`.

The grid (same keys, palette and 1-px outline rule as the design grids; a big four-point star and a small one, gold with a light-gold highlight; checked: every opaque edge pixel is `o`):
```
............o...
...........ogo..
..........ooyoo.
.....o...oggyggo
....ogo...oogoo.
....oyo....ogo..
....oyo.....o...
...ogygo........
.oogyyggoo......
oggggyggggo.....
.oogggggoo......
...ogggo........
....ogo.........
....ogo.........
....ogo.........
.....o..........
```

Sheet header (own sets only): `PixelIconButton(appIconVector(IconMeaning.Shiny), "Shiny", { actions.onShiny(index, !slot.shiny) }, selected = slot.shiny)` placed in the header row just before the More button. Selected = gold tile with `SelectedEdge`; TalkBack hears "Shiny, selected". A foe's set (`own = false`) has no toggle and never draws shiny. Every team-page sprite listed under "Team page" in the inventory passes its flag.

- [ ] **Step 1: Write the failing tests and change the pinned icon counts**

```kotlin
// WardekoIconsTest: twentyEightDesignGridsPlusRegulation -> designGridsRegulationAndShiny
assertEquals(30, WardekoIcons.grids.size); assertTrue("tool-regulation" in WardekoIcons.grids); assertTrue("mark-shiny" in WardekoIcons.grids)
// everyGridIsDistinct: 29 -> 30. New:
@Test fun shinyMarkUsesTheDesignPaletteAndOutline() // keys ⊆ {o,g,y}; the same 1-px outline loop as regulationUsesTheDesignPaletteAndOutline

// SlotLookTest
@Test fun aShinySlotLooksShinyOnlyWhenItIsOurs() { val v = view(golurk.copy(shiny = true))
    assertTrue(slotLook(v)!!.shiny); assertFalse(slotLook(v, own = false)!!.shiny)
    assertEquals("golurk-mega", slotLook(v)!!.spriteId) }

// TeamEditorViewModelTest (its existing store/saver fixture)
@Test fun shinyToggleIsSavedAndUndone() = runBlocking {
    // slot 0 holds garchomp; vm.onShiny(0, true) -> the saved team's slots[0].shiny is true and the Ready state's slots[0].slot.shiny is true
    // vm.onUndo() -> false in both; vm.onShiny(1, true) on an empty slot changes nothing
}
```

- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.WardekoIconsTest" --tests "app.pokihelp.feature.teams.page.SlotLookTest" --tests "app.pokihelp.feature.teams.TeamEditorViewModelTest" --console=plain`

- [ ] **Step 3: Implement the icon, `onShiny`, the toggle, `LocalSlotShiny` and the team-page sites**

- [ ] **Step 4: Run Step 2, then `app.pokihelp.core.designsystem.art.*` (`AppIconsTest`, `ArtPreviewTest` unchanged and green) and `TeamPageLogicTest`; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit** (body: `WardekoIconsTest.twentyEightDesignGridsPlusRegulation` → `designGridsRegulationAndShiny` and `everyGridIsDistinct` 29 → 30, on purpose: our shiny mark)

```powershell
git add -- app/src/main app/src/test
git commit -m "Teams: a shiny toggle in the sheet header; every team-page sprite of a shiny slot is shiny"
```

---

### Task 6: Shiny on the other own-team surfaces (Teams list, Home, history, Best 6, Weakness, planner, tracker, share card, team sheet)

**Files:**
- Modify: `ds/components/TeamCard.kt` (`TeamMember`), `main/feature/teams/TeamsScreen.kt` (`teamListItems`), `main/feature/home/HomeCards.kt:278`, `main/feature/teams/history/TeamDiffScreen.kt`, `main/feature/teams/brainui/BestSixScreen.kt`, `main/feature/teams/weakness/WeaknessScreen.kt`, `main/feature/battle/PlannerScreen.kt`, `main/feature/tracker/TrackerScreen.kt`, `TrackerMons.kt`, `TrackerMatchups.kt`, `main/feature/teams/share/ShareCardRenderer.kt`, `main/feature/export/SheetRenderer.kt`, `main/feature/export/TeamSheetScreen.kt` (passes the shiny ids)
- Test: `test/feature/teams/TeamsMenuTest.kt` (or the file that already tests `teamListItems`), new `test/feature/teams/share/ShinySpritesTest.kt`

**Interfaces:**
- Consumes: Task 1 `TeamSlot.shiny`, `SlotDiff.shiny`.
- Produces:
  - `data class TeamMember(val spriteId: String?, val primaryType: String, val name: String, val shiny: Boolean = false)`; `teamListItems` passes `s.shiny`.
  - `internal fun shareSpriteUrls(spriteId: String, shiny: Boolean): List<String>` = `[Sprites.gen5(spriteId, shiny)] + (Sprites.home(spriteId, shiny) if Sprites.hasHome(spriteId))`; `loadSprite(context, spriteId, shiny)` tries them in that order (today's gen5-missing check kept).
  - `internal fun sheetSpriteSets(shiny: Boolean): List<SpriteSet>` = `[Gen5Shiny, HomeShiny]` or `[Gen5, Home]`; `loadSheetSprites(store, ids, shinyIds: Set<String> = emptySet())`.
  - Per-site sources exactly as the inventory's "Other team screens" and "Battle, prep, tracker" blocks.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun teamListItemsCarryShiny() { val t = Team("a", "Rain", listOf(TeamSlot("garchomp", shiny = true), TeamSlot("golurk")))
    assertEquals(listOf(true, false), teamListItems(listOf(t), data).single().members.take(2).map { it.shiny }) }
@Test fun shareCardAsksForTheShinyFiles() { assertTrue(shareSpriteUrls("garchomp", true).all { "-shiny/" in it })
    assertTrue(shareSpriteUrls("garchomp", false).none { "shiny" in it }) }
@Test fun teamSheetReadsTheShinySets() { assertEquals(listOf(SpriteSet.Gen5Shiny, SpriteSet.HomeShiny), sheetSpriteSets(true))
    assertEquals(listOf(SpriteSet.Gen5, SpriteSet.Home), sheetSpriteSets(false)) }
```

- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.teams.share.ShinySpritesTest" --tests "app.pokihelp.feature.teams.TeamsMenuTest" --console=plain`

- [ ] **Step 3: Implement each site** (opponent sprites on the same screens stay as they are)

- [ ] **Step 4: Run Step 2, then `BattleLogicTest` and `app.pokihelp.feature.tracker.*` — unchanged and green; then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main app/src/test
git commit -m "Teams: the Teams list, Home, history, planner, tracker, share card and team sheet draw shiny slots shiny"
```

---

### Task 7: My Pokémon remembers shiny

**Files:**
- Modify: `main/core/data/Owned.kt` (`OwnedEntry`), `main/feature/collection/CollectionLogic.kt`, `CollectionViewModel.kt`, `CollectionScreen.kt` (`:158`, `:193`, `:266`), `OwnedBuildScreen.kt:109`, `ds/components/PokemonListRow.kt`
- Test: `test/feature/collection/CollectionLogicTest.kt`, `test/core/data/CollectionStoreTest.kt`, `test/feature/teams/TeamBackupTest.kt`

**Interfaces:**
- Consumes: Task 1 `TeamSlot.shiny`, `TeamSlot.keep`; Task 5 `IconMeaning.Shiny`.
- Produces:
  - `data class OwnedEntry(val speciesId: String, val builds: List<OwnedBuild> = emptyList(), val addedAt: Long = 0L, val shiny: Boolean = false)`.
  - `fun setOwnedShiny(entries: List<OwnedEntry>, key: String, on: Boolean): List<OwnedEntry>` (no-op for a key not owned); `CollectionViewModel.setShiny(key: String, on: Boolean)`.
  - `upsertBuild` stores the build's slot with `keep = emptySet()` (locks belong to a team, ruling) and sets the entry's `shiny = true` when the build's slot is shiny (never clears it); `hasBuild` compares slots ignoring `keep`. So "Save to My Pokémon" and "Add from my teams" carry shiny.
  - `PokemonListRow(..., shiny: Boolean = false)`: passes it to `SpriteSlot`; the spoken row adds ", shiny" after the name (before ", owned").

UI: the entry sheet's title row (`CollectionScreen.kt:193`) gets the same `PixelIconButton(appIconVector(IconMeaning.Shiny), "Shiny", …, selected = e.shiny)` as the team sheet. The owned list row, the Usable Megas row and the entry sheet sprite draw `e.shiny`; the build screen draws `build.slot.shiny`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// CollectionLogicTest
@Test fun shinyIsToggledOnTheEntry() { val e = listOf(OwnedEntry("garchomp"))
    assertTrue(setOwnedShiny(e, "garchomp", true).single().shiny); assertEquals(e, setOwnedShiny(e, "golurk", true)) }
@Test fun savingAShinySlotMarksTheEntryShinyAndDropsLocks() {
    val out = upsertBuild(emptyList(), "garchomp", OwnedBuild("b", slot = TeamSlot("garchomp", item = "lifeorb", shiny = true, keep = setOf(0))), 1L)
    assertTrue(out.single().shiny); assertTrue(out.single().builds.single().slot.shiny); assertEquals(emptySet<Int>(), out.single().builds.single().slot.keep)
    assertTrue(hasBuild(out, "garchomp", TeamSlot("garchomp", item = "lifeorb", shiny = true, keep = setOf(2)))) }
@Test fun addFromTeamsCarriesShiny() // a team slot with shiny = true: the new entry and its build are shiny

// CollectionStoreTest
@Test fun ownedSavedBeforeShinyStillLoads() // raw owned_json without "shiny" (and builds' slots without shiny/keep) decodes with false / empty

// TeamBackupTest
@Test fun ownedShinySurvivesBackup() // an OwnedEntry with shiny = true and a shiny build round-trips through encodeBackup/decodeBackup
```

- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.collection.CollectionLogicTest" --tests "app.pokihelp.core.data.CollectionStoreTest" --tests "app.pokihelp.feature.teams.TeamBackupTest" --console=plain`

- [ ] **Step 3: Implement**

- [ ] **Step 4: Run Step 2 plus `CollectionViewModelsTest`, `BulkAddLogicTest`, `RowPlacementTest` (unchanged); then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main app/src/test
git commit -m "My Pokemon: a shiny mark per Pokemon, carried by saved builds and backups"
```

---

### Task 8: The Dex remembers shiny species

**Files:**
- Modify: `main/core/data/Preferences.kt`, `main/feature/teams/BackupExtras.kt`, `main/feature/dex/DetailViewModel.kt`, `DetailScreen.kt` (VM wiring at `:137`, chip `:336-338` and corner mark `:296` use the Shiny icon), `DexScreen.kt` (`:144` collect, `:304`, `:441`)
- Test: `test/feature/dex/DetailViewModelTest.kt`, `test/feature/teams/BackupExtrasTest.kt`, `test/core/data/PreferencesHomeTest.kt`

**Interfaces:**
- Consumes: Task 7 `PokemonListRow(shiny)`; Task 5 `IconMeaning.Shiny`.
- Produces:
  - `Preferences`: key `stringSetPreferencesKey("shiny_species")`; `val shinySpecies: Flow<Set<String>>`; `suspend fun setShinySpecies(id: String, on: Boolean)` (same shape as `setFavorite`). Keys are the Dex row's species id as shown (a Mega's own row has its own mark).
  - `SettingsBackup(settings, favorites, savedCalcs, val shinySpecies: Set<String> = emptySet())`; `restore(favorites, settings, shinySpecies: Set<String> = emptySet())` adds them; `SettingsAdded(favorites, settings, val shiny: Int = 0)`.
  - `BackupExtras(..., val shinySpecies: Set<String> = emptySet())`, its own key `"shinySpecies"` (written only when non-empty), `PART_LIMITS["shinySpecies"] = 5_000`, read and restored with the favourites (restore message "N shiny marks").
  - `DetailViewModel(..., liveDetails, shinySpecies: Flow<Set<String>> = flowOf(emptySet()), setShiny: suspend (String, Boolean) -> Unit = { _, _ -> })`: each emission sets `inputs.shiny = inputs.speciesId in ids`; `onShiny(on)` edits at once and saves; `onForm(id)` takes that form's saved flag.

- [ ] **Step 1: Write the failing tests**

```kotlin
// DetailViewModelTest
@Test fun shinyIsRememberedPerSpecies() = runTest {
    // shiny = MutableStateFlow(setOf("garchomp")); vm for "garchomp" starts with state.inputs.shiny == true
    // vm.onShiny(false) -> setShiny called with ("garchomp", false); vm.onForm("garchompmega") -> inputs.shiny == false (its own mark)
}
// BackupExtrasTest
@Test fun shinySpeciesRoundTrip() { val e = BackupExtras(shinySpecies = setOf("garchomp", "golurk"))
    assertEquals(e.shinySpecies, decodeExtras(JsonObject(encodeExtras(e))).extras.shinySpecies) }
@Test fun backupsWithoutShinySpeciesStillRestore() = assertEquals(emptySet<String>(), decodeExtras(JsonObject(encodeExtras(BackupExtras(favorites = setOf("x"))))).extras.shinySpecies)
// PreferencesHomeTest
@Test fun shinySpeciesAreSavedBackedUpAndMerged() // setShinySpecies("garchomp", true); backup()!!.shinySpecies == setOf("garchomp"); restore(emptySet(), emptyMap(), setOf("golurk"))!!.shiny == 1; shinySpecies.first() == both
```

- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "app.pokihelp.feature.dex.DetailViewModelTest" --tests "app.pokihelp.feature.teams.BackupExtrasTest" --tests "app.pokihelp.core.data.PreferencesHomeTest" --console=plain`

- [ ] **Step 3: Implement** (the Dex list rows pass `s.id in shinySpecies`; the chip's leading icon and the hero's corner mark become `AppIcon(IconMeaning.Shiny, null, size = Dense.glyph)` / `Dense.glyphButton`)

- [ ] **Step 4: Run Step 2 plus `LiveUsageScreensTest`, `DexListLogicTest`, `SpriteViewerTest`, `TeamBackupFlowTest` (unchanged); then the whole suite and `assembleDebug`**

- [ ] **Step 5: Commit**

```powershell
git add -- app/src/main app/src/test
git commit -m "Dex: the shiny toggle is saved per species, shown in the list and kept in backups"
```

---

### Task 9: Full gate and the plan-3 pictures

**Files:** none changed unless the gate finds a problem (fix it in the task that owns the file, as a new commit).

- [ ] **Step 1: Run the full gate on `redesign` after all merges**

Run: `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain`
Expected: every test passes (list the tests added and the ones changed on purpose); debug APK builds; lint shows no new error or warning against the current baseline (a new warning is fixed, not suppressed).

- [ ] **Step 2: Check the guards**

`git diff <redesign before Task 1> -- app/src/test` shows no change to the guard tests in Global Constraints, and `LiveEverywhereTest` is untouched by this plan. Every test this plan changes on purpose appears in exactly one commit body: `TeamScorerTest.aSecondMegaStoneIsPenalised` (Task 3), `TeamToCalcTest.itemsCarryOverButNotMegaStonesAndEmptySlotIsNull` (Task 4), `WardekoIconsTest.twentyEightDesignGridsPlusRegulation` and `everyGridIsDistinct` (Task 5).

- [ ] **Step 3: Take the pictures on the emulator**

1. `adb install -r app\build\outputs\apk\debug\app-debug.apk`; `adb shell am start -n app.pokihelp/.MainActivity`.
2. Paste a team with Golurk @ Golurkite (Ironfist, 4 moves), Garchomp @ Garchompite and a "Shiny: Yes" set; open it.
3. Capture to `<scratchpad>\p3\`: the Golurk sheet (Mega Golurk sprite, Ground/Ghost, locked "Unseen Fist (Mega)", Mega stats); the team cards with the 2-Mega info line on Summary; the shiny toggle on and the shiny cards and strip; the calc after "Open calc" (Mega Golurk, shiny, the move picker's "This set"); the Teams list; My Pokémon with a shiny entry; a Dex page reopened with shiny still on. Light and dark for the sheet; one 360 dp at 1.3× text for the sheet header (`adb shell wm density …`, `settings put system font_scale 1.3`).
4. Reset every setting changed above.

- [ ] **Step 4: Report** to the controller: what changed, tests added and changed on purpose (per task), test and lint counts, the pictures, and any inventory site left unchanged with its reason (e.g. `TrackerMatchups.kt:176`). Do not claim a picture that was not taken. (The spec's stop rule runs after plans 1–3 are all merged.)
