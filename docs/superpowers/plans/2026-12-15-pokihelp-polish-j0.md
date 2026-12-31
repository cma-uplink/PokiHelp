# Release J polish, J0: shared parts (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-polish-j-design.md`, section 3 and the J0 row of section 2.

1. `Status.TOXIC` ("Badly poisoned") in `core/domain/damage/Damage.kt`, plus `Status.poisoned`; the calc's poison checks
   (Merciless, Toxic Boost, Barb Barrage, Venoshock, Facade) use it. Shared-file edit: J1 cannot add a status otherwise.
2. `core/domain/StatusRules.kt`: `blockReason(status, types, ability)`. Tests first.
3. `core/domain/MetaSpeed.kt`: `outspeedShare(speed, doubles, data, usage, top)`, using `parseSpread` and `statsAt50`. Tests first.
4. Single-set Showdown helpers in `feature/teams/ShowdownText.kt` (a parser exists, so no `ShowdownSet.kt`):
   `parseShowdownSet`, `formatShowdownSet`; `formatShowdownTeam` reuses the latter. Tests first.
5. `core/designsystem/art/StatusIcons.kt`: six HD glyphs on the 32 grid via `StatusArt.paint`, fixed colour and word,
   `StatusIcon` composable (untinted). Raster tests and a preview sheet.
6. `core/designsystem/art/OwnSprites.kt` (`forId` returns null) and `SpriteSlot` drawing it when the gen5 file is missing.
7. `core/designsystem/components/HelpButton.kt` (`HelpTopic`, `HelpButton`, HD "?" glyph) and `TypePickerSheet.kt`
   (`TypePickerSheet`, `TypeFilterButton`, pure `toggleType` / `typeFilterLabel` with tests).
8. Build and test, commit, report.
