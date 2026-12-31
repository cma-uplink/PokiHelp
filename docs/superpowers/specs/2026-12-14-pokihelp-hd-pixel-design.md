# PokiHelp: HD pixel look

## Why

The user wants to keep the pixel style but stop the app feeling old. In their words, "HD pixel art, buttons clean and modern". Today the old feel comes from five things:

1. **Silkscreen everywhere.** Silkscreen is a chunky 8-bit, all-caps font. It is used for every title, tab, button, chip, nav label and section header.
2. **Heavy lines.** Every card and control has a 2dp pure-ink outline, a 2dp hard shadow in near-black ink and 2dp bevels.
3. **Coarse corners.** The cut corners are built from 2dp steps, so they look jagged rather than crafted.
4. **Coarse art grid.** Icons are drawn on a 16×16 grid shown at 2×, Bitto on a 24×24 grid shown at 3–5×, and the scenery and dither use 2dp cells.
5. **Upscaled pixel sprites.** The 96px gen5 sprites are blown up 2–3× in large slots.

The "HD pixel" direction keeps every pixel rule (hard edges, whole-pixel geometry, no blur, no rounded corners, art drawn in code). It halves the pixel grid, moves text to clean modern type and keeps pixel type for small labels and numbers. That gives the look of modern high-res pixel art ("HD-2D") instead of an 8-bit console.

## Plan of stages

- **H1, tokens (this spec):** type, lines, shadows, bevels, corners and the cleaner light palette. It changes the whole app at once from a few design-system files.
- **H2, HD art:**
  - Redraw the icon set on a 32×32 grid at 1dp per art pixel, with 3-tone shading.
  - Redraw Bitto on a 48×48 grid. The app icon and splash follow automatically through the existing generator.
  - Draw scenery and dither at 1dp cells.
  - Detail hero and calc cards default to the smooth HOME render; lists keep the crisp gen5 pixel sprite at whole-number scale.
  - It gets its own spec after H1 merges.

## Binding rules

- Visual change only. Keep every screen's behaviour, navigation, data, view models and logic.
- No new dependency. Fonts already bundled: Inter, Departure Mono, JetBrains Mono (Silkscreen stays bundled only if something still uses it).
- No rounded corners, no blurred elevation. Shapes stay stair-cut, and shadows stay hard offsets.
- Pixel geometry stays on whole device pixels (`snapPx`).
- Accessibility: AA contrast, 48dp touch targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion versions unchanged.
- Professional and compact: no mid-word breaks, truncation or new height. Check at 411dp/font 1.0 and 320dp/font 1.3, light and dark, plus the nav rail and landscape.
- Existing tests keep passing. Tests that pin old values (for example 2dp outlines or Silkscreen styles) are updated to the new values, never deleted.

## 1. Type

