# PokiHelp — Voxel Depth Design (Part 3 restyle, revision 1)

Status: draft for the user's review
Date: 2026-12-13
Builds on: the 14-bit handoff (Part 3 Steps 1–3, branch `part3-14bit-restyle`)

## 1. Why

The user's feedback on the Step 1–3 build: "the whole app looks flat … a 2.5D or 3D pixel art look would look much better … the bottom nav is flat, no colors, dead."

The user's choices in the brainstorm:

- Visual style **D, "voxel world"**, for the whole app.
- The bottom bar in the colours of style **E, "jewel RPG menu"**: wood with gold trim in light mode.
- For dark mode, **royal indigo with gold trim**, because the wood did not suit the dark theme.
- Images: **pixel sprites for thumbnails and lists**, and the **smooth HOME render on the Pokémon detail screen**.

Reference mockups (brainstorm session, not committed):
- `depth-de-v4.html`: the voxel world with the wooden bar.
- `dark-nav-v5.html`: the dark-mode bar options; option 1 was chosen.
- `sprites-v6.html`: the sprite comparison.

## 2. What changes (the look)

### 2.1 Slabs: depth for every raised surface

Cards, buttons, chips, segmented controls, search bars and sheets become thick blocks with a **stepped side**, like a voxel slab seen slightly from above. The 14-bit hard shadow (one offset copy) becomes a **staircase of 3 steps**:

| Layer | Offset (x, y) | Light | Dark |
|---|---|---|---|
| Top highlight (inset line, 3dp) | inside top edge | `#FFFFFF` | `#363C78` |
| Step 1 | (0, 2dp) and (2dp, 4dp) | `#D8C49C` | `#15183A` |
| Step 2 | (4dp, 6dp) | `#B8A585` | `#0B0D26` |
| Step 3 / outline | (4dp, 8dp) | `#2A1F35` | `#04051A` |
| Card fill | — | `#FFF9EC` | `#262A58` |
| Border | 2dp | `#2A1F35` | `#04051A` |

Filled accent buttons (primary gold) use their own ramp. Light: highlight `#FFE38A`, steps `#C99418` / `#C99418` / `#8A5E00`, outline `#2A1F35`. Dark uses the same gold ramp with outline `#04051A`.

Type-coloured surfaces (type chips, sprite tiles) derive their step colours from the existing `PokiTypeColors` (`accent` gives step 1, `rim` gives step 2, ink gives the outline).

Rules carried over from the handoff: no blur, no rounded corners, whole-dp offsets, and the corner notches from `PixelShapes`.

### 2.2 Press = push into the side

On press, a slab slides down and right onto its steps. The full press moves 4dp, with the steps collapsing to a single 2dp outline line. This uses the existing `pressProgress` / `rememberPixelPressed` with stepped easing. Reduced motion: the pressed state shows instantly.

### 2.3 Bottom bar

- **Bar.** Light: wood, top half `#3A2414` and bottom half `#2A190C`. Dark: royal indigo, top half `#2E2560` and bottom half `#231C4C`. Both have a 2dp ink top border (`#04051A`) and an inset trim line: gold `#FFC83D` (2dp) above a dark gold line (2dp). The dark-gold line is `#7A3E00` in light and `#6B4A00` in dark.
- **Tab icons** become **voxel icons**: small isometric 3D pixel objects (house, dex device, calculator, team of three balls, meta chart). Each stands on a hexagonal **pedestal**.
  - Inactive: icon at 75% opacity, pedestal `#140C06` (light) or `#1A1440` (dark).
  - Labels: `#C9A878` in light (6.5:1 on wood); `#B9B0E8` in dark (6.7:1 on indigo). The mockup's `#8C90BF` fails AA on indigo (4.4:1), so it is not used.
- **Active tab.**
  - Active label `#FFE38A`: 11.5:1 on wood, 10.7:1 on indigo.
  - The icon grows (40 to 48dp) and lifts 6dp.
  - Its pedestal fills with the tab's own colour: Home red `#FF5A5F`, Dex blue `#4C8DFF`, Calc gold `#FFC83D`, Teams green `#4CC764`, Meta purple `#B07CFF`.
  - The label turns gold `#FFE38A`.
