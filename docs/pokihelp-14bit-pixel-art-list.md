# PokiHelp 14-bit pixel art list

Every asset is original 14bitapps art. Nothing may copy or trace official Pokémon art, icons or UI. Hand over each asset as:
- a 1× PNG (source pixels, transparent);
- a vector built from whole-pixel rects (VectorDrawable), so Compose can scale it by whole numbers with nearest-neighbour filtering;
- for raster-only assets, PNGs at 1×, 2×, 3× and 4× (never fractional scales).

The mock-up versions of all of this are on the "Pixel art" sheet in the design canvas and in `design/14bit/pixel-art_light.png`.

## 1. App icon (adaptive)
| Layer | Canvas | Content | Safe area |
|---|---|---|---|
| Foreground | 108×108dp (432×432px at xxxhdpi) | Bitto (idle), 24×24 px art scaled 8× = 192px, centred | Keep all art inside the central 72dp (288px) square; Bitto's antenna and feet must stay inside the 66dp circle |
| Background | 108×108dp | Gold #FFC83D with a 2dp ink (#1C1428 at 10%) pixel grid every 12dp | Full bleed |
| Monochrome (Android 13+) | 108×108dp | Bitto silhouette, single color | Same as foreground |
| Play Store | 512×512px | Bitto 16× on the gold grid background | 48px margin |

