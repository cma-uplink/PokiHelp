# Team brain SP1: My Pokémon (plan)

Branch `tb1-owned`, from `brain`. Spec sections 6.1-6.9. Flag `COLLECTION_READY` flips in the last commit.

## Tasks
1. Pure logic, test first:
   - `feature/collection/CollectionLogic.kt`: entry order, toggle/remove, builds (add, update, delete, undo), blank build,
     add from teams (+ message), restore merge `mergeOwned`, progress (count of roster, builds, not in data, Megas you can
     use, in teams but not marked, by type).
   - `feature/collection/BulkAddLogic.kt`: `applyTicks(entries, ticked, now)`, change count, removal summary, rows filter.
   - `feature/collection/BuildEdits.kt`: one-slot edits with the team editor's rules (ability, item, nature, SP, moves).
   - `feature/dex/DexListLogic.kt`: `DexFilters.ownedOnly`, `dexRows(..., owned)`, `legalSpecies` keeps `ownedKey in owned`.
   - `feature/teams/TeamBackup.kt`: `encodeBackup(teams, owned)`, `BackupRead.Ok.owned`, restore message with owned counts.
2. View models: `CollectionViewModel` (state, strong picks via `brainHub`, actions), `BulkAddViewModel`, `OwnedBuildViewModel`.
   `TeamsViewModel.backupJson`/`restoreBackup` carry the collection.
3. UI: `CollectionScreen` (Pokémon | Progress tabs, sheet, confirm, local snackbar), `BulkAddScreen`, `OwnedBuildScreen`,
   `OwnedToggleButton`, `OwnedBuildActions`, `CollectionIcons` (box, boxChecked); Dex Owned chip, By matchup chip, badge,
   empty state; `SpeciesSheet` "My Pokémon" chip.
4. CHANGELOG line, flag on, report.
