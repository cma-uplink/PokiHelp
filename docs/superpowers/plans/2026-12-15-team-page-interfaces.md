# Team page: interfaces after T0

Spec: `docs/superpowers/specs/2026-12-15-team-page-design.md`. This is what T1 (a to e) builds on. All page code is in `app/src/main/java/app/pokihelp/feature/teams/page/`; its tests are in the same package under `app/src/test`.

## How it flows
1. `TeamEditorViewModel` holds the team, undo, saving, the open `tab`, the foes and the Damage pair. Every edit goes through `TeamEditorActions`.
2. It feeds an `AnalysisInput` (data, slots, format, brain, foes, pair) to `AnalysisRunner`.
3. The runner works out one part per tab on a background thread, the open tab first, and sends a `TeamAnalysis` after each. A newer input cancels the run. Old parts stay until their replacement is ready; `pending` names them. A part that throws lands in `failed` and the page says so.
4. `TeamPage` draws the bar, the cards, the tabs and the open tab. It owns every sheet.

Only `pair` changed: only Damage runs again. Anything else changed: all parts run, 100 ms after the last edit.

## Rules
- A part is a data class plus one pure function in `XxxPart.kt`. No Compose, no Android, no view model. Call the existing logic; add no type or damage rules.
- A tab is one composable in `XxxTab.kt`. It gets its part and callbacks, and reads nothing else that another tab also shows. If it needs a new number, add a field to the part.
- Judge foes only through `foeThreats`: a top foe has its most used real set, as in the counter finder. `bestHit` ranks a move that charges or fails when hit (`Hit.catch`) below every hit that lands now; show the catch words when it is all there is.
- Call `checkCancel()` between units of work (per foe, per member).
- A tab emits blocks into the page's column: 12dp gaps and side padding are already there. Do not scroll vertically inside a tab.
- New view model tests give stores `io = Dispatchers.Unconfined`, and wait for a state instead of a time.

## Who owns what
| Step | Files it may change freely | Signature to keep |
|---|---|---|
| T1a Summary, Left to do | `SummaryPart.kt`, `SummaryTab.kt`, `brainui/EditorBrainOverview.kt` | `summaryPart(input, checkCancel): SummaryPart` |
| T1b Defense, Offense | `DefensePart.kt`, `DefenseTab.kt`, `OffensePart.kt`, `OffenseTab.kt` | `defensePart(input): DefensePart`, `offensePart(input): OffensePart` |
| T1c Threats, Damage, any team | `ThreatsPart.kt`, `ThreatsTab.kt`, `DamagePart.kt`, `DamageTab.kt`, a new `FoesControl.kt` | `threatsPart(input, checkCancel)`, `damagePart(input, checkCancel)`, `foeThreats(data, foes)` |
| T1d Speed, stats | `SpeedPart.kt`, `SpeedTab.kt`, `StatGrid.kt` | `speedPart(input): SpeedPart` |
| T1e Picker, team lists | `PokemonPicker.kt`, new picker logic, the pipeline and its data file | `PokemonPicker(roster, owned, onPick, onDismiss)`; new parameters get defaults |

Shared files: `TeamAnalysis.kt`, `TeamPage.kt`, `TeamEditorScreen.kt`, `TeamEditorViewModel.kt`, `TeamMenu.kt`. Change only the line your tab needs (in `TeamPage.kt` that is your branch of `OpenTab`), and list it in your report.

## The types
```kotlin
enum class TeamTab { SUMMARY, DEFENSE, OFFENSE, THREATS, SPEED, DAMAGE }

sealed interface Foes {
    data class Top(val ids: List<String>, val label: String?, val usage: UsageFormat?) // label null = sample teams
    data class Team(val name: String, val slots: List<TeamSlot>)   // its own sets are used
}
data class Foe(val species: Species, val threat: Threat, val fromUsage: Boolean) // foeThreats(data, foes)
data class DamagePair(val mine: Int = 0, val foe: Int = 0)         // slot index, position in foeThreats()
data class AnalysisInput(data, rosterIds, slots, doubles, brain, foes, pair)
data class TeamAnalysis(input, summary, defense, offense, threats, speed, damage, pending, failed)

data class SummaryPart(val overview: BrainOverview?, val warnings: List<TeamWarning>)
data class DefensePart(val types: List<TypeCoverage>)
data class OffensePart(val types: List<OffenseCoverage>)
data class ThreatsPart(val rows: List<ThreatSummary>)              // row position = DamagePair.foe
data class SpeedPart(val members: List<SpeedMember>)
data class DamagePart(val foes: List<Species>, val foeIndex: Int, val foeSide: Side?, val rows: List<CounterRow>, val setNote: String?)
```

## Hooks that wait for T1
- **T1a:** `onEdit(slot, field)` in `SummaryTab` opens a slot. With a `SheetField` (ITEM, NATURE, MOVES) that part's picker opens at once. Empty slots open the Pokémon picker. The headline rows need `onTab`, which `OpenTab` already has. A picked Pokémon starts with no ability unless it has only one; `validateTeam` lists that, but not a missing item, nature or Stat Points yet. Add values to `SheetField` for ability and Stat Points if a jump there is wanted.
- **T1c:** `TeamEditorViewModel.onFoes(Foes.Team?)` switches the foes for Threats, Speed and Damage; null is the top list. No control calls it yet. `DamagePair.mine` is carried but not read yet: today's Damage shows the foe against all six. The top list is 12 long in `MetaRepository.threatIds` and Threats shows `MAX_META_THREATS` (6); the spec wants 20.
- **T1c, speed:** six foes take about 200 ms on a busy PC (Summary 40 to 80 ms, Damage 25 ms, the others under 5 ms). Twenty foes on a mid-range phone will miss the 300 ms target as it stands. Keep results per member and foe, so an edit only redoes the member that changed.
- **T1d:** `input.foes` is in `speedPart`'s input already. The switches (Tailwind, Trick Room, weather, Scarf) can be the tab's own state if the part gives raw Speeds.
- **T1e:** `TeamPage` opens the picker for an empty card and for "Change", then goes on to the Pokémon sheet.
- **T2a (Fix it, Before and after):** edits all pass `TeamEditorViewModel.edit`, and `onReplaceTeam` applies a whole team as one undo step.

## Where today's content went (spec section 7)
| Today | Now |
|---|---|
| Slot editor, item and nature pickers, SP sliders, tips, stats | `PokemonSheet` (tap a card) |
| My builds, Optimize SP, Vs the meta, Remove | `PokemonSheet`, its More button |
| Grade, checklist, fixes, rule breaks, Suggest a Pokémon | Summary |
| Weakness list; who walls it and the whole-Dex filter | Defense; a row opens the weakness screen as before |
| Coverage gaps | Offense |
| Meta threats | Threats; a row opens Damage |
| Counters | Damage shows its rows; "Change its set" opens the counter finder |
| Battle plan, Meta check, Team sheet, Track a battle, Match stats | Menu, Tools |
| Undo | Bar |
| Redo, rename, share, notes, history, folder, print, delete | Menu |

`TeamPageLogicTest.everythingTheOldEditorHeldIsInAMenu` checks the menus.
