# Stage 3: Feel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the app feel alive and physical without making it heavier: a haptic tick (and an optional 8-bit blip made in code) on every user action, a 4-frame pixel dissolve between screens, a bobbing detail sprite and a bobbing, blinking Bitto, and the three stage-2 carry-over fixes (slider keys, switch RTL, skeleton phase).

**Architecture:** A tiny feedback core lands first in the design system: two `Preferences` keys and Settings switches, a `Feedback` enum, a `LocalPokiFeedback` function and `ProvidePokiFeedback` at the app root, with a pure `hapticFor` table (Task 1). A pure square-wave `ChipSynth` and an `AudioTrack` player plug into the same root as its sound hook (Task 2). The shared components then call `rememberFeedback()` once per user action (Task 3). The dissolve is a `Modifier.pixelDissolve` driven by each NavHost destination's own enter/exit transition plus a pure `ditherCellVisible` (Task 4). Living sprites add a shared stepped-bob clock, a ground shadow on the detail hero and blink frames for Bitto (Task 5). Task 6 closes the carry-over fixes.

**Tech Stack:** Kotlin, Jetpack Compose (BOM 2026.12.00: animation 1.13.1, ui 1.13.1), Navigation Compose 2.10.2, DataStore Preferences, platform `View.performHapticFeedback` / `AudioTrack` / `AudioManager`, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-14-pokihelp-stage3-feel-design.md` (binding; read it before any task).

## Global Constraints

Spec §2, verbatim:

- This is a visual change. Keep every screen's behaviour, navigation, data, view models and game logic.
- No new dependency. Use only the platform: `View.performHapticFeedback`, `AudioTrack`, `AudioManager`.
- No Hilt, no Room, no dynamic color. No rounded corners. No blurred elevation.
- Pixel art scales by whole numbers only, with `FilterQuality.None`.
- Accessibility is a hard rule: AA contrast, 48dp touch targets, body text at least 14sp, an icon plus a word for every status, a contentDescription on icon-only buttons.
- Every animation has a reduced-motion version. Reduced motion is the in-app setting or the system animator scale 0 (`rememberReducedMotion()`).
- Motion moves in whole pixel steps (`PokiMotion.stepEasing`). It never uses smooth sub-pixel slides.
- All art and all sounds are made in our own code. Never use PixelLab or any generator, and never bundle sound files from elsewhere.
- Compact and professional: no layout grows because of this stage.

Project rules for every task:

- Build/test (Git Bash): `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`. 467 tests pass today and must stay green.
- Single test class: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "<fully.qualified.Class>"`.
- Android framework calls (`View`, `AudioTrack`, `AudioManager`) cannot run in JVM tests: logic lives in pure functions, and those are what the tests cover.
- Feedback fires inside click/toggle/select/key/drag handlers only: never in composition, never in an effect keyed on a value that code can change (the one exception, the KO stamp, is spelled out in Task 3).
- When an edit leaves an import unused, delete it; add the imports each snippet needs (listed per step).
- Commit messages are plain English and end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Do not push.

All source paths below are under `app/src/main/java/app/pokihelp/`; test paths under `app/src/test/java/app/pokihelp/`.

## Rulings made while planning

The spec left these open or did not match the code; each is a ruling the user can undo.

1. `ProvidePokiFeedback(haptics, sound, content)` takes the sound hook as a `(Feedback) -> Unit` instead of a `sounds: Boolean`, so the audio code stays out of the feedback core. The app root passes `rememberChipSounds(soundsPref)` (Task 2), which is a no-op while Sounds is off.
2. Notes whose duty the spec does not give (ToggleOn, ToggleOff, Success) use 25%, Tap's duty.
3. Tracks are built lazily per event on its first play while Sounds is on (not all seven up front). Any audio exception silences that player until Sounds is switched off and on again or the app restarts.
4. `ExitTransition.KeepUntilTransitionsFinished` is not usable in animation 1.13.1: the `ExitTransition.Companion` getter is internal and the only public form is a deprecated member of `AnimatedContentTransitionScope`. The exiting screen keeps `ExitTransition.None`; its own 160ms mask animation (Task 4) holds it on screen until the dissolve ends.
5. NavHost draws a pop with the old screen on top. So the exiting screen is masked to the cells not yet revealed, the complement of the entering screen. Both screens then tile the frame in either z-order. When the old screen is underneath, which the spec describes, this looks the same as leaving it unchanged.
6. The dissolve and the reduced-motion cross-fade run only when neither end of the navigation is Pokémon detail (`dissolveBetween`). Detail's flight, fade and predictive-back scale stay as they are.
7. "Becomes a guaranteed KO" means the verdict kind turns into `OHKO` or `GUARANTEED` (chance 1.0) from another kind. The first verdict shown never fires. It is opt-in (`announceKo`) and used only by the Calc screen's result card, so Home's compact last-calc badge stays silent.
8. `PixelFilterChip` fires Select, not Tap: every click changes its choice. `PixelSurface` gains `feedback: Feedback? = Feedback.Tap` for this.
9. The slider fires Step on every value change from a user: drag, tap, keys and TalkBack adjust. Arrow keys mirror in RTL, so the thumb moves the way the arrow points. A 2dp primary focus ring around the thumb shows keyboard focus (accessibility).
10. Blink frames are needed per pose, because swapping in `idleBlink` would erase other poses' props for 120ms. Idle keeps `idleBlink`. Thinking and Searching gain one blink frame each. Happy and NoTeams already draw arched eyes and NoResults flat eyes, so a blink frame would be the same picture, and they bob only. Every pose bobs. The old `Bitto.idleBob` frame is replaced by the `graphicsLayer` bob and deleted.
11. The loading screens are skeleton blocks with no Bitto, and adding one would grow the layout. The living Bitto therefore covers every `EmptyState`, and the loading screens get the in-phase skeleton (Task 6).
12. The hero ground shadow uses a 2dp pixel. It is two 2dp rows, 60% of the sprite box wide, with the top row stepped in by one pixel at each end, in `colorScheme.outline` (the theme ink) at 20% alpha. It is 2dp narrower while the sprite is up. On the detail hero it replaces the squashed cast-shadow copy, which would otherwise lift with the sprite.
13. The shared skeleton clock ticks only while at least one block is on screen (reference count), so it never wakes the app otherwise.
14. Both `SwitchRow`s (Settings and Calc) own their toggle (`PixelSwitch(checked, null)`), so they fire ToggleOn/ToggleOff themselves.

## File Structure

| File | Change | Task |
|---|---|---|
| `core/data/Preferences.kt` | `haptics`, `sounds` keys | 1 |
| `feature/settings/SettingsViewModel.kt`, `SettingsScreen.kt` | two switches (1); SwitchRow fires (3) | 1, 3 |
| `core/designsystem/Feedback.kt` | Create: `Feedback`, `LocalPokiFeedback`, `rememberFeedback`, `hapticFor`, `ProvidePokiFeedback` (1); `selectFeedback`, `toggleFeedback` (3) | 1, 3 |
| `ui/PokiHelpAppUi.kt` | root providers (1, 2, 6); dissolve wiring (4) | 1, 2, 4, 6 |
| `core/designsystem/ChipSynth.kt`, `ChipSoundPlayer.kt` | Create | 2 |
| `core/designsystem/components/PixelSurface.kt`, `PixelFilterChip.kt`, `TeamCard.kt`, `PixelSwitch.kt`, `SegmentedControl.kt`, `PixelTabRow.kt`, `PixelNavigationBar.kt`, `PixelSlider.kt`, `KoVerdictBadge.kt`; `feature/calc/CalcCards.kt`, `feature/calc/CalcResultCard.kt`, `feature/dex/DetailScreen.kt` | fire feedback | 3 |
| `core/designsystem/PokiMotion.kt` | dissolve tokens (4), blink tokens (5) | 4, 5 |
| `core/designsystem/PixelDissolve.kt` | Create | 4 |
| `core/designsystem/LivingSprites.kt` | Create | 5 |
| `core/designsystem/art/Bitto.kt`, `components/EmptyState.kt`, `components/SpriteSlot.kt`, `components/SpriteDisc.kt`, `ui/SharedElements.kt`, `feature/dex/DetailScreen.kt` | living sprites | 5 |
| `components/PixelSlider.kt`, `components/PixelSwitch.kt`, `components/SkeletonBlock.kt` | carry-over fixes | 6 |

---

### Task 1: Feel settings and the feedback core (haptics)

**Files:**
- Modify: `core/data/Preferences.kt`, `feature/settings/SettingsViewModel.kt`, `feature/settings/SettingsScreen.kt`, `ui/PokiHelpAppUi.kt`
- Create: `core/designsystem/Feedback.kt`
- Test (create): `core/data/PreferencesFeelTest.kt`, `core/designsystem/FeedbackTest.kt`

**Interfaces:**
- Consumes: `Preferences` (`store.edit`, `booleanPreferencesKey`), `SettingsViewModel.prefs`, private `SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit)` in `SettingsScreen.kt`, `ProvideReducedMotion` at the app root.
- Produces:
  - `Preferences.haptics: Flow<Boolean>` (default true), `Preferences.sounds: Flow<Boolean>` (default false), `suspend fun setHaptics(v: Boolean)`, `suspend fun setSounds(v: Boolean)`
  - `SettingsViewModel.setHaptics(v: Boolean)`, `SettingsViewModel.setSounds(v: Boolean)`
  - `SettingsContent(..., reducedMotion: Boolean, onReducedMotion: (Boolean) -> Unit, haptics: Boolean, onHaptics: (Boolean) -> Unit, sounds: Boolean, onSounds: (Boolean) -> Unit, modifier: Modifier = Modifier)`
  - `enum class Feedback { Tap, ToggleOn, ToggleOff, Select, Step, Success, Reject }`
  - `val LocalPokiFeedback: ProvidableCompositionLocal<(Feedback) -> Unit>` (default no-op)
  - `@Composable fun rememberFeedback(): (Feedback) -> Unit`
  - `fun hapticFor(event: Feedback, sdkInt: Int): Int`
  - `@Composable fun ProvidePokiFeedback(haptics: Boolean, sound: (Feedback) -> Unit, content: @Composable () -> Unit)`

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/data/PreferencesFeelTest.kt`:

```kotlin
package app.pokihelp.core.data

