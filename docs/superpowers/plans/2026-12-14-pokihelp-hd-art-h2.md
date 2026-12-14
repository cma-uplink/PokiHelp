# HD Pixel Look, Stage H2 (HD art) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Redraw the app's own art on grids twice as fine: 41 icons on 32×32, Bitto on 48×48 (with the launcher icon and splash regenerated), scenery and hero-band dither in 1dp cells. Also show the smooth HOME render on the calc cards next to the detail hero.

**Architecture:** Task 1 changes the art engine: a 32-grid icon size, a `strokeShape` and `dilate` helper, and `PixelImage` reading the grid from the vector. It also adds a test-side rasteriser that turns vectors back into pixels. Every later task uses that rasteriser for its checks and its preview PNGs. Tasks 2–5 redraw the icons in four batches. Tasks 6–7 redraw Bitto (base, idle, blinks and generator first, then the other poses). Tasks 8–9 move the dither and then the ground tiles to 1dp. Task 10 sets the sprite slots. Each task leaves the build green and writes preview sheets under `app/build/art-preview/`.

**Tech Stack:** Kotlin, Jetpack Compose (BOM 2026.12.00), Coil 3, JUnit 4, `java.awt.image.BufferedImage` and `javax.imageio.ImageIO` in JVM tests (part of the JDK, no new dependency).

**Spec:** `docs/superpowers/specs/2026-12-14-pokihelp-hd-art-design.md` (binding; read it before any task, including its rulings 1–14). Parent: `docs/superpowers/specs/2026-12-14-pokihelp-hd-pixel-design.md`.

## Global Constraints

Binding rules, verbatim:

- visual change only;
- no new dependency;
- all art drawn in our own code (never generators or external art);
- no rounded corners, no blurred elevation;
- whole-pixel geometry;
- pixel art scales by whole numbers with FilterQuality.None (except the HOME render, which is a smooth image by design — rule how it is filtered);
- accessibility (AA contrast, 48dp targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion versions);
- professional compact (no truncation, mid-word breaks or new height) at 411dp/1.0 and 320dp/1.3, light and dark, nav rail, landscape;
- tests updated, never deleted;
- icon names stay the contract (callers unchanged).

The HOME render is filtered `FilterQuality.Low` (bilinear) as today (spec ruling 13).

Project rules for every task:

- Work only in the worktree `C:/Claude Projects/PokiHelp/.claude/worktrees/hd2` (branch `hd-art`). Commands run from the worktree root in Git Bash.
- Build and test: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`. 593 tests pass at the base (0 failures), and every task ends green.
- Single test class: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "<fully.qualified.Class>"`.
- Unit tests run with `app/` as the working directory, so `File("src/main/...")` is the real source tree and `File("build/art-preview")` is `app/build/art-preview`.
- JVM unit tests can build `ImageVector`s and read their `PathNode`s. They cannot draw or build `androidx.compose.ui.graphics.Path`. All art checks go through the test rasteriser from Task 1.
- Do not change the voxel icons (`VoxelIcons.kt`, `VoxelArt.kt`, `VoxelIcon.kt` beyond Task 1's one-line call change), the nav bar trim, the screen dissolve, the sprite silhouette or the pedestals (spec rulings 3 and 11).
- Each icon keeps its name, its `PixelIcons` property and its place in `PixelIcons.all` and `PixelIcons.coloured`. No caller of an icon changes.
- Art numbers marked "tune" in the code below are starting points. If a check fails or the preview reads badly, change only the marked numbers until it passes and reads well. Keep the concept, then note the change in the commit message.
- **Preview step (every art task):** run `ArtPreviewTest` (and `SceneryPreviewTest` from Task 8), then open the listed PNGs under `app/build/art-preview/` with the Read tool and look at them. Each icon must still read as the same concept as before. Mention the files in the task report so the controller can review them.
- When an edit leaves an import unused, delete it. Add the imports each snippet needs.
- Commit messages are plain English and end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Do not push.

All source paths below are under `app/src/main/java/app/pokihelp/`, test paths are under `app/src/test/java/app/pokihelp/`, and debug paths are under `app/src/debug/java/app/pokihelp/`, unless a path starts with `app/`.

## Rulings made while planning

The spec's rulings 1–14 hold. These are the plan's own. Each says what it costs if it is wrong.

1. **Icons move from 16 to 32 one batch at a time.** Between Tasks 2 and 5, `PixelIcons.all` holds both grid sizes, and `PixelIcon` and `PixelImage` read the size from each vector. Task 1 relaxes the grid test to "16 or 32". Task 5 tightens it to 32 and deletes the 16-grid helpers. *If wrong:* nothing ships between tasks.
2. **Bitto's 2× port helpers are scaffolding.** In Task 6, `rect2`, `px2` and `pxs2` port every pose cell for cell, so all 13 frames stay consistent with the new base. Task 7 deletes the helpers, so the compiler proves every pose was redrawn in 1px coordinates. *If wrong:* nothing.
3. **`GROUND_CELL_DP = 2f` lives only between Tasks 8 and 9.** It keeps today's 16×8 ground tiles at their size until they are redrawn at 32×16. *If wrong:* nothing.
4. **`VoxelIcons.CRM` becomes `internal`** so the calc glyph can shade its keys. It is one word, and no voxel art changes. *If wrong:* one word.
5. **Hairline tolerance.** Utility glyphs may have at most 8 pixels thinner than 2 art px. Pointed tips (star, bolt, sparkle, arrow) cannot avoid them, but no real 1px line fits under 8. *If wrong:* one number in `HdIconsTest`.
6. **Symmetry is checked on the cropped art**, so a symmetric glyph may have an odd width and still be centred by `PixelArt.centered`. *If wrong:* one helper.
7. **The no-teams ball's cut corners show the body** in Task 7. Today they are clear pixels inside Bitto's body, which shows the page through a hole. *If wrong:* four pixels.
8. **Bitto's light edge is top and left (1px `h`), the shade is bottom and right (2px `s`)**, matching the icon light source. The body, screen, feet, arms and eyes keep today's positions doubled. *If wrong:* one `base()` function.

## File Structure

| File | Change | Task |
|---|---|---|
| `core/designsystem/art/PixelArt.kt` | `ICON_GRID`, `icon(..., size)`, `strokeShape`, `PixelImage` without `artPx` | 1 (5: default size) |
| `core/designsystem/art/PixelIcons.kt` | `dilate`; then each batch's glyphs; then cleanup | 1, 2, 3, 4, 5 |
| `core/designsystem/art/VoxelIcons.kt` | `CRM` internal (one word) | 2 |
| `PixelImage` callers: `components/{EmptyState,KoVerdictBadge,ThreatMatrixCell,SpriteSlot,VoxelIcon}.kt`, `ui/PokiHelpAppUi.kt`, `art/PixelArtPreview.kt`, debug `debug/DesignGalleryActivity.kt` | Drop the `artPx` argument | 1 |
| `core/designsystem/art/Bitto.kt` | 48 grid, HD base, ported then redrawn poses | 6, 7 |
| test `core/designsystem/art/IconXml.kt` + `app/src/main/res/drawable/{ic_launcher_foreground,ic_launcher_monochrome,splash_bitto}.xml` | 1dp/2dp units, regenerated | 6 |
| `core/designsystem/PixelDissolve.kt` | `ditherRowShows` | 8 |
| `core/designsystem/Scenery.kt` | 1dp cells, 8-row joins, 32-row sky; then 32×16 tiles | 8, 9 |
| `core/designsystem/HeroBands.kt` | 1dp cells, 8-row joins | 8 |
| `feature/calc/CalcCards.kt` | Calc Pokémon cards use `SpriteStyle.Smooth` | 10 |
| Tests (create): `core/designsystem/art/{ArtRaster,ArtRasterTest,ArtPreviewTest,HdIconsTest,BittoTest}.kt`, `core/designsystem/SceneryPreviewTest.kt`, `core/designsystem/components/BigSlotsTest.kt` | New checks and preview sheets | 1, 2, 6, 8, 10 |
| Tests (update): `art/PixelArtTest.kt`, `art/GlyphStyleTest.kt`, `art/IconXmlTest.kt`, `SceneryTest.kt`, `HeroBandsTest.kt` | New values, nothing deleted | 1, 2, 5, 6, 8, 9 |

---

### Task 1: Art engine for the finer grids, test rasteriser and preview sheets

**Files:**
- Modify: `core/designsystem/art/PixelArt.kt`
- Modify: `core/designsystem/art/PixelIcons.kt:21-27` (the `bold` helper)
- Modify (drop `artPx`): `core/designsystem/components/EmptyState.kt:63-64`, `components/KoVerdictBadge.kt:74`, `components/ThreatMatrixCell.kt:49`, `components/SpriteSlot.kt:93`, `components/VoxelIcon.kt:13`, `ui/PokiHelpAppUi.kt:493`, `core/designsystem/art/PixelArtPreview.kt:26-40`, debug `debug/DesignGalleryActivity.kt:168,246,256,263,269,271`
- Create: test `core/designsystem/art/ArtRaster.kt`, `core/designsystem/art/ArtRasterTest.kt`, `core/designsystem/art/ArtPreviewTest.kt`
- Modify: test `core/designsystem/art/PixelArtTest.kt`, `core/designsystem/art/GlyphStyleTest.kt`

**Interfaces:**
- Consumes: nothing new.
- Produces (main, package `app.pokihelp.core.designsystem.art`):
  - `PixelArt.ICON_GRID: Int = 32` (const)
  - `PixelArt.icon(name: String, rows: List<String>, size: Int = 16): ImageVector` (art centred on a `size`×`size` grid)
  - `PixelArt.strokeShape(w: Int, h: Int, stroke: Int, f: (Int, Int) -> Boolean): List<String>` (internal; the pixels of `f` within `stroke` px, Chebyshev, of a clear pixel or the edge)
  - `PixelIcons.dilate(rows: List<String>, n: Int): List<String>` (internal; n×n dilation, grows by n−1); `PixelIcons.bold(rows)` = `dilate(rows, 2)`
  - `PixelImage(imageVector: ImageVector, targetDp: Dp, contentDescription: String?, modifier: Modifier = Modifier, tint: Color? = null)` (no `artPx`)
- Produces (test, same package, all `internal`):
  - `typealias Pixels = Array<IntArray>` (ARGB, 0 = clear)
  - `ImageVector.pixels(): Pixels`, `Pixels.colours(): Set<Int>`, `Pixels.opaqueCount(): Int`, `Pixels.bounds(): IntArray?` (`[minX, minY, maxX, maxY]`), `Pixels.crop(): Pixels`, `Pixels.mirrorX(): Pixels`, `Pixels.flipY(): Pixels`, `Pixels.transposed(): Pixels`, `Pixels.sameAs(o: Pixels): Boolean`, `Pixels.isPlainUpscale(): Boolean`, `Pixels.unoutlined(ink: Int): List<Pair<Int, Int>>`, `Pixels.hairlines(): List<Pair<Int, Int>>`, `Pixels.tinted(argb: Int): Pixels`, `Pixels.scaled(k: Int): Pixels`, `sideBySide(a: Pixels, b: Pixels, gap: Int = 4): Pixels`, `charGrid(rows: List<String>, palette: Map<Char, Int>): Pixels`
  - `object ArtPreview { val dir: File; fun sheet(file: String, cells: List<Pair<String, Pixels>>, bg: Int, columns: Int = 8): File }`

- [ ] **Step 1: Write the test rasteriser and its self-test**

Create `app/src/test/java/app/pokihelp/core/designsystem/art/ArtRaster.kt`:

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** ARGB pixels, row by row; 0 is clear. Test-only. */
internal typealias Pixels = Array<IntArray>

/** Reads a [PixelArt.grid] vector (one 1-px-tall rect per run: MoveTo, then a positive relative H) back to its pixels. */
internal fun ImageVector.pixels(): Pixels {
    val out = Array(viewportHeight.toInt()) { IntArray(viewportWidth.toInt()) }
    for (p in root.filterIsInstance<VectorPath>()) {
        val argb = (p.fill as SolidColor).value.toArgb()
        var x = 0
        var y = 0
        for (n in p.pathData) when (n) {
            is PathNode.MoveTo -> { x = n.x.toInt(); y = n.y.toInt() }
            is PathNode.RelativeHorizontalTo -> {
                val dx = n.dx.toInt()
                if (dx > 0) for (i in x until x + dx) out[y][i] = argb
                x += dx
            }
            else -> Unit
        }
    }
    return out
}

internal fun charGrid(rows: List<String>, palette: Map<Char, Int>): Pixels =
    Array(rows.size) { y -> IntArray(rows[0].length) { x -> palette[rows[y][x]] ?: 0 } }

internal fun Pixels.colours(): Set<Int> = flatMap { row -> row.filter { it != 0 } }.toSet()

internal fun Pixels.opaqueCount(): Int = sumOf { row -> row.count { it != 0 } }

/** [minX, minY, maxX, maxY] of the opaque pixels, or null when there are none. */
internal fun Pixels.bounds(): IntArray? {
    var minX = Int.MAX_VALUE; var minY = Int.MAX_VALUE; var maxX = -1; var maxY = -1
    forEachIndexed { y, row ->
        row.forEachIndexed { x, c ->
            if (c != 0) { minX = minOf(minX, x); minY = minOf(minY, y); maxX = maxOf(maxX, x); maxY = maxOf(maxY, y) }
        }
    }
    return if (maxX < 0) null else intArrayOf(minX, minY, maxX, maxY)
}

internal fun Pixels.crop(): Pixels {
    val b = requireNotNull(bounds()) { "nothing to crop" }
    return Array(b[3] - b[1] + 1) { y -> IntArray(b[2] - b[0] + 1) { x -> this[b[1] + y][b[0] + x] } }
}

internal fun Pixels.mirrorX(): Pixels = Array(size) { y -> this[y].reversedArray() }
internal fun Pixels.flipY(): Pixels = Array(size) { y -> this[size - 1 - y].copyOf() }
internal fun Pixels.transposed(): Pixels = Array(this[0].size) { x -> IntArray(size) { y -> this[y][x] } }
internal fun Pixels.sameAs(o: Pixels): Boolean = size == o.size && indices.all { this[it].contentEquals(o[it]) }

/** True when every 2x2 block on even coordinates is one colour (or clear): a plain 2x upscale of a coarser grid. */
internal fun Pixels.isPlainUpscale(): Boolean =
    (0 until size / 2).all { by ->
        (0 until this[0].size / 2).all { bx ->
            val c = this[2 * by][2 * bx]
            this[2 * by][2 * bx + 1] == c && this[2 * by + 1][2 * bx] == c && this[2 * by + 1][2 * bx + 1] == c
        }
    }

/** Opaque pixels other than [ink] that touch a clear pixel or the edge side-on: none for an ink-outlined glyph. */
internal fun Pixels.unoutlined(ink: Int): List<Pair<Int, Int>> {
    fun clear(x: Int, y: Int) = y !in indices || x !in this[0].indices || this[y][x] == 0
    return indices.flatMap { y ->
        this[y].indices.filter { x ->
            this[y][x] != 0 && this[y][x] != ink && (clear(x - 1, y) || clear(x + 1, y) || clear(x, y - 1) || clear(x, y + 1))
        }.map { x -> x to y }
    }
}

/** Opaque pixels in no fully opaque 2x2 block: parts of lines thinner than 2 art px. */
internal fun Pixels.hairlines(): List<Pair<Int, Int>> {
    fun on(x: Int, y: Int) = y in indices && x in this[0].indices && this[y][x] != 0
    fun block(x: Int, y: Int) = on(x, y) && on(x + 1, y) && on(x, y + 1) && on(x + 1, y + 1)
    return indices.flatMap { y ->
        this[y].indices.filter { x -> on(x, y) && !block(x, y) && !block(x - 1, y) && !block(x, y - 1) && !block(x - 1, y - 1) }
            .map { x -> x to y }
    }
}

internal fun Pixels.tinted(argb: Int): Pixels = Array(size) { y -> IntArray(this[y].size) { x -> if (this[y][x] != 0) argb else 0 } }

internal fun Pixels.scaled(k: Int): Pixels = Array(size * k) { y -> IntArray(this[0].size * k) { x -> this[y / k][x / k] } }

/** [a] then [b] to its right, top-aligned, [gap] clear pixels apart. */
internal fun sideBySide(a: Pixels, b: Pixels, gap: Int = 4): Pixels =
    Array(maxOf(a.size, b.size)) { y ->
        IntArray(a[0].size + gap + b[0].size) { x ->
            when {
                x < a[0].size -> if (y < a.size) a[y][x] else 0
                x >= a[0].size + gap -> if (y < b.size) b[y][x - a[0].size - gap] else 0
                else -> 0
            }
        }
    }

/** Preview sheets for the controller's eyes, under app/build/art-preview (rewritten by every run). */
internal object ArtPreview {
    val dir = File("build/art-preview")

    /** Draws [cells] (already scaled) in rows of [columns] on [bg], each with its name under it. */
    fun sheet(file: String, cells: List<Pair<String, Pixels>>, bg: Int, columns: Int = 8): File {
        val cw = maxOf(cells.maxOf { it.second[0].size }, 96) + 8
        val ch = cells.maxOf { it.second.size } + 24
        val cols = minOf(columns, cells.size)
        val img = BufferedImage(cw * cols, ch * ((cells.size + cols - 1) / cols), BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        g.color = java.awt.Color(bg, true)
        g.fillRect(0, 0, img.width, img.height)
        val light = ((bg shr 16 and 255) + (bg shr 8 and 255) + (bg and 255)) > 384
        g.color = if (light) java.awt.Color.BLACK else java.awt.Color.WHITE
        cells.forEachIndexed { i, (name, px) ->
            val ox = (i % cols) * cw + 4
            val oy = (i / cols) * ch + 4
            px.forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c != 0) img.setRGB(ox + x, oy + y, c) } }
            g.drawString(name, ox, oy + px.size + 16)
        }
        g.dispose()
        dir.mkdirs()
        return File(dir, file).also { ImageIO.write(img, "png", it) }
    }
}
```

Create `app/src/test/java/app/pokihelp/core/designsystem/art/ArtRasterTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtRasterTest {
    private val r = Color.Red.toArgb()
    private val b = Color.Blue.toArgb()

    @Test fun pixelsReadBackTheGrid() {
        val v = PixelArt.grid("t", listOf("ab.", ".ba"), mapOf('a' to Color.Red, 'b' to Color.Blue))
        val px = v.pixels()
        assertTrue(px.sameAs(arrayOf(intArrayOf(r, b, 0), intArrayOf(0, b, r))))
        assertEquals(setOf(r, b), px.colours())
        assertEquals(listOf(0, 0, 2, 1), px.bounds()!!.toList())
    }

    @Test fun plainUpscaleIsDetected() {
        val p = mapOf('a' to r, 'b' to b)
        assertTrue(charGrid(listOf("aabb", "aabb"), p).isPlainUpscale())
        assertFalse(charGrid(listOf("aabb", "abbb"), p).isPlainUpscale())
    }

    @Test fun unoutlinedFindsFillTouchingClear() {
        val p = mapOf('k' to b, 'h' to r)
        assertEquals(emptyList<Pair<Int, Int>>(), charGrid(listOf(".k.", "khk", ".k."), p).unoutlined(b))
        assertEquals(listOf(2 to 1), charGrid(listOf(".k.", "kh.", ".k."), p).unoutlined(b))
    }

    @Test fun hairlinesFindOnePixelLinesOnly() {
        val p = mapOf('#' to r)
        assertEquals(emptyList<Pair<Int, Int>>(), charGrid(listOf("##.", "##.", "..."), p).hairlines())
        assertEquals(listOf(0 to 0, 1 to 0, 2 to 0), charGrid(listOf("###", "...", "..."), p).hairlines())
    }

    @Test fun cropMirrorAndTranspose() {
        val px = charGrid(listOf("....", ".#..", ".##.", "...."), mapOf('#' to r))
        assertTrue(px.crop().sameAs(arrayOf(intArrayOf(r, 0), intArrayOf(r, r))))
        assertTrue(px.crop().mirrorX().sameAs(arrayOf(intArrayOf(0, r), intArrayOf(r, r))))
        assertTrue(px.crop().flipY().sameAs(arrayOf(intArrayOf(r, r), intArrayOf(r, 0))))
        assertTrue(px.crop().transposed().sameAs(arrayOf(intArrayOf(r, r), intArrayOf(0, r))))
    }
}
```

- [ ] **Step 2: Write the failing engine tests**

In `app/src/test/java/app/pokihelp/core/designsystem/art/PixelArtTest.kt`, replace `allIconsAre16x16WithPaths` with the test below. It keeps every old assertion and now also allows the 32 grid during the batches. Then add the three new tests.

```kotlin
    /** Tasks 2-4 move icons to 32 one batch at a time; Task 5 tightens this to 32 only. */
    @Test fun allIconsAreSquareOnTheirGridWithPaths() {
        assertEquals(41, PixelIcons.all.size)
        PixelIcons.all.forEach { (name, v) ->
            assertTrue("$name grid ${v.viewportWidth}", v.viewportWidth in setOf(16f, 32f))
            assertEquals(name, v.viewportWidth, v.viewportHeight, 0f)
            assertTrue(name, v.root.size >= 1)
        }
    }

    @Test fun iconCentresOnTheGridItIsGiven() {
        val v = PixelArt.icon("t", listOf("##"), PixelArt.ICON_GRID)
        assertEquals(32f, v.viewportWidth, 0f)
        val px = v.pixels()
        assertEquals(listOf(15, 15, 16, 15), px.bounds()!!.toList())
        assertEquals(16f, PixelArt.icon("t", listOf("##")).viewportWidth, 0f) // the default stays 16 until Task 5
    }

    /** Spec ruling 2: the scales the 420dpi check phone (2.625x) uses for the HD grids. */
    @Test fun hdScalesOnTheCheckPhone() {
        assertEquals(1, PixelArt.nearestScale(32, 16f, 2.625f)) // 32px, 12.2dp
        assertEquals(2, PixelArt.nearestScale(32, 24f, 2.625f)) // 64px, 24.4dp
        assertEquals(1, PixelArt.nearestScale(32, 16f, 2f))
        assertEquals(2, PixelArt.nearestScale(32, 16f, 4f))
        assertEquals(2, PixelArt.integerScale(48, 48f, 2.625f)) // empty-state Bitto 96px
        assertEquals(1, PixelArt.integerScale(48, 24f, 2.625f)) // top-bar Bitto 48px
        assertEquals(1, PixelArt.integerScale(32, 16f, 2.625f)) // KO badge glyph 32px
    }

    @Test fun strokeShapeDrawsAnEdgeOfTheGivenWidth() {
        assertEquals(
            listOf("######", "######", "##..##", "##..##", "######", "######"),
            PixelArt.strokeShape(6, 6, 2) { _, _ -> true },
        )
    }
