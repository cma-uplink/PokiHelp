# PokiHelp stage 3: feel

Stage 3 of the 4-stage look-and-feel programme. Stage 1 (Home command center) and stage 2 (pixel basics) are merged.
Branch: part3-stage3-feel, from part3-14bit-restyle at 8bc5386.

The user asked to keep going without waiting for design approval. Every choice below is a ruling the user can undo.

## 1. Goal

Make the app feel alive and physical, the way a handheld game does, without making it heavier or slower:

1. Touches answer back with a short haptic tick, and with an optional 8-bit sound.
2. Screen changes use a pixel dissolve instead of a hard cut.
3. The Pokémon on the detail screen and Bitto on empty screens breathe and move.
4. Three motion and feel gaps left over from stage 2 are closed.

Out of scope: new screens, data or behaviour; backdrops, type tints, the app icon and the splash (stage 4).
No animated Showdown GIF sprites, because Coil GIF support would be a new dependency.

## 2. Rules that bind every task

- This is a visual change. Keep every screen's behaviour, navigation, data, view models and game logic.
- No new dependency. Use only the platform: `View.performHapticFeedback`, `AudioTrack`, `AudioManager`.
- No Hilt, no Room, no dynamic color. No rounded corners. No blurred elevation.
- Pixel art scales by whole numbers only, with `FilterQuality.None`.
- Accessibility is a hard rule: AA contrast, 48dp touch targets, body text at least 14sp, an icon plus a word for every status, a contentDescription on icon-only buttons.
- Every animation has a reduced-motion version. Reduced motion is the in-app setting or the system animator scale 0 (`rememberReducedMotion()`).
- Motion moves in whole pixel steps (`PokiMotion.stepEasing`). It never uses smooth sub-pixel slides.
- All art and all sounds are made in our own code. Never use PixelLab or any generator, and never bundle sound files from elsewhere.
- Compact and professional: no layout grows because of this stage.

## 3. Feedback core

### 3.1 Settings

Two new switches go in the Settings screen, in the same section as "Reduce motion", and use the same `SwitchRow`:

| Setting | Key | Default | Sub-line |
|---|---|---|---|
| Haptics | `haptics` | on | "Short taps when you press, switch or pick" |
| Sounds | `sounds` | off | "8-bit blips. Follows silent mode" |

`Preferences` gains `haptics: Flow<Boolean>`, `sounds: Flow<Boolean>`, `setHaptics`, `setSounds`, following the
`reducedMotion` pattern. `SettingsViewModel` exposes and sets both.

### 3.2 PokiFeedback

One small API every component calls:

```kotlin
enum class Feedback { Tap, ToggleOn, ToggleOff, Select, Step, Success, Reject }

val LocalPokiFeedback: ProvidableCompositionLocal<(Feedback) -> Unit>  // default: no-op
@Composable fun rememberFeedback(): (Feedback) -> Unit
```

`ProvidePokiFeedback(haptics, sounds, content)` sits at the app root beside `ProvideReducedMotion`. It returns a
function that, for each event:

- plays the haptic when `haptics` is on, through `LocalView.current.performHapticFeedback(constant)`;
- plays the sound when `sounds` is on and the ringer mode is `RINGER_MODE_NORMAL`.

Previews and tests get the no-op default.

Haptic constants, chosen per API level (minSdk 26):

| Event | API 34+ | API 30–33 | API 26–29 |
|---|---|---|---|
| Tap | `VIRTUAL_KEY` | `VIRTUAL_KEY` | `VIRTUAL_KEY` |
| ToggleOn | `TOGGLE_ON` | `CONFIRM` | `VIRTUAL_KEY` |
| ToggleOff | `TOGGLE_OFF` | `REJECT` | `VIRTUAL_KEY` |
| Select | `SEGMENT_TICK` | `CLOCK_TICK` | `CLOCK_TICK` |
| Step | `SEGMENT_FREQUENT_TICK` | `CLOCK_TICK` | `CLOCK_TICK` |
| Success | `CONFIRM` | `CONFIRM` | `LONG_PRESS` |
| Reject | `REJECT` | `REJECT` | `LONG_PRESS` |

The mapping is a pure function `hapticFor(event, sdkInt): Int` with a unit test. The system haptic setting still
applies, because we never pass `FLAG_IGNORE_GLOBAL_SETTING`.

### 3.3 8-bit sounds made in code

`ChipSynth` is a pure function that renders a short sequence of square-wave notes to 16-bit mono PCM at 22050 Hz:

- Each note has a frequency, a length in ms, and a duty cycle (12.5%, 25% or 50%).
- Each note gets a 2ms linear attack and a 6ms linear release, so no sound clicks.
- Peak amplitude is 30% of full scale.

