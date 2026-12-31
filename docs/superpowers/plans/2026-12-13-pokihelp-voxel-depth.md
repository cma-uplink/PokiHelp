# Voxel Depth Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give every raised surface in PokiHelp a stepped voxel-slab side, and replace the bottom navigation bar with a wood (light) / royal indigo (dark) bar with voxel icons on pedestals. Everything goes through the shared design system, so all screens inherit it.

**Architecture:** `Modifier.pixelSurface` gains a `depth` level and a colour `ramp`. When depth is set, the old single hard shadow becomes a staircase of offset copies of the surface's shape, plus a 3dp top highlight. Components choose a depth level, and screens don't change. Voxel icons are isometric prisms rasterised once into 24×24 pixel grids through the existing `PixelArt.grid`. The new `PixelNavigationBar` draws the bar, the pedestals and the active-tab lift itself.

**Tech Stack:** Kotlin 2.5, Jetpack Compose (BOM 2026.12.00, Material 3 1.5.0), JUnit 4 unit tests. No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-13-pokihelp-voxel-depth-design.md`

**Worktree / branch:** `.claude/worktrees/voxel`, branch `part3-voxel`. Its base is commit e0aec8a: the Step 3 shell 89d53ed merged with the Step 2 gallery 86f524f.

**Build and test command (run from the worktree root):** `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`

**Debug gallery:** `adb shell am start -S -n app.pokihelp/app.pokihelp.debug.DesignGalleryActivity --ez dark <true|false> --ei page <n>`. Pages: 0 Tokens, 1 Chrome, 2 Art, 3 Controls, 4 Data, 5 Containers, 6 Sheet, 7 Calc+Trend. adb is `C:/Android/Sdk/platform-tools/adb.exe`, the device is `emulator-5554`, and Git Bash needs `export MSYS_NO_PATHCONV=1`. Save screenshots only under `C:/Claude Projects/PokiHelp/.playwright-mcp/`.

## Global Constraints

- No Hilt, no Room, no dynamic color. No new dependencies.
- No rounded corners and no blurred elevation. Depth is solid offset shapes only, with whole-pixel offsets.
- Pixel art scales by whole numbers only, with `FilterQuality.None`. That means vectors drawn at an integer multiple of their grid.
- Fonts only at the allowed sizes: Silkscreen 16/24/32/48sp, Departure Mono 22/44sp.
- Accessibility is a hard rule:
  - AA contrast (≥ 4.5:1 for text);
  - 48dp touch targets (slab steps are drawn outside the touch box and never shrink it);
  - body ≥ 14sp;
  - icon + word for every status;
  - `contentDescription` on icon-only buttons;
  - a reduced-motion version of every animation (`rememberReducedMotion()`).
- Keep every screen's behaviour, navigation, data and view models.
- All existing unit tests keep passing.
- Slab colours from the spec, verbatim. Light: highlight `#FFFFFF`, step 1 `#D8C49C`, step 2 `#B8A585`, outline `#2A1F35`, card fill `#FFF9EC`. Dark: highlight `#363C78`, step 1 `#15183A`, step 2 `#0B0D26`, outline `#04051A`, card fill `#262A58`.
- Accent (gold) ramp: highlight `#FFE38A`, step 1 `#C99418`, step 2 `#8A5E00`. The outline is the theme outline.
- Slab layer offsets in dp, back to front. High: outline (4, 8), step 2 (4, 6), step 1 (2, 4), step 1 (0, 2). Low: outline (2, 4), step 1 (0, 2).
- Nav bar, light: top half `#3A2414`, bottom half `#2A190C`, trim `#FFC83D` over `#7A3E00`, label `#C9A878`, active label `#FFE38A`, pedestal `#140C06`.
- Nav bar, dark: top half `#2E2560`, bottom half `#231C4C`, trim `#FFC83D` over `#6B4A00`, label `#B9B0E8`, active label `#FFE38A`, pedestal `#1A1440`.
- Nav top border in both themes: 2dp `#04051A`.
- Tab accents: Home `#FF5A5F`, Dex `#4C8DFF`, Calc `#FFC83D`, Teams `#4CC764`, Meta `#B07CFF`.
- After each task: build, install on the emulator, take gallery or app screenshots in light and dark, and attach their paths to the report.

---

### Task 1: Slab primitives in `pixelSurface`

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/Color.kt` (add slab tokens to `PokiExtendedColors` and both instances)
- Create: `app/src/main/java/app/pokihelp/core/designsystem/Slab.kt`
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/PixelModifiers.kt` (`pixelSurface`, both overloads)
- Modify: `app/src/debug/java/app/pokihelp/debug/DesignGalleryActivity.kt` (add a "Slab depth" section to page 3 Controls)
- Test: `app/src/test/java/app/pokihelp/core/designsystem/SlabTest.kt`

**Interfaces:**
- Produces:
  - `enum class SlabDepth { None, Low, High }`
  - `data class SlabRamp(val hi: Color, val step1: Color, val step2: Color, val outline: Color)`
  - `data class SlabLayer(val dx: Float, val dy: Float, val role: SlabRole)`
  - `enum class SlabRole { Step1, Step2, Outline }`
  - `fun slabLayers(depth: SlabDepth, pressProgress: Float): List<SlabLayer>`
  - `fun slabTravel(depth: SlabDepth): Pair<Float, Float>`
  - `fun derivedSlabRamp(fill: Color, outline: Color, hi: Color): SlabRamp`
  - `@Composable fun slabRampFor(fill: Color): SlabRamp`
  - new trailing parameters on the raw `Modifier.pixelSurface(...)`: `depth: SlabDepth = SlabDepth.None, ramp: SlabRamp? = null`
  - new trailing parameter on the convenience overload: `depth: SlabDepth = SlabDepth.None`
  - new `PokiExtendedColors` fields: `slabFill, slabHi, slabStep1, slabStep2, accentHi, accentStep1, accentStep2`

