# HD Pixel Look, Stage H1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the whole app look like modern "HD pixel" art from a few design-system files: modern type with small pixel labels, words as written instead of forced caps, 1dp lines and bevels, softer shadows, finer 1dp pixel corners, and a cleaner bright cream light palette.

**Architecture:** Type roles are renamed by job (`label`, `eyebrow`, `title`, `headline`, `display`) in `Type.kt`, and every call site moves to them (Task 1). Forced `.uppercase()` comes off chrome text, while short codes and eyebrows keep caps (Task 2). A new `PixelLines` token makes every outline, bevel and slab line 1dp, and the shadow colours soften (Task 3). `PixelShapes` keep their sizes but step in 1dp stairs (Task 4). The light palette moves to the brighter cream, with the window colour and light scene palettes following it (Task 5). Each task leaves the build green.

**Tech Stack:** Kotlin, Jetpack Compose (BOM 2026.12.00, Material 3 1.5), JUnit 4. No new dependency.

**Spec:** `docs/superpowers/specs/2026-12-14-pokihelp-hd-pixel-design.md` (binding; read it before any task). Only stage H1 is in scope. H2 (HD art) is not.

## Global Constraints

Spec "Binding rules", verbatim:

- Visual change only. Keep every screen's behaviour, navigation, data, view models and logic.
- No new dependency. Fonts already bundled: Inter, Departure Mono, JetBrains Mono (Silkscreen stays bundled only if something still uses it).
- No rounded corners, no blurred elevation. Shapes stay stair-cut, and shadows stay hard offsets.
- Pixel geometry stays on whole device pixels (`snapPx`).
- Accessibility: AA contrast, 48dp touch targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion versions unchanged.
- Professional and compact: no mid-word breaks, truncation or new height. Check at 411dp/font 1.0 and 320dp/font 1.3, light and dark, plus the nav rail and landscape.
- Existing tests keep passing. Tests that pin old values (for example 2dp outlines or Silkscreen styles) are updated to the new values, never deleted.

Also from the spec: the dark palette, spacing, sizes, layout, the voxel tool icons, the icon set, Bitto, scenery art, the type-tinted hero, sprites, motion, haptics and sounds stay as they are. All art changes are H2.

Project rules for every task:

- Work only in the worktree `C:/Claude Projects/PokiHelp/.claude/worktrees/hd` (branch `hd-look`). Commands run from the worktree root.
- Build/test (Git Bash): `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`. 526 tests pass today (0 failures). Every task ends green.
- Single test class: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "<fully.qualified.Class>"`.
- Unit tests run with `app/` as the working directory, so `File("src/main/...")` is the real source tree.
- JVM unit tests cannot draw or build `androidx.compose.ui.graphics.Path`. Test tokens, pure functions and `points()`, not drawing.
- A parallel branch (offline-sprites) edits `SpriteSlot.kt`, `Sprites.kt`, the Settings screen and view model, `AppContainer`, `MainActivity` and `PokiHelpApp`. Do not touch those files, except the one credit line in `SettingsScreen.kt` that Task 1 deletes. `SpriteSlot.kt` picks up the new lines and corners through the shared tokens, with no edit.
- When an edit leaves an import unused, delete it. Add the imports each snippet needs (listed per step).
- Commit messages are plain English and end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Do not push.

All source paths below are under `app/src/main/java/app/pokihelp/`, test paths are under `app/src/test/java/app/pokihelp/`, and debug paths are under `app/src/debug/java/app/pokihelp/`, unless a path starts with `app/` or names a top-level file.

## Rulings made while planning

The spec left these open or did not match the code. Each is a ruling the user can undo; the cost of undoing it is given.

1. **Token mapping.** `pixel16` → `label`, `pixel24` and `pixel24Bold` → `title`, `pixel32Bold` → `headline`, `pixel48` → `display`. `eyebrow` is new. *If wrong:* rename again with one sed.
2. **Eyebrow line height is 16sp** (the spec gives size and tracking only), the same as the label's. *If wrong:* one number in `Type.kt`.
3. **The top bar's smaller step is `title.scaledBy(18f / 22f)`** (Inter 700 18sp, line height about 22.9sp). It is exposed as `PokiTypography.titleSteps`, which the top bar and the shell's `MainTopBar` fit measure both read, so the two can never disagree. *If wrong:* one line in `Type.kt`.
4. **Detail hero name steps are Inter 700 22 → 18 → 16sp** (today Silkscreen 24 Bold → 24 → 16, through M3 roles that now collapse to one style). *If wrong:* one line in `DetailScreen.kt`.
5. **Label step-down lists rebase on the 14sp label**: nav, quick tools (14, 13, 12, 11), segmented control and stat picker (14, 13, 12), all divided by the new `LabelSp = 14f`. The compact KO badge and the calc card's small labels go from `12f / 16f` to `12f / LabelSp`, so they stay at 12sp. *If wrong:* numbers in four lists.
6. **M3 mapping:** `displayLarge` = display; `displayMedium`, `displaySmall`, `headlineLarge` = headline; `headlineMedium`, `headlineSmall`, `titleLarge` = title; `titleMedium` = cardTitle (as today); `titleSmall` and every `label*` = label. *If wrong:* one function.
7. **Only `label`, `eyebrow` and `title` are chrome-capped at font 1.15** (the spec names these three). `headline` and `display` are Inter and follow the full user scale. No screen uses them directly today. *If wrong:* one `copy(...)` argument.
8. **Silkscreen is removed**, because nothing uses it after Task 1: the two TTFs, `licenses/OFL-Silkscreen.txt`, its README mention and its credit line in `SettingsScreen.kt`. The Settings edit is that one deleted line (a merge with offline-sprites may need a trivial conflict fix). *If wrong:* restore the files from `main`.
9. **Departure Mono has no bold face.** Where code asks for a bold or semibold label (the stat picker's selected box, the calc card's 12sp headline), it now renders at regular weight with no fake bold (`FontSynthesis.None`). The stat picker still marks the selection with its fill. *If wrong:* use `title` or `cardTitle` there.
10. **Section headers and `SectionCard` titles both use `eyebrow`, in caps** (the spec names "My teams" and "Recent and favourites"; `SectionCard` titles are the same kind of header on a card). *If wrong:* one style argument in `SectionCard.kt`.
11. **Caps policy.** Kept: type chips, the KO verdict badge, the threat matrix cell, eyebrows (section headers), and the type-chip width estimate in `PokemonListRow`. Removed: everything the spec lists, plus the calc result card headline, the `WeaknessGroup` word and the stat picker measure. Strings already written in caps in code (`"BASE"`, `"MOST COMMON BUILD"`, `"ATTACKER"`, `"DEFENDER"`, `"HP SP"`, `"YOU"`, `"MOVE"`, `"ABILITY"`) stay as written, because the spec says words show as written in code. The two sheet headings written in caps (`"RENAME TEAM"`, `"IMPORTED WITH NOTES"`) become sentence case, because the spec puts sheet headings in sentence case. *If wrong:* string edits.
12. **What "outline" covers.** `PixelLines.outline` (1dp) is used by the `pixelSurface` and `pixelBorder` borders, every bevel line, the slab top highlight and edge (they sit just inside the border), the block bars (stat, usage, progress and slider track), the switch, the slider thumb and notches, the HP bar border, the segmented track border and the tab-row rule. These stay as they are: the slider focus ring (2dp, `PixelLines.focus`), the nav bar's three 2dp trim bands (decorative wood art, H2), `DashedDivider`, the `TrendChart` grid, the HP bar's Sitrus tick (2dp, a marker), and `SpriteSlot.kt`'s own pedestal pixels (parallel-branch file). *If wrong:* one token reference per site.
13. **Slab lines.** The depths and press travel stay. High's `Step2` layer moves from (4, 6) to (4, 7), so the ink outline shows as a 1dp line under the steps. Low gains a `Step1` layer at (1, 3), so its outline is 1dp below and to the right. A fully pressed High slab now shows a 1dp step over a 1dp outline (it was a 2dp outline). Low pressed is unchanged. *If wrong:* two lists in `Slab.kt`.
14. **Shadow colours.** `shadow` and `cardShadow` become ink at 22% in light (`0x382A1F35`) and black at 45% in dark (`0x73000000`). Hard shadows only draw on flat (depth None) surfaces; slabs draw their ramp instead. *If wrong:* four hex values.
15. **`c8Top` also becomes 8 steps of 1dp.** The spec names `c8` and `c8Bottom`, and `c8Top` is the same token pointing up (bottom sheets). *If wrong:* one line.
16. **Cream slab tokens follow their twins:** `slabFill` = `#FFFDF7` (surfaceContainerLowest), `slabStep1` = `#E0D2B4` (surfaceContainerHighest) and `slabStep2` = `#C9B994` (outlineVariant). The spec asks for near-white cards, and cards fill with `slabFill`. Kept at `#FFF9EC`, a card would sit at 1.03:1 on the new page and nearly vanish (`#FFFDF7` gives 1.06:1, about today's 1.12:1). *If wrong:* three hex values.
17. **Light scene retune:** each light scene colour gets the page's HSL lightness shift (+0.049, from `#F6ECD6` to `#FBF6EA`), with hue and saturation kept. The values are in Task 5. The weakest backdrop contrast becomes 5.21:1, so AA passes everywhere. *If wrong:* fifteen hex values.
18. **No text colour is darkened.** Every surface gets lighter, so every dark-text pair gains contrast. The lowest text pair is `primary` on `surfaceContainerHighest` at 4.69:1. *If wrong:* nothing to undo.
19. **`ui/PokiHelpAppUi.kt` is edited** (the title fit and the uppercase measure). It is not on the parallel branch's list. *If wrong:* a small conflict fix.

