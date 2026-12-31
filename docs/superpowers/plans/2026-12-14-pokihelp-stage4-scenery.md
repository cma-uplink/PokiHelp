# Stage 4: Scenery Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give the app its scenery, all drawn in our own code: a quiet pixel backdrop behind each of the five tabs, a type-tinted dithered hero on Pokémon detail, a real adaptive launcher icon made from Bitto, and a splash screen that matches it.

**Architecture:** One new design-system file, `Scenery.kt`, holds the scene model (five scenes, a day and night palette each, a 16×8 ground tile each), the shared 8dp Bayer join (`joinShowsNext`, built on the existing `ditherCellVisible`, so `BAYER_4` is reused and not copied) and the contrast helper (Task 1). Task 2 adds `Modifier.sceneBackdrop`, which the shell draws full width behind a transparent Scaffold on tab routes only. Task 3 adds `HeroBands.kt`: the band colours with the run-time AA fallback and `Modifier.heroBands` for the detail hero. Tasks 4 and 5 add a JVM generator on the test side that turns Bitto's idle grid into the icon and splash vector XML; golden tests keep the checked-in XML equal to the generator's output, so the icon can never drift from the in-app Bitto.

**Tech Stack:** Kotlin, Jetpack Compose (BOM 2026.12.00), Android vector drawables, adaptive icons, the platform splash screen (`android:windowSplashScreen*`, API 31+), JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-14-pokihelp-stage4-scenery-design.md` (binding; read it before any task).

## Global Constraints

Spec "Binding rules", verbatim:

- Visual change only. Keep every screen's behaviour, navigation, data, view models and logic.
- No Hilt, no Room, no dynamic color. No new dependency.
- No rounded corners, no blurred elevation.
- Pixel art scales by whole numbers only, drawn with `FilterQuality.None` (or whole-pixel rects).
- Accessibility: AA contrast for all text on every new background colour, 48dp touch targets unchanged, body ≥ 14sp, reduced-motion version of any animation (this stage adds none).
- Professional and compact: scenery stays quiet and never pushes content down or adds height. Check at 411dp with font 1.0 and at 320dp with font 1.3, light and dark.
- Respect window insets on every screen size.
- All art hand-made in code. Never PixelLab or another generator. Nothing copies official Pokémon art.

Also from the spec: out of scope are new screens, data or behaviour; backdrops on sub-screens (Settings, Team, Stat tiers, Type chart, Regulation); any motion in the scenery; the 512px Play Store image; seasonal banners; the `androidx.core:core-splashscreen` library.

Project rules for every task:

- Build/test (Git Bash, from the worktree root): `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`. 497 tests pass today and must stay green.
- Single test class: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "<fully.qualified.Class>"`.
- JVM unit tests cannot create `androidx.compose.ui.graphics.Path` (it wraps `android.graphics.Path`). Logic lives in pure functions over ints and `Color`, and those are what the tests cover. `Color`, `compositeOver`, `luminance` and `toArgb` are pure Kotlin and fine in tests.
- Unit tests run with the `app/` module as the working directory, so `File("src/main/res")` is the real resource folder (as in `NoMaterialDrawablesTest`).
- When an edit leaves an import unused, delete it; add the imports each snippet needs (listed per step).
- Commit messages are plain English and end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Do not push.

All source paths below are under `app/src/main/java/app/pokihelp/`; test paths under `app/src/test/java/app/pokihelp/`; resource paths under `app/src/main/res/`.

## Rulings made while planning

The spec left these open or did not match the code; each is a ruling the user can undo.

