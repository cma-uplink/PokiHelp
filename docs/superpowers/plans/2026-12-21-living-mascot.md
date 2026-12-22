# Living Mascot Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Wardeko gets 18 animated moods, reacts small in a corner of Calc, Team editor, Battle tracker and Home, and answers taps with tips, a pet and a dizzy easter egg. A Settings choice sets it to Lively, Quiet or Off.

**Architecture:**
- The moods are the existing `BittoPose` enum plus 8 new values, each with 2–4 pre-drawn frames generated through the existing `BittoStances` → `BittoFrames` pipeline.
- Pure, JVM-tested logic picks a mood from screen state and drives a small timeline (frame, pose, settle). The lines and tips live in one Kotlin file.
- One composable, `MascotSpot`, draws, animates and handles taps. Each screen gives it a mood and a tip.

**Tech Stack:** Kotlin 2.5, Jetpack Compose, DataStore (the existing `Preferences`), JUnit4 on the JVM. No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-21-living-mascot-design.md`

**Starts after:** own-assets Task 6 (the Wardeko art in the 10 existing poses), merged. Branch `mascot` from that point.

## Global Constraints

- **Libraries:** none new.
- **Art:**
  - a 32×32 concept grid, at most 8 colours, with a light rim colour for dark backgrounds;
  - the lantern stays a hand lantern: never a candle, wick or chandelier, an anglerfish lure, or a glowing tail;
  - lantern colour means: gold ready, cream-white good result or scanning, pink problem, dim sleepy or offline.
- **Names:** new code uses `Mascot*` names. Existing `Bitto*` identifiers stay, and the 8 new moods are added to `BittoPose`.
- **Timing values:**
  - frame step 160 ms;
  - a reaction plays its loop 3 times, then settles to `Idle`;
  - a bubble closes after 4000 ms;
  - dizzy triggers on 7 taps within 3000 ms;
  - a close roll is a KO chance of 0.4 to 0.6 inclusive;
  - night (Yawn) is hours 22–4, and Wave covers hours 5–21.
- **Spot:** 48dp of art in a 48dp touch target. It never overlaps text or numbers up to font scale 2.0×. It drops out rather than squeezing content.
- **Setting:** "Mascot": Lively (the default), Quiet or Off.
  - Quiet means blink and bob only, with no reaction loops and no automatic bubbles; taps still work.
  - Off means no corner spots.
  - Pro mode hides the mascot everywhere.
- **Reduce motion:** one still frame per mood; nothing moves.
- **Voice:** a brave little scout, short, confident and kind. 3–5 lines per moment, never repeating back to back. A line never replaces a number or a verdict.
- **Spacing and type:** spacing comes only from 4/8/12/16/24. Body text ≥14sp. Text contrast ≥4.5:1.
- **Line endings:** keep each file's (many are CRLF).
- **Commits:** end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Don't push.

## Review Focus

- **Stepping inputs fast in Calc** (EV steppers, move swaps) could re-trigger the reaction many times a second. A reaction replays only when the mood changes. Owned by Task 3 (`sameMoodDoesNotReplay`).
- **A narrow phone at 2.0× text:** the spot drops out and never squeezes the result. Owned by Task 4 (`spotDropsWhenTooNarrow`).
- **Rotation or coming back to Home:** the greeting plays once per app start, not on every return. Owned by Task 1 (`greetingPlaysOncePerStart`).
- **TalkBack:** the mascot is silent unless a bubble shows, and then the bubble is read. Owned by Task 3 (`onlyBubblesSpeak`).
- **The calc perspective:** the result card doesn't say which side is the user's. The calc mood rules below are written from "you are the attacker". Owned by Task 1 (`calcMoodTable`).

---

### Task 1: Mood rules, lines, tips and the setting

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/mascot/MascotRules.kt`
- Create: `app/src/main/java/app/pokihelp/core/designsystem/mascot/MascotLines.kt`
- Modify: `app/src/main/java/app/pokihelp/core/data/Preferences.kt` (mascot key)
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/art/Bitto.kt` (8 new `BittoPose` values, art comes in Task 2)
- Test: `app/src/test/java/app/pokihelp/core/designsystem/mascot/MascotRulesTest.kt`

**Interfaces:**
- Consumes:
  - `KoBand` and `koBandOf(kind, hits)` (Scales.kt), `KoResult(hits, chance)`;
  - `Grade` (BrainApi.kt), `MatchResult` (MatchLog.kt), `attackerMovesLast(inputs, data)` (CalcLogic.kt).
- Produces:
  - `BittoPose` gains `Wave, Surprised, Proud, Worried, Cheering, Confused, Yawn, Determined`, plus a property `frames: Int` (default 1, set by Task 2).
  - `enum class MascotSetting { LIVELY, QUIET, OFF }`.
  - `Preferences.mascot: Flow<MascotSetting>` and `suspend fun setMascot(v: MascotSetting)`, stored as the enum name and defaulting to LIVELY.
  - `enum class MascotMoment { CALC_KO, CALC_COIN_FLIP, CALC_WORRIED, CALC_WALLED, GRADE_PROUD, GRADE_WORRIED, WEAKNESS, SCOUTING, WIN, LOSS, HELLO, GOOD_NIGHT, NEW_DATA }`
  - `data class MascotCue(val mood: BittoPose, val moment: MascotMoment?)`
  - `fun calcCue(band: KoBand, chance: Double?, movesLast: Boolean): MascotCue`
  - `fun gradeCue(grade: Grade, bigWeakness: Boolean): MascotCue`
  - `fun trackerCue(scouting: Boolean, result: MatchResult?): MascotCue`
  - `fun homeCue(hour: Int, newData: Boolean, greeted: Boolean): MascotCue`
  - `enum class MascotScreen { CALC, TEAM, TRACKER, HOME, EMPTY }`
  - `object MascotLines { fun line(moment: MascotMoment, random: Random, last: String?): String; fun tip(screen: MascotScreen, random: Random, last: String?): String; val all: Map<MascotMoment, List<String>>; val tips: Map<MascotScreen, List<String>> }`

- [ ] **Step 1: Write the failing tests** in `MascotRulesTest`:
  - `calcMoodTable`:
    - `calcCue(OHKO, 1.0, false).mood == Cheering`, with moment CALC_KO;
    - `calcCue(TWO_HKO, 0.5, false).mood == Determined`, with moment CALC_COIN_FLIP; the same for chance 0.4 and 0.6, but not 0.39 or 0.61;
    - `calcCue(THREE_PLUS, 1.0, true).mood == Worried`, with moment CALC_WORRIED (you move last and can't remove it fast);
    - `calcCue(SURVIVES, null, false).mood == Proud`, with moment CALC_WALLED;
    - otherwise `Idle` with a null moment.
  - `gradeTable`:
    - S and A give Proud;
    - D gives Worried;
    - any grade with `bigWeakness = true` gives Determined with moment WEAKNESS. Weakness wins over Proud.
  - `trackerTable`:
    - scouting gives Searching;
    - WIN gives Cheering;
    - LOSS gives Determined with moment LOSS;
    - TIE gives Idle.
  - `homeTable`:
    - hours 5 and 21 give Wave;
    - hours 22, 0 and 4 give Yawn;
    - `newData = true` gives Surprised with moment NEW_DATA, whatever the hour.
  - `greetingPlaysOncePerStart`: `homeCue(9, false, greeted = true)` gives Idle with a null moment.
  - `everyMomentHasThreeToFiveLines` and `everyScreenHasTips` (at least 3 each).
  - `linesNeverRepeatBackToBack`: 200 calls of `line(m, Random(1), last)`, feeding each result back as `last`, never return `last`.
  - `noLineCarriesANumber`: no line or tip contains a digit or "%".
  - `mascotSettingDefaultsToLively`: parsing a missing or unknown stored value gives LIVELY.
- [ ] **Step 2: Run them.** `testDebugUnitTest --tests "*MascotRulesTest*"`. They fail.
- [ ] **Step 3: Implement.**
  - Write the lines and tips in the spec's voice. Examples to include verbatim: "Coin flip. Hold the light up." (CALC_COIN_FLIP), "Your team's sturdy. Nice." (GRADE_PROUD), "That one stings. Next one." (LOSS).
  - Tips must name features that exist. Check each against the screen; for example, in Calc check what long-press does before writing a tip about it.
  - For `line` and `tip`, pick at random among the entries other than `last`.
- [ ] **Step 4: Run the tests plus `assembleDebug`.** Expected PASS. `BittoTest` may need the new poses skipped until Task 2. If so, guard it with `frames`, not by deleting assertions.
- [ ] **Step 5: Commit.** `Mascot: moods, rules, lines and the Lively/Quiet/Off setting`

### Task 2: The art: 8 new moods and the animation frames

**Files:**
- Modify: `app/src/test/java/app/pokihelp/core/designsystem/art/BittoStances.kt` (stances for the 8 moods, plus frame variants for every pose)
- Modify: the generated `app/src/main/java/app/pokihelp/core/designsystem/art/BittoFrames.kt`
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/art/Bitto.kt` (`key` and `pixels` take a frame index; `BittoImage` gains `frame: Int = 0`)
- Test: `app/src/test/java/app/pokihelp/core/designsystem/art/BittoTest.kt`

