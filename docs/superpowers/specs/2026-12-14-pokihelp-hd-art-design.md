# PokiHelp: HD art (stage H2 of the HD pixel look)

## Why

H1 made the type, lines, corners and palette modern. The art is still on the old coarse grids: 16×16 icons, a 24×24 Bitto, 2dp scenery and dither cells, and 96px gen5 sprites blown up on the calc cards. Next to 1dp lines it now looks like the old part of the app. H2 redraws the art on grids twice as fine, so every picture matches the "HD pixel" look. It keeps every pixel rule.

Parent spec: `docs/superpowers/specs/2026-12-14-pokihelp-hd-pixel-design.md` ("Plan of stages", "H2 scope, confirmed by the user").

## Scope (user-confirmed, all four)

1. **HD icons.** Redraw the 41 `PixelIcons` on a 32×32 grid. The 10 coloured glyphs get 3-tone shading lit from the top left and a 1-art-px ink outline. The 31 utility glyphs stay single-colour and keep tinting.
2. **HD Bitto** on a 48×48 grid: all 10 poses and the 3 blink frames. The launcher icon (foreground and monochrome) and the splash are regenerated from it by the existing generator.
3. **Finer scenery and dither.** The tab backdrops (sky dither and ground tile) and the detail hero bands move to 1dp cells. Palettes, the weakest-contrast rule (light ≥ 5.21:1, H1 ruling 17) and the dark palette stay.
4. **HD Pokémon renders on big slots.** The detail hero and the calc screen's two Pokémon cards show the smooth HOME render. Lists keep the crisp gen5 pixel sprite at a whole-number scale. The offline-pictures behaviour stays.

## Decisions and rulings

Each ruling can be undone. The cost of undoing it is given.

1. **"1dp per art pixel" is read as "half today's art pixel, same box".** Today an icon is 16 art px in a 16dp or 24dp box. A 32 art px icon at a full 1dp per art pixel would be 32dp, twice today's size, which breaks "same on-screen size". So the boxes stay (16dp glyph, 24dp button glyph, 48dp and 24dp Bitto) and the finer grid fills them. *If wrong:* every box doubles, which is a layout change in every screen.
2. **Whole-number scales stay, so the drawn size moves with density more than before.** `PixelIcon` keeps its nearest-whole-scale rule and `PixelImage` keeps its largest-scale-that-fits rule. Both now read the grid size from the vector. On the 420dpi check phone (2.625×):

   | Art | Box | Today | H2 |
   |---|---|---|---|
   | Icon, `PixelIcon` | 16dp | 48px, 18.3dp | 32px, 12.2dp |
   | Icon, `PixelIcon` | 24dp | 64px, 24.4dp | 64px, 24.4dp |
   | Icon, `PixelImage` (KO badge, threat cell) | 16dp | 32px, 12.2dp | 32px, 12.2dp |
   | Bitto, empty states | 48dp | 120px, 45.7dp | 96px, 36.6dp |
   | Bitto, top bar | 24dp | 48px, 18.3dp | 48px, 18.3dp |

   At 2.0× and 4.0× every box is drawn exactly. At 3.0× a 16dp glyph draws at 21.3dp, so it overhangs its box by about 2dp a side once its clear margin is counted, and the 24dp top-bar Bitto draws at 16dp. The only way to keep today's sizes on every density is fractional scaling, which the binding rules forbid. *If wrong:* the inline 16dp glyphs at 12.2dp are the risk. The fix is a scale-rule change in one function (prefer the larger scale for 16dp boxes) or a 16-grid fallback for inline glyphs (one task).