1. `BAYER_4` stays private. It is reused through the public `ditherCellVisible` it already backs, wrapped in a new `joinShowsNext`. Nothing copies the matrix.
2. Both the sky and the hero use the same join: 4 rows of 2dp cells (8dp, the hero's join height from the spec) whose rows take 1/8, 3/8, 5/8 and 7/8 of the Bayer levels. On an even start row that covers 1, 1, 3 and 3 of every 4 cells (25%, 25%, 75%, 75%). Hero joins are centred on each band edge, rounded down to an even row so every join gets that coverage.
3. The sky's four 8dp steps are each one such join: scene sky to step 1, step 1 to step 2, step 2 to step 3, step 3 to the page. So the sky has no flat rows, and the dithering ends exactly at the 32dp line. Step k's colour is the page background at k/4 alpha over the scene sky.
4. The sky and ground use the whole-pixel cell `PixelArt.integerScale(1, 2f, density)` px. On a fractional density the sky is 16 such cells, a little under 32dp (for example 80px, which is 30.5dp, at 2.625x). It is drawn behind the content and never adds height.
5. The shell measures the content area (between the top bar and the bottom bar) with `onGloballyPositioned`/`boundsInWindow` on the Scaffold body, instead of adding up bar heights. Nothing is drawn until the first measure (the area starts empty), so there is no one-frame flash.
6. With the navigation rail (wider than Compact), the backdrop spans the column beside the rail, from the window edge to the rail. The rail itself is opaque chrome, like the bars.
7. The Scaffold gets `contentColor = colorScheme.onBackground` explicitly. With a transparent container, the default `contentColorFor(Color.Transparent)` would be `Unspecified`.
8. Single-type hero ramp: band i is the accent at `share × i/3` alpha over the tint. `share` is the hero chip's 25%, eased in 5% steps only as far as onTint AA needs. Today that eases only dark Electric and dark Ice, from 25% (4.25:1 and 4.30:1, which fail) to 20% (4.60:1 and 4.66:1). Every other type keeps 25%, so that ramp is also the fallback, and it always passes.
9. Dual-type bands are `[tint₁, tint₁, tint₂ at 50% over tint₁, tint₂]`. All 306 ordered pairs pass AA in both themes today (worst 4.86:1), so the run-time fallback is covered by a test with a made-up failing colour.
10. Scene palettes are below in Task 1. The weakest contrast is 4.68:1 in light (Stadium sky against `onSurfaceVariant`) and 7.88:1 in dark.
11. In the tiles, `.` is clear (it shows the page), and `a` and `b` are the palette's two ground colours. The Camp bunting hangs from a rope, with clear rows above and below it.
12. The icon and splash generator, `IconXml`, lives on the test side, so the APK gets no new runtime code. When a checked-in file is missing, the golden test writes it and fails that run with "review them, then run the tests again". When the file exists, the test compares it exactly (CRLF normalised to LF). There is no build-script change and no system property. To redraw the icon after an art change, delete the files and run the tests.
13. Icon background grid: 1-unit (2dp) ink lines centred on units 3 + 6n (n = 0..8) in both directions. That is every 12dp, symmetric about the centre. Line edges fall on half units, which are whole dp. All the lines are one path at `fillAlpha 0.1`, so crossings are not darker.
14. The monochrome layer is filled `#FFFFFF`. The system recolours it from alpha.
15. `values-night/themes.xml` is deleted. Night outranks `-v31` in Android resource matching, so a night theme file would hide the v31 splash attributes in dark mode. Window colours move to `values/colors.xml` and `values-night/colors.xml`, which both themes read.
16. On API 31+ the window background is the plain colour, and the system splash draws Bitto. On API 26–30 it is a layer-list of the colour plus the same Bitto vector, centred. Compose paints over it from the first frame, as it does today.
17. `Bitto.palette` goes from private to internal, and a new `internal val Bitto.idleRows` exposes the idle grid. `Bitto.idle` is built from `idleRows`, so the icon and the sprite share one source. Only tests read them.
18. The folder name `mipmap-anydpi-v26` is kept as the spec says, even though minSdk is 26. Lint may call `-v26` obsolete, but lint is not part of the build command.

## File Structure

| File | Change | Task |
|---|---|---|
| `core/designsystem/Scenery.kt` | Create: `contrastRatio`, `joinShowsNext`, `BackdropPalette`, `BackdropScene`, `skyStepAt` (1); `CellRun`, `cellRuns`, `Modifier.sceneBackdrop` (2) | 1, 2 |
| `ui/PokiHelpAppUi.kt` | `Tab.scene`, `backdropFor`, content-area measure, transparent Scaffold on tab routes, backdrop on the content box | 2 |
| `core/designsystem/HeroBands.kt` | Create: `heroBandColors`, `heroBandAt`, `Modifier.heroBands` | 3 |
| `feature/dex/DetailScreen.kt` | Hero draws `heroBands` instead of the flat tint | 3 |
| `core/designsystem/art/Bitto.kt` | `palette` internal, `idleRows` | 4 |
| `res/drawable/ic_launcher_{foreground,background,monochrome}.xml` | Generated (golden) | 4 |
| `res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`, `AndroidManifest.xml` | Adaptive icon, wired | 4 |
| `res/drawable/splash_bitto.xml` | Generated (golden) | 5 |
| `res/drawable/splash_background.xml`, `res/values/colors.xml`, `res/values-night/colors.xml`, `res/values/themes.xml`, `res/values-v31/themes.xml`; delete `res/values-night/themes.xml` | Splash and window colours | 5 |
| Tests: `core/designsystem/SceneryTest.kt` (1), `core/designsystem/CellRunsTest.kt` + `ui/BackdropRoutesTest.kt` (2), `core/designsystem/HeroBandsTest.kt` (3), `core/designsystem/art/IconXml.kt` + `IconXmlTest.kt` (4, 5), `core/designsystem/WindowColorsTest.kt` (5) | Create | 1–5 |

---

### Task 1: Scene model, palettes, tiles and the shared dither join

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/Scenery.kt`
- Test (create): `app/src/test/java/app/pokihelp/core/designsystem/SceneryTest.kt`

**Interfaces:**
- Consumes: `fun ditherCellVisible(col: Int, row: Int, frame: Int, frames: Int): Boolean` (public, `PixelDissolve.kt`), `PokiLightColors` / `PokiDarkColors` (`Color.kt`).
- Produces (all in package `app.pokihelp.core.designsystem`):
  - `internal const val AA_CONTRAST = 4.5f`
  - `internal fun contrastRatio(a: Color, b: Color): Float`
  - `internal const val SCENERY_CELL_DP = 2f`
  - `internal fun joinShowsNext(col: Int, row: Int, start: Int): Boolean`
  - `data class BackdropPalette(val sky: Color, val groundA: Color, val groundB: Color)` with `fun skySteps(page: Color): List<Color>` (size `SKY_STEPS`)
  - `enum class BackdropScene(val day: BackdropPalette, val night: BackdropPalette, val tile: List<String>) { Meadow, Lab, Arena, Camp, Stadium }` with `fun palette(dark: Boolean): BackdropPalette`
  - `internal const val SKY_STEPS = 4`, `SKY_ROWS = 16`, `TILE_W = 16`, `TILE_H = 8`, `GROUND_CHARS = "ab"`
  - `internal fun skyStepAt(col: Int, row: Int): Int` (0 = scene sky … `SKY_STEPS` = page, not drawn)

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/core/designsystem/SceneryTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneryTest {
    private val themes = listOf(false to PokiLightColors, true to PokiDarkColors)

    /** Spec §1 hard rule: every backdrop colour keeps AA with both text colours in its theme. */
    @Test fun everyBackdropColourKeepsAaWithBothTextColours() {
        for ((dark, scheme) in themes) for (scene in BackdropScene.entries) {
            val p = scene.palette(dark)
            for (bg in p.skySteps(scheme.background) + p.groundA + p.groundB) {
                for (fg in listOf(scheme.onSurface, scheme.onSurfaceVariant)) {
                    val r = contrastRatio(fg, bg)
                    assertTrue("$scene dark=$dark $fg on $bg is $r", r >= AA_CONTRAST)
                }
            }
        }
    }

    @Test fun skyStepsRunFromTheSceneSkyTowardThePage() {
        for ((dark, scheme) in themes) for (scene in BackdropScene.entries) {
            val p = scene.palette(dark)
            val steps = p.skySteps(scheme.background)
            assertEquals(SKY_STEPS, steps.size)
            assertEquals("$scene dark=$dark", p.sky, steps[0])
            assertEquals("$scene dark=$dark steps must differ", SKY_STEPS, steps.toSet().size)
        }
    }

    @Test fun everySceneHasItsOwnSky() {
        for ((dark, _) in themes) assertEquals(BackdropScene.entries.size, BackdropScene.entries.map { it.palette(dark).sky }.toSet().size)
    }

    @Test fun tilesAre16x8WithOnlyPaletteCharacters() {
        for (scene in BackdropScene.entries) {
            assertEquals("$scene rows", TILE_H, scene.tile.size)
            for (row in scene.tile) {
                assertEquals("$scene row width", TILE_W, row.length)
                assertTrue("$scene: only '.', 'a', 'b' in '$row'", row.all { it == '.' || it in GROUND_CHARS })
            }
            assertTrue("$scene draws something", scene.tile.any { row -> row.any { it != '.' } })
        }
    }

    /** An 8dp join on an even start covers 1, 1, 3, 3 of every 4 cells: 25%, 25%, 75%, 75%. */
    @Test fun joinCoversAQuarterThenThreeQuarters() {
        for (start in listOf(0, 2, 6, 40)) {
            val counts = (0 until 4).map { j -> (0 until 16).count { col -> joinShowsNext(col, start + j, start) } }
            assertEquals("start=$start", listOf(4, 4, 12, 12), counts)
        }
    }

    @Test fun skyDithersStepByStepIntoThePage() {
        for (row in 0 until SKY_ROWS) {
            val step = row / 4
            val cells = (0 until 16).map { col -> skyStepAt(col, row) }
            assertTrue("row $row: $cells", cells.all { it == step || it == step + 1 })
            assertEquals("row $row", listOf(4, 4, 12, 12)[row % 4], cells.count { it == step + 1 })
        }
        for (row in SKY_ROWS until SKY_ROWS + 4) for (col in 0 until 16) assertEquals(SKY_STEPS, skyStepAt(col, row))
        assertTrue("the first row is mostly scene sky", (0 until 16).count { skyStepAt(it, 0) == 0 } == 12)
    }

    @Test fun contrastRatioMatchesWcag() {
        assertEquals(21f, contrastRatio(androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.graphics.Color.White), 0.01f)
        assertEquals(1f, contrastRatio(PokiLightColors.background, PokiLightColors.background), 0.0001f)
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.SceneryTest"`
Expected: FAIL to compile with `Unresolved reference: BackdropScene` (and `contrastRatio`, `joinShowsNext`, `skyStepAt`, ...).

- [ ] **Step 3: Write the implementation**

Create `app/src/main/java/app/pokihelp/core/designsystem/Scenery.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** WCAG AA for body text. */
internal const val AA_CONTRAST = 4.5f

/** WCAG contrast ratio of two opaque colours, 1 to 21. */
internal fun contrastRatio(a: Color, b: Color): Float {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05f) / (lo + 0.05f)
}

/** Dither cell side in dp for the backdrop and the detail hero (spec §1–2); drawn at a whole-pixel scale. */
internal const val SCENERY_CELL_DP = 2f

/**
 * Whether cell ([col], [row]) of an 8dp (4-cell) dithered join that starts at row [start] shows the next colour. The join's
 * rows take 1/8, 3/8, 5/8 and 7/8 of the shared Bayer levels; from an even [start] that is 1, 1, 3 and 3 of every 4 cells.
 */
internal fun joinShowsNext(col: Int, row: Int, start: Int): Boolean = ditherCellVisible(col, row, 2 * (row - start) + 1, 8)

/** One scene's colours in one theme: its sky, and its ground tile's 'a' and 'b' colours. */
data class BackdropPalette(val sky: Color, val groundA: Color, val groundB: Color) {
    /** The sky's steps from the scene sky (step 0) toward [page]: step k is the page at k/4 over the sky. */
    fun skySteps(page: Color): List<Color> = List(SKY_STEPS) { k -> page.copy(alpha = k / SKY_STEPS.toFloat()).compositeOver(sky) }
}

/**
 * Spec §1: each tab's quiet scene, a gentle step off the page in each theme. [tile] is 16x8 art px: '.' clear,
 * 'a' and 'b' the palette's ground colours.
 */
enum class BackdropScene(val day: BackdropPalette, val night: BackdropPalette, val tile: List<String>) {
    /** Home: sky blue over grass tufts. */
    Meadow(
        BackdropPalette(Color(0xFFD3E6EE), Color(0xFFD2E3B0), Color(0xFFBFD69A)),
        BackdropPalette(Color(0xFF15284C), Color(0xFF172E2A), Color(0xFF1D3A33)),
        listOf(
            "................",
            "...a.......a....",
            "..aba..a..aba...",
            ".abbbaabaabbba.a",
            "aaaaaaaaaaaaaaaa",
            "aabaaaaaaabaaaaa",
            "aaaaaabaaaaaaaba",
            "aaaaaaaaaaaaaaaa",
        ),
    ),

    /** Dex: mint over checker floor tiles. */
    Lab(
        BackdropPalette(Color(0xFFD2EDDE), Color(0xFFEEE6D2), Color(0xFFDCD4BC)),
        BackdropPalette(Color(0xFF0F3036), Color(0xFF171B3E), Color(0xFF1F2450)),
        listOf(
            "aaaabbbbaaaabbbb",
            "aaaabbbbaaaabbbb",
            "aaaabbbbaaaabbbb",
            "aaaabbbbaaaabbbb",
            "bbbbaaaabbbbaaaa",
            "bbbbaaaabbbbaaaa",
            "bbbbaaaabbbbaaaa",
            "bbbbaaaabbbbaaaa",
        ),
    ),

    /** Calc: warm orange over a court line and gravel. */
    Arena(
        BackdropPalette(Color(0xFFF8D9B8), Color(0xFFEADBBE), Color(0xFFDCC7A2)),
        BackdropPalette(Color(0xFF3A2318), Color(0xFF1F1A33), Color(0xFF2A2240)),
        listOf(
            "bbbbbbbbbbbbbbbb",
            "aaaaaaaaaaaaaaaa",
            "aabaaaaaabaaaaaa",
            "aaaaabaaaaaaabaa",
            "abaaaaaaaaabaaaa",
            "aaaaaaabaaaaaaab",
            "aaabaaaaaabaaaaa",
            "aaaaaaaaaaaaaaaa",
        ),
    ),

    /** Teams: lavender over pennant bunting on a rope. */
    Camp(
        BackdropPalette(Color(0xFFE3DAF0), Color(0xFFF2C9C0), Color(0xFFD9C8A4)),
        BackdropPalette(Color(0xFF281E4E), Color(0xFF3A2148), Color(0xFF2C2A58)),
        listOf(
            "................",
            "................",
            "bbbbbbbbbbbbbbbb",
            ".aaaaa...aaaaa..",
            "..aaa.....aaa...",
            "...a.......a....",
            "................",
            "................",
        ),
    ),

    /** Meta: gold over bleacher steps. */
    Stadium(
        BackdropPalette(Color(0xFFFAE2A2), Color(0xFFE9DAB6), Color(0xFFD8C59C)),
        BackdropPalette(Color(0xFF38300F), Color(0xFF1E2148), Color(0xFF282C58)),
        listOf(
            "bbbbbbbbbbbbbbbb",
            "aaaaaaaaaaaaaaaa",
            "a.......a.......",
            "a.......a.......",
            "bbbbbbbbbbbbbbbb",
            "aaaaaaaaaaaaaaaa",
            "a.......a.......",
            "a.......a.......",
        ),
    );

    fun palette(dark: Boolean): BackdropPalette = if (dark) night else day
}

/** Sky steps; the page is step [SKY_STEPS] and is not drawn. */
internal const val SKY_STEPS = 4

/** Sky height in cells: four 8dp steps of 2dp cells (32dp). */
internal const val SKY_ROWS = 16

internal const val TILE_W = 16
internal const val TILE_H = 8

/** Tile characters for the palette's ground colours, by index. */
internal const val GROUND_CHARS = "ab"

/**
 * The sky step that cell ([col], [row]) shows, counted in cells down from the top of the content area: 0 is the scene sky
 * and [SKY_STEPS] the page (not drawn). Each 8dp step is one dithered join into the next.
 */
internal fun skyStepAt(col: Int, row: Int): Int {
    if (row >= SKY_ROWS) return SKY_STEPS
    val step = row / 4
    return if (joinShowsNext(col, row, 4 * step)) step + 1 else step
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.SceneryTest"`
Expected: PASS (7 tests).

- [ ] **Step 5: Full suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/Scenery.kt app/src/test/java/app/pokihelp/core/designsystem/SceneryTest.kt
git commit -m "Add the five tab scenes: day and night palettes that keep AA with both text colours, 16x8 ground tiles, and the shared 8dp Bayer join for the sky" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Draw the backdrop behind the tabs

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/Scenery.kt`, `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt`
- Test (create): `app/src/test/java/app/pokihelp/core/designsystem/CellRunsTest.kt`, `app/src/test/java/app/pokihelp/ui/BackdropRoutesTest.kt`

**Interfaces:**
- Consumes (Task 1): `BackdropScene` (`.palette(dark)`, `.tile`), `BackdropPalette.skySteps(page)`, `skyStepAt(col, row)`, `SCENERY_CELL_DP`, `SKY_STEPS`, `SKY_ROWS`, `TILE_W`, `TILE_H`, `GROUND_CHARS`; `PixelArt.integerScale(artPx: Int, targetDp: Float, density: Float): Int`.
- Produces:
  - `internal data class CellRun(val index: Int, val from: Int, val to: Int)` (`to` exclusive)
  - `internal fun cellRuns(cells: Int, indexAt: (Int) -> Int): List<CellRun>`
  - `@Composable fun Modifier.sceneBackdrop(scene: BackdropScene?, content: () -> Rect): Modifier` (`content` = content area in window px)
  - `internal fun backdropFor(route: String?): BackdropScene?` in `ui/PokiHelpAppUi.kt`

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/designsystem/CellRunsTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class CellRunsTest {
    @Test fun mergesEqualNeighboursAndCoversEveryCell() {
        val idx = intArrayOf(0, 0, 1, 1, 1, -1, 0)
        assertEquals(
            listOf(CellRun(0, 0, 2), CellRun(1, 2, 5), CellRun(-1, 5, 6), CellRun(0, 6, 7)),
            cellRuns(idx.size) { idx[it] },
        )
    }

    @Test fun oneColourIsOneRun() = assertEquals(listOf(CellRun(3, 0, 40)), cellRuns(40) { 3 })

    @Test fun noCellsNoRuns() = assertEquals(emptyList<CellRun>(), cellRuns(0) { 0 })
}
```

Create `app/src/test/java/app/pokihelp/ui/BackdropRoutesTest.kt`:

```kotlin
package app.pokihelp.ui

import app.pokihelp.core.designsystem.BackdropScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackdropRoutesTest {
    @Test fun eachTabHasItsScene() {
        assertEquals(BackdropScene.Meadow, backdropFor(Routes.HOME))
        assertEquals(BackdropScene.Lab, backdropFor(Routes.DEX))
        assertEquals(BackdropScene.Arena, backdropFor(Routes.CALC))
        assertEquals(BackdropScene.Camp, backdropFor(Routes.TEAMS))
        assertEquals(BackdropScene.Stadium, backdropFor(Routes.META))
    }

    /** Spec §1: sub-screens and Pokémon detail keep the plain background. */
    @Test fun subScreensAndDetailStayPlain() {
        for (r in listOf(Routes.SETTINGS, Routes.REGULATION, Routes.SPEED, Routes.TYPE_CHART, Routes.TEAM, Routes.POKEMON, null)) {
            assertNull("$r", backdropFor(r))
        }
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.CellRunsTest" --tests "app.pokihelp.ui.BackdropRoutesTest"`
Expected: FAIL to compile with `Unresolved reference: cellRuns` and `Unresolved reference: backdropFor`.

- [ ] **Step 3: Add the run splitter and the backdrop modifier to `Scenery.kt`**

Replace the import block of `core/designsystem/Scenery.kt` with:

```kotlin
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import app.pokihelp.core.designsystem.art.PixelArt
import kotlin.math.ceil
```

Append to the end of `core/designsystem/Scenery.kt`:

```kotlin
/** A run of neighbouring cells with the same colour index; [to] is exclusive. */
internal data class CellRun(val index: Int, val from: Int, val to: Int)

/** Splits cells 0 until [cells] into runs of equal [indexAt], left to right, so each run is one rect. */
internal fun cellRuns(cells: Int, indexAt: (Int) -> Int): List<CellRun> {
    val runs = ArrayList<CellRun>()
    var i = 0
    while (i < cells) {
        val index = indexAt(i)
        var j = i + 1
        while (j < cells && indexAt(j) == index) j++
        runs += CellRun(index, i, j)
        i = j
    }
    return runs
}

/** Adds one row of whole-pixel cells at [top] to [paths], a rect per run; an index outside [paths] stays undrawn. */
internal fun List<Path>.addCellRow(cells: Int, cell: Float, top: Float, indexAt: (Int) -> Int) {
    for (r in cellRuns(cells, indexAt)) if (r.index in indices) this[r.index].addRect(Rect(r.from * cell, top, r.to * cell, top + cell))
}

/**
 * Spec §1: [scene]'s sky band along the top of [content] and its ground tile along the bottom, the full width of this
 * node, still. [content] is the content area between the bars, in window px; nothing is drawn until it has been measured.
 * A null [scene] draws nothing.
 */
@Composable
fun Modifier.sceneBackdrop(scene: BackdropScene?, content: () -> Rect): Modifier {
    val page = MaterialTheme.colorScheme.background
    var origin by remember { mutableStateOf(Offset.Zero) }
    if (scene == null) return this
    val palette = scene.palette(dark = page.luminance() < 0.5f)
    return onGloballyPositioned { origin = it.positionInWindow() }.drawWithCache {
        val area = content().translate(-origin)
        val cell = PixelArt.integerScale(1, SCENERY_CELL_DP, density).toFloat()
        val cols = ceil(size.width / cell).toInt()
        val sky = List(SKY_STEPS) { Path() }
        val ground = List(GROUND_CHARS.length) { Path() }
        if (area.height > 0f) {
            for (row in 0 until SKY_ROWS) sky.addCellRow(cols, cell, area.top + row * cell) { col -> skyStepAt(col, row) }
            val groundTop = area.bottom - TILE_H * cell
            scene.tile.forEachIndexed { r, line ->
                ground.addCellRow(cols, cell, groundTop + r * cell) { col -> GROUND_CHARS.indexOf(line[col % TILE_W]) }
            }
        }
        val steps = palette.skySteps(page)
        val groundColors = listOf(palette.groundA, palette.groundB)
        onDrawBehind {
            sky.forEachIndexed { i, p -> drawPath(p, steps[i]) }
            ground.forEachIndexed { i, p -> drawPath(p, groundColors[i]) }
        }
    }
}
```

- [ ] **Step 4: Wire the shell**

In `ui/PokiHelpAppUi.kt` add these imports:

```kotlin
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import app.pokihelp.core.designsystem.BackdropScene
import app.pokihelp.core.designsystem.sceneBackdrop
```

(`getValue`, `remember`, `Color`, `Box` and `fillMaxHeight` are already imported.)

4a. Give each tab its scene. Replace:

```kotlin
private class Tab(val route: String, val label: String, val voxelIcon: ImageVector, val accent: Color, val title: String)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", VoxelIcons.home, PokiNavAccents.home, "Home"),
    Tab(Routes.DEX, "Dex", VoxelIcons.dex, PokiNavAccents.dex, "Dex"),
    Tab(Routes.CALC, "Calc", VoxelIcons.calc, PokiNavAccents.calc, "Calc"),
    Tab(Routes.TEAMS, "Teams", VoxelIcons.teams, PokiNavAccents.teams, "Teams"),
    Tab(Routes.META, "Meta", VoxelIcons.meta, PokiNavAccents.meta, "Meta"),
)
```

with:

```kotlin
private class Tab(val route: String, val label: String, val voxelIcon: ImageVector, val accent: Color, val title: String, val scene: BackdropScene)

private val tabs = listOf(
    Tab(Routes.HOME, "Home", VoxelIcons.home, PokiNavAccents.home, "Home", BackdropScene.Meadow),
    Tab(Routes.DEX, "Dex", VoxelIcons.dex, PokiNavAccents.dex, "Dex", BackdropScene.Lab),
    Tab(Routes.CALC, "Calc", VoxelIcons.calc, PokiNavAccents.calc, "Calc", BackdropScene.Arena),
    Tab(Routes.TEAMS, "Teams", VoxelIcons.teams, PokiNavAccents.teams, "Teams", BackdropScene.Camp),
    Tab(Routes.META, "Meta", VoxelIcons.meta, PokiNavAccents.meta, "Meta", BackdropScene.Stadium),
)

/** Spec §1: the five tabs have a scene; sub-screens and Pokémon detail keep the plain page. */
internal fun backdropFor(route: String?): BackdropScene? = tabs.firstOrNull { it.route == route }?.scene
```

4b. Remember the measured content area. Replace:

```kotlin
    val snackbar = remember { SnackbarHostState() }
```

with:

```kotlin
    val snackbar = remember { SnackbarHostState() }
    // The Scaffold body between the bars, in window px: the backdrop pins its sky and ground to it.
    var contentArea by remember { mutableStateOf(Rect.Zero) }
```

4c. Draw the backdrop on the content box, before its inset padding so it spans the full width. Replace:

```kotlin
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        // Both inset modifiers are always present and only their insets change: adding them back after Detail
```

with:

```kotlin
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .sceneBackdrop(backdropFor(route)) { contentArea } // full width, behind the Scaffold; still
                        // Both inset modifiers are always present and only their insets change: adding them back after Detail
```

4d. Make the Scaffold transparent on tab routes only. Replace:

```kotlin
            Scaffold(
                // Detail caps its own content so the hero and tab row can span the full width.
                modifier = if (detail) Modifier else Modifier.widthIn(max = MaxContentWidth),
```

with:

```kotlin
            Scaffold(
                // Detail caps its own content so the hero and tab row can span the full width.
                modifier = if (detail) Modifier else Modifier.widthIn(max = MaxContentWidth),
                // Tabs let the backdrop show through; the bars stay opaque. Content colour is explicit because
                // contentColorFor(Transparent) would be Unspecified.
                containerColor = if (tab != null) Color.Transparent else MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
```

4e. Measure the content area. Replace:

```kotlin
                SharedTransitionLayout(Modifier.padding(pad).consumeWindowInsets(pad)) {
```

with:

```kotlin
                SharedTransitionLayout(Modifier.padding(pad).consumeWindowInsets(pad).onGloballyPositioned { contentArea = it.boundsInWindow() }) {
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.CellRunsTest" --tests "app.pokihelp.ui.BackdropRoutesTest"`
Expected: PASS (5 tests).

- [ ] **Step 6: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 7: Device check**

Install the debug APK on the cma_16 emulator. On each of the five tabs, light and dark, at 411dp/font 1.0 and 320dp/font 1.3, check these:
- The sky band sits directly under the top bar.
- The ground strip sits directly above the navigation bar.
- The middle of the screen is the plain page.
- Cards and text look as they did, and no layout has moved.

Also check that Settings, Stat tiers and Pokémon detail have no backdrop, and that switching tabs swaps the scene at once under the dissolve. On a wide window (rail), the scene spans the column beside the rail.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/Scenery.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/core/designsystem/CellRunsTest.kt app/src/test/java/app/pokihelp/ui/BackdropRoutesTest.kt
git commit -m "Draw each tab's scene behind a transparent Scaffold: a dithered sky under the top bar and a tiled ground strip above the navigation bar, full width and still" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Type-tinted detail hero

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/HeroBands.kt`
- Modify: `app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt` (`Hero`, around line 208)
- Test (create): `app/src/test/java/app/pokihelp/core/designsystem/HeroBandsTest.kt`

**Interfaces:**
- Consumes (Task 1): `contrastRatio`, `AA_CONTRAST`, `joinShowsNext`, `SCENERY_CELL_DP`; (Task 2): `List<Path>.addCellRow(cells, cell, top, indexAt)`; `TypeColor(chip, onChip, rim, tint, onTint, accent)`, `pokiTypeColors(dark: Boolean)`, `ALL_TYPES` (`app.pokihelp.core.domain`).
- Produces:
  - `internal const val HERO_BANDS = 4`
  - `fun heroBandColors(first: TypeColor, second: TypeColor?): List<Color>` (size 4; `[0]` is always `first.tint`)
  - `internal fun heroBandAt(col: Int, row: Int, rows: Int): Int` (0..3)
  - `fun Modifier.heroBands(colors: List<Color>, shape: Shape): Modifier`

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/core/designsystem/HeroBandsTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.compositeOver
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroBandsTest {
    private val both = listOf(false, true).map { it to pokiTypeColors(it) }

    /** Spec §2 hard rule: the first type's onTint keeps AA on every band, all 18x18 pairs (and single types), both themes. */
    @Test fun everyTypePairKeepsOnTintAa() {
        for ((dark, colors) in both) for (a in ALL_TYPES) for (b in ALL_TYPES + listOf<String?>(null)) {
            if (a == b) continue
            val first = colors[a]
            val bands = heroBandColors(first, b?.let { colors[it] })
            assertEquals(HERO_BANDS, bands.size)
            assertEquals("$a/$b dark=$dark: the top band matches the status-bar scrim", first.tint, bands[0])
            for (band in bands) {
                val r = contrastRatio(first.onTint, band)
                assertTrue("$a/$b dark=$dark onTint on $band is $r", r >= AA_CONTRAST)
            }
        }
    }

    /** Light keeps the hero chip's deeper step: the accent at 25% over the tint. */
    @Test fun singleTypeStepsFromTintToTheChipsDeeperStep() {
        val colors = pokiTypeColors(false)
        for (t in ALL_TYPES) {
            val c = colors[t]
            val bands = heroBandColors(c, null)
            assertEquals(t, c.tint, bands[0])
            assertEquals(t, c.accent.copy(alpha = 0.25f).compositeOver(c.tint), bands[3])
        }
    }

    /** Dark Electric fails AA at 25%, so its ramp eases (still a real step, still AA). */
    @Test fun aFailingRampEasesInsteadOfGoingFlat() {
        val c = pokiTypeColors(true)["electric"]
        val bands = heroBandColors(c, null)
        assertNotEquals(c.accent.copy(alpha = 0.25f).compositeOver(c.tint), bands[3])
        assertNotEquals(c.tint, bands[3])
    }

    @Test fun dualTopHalfIsTheFirstTintAndTheBottomStepsIntoTheSecond() {
        val colors = pokiTypeColors(false)
        val fire = colors["fire"]
        val water = colors["water"]
        assertEquals(
            listOf(fire.tint, fire.tint, water.tint.copy(alpha = 0.5f).compositeOver(fire.tint), water.tint),
            heroBandColors(fire, water),
        )
    }

    /** Spec §2: a pair that fails the check falls back to the first type's single-type ramp. */
    @Test fun aFailingPairFallsBackToTheFirstTypesRamp() {
        val fire = pokiTypeColors(false)["fire"]
        val clash = fire.copy(tint = fire.onTint) // a second tint the first type's text cannot sit on
        assertEquals(heroBandColors(fire, null), heroBandColors(fire, clash))
    }

    @Test fun bandsAreFourWithEightDpJoinsCentredOnEvenEdges() {
        val rows = 100 // edges at 24, 50, 74 (25 and 75 round down to even)
        for (col in 0 until 16) {
            for (row in 0 until 22) assertEquals("row $row", 0, heroBandAt(col, row, rows))
            for (row in 26 until 48) assertEquals("row $row", 1, heroBandAt(col, row, rows))
            for (row in 52 until 72) assertEquals("row $row", 2, heroBandAt(col, row, rows))
            for (row in 76 until rows) assertEquals("row $row", 3, heroBandAt(col, row, rows))
        }
        for ((edge, band) in listOf(24 to 1, 50 to 2, 74 to 3)) {
            val counts = (edge - 2 until edge + 2).map { row ->
                val cells = (0 until 16).map { heroBandAt(it, row, rows) }
                assertTrue("row $row: $cells", cells.all { it == band || it == band - 1 })
                cells.count { it == band }
            }
            assertEquals("join at $edge", listOf(4, 4, 12, 12), counts)
        }
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.HeroBandsTest"`
Expected: FAIL to compile with `Unresolved reference: heroBandColors` (and `HERO_BANDS`, `heroBandAt`).

- [ ] **Step 3: Write the implementation**

Create `app/src/main/java/app/pokihelp/core/designsystem/HeroBands.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import app.pokihelp.core.designsystem.art.PixelArt
import kotlin.math.ceil

/** Spec §2: the detail hero is four equal bands, top to bottom. */
internal const val HERO_BANDS = 4

/** The hero chip's deeper step (accent over tint) and the gentler steps tried when it would break onTint AA. */
private val RAMP_SHARES = floatArrayOf(0.25f, 0.2f, 0.15f, 0.1f, 0.05f)

private fun List<Color>.keepAa(onTint: Color) = all { contrastRatio(onTint, it) >= AA_CONTRAST }

/** Single type: the tint stepping to the accent at [RAMP_SHARES] over it, eased only as far as onTint AA needs. */
private fun singleTypeBands(c: TypeColor): List<Color> {
    for (share in RAMP_SHARES) {
        val bands = List(HERO_BANDS) { i -> c.accent.copy(alpha = share * i / (HERO_BANDS - 1)).compositeOver(c.tint) }
        if (bands.keepAa(c.onTint)) return bands
    }
    return List(HERO_BANDS) { c.tint } // tint/onTint is AA-tested for every type
}

/**
 * Spec §2: the hero's band colours, top first. One type: its tint stepping deeper. Two types: the first tint on the top
 * two bands, stepping into the second tint below. Run-time check: if the first type's onTint loses AA on any band, the
 * hero uses the first type's single-type ramp. The top band is always [first]'s tint, which the status-bar scrim matches.
 */
fun heroBandColors(first: TypeColor, second: TypeColor?): List<Color> {
    if (second == null) return singleTypeBands(first)
    val dual = listOf(first.tint, first.tint, second.tint.copy(alpha = 0.5f).compositeOver(first.tint), second.tint)
    return if (dual.keepAa(first.onTint)) dual else singleTypeBands(first)
}

/**
 * The band (0..3) that cell ([col], [row]) shows in a hero [rows] cells tall: four equal bands with an 8dp dithered join
 * centred on each edge. Edges round down to even rows, so every join starts on the same Bayer phase.
 */
internal fun heroBandAt(col: Int, row: Int, rows: Int): Int {
    for (b in 1 until HERO_BANDS) {
        val edge = (rows * b / HERO_BANDS) and 1.inv()
        if (row < edge - 2) return b - 1
        if (row < edge + 2) return if (joinShowsNext(col, row, edge - 2)) b else b - 1
    }
    return HERO_BANDS - 1
}

/** Fills [shape] with [colors] as dithered bands ([heroBandAt]) in whole-pixel 2dp cells. Behind content; never clips it. */
fun Modifier.heroBands(colors: List<Color>, shape: Shape): Modifier = drawWithCache {
    val cell = PixelArt.integerScale(1, SCENERY_CELL_DP, density).toFloat()
    val rows = ceil(size.height / cell).toInt()
    val cols = ceil(size.width / cell).toInt()
    val paths = List(colors.size) { Path() }
    for (row in 0 until rows) paths.addCellRow(cols, cell, row * cell) { col -> heroBandAt(col, row, rows) }
    val clip = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    onDrawBehind { clipPath(clip) { paths.forEachIndexed { i, p -> drawPath(p, colors[i]) } } }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.HeroBandsTest"`
Expected: PASS (6 tests).

- [ ] **Step 5: Use the bands in the detail hero**

In `feature/dex/DetailScreen.kt` add these imports:

```kotlin
import androidx.compose.runtime.remember
import app.pokihelp.core.designsystem.heroBandColors
import app.pokihelp.core.designsystem.heroBands
```

In `Hero`, replace:

```kotlin
    val c = LocalPokiTypeColors.current[s.types.first()]
    Column(
        Modifier.fillMaxWidth()
            .background(c.tint, PixelShapes.c8Bottom)
```

with:

```kotlin
    val typeColors = LocalPokiTypeColors.current
    val c = typeColors[s.types.first()]
    val second = s.types.getOrNull(1)?.let { typeColors[it] }
    val bands = remember(c, second) { heroBandColors(c, second) }
    Column(
        Modifier.fillMaxWidth()
            .heroBands(bands, PixelShapes.c8Bottom)
```

Leave the rest alone: the hero's size, layout, controls, sprite flight, bob, and the status-bar scrim, which keeps `heroTint` (the first type's tint, which is band 0). `background` is still used by the list and the scrim, so keep its import.