**Interfaces:**
- Consumes: the `BittoPose` values from Task 1.
- Produces:
  - `BittoPose.frames` set for every pose, in 2..4;
  - `internal fun Bitto.key(pose: BittoPose, size: Int, shut: Boolean, frame: Int = 0): String`, which keeps today's key for frame 0 so old frames still resolve;
  - `fun BittoImage(pose: BittoPose, targetDp: Dp, modifier: Modifier = Modifier, shut: Boolean = false, frame: Int = 0)`.

- [ ] **Step 1: Write the failing tests** in `BittoTest`:
  - `everyPoseHasItsFrames`: for every pose, frames 0 until `frames` exist at SMALL and FULL; blinking poses also have shut-eye frame 0.
  - `framesStayInRange`: every `frames` is in 2..4.
  - `framesDiffer`: within a pose, frame k differs from frame k−1 at FULL.
  - `paletteStaysSmall`: each frame uses at most 8 colours plus clear, with the rim colour counted.
- [ ] **Step 2: Run them.** They fail.
- [ ] **Step 3: Implement.**
  - Draw the 8 moods as the spec's table gives them.
  - Make the loops: lantern sway, flame flicker, tassel bounce, a hop for Cheering and Celebrating, an arm wave for Wave.
  - Regenerate `BittoFrames` with the existing generator.