```

In `app/src/test/java/app/pokihelp/core/designsystem/art/GlyphStyleTest.kt`, add:

```kotlin
    @Test fun dilateGrowsByNMinusOne() {
        assertEquals(listOf("###", "###", "###"), PixelIcons.dilate(listOf("#"), 3))
        assertEquals(listOf("###.", "####", "####", ".###"), PixelIcons.dilate(listOf("#.", ".#"), 3))
        assertEquals(PixelIcons.bold(listOf("#.", ".#")), PixelIcons.dilate(listOf("#.", ".#"), 2))
    }
```

- [ ] **Step 3: Run the tests and see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.*"`
Expected: compilation fails on `ICON_GRID`, the third `icon` argument, `strokeShape` and `dilate`.

- [ ] **Step 4: Implement the engine changes**

In `core/designsystem/art/PixelArt.kt`, replace the `icon` function with:

```kotlin
    /** Side of the HD icon grid (spec H2): 32 art px in the same boxes as the old 16. */
    const val ICON_GRID = 32

    /** Single-colour icon: black so callers tint it. Art is centred on a [size] x [size] grid. */
    fun icon(name: String, rows: List<String>, size: Int = 16): ImageVector =
        grid(name, centered(rows, size), mapOf('#' to Color.Black))
```

Add under `outlineShape`:

```kotlin
    /** The pixels of [f] within [stroke] px (Chebyshev) of a clear pixel or the edge: the shape drawn as a [stroke]-px outline. */
    internal fun strokeShape(w: Int, h: Int, stroke: Int, f: (Int, Int) -> Boolean): List<String> =
        shape(w, h) { x, y ->
            fun on(a: Int, b: Int) = a in 0 until w && b in 0 until h && f(a, b)
            on(x, y) && (-stroke..stroke).any { dy -> (-stroke..stroke).any { dx -> !on(x + dx, y + dy) } }
        }
```

Replace `PixelImage` with:

```kotlin
/**
 * Draws [imageVector] at the largest whole-number multiple of its grid (its viewport width, in physical pixels) that
 * fits [targetDp], centred. Pass [tint] to recolour single-colour art.
 */
@Composable
fun PixelImage(
    imageVector: ImageVector,
    targetDp: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val density = LocalDensity.current
    val artPx = imageVector.viewportWidth.toInt()
    val k = PixelArt.integerScale(artPx, targetDp.value, density.density)
    val side = with(density) { (k * artPx).toDp() }
    Box(modifier.size(targetDp), contentAlignment = Alignment.Center) {
        Image(
            painter = rememberVectorPainter(imageVector),
            contentDescription = contentDescription,
            modifier = Modifier.requiredSize(side),
            colorFilter = tint?.let { ColorFilter.tint(it) },
        )
    }
}
```

In `core/designsystem/art/PixelIcons.kt`, replace the `bold` function and its comment with:

```kotlin
    /** n x n dilation: a 1px line drawing becomes n art px thick (n - 1 px wider and taller). */
    internal fun dilate(rows: List<String>, n: Int): List<String> {
        val h = rows.size; val w = rows[0].length
        fun on(x: Int, y: Int) = y in 0 until h && x in 0 until w && rows[y][x] == '#'
        return List(h + n - 1) { y ->
            String(CharArray(w + n - 1) { x -> if ((0 until n).any { dy -> (0 until n).any { dx -> on(x - dx, y - dy) } }) '#' else '.' })
        }
    }

    /** 2x2 dilation, the 16-grid stroke (removed in Task 5). */
    internal fun bold(rows: List<String>): List<String> = dilate(rows, 2)
```

Drop the `artPx` argument at every `PixelImage` call. Each edit removes exactly one argument:

| File:line | Before | After |
|---|---|---|
| `components/EmptyState.kt:64` | `pose.art, artPx = 24, targetDp = Dense.emptyArt,` | `pose.art, targetDp = Dense.emptyArt,` |
| `components/KoVerdictBadge.kt:74` | `PixelImage(icon, 16, 16.dp, null, tint = fg)` | `PixelImage(icon, 16.dp, null, tint = fg)` |
| `components/ThreatMatrixCell.kt:49` | `PixelImage(icon, 16, 16.dp, null, tint = fg)` | `PixelImage(icon, 16.dp, null, tint = fg)` |
| `components/SpriteSlot.kt:93` | `PixelImage(SpriteSlotArt.silhouette, 24, size * 0.5f, null, ...)` | `PixelImage(SpriteSlotArt.silhouette, size * 0.5f, null, ...)` |
| `components/VoxelIcon.kt:13` | `PixelImage(icon, artPx = 24, targetDp = size, ...)` | `PixelImage(icon, targetDp = size, ...)` |
| `ui/PokiHelpAppUi.kt:493` | `PixelImage(Bitto.idle, 24, 24.dp, null, ...)` | `PixelImage(Bitto.idle, 24.dp, null, ...)` |
| `art/PixelArtPreview.kt:26-27` | `PixelImage(v, 16, 16.dp, ...)`, `PixelImage(v, 16, 32.dp, ...)` | `PixelImage(v, 16.dp, ...)`, `PixelImage(v, 32.dp, ...)` |
| `art/PixelArtPreview.kt:32` | `PixelImage(it, 24, 72.dp, null)` | `PixelImage(it, 72.dp, null)` |
| `art/PixelArtPreview.kt:35` | `PixelImage(SpriteSlotArt.silhouette, 24, 48.dp, ...)` | `PixelImage(SpriteSlotArt.silhouette, 48.dp, ...)` |
| `art/PixelArtPreview.kt:38-39` | `SpriteSlotArt.pedestal(...),` / `it.width, it.width.dp, null,` | `SpriteSlotArt.pedestal(...),` / `it.width.dp, null,` |
| debug `DesignGalleryActivity.kt:168` | `PixelImage(icon, 16, 32.dp, n, ...)` | `PixelImage(icon, 32.dp, n, ...)` |
| debug `DesignGalleryActivity.kt:246` | `PixelImage(v, 16, 16.dp, ...)` and `PixelImage(v, 16, 32.dp, ...)` | `PixelImage(v, 16.dp, ...)` and `PixelImage(v, 32.dp, ...)` |
| debug `DesignGalleryActivity.kt:256` | `PixelImage(v, 24, 48.dp, n)` | `PixelImage(v, 48.dp, n)` |
| debug `DesignGalleryActivity.kt:263` | `PixelImage(v, 24, 72.dp, n)` | `PixelImage(v, 72.dp, n)` |
| debug `DesignGalleryActivity.kt:269` | `PixelImage(SpriteSlotArt.silhouette, 24, 72.dp, ...)` | `PixelImage(SpriteSlotArt.silhouette, 72.dp, ...)` |
| debug `DesignGalleryActivity.kt:271` | `PixelImage(SpriteSlotArt.pedestal(...), it.width, (it.width * 2).dp, it.name)` | `PixelImage(SpriteSlotArt.pedestal(...), (it.width * 2).dp, it.name)` |

Then confirm none are left: `grep -rnE "PixelImage\([^)]*, (16|24|it\.width), " app/src` prints nothing.

- [ ] **Step 5: Write the preview sheets**