- [ ] **Step 6: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 7: Device check**

On cma_16, open detail for a single-type Pokémon (Pikachu), a dual-type one (Charizard) and Garchomp, in light and dark. Check these:
- The hero shows four dithered bands, and its height and layout are unchanged.
- The bottom corners keep the pixel step.
- The status bar matches the top band.
- The sprite flight and the bob still work.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/HeroBands.kt app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt app/src/test/java/app/pokihelp/core/designsystem/HeroBandsTest.kt
git commit -m "Paint the Pokémon detail hero as four dithered bands in its type colours, checked for AA at run time with a single-type fallback" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Adaptive app icon from Bitto

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/art/Bitto.kt`, `app/src/main/AndroidManifest.xml`
- Create (test side): `app/src/test/java/app/pokihelp/core/designsystem/art/IconXml.kt`, `app/src/test/java/app/pokihelp/core/designsystem/art/IconXmlTest.kt`
- Create (generated by the test): `app/src/main/res/drawable/ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `ic_launcher_monochrome.xml`
- Create: `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`

**Interfaces:**
- Consumes: `Bitto` (`object`, private `Canvas`, `base()`, `make(...)`).
- Produces:
  - `internal val Bitto.palette: Map<Char, Color>`, `internal val Bitto.idleRows: List<String>` (24 rows of 24 chars, '.' clear)
  - Test side: `internal object IconXml { ICON_VIEWPORT = 54; ICON_ORIGIN = 15; ICON_UNIT_DP = 2; fun foreground(): String; fun background(): String; fun monochrome(): String }` and `internal fun checkGolden(res: File, files: Map<String, String>)`. Task 5 adds `SPLASH_*` and `splash()`.