- [ ] **Step 4: Run the full suite plus `assembleDebug`.** Expected PASS. Check the APK size growth and record it in the report.
- [ ] **Step 5: Commit.** `Art: Wardeko's new moods and animation frames`

### Task 3: `MascotSpot`: playing, taps, the bubble and the setting row

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/mascot/MascotTimeline.kt` (pure)
- Create: `app/src/main/java/app/pokihelp/core/designsystem/mascot/MascotSpot.kt` (composable)
- Modify: `app/src/main/java/app/pokihelp/core/designsystem/components/EmptyState.kt` (its art uses the same player at its current size, with taps)
- Modify: `app/src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt` (a "Mascot" row with three choices, using the existing segmented control)
- Test: `app/src/test/java/app/pokihelp/core/designsystem/mascot/MascotTimelineTest.kt`

**Interfaces:**
- Consumes: Task 1 (`MascotCue`, `MascotSetting`, `MascotLines`, `MascotScreen`) and Task 2 (`BittoImage(…, frame)`, `BittoPose.frames`). Also `rememberReducedMotion()`, `isLifecycleStarted()`, `rememberBobUp(enabled)`, `blinkGapMs(random)`, `LocalPokiFeedback` with `Feedback.Tap`, and `LocalProMode`.
- Produces:
  - `data class MascotFrame(val pose: BittoPose, val frame: Int)`
  - `fun mascotFrameAt(cue: BittoPose, elapsedMs: Long, setting: MascotSetting, reduced: Boolean): MascotFrame`
  - `class TapCounter(val window: Long = 3000, val needed: Int = 7) { fun tap(nowMs: Long): Boolean }`, which returns true when dizzy triggers and then resets
  - `fun mascotSpoken(bubble: String?): String?`
  - `@Composable fun MascotSpot(cue: MascotCue, screen: MascotScreen, modifier: Modifier = Modifier)`

- [ ] **Step 1: Write the failing tests** in `MascotTimelineTest`:
  - `reactionPlaysThreeLoopsThenSettles`: for Cheering with `frames = n`:
    - at 0 ms the frame is (Cheering, 0);
    - at 160 ms it is (Cheering, 1 % n);
    - at `3 * n * 160` ms and later it is (Idle, 0).
  - `quietNeverPlaysReactions`: under QUIET, any cue at any time gives (Idle, 0).
  - `reducedMotionHoldsOneFrame`: with `reduced = true`, the cue's frame 0 shows at all times. There is no settle, so the mood stays visible.
  - `sameMoodDoesNotReplay`: tested through a small pure holder `MascotCueClock`:
    - `onCue(mood, nowMs)` returns the start time;
    - the same mood again keeps the old start time;
    - a different mood resets the start time.
  - `dizzyNeedsSevenFastTaps`:
    - 7 taps 400 ms apart trigger;
    - 6 taps don't;
    - 7 taps spread over 3500 ms don't.
  - `onlyBubblesSpeak`: `mascotSpoken(null) == null`, and `mascotSpoken("Hi") == "Hi"`.
- [ ] **Step 2: Run them.** They fail.
- [ ] **Step 3: Implement.**
  - `MascotSpot` draws `BittoImage` in a 48dp box with a 48dp touch target, and drives frames from `mascotFrameAt` with a 160 ms ticker. The ticker runs only while the screen is started, not under reduced motion, and not after settling.
  - It keeps the existing blink and bob in Idle.
  - **Tap:** a hop (a whole-pixel translate), a lantern flash (the Surprised frame 0 for 160 ms), a bubble with `MascotLines.tip(screen, …)`, and `Feedback.Tap`.
  - **Long press:** Happy for one loop.
  - **Dizzy:** Confused, with stars, for one loop.
  - Under LIVELY, a cue with a moment shows `MascotLines.line(moment, …)` in the bubble automatically; QUIET shows only tips on tap.
  - **The bubble:** a pixel-bordered card with a tail, using body text and existing components. It closes after 4000 ms or on tap, and is announced politely (`liveRegion = Polite`).
  - The spot is decorative (`invisibleToUser`) unless the bubble shows.
  - It renders nothing when the setting is OFF or pro mode is on.
  - **Settings:** a "Mascot" row with Lively, Quiet and Off, bound to `Preferences.mascot`.
- [ ] **Step 4: Run the full suite plus `assembleDebug lintDebug`.** Expected PASS, 0 lint errors.
- [ ] **Step 5: Commit.** `Mascot: the animated spot, taps, tips and the setting`

### Task 4: Wardeko on the screens

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/designsystem/mascot/MascotFit.kt` (pure)
- Modify:
  - `feature/calc/CalcResultCard.kt` (spot beside the result);
  - `feature/teams/brainui/EditorBrainParts.kt` (spot beside the grade);
  - `feature/tracker/TrackerLayout.kt` (spot in the header area);
  - `feature/home/HomeScreen.kt` (spot in the header, greeting, new data);
  - `core/data/Preferences.kt` (`lastSeenMetaStamp`).
