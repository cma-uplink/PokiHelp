# PokiHelp: HD art (stage H2 of the HD pixel look)

## Why

H1 made the type, lines, corners and palette modern. The art is still on the old coarse grids: 16×16 icons, a 24×24 Bitto, 2dp scenery and dither cells, and 96px gen5 sprites blown up on the calc cards. Next to 1dp lines it now looks like the old part of the app. H2 draws the art again on grids twice as fine, so the pictures match the "HD pixel" look. It keeps every pixel rule, and it never makes a picture smaller or harder to read.

Parent spec: `docs/superpowers/specs/2026-12-14-pokihelp-hd-pixel-design.md` ("Plan of stages", "H2 scope, confirmed by the user").

## Scope (user-confirmed, all four)

1. **HD icons.** Draw a 32×32 HD twin of each of the 41 `PixelIcons`. The 10 coloured glyphs get 3-tone shading lit from the top left and a 1-art-px ink outline. The 31 utility glyphs stay single-colour and keep tinting. The 16×16 art stays and is still used where the twin would draw smaller (ruling 1).
2. **HD Bitto.** Draw a 48×48 twin of all 10 poses and the 3 blink frames. The 24×24 frames stay for boxes where the twin would draw smaller. The launcher icon (foreground and monochrome) and the splash are regenerated from the HD idle frame by the existing generator.
3. **Finer scenery and dither.** The tab backdrops (sky dither and ground tile) and the detail hero bands move to 1dp cells. Palettes, the weakest-contrast rule (light ≥ 5.21:1, H1 ruling 17) and the dark palette stay.
4. **HD Pokémon renders on big slots.** The detail hero and the calc screen's two Pokémon cards show the smooth HOME render. Lists keep the crisp gen5 pixel sprite at a whole-number scale. The offline-pictures behaviour stays.

## Decisions and rulings

Each ruling can be undone. The cost of undoing it is given.

1. **HD never costs size (controller ruling).** The boxes stay as they are: the 16dp glyph, the 24dp button glyph, and Bitto's 48dp and 24dp boxes. Whole-number scaling of a finer grid cannot fill every box on every density, so each picture keeps both grids. The draw picks the HD twin only when, under that component's own scale rule, it comes out **at least as big as the small art** and stays **within today's overhang**. For glyphs (`PixelIcon`, nearest whole scale) that limit is half a small-grid step. For images (`PixelImage`, the largest scale that fits) the art may not overhang at all. Otherwise the draw uses the small art, so nothing shrinks. The choice is one pure function, `PixelArt.useHd`. What gets drawn:

   | Art, component | Box | 2.0× | 2.625× (check phone) | 3.0× | 3.5× |
   |---|---|---|---|---|---|
   | Icon, `PixelIcon` | 16dp | HD 32px | 16-grid 48px | 16-grid 48px | HD 64px |
   | Icon, `PixelIcon` | 24dp | 16-grid 48px | HD 64px | HD 64px | 16-grid 80px |
   | Icon, `PixelImage` (KO badge, threat cell) | 16dp | HD 32px | HD 32px | 16-grid 48px | 16-grid 48px |
   | Bitto, empty states | 48dp | HD 96px | 24-grid 120px | HD 144px | 24-grid 168px |
   | Bitto, top bar | 24dp | HD 48px | HD 48px | 24-grid 72px | 24-grid 72px |

   Every cell is today's size or larger. On the check phone, the 24dp glyphs (top bar, icon buttons, search field), KO badges, threat cells and the top-bar Bitto show HD art. Inline 16dp glyphs and the empty-state Bitto keep today's art there. The launcher icon and splash are fixed-dp vectors, so they are always HD. *If wrong:* one function. For example, allowing HD down to 85% of today's size would show it in more boxes.