- [ ] **Step 1: Expose Bitto's idle grid**

In `core/designsystem/art/Bitto.kt` replace:

```kotlin
    private val palette = mapOf(
```

with:

```kotlin
    internal val palette = mapOf(
```

and replace:

```kotlin
    val idle: ImageVector by lazy { make("idle") {} }
```

with:

```kotlin
    /** The idle grid, row by row ('.' clear): the in-app sprite and the one source of the launcher icon and splash. */
    internal val idleRows: List<String> by lazy { base().rows() }

    val idle: ImageVector by lazy { PixelArt.grid("bitto_idle", idleRows, palette) }
```

- [ ] **Step 2: Write the generator (test side)**

Create `app/src/test/java/app/pokihelp/core/designsystem/art/IconXml.kt`:

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

/**
 * Spec §3–4: writes the launcher icon and splash vectors from [Bitto.idleRows], so they can never drift from the in-app
 * Bitto. One viewport unit is one art pixel; Bitto is centred. Output is deterministic (grid order, fixed formatting).
 */
internal object IconXml {
    /** 108dp adaptive-icon canvas at 2dp per unit. */
    const val ICON_VIEWPORT = 54
    const val ICON_UNIT_DP = 2
    const val ICON_ORIGIN = (ICON_VIEWPORT - 24) / 2