- Test: `app/src/test/java/app/pokihelp/core/designsystem/mascot/MascotFitTest.kt` and `app/src/test/java/app/pokihelp/feature/home/MascotHomeTest.kt`

**Interfaces:**
- Consumes:
  - Task 1's cue functions and Task 3's `MascotSpot`;
  - `CalcUiState` (`verdict.kind`, `ko: KoResult?`, `inputs`) with `attackerMovesLast`;
  - `GradeView` and `TeamScore`;
  - tracker state (`game.result: MatchResult?`, and the preview stage for scouting);
  - the meta usage file's updated stamp.
- Produces:
  - `fun mascotSpotFits(availableWidthDp: Float, fontScale: Float): Boolean`, true when at least 280dp is left for content beside a 48dp spot plus 8dp gap at that font scale (content width × fontScale counted against the row);
  - `Preferences.lastSeenMetaStamp: Flow<String?>` and `suspend fun setLastSeenMetaStamp(v: String)`;
  - `fun hasNewMeta(current: String?, lastSeen: String?): Boolean`, false when either is null, so the first launch isn't "new".

- [ ] **Step 1: Write the failing tests:**
  - `spotDropsWhenTooNarrow`:
    - `mascotSpotFits(320f, 2.0f) == false`;
    - `mascotSpotFits(411f, 1.0f) == true`;
    - `mascotSpotFits(411f, 1.3f) == true`.
  - `firstLaunchIsNotNewData`: `hasNewMeta("2026-12-21", null) == false`.
  - `changedStampIsNewData`: `hasNewMeta("2026-12-22", "2026-12-21") == true`.