- [ ] **Step 1: Write the failing test** `SlabTest.kt`

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SlabTest {
    @Test fun highAtRestHasFourLayersBackToFront() {
        assertEquals(
            listOf(
                SlabLayer(4f, 8f, SlabRole.Outline), SlabLayer(4f, 6f, SlabRole.Step2),
                SlabLayer(2f, 4f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1),
            ),
            slabLayers(SlabDepth.High, 0f),
        )
    }

    @Test fun lowAtRestHasTwoLayers() {
        assertEquals(listOf(SlabLayer(2f, 4f, SlabRole.Outline), SlabLayer(0f, 2f, SlabRole.Step1)), slabLayers(SlabDepth.Low, 0f))
    }

    @Test fun fullyPressedLeavesOneTwoDpOutlineLine() {
        assertEquals(listOf(SlabLayer(0f, 2f, SlabRole.Outline)), slabLayers(SlabDepth.High, 1f))
        assertEquals(listOf(SlabLayer(0f, 2f, SlabRole.Outline)), slabLayers(SlabDepth.Low, 1f))
    }

    @Test fun halfPressedKeepsOnlyLayersStillBelowTheSurface() {
        // High travel is (4, 6); at p = 0.5 the surface has moved (2, 3).
        assertEquals(
            listOf(SlabLayer(2f, 5f, SlabRole.Outline), SlabLayer(2f, 3f, SlabRole.Step2), SlabLayer(0f, 1f, SlabRole.Step1)),
            slabLayers(SlabDepth.High, 0.5f),
        )
    }

    @Test fun noneHasNoLayersAndNoTravel() {
        assertEquals(emptyList<SlabLayer>(), slabLayers(SlabDepth.None, 0f))
        assertEquals(0f to 0f, slabTravel(SlabDepth.None))
    }

    @Test fun travelMatchesSpec() {
        assertEquals(4f to 6f, slabTravel(SlabDepth.High))
        assertEquals(2f to 2f, slabTravel(SlabDepth.Low))
    }

    @Test fun derivedRampDarkensTowardsOutline() {
        val r = derivedSlabRamp(Color.White, Color.Black, Color.Red)
        assertEquals(Color.Red, r.hi)
        assertEquals(Color.Black, r.outline)
        assertTrue(r.step1.red < 1f && r.step2.red < r.step1.red)
    }

    @Test fun slabTokensMatchSpec() {
        with(PokiLightExtended) {
            assertEquals(Color(0xFFFFF9EC), slabFill); assertEquals(Color(0xFFFFFFFF), slabHi)
            assertEquals(Color(0xFFD8C49C), slabStep1); assertEquals(Color(0xFFB8A585), slabStep2)
        }
        with(PokiDarkExtended) {
            assertEquals(Color(0xFF262A58), slabFill); assertEquals(Color(0xFF363C78), slabHi)
            assertEquals(Color(0xFF15183A), slabStep1); assertEquals(Color(0xFF0B0D26), slabStep2)
        }
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) {
            assertEquals(Color(0xFFFFE38A), e.accentHi); assertEquals(Color(0xFFC99418), e.accentStep1); assertEquals(Color(0xFF8A5E00), e.accentStep2)
        }
    }
}
```

- [ ] **Step 2: Run it and confirm it fails to compile** (unresolved `SlabLayer`, `slabFill` and so on)

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests app.pokihelp.core.designsystem.SlabTest`
Expected: compilation FAIL.

- [ ] **Step 3: Add the tokens to `Color.kt`**

Append to the `PokiExtendedColors` data class (after `bevelLo`):

```kotlin
    val slabFill: Color, val slabHi: Color, val slabStep1: Color, val slabStep2: Color,
    val accentHi: Color, val accentStep1: Color, val accentStep2: Color,
```

In `PokiLightExtended` add:

```kotlin
    slabFill = Color(0xFFFFF9EC), slabHi = Color(0xFFFFFFFF), slabStep1 = Color(0xFFD8C49C), slabStep2 = Color(0xFFB8A585),
    accentHi = Color(0xFFFFE38A), accentStep1 = Color(0xFFC99418), accentStep2 = Color(0xFF8A5E00),
```

In `PokiDarkExtended` add:

```kotlin
    slabFill = Color(0xFF262A58), slabHi = Color(0xFF363C78), slabStep1 = Color(0xFF15183A), slabStep2 = Color(0xFF0B0D26),
    accentHi = Color(0xFFFFE38A), accentStep1 = Color(0xFFC99418), accentStep2 = Color(0xFF8A5E00),
```

Then run `grep -rn "PokiExtendedColors(" app/src` and add the same fields to any other construction it finds. At planning time there was none outside `Color.kt`.

- [ ] **Step 4: Create `Slab.kt`**

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** How thick a raised surface's stepped side is (spec §2.1). Low: chips and small controls. High: cards and buttons. */
enum class SlabDepth { None, Low, High }

enum class SlabRole { Step1, Step2, Outline }

/** Colours for a slab's top highlight and side steps. */
@Immutable
data class SlabRamp(val hi: Color, val step1: Color, val step2: Color, val outline: Color)

/** One copy of the surface's shape drawn behind it, offset by ([dx], [dy]) dp. */
data class SlabLayer(val dx: Float, val dy: Float, val role: SlabRole)

private val HIGH = listOf(
    SlabLayer(4f, 8f, SlabRole.Outline), SlabLayer(4f, 6f, SlabRole.Step2),
    SlabLayer(2f, 4f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1),
)
private val LOW = listOf(SlabLayer(2f, 4f, SlabRole.Outline), SlabLayer(0f, 2f, SlabRole.Step1))

/** How far (dp, x to y) a fully pressed slab moves: it lands 2dp above its deepest layer. */
fun slabTravel(depth: SlabDepth): Pair<Float, Float> = when (depth) {
    SlabDepth.None -> 0f to 0f
    SlabDepth.Low -> 2f to 2f
    SlabDepth.High -> 4f to 6f
}

/**
 * Layers back to front, relative to the surface after it has moved by [pressProgress] × [slabTravel].
 * A layer is kept only while it still shows below the surface (dy > 0 and dx >= 0).
 */
fun slabLayers(depth: SlabDepth, pressProgress: Float): List<SlabLayer> {
    val base = when (depth) { SlabDepth.None -> return emptyList(); SlabDepth.Low -> LOW; SlabDepth.High -> HIGH }
    val (tx, ty) = slabTravel(depth)
    return base.map { it.copy(dx = it.dx - tx * pressProgress, dy = it.dy - ty * pressProgress) }
        .filter { it.dy > 0f && it.dx >= 0f }
}

/** For fills without a spec ramp: steps blend 30% and 55% of the way to the outline. */
fun derivedSlabRamp(fill: Color, outline: Color, hi: Color): SlabRamp =
    SlabRamp(hi, lerp(fill, outline, 0.30f), lerp(fill, outline, 0.55f), outline)

