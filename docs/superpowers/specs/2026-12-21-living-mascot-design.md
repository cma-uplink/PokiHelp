# A living mascot

**Date:** 2026-12-21
**Status:** approved by the owner. They chose "everywhere, small" and approved the design below as proposed.
**Runs after:** the own-assets plan's Task 6, which delivers the Wardeko art in the existing 10 poses.

## Intent

Wardeko, the hooded lantern scout, becomes the app's character rather than decoration. Today the mascot only appears on empty, error and offline screens and one Home card, and all it does is bob 2px and blink.

The owner wants it to feel alive: more emotions, real animation, taps, and reactions in the moments that matter (a KO in the calc, a team grade, a battle win). It should be present across the app as a small scout beside the user, while the numbers stay the main thing on every screen.

## Approaches considered

- **A. Everywhere, small (chosen).** A small Wardeko sits in a fixed corner of Calc, Teams, Battle and Home and reacts to what happens. This gives the most personality, at the cost of more art and more hook points.
- **B. Quiet places only.** Richer animation and taps on Home, loading, empty and error screens. This keeps the tools exactly as clean as now, but Wardeko misses the exciting moments.

The owner picked A.

## The design

### Moods

The existing 10 poses stay: Idle, Happy, Thinking, Sleeping, Error, Celebrating, Searching, NoResults, Offline and NoTeams. Eight moods are added:

| Mood | Lantern colour |
|---|---|
| Wave (hello) | gold |
| Surprised | cream-white flash |
| Proud | gold |
| Worried | pink-tinged |
| Cheering | bright cream-white |
| Confused (shrug) | gold |
| Yawn (sleepy) | dim |
| Determined (lantern raised high) | bright gold |

The lantern colour keeps carrying mood across all moods: gold means ready, cream-white means a good result or scanning, pink means a problem, and dim means sleepy or offline.

### Animation

- Each mood has a short loop of 2–4 frames: the lantern swaying, the flame flickering, the hood tassel bouncing, a hop when cheering, a wave of the arm.
- A reaction plays its loop 2–3 times and then settles into Idle with the existing blink and bob, so nothing loops forever and battery stays low.
- Animation runs only while the screen is started (the existing lifecycle check).
- With reduce motion on, each mood shows one still frame and nothing moves.
- Frames ship as pre-drawn pixels through the existing frames pipeline: drawn from parts in the test sources, generated into the frames file. Nothing is drawn on the phone at run time.

### Where Wardeko appears (all small, never covering numbers)

A fixed **corner spot** at 48dp of art inside a 48dp touch target, on these screens:

- **Calc,** beside the result card. It reacts to the result's KO band:
  - one-hit KO: Cheering;
  - you'd be KO'd first: Worried;
  - a close roll, where the KO chance is between 40% and 60%: Determined, lantern raised, with the line "Coin flip. Hold the light up.";
  - survives comfortably: Proud.
- **Team editor,** beside the team grade:
  - S or A: Proud;
  - D: Worried;
  - a big shared weakness found: Determined, pointing the lantern at the warning.
- **Battle tracker,** in the header area:
  - Searching while the opponent's team is being read;
  - Cheering on a logged win;
  - a "next one" pose on a logged loss: Determined, settling to Idle.
- **Home,** in the header:
  - a greeting by time of day: Wave in the morning and day, Yawn at night;
  - Surprised and then Happy when new meta data has landed since the last visit.
- **Empty, error and offline screens** keep their large art and gain the same animation and taps.

The corner spot reserves its own space in the layout. It never overlaps text or numbers, at every font scale up to 2.0×. On narrow phones at large text, it may drop out of the header rather than squeeze content.

### Tapping Wardeko

- **One tap:** a hop, a lantern flash, and a short speech bubble with a real tip for that screen. For example, in Calc: "Long-press a move to see every roll." The bubble closes on its own after a few seconds, or on tap.
- **Many quick taps (an easter egg):** after 7 taps within 3 seconds, Wardeko gets dizzy, with spinning stars over the hood, then recovers.
- **Long press:** a happy pose (petting).
- Taps play the existing chip sounds (`Feedback.Tap`) when sounds are on.

### Voice

- Wardeko talks like a brave little scout: short, confident and kind. For example: "Scouted it. Garchomp outspeeds you.", "Your team's sturdy. Nice.", "That one stings. Next one."
- Each moment has 3–5 lines that rotate, so they don't repeat back to back. Lines are plain strings in one place, so they can be edited and later translated.
- No line ever replaces a number or a verdict. The screen still shows its own result text; Wardeko adds flavour.

### Settings and rules

- **A new Settings choice, "Mascot":** Lively (the default), Quiet or Off.
  - Lively: everything above.
  - Quiet: Wardeko is in the corner spots but only blinks and bobs. There are no reaction loops and no automatic bubbles, but taps still work.
  - Off: no corner spots. Empty states keep their still art, as today.
- **Pro mode** hides Wardeko everywhere, as today.
- **Accessibility:**
  - Wardeko is decorative and skipped by screen readers, except when a bubble shows; the bubble's text is announced politely.
  - Touch targets are 48dp.
  - Reduce motion is respected.
- **Never** covers data, blocks a tap on something else, or makes the user wait for an animation.

## Goals, non-goals, anti-goals

- **Goal:** Wardeko reacts in Calc, Teams, Battle and Home, has 18 moods with animation, and responds to taps with useful tips.
- **Goal:** the user can turn it down (Quiet) or off.
- **Non-goal:** a chat assistant, or AI-generated lines. Lines are written by hand.
- **Non-goal:** new sound effects beyond the existing chip sounds.
- **Anti-goal:** Wardeko slowing down a competitive player. Any reaction that delays, hides or competes with a number is a failure, even if it is cute.
- **Anti-goal:** a battery drain from endless loops.

## Constraints

- No new libraries.
- The art follows the Wardeko concept (`docs/brand/src/mascots.txt`, `@mascot wick`): a 32×32 grid at most 8 colours, and a light rim colour for dark backgrounds. The lantern stays a hand lantern, never a candle, wick or chandelier, an anglerfish lure or a glowing tail.
- New code uses neutral names (for example `MascotMood`, `MascotSpot`, `MascotLines`), so it survives a future rename. Existing `Bitto*` identifiers stay.
- Spacing comes only from 4/8/12/16/24. Body text stays ≥14sp. Contrast rules match the foundations spec.

## Left to the builder

- The exact frame counts per mood, within 2–4.
- The bubble's look, using existing components (a pixel-bordered card with a tail).
- The exact tip and line copy, within the voice above. Tips must describe features that exist.
- How each screen exposes the event Wardeko reacts to, using existing state (KO band, `Grade`, match result, meta data version).
