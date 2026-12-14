# Stage 2: Pixel Basics + Compact Density Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace every Material drawable with code-drawn art (colourful voxel icons for features and sections, clean flat glyphs for utilities, Bitto for empty states), swap the M3 switch, slider and progress bar for pixel controls, step the skeleton, deepen night mode, turn the Home quick tools into one compact voxel row, and tighten density on every screen.

**Architecture:** Shared primitives land first in the design system: `Dense` tokens, whole-pixel `PixelIcon`, four new flat glyphs, twelve new voxel prism lists plus a `VoxelIcon` composable (Task 1); Bitto poses, compact `EmptyState` and a 4-frame `SkeletonBlock` (Task 2); `PixelSwitch`, `PixelSlider` (inside `SpSlider`) and `PixelProgressBar` (Task 3); night colours, card edge, selected glow and the component density pass (Task 4). Screens are then swept in three non-overlapping groups (Tasks 5-7), each file touched by exactly one sweep task. Task 8 deletes the drawables and adds the guard test.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3 1.5 + the in-house pixel design system), Compose BOM 2026.12.00, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-13-pokihelp-stage2-pixel-basics-design.md` (binding; read it before any task).

## Global Constraints

- Visual redesign only: keep every screen's behaviour, navigation, data, view models and game logic.
- No Hilt, no Room, no dynamic color. No new dependencies.
- Never rounded corners or blurred elevation. Pixel art scales by whole numbers only, with FilterQuality.None.
- Accessibility: AA contrast, 48dp touch targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion version of every animation.
- All art is hand-drawn in code (PixelIcons / VoxelArt prisms / Bitto canvas). Never PixelLab or any generator or downloaded asset.
- Safe area + responsive: WindowInsets respected (SafeBarsInsets, consumeWindowInsets), WidthClass/LocalWidthClass, MaxContentWidth 840dp, screenPadding().
- Compact/professional: no oversized chrome, no mid-word breaks, no truncated words or ellipsis on names/labels, no pills, verified at 320dp + font 1.3 and 411dp + font 1.0.
- Known Compose pitfalls: never IntrinsicSize.Max; no intrinsic measurement of BoxWithConstraints/SubcomposeLayout/LazyRow; text measurement inside remember with complete keys using the same style the text renders with.
- Gift codes and patch notes are sample data and must show a "Sample" label.
- Build/test: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug` (Git Bash). 414 tests pass today.
- Single test class: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "<fully.qualified.Class>"`.
- Spacing comes from `Spacing` (xs 4, sm 8, md 12, lg 16, xl 24) and the new `Dense` tokens wherever one exists.
- When an edit leaves an import unused, delete it; add the imports each new snippet needs (all live in `app.pokihelp.core.designsystem`, `…designsystem.art` or `…designsystem.components` unless noted).
- Commit messages are plain English and end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

All source paths below are under `app/src/main/java/app/pokihelp/`; test paths under `app/src/test/java/app/pokihelp/`.

## File Structure

| File | Change | Task |
|---|---|---|
| `core/designsystem/Tokens.kt` | `object Dense` | 1 |
| `core/designsystem/art/PixelArt.kt` | `nearestScale` | 1 |
| `core/designsystem/components/PixelText.kt` | `PixelIcon` draws at a whole-number scale | 1 |
| `core/designsystem/art/PixelIcons.kt` | `chevronUp`, `download`, `refresh`, `eyeOff` | 1 |
| `core/designsystem/art/VoxelIcons.kt` | 6 ramps, 12 icons, `prisms`, `all` | 1 |
| `core/designsystem/components/VoxelIcon.kt` | Create: `VoxelIcon` | 1 |
| `core/designsystem/Color.kt` | `PokiToolAccents` (1); night colours, `cardEdge`, `selectedGlow` (4) | 1, 4 |
| `core/designsystem/art/Bitto.kt` | 4 poses | 2 |
| `core/designsystem/components/EmptyState.kt` | compact sizes, sample pose (2); Int overload removed (8) | 2, 8 |
| `core/designsystem/components/SkeletonBlock.kt` | 4-frame band | 2 |
| `core/designsystem/PokiMotion.kt` | `skeletonFrameMs` (2), `progressFrameMs` (3) | 2, 3 |
| `core/designsystem/components/PixelSwitch.kt`, `PixelSlider.kt`, `PixelProgressBar.kt` | Create | 3 |
| `core/designsystem/components/SpSlider.kt` | uses `PixelSlider` | 3 |
| `core/designsystem/PixelModifiers.kt`, `components/PixelSurface.kt`, `SectionHeader.kt`, `SectionCard.kt`, `PixelTopAppBar.kt`, `PixelButton.kt`, `PixelFilterChip.kt`, `PixelSearchBar.kt`, `TeamCard.kt`, `PokemonListRow.kt`; `res/values-night/themes.xml` | glow, edge, icons on headers, density | 4 |
| `feature/home/HomeScreen.kt`, `HomeCards.kt` | Home sweep | 5 |
| `feature/calc/*`, `feature/settings/SettingsScreen.kt`, `feature/regulation/RegulationScreen.kt`, `feature/speed/SpeedScreen.kt`, `feature/typechart/TypeChartScreen.kt`, `feature/placeholder/ComingSoonScreen.kt`, `ui/PokiHelpAppUi.kt` | sweep | 6 |
| `feature/dex/DexScreen.kt`, `DetailScreen.kt`, `DetailMoves.kt`, `DetailTabs.kt`, `feature/teams/TeamsScreen.kt`, `TeamEditorScreen.kt` | sweep | 7 |
| `res/drawable/ic_*.xml` (34), `IconsTest.kt` | Delete | 8 |
| `NoMaterialDrawablesTest.kt` | Create: guard | 8 |

---

### Task 1: Density tokens, whole-pixel glyphs, new glyphs and the voxel catalogue

**Files:**
- Modify: `core/designsystem/Tokens.kt`, `core/designsystem/art/PixelArt.kt`, `core/designsystem/components/PixelText.kt`, `core/designsystem/art/PixelIcons.kt`, `core/designsystem/art/VoxelIcons.kt`, `core/designsystem/Color.kt`
- Create: `core/designsystem/components/VoxelIcon.kt`
- Test (modify): `core/designsystem/art/PixelArtTest.kt`, `core/designsystem/art/VoxelArtTest.kt`
- Test (create): `core/designsystem/DenseTokensTest.kt`

**Global Constraints (restated):** whole-number art scales only; 48dp touch targets; body ≥ 14sp; all art hand-drawn in code; no new dependencies. No screen changes in this task.

**Interfaces:**
- Produces (used by Tasks 2-8):
  - `object Dense { cardPad, cardPadNarrow, cardGap, headerGap, rowMin, spriteRowMin, listSprite, chipTile, iconTile, glyph, glyphButton, voxel, emptyArt, searchHeight, topBar }` (all `Dp`)
  - `fun PixelArt.nearestScale(artPx: Int, targetDp: Float, density: Float): Int`
  - `PixelIcons.chevronUp`, `.download`, `.refresh`, `.eyeOff` (`ImageVector`)
  - `VoxelIcons.tiers`, `.types`, `.shield`, `.regulation`, `.settings`, `.theme`, `.data`, `.app`, `.backup`, `.credits`, `.bag`, `.calendar` (`ImageVector`); `VoxelIcons.all: Map<String, ImageVector>`; `internal VoxelIcons.prisms: Map<String, List<VoxelArt.Prism>>`
  - `@Composable fun VoxelIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = Dense.voxel)`
  - `object PokiToolAccents { val tiers: Color; val types: Color }`
  - Unchanged signature, new rendering: `internal fun PixelIcon(icon, contentDescription, modifier = Modifier, size: Dp = Dense.glyph, tint = LocalContentColor.current)`

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/designsystem/DenseTokensTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test

class DenseTokensTest {
    @Test fun visibleTilesFitInsideTheTouchTarget() {
        for (d in listOf(Dense.chipTile, Dense.iconTile, Dense.searchHeight)) assertTrue("$d", d <= 48.dp)
    }

    @Test fun rowsKeepTheTouchTarget() {
        assertTrue(Dense.rowMin >= 48.dp)
        assertTrue(Dense.spriteRowMin >= Dense.listSprite + 8.dp)
    }

    @Test fun voxelIconsStayAboveGlyphSize() {
        assertTrue(Dense.voxel >= 24.dp)
        assertTrue(Dense.glyphButton < Dense.voxel)
    }
}
```

In `app/src/test/java/app/pokihelp/core/designsystem/art/PixelArtTest.kt`, change `assertEquals(37, PixelIcons.all.size)` to `assertEquals(41, PixelIcons.all.size)` and add:

```kotlin
    @Test fun nearestScaleRoundsToAWholeNumber() {
        assertEquals(3, PixelArt.nearestScale(16, 16f, 2.625f)) // 42px -> 48px
        assertEquals(2, PixelArt.nearestScale(16, 16f, 2f))
        assertEquals(1, PixelArt.nearestScale(16, 16f, 1f))
        assertEquals(4, PixelArt.nearestScale(16, 24f, 2.625f))
        assertEquals(1, PixelArt.nearestScale(16, 4f, 1f)) // never 0
    }

    @Test fun newGlyphNames() {
        assertEquals("chevron-up", PixelIcons.chevronUp.name)
        assertEquals("eye-off", PixelIcons.eyeOff.name)
    }
```

In `app/src/test/java/app/pokihelp/core/designsystem/art/VoxelArtTest.kt` add:

```kotlin
    @Test fun everyVoxelIconIs24ColourfulAndDistinct() {
        assertEquals(17, VoxelIcons.all.size)
        assertEquals(VoxelIcons.all.keys, VoxelIcons.prisms.keys)
        VoxelIcons.all.forEach { (n, v) ->
            assertEquals(n, 24f, v.viewportWidth, 0f)
            assertEquals(n, 24f, v.viewportHeight, 0f)
            assertTrue(n, v.root.size >= 4)
        }
        val grids = VoxelIcons.prisms.mapValues { (_, p) -> VoxelArt.rasterize(p, 24, VoxelIcons.INK) }
        grids.forEach { (n, g) ->
            val colours = g.flatten().filterNotNull().toSet()
            assertTrue(n, colours.size >= 4)
            assertTrue(n, VoxelIcons.INK in colours)
        }
        assertEquals("two icons rasterise to the same art", grids.size, grids.values.toSet().size)
    }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.*"`
Expected: compilation FAIL, "Unresolved reference: Dense" / "nearestScale" / "chevronUp" / "prisms".

- [ ] **Step 3: Add `Dense` to `core/designsystem/Tokens.kt`**

After `object Spacing { … }` add:

```kotlin
/** Stage-2 compact density (spec §6): tighter chrome; touch targets stay 48dp and body text stays >= 14sp. */
object Dense {
    val cardPad = 12.dp
    val cardPadNarrow = 8.dp
    val cardGap = 8.dp
    val headerGap = 4.dp
    val rowMin = 48.dp
    val spriteRowMin = 56.dp
    val listSprite = 48.dp
    /** Visible filter-chip tile; minimumInteractiveComponentSize keeps the target at 48dp. */
    val chipTile = 32.dp
    /** Visible icon-button tile; the target stays 48dp. */
    val iconTile = 40.dp
    val glyph = 16.dp
    val glyphButton = 24.dp
    val voxel = 28.dp
    val emptyArt = 48.dp
    val searchHeight = 48.dp
    val topBar = 56.dp
}
```

- [ ] **Step 4: `PixelArt.nearestScale` (`core/designsystem/art/PixelArt.kt`)**

After `fun integerScale(...)` add:

```kotlin
    /** Nearest whole scale k = max(1, round(targetDp * density / artPx)): for glyphs that keep their layout size and may overhang into their own margin. */
    fun nearestScale(artPx: Int, targetDp: Float, density: Float): Int =
        maxOf(1, kotlin.math.round(targetDp * density / artPx).toInt())
```

- [ ] **Step 5: Whole-pixel `PixelIcon` (`core/designsystem/components/PixelText.kt`)**

Replace the `PixelIcon` function (and its KDoc) with:

```kotlin
/**
 * Flat pixel glyph at the nearest whole-number scale of its art, centred in a [size] box (spec §3.1). The layout size is
 * always [size]; the art may overhang by under half a step into its own transparent margin, never clipped.
 */