| Event | Notes |
|---|---|
| Tap | one 30ms note, 880 Hz, duty 25% |
| ToggleOn | 660 Hz 30ms, then 990 Hz 40ms |
| ToggleOff | 990 Hz 30ms, then 660 Hz 40ms |
| Select | one 20ms note, 1320 Hz, duty 12.5% |
| Step | one 12ms note, 1760 Hz, duty 12.5% |
| Success | 784, 988, 1175 Hz, 40ms each, then 1568 Hz 80ms |
| Reject | 220 Hz 60ms, then 196 Hz 90ms, duty 50% |

`ChipSoundPlayer` builds one `AudioTrack` per event in `MODE_STATIC`, with usage `USAGE_ASSISTANCE_SONIFICATION`
and content type `CONTENT_TYPE_SONIFICATION`. It builds them lazily the first time sounds are on, and releases them
when sounds turn off or the app is destroyed. Playing a sound that is already playing restarts it
(`stop`, `reloadStaticData`, `play`). Step sounds are rate-limited to one every 40ms. Every audio call is wrapped so a
device audio failure never crashes the app; it only stops the sound.

Unit tests cover the synth: the sample count matches the note lengths, no sample passes the peak, the first and last
samples of each note are near 0, and the duty cycle shows in the sign of the samples.

### 3.4 Where feedback fires

Shared components fire feedback once per user action, never on recomposition and never for changes made by code:

| Component | Event |
|---|---|
| `PixelButton`, `PixelIconButton`, clickable `pixelSurface` tiles (Home quick tools, cards) | Tap on click |
| `PixelSwitch` (and `SwitchRow` through it) | ToggleOn or ToggleOff |
| `SegmentedControl`, `PixelTabRow`, `PixelFilterChip`, `PixelNavigationBar` | Select, only when the choice changes |
| `PixelSlider` / `SpSlider` | Step for each value change while dragging |
| Favorite star on Detail | ToggleOn or ToggleOff |
| `KoVerdictBadge` stamp when the verdict becomes a guaranteed KO | Success |
| Snackbar for an error message | none (the screen reader already speaks it) |

## 4. Pixel dissolve between screens

Top-level tab switches, and push and pop of Speed, Type chart, Regulation, Settings and the team editor, use a
pixel dissolve. The incoming screen appears through a grid of square cells, in the order of a 4x4 ordered-dither
(Bayer) matrix:

- Cell size: 8dp, snapped to whole pixels.
- Frames: 4. Each frame reveals 4 of the 16 Bayer levels. Frame length: 40ms, so the dissolve takes 160ms.
- The outgoing screen stays drawn underneath, unchanged, until the dissolve ends
  (`ExitTransition.KeepUntilTransitionsFinished`).
- The mask is drawn with `drawWithContent` and a clip path built from the cells. A pure function
  `ditherCellVisible(col, row, frame, frames): Boolean` decides each cell and has a unit test: every cell is visible
  on the last frame, none is visible before the first, and the visible set only grows.

Reduced motion: a 100ms cross-fade (`PokiMotion.reducedCrossfadeMs`).

The Pokémon detail screen keeps its current shared-element sprite flight, fade and predictive-back scale. A dissolve
there would fight the shared element.

## 5. Living sprites

- **Detail hero sprite:** a stepped idle bob of `PokiMotion.bobDp` (2dp), up for `bobFrameMs` and down for
  `bobFrameMs`. A flat pixel ground shadow (an ink-coloured rectangle at 20% alpha, two pixel rows high, with
  stepped corners) sits under the sprite and is 2dp narrower while the sprite is up. The bob starts after the
  shared-element flight ends, so the flight is not disturbed.
- **Bitto on empty states and the loading screen:** the same stepped bob, plus a blink: the existing `idleBlink`
  frame for 120ms at random gaps of 2.5–5 seconds. The blink applies only to poses with open eyes
  (Idle, Happy, Thinking, Searching, NoResults, NoTeams).
- **Home "Continue last calc" card and list rows:** stay still. Many moving sprites in dense lists distract and cost battery.

Reduced motion: no bob, no blink, no shadow change.
Bobbing never changes the layout size; it is a `graphicsLayer` translation in whole pixels.

## 6. Carry-over feel fixes from stage 2

1. `PixelSlider` gets focus and keyboard/D-pad support: left and right arrows change the value by 1, and Page Up and
   Page Down by 4. Each change fires Step.
2. The `PixelSwitch` knob mirrors in right-to-left layouts.
3. `SkeletonBlock` frames come from one shared clock (a CompositionLocal frame ticker), so all blocks on a screen step
   in phase.

## 7. Testing and acceptance

- Unit tests: `hapticFor`, `ChipSynth`, `ditherCellVisible`, the new `Preferences` keys, the slider key handling
  (pure function for the key-to-value step), the switch RTL knob position.
- The existing suite (467 tests) stays green.
- Device check on cma_16, light and dark, at 411dp with font 1.0 and at 320dp with font 1.3:
  Settings shows the two new switches without any wrapping problem; a tab switch shows the dissolve (frame captures);
  the detail sprite bobs; reduced motion turns all of it off; no FATAL or ANR in logcat.
