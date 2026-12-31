# PokiHelp Part 3a: 14-bit component set and app shell (Steps 2 and 3)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the 14-bit component set (handoff §1 "Reusable components") with placeholder pixel art, show it in a debug-only design gallery, then restyle the app shell (handoff §2: top app bar and bottom navigation bar). Behaviour, navigation, data, view models and game logic do not change.

**Architecture:**
- Step 1 (theme) is built separately from `.superpowers/sdd/part3-14bit/step1-contract.md`. This plan treats every name in that contract as existing: `PokiFonts`, `PokiTypography` / `LocalPokiTypography` / `MaterialTheme.pokiType`, `PokiExtendedColors` / `MaterialTheme.pokiColors`, `HpBarColors`, `PokiTypeColors` (with `rim`), `MoveCategoryColors.OnTile`, `PixelCornerShape` / `PixelShapes` (`c2`, `c4`, `c6`, `c8`, `c8Top`, `c8Bottom`), `Modifier.pixelBorder` / `hardShadow` / `pixelBevel` / `pixelSurface`, `rememberPixelPressed`, `PokiMotion`, `rememberReducedMotion()`, `pixelScale(targetDp, density, artPx)`. `PokiHelpTheme(darkTheme, content)` has no `dynamicColor` parameter.
- All placeholder pixel art lives in one package, `core/designsystem/art/`. Each asset is a grid of characters turned into an `ImageVector` made of whole-pixel rects. Each vector's `name` is the exact name from the pixel art list. Real art replaces the grids (or the property bodies) in that package only; no call site changes.
- Components are stateless composables in `core/designsystem/components/`, one file each. Every file has an `internal @Composable fun <Name>Samples()` that shows rest / pressed / disabled / selected states where they mean something. The file's light and dark `@Preview`s and the debug gallery both call it.
- Existing component APIs that screens call keep their signatures (`SectionCard`, `TypeChip`, `SegmentedControl`, `StatBar`, `UsageBar`, `SpSlider`, `WeaknessGroup`, `KoVerdictBadge`, `SpriteDisc`, `SkeletonBlock`, `EmptyState`). Screens keep compiling and pick up the new look. They are fully restyled in Steps 4–7.
- The debug gallery is an activity in `app/src/debug/`, so it never ships in release. The controller launches it with `adb shell am start` and screenshots each section next to `design/14bit/tokens.png` and `components_*.png`.

**Tech stack:** Kotlin 2.5, Compose BOM 2026.12.00 (Compose 1.13.1, Material 3 1.5.0), Navigation Compose 2.10.2, DataStore, Coil 3, JUnit 4. All already in `gradle/libs.versions.toml`.

**Spec:** `docs/pokihelp-14bit-handoff.md` (binding; wins over older docs and `design/` PNGs on visuals) and `docs/pokihelp-14bit-pixel-art-list.md`. Mocks: `design/14bit/components_light.png`, `components_dark.png`, `pixel-art_light.png` / `_dark.png`, `tokens.png`, `home_light.png` / `home_dark.png` (shell). Step 1 API: `.superpowers/sdd/part3-14bit/step1-contract.md`.

## Global Constraints

- No new library dependencies. If a step seems to need one, stop and ask the user (handoff: "Ask me before adding any dependency not listed above").
- No Hilt, no Room, no dynamic color. Manual wiring through `AppContainer` / `LocalAppContainer` as today.
- Visual rules (handoff §1), copied verbatim:
  - Stepped corners only: c2 chips and tiles ≤ 32dp, c4 buttons/fields/cells/icon buttons, c6 cards and panels, c8 hero (bottom only), sheets (top only), banner. Never `RoundedCornerShape`, `CircleShape` or blurred elevation in new code.
  - Border 2dp in `outline`. Hard shadow 4dp/4dp for cards, primary and secondary buttons, the swap button; 2dp/2dp for chips, segmented controls, icon buttons, search, the selected nav tile and small badges. Shadow color `shadow` for controls, `cardShadow` for cards.
  - Bevel inset 2dp, `bevelHi` top/left, `bevelLo` bottom/right, raised surfaces only. Pressed: translate by the shadow offset, shadow 0, bevel inverted. Disabled: shadow 0, bevel off, 45% opacity. Selected: gold `primaryContainer` fill with ink label; item cards get a 2dp `primary` border.
  - Bars: square ends, 2dp border, fill in 6dp blocks with 2dp gaps; track heights stat 12dp, usage 10dp, SP slider 16dp; slider thumb 20×36dp raised block. SP gain segment is `success`.
  - Dashed separators: 2dp dashes in `outlineVariant`.
- Type rules: Silkscreen only at 16/24/32/48sp, Departure Mono only at 22/44sp, never other or fractional sizes. Use the `MaterialTheme.pokiType` styles; never `.copy(fontSize = …)` a Silkscreen or Departure Mono style. Silkscreen text is shown upper-case through `PixelText` (Task 2), which keeps the normal-case string for TalkBack.
- Pixel art scales by whole numbers only: `k = pixelScale(targetDp, density, artPx)`, centred. Icons are 16×16 (1× = 16dp inline, 2× = 32dp in the nav bar, top bar and hero actions). Bitto is 24×24. Raster pixel art uses `FilterQuality.None`.
- Accessibility (hard rules): WCAG AA; 48dp touch targets (the visible tile may be 40–44dp inside a 48dp target); body ≥ 14sp, nothing functional under 12sp; every status is an icon plus a word; `contentDescription` on icon-only buttons; every animation has a reduced-motion version (`rememberReducedMotion()`).
- Never invent game data. Preview and gallery samples use handoff §5 values (Garchomp, Rillaboom 63.8%, "Rain Balance" score 89, Earthquake → Incineroar 46.5–55.4%). The trend chart specimen is labelled "Style specimen. Not data." like the mock.
- Disclaimer text stays exact: "Not affiliated with Nintendo, Game Freak, Creatures Inc., or The Pokémon Company."
- Version stays `0.4.0`. No push, no tags, no release build, no signing.
- Local environment: the controller gives local JDK/SDK paths in each dispatch. Steps write `JAVA_HOME=$JDK17`. Emulator: the existing AVD `cma_16` only; never create, modify, wipe or delete AVDs. You may install and uninstall `app.pokihelp`. Screenshots go to the executor's scratchpad (`<scratchpad>` below).
- Git: branch `part3-14bit-restyle` (check with `git branch --show-current`). Commit messages are plain English and end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Each task runs `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug` from the repo root (Git Bash) before committing. All existing unit tests must keep passing; do not edit existing assertions.
- Before Task 1, confirm Step 1 is merged: `grep -rn "fun Modifier.pixelSurface\|object PixelShapes\|val MaterialTheme.pokiType\|fun rememberReducedMotion\|fun pixelScale" app/src/main/java`. Open `PixelModifiers.kt` (or wherever `pixelSurface` and `rememberPixelPressed` live) and use their real signatures. This plan assumes `rememberPixelPressed(interactionSource: MutableInteractionSource): Boolean` returns the displayed pressed state. If it returns something else (for example a `State<Boolean>` or a press fraction), adapt only the one line in `PixelSurface` (Task 2) that reads it.

## Task order and parallelism

| Task | Step | Runs after | Can run in parallel with | Files it owns |
|---|---|---|---|---|
| 1 Pixel art placeholders | 2 | Step 1 | — | `core/designsystem/art/*`, `components/PixelImage.kt` |
| 2 Controls | 2 | 1 | 3, 4 | `components/PixelText.kt`, `PixelSurface.kt`, `PixelButton.kt`, `PixelFilterChip.kt`, `TypeChip.kt`, `SegmentedControl.kt`, `PixelTabRow.kt`, `PixelSearchBar.kt`, `SectionCard.kt` |
| 3 Data components and badge text | 2 | 1 | 2, 4 | `components/BlockBar.kt`, `StatBar.kt`, `UsageBar.kt`, `SpSlider.kt`, `WeaknessGroup.kt`, `KoVerdictBadge.kt`, `ThreatMatrixCell.kt`, `CalcResultCard.kt`, `TrendChart.kt`, `core/domain/damage/KoChance.kt`, `feature/calc/CalcResultCard.kt`, their tests |
| 4 Containers, rows and sprite slot | 2 | 1 | 2, 3 | `components/SpriteSlot.kt`, `SpriteDisc.kt`, `PokemonListRow.kt`, `MoveRow.kt`, `DashedDivider.kt`, `TeamCard.kt`, `PixelBottomSheet.kt`, `PixelSnackbar.kt`, `SkeletonBlock.kt`, `EmptyState.kt` |
| 5 Debug gallery and Step 2 device check (STOP) | 2 | 2, 3, 4 | — | `app/src/debug/**` |
| 6 App shell | 3 | 5 + user approval | — | `components/PixelTopAppBar.kt`, `PixelNavigationBar.kt`, `ui/PokiHelpAppUi.kt`, `test/.../ui/ShellTest.kt` |
| 7 Shell gallery section and Step 3 device check (STOP) | 3 | 6 | — | `app/src/debug/**` |

Tasks 2, 3 and 4 share no files. Each one only calls Task 1's art and Step 1's tokens, never another parallel task's new components (Task 3 and 4 draw chrome with `Modifier.pixelSurface` directly instead of Task 2's `PixelSurface`). The only cross-task references are to `TypeChip` and `PixelText`: Task 3 and 4 call `TypeChip` (its signature already exists and does not change) and use `Text(text.uppercase(), …)` instead of `PixelText`. Merge order after a parallel batch: 2, 3, 4 (no conflicts expected), then run the full build once.

---

## STEP 2 — Component set

### Task 1: Pixel art placeholders

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/art/PixelGrids.kt`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/art/PixelArt.kt`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/PixelImage.kt`
- Test: `app/src/test/java/app/pokihelp/core/designsystem/art/PixelGridsTest.kt`

**Interfaces:**
- Consumes: `pixelScale(targetDp: Float, density: Float, artPx: Int): Int` (Step 1).
- Produces:
  - `object PixelGrids { val ICON_NAMES: List<String>; val icons: Map<String, List<String>>; val bitto: Map<String, List<String>>; val silhouette: List<String>; fun pedestalGrid(width: Int): List<String> }` and `fun pixelRuns(row: String, ch: Char): List<Pair<Int, Int>>`.
  - `object PixelIcons` with 37 `ImageVector` properties: `Home, Dex, Calc, Teams, Meta, Search, Settings, Back, StarFilled, Star, Compare, Swap, Physical, Special, Status, Check, Cross, Info, Gift, Bolt, ChevronDown, ChevronRight, Plus, Minus, Sparkle, Warn, User, News, Trophy, Flame, CloudOff, Copy, Calendar, Card, Shield, Clock, Bars`. Each vector's `name` is the art-list name (`"star-filled"`, `"chevron-down"`, `"cloud-off"`, …). 16×16 viewport, default size 16dp, single color (tint it).
  - `enum class BittoPose(val artName: String) { Idle("idle"), Happy("happy"), Thinking("thinking"), Sleeping("sleeping"), Error("error"), Celebrating("celebrating") }`
  - `enum class PedestalSize(val widthPx: Int) { Small(32), Medium(40), Large(36) }`
  - `object PixelArt { fun bitto(pose: BittoPose): ImageVector; val Silhouette: ImageVector; fun pedestal(size: PedestalSize, top: Color, side: Color, highlight: Color): ImageVector }`
  - `@Composable fun PixelImage(image: ImageVector, size: Dp, contentDescription: String?, modifier: Modifier = Modifier, tint: Color? = null)` — draws at the largest whole-number scale of the art's viewport width that fits `size`, centred.
  - `@Composable fun PixelIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = 16.dp, tint: Color = LocalContentColor.current)`
  - `@Composable fun Bitto(pose: BittoPose, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null)`

Placeholder grids: icons are 7×7 cells drawn 2px each inside the 16px canvas (1px margin), Bitto and the silhouette are 11×11 cells drawn 2px each inside 24px. They are deliberately chunky so nobody mistakes them for final art. Bitto uses the art-list palette.

- [ ] **Step 1: Write the failing test.** Create `PixelGridsTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelGridsTest {
    // Section 5 of docs/pokihelp-14bit-pixel-art-list.md, in order.
    private val artList = listOf(
        "home", "dex", "calc", "teams", "meta", "search", "settings", "back", "star-filled", "star",
        "compare", "swap", "physical", "special", "status", "check", "cross", "info", "gift", "bolt",
        "chevron-down", "chevron-right", "plus", "minus", "sparkle", "warn", "user", "news", "trophy",
        "flame", "cloud-off", "copy", "calendar", "card", "shield", "clock", "bars",
    )

    @Test fun iconNamesMatchTheArtList() {
        assertEquals(artList, PixelGrids.ICON_NAMES)
        assertEquals(artList.toSet(), PixelGrids.icons.keys)
    }

    @Test fun iconGridsAre7x7() {
        for ((name, rows) in PixelGrids.icons) {
            assertEquals(name, 7, rows.size)
            rows.forEach { assertTrue("$name row '$it'", it.length == 7 && it.all { c -> c == '.' || c == '#' }) }
            assertTrue("$name is empty", rows.any { '#' in it })
        }
    }

    @Test fun bittoHasEveryPoseOn11x11() {
        assertEquals(setOf("idle", "happy", "thinking", "sleeping", "error", "celebrating"), PixelGrids.bitto.keys)
        for ((pose, rows) in PixelGrids.bitto) {
            assertEquals(pose, 11, rows.size)
            rows.forEach { assertTrue("$pose row '$it'", it.length == 11 && it.all { c -> c in ".OLSHGNEPC" }) }
        }
        assertEquals(11, PixelGrids.silhouette.size)
        PixelGrids.silhouette.forEach { assertEquals(11, it.length) }
    }

    @Test fun pedestalGridsMatchTheArtListSizes() {
        for (w in listOf(32, 40, 36)) {
            val g = PixelGrids.pedestalGrid(w)
            assertEquals(8, g.size)
            g.forEach { assertEquals(w, it.length) }
        }
    }

    @Test fun runsMergeNeighbours() {
        assertEquals(listOf(0 to 2, 3 to 1, 6 to 2), pixelRuns("##.#..##", '#'))
        assertEquals(emptyList<Pair<Int, Int>>(), pixelRuns("....", '#'))
    }
}
```

- [ ] **Step 2: Run it and confirm it fails.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.core.designsystem.art.*'`
Expected: compilation FAILS with "Unresolved reference: PixelGrids".

- [ ] **Step 3: Create `PixelGrids.kt`.**