    private const val GOLD = "#FFC83D"
    private const val INK = "#1C1428"

    private class P(val color: String, val data: String, val alpha: String? = null)

    fun foreground(): String = vector(ICON_VIEWPORT * ICON_UNIT_DP, ICON_VIEWPORT, bittoPaths(ICON_ORIGIN))

    /** Bitto's silhouette in one colour; the system recolours it from alpha. */
    fun monochrome(): String =
        vector(ICON_VIEWPORT * ICON_UNIT_DP, ICON_VIEWPORT, listOf(P("#FFFFFF", runs(ICON_ORIGIN) { it != '.' })))

    /** Gold, full bleed, with a 2dp ink grid at 10% every 12dp, symmetric about the centre (lines centred on 3 + 6n). */
    fun background(): String {
        val lines = buildString {
            for (n in 0 until ICON_VIEWPORT / 6) {
                val a = "${6 * n + 2}.5"
                append("M$a,0h1v${ICON_VIEWPORT}h-1z")
                append("M0,${a}h${ICON_VIEWPORT}v1h-${ICON_VIEWPORT}z")
            }
        }
        val full = "M0,0h${ICON_VIEWPORT}v${ICON_VIEWPORT}h-${ICON_VIEWPORT}z"
        return vector(ICON_VIEWPORT * ICON_UNIT_DP, ICON_VIEWPORT, listOf(P(GOLD, full), P(INK, lines, alpha = "0.1")))
    }

