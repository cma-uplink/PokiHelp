# Bitto Pixel 1.000: build report

Original pixel font for Bitto, a drop-in replacement for Departure Mono
(the former `departure_mono.otf`, now removed from the app).

## Files

| File | What it is |
|---|---|
| `app_pixel.ttf` (in `app/src/main/res/font/`) | The font (TrueType, 220 glyphs, 219 code points) |
| `glyphs.txt` | Source: every glyph as a `#`/`.` bitmap |
| `build_font.py` | Bitmaps to TrueType: traces pixel regions into outlines, sets metrics and names |
| `verify.py` | Metrics vs Departure, outline round-trip, coverage vs app scan |
| `LICENSE.txt` | Original work of 14bit Apps, all rights reserved |

Rebuild: `python font-src/build_font.py && python font-src/verify.py <departure_mono.otf> app/src/main/java (verify needs a Departure Mono copy for the metric comparison)`
(needs `fonttools`, a dev tool only).

## Grid

One pixel = 50 units at 550 UPM, so a pixel is exactly 1/11 em: at 11 px text it is
one screen pixel, at 11 sp on a 3x phone it is three. Cell 7 x 14 px:

- advance 7 px (letters use the middle 5 columns, 2 px of space between them)
- cap height 8 px, x-height 6 px, ascenders 8 px
- descenders 2 px (descent line at 3 px)
- accents on capitals reach 10 px (inside the 11 px ascent)
- 1 px strokes and 1 px dots throughout

## Metrics: new vs Departure

| Metric | Bitto Pixel | Departure Mono |
|---|---|---|
| unitsPerEm | 550 | 550 |
| advance width (every glyph) | 350 | 350 |
| hhea ascender / descender / lineGap | 550 / -150 / 0 | 550 / -150 / 0 |
| OS/2 typo asc / desc / gap | 550 / -150 / 0 | 550 / -150 / 0 |
| OS/2 winAscent / winDescent | 550 / 150 | 550 / 150 |
| cap height / x-height | 400 / 300 | 400 / 300 |
| xAvgCharWidth | 350 | 350 |
| fsSelection | REGULAR + USE_TYPO_METRICS | same |
| isFixedPitch, underline pos / thickness | 1, -55 / 30 | 1, -55 / 30 |

`verify.py` result: all equal, all 220 advances are 350. Text measured with
Departure (for example `fitsPixelLabel` in `Type.kt`) measures the same with this font.

## Outlines

Each connected ink region becomes one contour (holes are separate inner
contours), so there are no overlapping contours and no seams between pixels.
Outer contours run clockwise, holes counter-clockwise. Pixels that touch only
at a corner get separate contours. `verify.py` rasterises every glyph back to
pixels and compares with `glyphs.txt`: 220 glyphs, 0 mismatches, winding never
above 1.

## Coverage

Wanted = printable ASCII (95) + the required list + every non-ASCII character
in the app's Kotlin code (comments excluded) and bundled JSON assets.

- **145 wanted, 140 covered, 0 missing, 5 skipped.**
- App characters covered: NBSP · ¼ ½ É × é – — ’ “ ” • … € ← → − ≤ ≥ ▲ ▼ ○ ●
- Required list covered: é É è ê à ç ñ ö ü · • → ← ↑ ↓ − – — × ÷ … ✓ ° ± ′ ″ ‘ ’ “ ” ▾ ▸ ♂ ♀ ★ % €
- Also drawn: ⌄ (named in SpeedScreen docs), all Latin-1 letters (À–ÿ),
  ı, and most Latin-1 symbols (¡ ¿ ¢ £ ¥ ¤ ¦ § ¨ © ª « ¬ ® ¯ ° ± ² ³ ´ µ ¶ ¸ ¹ º » ÷).
- Departure lacked ✓ ▾ ▸ ♂ ♀ ○ ●; the app's ○ ● fell back to a system font
  before. This font has them.

Skipped on purpose:

| Char | Reason |
|---|---|
| U+200B zero width space, U+2060 word joiner (HyphenBreaks.kt) | Default-ignorable, must stay zero-width, and every glyph here is 350 wide. Departure lacks them too, so behaviour is unchanged. |
| U+1F34B 🍋, U+1F3C6 🏆, U+1F451 👑 (meta/tournaments.json) | Colour emoji come from the system emoji font. |
| U+215B ⅛ | Only in a code comment (MatchFinderLogic.kt). |
| U+00BE ¾ | Not used; no clean 7 px fit next to ¼ ½. |

## Design notes

- Friendly, rounded caps: corners of O, C, G, S, Q and the bowls are cut by one pixel.
- **0 vs O:** 0 has a centre dot; O is plain.
- **1 vs l vs I:** 1 has a flag and a full-width foot; l has a tail to the right;
  I has short top and bottom bars.
- **5 vs S:** 5 has a flat top, a square top-left corner and a straight left stroke;
  S is round at both ends.
- `%` is drawn corner to corner with 2x2 rings so KO percentages read clearly.
- `·` is one pixel at the exact centre of the cell, on the hyphen line.
- Hyphen 3 px, en dash and minus 5 px, em dash the full 7 px cell (joins when repeated).
- Arrows → ← use the full cell, so "Earthquake → Incineroar" reads well.
- Eyebrow caps keep 2 px gaps; with 0.12em letter-spacing they stay clear (see preview).
- No kerning, ligatures or hinting: monospaced, and pixel-aligned at multiples of 11 px.

## Needs a human eye

1. **¼ ½**: very tight at 7x8; readable at 24 px, a smudge at 11 px. The app
   also has its own drawn ½ ¼ in `PixelGlyphs.kt`; check which one users see.
2. **Ø vs 0**: Ø is slashed, 0 is dotted; at 11 px they look alike. Rare in this app.
3. **≤ ≥**: the angle is squashed to fit above the bar; fine at 14 px, busy at 11 px.
4. **♂**: drawn in the full cell; check it next to Pokémon names (Nidoran♂).
5. **ð, æ, Æ, ß, ¶, ©, ®**: legible but cramped; not used by the app today.
6. **Off-grid sizes**: at sizes that are not multiples of 11 px per em (e.g. 12, 13,
   14 px at 1x density) pixels land on fractional boundaries, as with Departure.
   On real phones (2.6x–3.5x) this is barely visible.
7. Check the descender clearance of g j p q y in two-line labels; descenders use
   2 of the 3 px below the baseline.