/** Spec ramp for the card fill and the gold accent, a derived ramp for anything else. */
@Composable
fun slabRampFor(fill: Color): SlabRamp {
    val p = MaterialTheme.pokiColors
    val c = MaterialTheme.colorScheme
    return when (fill) {
        p.slabFill -> SlabRamp(p.slabHi, p.slabStep1, p.slabStep2, c.outline)
        c.primaryContainer, c.primary -> SlabRamp(p.accentHi, p.accentStep1, p.accentStep2, c.outline)
        else -> derivedSlabRamp(fill, c.outline, p.bevelHi)
    }
}
```

- [ ] **Step 5: Draw slabs in `PixelModifiers.kt`**

Add this private helper next to `drawShadow`:

```kotlin
/** The stepped side (spec §2.1): copies of the shape behind the surface, offsets snapped to whole pixels. */
private fun DrawScope.drawSlab(shape: PixelCornerShape, depth: SlabDepth, ramp: SlabRamp, pressProgress: Float) {
    for (l in slabLayers(depth, pressProgress)) {
        val color = when (l.role) { SlabRole.Step1 -> ramp.step1; SlabRole.Step2 -> ramp.step2; SlabRole.Outline -> ramp.outline }
        translate((l.dx * density).roundToInt().toFloat(), (l.dy * density).roundToInt().toFloat()) {
            drawPath(shape.path(size, density), color)
        }
    }
}

/** 3dp highlight band along the top, just inside the 2dp border. */
private fun DrawScope.drawTopHighlight(shape: PixelCornerShape, color: Color) {
    val b = 2.dp.snapPx(density)
    clipPath(shape.path(size, density, b)) {
        drawRect(color, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Size(size.width, b + 3.dp.snapPx(density)))
    }
}
```

Replace the raw `pixelSurface` with the version below. The signature is unchanged apart from the two new trailing parameters.

```kotlin
fun Modifier.pixelSurface(
    shape: PixelCornerShape,
    fill: Color,
    borderColor: Color,
    shadowColor: Color,
    shadowOffset: Dp,
    bevel: Boolean,
    bevelHi: Color,
    bevelLo: Color,
    pressed: Boolean = false,
    enabled: Boolean = true,
    pressProgress: Float = if (pressed) 1f else 0f,
    depth: SlabDepth = SlabDepth.None,
    ramp: SlabRamp? = null,
): Modifier {
    val slab = depth != SlabDepth.None && ramp != null
    return this
        .graphicsLayer {
            if (slab) {
                val (tx, ty) = slabTravel(depth)
                translationX = (tx * density * pressProgress).roundToInt().toFloat()
                translationY = (ty * density * pressProgress).roundToInt().toFloat()
            } else {
                val t = (shadowOffset.snapPx(density) * pressProgress).roundToInt().toFloat()
                translationX = t
                translationY = t
            }
            alpha = if (enabled) 1f else 0.45f
        }
        .drawBehind {
            if (enabled) { if (slab) drawSlab(shape, depth, ramp!!, pressProgress) else drawShadow(shape, shadowOffset * (1f - pressProgress), shadowColor) }
            drawPath(shape.path(size, density), fill)
            if (slab && enabled) drawTopHighlight(shape, if (pressProgress >= 0.5f) ramp!!.step1 else ramp!!.hi)
            else if (bevel && enabled) {
                val down = pressProgress >= 0.5f
                drawBevel(shape, if (down) bevelLo else bevelHi, if (down) bevelHi else bevelLo, 2.dp, 2.dp)
            }
            drawBorder(shape, 2.dp, borderColor)
        }
}
```

Update the KDoc above it to say: "With [depth] and [ramp], the side is a stepped slab (spec §2.1) instead of the hard shadow and bevel."

In the convenience overload, add `depth: SlabDepth = SlabDepth.None` as the last parameter and pass it on:

```kotlin
        enabled = enabled, pressProgress = pressProgress,
        depth = depth, ramp = if (depth == SlabDepth.None) null else slabRampFor(fill),
```

- [ ] **Step 6: Run the tests and confirm they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest`
Expected: PASS. `SlabTest` passes and every older test still passes.

- [ ] **Step 7: Gallery section.** On page 3 (Controls) of `DesignGalleryActivity.kt`, add a section labelled "Slab depth" with three rows. Each row is a 120×56dp box built with the convenience `Modifier.pixelSurface(PixelShapes.c4, fill = …, depth = …)`, with a text label inside.
  - Row 1 is the card fill (`MaterialTheme.pokiColors.slabFill`) at `None`, `Low` and `High`.
  - Row 2 is the gold fill (`colorScheme.primaryContainer`) at `Low` and `High`.
  - Row 3 is one `High` card slab that is pressable. Use `rememberPixelPressed` with a `MutableInteractionSource` and `Modifier.clickable(interactionSource, indication = null) {}`, and pass its `pressProgress` in.
  - Leave 12dp between rows so the 8dp-deep steps don't overlap.

- [ ] **Step 8: Build, install, screenshot.** Run the build command. Then install `app/build/outputs/apk/debug/app-debug.apk` and capture page 3 in light and dark to `.playwright-mcp/voxel-t1-light.png` and `.playwright-mcp/voxel-t1-dark.png`.
  - Check the light `High` card visually: the steps run cream to tan to brown to ink from top-left to bottom-right, with no gaps.
  - Sample pixels to check the step colours: the pixel just below the bottom border of the light `High` card must be `#D8C49C`.

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/Color.kt app/src/main/java/app/pokihelp/core/designsystem/Slab.kt app/src/main/java/app/pokihelp/core/designsystem/PixelModifiers.kt app/src/debug/java/app/pokihelp/debug/DesignGalleryActivity.kt app/src/test/java/app/pokihelp/core/designsystem/SlabTest.kt
git commit -m "Add voxel slab depth to pixelSurface: stepped side, top highlight, press into the side"
```

---

### Task 2: Components adopt slab depth

**Files (modify):** every component in `app/src/main/java/app/pokihelp/core/designsystem/components/` that calls `pixelSurface` or `PixelSurface`, plus `TypeChip.kt` and `SpriteSlot.kt`. Run `grep -ln "pixelSurface\|PixelSurface(" app/src/main/java/app/pokihelp/core/designsystem/components` to get the list. At planning time it was: `CalcResultCard.kt, KoVerdictBadge.kt, PixelButton.kt, PixelFilterChip.kt, PixelSearchBar.kt, PixelSnackbar.kt, PixelSurface.kt, SegmentedControl.kt, SpSlider.kt, TeamCard.kt, ThreatMatrixCell.kt, WeaknessGroup.kt`, plus any `SectionCard.kt` call. `PixelNavigationBar.kt` is excluded because Task 4 replaces it.
- Test: `app/src/test/java/app/pokihelp/core/designsystem/components/SlabDepthMappingTest.kt`

**Interfaces:**
- Consumes (from Task 1): `SlabDepth`, `SlabRamp`, `slabRampFor(fill)`, `derivedSlabRamp`, and the raw `pixelSurface(..., depth, ramp)`.
- Produces:
  - `fun depthForShadow(shadow: Dp): SlabDepth`, in `Slab.kt`.
  - `PixelSurface(...)` gains `depth: SlabDepth = depthForShadow(shadow)` and `ramp: SlabRamp? = null`. When `ramp` is null it uses `slabRampFor(color)`.

**The mapping rule (spec §3.1.3):** each call keeps its current `shadowOffset` / `shadow` value and gains a depth from it.
- 0dp gives `None`.
- More than 0 and up to 2dp gives `Low`.
- More than 2dp gives `High`.

The ramp is `slabRampFor(fill)`, except for type-coloured surfaces, which use `SlabRamp(hi = pokiColors.bevelHi, step1 = t.accent, step2 = t.rim, outline = colorScheme.outline)`.

- [ ] **Step 1: Write the failing test**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.depthForShadow
import org.junit.Assert.assertEquals
import org.junit.Test

class SlabDepthMappingTest {
    @Test fun shadowOffsetsMapToDepthLevels() {
        assertEquals(SlabDepth.None, depthForShadow(0.dp))
        assertEquals(SlabDepth.Low, depthForShadow(2.dp))
        assertEquals(SlabDepth.High, depthForShadow(4.dp))
    }
}
```