## File Structure

| File | Change | Task |
|---|---|---|
| `core/designsystem/Type.kt` | Role tokens, `LabelSp`, `titleSteps`, chrome scale on label/eyebrow/title, M3 mapping, Silkscreen gone | 1 |
| Call sites: `core/designsystem/components/{CalcResultCard,EmptyState,KoVerdictBadge,PixelBottomSheet,PixelButton,PixelNavigationBar,PixelSnackbar,PixelTabRow,PixelText,PixelTopAppBar,PokemonListRow,SegmentedControl,ThreatMatrixCell,WeaknessGroup}.kt`, `feature/dex/{DexScreen,DetailScreen,DetailTabs}.kt`, `feature/home/HomeCards.kt`, `feature/teams/TeamSheets.kt`, `feature/calc/CalcResultCard.kt`, `ui/PokiHelpAppUi.kt`, debug `debug/DesignGalleryActivity.kt` | Token rename, step lists, title steps | 1 |
| `app/src/main/res/font/silkscreen_{regular,bold}.ttf`, `licenses/OFL-Silkscreen.txt` | Delete | 1 |
| `README.md`, `feature/settings/SettingsScreen.kt` | Drop the Silkscreen credit (one line each) | 1 |
| `PixelText.kt`, `SectionHeader.kt`, `SectionCard.kt`, `TypeChip.kt`, every file with a chrome `.uppercase()` | Words as written; eyebrows and codes keep caps | 2 |
| `core/designsystem/Tokens.kt` | `PixelLines` | 3 |
| `core/designsystem/PixelModifiers.kt`, `Slab.kt`, `Color.kt` (shadows) | 1dp lines, slab lines, soft shadows | 3 |
| `components/{BlockBar,PixelProgressBar,PixelSlider,PixelSwitch,CalcResultCard,SegmentedControl,PixelTabRow,PixelSurface}.kt` | 1dp outlines | 3 |
| `core/designsystem/PixelShape.kt` | 1dp corner steps | 4 |
| `core/designsystem/Color.kt` (light), `app/src/main/res/values/colors.xml`, `core/designsystem/Scenery.kt` | Cleaner bright cream | 5 |
| Tests: `core/designsystem/TypographyTest.kt`, `ChromeTextScaleTest.kt` (1); `ChromeCaseTest.kt` (2, create); `PixelLinesTest.kt` (3, create), `SlabTest.kt`, `ColorSchemeTest.kt` (3, 5); `PixelShapeTest.kt` (4); `SceneryTest.kt` (5) | Update or create | 1–5 |

---

### Task 1: Type roles, M3 mapping, chrome scale and call-site migration

**Files:**
- Modify: `core/designsystem/Type.kt` (whole file)
- Modify (rename by sed, then the edits below): every file listed for Task 1 in the File Structure
- Delete: `app/src/main/res/font/silkscreen_regular.ttf`, `app/src/main/res/font/silkscreen_bold.ttf`, `licenses/OFL-Silkscreen.txt`
- Modify: `README.md:22`, `feature/settings/SettingsScreen.kt:136`
- Test: `core/designsystem/TypographyTest.kt` (rewrite), `core/designsystem/ChromeTextScaleTest.kt` (update one test)

**Interfaces:**
- Consumes: nothing new.
- Produces (package `app.pokihelp.core.designsystem`):
  - `data class PokiTypography(val label: TextStyle, val eyebrow: TextStyle, val title: TextStyle, val headline: TextStyle, val display: TextStyle, val number22: TextStyle, val number44: TextStyle, val table14: TextStyle, val cardTitle: TextStyle, val bodyLarge: TextStyle, val body: TextStyle, val caption: TextStyle)`
  - `const val LabelSp = 14f`
  - `val PokiTypography.titleSteps: List<TextStyle>` (`[title, title at 18sp]`)
  - `fun PokiTypography.withChromeScale(k: Float): PokiTypography` (scales label, eyebrow and title only)
  - `object PokiFonts { DepartureMono, JetBrainsMono, Inter }` (no `Silkscreen`)
  - Unchanged: `chromeTextScale`, `ChromeMaxFontScale`, `TextStyle.scaledBy`, `pokiM3Typography`, `PokiM3Typography`, `MaterialTheme.pokiType`.

- [ ] **Step 1: Write the failing tests**

Replace `app/src/test/java/app/pokihelp/core/designsystem/TypographyTest.kt` with the code below. It keeps every old check, now aimed at the new values. `m3RolesMapToTheHdRoles` replaces `titleMediumIsInterCardTitleAndTitleSmallStaysPixel` and keeps both of its assertions.

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TypographyTest {
    private val poki = PokiTypography.Default
    private val pokiStyles = mapOf(
        "label" to poki.label, "eyebrow" to poki.eyebrow, "title" to poki.title, "headline" to poki.headline,
        "display" to poki.display, "number22" to poki.number22, "number44" to poki.number44, "table14" to poki.table14,
        "cardTitle" to poki.cardTitle, "bodyLarge" to poki.bodyLarge, "body" to poki.body, "caption" to poki.caption,
    )
    private val m3 = PokiM3Typography.let {
        mapOf(
            "displayLarge" to it.displayLarge, "displayMedium" to it.displayMedium, "displaySmall" to it.displaySmall,
            "headlineLarge" to it.headlineLarge, "headlineMedium" to it.headlineMedium, "headlineSmall" to it.headlineSmall,
            "titleLarge" to it.titleLarge, "titleMedium" to it.titleMedium, "titleSmall" to it.titleSmall,
            "bodyLarge" to it.bodyLarge, "bodyMedium" to it.bodyMedium, "bodySmall" to it.bodySmall,
            "labelLarge" to it.labelLarge, "labelMedium" to it.labelMedium, "labelSmall" to it.labelSmall,
        )
    }

    /** Departure Mono only at the HD label sizes (16sp line) or the number sizes (line = size); the rest is Inter or JetBrains Mono. */
    private fun check(all: Map<String, TextStyle>) {
        for ((name, s) in all) {
            val size = s.fontSize.value
            val lh = s.lineHeight.value
            when (s.fontFamily) {
                PokiFonts.DepartureMono -> when (size) {
                    13f, 14f -> assertEquals("$name lh", 16f, lh)
                    22f, 44f -> assertEquals("$name lh", size, lh)
                    else -> fail("$name: Departure Mono at ${size}sp")
                }
                PokiFonts.Inter, PokiFonts.JetBrainsMono -> assertTrue("$name lh $lh < size $size", lh >= size)
                else -> fail("$name uses ${s.fontFamily}")
            }
        }
    }

    @Test fun pokiTypographyUsesOnlyTheBundledFonts() = check(pokiStyles)
    @Test fun m3TypographyUsesOnlyTheBundledFonts() = check(m3)

    @Test fun labelIsDepartureMono14WithSlightTracking() {
        val s = poki.label
        assertEquals(PokiFonts.DepartureMono, s.fontFamily)
        assertEquals(LabelSp, s.fontSize.value)
        assertEquals(14f, s.fontSize.value); assertEquals(16f, s.lineHeight.value)
        assertTrue(s.letterSpacing.isEm); assertEquals(0.02f, s.letterSpacing.value, 1e-6f)
    }

    @Test fun eyebrowIsDepartureMono13WithWideTracking() {
        val s = poki.eyebrow
        assertEquals(PokiFonts.DepartureMono, s.fontFamily)
        assertEquals(13f, s.fontSize.value); assertEquals(16f, s.lineHeight.value)
        assertTrue(s.letterSpacing.isEm); assertEquals(0.08f, s.letterSpacing.value, 1e-6f)
    }

    @Test fun titleHeadlineAndDisplayAreInterBold() {
        for ((s, size, lh) in listOf(Triple(poki.title, 22f, 28f), Triple(poki.headline, 28f, 34f), Triple(poki.display, 40f, 46f))) {
            assertEquals(PokiFonts.Inter, s.fontFamily)
            assertEquals(FontWeight.Bold, s.fontWeight)
            assertEquals(size, s.fontSize.value); assertEquals(lh, s.lineHeight.value)
        }
    }

    @Test fun topBarTitleStepsAre22Then18() {
        val (big, small) = poki.titleSteps
        assertEquals(poki.title, big)
        assertEquals(PokiFonts.Inter, small.fontFamily); assertEquals(FontWeight.Bold, small.fontWeight)
        assertEquals(18f, small.fontSize.value, 1e-4f)
    }

    @Test fun handoffTextSizes() {
        assertEquals(14f, poki.table14.fontSize.value); assertEquals(20f, poki.table14.lineHeight.value)
        assertEquals(17f, poki.cardTitle.fontSize.value); assertEquals(24f, poki.cardTitle.lineHeight.value)
        assertEquals(14f, poki.body.fontSize.value); assertEquals(20f, poki.body.lineHeight.value)
        assertEquals(12f, poki.caption.fontSize.value); assertEquals(16f, poki.caption.lineHeight.value)
        assertEquals("tnum", poki.table14.fontFeatureSettings)
    }

    @Test fun m3RolesMapToTheHdRoles() {
        with(PokiM3Typography) {
            assertEquals(poki.display, displayLarge)
            assertEquals(poki.headline, displayMedium); assertEquals(poki.headline, displaySmall); assertEquals(poki.headline, headlineLarge)
            assertEquals(poki.title, headlineMedium); assertEquals(poki.title, headlineSmall); assertEquals(poki.title, titleLarge)
            assertEquals(poki.cardTitle, titleMedium)
            assertEquals(poki.label, titleSmall)
            assertEquals(poki.label, labelLarge); assertEquals(poki.label, labelMedium); assertEquals(poki.label, labelSmall)
        }
    }

    /** Spec: Silkscreen stays bundled only if something still uses it; after the migration nothing does. */
    @Test fun silkscreenIsNoLongerBundled() {
        val fonts = File("src/main/res/font")
        assertTrue("wrong working directory", fonts.isDirectory)
        assertTrue(fonts.list()!!.none { "silkscreen" in it })
        assertFalse(File("../licenses/OFL-Silkscreen.txt").exists())
    }
}
```

In `app/src/test/java/app/pokihelp/core/designsystem/ChromeTextScaleTest.kt`, replace the test `scalesOnlyTheSilkscreenStyles` with:

```kotlin
    /** Spec §1: the 1.15 cap applies to label, eyebrow and title; headline, display and body follow the full user scale. */
    @Test fun scalesOnlyTheChromeStyles() {
        val d = PokiTypography.Default
        val k = chromeTextScale(1.3f)
        val t = d.withChromeScale(k)
        assertEquals(14f * k, t.label.fontSize.value, 1e-4f)
        assertEquals(16f * k, t.label.lineHeight.value, 1e-4f)
        assertEquals(13f * k, t.eyebrow.fontSize.value, 1e-4f)
        assertEquals(22f * k, t.title.fontSize.value, 1e-4f)
        assertEquals(28f * k, t.title.lineHeight.value, 1e-4f)
        assertEquals(d.label.letterSpacing, t.label.letterSpacing) // em tracking follows the scaled size by itself
        assertEquals(d.headline, t.headline)
        assertEquals(d.display, t.display)
        assertEquals(d.body, t.body)
        assertEquals(d.number22, t.number22)
        assertEquals(d.cardTitle, t.cardTitle)
        assertSame(d, d.withChromeScale(1f))
    }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.TypographyTest" --tests "app.pokihelp.core.designsystem.ChromeTextScaleTest"`