@Composable
internal fun PixelIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = Dense.glyph, tint: Color = LocalContentColor.current) {
    val density = LocalDensity.current
    val artPx = icon.viewportWidth.toInt()
    val side = with(density) { (PixelArt.nearestScale(artPx, size.value, density.density) * artPx).toDp() }
    Box(
        modifier.size(size).then(
            if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image } else Modifier,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(rememberVectorPainter(icon), null, Modifier.requiredSize(side), colorFilter = if (tint.isSpecified) ColorFilter.tint(tint) else null)
    }
}
```

Imports to add: `androidx.compose.foundation.Image`, `androidx.compose.foundation.layout.Box`, `androidx.compose.foundation.layout.requiredSize`, `androidx.compose.ui.Alignment`, `androidx.compose.ui.graphics.ColorFilter`, `androidx.compose.ui.graphics.isSpecified`, `androidx.compose.ui.graphics.vector.rememberVectorPainter`, `androidx.compose.ui.platform.LocalDensity`, `androidx.compose.ui.semantics.Role`, `androidx.compose.ui.semantics.role`, `app.pokihelp.core.designsystem.Dense`, `app.pokihelp.core.designsystem.art.PixelArt`. Remove `androidx.compose.material3.Icon`.

- [ ] **Step 6: Four new glyphs (`core/designsystem/art/PixelIcons.kt`)**

Add `import kotlin.math.pow`. After `val chevronRight …` add:

```kotlin
    val chevronUp by lazy {
        i("chevron-up", "....###....", "...##.##...", "..##...##..", ".##.....##.", "##.......##")
    }
    val download by lazy {
        i("download", ".....#.....", ".....#.....", ".....#.....", ".....#.....", "..#..#..#..", "...#.#.#...",
            "....###....", ".....#.....", "...........", "#.........#", "#.........#", "###########")
    }
    val refresh by lazy {
        i("refresh", "....#####.#..", "..##.....##..", ".#......###..", ".#...........", "#............", "#............",
            "#...........#", "#...........#", ".#.........#.", ".#.........#.", "..##.....##..", "....#####....")
    }
    val eyeOff by lazy {
        val lens = outlineShape(13, 11) { x, y -> abs(y - 5.0) <= 3.6 * (1 - ((x - 6.0) / 6.5).pow(2)) }
        val pupil = shape(13, 11) { x, y -> hypot(x - 6.0, y - 5.0) <= 1.6 }
        i("eye-off", List(11) { y -> String(CharArray(13) { x -> if (lens[y][x] == '#' || pupil[y][x] == '#' || x == y + 1) '#' else '.' }) })
    }
```

In `val all`, after `"chevronRight" to chevronRight,` add `"chevronUp" to chevronUp, "download" to download, "refresh" to refresh, "eyeOff" to eyeOff,`.

- [ ] **Step 7: The voxel catalogue (`core/designsystem/art/VoxelIcons.kt`)**

Change the KDoc to `/** Voxel icons, 24×24, original drawings: the five bottom-bar icons (spec §2.3 of the voxel spec) and the in-screen identity icons (stage-2 spec §3.4). Draw at whole physical-pixel scales only. */`.

After `private val PURPLE = …` add:

```kotlin
    private val TEAL = Ramp(Color(0xFF9BEFE6), Color(0xFF2EC4B6), Color(0xFF1A857B))
    private val ORANGE = Ramp(Color(0xFFFFC59A), Color(0xFFFF8A3D), Color(0xFFC45A17))
    private val STEEL = Ramp(Color(0xFFD9DDEA), Color(0xFF9AA3BF), Color(0xFF636C8A))
    private val BROWN = Ramp(Color(0xFFD9A066), Color(0xFFA8692E), Color(0xFF6E4219))
    private val INDIGO = Ramp(Color(0xFF8C90E0), Color(0xFF4F55B8), Color(0xFF2E327A))
    private val SCREEN = Ramp(Color(0xFF3A4170), Color(0xFF2A2F5C), Color(0xFF1C2040))
    private val CREAM = Ramp(CRT, CRM, CRL)
```

After `internal val metaPrisms = …` add:

```kotlin
    /** Teal three-step ziggurat with a gold cap: stat tiers. */
    internal val tiersPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 4f, 1f, TEAL), pr(0.6f, 0.6f, 1f, 2.8f, 2.8f, 1f, TEAL), pr(1.2f, 1.2f, 2f, 1.6f, 1.6f, 1f, GOLD),
    )
    /** Four type-coloured cubes in a 2x2 checker on a cream base: type chart. */
    internal val typesPrisms = listOf(
        pr(0f, 0f, 0f, 4.4f, 4.4f, 0.6f, CREAM),
        pr(0.2f, 0.2f, 0.6f, 1.9f, 1.9f, 1.4f, RED), pr(2.3f, 0.2f, 0.6f, 1.9f, 1.9f, 1.4f, BLUE),
        pr(0.2f, 2.3f, 0.6f, 1.9f, 1.9f, 1.4f, GREEN), pr(2.3f, 2.3f, 0.6f, 1.9f, 1.9f, 1.4f, GOLD),
    )
    /** Blue upright plaque with a gold cross on its front face: damage taken / dealt. */
    internal val shieldPrisms = listOf(
        pr(0f, 0f, 0f, 3.2f, 0.8f, 4f, BLUE),
        pr(1.3f, 0.8f, 0.6f, 0.6f, 0.12f, 2.8f, GOLD), pr(0.5f, 0.8f, 2.2f, 2.2f, 0.12f, 0.6f, GOLD),
    )
    /** Red rule book, cream pages, gold ribbon: regulation. */
    internal val regulationPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 3f, 0.35f, RED), pr(0.15f, 0.15f, 0.35f, 3.7f, 2.7f, 0.9f, CREAM),
        pr(0f, 0f, 1.25f, 4f, 3f, 0.35f, RED), pr(2.8f, 3f, 0.1f, 0.5f, 0.06f, 1.4f, GOLD),
    )
    /** Steel cross-shaped cog with a gold hub: settings. */
    internal val settingsPrisms = listOf(
        pr(0f, 1.5f, 0f, 4.5f, 1.5f, 1f, STEEL), pr(1.5f, 0f, 0f, 1.5f, 4.5f, 1f, STEEL), pr(1.6f, 1.6f, 1f, 1.3f, 1.3f, 0.5f, GOLD),
    )
    /** Cube split gold (day) and indigo (night): appearance. */
    internal val themePrisms = listOf(pr(0f, 0f, 0f, 2f, 4f, 3f, GOLD), pr(2f, 0f, 0f, 2f, 4f, 3f, INDIGO))
    /** Blue disc stack with cream bands: data. */
    internal val dataPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 4f, 0.9f, BLUE), pr(0f, 0f, 0.9f, 4f, 4f, 0.25f, CREAM),
        pr(0f, 0f, 1.15f, 4f, 4f, 0.9f, BLUE), pr(0f, 0f, 2.05f, 4f, 4f, 0.25f, CREAM),
        pr(0f, 0f, 2.3f, 4f, 4f, 0.9f, BLUE),
    )
    /** Purple PokiHelp cartridge, gold label, dark screen: the app (about, updates). */
    internal val appPrisms = listOf(
        pr(0f, 0f, 0f, 3.4f, 1.2f, 4.2f, PURPLE),
        pr(0.5f, 1.2f, 1.4f, 2.4f, 0.1f, 2.2f, GOLD), pr(0.8f, 1.3f, 1.8f, 1.8f, 0.1f, 1.4f, SCREEN),
    )
    /** Cream cloud with a blue block on top: backup. */
    internal val backupPrisms = listOf(
        pr(0f, 1f, 0f, 4.4f, 2f, 1.4f, CREAM), pr(0.8f, 0.6f, 1.4f, 2.4f, 2.4f, 1f, CREAM), pr(1.5f, 1.3f, 2.4f, 0.9f, 0.9f, 1f, BLUE),
    )
    /** Two cream pages and a red seal: credits. */
    internal val creditsPrisms = listOf(
        pr(0f, 0f, 0f, 3.2f, 4f, 0.4f, CREAM), pr(0.3f, 0.2f, 0.4f, 3.2f, 4f, 0.4f, CREAM), pr(2.2f, 2.8f, 0.8f, 0.9f, 0.9f, 0.5f, RED),
    )
    /** Brown bag, orange flap, gold clasp: held items. */
    internal val bagPrisms = listOf(
        pr(0f, 0f, 0f, 3.4f, 2.4f, 2.6f, BROWN), pr(0f, 0f, 2.6f, 3.4f, 2.4f, 0.5f, ORANGE), pr(1.4f, 2.4f, 1.9f, 0.6f, 0.1f, 0.8f, GOLD),
    )
    /** Cream page, red header, two steel rings: schedule. */
    internal val calendarPrisms = listOf(
        pr(0f, 0f, 0f, 3.6f, 0.8f, 3.6f, CREAM), pr(0f, 0f, 3.6f, 3.6f, 0.8f, 0.8f, RED),
        pr(0.7f, 0.25f, 4.4f, 0.3f, 0.3f, 0.5f, STEEL), pr(2.6f, 0.25f, 4.4f, 0.3f, 0.3f, 0.5f, STEEL),
    )
```

After `val meta: ImageVector by lazy { … }` add:

```kotlin
    val tiers: ImageVector by lazy { VoxelArt.icon("voxel-tiers", tiersPrisms, 24, INK) }
    val types: ImageVector by lazy { VoxelArt.icon("voxel-types", typesPrisms, 24, INK) }
    val shield: ImageVector by lazy { VoxelArt.icon("voxel-shield", shieldPrisms, 24, INK) }
    val regulation: ImageVector by lazy { VoxelArt.icon("voxel-regulation", regulationPrisms, 24, INK) }
    val settings: ImageVector by lazy { VoxelArt.icon("voxel-settings", settingsPrisms, 24, INK) }
    val theme: ImageVector by lazy { VoxelArt.icon("voxel-theme", themePrisms, 24, INK) }
    val data: ImageVector by lazy { VoxelArt.icon("voxel-data", dataPrisms, 24, INK) }
    val app: ImageVector by lazy { VoxelArt.icon("voxel-app", appPrisms, 24, INK) }
    val backup: ImageVector by lazy { VoxelArt.icon("voxel-backup", backupPrisms, 24, INK) }
    val credits: ImageVector by lazy { VoxelArt.icon("voxel-credits", creditsPrisms, 24, INK) }
    val bag: ImageVector by lazy { VoxelArt.icon("voxel-bag", bagPrisms, 24, INK) }
    val calendar: ImageVector by lazy { VoxelArt.icon("voxel-calendar", calendarPrisms, 24, INK) }

    /** Prism lists by contract name (tests rasterise these). */
    internal val prisms: Map<String, List<Prism>> by lazy {
        mapOf(
            "home" to homePrisms, "dex" to dexPrisms, "calc" to calcPrisms, "teams" to teamsPrisms, "meta" to metaPrisms,
            "tiers" to tiersPrisms, "types" to typesPrisms, "shield" to shieldPrisms, "regulation" to regulationPrisms,
            "settings" to settingsPrisms, "theme" to themePrisms, "data" to dataPrisms, "app" to appPrisms,
            "backup" to backupPrisms, "credits" to creditsPrisms, "bag" to bagPrisms, "calendar" to calendarPrisms,
        )
    }

    /** Every voxel icon by contract name. */
    val all: Map<String, ImageVector> by lazy {
        mapOf(
            "home" to home, "dex" to dex, "calc" to calc, "teams" to teams, "meta" to meta,
            "tiers" to tiers, "types" to types, "shield" to shield, "regulation" to regulation,
            "settings" to settings, "theme" to theme, "data" to data, "app" to app,
            "backup" to backup, "credits" to credits, "bag" to bag, "calendar" to calendar,
        )
    }
```

- [ ] **Step 8: Create `core/designsystem/components/VoxelIcon.kt`**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.PixelImage

/** A colourful voxel icon (24px art) at the largest whole-number scale that fits [size]. Decorative unless [contentDescription] is set. */
@Composable
fun VoxelIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = Dense.voxel) =
    PixelImage(icon, artPx = 24, targetDp = size, contentDescription = contentDescription, modifier = modifier)
```

- [ ] **Step 9: Quick-tool accents (`core/designsystem/Color.kt`)**

After `object PokiNavAccents { … }` add:

```kotlin
/** Home quick-tool accents for the two tools that have no tab (Calc and Teams use PokiNavAccents). Same in both themes. */
object PokiToolAccents {
    val tiers = Color(0xFF2EC4B6)
    val types = Color(0xFFFF8A3D)
}
```

- [ ] **Step 10: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.*"`
Expected: PASS. If `everyVoxelIconIs24ColourfulAndDistinct` reports fewer than 4 colours or a duplicate grid, adjust that icon's prism proportions (never the test).

- [ ] **Step 11: Full build and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

```bash
git add app/src/main/java/app/pokihelp/core/designsystem app/src/test/java/app/pokihelp/core/designsystem
git commit -m "Add compact density tokens, whole-pixel glyphs, four new glyphs and twelve voxel icons" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Bitto poses, compact empty states and a stepped skeleton

**Files:**
- Modify: `core/designsystem/art/Bitto.kt`, `core/designsystem/components/EmptyState.kt`, `core/designsystem/components/SkeletonBlock.kt`, `core/designsystem/PokiMotion.kt`
- Test (modify): `core/designsystem/art/PixelArtTest.kt`
- Test (create): `core/designsystem/components/SkeletonFramesTest.kt`

**Global Constraints (restated):** reduced-motion version of every animation; whole-number art scales; art drawn in code on the Bitto canvas only.

**Interfaces:**
- Consumes (Task 1): `Dense.emptyArt`.
- Produces (used by Tasks 5-8): `BittoPose.Searching`, `.NoResults`, `.Offline`, `.NoTeams`; `Bitto.searching`, `.noResults`, `.offline`, `.noTeams`; `internal fun skeletonBandStart(frame: Int): Float`; `PokiMotion.skeletonFrameMs`.
- Unchanged: `EmptyState(pose, title, body, modifier, action)`, `SkeletonBlock(modifier, shape)`.

- [ ] **Step 1: Write the failing tests**

In `PixelArtTest.kt` replace `bittoPosesAre24x24` with:

```kotlin
    @Test fun bittoPosesAre24x24() {
        assertEquals(10, Bitto.all.size)
        (Bitto.all + Bitto.idleBob + Bitto.idleBlink).forEach {
            assertEquals(24f, it.viewportWidth, 0f)
            assertEquals(24f, it.viewportHeight, 0f)
            assertTrue(it.root.size >= 1)
        }
    }

    @Test fun bittoPosesAreAllDifferent() {
        fun sig(v: ImageVector) = v.root.filterIsInstance<VectorPath>().map { it.pathData }
        val sigs = (Bitto.all + Bitto.idleBob + Bitto.idleBlink).map(::sig)
        assertEquals(sigs.size, sigs.toSet().size)
    }

    @Test fun everyPoseHasItsOwnArt() {
        assertEquals(Bitto.all.size, BittoPose.entries.map { it.art }.toSet().size)
    }