| Role (today's token) | Today | HD |
|---|---|---|
| Labels: buttons, chips, tabs, segmented, nav labels, badges (`pixel16`) | Silkscreen 16sp, ALL CAPS | Departure Mono 14sp, line height 16sp, letter spacing 0.02em, text as written (no forced caps) |
| Top bar titles, sheet and screen headings (`pixel24`, `pixel24Bold`) | Silkscreen 24sp, caps | Inter 700, 22sp, line height 28sp, sentence case |
| Section headers ("My teams", "Recent and favourites") | Silkscreen 16sp caps | Departure Mono 13sp, ALL CAPS, letter spacing 0.08em: a small modern "eyebrow" label |
| Display (`pixel32Bold`, `pixel48`) | Silkscreen 32/48sp | Inter 700, 28sp/34sp line height and 40sp/46sp line height |
| Numbers (`number22`, `number44`), table, body, captions | Departure Mono, JetBrains Mono, Inter | Unchanged |

- Rename the tokens by role (`label`, `eyebrow`, `title`, `headline`, `display`), not by font. Every call site moves to the new names.
- Remove the forced `.uppercase()` on chrome text: the top bar title, tabs, nav labels, buttons, segmented control, snackbar, empty state, list rows and Home cards. The words show as they are written in code. Type chips, the KO verdict badge and the threat matrix keep caps, because they are short codes. Domain logic `.uppercase()` (`Stats.kt`, `Damage.kt`, `CalcLogic.kt`) is untouched.
- `chromeTextScale` and `ChromeMaxFontScale` keep capping chrome label growth at font 1.15. They now apply to `label`, `eyebrow` and `title`.
- The top bar's two-step title fit (`pickTitleStyleIndex`) keeps working with the new title style plus a smaller step (Inter 700 18sp).

## 2. Lines, shadows and bevels

- Outlines: 2dp → 1dp, in the existing `outline` colour.
- Hard shadows: offset stays 2dp (it reads as depth), but the colour softens to the ink at 22% alpha in light and black at 45% in dark. Pressed states keep their current offset behaviour.
- Bevels: 2dp → 1dp highlight and lowlight lines.
- The slab ramp keeps its depths, but every slab line is 1dp.
- The pixel focus ring (slider, from stage 3) stays 2dp, because it is an accessibility indicator.

## 3. Corners

`PixelCornerShape` keeps its overall size but uses 1dp steps: `c2` = 2 steps of 1dp, `c4` = 4 steps, `c6` = 6 steps, `c8` = 8 steps (and `c8Bottom`). The silhouette stays exactly as wide, but the stair is twice as fine, so it reads as a crisp pixel-rounded corner.

## 4. Cleaner bright cream (light theme only)

The user picked "cleaner bright cream": a lighter, cleaner cream background with near-white cards. It is still warm, but less beige. The dark theme is unchanged.

| Token | Today | HD |
|---|---|---|
| background, surface, surfaceTint, inverseOnSurface | `#F6ECD6` | `#FBF6EA` |
| surfaceContainerLowest | `#FFF9EC` | `#FFFDF7` |
| surfaceContainerLow | `#F1E4C8` | `#F5EEDD` |
| surfaceContainer | `#EADBBB` | `#EFE6D0` |
| surfaceContainerHigh | `#E2D0AC` | `#E8DCC2` |
| surfaceContainerHighest, surfaceVariant | `#D8C49C` | `#E0D2B4` |
| outlineVariant | `#B8A585` | `#C9B994` |

- Every text and contrast test must still pass. If a pair drops below AA, darken the text colour, not the surface, and note it as a ruling.
- `res/values/colors.xml` `window_background` follows the new background, because `WindowColorsTest` checks they match. The splash then uses the new cream automatically.
- The stage 4 scene palettes are hand-picked steps off the old background. Retune each light scene colour by the same lightness shift, so they stay "a gentle step off the page", and keep `SceneryTest` AA green.

## 5. What stays in H1

Spacing, sizes, layout, the voxel tool icons, the icon set, Bitto, scenery art, the type-tinted hero, sprites, motion, haptics, sounds and the whole dark palette. All art changes are in H2.

## H2 scope, confirmed by the user

The user picked every H2 option:
- HD icons;
- HD Bitto (app icon and splash follow);
- finer scenery and dither (1dp cells, including the hero bands);
- HD Pokémon renders on big slots (detail hero, calc cards), with lists keeping crisp pixel sprites.

H2 starts after H1 and the offline-pictures branch merge, because it touches `SpriteSlot.kt`.

## Testing

- Update the unit tests that pin the old values (type tokens, line widths, corner steps) and add tests for:
  - every label, eyebrow and title style uses the new font, size and letter spacing;
  - `PixelCornerShape` outlines step 1dp;
  - outline width is 1dp;
  - the chrome cap applies to the new styles.
- Emulator (cma_16): every tab, Pokémon detail, Settings, Team editor, the Speed and Type chart pages and the Regulation page, light and dark, at 411dp/1.0 and 320dp/1.3, plus the nav rail and landscape. Check for no truncation or mid-word breaks (for example "Favourites", "SP optimizer", tab rows) and no FATAL or ANR. Send before/after screenshots.