```kotlin
package app.pokihelp.core.designsystem.art

/**
 * Placeholder pixel art as character grids (pure Kotlin, unit-tested). Replace a grid with the
 * final art's grid, or the matching property in PixelArt.kt with a vector resource, when real art arrives.
 * Icons: 7x7 cells ('#' = ink) drawn 2px each in a 16px canvas. Bitto / silhouette: 11x11 cells, 2px each, 24px canvas.
 */
object PixelGrids {
    val ICON_NAMES = listOf(
        "home", "dex", "calc", "teams", "meta", "search", "settings", "back", "star-filled", "star",
        "compare", "swap", "physical", "special", "status", "check", "cross", "info", "gift", "bolt",
        "chevron-down", "chevron-right", "plus", "minus", "sparkle", "warn", "user", "news", "trophy",
        "flame", "cloud-off", "copy", "calendar", "card", "shield", "clock", "bars",
    )

    val icons: Map<String, List<String>> = mapOf(
        "home" to listOf("...#...", "..###..", ".#####.", "#######", ".##.##.", ".##.##.", ".##.##."),
        "dex" to listOf(".####..", ".#..##.", ".#...#.", ".#.#.#.", ".#...#.", ".#.#.#.", ".#####."),
        "calc" to listOf(".#####.", ".#...#.", ".#####.", ".#.#.#.", ".#####.", ".#.#.#.", ".#####."),
        "teams" to listOf(".##.##.", ".##.##.", ".......", "#######", "#..#..#", "#######", "......."),
        "meta" to listOf("......#", "....#.#", "....#.#", "..#.#.#", "..#.#.#", "#.#.#.#", "#######"),
        "search" to listOf(".###...", "#...#..", "#...#..", "#...#..", ".####..", "....##.", ".....##"),
        "settings" to listOf(".#.....", "#######", ".#.....", ".......", "....#..", "#######", "....#.."),
        "back" to listOf("...#...", "..#....", ".#.....", "#######", ".#.....", "..#....", "...#..."),
        "star-filled" to listOf("...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", "##...##"),
        "star" to listOf("...#...", "..#.#..", "###.###", "#.....#", ".#...#.", ".#.#.#.", "##...##"),
        "compare" to listOf("....#..", "#######", "....#..", ".......", "..#....", "#######", "..#...."),
        "swap" to listOf("...#...", "..###..", ".#.#.#.", "...#...", ".#.#.#.", "..###..", "...#..."),
        "physical" to listOf("#..#..#", ".#.#.#.", "..###..", "#######", "..###..", ".#.#.#.", "#..#..#"),
        "special" to listOf(".#####.", "#.....#", "#.###.#", "#.#.#.#", "#.###.#", "#.....#", ".#####."),
        "status" to listOf("..###..", ".#.####", "#..####", "#..####", "#..####", ".#.####", "..###.."),
        "check" to listOf(".......", "......#", ".....#.", "#...#..", ".#.#...", "..#....", "......."),
        "cross" to listOf("#.....#", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#.....#"),
        "info" to listOf(".#####.", "#..#..#", "#.....#", "#..#..#", "#..#..#", "#..#..#", ".#####."),
        "gift" to listOf(".#...#.", "..#.#..", "#######", "#..#..#", "#######", "#..#..#", "#######"),
        "bolt" to listOf("....##.", "...##..", "..##...", ".#####.", "...##..", "..##...", ".##...."),
        "chevron-down" to listOf(".......", "#.....#", ".#...#.", "..#.#..", "...#...", ".......", "......."),
        "chevron-right" to listOf(".#.....", "..#....", "...#...", "....#..", "...#...", "..#....", ".#....."),
        "plus" to listOf("...#...", "...#...", "...#...", "#######", "...#...", "...#...", "...#..."),
        "minus" to listOf(".......", ".......", ".......", "#######", ".......", ".......", "......."),
        "sparkle" to listOf("...#...", "...#...", "..###..", "#######", "..###..", "...#...", "...#..."),
        "warn" to listOf("...#...", "..#.#..", "..#.#..", ".#.#.#.", ".#...#.", "#..#..#", "#######"),
        "user" to listOf("..###..", "..###..", "..###..", ".......", ".#####.", "#######", "#######"),
        "news" to listOf("######.", "#....##", "#.##..#", "#.....#", "#.###.#", "#.....#", "#######"),
        "trophy" to listOf("#######", "#.###.#", ".#####.", "..###..", "...#...", "..###..", ".#####."),
        "flame" to listOf("...#...", "...##..", "..###..", ".#####.", ".##.##.", "##...##", ".#####."),
        "cloud-off" to listOf("#......", ".#.###.", ".##...#", "#..#..#", "#...#.#", ".####..", "......#"),
        "copy" to listOf("..#####", "..#...#", "#####.#", "#...#.#", "#...###", "#...#..", "#####.."),
        "calendar" to listOf(".#...#.", "#######", "#.....#", "#######", "#.#.#.#", "#.....#", "#######"),
        "card" to listOf("#######", "#.....#", "#######", "#.....#", "#.###.#", "#.....#", "#######"),
        "shield" to listOf("#######", "#.....#", "#.###.#", "#.###.#", ".#.#.#.", "..#.#..", "...#..."),
        "clock" to listOf(".#####.", "#..#..#", "#..#..#", "#..##.#", "#.....#", "#.....#", ".#####."),
        "bars" to listOf(".......", "...#...", "...#.#.", ".#.#.#.", ".#.#.#.", ".#.#.#.", "#######"),
    )

    /** O outline, L lavender, S shade, H highlight, G gold, N navy face, E cream eyes, P pink, C cyan spark. */
    val bitto: Map<String, List<String>> = mapOf(
        "idle" to listOf(
            ".....C.....", ".....O.....", ".OOOOOOOOO.", ".OHHLLLLSO.", ".OGNNNNNSO.", "OOGNENENSOO",
            ".OGPNNNPSO.", ".OGNNENNSO.", ".OLLLLLLSO.", ".OOOOOOOOO.", "..OO...OO..",
        ),
        "happy" to listOf(
            ".....C.....", ".....O.....", ".OOOOOOOOO.", ".OHHLLLLSO.", ".OGNNNNNSO.", "OOGNENENSOO",
            ".OGPNNNPSO.", ".OGNEEENSO.", ".OLLLLLLSO.", ".OOOOOOOOO.", "..OO...OO..",
        ),
        "thinking" to listOf(
            ".....C...G.", ".....O..G..", ".OOOOOOOOO.", ".OHHLLLLSO.", ".OGNENENSO.", "OOGNNNNNSOO",
            ".OGNNNNNSO.", ".OGNNENNSO.", ".OLLLLLLSO.", ".OOOOOOOOO.", "..OO...OO..",
        ),
        "sleeping" to listOf(
            ".....C.EE..", ".....O.....", ".OOOOOOOOO.", ".OHHLLLLSO.", ".OGNNNNNSO.", "OOGEENEESOO",
            ".OGNNNNNSO.", ".OGNNNNNSO.", ".OLLLLLLSO.", ".OOOOOOOOO.", "..OO...OO..",
        ),
        "error" to listOf(
            ".....P.....", ".....O.....", ".OOOOOOOOO.", ".OHHLLLLSO.", ".OGNNNNNSO.", "OOGNPNPNSOO",
            ".OGNNNNNSO.", ".OGNEEENSO.", ".OLLLLLLSO.", ".OOOOOOOOO.", "..OO...OO..",
        ),
        "celebrating" to listOf(
            "G....C....P", ".C...O...G.", ".OOOOOOOOO.", "OOHHLLLLSOO", ".OGNNNNNSO.", ".OGNENENSO.",
            ".OGPNNNPSO.", ".OGNEEENSO.", ".OLLLLLLSO.", ".OOOOOOOOO.", "..OO...OO..",
        ),
    )

    val silhouette = listOf(
        "....###....", "...#####...", "..#######..", "..#######..", ".#########.", ".#########.",
        ".#########.", ".#########.", "..#######..", "...#####...", "...........",
    )

    /** 3-color pedestal mask, 8px tall: h = rim highlight, t = top (type accent), s = side (type rim). */
    fun pedestalGrid(width: Int): List<String> {
        val insets = listOf(4, 2, 1, 0, 0, 1, 2, 4)
        val chars = "httsssss"
        return insets.mapIndexed { r, i -> ".".repeat(i) + chars[r].toString().repeat(width - 2 * i) + ".".repeat(i) }
    }
}

/** Runs of [ch] in [row] as (start, length), so each run becomes one rect. */
fun pixelRuns(row: String, ch: Char): List<Pair<Int, Int>> {
    val out = mutableListOf<Pair<Int, Int>>()
    var i = 0
    while (i < row.length) {
        if (row[i] != ch) { i++; continue }
        val start = i
        while (i < row.length && row[i] == ch) i++
        out += start to (i - start)
    }
    return out
}
```

- [ ] **Step 4: Run the test and confirm it passes.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.core.designsystem.art.*'`
Expected: PASS (5 tests).

- [ ] **Step 5: Create `PixelArt.kt`.**

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

/** Whole-pixel rects for each palette color; [cell] px per grid cell, centred in a canvasW x canvasH viewport. */
fun pixelVector(name: String, rows: List<String>, palette: Map<Char, Color>, cell: Int, canvasW: Int, canvasH: Int): ImageVector {
    val x0 = (canvasW - rows.maxOf { it.length } * cell) / 2
    val y0 = (canvasH - rows.size * cell) / 2
    val b = ImageVector.Builder(name, canvasW.dp, canvasH.dp, canvasW.toFloat(), canvasH.toFloat())
    for ((ch, color) in palette) {
        val p = PathBuilder()
        rows.forEachIndexed { y, row ->
            for ((start, len) in pixelRuns(row, ch)) {
                val l = (x0 + start * cell).toFloat()
                val t = (y0 + y * cell).toFloat()
                p.moveTo(l, t); p.horizontalLineTo(l + len * cell); p.verticalLineTo(t + cell); p.horizontalLineTo(l); p.close()
            }
        }
        if (p.nodes.isNotEmpty()) b.addPath(p.nodes, fill = SolidColor(color))
    }
    return b.build()
}

private fun icon(name: String) =
    pixelVector(name, PixelGrids.icons.getValue(name), mapOf('#' to Color.Black), cell = 2, canvasW = 16, canvasH = 16)

/** The 16x16 icon set (pixel art list §5). Single color: tint with PixelIcon / Icon. */
object PixelIcons {
    val Home by lazy { icon("home") }
    val Dex by lazy { icon("dex") }
    val Calc by lazy { icon("calc") }
    val Teams by lazy { icon("teams") }
    val Meta by lazy { icon("meta") }
    val Search by lazy { icon("search") }
    val Settings by lazy { icon("settings") }
    val Back by lazy { icon("back") }
    val StarFilled by lazy { icon("star-filled") }
    val Star by lazy { icon("star") }
    val Compare by lazy { icon("compare") }
    val Swap by lazy { icon("swap") }
    val Physical by lazy { icon("physical") }
    val Special by lazy { icon("special") }
    val Status by lazy { icon("status") }
    val Check by lazy { icon("check") }
    val Cross by lazy { icon("cross") }
    val Info by lazy { icon("info") }
    val Gift by lazy { icon("gift") }
    val Bolt by lazy { icon("bolt") }
    val ChevronDown by lazy { icon("chevron-down") }
    val ChevronRight by lazy { icon("chevron-right") }
    val Plus by lazy { icon("plus") }
    val Minus by lazy { icon("minus") }
    val Sparkle by lazy { icon("sparkle") }
    val Warn by lazy { icon("warn") }
    val User by lazy { icon("user") }
    val News by lazy { icon("news") }
    val Trophy by lazy { icon("trophy") }
    val Flame by lazy { icon("flame") }
    val CloudOff by lazy { icon("cloud-off") }
    val Copy by lazy { icon("copy") }
    val Calendar by lazy { icon("calendar") }
    val Card by lazy { icon("card") }
    val Shield by lazy { icon("shield") }
    val Clock by lazy { icon("clock") }
    val Bars by lazy { icon("bars") }
}

enum class BittoPose(val artName: String) {
    Idle("idle"), Happy("happy"), Thinking("thinking"), Sleeping("sleeping"), Error("error"), Celebrating("celebrating")
}

enum class PedestalSize(val widthPx: Int) { Small(32), Medium(40), Large(36) }

object PixelArt {
    // Pixel art list §2 palette.
    private val bittoPalette = mapOf(
        'O' to Color(0xFF1C1428), 'L' to Color(0xFF7B6CF6), 'S' to Color(0xFF5A4BD1), 'H' to Color(0xFFA99FFF),
        'G' to Color(0xFFFFC83D), 'N' to Color(0xFF2A2F5C), 'E' to Color(0xFFFFF9EC), 'P' to Color(0xFFFF86B0),
        'C' to Color(0xFF6EDAFF),
    )
    private val bittoCache = BittoPose.entries.associateWith { pose ->
        lazy { pixelVector("bitto-${pose.artName}", PixelGrids.bitto.getValue(pose.artName), bittoPalette, cell = 2, canvasW = 24, canvasH = 24) }
    }

    fun bitto(pose: BittoPose): ImageVector = bittoCache.getValue(pose).value

    /** 24x24, single color; shown tinted onTint at 45% while a sprite loads. */
    val Silhouette by lazy {
        pixelVector("sprite-silhouette", PixelGrids.silhouette, mapOf('#' to Color.Black), cell = 2, canvasW = 24, canvasH = 24)
    }

    /** Colors come from code (pixel art list §4): top = type accent, side = type rim, highlight = surfaceContainerLowest. */
    fun pedestal(size: PedestalSize, top: Color, side: Color, highlight: Color): ImageVector = pixelVector(
        "pedestal-${size.name.lowercase()}", PixelGrids.pedestalGrid(size.widthPx),
        mapOf('h' to highlight, 't' to top, 's' to side), cell = 1, canvasW = size.widthPx, canvasH = 8,
    )
}
```

- [ ] **Step 6: Create `components/PixelImage.kt`.**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelScale
import kotlin.math.roundToInt

/** Whole-number scale only (handoff ground rules): k = max(1, floor(size × density / artPx)), centred in a [size]-wide box. */
@Composable
fun PixelImage(image: ImageVector, size: Dp, contentDescription: String?, modifier: Modifier = Modifier, tint: Color? = null) {
    val density = LocalDensity.current
    val artW = image.viewportWidth.roundToInt()
    val artH = image.viewportHeight.roundToInt()
    val k = pixelScale(size.value, density.density, artW)
    val (w, h) = with(density) { (k * artW).toDp() to (k * artH).toDp() }
    Box(modifier.size(size, size * (artH.toFloat() / artW)), contentAlignment = Alignment.Center) {
        Image(image, contentDescription, Modifier.size(w, h), colorFilter = tint?.let { ColorFilter.tint(it) })
    }
}

/** 16px icon at 1× (16dp) or 2× (32dp). */
@Composable
fun PixelIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = 16.dp, tint: Color = LocalContentColor.current) =
    PixelImage(icon, size, contentDescription, modifier, tint)

/** The mascot: 1× avatar (24dp), 3× empty states (72dp), 4–5× onboarding and sheets. */
@Composable
fun Bitto(pose: BittoPose, size: Dp, modifier: Modifier = Modifier, contentDescription: String? = null) =
    PixelImage(PixelArt.bitto(pose), size, contentDescription, modifier)

private val allIcons = with(PixelIcons) {
    listOf(Home, Dex, Calc, Teams, Meta, Search, Settings, Back, StarFilled, Star, Compare, Swap, Physical, Special,
        Status, Check, Cross, Info, Gift, Bolt, ChevronDown, ChevronRight, Plus, Minus, Sparkle, Warn, User, News,
        Trophy, Flame, CloudOff, Copy, Calendar, Card, Shield, Clock, Bars)
}

@Composable
internal fun PixelArtSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    allIcons.forEach { PixelIcon(it, it.name, size = 32.dp) }
    allIcons.take(5).forEach { PixelIcon(it, it.name) }
    BittoPose.entries.forEach { Bitto(it, 72.dp, contentDescription = it.artName) }
    PixelImage(PixelArt.Silhouette, 48.dp, "silhouette", tint = LocalContentColor.current.copy(alpha = 0.45f))
}

@Preview(showBackground = true, heightDp = 600) @Composable private fun PixelArtLight() =
    PokiHelpTheme(darkTheme = false) { Surface { PixelArtSamples() } }
@Preview(showBackground = true, heightDp = 600, backgroundColor = 0xFF121430) @Composable private fun PixelArtDark() =
    PokiHelpTheme(darkTheme = true) { Surface { PixelArtSamples() } }
```

