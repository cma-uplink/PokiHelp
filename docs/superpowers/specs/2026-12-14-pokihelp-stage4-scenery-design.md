# PokiHelp stage 4: scenery

Stage 4 of the look programme (stages 1–3 are merged into `part3-14bit-restyle`). It adds four things, all drawn in our own code with no new dependency:

1. Pixel backdrops behind the five tabs.
2. Type-tinted Pokémon detail hero.
3. A real adaptive app icon (the app has none today and shows the Android default).
4. A splash screen that matches it.

Out of scope: new screens, data or behaviour; backdrops on sub-screens (Settings, Team, Stat tiers, Type chart, Regulation); motion in the scenery (no drifting clouds or parallax); the 512px Play Store image; seasonal banners; the `androidx.core:core-splashscreen` library (it would be a new dependency).

## Binding rules (from the part 3 handoff and the user's standing rules)

- Visual change only. Keep every screen's behaviour, navigation, data, view models and logic.
- No Hilt, no Room, no dynamic color. No new dependency.
- No rounded corners, no blurred elevation.
- Pixel art scales by whole numbers only, drawn with `FilterQuality.None` (or whole-pixel rects).
- Accessibility: AA contrast for all text on every new background colour, 48dp touch targets unchanged, body ≥ 14sp, reduced-motion version of any animation (this stage adds none).
- Professional and compact: scenery stays quiet and never pushes content down or adds height. Check at 411dp with font 1.0 and at 320dp with font 1.3, light and dark.
- Respect window insets on every screen size.
- All art hand-made in code. Never PixelLab or another generator. Nothing copies official Pokémon art.

## 1. Pixel backdrops

**What the user sees.** Each tab has a quiet scene behind its content: a dithered "sky" band at the top of the content area and a tiled ground strip at the bottom, just above the navigation bar. Cards, lists and controls stay on top and look the same as now. The middle of the screen stays plain so text stays easy to read.

| Tab | Scene | Sky hue | Ground tile (16×8 art px) |
|---|---|---|---|
| Home | Meadow | sky blue | grass tufts |
| Dex | Lab | mint | checker floor tiles |
| Calc | Arena | warm orange | court line and gravel |
| Teams | Camp | lavender | pennant bunting on a rope |
| Meta | Stadium | gold | bleacher steps |

**Shape.**
- Sky band: 32dp at the top of the content area, directly under the top bar. Four 8dp steps from the scene sky colour down to the page background. The joins between steps use the 4×4 Bayer matrix already in `PixelDissolve.kt` (reuse `BAYER_4`, do not copy it), with 2dp dither cells.
- Ground strip: one row of the scene's 16×8 tile, repeated across the width, at 2dp per art pixel (so 16dp tall), sitting on the bottom of the content area.
- Each art pixel is a whole number of device pixels: use `PixelArt.integerScale` (target 2dp per art px) and draw whole-pixel rects or a repeat shader over a bitmap built at that scale, with `FilterQuality.None`.
- The backdrop does not scroll and does not animate. It adds no height and no padding.

**Colour.** Each scene has two small palettes, one per theme: a sky colour and two ground colours. Every colour is a gentle step off the theme background. Hard rule, enforced by a unit test: every backdrop colour keeps ≥ 4.5:1 contrast with both `onSurface` and `onSurfaceVariant` in its theme. In dark mode the sky reads as a faint coloured glow at the top and the ground sits slightly lighter than the background.

**Where it is drawn.** The shell draws the backdrop full width, behind the Scaffold, chosen from the current tab route. The Scaffold container becomes transparent for tab routes so the backdrop shows through. The top bar and navigation bar stay opaque. Sub-screens and Pokémon detail keep the plain background. On wide screens (content capped at `MaxContentWidth`) the backdrop still spans the whole window. When the tab changes, the backdrop switches at once under the dissolving content; it does not dissolve itself.

## 2. Type-tinted detail

**What the user sees.** The Pokémon detail hero, now a flat block of the first type's tint, becomes a vertical run of dithered colour bands in the Pokémon's type colours (Fire is warm reds and oranges, Water is blues, and so on).