```

Imports: `androidx.compose.ui.graphics.vector.ImageVector`, `androidx.compose.ui.graphics.vector.VectorPath`.

Create `app/src/test/java/app/pokihelp/core/designsystem/components/SkeletonFramesTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SkeletonFramesTest {
    @Test fun bandStepsAQuarterPerFrameAndWraps() {
        assertEquals(0f, skeletonBandStart(0), 0f)
        assertEquals(0.25f, skeletonBandStart(1), 0f)
        assertEquals(0.75f, skeletonBandStart(3), 0f)
        assertEquals(0f, skeletonBandStart(4), 0f)
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.*"`
Expected: FAIL (`skeletonBandStart` unresolved; 6 poses, not 10).

- [ ] **Step 3: Four poses (`core/designsystem/art/Bitto.kt`)**

After `val celebrating …` add:

```kotlin
    /** Eyes glance right; right arm up holding a magnifier (ink ring, cyan lens, gold handle). */
    val searching: ImageVector by lazy {
        make("searching") {
            clearEyes(); rect(11, 12, 12, 14, 'e'); rect(15, 12, 16, 14, 'e')
            rect(21, 12, 22, 12, '.'); pxs('s', 21 to 11, 22 to 10)
            rect(20, 4, 22, 4, 'o'); rect(20, 8, 22, 8, 'o'); rect(19, 5, 19, 7, 'o'); rect(23, 5, 23, 7, 'o')
            rect(20, 5, 22, 7, 'c'); px(20, 5, 'e'); px(22, 9, 'g')
        }
    }

    /** Flat eyes, a small frown, arms lowered, an empty magnifier by the feet. */
    val noResults: ImageVector by lazy {
        make("no_results") {
            clearEyes(); rect(9, 13, 10, 13, 'e'); rect(14, 13, 15, 13, 'e'); pxs('e', 11 to 17, 12 to 16, 13 to 17)
            clearArms(); pxs('s', 2 to 13, 1 to 14, 21 to 13, 22 to 14)
            rect(0, 19, 2, 19, 'o'); rect(0, 21, 2, 21, 'o'); pxs('o', 0 to 20, 2 to 20); px(1, 20, 'c'); px(3, 22, 'g')
        }
    }

    /** Antenna spark off, dim eyes, flat mouth, a cream cloud crossed by a red slash. */
    val offline: ImageVector by lazy {
        make("offline") {
            rect(11, 1, 12, 1, '.'); rect(11, 2, 12, 2, 'o')
            clearEyes(); rect(9, 13, 10, 14, 'e'); rect(14, 13, 15, 14, 'e'); rect(11, 16, 13, 16, 'e')
            rect(18, 1, 22, 2, 'e'); rect(19, 0, 21, 0, 'e'); pxs('r', 17 to 3, 18 to 2, 19 to 1, 20 to 0)
        }
    }

    /** Happy face, right arm out offering a red-and-cream ball. */
    val noTeams: ImageVector by lazy {
        make("no_teams") {
            happyFace()
            rect(21, 12, 22, 12, '.'); px(21, 13, 's')
            rect(20, 14, 23, 17, 'o'); rect(21, 15, 22, 15, 'r'); rect(21, 16, 22, 16, 'e')
        }
    }
```

Replace `val all …` with:

```kotlin
    val all: List<ImageVector> by lazy {
        listOf(idle, happy, thinking, sleeping, error, celebrating, searching, noResults, offline, noTeams)
    }
```

Replace the enum and `art` mapping with:

```kotlin
/** Mascot poses, each mapped to its [Bitto] vector. */
enum class BittoPose { Idle, Happy, Thinking, Sleeping, Error, Celebrating, Searching, NoResults, Offline, NoTeams }

val BittoPose.art: ImageVector
    get() = when (this) {
        BittoPose.Idle -> Bitto.idle
        BittoPose.Happy -> Bitto.happy
        BittoPose.Thinking -> Bitto.thinking
        BittoPose.Sleeping -> Bitto.sleeping
        BittoPose.Error -> Bitto.error
        BittoPose.Celebrating -> Bitto.celebrating
        BittoPose.Searching -> Bitto.searching
        BittoPose.NoResults -> Bitto.noResults
        BittoPose.Offline -> Bitto.offline
        BittoPose.NoTeams -> Bitto.noTeams
    }
```

- [ ] **Step 4: Compact `EmptyState` (`core/designsystem/components/EmptyState.kt`)**

- In `BittoArt`: `PixelImage(art, artPx = 24, targetDp = 72.dp, contentDescription = null)` becomes `PixelImage(art, artPx = 24, targetDp = Dense.emptyArt, contentDescription = null)`.
- In `EmptyStateLayout`: `Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp))` becomes `Column(modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm))`.
- In `EmptyStateSamples`: `EmptyState(R.drawable.ic_wifi_off, "You're offline", "Reconnect to load data.")` becomes `EmptyState(BittoPose.Offline, "You're offline", "Reconnect to load data.")`.
- The `EmptyState(icon: Int, …)` overload stays until Task 8 (screens still call it).

Imports: add `app.pokihelp.core.designsystem.Dense`, `app.pokihelp.core.designsystem.Spacing`; remove `app.pokihelp.R`.

- [ ] **Step 5: Stepped skeleton**

In `core/designsystem/PokiMotion.kt`, after `const val bobLoopMs = 1200` add `const val skeletonFrameMs = 150`.

Replace `SkeletonBlock` in `core/designsystem/components/SkeletonBlock.kt` with:

```kotlin
/** Left edge, as a fraction of the width, of the lighter band in skeleton frame [frame]: one quarter per frame, wrapping after 4. */
internal fun skeletonBandStart(frame: Int): Float = (frame % 4) / 4f

/** Size it with [modifier]. A surfaceContainerHighest block; a band a quarter wide steps across in 4 frames. Static under reduced motion. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = PixelShapes.c4) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    var frame by remember { mutableIntStateOf(0) }
    if (!reduced) LaunchedEffect(Unit) { while (true) { delay(PokiMotion.skeletonFrameMs.toLong()); frame = (frame + 1) % 4 } }
    Box(
        modifier.clip(shape).background(c.surfaceContainerHighest).drawBehind {
            if (!reduced) drawRect(
                c.surfaceContainerHigh, Offset(round(skeletonBandStart(frame) * size.width), 0f), Size(round(size.width / 4f), size.height),
            )
        },
    )
}
```

Imports: add `androidx.compose.foundation.layout.Box` (already), `androidx.compose.runtime.LaunchedEffect`, `androidx.compose.runtime.getValue`, `androidx.compose.runtime.mutableIntStateOf`, `androidx.compose.runtime.remember`, `androidx.compose.runtime.setValue`, `androidx.compose.ui.draw.clip`, `androidx.compose.ui.draw.drawBehind`, `androidx.compose.ui.geometry.Offset`, `androidx.compose.ui.geometry.Size`, `kotlin.math.round`, `kotlinx.coroutines.delay`; remove the `animateFloat`, `infiniteRepeatable`, `rememberInfiniteTransition`, `RepeatMode`, `tween` and `alpha` imports.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.*"`
Expected: PASS.

- [ ] **Step 7: Full build and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/core/designsystem app/src/test/java/app/pokihelp/core/designsystem
git commit -m "Add four Bitto poses, compact empty states and a four-frame skeleton" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Pixel switch, slider and progress bar

**Files:**
- Create: `core/designsystem/components/PixelSwitch.kt`, `core/designsystem/components/PixelSlider.kt`, `core/designsystem/components/PixelProgressBar.kt`
- Modify: `core/designsystem/components/SpSlider.kt`, `core/designsystem/PokiMotion.kt`
- Test (create): `core/designsystem/components/PixelControlsTest.kt`

**Global Constraints (restated):** square shapes only; 48dp touch targets; reduced-motion path for each animation; AA contrast for knob/track; semantics equal to the replaced M3 controls.

**Interfaces:**
- Consumes: `drawBlockBar` (`components/BlockBar.kt`), `spFraction` / `spFromFraction` (`components/SpSlider.kt`), `PixelText`, `rememberReducedMotion`, `PokiMotion`.
- Produces (used by Tasks 5, 6):
  - `@Composable fun PixelSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true)`
  - `@Composable internal fun PixelSlider(value: Int, onValueChange: (Int) -> Unit, max: Int, label: String, stateText: String, modifier: Modifier = Modifier)`
  - `@Composable fun PixelProgressBar(progress: Float?, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest)`
  - Pure: `internal fun switchKnobX(checked: Boolean, trackPx: Float, knobPx: Float, insetPx: Float): Float`, `internal fun sliderValueAt(x: Float, widthPx: Float, thumbPx: Float, max: Int, rtl: Boolean): Int`, `internal fun sliderThumbX(value: Int, max: Int, widthPx: Float, thumbPx: Float, rtl: Boolean): Float`, `internal fun progressChunkStart(frame: Int, blocks: Int, chunk: Int = 3): Int`
  - Unchanged: `SpSlider(label, value, onValueChange, modifier, max = 32)`.

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/core/designsystem/components/PixelControlsTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class PixelControlsTest {
    @Test fun switchKnobSitsAtEitherEnd() {
        assertEquals(4f, switchKnobX(false, 40f, 16f, 4f), 0f)
        assertEquals(20f, switchKnobX(true, 40f, 16f, 4f), 0f)
    }

    @Test fun sliderValueFollowsTheTouchAndClamps() {
        assertEquals(0, sliderValueAt(0f, 116f, 16f, 32, rtl = false))
        assertEquals(16, sliderValueAt(58f, 116f, 16f, 32, rtl = false))
        assertEquals(32, sliderValueAt(200f, 116f, 16f, 32, rtl = false))
        assertEquals(32, sliderValueAt(-50f, 116f, 16f, 32, rtl = true))
    }

    @Test fun thumbAndTouchAgreeOnEveryValue() {
        for (rtl in listOf(false, true)) for (v in 0..32) {
            val centre = sliderThumbX(v, 32, 116f, 16f, rtl) + 8f
            assertEquals("rtl=$rtl v=$v", v, sliderValueAt(centre, 116f, 16f, 32, rtl))
        }
    }

    @Test fun rtlMirrorsTheThumb() {
        assertEquals(100f, sliderThumbX(0, 32, 116f, 16f, rtl = true), 0f)
        assertEquals(0f, sliderThumbX(32, 32, 116f, 16f, rtl = true), 0f)
    }

    @Test fun indeterminateChunkWalksAndWraps() {
        assertEquals(0, progressChunkStart(0, 10))
        assertEquals(7, progressChunkStart(7, 10))
        assertEquals(0, progressChunkStart(8, 10))
        assertEquals(0, progressChunkStart(5, 2))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.PixelControlsTest"`
Expected: compilation FAIL (unresolved `switchKnobX` etc.).

- [ ] **Step 3: Create `core/designsystem/components/PixelSwitch.kt`**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round

/** Knob's left edge in px: [insetPx] from the start when off, [insetPx] from the end when on. */
internal fun switchKnobX(checked: Boolean, trackPx: Float, knobPx: Float, insetPx: Float): Float =
    if (checked) trackPx - insetPx - knobPx else insetPx

/**
 * Square pixel switch (spec §4): ON / OFF word, then a 40x24dp track with a 2dp outline and a blocky 16dp knob that moves
 * in 2 steps (instantly under reduced motion). [onCheckedChange] null = display only: the row owns the toggle, as with
 * M3's `Switch(onCheckedChange = null)`, and the word is hidden from TalkBack so the state is not read twice.
 */
@Composable
fun PixelSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val t by animateFloatAsState(
        if (checked) 1f else 0f,
        if (reduced) snap() else tween(PokiMotion.releaseMs, easing = PokiMotion.stepEasing(2)), label = "switchKnob",
    )
    val toggle = if (onCheckedChange != null) {
        Modifier.minimumInteractiveComponentSize().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
    } else Modifier
    Row(
        modifier.then(toggle).alpha(if (enabled) 1f else 0.45f),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // Both words are laid out and one is shown, so the track never shifts.
        Box(Modifier.clearAndSetSemantics {}) {
            PixelText("Off", Modifier.alpha(if (checked) 0f else 1f), color = c.onSurfaceVariant)
            PixelText("On", Modifier.alpha(if (checked) 1f else 0f))
        }
        Canvas(Modifier.size(40.dp, 24.dp)) {
            val b = round(2.dp.toPx()).coerceAtLeast(1f)
            val inset = b + round(2.dp.toPx())
            val knob = size.height - 2 * inset
            drawRect(c.outline)
            drawRect(if (checked) c.primaryContainer else c.surfaceContainerHighest, Offset(b, b), Size(size.width - 2 * b, size.height - 2 * b))
            val off = switchKnobX(false, size.width, knob, inset)
            val on = switchKnobX(true, size.width, knob, inset)
            drawRect(
                if (checked) c.onPrimaryContainer else c.onSurfaceVariant,
                Offset(round(off + (on - off) * t), inset), Size(knob, knob),
            )
        }
    }
}
```

- [ ] **Step 4: Create `core/designsystem/components/PixelSlider.kt`**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.round
import kotlin.math.roundToInt

private val THUMB_W = 16.dp
private val THUMB_H = 28.dp
private val TRACK_H = 16.dp

/** Whole value 0..[max] under a touch at [x] on a [widthPx] control whose thumb is [thumbPx] wide; mirrored in RTL. */
internal fun sliderValueAt(x: Float, widthPx: Float, thumbPx: Float, max: Int, rtl: Boolean): Int {
    val f = ((x - thumbPx / 2f) / (widthPx - thumbPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
    return spFromFraction(if (rtl) 1f - f else f, max)
}

/** The thumb's left edge in px for [value]. */
internal fun sliderThumbX(value: Int, max: Int, widthPx: Float, thumbPx: Float, rtl: Boolean): Float {
    val f = spFraction(value, max)
    return (widthPx - thumbPx) * (if (rtl) 1f - f else f)
}

/**
 * Pixel slider for whole values 0..[max] (spec §4): a 16dp block track with quarter notches and a square 16x28dp thumb
 * that lands on whole steps. Tap or drag. Same semantics as the M3 slider it replaces: [label], [stateText], a stepped
 * range and setProgress (TalkBack swipe-to-adjust). 48dp tall.
 */
@Composable
internal fun PixelSlider(value: Int, onValueChange: (Int) -> Unit, max: Int, label: String, stateText: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val current by rememberUpdatedState(value)
    val onChange by rememberUpdatedState(onValueChange)
    fun emit(v: Int) { if (v != current) onChange(v) }
    Canvas(
        modifier.fillMaxWidth().height(48.dp)
            .semantics {
                contentDescription = label
                stateDescription = stateText
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..max.toFloat(), steps = (max - 1).coerceAtLeast(0))
                setProgress { target -> emit(target.roundToInt().coerceIn(0, max)); true }
            }
            .pointerInput(max, rtl) { detectTapGestures { emit(sliderValueAt(it.x, size.width.toFloat(), THUMB_W.toPx(), max, rtl)) } }
            .pointerInput(max, rtl) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    emit(sliderValueAt(change.position.x, size.width.toFloat(), THUMB_W.toPx(), max, rtl))
                }
            },
    ) {
        val thumbW = round(THUMB_W.toPx())
        val thumbH = round(THUMB_H.toPx())
        val trackH = round(TRACK_H.toPx())
        val trackTop = round((size.height - trackH) / 2f)
        val b = round(2.dp.toPx()).coerceAtLeast(1f)
        val f = spFraction(value, max)
        inset(0f, trackTop, 0f, size.height - trackTop - trackH) {
            if (rtl) scale(-1f, 1f) { drawBlockBar(f, f, c.primaryContainer, c.primaryContainer, c.surfaceContainerHighest, c.outline) }
            else drawBlockBar(f, f, c.primaryContainer, c.primaryContainer, c.surfaceContainerHighest, c.outline)
        }
        for (q in 1..3) { // quarter notches under the track
            val x = round(thumbW / 2f + (size.width - thumbW) * q / 4f - b / 2f)
            drawRect(c.outline, Offset(x, trackTop + trackH), Size(b, round(4.dp.toPx())))
        }
        val x = round(sliderThumbX(value, max, size.width, thumbW, rtl))
        val y = round((size.height - thumbH) / 2f)
        drawRect(c.outline, Offset(x, y), Size(thumbW, thumbH))
        drawRect(c.surfaceContainerLowest, Offset(x + b, y + b), Size(thumbW - 2 * b, thumbH - 2 * b))
    }
}
```

- [ ] **Step 5: `SpSlider` uses it (`core/designsystem/components/SpSlider.kt`)**

Replace everything from `// The thumb/track overload only takes a SliderState` through the closing `)` of the `Slider(...)` call with:

```kotlin
        PixelSlider(value, onValueChange, max, label, "$value of $max SP", Modifier.weight(1f))
```

Remove `@OptIn(ExperimentalMaterial3Api::class)` from `SpSlider` and the now-unused imports (`Canvas`, `height`, `heightIn`, `size`, `ExperimentalMaterial3Api`, `Slider`, `SliderState`, `SideEffect`, `getValue`, `remember`, `rememberUpdatedState`, `contentDescription`, `semantics`, `stateDescription`, `slabRampFor`).

- [ ] **Step 6: Create `core/designsystem/components/PixelProgressBar.kt`**

In `core/designsystem/PokiMotion.kt`, after `const val barBlockMs = 30` add `const val progressFrameMs = 120`.

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.round

/** First block of the indeterminate [chunk] at [frame] on a bar of [blocks] blocks: one block per frame, wrapping. */
internal fun progressChunkStart(frame: Int, blocks: Int, chunk: Int = 3): Int = if (blocks <= chunk) 0 else frame % (blocks - chunk + 1)

/**
 * Block progress bar, 12dp tall (spec §4): 2dp outline, fills whole 6dp blocks. [progress] null = indeterminate: a 3-block
 * chunk steps across every PokiMotion.progressFrameMs; under reduced motion it sits still in the middle.
 */
@Composable
fun PixelProgressBar(
    progress: Float?, modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary, trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val outline = MaterialTheme.colorScheme.outline
    val reduced = rememberReducedMotion()
    var frame by remember { mutableIntStateOf(0) }
    if (progress == null && !reduced) LaunchedEffect(Unit) { while (true) { delay(PokiMotion.progressFrameMs.toLong()); frame++ } }
    Canvas(
        modifier.fillMaxWidth().height(12.dp).semantics {
            progressBarRangeInfo = if (progress == null) ProgressBarRangeInfo.Indeterminate else ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
        },
    ) {
        val p = progress ?: 0f
        drawBlockBar(p, p, color, color, trackColor, outline)
        if (progress == null) {
            val b = round(2.dp.toPx()).coerceAtLeast(1f)
            val block = round(6.dp.toPx())
            val gap = round(2.dp.toPx())
            val blocks = ((size.width - 2 * b + gap) / (block + gap)).toInt()
            val start = if (reduced) ((blocks - 3) / 2).coerceAtLeast(0) else progressChunkStart(frame, blocks)
            for (i in start until minOf(start + 3, blocks)) drawRect(color, Offset(b + i * (block + gap), b), Size(block, size.height - 2 * b))
        }
    }
}
```

- [ ] **Step 7: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.*"`
Expected: PASS (`PixelControlsTest` 5 tests; `SpSliderTest` unchanged).

- [ ] **Step 8: Full build and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/core/designsystem app/src/test/java/app/pokihelp/core/designsystem
git commit -m "Add pixel switch, slider and progress bar; SP sliders use the pixel slider" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Night glow-up and the component density pass

**Files:**
- Modify: `core/designsystem/Color.kt`, `app/src/main/res/values-night/themes.xml`, `core/designsystem/PixelModifiers.kt`, `core/designsystem/components/PixelSurface.kt`, `SectionHeader.kt`, `SectionCard.kt`, `PixelTopAppBar.kt`, `PixelButton.kt`, `PixelFilterChip.kt`, `PixelSearchBar.kt`, `TeamCard.kt`, `PokemonListRow.kt`
- Test (modify): `core/designsystem/ColorSchemeTest.kt`
- Test (create): `core/designsystem/NightGlowTest.kt`

**Global Constraints (restated):** AA contrast (text ≥ 4.5:1, the glow ≥ 3:1); no blur; stepped corners only; 48dp targets unchanged (only visible tiles shrink); no truncation.

**Interfaces:**
- Consumes (Task 1): `Dense`, `VoxelIcon`.
- Produces (used by Tasks 5-7):
  - `PokiExtendedColors.cardEdge: Color`, `.selectedGlow: Color` (unspecified in light)
  - `Modifier.pixelSurface(…, edgeColor: Color = Color.Unspecified, glowColor: Color = Color.Unspecified)` (full overload); `edgeColor` on the composable convenience overload
  - `PixelSurface(…, edge: Boolean = false, glow: Boolean = false, …)`
  - `SectionHeader(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null)`
  - `SectionCard(title: String?, modifier: Modifier = Modifier, icon: ImageVector? = null, trailing: …, content: …)`
  - `PixelTopAppBar(title: String?, modifier: Modifier = Modifier, titleIcon: ImageVector? = null, navigationIcon: …, actions: …)`

- [ ] **Step 1: Write the failing tests**

In `ColorSchemeTest.darkSchemeMatchesHandoff`, change `assertEquals(Color(0xFF121430), PokiDarkColors.surface)` to `assertEquals(Color(0xFF0C0D26), PokiDarkColors.surface)`.

Create `app/src/test/java/app/pokihelp/core/designsystem/NightGlowTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightGlowTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun darkPageIsDeeperInk() {
        assertEquals(Color(0xFF0C0D26), PokiDarkColors.background)
        assertEquals(PokiDarkColors.background, PokiDarkColors.surface)
        assertEquals(Color(0xFF07081C), PokiDarkColors.surfaceContainerLowest)
    }

    @Test fun secondaryTextIsBrighter() = assertEquals(Color(0xFFCACDEB), PokiDarkColors.onSurfaceVariant)

    @Test fun darkTextPassesAaOnEverySurface() {
        val c = PokiDarkColors
        val surfaces = listOf(
            c.background, c.surfaceContainerLowest, c.surfaceContainerLow, c.surfaceContainer,
            c.surfaceContainerHigh, c.surfaceContainerHighest, PokiDarkExtended.slabFill,
        )
        for (fg in listOf(c.onSurface, c.onSurfaceVariant, c.primary)) for (bg in surfaces) {
            assertTrue("$fg on $bg is ${contrast(fg, bg)}", contrast(fg, bg) >= 4.5f)
        }
    }

    @Test fun edgeAndGlowAreNightOnly() {
        assertTrue(PokiDarkExtended.cardEdge.isSpecified)
        assertTrue(PokiDarkExtended.selectedGlow.isSpecified)
        assertFalse(PokiLightExtended.cardEdge.isSpecified)
        assertFalse(PokiLightExtended.selectedGlow.isSpecified)
        assertTrue(contrast(PokiDarkExtended.selectedGlow, PokiDarkColors.background) >= 3f)
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.*"`
Expected: compilation FAIL ("Unresolved reference: cardEdge").

- [ ] **Step 3: Night colours (`core/designsystem/Color.kt`)**

In `PokiDarkColors`: `background`, `surface`, `surfaceTint` and `inverseOnSurface` become `Color(0xFF0C0D26)`; `surfaceContainerLowest` becomes `Color(0xFF07081C)`; `onSurfaceVariant` becomes `Color(0xFFCACDEB)`.

In `data class PokiExtendedColors`, after `val navLabel: Color, val navLabelActive: Color, val navPedestal: Color, val navBorder: Color,` add a line:

```kotlin
    /** 1dp line inside a card's top border (night only); [selectedGlow]: 1dp hard ring outside a selected item (night only). */
    val cardEdge: Color, val selectedGlow: Color,
```

`PokiLightExtended`: after `navBorder = Color(0xFF04051A),` add `cardEdge = Color.Unspecified, selectedGlow = Color.Unspecified,`.
`PokiDarkExtended`: after `navBorder = Color(0xFF04051A),` add `cardEdge = Color(0xFF5C64C0), selectedGlow = Color(0xFFFFE38A),`.

In `app/src/main/res/values-night/themes.xml`, `<item name="android:windowBackground">#131318</item>` becomes `<item name="android:windowBackground">#0C0D26</item>`.

- [ ] **Step 4: Edge and glow drawing (`core/designsystem/PixelModifiers.kt`)**

After `drawTopHighlight` add:

```kotlin
/** 1dp line just inside the 2dp border along the top (follows the stepped corners). */
private fun DrawScope.drawTopEdge(shape: PixelCornerShape, color: Color) {
    val b = 2.dp.snapPx(density)
    clipPath(shape.path(size, density, b)) {
        drawRect(color, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Size(size.width, b + 1.dp.snapPx(density)))
    }
}
```

In the full `fun Modifier.pixelSurface(...)`, after the `ramp: SlabRamp? = null,` parameter add:

```kotlin
    edgeColor: Color = Color.Unspecified,
    glowColor: Color = Color.Unspecified,
```

and in its `drawBehind`, replace `            drawBorder(shape, 2.dp, borderColor)` with:

```kotlin
            if (enabled && edgeColor.isSpecified && pressProgress < 0.5f) drawTopEdge(shape, edgeColor)
            drawBorder(shape, 2.dp, borderColor)
            // Hard 1dp ring outside the border, stepped like the shape: no blur.
            if (enabled && glowColor.isSpecified) drawPath(ring(shape, -(1.dp.snapPx(density)), 0f), glowColor)
```

Update the KDoc of the full overload with one line: `[edgeColor] draws a 1dp line inside the top border; [glowColor] a hard 1dp ring outside it (spec §8).`

In the `@Composable` convenience overload, add the parameter `edgeColor: Color = Color.Unspecified,` after `depth: SlabDepth = SlabDepth.None,` and pass `edgeColor = edgeColor,` in its call to the full overload.

Import `androidx.compose.ui.graphics.isSpecified`.

- [ ] **Step 5: `PixelSurface` and `PixelCard` (`core/designsystem/components/PixelSurface.kt`)**

Add parameters to `PixelSurface` after `toggleState`: `edge: Boolean = false, glow: Boolean = false,`. In `surfaceMod`'s `Modifier.pixelSurface(...)` call add `edgeColor = if (edge) ext.cardEdge else Color.Unspecified, glowColor = if (glow) ext.selectedGlow else Color.Unspecified,`. KDoc line: `[edge]: night-mode top-edge line (cards). [glow]: night-mode selected ring.`

In `PixelCard`:
- `shadow = 4.dp, onClick = onClick,` becomes `shadow = 4.dp, onClick = onClick, edge = true, glow = selected,`.
- `Column(Modifier.fillMaxWidth().padding(narrowPad(16.dp, 12.dp)), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)` becomes `Column(Modifier.fillMaxWidth().padding(narrowPad(Dense.cardPad, Dense.cardPadNarrow)), verticalArrangement = Arrangement.spacedBy(Dense.cardGap), content = content)`.
- KDoc: `/** c6 card on a High slab (4dp), compact padding (spec §6). Selected item cards get a 2dp primary border and, at night, the glow. */`

- [ ] **Step 6: Headers with icons**

Replace the body of `core/designsystem/components/SectionHeader.kt` (keep the previews) with:

```kotlin
/**
 * Screen section header: optional voxel identity icon, then Silkscreen 16 (the chrome style, clamped at 1.15x); one TalkBack
 * heading; Dense.headerGap below. Wraps at words, never truncates.
 */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) =
    Row(
        modifier.semantics(mergeDescendants = true) { heading() }.padding(bottom = Dense.headerGap),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (icon != null) VoxelIcon(icon, null)
        PixelText(text, Modifier.weight(1f, fill = false), maxLines = Int.MAX_VALUE)
    }
```

Change the two previews to pass an icon: `SectionHeader("Recent & favourites", icon = VoxelIcons.dex)` and `SectionHeader("My teams", icon = VoxelIcons.teams)`. Imports: `Arrangement`, `Row`, `Alignment`, `ImageVector`, `Dense`, `VoxelIcons`.

In `core/designsystem/components/SectionCard.kt`, add `icon: ImageVector? = null,` after `modifier`, and replace `if (title != null) PixelText(title, Modifier.weight(1f, fill = false).semantics { heading() })` with:

```kotlin
                if (title != null) Row(
                    Modifier.weight(1f, fill = false).semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    if (icon != null) VoxelIcon(icon, null)
                    PixelText(title)
                }
```

Existing callers pass `modifier` positionally as the second argument and `trailing`/`content` by name or trailing lambda, so they still compile.

- [ ] **Step 7: Top bar (`core/designsystem/components/PixelTopAppBar.kt`)**

Change the signature to `fun PixelTopAppBar(title: String?, modifier: Modifier = Modifier, titleIcon: ImageVector? = null, navigationIcon: (@Composable () -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {})` and replace the `title = { … }` lambda with:

```kotlin
        title = {
            if (title != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (titleIcon != null) VoxelIcon(titleIcon, null)
                val measurer = rememberTextMeasurer()
                val upper = title.uppercase()
                val styles = listOf(MaterialTheme.pokiType.pixel24Bold, MaterialTheme.pokiType.pixel16.copy(fontWeight = FontWeight.Bold))
                val widths = remember(upper, styles, measurer) { styles.map { measurer.measure(upper, it).size.width } }
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                    Text(
                        upper, Modifier.semantics { heading(); contentDescription = title },
                        style = styles[pickTitleStyleIndex(constraints.maxWidth, widths)], maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
```

Add `expandedHeight = Dense.topBar,` to the `TopAppBar(...)` call (after `actions = actions,`). KDoc: `/** M3 TopAppBar restyled: 56dp, background, no elevation, optional voxel title icon, Silkscreen Bold title (24sp, stepping down to 16sp; upper-case on screen). */`. Imports: `Row`, `Alignment`, `ImageVector`, `remember`, `Dense`, `Spacing`.

- [ ] **Step 8: Buttons, chips, search, cards, rows**

`PixelButton.kt`:
- `PixelButton`: `.padding(horizontal = narrowPad(16.dp, 12.dp), vertical = 14.dp)` becomes `.padding(horizontal = narrowPad(16.dp, 12.dp), vertical = Spacing.sm)`.
- `PixelIconButton`: `tileHeight = 44.dp, tileWidth = 44.dp,` becomes `tileHeight = Dense.iconTile, tileWidth = Dense.iconTile, glow = selected,`; `PixelIcon(icon, null, size = 32.dp)` becomes `PixelIcon(icon, null, size = Dense.glyphButton)`; KDoc `/** 40dp c4 tile inside a 48dp target, 24dp glyph, 2dp slab depth (Low). Selected = gold (and the night glow). */`.

`PixelFilterChip.kt`: `role = Role.Checkbox, tileHeight = 40.dp,` becomes `role = Role.Checkbox, tileHeight = Dense.chipTile, glow = selected,`; KDoc `/** 32dp c2 chip inside a 48dp target, 2dp slab depth (Low); selected = gold with a check icon and the night glow. */`.

`PixelSearchBar.kt`: `modifier.fillMaxWidth().height(56.dp)` becomes `modifier.fillMaxWidth().heightIn(min = Dense.searchHeight)`; `PixelIcon(PixelIcons.search, null, size = 32.dp, tint = c.onSurface)` becomes `PixelIcon(PixelIcons.search, null, size = Dense.glyphButton, tint = c.onSurface)`; KDoc starts `/** 48dp (grows with large text) field …`. Import `heightIn`.

`TeamCard.kt`: in the `pixelSurface(...)` call add `edgeColor = MaterialTheme.pokiColors.cardEdge,`; `.padding(14.dp),` becomes `.padding(Dense.cardPad),`; `verticalArrangement = Arrangement.spacedBy(10.dp),` becomes `verticalArrangement = Arrangement.spacedBy(Dense.cardGap),`.

`PokemonListRow.kt`:
- KDoc `/** 56dp row: …` (was 72dp).
- `val spritePx = with(density) { (56 + 12).dp.toPx() }.toInt()` becomes `val spritePx = with(density) { (Dense.listSprite + 12.dp).toPx() }.toInt()` and its comment `// sprite 48 + gap 12 …`.
- `Modifier.fillMaxWidth().heightIn(min = 72.dp)` becomes `Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin)`; `.padding(vertical = 8.dp)` becomes `.padding(vertical = Spacing.xs)`.
- `SpriteSlot(spriteId, types.firstOrNull() ?: "normal", 56.dp, spriteModifier, contentDescription = null)` becomes `SpriteSlot(spriteId, types.firstOrNull() ?: "normal", Dense.listSprite, spriteModifier, contentDescription = null)`.

- [ ] **Step 9: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.*"`
Expected: PASS.

- [ ] **Step 10: Full build and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/core/designsystem app/src/main/res/values-night/themes.xml app/src/test/java/app/pokihelp/core/designsystem
git commit -m "Deepen night mode, add card edge and selected glow, tighten design-system density" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Home sweep: one-row voxel quick tools, pixel progress, poses, density

**Files:**
- Modify: `feature/home/HomeCards.kt`, `feature/home/HomeScreen.kt`
- Test (delete): `feature/home/QuickToolColumnsTest.kt`
- Test (create): `feature/home/QuickToolFitTest.kt`

**Global Constraints (restated):** behaviour unchanged (same callbacks, same states); 48dp targets; no mid-word break, truncation or ellipsis on labels; measurement in `remember` with complete keys and the render style; no `IntrinsicSize`; reduced motion respected (via the components).

**Interfaces:**
- Consumes: `VoxelIcon`, `VoxelIcons.*`, `PokiNavAccents`, `PokiToolAccents`, `Dense`, `PixelProgressBar`, `BittoPose.*`, `PixelIcons.cross/check/search`, `SectionHeader(…, icon)`.
- Produces: `class QuickTool(val label: String, val spoken: String, val icon: ImageVector, val accent: Color, val onClick: () -> Unit)`; `internal fun quickToolFit(widestLabelPx: List<Int>, labelRoomPx: Int): Pair<Int, Boolean>`. Removes `quickToolColumns`.

- [ ] **Step 1: Write the failing test**

`git rm app/src/test/java/app/pokihelp/feature/home/QuickToolColumnsTest.kt`, then create `app/src/test/java/app/pokihelp/feature/home/QuickToolFitTest.kt`:

```kotlin
package app.pokihelp.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickToolFitTest {
    @Test fun pixelStyleWhenItFits() = assertEquals(0 to false, quickToolFit(listOf(50, 40), 60))
    @Test fun exactFitCounts() = assertEquals(0 to false, quickToolFit(listOf(60, 50), 60))
    @Test fun interWhenSilkscreenIsTooWide() = assertEquals(1 to false, quickToolFit(listOf(70, 55), 60))
    @Test fun scrollOnlyWhenNothingFits() = assertEquals(1 to true, quickToolFit(listOf(90, 75), 60))
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.home.QuickToolFitTest"`
Expected: compilation FAIL ("Unresolved reference: quickToolFit").

- [ ] **Step 3: Quick tools (`feature/home/HomeCards.kt`)**

Replace everything from `class QuickTool(` through the end of `private fun QuickToolTile(...) { … }` with:

```kotlin
class QuickTool(val label: String, val spoken: String, val icon: ImageVector, val accent: Color, val onClick: () -> Unit)

private val TOOL_GAP = 6.dp
/** Tile chrome on each side of the label: 2dp border + 4dp padding. */
private val TOOL_SIDE = 6.dp

/** Label style (0 = Silkscreen, 1 = Inter 14 bold) whose widest label fits [labelRoomPx], and whether the row must scroll because none fits. */
internal fun quickToolFit(widestLabelPx: List<Int>, labelRoomPx: Int): Pair<Int, Boolean> {
    val i = firstFitting(widestLabelPx, labelRoomPx)
    return if (i >= 0) i to false else widestLabelPx.lastIndex to true
}

/** One row of equal tiles at every width (spec §7): voxel icon over a one-word label; never wraps, truncates or breaks a word. */
@Composable
fun QuickTools(tools: List<QuickTool>, modifier: Modifier = Modifier) {
    val t = MaterialTheme.pokiType
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Biggest first; each label is measured exactly as it renders (Silkscreen upper-case, Inter as written).
    val styles = remember(t) { listOf(t.pixel16, t.body.copy(fontWeight = FontWeight.Bold)) }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val roomPx = with(density) {
            (constraints.maxWidth - TOOL_GAP.roundToPx() * (tools.size - 1)) / tools.size - (TOOL_SIDE * 2).roundToPx()
        }
        val labels = tools.map { it.label }
        val (styleIndex, scroll) = remember(labels, styles, roomPx, density, measurer) {
            val widest = styles.mapIndexed { i, st ->
                labels.maxOf { measurer.measure(if (i == 0) it.uppercase() else it, st, softWrap = false, maxLines = 1).size.width }
            }
            quickToolFit(widest, roomPx)
        }
        Row(
            if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TOOL_GAP),
        ) {
            tools.forEach { tool -> QuickToolTile(tool, styles[styleIndex], upper = styleIndex == 0, if (scroll) Modifier else Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun QuickToolTile(tool: QuickTool, style: TextStyle, upper: Boolean, modifier: Modifier) {
    PixelSurface(
        modifier.semantics { contentDescription = tool.spoken }, shape = PixelShapes.c4,
        color = MaterialTheme.pokiColors.slabFill, contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = tool.onClick,
    ) {
        // Decorative accent band inside the top border, clear of the stepped corners; the label never sits on it.
        Box(Modifier.align(Alignment.TopCenter).padding(start = 6.dp, end = 6.dp, top = 2.dp).fillMaxWidth().height(3.dp).background(tool.accent))
        Column(
            Modifier.align(Alignment.Center).padding(start = TOOL_SIDE - 2.dp, end = TOOL_SIDE - 2.dp, top = 6.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            VoxelIcon(tool.icon, null)
            Text(if (upper) tool.label.uppercase() else tool.label, Modifier.clearAndSetSemantics {}, style = style, maxLines = 1, softWrap = false)
        }
    }
}
```

Delete `fun quickToolColumns(...)` (it was in the replaced block).

- [ ] **Step 4: The rest of `HomeCards.kt`**

- `UpdateCard`: `Icon(painterResource(R.drawable.ic_system_update), null, Modifier.size(24.dp))` becomes `VoxelIcon(VoxelIcons.app, null)`; `IconButton(onDismiss, shape = PixelShapes.c4) { Icon(painterResource(R.drawable.ic_close), "Dismiss") }` becomes `IconButton(onDismiss, shape = PixelShapes.c4) { PixelIcon(PixelIcons.cross, "Dismiss", size = Dense.glyphButton) }`.
- `UpdateCard` progress: `LinearProgressIndicator({ update.progress }, Modifier.fillMaxWidth(), strokeCap = StrokeCap.Butt)` becomes `PixelProgressBar(update.progress, color = MaterialTheme.colorScheme.onPrimaryContainer, trackColor = MaterialTheme.colorScheme.surfaceContainerLowest)`; `LinearProgressIndicator(Modifier.fillMaxWidth(), strokeCap = StrokeCap.Butt)` becomes `PixelProgressBar(null, color = MaterialTheme.colorScheme.onPrimaryContainer, trackColor = MaterialTheme.colorScheme.surfaceContainerLowest)`.
- `QuizCard`: `if (correct) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp))` becomes `if (correct) PixelIcon(PixelIcons.check, null)`; `if (wrong) Icon(painterResource(R.drawable.ic_cancel), null, Modifier.size(16.dp))` becomes `if (wrong) PixelIcon(PixelIcons.cross, null)`; `Icon(painterResource(if (ok) R.drawable.ic_check else R.drawable.ic_cancel), null, Modifier.size(20.dp))` becomes `PixelIcon(if (ok) PixelIcons.check else PixelIcons.cross, null)`.
- `RegulationStrip`: insert `VoxelIcon(VoxelIcons.regulation, null)` as the first child of the inner `Row`, before the code chip `Box`.
- `ContinueCalcCard`: `SkeletonBlock(modifier.fillMaxWidth().height(104.dp))` becomes `SkeletonBlock(modifier.fillMaxWidth().height(88.dp))`; `PixelIcon(PixelIcons.calc, null, size = 32.dp)` becomes `VoxelIcon(VoxelIcons.calc, null)`; `SpriteSlot(calc.attacker.spriteId, calc.attacker.types.first(), 56.dp, contentDescription = null)` becomes `SpriteSlot(calc.attacker.spriteId, calc.attacker.types.first(), Dense.listSprite, contentDescription = null)`.
- `TeamsRow`: `EmptyState(R.drawable.ic_warning, "Couldn't load teams", …, h)` becomes `EmptyState(BittoPose.Error, "Couldn't load teams", …, h)`; `EmptyState(R.drawable.ic_groups, "No teams yet", "Build a team to see it here.", h)` becomes `EmptyState(BittoPose.NoTeams, "No teams yet", "Build a team to see it here.", h)`.
- `PokemonShelf`: `SpriteSlot(s.spriteId, s.types.first(), 56.dp, contentDescription = null)` becomes `SpriteSlot(s.spriteId, s.types.first(), Dense.listSprite, contentDescription = null)`.

Imports to add: `androidx.compose.foundation.horizontalScroll`, `androidx.compose.foundation.rememberScrollState`, `androidx.compose.foundation.layout.BoxWithConstraints`, `androidx.compose.ui.graphics.Color`, `androidx.compose.ui.semantics.clearAndSetSemantics`, `androidx.compose.ui.text.TextStyle`, `app.pokihelp.core.designsystem.Dense`, `app.pokihelp.core.designsystem.pokiColors`, `app.pokihelp.core.designsystem.art.BittoPose`, `app.pokihelp.core.designsystem.art.VoxelIcons`, `app.pokihelp.core.designsystem.components.PixelProgressBar`, `app.pokihelp.core.designsystem.components.VoxelIcon`. Remove: `IntrinsicSize`, `fillMaxHeight`, `LinearProgressIndicator`, `StrokeCap`, `Icon`, `painterResource`, `app.pokihelp.R`, `LocalWidthClass`, `WidthClass`, `TextAlign` if unused.

- [ ] **Step 5: `HomeScreen.kt`**

- Quick tools list becomes:

```kotlin
                QuickTools(
                    listOf(
                        QuickTool("Calc", "Damage calc", VoxelIcons.calc, PokiNavAccents.calc, onOpenCalc),
                        QuickTool("Tiers", "Stat tiers", VoxelIcons.tiers, PokiToolAccents.tiers, onOpenSpeed),
                        QuickTool("Teams", "Team builder", VoxelIcons.teams, PokiNavAccents.teams, onOpenTeams),
                        QuickTool("Types", "Type chart", VoxelIcons.types, PokiToolAccents.types, onOpenTypeChart),
                    ),
                    h,
                )
```

- `EmptyState(R.drawable.ic_search, "No results for “${state.query.trim()}”", …, h)` becomes `EmptyState(BittoPose.NoResults, "No results for “${state.query.trim()}”", …, h)`.
- `SectionHeader("My teams", h)` becomes `SectionHeader("My teams", h, icon = VoxelIcons.teams)`; `SectionHeader("Recent & favourites", h)` becomes `SectionHeader("Recent & favourites", h, icon = VoxelIcons.dex)`; `SectionHeader("Daily quiz")` becomes `SectionHeader("Daily quiz", icon = VoxelIcons.types)`.
- `SearchBar`: `leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },` becomes `leadingIcon = { PixelIcon(PixelIcons.search, null, size = Dense.glyphButton) },`; `IconButton({ onQuery("") }, shape = PixelShapes.c4) { Icon(painterResource(R.drawable.ic_close), "Clear search") }` becomes `IconButton({ onQuery("") }, shape = PixelShapes.c4) { PixelIcon(PixelIcons.cross, "Clear search", size = Dense.glyphButton) }`.

Imports to add: `Dense`, `PokiNavAccents`, `PokiToolAccents`, `art.BittoPose`, `art.VoxelIcons`, `components.PixelIcon`. Remove `Icon`, `painterResource`, `app.pokihelp.R` if unused.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.home.*"`
Expected: PASS (`QuickToolFitTest` 4 tests, `HomeViewModelTest` unchanged).

- [ ] **Step 7: Full build and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL.

```bash
git add app/src/main/java/app/pokihelp/feature/home app/src/test/java/app/pokihelp/feature/home
git commit -m "Home: one compact row of voxel quick tools, pixel progress bars, Bitto empty states" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Calc, Settings, Regulation, Stat tiers, Type chart, Meta placeholder and the shell

**Files:**
- Modify: `feature/calc/CalcCards.kt`, `CalcScreen.kt`, `CalcResultCard.kt`, `FieldPanel.kt`, `CalcPickers.kt`, `feature/settings/SettingsScreen.kt`, `feature/regulation/RegulationScreen.kt`, `feature/speed/SpeedScreen.kt`, `feature/typechart/TypeChartScreen.kt`, `feature/placeholder/ComingSoonScreen.kt`, `ui/PokiHelpAppUi.kt`

**Global Constraints (restated):** behaviour unchanged; `contentDescription` kept on every icon-only button; no ellipsis on names; Role.Switch rows keep owning the toggle; 48dp targets.

**Interfaces:**
- Consumes: `PixelSwitch`, `PixelIconButton`, `PixelIcon`, `PixelIcons.chevronUp/chevronDown/check/search/swap/minus/plus/refresh/download/clock`, `VoxelIcons.*`, `SectionHeader(…, icon)`, `SectionCard(…, icon = …)`, `PixelTopAppBar(…, titleIcon)`, `EmptyState(pose…)`, `Dense`, `breakAfterHyphen`, `realName`.
- Produces: `fun ComingSoonScreen(title: String, body: String, modifier: Modifier = Modifier)` (drawable parameter removed); `private fun SubTopBar(title: String, icon: ImageVector, onBack: () -> Unit)`.

- [ ] **Step 1: `feature/calc/CalcCards.kt`**

- `SwapButton` body becomes:

```kotlin
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        PixelIconButton(PixelIcons.swap, "Swap attacker and defender", onClick, enabled = enabled, container = MaterialTheme.colorScheme.tertiaryContainer)
    }
```

- `SwitchRow`: `Switch(checked = checked, onCheckedChange = null)` becomes `PixelSwitch(checked, null)`.
- `SpeciesRow`: `.clickable(onClickLabel = "Change Pokémon", onClick = onClick).heightIn(min = 56.dp)` becomes `.clickable(onClickLabel = "Change Pokémon", onClick = onClick).heightIn(min = Dense.rowMin)`; `SpriteDisc(view.species.spriteId, view.species.types.first(), 48.dp, contentDescription = null)` becomes `SpriteDisc(view.species.spriteId, view.species.types.first(), 40.dp, contentDescription = null)`; `Text(view.species.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)` becomes `Text(breakAfterHyphen(view.species.name), Modifier.realName(view.species.name), style = MaterialTheme.typography.titleMedium)`.
- `MoveRow`: `Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp),` becomes `Row(Modifier.heightIn(min = Dense.rowMin).padding(horizontal = 12.dp),`; `Column(Modifier.weight(1f).padding(vertical = 6.dp)` becomes `Column(Modifier.weight(1f).padding(vertical = Spacing.xs)`; `Icon(painterResource(R.drawable.ic_expand_more), "Change move")` becomes `PixelIcon(PixelIcons.chevronDown, "Change move")`.
- `Stepper`: the two `OutlinedIconButton(...) { … }` calls become `PixelIconButton(PixelIcons.minus, "Lower $label", { onDelta(-1) }, enabled = value > -6)` and `PixelIconButton(PixelIcons.plus, "Raise $label", { onDelta(1) }, enabled = value < 6)`.
- `MenuField`: `if (enabled) Icon(painterResource(R.drawable.ic_expand_more), null)` becomes `if (enabled) PixelIcon(PixelIcons.chevronDown, null)`.
- `AllSpSection`: `Icon(painterResource(if (open) R.drawable.ic_expand_less else R.drawable.ic_expand_more), null)` becomes `PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)`.
- `BurnChip`: `leadingIcon = if (burned) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }) else null,` becomes `leadingIcon = if (burned) ({ PixelIcon(PixelIcons.check, null) }) else null,`.

Imports: add `Dense`, `Spacing`, `components.PixelIcon`, `components.PixelIconButton`, `components.PixelSwitch`, `components.breakAfterHyphen`, `components.realName`; remove `FilledTonalIconButton`, `IconButtonDefaults`, `OutlinedIconButton`, `Switch`, `Icon`, `painterResource`, `app.pokihelp.R`, `TextOverflow` / `size` if unused.

- [ ] **Step 2: The other Calc files**

- `CalcScreen.kt` `ToolsRow`: `leadingIcon = if (i == 0) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }) else null,` becomes `leadingIcon = if (i == 0) ({ PixelIcon(PixelIcons.check, null) }) else null,`.
- `CalcResultCard.kt` `ResultCard`: `Column(Modifier.padding(start = narrowPad(20.dp, 14.dp), top = narrowPad(20.dp, 14.dp), end = narrowPad(20.dp, 14.dp), bottom = 0.dp), verticalArrangement = Arrangement.spacedBy(10.dp))` becomes `Column(Modifier.padding(start = narrowPad(Spacing.lg, Spacing.md), top = narrowPad(Spacing.lg, Spacing.md), end = narrowPad(Spacing.lg, Spacing.md), bottom = 0.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm))`; `Icon(painterResource(if (showRolls) R.drawable.ic_expand_less else R.drawable.ic_expand_more), null)` becomes `PixelIcon(if (showRolls) PixelIcons.chevronUp else PixelIcons.chevronDown, null)`.
- `CalcResultCard.kt` `ItemStrip`: `SectionHeader("Same hit, different item", Modifier.padding(horizontal = screenPadding()))` becomes `SectionHeader("Same hit, different item", Modifier.padding(horizontal = screenPadding()), icon = VoxelIcons.bag)`.
- `FieldPanel.kt`: `Icon(painterResource(if (open) R.drawable.ic_expand_less else R.drawable.ic_expand_more), null)` becomes `PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)`; `leadingIcon = if (selected) ({ Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }) else null,` becomes `leadingIcon = if (selected) ({ PixelIcon(PixelIcons.check, null) }) else null,`.
- `CalcPickers.kt`: `leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },` becomes `leadingIcon = { PixelIcon(PixelIcons.search, null, size = Dense.glyphButton) },`.

Fix imports in each file (add `PixelIcon`, `PixelIcons`, `Dense`, `Spacing`, `VoxelIcons` as used; remove `Icon`, `painterResource`, `app.pokihelp.R` where unused).

- [ ] **Step 3: `feature/settings/SettingsScreen.kt`**

- Replace the `section` helper with:

```kotlin
private fun LazyListScope.section(title: String, icon: ImageVector) = item {
    SectionHeader(title, Modifier.padding(start = screenPadding(), end = screenPadding(), top = Spacing.md), icon = icon)
}
```

- Calls: `section("Appearance", VoxelIcons.theme)`, `section("Data", VoxelIcons.data)`, `section("About", VoxelIcons.app)`, `section("Notifications & backup", VoxelIcons.backup)`, `section("Credits & licenses", VoxelIcons.credits)`.
- Every `HorizontalDivider(Modifier.padding(vertical = Spacing.lg))` (3 sites) becomes `HorizontalDivider(Modifier.padding(vertical = Spacing.sm))`.
- `Icon(painterResource(R.drawable.ic_refresh), null, Modifier.size(18.dp))` becomes `PixelIcon(PixelIcons.refresh, null)`; `Icon(painterResource(R.drawable.ic_system_update), null, Modifier.size(18.dp))` becomes `PixelIcon(PixelIcons.download, null)`.
- `UpdateState.UpToDate -> StatusLine(R.drawable.ic_check, "Up to date")` becomes `UpdateState.UpToDate -> StatusLine(PixelIcons.check, "Up to date")`, and `StatusLine` becomes:

```kotlin
@Composable
private fun StatusLine(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    PixelIcon(icon, null)
    Text(text)
}
```

- `SwitchRow`: `Switch(checked, onCheckedChange = null)` becomes `PixelSwitch(checked, null)`.
- Leave the credits list as it is in this task (Task 8 removes the Material Symbols line when the drawables go).

Imports: add `ImageVector`, `VoxelIcons`, `PixelSwitch`; remove `Icon`, `Switch`, `painterResource`, `size`, `app.pokihelp.R` if unused.

- [ ] **Step 4: Regulation, Stat tiers, Type chart**

`feature/regulation/RegulationScreen.kt` body becomes:

```kotlin
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader(regulation, icon = VoxelIcons.regulation)
        SectionCard("Schedule", icon = VoxelIcons.calendar) {
            EmptyState(BittoPose.Sleeping, "End date not announced yet", "We will show it here once it is published.")
        }
        SectionCard("Rules", icon = VoxelIcons.regulation) {
            Text("Level ${rules.level}", style = MaterialTheme.typography.bodyLarge)
            Text("${rules.maxSpPerStat} SP per stat", style = MaterialTheme.typography.bodyLarge)
            Text("${rules.maxSpTotal} SP total", style = MaterialTheme.typography.bodyLarge)
        }
    }
