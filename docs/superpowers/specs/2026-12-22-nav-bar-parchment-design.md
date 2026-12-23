# Bottom bar: parchment in light mode, "lantern off" tabs

Date: 2026-12-22. Status: approved by the owner ("Do your picks both the parchment bar and lantern off").

## Why

The owner's words: the nav buttons "look good when active but all grayed out and looks weird when not active", and "in light mode the brown background does not go with the new icons".

Cause:

- The Wardeko nav icons use the mascot palette: navy hood, gold lantern, cream face. The light-mode bar is dark wood brown (`navTop` #3A2414, `navBottom` #2A190C). Navy and gold sit badly on it. Dark mode's indigo bar matches the icons.
- The unlit colouring turns every gold pixel dark navy (#24305C) and the outline pale lavender (#9A9FD0). On brown that reads as a grey blob, not a switched-off tab.
- The build follows the design folder exactly, so the design itself is what changes here.

## Goals

- Light mode: a parchment bar that belongs to the page and lets the icons show their normal on-page colours.
- Both modes: inactive tabs read as "lantern off". Shapes, navy hood and outline stay; only the glow goes out. They must never look greyed out or disabled.
- The active tab stays clearly lit: lantern gold, the bar under the icon, and a stronger label.

## Non-goals

- No change to the icon grids (pixels), the bar height, the layout, label sizing or label fonts. The type-scale work owns label fonts.
- No change to the dark-mode bar colour (indigo stays).

## Anti-goals

- Inactive tabs that look disabled or washed out.
- An active state that depends on colour alone. The bar under the icon and the label weight or colour must repeat it.
- Gold text or gold indicators on parchment that fail contrast.

## Approaches considered

- **A. Parchment bar in light mode (picked).** The icons use their existing on-page colouring, so no redraw is needed and the look is lighter.
- B. Indigo bar in both modes: one bar colour, the one the icons were drawn for, but a heavy dark band under a light page.
- C. Lighter warm wood: keeps the wood, but still needs icon recolouring and is the hardest to get right.

Inactive style:

- **1. "Lantern off" (picked).**
- 2. Full colour on every tab, with the active tab marked by bar, label and glow plate.
- 3. Outline-only inactive icons.

## Design

**Light mode bar**
- Parchment fill, a step darker than the page so the bar reads as a bar. Starting point: `navTop` ≈ surfaceContainer #EFE6D0, `navBottom` ≈ surfaceContainerHigh #E8DCC2. The builder may tune these.
- A top edge that separates the bar from the page: keep a thin gold line if it still shows, and a dark ink line (≈ #2A1F35 family) under or instead of it.

**Light mode icons**
- Lit tab: the Light (on-page) colouring, with dark outline, navy hood and gold lantern.
- Unlit tab: "lantern off" on light. Outline and navy stay as on the page. Gold `g` and pale gold `y` become unlit glass: a muted cream or tan that is clearly not gold, but not navy.

**Dark mode**
- Bar unchanged (indigo).
- Lit tab unchanged (Dark colouring).
- Unlit tab: "lantern off" on dark. Outline and navy keep the Dark colouring. Gold becomes muted unlit glass. This replaces the current all-navy unlit palette.

**Labels and indicator**
- Inactive label: a quiet colour with ≥ 4.5:1 contrast against its bar.
- Active label: ≥ 4.5:1 and visibly stronger than inactive. In light mode this means a dark ink or deep amber, not #FFE38A.
- The 30 × 4 dp bar under the active icon must have ≥ 3:1 against the bar fill (in light mode, a deep amber or primary, not pale gold).
- The inactive indicator stays invisible or very quiet. The design has it transparent; the build currently uses the dark `navPedestal`.

**Contrast floors** (tested in both modes)
- Unlit icon outline vs bar: ≥ 3:1.
- Lit icon outline vs bar: ≥ 3:1.
- Labels: ≥ 4.5:1, as above.

**Scope**
- `PixelNavigationBar` and `PixelNavigationRail` (same `NavKey`).
- No other screen uses the nav colours.

## Left to the builder

- Exact hex values within the rules above.
- How the API picks the colouring: for example, a bar-is-light flag from the theme, or separate light-bar and dark-bar unlit palettes.
- Test names.
