# Team brain SP6: team versions (undo, redo, history, diff)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-team-brain-design.md` section 10. Branch `tb6-versions`. Flag `HISTORY_READY`.

## Steps (TDD: test first for each pure piece)
1. `feature/teams/history/TeamUndo.kt`: 50-step in-memory stack, 1000 ms coalescing by key, new edit clears redo.
   Test: `TeamUndoTest` (coalescing, redo cleared, cap, key change splits, null key never merges).
2. `core/data/TeamHistoryStore.kt`: DataStore `team_history`, key `h_<teamId>`, JSON array of `TeamVersion`, each
   decoded on its own. Cap 40 unnamed + every named (max 20 named). Debounced `onEdited` (4 s, app scope), `onOpened`,
   `restore`, `rename`, orphan prune on first teams read (skipped on a read error or unreadable teams).
   Safety: a key that is not a JSON array is moved aside to `bad_h_<teamId>` before a fresh list is written; a corrupt
   file is reset by a corruption handler (history only, teams live in another file); every read/write failure is caught.
   Test: `TeamHistoryStoreTest` (append/cap/named kept/bad entry/corrupt key kept aside/corrupt file/orphan prune/
   debounce with a virtual-time scope/identical team not appended/restore sequence/IO failures never throw).
3. `feature/teams/history/TeamDiff.kt`: `diffTeams(a, b, data): TeamDiff` and the one-line summary; `timeLabel`.
   Test: `TeamDiffTest`, `TimeLabelTest`.
4. `core/designsystem/art/HistoryIcons.kt`: undo/redo arrows on the HD 32 grid via `PixelIconsHd.colourise`.
5. UI: `EditorHistoryBar`, `HistoryScreen` (+ `HistoryViewModel`), `TeamDiffScreen` (+ brain score line).
6. `AppContainer.kt` one line: `teamHistory = TeamHistoryStore(...)`.
7. CHANGELOG line, flag `HISTORY_READY = true`.
