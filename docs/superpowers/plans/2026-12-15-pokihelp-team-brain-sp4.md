# Team brain SP4 (`tb4-editor`): plan

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-team-brain-design.md` section 8 (B5-B9). Hooks H6-H10, flag
`EDITOR_BRAIN_READY`. Only files in `feature/teams/brainui/` (not `BrainUi.kt`) and their tests change, plus one
CHANGELOG line.

## Files
| File | What |
|---|---|
| `EditorBrainLogic.kt` | Pure Kotlin: `Load`, grade view, part highlights, check status tone, fix titles and labels, `applyFix` / `applySuggestion` (validate against the current team, then call `TeamEditorActions`), slot tips model, move merge for "Use all", suggested item rows and the Item Clause line, number formats |
| `EditorBrainViewModel.kt` | One per team (`brain-<team>-<data version>`): `setSlots`, `combine(brains, slots.debounce(250))` shared, `mapLatest` + `withContext(Default)` per result (overview, tips, items, gaps), errors to `Load.Failed`, a short-lived message line; `rememberEditorBrain()` |
| `EditorBrainOverview.kt` | H6: Team grade card (grade square, headline, strongest/weakest), checklist rows with Fix sheet, Score details |
| `SlotTipsCard.kt` | H7: collapsed "n tips for X's job on this team"; moves, ability, nature, SP with Use buttons |
| `SuggestPokemon.kt` | H8: "Suggest a Pokémon" button and the "Suggested for slot n" sheet |
| `SuggestedItems.kt` | H9: up to 3 item rows and the Item Clause line |
| `BestSixViewModel.kt`, `BestSixScreen.kt` | H10: states Idle / Running(progress) / Done / Failed, cancel, rebuild options, save as new team |

## Tests (StubTeamBrain or fakes, `RealData.data`)
- `EditorBrainLogicTest`: grade view (full, partial), highlights, status tone, fix labels/titles, applyFix calls the
  right action and refuses stale fixes, tips model, move merge, item rows hide taken items and fill the Item Clause text.
- `EditorBrainViewModelTest`: one run for a burst of edits (debounce), a newer team cancels the stale run, a throwing
  brain gives `Failed`.
- `BestSixViewModelTest`: idle, running with progress, done, cancelled, save writes a team with no clause warnings.

## Order
Logic + tests, VM + tests, the four editor hooks, Best 6, flag flip + CHANGELOG last.