Create `app/src/test/java/app/pokihelp/core/designsystem/art/ArtPreviewTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiLightColors
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writes the art preview sheets under app/build/art-preview for the controller to review (spec ruling 14). */
class ArtPreviewTest {
    private val themes = listOf(
        Triple("light", PokiLightColors.background.toArgb(), PokiLightColors.onSurface.toArgb()),
        Triple("dark", PokiDarkColors.background.toArgb(), PokiDarkColors.onSurface.toArgb()),
    )

    /** Single-colour glyphs tinted the way the app tints them; coloured glyphs as drawn. */
    private fun icon(v: ImageVector, ink: Int): Pixels = v.pixels().let { if (PixelIcons.isColoured(v)) it else it.tinted(ink) }

    @Test fun iconSheets() {
        for ((name, bg, ink) in themes) {
            assertTrue(ArtPreview.sheet("icons-$name-x4.png", PixelIcons.all.map { (n, v) -> n to icon(v, ink).scaled(4) }, bg).exists())
        }
        // What the 420dpi check phone draws: a 16dp glyph box, then a 24dp button glyph, at PixelIcon's whole-number scales.
        val (_, bg, ink) = themes[0]
        val device = PixelIcons.all.map { (n, v) ->
            val grid = v.viewportWidth.toInt()
            val px = icon(v, ink)
            n to sideBySide(px.scaled(PixelArt.nearestScale(grid, 16f, 2.625f)), px.scaled(PixelArt.nearestScale(grid, 24f, 2.625f)))
        }
        assertTrue(ArtPreview.sheet("icons-device-420dpi.png", device, bg).exists())
    }

    @Test fun bittoSheets() {
        val frames = BittoPose.entries.map { it.name to it.art } +
            listOf("IdleBlink" to Bitto.idleBlink, "ThinkingBlink" to Bitto.thinkingBlink, "SearchingBlink" to Bitto.searchingBlink)
        for ((name, bg, _) in themes) {
            assertTrue(ArtPreview.sheet("bitto-$name-x4.png", frames.map { (n, v) -> n to v.pixels().scaled(4) }, bg, columns = 7).exists())
        }
        // The empty-state box (48dp) and the top-bar box (24dp) on the 420dpi check phone, at PixelImage's fit scale.
        val (_, bg, _) = themes[0]
        val device = frames.map { (n, v) ->
            val grid = v.viewportWidth.toInt()
            n to sideBySide(v.pixels().scaled(PixelArt.integerScale(grid, 48f, 2.625f)), v.pixels().scaled(PixelArt.integerScale(grid, 24f, 2.625f)))
        }
        assertTrue(ArtPreview.sheet("bitto-device-420dpi.png", device, bg, columns = 7).exists())
    }
}
```

- [ ] **Step 6: Run everything**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures (the 593 existing tests plus the new ones; the debug gallery compiles with the new `PixelImage` calls).

- [ ] **Step 7: Preview**

Open `app/build/art-preview/icons-light-x4.png`, `icons-dark-x4.png`, `icons-device-420dpi.png`, `bitto-light-x4.png` and `bitto-device-420dpi.png`. They show today's art, which is the "before" for the batches. Copy the folder to `app/build/art-preview-before/` so later tasks can compare against it: `cp -r app/build/art-preview app/build/art-preview-before`.

- [ ] **Step 8: Commit**

```bash
git add -A app/src docs
git commit -m "Prepare the art engine for the HD grids: 32-grid icons, stroke helpers, PixelImage reads its grid, and art preview sheets

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: HD coloured glyphs (10): starFilled, calc, compare, swap, refresh, copy, cross, plus, minus, info

**Files:**
- Modify: `core/designsystem/art/PixelIcons.kt` (`colourise`, the 10 glyphs, new private helpers `inPolygon`, `starMask`, `arrow`)
- Modify: `core/designsystem/art/VoxelIcons.kt` (`private val CRM` → `internal val CRM`)
- Create: test `core/designsystem/art/HdIconsTest.kt`
- Modify: test `core/designsystem/art/GlyphStyleTest.kt` (`colouriseOutlinesTheMaskInInk`)

**Interfaces:**
- Consumes: Task 1's `PixelArt.ICON_GRID`, `PixelArt.centered`, and the test helpers (`pixels`, `bounds`, `colours`, `unoutlined`, `isPlainUpscale`, `crop`, `mirrorX`, `flipY`, `sameAs`).
- Produces:
  - `PixelIcons.colourise(mask: List<String>, h: Color, m: Color, l: Color, ink: Color = VoxelIcons.INK): Pair<List<String>, Map<Char, Color>>`, now on the 32 grid and lit from the top left
  - private `inPolygon(pts: List<Pair<Double, Double>>, x: Double, y: Double): Boolean`, `starMask(size: Int): (Int, Int) -> Boolean` and `arrow(w: Int, h: Int, shaft: Int, head: Int, both: Boolean = false): (Int, Int) -> Boolean` in `PixelIcons` (Task 4 reuses `starMask` and `inPolygon`)
  - test `HdIconsTest` with private `checkGrid(name): Pixels`, `checkColoured(name, ramp)`, `checkUtility(name)`, `assertMirrored(name)` and `assertFlippedY(name)` (Tasks 3–5 add tests to this class)

Art direction for this batch: every coloured glyph is a solid mask (strokes ≥ 4 px, content ≤ 28×28) that `colourise` lights from the top left (light top and left edges, dark bottom and right edges, mid inside) and outlines in 1px `INK`. The concepts stay the same: gold star, gold calculator, two blue opposing arrows, blue up-and-down arrow, green circular arrow, two purple sheets, red X, green plus, red minus, blue "i" disc.

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/designsystem/art/HdIconsTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** HD spec H2 §1: every redrawn icon is 32x32 with a 1px clear margin and is finer than a plain 2x upscale. */
class HdIconsTest {
    private val ink = VoxelIcons.INK.toArgb()

    private fun checkGrid(name: String): Pixels {
        val v = PixelIcons.all.getValue(name)
        assertEquals(name, 32f, v.viewportWidth, 0f)
        assertEquals(name, 32f, v.viewportHeight, 0f)
        val px = v.pixels()
        val b = px.bounds() ?: throw AssertionError("$name is empty")
        assertTrue("$name keeps a 1px clear margin: ${b.toList()}", b[0] >= 1 && b[1] >= 1 && b[2] <= 30 && b[3] <= 30)
        assertFalse("$name is a plain 2x upscale", px.isPlainUpscale())
        return px
    }

    /** Spec ruling 5: ink outline, all three tones of its ramp, no fill touching the outside. */
    private fun checkColoured(name: String, ramp: VoxelIcons.Ramp) {
        val px = checkGrid(name)
        assertTrue(name, PixelIcons.isColoured(PixelIcons.all.getValue(name)))
        assertTrue("$name: ink and all three tones", px.colours().containsAll(listOf(ink, ramp.h.toArgb(), ramp.m.toArgb(), ramp.l.toArgb())))
        assertEquals("$name: fill outside the ink outline", emptyList<Pair<Int, Int>>(), px.unoutlined(ink))
    }

    /** Spec ruling 4: one colour (tinted by callers), strokes of at least 2 art px apart from pointed tips. */
    private fun checkUtility(name: String) {
        val px = checkGrid(name)
        assertFalse(name, PixelIcons.isColoured(PixelIcons.all.getValue(name)))
        assertEquals("$name is one colour", 1, px.colours().size)
        val thin = px.hairlines()
        assertTrue("$name: ${thin.size} hairline pixels $thin", thin.size <= 8)
    }

    private fun assertMirrored(name: String) {
        val px = PixelIcons.all.getValue(name).pixels().crop()
        assertTrue("$name is not left-right symmetric", px.sameAs(px.mirrorX()))
    }

    private fun assertFlippedY(name: String) {
        val px = PixelIcons.all.getValue(name).pixels().crop()
        assertTrue("$name is not top-bottom symmetric", px.sameAs(px.flipY()))
    }

    @Test fun colouredGlyphsAreHd() {
        mapOf(
            "starFilled" to VoxelIcons.GOLD, "calc" to VoxelIcons.GOLD, "compare" to VoxelIcons.BLUE, "swap" to VoxelIcons.BLUE,
            "refresh" to VoxelIcons.GREEN, "copy" to VoxelIcons.PURPLE, "cross" to VoxelIcons.RED, "plus" to VoxelIcons.GREEN,
            "minus" to VoxelIcons.RED, "info" to VoxelIcons.BLUE,
        ).forEach { (n, r) -> checkColoured(n, r) }
        listOf("starFilled", "swap", "cross", "plus", "minus", "info").forEach(::assertMirrored)
        listOf("swap", "cross", "plus", "minus").forEach(::assertFlippedY)
    }
}
```

`checkUtility` is unused until Task 3. Kotlin only warns about it.

In `GlyphStyleTest.kt`, replace `colouriseOutlinesTheMaskInInk` with:

```kotlin
    /** Spec ruling 5: lit from the top left on the 32 grid, ink around. */
    @Test fun colouriseOutlinesTheMaskInInk() {
        val (rows, palette) = PixelIcons.colourise(List(4) { "####" }, VoxelIcons.GOLD.h, VoxelIcons.GOLD.m, VoxelIcons.GOLD.l)
        assertEquals(32, rows.size)
        assertEquals(32, rows[0].length)
        // A 4x4 mask centred at 14..17: light top row and left column, dark bottom row and right column, mid inside.
        assertEquals(".kkkk.", rows[13].substring(13, 19))
        assertEquals("khhhhk", rows[14].substring(13, 19))
        assertEquals("khmmlk", rows[15].substring(13, 19))
        assertEquals("khmmlk", rows[16].substring(13, 19))
        assertEquals("khlllk", rows[17].substring(13, 19))
        assertEquals(".kkkk.", rows[18].substring(13, 19))
        assertEquals(VoxelIcons.INK, palette['k'])
    }
```

- [ ] **Step 2: Run the tests and see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.*"`
Expected: FAIL. `colouredGlyphsAreHd` fails on "starFilled 32f expected 16f", and `colouriseOutlinesTheMaskInInk` fails on `rows.size` 16.

- [ ] **Step 3: Implement**

In `VoxelIcons.kt`, change `private val CRM` to `internal val CRM` (the line also declares `CRT` and `CRL`; change only `CRM`).

In `PixelIcons.kt`, replace `colourise` with:

```kotlin
    /**
     * Mask (content at most 28x28, strokes at least 4 px) centred on the 32 grid and lit from the top left: a mask pixel is
     * light when the pixel above or to its left is clear, else dark when the pixel below or to its right is clear, else mid.
     * Every clear pixel touching the mask side-on becomes ink, so the glyph reads on any background (spec ruling 5).
     */
    internal fun colourise(mask: List<String>, h: Color, m: Color, l: Color, ink: Color = VoxelIcons.INK): Pair<List<String>, Map<Char, Color>> {
        val n = PixelArt.ICON_GRID
        require(mask.size <= n - 2 && mask[0].length <= n - 2) { "mask must leave room for the outline" }
        val g = PixelArt.centered(mask, n)
        fun on(x: Int, y: Int) = y in 0 until n && x in 0 until n && g[y][x] == '#'
        val rows = List(n) { y ->
            String(CharArray(n) { x ->
                when {
                    on(x, y) -> if (!on(x, y - 1) || !on(x - 1, y)) 'h' else if (!on(x, y + 1) || !on(x + 1, y)) 'l' else 'm'
                    on(x - 1, y) || on(x + 1, y) || on(x, y - 1) || on(x, y + 1) -> 'k'
                    else -> '.'
                }
            })
        }
        return rows to mapOf('k' to ink, 'h' to h, 'm' to m, 'l' to l)
    }
```

Add these private helpers below `ring` (imports: `kotlin.math.PI`, `kotlin.math.atan2`, `kotlin.math.cos`, `kotlin.math.sin`):

```kotlin
    /** Even-odd test of the point ([x], [y]) against a closed polygon. */
    private fun inPolygon(pts: List<Pair<Double, Double>>, x: Double, y: Double): Boolean {
        var inside = false
        var j = pts.lastIndex
        for (i in pts.indices) {
            val (xi, yi) = pts[i]; val (xj, yj) = pts[j]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
            j = i
        }
        return inside
    }

    /** Five-point star filling a [size] square (pixel centres), point up, symmetric about its vertical centre line. */
    private fun starMask(size: Int): (Int, Int) -> Boolean {
        val c = (size - 1) / 2.0
        val outer = size / 2.0
        val inner = outer * 0.42 // tune
        val pts = List(10) { i ->
            val r = if (i % 2 == 0) outer else inner
            val a = -PI / 2 + i * PI / 5
            (c + r * cos(a)) to (c + 0.06 * size + r * sin(a)) // tune: drops the star so its feet reach the bottom
        }
        return { x, y -> inPolygon(pts, x.toDouble(), y.toDouble()) }
    }

    /** Arrow along x on a [w] x [h] box pointing right (both ways when [both]): a [shaft]-px shaft and heads [head] px long. */
    private fun arrow(w: Int, h: Int, shaft: Int, head: Int, both: Boolean = false): (Int, Int) -> Boolean = { x, y ->
        val d = if (both) minOf(x, w - 1 - x) else w - 1 - x // distance from the nearest tip
        abs(y - (h - 1) / 2.0) < if (d >= head) shaft / 2.0 else (d + 1) * h / (2.0 * head)
    }
```

Replace the 10 coloured glyphs with:

```kotlin
    val starFilled by lazy { c("star-filled", shape(28, 28, starMask(28)), VoxelIcons.GOLD) }

    /** Gold calculator: dark screen with a readout, a 3x3 block of 4px cream keys (the last one red), ink outline. */
    val calc by lazy {
        val (rows, palette) = colourise(List(28) { "#".repeat(20) }, VoxelIcons.GOLD.h, VoxelIcons.GOLD.m, VoxelIcons.GOLD.l)
        // Body spans x 6..25, y 2..29 on the 32 grid. Keys: 4px with 2px gaps from (8, 12); each key's bottom row is its shade.
        val detail = rows.mapIndexed { y, row ->
            String(CharArray(32) { x ->
                val kx = x - 8; val ky = y - 12
                when {
                    y in 4..9 && x in 8..23 -> if (y == 7 && x in 16..22) 'w' else 's'
                    kx in 0..15 && ky in 0..15 && kx % 6 < 4 && ky % 6 < 4 -> {
                        val red = kx >= 12 && ky >= 12
                        if (ky % 6 == 3) (if (red) 'R' else 'v') else (if (red) 'r' else 'w')
                    }
                    else -> row[x]
                }
            })
        }
        PixelArt.grid(
            "calc", detail,
            palette + mapOf('s' to Color(0xFF1C2A2A), 'w' to VoxelIcons.CRT, 'v' to VoxelIcons.CRM, 'r' to VoxelIcons.RED.m, 'R' to VoxelIcons.RED.l),
        )
    }

    /** Two blue arrows: the top one points right, the bottom one left, with a 2px gap so each keeps its ink outline. */
    val compare by lazy {
        val a = arrow(28, 12, 4, 10) // tune: head length
        c("compare", shape(28, 26) { x, y -> when { y < 12 -> a(x, y); y >= 14 -> a(27 - x, y - 14); else -> false } }, VoxelIcons.BLUE)
    }

    /** Blue up-and-down arrow. */
    val swap by lazy {
        val a = arrow(28, 14, 4, 9, both = true)
        c("swap", shape(14, 28) { x, y -> a(y, x) }, VoxelIcons.BLUE)
    }

    /** Green clockwise circular arrow: a 4px ring open at the top right, its head at the open end pointing clockwise. */
    val refresh by lazy {
        val o = 14.5 // ring centre (not `c`, which would hide the glyph helper)
        val a = Math.toRadians(-75.0) // tune: where the ring ends
        fun at(r: Double, t: Double = 0.0) = (o + r * cos(a) - t * sin(a)) to (o + r * sin(a) + t * cos(a))
        val head = listOf(at(5.5), at(14.5), at(10.0, 8.0))
        c("refresh", shape(30, 30) { x, y ->
            val deg = Math.toDegrees(atan2(y - o, x - o))
            (hypot(x - o, y - o) in 8.0..12.0 && deg !in -75.0..-15.0) || inPolygon(head, x.toDouble(), y.toDouble())
        }, VoxelIcons.GREEN)
    }

    /** Two purple sheets: a solid front sheet and a 4px frame of the sheet behind, 2px clear between them. */
    val copy by lazy {
        c("copy", shape(26, 28) { x, y ->
            val front = x in 0..17 && y in 8..27
            val back = x in 8..25 && y in 0..19 && (x <= 11 || y <= 3 || x >= 22 || y >= 16)
            front || (back && !(x <= 19 && y >= 6))
        }, VoxelIcons.PURPLE)
    }

    val cross by lazy { c("cross", shape(24, 24) { x, y -> abs(x - y) <= 2 || abs(x + y - 23) <= 2 }, VoxelIcons.RED) }
    val plus by lazy { c("plus", shape(26, 26) { x, y -> x in 10..15 || y in 10..15 }, VoxelIcons.GREEN) }
    val minus by lazy { c("minus", List(6) { "#".repeat(26) }, VoxelIcons.RED) }

    /** Blue disc with a cream "i" (4px dot and stem), ink outline. */
    val info by lazy {
        val disc = ring(28, 13.9, -1.0)
        val (rows, palette) = colourise(shape(28, 28) { x, y -> disc(x, y) }, VoxelIcons.BLUE.h, VoxelIcons.BLUE.m, VoxelIcons.BLUE.l)
        // The disc spans 2..29 (centre 15.5).
        val detail = rows.mapIndexed { y, row -> String(CharArray(32) { x -> if (x in 14..17 && (y in 7..10 || y in 13..24)) 'w' else row[x] }) }
        PixelArt.grid("info", detail, palette + ('w' to VoxelIcons.CRT))
    }
```

- [ ] **Step 4: Run the tests and make them pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.*"`
Expected: PASS. If a symmetry or tone check fails, tune only the marked numbers (for example `inner` in `starMask` when a float edge breaks the mirror). Then run the full suite: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`, which must stay green.

- [ ] **Step 5: Preview**

Run `--tests "app.pokihelp.core.designsystem.art.ArtPreviewTest"`, then open `app/build/art-preview/icons-light-x4.png`, `icons-dark-x4.png` and `icons-device-420dpi.png`. Compare with `app/build/art-preview-before/`. Each of the 10 must read as the same concept. Check that the top-left light shows, that the ink outline is unbroken, and that the calc keys read as a 3×3 keypad with a red key.

- [ ] **Step 6: Commit**

```bash
git add -A app/src
git commit -m "Redraw the ten coloured glyphs on the 32 grid, lit from the top left with a 1px ink outline

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: HD chrome glyphs (10): home, dex, teams, meta, search, settings, back, chevronDown, chevronRight, chevronUp

**Files:**
- Modify: `core/designsystem/art/PixelIcons.kt` (new private helpers `u`, `u3`, `chevronSkeleton`; the 10 glyphs)
- Modify: test `core/designsystem/art/HdIconsTest.kt` (add `chromeGlyphsAreHd`, `chevronsShareOneShape`)

**Interfaces:**
- Consumes: Task 1's `PixelArt.icon(name, rows, size)`, `PixelArt.ICON_GRID`, `dilate`, `transpose`, `shape`; Task 2's `HdIconsTest` helpers.
- Produces: private `u(name: String, rows: List<String>): ImageVector` (32-grid single colour) and `u3(name: String, skeleton: List<String>): ImageVector` (a 1px skeleton stroked 3 art px) in `PixelIcons`. Tasks 4–5 use both.

Art direction for this batch: single colour, tinted by callers. Main strokes are 3 art px (`u3` dilates a 1px skeleton by 3), solid parts are drawn with `u`, and every gap between strokes is at least 2 px so it still reads at 1 physical pixel per art pixel. The concepts are unchanged:
- `home`: a house with a pitched roof and a door;
- `dex`: a device with a screen and two keys;
- `teams`: four hollow squares;
- `meta`: three rising bars on a baseline;
- `search`: a magnifier, handle to the bottom right;
- `settings`: three slider rails with knobs;
- `back`: a left arrow;
- the chevrons: one V, rotated.

- [ ] **Step 1: Write the failing tests**

Add to `HdIconsTest`:

```kotlin
    @Test fun chromeGlyphsAreHd() {
        listOf("home", "dex", "teams", "meta", "search", "settings", "back", "chevronDown", "chevronRight", "chevronUp").forEach(::checkUtility)
        listOf("home", "dex", "teams", "chevronDown", "chevronUp").forEach(::assertMirrored)
        listOf("back", "chevronRight").forEach(::assertFlippedY)
    }

    /** Up is down flipped, right is down turned on its side: one chevron. */
    @Test fun chevronsShareOneShape() {
        val down = PixelIcons.chevronDown.pixels().crop()
        assertTrue(PixelIcons.chevronUp.pixels().crop().sameAs(down.flipY()))
        assertTrue(PixelIcons.chevronRight.pixels().crop().sameAs(down.transposed()))
    }
```

- [ ] **Step 2: Run and see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.HdIconsTest"`
Expected: FAIL with "home 32f expected 16f".

- [ ] **Step 3: Implement**

Add the helpers next to `i` and `b` in `PixelIcons.kt`:

```kotlin
    /** HD utility glyph: single colour on the 32 grid (spec H2 §1). */
    private fun u(name: String, rows: List<String>): ImageVector = PixelArt.icon(name, rows, PixelArt.ICON_GRID)

    /** HD utility glyph from a 1px skeleton, stroked 3 art px (spec ruling 4). */
    private fun u3(name: String, skeleton: List<String>): ImageVector = u(name, dilate(skeleton, 3))

    /** 1px V, 22 wide and 11 tall with a flat 2px bottom: mirror-exact. */
    private val chevronSkeleton by lazy { shape(22, 11) { x, y -> (x <= 10 && y == x) || (x >= 11 && y == 21 - x) } }
```

Replace the 10 glyphs:

```kotlin
    /** House: pitched roof, two walls, a floor with a 3px door gap and a door frame. */
    val home by lazy {
        u3("home", shape(25, 24) { x, y ->
            val roof = x + y == 12 || x - y == 12
            val walls = (x == 3 || x == 21) && y in 9..23
            val floor = y == 23 && x in 3..21 && x !in 10..14
            val door = ((x == 9 || x == 15) && y in 16..23) || (y == 16 && x in 9..15)
            roof || walls || floor || door
        })
    }

    /** Device: frame, screen and two keys, with 2px clear gaps between them. */
    val dex by lazy {
        u3("dex", shape(21, 26) { x, y ->
            val frame = ((x == 0 || x == 20) && y in 0..25) || ((y == 0 || y == 25) && x in 0..20)
            val screen = ((x == 5 || x == 15) && y in 5..13) || ((y == 5 || y == 13) && x in 5..15)
            val keys = y == 20 && (x in 5..7 || x in 13..15)
            frame || screen || keys
        })
    }

    /** Four hollow squares, 2px apart. */
    val teams by lazy {
        u3("teams", shape(26, 26) { x, y ->
            val cx = x % 15; val cy = y % 15
            cx <= 10 && cy <= 10 && (cx == 0 || cx == 10 || cy == 0 || cy == 10)
        })
    }

    /** Three rising bars on a baseline, 2px clear above the baseline. */
    val meta by lazy {
        u3("meta", shape(25, 25) { x, y ->
            y == 24 || (y <= 19 && ((x in 2..3 && y >= 14) || (x in 10..11 && y >= 7) || x in 18..19))
        })
    }

    /** Magnifier: a 3px lens ring and a 5px handle to the bottom right. */
    val search by lazy {
        val lens = ring(21, 10.4, 7.4) // tune: radii
        u("search", shape(29, 29) { x, y -> lens(x, y) || (x in 16..27 && y in 16..27 && abs(x - y) <= 2) })
    }

    /** Three 3px slider rails, each with a 7x7 knob at a different place. */
    val settings by lazy {
        u("settings", shape(28, 28) { x, y ->
            val knobX = listOf(7, 20, 12)[y / 10]
            y % 10 in 3..5 || (y % 10 in 1..7 && abs(x - knobX) <= 3)
        })
    }

    /** Left arrow: a shaft and two head strokes meeting at the tip. */
    val back by lazy { u3("back", shape(25, 19) { x, y -> y == 9 || x + y == 9 || x - y == -9 }) }

    val chevronDown by lazy { u3("chevron-down", chevronSkeleton) }
    val chevronRight by lazy { u3("chevron-right", transpose(chevronSkeleton)) }
    val chevronUp by lazy { u3("chevron-up", chevronSkeleton.reversed()) }
```

- [ ] **Step 4: Run and make them pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.*"`
Expected: PASS (tune only the marked radii if `search` shows hairlines). Then run the full suite: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`, which must be green.

- [ ] **Step 5: Preview**

Run `ArtPreviewTest` and open `icons-light-x4.png`, `icons-dark-x4.png` and `icons-device-420dpi.png`. At the 16dp device size (32px), check that the house, device, four squares, bars, magnifier, sliders and arrows all read, and that no gap closes up.

- [ ] **Step 6: Commit**

```bash
git add -A app/src
git commit -m "Redraw the chrome glyphs (home, dex, teams, meta, search, settings, back, chevrons) on the 32 grid with 3px strokes

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: HD status glyphs (10): star, physical, special, status, check, warn, sparkle, bolt, flame, shield

**Files:**
- Modify: `core/designsystem/art/PixelIcons.kt` (the 10 glyphs)
- Modify: test `core/designsystem/art/HdIconsTest.kt` (add `statusGlyphsAreHd`, `starOutlineMatchesTheFilledStar`)

**Interfaces:**
- Consumes: Task 1's `strokeShape`; Task 2's `starMask` and `inPolygon`; Task 3's `u` and `u3`.
- Produces: nothing new.

Art direction for this batch: single colour, main strokes 3 px. Pointed tips (star, bolt, sparkle, flame) may thin to 1px at the very end (at most 8 such pixels). These glyphs carry status meaning next to words, so silhouettes must stay distinct at 32px:
- `star`: the outline of the same star as `starFilled`;
- `physical`: an eight-ray burst around a solid core;
- `special`: a ring around a dot;
- `status`: a ring with its right half-disc filled;
- `check`: a tick;
- `warn`: a triangle with a 2px "!";
- `sparkle`: a four-point twinkle;
- `bolt`: a solid zig-zag bolt;
- `flame`: a solid flame;
- `shield`: a shield outline.

`flame` is a procedural teardrop. It is widest low down and has a rounded base, its tip leans right, and a clear inner tongue makes it read as a flame when tinted. If the preview reads as a blob, tune the marked numbers. You may also add a small lick on the left at rows 8–12, the way today's `flame` rows have one.

- [ ] **Step 1: Write the failing tests**

Add to `HdIconsTest`:

```kotlin
    @Test fun statusGlyphsAreHd() {
        listOf("star", "physical", "special", "status", "check", "warn", "sparkle", "bolt", "flame", "shield").forEach(::checkUtility)
        listOf("star", "physical", "special", "warn", "sparkle", "shield").forEach(::assertMirrored)
        listOf("physical", "special", "status", "sparkle").forEach(::assertFlippedY)
    }

    /** The outline star traces the filled star: same bounding box, and every outline pixel is inside the filled star. */
    @Test fun starOutlineMatchesTheFilledStar() {
        val outline = PixelIcons.star.pixels()
        val filled = PixelIcons.starFilled.pixels()
        val ink = VoxelIcons.INK.toArgb()
        val inside = filled.indices.flatMap { y -> filled[y].indices.filter { x -> filled[y][x] != 0 && filled[y][x] != ink }.map { x -> x to y } }.toSet()
        val drawn = outline.indices.flatMap { y -> outline[y].indices.filter { x -> outline[y][x] != 0 }.map { x -> x to y } }
        assertTrue("star outline leaves the filled star", drawn.all { it in inside })
    }
```

- [ ] **Step 2: Run and see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.HdIconsTest"`
Expected: FAIL with "star 32f expected 16f".

- [ ] **Step 3: Implement**

Replace the 10 glyphs:

```kotlin
    val star by lazy { u("star", PixelArt.strokeShape(28, 28, 3, starMask(28))) }

    /** Eight 3px rays around a solid core. */
    val physical by lazy {
        u("physical", shape(28, 28) { x, y ->
            val dx = x - 13.5; val dy = y - 13.5; val r = hypot(dx, dy)
            val off = (Math.toDegrees(atan2(dy, dx)) + 360.0) % 45.0 // angle from the nearest ray, every 45 degrees from 0
            r <= 5.0 || (r <= 13.9 && r * sin(Math.toRadians(minOf(off, 45.0 - off))) <= 1.6) // tune: core, ray half-width
        })
    }

    val special by lazy { u("special", shape(28, 28) { x, y -> hypot(x - 13.5, y - 13.5).let { it in 10.5..13.9 || it <= 4.6 } }) }

    val status by lazy {
        u("status", shape(28, 28) { x, y -> hypot(x - 13.5, y - 13.5).let { it in 10.5..13.9 || (it <= 7.0 && x >= 14) } })
    }

    val check by lazy { u3("check", shape(25, 17) { x, y -> (x in 0..8 && y == x + 8) || (x in 8..24 && y == 24 - x) }) }

    /** Triangle outline with a 2px "!". */
    val warn by lazy {
        u("warn", shape(28, 26) { x, y ->
            val half = (y + 1) * 14.0 / 26
            val edge = abs(x - 13.5) <= half && !(abs(x - 13.5) <= half - 3.6 && y in 5..22) // tune: 3.6 side weight
            edge || (x in 13..14 && (y in 11..18 || y in 21..22))
        })
    }

    /** Four-point twinkle with 2px points. */
    val sparkle by lazy {
        u("sparkle", shape(28, 28) { x, y ->
            val s = sqrt(abs(x - 13.5)) + sqrt(abs(y - 13.5))
            s <= 3.4 || (s <= 3.75 && (x in 13..14 || y in 13..14)) // tune: body and point length
        })
    }

    val bolt by lazy {
        val pts = listOf(16.0 to 0.0, 4.0 to 15.0, 12.0 to 15.0, 8.0 to 27.0, 24.0 to 11.0, 15.5 to 11.0, 21.0 to 0.0) // tune
        u("bolt", shape(28, 28) { x, y -> inPolygon(pts, x.toDouble(), y.toDouble()) })
    }

    /** Teardrop flame, tip leaning right, with a clear inner tongue. */
    val flame by lazy {
        u("flame", shape(24, 28) { x, y ->
            val t = (y + 1) / 28.0 // 0 at the tip, 1 at the base
            val cx = 11.5 + (1 - t) * 4.0 // tune: tip lean
            val half = 10.5 * sin(PI * t.pow(1.94)) // tune: widest near t = 0.7, rounded base
            val tongue = y in 15..24 && abs(x - 11.5) <= 3.0 * sin(PI * (y - 14) / 11.0) // tune: tongue size
            abs(x - cx) <= half && !tongue
        })
    }

    val shield by lazy {
        val pts = listOf(1.0 to 1.0, 26.0 to 1.0, 26.0 to 14.0, 13.5 to 27.0, 1.0 to 14.0)
        u("shield", PixelArt.strokeShape(28, 28, 3) { x, y -> inPolygon(pts, x.toDouble(), y.toDouble()) })
    }
```