```

Imports: add `art.BittoPose`, `art.VoxelIcons`; remove `app.pokihelp.R`.

`feature/speed/SpeedScreen.kt`: `EmptyState(R.drawable.ic_search, "No Pokémon match", "Try a different name or clear a type filter.")` becomes `EmptyState(BittoPose.NoResults, "No Pokémon match", "Try a different name or clear a type filter.")`; in `TierRow`, `Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) { contentDescription = spoken },` becomes `Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin).semantics(mergeDescendants = true) { contentDescription = spoken },` (the 48dp sprite stays: `tierNumbersBeside` is calibrated to it). Imports: `BittoPose`, `Dense`; remove `app.pokihelp.R`.

`feature/typechart/TypeChartScreen.kt`: `SectionHeader(if (attackingMode) "Attacking type" else "Defending types")` becomes `SectionHeader(if (attackingMode) "Attacking type" else "Defending types", icon = VoxelIcons.types)`; `SectionHeader(if (attackingMode) "Damage dealt" else "Damage taken")` becomes `SectionHeader(if (attackingMode) "Damage dealt" else "Damage taken", icon = VoxelIcons.shield)`; `FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {` becomes `FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {` (the chips' 48dp targets already add air around their 32dp tiles). Import `VoxelIcons`.

- [ ] **Step 5: Meta placeholder (`feature/placeholder/ComingSoonScreen.kt`)**

Replace the file's composables (keep the package) with:

```kotlin
/** Coming-soon tab: a centred Bitto empty state with an icon + word status. Scrolls in landscape; centred when it fits. */
@Composable
fun ComingSoonScreen(title: String, body: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
            verticalArrangement = Arrangement.Center,
        ) {
            EmptyState(BittoPose.Sleeping, title, body, action = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    PixelIcon(PixelIcons.clock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    PixelText("Arrives soon", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            })
        }
    }
}

@Preview(showBackground = true) @Composable private fun SoonLight() =
    PokiHelpTheme(darkTheme = false) { Surface { ComingSoonScreen("Meta stats arrive soon", "Usage trends and top teammates.") } }
@Preview(showBackground = true, backgroundColor = 0xFF0C0D26) @Composable private fun SoonDark() =
    PokiHelpTheme(darkTheme = true) { Surface { ComingSoonScreen("Meta stats arrive soon", "Usage trends and top teammates.") } }
```

Rewrite the import list to what this uses: `Arrangement`, `BoxWithConstraints`, `Column`, `Row`, `fillMaxSize`, `fillMaxWidth`, `heightIn`, `rememberScrollState`, `verticalScroll`, `MaterialTheme`, `Surface`, `Composable`, `Alignment`, `Modifier`, `Preview`, `PokiHelpTheme`, `Spacing`, `art.BittoPose`, `art.PixelIcons`, `components.EmptyState`, `components.PixelIcon`, `components.PixelText`.

- [ ] **Step 6: Shell (`ui/PokiHelpAppUi.kt`)**

- `composable(Routes.META) { ComingSoonScreen(R.drawable.ic_insights, "Meta stats arrive soon", "Usage trends, common sets and top teammates for the current regulation.") }` becomes `composable(Routes.META) { ComingSoonScreen("Meta stats arrive soon", "Usage trends, common sets and top teammates for the current regulation.") }`; remove `import app.pokihelp.R`.
- In `topBar`, replace `else if (route != Routes.POKEMON) SubTopBar(when (route) { Routes.SETTINGS -> "Settings"; Routes.TEAM -> "Team"; Routes.SPEED -> "Stat tiers"; Routes.TYPE_CHART -> "Type chart"; else -> "Regulation" }) { nav.popBackStack() }` with:

```kotlin
else if (route != Routes.POKEMON) {
                        val (subTitle, subIcon) = when (route) {
                            Routes.SETTINGS -> "Settings" to VoxelIcons.settings
                            Routes.TEAM -> "Team" to VoxelIcons.teams
                            Routes.SPEED -> "Stat tiers" to VoxelIcons.tiers
                            Routes.TYPE_CHART -> "Type chart" to VoxelIcons.types
                            else -> "Regulation" to VoxelIcons.regulation
                        }
                        SubTopBar(subTitle, subIcon) { nav.popBackStack() }
                    }
```

- `SubTopBar` becomes:

```kotlin
@Composable
private fun SubTopBar(title: String, icon: ImageVector, onBack: () -> Unit) {
    PixelTopAppBar(title, titleIcon = icon, navigationIcon = { PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = 12.dp)) })
}
```

- [ ] **Step 7: Full build and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL; all tests pass (`TopBarFitTest`, `TierLayoutTest`, `CalcControlsTest` unchanged).

```bash
git add app/src/main/java/app/pokihelp/feature/calc app/src/main/java/app/pokihelp/feature/settings app/src/main/java/app/pokihelp/feature/regulation app/src/main/java/app/pokihelp/feature/speed app/src/main/java/app/pokihelp/feature/typechart app/src/main/java/app/pokihelp/feature/placeholder app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt
git commit -m "Pixel icons, pixel switches and voxel headers for Calc, Settings, Regulation, Stat tiers, Type chart and Meta" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: Dex, Pokémon detail, Teams and Team editor

