# Team page: interfaces after T0 and its review

Changed after the review (2026-12-15): `DamagePair` names its foe, each foe part carries its own foes, tabs get `updating`, `SummaryTab` gets the whole analysis, the runner owns a cache, `TeamWarning` names a field, `isUnfinished` takes the `SlotView`.

Spec: `docs/superpowers/specs/2026-12-15-team-page-design.md`. This is what T1 (a to e) builds on. All page code is in `app/src/main/java/app/pokihelp/feature/teams/page/`; its tests are in the same package under `app/src/test`.

## How it flows
1. `TeamEditorViewModel` holds the team, undo, saving, the open `tab`, the foes and the Damage `pair`. Every edit goes through `TeamEditorActions`.
2. It feeds an `AnalysisInput` (data, slots, format, brain, foes, pair) to `AnalysisRunner`.
3. The runner works out one part per tab on a background thread, the open tab first, and sends a `TeamAnalysis` after each. A newer input cancels the run. Old parts stay until their replacement is ready; `pending` names them, and the tab gets `updating = true`. A part that throws lands in `failed` and the page says so.
4. `TeamPage` draws the bar, the cards, the tabs and the open tab. It owns every sheet.

Only `pair` changed: only Damage runs again. Anything else changed: all parts run, 100 ms after the last edit.

## Rules
- A part is a data class plus one pure function in `XxxPart.kt`. No Compose, no Android, no view model. Call the existing logic; add no type or damage rules.
- **`TeamAnalysis.input` is ahead of the parts.** It is the newest input, while a pending part is still the old answer. A tab never reads `input`: the foes, the pair and the format come from its own part.
- A tab is one composable in `XxxTab.kt`. It gets its part and callbacks, and reads nothing else that another tab also shows. If it needs a new number, add a field to the part.
- Judge foes only through `cache.foes(input)` (that is `foeThreats`, built once per list): a top foe has its most used real set, as in the counter finder, or the set the player changed (`Foes.edits`). Who wins a pair is asked only through `judge` (`PairDuel.kt`), in `broughtField`: the weather and terrain the two bring. Show a hit's `catch` words ("charges first") and `hitNote` ("at 47% HP") with its numbers.
- Work per member and foe goes through `cache.pair(member, foe.slot, doubles) { ... }`, so an edit only redoes the Pokémon that changed. All callers must store the same kind of result. Today that is one `Judged`. The cache is the runner's: no globals.
- An ability nobody chose counts as none (`battleAbility` is null), unless the Pokémon has only one. The calc still has to count one: `assumedAbilities(data, slots)` gives the sentence to show wherever damage is shown.
- Call `checkCancel()` between units of work (per foe, per member).
- A tab emits blocks into the page's column: 12dp gaps and side padding are already there. Do not scroll vertically inside a tab.
- New view model tests give stores `io = Dispatchers.Unconfined`, and wait for a state instead of a time.

## Who owns what
| Step | Files it may change freely | Signature to keep |
|---|---|---|
| T1a Summary, Left to do | `SummaryPart.kt`, `SummaryTab.kt`, `brainui/EditorBrainOverview.kt` | `summaryPart(input, checkCancel): SummaryPart` |
| T1b Defense, Offense | `DefensePart.kt`, `DefenseTab.kt`, `OffensePart.kt`, `OffenseTab.kt` | `defensePart(input): DefensePart`, `offensePart(input): OffensePart` |
| T1c Threats, Damage, any team | `ThreatsPart.kt`, `ThreatsTab.kt`, `DamagePart.kt`, `DamageTab.kt`, a new `FoesControl.kt` | `threatsPart(input, cache, checkCancel)`, `damagePart(input, cache, checkCancel)`, `foeThreats(data, foes)`, `topFoe(data, top, id)` |
| T1d Speed, stats | `SpeedPart.kt`, `SpeedTab.kt`, `StatGrid.kt` | `speedPart(input, cache): SpeedPart` |
| T1e Picker, team lists | `PokemonPicker.kt`, new picker logic, the pipeline and its data file | `PokemonPicker(roster, owned, data, slots, index, brain, sources, onPick, onDismiss)`; orders in `PickerSorts.kt`, tournament teams only through `PickerTournaments.kt` |

Shared files: `TeamAnalysis.kt`, `TeamPage.kt`, `TeamEditorScreen.kt`, `TeamEditorViewModel.kt`, `TeamMenu.kt`. Change only the line your tab needs (in `TeamPage.kt` that is your branch of `OpenTab`), and list it in your report.