- [ ] **Step 4: Run and make them pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.*"`, then the full `testDebugUnitTest assembleDebug`.
Expected: PASS and green. Tune only the marked numbers, or the flame rows.

- [ ] **Step 5: Preview**

Run `ArtPreviewTest` and open the three icon sheets. Physical, special and status sit side by side in move rows, so check that they stay clearly different at the 16dp device size. The star outline must read as hollow, and warn's "!" must read.

- [ ] **Step 6: Commit**

```bash
git add -A app/src
git commit -m "Redraw the status glyphs (star, move categories, check, warn, sparkle, bolt, flame, shield) on the 32 grid

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: HD object glyphs (11): gift, download, eyeOff, user, news, trophy, cloudOff, calendar, card, clock, bars, and grid cleanup

**Files:**
- Modify: `core/designsystem/art/PixelIcons.kt` (the 11 glyphs; delete `i`, `b`, `bold`; doc header)
- Modify: `core/designsystem/art/PixelArt.kt` (`icon` default `size = ICON_GRID`)
- Modify: test `core/designsystem/art/HdIconsTest.kt` (add `objectGlyphsAreHd`), `PixelArtTest.kt` (tighten the grid test), `GlyphStyleTest.kt` (`bold` test now on `dilate`)

**Interfaces:**
- Consumes: Tasks 1–4 helpers.
- Produces: `PixelArt.icon(name, rows, size: Int = ICON_GRID)`. All 41 icons are now 32×32.

Art direction for this batch: single colour, 3px strokes, 2px minimum gaps. The concepts are unchanged:
- `gift`: a box with a lid, ribbon and a two-loop bow;
- `download`: an arrow down into a tray;
- `eyeOff`: an eye with a pupil, crossed by a slash with clear space around it;
- `user`: a head ring over shoulders;
- `news`: a page with a headline and two columns of lines;
- `trophy`: a cup with handles, stem and base;
- `cloudOff`: a cloud outline crossed by a slash;
- `calendar`: a page with a header band, two ring tabs and a grid of day squares;
- `card`: an ID card with a photo box and lines;
- `clock`: a ring with two hands;
- `bars`: four bars getting shorter.

- [ ] **Step 1: Write the failing tests**

Add to `HdIconsTest`:

```kotlin
    @Test fun objectGlyphsAreHd() {
        listOf("gift", "download", "eyeOff", "user", "news", "trophy", "cloudOff", "calendar", "card", "clock", "bars").forEach(::checkUtility)
        listOf("gift", "download", "user", "news", "trophy").forEach(::assertMirrored)
    }
```

In `PixelArtTest.kt`, replace `allIconsAreSquareOnTheirGridWithPaths` with:

```kotlin
    @Test fun allIconsAre32x32WithPaths() {
        assertEquals(41, PixelIcons.all.size)
        PixelIcons.all.forEach { (name, v) ->
            assertEquals(name, 32f, v.viewportWidth, 0f)
            assertEquals(name, 32f, v.viewportHeight, 0f)
            assertTrue(name, v.root.size >= 1)
        }
    }
```

In the same file, in `iconCentresOnTheGridItIsGiven`, change the last line to `assertEquals(32f, PixelArt.icon("t", listOf("##")).viewportWidth, 0f) // the default is the HD grid`.

In `GlyphStyleTest.kt`, replace `boldDoublesALineAndGrowsByOne` with:

```kotlin
    @Test fun dilateByTwoDoublesALineAndGrowsByOne() =
        assertEquals(listOf("##.", "###", ".##"), PixelIcons.dilate(listOf("#.", ".#"), 2))
```

In `dilateGrowsByNMinusOne`, delete the third line (the `bold` comparison), because `bold` is gone. The test keeps its two `dilate` checks.

- [ ] **Step 2: Run and see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.*"`
Expected: FAIL with "gift 32f expected 16f".

- [ ] **Step 3: Implement**

Replace the 11 glyphs:

```kotlin
    val gift by lazy {
        u("gift", shape(28, 28) { x, y ->
            val lid = y in 8..12
            val box = y in 13..27 && x in 2..25 && (x <= 4 || x >= 23 || y >= 25)
            val ribbon = x in 12..15 && y >= 8
            val bow = y <= 7 && (hypot(x - 8.5, y - 4.0) in 2.0..4.6 || hypot(x - 18.5, y - 4.0) in 2.0..4.6) // tune: loops
            lid || box || ribbon || bow
        })
    }

    val download by lazy {
        u3("download", shape(25, 25) { x, y ->
            (x == 12 && y in 0..15) || (x in 4..12 && y == x + 4) || (x in 12..20 && y == 28 - x) ||
                (y == 24) || ((x == 0 || x == 24) && y in 18..24)
        })
    }

    /** Eye outline and pupil, cut by a 3px slash with 2px of clear on each side. */
    val eyeOff by lazy {
        val outline = PixelArt.strokeShape(28, 26, 3) { x, y -> abs(y - 12.5) <= 9.0 * (1 - ((x - 13.5) / 14.0).pow(2)) } // tune
        u("eye-off", shape(28, 26) { x, y ->
            val d = abs(x - y - 1)
            d <= 1 || (d > 3 && (outline[y][x] == '#' || hypot(x - 13.5, y - 12.5) <= 4.5))
        })
    }

    /** Head ring over a shoulders arc closed by a flat base. */
    val user by lazy {
        u("user", shape(26, 28) { x, y ->
            val head = hypot(x - 12.5, y - 7.5) in 4.0..7.4
            val outer = hypot((x - 12.5) / 12.5, (y - 27.0) / 9.5) <= 1.0
            val inner = hypot((x - 12.5) / 9.5, (y - 27.0) / 6.5) <= 1.0
            head || (y >= 17 && outer && (!inner || y >= 25)) // tune: shoulder weight
        })
    }

    val news by lazy {
        u("news", shape(28, 26) { x, y ->
            val frame = x <= 2 || x >= 25 || y <= 2 || y >= 23
            val headline = y in 6..8 && x in 6..21
            val lines = (y in 12..13 || y in 17..18) && (x in 6..12 || x in 15..21)
            frame || headline || lines
        })
    }

    /** Solid cup with looped handles, a stem and a two-step base. */
    val trophy by lazy {
        u("trophy", shape(28, 28) { x, y ->
            val cx = abs(x - 13.5)
            val cup = y in 0..14 && cx <= 8.5 - maxOf(0, y - 9)
            val handles = y in 2..10 && cx in 9.5..13.5 && !(y in 5..7 && cx <= 11.5)
            val stem = y in 15..21 && cx <= 1.5
            val base = y in 22..27 && cx <= (if (y < 24) 5.5 else 7.5)
            cup || handles || stem || base
        })
    }

    /** Cloud outline cut by a slash with clear on each side. */
    val cloudOff by lazy {
        fun cloud(x: Int, y: Int) =
            hypot(x - 8.0, y - 13.0) <= 6.5 || hypot(x - 15.0, y - 9.0) <= 8.0 || hypot(x - 21.0, y - 14.0) <= 5.5 || (x in 3..24 && y in 13..19)
        val outline = PixelArt.strokeShape(28, 22, 3, ::cloud)
        u("cloud-off", shape(28, 22) { x, y ->
            val d = abs(x * 0.78 - y)
            d <= 1.0 || (d > 3.0 && outline[y][x] == '#')
        })
    }

    val calendar by lazy {
        u("calendar", shape(28, 27) { x, y ->
            val frame = (y >= 3 && (x <= 2 || x >= 25)) || y in 3..8 || y >= 24
            val rings = y in 0..4 && (x in 6..8 || x in 19..21)
            val days = x in 6..20 && (x - 6) % 6 < 3 && y in 12..20 && (y - 12) % 6 < 3
            frame || rings || days
        })
    }

    val card by lazy {
        u("card", shape(28, 20) { x, y ->
            val frame = x <= 2 || x >= 25 || y <= 2 || y >= 17
            val photo = x in 6..12 && y in 6..13
            val lines = (x in 16..21 && (y in 6..7 || y in 10..11)) || (x in 16..19 && y in 13..14)
            frame || photo || lines
        })
    }

    val clock by lazy {
        u("clock", shape(28, 28) { x, y ->
            hypot(x - 13.5, y - 13.5) in 10.5..13.9 || (x in 13..14 && y in 6..14) || (y in 13..14 && x in 13..20)
        })
    }

    val bars by lazy { u("bars", shape(28, 25) { x, y -> y % 7 < 4 && x < listOf(28, 21, 14, 7)[y / 7] }) }
```

Cleanup in the same file:
- Delete the private helpers `i(...)` (both overloads), `b(...)` (both overloads) and `bold(...)`. They are now unused.
- Replace the object's doc comment with: `32x32 icons, original drawings (HD spec H2). Names are the contract. Utility glyphs are single colour (black, tinted at the call site) with 3-art-px strokes; the action glyphs in [coloured] carry their own ramp fill, lit from the top left, and a 1px ink outline (no tint).`
- Remove imports the deleted code leaves unused.

In `PixelArt.kt`, change `fun icon(name: String, rows: List<String>, size: Int = 16)` to `size: Int = ICON_GRID`. Then change `u` in `PixelIcons.kt` to `PixelArt.icon(name, rows)`.

- [ ] **Step 4: Run and make them pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures (tune only the marked numbers).

- [ ] **Step 5: Preview**

Run `ArtPreviewTest`. Open the three icon sheets and compare all 41 with `app/build/art-preview-before/`. Also check that `eyeOff` and `cloudOff` slashes read as "off".

- [ ] **Step 6: Commit**

```bash
git add -A app/src
git commit -m "Redraw the object glyphs on the 32 grid and retire the 16-grid icon helpers

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: HD Bitto base, idle and blink frames on 48×48, ported poses, regenerated launcher icon and splash

**Files:**
- Modify: `core/designsystem/art/Bitto.kt` (whole file)
- Modify: test `core/designsystem/art/IconXml.kt` (constants, `background`)
- Regenerate: `app/src/main/res/drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `splash_bitto.xml` (`ic_launcher_background.xml` must stay byte-for-byte the same)
- Create: test `core/designsystem/art/BittoTest.kt`
- Modify: tests `art/PixelArtTest.kt` (`bittoPosesAre24x24`), `art/IconXmlTest.kt` (`idleGridIs24x24AndDrawsTheSprite`, `bittoIsCentredAtTwoDpPerPixel`, splash), `art/ArtPreviewTest.kt` (launcher sheet)

**Interfaces:**
- Consumes: Task 1's test helpers and `PixelImage`, which reads the grid.
- Produces:
  - `Bitto.SIZE = 48` (internal const)
  - the private `Canvas` gains the port helpers `rect2`, `px2` and `pxs2`, which Task 7 deletes, plus `spark(c: Char)`, `eyes()` and `capsule(...)`
  - feature boxes Task 7 relies on (48 grid): body outline `(6,10)-(41,41)`, screen `n` `(14,20)-(35,35)`, face area cleared by `clearEyes()` `(14,22)-(35,35)`, eyes `(18..21, 24..29)` and `(28..31, 24..29)`, arms `(1..5, 23..26)` and `(42..46, 23..26)`, feet `(11..20, 42..47)` and `(27..36, 42..47)`, antenna spark rows 1..3 at x 22..25 and stem `(23..24, 4..9)`
  - `IconXml.ICON_VIEWPORT = 108`, `ICON_UNIT_DP = 1`, `ICON_ORIGIN = 30`, `BG_VIEWPORT = 54`, `BG_UNIT_DP = 2`, `SPLASH_VIEWPORT = 144`, `SPLASH_UNIT_DP = 2`, `SPLASH_ORIGIN = 48`

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/designsystem/art/BittoTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** HD spec H2 §2: Bitto on 48x48. */
class BittoTest {
    private val frames = Bitto.all + Bitto.idleBlink + Bitto.thinkingBlink + Bitto.searchingBlink

    @Test fun everyFrameUsesOnlyBittosPalette() {
        val palette = Bitto.palette.values.map { it.toArgb() }.toSet()
        frames.forEach { assertTrue(it.name, palette.containsAll(it.pixels().colours())) }
    }

    /** Plan ruling 8: 1px outline and light edge, so the base is finer than a 2x port. */
    @Test fun idleIsHd() {
        val px = Bitto.idle.pixels()
        assertFalse(px.isPlainUpscale())
        val o = Bitto.palette.getValue('o').toArgb(); val h = Bitto.palette.getValue('h').toArgb()
        assertEquals(o, px[20][6]); assertEquals(h, px[20][7]) // left side: 1px ink, then the light edge
        assertEquals(o, px[10][20]); assertEquals(h, px[11][20]) // top: 1px ink, then the light edge
    }

    /** Spec ruling 7: a blink changes only pixels inside the screen. */
    @Test fun blinksChangeOnlyTheScreen() {
        for ((open, shut) in listOf(Bitto.idle to Bitto.idleBlink, Bitto.thinking to Bitto.thinkingBlink, Bitto.searching to Bitto.searchingBlink)) {
            val a = open.pixels(); val b = shut.pixels()
            val changed = a.indices.flatMap { y -> a[y].indices.filter { x -> a[y][x] != b[y][x] }.map { x -> x to y } }
            assertTrue("${shut.name} changes nothing", changed.isNotEmpty())
            assertTrue("${shut.name} changes $changed", changed.all { (x, y) -> x in 14..35 && y in 20..35 })
        }
    }

    /** Every pose keeps the body's top edge and its left edge above the arm. */
    @Test fun everyPoseKeepsTheBody() {
        val idle = Bitto.idle.pixels()
        frames.forEach { f ->
            val px = f.pixels()
            for (x in 6..41) assertEquals("${f.name} top edge at $x", idle[10][x], px[10][x])
            for (y in 10..22) assertEquals("${f.name} left edge at $y", idle[y][6], px[y][6])
        }
    }
}
```

In `PixelArtTest.kt`, replace `bittoPosesAre24x24` with:

```kotlin
    @Test fun bittoPosesAre48x48() {
        assertEquals(10, Bitto.all.size)
        (Bitto.all + Bitto.idleBlink + Bitto.thinkingBlink + Bitto.searchingBlink).forEach {
            assertEquals(48f, it.viewportWidth, 0f)
            assertEquals(48f, it.viewportHeight, 0f)
            assertTrue(it.root.size >= 1)
        }
    }