**Files:**
- Modify: `feature/dex/DexScreen.kt`, `feature/dex/DetailScreen.kt`, `feature/dex/DetailMoves.kt`, `feature/dex/DetailTabs.kt`, `feature/teams/TeamsScreen.kt`, `feature/teams/TeamEditorScreen.kt`

**Global Constraints (restated):** behaviour unchanged; every icon-only button keeps its `contentDescription`; no ellipsis on names; 48dp targets; the move header stays aligned with its rows (it reads `MOVE_DISC`).

**Interfaces:**
- Consumes: `PixelIcon`, `PixelIcons.back/star/starFilled/compare/calc/sparkle/clock/check/eyeOff/chevronRight/chevronDown/info/physical/special/status/plus`, `VoxelIcons.regulation`, `EmptyState(pose…)`, `PixelSurface(…, glow)`, `Dense`.
- Produces: `internal fun categoryIcon(category: String): ImageVector` (was `Int`).

- [ ] **Step 1: `feature/dex/DexScreen.kt`**

- `BittoPose.Thinking, "Nothing found", …` becomes `BittoPose.NoResults, "Nothing found", …`.
- `ChipRow`: `LazyRow(Modifier.padding(top = Spacing.md), …` becomes `LazyRow(Modifier.padding(top = Spacing.sm), …`.
- `TextRow`: `Modifier.fillMaxWidth().heightIn(min = 56.dp)` becomes `Modifier.fillMaxWidth().heightIn(min = Dense.rowMin)`; `.semantics(mergeDescendants = true) {}.padding(vertical = 10.dp),` becomes `.semantics(mergeDescendants = true) {}.padding(vertical = 6.dp),`.