**Shape.**
- Four equal bands from top to bottom, with Bayer-dithered joins (2dp cells, 8dp tall join) using the shared `BAYER_4`.
- Single type: the bands step from the type's `tint` to a deeper step (the `accent` at 25% over `tint` that the hero chip already uses), over four bands.
- Two types: the top two bands are the first type's tint, the bottom two step into the second type's tint.
- The hero keeps its current size, layout, `PixelShapes.c8Bottom` shape, controls, shared-element sprite flight and bob. The status-bar scrim keeps using the first type's `tint`, which matches the top band.

**Colour.** Hard rule, enforced by a unit test over all 18×18 type pairs in both themes: the first type's `onTint` keeps ≥ 4.5:1 contrast with every band colour. The code makes the same check at run time: if a pair fails it, the hero uses the first type's single-type ramp instead. A unit test covers this fallback.

## 3. App icon

The app has no icon today. Add an adaptive icon following `docs/pokihelp-14bit-pixel-art-list.md` §1:

- **Foreground:** Bitto idle (the 24×24 art in `art/Bitto.kt`) at 2dp per art pixel (48dp), centred on the 108dp canvas. Every opaque pixel lies inside the 66dp safe circle.
- **Background:** gold `#FFC83D` with a 2dp ink grid (`#1C1428` at 10%) every 12dp, full bleed.
- **Monochrome (Android 13+):** Bitto's silhouette in a single colour, same placement as the foreground.
- Vector drawables use a 54×54 viewport on the 108dp canvas, so one viewport unit is 2dp and every rect sits on whole dp.
- `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml`, wired in the manifest as `android:icon` and `android:roundIcon`. minSdk is 26, so no PNG fallback is needed.
- **Single source of truth:** a JVM generator turns the Bitto idle grid into the drawable XML. A unit test regenerates the XML and fails if the checked-in files differ, so the icon can never drift from the in-app Bitto. A second test checks the safe circle.

## 4. Splash screen

- **Android 12+ (`values-v31`):** the system splash shows Bitto on the page background colour, via `android:windowSplashScreenBackground` and `android:windowSplashScreenAnimatedIcon`. The splash icon is its own vector: Bitto at 4dp per art pixel (96dp) on a 288dp canvas, inside the 192dp circle. No icon background. It is static; the system handles timing and exit.
- **Android 8–11:** `android:windowBackground` becomes a layer-list of the background colour plus the same Bitto, centred.
- **Background colour fix:** the light window background is `#FBF8FF` today, which does not match the cream page (`#F6ECD6`), so the first frame flashes. Move both theme window colours into `values/colors.xml` and `values-night/colors.xml`, matching `colorScheme.background` in each theme. A unit test reads both XML files and checks they equal `Color.kt`.
- No "keep on screen" delay: the splash goes away at the first frame, as it does now.

Known limit: on devices with a fractional density (for example 420dpi, where 2dp is 5.25px), the system draws vector resources itself, so a 1px seam can differ between rows. In-app drawing still uses whole-number scales.

## Testing

Unit tests (JVM, the same style as `TypeColorsTest` and `NightGlowTest`):
- Backdrop colour contrast against `onSurface` and `onSurfaceVariant`, every scene, both themes.
- Each scene tile: well-formed grid (every row the same width, only palette characters, 16×8).
- Hero band contrast for all 18×18 type pairs, both themes, plus the fallback rule.
- Band and sky dither: pure helper functions that return the band colour at a given row and column, tested at the joins.
- Icon XML golden check, icon safe-circle check, splash safe-circle check.
- Window colour resources match `Color.kt`.

On the emulator (cma_16 only), with screenshots:
- All five tabs, light and dark, at 411dp/font 1.0 and 320dp/font 1.3: the scenery is visible, quiet, and does not change any layout.
- Detail for a single-type, a dual-type and a dark-theme Pokémon.
- The launcher icon on the home screen, and a cold-start splash frame.
- No FATAL or ANR in logcat.
