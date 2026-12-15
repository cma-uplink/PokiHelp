# PT4 plan: battle tracker, Bo3 notes, set predictions, turn ideas

Files: `feature/tracker/*` and `core/designsystem/art/TrackerIcons.kt` only (spec 4.5).

1. `TrackerModel.kt`: `TrackerSession`, `GameLog`, `Ref`, sealed `LoggedEvent` (move, switch, HP, item, ability, Mega, status,
   stage, field), `FieldKey` with durations; append / next turn / undo on the session.
2. `TrackerLogic.kt`: `readSession` replays the log into the current game's Pokémon, field and turn plus per-opponent
   observations (pasted facts, then every game of the set): `Order` pairs per turn, `NotChoiceLocked`, `ItemTaken` and
   `MegaElsewhere` broadcasts, `TookHit`/`DealtHit` from HP after hits; `aimOf` for move targets.
3. `TrackerText.kt`: guess lines with percent and a "how sure" word, live-calc and idea lines, Bo3 fact lines,
   `matchRecordOf`, `pasteTheirTeam`.
4. `TrackerStore.kt`: DataStore `tracker`, key `session_json`.
5. `TrackerViewModel.kt`: session as the single source, saved after every change; beliefs = prior + fold on
   `Dispatchers.Default` with `mapLatest` (cancellable, cached prefix); live matchups; turn ideas only when opened; brain plan.
6. UI: `TrackerScreen.kt` (set up, preview, battle), `TrackerCards.kt` (active cards, live calcs, turn ideas, log bar),
   `TrackerSheets.kt` (Move, Item, Ability, Switch, Fainted, Field, End game, Paste).
7. Tests: `TrackerLogicTest`, `TrackerViewModelTest`. Flip `TRACKER_READY` last.