Import `Dense`.

- [ ] **Step 2: `feature/dex/DetailScreen.kt`**

- `NotFound`: `IconButton(onBack, shape = PixelShapes.c4) { Icon(painterResource(R.drawable.ic_arrow_back), "Back") }` becomes `IconButton(onBack, shape = PixelShapes.c4) { PixelIcon(PixelIcons.back, "Back", size = Dense.glyphButton) }`; `EmptyState(R.drawable.ic_search, "Pokémon not found", …)` becomes `EmptyState(BittoPose.NoResults, "Pokémon not found", …)`.
- `Hero` action row:
  - `Icon(painterResource(R.drawable.ic_arrow_back), "Back", tint = c.onTint)` becomes `PixelIcon(PixelIcons.back, "Back", size = Dense.glyphButton, tint = c.onTint)`.
  - The favourite `Icon(painterResource(if (state.favorite) R.drawable.ic_star_fill1 else R.drawable.ic_star), if (state.favorite) "Remove from favorites" else "Add to favorites", tint = c.onTint,)` becomes `PixelIcon(if (state.favorite) PixelIcons.starFilled else PixelIcons.star, if (state.favorite) "Remove from favorites" else "Add to favorites", size = Dense.glyphButton, tint = c.onTint)`.
  - `Icon(painterResource(R.drawable.ic_compare_arrows), "Compare", tint = c.onTint)` becomes `PixelIcon(PixelIcons.compare, "Compare", size = Dense.glyphButton, tint = c.onTint)`.
  - The calc `Icon(painterResource(R.drawable.ic_calculate), …, tint = c.onTint.copy(alpha = …))` becomes `PixelIcon(PixelIcons.calc, if (state.canOpenInCalc) "Open in Damage Calc" else "Open in Damage Calc, unavailable", size = Dense.glyphButton, tint = c.onTint.copy(alpha = if (state.canOpenInCalc) 1f else 0.38f))`.