Expected: FAIL at test compilation with `Unresolved reference: label` (and `eyebrow`, `titleSteps`, `LabelSp`).

- [ ] **Step 3: Rewrite `Type.kt`**

Replace `app/src/main/java/app/pokihelp/core/designsystem/Type.kt` with:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.pokihelp.R

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, w: Int) =
    Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

object PokiFonts {
    val DepartureMono = FontFamily(Font(R.font.departure_mono, FontWeight.Normal))
    val JetBrainsMono = FontFamily(listOf(400, 500, 600, 700).map { variable(R.font.jetbrains_mono, it) })
    val Inter = FontFamily(listOf(400, 600, 700).map { variable(R.font.inter, it) })
}

private const val Tnum = "tnum"

private fun departure(size: Int, lineHeight: Int = size) = TextStyle(
    fontFamily = PokiFonts.DepartureMono, fontSize = size.sp, lineHeight = lineHeight.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

private fun inter(w: Int, size: Int, lh: Int) = TextStyle(
    fontFamily = PokiFonts.Inter, fontWeight = FontWeight(w), fontSize = size.sp, lineHeight = lh.sp,
    fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
)

/**
 * HD type roles (spec H1 §1): [label] for buttons, chips, tabs, segmented, nav and badges; [eyebrow] for section headers
 * (callers show it in caps); [title] for top bar, sheet and screen headings; [headline] and [display]. Numbers, table and body unchanged.
 */
@Immutable
data class PokiTypography(
    val label: TextStyle, val eyebrow: TextStyle, val title: TextStyle, val headline: TextStyle, val display: TextStyle,
    val number22: TextStyle, val number44: TextStyle, val table14: TextStyle,
    val cardTitle: TextStyle, val bodyLarge: TextStyle, val body: TextStyle, val caption: TextStyle,
) {
    companion object {
        val Default = PokiTypography(
            label = departure(14, lineHeight = 16).copy(letterSpacing = 0.02.em),
            eyebrow = departure(13, lineHeight = 16).copy(letterSpacing = 0.08.em),
            title = inter(700, 22, 28), headline = inter(700, 28, 34), display = inter(700, 40, 46),
            number22 = departure(22), number44 = departure(44),
            table14 = TextStyle(
                fontFamily = PokiFonts.JetBrainsMono, fontSize = 14.sp, lineHeight = 20.sp,
                fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None,
            ),
            cardTitle = inter(700, 17, 24), bodyLarge = inter(400, 16, 24), body = inter(400, 14, 20),
            caption = inter(600, 12, 16),
        )
    }
}

/** [PokiTypography.label]'s size at font 1.0. Label step-down lists are written in sp and divide by this. */
const val LabelSp = 14f

/** Largest font scale the chrome roles (label, eyebrow, title) follow; everything else keeps the full user scale. */
const val ChromeMaxFontScale = 1.15f

/** Factor on chrome sizes so chrome renders at min(fontScale, [max]): 1 at or below the cap, below 1 above it. */
fun chromeTextScale(fontScale: Float, max: Float = ChromeMaxFontScale): Float = minOf(fontScale, max) / fontScale

/** This style at [f] times its size and line height (used to step labels down when a word does not fit). */
fun TextStyle.scaledBy(f: Float): TextStyle = copy(fontSize = fontSize * f, lineHeight = lineHeight * f)

/** The chrome roles (label, eyebrow, title) scaled by [k] (see [chromeTextScale]); everything else is unchanged. */
fun PokiTypography.withChromeScale(k: Float): PokiTypography {
    if (k == 1f) return this
    fun TextStyle.k() = copy(fontSize = fontSize * k, lineHeight = lineHeight * k)
    return copy(label = label.k(), eyebrow = eyebrow.k(), title = title.k())
}

/** Top bar title fit (spec §1): the title, then Inter 700 18sp when it does not fit. */
val PokiTypography.titleSteps: List<TextStyle> get() = listOf(title, title.scaledBy(18f / 22f))

val LocalPokiTypography = staticCompositionLocalOf { PokiTypography.Default }

val MaterialTheme.pokiType: PokiTypography @Composable get() = LocalPokiTypography.current

/** The M3 scale remapped to the HD roles; Theme.kt passes this to MaterialTheme. */
// lazy: PokiTypography.Default and this file's helpers initialise each other; eager init NPEs.
val PokiM3Typography: Typography by lazy { pokiM3Typography(PokiTypography.Default) }

fun pokiM3Typography(p: PokiTypography): Typography =
    Typography(
        displayLarge = p.display, displayMedium = p.headline, displaySmall = p.headline,
        headlineLarge = p.headline, headlineMedium = p.title, headlineSmall = p.title,
        titleLarge = p.title, titleMedium = p.cardTitle, titleSmall = p.label,
        bodyLarge = p.bodyLarge, bodyMedium = p.body, bodySmall = p.caption,
        labelLarge = p.label, labelMedium = p.label, labelSmall = p.label,
    )

/** JetBrains Mono, tabular, for every stat and number; merged into existing styles for the font only. */
val NumberStyle = TextStyle(fontFamily = PokiFonts.JetBrainsMono, fontFeatureSettings = Tnum, fontSynthesis = FontSynthesis.None)
```

`Theme.kt` needs no change: it already builds `withChromeScale(k)` and `pokiM3Typography(type)`.

- [ ] **Step 4: Rename every call site (mechanical)**

Run from the worktree root (Git Bash, GNU sed). `pixel24Bold` must come before `pixel24`:

```bash
grep -rlE '\bpixel(16|24|24Bold|32Bold|48)\b' app/src/main/java app/src/debug/java \
  | xargs sed -i -E 's/\bpixel24Bold\b/title/g; s/\bpixel24\b/title/g; s/\bpixel32Bold\b/headline/g; s/\bpixel48\b/display/g; s/\bpixel16\b/label/g'
grep -rnE '\bpixel(16|24|24Bold|32Bold|48)\b' app/src
```

Expected: the second grep prints nothing. The sed reaches the 19 files that use the old tokens. `DetailScreen.kt`, `DetailTabs.kt` and `feature/calc/CalcResultCard.kt` use M3 roles and are edited by hand in Step 5.

- [ ] **Step 5: Fix the sites the rename cannot fix by itself**

a. `core/designsystem/components/PixelTopAppBar.kt` — after the rename, line 53 reads `listOf(MaterialTheme.pokiType.title, MaterialTheme.pokiType.label.copy(fontWeight = FontWeight.Bold))`. Replace that line with:

```kotlin
                val styles = MaterialTheme.pokiType.titleSteps
```

Delete `import androidx.compose.ui.text.font.FontWeight` (now unused). Add `import app.pokihelp.core.designsystem.titleSteps`. Change the KDoc on line 42 to:

```kotlin
/** M3 TopAppBar restyled: 56dp, background, no elevation, optional voxel title icon, Inter 700 title (22sp, stepping down to 18sp; upper-case on screen until H1 Task 2). */
```

b. `ui/PokiHelpAppUi.kt` — replace the `topBarFit(...)` title arguments (line 462) with:

```kotlin
            (16.dp + textWidth(title, type.titleSteps[0]) + 16.dp).value, (16.dp + textWidth(title, type.titleSteps[1]) + 16.dp).value,
```

Delete `import androidx.compose.ui.text.font.FontWeight` (its only use was this line). Add `import app.pokihelp.core.designsystem.titleSteps`.

c. `feature/dex/DetailScreen.kt` line 242 — replace the `styles` line with:

```kotlin
        // Hero name (Inter 700): 22, then 18, then 16sp for the longest names.
        val styles = MaterialTheme.pokiType.let { it.titleSteps + it.title.scaledBy(16f / 22f) }
```

Add `import app.pokihelp.core.designsystem.pokiType`, `import app.pokihelp.core.designsystem.scaledBy` and `import app.pokihelp.core.designsystem.titleSteps`.

d. Step lists rebased on the 14sp label (ruling 5). Add `import app.pokihelp.core.designsystem.LabelSp` to each of these files:

- `core/designsystem/components/PixelNavigationBar.kt`:
  ```kotlin
  private val NAV_LABEL_STEPS = listOf(14, 13, 12, 11)
  ```
  and in `PixelNavigationBar`: `val styles = remember(base) { NAV_LABEL_STEPS.map { base.scaledBy(it / LabelSp) } }`
- `core/designsystem/components/SegmentedControl.kt`:
  ```kotlin
  private val SEGMENT_LABEL_STEPS = listOf(14, 13, 12)
  ```
  plus `val styles = remember(base) { SEGMENT_LABEL_STEPS.map { base.scaledBy(it / LabelSp) } }`, and in the KDoc above `SegmentedControl` change `Labels step 16 -> 14 -> 12sp` to `Labels step 14 -> 13 -> 12sp`.
- `feature/dex/DetailTabs.kt`:
  ```kotlin
  private val STAT_PICKER_STEPS = listOf(14, 13, 12)
  ```
  plus `val styles = remember(base) { STAT_PICKER_STEPS.map { base.scaledBy(it / LabelSp) } }`
- `feature/home/HomeCards.kt`:
  ```kotlin
  private val QUICK_PIXEL_STEPS = listOf(14, 13, 12, 11)
  ```
  plus `QUICK_PIXEL_STEPS.map { t.label.scaledBy(it / LabelSp) } + t.body.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)`. Change the comment above `styles` to `// Biggest first: the label stepping 14 -> 13 -> 12 -> 11, then small Inter bold. Each label is measured as it renders.` and the KDoc of `quickToolFit` to `/** Label style (first = biggest label step, last = small Inter bold) whose widest label fits [labelRoomPx], and whether the row must scroll because none fits. */`
