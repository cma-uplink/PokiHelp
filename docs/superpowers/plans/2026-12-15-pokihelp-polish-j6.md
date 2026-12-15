# Release J polish: J6 pixel art (plan)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-polish-j-design.md` section 9 and bug B2.

1. List the Champions sprite ids with no gen5 file on the sprite source (HEAD request per `champions.json` sprite id): 16 forms.
2. `OwnSprites.forId`: an original stand-in per missing form on the 96x96 gen5 canvas. It is a type crystal cluster (main
   crystal in the first type, side shards in the second, on a slate stone), not a likeness of the form. Ink outline, five
   tones per material, light from the top left, kept inside the middle of the canvas so small slots crop only margin.
3. `StatusIcons`: an HD shading pass over the J0 shapes (second lit band, core shadow, catch-lights), white-hot flame core,
   drop-shaped toxic pair, moon craters.
4. Tests: `OwnSpritesTest` (ids and types match `champions.json`, canvas, outline, framing, previews); `StatusIconsTest`
   keeps its checks. Previews in `app/build/art-preview/`.