- [ ] **Step 7: Build, test, commit.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/art app/src/main/java/app/pokihelp/core/designsystem/components/PixelImage.kt app/src/test/java/app/pokihelp/core/designsystem/art
git commit -m "Add placeholder 14-bit pixel art: 37 icons, Bitto poses, silhouette and pedestals

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Controls (surface, card, buttons, chips, segmented, tabs, search)

**Files:**
- Create: `components/PixelText.kt`, `components/PixelSurface.kt`, `components/PixelButton.kt`, `components/PixelFilterChip.kt`, `components/PixelTabRow.kt`, `components/PixelSearchBar.kt` (all under `app/src/main/java/app/pokihelp/core/designsystem/`)
- Modify (rewrite, same public signature): `components/TypeChip.kt`, `components/SectionCard.kt`, `components/SegmentedControl.kt` (adds one optional parameter)

**Interfaces:**
- Consumes: Step 1 `PixelShapes`, `PixelCornerShape`, `Modifier.pixelSurface(...)`, `Modifier.pixelBorder(...)`, `rememberPixelPressed(...)`, `MaterialTheme.pokiColors`, `MaterialTheme.pokiType`, `LocalPokiTypeColors`; Task 1 `PixelIcons`, `PixelIcon`.
- Produces:
  - `@Composable fun PixelText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.pokiType.pixel16, color: Color = Color.Unspecified, maxLines: Int = 1)` — upper-case on screen, normal case for TalkBack.
  - `@Composable fun PixelSurface(modifier: Modifier = Modifier, shape: PixelCornerShape = PixelShapes.c6, color: Color = MaterialTheme.colorScheme.surfaceContainerLow, contentColor: Color = contentColorFor(color), border: Color = MaterialTheme.colorScheme.outline, shadow: Dp = 0.dp, shadowColor: Color = MaterialTheme.pokiColors.shadow, bevel: Boolean = false, onClick: (() -> Unit)? = null, enabled: Boolean = true, pressed: Boolean = false, role: Role? = Role.Button, content: @Composable BoxScope.() -> Unit)` — `pressed = true` forces the pressed look (previews and gallery).
  - `@Composable fun PixelCard(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceContainerLow, selected: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit)`
  - `enum class PixelButtonStyle { Primary, Secondary }`; `@Composable fun PixelButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, style: PixelButtonStyle = PixelButtonStyle.Primary, icon: ImageVector? = null, enabled: Boolean = true, pressed: Boolean = false)`
  - `@Composable fun PixelIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false, enabled: Boolean = true, pressed: Boolean = false, container: Color = MaterialTheme.colorScheme.surfaceContainerLowest)` — 44dp c4 tile in a 48dp target, 2× icon, 2dp shadow.
  - `@Composable fun PixelFilterChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, pressed: Boolean = false)`
  - `@Composable fun PixelTabRow(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, scrollable: Boolean = false)`
  - `@Composable fun PixelSearchBar(query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, onSearch: () -> Unit = {})`
  - `SegmentedControl(options, selected, onSelect, modifier, selectedContainerColor, selectedContentColor, showCheck, contentDescriptions: List<String>? = null)` — the new last parameter gives segments spoken names ("Doubles"/"Singles" for "2v2"/"1v1").
  - `TypeChip(type, modifier, size: ChipSize)` and `SectionCard(title, modifier, trailing, content)` unchanged.

- [ ] **Step 1: `PixelText.kt`.**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.core.designsystem.pokiType

/** Silkscreen label: upper-case on screen (as the mocks), the original string for TalkBack so short words aren't spelled out. */
@Composable
fun PixelText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.pokiType.pixel16, color: Color = Color.Unspecified, maxLines: Int = 1) =
    Text(text.uppercase(), modifier.semantics { contentDescription = text }, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
```

- [ ] **Step 2: `PixelSurface.kt` (surface and card).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelCornerShape
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberPixelPressed

/**
 * The one raised pixel element every control is made of: hard shadow, fill, 2dp stepped border, bevel.
 * Clickable when [onClick] is set: no ripple; the press translates by the shadow offset (Step 1 pixelSurface).
 */
@Composable
fun PixelSurface(
    modifier: Modifier = Modifier,
    shape: PixelCornerShape = PixelShapes.c6,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor: Color = contentColorFor(color),
    border: Color = MaterialTheme.colorScheme.outline,
    shadow: Dp = 0.dp,
    shadowColor: Color = MaterialTheme.pokiColors.shadow,
    bevel: Boolean = false,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    pressed: Boolean = false,
    role: Role? = Role.Button,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val isPressed = pressed || (onClick != null && rememberPixelPressed(interaction))
    val ext = MaterialTheme.pokiColors
    val click = if (onClick == null) Modifier else Modifier
        .minimumInteractiveComponentSize()
        .clickable(interaction, indication = null, enabled = enabled, role = role, onClick = onClick)
    Box(
        modifier.then(click).pixelSurface(
            shape = shape, fill = color, borderColor = border, shadowColor = shadowColor, shadowOffset = shadow,
            bevel = bevel, pressed = isPressed, enabled = enabled, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) { content() }
    }
}

/** c6 card on cardShadow 4dp (handoff elevation). Selected item cards get a 2dp primary border. */
@Composable
fun PixelCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    PixelSurface(
        modifier.fillMaxWidth(), shape = PixelShapes.c6, color = color,
        border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        shadow = 4.dp, shadowColor = MaterialTheme.pokiColors.cardShadow, onClick = onClick,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun PixelCardSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
    PixelCard { Text("Card · rest", style = MaterialTheme.pokiType.cardTitle) }
    PixelCard(selected = true) { Text("Card · selected", style = MaterialTheme.pokiType.cardTitle) }
    PixelCard(onClick = {}) { Text("Card · tap me", style = MaterialTheme.pokiType.cardTitle) }
}

@Preview(showBackground = true) @Composable private fun PixelCardLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelCardSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun PixelCardDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelCardSamples() } }
```

Note: if Step 1's `pixelSurface` parameter names differ from `shape, fill, borderColor, shadowColor, shadowOffset, bevel, pressed, enabled, bevelHi, bevelLo` (the contract's names), use its names; this is the only place they appear in this task.

- [ ] **Step 3: Rewrite `SectionCard.kt` on `PixelCard` (signature unchanged).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme

/** Section header in Silkscreen 16 (handoff: section headers) on a PixelCard. */
@Composable
fun SectionCard(
    title: String?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    PixelCard(modifier) {
        if (title != null || trailing != null) {
            Row(
                Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (title != null) Arrangement.SpaceBetween else Arrangement.End,
            ) {
                if (title != null) PixelText(title, Modifier.weight(1f, fill = false).semantics { heading() })
                trailing?.invoke()
            }
        }
        content()
    }
}

@Preview(showBackground = true) @Composable private fun CardLight() =
    PokiHelpTheme(darkTheme = false) { Surface { SectionCard("Meta snapshot") { Text("Body", style = MaterialTheme.typography.bodyMedium) } } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun CardDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SectionCard("Meta snapshot") { Text("Body", style = MaterialTheme.typography.bodyMedium) } } }
```

- [ ] **Step 4: `PixelButton.kt` (primary, secondary, icon).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons

enum class PixelButtonStyle { Primary, Secondary }

/** Primary = gold primaryContainer, secondary = surfaceContainerLowest; c4, 4dp shadow, bevel, 48dp tall. */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PixelButtonStyle = PixelButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    pressed: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    val fill = if (style == PixelButtonStyle.Primary) c.primaryContainer else c.surfaceContainerLowest
    PixelSurface(
        modifier.heightIn(min = 48.dp), shape = PixelShapes.c4, color = fill,
        contentColor = if (style == PixelButtonStyle.Primary) c.onPrimaryContainer else c.onSurface,
        shadow = 4.dp, bevel = true, onClick = onClick, enabled = enabled, pressed = pressed,
    ) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) PixelIcon(icon, null)
            PixelText(text)
        }
    }
}

/** 44dp c4 tile inside a 48dp target, 2× (32dp) icon, 2dp shadow. Selected = gold. */
@Composable
fun PixelIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    pressed: Boolean = false,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.size(44.dp).semantics { this.contentDescription = contentDescription; this.selected = selected },
        shape = PixelShapes.c4, color = if (selected) c.primaryContainer else container,
        contentColor = if (selected) c.onPrimaryContainer else c.onSurface,
        shadow = 2.dp, bevel = true, onClick = onClick, enabled = enabled, pressed = pressed,
    ) {
        Box(Modifier.align(Alignment.Center)) { PixelIcon(icon, null, size = 32.dp) }
    }
}

@Composable
internal fun PixelButtonSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PixelButton("Primary", {}, icon = PixelIcons.Check)
        PixelButton("Pressed", {}, pressed = true)
        PixelButton("Disabled", {}, enabled = false)
        PixelButton("Secondary", {}, style = PixelButtonStyle.Secondary)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PixelIconButton(PixelIcons.Star, "Add to favorites", {})
        PixelIconButton(PixelIcons.StarFilled, "Remove from favorites", {}, selected = true)
        PixelIconButton(PixelIcons.Swap, "Swap", {}, pressed = true)
        PixelIconButton(PixelIcons.Compare, "Compare", {}, enabled = false)
    }
}

@Preview(showBackground = true) @Composable private fun ButtonsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelButtonSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ButtonsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelButtonSamples() } }
```

- [ ] **Step 5: `PixelFilterChip.kt`.**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons

/** 40dp c2 chip, 2dp shadow; selected = gold with a check icon (state is never color alone). */
@Composable
fun PixelFilterChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, pressed: Boolean = false) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.height(40.dp).semantics { this.selected = selected }, shape = PixelShapes.c2,
        color = if (selected) c.primaryContainer else c.surfaceContainerLowest,
        contentColor = if (selected) c.onPrimaryContainer else c.onSurface,
        shadow = 2.dp, bevel = true, onClick = onClick, enabled = enabled, pressed = pressed, role = Role.Checkbox,
    ) {
        Row(Modifier.align(Alignment.Center).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) PixelIcon(PixelIcons.Check, null)
            PixelText(label)
        }
    }
}

@Composable
internal fun PixelFilterChipSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    PixelFilterChip("Mega", true, {})
    PixelFilterChip("Upcoming", false, {})
    PixelFilterChip("Pressed", false, {}, pressed = true)
    PixelFilterChip("Disabled", false, {}, enabled = false)
}

@Preview(showBackground = true) @Composable private fun ChipsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelFilterChipSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ChipsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelFilterChipSamples() } }
```

- [ ] **Step 6: Rewrite `TypeChip.kt` (24dp, c2, rim bevel; API unchanged).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.ALL_TYPES

/** Handoff TypeChip is 24dp for both sizes; Sm only tightens the side padding. Kept so existing callers compile. */
enum class ChipSize(val height: Dp) { Sm(24.dp), Md(24.dp) }

/** Always shows the type name, so color is never the only signal. 2dp bottom bevel in the type's rim color. */
@Composable
fun TypeChip(type: String, modifier: Modifier = Modifier, size: ChipSize = ChipSize.Md) {
    val c = LocalPokiTypeColors.current[type]
    Box(
        modifier.height(size.height).clip(PixelShapes.c2).background(c.chip)
            .drawBehind { val b = 2.dp.toPx(); drawRect(c.rim, Offset(0f, this.size.height - b), Size(this.size.width, b)) }
            .padding(horizontal = if (size == ChipSize.Sm) 6.dp else 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        PixelText(type.replaceFirstChar { it.uppercase() }, color = c.onChip)
    }
}

@Composable
internal fun TypeChipSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    ALL_TYPES.forEach { TypeChip(it) }
}

@Preview(showBackground = true) @Composable private fun TypeChipLight() = PokiHelpTheme(darkTheme = false) { Surface { TypeChipSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TypeChipDark() = PokiHelpTheme(darkTheme = true) { Surface { TypeChipSamples() } }
```

(`MaterialTheme` import is unused if your linter flags it; remove it.)

- [ ] **Step 7: Rewrite `SegmentedControl.kt` (c4 track, c2 segments, gold selected).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors

/** 48dp tall. [showCheck] adds a check icon to the selected segment (icon + word, not color alone). */
@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    showCheck: Boolean = true,
    contentDescriptions: List<String>? = null,
) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Row(
        modifier.height(48.dp).selectableGroup().pixelSurface(
            shape = PixelShapes.c4, fill = c.surfaceContainerHighest, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ).padding(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .then(if (on) Modifier.background(selectedContainerColor, PixelShapes.c2) else Modifier)
                    .selectable(on, role = Role.RadioButton, onClick = { onSelect(i) }),
                contentAlignment = Alignment.Center,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val fg = if (on) selectedContentColor else c.onSurfaceVariant
                    if (on && showCheck) PixelIcon(PixelIcons.Check, null, tint = fg)
                    // The segment's own description wins when given, so the label text is hidden from TalkBack then.
                    PixelText(label, if (contentDescriptions != null) Modifier.semantics { contentDescription = contentDescriptions[i] } else Modifier, color = fg)
                }
            }
        }
    }
}

@Composable
internal fun SegmentedSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    SegmentedControl(listOf("Base", "Mega", "Mega Z"), 0, {}, Modifier.fillMaxWidth(), showCheck = false)
    SegmentedControl(listOf("Base", "Mega", "Mega Z"), 1, {}, Modifier.fillMaxWidth())
    SegmentedControl(listOf("2v2", "1v1"), 0, {}, Modifier.width(120.dp), showCheck = false, contentDescriptions = listOf("Doubles", "Singles"))
}