## The types
```kotlin
enum class TeamTab { SUMMARY, DEFENSE, OFFENSE, THREATS, SPEED, DAMAGE }

sealed interface Foes {
    data class Top(val ids: List<String>, val label: String?, val usage: UsageFormat?, edits) // label null = sample teams
    data class Team(val name: String, val slots: List<TeamSlot>, edits)   // its own sets are used
    val edits: Map<String, TeamSlot>                               // sets changed on Damage, by Foe.key
}
data class Foe(val species: Species, val threat: Threat, val fromUsage: Boolean, val slot: TeamSlot, val key: String, val edited: Boolean)
// key: the species id in the top list, the slot ("0" to "5") in a team
data class Conditions(weather, terrain, crit, helpingHand, screens) // null weather or terrain = what the two bring
data class DamagePair(val mine: Int = 0, val foe: String? = null, val conditions: Conditions)  // slot index, Foe.key (null = the first foe)
data class AnalysisInput(data, rosterIds, slots, doubles, brain, foes, pair, brainPending) // brainPending: the first brain is on its way
data class TeamAnalysis(input, summary, defense, offense, threats, speed, damage, pending, failed)

data class SummaryPart(val score: TeamScore?, val jobs: List<Job>, val todo: List<Todo>, val brainPending: Boolean) // pending: show the skeleton, not "unavailable"
data class DefensePart(val types: List<DefenseTile>, val noAbility: List<String>) // open types first; a tile holds every member's multiplier
data class OffensePart(val types: List<OffenseTile>, val guessed: List<String>)   // gaps first; a tile holds every member's best move
data class ThreatRow(val foe: String, val species: Species, val answers: Int, val best: Duelist) { val level: ThreatLevel } // foe = Foe.key
data class ThreatsPart(val foes: Foes, val hasTeam: Boolean, val rows: List<ThreatRow>)  // unanswered first
data class SpeedPart(val foes: Foes, val members: List<SpeedMember>, val lines: List<SpeedLine>) // speedOrder(lines, switches) sorts them
data class DamagePart(foes, pair, doubles, members: List<DamageMember>, list: List<Foe>, mine: DamageMember?, foe: Foe?, setNote, duel: DamageDuel?, assumed)
data class TeamWarning(val slot: Int?, val text: String, val field: SheetField?, val jump: Int?)
enum class SheetField { ABILITY, ITEM, NATURE, MOVES, STAT_POINTS }

class AnalysisCache { fun foes(input): List<Foe>; fun <T : Any> pair(member, foe, doubles, work): T }

SummaryTab(analysis, data, state, actions, nav, onEdit, onTab)
DefenseTab(part, updating, onOpenWeakness)      OffenseTab(part, updating)
ThreatsTab(part, updating, onOpen)              SpeedTab(part, updating, level, maxSp, switches, onSwitches, onEdit)
DamageTab(part, updating, page, data, mostUsed, nav, act: DamageActions)
FoesControl(data, foes, tournament, choices: FoeChoices) // TeamPage draws it above Threats, Speed and Damage
UpdatingText(updating)                          // beside a tab's title; shows after 300 ms
```

## Hooks that wait for T1
- **T1a:** `SummaryTab` gets the whole `TeamAnalysis`. Write the headlines from its `defense`, `offense` and `threats` parts (null until ready) and open them with `onTab`. Do not work threats out again in `summaryPart`. Done: `headlines(analysis)` reads `ThreatsPart.foes`, `hasTeam`, `rows` and each row's `level`. `teamJobs` and `leftToDo` are pure functions T2a can compare before and after; the brain's fixes are worked out only when a Fix button is tapped (`Fixes`). The brain's own threat line uses tournament teams and says so (`brainThreatsLabel`). `onEdit(slot, field)` opens a slot: ITEM, NATURE and MOVES open their picker, ABILITY and STAT_POINTS scroll into view. A `TeamWarning` has the `jump` slot and the `field`. `validateTeam` does not list a missing item, nature or Stat Points yet.
- **T1c, done:** the view model owns the pair: `onFoe(key)`, `onMine(slot)`, `onConditions(value)`, read as `pair`. `onFoeSet(key, set)` changes a foe's set for Threats, Speed and Damage until the foes change. A part must return the pair it was asked for: the page shows a skeleton until its member and foe match the view model's. The foes are the top `TOP_THREATS` (20), or one team from `FoesControl`.
- **T1c, b6-plans:** `duelJudge` in `PairDuel.kt` is the one place to swap in the brain's turn-by-turn `Duel`.
- **T1d:** `speedPart` gets the cache: take the foes from `cache.foes(input)`. The switches (Tailwind, Trick Room, weather, Scarf) can be the tab's own state if the part gives raw Speeds.
- **T1e:** `TeamPage` opens the picker for an empty card and for "Change", then goes on to the Pokémon sheet.
- **T2a (Fix it, Before and after):** edits all pass `TeamEditorViewModel.edit`, and `onReplaceTeam` applies a whole team as one undo step. `onSwap` and `onPutBack` work on the team as it is then; use them, not a copy the page holds.

## Where today's content went (spec section 7)
| Today | Now |
|---|---|
| Slot editor, item and nature pickers, SP sliders, tips, stats | `PokemonSheet` (tap a card) |
| My builds, Optimize SP, Vs the meta, Remove | `PokemonSheet`, its More button |
| Grade, checklist, fixes, rule breaks, Suggest a Pokémon | Summary; the fixes for coverage gaps are on Offense, for weak types behind a Defense tile |
| Weakness list; who walls it and the whole-Dex filter | Defense; a row opens the weakness screen as before |
| Coverage gaps | Offense |
| Meta threats | Threats; a row opens Damage for that pair |
| Counters | Threats and Damage; "Any other Pokémon" in the foe list opens the counter finder |
| Battle plan, Meta check, Team sheet, Track a battle, Match stats | Menu, Tools |
| Undo | Bar |
| Redo, rename, share, notes, history, folder, print, delete | Menu |

`TeamPageLogicTest.everythingTheOldEditorHeldIsInAMenu` checks the menus.