- [ ] **Step 2: Run them.** They fail.
- [ ] **Step 3: Implement.**
  - **Calc:** the spot gets `calcCue(koBandOf(verdict.kind, ko?.hits), ko?.chance, attackerMovesLast(inputs, data))`.
  - **Team editor:** `gradeCue(grade, bigWeakness)`. `bigWeakness` is true when the existing weakness summary flags a shared weakness at the level it already shows as a warning.
  - **Tracker:** `trackerCue(stage == PREVIEW, game.result)`.
  - **Home:** `homeCue(LocalTime.now().hour, hasNewMeta(…), greeted)`.
    - `greeted` is held for the app process: a top-level flag set after the first greeting.
    - Store the stamp after showing NEW_DATA.
  - Each spot takes its own layout space. Use `mascotSpotFits` with the real width and font scale, and leave the spot out when it doesn't fit.
- [ ] **Step 4: Run the full suite plus `assembleDebug lintDebug`.** Expected PASS.
- [ ] **Step 5: Commit.** `Mascot: Wardeko reacts in Calc, Teams, Battle and Home`

### Task 5: Check on the emulator

- [ ] **Step 1:** Install with `scripts/update-emulator.ps1`. In Calc, set up a one-hit KO, a close roll and a walled hit; Wardeko cheers, raises the lantern with "Coin flip. Hold the light up.", and looks proud.
- [ ] **Step 2:** Tap Wardeko once, which brings up a tip bubble that closes after about 4 seconds. Tap 7 times fast, which makes him dizzy. Long-press for the happy pose.
- [ ] **Step 3:** Set Settings → Mascot to Quiet (no reactions, taps still work), then Off (no spots). Turn pro mode on (hidden). Turn on reduce motion with `adb shell settings put global animator_duration_scale 0`; the mood stays still.
- [ ] **Step 4:** Take screenshots of Calc, the Team editor, Tracker and Home in light and dark, and at 1.3× and 2.0× text. The spot never overlaps numbers, and drops out at 2.0× on a narrow width.
- [ ] **Step 5:** Run the full gate, `testDebugUnitTest assembleDebug lintDebug`. Expected: all tests pass, BUILD SUCCESSFUL, lint 0 errors.