- `core/designsystem/components/KoVerdictBadge.kt` line 74: `MaterialTheme.pokiType.label.let { if (compact) it.scaledBy(12f / LabelSp) else it }`
- `feature/calc/CalcResultCard.kt` lines 114 and 189: `MaterialTheme.typography.labelMedium.scaledBy(12f / LabelSp)` (both places).

e. `debug/DesignGalleryActivity.kt` lines 177–178 (the `Triple` list after the rename) — replace those two lines with:

```kotlin
        Triple("label", t.label, "14"), Triple("eyebrow", t.eyebrow, "13"), Triple("title", t.title, "22 bold"),
        Triple("headline", t.headline, "28 bold"), Triple("display", t.display, "40 bold"),
```

- [ ] **Step 6: Remove Silkscreen (ruling 8)**

```bash
git rm app/src/main/res/font/silkscreen_regular.ttf app/src/main/res/font/silkscreen_bold.ttf licenses/OFL-Silkscreen.txt
```

- `README.md` line 22 becomes: `- Fonts: Departure Mono, Inter and JetBrains Mono (SIL Open Font License 1.1, see the `licenses/` folder)`
- `feature/settings/SettingsScreen.kt`: delete only the line `Text("Silkscreen, Copyright 2001 The Silkscreen Project Authors (SIL OFL 1.1)")`. Change nothing else in that file.

Then check: `grep -rn "PokiFonts.Silkscreen\|R.font.silkscreen" app/src` prints nothing.

- [ ] **Step 7: Run the full build and tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures. That is the 526 baseline plus the new `TypographyTest` methods. Chrome text still shows in caps, because `PixelText` and the other call sites still upper-case it; Task 2 removes that.

- [ ] **Step 8: Commit**

```bash
git add -A app/src README.md licenses
git commit -m "$(cat <<'EOF'
HD type roles: label, eyebrow, title, headline and display replace the Silkscreen tokens

Labels are Departure Mono 14sp, titles Inter 700 22sp with an 18sp top bar step. The chrome cap now covers label, eyebrow and title. Step-down lists rebase on the 14sp label, and the unused Silkscreen font is removed.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
EOF
)"
```

---

### Task 2: Words as written (uppercase removal), eyebrow headers, top bar title fit

**Files:**
- Test (create): `ChromeCaseTest.kt` (in `app/src/test/java/app/pokihelp/`)
- Modify: `core/designsystem/components/{PixelText,SectionHeader,SectionCard,TypeChip,PixelTopAppBar,PixelTabRow,PixelNavigationBar,PixelButton,SegmentedControl,PixelSnackbar,EmptyState,PokemonListRow,CalcResultCard,WeaknessGroup,PixelBottomSheet}.kt`, `feature/home/HomeCards.kt`, `feature/dex/{DexScreen,DetailTabs}.kt`, `feature/teams/TeamSheets.kt`, `ui/PokiHelpAppUi.kt`, `debug/DesignGalleryActivity.kt`

**Interfaces:**
- Consumes (Task 1): `MaterialTheme.pokiType.label`, `.eyebrow`, `.titleSteps`; `pickTitleStyleIndex(availablePx: Int, widthsPx: List<Int>): Int` (unchanged).
- Produces: `PixelText(text, modifier, style = label, color, maxLines = 1, spokenText = text)` with the same signature, which now draws `text` exactly as given. Callers that want caps pass `text.uppercase()` and `spokenText = text`.

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/ChromeCaseTest.kt`:

```kotlin
package app.pokihelp

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * HD spec §1: chrome shows words as written in code. Only short codes (type chips, KO verdict badge, threat matrix) and
 * eyebrow section headers keep caps. Counts `.uppercase()` calls, not the `{ it.uppercase() }` of replaceFirstChar.
 */
class ChromeCaseTest {
    private val root = File("src/main/java/app/pokihelp")
    private val upper = Regex("""(?<!\{ it)\.uppercase\(\)""")
    private val ds = "core/designsystem/components"
    private val expected = mapOf(
        "$ds/PixelText.kt" to 0, "$ds/PixelTopAppBar.kt" to 0, "$ds/PixelTabRow.kt" to 0, "$ds/PixelNavigationBar.kt" to 0,
        "$ds/PixelButton.kt" to 0, "$ds/SegmentedControl.kt" to 0, "$ds/PixelSnackbar.kt" to 0, "$ds/EmptyState.kt" to 0,
        "$ds/CalcResultCard.kt" to 0, "$ds/WeaknessGroup.kt" to 0,
        "$ds/PokemonListRow.kt" to 1, // the type-chip width estimate: chips stay in caps
        "$ds/SectionHeader.kt" to 1, "$ds/SectionCard.kt" to 1, // eyebrows
        "$ds/TypeChip.kt" to 1, "$ds/KoVerdictBadge.kt" to 1, "$ds/ThreatMatrixCell.kt" to 1, // short codes
        "feature/home/HomeCards.kt" to 0, "feature/dex/DexScreen.kt" to 0, "feature/dex/DetailTabs.kt" to 0,
        "feature/teams/TeamSheets.kt" to 0, "ui/PokiHelpAppUi.kt" to 0,
    )

