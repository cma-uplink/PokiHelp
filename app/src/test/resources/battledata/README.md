Real responses from the Pokémon Champions Battle Data API (https://championsbattledata.com/api_guide), recorded 2026-12-21 for BattleDataTest only. Battle data provided by Pokémon Champions Battle Data.

Trimmed to keep them small, and re-serialized with spaces after `:` and `,`:

- `rankings-doubles.json`: `GET /api/rankings?format=Doubles`, first 30 of 288 entries.
- `battle-doubles-garchomp.json`: `GET /api/battle/Doubles/garchomp`, first 4 rows per category.
- `battle-singles-garchomp.json`: `GET /api/battle/Singles/garchomp`, first 4 rows per category.
- `live-doubles-top20.json` (local only, in .gitignore: their terms allow a cache, not a dump; tests that read it skip it when it is missing): recorded 2026-12-28 for LiveBrainFixture (Best 6 and Build around on real ladder data): the first 60 of 288 Doubles rankings and the top 20's first rows per category (8 moves, 8 items, 2 abilities, 2 natures, 1 Stat Point spread, 10 teammates), unused fields left out.

Their API rules forbid mirrors and dumps: never copy these into app assets or data-pipeline.
