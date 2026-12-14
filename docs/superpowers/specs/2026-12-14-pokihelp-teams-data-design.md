# Teams data: notes, folders, share, backup, incoming pastes

Release C, branch c-teams. Extends My Teams; no new dependencies.

## 1. Notes and folders
- `Team` gains `note: String = ""` and `folder: String? = null`. Defaults mean teams saved by older versions decode unchanged
  (the store already uses `ignoreUnknownKeys`, so older versions also read new teams).
- Note: a multi-line field, first card on the editor's Overview tab, capped at 1000 characters, saved like every other edit.
- Folders are derived from teams: a folder exists while a team is in it. No separate folder list.
  - Create: "Move" on a team opens a sheet listing folders, "No folder", and a "New folder" name field.
  - Rename: renames the folder on every team in it (renaming onto an existing name merges the two).
  - Delete: moves its teams to "No folder". Teams are never deleted with a folder.
  - Folder names are trimmed, non-blank, at most 40 characters.
- List: named folders A to Z, then "No folder". Group headers appear only when at least one folder exists.
- List-side changes also amend the TeamSaver's pending copies, so an unsaved editor copy can't undo a move.

## 2. Share as text
Editor button "Share as text": `ACTION_SEND`, `text/plain`, the Showdown text, subject = team name, via the system chooser.

## 3. Backup and restore (Teams screen)
- "Back up" writes one JSON file through `ACTION_CREATE_DOCUMENT` (no storage permission):
  `{"format":"pokihelp-teams-backup","version":1,"teams":[...]}`. Includes unsaved editor copies.
- "Restore" opens any file via `ACTION_OPEN_DOCUMENT` and validates it:
  over 5 MB, not JSON, wrong `format`, missing `version` or `teams` -> "This file isn't a PokiHelp teams backup.";
  `version` newer than 1 -> "made by a newer PokiHelp"; each team decodes on its own, unreadable ones are skipped and counted;
  slots are padded or cut to 6 and moves to 4, notes and names capped. No crash on any input.
- Merge (never deletes or changes an existing team; restored teams go after the existing ones):
  - same id and identical content -> skipped ("already here");
  - same id, different content -> added as a copy with a new id (and "copy" name if the name is taken);
  - new id -> added as is.

## 4. Incoming shares and pokepast.es links
- Manifest: `ACTION_SEND text/plain` and `ACTION_VIEW https://pokepast.es/*` on MainActivity, `launchMode="singleTask"`
  so shares land in the one PokiHelp window and arrive through `onNewIntent` when it is running.
- MainActivity puts the incoming text into `AppContainer.incoming` (cold start and `onNewIntent`). Extras are read defensively.
- Classification (pure): blank -> not a team; over 20,000 characters -> too long; parses as a Showdown team -> team;
  contains a pokepast.es paste link -> link; else "This isn't a Showdown team".
- Link: only host `pokepast.es` (any case, optional `www.`), id of letters and digits; fetched as `https://pokepast.es/<id>/raw`
  with the app's OkHttp on the IO dispatcher, response capped at 100 KB. Loading state; offline and not-found errors with Retry.
- Preview sheet: team name, the Pokémon found, the import notes; Import saves a new team on top and opens it, Cancel drops it.

## Tests
Backward-compatible loading, backup round trip and validation, merge rules, incoming classification, pokepast.es URL parsing,
folder operations.