@Preview(showBackground = true) @Composable private fun SegLight() = PokiHelpTheme(darkTheme = false) { Surface { SegmentedSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SegDark() = PokiHelpTheme(darkTheme = true) { Surface { SegmentedSamples() } }
```

- [ ] **Step 8: `PixelTabRow.kt` (Silkscreen 16, 4dp gold underline block, 48dp tabs).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabIndicatorScope
import androidx.compose.material3.ripple.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme

/** M3 tab row restyled: Silkscreen 16 labels, a square 4dp gold block under the selected tab, a 2dp outlineVariant rule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelTabRow(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, scrollable: Boolean = false) {
    val c = MaterialTheme.colorScheme
    val indicator: @Composable TabIndicatorScope.() -> Unit = {
        Box(Modifier.tabIndicatorOffset(selected, matchContentSize = true).height(4.dp).background(c.primaryContainer, RectangleShape))
    }
    val divider: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(2.dp).background(c.outlineVariant)) }
    val content: @Composable () -> Unit = {
        tabs.forEachIndexed { i, t ->
            Tab(
                selected = i == selected, onClick = { onSelect(i) }, modifier = Modifier.height(48.dp),
                selectedContentColor = c.onSurface, unselectedContentColor = c.onSurfaceVariant,
                text = { PixelText(t) },
            )
        }
    }
    CompositionLocalProvider(LocalRippleConfiguration provides null) { // no rounded ripple on pixel chrome
        if (scrollable) PrimaryScrollableTabRow(selected, modifier, containerColor = c.background, edgePadding = 16.dp, indicator = indicator, divider = divider, tabs = content)
        else PrimaryTabRow(selected, modifier, containerColor = c.background, indicator = indicator, divider = divider, tabs = content)
    }
}

@Composable
internal fun PixelTabRowSamples() = Column(Modifier.padding(vertical = 16.dp)) {
    PixelTabRow(listOf("Stats", "Usage", "Moves"), 0, {})
    PixelTabRow(listOf("Stats", "Usage", "Counters", "Matchups", "Moves", "Abilities"), 3, {}, scrollable = true)
}

@Preview(showBackground = true) @Composable private fun TabsLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelTabRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TabsDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelTabRowSamples() } }
```

If `LocalRippleConfiguration` is not in `androidx.compose.material3.ripple` in Material 3 1.5.0, import it from `androidx.compose.material3` (grep the dependency sources: `find ~/.gradle -name "material3-android-1.5.0*-sources.jar"`). Same note applies in Task 6.

- [ ] **Step 9: `PixelSearchBar.kt` (56dp).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** 56dp field on surfaceContainerLowest, c4, 2dp border and 2dp shadow, 2× search icon, Inter 16 text. */
@Composable
fun PixelSearchBar(query: String, onQueryChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, onSearch: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val text = MaterialTheme.pokiType.bodyLarge.copy(color = c.onSurface)
    Row(
        modifier.fillMaxWidth().height(56.dp).pixelSurface(
            shape = PixelShapes.c4, fill = c.surfaceContainerLowest, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PixelIcon(PixelIcons.Search, null, size = 32.dp, tint = c.onSurface)
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(placeholder, style = text, color = c.onSurfaceVariant, maxLines = 1)
            BasicTextField(
                query, onQueryChange, Modifier.fillMaxWidth().semantics { contentDescription = placeholder },
                textStyle = text, singleLine = true, cursorBrush = SolidColor(c.onSurface),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            )
        }
    }
}

@Composable
internal fun PixelSearchBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    PixelSearchBar("", {}, "Search 370 Pokémon")
    PixelSearchBar("garch", {}, "Search 370 Pokémon")
}

@Preview(showBackground = true) @Composable private fun SearchLight() = PokiHelpTheme(darkTheme = false) { Surface { PixelSearchBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SearchDark() = PokiHelpTheme(darkTheme = true) { Surface { PixelSearchBarSamples() } }
```

("Search 370 Pokémon" is the mock's sample text. Home's real field text is set in Step 4.)

- [ ] **Step 10: Build, test, commit.** No new unit tests: this task has no new pure logic. The existing suite is the regression check (screens still compile with the restyled `SectionCard`, `TypeChip` and `SegmentedControl`).

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/components
git commit -m "Add 14-bit controls: pixel surface, card, buttons, filter chip, tab row, search bar; restyle type chip, section card and segmented control

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Data components and the 14-bit verdict badge text

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/domain/damage/KoChance.kt` (add `badgeText`)
- Modify: `app/src/main/java/app/pokihelp/feature/calc/CalcResultCard.kt:96` (one call: badge text)
- Create: `components/BlockBar.kt`, `components/ThreatMatrixCell.kt`, `components/CalcResultCard.kt`, `components/TrendChart.kt`
- Modify (rewrite, same public signature): `components/StatBar.kt`, `components/UsageBar.kt`, `components/SpSlider.kt`, `components/WeaknessGroup.kt`, `components/KoVerdictBadge.kt`
- Test: append to `app/src/test/java/app/pokihelp/core/domain/damage/KoChanceTest.kt`, `app/src/test/java/app/pokihelp/feature/calc/CalcLogicTest.kt`, `app/src/test/java/app/pokihelp/core/designsystem/components/WeaknessGroupTest.kt` (new test methods only; existing assertions untouched)

**Interfaces:**
- Consumes: Step 1 `PixelShapes`, `Modifier.pixelSurface`, `MaterialTheme.pokiColors`, `MaterialTheme.pokiType`, `HpBarColors`, `LocalPokiTypeColors`, `rememberReducedMotion()`; Task 1 `PixelIcons`, `PixelIcon`; existing `TypeChip`, `formatPercent`, `VerdictKind`, `KoResult`.
- Produces:
  - `fun badgeText(ko: KoResult?): String` in `app.pokihelp.core.domain.damage` — `"OHKO"`, `"2HKO"`, `"7.8% 2HKO"`, `"Safe"`.
  - `fun pillText(multiplier: Double): String` in components — `"4×"`, `"2×"`, `"½"`, `"¼"`, `"0"`.
  - `fun DrawScope.drawBlockBar(fill: Float, gainEnd: Float, fillColor: Color, gainColor: Color, track: Color, border: Color)` (fractions 0..1).
  - `enum class ThreatOutcome(val label: String) { Survives("Survives"), KOd("KO'd"), Faster("Faster"), Roll("Roll") }`; `@Composable fun ThreatMatrixCell(outcome: ThreatOutcome, modifier: Modifier = Modifier)`
  - `@Composable fun HpBar(hpLeft: Float, rollEnd: Float, sitrusTick: Boolean, contentDescription: String, modifier: Modifier = Modifier)`
  - `@Composable fun CalcResultCard(headline: String, badge: String, kind: VerdictKind, percent: String, percentDescription: String, rollsLine: String, hpLeft: Float, rollEnd: Float, sitrusTick: Boolean, hpDescription: String, modifier: Modifier = Modifier, footer: @Composable ColumnScope.() -> Unit = {})`
  - `@Composable fun TrendChart(points: List<Float>, contentDescription: String, modifier: Modifier = Modifier)`
  - Unchanged signatures: `StatBar`, `UsageBar`, `SpSlider`, `WeaknessGroup`, `weaknessLabel`, `KoVerdictBadge(text, kind, modifier)`.

- [ ] **Step 1: Write the failing tests.** Append inside `class KoChanceTest`:

```kotlin
    @Test fun badgeTextFollowsThe14BitRules() {
        assertEquals("OHKO", badgeText(KoResult(1, 1.0)))
        assertEquals("2HKO", badgeText(KoResult(2, 1.0)))
        assertEquals("7.8% 2HKO", badgeText(KoResult(2, 0.078125)))
        assertEquals("87.5% OHKO", badgeText(KoResult(1, 0.875)))
        assertEquals("Safe", badgeText(null))
        assertEquals("99.9% 4HKO", badgeText(KoResult(4, 65535.0 / 65536)))
    }
```

Append inside `class CalcLogicTest` (add `import app.pokihelp.core.domain.damage.badgeText`):

```kotlin
    @Test fun badgeTextOnTheHandoffExample() {
        val s = buildState(defaultInputs(data), data)
        assertEquals("7.8% 2HKO", badgeText(s.ko))
        assertEquals("OHKO", badgeText(KoResult(1, 1.0)))
        assertEquals("2HKO", badgeText(KoResult(2, 1.0)))
        assertEquals("Safe", badgeText(null))
    }
```

Append inside `class WeaknessGroupTest`:

```kotlin
    @Test fun pillsUseTheMockText() {
        assertEquals(listOf("4×", "2×", "½", "¼", "0"), listOf(4.0, 2.0, 0.5, 0.25, 0.0).map { pillText(it) })
    }
```

- [ ] **Step 2: Run them and confirm they fail.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests '*KoChanceTest' --tests '*CalcLogicTest' --tests '*WeaknessGroupTest'`
Expected: compilation FAILS with "Unresolved reference: badgeText" / "pillText".

- [ ] **Step 3: Add `badgeText` to `KoChance.kt`** (after `verdict`):

```kotlin
/** 14-bit badge text (handoff §4): "OHKO", "2HKO", "7.8% 2HKO", or "Safe" when nothing KOs within the look-ahead (or immune). */
fun badgeText(ko: KoResult?): String {
    if (ko == null) return "Safe"
    val n = if (ko.hits == 1) "OHKO" else "${ko.hits}HKO"
    return if (ko.chance >= 1.0) n
    else String.format(Locale.ROOT, "%.1f%% %s", (ko.chance * 100).coerceIn(0.1, 99.9), n)
}
```

In `feature/calc/CalcResultCard.kt` replace `KoVerdictBadge(state.verdict.text, state.verdict.kind)` with `KoVerdictBadge(badgeText(state.ko), state.verdict.kind)` and add `import app.pokihelp.core.domain.damage.badgeText`. The long verdict stays in the plain-English sentence under the HP bar. (Immune hits have `ko == null`, so they read "Safe".)

- [ ] **Step 4: `BlockBar.kt` (shared bar drawing).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/** Square-ended bar: 2dp border, track, fill in 6dp blocks with 2dp gaps; blocks past [fill] up to [gainEnd] use [gainColor]. */
fun DrawScope.drawBlockBar(fill: Float, gainEnd: Float, fillColor: Color, gainColor: Color, track: Color, border: Color) {
    val b = 2.dp.toPx().let { kotlin.math.round(it).coerceAtLeast(1f) }
    val block = kotlin.math.round(6.dp.toPx())
    val gap = kotlin.math.round(2.dp.toPx())
    drawRect(border)
    val left = b; val top = b; val w = size.width - 2 * b; val h = size.height - 2 * b
    drawRect(track, Offset(left, top), Size(w, h))
    val fillX = w * fill.coerceIn(0f, 1f)
    val gainX = w * maxOf(fill, gainEnd).coerceIn(0f, 1f)
    var x = 0f
    while (x < gainX) {
        val end = minOf(x + block, gainX)
        val color = if (x < fillX) fillColor else gainColor
        drawRect(color, Offset(left + x, top), Size(end - x, h))
        x += block + gap
    }
}
```

- [ ] **Step 5: Rewrite `StatBar.kt` and `UsageBar.kt`.**

`StatBar.kt` (12dp track; gain in `success`):

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiColors

/** Handoff StatBar: 12dp block bar, [base] in [color] (type accent at call sites), the SP gain up to [value] in success. */
@Composable
fun StatBar(base: Int, value: Int, modifier: Modifier = Modifier, max: Int = 255, color: Color = MaterialTheme.colorScheme.primary) {
    require(max > 0)
    val c = MaterialTheme.colorScheme
    val gain = MaterialTheme.pokiColors.success
    Canvas(modifier.fillMaxWidth().height(12.dp)) {
        drawBlockBar(minOf(base, value).toFloat() / max, value.toFloat() / max, color, gain, c.surfaceContainerHighest, c.outline)
    }
}

@Composable
internal fun StatBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val dragon = LocalPokiTypeColors.current["dragon"].accent
    StatBar(150, 150, color = dragon)
    StatBar(150, 200, color = dragon)
    StatBar(150, 135, color = dragon)
}

@Preview(showBackground = true) @Composable private fun StatBarLight() = PokiHelpTheme(darkTheme = false) { Surface { StatBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun StatBarDark() = PokiHelpTheme(darkTheme = true) { Surface { StatBarSamples() } }
```

`UsageBar.kt` (Inter label, Departure Mono 22 %, 10dp track):

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType

@Composable
fun UsageBar(label: String, percent: Double, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.pokiType.body, fontWeight = FontWeight.SemiBold)
            Text(formatPercent(percent), style = MaterialTheme.pokiType.number22)
        }
        Canvas(Modifier.fillMaxWidth().height(10.dp)) {
            val f = (percent / 100.0).toFloat()
            drawBlockBar(f, f, color, color, c.surfaceContainerHighest, c.outline)
        }
    }
}

@Composable
internal fun UsageBarSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    UsageBar("Rillaboom", 63.8, color = LocalPokiTypeColors.current["grass"].accent)
    UsageBar("Sneasler", 37.1, color = LocalPokiTypeColors.current["fighting"].accent)
}

@Preview(showBackground = true) @Composable private fun UsageLight() = PokiHelpTheme(darkTheme = false) { Surface { UsageBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun UsageDark() = PokiHelpTheme(darkTheme = true) { Surface { UsageBarSamples() } }
```

- [ ] **Step 6: Rewrite `SpSlider.kt`** (16dp gold block track, 20×36 raised thumb, Departure Mono value tile; API unchanged):

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.roundToInt

/** Stat Points for one stat: label, 0..[max] slider, value tile. The caller enforces the total budget. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpSlider(label: String, value: Int, onValueChange: (Int) -> Unit, modifier: Modifier = Modifier, max: Int = 32) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.widthIn(min = 56.dp), style = MaterialTheme.pokiType.body)
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..max.toFloat(),
            modifier = Modifier.weight(1f).semantics { contentDescription = label; stateDescription = "$value of $max SP" },
            thumb = {
                Box(Modifier.size(20.dp, 36.dp).pixelSurface(
                    shape = PixelShapes.c2, fill = c.surfaceContainerLowest, borderColor = c.outline, shadowColor = ext.shadow,
                    shadowOffset = 2.dp, bevel = true, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
                ))
            },
            track = { state ->
                val f = (state.value - state.valueRange.start) / (state.valueRange.endInclusive - state.valueRange.start)
                Canvas(Modifier.fillMaxWidth().height(16.dp)) { drawBlockBar(f, f, c.primaryContainer, c.primaryContainer, c.surfaceContainerHighest, c.outline) }
            },
        )
        Box(Modifier.widthIn(min = 48.dp).height(44.dp).pixelSurface(
            shape = PixelShapes.c4, fill = c.inverseSurface, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 0.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ), contentAlignment = Alignment.Center) {
            Text(value.toString(), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.pokiType.number22, color = c.inverseOnSurface, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun SpSliderSamples() = Column(Modifier.padding(16.dp)) {
    SpSlider("Atk", 20, {})
    SpSlider("HP", 0, {})
}

@Preview(showBackground = true) @Composable private fun SpSliderLight() = PokiHelpTheme(darkTheme = false) { Surface { SpSliderSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SpSliderDark() = PokiHelpTheme(darkTheme = true) { Surface { SpSliderSamples() } }
```

- [ ] **Step 7: Rewrite `WeaknessGroup.kt`** (keeps `weaknessLabel` exactly; adds `pillText`; card per group as in `detail-matchups_*.png`):

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** ×4 -> ("×4", "Weak"). Used for the word and TalkBack. */
fun weaknessLabel(multiplier: Double): Pair<String, String> = when (multiplier) {
    4.0 -> "×4" to "Weak"
    2.0 -> "×2" to "Weak"
    0.5 -> "×½" to "Resists"
    0.25 -> "×¼" to "Resists"
    0.0 -> "×0" to "Immune"
    else -> throw IllegalArgumentException("Unsupported multiplier $multiplier")
}

/** The 14-bit pill text: "4×", "2×", "½", "¼", "0". */
fun pillText(multiplier: Double): String = when (multiplier) {
    4.0 -> "4×"
    2.0 -> "2×"
    0.5 -> "½"
    0.25 -> "¼"
    0.0 -> "0"
    else -> throw IllegalArgumentException("Unsupported multiplier $multiplier")
}

/** One WeaknessGroup card: 56×40 Departure Mono pill, Silkscreen word, type chips. An empty [types] list reads "None". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeaknessGroup(multiplier: Double, types: List<String>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val word = weaknessLabel(multiplier).second
    val (bg, fg) = when (multiplier) {
        4.0 -> c.error to c.onError
        2.0 -> c.errorContainer to c.onErrorContainer
        0.5 -> ext.successContainer to ext.onSuccessContainer
        0.25 -> ext.success to ext.onSuccess
        else -> c.inverseSurface to c.inverseOnSurface
    }
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.pixelSurface(
            shape = PixelShapes.c6, fill = c.surfaceContainerLow, borderColor = c.outline, shadowColor = ext.cardShadow,
            shadowOffset = 4.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp, 40.dp).pixelSurface(
            shape = PixelShapes.c4, fill = bg, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ), contentAlignment = Alignment.Center) {
            Text(pillText(multiplier), style = MaterialTheme.pokiType.number22, color = fg)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(word.uppercase(), style = MaterialTheme.pokiType.pixel16, color = c.onSurfaceVariant)
            if (types.isEmpty()) Text("None", style = MaterialTheme.pokiType.body)
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                types.forEach { TypeChip(it) }
            }
        }
    }
}

@Composable
internal fun WeaknessSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
    WeaknessGroup(4.0, listOf("Ice"))
    WeaknessGroup(2.0, listOf("Dragon", "Fairy"))
    WeaknessGroup(0.5, listOf("Fire", "Poison", "Rock"))
    WeaknessGroup(0.25, emptyList())
    WeaknessGroup(0.0, listOf("Electric"))
}

@Preview(showBackground = true, heightDp = 640) @Composable private fun WeaknessLight() = PokiHelpTheme(darkTheme = false) { Surface { WeaknessSamples() } }
@Preview(showBackground = true, heightDp = 640, backgroundColor = 0xFF121430) @Composable private fun WeaknessDark() = PokiHelpTheme(darkTheme = true) { Surface { WeaknessSamples() } }
```

- [ ] **Step 8: Rewrite `KoVerdictBadge.kt` and create `ThreatMatrixCell.kt`.**

`KoVerdictBadge.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText

/** Red OHKO + warn, yellow nHKO / % chance + clock, green Safe + shield (handoff §1). Text from badgeText(). */
@Composable
fun KoVerdictBadge(text: String, kind: VerdictKind, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val (bg, fg, icon) = when (kind) {
        VerdictKind.OHKO -> Triple(c.error, c.onError, PixelIcons.Warn)
        VerdictKind.GUARANTEED, VerdictKind.CHANCE -> Triple(ext.warningContainer, ext.onWarningContainer, PixelIcons.Clock)
        VerdictKind.SURVIVES -> Triple(ext.successContainer, ext.onSuccessContainer, PixelIcons.Shield)
    }
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = text }.pixelSurface(
            shape = PixelShapes.c2, fill = bg, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PixelIcon(icon, null, tint = fg)
        Text(text.uppercase(), style = MaterialTheme.pokiType.pixel16, color = fg, maxLines = 1)
    }
}

@Composable
internal fun BadgeSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    KoVerdictBadge(badgeText(KoResult(1, 1.0)), VerdictKind.OHKO)
    KoVerdictBadge(badgeText(KoResult(2, 1.0)), VerdictKind.GUARANTEED)
    KoVerdictBadge(badgeText(KoResult(2, 0.078125)), VerdictKind.CHANCE)
    KoVerdictBadge(badgeText(null), VerdictKind.SURVIVES)
}

@Preview(showBackground = true) @Composable private fun BadgeLight() = PokiHelpTheme(darkTheme = false) { Surface { BadgeSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun BadgeDark() = PokiHelpTheme(darkTheme = true) { Surface { BadgeSamples() } }
```

`ThreatMatrixCell.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

enum class ThreatOutcome(val label: String) { Survives("Survives"), KOd("KO'd"), Faster("Faster"), Roll("Roll") }

/** Team calc grid cell: Survives shield / KO'd cross / Faster bolt / Roll clock, icon above the word. */
@Composable
fun ThreatMatrixCell(outcome: ThreatOutcome, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val (bg, fg, icon) = when (outcome) {
        ThreatOutcome.Survives -> Triple(ext.successContainer, ext.onSuccessContainer, PixelIcons.Shield)
        ThreatOutcome.KOd -> Triple(c.errorContainer, c.onErrorContainer, PixelIcons.Cross)
        ThreatOutcome.Faster -> Triple(c.secondaryContainer, c.onSecondaryContainer, PixelIcons.Bolt)
        ThreatOutcome.Roll -> Triple(ext.warningContainer, ext.onWarningContainer, PixelIcons.Clock)
    }
    Column(
        modifier.widthIn(min = 72.dp).heightIn(min = 56.dp).semantics(mergeDescendants = true) {}.pixelSurface(
            shape = PixelShapes.c4, fill = bg, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PixelIcon(icon, null, tint = fg)
        Text(outcome.label.uppercase(), style = MaterialTheme.pokiType.pixel16, color = fg, maxLines = 1)
    }
}

@Composable
internal fun ThreatCellSamples() = FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    ThreatOutcome.entries.forEach { ThreatMatrixCell(it) }
}

@Preview(showBackground = true) @Composable private fun ThreatLight() = PokiHelpTheme(darkTheme = false) { Surface { ThreatCellSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ThreatDark() = PokiHelpTheme(darkTheme = true) { Surface { ThreatCellSamples() } }
```

- [ ] **Step 9: `components/CalcResultCard.kt` (gold result card + HP bar).**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.HpBarColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText

/**
 * HP bar on the gold card (fixed colors, handoff §1): ink border, track, HP left up to [hpLeft], 2dp hatch stripes
 * up to [rollEnd] (the roll range), and a tick at 50% when Sitrus is held. Fractions of max HP, 0..1.
 */
@Composable
fun HpBar(hpLeft: Float, rollEnd: Float, sitrusTick: Boolean, contentDescription: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().semantics { this.contentDescription = contentDescription }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.height(20.dp).background(HpBarColors.Ink).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
            Text("HP", style = MaterialTheme.pokiType.pixel16, color = HpBarColors.RollA)
        }
        Canvas(Modifier.weight(1f).height(20.dp)) {
            val b = kotlin.math.round(2.dp.toPx())
            drawRect(HpBarColors.Ink)
            val l = b; val t = b; val w = size.width - 2 * b; val h = size.height - 2 * b
            drawRect(HpBarColors.Track, Offset(l, t), Size(w, h))
            val x0 = w * hpLeft.coerceIn(0f, 1f)
            val x1 = w * rollEnd.coerceIn(0f, 1f)
            drawRect(HpBarColors.HpLeft, Offset(l, t), Size(x0, h))
            clipRect(left = l + x0, top = t, right = l + x1, bottom = t + h) {
                val stripe = kotlin.math.round(2.dp.toPx())
                var x = l + x0; var i = 0
                while (x < l + x1) { drawRect(if (i % 2 == 0) HpBarColors.RollA else HpBarColors.RollB, Offset(x, t), Size(stripe, h)); x += stripe; i++ }
            }
            if (sitrusTick) drawRect(HpBarColors.Ink, Offset(l + w / 2 - b / 2, 0f), Size(b, size.height))
        }
    }
}

/** Handoff calc result card on gold: Silkscreen 16 headline, verdict badge, Departure Mono 44 %, JetBrains Mono rolls line, HP bar, legend. */
@Composable
fun CalcResultCard(
    headline: String, badge: String, kind: VerdictKind, percent: String, percentDescription: String,
    rollsLine: String, hpLeft: Float, rollEnd: Float, sitrusTick: Boolean, hpDescription: String,
    modifier: Modifier = Modifier, footer: @Composable ColumnScope.() -> Unit = {},
) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    val t = MaterialTheme.pokiType
    Column(
        modifier.fillMaxWidth().pixelSurface(
            shape = PixelShapes.c6, fill = c.primaryContainer, borderColor = c.outline, shadowColor = ext.cardShadow,
            shadowOffset = 4.dp, bevel = true, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(headline.uppercase(), Modifier.weight(1f).semantics { heading(); contentDescription = headline }, style = t.pixel16, color = c.onPrimaryContainer)
            KoVerdictBadge(badge, kind)
        }
        Text(percent, Modifier.semantics { contentDescription = percentDescription }, style = t.number44, color = c.onPrimaryContainer)
        Text(rollsLine, style = t.table14, color = c.onPrimaryContainer)
        HpBar(hpLeft, rollEnd, sitrusTick, hpDescription)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendSwatch(HpBarColors.HpLeft, "HP left")
            LegendSwatch(HpBarColors.RollA, "Roll range")
        }
        footer()
    }
}

@Composable
private fun LegendSwatch(color: Color, label: String) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(12.dp).background(HpBarColors.Ink).padding(2.dp).background(color))
    Text(label, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onPrimaryContainer)
}

@Composable
internal fun CalcResultSamples() = Column(Modifier.padding(16.dp)) {
    // Handoff §4/§5 example: 94–112 of 202 HP, 7.8% chance to 2HKO with Sitrus.
    CalcResultCard(
        headline = "Earthquake → Incineroar", badge = badgeText(KoResult(2, 0.078125)), kind = VerdictKind.CHANCE,
        percent = "46.5–55.4%", percentDescription = "46.5 to 55.4% of HP", rollsLine = "94–112 of 202 HP · 16 rolls",
        hpLeft = 1f - 112f / 202f, rollEnd = 1f - 94f / 202f, sitrusTick = true, hpDescription = "HP left after the hit: 44.6% to 53.5%",
    )
}

@Preview(showBackground = true) @Composable private fun ResultLight() = PokiHelpTheme(darkTheme = false) { Surface { CalcResultSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun ResultDark() = PokiHelpTheme(darkTheme = true) { Surface { CalcResultSamples() } }
```

(The calc screen keeps its own `ResultCard` until Step 6, which swaps it for this component and adds the count-up.)

- [ ] **Step 10: `TrendChart.kt`.**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType
import kotlin.math.round

/** Stepped 4dp primary line over 2 gridlines with a square end marker. [points] are 0..1, oldest first. */
@Composable
fun TrendChart(points: List<Float>, contentDescription: String, modifier: Modifier = Modifier) {
    require(points.size >= 2)
    val c = MaterialTheme.colorScheme
    Canvas(modifier.fillMaxWidth().height(96.dp).semantics { this.contentDescription = contentDescription }) {
        val line = round(4.dp.toPx())
        val grid = round(2.dp.toPx())
        val marker = round(12.dp.toPx())
        for (g in listOf(1f / 3, 2f / 3)) drawRect(c.outlineVariant, Offset(0f, round(size.height * g)), Size(size.width - marker, grid))
        val stepW = (size.width - marker) / points.size
        fun y(p: Float) = round((size.height - line - marker / 2) * (1f - p.coerceIn(0f, 1f)) + marker / 2)
        points.forEachIndexed { i, p ->
            val x = round(i * stepW)
            drawRect(c.primary, Offset(x, y(p)), Size(round(stepW) + line, line))
            if (i > 0) {
                val top = minOf(y(p), y(points[i - 1])); val bottom = maxOf(y(p), y(points[i - 1]))
                drawRect(c.primary, Offset(x, top), Size(line, bottom - top + line))
            }
        }
        val endX = round(points.size * stepW); val endY = y(points.last()) + line / 2 - marker / 2
        drawRect(c.outline, Offset(endX - marker / 2, endY), Size(marker, marker))
        drawRect(c.primaryContainer, Offset(endX - marker / 2 + grid, endY + grid), Size(marker - 2 * grid, marker - 2 * grid))
    }
}

@Composable
internal fun TrendChartSamples() = Column(Modifier.padding(16.dp)) {
    PixelCardFree {
        TrendChart(listOf(0.1f, 0.2f, 0.35f, 0.5f, 0.65f, 0.8f, 0.9f), "Style specimen, not data")
        Text("Style specimen: stepped 4dp line, 2 gridlines, square end marker. Not data.", style = MaterialTheme.pokiType.caption)
    }
}

/** Local frame so this file doesn't depend on Task 2's PixelCard (parallel tasks). */
@Composable
private fun PixelCardFree(content: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().padding(8.dp)) { content() }

@Preview(showBackground = true) @Composable private fun TrendLight() = PokiHelpTheme(darkTheme = false) { Surface { TrendChartSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TrendDark() = PokiHelpTheme(darkTheme = true) { Surface { TrendChartSamples() } }
```

- [ ] **Step 11: Run the tests and the build.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL; `badgeTextFollowsThe14BitRules`, `badgeTextOnTheHandoffExample` and `pillsUseTheMockText` PASS with every existing test.

- [ ] **Step 12: Commit.**

```bash
git add app/src/main/java/app/pokihelp/core/domain/damage/KoChance.kt app/src/main/java/app/pokihelp/feature/calc/CalcResultCard.kt app/src/main/java/app/pokihelp/core/designsystem/components app/src/test
git commit -m "Add 14-bit data components and verdict badge text (OHKO, 2HKO, 7.8% 2HKO, Safe)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Containers, rows and the sprite slot

**Files:**
- Create: `components/SpriteSlot.kt`, `components/PokemonListRow.kt`, `components/MoveRow.kt`, `components/DashedDivider.kt`, `components/TeamCard.kt`, `components/PixelBottomSheet.kt`, `components/PixelSnackbar.kt`
- Modify (same public signature): `components/SpriteDisc.kt` (delegates to `SpriteSlot`), `components/SkeletonBlock.kt`, `components/EmptyState.kt` (adds a Bitto overload)

**Interfaces:**
- Consumes: Step 1 tokens and `rememberReducedMotion()`; Task 1 `PixelArt`, `PixelIcons`, `PixelImage`, `PixelIcon`, `Bitto`, `BittoPose`, `PedestalSize`; existing `TypeChip`, `Sprites`, `MoveCategoryColors`.
- Produces:
  - `@Composable fun SpriteSlot(spriteId: String?, primaryType: String, size: Dp, modifier: Modifier = Modifier, shiny: Boolean = false, contentDescription: String?, containerColor: Color? = null)` (same parameters as `SpriteDisc`).
  - `@Composable fun PokemonListRow(number: Int, name: String, types: List<String>, spriteId: String?, modifier: Modifier = Modifier, trailingValue: String? = null, trailingLabel: String? = null, onClick: (() -> Unit)? = null, spriteModifier: Modifier = Modifier)`
  - `@Composable fun MoveCategoryTile(category: String, modifier: Modifier = Modifier, size: Dp = 32.dp)`; `@Composable fun MoveRow(name: String, type: String, category: String, power: Int, accuracy: Int?, pp: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null)`
  - `@Composable fun DashedDivider(modifier: Modifier = Modifier)`
  - `data class TeamMember(val spriteId: String?, val primaryType: String, val name: String)`; `@Composable fun TeamCard(name: String, score: Int?, members: List<TeamMember>, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null)`
  - `@Composable fun PixelBottomSheet(onDismissRequest: () -> Unit, modifier: Modifier = Modifier, sheetState: SheetState = rememberModalBottomSheetState(), content: @Composable ColumnScope.() -> Unit)`
  - `@Composable fun PixelSnackbar(message: String, modifier: Modifier = Modifier, icon: ImageVector = PixelIcons.Info, actionLabel: String? = null, onAction: () -> Unit = {})` and `@Composable fun PixelSnackbar(data: SnackbarData, modifier: Modifier = Modifier)`
  - `EmptyState(icon: Int, …)` unchanged; new `@Composable fun EmptyState(pose: BittoPose, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null)`

- [ ] **Step 1: `SpriteSlot.kt` and `SpriteDisc.kt`.**

`SpriteSlot.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PedestalSize
import app.pokihelp.core.designsystem.art.PixelArt
import app.pokihelp.core.domain.Sprites
import coil3.compose.SubcomposeAsyncImage
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip

/** Type-tinted tile + pedestal + sprite, or the silhouette while it loads or isn't cached (handoff §1 SpriteSlot). */
@Composable
fun SpriteSlot(
    spriteId: String?,
    primaryType: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shiny: Boolean = false,
    contentDescription: String?,
    containerColor: Color? = null,
) {
    val t = LocalPokiTypeColors.current[primaryType]
    val pedestalSize = when { size < 64.dp -> PedestalSize.Small; size < 112.dp -> PedestalSize.Medium; else -> PedestalSize.Large }
    val highlight = MaterialTheme.colorScheme.surfaceContainerLowest
    val pedestal = remember(pedestalSize, t, highlight) { PixelArt.pedestal(pedestalSize, t.accent, t.rim, highlight) }
    Box(
        modifier.size(size).semantics { if (contentDescription != null) this.contentDescription = contentDescription }
            .clip(if (size <= 32.dp) PixelShapes.c2 else PixelShapes.c4).background(containerColor ?: t.tint),
        contentAlignment = Alignment.BottomCenter,
    ) {
        PixelImage(pedestal, size * 0.8f, null, Modifier.padding(bottom = size * 0.06f))
        val silhouette: @Composable () -> Unit = { PixelImage(PixelArt.Silhouette, size * 0.5f, null, tint = t.onTint.copy(alpha = 0.45f)) }
        Box(Modifier.size(size * 0.8f).padding(bottom = size * 0.1f), contentAlignment = Alignment.Center) {
            if (spriteId == null) silhouette()
            // shortcut: the sprite source is Showdown HOME renders (smooth, not pixel art), so Coil's default filtering and
            // ContentScale.Fit stay; switch to FilterQuality.None + pixelScale() once the user picks a pixel sprite source.
            else SubcomposeAsyncImage(
                model = Sprites.home(spriteId, shiny), contentDescription = null, modifier = Modifier.size(size * 0.8f),
                contentScale = ContentScale.Fit, loading = { silhouette() }, error = { silhouette() },
            )
        }
    }
}

@Composable
internal fun SpriteSlotSamples() = Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
    SpriteSlot(null, "dragon", 56.dp, contentDescription = "Garchomp")
    SpriteSlot(null, "fire", 96.dp, contentDescription = "Incineroar")
    SpriteSlot(null, "dragon", 144.dp, contentDescription = "Garchomp")
}

@Preview(showBackground = true) @Composable private fun SlotLight() = PokiHelpTheme(darkTheme = false) { Surface { SpriteSlotSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SlotDark() = PokiHelpTheme(darkTheme = true) { Surface { SpriteSlotSamples() } }
```

Replace the whole body of `SpriteDisc.kt` with a delegate (keeps every existing call and the shared-element modifier working):

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/** Kept for existing callers; the 14-bit look is SpriteSlot. Screens switch to SpriteSlot in Steps 4–7, then this goes. */
@Composable
fun SpriteDisc(
    spriteId: String?,
    primaryType: String,
    size: Dp,
    modifier: Modifier = Modifier,
    shiny: Boolean = false,
    contentDescription: String?,
    containerColor: Color? = null,
) = SpriteSlot(spriteId, primaryType, size, modifier, shiny, contentDescription, containerColor)
```

- [ ] **Step 2: `DashedDivider.kt` and `MoveRow.kt`.**

`DashedDivider.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlin.math.round

/** 2dp dashes in outlineVariant between list rows; dash and gap 4dp (the 4dp base grid). */
@Composable
fun DashedDivider(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(2.dp)) {
        val dash = round(4.dp.toPx())
        var x = 0f
        while (x < size.width) { drawRect(color, Offset(x, 0f), Size(minOf(dash, size.width - x), size.height)); x += 2 * dash }
    }
}
```

`MoveRow.kt` (60dp; category tile with ink icon; JetBrains Mono numbers):

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.MoveCategoryColors
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType

/** Physical burst / Special rings / Status half-circle, ink icon on the category fill (handoff move category colors). */
@Composable
fun MoveCategoryTile(category: String, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val (fill, icon) = when (category) {
        "Physical" -> MoveCategoryColors.Physical to PixelIcons.Physical
        "Special" -> MoveCategoryColors.Special to PixelIcons.Special
        else -> MoveCategoryColors.Status to PixelIcons.Status
    }
    Box(modifier.size(size).background(fill, PixelShapes.c2).semantics { contentDescription = category }, contentAlignment = Alignment.Center) {
        PixelIcon(icon, null, tint = MoveCategoryColors.OnTile)
    }
}

/** 60dp move row: category tile, name + type chip, PWR / ACC / PP in JetBrains Mono ("—" when the move has none). */
@Composable
fun MoveRow(name: String, type: String, category: String, power: Int, accuracy: Int?, pp: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MoveCategoryTile(category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(name, style = t.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
            TypeChip(type, size = ChipSize.Sm)
        }
        Text(if (power > 0) power.toString() else "—", Modifier.semantics { contentDescription = if (power > 0) "power $power" else "no power" }, style = t.table14, fontWeight = FontWeight.Bold)
        Text(accuracy?.toString() ?: "—", Modifier.semantics { contentDescription = accuracy?.let { "accuracy $it" } ?: "never misses" }, style = t.table14, color = c.onSurfaceVariant)
        Text(pp.toString(), Modifier.semantics { contentDescription = "$pp PP" }, style = t.table14, color = c.onSurfaceVariant)
    }
}

@Composable
internal fun MoveRowSamples() = Column(Modifier.padding(16.dp)) {
    MoveRow("Earthquake", "Ground", "Physical", 100, 100, 10)
    DashedDivider()
    MoveRow("Draco Meteor", "Dragon", "Special", 130, 90, 5)
    DashedDivider()
    MoveRow("Protect", "Normal", "Status", 0, null, 10)
}

@Preview(showBackground = true) @Composable private fun MoveRowLight() = PokiHelpTheme(darkTheme = false) { Surface { MoveRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun MoveRowDark() = PokiHelpTheme(darkTheme = true) { Surface { MoveRowSamples() } }
```

(Check PP values against `champions.json` if you change the samples: Earthquake 10, Draco Meteor 5, Protect 10.)

- [ ] **Step 3: `PokemonListRow.kt` and `TeamCard.kt`.**

`PokemonListRow.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pokiType

/** 72dp row: sprite tile with pedestal, Departure Mono number, Inter Bold name, type chips, optional value (e.g. BST). */
@Composable
fun PokemonListRow(
    number: Int, name: String, types: List<String>, spriteId: String?, modifier: Modifier = Modifier,
    trailingValue: String? = null, trailingLabel: String? = null, onClick: (() -> Unit)? = null, spriteModifier: Modifier = Modifier,
) {
    val t = MaterialTheme.pokiType
    Row(
        modifier.fillMaxWidth().heightIn(min = 72.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteSlot(spriteId, types.first(), 56.dp, spriteModifier, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                Text(number.toString(), style = t.number22, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(name, style = t.cardTitle, maxLines = 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { types.forEach { TypeChip(it, size = ChipSize.Sm) } }
        }
        if (trailingValue != null) Column(horizontalAlignment = Alignment.End) {
            Text(trailingValue, style = t.number22)
            if (trailingLabel != null) Text(trailingLabel.uppercase(), style = t.pixel16, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun PokemonRowSamples() = Column(Modifier.padding(16.dp)) {
    PokemonListRow(445, "Garchomp", listOf("Dragon", "Ground"), null, trailingValue = "600", trailingLabel = "BST", onClick = {})
    DashedDivider()
}

@Preview(showBackground = true) @Composable private fun RowLight() = PokiHelpTheme(darkTheme = false) { Surface { PokemonRowSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun RowDark() = PokiHelpTheme(darkTheme = true) { Surface { PokemonRowSamples() } }
```

`TeamCard.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

data class TeamMember(val spriteId: String?, val primaryType: String, val name: String)

/** Card with the team name (Inter Bold 17), score (Departure Mono 22) and six sprite slots. */
@Composable
fun TeamCard(name: String, score: Int?, members: List<TeamMember>, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Column(
        modifier.fillMaxWidth().pixelSurface(
            shape = PixelShapes.c6, fill = c.surfaceContainerLow, borderColor = c.outline, shadowColor = ext.cardShadow,
            shadowOffset = 4.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "$name${score?.let { ", score $it" } ?: ""}, " + members.joinToString { it.name } }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.pokiType.cardTitle)
            if (score != null) Text(score.toString(), style = MaterialTheme.pokiType.number22)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            members.take(6).forEach { SpriteSlot(it.spriteId, it.primaryType, 48.dp, Modifier.weight(1f, fill = false), contentDescription = null) }
        }
    }
}

@Composable
internal fun TeamCardSamples() = Column(Modifier.padding(16.dp)) {
    // Handoff §5 sample team "Rain Balance" (score 89). Sprites load at runtime; previews show silhouettes.
    TeamCard("Rain Balance", 89, listOf(
        TeamMember("garchomp", "dragon", "Garchomp"), TeamMember("incineroar", "fire", "Incineroar"),
        TeamMember("rillaboom", "grass", "Rillaboom"), TeamMember("sneasler", "fighting", "Sneasler"),
        TeamMember("pelipper", "water", "Pelipper"), TeamMember("greninja", "water", "Greninja"),
    ))
}

@Preview(showBackground = true) @Composable private fun TeamLight() = PokiHelpTheme(darkTheme = false) { Surface { TeamCardSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TeamDark() = PokiHelpTheme(darkTheme = true) { Surface { TeamCardSamples() } }
```

- [ ] **Step 4: `PixelBottomSheet.kt` and `PixelSnackbar.kt`.**

`PixelBottomSheet.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.pixelBorder
import app.pokihelp.core.designsystem.pokiType

/** M3 ModalBottomSheet restyled: c8 top corners, 2dp outline border, no shadow, 55% scrim, 3-dash handle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.pixelBorder(color = c.outline, shape = PixelShapes.c8Top),
        sheetState = sheetState,
        shape = PixelShapes.c8Top,
        containerColor = c.surfaceContainerLow,
        contentColor = c.onSurface,
        tonalElevation = 0.dp,
        scrimColor = c.scrim.copy(alpha = 0.55f),
        dragHandle = { SheetHandle() },
        content = content,
    )
}

@Composable
private fun SheetHandle() = Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    repeat(3) { Box(Modifier.size(8.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant)) }
}

/** Static look of the sheet for previews and the gallery (a modal sheet can't render inline). */
@Composable
internal fun BottomSheetSamples() = Column(Modifier.padding(16.dp)) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow, PixelShapes.c8Top)
            .pixelBorder(color = MaterialTheme.colorScheme.outline, shape = PixelShapes.c8Top).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SheetHandle()
        Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ROUGH SKIN", style = MaterialTheme.pokiType.pixel24Bold)
            Text("Attackers that make contact lose 1/8 of their max HP.", style = MaterialTheme.pokiType.body)
        }
    }
}

@Preview(showBackground = true) @Composable private fun SheetLight() = PokiHelpTheme(darkTheme = false) { Surface { BottomSheetSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SheetDark() = PokiHelpTheme(darkTheme = true) { Surface { BottomSheetSamples() } }
```

(The handoff's stepped sheet slide — 4 steps of 16dp over 160ms — is not possible through M3 1.5's `ModalBottomSheet`, which has no animation-spec parameter. The sheet keeps M3's slide, which already follows the system animator scale. Reported, not built.)

(`ROUGH SKIN`'s text is the mock's; real sheets use the data's description.)

`PixelSnackbar.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/** inverseSurface bar: icon + text + optional action (Silkscreen, inversePrimary). */
@Composable
fun PixelSnackbar(message: String, modifier: Modifier = Modifier, icon: ImageVector = PixelIcons.Info, actionLabel: String? = null, onAction: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp).pixelSurface(
            shape = PixelShapes.c4, fill = c.inverseSurface, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
        ).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PixelIcon(icon, null, tint = c.inverseOnSurface)
        Text(message, Modifier.weight(1f).padding(vertical = 12.dp), style = MaterialTheme.pokiType.body, color = c.inverseOnSurface)
        if (actionLabel != null) TextButton(onAction) { Text(actionLabel.uppercase(), style = MaterialTheme.pokiType.pixel16, color = c.inversePrimary) }
    }
}

/** For SnackbarHost: `SnackbarHost(state) { PixelSnackbar(it) }`. */
@Composable
fun PixelSnackbar(data: SnackbarData, modifier: Modifier = Modifier) =
    PixelSnackbar(data.visuals.message, modifier, actionLabel = data.visuals.actionLabel, onAction = data::performAction)

@Composable
internal fun SnackbarSamples() = Column {
    PixelSnackbar("Data updated to Reg M-D", icon = PixelIcons.Check, actionLabel = "Details")
    PixelSnackbar("Couldn't check — try again later", icon = PixelIcons.Warn)
}

@Preview(showBackground = true) @Composable private fun SnackLight() = PokiHelpTheme(darkTheme = false) { Surface { SnackbarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SnackDark() = PokiHelpTheme(darkTheme = true) { Surface { SnackbarSamples() } }
```

- [ ] **Step 5: Restyle `SkeletonBlock.kt` and extend `EmptyState.kt`.**

`SkeletonBlock.kt` (same signature; surfaceContainerHighest blocks; c4 default; step-pulse off with reduced motion):

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion

/** Size it with [modifier]. Blocks in surfaceContainerHighest; a 2-step pulse, static with reduced motion. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = PixelShapes.c4) {
    val alpha = if (rememberReducedMotion()) 1f else rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.6f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600, easing = PokiMotion.steps(2)), RepeatMode.Reverse), label = "alpha",
    ).value
    Box(modifier.alpha(alpha).background(MaterialTheme.colorScheme.surfaceContainerHighest, shape))
}

@Composable
internal fun SkeletonSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    repeat(2) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(Modifier.size(56.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(Modifier.width(200.dp).height(12.dp), PixelShapes.c2)
                SkeletonBlock(Modifier.width(120.dp).height(20.dp), PixelShapes.c2)
            }
        }
    }
}

@Preview(showBackground = true) @Composable private fun SkeletonLight() = PokiHelpTheme(darkTheme = false) { Surface { SkeletonSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SkeletonDark() = PokiHelpTheme(darkTheme = true) { Surface { SkeletonSamples() } }
```

If Step 1's step-easing is not named `PokiMotion.steps(n)`, use its real name (grep `Easing` in the `PokiMotion` file). `tween(600)` is the handoff's 600ms frame (sprite idle bob timing); the skeleton has no handoff timing of its own.

`EmptyState.kt` (keep the `icon: Int` version, restyled; add the Bitto version):

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.R
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.pokiType

/** Existing callers (Material symbol icon). Screens move to the Bitto version in Steps 4–7. */
@Composable
fun EmptyState(icon: Int, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) =
    EmptyStateLayout(modifier, { Icon(painterResource(icon), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }, title, body, action)

/** Handoff EmptyState: Bitto pose at 3× + Silkscreen title + body + one button. */
@Composable
fun EmptyState(pose: BittoPose, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) =
    EmptyStateLayout(modifier, { Bitto(pose, 72.dp) }, title, body, action)

@Composable
private fun EmptyStateLayout(modifier: Modifier, art: @Composable () -> Unit, title: String, body: String, action: (@Composable () -> Unit)?) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        art()
        Text(title.uppercase(), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.pixel16, textAlign = TextAlign.Center)
        Text(body, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        action?.invoke()
    }
}

@Composable
internal fun EmptyStateSamples() = Column {
    EmptyState(BittoPose.Thinking, "No Pokémon found", "Check the spelling or clear filters.")
    EmptyState(R.drawable.ic_wifi_off, "You're offline", "Reconnect to load data.")
}

@Preview(showBackground = true) @Composable private fun EmptyLight() = PokiHelpTheme(darkTheme = false) { Surface { EmptyStateSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun EmptyDark() = PokiHelpTheme(darkTheme = true) { Surface { EmptyStateSamples() } }
```

(TalkBack reads the upper-cased title; it is a heading of several words, so it is read as words.)

- [ ] **Step 6: Build, test, commit.** No new pure logic, so no new unit test; the suite guards that screens still compile with the `SpriteDisc`, `SkeletonBlock` and `EmptyState` changes.

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/components
git commit -m "Add 14-bit sprite slot, list and move rows, team card, bottom sheet and snackbar; restyle skeleton and empty state

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Debug design gallery and Step 2 device check (STOP)

**Files:**
- Create: `app/src/debug/AndroidManifest.xml`
- Create: `app/src/debug/java/app/pokihelp/debug/DesignGalleryActivity.kt`
- Create: `app/src/debug/java/app/pokihelp/debug/DesignGallery.kt`

**Interfaces:**
- Consumes: every `internal …Samples()` from Tasks 1–4 (same module, so `internal` is visible from the debug source set), Step 1 tokens.
- Produces: an exported, debug-only activity `app.pokihelp/.debug.DesignGalleryActivity` with extras `theme` (`light` | `dark`) and `section` (a key below). `internal val gallerySections: MutableList<GallerySection>` that Task 7 appends to.

- [ ] **Step 1: Debug manifest.**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application>
        <!-- Debug builds only: the design gallery the controller screenshots against design/14bit. -->
        <activity
            android:name="app.pokihelp.debug.DesignGalleryActivity"
            android:exported="true"
            android:label="Design gallery"
            android:theme="@style/Theme.PokiHelp" />
    </application>
</manifest>
```

- [ ] **Step 2: `DesignGallery.kt`.**

```kotlin
package app.pokihelp.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.MoveCategoryColors
import app.pokihelp.core.designsystem.PixelCornerShape
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.*
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.ALL_TYPES

class GallerySection(val key: String, val title: String, val content: @Composable () -> Unit)

@Composable
private fun Swatch(name: String, bg: Color, fg: Color) =
    Box(Modifier.size(104.dp, 48.dp).background(bg).padding(4.dp)) { Text(name, color = fg, style = MaterialTheme.pokiType.caption) }

@Composable
private fun Roles(c: ColorScheme) = FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Swatch("surface", c.surface, c.onSurface); Swatch("contLowest", c.surfaceContainerLowest, c.onSurface)
    Swatch("contLow", c.surfaceContainerLow, c.onSurface); Swatch("container", c.surfaceContainer, c.onSurface)
    Swatch("contHigh", c.surfaceContainerHigh, c.onSurface); Swatch("contHighest", c.surfaceContainerHighest, c.onSurfaceVariant)
    Swatch("primary", c.primary, c.onPrimary); Swatch("primaryCont", c.primaryContainer, c.onPrimaryContainer)
    Swatch("secondary", c.secondary, c.onSecondary); Swatch("secondaryCont", c.secondaryContainer, c.onSecondaryContainer)
    Swatch("tertiary", c.tertiary, c.onTertiary); Swatch("tertiaryCont", c.tertiaryContainer, c.onTertiaryContainer)
    Swatch("error", c.error, c.onError); Swatch("errorCont", c.errorContainer, c.onErrorContainer)
    Swatch("inverse", c.inverseSurface, c.inverseOnSurface); Swatch("outline", c.outline, c.surface)
    Swatch("outlineVar", c.outlineVariant, c.onSurface)
}

@Composable
private fun Extended() {
    val e = MaterialTheme.pokiColors
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Swatch("success", e.success, e.onSuccess); Swatch("successCont", e.successContainer, e.onSuccessContainer)
        Swatch("warning", e.warning, e.onWarning); Swatch("warningCont", e.warningContainer, e.onWarningContainer)
        Swatch("shadow", e.shadow, Color.White); Swatch("cardShadow", e.cardShadow, Color.White)
        Swatch("bevelHi", e.bevelHi, MaterialTheme.colorScheme.onSurface); Swatch("bevelLo", e.bevelLo, MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Types() {
    val t = LocalPokiTypeColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { ALL_TYPES.forEach { TypeChip(it) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { ALL_TYPES.forEach { Swatch(it, t[it].tint, t[it].onTint) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { ALL_TYPES.forEach { Swatch(it, t[it].accent, Color.Black) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { listOf("Physical", "Special", "Status").forEach { MoveCategoryTile(it) } }
    }
}

@Composable
private fun Typography() {
    val t = MaterialTheme.pokiType
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("DISPLAY 48", style = t.pixel48); Text("HERO NAME 32", style = t.pixel32Bold); Text("SCREEN TITLE 24", style = t.pixel24Bold)
        Text("TAB · BUTTON · BADGE 16", style = t.pixel16); Text("46.5–55.4%", style = t.number44); Text("183 150 115", style = t.number22)
        Text("94 96 101 104 109 112", style = t.table14); Text("Title · Regulation M-D", style = t.cardTitle)
        Text("Body large for sentences.", style = t.bodyLarge); Text("Body medium for supporting text and lists.", style = t.body)
        Text("Caption 12 · never functional below 12sp", style = t.caption)
    }
}

@Composable
private fun ShapeTile(name: String, shape: PixelCornerShape, shadow: Int, pressed: Boolean = false, enabled: Boolean = true) {
    val c = MaterialTheme.colorScheme; val e = MaterialTheme.pokiColors
    Box(Modifier.size(88.dp, 56.dp).pixelSurface(
        shape = shape, fill = c.primaryContainer, borderColor = c.outline, shadowColor = e.shadow, shadowOffset = shadow.dp,
        bevel = true, pressed = pressed, enabled = enabled, bevelHi = e.bevelHi, bevelLo = e.bevelLo,
    ).padding(6.dp)) { Text(name, style = MaterialTheme.pokiType.caption, color = c.onPrimaryContainer) }
}

@Composable
private fun Shapes() = FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    ShapeTile("c2", PixelShapes.c2, 2); ShapeTile("c4", PixelShapes.c4, 2); ShapeTile("c6", PixelShapes.c6, 4); ShapeTile("c8", PixelShapes.c8, 4)
    ShapeTile("c8 top", PixelShapes.c8Top, 4); ShapeTile("c8 bottom", PixelShapes.c8Bottom, 4)
    ShapeTile("rest", PixelShapes.c4, 4); ShapeTile("pressed", PixelShapes.c4, 4, pressed = true); ShapeTile("disabled", PixelShapes.c4, 4, enabled = false)
}

/** Keys are single words so `adb shell am start --es section <key>` needs no quoting. */
internal val gallerySections = mutableListOf(
    GallerySection("colors", "Color roles") { Roles(MaterialTheme.colorScheme) },
    GallerySection("extended", "Extended colors") { Extended() },
    GallerySection("types", "Type and move colors") { Types() },
    GallerySection("typography", "Typography") { Typography() },
    GallerySection("shapes", "Pixel shapes and states") { Shapes() },
    GallerySection("art", "Pixel art") { PixelArtSamples() },
    GallerySection("buttons", "Buttons") { PixelButtonSamples() },
    GallerySection("chips", "Chips, segmented, tabs") { Column { TypeChipSamples(); PixelFilterChipSamples(); SegmentedSamples(); PixelTabRowSamples() } },
    GallerySection("bars", "Stat bar, SP slider, usage") { Column { StatBarSamples(); SpSliderSamples(); UsageBarSamples() } },
    GallerySection("verdicts", "Weakness pills, verdicts, threat cells") { Column { WeaknessSamples(); BadgeSamples(); ThreatCellSamples() } },
    GallerySection("result", "Calc result card") { CalcResultSamples() },
    GallerySection("rows", "Pokémon row, move row") { Column { PokemonRowSamples(); MoveRowSamples() } },
    GallerySection("cards", "Cards, team card, trend") { Column { PixelCardSamples(); TeamCardSamples(); TrendChartSamples() } },
    GallerySection("sprites", "Sprite slot") { SpriteSlotSamples() },
    GallerySection("search", "Search bar, snackbar, sheet") { Column { PixelSearchBarSamples(); SnackbarSamples(); BottomSheetSamples() } },
    GallerySection("empty", "Skeleton, empty state") { Column { SkeletonSamples(); EmptyStateSamples() } },
)

@Composable
fun DesignGallery(startKey: String?) {
    val start = gallerySections.indexOfFirst { it.key == startKey }.coerceAtLeast(0)
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        state = rememberLazyListState(initialFirstVisibleItemIndex = start),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        items(gallerySections, key = { it.key }) { s ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(s.title.uppercase(), style = MaterialTheme.pokiType.pixel24Bold)
                s.content()
            }
        }
    }
}
```

- [ ] **Step 3: `DesignGalleryActivity.kt`.**

```kotlin
package app.pokihelp.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.pokihelp.core.designsystem.PokiHelpTheme

/** adb shell am start -S -n app.pokihelp/.debug.DesignGalleryActivity --es theme dark --es section buttons */
class DesignGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dark = intent.getStringExtra("theme") == "dark"
        val section = intent.getStringExtra("section")
        setContent {
            PokiHelpTheme(darkTheme = dark) {
                Surface { Box(Modifier.systemBarsPadding()) { DesignGallery(section) } }
            }
        }
    }
}
```

- [ ] **Step 4: Build and confirm release is clean.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL. Then confirm the gallery is debug-only: `grep -rn "DesignGallery" app/src/main` prints nothing.

- [ ] **Step 5: Commit.**

```bash
git add app/src/debug
git commit -m "Add a debug-only design gallery for the 14-bit tokens and components

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

- [ ] **Step 6: Device check on `cma_16`.** Start the emulator if needed (`$ANDROID_HOME/emulator/emulator -avd cma_16 &`, then `adb wait-for-device`). Then:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
for theme in light dark; do
  for s in colors extended types typography shapes art buttons chips bars verdicts result rows cards sprites search empty; do
    adb shell am start -S -n app.pokihelp/.debug.DesignGalleryActivity --es theme $theme --es section $s
    sleep 2
    adb exec-out screencap -p > "<scratchpad>/s2-$s-$theme.png"
  done
done
```

Compare each screenshot with `design/14bit/tokens.png` (colors, types, typography, shapes), `components_light.png` / `components_dark.png` (everything else) and `pixel-art_light.png` (art). List every visible difference as fixed, intended or left for later. Expected, intended differences:
- Placeholder icons and Bitto are chunky 7×7 / 11×11 grids, not the final art.
- Weakness pills read "4×" etc. as the mock, but TalkBack uses the "×4 Weak" words.
- Segmented controls with `showCheck = true` show a check on the selected segment (the mock shows none); the top bar toggle has no check.
- Sprite slots show silhouettes for null sprites; HOME renders keep smooth filtering (open question for the user).
- The bottom sheet sample is static; the real sheet keeps M3's slide.

Also check: Silkscreen renders "É" and Departure Mono renders "–", "½", "¼" and "×" (if a glyph falls back to another font, report it; do not change sizes). Run `adb logcat -d | grep -i "FATAL\|AndroidRuntime"`: nothing from `app.pokihelp`. Launch the main app once (`adb shell am start -n app.pokihelp/.MainActivity`) and open Home, Calc, a Pokémon detail and Settings: they work as before (look may be mixed until Steps 4–7).

Fix clear defects (wrong role, size, missing border/shadow) in the owning component file, rebuild, re-screenshot, and commit with a message describing the fix.

- [ ] **Step 7: STOP.** Report the screenshot paths and the difference list. **Controller shows the user and waits for approval before Step 3.**

---

## STEP 3 — App shell

### Task 6: Pixel top app bar, pixel navigation bar and the shell

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/PixelTopAppBar.kt`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/components/PixelNavigationBar.kt`
- Modify: `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt` (tabs, `topBar`, `bottomBar`, `snackbarHost`, `MainTopBar`, `SubTopBar`, previews)
- Test: `app/src/test/java/app/pokihelp/ui/ShellTest.kt`

**Interfaces:**
- Consumes: Task 2 `PixelIconButton`, `PixelText`, `SegmentedControl(…, contentDescriptions)`, `PixelSurface`; Task 4 `PixelSnackbar`; Task 1 `PixelIcons`, `PixelIcon`, `Bitto`; Step 1 tokens.
- Produces:
  - `@Composable fun PixelTopAppBar(title: String?, modifier: Modifier = Modifier, navigationIcon: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {})` — M3 `TopAppBar` restyled; Silkscreen Bold 24 title; `title = null` hides it.
  - `class PixelNavItem(val label: String, val icon: ImageVector)`; `@Composable fun PixelNavigationBar(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier)` — M3 `NavigationBar` restyled: 88dp, surfaceContainer, 2dp top border + bevel, 32dp icons, Silkscreen 16 labels, gold 56×36 c4 tile with 2dp shadow on the active item. `selected = -1` selects nothing.
  - In `PokiHelpAppUi.kt`: `internal val FORMAT_TOGGLE = listOf("2v2" to "Doubles", "1v1" to "Singles")` (order = `BattleFormat.entries`).

Behaviour kept exactly: `Routes`, `goTop`, the detail route hides both bars, the snackbar's `navigationBarsPadding()` on the detail route, `contentWindowInsets` on the detail route, `SharedTransitionLayout` and the detail enter/pop transitions, search → Home and focus, M-D → Regulation, profile → Settings, the narrow (< 400dp) title hiding, status/nav bar icon colors.

- [ ] **Step 1: Write the failing test.** Create `ShellTest.kt`:

```kotlin
package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class ShellTest {
    /** The toggle selects by ordinal, so its order must stay Doubles, Singles. */
    @Test fun formatToggleMatchesBattleFormatOrder() {
        assertEquals(listOf(BattleFormat.DOUBLES, BattleFormat.SINGLES), BattleFormat.entries.toList())
        assertEquals(listOf("2v2", "1v1"), FORMAT_TOGGLE.map { it.first })
        assertEquals(listOf("Doubles", "Singles"), FORMAT_TOGGLE.map { it.second })
    }
}
```

- [ ] **Step 2: Run it and confirm it fails.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest --tests 'app.pokihelp.ui.ShellTest'`
Expected: compilation FAILS with "Unresolved reference: FORMAT_TOGGLE".

- [ ] **Step 3: `PixelTopAppBar.kt`.**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType

/** M3 TopAppBar restyled: background, no elevation, Silkscreen Bold 24 title (upper-case on screen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelTopAppBar(title: String?, modifier: Modifier = Modifier, navigationIcon: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    TopAppBar(
        title = {
            if (title != null) Text(
                title.uppercase(), Modifier.semantics { heading(); contentDescription = title },
                style = MaterialTheme.pokiType.pixel24Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        navigationIcon = { navigationIcon?.invoke() },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background, scrolledContainerColor = c.background, titleContentColor = c.onSurface),
    )
}

@Composable
internal fun TopAppBarSamples() = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    PixelTopAppBar("Home", actions = {
        PixelIconButton(PixelIcons.Search, "Search", {})
        Spacer(Modifier.width(10.dp))
        SegmentedControl(listOf("2v2", "1v1"), 0, {}, Modifier.width(116.dp), showCheck = false, contentDescriptions = listOf("Doubles", "Singles"))
    })
    PixelTopAppBar("Settings", navigationIcon = { PixelIconButton(PixelIcons.Back, "Back", {}) })
}

@Preview(showBackground = true) @Composable private fun TopBarLight() = PokiHelpTheme(darkTheme = false) { Surface { TopAppBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TopBarDark() = PokiHelpTheme(darkTheme = true) { Surface { TopAppBarSamples() } }
```

- [ ] **Step 4: `PixelNavigationBar.kt`.**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import kotlin.math.round

class PixelNavItem(val label: String, val icon: ImageVector)

/** M3 NavigationBar restyled (handoff §2): 88dp on surfaceContainer, 2dp outline top border + bevel, gold 56×36 c4 active tile. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelNavigationBar(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
    Column(
        modifier.background(c.surfaceContainer).drawBehind {
            val b = round(2.dp.toPx())
            drawRect(c.outline, Offset.Zero, Size(size.width, b))
            drawRect(ext.bevelHi, Offset(0f, b), Size(size.width, b))
        }.windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        CompositionLocalProvider(LocalRippleConfiguration provides null) { // no rounded ripple or pill
            NavigationBar(Modifier.height(88.dp), containerColor = Color.Transparent, tonalElevation = 0.dp, windowInsets = WindowInsets(0, 0, 0, 0)) {
                items.forEachIndexed { i, item ->
                    val on = i == selected
                    NavigationBarItem(
                        selected = on, onClick = { onSelect(i) }, alwaysShowLabel = true,
                        icon = {
                            Box(
                                Modifier.size(56.dp, 36.dp).then(
                                    if (on) Modifier.pixelSurface(
                                        shape = PixelShapes.c4, fill = c.primaryContainer, borderColor = c.outline, shadowColor = ext.shadow,
                                        shadowOffset = 2.dp, bevel = true, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
                                    ) else Modifier,
                                ),
                                contentAlignment = Alignment.Center,
                            ) { PixelIcon(item.icon, null, size = 32.dp) }
                        },
                        label = { PixelText(item.label) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = Color.Transparent,
                            selectedIconColor = c.onPrimaryContainer, selectedTextColor = c.onSurface,
                            unselectedIconColor = c.onSurfaceVariant, unselectedTextColor = c.onSurfaceVariant,
                        ),
                    )
                }
            }
        }
    }
}

internal val previewNavItems = listOf(
    PixelNavItem("Home", PixelIcons.Home), PixelNavItem("Dex", PixelIcons.Dex), PixelNavItem("Calc", PixelIcons.Calc),
    PixelNavItem("Teams", PixelIcons.Teams), PixelNavItem("Meta", PixelIcons.Meta),
)

@Composable
internal fun NavigationBarSamples() = Column {
    PixelNavigationBar(previewNavItems, 0, {})
    PixelNavigationBar(previewNavItems, 2, {})
}

@Preview(showBackground = true) @Composable private fun NavLight() = PokiHelpTheme(darkTheme = false) { Surface { NavigationBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun NavDark() = PokiHelpTheme(darkTheme = true) { Surface { NavigationBarSamples() } }
```

(If `LocalRippleConfiguration` lives in `androidx.compose.material3` in 1.5.0, fix the import as in Task 2.)

- [ ] **Step 5: Wire the shell in `PokiHelpAppUi.kt`.** Make only these edits.

5a. Replace the `Tab` class and `tabs` list (Home's title follows the mock's "HOME"):

```kotlin
private class Tab(val route: String, val label: String, val icon: ImageVector, val title: String)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", PixelIcons.Home, "Home"),
    Tab(Routes.DEX, "Dex", PixelIcons.Dex, "Dex"),
    Tab(Routes.CALC, "Calc", PixelIcons.Calc, "Calc"),
    Tab(Routes.TEAMS, "Teams", PixelIcons.Teams, "Teams"),
    Tab(Routes.META, "Meta", PixelIcons.Meta, "Meta"),
)

private val navItems = tabs.map { PixelNavItem(it.label, it.icon) }

/** Top bar format toggle: label to spoken name, in BattleFormat.entries order. */
internal val FORMAT_TOGGLE = listOf("2v2" to "Doubles", "1v1" to "Singles")
```

5b. In the `Scaffold`, replace `bottomBar` and `snackbarHost`:

```kotlin
                bottomBar = {
                    if (tab != null) PixelNavigationBar(navItems, tabs.indexOf(tab), { i -> goTop(tabs[i].route) })
                },
                snackbarHost = {
                    SnackbarHost(snackbar, if (route == Routes.POKEMON) Modifier.navigationBarsPadding() else Modifier) { PixelSnackbar(it) }
                },
```

5c. Replace `MainTopBar` and `SubTopBar` (same parameters, so the `topBar` lambda stays as it is):

```kotlin
@Composable
private fun MainTopBar(
    title: String, format: BattleFormat, regulation: String?,
    onSearch: () -> Unit, onFormat: (BattleFormat) -> Unit, onRegulation: () -> Unit, onSettings: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    // The bottom nav already names the tab; on narrow phones the title would only ellipsize.
    PixelTopAppBar(
        title = if (LocalConfiguration.current.screenWidthDp >= 400) title else null,
        actions = {
            PixelIconButton(PixelIcons.Search, "Search", onSearch, container = c.surfaceContainerHigh)
            Spacer(Modifier.width(10.dp))
            SegmentedControl(
                FORMAT_TOGGLE.map { it.first }, format.ordinal, { onFormat(BattleFormat.entries[it]) }, Modifier.width(116.dp),
                showCheck = false, contentDescriptions = FORMAT_TOGGLE.map { it.second },
            )
            if (regulation != null) {
                Spacer(Modifier.width(10.dp))
                PixelSurface(
                    Modifier.heightIn(min = 44.dp).semantics { onClick(label = "Open regulation") { onRegulation(); true } },
                    shape = PixelShapes.c4, color = c.secondaryContainer, contentColor = c.onSecondaryContainer,
                    shadow = 2.dp, bevel = true, onClick = onRegulation,
                ) { PixelText(regulation, Modifier.align(Alignment.Center).padding(horizontal = 10.dp)) }
            }
            Spacer(Modifier.width(10.dp))
            // Profile button: Bitto at 1×; it opens Settings as before.
            PixelSurface(
                Modifier.size(44.dp).semantics { contentDescription = "Settings" }, shape = PixelShapes.c4,
                color = c.tertiaryContainer, shadow = 2.dp, bevel = true, onClick = onSettings,
            ) { Bitto(BittoPose.Idle, 24.dp, Modifier.align(Alignment.Center)) }
            Spacer(Modifier.width(16.dp))
        },
    )
}

@Composable
private fun SubTopBar(title: String, onBack: () -> Unit) {
    PixelTopAppBar(title, navigationIcon = { PixelIconButton(PixelIcons.Back, "Back", onBack, Modifier.padding(start = 12.dp)) })
}
```

5d. Replace the three top-bar previews at the end of the file:

```kotlin
@Preview(showBackground = true) @Composable private fun TopBarLight() =
    PokiHelpTheme(darkTheme = false) { Surface { MainTopBar("Home", BattleFormat.DOUBLES, "M-D", {}, {}, {}, {}) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun TopBarDark() =
    PokiHelpTheme(darkTheme = true) { Surface { MainTopBar("Teams", BattleFormat.SINGLES, "M-D", {}, {}, {}, {}) } }
@Preview(showBackground = true, widthDp = 360) @Composable private fun TopBarNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { MainTopBar("Home", BattleFormat.DOUBLES, "M-D", {}, {}, {}, {}) } }
@Preview(showBackground = true) @Composable private fun NavBarLight() =
    PokiHelpTheme(darkTheme = false) { Surface { PixelNavigationBar(navItems, 0, {}) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun NavBarDark() =
    PokiHelpTheme(darkTheme = true) { Surface { PixelNavigationBar(navItems, 2, {}) } }
```

5e. Imports: add `androidx.compose.ui.graphics.vector.ImageVector`, `androidx.compose.ui.semantics.contentDescription`, `app.pokihelp.core.designsystem.PixelShapes`, `app.pokihelp.core.designsystem.art.BittoPose`, `app.pokihelp.core.designsystem.art.PixelIcons`, and from `app.pokihelp.core.designsystem.components`: `Bitto`, `PixelIconButton`, `PixelNavItem`, `PixelNavigationBar`, `PixelSnackbar`, `PixelSurface`, `PixelText`, `PixelTopAppBar`. Remove imports that are now unused (`NavigationBar`, `NavigationBarItem`, `IconButton`, `Icon`, `RoundedCornerShape`, `painterResource` only if nothing else uses them, `TextOverflow`, `statusBarsPadding`). `R` is still used by `ComingSoonScreen` calls; keep it.

- [ ] **Step 6: Run the test and the build.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL; `ShellTest` PASSES with the whole suite (including `AppViewModelTest`).

- [ ] **Step 7: Commit.**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/components/PixelTopAppBar.kt app/src/main/java/app/pokihelp/core/designsystem/components/PixelNavigationBar.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/ui/ShellTest.kt
git commit -m "Restyle the app shell: 14-bit top app bar (2v2/1v1, M-D, Bitto) and navigation bar

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: Shell gallery section and Step 3 device check (STOP)

**Files:**
- Modify: `app/src/debug/java/app/pokihelp/debug/DesignGallery.kt` (one list entry)

**Interfaces:**
- Consumes: `TopAppBarSamples()`, `NavigationBarSamples()` (Task 6), `gallerySections` (Task 5).
- Produces: screenshots and a difference list. No tag, no push.

- [ ] **Step 1: Add the shell section.** Append to the `gallerySections` list in `DesignGallery.kt`:

```kotlin
    GallerySection("shell", "Top app bar, nav bar") { Column { TopAppBarSamples(); NavigationBarSamples() } },
```

- [ ] **Step 2: Build, install, commit.**

Run: `JAVA_HOME=$JDK17 ./gradlew testDebugUnitTest assembleDebug`, then `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

```bash
git add app/src/debug
git commit -m "Show the shell bars in the design gallery

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

- [ ] **Step 3: Screenshots.** For `light` and `dark` (`adb shell cmd uimode night no|yes`):
  - Gallery: `adb shell am start -S -n app.pokihelp/.debug.DesignGalleryActivity --es theme <theme> --es section shell` → `<scratchpad>/s3-gallery-shell-<theme>.png`.
  - App: `adb shell am start -S -n app.pokihelp/.MainActivity` → Home `<scratchpad>/s3-home-<theme>.png`; tap Calc in the nav bar → `<scratchpad>/s3-calc-<theme>.png`; open Settings with the Bitto button → `<scratchpad>/s3-settings-<theme>.png`.

  Compare the top bar and nav bar with `design/14bit/home_light.png` / `home_dark.png` and `components_*.png` ("Top app bar · Nav bar"). Expected, intended differences: placeholder icons and Bitto; screen bodies are still the pre-14-bit layouts until Steps 4–7.

- [ ] **Step 4: Behaviour sweep.**
  1. Each nav item switches tabs; re-tapping keeps state (`goTop` with save/restore).
  2. Search tile → Home with the search field focused.
  3. 2v2 / 1v1 switches the format; force-stop and relaunch keeps it (DataStore). The Calc screen follows it.
  4. M-D chip → Regulation; back returns.
  5. Bitto button → Settings; back returns. Settings and Regulation show the back tile and the Silkscreen title.
  6. Open Garchomp from Home search: the detail screen hides both bars, the shared sprite/name transition still runs, predictive back (slow edge swipe) still previews Home, and a snackbar on detail sits above the system nav bar.
  7. TalkBack spot check with `adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml <scratchpad>/s3-ui.xml`: content descriptions "Search", "Doubles", "Singles", "Settings", "Open regulation" (click label) and "Back" are present; nav items carry their labels and selection.
  8. Narrow width: `adb shell wm size 1080x2400 && adb shell wm density 480` (≈360dp wide) hides the title and nothing overflows; restore with `adb shell wm size reset && adb shell wm density reset`. At the default width, check the title is not cut ("TEAMS"); if it ellipsizes, report it (do not shrink Silkscreen below 24).
  9. `adb logcat -d | grep -i "FATAL\|AndroidRuntime"` prints nothing from `app.pokihelp`.

  Fix clear shell defects in `PixelTopAppBar.kt`, `PixelNavigationBar.kt` or `PokiHelpAppUi.kt`, rebuild, re-screenshot and commit.

- [ ] **Step 5: STOP.** Report screenshot paths, the difference list and the sweep results. The version stays 0.4.0. **Controller shows the user and waits for approval before Step 4 (Home).**

---

## Self-review notes (plan author)

- **Handoff §1 "Reusable components" coverage:** TypeChip (T2), FilterChip → `PixelFilterChip` (T2), SegmentedControl (T2), PixelTabRow (T2), PixelButton primary/secondary/icon (T2), StatBar (T3), SpSlider (T3), PokemonListRow (T4), MoveRow (T4), WeaknessGroup (T3), CalcResultCard (T3), KoVerdictBadge (T3), ThreatMatrixCell (T3), TeamCard (T4), UsageBar (T3), TrendChart (T3), PixelCard (T2), PixelBottomSheet (T4), PixelSnackbar (T4), PixelSearchBar (T2), PixelTopAppBar (T6), PixelNavigationBar (T6), SpriteSlot (T4), Skeleton (T4), EmptyState with Bitto (T4). Dashed separators (T4). Every component has light/dark previews and a gallery section; pressed/disabled/selected samples where they mean something (buttons, icon buttons, chips, cards, segmented, nav bar, shapes).
- **Pixel art list coverage:** 37 icons with exact names, six Bitto poses, silhouette, three pedestals as 3-color masks with code colors (T1). Not built: idle bob and blink frames (motion belongs to Step 5), app icon, seasonal banners (Step 4 Home).
- **Badge text:** pure `badgeText` in the domain next to `verdict`, tested in `KoChanceTest` and `CalcLogicTest` with "OHKO", "2HKO", "7.8% 2HKO", "Safe" (T3). The calc screen's badge uses it; the long verdict stays in the sentence.
- **Handoff §2 shell:** 88dp nav bar on surfaceContainer, top border + bevel, 32dp icons, Silkscreen 16 labels, gold 56×36 c4 tile with 2dp shadow; top bar with Silkscreen Bold 24 title, 44dp search tile, 2v2/1v1 toggle with "Doubles"/"Singles", M-D chip in secondaryContainer → Regulation, Bitto 1× profile → Settings (T6). Detail push, snackbar inset fix, shared transitions kept (T6 lists them; T7 sweeps them).
- **Type consistency checked:** `PixelSurface` parameters (T2) match T6 calls; `SegmentedControl(..., contentDescriptions)` (T2) matches T6 and the T6 gallery sample; `PixelSnackbar(SnackbarData)` (T4) matches T6; `Bitto(pose, size, modifier)` (T1) matches T4/T6; `PixelIconButton(icon, contentDescription, onClick, modifier, …, container)` matches T6; every `…Samples()` name in T5's gallery exists in T1–T4; `TopAppBarSamples` / `NavigationBarSamples` (T6) match T7.
- **Step 1 names used:** `PixelShapes.c2/c4/c6/c8Top`, `PixelCornerShape`, `Modifier.pixelSurface(shape, fill, borderColor, shadowColor, shadowOffset, bevel, pressed, enabled, bevelHi, bevelLo)`, `Modifier.pixelBorder(color, shape)`, `rememberPixelPressed`, `MaterialTheme.pokiColors` (success…, shadow, cardShadow, bevelHi, bevelLo), `MaterialTheme.pokiType` (pixel16, pixel24Bold, pixel32Bold, pixel48, number22, number44, table14, cardTitle, bodyLarge, body, caption), `HpBarColors` (Track, HpLeft, RollA, RollB, Ink), `LocalPokiTypeColors[...]` (chip, onChip, rim, tint, onTint, accent), `MoveCategoryColors.OnTile`, `PokiMotion.steps(n)` (assumed name for the step easing; Task 4 says to adapt), `rememberReducedMotion()`, `pixelScale`.
- **Placeholder scan:** no TBD/TODO. `<scratchpad>` and `<theme>` are executor values. The one `shortcut:` comment (sprite filtering) is a real limit with its upgrade trigger.
- **Not in this plan:** Step 1 (built separately from the contract); Steps 4–7 screen restyles; stepped sheet slide (not possible through M3 1.5's `ModalBottomSheet`); integer-scaled, unfiltered Pokémon sprites (waiting on the sprite-source decision).