- `Hero` density: `.padding(bottom = 16.dp),` becomes `.padding(bottom = Spacing.md),`; both `verticalArrangement = Arrangement.spacedBy(12.dp)` in `Hero` become `Spacing.sm`; the sprite row's `horizontalArrangement = Arrangement.spacedBy(16.dp)` becomes `Spacing.md`; `val sidePx = with(LocalDensity.current) { (16 + 120 + 16 + 16).dp.toPx() } // padding, sprite, gap, padding` becomes `val sidePx = with(LocalDensity.current) { (16 + 96 + 12 + 16).dp.toPx() } // padding, sprite, gap, padding`; `s.spriteId, s.types.first(), 120.dp,` becomes `s.spriteId, s.types.first(), 96.dp,`.
- Shiny mark: `if (state.inputs.shiny) Icon(painterResource(R.drawable.ic_auto_awesome), null, Modifier.align(Alignment.TopEnd).size(24.dp), tint = c.accent)` becomes `if (state.inputs.shiny) PixelIcon(PixelIcons.sparkle, null, Modifier.align(Alignment.TopEnd), size = Dense.glyphButton, tint = c.accent)`.
- `StatusBadge`: `Icon(painterResource(if (upcoming) R.drawable.ic_schedule else R.drawable.ic_check), null, Modifier.size(16.dp))` becomes `PixelIcon(if (upcoming) PixelIcons.clock else PixelIcons.check, null)`.

Imports: add `Dense`, `Spacing`, `art.BittoPose`, `art.PixelIcons`, `components.PixelIcon`; remove `Icon`, `painterResource`, `app.pokihelp.R` if unused.

- [ ] **Step 3: `feature/dex/DetailMoves.kt`**

- `categoryIcon` becomes:

```kotlin
internal fun categoryIcon(category: String): ImageVector = when (category) {
    "Physical" -> PixelIcons.physical
    "Special" -> PixelIcons.special
    else -> PixelIcons.status
}
```

- Moves empty states: `R.drawable.ic_schedule,` (first argument of the "Moves not announced yet" `EmptyState`) becomes `BittoPose.Sleeping,`; `EmptyState(R.drawable.ic_search, "No moves match", "Clear a filter to see more moves.")` becomes `EmptyState(BittoPose.NoResults, "No moves match", "Clear a filter to see more moves.")`.
- `MoveFilters`: `trailingIcon = { Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp)) },` becomes `trailingIcon = { PixelIcon(PixelIcons.chevronDown, null) },`; `leadingIcon = { Icon(painterResource(categoryIcon(c)), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface) },` becomes `leadingIcon = { PixelIcon(categoryIcon(c), null, tint = MaterialTheme.colorScheme.onSurface) },`.
- `private val MOVE_DISC = 40.dp` becomes `private val MOVE_DISC = 32.dp`.
- `MoveListRow`: `.heightIn(min = 60.dp).padding(horizontal = MOVE_ROW_SIDE, vertical = 6.dp),` becomes `.heightIn(min = Dense.rowMin).padding(horizontal = MOVE_ROW_SIDE, vertical = Spacing.xs),`.
- `CategoryDisc`: `Box(Modifier.size(40.dp).background(categoryColor(category), PixelShapes.c6), contentAlignment = Alignment.Center) {` becomes `Box(Modifier.size(MOVE_DISC).background(categoryColor(category), PixelShapes.c4), contentAlignment = Alignment.Center) {`; `Icon(painterResource(categoryIcon(category)), category, Modifier.size(22.dp), tint = MoveCategoryColors.OnTile)` becomes `PixelIcon(categoryIcon(category), category, tint = MoveCategoryColors.OnTile)`.
- `CategoryChip`: `Icon(painterResource(categoryIcon(category)), null, Modifier.size(16.dp), tint = MoveCategoryColors.OnTile)` becomes `PixelIcon(categoryIcon(category), null, tint = MoveCategoryColors.OnTile)`.
- `HiddenChip`: `Icon(painterResource(R.drawable.ic_visibility_off), null, Modifier.size(16.dp))` becomes `PixelIcon(PixelIcons.eyeOff, null)`.
- `AbilitiesTab`: `Row(Modifier.heightIn(min = 56.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {` becomes `Row(Modifier.heightIn(min = Dense.rowMin).padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {`; `Icon(painterResource(R.drawable.ic_chevron_right), null)` becomes `PixelIcon(PixelIcons.chevronRight, null)`.
- `InfoCallout`: `Icon(painterResource(R.drawable.ic_info), null, Modifier.size(20.dp))` becomes `PixelIcon(PixelIcons.info, null)`.

