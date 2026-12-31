# PokiHelp pro tools PT9 (team sheet and cheat sheet): implementation plan

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` sections 4.3 (P10), 4.5 (PT9 row), 8.0, 8.8, 10
(Export), 11.1 (PT9), 14. Branch `pt9-export` from `pt0-scaffold`. Files: `feature/export/*` only.

FileProvider: already registered (`feature/teams/share/ShareFileProvider`, authority `${applicationId}.share`,
`cache/shared/`). PT9 reuses it through `shareTeamCard`, so the manifest and `res/xml` are not touched.

## Tasks (TDD)
1. `CheatSheet.kt` (pure): `sheetMembers(team, data, full)` (open vs full fields); `speedTiers(team, data, threats)`
   (mine at their speed, Scarf when held; top 20 threats at top-spread speed plus a Scarf row when Scarf share >= 15%;
   sorted fastest first; Tailwind x2); `keyCalcs(team, data, threats, calc, doubles)` (best hit both ways on the top 8);
   `calcNote(calc)` says the numbers are quick estimates while `MassCalcs.create()` is the stub. `CheatSheetTest`.
2. `SheetLayout.kt` (pure): A4 595 x 842 pt, 36 pt margins; page 1 header + 2 x 3 blocks, page 2 speed tiers (left
   column) and key calcs (right column) + footer; every line wraps (reusing the share card's `wrap`/`capLines`) and is
   capped to its box, so nothing leaves the margins. `SheetLayoutTest` (six long names, long moves, full sheet).
3. `SheetRenderer.kt` (Android, thin): Inter / Departure Mono paints as the measure; draws a `SheetPage` on a Canvas;
   `PdfDocument` writer; page-1 PNG at 2 px per pt; offline gen5 sprites from `SpriteStore` at a whole-number scale with
   `isFilterBitmap = false` (HOME file smooth as a fallback, else name only).
4. `TeamSheetScreen.kt`: options (SegmentedControl Open/Full, SwitchRow cheat page, Name on sheet), preview, "Save PDF"
   (CreateDocument pdf) and "Image" (ActionSheet: Save image / Share image). Honesty note while the calc is the stub.
5. CHANGELOG line; flip `SHEET_READY` in the last commit.
