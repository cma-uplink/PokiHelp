# Ideas from the Wisp study: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship ideas 1–19 (spec) in three releases: 0.28.0, 0.29.0 and 0.30.0.

**Architecture:** Each task is a separate worktree off `redesign` with its own branch. Tasks in a wave run in parallel. The controller
merges them, runs one full gate, smoke-tests and releases. All logic lives in pure functions with JVM tests, and the UI follows the
existing design system.

**Tech Stack:** Kotlin 2.5, Compose (M3 1.5), JUnit4 JVM tests. No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-25-wisp-ideas-design.md`. Code map: `C:\Users\Administrator\AppData\Local\Temp\claude\s\964607959542\scratchpad\research\wisp-code-map.md`.

## Global Constraints

- **No new library.** No new network endpoints. No AI or simulation wording: never "win %" or "win rate". Scores are "team score" or "grade".
- **Never copy** Wisp's design, names or text. Never name or quote pros.
- **Text:** one line, shrink to a floor, then ellipsis (`Text(maxLines=1, overflow=TextOverflow.Ellipsis)`). One font face per row. 48 dp touch targets. Fits 360 dp × 1.3. One gold action per screen state.
- **Layout bans:** never `Row(IntrinsicSize.Min)` around PixelButton or SpriteSlot; never fillMaxHeight in a heightIn(min)-only or scrolling parent.
- **App name:** use `${AppIdentity.APP_NAME}`, never a literal app name. CRLF in the working tree; Python edits use `encoding='utf-8'`, `newline=''` and write back with CRLF.
- **Data:** every surface names its source and date. Live data has ranks only: never show a usage % or a battle count for live data. Rules numbers come from `data.rules`.
- **Contact** goes only through `ISSUES_URL` (feature/settings/ReportProblem.kt).
- **Gradle** (PowerShell, from your worktree): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "<pattern>" assembleDebug --console=plain -q "-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8" "-Pkotlin.compiler.execution.strategy=in-process" "-Dorg.gradle.daemon.registry.base=C:\Users\Administrator\AppData\Local\Temp\claude\s\964607959542\scratchpad\gradle-<worktree>"`. Stop your daemon at the end with `--stop` and the same registry flag. Never `git stash`.
- **Commits:** end each commit message with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. No push, no merge.

## Review Focus

1. Ruler with 0 rows, or every threat at 0% (immune): an empty-state line, no crash, no NaN placement.
2. Survive hint when `bulkToSurvive` is null (impossible), or when the slot has no species or no SP left: hidden, or the "No spread survives" line, never wrong advice.
3. Best 6 "Skip the 10 most used" when the anchor or a must-have is in the top 10: never excluded. When the pool runs dry: the existing failure state.
4. Improve team on a team with fewer than 6 or with locked slots: it never changes kept moves, locked slots or the Build-around anchor. Applying it is one undo step.
5. Rank arrows with no snapshot ≥7 days old: hidden, never "NEW" on every row.

---

## Wave 1: 0.28.0

### Task 1: Damage ruler (branch `ruler`)
- **Files:**
  - new `core/designsystem/components/DamageRuler.kt` (pure layout helper `rulerSlots(values: List<Double>, maxPct: Double = 150.0, lanes: Int): List<RulerSpot>` plus the composable);
  - `feature/prep/MassCalcScreen.kt` (insert it above the rows);
  - tests `DamageRulerTest.kt`, plus a source-scan test in the prep tests.
- **Copy:** SegmentedControl "What you deal" · "What you take"; summary line format "KO 3 · 2 hits 9 · 3+ hits 8"; empty "No hits to show".
- **Tests:** placement clamps above 150% into the KO zone; stacking puts equal values in different lanes; the empty list gives no spots; summary counts.

### Task 2: Slot sheet hints (branch `slot-hints`)
- **Files:**
  - new `feature/teams/page/SlotHints.kt`, with pure functions:
    - `speedLine(share: MetaSpeedShare, trickRoom: Boolean): String?`;
    - `surviveHint(...)`, built on `bulkToSurvive`;
  - `feature/teams/page/PokemonSheet.kt`: Stat Points card, under SpSlider; threats come from the existing meta or brain flow;
  - tests `SlotHintsTest.kt`.
- **Copy:** speed line "Faster than X of the top N, up to <Name> · ties K" (Trick Room team: "Slower than X of the top N"). Survive line "Survives <Threat>'s <Move> with N more SP" plus text action "Apply"; impossible "No spread survives <Threat>'s <Move>" (top-5 threats only).
- The survive hint is computed off the main thread and is cancellable. "Apply" sets the slot's SP to the plan (one undo step via the existing editor path).

