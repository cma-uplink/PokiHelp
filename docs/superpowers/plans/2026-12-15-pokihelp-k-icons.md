# Plan: K-icons, our own HD type symbols (Release K, feature 7)

1. `core/designsystem/art/TypeIcons.kt`: 18 symbols as geometry, painted by `StatusArt.paint` on the 16, 24 and 32 grids.
   `TypeIcon` draws one at a whole-number scale and is always decorative.
2. `TypeChip`: the symbol before the name, left out when the name would not fit beside it. `TypeChipFlow` replaces the
   `FlowRow` around chips: it shows every symbol, or none when they would add a line, so no row grows taller.
3. `TypePickerSheet` tiles: symbol before the name; the check moves to the corner badge the type chart already uses.
4. Type chart: symbol over the abbreviation on both axes, and over the name in the picker tiles.
5. Stat tiers: symbols in every row or in none, when the widest chip pair fits the name column with them.
6. Tests: ink ring, margins, size, contrast, distinct silhouettes, chip fit, the flow rule; preview sheets in
   `app/build/art-preview/type-*.png`.
