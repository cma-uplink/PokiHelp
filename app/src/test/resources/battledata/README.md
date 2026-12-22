Real responses from the Pokémon Champions Battle Data API (https://championsbattledata.com/api_guide), recorded 2026-12-21 for BattleDataTest only. Battle data provided by Pokémon Champions Battle Data.

Trimmed to keep them small, and re-serialized with spaces after `:` and `,`:

- `rankings-doubles.json`: `GET /api/rankings?format=Doubles`, first 30 of 288 entries.
- `battle-doubles-garchomp.json`: `GET /api/battle/Doubles/garchomp`, first 4 rows per category.
- `battle-singles-garchomp.json`: `GET /api/battle/Singles/garchomp`, first 4 rows per category.

Their API rules forbid mirrors and dumps: never copy these into app assets or data-pipeline.