    /** One path per Bitto colour, in the order the colours first appear in the grid. */
    private fun bittoPaths(origin: Int): List<P> =
        Bitto.idleRows.joinToString("").filter { it != '.' }.toSet().map { ch -> P(hex(Bitto.palette.getValue(ch)), runs(origin) { it == ch }) }

    /** Horizontal runs of [take] cells as closed 1-unit-tall rects, offset by [origin] units. */
    private fun runs(origin: Int, take: (Char) -> Boolean): String = buildString {
        Bitto.idleRows.forEachIndexed { y, row ->
            var x = 0
            while (x < row.length) {
                if (!take(row[x])) { x++; continue }
                val start = x
                while (x < row.length && take(row[x])) x++
                append("M${origin + start},${origin + y}h${x - start}v1h-${x - start}z")
            }
        }
    }

    private fun hex(c: Color) = "#%06X".format(c.toArgb() and 0xFFFFFF)

    private fun vector(sizeDp: Int, viewport: Int, paths: List<P>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        append("<!-- Generated by IconXmlTest from Bitto.idle. Do not edit: delete this file and run the unit tests to regenerate. -->\n")
        append("<vector xmlns:android=\"http://schemas.android.com/apk/res/android\"\n")
        append("    android:width=\"${sizeDp}dp\"\n")
        append("    android:height=\"${sizeDp}dp\"\n")
        append("    android:viewportWidth=\"$viewport\"\n")
        append("    android:viewportHeight=\"$viewport\">\n")
        for (p in paths) {
            append("    <path\n")
            append("        android:fillColor=\"${p.color}\"\n")
            if (p.alpha != null) append("        android:fillAlpha=\"${p.alpha}\"\n")
            append("        android:pathData=\"${p.data}\" />\n")
        }
        append("</vector>\n")
    }
}

/**
 * Golden check for generated resources under [res]. A missing file is written from the generator and the run fails, asking
 * for a review; an existing file must equal the generator's output exactly (line endings normalised).
 */