3. **The voxel icons are out of H2.** These are the 5 nav icons and 12 tool icons. The parent spec lists "the voxel tool icons" separately from "the icon set" (H1 §5), and its list of old-feeling art (Why, item 4) does not name them. They are isometric renders of 3D prisms. The nav layout maths (`ART_PX`, `bottomGap`, pedestal) is tuned to 24 px. A finer grid at whole-number scales would also shrink the nav icons on the check phone (72px to 48px at 48 art px). *If wrong:* one follow-up task. `VoxelArt.icon` already takes a grid size, so the work is a new size, `ART_PX` and the nav checks.
4. **Utility stroke weight.** The main strokes are 3 art px. No line is thinner than 2 art px, apart from at most 8 pixels of pointed tips. That is a little lighter than today's 2-of-16 and reads as cleaner. Every icon keeps a clear 1 art px margin (content within x, y 1..30). Glyphs meant to be symmetric are mirror-exact within their own bounds. *If wrong:* the `dilate` width is one number per glyph.
5. **Coloured shading.** Light comes from the top left. A mask pixel is the light tone when the pixel above it or to its left is clear. Otherwise it is the dark tone when the pixel below it or to its right is clear. Everything else is the mid tone. The ramps are the existing `VoxelIcons` ramps and `INK`. Coloured masks have strokes of at least 4 px, so all three tones show. *If wrong:* one `when` in `colourise`.
6. **`PixelImage` loses its `artPx` argument.** It reads `imageVector.viewportWidth`, so no caller can pair a 32-grid icon with a 16 scale. This touches every `PixelImage` call (KO badge, threat cell, empty state, top bar, sprite slot silhouette, voxel icon, previews, debug gallery). The icon names and the `PixelIcon` and `VoxelIcon` signatures are unchanged. *If wrong:* put the argument back.
7. **Bitto keeps its palette, poses and blink rules.** The blink frames change only pixels inside the screen. `BittoPose.art` and `BittoPose.blinkArt` are unchanged, and so is the bob, blink and reduced-motion code in `EmptyState`. *If wrong:* nothing to undo.
8. **Launcher and splash.** The foreground and monochrome use a 108-unit viewport at 1dp per unit, so Bitto stays 48dp, centred at origin 30 and inside the 66dp safe circle. The splash uses a 144-unit viewport at 2dp per unit, so Bitto stays 96dp inside the 192dp circle. The gold background layer keeps its own 54-unit grid and is byte-for-byte unchanged. *If wrong:* constants in `IconXml`, then regenerate.
9. **Scenery cell is 1dp at the nearest whole pixel** (`nearestScale(1, 1f, density)`: 3px on the check phone, 2px at 2.0×). Today the floor is used (2dp is 5px at 2.625×). The nearest whole pixel is closer to a true 1dp. *If wrong:* one call in each of two files.
10. **Joins.** A dithered join stays 8dp, now 8 rows of 1dp. Each row shows the next colour on 1, 1, 2, 2, 2, 2, 3, 3 of every 4 cells (25%, 25%, 50% four times, 75%, 75%). The cells are picked as the lowest Bayer levels in that row's 4-cell run, so the 50% rows form a true checkerboard at any start row. The sky is 4 steps of one join each (32 rows of 1dp, the same 32dp). The ground tile is 32×16 at 1dp (the same 32×16dp). *If wrong:* one count list.
11. **What "dither" covers.** It covers the scenery and hero-band joins only. The screen-change pixel dissolve (8dp cells, a motion effect), the nav bar's 2dp wood trim and the sprite slot's silhouette and pedestal art stay as they are. *If wrong:* each is a small follow-up.
12. **Big slots.** These are exactly the detail hero (already `SpriteStyle.Smooth`) and the calc screen's attacker and defender cards (`SpeciesRow`, now Smooth). Everything else stays Pixel: lists, pickers, team cards, Home cards, Speed, the Team editor and Detail moves. `slotSource`'s fallbacks are unchanged. A failed HOME picture tries the saved gen5 picture, and the silhouette shows last. *If wrong:* one `style =` argument per call site.
13. **HOME filtering stays `FilterQuality.Low` (bilinear).** The HOME render is smooth by design. Coil decodes it near the slot size, so the draw-time scale stays above 0.5 and mipmaps (Medium/High) would add nothing. Gen5 stays `FilterQuality.None` at whole scales. *If wrong:* one argument.
14. **Preview PNGs.** JVM tests rasterise the art back from its vectors and write sheets under `app/build/art-preview/` with plain `java.awt` and `ImageIO`, with no new dependency. The controller reviews them before device checks.

## Binding rules

- Visual change only.
- No new dependency.
- All art drawn in our own code (never generators or external art).
- No rounded corners, no blurred elevation.
- Whole-pixel geometry.
- Pixel art scales by whole numbers with `FilterQuality.None`. The exception is the HOME render, which is a smooth image by design and is filtered bilinear (ruling 13).
- Accessibility: AA contrast, 48dp targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion versions.
- Professional compact: no truncation, mid-word breaks or new height at 411dp/1.0 and 320dp/1.3, light and dark, nav rail, landscape.
- Tests are updated, never deleted.
- Icon names stay the contract (callers unchanged).

## Art direction (all batches)

- Each icon stays recognisable as the same concept, with the same silhouette idea as today, only finer. Use the finer grid for true diagonals, curves and 1px inner detail. Do not just double the old art.
- Utility glyphs: main strokes 3 art px, nothing under 2 except pointed tips, a 1 px clear margin.
- Coloured glyphs: mask strokes of at least 4 px, a 1 px ink outline, 3 tones lit from the top left, and inner details in `CRT` cream or the ramp.
- Bitto: a 1 px ink outline (today's is effectively 2 px at 2×), a 1 px light edge on the top and left, 2 px shade on the bottom and right, capsule eyes, the same palette.

## Testing

- **Unit tests (JVM):** For every icon: grid size; one colour for utility glyphs or ink plus all three ramp tones for coloured glyphs; the clear margin; at most 8 hairline pixels, the pointed tips (utility); no fill pixel outside the ink outline (coloured); not a plain 2× upscale; symmetry where intended; chevron up, right and down relations. Bitto: 48×48 for all 13 frames; all frames distinct; palette only; blinks differ only inside the screen; not a plain upscale. Generator: the golden files match, the safe circle and splash circle hold, and the background is unchanged. Scenery: join counts and checkerboard, sky steps, 32×16 tiles, AA unchanged, the 1dp cell scale. Hero bands: 8-row joins on even edges, AA unchanged. Sprites: only the two big slots use Smooth, and `slotSource` fallbacks are unchanged. The 593 existing tests stay green, some updated and none deleted.
- **Preview sheets:** `app/build/art-preview/` holds icons (×4 light and dark, plus the 420dpi device sizes), Bitto (×4, device sizes), the launcher composition with its safe circle, and scenery and hero bands (day and night). The controller reviews each batch before the next.
- **Device (emulator cma_16, 420dpi):** Every tab in light and dark at 411dp/1.0 and 320dp/1.3, plus the nav rail and landscape. Then:
  - Icons in the top bar, buttons, KO badges, threat cells, list rows and Settings.
  - Bitto on empty states (blink, bob, and still under reduced motion) and in the top bar.
  - The launcher icon (round, square and themed monochrome) and the cold-start splash.
  - The scenery on every tab and the detail hero bands for single and dual types.
  - The calc cards and detail hero showing HOME renders online, offline with saved pictures, and for a Pokémon whose HOME picture is missing (it shows gen5).
  - No truncation, mid-word breaks or new height. No FATAL or ANR. Send before and after screenshots.