```

In `IconXmlTest.kt`, replace `idleGridIs24x24AndDrawsTheSprite`, `bittoIsCentredAtTwoDpPerPixel` and `splashStaysInsideItsCircle` with:

```kotlin
    @Test fun idleGridIs48x48AndDrawsTheSprite() {
        assertEquals(48, Bitto.idleRows.size)
        assertTrue(Bitto.idleRows.all { it.length == 48 })
        assertEquals(48f, Bitto.idle.viewportWidth, 0f)
    }

    /** Spec ruling 8: 1dp per art pixel, so Bitto stays 48dp on the 108dp canvas. */
    @Test fun bittoIsCentredAtOneDpPerPixel() {
        assertEquals(30, IconXml.ICON_ORIGIN) // (108dp - 48dp) / 2
        assertEquals(108, IconXml.ICON_VIEWPORT * IconXml.ICON_UNIT_DP)
        assertEquals(108, IconXml.BG_VIEWPORT * IconXml.BG_UNIT_DP) // the background keeps its own 54-unit grid
    }

    /** Spec ruling 8: Bitto at 2dp per pixel (96dp) on the 288dp canvas, inside the 192dp circle. */
    @Test fun splashStaysInsideItsCircle() {
        assertEquals(288, IconXml.SPLASH_VIEWPORT * IconXml.SPLASH_UNIT_DP)
        assertEquals(96, Bitto.SIZE * IconXml.SPLASH_UNIT_DP)
        val far = farthestCornerDp(IconXml.SPLASH_ORIGIN, IconXml.SPLASH_UNIT_DP, IconXml.SPLASH_VIEWPORT)
        assertTrue("farthest Bitto corner is ${far}dp from the centre", far <= 96.0)
    }
```

`foregroundStaysInsideTheSafeCircle` and the two golden tests stay as they are.

- [ ] **Step 2: Run and see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.*"`
Expected: compilation fails on `Bitto.SIZE` and `IconXml.BG_VIEWPORT`.

- [ ] **Step 3: Implement Bitto on 48**

In `Bitto.kt`, keep the palette, `BittoPose`, `art` and `blinkArt` exactly as they are. Add `internal const val SIZE = 48` at the top of the object. Then replace the `Canvas` class, `base()`, `happyFace()`, `thoughtDots()`, `magnifierUp()` and every pose with the code below. Each pose ports cell for cell with `rect2`, `px2` and `pxs2`, which are scaffolding for Task 7. The base, idle and blinks are drawn in HD now.

```kotlin
    private class Canvas {
        val g = Array(SIZE) { CharArray(SIZE) { '.' } }
        fun px(x: Int, y: Int, c: Char) { g[y][x] = c }
        fun rect(x0: Int, y0: Int, x1: Int, y1: Int, c: Char) {
            for (y in y0..y1) for (x in x0..x1) g[y][x] = c
        }
        fun pxs(c: Char, vararg p: Pair<Int, Int>) = p.forEach { px(it.first, it.second, c) }

        /** Port helpers (Task 7 deletes them): one 24-grid cell is a 2x2 block here, so a pose ports cell for cell. */
        fun rect2(x0: Int, y0: Int, x1: Int, y1: Int, c: Char) = rect(2 * x0, 2 * y0, 2 * x1 + 1, 2 * y1 + 1, c)
        fun px2(x: Int, y: Int, c: Char) = rect2(x, y, x, y, c)
        fun pxs2(c: Char, vararg p: Pair<Int, Int>) = p.forEach { px2(it.first, it.second, c) }

        /** Antenna spark: a 4-wide diamond in [c] (cyan, or red on the error pose). */
        fun spark(c: Char) { rect(23, 1, 24, 1, c); rect(22, 2, 25, 2, c); rect(23, 3, 24, 3, c) }
        fun capsule(x0: Int, y0: Int, x1: Int, y1: Int) { rect(x0, y0, x1, y1, 'e'); pxs('n', x0 to y0, x1 to y0, x0 to y1, x1 to y1) }
        fun eyes() { capsule(18, 24, 21, 29); capsule(28, 24, 31, 29) }
        fun clearEyes() = rect(14, 22, 35, 35, 'n')
        fun clearArms() { rect(0, 14, 5, 27, '.'); rect(42, 14, 47, 27, '.') }
        fun rows() = g.map { String(it) }
    }

    /** Plan ruling 8: 1px ink outline, light top and left edge, 2px shade bottom and right; features at today's places doubled. */
    private fun base() = Canvas().apply {
        spark('c'); rect(23, 4, 24, 9, 's')
        rect(6, 10, 41, 41, 'o'); rect(7, 11, 40, 40, 'b')
        rect(7, 11, 40, 11, 'h'); rect(7, 11, 7, 39, 'h')
        rect(8, 39, 40, 40, 's'); rect(39, 12, 40, 40, 's')
        for (x in intArrayOf(13, 16, 19, 22)) rect(x, 13, x, 15, 's')
        rect(12, 18, 35, 19, 'g'); rect(12, 18, 13, 35, 'g'); rect(14, 20, 35, 35, 'n'); px(15, 21, 'h')
        rect(11, 42, 20, 47, 'o'); rect(12, 42, 19, 46, 's'); rect(27, 42, 36, 47, 'o'); rect(28, 42, 35, 46, 's')
        rect(1, 23, 5, 26, 'o'); rect(2, 24, 5, 25, 's'); rect(42, 23, 46, 26, 'o'); rect(42, 24, 45, 25, 's')
        eyes()
    }

    private fun Canvas.happyFace() {
        clearEyes()
        pxs2('e', 8 to 14, 9 to 13, 10 to 14, 14 to 14, 15 to 13, 16 to 14)
        rect2(8, 16, 9, 16, 'p'); rect2(15, 16, 16, 16, 'p'); rect2(11, 16, 13, 16, 'e')
    }

    private fun make(name: String, f: Canvas.() -> Unit): ImageVector =
        PixelArt.grid("bitto_$name", base().apply(f).rows(), palette)

    /** The idle grid, row by row ('.' clear): the in-app sprite and the one source of the launcher icon and splash. */
    internal val idleRows: List<String> by lazy { base().rows() }

    val idle: ImageVector by lazy { PixelArt.grid("bitto_idle", idleRows, palette) }

    /** Lids: a 4x2 bar across the middle of each eye. */
    val idleBlink: ImageVector by lazy { make("idle_blink") { clearEyes(); rect(18, 26, 21, 27, 'e'); rect(28, 26, 31, 27, 'e') } }

    val happy: ImageVector by lazy { make("happy") { happyFace(); pxs2('s', 0 to 11, 23 to 11) } }

    private fun Canvas.thoughtDots() { rect2(19, 0, 21, 0, 'g'); pxs2('g', 21 to 1, 20 to 2, 20 to 4) }

    val thinking: ImageVector by lazy {
        make("thinking") { clearEyes(); rect2(10, 11, 11, 13, 'e'); rect2(15, 11, 16, 13, 'e'); rect2(11, 16, 12, 16, 'e'); thoughtDots() }
    }

    val thinkingBlink: ImageVector by lazy {
        make("thinking_blink") { clearEyes(); rect2(10, 12, 11, 12, 'e'); rect2(15, 12, 16, 12, 'e'); rect2(11, 16, 12, 16, 'e'); thoughtDots() }
    }

    val sleeping: ImageVector by lazy {
        make("sleeping") {
            clearEyes(); rect2(8, 13, 10, 13, 'e'); rect2(14, 13, 16, 13, 'e')
            rect(22, 1, 25, 3, '.')
            rect2(18, 0, 21, 0, 'c'); pxs2('c', 20 to 1, 19 to 2); rect2(18, 3, 21, 3, 'c')
        }
    }

    val error: ImageVector by lazy {
        make("error") {
            clearEyes(); spark('r')
            pxs2('r', 8 to 12, 10 to 12, 9 to 13, 8 to 14, 10 to 14, 14 to 12, 16 to 12, 15 to 13, 14 to 14, 16 to 14)
            pxs2('e', 10 to 16, 11 to 17, 12 to 16, 13 to 17, 14 to 16)
        }
    }

    val celebrating: ImageVector by lazy {
        make("celebrating") {
            clearArms(); happyFace()
            pxs2('s', 2 to 11, 1 to 10, 0 to 9, 21 to 11, 22 to 10, 23 to 9)
            pxs2('g', 1 to 3, 21 to 4); pxs2('p', 4 to 1, 23 to 6); pxs2('l', 20 to 1, 0 to 5); pxs2('c', 7 to 0, 22 to 2)
        }
    }

    private fun Canvas.magnifierUp() {
        pxs2('s', 22 to 11)
        rect2(19, 0, 23, 4, 'o'); pxs2('.', 19 to 0, 23 to 0, 19 to 4, 23 to 4); rect2(20, 1, 22, 3, 'c'); px2(20, 1, 'e')
        rect2(23, 5, 23, 9, 'g'); px2(22, 10, 'g')
    }

    val searching: ImageVector by lazy {
        make("searching") { clearEyes(); rect2(11, 12, 12, 14, 'e'); rect2(15, 12, 16, 14, 'e'); magnifierUp() }
    }

    val searchingBlink: ImageVector by lazy {
        make("searching_blink") { clearEyes(); rect2(11, 13, 12, 13, 'e'); rect2(15, 13, 16, 13, 'e'); magnifierUp() }
    }

    val noResults: ImageVector by lazy {
        make("no_results") {
            clearEyes(); rect2(9, 13, 10, 13, 'e'); rect2(14, 13, 15, 13, 'e'); pxs2('e', 10 to 17, 11 to 16, 12 to 16, 13 to 16, 14 to 17)
            clearArms(); pxs2('s', 2 to 13, 1 to 14, 21 to 13, 22 to 14)
            rect2(0, 15, 4, 19, 'o'); pxs2('.', 0 to 15, 4 to 15, 0 to 19); rect2(1, 16, 3, 18, 'c'); px2(1, 16, 'e')
            pxs2('g', 1 to 19, 1 to 20, 0 to 21, 0 to 22)
        }
    }

    val offline: ImageVector by lazy {
        make("offline") {
            rect(22, 1, 25, 3, '.'); rect(23, 4, 24, 4, 'o')
            clearEyes(); rect2(9, 13, 10, 14, 'e'); rect2(14, 13, 15, 14, 'e'); rect2(11, 16, 13, 16, 'e')
            rect2(15, 0, 16, 0, 'o'); rect2(19, 0, 21, 0, 'o'); pxs2('o', 14 to 1, 17 to 1, 18 to 1, 22 to 1, 13 to 2, 23 to 2, 13 to 3, 23 to 3); rect2(14, 4, 22, 4, 'o')
            rect2(15, 1, 16, 1, 'e'); rect2(19, 1, 21, 1, 'e'); rect2(14, 2, 22, 3, 'e')
            pxs2('r', 16 to 4, 17 to 3, 18 to 2, 19 to 1, 20 to 0)
        }
    }

    val noTeams: ImageVector by lazy {
        make("no_teams") {
            happyFace()
            px2(21, 13, 's')
            rect2(18, 14, 22, 18, 'o'); pxs2('.', 18 to 14, 22 to 14, 18 to 18, 22 to 18)
            rect2(19, 15, 21, 15, 'r'); rect2(19, 17, 21, 17, 'e'); rect2(19, 16, 21, 16, 'o'); px2(20, 16, 'e')
        }
    }
```

`Bitto.all`, `BittoPose`, `art` and `blinkArt` are unchanged.

- [ ] **Step 4: Implement the generator constants**

In the test-side `IconXml.kt`, replace the constants block with:

```kotlin
    /** 108dp adaptive-icon canvas at 1dp per unit: Bitto's 48 art px stay 48dp (HD spec ruling 8). */
    const val ICON_VIEWPORT = 108
    const val ICON_UNIT_DP = 1
    const val ICON_ORIGIN = (ICON_VIEWPORT - Bitto.SIZE) / 2

    /** The gold background keeps its own 54-unit grid at 2dp: it is not Bitto art and must not change. */
    const val BG_VIEWPORT = 54
    const val BG_UNIT_DP = 2

    /** 288dp Android 12 splash canvas at 2dp per unit (Bitto 96dp, inside the 192dp circle); no icon background. */
    const val SPLASH_VIEWPORT = 144
    const val SPLASH_UNIT_DP = 2
    const val SPLASH_ORIGIN = (SPLASH_VIEWPORT - Bitto.SIZE) / 2
```

In `background()`, replace every `ICON_VIEWPORT` with `BG_VIEWPORT` and `ICON_VIEWPORT * ICON_UNIT_DP` with `BG_VIEWPORT * BG_UNIT_DP`, so its output is exactly as before. `Bitto.SIZE` is an `internal const val`, so it can be used in these `const` expressions.

- [ ] **Step 5: Regenerate the drawables**

```bash
rm app/src/main/res/drawable/ic_launcher_foreground.xml app/src/main/res/drawable/ic_launcher_monochrome.xml app/src/main/res/drawable/splash_bitto.xml
JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.IconXmlTest"
```

Expected: FAIL with "Wrote [...] from the generator: review them". Check that `git diff --stat app/src/main/res/drawable/ic_launcher_background.xml` shows nothing. Read the three new files: the viewport is 108 or 144, the width is 108dp or 288dp, and there is one path per colour. Then run the same command again. Expected: PASS.

- [ ] **Step 6: Add the launcher preview**

Add to `ArtPreviewTest` (imports: `kotlin.math.abs`, `kotlin.math.hypot`):

```kotlin
    /** The launcher foreground on its gold background with the 66dp safe circle in red, at 1dp per pixel, x4. */
    @Test fun launcherSheet() {
        val gold = 0xFFFFC83D.toInt(); val red = 0xFFFF0000.toInt()
        val canvas = Array(108) { y -> IntArray(108) { x -> if (abs(hypot(x + 0.5 - 54, y + 0.5 - 54) - 33) < 0.5) red else gold } }
        Bitto.idle.pixels().forEachIndexed { y, row -> row.forEachIndexed { x, c -> if (c != 0) canvas[IconXml.ICON_ORIGIN + y][IconXml.ICON_ORIGIN + x] = c } }
        assertTrue(ArtPreview.sheet("launcher-x4.png", listOf("foreground, 66dp safe circle" to canvas.scaled(4)), gold, columns = 1).exists())
    }
```

- [ ] **Step 7: Run everything**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures. `LivingSpritesTest` passes unchanged (the blink rules and gaps).

- [ ] **Step 8: Preview**

Run `ArtPreviewTest`, then open `bitto-light-x4.png`, `bitto-dark-x4.png`, `bitto-device-420dpi.png` and `launcher-x4.png`. Idle and the blinks show a 1px outline, a light top and left edge and capsule eyes. The other poses look like today's, doubled; Task 7 redraws them. Bitto stays inside the red circle.

- [ ] **Step 9: Commit**