## 2. Mascot: Bitto (24×24 px source)
A pocket game-cartridge creature: lavender body (#7B6CF6, shade #5A4BD1, highlight #A99FFF), gold label edge (#FFC83D), navy label "screen" face (#2A2F5C), cream eyes (#FFF9EC), pink cheeks (#FF86B0), cyan antenna spark (#6EDAFF), ink outline (#1C1428). Shown at 1× (avatar), 3× (empty states), 4–5× (onboarding, sheets).

| Pose | Use |
|---|---|
| idle | Default avatar in the top bar, loading screens, app icon |
| happy | Success, correct quiz answer, team saved |
| thinking | No search results, "Moves not announced yet", "Coming with the next update" |
| sleeping | Offline, empty lists ("No teams yet") |
| error | Error states, failed sync or update |
| celebrating | Onboarding finished, streak milestones, new season or regulation |

Also deliver: idle 2-frame bob (2px up), and a blink frame for idle.

## 3. Seasonal banners (Home)
- Source **190×56 px**, shown at **2× = 380×112dp** inside a c6 pixel frame. Deliver 1× plus vectors, or PNGs at 2×–8× for each density.
- Safe area: keep the art readable behind two code-drawn labels. Leave the bottom-left 112×20 px (season tag) and the top-right 48×14 px (regulation label) free of important detail. Keep a 4 px margin on all edges.
- Layers (for future parallax; static in v1): sky (stepped bands, no smooth gradients) · far scenery · near scenery · ground · particles.

| Banner | Scene | Palette notes |
|---|---|---|
| Winter (done in mock) | Snowy peaks under a crescent moon, pines, snowfall | Navy sky bands #0E1033 → #33489E, snow #E9F1FF |
| Spring | Cherry trees and petals, pastel morning sky | Pinks + soft greens |
| Summer | Beach, sea and a lighthouse at noon | Cyan sea, sand, bright sky |
| Autumn | Orange forest at dusk, falling leaves | Amber, rust, plum sky |
| Event: tournament weekend | Stage with banners and confetti | Gold + brand lavender |
| Event: new regulation | Big "M-?" pixel sign being unveiled (letters drawn in code) | Cyan + gold |

## 4. Sprite slot pieces
| Asset | Source size | Scales | Use |
|---|---|---|---|
| Sprite placeholder silhouette | 24×24 px, single color | 1× list, 2× calc cards, 4× hero | Shown while a sprite loads or isn't cached; tinted onTint at 45% |
| Pedestal small | 32×8 px | 1× | List rows, mini tiles |
| Pedestal medium | 40×8 px | 1× | Calc cards |
| Pedestal large | 36×8 px | 3× | Detail hero |

Pedestal colors come from code: top = type accent, side = type rim, rim highlight = surfaceContainerLowest. Deliver them as 3-color masks.

Pokémon sprites themselves are licensed or sourced separately: about 96×96 px, transparent, scaled by whole numbers only.

## 5. Icon set (16×16 grid, 1px strokes, 1px margin)
Use at 1× (16dp) inline, and 2× (32dp) in the nav bar, the top bar and hero actions. Never 1.5×. Color comes from code (`currentColor` / tint).

| Icon | Grid | Sizes | Where it's used |
|---|---|---|---|
| home | 16×16 | 1× (16dp), 2× (32dp) | Nav bar: Home |
| dex | 16×16 | 1× (16dp), 2× (32dp) | Nav bar: Dex |
| calc | 16×16 | 1× (16dp), 2× (32dp) | Nav bar: Calc · detail "open in calc" |
| teams | 16×16 | 1× (16dp), 2× (32dp) | Nav bar: Teams |
| meta | 16×16 | 1× (16dp), 2× (32dp) | Nav bar: Meta · Home meta snapshot header |
| search | 16×16 | 1× (16dp), 2× (32dp) | Top bar search · search bars · picker search |
| settings | 16×16 | 1× (16dp), 2× (32dp) | Calc Field panel header · settings rows |
| back | 16×16 | 1× (16dp), 2× (32dp) | Back button on pushed screens |
| star-filled | 16×16 | 1× (16dp), 2× (32dp) | Favorite (on) · Save benchmark |
| star | 16×16 | 1× (16dp), 2× (32dp) | Favorite (off) |
| compare | 16×16 | 1× (16dp), 2× (32dp) | Detail: compare |
| swap | 16×16 | 1× (16dp), 2× (32dp) | Calc: swap attacker/defender |
| physical | 16×16 | 1× (16dp), 2× (32dp) | Move category: Physical (move rows, chips, sheets) |
| special | 16×16 | 1× (16dp), 2× (32dp) | Move category: Special |
| status | 16×16 | 1× (16dp), 2× (32dp) | Move category: Status |
| check | 16×16 | 1× (16dp), 2× (32dp) | Selected chips, Legal badge, correct answer, Copied, success snackbar |
| cross | 16×16 | 1× (16dp), 2× (32dp) | Wrong answer, Fail, KO'd threat cell, close |
| info | 16×16 | 1× (16dp), 2× (32dp) | Tap-to-explain (SP), notices in sheets |
| gift | 16×16 | 1× (16dp), 2× (32dp) | Home: Mystery Gift card · Gift codes screen |
| bolt | 16×16 | 1× (16dp), 2× (32dp) | Speed tiers · "Faster" threat cell |
| chevron-down | 16×16 | 1× (16dp), 2× (32dp) | Pickers, expanders (move field, Field panel) |
| chevron-right | 16×16 | 1× (16dp), 2× (32dp) | Row navigation, patch before → after |
| plus | 16×16 | 1× (16dp), 2× (32dp) | Add, Atk boost up, Combo |
| minus | 16×16 | 1× (16dp), 2× (32dp) | Atk boost down |
| sparkle | 16×16 | 1× (16dp), 2× (32dp) | Shiny toggle, Meta set auto-fill, season tag |
| warn | 16×16 | 1× (16dp), 2× (32dp) | OHKO verdict, warnings, error state |
| user | 16×16 | 1× (16dp), 2× (32dp) | Profile fallback when the mascot avatar is off |
| news | 16×16 | 1× (16dp), 2× (32dp) | Home: Latest updates · Updates feed |
| trophy | 16×16 | 1× (16dp), 2× (32dp) | Home: Latest winner · tournaments |
| flame | 16×16 | 1× (16dp), 2× (32dp) | Daily quiz streak badge |
| cloud-off | 16×16 | 1× (16dp), 2× (32dp) | Offline state, uncached data |
| copy | 16×16 | 1× (16dp), 2× (32dp) | Copy gift code, copy team |
| calendar | 16×16 | 1× (16dp), 2× (32dp) | Regulation dates, tournament dates |
| card | 16×16 | 1× (16dp), 2× (32dp) | Team card, saved builds (My Pokémon) |
| shield | 16×16 | 1× (16dp), 2× (32dp) | "Safe" verdict, "Survives" threat cell |
| clock | 16×16 | 1× (16dp), 2× (32dp) | % chance verdict, "Roll" threat cell |
| bars | 16×16 | 1× (16dp), 2× (32dp) | Usage rankings, trend tabs |

Not needed: type icons (types are always text chips), and weather or terrain icons (text chips in the Field panel). They can be added later on the same 16×16 grid.

## 6. Fonts (SIL Open Font License, bundled)
Silkscreen (Regular, Bold), Departure Mono, Inter, JetBrains Mono. Credit each in Settings › Credits & licenses.