    @Test fun chromeShowsWordsAsWritten() {
        assertTrue("wrong working directory", root.isDirectory)
        val actual = expected.keys.associateWith { upper.findAll(File(root, it).readText()).count() }
        assertEquals(expected, actual)
    }

    @Test fun sheetHeadingsAreSentenceCase() {
        val sheets = File(root, "feature/teams/TeamSheets.kt").readText()
        assertTrue("Rename team" in sheets && "Imported with notes" in sheets)
        assertFalse("RENAME TEAM" in sheets || "IMPORTED WITH NOTES" in sheets)
    }

    @Test fun noPixelFontNamedInMainSources() {
        val offenders = root.walkTopDown().filter { it.extension == "kt" && "Silkscreen" in it.readText() }.map { it.name }.toList()
        assertTrue("Silkscreen is gone (H1); update the comments in $offenders", offenders.isEmpty())
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.ChromeCaseTest"`
Expected: FAIL. `chromeShowsWordsAsWritten` reports non-zero counts (for example `PixelText.kt=1`, `PixelNavigationBar.kt=2`), the sheet test finds `"RENAME TEAM"`, and the comment test lists the files whose comments still say Silkscreen.

- [ ] **Step 3: `PixelText` draws text as given; eyebrows and type chips keep caps**

`core/designsystem/components/PixelText.kt` — replace the KDoc and the function (lines 33–36) with:

```kotlin
/** Pixel label (Departure Mono): shows [text] as written; [spokenText] is what TalkBack reads. */
@Composable
fun PixelText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.pokiType.label, color: Color = Color.Unspecified, maxLines: Int = 1, spokenText: String = text) =
    Text(text, modifier.semantics { contentDescription = spokenText }, color = color, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
```

`core/designsystem/components/SectionHeader.kt` — the KDoc's first line becomes `* Screen section header: optional voxel identity icon, then the eyebrow style in caps (chrome, clamped at 1.15x); one TalkBack`. The `PixelText` line becomes:

```kotlin
        PixelText(text.uppercase(), Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.eyebrow, maxLines = Int.MAX_VALUE, spokenText = text)
```

Add `import androidx.compose.material3.MaterialTheme` and `import app.pokihelp.core.designsystem.pokiType`.

`core/designsystem/components/SectionCard.kt` — the KDoc becomes `/** Section header in the eyebrow style (caps) on a PixelCard. */`. The title line becomes:

```kotlin
                    PixelText(title.uppercase(), Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.eyebrow, maxLines = Int.MAX_VALUE, spokenText = title)
```

Add `import app.pokihelp.core.designsystem.pokiType` (`MaterialTheme` is already imported).

`core/designsystem/components/TypeChip.kt` line 43:

```kotlin
        PixelText(type.uppercase(), color = c.onChip, spokenText = type.replaceFirstChar { it.uppercase() })
```

- [ ] **Step 4: Remove forced caps on chrome, keeping measure and render in step**

Each measurement must use the same string that is drawn:

- `PixelTopAppBar.kt`: delete `val upper = title.uppercase()`. Use `title` in its place in `remember(title, styles, measurer) { styles.map { measurer.measure(title, it).size.width } }` and in `Text(title, Modifier.semantics { heading() }, ...)`. The contentDescription override is gone, so delete `import androidx.compose.ui.semantics.contentDescription` if nothing else uses it. The KDoc becomes `/** M3 TopAppBar restyled: 56dp, background, no elevation, optional voxel title icon, Inter 700 title as written (22sp, stepping down to 18sp). */`
- `ui/PokiHelpAppUi.kt` line 451: `fun textWidth(text: String, style: TextStyle) = with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }`
- `PixelTabRow.kt` line 98: `measurer.measure(it, style, maxLines = 1)`. In the KDoc, change `Silkscreen 16 labels` to `label-style words as written`.
- `PixelNavigationBar.kt` line 103: `measurer.measure(it.label, style, maxLines = 1).size`. Line 135: `measurer.measure(it.label, st, maxLines = 1).size`. The comment on line 134 becomes `// Same style and text as rendered; measured in remember with every input as a key.`
- `PixelButton.kt` line 84: `measurer.measure(it, labelStyle, softWrap = false, maxLines = 1).size.width`
- `SegmentedControl.kt` line 104: `measurer.measure(o, st, maxLines = 1).size.width`
- `PixelSnackbar.kt` line 61: `label, style = MaterialTheme.pokiType.label, ...`. The KDoc on line 35 becomes `/** inverseSurface bar: icon + text + optional action (label style, inversePrimary). */`
- `EmptyState.kt` line 73: `Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.label, textAlign = TextAlign.Center)`. In the KDoc on line 41, change `Silkscreen title` to `label title`.
- `PokemonListRow.kt` lines 71 and 76: `Text(trailingLabel, style = t.label, ...)`. Line 94: `measurer.measure(it, t.label, softWrap = false, maxLines = 1)`. **Keep** line 98 (`types.sumOf { measurer.measure(it.uppercase(), t.label, ...) ... }`), because type chips stay in caps.
- `core/designsystem/components/CalcResultCard.kt` line 88: `Text(headline, Modifier.weight(1f).semantics { heading(); contentDescription = headline }, style = t.label, color = c.onPrimaryContainer)`. The KDoc on line 69 becomes `/** Handoff calc result card on gold: label headline, verdict badge, Departure Mono 44 %, JetBrains Mono rolls line, HP bar, legend. */`
- `WeaknessGroup.kt` line 78: `Text(word, style = MaterialTheme.pokiType.label, color = c.onSurfaceVariant)`. In the KDoc on line 49, change `Silkscreen word` to `label word`.
- `feature/dex/DetailTabs.kt` line 156: `measurer.measure(it.short, st, softWrap = false, maxLines = 1)` (the picker draws `s.short` as written).
- `feature/dex/DexScreen.kt` line 236: `Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)`
- `feature/teams/TeamSheets.kt`: line 77 `Text(title, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)`, line 171 `Text("Rename team", ...)`, line 184 `Text("Imported with notes", ...)`.
- `feature/home/HomeCards.kt`:
  - line 233: `measurer.measure(short, chipStyle, softWrap = false, maxLines = 1)`
  - in `QuickTools`, delete `val pixelCount = QUICK_PIXEL_STEPS.size`, and measure with
    ```kotlin
            val widest = styles.map { st -> labels.maxOf { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } }
    ```
  - the tile call becomes `QuickToolTile(tool, styles[styleIndex], if (scroll) Modifier else Modifier.weight(1f))`
  - `private fun QuickToolTile(tool: QuickTool, style: TextStyle, modifier: Modifier)` draws `Text(tool.label, Modifier.clearAndSetSemantics {}, style = style, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)`
- Previews: in `PixelBottomSheet.kt` line 91 and `debug/DesignGalleryActivity.kt` line 351, change `"ROUGH SKIN"` to `"Rough Skin"`.

- [ ] **Step 5: Run the test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.ChromeCaseTest" --tests "app.pokihelp.core.designsystem.components.TitleFitTest" --tests "app.pokihelp.ui.TopBarFitTest"`
Expected: PASS. If `noPixelFontNamedInMainSources` still lists a file, change that comment's "Silkscreen" to the role name (`label`, `eyebrow` or `title`).

- [ ] **Step 6: Full build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures.

- [ ] **Step 7: Commit**

```bash
git add -A app/src
git commit -m "$(cat <<'EOF'
HD look: chrome shows words as written; section headers become caps eyebrows

The top bar, tabs, nav, buttons, segmented control, snackbar, empty state, list rows and Home cards stop forcing caps, and every fit measure uses the drawn text. Type chips, the KO badge and the threat matrix keep caps. Sheet headings move to sentence case.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
EOF
)"
```

---

### Task 3: 1dp lines, bevels and slab lines, softer shadows

**Files:**
- Modify: `core/designsystem/Tokens.kt` (add `PixelLines`)
- Modify: `core/designsystem/PixelModifiers.kt`, `core/designsystem/Slab.kt`, `core/designsystem/Color.kt` (shadow and cardShadow only)
- Modify: `core/designsystem/components/{BlockBar,PixelProgressBar,PixelSlider,PixelSwitch,CalcResultCard,SegmentedControl,PixelTabRow,PixelSurface}.kt`
- Test (create): `core/designsystem/PixelLinesTest.kt`
- Test (update): `core/designsystem/SlabTest.kt`, `core/designsystem/ColorSchemeTest.kt`

**Interfaces:**
- Consumes: `Dp.snapPx(density)` (internal, `PixelModifiers.kt`), `slabLayers`, `slabTravel` (unchanged signatures).
- Produces: `object PixelLines { val outline: Dp /* 1.dp */; val focus: Dp /* 2.dp */ }` in package `app.pokihelp.core.designsystem`. `pixelBorder(width: Dp = PixelLines.outline, ...)` and `pixelBevel(..., inset: Dp = PixelLines.outline)` keep their signatures.

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/designsystem/PixelLinesTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelLinesTest {
    private val ds = File("src/main/java/app/pokihelp/core/designsystem")

    /** HD spec §2: every outline and bevel line is 1dp; the keyboard focus ring stays 2dp. */
    @Test fun outlinesAreOneDpAndTheFocusRingStaysTwo() {
        assertEquals(1.dp, PixelLines.outline)
        assertEquals(2.dp, PixelLines.focus)
    }

    /** Borders, bevels and the slab highlight all read PixelLines, so no 2dp line is left in the surface drawing. */
    @Test fun surfaceDrawingHasNoTwoDpLine() {
        assertTrue("wrong working directory", ds.isDirectory)
        assertFalse(Regex("""\b2\.dp\b""").containsMatchIn(File(ds, "PixelModifiers.kt").readText()))
    }

    @Test fun barsSwitchSliderAndTrackDrawOneDpOutlines() {
        for (f in listOf("BlockBar.kt", "PixelProgressBar.kt", "PixelSlider.kt", "PixelSwitch.kt", "CalcResultCard.kt", "SegmentedControl.kt", "PixelTabRow.kt")) {
            assertTrue("$f reads PixelLines.outline", "PixelLines.outline" in File(ds, "components/$f").readText())
        }
        assertTrue("slider focus ring reads PixelLines.focus", "PixelLines.focus" in File(ds, "components/PixelSlider.kt").readText())
    }
}
```

In `app/src/test/java/app/pokihelp/core/designsystem/SlabTest.kt`, replace the first four tests with these (the same tests with the new values), and add `everySlabLineIsOneDp`:

```kotlin
    @Test fun highAtRestHasFourLayersBackToFront() {
        assertEquals(
            listOf(
                SlabLayer(4f, 8f, SlabRole.Outline), SlabLayer(4f, 7f, SlabRole.Step2),
                SlabLayer(2f, 4f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1),
            ),
            slabLayers(SlabDepth.High, 0f),
        )
    }

    @Test fun lowAtRestHasThreeLayers() {
        assertEquals(
            listOf(SlabLayer(2f, 4f, SlabRole.Outline), SlabLayer(1f, 3f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1)),
            slabLayers(SlabDepth.Low, 0f),
        )
    }

    @Test fun fullyPressedKeepsOnlyTheLinesUnderTheSurface() {
        // Travel is unchanged: High (4, 6), Low (2, 2). High now leaves a 1dp step over a 1dp outline.
        assertEquals(listOf(SlabLayer(0f, 2f, SlabRole.Outline), SlabLayer(0f, 1f, SlabRole.Step2)), slabLayers(SlabDepth.High, 1f))
        assertEquals(listOf(SlabLayer(0f, 2f, SlabRole.Outline)), slabLayers(SlabDepth.Low, 1f))
    }

    @Test fun halfPressedKeepsOnlyLayersStillBelowTheSurface() {
        // High travel is (4, 6); at p = 0.5 the surface has moved (2, 3).
        assertEquals(
            listOf(SlabLayer(2f, 5f, SlabRole.Outline), SlabLayer(2f, 4f, SlabRole.Step2), SlabLayer(0f, 1f, SlabRole.Step1)),
            slabLayers(SlabDepth.High, 0.5f),
        )
    }

    /** HD spec §2: same depths, but the ink outline shows as a 1dp line beyond the layer in front of it. */
    @Test fun everySlabLineIsOneDp() {
        for (d in listOf(SlabDepth.Low, SlabDepth.High)) {
            val (outline, next) = slabLayers(d, 0f)
            assertEquals(SlabRole.Outline, outline.role)
            assertEquals("$d bottom line", 1f, outline.dy - next.dy, 0f)
            assertTrue("$d side line", outline.dx - next.dx <= 1f)
        }
        assertEquals(4f to 6f, slabTravel(SlabDepth.High))
        assertEquals(2f to 2f, slabTravel(SlabDepth.Low))
    }
```

In `app/src/test/java/app/pokihelp/core/designsystem/ColorSchemeTest.kt`, add:

```kotlin
    /** HD spec §2: hard shadows soften to the ink at 22% in light and black at 45% in dark. */
    @Test fun hdShadowsAreTranslucent() {
        for (e in listOf(PokiLightExtended.shadow, PokiLightExtended.cardShadow)) assertEquals(Color(0x382A1F35), e)
        for (e in listOf(PokiDarkExtended.shadow, PokiDarkExtended.cardShadow)) assertEquals(Color(0x73000000), e)
    }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.PixelLinesTest" --tests "app.pokihelp.core.designsystem.SlabTest" --tests "app.pokihelp.core.designsystem.ColorSchemeTest"`
Expected: FAIL at compile with `Unresolved reference: PixelLines`. Once Step 3 adds the token, the slab and shadow tests fail on their values.

- [ ] **Step 3: Add the token**

Append to `core/designsystem/Tokens.kt`:

```kotlin
/** HD line weights (spec H1 §2). */
object PixelLines {
    /** Every outline, bevel line and slab line. */
    val outline = 1.dp
    /** The keyboard focus ring stays 2dp: it is an accessibility indicator. */
    val focus = 2.dp
}
```

- [ ] **Step 4: Surface drawing, slab and shadow colours**

`core/designsystem/PixelModifiers.kt`:

```kotlin
/** 3dp highlight band along the top, just inside the border. */
private fun DrawScope.drawTopHighlight(shape: PixelCornerShape, color: Color) {
    val b = PixelLines.outline.snapPx(density)
    clipPath(shape.path(size, density, b)) {
        drawRect(color, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Size(size.width, b + 3.dp.snapPx(density)))
    }
}

/** 1dp line just inside the border along the top (follows the stepped corners). */
private fun DrawScope.drawTopEdge(shape: PixelCornerShape, color: Color) {
    val b = PixelLines.outline.snapPx(density)
    clipPath(shape.path(size, density, b)) {
        drawRect(color, androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Size(size.width, b + 1.dp.snapPx(density)))
    }
}
```

```kotlin
/** 1dp border that follows the stepped outline exactly (a filled ring, no stroke joins). */
fun Modifier.pixelBorder(width: Dp = PixelLines.outline, color: Color, shape: PixelCornerShape): Modifier =
    drawBehind { drawBorder(shape, width, color) }
```

```kotlin
/** Highlight on top + left, shade on bottom + right: 1dp lines drawn [inset] inside the edge. */
fun Modifier.pixelBevel(hi: Color, lo: Color, shape: PixelCornerShape, inset: Dp = PixelLines.outline): Modifier =
    drawBehind { drawBevel(shape, hi, lo, inset, PixelLines.outline) }
```

In `pixelSurface`'s `drawBehind`:

```kotlin
                drawBevel(shape, if (down) bevelLo else bevelHi, if (down) bevelHi else bevelLo, PixelLines.outline, PixelLines.outline)
```
```kotlin
            drawBorder(shape, PixelLines.outline, borderColor)
```

`core/designsystem/Slab.kt` — replace `HIGH` and `LOW` with:

```kotlin
// HD (spec H1 §2): the same depths, but the ink outline shows as a 1dp line (Low: below and to the right).
private val HIGH = listOf(
    SlabLayer(4f, 8f, SlabRole.Outline), SlabLayer(4f, 7f, SlabRole.Step2),
    SlabLayer(2f, 4f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1),
)
private val LOW = listOf(SlabLayer(2f, 4f, SlabRole.Outline), SlabLayer(1f, 3f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1))
```

`core/designsystem/Color.kt`. In `PokiLightExtended`:

```kotlin
    shadow = Color(0x382A1F35), // HD: the ink at 22%
    cardShadow = Color(0x382A1F35),
```

In `PokiDarkExtended`:

```kotlin
    shadow = Color(0x73000000), // HD: black at 45%
    cardShadow = Color(0x73000000),
```

- [ ] **Step 5: Control outlines**

Add `import app.pokihelp.core.designsystem.PixelLines` to each component file below.

- `components/BlockBar.kt`: KDoc `2dp border` → `1dp border`. Then `val b = PixelLines.outline.toPx().let { kotlin.math.round(it).coerceAtLeast(1f) }`
- `components/PixelProgressBar.kt` line 50: `val b = round(PixelLines.outline.toPx()).coerceAtLeast(1f)` (it must match `drawBlockBar`'s border).
- `components/PixelSlider.kt`:
  ```kotlin
          val b = round(PixelLines.outline.toPx()).coerceAtLeast(1f)
          val ring = round(PixelLines.focus.toPx()).coerceAtLeast(1f)
  ```
  and the focus line becomes
  ```kotlin
          if (focused) drawRect(c.primary, Offset(x - ring, y - ring), Size(thumbW + 2 * ring, thumbH + 2 * ring))
  ```
  (the notches and thumb outline keep using `b`).
- `components/PixelSwitch.kt` line 67: `val b = round(PixelLines.outline.toPx()).coerceAtLeast(1f)`. Line 68 stays `val inset = b + round(2.dp.toPx())` (a 2dp gap, not a line).
- `components/CalcResultCard.kt` (`HpBar`): `val b = kotlin.math.round(PixelLines.outline.toPx()).coerceAtLeast(1f)`. The Sitrus tick keeps 2dp:
  ```kotlin
              if (sitrusTick) {
                  val tick = kotlin.math.round(2.dp.toPx())
                  drawRect(HpBarColors.Ink, Offset(l + w / 2 - tick / 2, 0f), Size(tick, size.height))
              }
  ```
- `components/SegmentedControl.kt`: `private val TRACK_BORDER = PixelLines.outline`. In the KDoc, `(2dp border, no slab)` → `(1dp border, no slab)`.
- `components/PixelTabRow.kt` line 70: `Box(Modifier.fillMaxWidth().height(PixelLines.outline).background(c.outlineVariant))`. In the KDoc, `a 2dp outlineVariant rule` → `a 1dp outlineVariant rule`.
- `components/PixelSurface.kt` KDoc: `fill, top highlight and 2dp stepped border` → `fill, top highlight and 1dp stepped border`. In `PixelCard`'s KDoc, `get a 2dp primary border` → `get a 1dp primary border`.

- [ ] **Step 6: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.PixelLinesTest" --tests "app.pokihelp.core.designsystem.SlabTest" --tests "app.pokihelp.core.designsystem.ColorSchemeTest" --tests "app.pokihelp.core.designsystem.components.SlabDepthMappingTest"`
Expected: PASS.

- [ ] **Step 7: Full build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures.

- [ ] **Step 8: Commit**

```bash
git add -A app/src
git commit -m "$(cat <<'EOF'
HD look: 1dp outlines, bevels and slab lines, softer hard shadows

A PixelLines token draws every outline, bevel line and slab line at 1dp. The focus ring stays 2dp. Shadows become the ink at 22% in light and black at 45% in dark; offsets and press travel are unchanged.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
EOF
)"
```

---

### Task 4: Corner shapes in 1dp steps

**Files:**
- Modify: `core/designsystem/PixelShape.kt:59-66` (`PixelShapes`)
- Test: `core/designsystem/PixelShapeTest.kt`

**Interfaces:**
- Consumes: `PixelCornerShape(stepDp: Dp, steps: Int, corners: PixelCorners = All)`, `points(w, h, density, inset)` (unchanged).
- Produces: `PixelShapes.c2/c4/c6/c8/c8Top/c8Bottom`, same names and same overall corner size, with `stepDp = 1.dp` and `steps` = 2/4/6/8/8/8.

- [ ] **Step 1: Write the failing tests**

In `app/src/test/java/app/pokihelp/core/designsystem/PixelShapeTest.kt`, change the header comment to `// density 2: every token steps 1dp = 2px; c2 = 2 stairs, c4 = 4, c8 = 8.` and replace the first four tests with:

```kotlin
    @Test fun c2HasTwentyVerticesWithTwoStairsPerCorner() {
        val p = PixelShapes.c2.points(100f, 60f, d)
        assertEquals(20, p.size)
        assertEquals(listOf(Offset(0f, 4f), Offset(2f, 4f), Offset(2f, 2f), Offset(4f, 2f), Offset(4f, 0f)), p.take(5))
        assertEquals(listOf(Offset(96f, 0f), Offset(96f, 2f), Offset(98f, 2f), Offset(98f, 4f), Offset(100f, 4f)), p.subList(5, 10))
    }

    @Test fun c4HasThirtySixVerticesAndFourStairs() {
        val p = PixelShapes.c4.points(100f, 60f, d)
        assertEquals(36, p.size)
        assertEquals(
            listOf(
                Offset(0f, 8f), Offset(2f, 8f), Offset(2f, 6f), Offset(4f, 6f), Offset(4f, 4f),
                Offset(6f, 4f), Offset(6f, 2f), Offset(8f, 2f), Offset(8f, 0f),
            ),
            p.take(9),
        )
    }

    @Test fun c8BottomHasSquareTopAndSteppedBottom() {
        val p = PixelShapes.c8Bottom.points(100f, 60f, d)
        assertEquals(2 + 34, p.size)
        assertEquals(Offset(0f, 0f), p[0])
        assertEquals(Offset(100f, 0f), p[1])
        assertEquals(Offset(100f, 44f), p[2])   // right edge down to the first bottom-right stair (still 16px = 8dp)
        assertEquals(Offset(84f, 60f), p[18])   // last stair lands on the bottom edge
        assertTrue(p.none { it.y < 0f || it.x < 0f || it.x > 100f || it.y > 60f })
    }

    @Test fun stepSnapsToWholePhysicalPixels() {
        // 1dp at 2.625 = 2.625 -> 3px
        val p = PixelShapes.c2.points(100f, 60f, 2.625f)
        assertEquals(Offset(3f, 6f), p[1])
        assertEquals(1f, PixelCornerShape(0.1.dp, 1).points(10f, 10f, 1f)[1].x, 0f)
    }

    /** HD spec §3: same corner size as before, in 1dp stairs. */
    @Test fun everyTokenSteps1dpAndKeepsItsSize() {
        val sizes = listOf(PixelShapes.c2 to 2, PixelShapes.c4 to 4, PixelShapes.c6 to 6, PixelShapes.c8 to 8, PixelShapes.c8Top to 8, PixelShapes.c8Bottom to 8)
        for ((shape, dp) in sizes) {
            assertEquals(1.dp, shape.stepDp)
            assertEquals(dp, shape.steps)
        }
        assertEquals(PixelCorners.Top, PixelShapes.c8Top.corners)
        assertEquals(PixelCorners.Bottom, PixelShapes.c8Bottom.corners)
    }
```

The other tests in the file (`stepEasingReturnsOnlyNDiscreteValues`, `insetRingKeepsOuterStairCount`, `snapPxIsWholeAndAtLeastOne`) stay as they are.

- [ ] **Step 2: Run the test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.PixelShapeTest"`
Expected: FAIL, for example `expected:<20> but was:<12>`.

- [ ] **Step 3: Implement**

Replace `object PixelShapes` in `core/designsystem/PixelShape.kt` with:

```kotlin
/** HD (spec H1 §3): the same corner sizes as before (2, 4, 6, 8dp), built from 1dp stairs. */
object PixelShapes {
    val c2 = PixelCornerShape(1.dp, 2)
    val c4 = PixelCornerShape(1.dp, 4)
    val c6 = PixelCornerShape(1.dp, 6)
    val c8 = PixelCornerShape(1.dp, 8)
    val c8Top = PixelCornerShape(1.dp, 8, PixelCorners.Top)
    val c8Bottom = PixelCornerShape(1.dp, 8, PixelCorners.Bottom)
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.PixelShapeTest"`
Expected: PASS.

- [ ] **Step 5: Full build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/PixelShape.kt app/src/test/java/app/pokihelp/core/designsystem/PixelShapeTest.kt
git commit -m "$(cat <<'EOF'
HD look: pixel corners keep their size but step in 1dp stairs

c2, c4, c6 and c8 (with c8Top and c8Bottom) now use 2, 4, 6 and 8 stairs of 1dp, so the same silhouette reads as a crisp pixel-rounded corner.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
EOF
)"
```

---

### Task 5: Cleaner bright cream (light theme only)

**Files:**
- Modify: `core/designsystem/Color.kt` (`PokiLightColors`, plus `slabFill`/`slabStep1`/`slabStep2` in `PokiLightExtended`)
- Modify: `app/src/main/res/values/colors.xml`
- Modify: `core/designsystem/Scenery.kt` (the `day` palettes only)
- Test: `core/designsystem/ColorSchemeTest.kt`, `core/designsystem/SlabTest.kt`, `core/designsystem/SceneryTest.kt`

**Interfaces:**
- Consumes: `BackdropScene`, `BackdropPalette(sky, groundA, groundB)`, `contrastRatio`, `AA_CONTRAST` (unchanged).
- Produces: new light values only. No signature changes. The dark palette is untouched.

- [ ] **Step 1: Write the failing tests**

In `ColorSchemeTest.kt`, `lightSchemeMatchesHandoff` changes one line: `assertEquals(Color(0xFFFBF6EA), PokiLightColors.surface)`. Then add:

```kotlin
    /** HD spec §4: cleaner bright cream, light theme only. */
    @Test fun lightThemeIsTheCleanerBrightCream() {
        with(PokiLightColors) {
            for (c in listOf(background, surface, surfaceTint, inverseOnSurface)) assertEquals(Color(0xFFFBF6EA), c)
            assertEquals(Color(0xFFFFFDF7), surfaceContainerLowest)
            assertEquals(Color(0xFFF5EEDD), surfaceContainerLow)
            assertEquals(Color(0xFFEFE6D0), surfaceContainer)
            assertEquals(Color(0xFFE8DCC2), surfaceContainerHigh)
            assertEquals(Color(0xFFE0D2B4), surfaceContainerHighest); assertEquals(Color(0xFFE0D2B4), surfaceVariant)
            assertEquals(Color(0xFFC9B994), outlineVariant)
        }
        assertEquals(Color(0xFF0C0D26), PokiDarkColors.background) // dark unchanged
    }

    /** Every text role keeps AA on every light surface (spec: darken text, never the surface, if one fails). */
    @Test fun lightTextKeepsAaOnEveryCreamSurface() {
        with(PokiLightColors) {
            for (bg in listOf(background, surfaceContainerLowest, surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest)) {
                for (fg in listOf(onSurface, onSurfaceVariant, primary)) {
                    val r = contrastRatio(fg, bg)
                    assertTrue("$fg on $bg is $r", r >= AA_CONTRAST)
                }
            }
        }
    }
```

In `SlabTest.slabTokensMatchSpec`, the light block becomes (ruling 16):

```kotlin
        with(PokiLightExtended) {
            assertEquals(Color(0xFFFFFDF7), slabFill); assertEquals(Color(0xFFFFFFFF), slabHi)
            assertEquals(Color(0xFFE0D2B4), slabStep1); assertEquals(Color(0xFFC9B994), slabStep2)
        }
```

In `SceneryTest.kt`, add `import androidx.compose.ui.graphics.Color` and:

```kotlin
    /** HD spec §4: light scenes move with the page (HSL lightness +0.049, hue and saturation kept). */
    @Test fun dayPalettesFollowTheBrighterCream() {
        val expected = mapOf(
            BackdropScene.Meadow to BackdropPalette(Color(0xFFE5F0F5), Color(0xFFDDEAC2), Color(0xFFCADDAC)),
            BackdropScene.Lab to BackdropPalette(Color(0xFFE4F4EB), Color(0xFFF5F0E4), Color(0xFFE5DFCC)),
            BackdropScene.Arena to BackdropPalette(Color(0xFFFAE5CF), Color(0xFFF0E5D1), Color(0xFFE3D2B4)),
            BackdropScene.Camp to BackdropPalette(Color(0xFFF0ECF7), Color(0xFFF6DBD5), Color(0xFFE0D3B6)),
            BackdropScene.Stadium to BackdropPalette(Color(0xFFFBE9BA), Color(0xFFEFE4C9), Color(0xFFDFD0AE)),
        )
        for (scene in BackdropScene.entries) assertEquals("$scene", expected[scene], scene.day)
    }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.ColorSchemeTest" --tests "app.pokihelp.core.designsystem.SlabTest" --tests "app.pokihelp.core.designsystem.SceneryTest" --tests "app.pokihelp.core.designsystem.WindowColorsTest"`
Expected: FAIL on the cream values (for example `expected:<Color(0.98...)> but was:<Color(0.96...)>`). `WindowColorsTest` still passes, because both sides are still the old cream.

- [ ] **Step 3: Implement**

`core/designsystem/Color.kt`, in `PokiLightColors` (every other entry stays):

```kotlin
    background = Color(0xFFFBF6EA),
    surface = Color(0xFFFBF6EA),
    surfaceVariant = Color(0xFFE0D2B4),
    surfaceTint = Color(0xFFFBF6EA),
    outlineVariant = Color(0xFFC9B994),
    inverseOnSurface = Color(0xFFFBF6EA),
    surfaceContainerLowest = Color(0xFFFFFDF7),
    surfaceContainerLow = Color(0xFFF5EEDD),
    surfaceContainer = Color(0xFFEFE6D0),
    surfaceContainerHigh = Color(0xFFE8DCC2),
    surfaceContainerHighest = Color(0xFFE0D2B4),
```

In `PokiLightExtended`:

```kotlin
    slabFill = Color(0xFFFFFDF7), slabHi = Color(0xFFFFFFFF), slabStep1 = Color(0xFFE0D2B4), slabStep2 = Color(0xFFC9B994),
```

`app/src/main/res/values/colors.xml`:

```xml
    <color name="window_background">#FBF6EA</color>
```

`core/designsystem/Scenery.kt`, the first `BackdropPalette` (day) of each scene. Night palettes and tiles stay:

```kotlin
    Meadow(
        BackdropPalette(Color(0xFFE5F0F5), Color(0xFFDDEAC2), Color(0xFFCADDAC)),
```
```kotlin
    Lab(
        BackdropPalette(Color(0xFFE4F4EB), Color(0xFFF5F0E4), Color(0xFFE5DFCC)),
```
```kotlin
    Arena(
        BackdropPalette(Color(0xFFFAE5CF), Color(0xFFF0E5D1), Color(0xFFE3D2B4)),
```
```kotlin
    Camp(
        BackdropPalette(Color(0xFFF0ECF7), Color(0xFFF6DBD5), Color(0xFFE0D3B6)),
```
```kotlin
    Stadium(
        BackdropPalette(Color(0xFFFBE9BA), Color(0xFFEFE4C9), Color(0xFFDFD0AE)),
```

- [ ] **Step 4: Run the tests to verify they pass**

Run the same command as Step 2, plus `--tests "app.pokihelp.core.designsystem.components.SkeletonFramesTest" --tests "app.pokihelp.feature.home.UpdateBarContrastTest"`.
Expected: PASS. `SceneryTest.everyBackdropColourKeepsAaWithBothTextColours` passes, with its weakest pair at 5.21:1.

- [ ] **Step 5: Full build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, 0 failures.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/Color.kt app/src/main/java/app/pokihelp/core/designsystem/Scenery.kt app/src/main/res/values/colors.xml app/src/test/java/app/pokihelp/core/designsystem
git commit -m "$(cat <<'EOF'
HD look: cleaner bright cream light theme with near-white cards

The page moves to #FBF6EA and the surface ramp lightens with it. Cards and their slab steps follow. The window and splash colour follow the page, and the light scenes keep their gentle step off it. Every text pair still passes AA. Dark is unchanged.

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
EOF
)"
```

---

## Acceptance (spec "Testing", after Task 5)

- Unit tests:
  - Label, eyebrow and title fonts, sizes, line heights and tracking; headline and display; the top bar steps; the M3 mapping; no Silkscreen (`TypographyTest`).
  - The chrome cap on label, eyebrow and title only (`ChromeTextScaleTest`).
  - Caps policy and sentence-case sheet headings (`ChromeCaseTest`).
  - 1dp outlines, the 2dp focus ring, 1dp slab lines and soft shadows (`PixelLinesTest`, `SlabTest`, `ColorSchemeTest`).
  - 1dp corner steps at unchanged corner sizes (`PixelShapeTest`).
  - Cream values, light text AA, scene AA and the window colour (`ColorSchemeTest`, `SceneryTest`, `WindowColorsTest`).
  - The 526 existing tests stay green (some updated to new values, none deleted).

### Device check (the controller runs this on emulator cma_16)

Take before (`main` b4061ff) and after screenshots of each item, and send them to the user.

1. Every tab (Home, Dex, Calc, Teams, Meta) in light and dark, at 411dp/font 1.0 and 320dp/font 1.3.
2. Pokémon detail (a short name, a long hyphenated name, a dual type) in light and dark. Check the hero name steps (22/18/16) without a mid-word break, the stat picker at 320dp/1.3, and the tab row.
3. Settings (the credits list no longer names Silkscreen), the Team editor (Stat Points, Moves, Weak spot, Rename team and Imported with notes sheets), the Speed page, the Type chart page and the Regulation page.
4. Nav rail (a width above Compact) and landscape.
5. Text: no truncation or mid-word break, for example "Favourites", "SP optimizer", tab rows, nav labels, quick tools and the segmented format toggle. Words show as written. Section headers are caps eyebrows. Type chips, KO badges and threat cells are still caps. Top bar titles fit, or step to 18sp before they hide.
6. Lines: 1dp outlines look even at this density (2.625x rounds 1dp to 3px). Bevels, slab bottoms (1dp ink line), the slider focus ring is still 2dp (move focus with a keyboard or D-pad), the switch, block bars and the HP bar.
7. Corners: c2 on chips, c4 on buttons, c6 on cards and c8Top on sheets show fine 1dp stairs with no gaps between the border and the fill.
8. Shadows: the flat surfaces (Team editor "Weak spot" badge, Team sheet rows) show a soft translucent shadow, including over the scenery.
9. Light cream: cards are near-white and still read as separate from the page. A selected card (1dp primary border) is still clearly selected. Scenery skies are a gentle step off the page. The cold-start splash is the new cream with no flash.
10. TalkBack spot check: a section header reads "My teams" (not spelled out), and a type chip reads "Fire".
11. logcat: no FATAL or ANR.

### Risks the controller should watch

- Departure Mono is drawn on an 11px grid, so at 13 and 14sp it may look soft on some densities. If it reads blurry on cma_16, the fix is a size choice (spec change), not code.
- Some labels get narrower (mono, no caps) and some wider (tracking), so fit steps may land on different sizes than today. The fit logic is unchanged and measures what it draws.
- With 1dp lines and the brighter page, the light theme has less contrast between card and page, and the selected-card border is thinner. Judge both on device (items 6 and 9).
- `SettingsScreen.kt` and `ui/PokiHelpAppUi.kt` edits may need a trivial merge fix with offline-sprites.
