# J3: Stat tiers polish (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-polish-j-design.md` section 6 and bug B3. Owns `feature/speed/*`.

1. Logic (`SpeedLogic.kt`, tests first in `SpeedLogicTest`):
   - `weatherRush(species, weather)`: any of its abilities doubles Speed in the weather (`doublesSpeedIn`).
   - `statRow(..., weather)`: Spe rows double in their weather, like Tailwind (raw stays for the small number).
   - The pin gets its own weather ability automatically; weather now applies in both modes.
   - `SpeedEntry.Tier.diff` = pinned value minus the row's largest benchmark.
   - `SpeedUiState.meta` = `MetaSpeed.outspeedShare` for the pin (All Pokémon, Spe), its own modifiers only, no Tailwind.
   - `metaSpeedText(share, trickRoom)`: "Outspeeds 71% of the top 50" / Trick Room "Moves first vs 29% of the top 50".
2. ViewModel: `onTypes(set)`, `onWeather(w)`, usage and app-wide format flows; re-pinning keeps the pin's SP, nature and modifiers.
3. Screen:
   - Type row -> `TypeFilterButton` + `TypePickerSheet` (max 2).
   - Field chips (Sun, Rain, Sand, Snow, Tailwind, Trick Room) in a wrapping row; Your Pokémon chips (Choice Scarf, Paralysis, stage -1/+1/+2) when pinned.
   - Tap a row: Pokémon page (B3). Long-press: pin as You. Team rows tap to open too.
   - Slim pinned row in the list; compact "You" difference column (+12 / -5, HD arrows, green ahead / red behind, Tie).
   - Slim sticky summary with the meta line; Adjust sheet keeps SP/nature, shows the source line; two buttons, not three.
   - `HelpButton` with a plain topic.
4. One-line route arg in `PokiHelpAppUi.kt` (`onOpenPokemon`), flagged in the report.