Imports: add `ImageVector`, `Dense`, `art.BittoPose`, `art.PixelIcons`, `components.PixelIcon`; remove `Icon`, `painterResource`, `app.pokihelp.R` if unused.

- [ ] **Step 4: `feature/dex/DetailTabs.kt`**

- SP info button: `Icon(painterResource(R.drawable.ic_info), if (info) "Hide what SP means" else "What are Stat Points?")` becomes `PixelIcon(PixelIcons.info, if (info) "Hide what SP means" else "What are Stat Points?", size = Dense.glyphButton)`.
- `UsageTab`: `R.drawable.ic_insights, "No usage stats for $name yet",` becomes `BittoPose.Sleeping, "No usage stats for $name yet",`; `EmptyState(R.drawable.ic_trophy, "No tournament numbers yet", …)` becomes `EmptyState(BittoPose.Sleeping, "No tournament numbers yet", …)`; `EmptyState(R.drawable.ic_insights, "Not enough data yet", …)` becomes `EmptyState(BittoPose.Thinking, "Not enough data yet", …)`; `EmptyState(R.drawable.ic_groups, "Teammates arrive with Meta", …)` becomes `EmptyState(BittoPose.NoTeams, "Teammates arrive with Meta", …)`; `SectionHeader(usage.regulation)` becomes `SectionHeader(usage.regulation, icon = VoxelIcons.regulation)`.
- `SampleNote`: `Icon(painterResource(R.drawable.ic_info), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)` becomes `PixelIcon(PixelIcons.info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)`.
- `CountersTab`: `R.drawable.ic_shield, "Counters arrive with Meta data",` becomes `BittoPose.Thinking, "Counters arrive with Meta data",`.

Imports: add `Dense`, `art.BittoPose`, `art.PixelIcons`, `art.VoxelIcons`, `components.PixelIcon`; remove `Icon`, `painterResource`, `app.pokihelp.R` if unused.

- [ ] **Step 5: Teams and Team editor**

`feature/teams/TeamsScreen.kt`:
- `FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {` becomes `FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {`.
- `FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {` becomes `FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {`.
- `EmptyState(BittoPose.Idle, "No teams yet", …)` becomes `EmptyState(BittoPose.NoTeams, "No teams yet", …)`.

`feature/teams/TeamEditorScreen.kt`:
- `SlotStrip`: `contentColor = if (on) c.onPrimaryContainer else c.onSurface, shadow = 2.dp, onClick = { onSelect(i) },` becomes `contentColor = if (on) c.onPrimaryContainer else c.onSurface, shadow = 2.dp, onClick = { onSelect(i) }, glow = on,`; `else PixelIcon(PixelIcons.plus, null, Modifier.align(Alignment.Center), size = 32.dp)` becomes `else PixelIcon(PixelIcons.plus, null, Modifier.align(Alignment.Center), size = Dense.glyphButton)`.
- `SlotEditor`: `SpriteSlot(species.spriteId, species.types.first(), 64.dp, contentDescription = null)` becomes `SpriteSlot(species.spriteId, species.types.first(), 56.dp, contentDescription = null)`; every `FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {` in the file becomes `FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {`.
- `EmptyState(BittoPose.Thinking, "Slot ${selected + 1} is empty", …)` becomes `EmptyState(BittoPose.Searching, "Slot ${selected + 1} is empty", …)`.

Imports: `Spacing`, `Dense` as used.

- [ ] **Step 6: Full build and commit**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL; all tests pass (`MovesLayoutTest`, `DetailLogicTest`, `NamePlacementTest` unchanged).

```bash
git add app/src/main/java/app/pokihelp/feature/dex app/src/main/java/app/pokihelp/feature/teams
git commit -m "Pixel icons, Bitto empty states and compact rows for Dex, detail and Teams" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 8: Delete the Material drawables and guard against their return

**Files:**
- Delete: `app/src/main/res/drawable/ic_*.xml` (34 files), `app/src/test/java/app/pokihelp/core/designsystem/IconsTest.kt`
- Modify: `core/designsystem/components/EmptyState.kt`, `feature/settings/SettingsScreen.kt`
- Test (create): `app/src/test/java/app/pokihelp/NoMaterialDrawablesTest.kt`

**Global Constraints (restated):** all art hand-drawn in code; behaviour unchanged.

**Interfaces:**
- Removes: `EmptyState(icon: Int, title, body, modifier, action)`. Only `EmptyState(pose: BittoPose, …)` remains.

- [ ] **Step 1: Write the guard test**

Create `app/src/test/java/app/pokihelp/NoMaterialDrawablesTest.kt`:

```kotlin
package app.pokihelp

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Stage-2 guard (spec §3.2): all icons are drawn in code; Material drawables must not come back. Unit tests run in the app module. */
class NoMaterialDrawablesTest {
    private val sources = File("src/main/java")

    @Test fun scansTheRealSourceTree() = assertTrue("wrong working directory", File(sources, "app/pokihelp").isDirectory)

    @Test fun noDrawableIconReferences() {
        val offenders = sources.walkTopDown().filter { it.extension == "kt" }
            .filter { f -> f.readText().let { "R.drawable.ic_" in it || "painterResource(" in it } }
            .map { it.path }.toList()
        assertTrue("draw icons in code (PixelIcons / VoxelIcons / Bitto), not drawables: $offenders", offenders.isEmpty())
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.NoMaterialDrawablesTest"`
Expected: FAIL, naming `EmptyState.kt` (its `painterResource(icon)` overload). Any other file listed means an earlier task missed a site: fix it the way the spec §3.2 table says.

- [ ] **Step 3: Remove the last users and the files**

- `core/designsystem/components/EmptyState.kt`: delete the `/** Existing callers (Material symbol icon) … */` KDoc and the `fun EmptyState(icon: Int, …)` overload; remove the now-unused imports (`Icon`, `painterResource`, `size`, `dp` if unused).
- `feature/settings/SettingsScreen.kt`: delete the line `Text("Material Symbols (Apache 2.0)")` (the app no longer ships them).
- Delete the files:

```bash
git rm app/src/main/res/drawable/ic_*.xml app/src/test/java/app/pokihelp/core/designsystem/IconsTest.kt
```

- [ ] **Step 4: Run the full suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, `NoMaterialDrawablesTest` passes, no "unresolved reference: drawable" errors.

Sanity checks (Git Bash, repository root), each expected to print nothing:

```bash
grep -rn "R.drawable\|painterResource(\|LinearProgressIndicator\|material3.Switch\|material3.Slider\|IntrinsicSize.Max" app/src/main/java
ls app/src/main/res/drawable 2>/dev/null
```

- [ ] **Step 5: Commit**

```bash
git add -A app/src/main app/src/test
git commit -m "Delete the Material drawables and add a test that keeps them out" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

## Planner rulings

1. **Empty-state art is Bitto, not voxel.** The user's approved scope says every `EmptyState` uses a Bitto pose; the new feedback lists empty states among things that get colourful icons. Bitto is the colourful, hand-drawn art in the same family, so empty states use Bitto poses and no voxel icon is added there.
2. **Voxel vs flat line.** Identity icons (quick tools, section headers, Settings sections, the Continue-calc start card, the regulation strip, the update card, sub-screen top-bar titles) are voxel at `Dense.voxel` = 28dp. Utility glyphs (back, close, chevrons, check, plus/minus, search, info, star, compare, swap, refresh, download, status marks) stay flat. Main tabs do not repeat their nav icon in the top bar; only the five sub-screens (Settings, Team, Stat tiers, Type chart, Regulation) get a title icon.
3. **"Settings rows"** is read as one voxel icon per Settings section header (Appearance, Data, About, Notifications & backup, Credits & licenses); the two action buttons inside sections carry flat `refresh` / `download` glyphs. A voxel icon on every individual row would be heavier than the user's "compact" ask.
4. **Card-internal labels stay text only** (Calc ATTACKER/DEFENDER, Team editor Ability/Stat Points/Moves, Detail SP card, Usage trend, Common teammates) and bottom-sheet titles stay as they are, matching stage-1 ruling 6. Whole-card titles on the Regulation screen (Schedule, Rules) get icons.
5. **Voxel size is 28dp, not 32dp, for quick tools too.** A 32dp target renders at 32dp on a 3x phone, which pushes the tile past 64dp at font 1.0; 28dp renders 24-27dp on common densities and keeps the tile at about 60dp.
6. **Quick-tool labels**: Calc / Tiers / Teams / Types on screen; TalkBack hears Damage calc / Stat tiers / Team builder / Type chart. Fallback order is Silkscreen upper-case at 16, 14, 12 and 11sp, then Inter 12 bold sentence case; if none fits (font scales beyond 1.3 on 320dp), the row scrolls sideways rather than wrapping or going 2x2. The bottom-bar labels step through Silkscreen 16, 14, 12 and 11sp (11sp floor, no 10sp step).
7. **Quick-tool accent** is a 3dp decorative band inside the top border (gold, teal, green, orange), not a pedestal: a pedestal would push the tile past 64dp. Labels stay `onSurface` because teal on the light card is only 2.1:1.
8. **`PixelIcon` uses the nearest whole scale** (new `PixelArt.nearestScale`) and keeps its layout size, rather than `PixelImage`'s floor scale: floor would shrink every 16dp glyph to 12dp on a 2.625x phone. The art overhangs only into its own transparent margin and nothing is clipped.
9. **"Brighter type colours"** is read as text colours: dark `onSurfaceVariant` goes from `#B8BBDA` to `#CACDEB` (still AA, now 7.1:1 at worst). Pokémon type colours are unchanged.
10. **Glow and card edge are night only** (`Color.Unspecified` in light), as the requirement is a night-mode glow-up. Selection still shows by fill and check icon in both themes.
11. **"1px" means one art pixel = 1dp**, snapped to whole physical pixels, matching how the app already treats its 2dp borders as 2px.
12. **New voxel icons are bounded to twelve** (tiers, types, shield, regulation, settings, theme, data, app, backup, credits, bag, calendar); existing ones are reused where they fit (calc, teams, dex; types for the Daily quiz).
13. **The slider keeps `SpSlider`'s public API**; `PixelSlider` is internal. It snaps to whole values (the old one glided), keeps `contentDescription`, `stateDescription`, a stepped range and `setProgress`.
14. **`PixelSwitch` stays display-only** where a row already owns `toggleable(role = Role.Switch)`, like the M3 switch it replaces, and hides its ON/OFF word from TalkBack so the state is not announced twice.
15. **Indeterminate progress under reduced motion** is a still 3-block chunk in the middle; the update card's "Installing…" title states the status in words.
16. **Speed rows keep their 48dp sprite** (only the row height drops to 56dp) because `tierNumbersBeside` is calibrated to it; changing it would move the numbers' layout, which is behaviour.
17. **Detail hero sprite drops to 96dp** and the name-placement side width is updated with it (16 + 96 + 12 + 16), so the name still picks the right style.
18. **Calc species name** loses `maxLines = 1` + ellipsis and wraps as a real name (hyphen-aware), per the no-ellipsis rule.
19. **The guard also forbids `painterResource(`** in main code: once the drawables are gone, any `painterResource` would be a new raster or vector asset, which the hand-drawn rule forbids. `IconsTest` is deleted because it only checked the deleted XML files.
20. **Unused drawables `ic_account_circle`, `ic_catalog`, `ic_home`, `ic_settings`** are deleted with the rest; the credits line "Material Symbols (Apache 2.0)" goes with them (Task 8, so Settings is only touched by Task 6 for everything else).
21. **Each screen file belongs to one sweep task** (Home: 5; Calc, Settings, Regulation, Speed, Type chart, placeholder, shell: 6; Dex, Detail, Teams: 7). Task 8 touches `EmptyState.kt` and one Settings line only. This keeps every snippet valid against the code as the earlier tasks left it.
22. **Gift codes and patch notes** are not shown anywhere today (stage 1 removed them from Home), so the "Sample" label rule has nothing to apply to in this stage; it stays in the constraints for later stages.
23. **Bottom sheets** (Calc pickers, Dex sheets, Detail move sheet) only get their icon swaps; their density is out of scope, as in stage 1.