- [ ] **Step 2: Run it and confirm it fails** (unresolved `depthForShadow`).

- [ ] **Step 3: Add to `Slab.kt`**

```kotlin
/** Existing hard-shadow sizes map onto slab levels: 0dp flat, up to 2dp Low, more High. */
fun depthForShadow(shadow: androidx.compose.ui.unit.Dp): SlabDepth = when {
    shadow.value <= 0f -> SlabDepth.None
    shadow.value <= 2f -> SlabDepth.Low
    else -> SlabDepth.High
}
```

- [ ] **Step 4: `PixelSurface.kt`.** Add `depth: SlabDepth = depthForShadow(shadow)` and `ramp: SlabRamp? = null` to the parameter list, after `shadowColor`. Then pass `depth = depth, ramp = ramp ?: slabRampFor(color)` to the inner `Modifier.pixelSurface(...)` call. Because of this, `PixelButton` and `PixelFilterChip`, which use `PixelSurface`, get High and Low depth with no edits.

- [ ] **Step 5: Direct `Modifier.pixelSurface(...)` calls.** For each one, append `depth = depthForShadow(<its shadowOffset>), ramp = slabRampFor(<its fill>)`. Worked example (`SegmentedControl.kt`):

```kotlin
        modifier.height(52.dp).selectableGroup().pixelSurface(
            shape = PixelShapes.c4, fill = c.surfaceContainerHighest, borderColor = c.outline, shadowColor = ext.shadow,
            shadowOffset = 2.dp, bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = depthForShadow(2.dp), ramp = slabRampFor(c.surfaceContainerHighest),
        ).padding(2.dp),
```

Apply the same change in `CalcResultCard`, `KoVerdictBadge`, `PixelSearchBar`, `SpSlider` (thumb and value box), `TeamCard`, `ThreatMatrixCell` and `WeaknessGroup`. For convenience-overload calls such as `PixelSnackbar`, add `depth = depthForShadow(2.dp)`.

- [ ] **Step 6: Card fill.** Wherever a card surface (`SectionCard`, `TeamCard`, any "card" `PixelSurface`) uses `surfaceContainerLowest` or `surfaceContainerLow` as its card fill, switch it to `MaterialTheme.pokiColors.slabFill`, which is `#FFF9EC` in light and `#262A58` in dark (spec §2.1). Fields and search bars keep their current fill.

- [ ] **Step 7: `TypeChip.kt`.** Replace the clip, background and rim `drawBehind` chain with a Low slab in the type ramp:

```kotlin
    val c = LocalPokiTypeColors.current[type]
    val ext = MaterialTheme.pokiColors
    val outline = MaterialTheme.colorScheme.outline
    Box(
        modifier.height(size.height).pixelSurface(
            shape = PixelShapes.c2, fill = c.chip, borderColor = outline, shadowColor = ext.shadow, shadowOffset = 2.dp,
            bevel = false, bevelHi = ext.bevelHi, bevelLo = ext.bevelLo,
            depth = SlabDepth.Low, ramp = SlabRamp(ext.bevelHi, c.accent, c.rim, outline),
        ).padding(horizontal = if (size == ChipSize.Sm) 6.dp else 8.dp),
        contentAlignment = Alignment.Center,
    ) { PixelText(type.replaceFirstChar { it.uppercase() }, color = c.onChip) }
```

The chip gains a 2dp border, so check that `ChipSize` heights still fit their text. If the text clips, raise the padding, not the font size.

- [ ] **Step 8: `SpriteSlot.kt`.** Wrap the tile in the same Low type ramp. Replace `.clip(...).background(containerColor ?: t.tint)` with:

```kotlin
.pixelSurface(
    shape = if (size <= 32.dp) PixelShapes.c2 else PixelShapes.c4, fill = containerColor ?: t.tint,
    borderColor = MaterialTheme.colorScheme.outline, shadowColor = MaterialTheme.pokiColors.shadow, shadowOffset = 2.dp,
    bevel = false, bevelHi = MaterialTheme.pokiColors.bevelHi, bevelLo = MaterialTheme.pokiColors.bevelLo,
    depth = SlabDepth.Low, ramp = SlabRamp(MaterialTheme.pokiColors.bevelHi, t.accent, t.rim, MaterialTheme.colorScheme.outline),
).clip(if (size <= 32.dp) PixelShapes.c2 else PixelShapes.c4)
```

Keep `semantics` before it and the inner content unchanged.

- [ ] **Step 9: Spacing check.** High slabs paint 8dp below and 4dp to the right of their bounds, and Low slabs paint 4dp below and 2dp to the right. Open every gallery page (0–7) in light and dark. Where a step overlaps a neighbour or gets clipped by a parent, do one of two things:
  - add bottom/end padding at the component's container, inside the component file, not in screens;
  - or drop that call to `Low`.

  Record each change in the report.

- [ ] **Step 10: Run the tests and build.** Run the build command. Expected: PASS.

- [ ] **Step 11: Screenshots.** Capture gallery pages 3, 4, 5 and 7 in light and dark as `.playwright-mcp/voxel-t2-p<page>-<light|dark>.png`. Then open the app Home tab and capture `voxel-t2-home-<light|dark>.png`.

- [ ] **Step 12: Commit**

```bash
git add -A app/src/main/java/app/pokihelp/core/designsystem app/src/test/java/app/pokihelp/core/designsystem
git commit -m "Give design-system components voxel slab depth: cards and buttons high, chips and controls low"
```

---

### Task 3: Voxel icon rasteriser and the five nav icons

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/art/VoxelArt.kt`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/art/VoxelIcons.kt`
- Modify: `app/src/debug/java/app/pokihelp/debug/DesignGalleryActivity.kt` (page 2 Art: add a "Voxel icons" row)
- Test: `app/src/test/java/app/pokihelp/core/designsystem/art/VoxelArtTest.kt`