### Task 3: Best 6 controls (branch `b6-controls`)
- **Files:**
  - `feature/teams/brainui/BestSixViewModel.kt` (exclude, mustHave and skipTop state; a usage-ids flow passed in through the factory);
  - `BestSixScreen.kt` / `BuildAroundParts.kt` (chip row plus sheet);
  - `ui/PokiHelpAppUi.kt` (VM factory wiring);
  - tests: extend `BestSixViewModelTest`, `BestSixLayoutTest`.
- **Copy:** chips "Leave out", "Must have" (each with a count, "Leave out · 2"), switch "Skip the 10 most used"; sheet titles "Leave out" and "Must have"; limit note "Up to 5".
- **Rules:** the anchor and must-haves are never excluded; `build()` passes `exclude = leaveOut + (skipTop ? top10 : ∅) − mustHave − anchor` and `mustInclude = mustHave`; Mega entries are mapped to base ids.

## Wave 2: 0.29.0

### Task 4: Improve my team (branch `improve`)
- **Files:**
  - new `core/domain/brain/TeamImprover.kt`: `improveTeam(brain: TeamBrain, slots: List<TeamSlot>, locked: Set<Int>, anchor: String?, budgetMs: Long = 3000, checkCancel: () -> Unit): Improvement`, where `Improvement(before: Double, after: Double, changes: List<Change>)` and `Change(slot: Int, kind, from: String, to: String, reason: String, apply: (TeamSlot) -> TeamSlot)`;
  - new `feature/teams/page/ImproveSheet.kt`;
  - team menu entry "Improve team".
- **Copy:** title "Improve team"; headline "Team score 69 → 76"; gold "Apply"; empty "No change scored higher. Your team is already tuned for these checks."; help: "Tries swaps, sets and items and keeps what raises the team score. A guide, not a rule."
- **Tests:** never changes locked slots, kept moves or the anchor; result ≥ before; empty when there is no improvement; respects the budget.

### Task 5: Win plans + Easy/Hard (branch `win-plans`)
- **Files:** new `feature/teams/page/WinPlans.kt` (`winPlans(data, slots, doubles): List<WinPlan>`, `pilotLevel(data, slots, doubles): PilotLevel(level, reasons)`); `SummaryPart.kt`; `SummaryTab.kt`; tests.
- **Copy:** section "How it wins"; plan lines "Trick Room: A and B", "Tailwind: A", "Weather: Rain from A", "Setup: A (Swords Dance)", "Physical wall: A", "Special wall: A", "Spread pressure: A and B"; footer for 2+ plans "Foes need different answers for each."; for one plan "One plan: a team that stops it stops you."; badge "Easy" / "Medium" / "Hard" with a sheet listing the reasons.

### Task 6: Tournament library + plan against + team codes (branch `tour-lib`)
- **Files:** `feature/meta/MetaScreen.kt` (TeamsTab) and its logic file; `ui/PokiHelpAppUi.kt` (navigate to the planner with the team); the team menu ("Copy team code" if missing); the Teams list import path (accept a code); tests.
- **Copy:**
  - row "1st · <Event>", "5–1 · 14 Dec";
  - filter chips "With…", "Without…";
  - actions "Copy to my teams", "Plan against this team";
  - toast "Copied to My teams";
  - "Copy team code".

## Wave 3: 0.30.0

### Task 7: Tier view + rank arrows + sources (branch `tiers`)
- **Files:** `feature/meta/MetaScreen.kt` UsageTab, `UsageRows.kt`, `MetaLogic.kt`; new `TierLogic.kt` (`tiersByRank(rows): List<Tier>`); share via the existing renderer pattern; tests.
- **Copy:**
  - toggle "List" · "Tiers"; heading "Tiers by usage rank"; tier names "S", "A", "B", "C", "D" (S 1–5, A 6–15, B 16–30, C 31–50, D the rest);
  - arrows "▲3" / "▼2" / "NEW";
  - Smogon source "From N battles · <month>"; live source "Ranks from Pokémon Showdown ladder battles · <date>" plus the credit;
  - action "Share tiers".

### Task 8: Share cards (branch `cards`)
- **Files:** new `feature/meta/MetaWeekCard.kt` and `feature/teams/brainui/AroundCard.kt` (layout + render, following ShareCardRenderer); MoversTab and LiveMoversTab action; Best 6 result "Share" secondary action when an anchor is set; tests on the pure layout.
- **Copy:** "Share this week"; card title "Meta this week"; sections "Rising", "Falling", "New"; credit line; "Built around <Name>"; "Share".

