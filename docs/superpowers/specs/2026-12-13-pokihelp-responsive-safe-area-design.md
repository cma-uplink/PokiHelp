# PokiHelp: compact nav, safe areas, responsive layout

Status: approved by the user on 2026-12-13 (nav size "Compact 64dp", wide screens "Side rail").

## Goal

The bottom bar is compact, neat and professional. Every screen respects the phone's safe area, whether the phone uses gesture navigation, the 3-button bar, a status bar or a display cutout. The whole app adapts to every screen size, from small phones to tablets, foldables and landscape.

This is a standing rule for every screen, now and in later work.

## Rules (apply to every screen and component)

1. **Safe area from insets, never hard-coded.**
   - Use `WindowInsets` (`safeDrawing`, `navigationBars`, `statusBars`, `displayCutout`, `ime`). No height may assume a particular system bar.
   - Backgrounds may draw under system bars.
   - Tappable content and text stay inside the safe area.
2. **Bottom bar content height is fixed at 64dp.** The navigation-bar inset is added below that height. The bar's background fills the inset area, so it reads as one piece on gesture phones (small inset) and 3-button phones (about 48dp inset).
3. **Scrolling content never hides behind bars.** Lists get bottom content padding equal to the bar height plus the inset (or use the Scaffold's inner padding). The last item must be fully visible and tappable.
4. **Keyboard.** Screens with text fields use `imePadding()` or the Scaffold equivalent, so the focused field and its action stay visible.
5. **Width classes, with no new dependency.** Compute these from the window width with `BoxWithConstraints` or `LocalWindowInfo` at the shell:
   - **Compact** is under 600dp wide. Use the bottom bar.
   - **Medium** is 600 to 839dp wide. Use the left side rail. Content is centred with a max width of 840dp.
   - **Expanded** is 840dp wide or more. Use the side rail. Content has a max width of 840dp, and list screens may use 2 columns.
   - Provide the width class through a CompositionLocal (`LocalWidthClass`) so screens can adapt.
6. **No clipping at narrow widths or large text.** Layouts must work at 320dp width and at a font scale of 1.3.
   - Text wraps or steps down to the next allowed style.
   - Text is ellipsized only as a last resort, and then the full text goes into semantics.
   - Known cases to fix: "TOURNA…" (Home Meta toggle), "ATTACKE/R" (Calc attacker header), and "Garchomp-Mega-Z" (Stat tiers).
7. **Landscape.** A landscape phone uses the side rail, because it is usually 600dp wide or more. Content respects left and right cutout insets.
8. **The existing hard rules still hold:**
   - no rounded corners and no blur;
   - whole-number pixel scaling;
   - fonts only Silkscreen 16/24/32/48sp and Departure Mono 22/44sp;
   - AA contrast;
   - 48dp touch targets;
   - icon + word for every status;
   - a reduced-motion version of every animation;
   - no Hilt, no Room, no dynamic colour;
   - ask before adding any dependency.

## Compact bottom bar (Compact width)

- Content height is 64dp: the 2dp `#04051A` border, the gold trim, the icon row and the label row. The inset is added below.
- Icons are drawn at the largest whole-pixel scale of the 24px voxel art that fits about 32dp. Each icon stands on a small pedestal.
- The selected tab gets its accent pedestal, the gold label and a 4dp hop. Reduced motion means no hop animation, only the final state.
- Labels are Silkscreen 16sp and keep their AA colours: light `#C9A878` and dark `#B9B0E8`, with `#FFE38A` for the active tab.
- The touch target per tab is the full column, at least 48dp.
- There is no ripple (`indication = null`).
- The colours stay the same: wood or indigo halves, gold trim, accents.

## Side rail (Medium and Expanded width)

- A vertical strip on the left, in the same wood or indigo with gold trim on its inner edge.
- The same five tabs in the same order: Home, Dex, Calc, Teams, Meta. Each tab shows its voxel icon on a pedestal with its word below.
- It respects the status bar, the navigation bar and left cutout insets.
- Semantics are the same as the bottom bar: `selectableGroup` and `Role.Tab`.
- One shared `NavKey` component is used by both the bar and the rail.

## Verification

- Unit tests:
  - the width-class thresholds;
  - nav colours and contrast, which already exist;
  - the inset arithmetic helpers, if any are extracted.
- Emulator checks on cma_16. Each change below to emulator settings is reverted afterwards.
  - Gesture navigation (default) and 3-button navigation (`cmd overlay enable com.android.internal.systemui.navbar.threebutton`, reverted with `disable`).
  - Portrait and landscape.
  - A small size (`wm size 720x1280`, `wm density 320`) and a wide size (`wm size 1600x2560`), reverted with `wm size reset` and `wm density reset`.
- In every configuration:
  - no content sits under a system bar;
  - the last list item is visible;
  - nothing is clipped.