**Interfaces:**
- Consumes: `PixelArt.grid(name: String, rows: List<String>, palette: Map<Char, Color>): ImageVector` (existing; `'.'` is empty)
- Produces:
  - `data class Prism(...)`, `fun rasterize(...)` and `fun icon(...)` in `object VoxelArt`, with the exact signatures shown in Step 3
  - `object VoxelIcons { val home; val dex; val calc; val teams; val meta }`, each an `ImageVector` on a 24×24 grid

- [ ] **Step 1: Write the failing test**

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoxelArtTest {
    private val top = Color(0xFFFF0000); private val left = Color(0xFF00FF00); private val right = Color(0xFF0000FF); private val ink = Color.Black

    @Test fun cubeShowsThreeFacesAndAnOutline() {
        val g = VoxelArt.rasterize(listOf(VoxelArt.Prism(0f, 0f, 0f, 1f, 1f, 1f, top, left, right)), 24, ink)
        assertEquals(24, g.size); assertTrue(g.all { it.size == 24 })
        val colors = g.flatten().filterNotNull().toSet()
        assertTrue(colors.containsAll(listOf(top, left, right, ink)))
    }

    @Test fun topFaceSitsAboveTheSideFaces() {
        val g = VoxelArt.rasterize(listOf(VoxelArt.Prism(0f, 0f, 0f, 1f, 1f, 1f, top, left, right)), 24, ink)
        fun firstRow(c: Color) = g.indexOfFirst { row -> row.any { it == c } }
        assertTrue(firstRow(top) < firstRow(left)); assertTrue(firstRow(top) < firstRow(right))
    }

    @Test fun outlineSurroundsTheSilhouette() {
        val g = VoxelArt.rasterize(listOf(VoxelArt.Prism(0f, 0f, 0f, 1f, 1f, 1f, top, left, right)), 24, ink)
        for (y in g.indices) for (x in g[y].indices) {
            val c = g[y][x] ?: continue
            if (c == ink) continue
            for ((dx, dy) in listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0)) assertTrue(g.getOrNull(y + dy)?.getOrNull(x + dx) != null)
        }
    }

    @Test fun navIconsAre24AndColourful() {
        for (v in listOf(VoxelIcons.home, VoxelIcons.dex, VoxelIcons.calc, VoxelIcons.teams, VoxelIcons.meta)) {
            assertEquals(24f, v.viewportWidth); assertEquals(24f, v.viewportHeight)
        }
        for (p in listOf(VoxelIcons.homePrisms, VoxelIcons.dexPrisms, VoxelIcons.calcPrisms, VoxelIcons.teamsPrisms, VoxelIcons.metaPrisms)) {
            val distinct = VoxelArt.rasterize(p, 24, VoxelIcons.INK).flatten().filterNotNull().toSet()
            assertTrue(distinct.size >= 4)
        }
    }
}
```

- [ ] **Step 2: Run it and confirm it fails** (unresolved `VoxelArt`).

- [ ] **Step 3: Create `VoxelArt.kt`**

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.max

/** Isometric (2:1) prisms rasterised to a square pixel grid: the nav's voxel icons (spec §2.3). */
object VoxelArt {
    /** Box at ([x], [y], [z]) with size [w]×[d]×[h] voxel units; [left] is the +y face, [right] the +x face. */
    data class Prism(val x: Float, val y: Float, val z: Float, val w: Float, val d: Float, val h: Float, val top: Color, val left: Color, val right: Color)

    private class Pt(val x: Float, val y: Float)
    private fun p(x: Float, y: Float, z: Float) = Pt(x - y, (x + y) / 2f - z)

    private fun faces(q: Prism): List<Pair<List<Pt>, Color>> = with(q) {
        val t = listOf(p(x, y, z + h), p(x + w, y, z + h), p(x + w, y + d, z + h), p(x, y + d, z + h))
        val l = listOf(p(x, y + d, z + h), p(x + w, y + d, z + h), p(x + w, y + d, z), p(x, y + d, z))
        val r = listOf(p(x + w, y, z + h), p(x + w, y + d, z + h), p(x + w, y + d, z), p(x + w, y, z))
        listOf(l to left, r to right, t to top)
    }

    private fun inside(poly: List<Pt>, px: Float, py: Float): Boolean {
        var sign = 0
        for (i in poly.indices) {
            val a = poly[i]; val b = poly[(i + 1) % poly.size]
            val cross = (b.x - a.x) * (py - a.y) - (b.y - a.y) * (px - a.x)
            if (cross != 0f) { val s = if (cross > 0) 1 else -1; if (sign == 0) sign = s else if (s != sign) return false }
        }
        return true
    }

    /** Grid rows of colours (null = empty). Painter's order by x+y+z; 1px [ink] outline around the silhouette; 1px margin kept for it. */
    fun rasterize(prisms: List<Prism>, size: Int, ink: Color): List<List<Color?>> {
        val polys = prisms.sortedBy { it.x + it.y + it.z }.flatMap(::faces)
        val pts = polys.flatMap { it.first }
        val minX = pts.minOf { it.x }; val maxX = pts.maxOf { it.x }; val minY = pts.minOf { it.y }; val maxY = pts.maxOf { it.y }
        val span = max(maxX - minX, maxY - minY)
        val scale = (size - 2) / span
        val ox = (size - (maxX - minX) * scale) / 2f; val oy = (size - (maxY - minY) * scale) / 2f
        val grid = MutableList(size) { MutableList<Color?>(size) { null } }
        for (row in 0 until size) for (col in 0 until size) {
            val wx = minX + (col + 0.5f - ox) / scale; val wy = minY + (row + 0.5f - oy) / scale
            for ((poly, c) in polys) if (inside(poly, wx, wy)) grid[row][col] = c
        }
        val filled = grid.map { it.toList() }
        for (row in 0 until size) for (col in 0 until size) if (filled[row][col] == null) {
            val touches = listOf(0 to 1, 1 to 0, 0 to -1, -1 to 0).any { (dx, dy) -> filled.getOrNull(row + dy)?.getOrNull(col + dx) != null }
            if (touches) grid[row][col] = ink
        }
        return grid
    }

    fun icon(name: String, prisms: List<Prism>, size: Int, ink: Color): ImageVector {
        val g = rasterize(prisms, size, ink)
        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val palette = g.flatten().filterNotNull().distinct().mapIndexed { i, c -> chars[i] to c }.toMap()
        val byColor = palette.entries.associate { (k, v) -> v to k }
        val rows = g.map { r -> r.joinToString("") { c -> c?.let { byColor.getValue(it).toString() } ?: "." } }
        return PixelArt.grid(name, rows, palette)
    }
}
```