### Task 9: What's new + feedback (branch `whatsnew`)
- **Files:**
  - `app/build.gradle.kts`: a Copy task putting `CHANGELOG.md` into generated assets as `changelog.md`, wired into the merge-assets dependency;
  - new `core/data/Changelog.kt`: `parseChangelog(text): List<Release(version, lines)>` and a last-seen version in DataStore or prefs, as existing settings do;
  - Home top bar: bell plus dot;
  - new `feature/home/WhatsNewSheet.kt`;
  - `feature/settings/` "Send feedback" row and `FeedbackSheet.kt`, reusing `reportProblemUrl`-style URL building with a title prefix "[Problem] ", "[Idea] " or "[Love it] ";
  - tests.
- **Copy:** bell content description "What's new"; sheet title "What's new in <version>"; "Older versions"; "Send feedback"; choices "Problem", "Idea", "Love it".

### Task 10: Rules guide (branch `rules`)
- **Files:** new `app/src/main/assets/rules.json` (id, title, body, numbers, moves[], abilities[], sources[]); new `feature/rules/RulesScreen.kt` and `RulesLogic.kt` (`usedBy(rule, data, usage, max=6)`, search); route `rules`; All tools entry; tests.
- **Content rules:**
  - write in our own words;
  - every number where Champions may differ from the main games must carry a source URL in `sources` (use WebSearch to verify; Pikalytics, Victory Road, Bulbapedia or official pages); otherwise leave it out;
  - SP numbers come from `data.rules` at runtime, never hardcoded in the JSON;
  - about 20 rules: spread damage, Protect, Fake Out, Intimidate, Tailwind, Trick Room, weather, terrain, screens, priority, crits, burn, paralysis, sleep, Helping Hand, Follow Me / Rage Powder, Mega Evolution (one per battle), Item Clause, stat stages, Choice items, Assault Vest, Focus Sash.
- **Copy:** title "Rules guide"; search "Search rules"; "Used by".

### Task 11: Board (branch `board`)
- **Files:** new `feature/board/BoardLogic.kt` (`boardOrder(sides, field): List<OrderEntry>`, `boardHits(...)`, reusing `damageOf` / `moveHit` / `finalSpeed`), `BoardScreen.kt`, `BoardViewModel.kt`; route `board`; All tools entry; tests.
- **Copy:** title "Board"; sides "You" / "Foes"; "Turn order"; "Ties with"; field chips as in the calc; help "Set the field and see who moves first and what each move does. No guessing of plays."
- **Rules:** priority brackets come first, then speed (Trick Room reverses speed within a bracket); Tailwind and screens are per side; spread moves take 0.75 against two targets.

## Release steps (controller, per wave)
1. Merge the wave's branches into `redesign` and resolve conflicts (routes, All tools list).
2. Bump `appVersionName` and add a CHANGELOG section.
3. Run the full gate (tests, assembleDebug, lintDebug, assembleRelease; lint at the 17/4/0 baseline).
4. Smoke-test the signed release on the emulator and take screenshots.
5. Merge to main, tag, push, watch CI, and check versionCode in update.json.
6. After 0.30.0: send all the pictures.

## Wave 1 additions (owner follow-up)

### Task 12: Ability-aware picks (branch `abilities`)
- **Files:** new `core/domain/brain/AbilityDrawbacks.kt`; `MemberFacts.kt` (Member.drawback); `TeamScorer.kt` (penalty + reasons); `DefaultTeamBrain.kt` (solo value, usage-proven bonus, anchorProfile lines); `AnchorSupport.kt` (enabler counts as a need met); tests `AbilityDrawbacksTest.kt` and extended scorer/BestSix/anchor tests.
- **Copy:**
  - member reason "Slow Start: half Attack and Speed for 5 turns" / "Truant: moves only every other turn";
  - enabler reason "Removes <Name>'s Slow Start (Skill Swap)";
  - profile limit "Slow Start: weak for its first 5 turns";
  - need "Skill Swap or Entrainment";
  - bonus reason "Seen often in real battles".
- **Tests:**
  - Regigigas without an enabler scores below the same team with a Skill Swap partner;
  - Best 6 with Regigigas as anchor picks an enabler when the pool has one;
  - Best 6 without an anchor no longer picks Slow Start Regigigas over a comparable non-drawback Pokémon;
  - Defeatist penalty is small;
  - the bonus caps at +0.3 and is 0 past rank 50.

### Task 13: Other picks per member (branch `other-picks`, after Task 3 is merged)
- **Files:** `BestSixViewModel.kt` (`alternatives(slotIndex): StateFlow<Load<List<Alt>>>`, `swapIn(slotIndex, alt)`); `BestSixScreen.kt` / `BuildAroundParts.kt` (OtherPicks row); tests.
- **Copy:** row "Other picks"; tag "Your swap"; change words "+2", "−1", "same"; empty "No other pick fits this slot".
- **Tests:** alternatives exclude the current six, excluded species and a second Mega; swapIn keeps the anchor; Save saves the swapped team; Build again clears swaps.