2. **Callers do not change.** `PixelIcons.x` and `Bitto.x` stay the 16- and 24-grid vectors with the same names. The HD twins live in `PixelIconsHd` and `BittoHd` under the same contract names. `HdTwins.of(small)` finds a twin by identity, and `PixelIcon` and `PixelImage` swap it in by ruling 1. Art without a twin, such as the voxel icons, the silhouette and the pedestals, draws as today. *If wrong:* nothing at the call sites.
3. **`PixelImage` loses its `artPx` argument.** Both grid sizes now come from the vectors (the passed one and its twin), and those sizes drive the ruling 1 choice. A caller-supplied `artPx` would be wrong whenever the twin is drawn. This touches every `PixelImage` call, as a mechanical one-argument removal. *If wrong:* put the argument back and pass it to the small art only.
4. **The voxel icons are out of H2.** These are the 5 nav icons and 12 tool icons. The parent spec lists "the voxel tool icons" separately from "the icon set" (H1 §5), and its list of old-feeling art does not name them. They are isometric prism renders, and the nav layout maths is tuned to 24 px. *If wrong:* one follow-up task. `VoxelArt.icon` already takes a grid size.
5. **Utility stroke weight.** Main strokes are 3 art px. No line is thinner than 2 art px, apart from at most 8 pixels of pointed tips. Each icon keeps a 1 art px clear margin (content within x, y 1..30). Glyphs meant to be symmetric are mirror-exact within their own bounds. *If wrong:* the stroke width is one number per glyph.
6. **Coloured shading.** Light comes from the top left. A mask pixel is light when the pixel above or to its left is clear. Otherwise it is dark when the pixel below or to its right is clear. Everything else is mid. The ramps are the existing `VoxelIcons` ramps and `INK`. Coloured masks have strokes of at least 4 px. The 16-grid coloured glyphs keep their current shading. *If wrong:* one `when` in the HD `colourise`.
7. **Bitto keeps its palette, poses and blink rules.** An HD blink frame changes only pixels inside the screen. `BittoPose.art` and `BittoPose.blinkArt` still return the 24-grid frames, and the swap happens in `PixelImage`. The bob, blink and reduced-motion code in `EmptyState` is unchanged. *If wrong:* nothing to undo.
8. **Launcher and splash come from the HD idle frame.** The foreground and monochrome use a 108-unit viewport at 1dp per unit, so Bitto stays 48dp, centred at origin 30 and inside the 66dp safe circle. The splash uses a 144-unit viewport at 2dp per unit, so Bitto stays 96dp inside the 192dp circle. The gold background layer keeps its own 54-unit grid and is byte-for-byte unchanged. *If wrong:* constants in `IconXml`, then regenerate.
9. **Scenery cell is 1dp at the nearest whole pixel**, using `nearestScale(1, 1f, density)`. That is 3px on the check phone and 2px at 2.0×. *If wrong:* one call in each of two files.
10. **Joins.** A dithered join stays 8dp, now 8 rows of 1dp. Each row shows the next colour on 1, 1, 2, 2, 2, 2, 3, 3 of every 4 cells (25%, 25%, 50% four times, 75%, 75%). The cells are picked by Bayer rank within the row, so the 50% rows form a true checkerboard. The sky is 4 steps of one join each (32 rows, the same 32dp). The ground tile is 32×16 at 1dp (the same 32×16dp). *If wrong:* one count list.
11. **What "dither" covers.** Only the scenery and hero-band joins. The screen-change pixel dissolve (8dp cells, a motion effect), the nav bar's 2dp wood trim, and the sprite slot's silhouette and pedestal art stay. *If wrong:* each is a small follow-up.
12. **Big slots.** These are exactly the detail hero (already `SpriteStyle.Smooth`) and the calc screen's attacker and defender cards (`SpeciesRow`, now Smooth). Everything else stays Pixel: lists, pickers, team cards, Home cards, Speed, the Team editor and Detail moves. `slotSource`'s fallbacks are unchanged: a failed HOME picture tries the saved gen5 picture, and the silhouette shows last. *If wrong:* one `style =` argument per call site.
13. **HOME filtering stays `FilterQuality.Low` (bilinear).** The HOME render is smooth by design. Coil decodes it near the slot size, so the draw-time scale stays above 0.5 and mipmaps would add nothing. Gen5 stays `FilterQuality.None` at whole scales. *If wrong:* one argument.
14. **Preview PNGs.** JVM tests rasterise the art back from its vectors and write sheets under `app/build/art-preview/` with plain `java.awt` and `ImageIO`, so there is no new dependency. The sheets show the small and HD art side by side at the same physical size, plus what the check phone picks. The controller reviews them before device checks.