- [ ] **Step 4: Create `VoxelIcons.kt`.** The prism data is taken from the approved mockup generator. H, M and L are each tab's highlight, main and low colours.

```kotlin
package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.VoxelArt.Prism

/** The five bottom-bar voxel icons (spec §2.3), 24×24, original drawings. Draw at 24, 48 or 72dp only. */
object VoxelIcons {
    val INK = Color(0xFF04051A)
    private val CRT = Color(0xFFFFF4D8); private val CRM = Color(0xFFE2CFA0); private val CRL = Color(0xFFB8A57A)
    private data class Ramp(val h: Color, val m: Color, val l: Color)
    private val RED = Ramp(Color(0xFFFF9DA0), Color(0xFFFF5A5F), Color(0xFFC8343B))
    private val BLUE = Ramp(Color(0xFF9CC0FF), Color(0xFF4C8DFF), Color(0xFF2B5FC4))
    private val GOLD = Ramp(Color(0xFFFFE38A), Color(0xFFFFC83D), Color(0xFFC99418))
    private val GREEN = Ramp(Color(0xFF9BE8A8), Color(0xFF4CC764), Color(0xFF2C8F41))
    private val PURPLE = Ramp(Color(0xFFD4B8FF), Color(0xFFB07CFF), Color(0xFF7A4CC8))
    private fun pr(x: Float, y: Float, z: Float, w: Float, d: Float, h: Float, r: Ramp) = Prism(x, y, z, w, d, h, r.h, r.m, r.l)

    internal val homePrisms = listOf(
        Prism(0f, 0f, 0f, 4f, 4f, 2.6f, CRT, CRM, CRL),
        pr(-0.3f, -0.3f, 2.6f, 4.6f, 4.6f, 0.8f, RED), pr(0.5f, 0.5f, 3.4f, 3f, 3f, 0.8f, RED), pr(1.3f, 1.3f, 4.2f, 1.4f, 1.4f, 0.7f, RED),
        Prism(1.6f, 4f, 0f, 1f, 0.05f, 1.6f, INK, Color(0xFF2A1F35), INK),
    )
    internal val dexPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 3f, 1.2f, BLUE),
        Prism(0.5f, 0.4f, 1.2f, 2.2f, 2.2f, 0.25f, Color(0xFF9BE8FF), Color(0xFF4CB8E0), Color(0xFF2A7FA0)),
        pr(3.0f, 1.9f, 1.2f, 0.6f, 0.6f, 0.35f, GOLD),
    )
    internal val calcPrisms = listOf(
        pr(0f, 0f, 0f, 3f, 1.4f, 4.4f, GOLD),
        Prism(0.35f, 1.4f, 2.9f, 2.3f, 0.08f, 1.1f, Color(0xFF1C2A2A), Color(0xFF1C2A2A), INK),
        Prism(0.4f, 1.4f, 1.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM), Prism(1.2f, 1.4f, 1.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM),
        pr(2.0f, 1.4f, 1.6f, 0.6f, 0.12f, 0.6f, RED),
        Prism(0.4f, 1.4f, 0.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM), Prism(1.2f, 1.4f, 0.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM),
        Prism(2.0f, 1.4f, 0.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM),
    )
    internal val teamsPrisms = listOf(
        pr(2.4f, 0f, 0f, 1.6f, 1.6f, 1.6f, GREEN), Prism(2.7f, 0.3f, 1.6f, 1.0f, 1.0f, 1.0f, CRT, CRM, CRL),
        pr(0f, 2.2f, 0f, 1.8f, 1.8f, 1.8f, GREEN), Prism(0.35f, 2.55f, 1.8f, 1.1f, 1.1f, 1.1f, CRT, CRM, CRL),
    )
    internal val metaPrisms = listOf(
        pr(0f, 3.2f, 0f, 1.2f, 1.2f, 1.2f, PURPLE), pr(1.6f, 1.6f, 0f, 1.2f, 1.2f, 2.4f, PURPLE), pr(3.2f, 0f, 0f, 1.2f, 1.2f, 3.8f, PURPLE),
    )

    val home: ImageVector by lazy { VoxelArt.icon("voxel-home", homePrisms, 24, INK) }
    val dex: ImageVector by lazy { VoxelArt.icon("voxel-dex", dexPrisms, 24, INK) }
    val calc: ImageVector by lazy { VoxelArt.icon("voxel-calc", calcPrisms, 24, INK) }
    val teams: ImageVector by lazy { VoxelArt.icon("voxel-teams", teamsPrisms, 24, INK) }
    val meta: ImageVector by lazy { VoxelArt.icon("voxel-meta", metaPrisms, 24, INK) }
}
```

- [ ] **Step 5: Run the tests and confirm they pass.** Run the build command. Expected: PASS.

- [ ] **Step 6: Gallery.** On page 2 (Art), add a "Voxel icons" row. It shows the five icons at 48dp with `PixelImage(icon, 24, 48.dp, contentDescription = <name>)`, on a strip filled `#3A2414` and then again on a strip filled `#2E2560`.

- [ ] **Step 7: Art check.** Build, install and capture page 2 in light as `.playwright-mcp/voxel-t3-icons.png`. Each icon must read clearly at 48dp:
  - house with a red roof;
  - blue dex device with a cyan screen;
  - gold calculator with keys;
  - two green-and-cream balls;
  - three purple bars rising.

  If a detail vanishes at 24px (for example the house door), you may adjust that prism's size in `VoxelIcons.kt`. Note any change in the report.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/art/VoxelArt.kt app/src/main/java/app/pokihelp/core/designsystem/art/VoxelIcons.kt app/src/test/java/app/pokihelp/core/designsystem/art/VoxelArtTest.kt app/src/debug/java/app/pokihelp/debug/DesignGalleryActivity.kt