import app.pokihelp.tempPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesFeelTest {
    @Test fun hapticsDefaultsOnAndPersists() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(true, p.haptics.first())
        p.setHaptics(false)
        assertEquals(false, p.haptics.first())
    }

    @Test fun soundsDefaultsOffAndPersists() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(false, p.sounds.first())
        p.setSounds(true)
        assertEquals(true, p.sounds.first())
    }
}
```

Create `app/src/test/java/app/pokihelp/core/designsystem/FeedbackTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import android.view.HapticFeedbackConstants.CLOCK_TICK
import android.view.HapticFeedbackConstants.CONFIRM
import android.view.HapticFeedbackConstants.LONG_PRESS
import android.view.HapticFeedbackConstants.REJECT
import android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
import android.view.HapticFeedbackConstants.SEGMENT_TICK
import android.view.HapticFeedbackConstants.TOGGLE_OFF
import android.view.HapticFeedbackConstants.TOGGLE_ON
import android.view.HapticFeedbackConstants.VIRTUAL_KEY
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedbackTest {
    /** The constant for [e] at API 26, 29, 30, 33, 34 and 36: each edge of the spec §3.2 table. */
    private fun row(e: Feedback) = listOf(26, 29, 30, 33, 34, 36).map { hapticFor(e, it) }

    @Test fun tapIsAlwaysVirtualKey() = assertEquals(List(6) { VIRTUAL_KEY }, row(Feedback.Tap))

    @Test fun togglesStepUpByApiLevel() {
        assertEquals(listOf(VIRTUAL_KEY, VIRTUAL_KEY, CONFIRM, CONFIRM, TOGGLE_ON, TOGGLE_ON), row(Feedback.ToggleOn))
        assertEquals(listOf(VIRTUAL_KEY, VIRTUAL_KEY, REJECT, REJECT, TOGGLE_OFF, TOGGLE_OFF), row(Feedback.ToggleOff))
    }

    @Test fun ticksUseSegmentTicksFrom34() {
        assertEquals(listOf(CLOCK_TICK, CLOCK_TICK, CLOCK_TICK, CLOCK_TICK, SEGMENT_TICK, SEGMENT_TICK), row(Feedback.Select))
        assertEquals(
            listOf(CLOCK_TICK, CLOCK_TICK, CLOCK_TICK, CLOCK_TICK, SEGMENT_FREQUENT_TICK, SEGMENT_FREQUENT_TICK),
            row(Feedback.Step),
        )
    }

    @Test fun outcomesFallBackToLongPressBefore30() {
        assertEquals(listOf(LONG_PRESS, LONG_PRESS, CONFIRM, CONFIRM, CONFIRM, CONFIRM), row(Feedback.Success))
        assertEquals(listOf(LONG_PRESS, LONG_PRESS, REJECT, REJECT, REJECT, REJECT), row(Feedback.Reject))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.PreferencesFeelTest" --tests "app.pokihelp.core.designsystem.FeedbackTest"`
Expected: compilation FAIL, "Unresolved reference: haptics" / "sounds" / "Feedback" / "hapticFor".

- [ ] **Step 3: Add the preference keys**

In `core/data/Preferences.kt`, after `private val reducedMotionKey = booleanPreferencesKey("reduced_motion")` add:

```kotlin
    private val hapticsKey = booleanPreferencesKey("haptics")
    private val soundsKey = booleanPreferencesKey("sounds")
```

After `val reducedMotion: Flow<Boolean> = store.data.map { it[reducedMotionKey] ?: false }` add:

```kotlin

    /** Short haptic taps on presses, switches and picks (spec §3.1); on by default. */
    val haptics: Flow<Boolean> = store.data.map { it[hapticsKey] ?: true }

    /** 8-bit blips made in code (spec §3.1); off by default, and they follow silent mode. */
    val sounds: Flow<Boolean> = store.data.map { it[soundsKey] ?: false }
```

After `suspend fun setReducedMotion(v: Boolean) { store.edit { it[reducedMotionKey] = v } }` add:

```kotlin
    suspend fun setHaptics(v: Boolean) { store.edit { it[hapticsKey] = v } }
    suspend fun setSounds(v: Boolean) { store.edit { it[soundsKey] = v } }
```

- [ ] **Step 4: Create the feedback core**

Create `core/designsystem/Feedback.kt`:

```kotlin
package app.pokihelp.core.designsystem

import android.annotation.SuppressLint
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/** The answers a touch gets (spec §3.2): one haptic and, when on, one 8-bit blip per user action. */
enum class Feedback { Tap, ToggleOn, ToggleOff, Select, Step, Success, Reject }

/** Set once at the app root by [ProvidePokiFeedback]; previews and tests get this no-op default. */
val LocalPokiFeedback: ProvidableCompositionLocal<(Feedback) -> Unit> = compositionLocalOf { {} }

/** Call the returned function once per user action, inside the click/toggle handler: never on recomposition, never for a change made by code. */
@Composable
fun rememberFeedback(): (Feedback) -> Unit = LocalPokiFeedback.current

/**
 * `HapticFeedbackConstants` for [event] on API [sdkInt] (spec §3.2 table). Constants newer than the device are never returned
 * for it. We never pass FLAG_IGNORE_GLOBAL_SETTING, so the system haptic setting still applies.
 */
@SuppressLint("InlinedApi")
fun hapticFor(event: Feedback, sdkInt: Int): Int = when (event) {
    Feedback.Tap -> HapticFeedbackConstants.VIRTUAL_KEY
    Feedback.ToggleOn -> when {
        sdkInt >= 34 -> HapticFeedbackConstants.TOGGLE_ON
        sdkInt >= 30 -> HapticFeedbackConstants.CONFIRM
        else -> HapticFeedbackConstants.VIRTUAL_KEY
    }
    Feedback.ToggleOff -> when {
        sdkInt >= 34 -> HapticFeedbackConstants.TOGGLE_OFF
        sdkInt >= 30 -> HapticFeedbackConstants.REJECT
        else -> HapticFeedbackConstants.VIRTUAL_KEY
    }
    Feedback.Select -> if (sdkInt >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
    Feedback.Step -> if (sdkInt >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
    Feedback.Success -> if (sdkInt >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
    Feedback.Reject -> if (sdkInt >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
}

/**
 * App root, beside [ProvideReducedMotion]: gives everything below a feedback function that plays the haptic when [haptics]
 * is on and hands every event to [sound] (the 8-bit player; a no-op while sounds are off).
 */
@Composable
fun ProvidePokiFeedback(haptics: Boolean, sound: (Feedback) -> Unit, content: @Composable () -> Unit) {
    val view = LocalView.current
    val feedback = remember(view, haptics, sound) {
        { e: Feedback ->
            if (haptics) view.performHapticFeedback(hapticFor(e, Build.VERSION.SDK_INT))
            sound(e)
        }
    }
    CompositionLocalProvider(LocalPokiFeedback provides feedback, content = content)
}
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.PreferencesFeelTest" --tests "app.pokihelp.core.designsystem.FeedbackTest"`
Expected: PASS.

- [ ] **Step 6: Settings view model setters**

In `feature/settings/SettingsViewModel.kt`, after `fun setReducedMotion(v: Boolean) { viewModelScope.launch { prefs.setReducedMotion(v) } }` add:

```kotlin
    fun setHaptics(v: Boolean) { viewModelScope.launch { prefs.setHaptics(v) } }
    fun setSounds(v: Boolean) { viewModelScope.launch { prefs.setSounds(v) } }
```

- [ ] **Step 7: Two switches in Settings, in the Reduce motion section**

In `feature/settings/SettingsScreen.kt`:

After `    val reducedMotion by vm.prefs.reducedMotion.collectAsStateWithLifecycle(false)` add:

```kotlin
    val haptics by vm.prefs.haptics.collectAsStateWithLifecycle(true)
    val sounds by vm.prefs.sounds.collectAsStateWithLifecycle(false)
```

Replace `        modifier = modifier, reducedMotion = reducedMotion, onReducedMotion = vm::setReducedMotion,` with:

```kotlin
        modifier = modifier, reducedMotion = reducedMotion, onReducedMotion = vm::setReducedMotion,
        haptics = haptics, onHaptics = vm::setHaptics, sounds = sounds, onSounds = vm::setSounds,
```

In `SettingsContent`'s parameters replace `    reducedMotion: Boolean, onReducedMotion: (Boolean) -> Unit,` with:

```kotlin
    reducedMotion: Boolean, onReducedMotion: (Boolean) -> Unit,
    haptics: Boolean, onHaptics: (Boolean) -> Unit, sounds: Boolean, onSounds: (Boolean) -> Unit,
```

Replace:

```kotlin
        item {
            SwitchRow("Reduce motion", "Off: animations on. On: no bobbing, count-up or slides", reducedMotion, onReducedMotion)
        }
```

with:

```kotlin
        item {
            SwitchRow("Reduce motion", "Off: animations on. On: no bobbing, count-up or slides", reducedMotion, onReducedMotion)
        }
        item { SwitchRow("Haptics", "Short taps when you press, switch or pick", haptics, onHaptics) }
        item { SwitchRow("Sounds", "8-bit blips. Follows silent mode", sounds, onSounds) }
```

In `SettingsPreview` replace `            reducedMotion = false, onReducedMotion = {},` with:

```kotlin
            reducedMotion = false, onReducedMotion = {},
            haptics = true, onHaptics = {}, sounds = false, onSounds = {},
```

- [ ] **Step 8: Provide feedback at the app root (haptics only; the sound hook is a no-op until Task 2)**

In `ui/PokiHelpAppUi.kt`:

Add the import `import app.pokihelp.core.designsystem.ProvidePokiFeedback`.

After `    val reducedMotionPref by prefs.reducedMotion.collectAsStateWithLifecycle(false)` add:

```kotlin
    val hapticsPref by prefs.haptics.collectAsStateWithLifecycle(true)
```

Replace `          ProvideReducedMotion(reducedMotionPref) {` with:

```kotlin
          ProvideReducedMotion(reducedMotionPref) { ProvidePokiFeedback(hapticsPref, sound = {}) {
```

Replace the end of `PokiHelpAppUi`:

```kotlin
            }
          }
        }
    }
}

@Composable
private fun LoadingSkeleton(
```

with:

```kotlin
            }
          } }
        }
    }
}

@Composable
private fun LoadingSkeleton(
```

- [ ] **Step 9: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass (467 + 6).

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/data/Preferences.kt app/src/main/java/app/pokihelp/core/designsystem/Feedback.kt app/src/main/java/app/pokihelp/feature/settings app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/core/data/PreferencesFeelTest.kt app/src/test/java/app/pokihelp/core/designsystem/FeedbackTest.kt
git commit -m "Add Haptics and Sounds settings and the feedback core that plays haptics app-wide" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: 8-bit sounds made in code

**Files:**
- Create: `core/designsystem/ChipSynth.kt`, `core/designsystem/ChipSoundPlayer.kt`
- Modify: `ui/PokiHelpAppUi.kt`
- Test (create): `core/designsystem/ChipSynthTest.kt`

**Interfaces:**
- Consumes: `Feedback` (Task 1), `ProvidePokiFeedback(haptics, sound, content)` (Task 1), `Preferences.sounds` (Task 1).
- Produces:
  - `data class ChipNote(val hz: Int, val ms: Int, val duty: Float = 0.25f)`
  - `object ChipSynth { const val SAMPLE_RATE: Int; const val ATTACK_MS: Int; const val RELEASE_MS: Int; const val STEP_GAP_MS: Int; val PEAK_SAMPLE: Int; fun samplesFor(ms: Int): Int; fun notes(event: Feedback): List<ChipNote>; fun render(notes: List<ChipNote>): ShortArray; fun stepAllowed(lastNanos: Long?, nowNanos: Long): Boolean }`
  - `class ChipSoundPlayer(context: Context) { fun play(event: Feedback); fun release() }`
  - `@Composable fun rememberChipSounds(enabled: Boolean): (Feedback) -> Unit`

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/core/designsystem/ChipSynthTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChipSynthTest {
    private val events = Feedback.entries

    @Test fun sampleCountMatchesTheNoteLengths() {
        for (e in events) assertEquals(e.name, ChipSynth.notes(e).sumOf { ChipSynth.samplesFor(it.ms) }, ChipSynth.render(ChipSynth.notes(e)).size)
        assertEquals(4410, ChipSynth.render(ChipSynth.notes(Feedback.Success)).size) // 3 x 40ms + 80ms at 22050 Hz
        assertEquals(661, ChipSynth.render(ChipSynth.notes(Feedback.Tap)).size)
    }

    @Test fun noSamplePassesThePeakAndThePeakIsReached() {
        assertEquals(9830, ChipSynth.PEAK_SAMPLE) // 30% of full scale
        for (e in events) {
            val pcm = ChipSynth.render(ChipSynth.notes(e))
            assertTrue(e.name, pcm.all { abs(it.toInt()) <= ChipSynth.PEAK_SAMPLE })
            assertEquals(e.name, ChipSynth.PEAK_SAMPLE, pcm.maxOf { abs(it.toInt()) })
        }
    }

    @Test fun everyNoteStartsAndEndsNearSilence() {
        val near = ChipSynth.PEAK_SAMPLE / 20
        for (e in events) {
            val pcm = ChipSynth.render(ChipSynth.notes(e))
            var at = 0
            for (n in ChipSynth.notes(e)) {
                val len = ChipSynth.samplesFor(n.ms)
                assertTrue("${e.name} first", abs(pcm[at].toInt()) <= near)
                assertTrue("${e.name} last", abs(pcm[at + len - 1].toInt()) <= near)
                at += len
            }
        }
    }

    /** Share of positive samples in the note's full-volume middle, which is its duty cycle. */
    private fun highShare(note: ChipNote): Double {
        val pcm = ChipSynth.render(listOf(note))
        val mid = pcm.copyOfRange(ChipSynth.samplesFor(ChipSynth.ATTACK_MS), pcm.size - ChipSynth.samplesFor(ChipSynth.RELEASE_MS))
        return mid.count { it > 0 }.toDouble() / mid.size
    }

    @Test fun dutyCycleShowsInTheSignOfTheSamples() {
        assertEquals(0.25, highShare(ChipSynth.notes(Feedback.Tap).single()), 0.05)
        assertEquals(0.125, highShare(ChipSynth.notes(Feedback.Select).single()), 0.05)
        assertEquals(0.5, highShare(ChipSynth.notes(Feedback.Reject).first()), 0.05)
    }

    @Test fun stepSoundsAreRateLimitedTo40ms() {
        assertTrue(ChipSynth.stepAllowed(null, 0L))
        assertFalse(ChipSynth.stepAllowed(1_000_000_000L, 1_039_000_000L))
        assertTrue(ChipSynth.stepAllowed(1_000_000_000L, 1_040_000_000L))
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.ChipSynthTest"`
Expected: compilation FAIL, "Unresolved reference: ChipSynth" / "ChipNote".

- [ ] **Step 3: Write the synth**

Create `core/designsystem/ChipSynth.kt`:

```kotlin
package app.pokihelp.core.designsystem

import kotlin.math.roundToInt

/** One square-wave note: [hz], [ms] long, high for [duty] of each period (0.125, 0.25 or 0.5). */
data class ChipNote(val hz: Int, val ms: Int, val duty: Float = 0.25f)

/** Renders the spec §3.3 blips to 16-bit mono PCM. Pure: no Android, so it is unit tested. */
object ChipSynth {
    const val SAMPLE_RATE = 22050
    const val ATTACK_MS = 2
    const val RELEASE_MS = 6
    const val STEP_GAP_MS = 40

    /** 30% of full scale. */
    val PEAK_SAMPLE: Int = (Short.MAX_VALUE * 0.3f).roundToInt()

    fun samplesFor(ms: Int): Int = SAMPLE_RATE * ms / 1000

    fun notes(event: Feedback): List<ChipNote> = when (event) {
        Feedback.Tap -> listOf(ChipNote(880, 30, 0.25f))
        Feedback.ToggleOn -> listOf(ChipNote(660, 30), ChipNote(990, 40))
        Feedback.ToggleOff -> listOf(ChipNote(990, 30), ChipNote(660, 40))
        Feedback.Select -> listOf(ChipNote(1320, 20, 0.125f))
        Feedback.Step -> listOf(ChipNote(1760, 12, 0.125f))
        Feedback.Success -> listOf(ChipNote(784, 40), ChipNote(988, 40), ChipNote(1175, 40), ChipNote(1568, 80))
        Feedback.Reject -> listOf(ChipNote(220, 60, 0.5f), ChipNote(196, 90, 0.5f))
    }

    /** The notes back to back; each gets a 2ms linear attack and a 6ms linear release, so no note clicks. */
    fun render(notes: List<ChipNote>): ShortArray {
        val out = ShortArray(notes.sumOf { samplesFor(it.ms) })
        val attack = samplesFor(ATTACK_MS).toFloat()
        val release = samplesFor(RELEASE_MS).toFloat()
        var at = 0
        for (note in notes) {
            val n = samplesFor(note.ms)
            val period = SAMPLE_RATE.toFloat() / note.hz
            for (i in 0 until n) {
                val env = minOf(1f, i / attack, (n - 1 - i) / release)
                val high = (i % period) / period < note.duty
                out[at + i] = ((if (high) env else -env) * PEAK_SAMPLE).roundToInt().toShort()
            }
            at += n
        }
        return out
    }

    /** One Step blip per 40ms at most, so a fast drag never turns into a buzz. */
    fun stepAllowed(lastNanos: Long?, nowNanos: Long): Boolean =
        lastNanos == null || nowNanos - lastNanos >= STEP_GAP_MS * 1_000_000L
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.ChipSynthTest"`
Expected: PASS.

- [ ] **Step 5: Write the player**

Create `core/designsystem/ChipSoundPlayer.kt`:

```kotlin
package app.pokihelp.core.designsystem

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Plays [ChipSynth] blips (spec §3.3): one MODE_STATIC AudioTrack per event, built on its first play and kept until
 * [release]. Silent unless the ringer mode is normal. Every audio call is guarded: a device audio failure silences this
 * player for good (until it is released and rebuilt) and never crashes the app.
 */
class ChipSoundPlayer(context: Context) {
    private val audio: AudioManager? = context.getSystemService(AudioManager::class.java)
    private val tracks = HashMap<Feedback, AudioTrack>()
    private var lastStepNanos: Long? = null
    private var broken = false

    fun play(event: Feedback) {
        if (broken) return
        if (event == Feedback.Step) {
            val now = System.nanoTime()
            if (!ChipSynth.stepAllowed(lastStepNanos, now)) return
            lastStepNanos = now
        }
        try {
            if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            val track = tracks.getOrPut(event) { build(event) }
            // Restart: a static track that already played (or is playing) must stop and rewind before it plays again.
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            track.reloadStaticData()
            track.play()
        } catch (e: Exception) {
            broken = true
            release()
        }
    }

    fun release() {
        tracks.values.forEach { runCatching { it.release() } }
        tracks.clear()
    }

    private fun build(event: Feedback): AudioTrack {
        val pcm = ChipSynth.render(ChipSynth.notes(event))
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(ChipSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        if (track.write(pcm, 0, pcm.size) != pcm.size) {
            track.release()
            error("AudioTrack write failed")
        }
        return track
    }
}

/**
 * The sound hook for [ProvidePokiFeedback]: a player while [enabled], released when sounds turn off or the composition
 * (the activity) goes away; a no-op function while off.
 */
@Composable
fun rememberChipSounds(enabled: Boolean): (Feedback) -> Unit {
    val context = LocalContext.current.applicationContext
    val player = remember(enabled, context) { if (enabled) ChipSoundPlayer(context) else null }
    DisposableEffect(player) { onDispose { player?.release() } }
    return remember(player) { { e: Feedback -> player?.play(e) } }
}
```

- [ ] **Step 6: Wire the player into the app root**

In `ui/PokiHelpAppUi.kt`:

Add the import `import app.pokihelp.core.designsystem.rememberChipSounds`.

After `    val hapticsPref by prefs.haptics.collectAsStateWithLifecycle(true)` add:

```kotlin
    val soundsPref by prefs.sounds.collectAsStateWithLifecycle(false)
```

Replace `          ProvideReducedMotion(reducedMotionPref) { ProvidePokiFeedback(hapticsPref, sound = {}) {` with:

```kotlin
          ProvideReducedMotion(reducedMotionPref) { ProvidePokiFeedback(hapticsPref, sound = rememberChipSounds(soundsPref)) {
```

- [ ] **Step 7: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/ChipSynth.kt app/src/main/java/app/pokihelp/core/designsystem/ChipSoundPlayer.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/core/designsystem/ChipSynthTest.kt
git commit -m "Add 8-bit square-wave blips made in code, played through AudioTrack when Sounds is on" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Fire feedback from the shared components

**Files:**
- Modify: `core/designsystem/Feedback.kt`, `core/designsystem/components/PixelSurface.kt`, `PixelFilterChip.kt`, `TeamCard.kt`, `PixelSwitch.kt`, `SegmentedControl.kt`, `PixelTabRow.kt`, `PixelNavigationBar.kt`, `PixelSlider.kt`, `KoVerdictBadge.kt`; `feature/settings/SettingsScreen.kt`, `feature/calc/CalcCards.kt`, `feature/calc/CalcResultCard.kt`, `feature/dex/DetailScreen.kt`
- Test (modify): `core/designsystem/FeedbackTest.kt`; (create) `core/designsystem/components/KoVerdictFeedbackTest.kt`

**Interfaces:**
- Consumes: `Feedback`, `rememberFeedback()` (Task 1); `VerdictKind` (`core/domain/damage/KoChance.kt`).
- Produces:
  - `fun selectFeedback(alreadySelected: Boolean): Feedback?` (Select, or null when the tapped choice is already selected)
  - `fun toggleFeedback(nowOn: Boolean): Feedback`
  - `PixelSurface(..., glow: Boolean = false, feedback: Feedback? = Feedback.Tap, content: @Composable BoxScope.() -> Unit)`
  - `internal fun koBecameSure(previous: VerdictKind?, now: VerdictKind): Boolean`
  - `KoVerdictBadge(text: String, kind: VerdictKind, modifier: Modifier = Modifier, compact: Boolean = false, announceKo: Boolean = false)`

Where each event fires (spec §3.4): `PixelButton`, `PixelIconButton`, the Home quick tools, the top bar regulation and profile tiles, the team editor's slot strip and every clickable `PixelCard` all reach `PixelSurface`, so they fire Tap from one place. `TeamCard` is a clickable `pixelSurface` card and fires Tap itself.

- [ ] **Step 1: Write the failing tests**

In `app/src/test/java/app/pokihelp/core/designsystem/FeedbackTest.kt` add the import `import org.junit.Assert.assertNull` and, inside the class, add:

```kotlin
    @Test fun selectFiresOnlyWhenTheChoiceChanges() {
        assertNull(selectFeedback(alreadySelected = true))
        assertEquals(Feedback.Select, selectFeedback(alreadySelected = false))
    }

    @Test fun toggleFollowsTheNewState() {
        assertEquals(Feedback.ToggleOn, toggleFeedback(nowOn = true))
        assertEquals(Feedback.ToggleOff, toggleFeedback(nowOn = false))
    }
```

Create `app/src/test/java/app/pokihelp/core/designsystem/components/KoVerdictFeedbackTest.kt`:

```kotlin
package app.pokihelp.core.designsystem.components

import app.pokihelp.core.domain.damage.VerdictKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KoVerdictFeedbackTest {
    @Test fun firesWhenTheVerdictBecomesAGuaranteedKo() {
        assertTrue(koBecameSure(VerdictKind.CHANCE, VerdictKind.GUARANTEED))
        assertTrue(koBecameSure(VerdictKind.SURVIVES, VerdictKind.OHKO))
    }

    @Test fun silentOnTheFirstVerdictAndBetweenSureKos() {
        assertFalse(koBecameSure(null, VerdictKind.OHKO))
        assertFalse(koBecameSure(VerdictKind.GUARANTEED, VerdictKind.OHKO))
        assertFalse(koBecameSure(VerdictKind.OHKO, VerdictKind.OHKO))
    }

    @Test fun silentWhenTheKoIsLost() {
        assertFalse(koBecameSure(VerdictKind.OHKO, VerdictKind.CHANCE))
        assertFalse(koBecameSure(VerdictKind.CHANCE, VerdictKind.SURVIVES))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.FeedbackTest" --tests "app.pokihelp.core.designsystem.components.KoVerdictFeedbackTest"`
Expected: compilation FAIL, "Unresolved reference: selectFeedback" / "toggleFeedback" / "koBecameSure".

- [ ] **Step 3: The two pure decisions**

At the end of `core/designsystem/Feedback.kt` add:

```kotlin

/** Select for a pick that changes the choice; null when the tapped option is already the selected one. */
fun selectFeedback(alreadySelected: Boolean): Feedback? = if (alreadySelected) null else Feedback.Select

/** ToggleOn or ToggleOff for the state a switch is moving to. */
fun toggleFeedback(nowOn: Boolean): Feedback = if (nowOn) Feedback.ToggleOn else Feedback.ToggleOff
```

- [ ] **Step 4: Tap from every clickable PixelSurface; Select from the filter chip**

In `core/designsystem/components/PixelSurface.kt` add the imports `import app.pokihelp.core.designsystem.Feedback` and `import app.pokihelp.core.designsystem.rememberFeedback`.

In `PixelSurface`'s parameters replace:

```kotlin
    glow: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
```

with:

```kotlin
    glow: Boolean = false,
    feedback: Feedback? = Feedback.Tap,
    content: @Composable BoxScope.() -> Unit,
) {
```

Replace `    val click = Modifier.clickable(interaction, indication = null, enabled = enabled, role = role, onClick = onClick ?: {})` with:

```kotlin
    val fire = rememberFeedback()
    val click = Modifier.clickable(interaction, indication = null, enabled = enabled, role = role) { feedback?.let(fire); onClick?.invoke() }
```

Update the KDoc line `* Clickable when [onClick] is set: no ripple; the press slides the surface down onto its slab.` to:

```kotlin
 * Clickable when [onClick] is set: no ripple; the press slides the surface down onto its slab, and [feedback] fires once per click.
```

In `core/designsystem/components/PixelFilterChip.kt` add the import `import app.pokihelp.core.designsystem.Feedback` and replace:

```kotlin
        toggleState = androidx.compose.ui.state.ToggleableState(selected),
    ) {
```

with:

```kotlin
        toggleState = androidx.compose.ui.state.ToggleableState(selected), feedback = Feedback.Select,
    ) {
```

In `core/designsystem/components/TeamCard.kt` add the imports `import app.pokihelp.core.designsystem.Feedback` and `import app.pokihelp.core.designsystem.rememberFeedback`. Replace `    val press = rememberPixelPressed(interaction)` with:

```kotlin
    val press = rememberPixelPressed(interaction)
    val fire = rememberFeedback()
```

and replace `        ).then(if (onClick != null) Modifier.clickable(interaction, null, role = Role.Button, onClick = onClick) else Modifier)` with:

```kotlin
        ).then(if (onClick != null) Modifier.clickable(interaction, null, role = Role.Button) { fire(Feedback.Tap); onClick() } else Modifier)
```

- [ ] **Step 5: ToggleOn/ToggleOff from PixelSwitch and both SwitchRows**

In `core/designsystem/components/PixelSwitch.kt` add the imports `import app.pokihelp.core.designsystem.rememberFeedback` and `import app.pokihelp.core.designsystem.toggleFeedback`. Replace `    val reduced = rememberReducedMotion()` with:

```kotlin
    val reduced = rememberReducedMotion()
    val fire = rememberFeedback()
```

and replace `        Modifier.minimumInteractiveComponentSize().toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)` with:

```kotlin
        Modifier.minimumInteractiveComponentSize().toggleable(checked, enabled = enabled, role = Role.Switch) { fire(toggleFeedback(it)); onCheckedChange(it) }
```

In `feature/settings/SettingsScreen.kt` add the imports `import app.pokihelp.core.designsystem.rememberFeedback` and `import app.pokihelp.core.designsystem.toggleFeedback`. Replace:

```kotlin
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Column(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
```

with:

```kotlin
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    Column(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) }
```

In `feature/calc/CalcCards.kt` add the same two imports and replace:

```kotlin
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
```

with:

```kotlin
internal fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) },
```

- [ ] **Step 6: Select from SegmentedControl, PixelTabRow and the nav keys, only when the choice changes**

In each of `SegmentedControl.kt`, `PixelTabRow.kt` and `PixelNavigationBar.kt` (all in `core/designsystem/components/`) add the imports `import app.pokihelp.core.designsystem.rememberFeedback` and `import app.pokihelp.core.designsystem.selectFeedback`.

`SegmentedControl.kt`: replace:

```kotlin
    val base = MaterialTheme.pokiType.pixel16
    val styles = remember(base) { SEGMENT_LABEL_STEPS.map { base.scaledBy(it / 16f) } }
```

with:

```kotlin
    val base = MaterialTheme.pokiType.pixel16
    val styles = remember(base) { SEGMENT_LABEL_STEPS.map { base.scaledBy(it / 16f) } }
    val fire = rememberFeedback()
```

and replace `            Box(m.selectable(on, role = Role.RadioButton, onClick = { onSelect(i) }), contentAlignment = Alignment.Center) {` with:

```kotlin
            Box(m.selectable(on, role = Role.RadioButton, onClick = { selectFeedback(on)?.let(fire); onSelect(i) }), contentAlignment = Alignment.Center) {
```

`PixelTabRow.kt`: replace `    val divider: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(2.dp).background(c.outlineVariant)) }` with:

```kotlin
    val divider: @Composable () -> Unit = { Box(Modifier.fillMaxWidth().height(2.dp).background(c.outlineVariant)) }
    val fire = rememberFeedback()
```

replace `                selected = on, onClick = { onSelect(i) }, modifier = Modifier.height(48.dp),` with:

```kotlin
                selected = on, onClick = { selectFeedback(on)?.let(fire); onSelect(i) }, modifier = Modifier.height(48.dp),
```

replace `    val requesters = remember(tabs.size) { List(tabs.size) { BringIntoViewRequester() } }` with:

```kotlin
    val requesters = remember(tabs.size) { List(tabs.size) { BringIntoViewRequester() } }
    val fire = rememberFeedback()
```

and replace `                        .selectable(on, role = Role.Tab, onClick = { onSelect(i) })` with:

```kotlin
                        .selectable(on, role = Role.Tab, onClick = { selectFeedback(on)?.let(fire); onSelect(i) })
```

`PixelNavigationBar.kt` (`NavKey`, shared by the bar and the rail): replace:

```kotlin
    val reduced = rememberReducedMotion()
    val spec = if (reduced) snap() else tween<Dp>(PokiMotion.navHopMs, easing = PokiMotion.stepEasing(PokiMotion.navHopSteps))
```

with:

```kotlin
    val reduced = rememberReducedMotion()
    val fire = rememberFeedback()
    val spec = if (reduced) snap() else tween<Dp>(PokiMotion.navHopMs, easing = PokiMotion.stepEasing(PokiMotion.navHopSteps))
```

and replace `        modifier.heightIn(min = MIN_TOUCH).selectable(selected = on, interactionSource = null, indication = null, role = Role.Tab, onClick = onClick),` with:

```kotlin
        modifier.heightIn(min = MIN_TOUCH).selectable(selected = on, interactionSource = null, indication = null, role = Role.Tab) {
            selectFeedback(on)?.let(fire); onClick()
        },
```

- [ ] **Step 7: Step from the slider (SpSlider goes through it)**

In `core/designsystem/components/PixelSlider.kt` add the imports `import app.pokihelp.core.designsystem.Feedback` and `import app.pokihelp.core.designsystem.rememberFeedback`, then replace `    fun emit(v: Int) { if (v != current) onChange(v) }` with:

```kotlin
    val fire = rememberFeedback()
    // One Step per value change from a user (drag, tap, TalkBack adjust); the player rate-limits the sound.
    fun emit(v: Int) { if (v != current) { fire(Feedback.Step); onChange(v) } }
```

- [ ] **Step 8: The favorite star on Detail**

In `feature/dex/DetailScreen.kt` add the imports `import app.pokihelp.core.designsystem.rememberFeedback` and `import app.pokihelp.core.designsystem.toggleFeedback`. Replace:

```kotlin
private fun Hero(state: DetailUiState, actions: DetailActions, onBack: () -> Unit, onOpenInCalc: () -> Unit, onCompare: () -> Unit) {
    val s = state.species
```

with:

```kotlin
private fun Hero(state: DetailUiState, actions: DetailActions, onBack: () -> Unit, onOpenInCalc: () -> Unit, onCompare: () -> Unit) {
    val s = state.species
    val fire = rememberFeedback()
```

and replace `            IconButton(actions::onFavorite, shape = PixelShapes.c4) {` with:

```kotlin
            IconButton({ fire(toggleFeedback(!state.favorite)); actions.onFavorite() }, shape = PixelShapes.c4) {
```

- [ ] **Step 9: Success when the Calc verdict becomes a guaranteed KO**

In `core/designsystem/components/KoVerdictBadge.kt` add the imports:

```kotlin
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
```

Replace:

```kotlin
/** Red OHKO + warn, yellow nHKO / % chance + clock, green Safe + shield (handoff §1). Text from badgeText(). [compact]: 12sp label, slim padding (summary cards). */
@Composable
fun KoVerdictBadge(text: String, kind: VerdictKind, modifier: Modifier = Modifier, compact: Boolean = false) {
    val c = MaterialTheme.colorScheme
```

with:

```kotlin
private val SURE_KO = setOf(VerdictKind.OHKO, VerdictKind.GUARANTEED)

/** True when the verdict turns into a guaranteed KO (chance 1.0) from another kind; never for the first verdict shown. */
internal fun koBecameSure(previous: VerdictKind?, now: VerdictKind): Boolean =
    previous != null && previous !in SURE_KO && now in SURE_KO

/**
 * Red OHKO + warn, yellow nHKO / % chance + clock, green Safe + shield (handoff §1). Text from badgeText(). [compact]: 12sp label,
 * slim padding (summary cards). [announceKo]: fire Success when the verdict becomes a guaranteed KO (the live Calc card only).
 */
@Composable
fun KoVerdictBadge(text: String, kind: VerdictKind, modifier: Modifier = Modifier, compact: Boolean = false, announceKo: Boolean = false) {
    if (announceKo) {
        val fire = rememberFeedback()
        val last = remember { mutableStateOf<VerdictKind?>(null) }
        // Keyed on the verdict the user's last edit produced; the first verdict only primes [last].
        LaunchedEffect(kind) {
            if (koBecameSure(last.value, kind)) fire(Feedback.Success)
            last.value = kind
        }
    }
    val c = MaterialTheme.colorScheme
```

In `feature/calc/CalcResultCard.kt` replace `                KoVerdictBadge(badgeText(state.ko), state.verdict.kind)` with:

```kotlin
                KoVerdictBadge(badgeText(state.ko), state.verdict.kind, announceKo = true)
```

- [ ] **Step 10: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.FeedbackTest" --tests "app.pokihelp.core.designsystem.components.KoVerdictFeedbackTest"`
Expected: PASS.

- [ ] **Step 11: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 12: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem app/src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt app/src/main/java/app/pokihelp/feature/calc/CalcCards.kt app/src/main/java/app/pokihelp/feature/calc/CalcResultCard.kt app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt app/src/test/java/app/pokihelp/core/designsystem
git commit -m "Fire tap, toggle, select, step and KO feedback once per user action from the shared components" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Pixel dissolve between screens

**Files:**
- Create: `core/designsystem/PixelDissolve.kt`
- Modify: `core/designsystem/PokiMotion.kt`, `ui/PokiHelpAppUi.kt`
- Test (create): `core/designsystem/PixelDissolveTest.kt`, `ui/DissolveRoutesTest.kt`

**API check (animation 1.13.1, navigation-compose 2.10.2, BOM 2026.12.00):**
- `ExitTransition.KeepUntilTransitionsFinished`: the `ExitTransition.Companion` getter is internal, and the only public form is a deprecated member of `AnimatedContentTransitionScope`. It is not used. The exiting destination keeps `ExitTransition.None`. Its own mask animation (Visible to PostExit, 160ms, added to its `EnterExitState` transition) keeps the parent NavHost transition running, so the old screen stays composed and drawn until the dissolve ends.
- `AnimatedVisibilityScope.transition: Transition<EnterExitState>`, `Transition.animateFloat`, `Transition.parentTransition` and `Transition.segment` are public. `segment` is snapshot state, so reading it in composition is observed. A NavHost destination's `transition.parentTransition` is the NavHost's `Transition<NavBackStackEntry>`, so its segment gives the two routes.
- `composable(route) { … }` content has `AnimatedContentScope` as receiver. NavHost `enterTransition` and `exitTransition` lambdas have `AnimatedContentTransitionScope<NavBackStackEntry>` with `initialState` and `targetState`. `popEnterTransition` and `popExitTransition` default to them.

**Interfaces:**
- Consumes: `PokiMotion.reducedCrossfadeMs`, `rememberReducedMotion()`, `Dp.snapPx(density)` (internal, `PixelModifiers.kt`), `Routes`, `LocalNavAnimatedScope`.
- Produces:
  - `PokiMotion.dissolveFrames = 4`, `PokiMotion.dissolveFrameMs = 40`, `PokiMotion.dissolveCellDp = 8`
  - `fun ditherCellVisible(col: Int, row: Int, frame: Int, frames: Int): Boolean`
  - `@Composable fun Modifier.pixelDissolve(scope: AnimatedVisibilityScope, enabled: Boolean): Modifier`
  - `internal fun dissolveBetween(from: String?, to: String?): Boolean` (in `ui/PokiHelpAppUi.kt`)

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/designsystem/PixelDissolveTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelDissolveTest {
    private val frames = PokiMotion.dissolveFrames

    @Test fun noCellBeforeTheFirstFrameEveryCellOnTheLast() {
        for (row in 0 until 9) for (col in 0 until 9) {
            assertFalse("$col,$row", ditherCellVisible(col, row, 0, frames))
            assertTrue("$col,$row", ditherCellVisible(col, row, frames, frames))
        }
    }

    @Test fun theVisibleSetOnlyGrows() {
        for (f in 0 until frames) for (row in 0 until 8) for (col in 0 until 8) {
            if (ditherCellVisible(col, row, f, frames)) assertTrue("$col,$row f=$f", ditherCellVisible(col, row, f + 1, frames))
        }
    }

    @Test fun eachFrameRevealsFourOfTheSixteenBayerLevels() {
        for (f in 0..frames) {
            val shown = (0 until 4).sumOf { row -> (0 until 4).count { col -> ditherCellVisible(col, row, f, frames) } }
            assertEquals("f=$f", 4 * f, shown)
        }
    }

    @Test fun theDissolveTakes160ms() = assertEquals(160, PokiMotion.dissolveFrames * PokiMotion.dissolveFrameMs)
}
```

Create `app/src/test/java/app/pokihelp/ui/DissolveRoutesTest.kt`:

```kotlin
package app.pokihelp.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DissolveRoutesTest {
    @Test fun tabsAndSubScreensDissolve() {
        assertTrue(dissolveBetween(Routes.HOME, Routes.DEX))
        assertTrue(dissolveBetween(Routes.CALC, Routes.SPEED))
        assertTrue(dissolveBetween(Routes.HOME, Routes.TYPE_CHART))
        assertTrue(dissolveBetween(Routes.SETTINGS, Routes.TEAMS))
        assertTrue(dissolveBetween(Routes.TEAMS, Routes.TEAM))
        assertTrue(dissolveBetween(Routes.REGULATION, Routes.HOME))
    }

    @Test fun pokemonDetailKeepsItsOwnTransitionBothWays() {
        assertFalse(dissolveBetween(Routes.DEX, Routes.POKEMON))
        assertFalse(dissolveBetween(Routes.POKEMON, Routes.HOME))
        assertFalse(dissolveBetween(Routes.POKEMON, Routes.CALC))
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.PixelDissolveTest" --tests "app.pokihelp.ui.DissolveRoutesTest"`
Expected: compilation FAIL, "Unresolved reference: dissolveFrames" / "ditherCellVisible" / "dissolveBetween".

- [ ] **Step 3: Dissolve tokens**

In `core/designsystem/PokiMotion.kt` replace:

```kotlin
    const val navHopMs = 180
```

with:

```kotlin
    const val dissolveFrames = 4
    const val dissolveFrameMs = 40
    const val dissolveCellDp = 8

    const val navHopMs = 180
```

- [ ] **Step 4: The dither test and the mask**

Create `core/designsystem/PixelDissolve.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** 4x4 ordered-dither (Bayer) levels, row by row. */
private val BAYER_4 = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)

/**
 * Whether cell ([col], [row]) of the incoming screen shows on [frame] of [frames]: 0 = before the first frame (none),
 * [frames] = the last (all). Each frame adds 16 / [frames] Bayer levels, so the visible set only grows.
 */
fun ditherCellVisible(col: Int, row: Int, frame: Int, frames: Int): Boolean =
    BAYER_4[(row and 3) * 4 + (col and 3)] < frame * 16 / frames

/**
 * Pixel dissolve (spec §4), driven by this NavHost destination's own enter/exit transition: 8dp cells (whole pixels),
 * 4 frames of 40ms. An entering screen draws the cells revealed so far; an exiting screen draws the cells not yet
 * revealed, so the two always tile the frame whatever their z-order (NavHost draws a pop with the old screen on top).
 * [enabled] false or reduced motion: no mask and no added time.
 */
@Composable
fun Modifier.pixelDissolve(scope: AnimatedVisibilityScope, enabled: Boolean): Modifier {
    val on = enabled && !rememberReducedMotion()
    val frames = PokiMotion.dissolveFrames
    // 0 = entering, nothing shown yet; 1 = settled; 2 = exited, nothing left. The exiting screen's 1 -> 2 run keeps it
    // composed (and drawn) until the dissolve ends, the job ExitTransition.KeepUntilTransitionsFinished used to do.
    val progress = scope.transition.animateFloat(
        transitionSpec = { if (on) tween(frames * PokiMotion.dissolveFrameMs, easing = LinearEasing) else snap() },
        label = "pixelDissolve",
    ) { state ->
        when (state) {
            EnterExitState.PreEnter -> 0f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> 2f
        }
    }
    if (!on) return this
    return drawWithContent {
        val p = progress.value
        if (p == 1f) { drawContent(); return@drawWithContent }
        val entering = p < 1f
        // Hard frames: 1..frames over the run, never a partial cell.
        val frame = ceil((if (entering) p else p - 1f) * frames).toInt()
        val cell = PokiMotion.dissolveCellDp.dp.snapPx(density)
        val cells = Path()
        for (row in 0 until ceil(size.height / cell).toInt()) for (col in 0 until ceil(size.width / cell).toInt()) {
            if (ditherCellVisible(col, row, frame, frames) == entering) {
                cells.addRect(Rect(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell))
            }
        }
        clipPath(cells) { this@drawWithContent.drawContent() }
    }
}
```

- [ ] **Step 5: Route gate, wrapper and NavHost wiring**

In `ui/PokiHelpAppUi.kt` add the imports:

```kotlin
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.navigation.NavBackStackEntry
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.pixelDissolve
import app.pokihelp.core.designsystem.rememberReducedMotion
```

Replace everything from the line `                        NavHost(` down to and including the line `                            composable(Routes.REGULATION) { data?.let { RegulationScreen(it.regulation, it.rules) } ?: LoadingSkeleton() }` with the block below. The `Routes.POKEMON` destination after it stays exactly as it is.

```kotlin
                        val reduced = rememberReducedMotion()
                        NavHost(
                            nav, startDestination = Routes.HOME,
                            // Spec §4: each destination's Dissolving wrapper draws the dissolve; reduced motion swaps in a 100ms
                            // cross-fade. Anything to or from Pokémon detail keeps None here (detail sets its own transitions).
                            enterTransition = { if (reduced && dissolves()) fadeIn(tween(PokiMotion.reducedCrossfadeMs)) else EnterTransition.None },
                            exitTransition = { if (reduced && dissolves()) fadeOut(tween(PokiMotion.reducedCrossfadeMs)) else ExitTransition.None },
                        ) {
                            composable(Routes.HOME) { entry -> Dissolving {
                                CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                    data?.let {
                                        HomeScreen(
                                            it, remember(searchRequests) { searchRequests.receiveAsFlow() },
                                            onOpenRegulation = { nav.navigate(Routes.REGULATION) { launchSingleTop = true } },
                                            onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                            onOpenPokemon = { id -> // a double tap must not push two details
                                                if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.pokemon(id))
                                            },
                                            onOpenTeam = { id -> if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.team(id)) },
                                            onOpenTeams = { goTop(Routes.TEAMS) },
                                            onOpenCalc = { goTop(Routes.CALC) }, // the Calc VM restores the saved calc itself
                                            onOpenSpeed = { if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.SPEED) { launchSingleTop = true } },
                                            onOpenTypeChart = { if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.TYPE_CHART) { launchSingleTop = true } },
                                        )
                                    } ?: LoadingSkeleton()
                                }
                            } }
                            composable(Routes.DEX) { entry -> Dissolving {
                                CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                                    data?.let {
                                        DexScreen(it, onOpenPokemon = { id -> // a double tap must not push two details
                                            if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.pokemon(id))
                                        })
                                    } ?: LoadingSkeleton()
                                }
                            } }
                            composable(Routes.CALC) { Dissolving {
                                data?.let {
                                    CalcScreen(
                                        it, remember(calcRequests) { calcRequests.receiveAsFlow() }, remember(calcSets) { calcSets.receiveAsFlow() },
                                        onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                        onSpeedTiers = { nav.navigate(Routes.SPEED) { launchSingleTop = true } },
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.TEAMS) { entry -> Dissolving {
                                data?.let {
                                    TeamsScreen(it, snackbar, onOpenTeam = { id -> // a double tap must not push two editors
                                        if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.team(id))
                                    })
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.TEAM, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry -> Dissolving {
                                data?.let {
                                    TeamEditorScreen(
                                        it, entry.arguments?.getString("id").orEmpty(),
                                        onMessage = { m -> scope.launch { snackbar.showSnackbar(m) } },
                                        onOpenInCalc = { slot ->
                                            val side = slotToCalcSide(it, slot)
                                            if (side == null) {
                                                val name = slot.speciesId?.let(it.speciesById::get)?.name ?: "this Pokémon"
                                                scope.launch { snackbar.showSnackbar("Calc can't use $name yet") }
                                            } else { calcSets.trySend(side); goTop(Routes.CALC) }
                                        },
                                    )
                                } ?: LoadingSkeleton()
                            } }
                            composable(Routes.META) { Dissolving { ComingSoonScreen("Meta stats arrive soon", "Usage trends, common sets and top teammates for the current regulation.") } }
                            composable(Routes.SETTINGS) { Dissolving { SettingsScreen(settingsVm, data) } }
                            composable(Routes.SPEED) { Dissolving { data?.let { SpeedScreen(it) } ?: LoadingSkeleton() } }
                            composable(Routes.TYPE_CHART) { Dissolving { data?.let { TypeChartScreen(it.typeChart) } ?: LoadingSkeleton() } }
                            composable(Routes.REGULATION) { Dissolving { data?.let { RegulationScreen(it.regulation, it.rules) } ?: LoadingSkeleton() } }
```

Directly above `@Composable\nprivate fun LoadingSkeleton(` add:

```kotlin
/** Spec §4: tab switches and the listed pushes and pops dissolve; anything to or from Pokémon detail keeps detail's own flight. */
internal fun dissolveBetween(from: String?, to: String?): Boolean = from != Routes.POKEMON && to != Routes.POKEMON

private fun AnimatedContentTransitionScope<NavBackStackEntry>.dissolves(): Boolean =
    dissolveBetween(initialState.destination.route, targetState.destination.route)

/**
 * One destination inside the pixel dissolve. The routes come from the NavHost transition this destination animates in
 * (its parent transition's segment), so a navigation to or from Pokémon detail gets no mask. Min constraints pass through,
 * so the screen measures exactly as it did unwrapped.
 */
@Composable
private fun AnimatedContentScope.Dissolving(content: @Composable () -> Unit) {
    val segment = transition.parentTransition?.segment
    val on = dissolveBetween(
        (segment?.initialState as? NavBackStackEntry)?.destination?.route,
        (segment?.targetState as? NavBackStackEntry)?.destination?.route,
    )
    Box(Modifier.pixelDissolve(this, on), propagateMinConstraints = true) { content() }
}

```

- [ ] **Step 6: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.PixelDissolveTest" --tests "app.pokihelp.ui.DissolveRoutesTest"`
Expected: PASS.

- [ ] **Step 7: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/PokiMotion.kt app/src/main/java/app/pokihelp/core/designsystem/PixelDissolve.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/core/designsystem/PixelDissolveTest.kt app/src/test/java/app/pokihelp/ui/DissolveRoutesTest.kt
git commit -m "Change screens with a 4-frame Bayer pixel dissolve, a short cross-fade under reduced motion, and leave Pokemon detail as it was" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Living sprites

**Files:**
- Create: `core/designsystem/LivingSprites.kt`
- Modify: `core/designsystem/PokiMotion.kt`, `core/designsystem/art/Bitto.kt`, `core/designsystem/components/EmptyState.kt`, `core/designsystem/components/SpriteSlot.kt`, `core/designsystem/components/SpriteDisc.kt`, `ui/SharedElements.kt`, `feature/dex/DetailScreen.kt`
- Test (create): `core/designsystem/LivingSpritesTest.kt`; (modify) `core/designsystem/art/PixelArtTest.kt`

**Interfaces:**
- Consumes: `PokiMotion.bobDp` / `bobFrameMs`, `rememberReducedMotion()`, `Dp.snapPx(density)`, `LocalNavAnimatedScope` (`ui/SharedElements.kt`), `Bitto.idleBlink`, `BittoPose.art`, `PixelImage`.
- Produces:
  - `PokiMotion.blinkMs = 120`, `PokiMotion.blinkGapMinMs = 2500`, `PokiMotion.blinkGapMaxMs = 5000`
  - `@Composable fun rememberBobUp(enabled: Boolean): State<Boolean>`
  - `fun blinkGapMs(random: Random): Long`
  - `fun groundShadowSpan(boxPx: Float, narrowPx: Float, up: Boolean): Pair<Float, Float>`
  - `Bitto.thinkingBlink`, `Bitto.searchingBlink` (`ImageVector`); `val BittoPose.blinkArt: ImageVector?`; `Bitto.idleBob` deleted
  - `@Composable fun navEntrySettled(): Boolean` (`ui/SharedElements.kt`)
  - `SpriteSlot(..., style: SpriteStyle = SpriteStyle.Pixel, bobUp: (() -> Boolean)? = null)` and the same new last parameter on `SpriteDisc`

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/core/designsystem/LivingSpritesTest.kt`:

```kotlin
package app.pokihelp.core.designsystem

import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.art
import app.pokihelp.core.designsystem.art.blinkArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LivingSpritesTest {
    @Test fun blinkGapsStayBetween2500And5000Ms() {
        val r = Random(7)
        val gaps = List(2000) { blinkGapMs(r) }
        assertTrue(gaps.all { it in 2500L..5000L })
        assertTrue(gaps.min() < 2700L && gaps.max() > 4800L) // the whole range is used
    }

    @Test fun groundShadowIsCentredAndTwoDpNarrowerWhileUp() {
        assertEquals(40f to 120f, groundShadowSpan(200f, 5f, up = false))
        assertEquals(43f to 115f, groundShadowSpan(200f, 5f, up = true))
    }

    @Test fun onlyOpenEyedPosesBlinkAndEachBlinkIsItsOwnFrame() {
        assertEquals(setOf(BittoPose.Idle, BittoPose.Thinking, BittoPose.Searching), BittoPose.entries.filter { it.blinkArt != null }.toSet())
        BittoPose.entries.forEach { p -> p.blinkArt?.let { assertNotEquals(p.name, p.art, it) } }
    }
}
```

In `app/src/test/java/app/pokihelp/core/designsystem/art/PixelArtTest.kt` replace both occurrences of `(Bitto.all + Bitto.idleBob + Bitto.idleBlink)` with `(Bitto.all + Bitto.idleBlink + Bitto.thinkingBlink + Bitto.searchingBlink)`.

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.LivingSpritesTest" --tests "app.pokihelp.core.designsystem.art.PixelArtTest"`
Expected: compilation FAIL, "Unresolved reference: blinkGapMs" / "groundShadowSpan" / "blinkArt" / "thinkingBlink".

- [ ] **Step 3: Blink tokens**

In `core/designsystem/PokiMotion.kt` replace:

```kotlin
    const val bobLoopMs = 1200
```

with:

```kotlin
    const val bobLoopMs = 1200
    const val blinkMs = 120
    const val blinkGapMinMs = 2500
    const val blinkGapMaxMs = 5000
```

- [ ] **Step 4: The shared bob clock and the pure helpers**

Create `core/designsystem/LivingSprites.kt`:

```kotlin
package app.pokihelp.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Stepped idle bob (spec §5): flips between up and down every [PokiMotion.bobFrameMs] while [enabled]; stays down
 * otherwise. Read it inside graphicsLayer/draw lambdas so a flip only redraws.
 */
@Composable
fun rememberBobUp(enabled: Boolean): State<Boolean> {
    val up = remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        up.value = false
        while (enabled) {
            delay(PokiMotion.bobFrameMs.toLong())
            up.value = !up.value
        }
    }
    return up
}

/** Gap before Bitto's next blink: 2.5 to 5 seconds (spec §5). */
fun blinkGapMs(random: Random): Long = random.nextLong(PokiMotion.blinkGapMinMs.toLong(), PokiMotion.blinkGapMaxMs + 1L)

/**
 * Bottom row of a sprite's ground shadow in a box [boxPx] wide, as (left, width) in whole px: 60% of the box, centred,
 * [narrowPx] narrower while the sprite is up.
 */
fun groundShadowSpan(boxPx: Float, narrowPx: Float, up: Boolean): Pair<Float, Float> {
    val w = (boxPx * 0.6f).roundToInt() - if (up) narrowPx.roundToInt() else 0
    return ((boxPx - w) / 2f).roundToInt().toFloat() to w.toFloat()
}
```

- [ ] **Step 5: Bitto blink frames; drop the bob frame**

In `core/designsystem/art/Bitto.kt`:

Delete:

```kotlin
    /** Second bob frame: everything 2px up. */
    val idleBob: ImageVector by lazy {
        PixelArt.grid("bitto_idle_bob", base().rows().let { it.drop(2) + List(2) { ".".repeat(24) } }, palette)
    }

```

Replace:

```kotlin
    val thinking: ImageVector by lazy {
        make("thinking") {
            clearEyes(); rect(10, 11, 11, 13, 'e'); rect(15, 11, 16, 13, 'e'); rect(11, 16, 12, 16, 'e')
            rect(19, 0, 21, 0, 'g'); pxs('g', 21 to 1, 20 to 2, 20 to 4)
        }
    }
```

with:

```kotlin
    private fun Canvas.thoughtDots() { rect(19, 0, 21, 0, 'g'); pxs('g', 21 to 1, 20 to 2, 20 to 4) }

    val thinking: ImageVector by lazy {
        make("thinking") { clearEyes(); rect(10, 11, 11, 13, 'e'); rect(15, 11, 16, 13, 'e'); rect(11, 16, 12, 16, 'e'); thoughtDots() }
    }

    /** Thinking with the eyes shut to their middle row: the blink frame. */
    val thinkingBlink: ImageVector by lazy {
        make("thinking_blink") { clearEyes(); rect(10, 12, 11, 12, 'e'); rect(15, 12, 16, 12, 'e'); rect(11, 16, 12, 16, 'e'); thoughtDots() }
    }
```

Replace:

```kotlin
    val searching: ImageVector by lazy {
        make("searching") {
            clearEyes(); rect(11, 12, 12, 14, 'e'); rect(15, 12, 16, 14, 'e')
            pxs('s', 22 to 11)
            rect(19, 0, 23, 4, 'o'); pxs('.', 19 to 0, 23 to 0, 19 to 4, 23 to 4); rect(20, 1, 22, 3, 'c'); px(20, 1, 'e')
            rect(23, 5, 23, 9, 'g'); px(22, 10, 'g')
        }
    }
```

with:

```kotlin
    private fun Canvas.magnifierUp() {
        pxs('s', 22 to 11)
        rect(19, 0, 23, 4, 'o'); pxs('.', 19 to 0, 23 to 0, 19 to 4, 23 to 4); rect(20, 1, 22, 3, 'c'); px(20, 1, 'e')
        rect(23, 5, 23, 9, 'g'); px(22, 10, 'g')
    }

    val searching: ImageVector by lazy {
        make("searching") { clearEyes(); rect(11, 12, 12, 14, 'e'); rect(15, 12, 16, 14, 'e'); magnifierUp() }
    }

    /** Searching with the eyes shut to their middle row: the blink frame. */
    val searchingBlink: ImageVector by lazy {
        make("searching_blink") { clearEyes(); rect(11, 13, 12, 13, 'e'); rect(15, 13, 16, 13, 'e'); magnifierUp() }
    }
```

At the end of the file add:

```kotlin

/**
 * The 120ms blink frame for poses drawn with open eyes; null for the rest. Happy and NoTeams already have arched eyes and
 * NoResults flat ones, so a blink would be the same picture; Sleeping, Error, Celebrating and Offline never blink.
 */
val BittoPose.blinkArt: ImageVector?
    get() = when (this) {
        BittoPose.Idle -> Bitto.idleBlink
        BittoPose.Thinking -> Bitto.thinkingBlink
        BittoPose.Searching -> Bitto.searchingBlink
        else -> null
    }
```

- [ ] **Step 6: Bitto bobs and blinks on every EmptyState**

In `core/designsystem/components/EmptyState.kt` replace:

```kotlin
@Composable
private fun BittoArt(pose: BittoPose) {
    var up by remember { mutableStateOf(false) }
    val bob = pose == BittoPose.Idle && !rememberReducedMotion()
    if (bob) LaunchedEffect(Unit) { while (true) { delay(PokiMotion.bobFrameMs.toLong()); up = !up } }
    val art = if (bob && up) Bitto.idleBob else pose.art
    PixelImage(art, artPx = 24, targetDp = Dense.emptyArt, contentDescription = null)
}
```

with:

```kotlin
/** Spec §5: a stepped 2dp bob (a whole-pixel translation, so the layout never moves) and a blink at random gaps. Still under reduced motion. */
@Composable
private fun BittoArt(pose: BittoPose) {
    val reduced = rememberReducedMotion()
    val up = rememberBobUp(!reduced)
    val blinkArt = pose.blinkArt
    var blink by remember { mutableStateOf(false) }
    if (!reduced && blinkArt != null) LaunchedEffect(pose) {
        while (true) {
            delay(blinkGapMs(Random.Default))
            blink = true
            delay(PokiMotion.blinkMs.toLong())
            blink = false
        }
    }
    PixelImage(
        if (blink && !reduced && blinkArt != null) blinkArt else pose.art, artPx = 24, targetDp = Dense.emptyArt, contentDescription = null,
        modifier = Modifier.graphicsLayer { translationY = if (up.value) -PokiMotion.bobDp.dp.snapPx(density) else 0f },
    )
}
```

In the same file update the KDoc of `EmptyState` from `/** Handoff EmptyState: Bitto pose at 3x + Silkscreen title + body + one button. Idle bobs 2dp every 600ms unless reduced motion. */` to:

```kotlin
/** Handoff EmptyState: Bitto pose at 3x + Silkscreen title + body + one button. Bitto bobs 2dp and blinks unless reduced motion. */
```

Imports in `EmptyState.kt`: delete `import app.pokihelp.core.designsystem.art.Bitto`; add:

```kotlin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.blinkGapMs
import app.pokihelp.core.designsystem.rememberBobUp
import app.pokihelp.core.designsystem.snapPx
import app.pokihelp.core.designsystem.art.blinkArt
import kotlin.random.Random
```

- [ ] **Step 7: "The flight has landed" signal**

In `ui/SharedElements.kt` add the import `import androidx.compose.animation.EnterExitState` and, at the end of the file, add:

```kotlin

/**
 * False while this destination's nav transition runs (the shared-element flight rides on it, so this covers the flight too);
 * true once it has settled, and always true outside a NavHost destination.
 */
@Composable
fun navEntrySettled(): Boolean {
    val t = LocalNavAnimatedScope.current?.transition ?: return true
    return t.currentState == EnterExitState.Visible && t.targetState == EnterExitState.Visible
}
```

- [ ] **Step 8: Bob and ground shadow on the sprite slot (opt-in)**

In `core/designsystem/components/SpriteSlot.kt` add the imports:

```kotlin
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.groundShadowSpan
import app.pokihelp.core.designsystem.snapPx
```

Update the `SpriteSlot` KDoc and parameters. Replace:

```kotlin
/** Type-tinted tile + sprite with a cast shadow, or the silhouette while it loads or isn't cached (handoff §1 SpriteSlot). */
@Composable
fun SpriteSlot(
```

with:

```kotlin
/**
 * Type-tinted tile + sprite with a cast shadow, or the silhouette while it loads or isn't cached (handoff §1 SpriteSlot).
 * [bobUp] set (the detail hero only): the sprite lifts 2dp whenever it returns true, over a flat pixel ground shadow that
 * replaces the cast shadow. A graphicsLayer translation in whole pixels, so the layout never moves.
 */
@Composable
fun SpriteSlot(
```

and replace:

```kotlin
    style: SpriteStyle = SpriteStyle.Pixel,
) {
    val t = LocalPokiTypeColors.current[primaryType]
```

with:

```kotlin
    style: SpriteStyle = SpriteStyle.Pixel,
    bobUp: (() -> Boolean)? = null,
) {
    val t = LocalPokiTypeColors.current[primaryType]
```

Replace `        Box(Modifier.size(size * 0.8f).padding(bottom = size * 0.1f).clip(RectangleShape), contentAlignment = Alignment.BottomCenter) {` with:

```kotlin
        val ground = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        // The shadow is drawn outside the layer, so it stays on the ground while the sprite lifts.
        val living = if (bobUp == null) Modifier else Modifier
            .drawBehind { groundShadow(ground, bobUp()) }
            .graphicsLayer { translationY = if (bobUp()) -PokiMotion.bobDp.dp.snapPx(density) else 0f }
        Box(Modifier.size(size * 0.8f).padding(bottom = size * 0.1f).then(living).clip(RectangleShape), contentAlignment = Alignment.BottomCenter) {
```

Replace `                    dxPx = with(LocalDensity.current) { (size * 0.03f).toPx() }, onLoaded = {}, onError = {}, loadingContent = { silhouette() },` with:

```kotlin
                    dxPx = with(LocalDensity.current) { (size * 0.03f).toPx() }, castShadow = bobUp == null,
                    onLoaded = {}, onError = {}, loadingContent = { silhouette() },
```

Replace `                    dxPx = (2 * scale).toFloat(), onLoaded = { loaded = true }, loadingContent = {},` with:

```kotlin
                    dxPx = (2 * scale).toFloat(), castShadow = bobUp == null, onLoaded = { loaded = true }, loadingContent = {},
```

In `SpriteLayers` replace `    model: String, modifier: Modifier, contentScale: ContentScale, filterQuality: FilterQuality, shadow: Color, dxPx: Float,` with:

```kotlin
    model: String, modifier: Modifier, contentScale: ContentScale, filterQuality: FilterQuality, shadow: Color, dxPx: Float, castShadow: Boolean,
```

replace `        if (loaded) AsyncImage(` with `        if (loaded && castShadow) AsyncImage(`, and replace `        ) else loadingContent()` with `        ) else if (!loaded) loadingContent()`.

Directly above `@Composable\ninternal fun SpriteSlotSamples()` add:

```kotlin
/** Flat pixel ground shadow (spec §5): two 2dp rows on the box's ground line, the top row stepped in one pixel at each end. */
private fun DrawScope.groundShadow(color: Color, up: Boolean) {
    val px = 2.dp.snapPx(density)
    val (left, w) = groundShadowSpan(size.width, px, up)
    val top = size.height - 2 * px
    drawRect(color, Offset(left + px, top), Size(w - 2 * px, px))
    drawRect(color, Offset(left, top + px), Size(w, px))
}

```

In `core/designsystem/components/SpriteDisc.kt` replace:

```kotlin
    style: SpriteStyle = SpriteStyle.Pixel,
) = SpriteSlot(spriteId, primaryType, size, modifier, shiny, contentDescription, containerColor, style)
```

with:

```kotlin
    style: SpriteStyle = SpriteStyle.Pixel,
    bobUp: (() -> Boolean)? = null,
) = SpriteSlot(spriteId, primaryType, size, modifier, shiny, contentDescription, containerColor, style, bobUp)
```

- [ ] **Step 9: The detail hero bobs once the flight has landed**

In `feature/dex/DetailScreen.kt` add the imports `import app.pokihelp.core.designsystem.rememberBobUp`, `import app.pokihelp.core.designsystem.rememberReducedMotion` and `import app.pokihelp.ui.navEntrySettled`. Replace:

```kotlin
    val s = state.species
    val fire = rememberFeedback()
```

with:

```kotlin
    val s = state.species
    val fire = rememberFeedback()
    // Spec §5: the hero breathes only after the shared-element flight, and never under reduced motion.
    val reduced = rememberReducedMotion()
    val settled = navEntrySettled()
    val bob = rememberBobUp(!reduced && settled)
```

and replace:

```kotlin
                        contentDescription = if (state.inputs.shiny) "${state.name}, shiny" else state.name,
                    )
```

with:

```kotlin
                        contentDescription = if (state.inputs.shiny) "${state.name}, shiny" else state.name,
                        bobUp = { bob.value },
                    )
```

The Home "Continue last calc" card, list rows and every other `SpriteSlot`/`SpriteDisc` caller pass no `bobUp`, so they stay still.

- [ ] **Step 10: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.LivingSpritesTest" --tests "app.pokihelp.core.designsystem.art.PixelArtTest"`
Expected: PASS.

- [ ] **Step 11: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 12: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem app/src/main/java/app/pokihelp/ui/SharedElements.kt app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt app/src/test/java/app/pokihelp/core/designsystem
git commit -m "Let the detail sprite bob over a pixel ground shadow after its flight, and let Bitto bob and blink on empty states" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Carry-over feel fixes from stage 2

**Files:**
- Modify: `core/designsystem/components/PixelSlider.kt`, `core/designsystem/components/PixelSwitch.kt`, `core/designsystem/components/SkeletonBlock.kt`, `ui/PokiHelpAppUi.kt`
- Test (modify): `core/designsystem/components/PixelControlsTest.kt`

**Interfaces:**
- Consumes: `sliderValueAt`, `sliderThumbX`, `spFraction`, `drawBlockBar` (existing), `Feedback.Step` / `rememberFeedback()` (Tasks 1 and 3), `rememberReducedMotion()`, `PokiMotion.skeletonFrameMs`, `skeletonBandStart`, `skeletonBand` (existing).
- Produces:
  - `internal fun sliderKeyValue(key: Key, value: Int, max: Int, rtl: Boolean): Int?`
  - `internal fun switchKnobX(checked: Boolean, trackPx: Float, knobPx: Float, insetPx: Float, rtl: Boolean = false): Float`
  - `@Stable class SkeletonClock`, `val LocalSkeletonClock: ProvidableCompositionLocal<SkeletonClock?>`, `@Composable fun ProvideSkeletonClock(content: @Composable () -> Unit)`

- [ ] **Step 1: Write the failing tests**

In `app/src/test/java/app/pokihelp/core/designsystem/components/PixelControlsTest.kt` add the imports `import androidx.compose.ui.input.key.Key` and `import org.junit.Assert.assertNull`, and inside the class add:

```kotlin
    @Test fun arrowsStepByOneAndPagesByFour() {
        assertEquals(11, sliderKeyValue(Key.DirectionRight, 10, 32, rtl = false))
        assertEquals(9, sliderKeyValue(Key.DirectionLeft, 10, 32, rtl = false))
        assertEquals(14, sliderKeyValue(Key.PageUp, 10, 32, rtl = false))
        assertEquals(6, sliderKeyValue(Key.PageDown, 10, 32, rtl = false))
    }

    @Test fun keysClampMirrorInRtlAndIgnoreOtherKeys() {
        assertEquals(32, sliderKeyValue(Key.PageUp, 30, 32, rtl = false))
        assertEquals(0, sliderKeyValue(Key.PageDown, 2, 32, rtl = false))
        assertEquals(9, sliderKeyValue(Key.DirectionRight, 10, 32, rtl = true))
        assertEquals(11, sliderKeyValue(Key.DirectionLeft, 10, 32, rtl = true))
        assertNull(sliderKeyValue(Key.Enter, 10, 32, rtl = false))
    }

    @Test fun switchKnobMirrorsInRtl() {
        assertEquals(20f, switchKnobX(false, 40f, 16f, 4f, rtl = true), 0f)
        assertEquals(4f, switchKnobX(true, 40f, 16f, 4f, rtl = true), 0f)
    }
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.PixelControlsTest"`
Expected: compilation FAIL, "Unresolved reference: sliderKeyValue" and "No parameter with name 'rtl'".

- [ ] **Step 3: Slider focus and keys**

Replace the whole of `core/designsystem/components/PixelSlider.kt` with:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
import kotlin.math.round
import kotlin.math.roundToInt

private val THUMB_W = 16.dp
private val THUMB_H = 28.dp
private val TRACK_H = 16.dp

/** Whole value 0..[max] under a touch at [x] on a [widthPx] control whose thumb is [thumbPx] wide; mirrored in RTL. */
internal fun sliderValueAt(x: Float, widthPx: Float, thumbPx: Float, max: Int, rtl: Boolean): Int {
    val f = ((x - thumbPx / 2f) / (widthPx - thumbPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
    return spFromFraction(if (rtl) 1f - f else f, max)
}

/** The thumb's left edge in px for [value]. */
internal fun sliderThumbX(value: Int, max: Int, widthPx: Float, thumbPx: Float, rtl: Boolean): Float {
    val f = spFraction(value, max)
    return (widthPx - thumbPx) * (if (rtl) 1f - f else f)
}

/**
 * Value after a key press (spec §6.1): left/right arrows (and D-pad) -1/+1, mirrored in RTL so the thumb moves the way the
 * arrow points; Page Up/Down +4/-4; clamped to 0..[max]. Null for any other key.
 */
internal fun sliderKeyValue(key: Key, value: Int, max: Int, rtl: Boolean): Int? {
    val delta = when (key) {
        Key.DirectionRight -> if (rtl) -1 else 1
        Key.DirectionLeft -> if (rtl) 1 else -1
        Key.PageUp -> 4
        Key.PageDown -> -4
        else -> return null
    }
    return (value + delta).coerceIn(0, max)
}

/**
 * Pixel slider for whole values 0..[max] (spec §4): a 16dp block track with quarter notches and a square 16x28dp thumb
 * that lands on whole steps. Tap, drag, or focus it and use the arrow and Page keys (a 2dp primary ring marks focus).
 * Same semantics as the M3 slider it replaces: [label], [stateText], a stepped range and setProgress (TalkBack
 * swipe-to-adjust). 48dp tall. Every value change from a user fires Step.
 */
@Composable
internal fun PixelSlider(value: Int, onValueChange: (Int) -> Unit, max: Int, label: String, stateText: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val current by rememberUpdatedState(value)
    val onChange by rememberUpdatedState(onValueChange)
    val fire = rememberFeedback()
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    // One Step per value change from a user (drag, tap, keys, TalkBack adjust); the player rate-limits the sound.
    fun emit(v: Int) { if (v != current) { fire(Feedback.Step); onChange(v) } }
    Canvas(
        modifier.fillMaxWidth().height(48.dp)
            .semantics {
                contentDescription = label
                stateDescription = stateText
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..max.toFloat(), steps = (max - 1).coerceAtLeast(0))
                setProgress { target -> emit(target.roundToInt().coerceIn(0, max)); true }
            }
            .pointerInput(max, rtl) { detectTapGestures { emit(sliderValueAt(it.x, size.width.toFloat(), THUMB_W.toPx(), max, rtl)) } }
            .pointerInput(max, rtl) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    emit(sliderValueAt(change.position.x, size.width.toFloat(), THUMB_W.toPx(), max, rtl))
                }
            }
            // Before focusable, so it sees the key events of the focused slider.
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val next = sliderKeyValue(e.key, current, max, rtl) ?: return@onKeyEvent false
                emit(next)
                true
            }
            .focusable(interactionSource = focus),
    ) {
        val thumbW = round(THUMB_W.toPx())
        val thumbH = round(THUMB_H.toPx())
        val trackH = round(TRACK_H.toPx())
        val trackTop = round((size.height - trackH) / 2f)
        val b = round(2.dp.toPx()).coerceAtLeast(1f)
        val f = spFraction(value, max)
        inset(0f, trackTop, 0f, size.height - trackTop - trackH) {
            if (rtl) scale(-1f, 1f) { drawBlockBar(f, f, c.primaryContainer, c.primaryContainer, c.surfaceContainerHighest, c.outline) }
            else drawBlockBar(f, f, c.primaryContainer, c.primaryContainer, c.surfaceContainerHighest, c.outline)
        }
        for (q in 1..3) { // quarter notches under the track
            val x = round(thumbW / 2f + (size.width - thumbW) * q / 4f - b / 2f)
            drawRect(c.outline, Offset(x, trackTop + trackH), Size(b, round(4.dp.toPx())))
        }
        val x = round(sliderThumbX(value, max, size.width, thumbW, rtl))
        val y = round((size.height - thumbH) / 2f)
        // Keyboard focus: a hard 2dp primary ring around the thumb (a filled block under it, no stroke).
        if (focused) drawRect(c.primary, Offset(x - 2 * b, y - 2 * b), Size(thumbW + 4 * b, thumbH + 4 * b))
        drawRect(c.outline, Offset(x, y), Size(thumbW, thumbH))
        drawRect(c.onSurface, Offset(x + b, y + b), Size(thumbW - 2 * b, thumbH - 2 * b))
    }
}
```

- [ ] **Step 4: Switch knob mirrors in RTL**

In `core/designsystem/components/PixelSwitch.kt` add the imports `import androidx.compose.ui.platform.LocalLayoutDirection` and `import androidx.compose.ui.unit.LayoutDirection`. Replace:

```kotlin
/** Knob's left edge in px: [insetPx] from the start when off, [insetPx] from the end when on. */
internal fun switchKnobX(checked: Boolean, trackPx: Float, knobPx: Float, insetPx: Float): Float =
    if (checked) trackPx - insetPx - knobPx else insetPx
```

with:

```kotlin
/** Knob's left edge in px: [insetPx] from the start when off, [insetPx] from the end when on; start and end swap in RTL. */
internal fun switchKnobX(checked: Boolean, trackPx: Float, knobPx: Float, insetPx: Float, rtl: Boolean = false): Float {
    val x = if (checked) trackPx - insetPx - knobPx else insetPx
    return if (rtl) trackPx - knobPx - x else x
}
```

Replace `    val fire = rememberFeedback()` with:

```kotlin
    val fire = rememberFeedback()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl // a Canvas never mirrors by itself
```

and replace:

```kotlin
            val off = switchKnobX(false, size.width, knob, inset)
            val on = switchKnobX(true, size.width, knob, inset)
```

with:

```kotlin
            val off = switchKnobX(false, size.width, knob, inset, rtl)
            val on = switchKnobX(true, size.width, knob, inset, rtl)
```

- [ ] **Step 5: Run the tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.designsystem.components.PixelControlsTest"`
Expected: PASS.

- [ ] **Step 6: One shared skeleton clock**

Replace the whole of `core/designsystem/components/SkeletonBlock.kt` with:

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.PokiMotion
import app.pokihelp.core.designsystem.rememberReducedMotion
import kotlin.math.round
import kotlinx.coroutines.delay

/** Left edge, as a fraction of the width, of the lighter band in skeleton frame [frame]: one quarter per frame, wrapping after 4. */
internal fun skeletonBandStart(frame: Int): Float = (frame % 4) / 4f

/** The band is lighter than the block in both themes: at night the container steps get darker, so lift toward onSurface. */
internal fun skeletonBand(block: Color, high: Color, onSurface: Color, dark: Boolean): Color = if (dark) lerp(block, onSurface, 0.12f) else high

/** One 4-frame counter for every [SkeletonBlock] under [ProvideSkeletonClock], so all blocks on a screen step in phase (spec §6.3). */
@Stable
class SkeletonClock {
    internal val frame = mutableIntStateOf(0)
    internal var users by mutableIntStateOf(0)
}

/** Null (previews, tests) = each block runs its own frames, as before. */
val LocalSkeletonClock: ProvidableCompositionLocal<SkeletonClock?> = staticCompositionLocalOf { null }

/** App root: the shared skeleton clock. It ticks every [PokiMotion.skeletonFrameMs] only while a block is on screen and motion is on. */
@Composable
fun ProvideSkeletonClock(content: @Composable () -> Unit) {
    val clock = remember { SkeletonClock() }
    val reduced = rememberReducedMotion()
    if (clock.users > 0 && !reduced) LaunchedEffect(clock) {
        while (true) {
            delay(PokiMotion.skeletonFrameMs.toLong())
            clock.frame.intValue = (clock.frame.intValue + 1) % 4
        }
    }
    CompositionLocalProvider(LocalSkeletonClock provides clock, content = content)
}

/** Size it with [modifier]. A surfaceContainerHighest block; a band a quarter wide steps across in 4 frames. Static under reduced motion. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, shape: Shape = PixelShapes.c4) {
    val c = MaterialTheme.colorScheme
    val reduced = rememberReducedMotion()
    val clock = LocalSkeletonClock.current
    var own by remember { mutableIntStateOf(0) }
    if (clock != null) DisposableEffect(clock) {
        clock.users += 1
        onDispose { clock.users -= 1 }
    } else if (!reduced) LaunchedEffect(Unit) { while (true) { delay(PokiMotion.skeletonFrameMs.toLong()); own = (own + 1) % 4 } }
    val band = skeletonBand(c.surfaceContainerHighest, c.surfaceContainerHigh, c.onSurface, dark = c.surface.luminance() < 0.5f)
    Box(
        modifier.clip(shape).background(c.surfaceContainerHighest).drawBehind {
            if (!reduced) {
                val frame = clock?.frame?.intValue ?: own
                drawRect(band, Offset(round(skeletonBandStart(frame) * size.width), 0f), Size(round(size.width / 4f), size.height))
            }
        },
    )
}

@Composable
internal fun SkeletonSamples() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    repeat(2) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SkeletonBlock(Modifier.size(56.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBlock(Modifier.width(200.dp).height(12.dp), PixelShapes.c2)
                SkeletonBlock(Modifier.width(120.dp).height(20.dp), PixelShapes.c2)
            }
        }
    }
}

@Preview(showBackground = true) @Composable private fun SkeletonLight() = PokiHelpTheme(darkTheme = false) { Surface { SkeletonSamples() } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SkeletonDark() = PokiHelpTheme(darkTheme = true) { Surface { SkeletonSamples() } }
```

- [ ] **Step 7: Provide the clock at the app root**

In `ui/PokiHelpAppUi.kt` add the import `import app.pokihelp.core.designsystem.components.ProvideSkeletonClock`. Replace:

```kotlin
          ProvideReducedMotion(reducedMotionPref) { ProvidePokiFeedback(hapticsPref, sound = rememberChipSounds(soundsPref)) {
```

with:

```kotlin
          ProvideReducedMotion(reducedMotionPref) { ProvidePokiFeedback(hapticsPref, sound = rememberChipSounds(soundsPref)) { ProvideSkeletonClock {
```

and replace:

```kotlin
          } }
        }
    }
}
```

with:

```kotlin
          } } }
        }
    }
}
```

- [ ] **Step 8: Full build and suite**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/components/PixelSlider.kt app/src/main/java/app/pokihelp/core/designsystem/components/PixelSwitch.kt app/src/main/java/app/pokihelp/core/designsystem/components/SkeletonBlock.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/core/designsystem/components/PixelControlsTest.kt
git commit -m "Give the slider focus and arrow and page keys, mirror the switch knob in RTL, and step all skeletons in phase" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

## Acceptance (spec §7, after Task 6)

- Unit tests: `hapticFor`, `ChipSynth`, `ditherCellVisible`, the new `Preferences` keys, `sliderKeyValue`, `switchKnobX` in RTL, plus `selectFeedback`/`toggleFeedback`, `koBecameSure`, `dissolveBetween`, `blinkGapMs`, `groundShadowSpan` and `blinkArt`. The existing suite stays green.
- Device check on cma_16, light and dark, at 411dp with font 1.0 and at 320dp with font 1.3:
  - Settings shows Haptics and Sounds under Reduce motion, with no wrapping problem.
  - Taps, switches, picks and slider drags tick. With Sounds on and the ringer normal they blip, and they stay silent in silent or vibrate mode.
  - A tab switch and a push or pop of Speed, Type chart, Regulation, Settings and the team editor show the 4-frame dissolve (frame captures). Opening and closing Pokémon detail looks exactly as before.
  - The detail sprite bobs only after the flight lands. Bitto bobs and blinks on empty states. Skeleton bands step together.
  - Reduce motion turns all of it off, leaving a 100ms cross-fade between screens.
  - No FATAL or ANR in logcat.