internal fun checkGolden(res: File, files: Map<String, String>) {
    assertTrue("wrong working directory", res.isDirectory)
    val written = mutableListOf<String>()
    for ((path, xml) in files) {
        val f = File(res, path)
        if (!f.exists()) {
            f.parentFile.mkdirs()
            f.writeText(xml)
            written += path
            continue
        }
        assertEquals("$path drifted from Bitto.idle: delete it and run the tests again to regenerate", xml, f.readText().replace("\r\n", "\n"))
    }
    assertTrue("Wrote $written from the generator: review them, then run the tests again", written.isEmpty())
}
```

- [ ] **Step 3: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/designsystem/art/IconXmlTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.art

import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconXmlTest {
    private val res = File("src/main/res")

    /** Farthest corner of any opaque Bitto pixel from the canvas centre, in dp, at [origin] units of [unitDp] on [viewport]. */
    private fun farthestCornerDp(origin: Int, unitDp: Int, viewport: Int): Double {
        val c = viewport / 2.0
        var far = 0.0
        Bitto.idleRows.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                if (ch != '.') for (dx in 0..1) for (dy in 0..1) {
                    far = maxOf(far, hypot(origin + x + dx - c, origin + y + dy - c) * unitDp)
                }
            }
        }
        return far
    }

    @Test fun idleGridIs24x24AndDrawsTheSprite() {
        assertEquals(24, Bitto.idleRows.size)
        assertTrue(Bitto.idleRows.all { it.length == 24 })
        assertEquals(24f, Bitto.idle.viewportWidth, 0f)
    }

    /** The icon can never drift from the in-app Bitto (spec §3). */
    @Test fun checkedInIconMatchesTheGenerator() = checkGolden(
        res,
        mapOf(
            "drawable/ic_launcher_foreground.xml" to IconXml.foreground(),
            "drawable/ic_launcher_background.xml" to IconXml.background(),
            "drawable/ic_launcher_monochrome.xml" to IconXml.monochrome(),
        ),
    )

    /** Spec §3: every opaque pixel lies inside the 66dp safe circle of the 108dp canvas. */
    @Test fun foregroundStaysInsideTheSafeCircle() {
        val far = farthestCornerDp(IconXml.ICON_ORIGIN, IconXml.ICON_UNIT_DP, IconXml.ICON_VIEWPORT)
        assertTrue("farthest Bitto corner is ${far}dp from the centre", far <= 33.0)
    }

    @Test fun bittoIsCentredAtTwoDpPerPixel() {
        assertEquals(15, IconXml.ICON_ORIGIN) // (108dp - 48dp) / 2 = 30dp = 15 units
        assertEquals(108, IconXml.ICON_VIEWPORT * IconXml.ICON_UNIT_DP)
    }

    @Test fun manifestUsesTheAdaptiveIcon() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android:icon=\"@mipmap/ic_launcher\""))
        assertTrue(manifest.contains("android:roundIcon=\"@mipmap/ic_launcher_round\""))
        for (name in listOf("ic_launcher", "ic_launcher_round")) {
            val xml = File(res, "mipmap-anydpi-v26/$name.xml").readText()
            for (layer in listOf("background", "foreground", "monochrome")) {
                assertTrue("$name $layer", xml.contains("<$layer android:drawable=\"@drawable/ic_launcher_$layer\" />"))
            }
        }
    }
}
```

- [ ] **Step 4: Run the tests to see them fail and write the drawables**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.IconXmlTest"`
Expected: FAIL. `checkedInIconMatchesTheGenerator` fails with `Wrote [drawable/ic_launcher_foreground.xml, drawable/ic_launcher_background.xml, drawable/ic_launcher_monochrome.xml] from the generator: review them, then run the tests again`. `manifestUsesTheAdaptiveIcon` fails because the manifest has no icon. The other three pass.

- [ ] **Step 5: Review the generated drawables**

Open the three files under `app/src/main/res/drawable/`. Check:
- Each is a `<vector>` of `108dp` with a `54` viewport.
- `ic_launcher_foreground.xml` has one path per Bitto colour. The first is `#6EDAFF`, starting `M26,16h2v1h-2z` (the antenna spark at grid (11,1) plus 15).
- `ic_launcher_monochrome.xml` has one `#FFFFFF` path.
- `ic_launcher_background.xml` has the `#FFC83D` square and one `#1C1428` path with `android:fillAlpha="0.1"`, starting `M2.5,0h1v54h-1zM0,2.5h54v1h-54z`.

- [ ] **Step 6: Add the adaptive icon and wire it**

Create `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
```

Create `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` with exactly the same content.

In `app/src/main/AndroidManifest.xml` replace:

```xml
        android:label="@string/app_name"
```

with:

```xml
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:label="@string/app_name"
```

- [ ] **Step 7: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.IconXmlTest" --tests "app.pokihelp.core.designsystem.art.PixelArtTest"`
Expected: PASS (5 + the existing PixelArt tests; `bittoPosesAreAllDifferent` still passes because `idle` is the same grid).

- [ ] **Step 8: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL (aapt2 compiles the vectors and the adaptive icon), all tests pass.

- [ ] **Step 9: Device check**

Install on cma_16 and check the launcher icon on the home screen and in the app drawer:
- Bitto is on gold with a faint grid, and nothing is cut off by the mask.
- With themed icons on (Android 13+), the silhouette shows.

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/art/Bitto.kt app/src/test/java/app/pokihelp/core/designsystem/art/IconXml.kt app/src/test/java/app/pokihelp/core/designsystem/art/IconXmlTest.kt app/src/main/res/drawable/ic_launcher_foreground.xml app/src/main/res/drawable/ic_launcher_background.xml app/src/main/res/drawable/ic_launcher_monochrome.xml app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml app/src/main/AndroidManifest.xml
git commit -m "Give the app its own adaptive icon: Bitto idle on a gold grid with a themed silhouette, generated from the in-app sprite and held to it by a golden test" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Splash screen and window colours

**Files:**
- Modify (test side): `app/src/test/java/app/pokihelp/core/designsystem/art/IconXml.kt`, `app/src/test/java/app/pokihelp/core/designsystem/art/IconXmlTest.kt`
- Create (generated by the test): `app/src/main/res/drawable/splash_bitto.xml`
- Create: `app/src/main/res/drawable/splash_background.xml`, `app/src/main/res/values/colors.xml`, `app/src/main/res/values-night/colors.xml`, `app/src/main/res/values-v31/themes.xml`
- Modify: `app/src/main/res/values/themes.xml`
- Delete: `app/src/main/res/values-night/themes.xml`
- Test (create): `app/src/test/java/app/pokihelp/core/designsystem/WindowColorsTest.kt`

**Interfaces:**
- Consumes (Task 4): `IconXml` (private `vector`, `bittoPaths`), `checkGolden(res, files)`, the `farthestCornerDp` helper in `IconXmlTest`; `PokiLightColors.background` (`#F6ECD6`), `PokiDarkColors.background` (`#0C0D26`).
- Produces: `IconXml.SPLASH_VIEWPORT = 72`, `SPLASH_UNIT_DP = 4`, `SPLASH_ORIGIN = 24`, `IconXml.splash(): String`; resources `@color/window_background`, `@drawable/splash_bitto`, `@drawable/splash_background`.

- [ ] **Step 1: Write the failing tests**

Append inside `class IconXmlTest` (in `IconXmlTest.kt`):

```kotlin
    /** Spec §4: the splash Bitto comes from the same generator. */
    @Test fun checkedInSplashMatchesTheGenerator() = checkGolden(res, mapOf("drawable/splash_bitto.xml" to IconXml.splash()))

    /** Spec §4: Bitto at 4dp per pixel (96dp) on the 288dp canvas, inside the 192dp circle. */
    @Test fun splashStaysInsideItsCircle() {
        assertEquals(288, IconXml.SPLASH_VIEWPORT * IconXml.SPLASH_UNIT_DP)
        val far = farthestCornerDp(IconXml.SPLASH_ORIGIN, IconXml.SPLASH_UNIT_DP, IconXml.SPLASH_VIEWPORT)
        assertTrue("farthest Bitto corner is ${far}dp from the centre", far <= 96.0)
    }
```