```bash
git add -A app/src
git commit -m "Move Bitto to a 48x48 grid with an HD base, idle and blink frames, and regenerate the launcher icon and splash from it

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: HD Bitto poses: happy, thinking (+blink), sleeping, error, celebrating, searching (+blink), noResults, offline, noTeams

**Files:**
- Modify: `core/designsystem/art/Bitto.kt` (every pose overlay; delete `rect2`, `px2`, `pxs2`)
- Modify: test `core/designsystem/art/BittoTest.kt` (add `poseFacesSitInTheScreen`)

**Interfaces:**
- Consumes: Task 6's `Canvas` (`px`, `rect`, `pxs`, `spark`, `capsule`, `eyes`, `clearEyes`, `clearArms`) and its feature boxes.
- Produces: nothing new. `Bitto.all`, `BittoPose.art` and `BittoPose.blinkArt` are unchanged.

Art direction (48 grid, 1px features, Bitto's palette only, light from the top left). Every face stays inside the cleared face area `(14,22)-(35,35)`. Props get a 1px `o` outline.
- **happy:** arched eyes as 1px-thick arcs about 6 wide; 3×2 pink cheeks under them; a 1px smile curve about 6 wide; both arm stubs one step higher (rows 21–24) with their outline.
- **thinking / thinkingBlink:** capsule eyes shifted up and right (looking at the dots) and a 2px mouth to one side. The thought dots are three gold dots that grow (1×1, 2×2, 3×3) toward the top right, clear of the antenna. The blink closes the eyes to their middle 2 rows only; everything else is identical.
- **sleeping:** lids as 1px down-curved arcs; the spark is off (clear) and the stem is kept; "z z Z" in cyan 1px strokes growing up and to the right, inside x 30..46, y 0..9.
- **error:** 5×5 X eyes in red with 1px diagonals; a 1px wavy mouth; the red spark (`spark('r')`).
- **celebrating:** both arms raised as diagonal stubs with outline (they replace the cleared arms); a happy face; confetti as 2×2 and 1×3 bits in gold, pink, green and cyan, scattered around the head and never touching the outline.
- **searching / searchingBlink:** eyes glance right; the right arm is raised holding a magnifier: a 1px `o` ring about 10×10, a cyan lens with a 2×2 `e` glint at its top left, and a 2px gold handle down to the arm. The blink closes the eyes only.
- **noResults:** flat 1px lids; a small 1px frown; arms lowered (stubs down one step); an empty magnifier by the left foot (same ring and lens as searching, handle down to the ground).
- **offline:** spark off with the stem's top pixel row in ink (as today); dim half-open eyes (capsules 4×3); a flat 1px mouth; a cream cloud with a 1px `o` outline at the top right (x 26..46, y 0..9) crossed by a 2px red diagonal slash.
- **noTeams:** happy face; the right arm out holding a 10×10 ball with a 1px `o` outline: red top half, cream bottom half, a 2px `o` band with a 2×2 cream button in its centre. The ball's cut corners show the body behind (`b`/`s`), not clear pixels (plan ruling 7).

- [ ] **Step 1: Write the failing test**

Add to `BittoTest`:

```kotlin
    /** Faces are drawn in the cleared face area: inside the screen, every pose differs from idle only in the face or outside the body. */
    @Test fun poseFacesSitInTheScreen() {
        val idle = Bitto.idle.pixels()
        frames.forEach { f ->
            val px = f.pixels()
            // Inside the body but outside the screen (the gold label and the body fill), poses keep idle's pixels,
            // except where a held prop crosses the body edge (noResults' magnifier on the left, noTeams' ball on the right).
            for (y in 11..40) for (x in 7..40) {
                val inScreen = x in 14..35 && y in 20..35
                val propEdge = (f === Bitto.noResults && x <= 12) || (f === Bitto.noTeams && x >= 34)
                if (!inScreen && !propEdge) assertEquals("${f.name} body at ($x,$y)", idle[y][x], px[y][x])
            }
        }
    }
```

Then delete `rect2`, `px2` and `pxs2` from `Canvas`. Expected: compilation fails at every ported pose. That failure is this task's red step, because every pose must now be redrawn in 1px coordinates.

- [ ] **Step 2: Run and see it fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.art.BittoTest"`
Expected: compilation fails on `rect2`, `px2` and `pxs2`.

- [ ] **Step 3: Redraw every pose**

Rewrite `happyFace`, `thoughtDots`, `magnifierUp` and the 11 non-idle frames with `px`, `rect`, `pxs`, `spark`, `capsule`, `eyes`, `clearEyes` and `clearArms` only, following the art direction above. Keep each frame's `make("...")` name and property name.

- [ ] **Step 4: Run and make it pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures. `IconXmlTest` stays green because idle did not change. `LivingSpritesTest` stays green.

- [ ] **Step 5: Preview**

Run `ArtPreviewTest` and open `bitto-light-x4.png`, `bitto-dark-x4.png` and `bitto-device-420dpi.png`, and compare with `app/build/art-preview-before/bitto-light-x4.png`. Each pose must read as the same mood and prop as before. The blinks must look like the same picture with closed eyes.

- [ ] **Step 6: Commit**

```bash
git add -A app/src
git commit -m "Redraw every Bitto pose and blink with 1px detail on the 48 grid

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 8: Dither at 1dp: 8-row joins, a 32-row sky and the hero bands

**Files:**
- Modify: `core/designsystem/PixelDissolve.kt` (add `ditherRowShows`)
- Modify: `core/designsystem/Scenery.kt` (cell, joins, sky, the temporary ground cell)
- Modify: `core/designsystem/HeroBands.kt` (cell, joins)
- Create: test `core/designsystem/SceneryPreviewTest.kt`
- Modify: tests `core/designsystem/SceneryTest.kt` (`joinCoversAQuarterThenThreeQuarters`, `skyDithersStepByStepIntoThePage`; add three tests), `core/designsystem/HeroBandsTest.kt` (`bandsAreFourWithEightDpJoinsCentredOnEvenEdges`)

**Interfaces:**
- Consumes: `PixelArt.nearestScale`, `PixelArt.integerScale`; test `ArtPreview`, `Pixels`, `scaled`.
- Produces (package `app.pokihelp.core.designsystem`, internal):
  - `ditherRowShows(col: Int, row: Int, count: Int): Boolean` (shows `count` of every 4 cells in a row)
  - `SCENERY_CELL_DP = 1f`, `JOIN_ROWS = 8`, `SKY_ROWS = SKY_STEPS * JOIN_ROWS` (32)
  - `joinShowsNext(col, row, start)` (same signature; 8 rows)
  - `GROUND_CELL_DP = 2f` (temporary; Task 9 deletes it)

- [ ] **Step 1: Write the failing tests**

In `SceneryTest.kt` (imports: `org.junit.Assert.assertNotEquals`, `app.pokihelp.core.designsystem.art.PixelArt`, `java.io.File`), replace `joinCoversAQuarterThenThreeQuarters` and `skyDithersStepByStepIntoThePage` with:

```kotlin
    /** Spec ruling 10: an 8dp join of 1dp rows covers 1, 1, 2, 2, 2, 2, 3, 3 of every 4 cells, from any start row. */
    @Test fun joinCoversAQuarterThenThreeQuarters() {
        for (start in listOf(0, 1, 2, 6, 40)) {
            val counts = (0 until JOIN_ROWS).map { j -> (0 until 16).count { col -> joinShowsNext(col, start + j, start) } }
            assertEquals("start=$start", listOf(4, 4, 8, 8, 8, 8, 12, 12), counts)
        }
    }

    @Test fun skyDithersStepByStepIntoThePage() {
        assertEquals(32, SKY_ROWS)
        val perRow = listOf(4, 4, 8, 8, 8, 8, 12, 12)
        for (row in 0 until SKY_ROWS) {
            val step = row / JOIN_ROWS
            val cells = (0 until 16).map { col -> skyStepAt(col, row) }
            assertTrue("row $row: $cells", cells.all { it == step || it == step + 1 })
            assertEquals("row $row", perRow[row % JOIN_ROWS], cells.count { it == step + 1 })
        }
        for (row in SKY_ROWS until SKY_ROWS + 8) for (col in 0 until 16) assertEquals(SKY_STEPS, skyStepAt(col, row))
        assertTrue("the first row is mostly scene sky", (0 until 16).count { skyStepAt(it, 0) == 0 } == 12)
    }
```

Add:

```kotlin
    @Test fun ditherRowShowsExactlyCountOfEveryFourCells() {
        for (row in 0 until 4) for (count in 0..4) assertEquals("row $row count $count", count, (0 until 4).count { ditherRowShows(it, row, count) })
    }

    /** The 50% rows of a join form a true checkerboard. */
    @Test fun halfRowsFormACheckerboard() {
        for (row in 0 until 8) for (col in 0 until 16) assertNotEquals("($col,$row)", ditherRowShows(col, row, 2), ditherRowShows(col, row + 1, 2))
    }

    /** Spec ruling 9: 1dp cells at the nearest whole pixel, in both the backdrop and the hero. */
    @Test fun sceneryCellsAreOneDpAtTheNearestWholePixel() {
        assertEquals(1f, SCENERY_CELL_DP)
        assertEquals(3, PixelArt.nearestScale(1, SCENERY_CELL_DP, 2.625f))
        assertEquals(2, PixelArt.nearestScale(1, SCENERY_CELL_DP, 2f))
        for (f in listOf("Scenery.kt", "HeroBands.kt")) {
            assertTrue(f, File("src/main/java/app/pokihelp/core/designsystem/$f").readText().contains("PixelArt.nearestScale(1, SCENERY_CELL_DP, density)"))
        }
    }
```

In `HeroBandsTest.kt`, replace `bandsAreFourWithEightDpJoinsCentredOnEvenEdges` with:

```kotlin
    @Test fun bandsAreFourWithEightDpJoinsCentredOnEvenEdges() {
        val rows = 100 // edges at 24, 50, 74 (25 and 75 round down to even); joins are 8 rows of 1dp
        for (col in 0 until 16) {
            for (row in 0 until 20) assertEquals("row $row", 0, heroBandAt(col, row, rows))
            for (row in 28 until 46) assertEquals("row $row", 1, heroBandAt(col, row, rows))
            for (row in 54 until 70) assertEquals("row $row", 2, heroBandAt(col, row, rows))
            for (row in 78 until rows) assertEquals("row $row", 3, heroBandAt(col, row, rows))
        }
        for ((edge, band) in listOf(24 to 1, 50 to 2, 74 to 3)) {
            val counts = (edge - 4 until edge + 4).map { row ->
                val cells = (0 until 16).map { heroBandAt(it, row, rows) }
                assertTrue("row $row: $cells", cells.all { it == band || it == band - 1 })
                cells.count { it == band }
            }
            assertEquals("join at $edge", listOf(4, 4, 8, 8, 8, 8, 12, 12), counts)
        }
    }
```

- [ ] **Step 2: Run and see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.SceneryTest" --tests "app.pokihelp.core.designsystem.HeroBandsTest"`
Expected: compilation fails on `JOIN_ROWS` and `ditherRowShows`.

- [ ] **Step 3: Implement**

In `PixelDissolve.kt`, under `ditherCellVisible`, add:

```kotlin
/** Whether cell ([col], [row]) is one of the [count] lowest Bayer levels of its row's 4-cell run: [count] of every 4 cells show. */
internal fun ditherRowShows(col: Int, row: Int, count: Int): Boolean {
    val base = (row and 3) * 4
    val level = BAYER_4[base + (col and 3)]
    return (0 until 4).count { BAYER_4[base + it] < level } < count
}
```

In `Scenery.kt`:
- Replace the `SCENERY_CELL_DP` declaration and `joinShowsNext` with:

```kotlin
/** Dither cell side in dp for the backdrop and the detail hero (HD spec H2 ruling 9); drawn at the nearest whole pixel. */
internal const val SCENERY_CELL_DP = 1f

/** The ground tile's cell until the tiles are redrawn at 1dp (Task 9 removes this). */
internal const val GROUND_CELL_DP = 2f

/** Rows in one dithered join: 8 rows of 1dp cells, 8dp. */
internal const val JOIN_ROWS = 8

/** Of every 4 cells, how many show the next colour on each join row: 25%, 25%, 50% x4, 75%, 75% (spec ruling 10). */
private val JOIN_COUNTS = intArrayOf(1, 1, 2, 2, 2, 2, 3, 3)

/** Whether cell ([col], [row]) of an 8-row dithered join that starts at row [start] shows the next colour. */
internal fun joinShowsNext(col: Int, row: Int, start: Int): Boolean = ditherRowShows(col, row, JOIN_COUNTS[row - start])
```

- Replace `SKY_ROWS` and its comment with `/** Sky height in cells: four steps of one 8-row join each (32dp). */ internal const val SKY_ROWS = SKY_STEPS * JOIN_ROWS`.
- In `skyStepAt`, replace the body after the first line with `val step = row / JOIN_ROWS` and `return if (joinShowsNext(col, row, JOIN_ROWS * step)) step + 1 else step`.
- In `sceneBackdrop`, replace the cell and ground code with:

```kotlin
        val cell = PixelArt.nearestScale(1, SCENERY_CELL_DP, density).toFloat()
        val groundCell = PixelArt.integerScale(1, GROUND_CELL_DP, density).toFloat()
        val cols = ceil(size.width / cell).toInt()
        val groundCols = ceil(size.width / groundCell).toInt()
        val sky = List(SKY_STEPS) { Path() }
        val ground = List(GROUND_CHARS.length) { Path() }
        if (area.height > 0f) {
            for (row in 0 until SKY_ROWS) sky.addCellRow(cols, cell, area.top + row * cell) { col -> skyStepAt(col, row) }
            val groundTop = area.bottom - TILE_H * groundCell
            scene.tile.forEachIndexed { r, line ->
                ground.addCellRow(groundCols, groundCell, groundTop + r * groundCell) { col -> GROUND_CHARS.indexOf(line[col % TILE_W]) }
            }
        }
```

In `HeroBands.kt`, replace `heroBandAt` and the cell line in `heroBands`:

```kotlin
internal fun heroBandAt(col: Int, row: Int, rows: Int): Int {
    val half = JOIN_ROWS / 2
    for (b in 1 until HERO_BANDS) {
        val edge = (rows * b / HERO_BANDS) and 1.inv()
        if (row < edge - half) return b - 1
        if (row < edge + half) return if (joinShowsNext(col, row, edge - half)) b else b - 1
    }
    return HERO_BANDS - 1
}
```

Change `val cell = PixelArt.integerScale(1, SCENERY_CELL_DP, density).toFloat()` to `val cell = PixelArt.nearestScale(1, SCENERY_CELL_DP, density).toFloat()`. In both doc comments, change "2dp cells" to "1dp cells".

- [ ] **Step 4: Write the scenery preview**