- **Switching tabs.** The new icon hops up in 3 stepped frames, and the old one settles. Reduced motion: instant swap.
- Each key keeps a 48dp minimum touch target, carries icon plus word, and announces as selected.

### 2.4 Top app bar

Same slab treatment as cards, used for the back button and the 2v2/1v1 and regulation controls. The bar itself stays flat page colour, so depth reads as "objects on a surface".

### 2.5 Images

- **Thumbnails, lists, grids, pickers, the team strip** use **Showdown gen5 pixel sprites**, drawn with `FilterQuality.None` at whole-number scale. They stand on a hexagonal pedestal in the tile.
  - If a form has no gen5 sprite (new Champions forms such as Mega-Z), the thumbnail falls back to the HOME render, and then to the silhouette.
- **Pokémon detail hero** uses the **smooth HOME render**, as today.
- Sprites are still loaded at runtime and never bundled.

This part is already in progress on branch `feature-sprites` because it doesn't depend on the slab work.

### 2.6 Page background

The page background stays as it is in the handoff (cream in light, ink navy in dark). Depth comes from the slabs, not from the page.

## 3. How it is built

### 3.1 Central, not per screen

All depth lives in the design system, so every screen inherits it without screen code changes:

1. **`pixelSurface` gains depth.** Add a `depth: SlabDepth` parameter: `None` (flat), `Low` (1 step, for chips and small controls) or `High` (3 steps, the default for cards and buttons). The convenience overload picks the ramp from the theme. `hardShadow` stays for anything that explicitly wants the old look.
2. **New colour tokens** in `PokiExtendedColors` hold the slab ramps: `slabHi`, `slabStep1`, `slabStep2`, `slabOutline`, `slabFill`; `accentStep1`, `accentStep2`; `navTop`, `navBottom`, `navTrim`, `navTrimDark`, `navLabel`, `navLabelActive`, `navPedestal`. Values come from §2.1 and §2.3.
3. **Components** (`PixelButton`, `PixelFilterChip`, `SegmentedControl`, `PixelSearchBar`, `SectionCard`, `TeamCard`, `PixelBottomSheet`, `TypeChip`, `SpriteSlot`) set their depth level. No screen code changes.
4. **`PixelNavigationBar`** is redrawn with the bar, voxel icons, pedestals and active lift. It takes a per-item accent colour.
5. **Voxel icons** are new `ImageVector`s in `art/VoxelIcons.kt`: home, dex, calc, teams, meta. They are drawn as 24×24 pixel art with three shades per object (top, left, right faces) and scaled by whole numbers. The flat `PixelIcons` stay for use inside screens.
6. **Pedestal**: the hexagonal pedestal already exists as `SpriteSlotArt.pedestal`. It is reused for the nav and the sprite tiles.

### 3.2 Order

1. Tokens and `pixelSurface` depth, shown in the debug gallery in light and dark (page 0 Tokens, page 3 Controls).
2. Components switched to depth levels; gallery pages 3–7 re-shot.
3. Voxel icons and the new navigation bar, merged into the Step 3 shell branch.
4. Then the original Steps 4–7 (Home, Pokémon detail, Damage Calc, remaining screens) continue with depth already in place.

Each step: build, run and show the user screenshots; do not move on until the user says so (same rule as the handoff).

## 4. Accessibility (hard rule, unchanged)

- AA contrast for all text, including the nav labels on wood and on indigo. Each label colour is checked with a contrast calculation before use.
- 48dp touch targets. The slab steps are drawn outside the touch box and never shrink it.
- Body text ≥ 14sp, icon plus word for every status, `contentDescription` on icon-only buttons.
- Reduced motion: every animation in this spec has an instant version.

## 5. Testing

- Unit tests:
  - the slab ramp chosen per theme and depth level;
  - the nav item colour mapping;
  - the integer-scale helper for sprites;
  - the sprite URL builder.
- Gallery screenshots in light and dark for each step, checked on the emulator. On a dark gold button, the top highlight pixel must match the spec colour.
- All existing unit tests keep passing.

## 6. Out of scope

- Real PixelLab art: the voxel icons are hand-drawn vectors, and the AI-generated art stays a separate decision because it uses the user's credits.
- Changing the page background or typography.
- Monetisation (the user will look at it later).