Create `app/src/test/java/app/pokihelp/core/designsystem/WindowColorsTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec §4: the window and splash colours equal the page colour in each theme, so the first frame does not flash. */
class WindowColorsTest {
    private val res = File("src/main/res")

    private fun windowColor(path: String): Color {
        val xml = File(res, path).readText()
        val hex = Regex("""<color name="window_background">#([0-9A-Fa-f]{6})</color>""").find(xml)?.groupValues?.get(1)
            ?: error("no window_background in $path")
        return Color(0xFF000000 or hex.toLong(16))
    }

    @Test fun lightWindowIsTheCreamPage() = assertEquals(PokiLightColors.background, windowColor("values/colors.xml"))

    @Test fun darkWindowIsTheInkPage() = assertEquals(PokiDarkColors.background, windowColor("values-night/colors.xml"))

    @Test fun themesReadTheColourResource() {
        val base = File(res, "values/themes.xml").readText()
        assertTrue(base.contains("<item name=\"android:windowBackground\">@drawable/splash_background</item>"))
        assertFalse("no hard-coded window colour", Regex("""windowBackground">#""").containsMatchIn(base))
        val v31 = File(res, "values-v31/themes.xml").readText()
        assertTrue(v31.contains("<item name=\"android:windowBackground\">@color/window_background</item>"))
        assertTrue(v31.contains("<item name=\"android:windowSplashScreenBackground\">@color/window_background</item>"))
        assertTrue(v31.contains("<item name=\"android:windowSplashScreenAnimatedIcon\">@drawable/splash_bitto</item>"))
        // Night outranks -v31 in resource matching: a night theme file would hide the splash attributes in dark mode.
        assertFalse(File(res, "values-night/themes.xml").exists())
    }

    @Test fun preAndroid12SplashIsThePageWithBittoCentred() {
        val xml = File(res, "drawable/splash_background.xml").readText()
        assertTrue(xml.contains("<item android:drawable=\"@color/window_background\" />"))
        assertTrue(xml.contains("<item android:drawable=\"@drawable/splash_bitto\" android:gravity=\"center\" />"))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.IconXmlTest" --tests "app.pokihelp.core.designsystem.WindowColorsTest"`
Expected: FAIL to compile with `Unresolved reference: splash` (and `SPLASH_VIEWPORT`, `SPLASH_UNIT_DP`, `SPLASH_ORIGIN`).

- [ ] **Step 3: Add the splash to the generator**

In `app/src/test/java/app/pokihelp/core/designsystem/art/IconXml.kt`, replace:

```kotlin
    const val ICON_ORIGIN = (ICON_VIEWPORT - 24) / 2
```

with:

```kotlin
    const val ICON_ORIGIN = (ICON_VIEWPORT - 24) / 2

    /** 288dp Android 12 splash canvas at 4dp per unit (Bitto 96dp, inside the 192dp circle); no icon background. */
    const val SPLASH_VIEWPORT = 72
    const val SPLASH_UNIT_DP = 4
    const val SPLASH_ORIGIN = (SPLASH_VIEWPORT - 24) / 2
```

and replace:

```kotlin
    fun foreground(): String = vector(ICON_VIEWPORT * ICON_UNIT_DP, ICON_VIEWPORT, bittoPaths(ICON_ORIGIN))
```

with:

```kotlin
    fun foreground(): String = vector(ICON_VIEWPORT * ICON_UNIT_DP, ICON_VIEWPORT, bittoPaths(ICON_ORIGIN))

    fun splash(): String = vector(SPLASH_VIEWPORT * SPLASH_UNIT_DP, SPLASH_VIEWPORT, bittoPaths(SPLASH_ORIGIN))
```

- [ ] **Step 4: Run the tests once to write the splash vector**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.IconXmlTest" --tests "app.pokihelp.core.designsystem.WindowColorsTest"`
Expected: FAIL. `checkedInSplashMatchesTheGenerator` fails with `Wrote [drawable/splash_bitto.xml] from the generator: review them, then run the tests again`. `WindowColorsTest` fails too, because its resources do not exist yet. The vector must exist before any resource refers to it, or aapt2 cannot link and the tests cannot run. Open the file and check two things. It is a `288dp` vector with a `72` viewport. Its first path is `#6EDAFF`, starting `M35,25h2v1h-2z`.

- [ ] **Step 5: Write the colour and theme resources**

Create `app/src/main/res/values/colors.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <!-- Equals PokiLightColors.background (WindowColorsTest), so the first frame does not flash. -->
    <color name="window_background">#F6ECD6</color>
</resources>
```

Create `app/src/main/res/values-night/colors.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <!-- Equals PokiDarkColors.background (WindowColorsTest). -->
    <color name="window_background">#0C0D26</color>
</resources>
```

Replace the whole of `app/src/main/res/values/themes.xml` with:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="Theme.PokiHelp" parent="android:Theme.Material.NoActionBar">
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <!-- Android 8-11 splash: the page colour with Bitto centred. Compose paints over it from the first frame. -->
        <item name="android:windowBackground">@drawable/splash_background</item>
    </style>
</resources>
```

Delete `app/src/main/res/values-night/themes.xml`:

```bash
git rm app/src/main/res/values-night/themes.xml
```

Create `app/src/main/res/values-v31/themes.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <!-- Android 12+: the system splash shows Bitto on the page colour and leaves at the first frame. -->
    <style name="Theme.PokiHelp" parent="android:Theme.Material.NoActionBar">
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:navigationBarColor">@android:color/transparent</item>
        <item name="android:windowBackground">@color/window_background</item>
        <item name="android:windowSplashScreenBackground">@color/window_background</item>
        <item name="android:windowSplashScreenAnimatedIcon">@drawable/splash_bitto</item>
    </style>
</resources>
```

Create `app/src/main/res/drawable/splash_background.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:drawable="@color/window_background" />
    <item android:drawable="@drawable/splash_bitto" android:gravity="center" />
</layer-list>
```

- [ ] **Step 6: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.IconXmlTest" --tests "app.pokihelp.core.designsystem.WindowColorsTest"`
Expected: PASS (7 + 4 tests).

- [ ] **Step 7: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 8: Device check**

On cma_16 (Android 12+), force-stop the app and cold-start it from the launcher, in light and dark system theme. Capture a splash frame (screen recording or `adb shell screencap` right after launch). Check these:
- Bitto shows on the cream (light) or ink (dark) page.
- There is no icon background.
- The switch to the app has no colour flash.

Check that logcat has no FATAL or ANR.

- [ ] **Step 9: Commit**

```bash
git add app/src/test/java/app/pokihelp/core/designsystem/art/IconXml.kt app/src/test/java/app/pokihelp/core/designsystem/art/IconXmlTest.kt app/src/test/java/app/pokihelp/core/designsystem/WindowColorsTest.kt app/src/main/res/drawable/splash_bitto.xml app/src/main/res/drawable/splash_background.xml app/src/main/res/values/colors.xml app/src/main/res/values-night/colors.xml app/src/main/res/values/themes.xml app/src/main/res/values-v31/themes.xml
git commit -m "Add a Bitto splash on the page colour for Android 12+ and a matching window background for older versions, and fix the light window colour so the first frame no longer flashes" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

(The `git rm` in Step 5 already staged the deleted `values-night/themes.xml`.)

---

## Acceptance (spec "Testing", after Task 5)

- Unit tests:
  - Backdrop contrast against `onSurface` and `onSurfaceVariant` for every scene in both themes, and tile shape (`SceneryTest`).
  - Sky and band dither at the joins (`SceneryTest`, `HeroBandsTest`).
  - Hero band contrast for all 18×18 pairs plus single types in both themes, and the fallback (`HeroBandsTest`).
  - Icon and splash golden files and safe circles (`IconXmlTest`).
  - Window colours match `Color.kt` (`WindowColorsTest`).
  - `cellRuns` and `backdropFor`.
  - The existing 497 tests stay green.
- Device check on cma_16 only, with screenshots:
  - All five tabs, light and dark, at 411dp/font 1.0 and 320dp/font 1.3. The scenery is visible and quiet, and no layout changes.
  - Detail for a single-type, a dual-type and a dark-theme Pokémon.
  - The launcher icon on the home screen, and a cold-start splash frame.
  - No FATAL or ANR in logcat.
- Known limit (spec §4): on fractional densities the system draws the icon and splash vectors itself, so a 1px seam may differ between rows. In-app drawing uses whole-number scales.