git commit -m "Add the voxel icon rasteriser and the five bottom-bar voxel icons"
```

---

### Task 4: Voxel navigation bar

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/Color.kt` (nav tokens and `PokiNavAccents`)
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/PokiMotion.kt` (`navHopMs`, `navHopSteps`, `navLiftDp`)
- Rewrite: `app/src/main/java/app/pokihelp/core/designsystem/components/PixelNavigationBar.kt`
- Modify: `app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt` (the `navItems` list and the two previews around lines 187 and 318–320)
- Test: `app/src/test/java/app/pokihelp/core/designsystem/NavColorsTest.kt`

**Interfaces:**
- Consumes: `VoxelIcons.*` (Task 3); `SpriteSlotArt.pedestal(size: PedestalSize, top: Color, side: Color, highlight: Color): ImageVector`; `PixelImage(vector, artPx, targetDp, contentDescription, modifier)`; `PixelText`; `rememberReducedMotion()`; `PokiMotion.stepEasing(n)`.
- Produces:
  - `class PixelNavItem(val label: String, val icon: ImageVector, val accent: Color)`
  - `object PokiNavAccents { val home; val dex; val calc; val teams; val meta }`
  - new `PokiExtendedColors` fields: `navTop, navBottom, navTrim, navTrimDark, navLabel, navLabelActive, navPedestal, navBorder`

- [ ] **Step 1: Write the failing test** (this also proves the label contrast)

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavColorsTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test fun navTokensMatchSpec() {
        with(PokiLightExtended) {
            assertEquals(Color(0xFF3A2414), navTop); assertEquals(Color(0xFF2A190C), navBottom)
            assertEquals(Color(0xFF7A3E00), navTrimDark); assertEquals(Color(0xFFC9A878), navLabel); assertEquals(Color(0xFF140C06), navPedestal)
        }
        with(PokiDarkExtended) {
            assertEquals(Color(0xFF2E2560), navTop); assertEquals(Color(0xFF231C4C), navBottom)
            assertEquals(Color(0xFF6B4A00), navTrimDark); assertEquals(Color(0xFFB9B0E8), navLabel); assertEquals(Color(0xFF1A1440), navPedestal)
        }
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) {
            assertEquals(Color(0xFFFFC83D), e.navTrim); assertEquals(Color(0xFFFFE38A), e.navLabelActive); assertEquals(Color(0xFF04051A), e.navBorder)
        }
    }

    @Test fun navLabelsPassAaOnBothHalvesOfTheBar() {
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) for (bg in listOf(e.navTop, e.navBottom)) {
            assertTrue(contrast(e.navLabel, bg) >= 4.5f); assertTrue(contrast(e.navLabelActive, bg) >= 4.5f)
        }
    }

    @Test fun tabAccentsMatchSpec() {
        assertEquals(Color(0xFFFF5A5F), PokiNavAccents.home); assertEquals(Color(0xFF4C8DFF), PokiNavAccents.dex)
        assertEquals(Color(0xFFFFC83D), PokiNavAccents.calc); assertEquals(Color(0xFF4CC764), PokiNavAccents.teams)
        assertEquals(Color(0xFFB07CFF), PokiNavAccents.meta)
    }
}
```

- [ ] **Step 2: Run it and confirm it fails** (unresolved `navTop` and so on).

- [ ] **Step 3: Tokens.** Add this to the `PokiExtendedColors` data class:

```kotlin
    val navTop: Color, val navBottom: Color, val navTrim: Color, val navTrimDark: Color,
    val navLabel: Color, val navLabelActive: Color, val navPedestal: Color, val navBorder: Color,
```

Light instance:

```kotlin
    navTop = Color(0xFF3A2414), navBottom = Color(0xFF2A190C), navTrim = Color(0xFFFFC83D), navTrimDark = Color(0xFF7A3E00),
    navLabel = Color(0xFFC9A878), navLabelActive = Color(0xFFFFE38A), navPedestal = Color(0xFF140C06), navBorder = Color(0xFF04051A),
```

Dark instance:

```kotlin
    navTop = Color(0xFF2E2560), navBottom = Color(0xFF231C4C), navTrim = Color(0xFFFFC83D), navTrimDark = Color(0xFF6B4A00),
    navLabel = Color(0xFFB9B0E8), navLabelActive = Color(0xFFFFE38A), navPedestal = Color(0xFF1A1440), navBorder = Color(0xFF04051A),
```

Then add at the end of `Color.kt`:

```kotlin
/** Each bottom-bar tab's own colour: the active pedestal (spec §2.3). Same in both themes. */
object PokiNavAccents {
    val home = Color(0xFFFF5A5F)
    val dex = Color(0xFF4C8DFF)
    val calc = Color(0xFFFFC83D)
    val teams = Color(0xFF4CC764)
    val meta = Color(0xFFB07CFF)
}
```

- [ ] **Step 4: Motion constants.** Add to `PokiMotion`:

```kotlin
    const val navHopMs = 180
    const val navHopSteps = 3
    const val navLiftDp = 6
```

- [ ] **Step 5: Rewrite `PixelNavigationBar.kt`**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.PokiNavAccents
import app.pokihelp.core.designsystem.art.PedestalSize
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.SpriteSlotArt
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round

class PixelNavItem(val label: String, val icon: ImageVector, val accent: Color)