## Binding rules

- Visual change only.
- No new dependency.
- All art drawn in our own code (never generators or external art).
- No rounded corners, no blurred elevation.
- Whole-pixel geometry.
- Pixel art scales by whole numbers with `FilterQuality.None`. The exception is the HOME render, which is a smooth image by design and is filtered bilinear (ruling 13).
- Accessibility: AA contrast, 48dp targets, body ≥ 14sp, icon + word for every status, contentDescription on icon-only buttons, reduced-motion versions. HD never makes a picture smaller (ruling 1).
- Professional compact: no truncation, mid-word breaks or new height at 411dp/1.0 and 320dp/1.3, light and dark, nav rail and landscape.
- Tests are updated, never deleted.
- Icon names stay the contract, and callers are unchanged.

## Art direction (all batches)

- Each HD twin is recognisable as the same concept as its small art, with the same silhouette idea, only finer. Use the finer grid for true diagonals, curves and 1px inner detail. Do not just double the small art.
- Utility glyphs: main strokes 3 art px, nothing under 2 except pointed tips, and a 1 px clear margin.
- Coloured glyphs: mask strokes of at least 4 px, a 1 px ink outline, 3 tones lit from the top left, and inner details in `CRT` cream or the ramp.
- Bitto: a 1 px ink outline, a 1 px light edge on the top and left, a 2 px shade on the bottom and right, capsule eyes, and the same palette.

## Testing

- **Unit tests (JVM):**
  - *The grid choice (ruling 1):* `PixelArt.useHd` at densities 2.0, 2.625, 3.0 and 3.5, for 16dp and 24dp glyph boxes and for the image boxes (16dp glyph, 48dp and 24dp Bitto). The choice never draws smaller than the small art. Twins match by contract name, and art without a twin stays small.
  - *Every HD icon:* the grid size; one colour for utility glyphs, or ink plus all three ramp tones for coloured ones; the clear margin; at most 8 hairline pixels (utility); no fill outside the ink outline (coloured); not a plain 2× upscale; symmetry where intended; the chevron relations.
  - *All icons:* every icon has both a 16 and a 32 grid.
  - *HD Bitto:* every one of the 13 frames has a 48×48 twin; palette only; blinks differ only inside the screen; the body is kept; not a plain upscale.
  - *Generator:* the golden files, the safe and splash circles, and the background unchanged.
  - *Scenery and hero bands:* join counts and the checkerboard, sky steps, 32×16 tiles, the 1dp cell, and AA unchanged.
  - *Sprites:* only the two big slots use Smooth, and the `slotSource` fallbacks are unchanged.
  - The 593 existing tests stay green, and none are deleted. The 16- and 24-grid tests stay as they are.
- **Preview sheets** in `app/build/art-preview/`: icons and Bitto (small next to HD, plus what the 420dpi phone draws), the launcher with its safe circle, and scenery and hero bands (day and night).
- **Device (emulator cma_16, 420dpi):** every tab in light and dark, at 411dp/1.0 and 320dp/1.3, plus the nav rail and landscape. Then check:
  - HD icons in the top bar, icon buttons, cards, KO badges and threat cells; inline glyphs at today's size;
  - Bitto on empty states (today's art at today's size, with the blink, the bob, and still under reduced motion) and in the top bar (HD);
  - the launcher icon (round, square and themed monochrome) and the cold-start splash;
  - the scenery on every tab, and the detail hero bands for single and dual types;
  - the calc cards and detail hero showing HOME renders online, offline with saved pictures, and for a Pokémon whose HOME picture is missing (it shows gen5).

  Repeat the icon and Bitto checks at `adb shell wm density 480` and `560`, where the choice flips (see the ruling 1 table), then run `adb shell wm density reset`. Check for no truncation, mid-word breaks or new height, and no FATAL or ANR. Send before and after screenshots.
