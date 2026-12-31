# PT1: meta data pipeline (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` sections 2, 5.1, 7, 10, 13, 14.

## Files (all new, `data-pipeline/src/meta/`)
- `types.ts`: the 5.1 shapes (`UsageFile`, `TournamentFile`, `TeamSlot`...).
- `http.ts`: `httpGet` (User-Agent, 120 s timeout, 2 retries 30 s apart on network errors and 5xx) and `fetchText`.
- `smogon.ts`: pure parsers: `toID`, stats index, month listing, usage and leads tables, format choice, chaos entry to `UsageMon`.
- `build-usage.ts`: `buildUsage(fetchText, champions, oldVersion, now)` plus the script entry.
- `limitless.ts`: `regulationOf`, tournament pick, decklist to validated `TourTeam`, SP fill, `Pacer` (7 s gap, RateLimit, 429, 40-call cap).
- `build-tournaments.ts`: `buildTournaments(pacer, champions, usage, oldVersion, now)` plus the script entry.
- `validate-meta.ts`: `usageProblems`, `tournamentProblems` (schema, shares 0..1, ranks, ids, 600 KB cap) and `writeIfChanged`.

## Tests (`data-pipeline/test/meta-*.test.ts`, no network)
Fixtures under `test/fixtures/meta/` trimmed from real downloads, player names removed. Cover spec 7.5: toID, share maths,
`nothing`/`""`, Mega `base`, month/format choice with fallback and `bo3` skipped, trend nulls and `regChanges`, prev
usage/rank, size cap, regulation detection (the five names), team validation and SP fill, pacing with a fake clock, and
same input -> same bytes.

## Workflow
`.github/workflows/meta.yml`: same pinned actions as `data.yml`; usage on `0 7 1-5 * *` and `0 7 * * 1`, tournaments on
`30 7 * * 1`, `workflow_dispatch` with a choice; `npm ci`, `npm test`, build, commit "Refresh meta data" when changed.

## Order
types -> smogon + tests -> build-usage + tests -> limitless + tests -> build-tournaments -> validate -> workflow -> real
run -> report.