/** Voxel bottom bar (spec §2.3): wood (light) / royal indigo (dark) with gold trim; voxel icons on pedestals; active tab lifts. */
@Composable
fun PixelNavigationBar(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val n = MaterialTheme.pokiColors
    Column(
        modifier.fillMaxWidth().drawBehind {
            val b = round(2.dp.toPx())
            drawRect(n.navBottom)
            drawRect(n.navTop, Offset.Zero, Size(size.width, (88.dp.toPx() / 2f)))
            drawRect(n.navBorder, Offset.Zero, Size(size.width, b))
            drawRect(n.navTrim, Offset(0f, b), Size(size.width, b))
            drawRect(n.navTrimDark, Offset(0f, 2 * b), Size(size.width, b))
        }.windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(
            Modifier.fillMaxWidth().height(88.dp).padding(top = 6.dp, bottom = 8.dp).selectableGroup(),
            horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.Bottom,
        ) {
            items.forEachIndexed { i, item -> NavKey(item, i == selected, { onSelect(i) }, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun NavKey(item: PixelNavItem, on: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val n = MaterialTheme.pokiColors
    val reduced = rememberReducedMotion()
    val spec = if (reduced) snap() else tween<androidx.compose.ui.unit.Dp>(PokiMotion.navHopMs, easing = PokiMotion.stepEasing(PokiMotion.navHopSteps))
    val lift by animateDpAsState(if (on) PokiMotion.navLiftDp.dp else 0.dp, spec, label = "navLift")
    val iconSize = if (on) 48.dp else 24.dp
    val top = if (on) item.accent else n.navPedestal
    val pedestal = remember(top) {
        SpriteSlotArt.pedestal(
            PedestalSize.Medium, top = top, side = lerp(top, Color.Black, 0.45f),
            highlight = if (on) lerp(item.accent, Color.White, 0.4f) else top,
        )
    }
    Column(
        modifier.heightIn(min = 48.dp).selectable(selected = on, onClick = onClick, role = Role.Tab),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp, 54.dp).alpha(if (on) 1f else 0.75f), contentAlignment = Alignment.BottomCenter) {
            PixelImage(pedestal, PedestalSize.Medium.width, 40.dp, null, Modifier.padding(bottom = 0.dp))
            PixelImage(item.icon, 24, iconSize, null, Modifier.padding(bottom = 6.dp).offset(y = -lift))
        }
        PixelText(item.label, color = if (on) n.navLabelActive else n.navLabel)
    }
}

internal val previewNavItems = listOf(
    PixelNavItem("Home", VoxelIcons.home, PokiNavAccents.home), PixelNavItem("Dex", VoxelIcons.dex, PokiNavAccents.dex),
    PixelNavItem("Calc", VoxelIcons.calc, PokiNavAccents.calc), PixelNavItem("Teams", VoxelIcons.teams, PokiNavAccents.teams),
    PixelNavItem("Meta", VoxelIcons.meta, PokiNavAccents.meta),
)

@Composable
internal fun NavigationBarSamples() = Column {
    PixelNavigationBar(previewNavItems, 0, {})
    PixelNavigationBar(previewNavItems, 2, {})
}

@Preview(showBackground = true) @Composable private fun NavLight() = PokiHelpTheme(darkTheme = false) { Surface { NavigationBarSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun NavDark() = PokiHelpTheme(darkTheme = true) { Surface { NavigationBarSamples() } }
```

Notes for the implementer:
- Inactive icons draw at 24dp (1×) and the active one at 48dp (2×). Both are whole-number scales of the 24px art.
- The label is the tab's accessible name. `PixelText` sets `contentDescription` to the label, and `selectable(role = Role.Tab)` announces the selected state.
- Inside the row, the touch target is the whole weighted column, at least 48dp tall.
- Check that `PixelImage` is reachable from this package. It is public in `art/PixelArt.kt`.

- [ ] **Step 6: App wiring.** In `PokiHelpAppUi.kt`, change the `navItems` list to use `PixelNavItem(label, VoxelIcons.<tab>, PokiNavAccents.<tab>)` for Home, Dex, Calc, Teams and Meta. Keep the order and labels. Add the imports. The previews at lines 318–320 compile unchanged once `navItems` is updated.

- [ ] **Step 7: Run the tests and build.** Run the build command. Expected: PASS.

- [ ] **Step 8: Emulator check.** Open the app in light and dark, select each tab in turn, and capture `.playwright-mcp/voxel-t4-nav-<light|dark>-<tab>.png` for Home and Calc at least. Then do these checks:
  - **Reduced motion.** Turn on Settings → Reduce motion and switch tabs. The lift must be instant.
  - **Accessibility tree.** In a `uiautomator dump`, each key must show `selected` correctly and keep its word label.

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/Color.kt app/src/main/java/app/pokihelp/core/designsystem/PokiMotion.kt app/src/main/java/app/pokihelp/core/designsystem/components/PixelNavigationBar.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/core/designsystem/NavColorsTest.kt
git commit -m "Replace the bottom bar with the voxel nav: wood/indigo bar, gold trim, voxel icons on pedestals, active lift"
```

---

### Task 5: Top app bar: title that always fits, slab controls

**Files:**
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/components/PixelTopAppBar.kt`
- Test: `app/src/test/java/app/pokihelp/core/designsystem/components/TitleFitTest.kt`

**Problem (seen on the device):** the Home bar title shows as "HO_", because the 2v2/1v1, M-D and Bitto controls leave too little width.

**Interfaces:**
- Produces: `fun pickTitleStyleIndex(availablePx: Int, widthsPx: List<Int>): Int`. It returns the index of the first style whose measured width fits, or the last index when none fit.

- [ ] **Step 1: Write the failing test**

```kotlin
package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleFitTest {
    @Test fun picksTheLargestStyleThatFits() {
        assertEquals(0, pickTitleStyleIndex(300, listOf(200, 140)))
        assertEquals(1, pickTitleStyleIndex(150, listOf(200, 140)))
    }
    @Test fun fallsBackToTheSmallestWhenNothingFits() {
        assertEquals(1, pickTitleStyleIndex(100, listOf(200, 140)))
    }
}
```

- [ ] **Step 2: Run it and confirm it fails.**

- [ ] **Step 3: Implement.** Add the pure helper:

```kotlin
/** Index of the first (largest) style whose width fits [availablePx]; the last one when none fit. */
fun pickTitleStyleIndex(availablePx: Int, widthsPx: List<Int>): Int =
    widthsPx.indexOfFirst { it <= availablePx }.let { if (it < 0) widthsPx.lastIndex else it }
```

In `PixelTopAppBar`, wrap the title `Text` in `BoxWithConstraints`. Measure the upper-cased title with `rememberTextMeasurer()` in `pokiType.pixel24Bold` and in the 16sp Silkscreen bold style. Use `MaterialTheme.pokiType.pixel16` with `fontWeight = FontWeight.Bold` if there's no bold 16 token. Pick the style with `pickTitleStyleIndex(constraints.maxWidth, widths)`, and keep `maxLines = 1`. Do not use any size other than 24 or 16sp.

- [ ] **Step 4: Slab controls.** The top-bar actions are `PixelIconButton`, `SegmentedControl` and the regulation chip. If they're built on `PixelSurface` or `pixelSurface`, Task 2 already gave them depth. Confirm in the screenshot. Any action still drawn flat with a hard shadow gets the Task 2 mapping rule applied in its component file.

- [ ] **Step 5: Run the tests and build.** Run the build command. Expected: PASS.

- [ ] **Step 6: Emulator check.** Capture Home in light and dark (`.playwright-mcp/voxel-t5-home-<light|dark>.png`). The full word "HOME" must be readable.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/components/PixelTopAppBar.kt app/src/test/java/app/pokihelp/core/designsystem/components/TitleFitTest.kt
git commit -m "Top app bar: title steps down to 16sp instead of truncating; slab controls"
```

---

## Self-review notes

- **Spec coverage:**
  - §2.1 slabs: Tasks 1–2.
  - §2.2 press: Task 1 (`slabLayers` with press, and travel).
  - §2.3 bottom bar: Tasks 3–4.
  - §2.4 top bar: Task 5.
  - §2.5 images: done on `feature-sprites`. Task 2 gives the sprite tile its slab.
  - §2.6 page background unchanged: no task needed.
  - §3.2 order: the task order follows it.
  - §4 accessibility: Global Constraints, plus the contrast test in Task 4.
  - §5 tests: covered in each task.
- **Ruling:** spec §3.1 lists `PixelBottomSheet` among the components that get depth. A bottom-anchored sheet's steps would fall off-screen, so the sheet stays flat apart from its existing border. This is recorded here and in the SDD ledger. Cost if wrong: one more small edit later.
- **Ruling:** the spec's `slabOutline` token is the theme `colorScheme.outline`, which is already `#2A1F35` in light and `#04051A` in dark, so no separate token is added.