Create `app/src/test/java/app/pokihelp/core/designsystem/SceneryPreviewTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.art.ArtPreview
import app.pokihelp.core.designsystem.art.scaled
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writes scenery and hero-band preview sheets under app/build/art-preview (spec ruling 14). */
class SceneryPreviewTest {
    private val themes = listOf("day" to PokiLightColors, "night" to PokiDarkColors)

    @Test fun backdropSheets() {
        for ((theme, scheme) in themes) {
            val page = scheme.background.toArgb()
            val cells = BackdropScene.entries.map { scene ->
                val sky = scene.palette(theme == "night").skySteps(scheme.background).map { it.toArgb() }
                scene.name to Array(SKY_ROWS + 8) { y -> IntArray(96) { x -> skyStepAt(x, y).let { if (it < SKY_STEPS) sky[it] else page } } }.scaled(4)
            }
            assertTrue(ArtPreview.sheet("scenery-$theme-x4.png", cells, page, columns = 1).exists())
        }
    }

    @Test fun heroBandSheets() {
        for ((theme, scheme) in themes) {
            val colors = pokiTypeColors(theme == "night")
            val cells = listOf("fire" to null, "water" to "flying", "electric" to null, "grass" to "poison").map { (a, b) ->
                val bands = heroBandColors(colors[a], b?.let { colors[it] }).map { it.toArgb() }
                (if (b == null) a else "$a/$b") to Array(120) { y -> IntArray(96) { x -> bands[heroBandAt(x, y, 120)] } }.scaled(3)
            }
            assertTrue(ArtPreview.sheet("hero-bands-$theme-x3.png", cells, scheme.background.toArgb(), columns = 4).exists())
        }
    }
}
```

- [ ] **Step 5: Run everything**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures. `everyBackdropColourKeepsAaWithBothTextColours`, the day palettes and every hero AA test pass unchanged (no colour changed).

- [ ] **Step 6: Preview**

Open `app/build/art-preview/scenery-day-x4.png`, `scenery-night-x4.png`, `hero-bands-day-x3.png` and `hero-bands-night-x3.png`. Each join shows 25% → checkerboard → 75%, and each step reads as a gentle stair, not a stripe.

- [ ] **Step 7: Commit**

```bash
git add -A app/src
git commit -m "Draw the scenery sky and hero bands in 1dp cells with finer 8-row dithered joins

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 9: Ground tiles at 1dp: 32×16 tiles for all five scenes

**Files:**
- Modify: `core/designsystem/Scenery.kt` (`TILE_W`, `TILE_H`, five tiles, the ground uses `cell`, delete `GROUND_CELL_DP`)
- Modify: tests `core/designsystem/SceneryTest.kt` (`tilesAre16x8WithOnlyPaletteCharacters`; add `tilesAreFinerThanAPlainUpscale`), `core/designsystem/SceneryPreviewTest.kt` (add the ground)

**Interfaces:**
- Consumes: Task 8's `cell` in `sceneBackdrop`.
- Produces: `TILE_W = 32`, `TILE_H = 16`. Each `BackdropScene.tile` is 16 rows of 32 characters from `.ab`.

Art direction: same scenes and palettes, now in 1dp pixels. Each tile wraps seamlessly left to right (column 31 meets column 0). It uses only `a`, `b` and `.`, and keeps its band 16dp tall.
- **Meadow:** blades of grass 1px wide, 2–6px tall, in irregular tufts on rows 0–7, with darker `b` bases; soil rows 8–15 in `a` with sparse 1px `b` pebbles.
- **Lab:** 8dp checker floor tiles with a 1dp `b` grout line on each tile's top and left edge.
- **Arena:** a 2dp `b` court line on top; gravel below in `a` with scattered single `b` pixels, none touching.
- **Camp:** a 2dp `b` rope with two pennants per tile hanging from it, each 10 wide and 6 tall, in `a`.
- **Stadium:** bleacher steps every 8dp: a 1dp `b` edge, a 3dp `a` face, then posts (2dp `a` with a 1dp `b` shade on the right) every 16dp.

- [ ] **Step 1: Write the failing tests**

In `SceneryTest.kt`, replace `tilesAre16x8WithOnlyPaletteCharacters` with:

```kotlin
    @Test fun tilesAre32x16WithOnlyPaletteCharacters() {
        assertEquals(32, TILE_W)
        assertEquals(16, TILE_H)
        for (scene in BackdropScene.entries) {
            assertEquals("$scene rows", TILE_H, scene.tile.size)
            for (row in scene.tile) {
                assertEquals("$scene row width", TILE_W, row.length)
                assertTrue("$scene: only '.', 'a', 'b' in '$row'", row.all { it == '.' || it in GROUND_CHARS })
            }
            assertTrue("$scene draws something", scene.tile.any { row -> row.any { it != '.' } })
        }
    }

    /** HD spec H2 §3: the tiles use the 1dp grid, not today's art doubled. */
    @Test fun tilesAreFinerThanAPlainUpscale() {
        for (scene in BackdropScene.entries) {
            val t = scene.tile
            val doubled = (0 until TILE_H / 2).all { by -> (0 until TILE_W / 2).all { bx ->
                val c = t[2 * by][2 * bx]
                t[2 * by][2 * bx + 1] == c && t[2 * by + 1][2 * bx] == c && t[2 * by + 1][2 * bx + 1] == c
            } }
            assertTrue("$scene is a plain 2x upscale", !doubled)
        }
    }
```

In `sceneryCellsAreOneDpAtTheNearestWholePixel`, add: `assertTrue(!File("src/main/java/app/pokihelp/core/designsystem/Scenery.kt").readText().contains("GROUND_CELL_DP"))`.

- [ ] **Step 2: Run and see them fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.SceneryTest"`
Expected: FAIL with "expected:<32> but was:<16>".

- [ ] **Step 3: Implement**

In `Scenery.kt`:
- Set `internal const val TILE_W = 32` and `internal const val TILE_H = 16`. Update the enum's doc to "[tile] is 32x16 art px (1dp each)".
- Add these top-level private builders above the enum and use them as the tile arguments of `Meadow`, `Lab`, `Arena`, `Camp` and `Stadium`:

```kotlin
/** Grass tufts of 1px blades over soil with sparse pebbles. */
private fun meadowTile(): List<String> {
    val blades = mapOf(4 to 4, 5 to 6, 7 to 3, 13 to 2, 14 to 4, 21 to 5, 22 to 3, 24 to 6, 25 to 4, 30 to 2) // x to height; tune
    return List(16) { y -> String(CharArray(32) { x ->
        when {
            y >= 8 -> if ((x * 5 + y * 3) % 13 == 0) 'b' else 'a'
            else -> blades[x]?.let { h -> if (y >= 8 - h) (if (y >= 6) 'b' else 'a') else '.' } ?: '.'
        }
    }) }
}

/** 8dp checker tiles with a 1dp grout line on each tile's top and left edge. */
private fun labTile(): List<String> =
    List(16) { y -> String(CharArray(32) { x -> if ((x / 8 + y / 8) % 2 == 1 || x % 8 == 0 || y % 8 == 0) 'b' else 'a' }) }

/** A 2dp court line over gravel with scattered single darker pixels. */
private fun arenaTile(): List<String> =
    List(16) { y -> String(CharArray(32) { x -> if (y < 2 || (y > 2 && (x * 7 + y * 13) % 11 == 0)) 'b' else 'a' }) }

/** A 2dp rope with two pennants per tile. */
private fun campTile(): List<String> =
    List(16) { y -> String(CharArray(32) { x ->
        val px = x % 16
        when {
            y in 4..5 -> 'b'
            y in 6..11 && abs(px - 6.5) <= (11.5 - y) * 5.0 / 6.0 -> 'a'
            else -> '.'
        }
    }) }

/** Bleacher steps every 8dp: a 1dp edge, a 3dp face, then posts with a 1dp shade every 16dp. */
private fun stadiumTile(): List<String> =
    List(16) { y -> String(CharArray(32) { x ->
        when (y % 8) {
            0 -> 'b'
            1, 2, 3 -> 'a'
            else -> if (x % 16 < 2) 'a' else if (x % 16 == 2) 'b' else '.'
        }
    }) }
```

(import `kotlin.math.abs`). For example, `Meadow(BackdropPalette(...), BackdropPalette(...), meadowTile())`. Delete the old 16×8 string lists.
- In `sceneBackdrop`, delete `groundCell` and `groundCols` and draw the ground with `cell` and `cols`: `val groundTop = area.bottom - TILE_H * cell` and `ground.addCellRow(cols, cell, groundTop + r * cell) { ... }`. Delete `GROUND_CELL_DP`.

Add the ground to `SceneryPreviewTest.backdropSheets`. Make the cell `SKY_ROWS + 8 + TILE_H` rows tall, and fill rows from `SKY_ROWS + 8` with `GROUND_CHARS.indexOf(scene.tile[y - SKY_ROWS - 8][x % TILE_W]).let { if (it >= 0) listOf(p.groundA, p.groundB)[it].toArgb() else page }`, where `p = scene.palette(theme == "night")`.

- [ ] **Step 4: Run everything**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures. AA tests are unchanged (no colour changed).

- [ ] **Step 5: Preview**

Run `SceneryPreviewTest` and open `scenery-day-x4.png` and `scenery-night-x4.png`. Each ground repeats without a visible seam every 32 px and reads as its scene (grass, lab floor, court, bunting, bleachers).

- [ ] **Step 6: Commit**

```bash
git add -A app/src
git commit -m "Redraw the five ground tiles at 1dp on a 32x16 grid

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 10: HD renders on the big slots (calc cards), lists stay crisp

**Files:**
- Modify: `feature/calc/CalcCards.kt:172` (`SpeciesRow`)
- Create: test `core/designsystem/components/BigSlotsTest.kt`

**Interfaces:**
- Consumes: `SpriteDisc(..., style: SpriteStyle = SpriteStyle.Pixel, ...)` and `SpriteStyle.Smooth` (existing).
- Produces: nothing new. `slotSource`, `SpriteFileMapper` and `Sprites` are unchanged.

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/core/designsystem/components/BigSlotsTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** HD spec H2 §4 and ruling 12: only the detail hero and the calc cards use the HOME render; lists keep gen5 pixels. */
class BigSlotsTest {
    private val src = File("src/main/java/app/pokihelp")
    private fun smooth(path: String) = Regex("SpriteStyle\\.Smooth").findAll(File(src, path).readText()).count()

    @Test fun onlyTheDetailHeroAndCalcCardsUseTheHomeRender() {
        assertEquals(1, smooth("feature/dex/DetailScreen.kt"))
        assertEquals(1, smooth("feature/calc/CalcCards.kt"))
        val others = src.walkTopDown()
            .filter { it.extension == "kt" && it.name !in setOf("DetailScreen.kt", "CalcCards.kt", "SpriteSlot.kt") }
            .filter { "SpriteStyle.Smooth" in it.readText() }.map { it.name }.toList()
        assertEquals(emptyList<String>(), others)
    }

    /** Ruling 13: HOME is filtered bilinear; gen5 is whole-number scaled and unfiltered. */
    @Test fun homeIsBilinearAndGen5IsUnfiltered() {
        val slot = File(src, "core/designsystem/components/SpriteSlot.kt").readText()
        assertTrue(slot.contains("ContentScale.Fit, FilterQuality.Low"))
        assertTrue(slot.contains("ContentScale.FillBounds, FilterQuality.None"))
    }
}
```

- [ ] **Step 2: Run and see it fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.BigSlotsTest"`
Expected: FAIL in `onlyTheDetailHeroAndCalcCardsUseTheHomeRender` with "expected:<1> but was:<0>" for `CalcCards.kt`.

- [ ] **Step 3: Implement**

In `feature/calc/CalcCards.kt`, `SpeciesRow`, change
`SpriteDisc(view.species.spriteId, view.species.types.first(), 40.dp, contentDescription = null)`
to
`SpriteDisc(view.species.spriteId, view.species.types.first(), 40.dp, style = SpriteStyle.Smooth, contentDescription = null)`,
and add `import app.pokihelp.core.designsystem.components.SpriteStyle`.

- [ ] **Step 4: Run everything**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures. `SlotSourceTest` passes unchanged: a failed HOME tries gen5, a failed gen5 tries HOME, and the silhouette shows last.

- [ ] **Step 5: Commit**

```bash
git add -A app/src
git commit -m "Show the smooth HOME render on the calc Pokemon cards; lists keep crisp gen5 pixels

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

## Acceptance (spec "Testing", after Task 10)

- Unit tests:
  - HD icons: grid, margin, tones, outline, hairlines, symmetry, chevrons and the star outline (`HdIconsTest`, `GlyphStyleTest`, `PixelArtTest`).
  - Bitto: 48 grid, palette, HD base, blinks only in the screen, body kept, faces in the screen (`BittoTest`, `PixelArtTest`).
  - Generator: golden files, safe and splash circles, background unchanged (`IconXmlTest`).
  - Scenery: joins, checkerboard, sky, cell rule, 32×16 tiles finer than doubled, AA unchanged (`SceneryTest`).
  - Hero bands: 8-row joins, AA unchanged (`HeroBandsTest`).
  - Big slots and filtering (`BigSlotsTest`, `SlotSourceTest`).
  - The rasteriser itself (`ArtRasterTest`).
  - The 593 existing tests stay green, some updated and none deleted.
- Preview sheets in `app/build/art-preview/` have been reviewed against `app/build/art-preview-before/`.

### Device check (the controller runs this on emulator cma_16, 420dpi)

Take before (`integ-0.6`) and after screenshots of each item and send them to the user.

1. Every tab in light and dark, at 411dp/font 1.0 and 320dp/font 1.3, plus the nav rail (a width above Compact) and landscape. Check for no truncation, no mid-word breaks and no new height.
2. Icons:
   - the top bar, icon buttons (24dp), list rows and status words (16dp, now 12.2dp on this phone: spec ruling 2), KO badges, threat cells, Settings rows and the Team editor;
   - every icon reads as the same concept, and the coloured ones show their top-left light;
   - the voxel nav and tool icons are unchanged.
3. Bitto:
   - every empty state (Dex search with no results, Detail moves filter, Coming soon, Home teams error and empty);
   - the blink every few seconds, the 2dp bob, and both still under reduced motion (Settings › Accessibility › Remove animations);
   - the top-bar profile button.
4. Launcher icon on the home screen (round and square masks) and the themed monochrome icon (Android 13+ themed icons on). The cold-start splash on Android 12+ (Bitto 96dp, no clipping).
5. Scenery on every tab (the sky stair and the ground band) and the detail hero bands for a single type, a dual type, and dark Electric.
6. Pokémon pictures:
   - the calc attacker and defender cards and the detail hero show the HOME render online;
   - with saved pictures and airplane mode on, the same screens still show HOME (offline pictures);
   - a Pokémon whose HOME picture is missing (any id listed in the app's `sprites/home/missing.txt`) shows its saved gen5 picture;
   - Dex, Home and Speed lists show crisp gen5 sprites.
7. logcat: no FATAL or ANR.

### Risks the controller should watch

- Spec ruling 2: on the 420dpi check phone, 16dp inline glyphs draw at 12.2dp (today 18.3dp), and the empty-state Bitto draws at 36.6dp (today 45.7dp). If either reads too small, the fix is a scale rule in `PixelIcon` or `PixelImage`, not a redraw.
- Coloured glyphs inside KO badges are tinted flat by `PixelImage` (as today), so their shading does not show there.
- Procedural shapes can land a stray pixel on float edges. The tests catch asymmetry and hairlines, and the marked numbers are the place to tune.
- The 1dp scenery cell is 3px at 2.625×, so the sky band grows from 30.5dp to 36.6dp tall and the ground from 15.2dp to 18.3dp. Both sit behind content, with no layout change.
