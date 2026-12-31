# Build around a Pokémon + pro team checks: Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a team around one chosen Pokémon with honest strengths and limits, add two pro team checks and a
teammates reason to Fits my team.

**Architecture:** The engine gains an anchor mode inside Best 6: the search objective is grade + 10 × support(team, anchor),
and the shown grade is unchanged. A profile function lists what the anchor brings, its limits and its needs. The UI reuses the Best 6
screen with an optional `around` route argument. Team checks live in TeamJobs. The teammates reason lives in PickerSorts.

**Tech Stack:** Kotlin 2.5, Compose (M3 1.5), JUnit4 JVM tests, no new libraries.

**Spec:** `docs/superpowers/specs/2026-12-25-build-around-and-pro-checks-design.md`

## Global Constraints

- No new library. No network calls added.
- Never quote or name pros in the UI. Help text: "Picks partners that cover its weak spots and bring what it lacks, using common VGC team-building practice. These are guides, not rules."
- Text: one line, shrink to a floor, then ellipsis. One font face per row. 48 dp touch targets. Fits 360 dp × 1.3. One gold action per screen state.
- Never `Row(IntrinsicSize.Min)` around PixelButton or SpriteSlot. Never fillMaxHeight in a heightIn(min)-only or scrolling parent.
- `${AppIdentity.APP_NAME}`, never a literal app name. CRLF in the working tree (Python edits: `encoding='utf-8'`, `newline=''`).
- Best 6 budget stays `budgetMs = 1500` after precompute; max one Mega per team; Item Clause.
- Live data drives usage, Smogon is the fallback; the teammates reason only when Smogon teammates exist.
- Gradle (PowerShell, from the worktree): `$env:JAVA_HOME=[Environment]::GetEnvironmentVariable('JAVA_HOME','User'); .\gradlew.bat testDebugUnitTest --tests "<pattern>" --console=plain -q "-Dorg.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8" "-Pkotlin.compiler.execution.strategy=in-process" "-Dorg.gradle.daemon.registry.base=C:\Users\Administrator\AppData\Local\Temp\claude\s\964607959542\scratchpad\gradle-<worktree>"`. Copy `local.properties` from `C:\Claude Projects\rd-int` first. Stop your daemon at the end with `--stop` and the same registry flag.

## Review Focus

1. A Mega-form anchor (e.g. a species whose `megaItem` is set, passed by its Mega form id): the anchor holds that stone and no other slot holds a Mega Stone. Test in Task 1.
2. A slow anchor (base Spe ≤ 60) with a Trick Room setter in the pool: the result has a TR setter. Test in Task 1.
3. Anchor weak to Ice ×4 (e.g. Garchomp-line Dragon/Ground): some partner resists Ice when one is available; `anchorReasons` says "Covers its Ice weakness". Test in Task 1.
4. An owned anchor build is kept as saved and the anchor is never swapped out. Test in Task 1.
5. "Answer to Trick Room" boundaries (0, 1, 2 slow members; Taunt) and "Every Pokémon attacks" with one status-only member. Test in Task 2.

---

### Task 1: Engine anchor mode (worktree A, branch `around-engine`)

**Files:**
- Create: `app/src/main/java/app/pokihelp/core/domain/brain/AnchorSupport.kt`
- Modify: `core/domain/brain/BrainApi.kt` (BestSixOptions, MemberPick, TeamBrain, new AnchorProfile), `BestSix.kt`, `ItemAdvisor.kt` (fixed anchor stone), `DefaultTeamBrain.kt` (anchorProfile), `StubTeamBrain.kt` (stub returns null)
- Test: `app/src/test/java/app/pokihelp/core/domain/brain/AnchorSupportTest.kt`, `AnchorBestSixTest.kt`

**Interfaces (Produces):**
- `data class BestSixOptions(..., val anchor: String? = null)`: a species id, base or Mega form.
- `data class AnchorTarget(val speciesId: String, val megaStone: String?)` and `fun anchorTarget(data: GameData, id: String): AnchorTarget?`. A Mega form maps to its base species and `megaItem`.
- `fun anchorSupport(anchor: Member, partners: List<Member>, plan: SpeedPlan, chart: TypeChart): Double` in 0..1. Weights: cover 0.40, roles 0.35, plan 0.25. Rules are in the spec "Engine" section, verbatim.
- `const val ANCHOR_WEIGHT = 10.0`
- `data class AnchorProfile(val speciesId: String, val megaStone: String?, val strengths: List<Reason>, val limits: List<Reason>, val needs: List<String>)`
- `TeamBrain.anchorProfile(speciesId: String): AnchorProfile?`
- `MemberPick(..., val anchorReasons: List<Reason> = emptyList())`, max 2. Copy:
  - "Covers its <Type> weakness"
  - "Brings Fake Out" / "Brings Intimidate" / "Brings Follow Me"
  - "Sets Trick Room for it"
  - "Sets Tailwind for it"

- [ ] **Step 1: Write failing tests.** Each test uses `GameData` test fixtures the existing brain tests use (see `core/domain/brain/*Test.kt`).
  - `AnchorSupportTest`:
    - `coverIsFullWhenAPartnerResistsEachAnchorWeakness` (support's cover share 1.0);
    - `slowAnchorScoresHigherWithTrickRoomPlan` (support(TR team) > support(same team minus setter));
    - `rolesTheAnchorBringsItselfAreNotNeeds`.
  - `AnchorBestSixTest`:
    - `anchorIsAlwaysInTheResult`;
    - `megaAnchorHoldsItsStoneAndNoOtherMega`;
    - `slowAnchorGetsATrickRoomSetterWhenOneIsInThePool`;
    - `iceWeakAnchorGetsAnIceResistPartnerAndReason` (reason text "Covers its Ice weakness");
    - `ownedAnchorBuildIsKept`;
    - `profileListsLimitsAndNeeds` (an anchor weak to Ice has a limit containing "Ice"; a slow anchor's needs contain "Trick Room").
- [ ] **Step 2: Run** `--tests "*Anchor*"`. Expect compile failure or FAIL.
- [ ] **Step 3: Implement.**
  - In `BestSix.run`, when `anchor != null`:
    - resolve the AnchorTarget and add its speciesId to `must`;
    - beam and local-search values use `score.total + ANCHOR_WEIGHT * anchorSupport(...)`, with partners = team minus anchor and plan = `speedPlan(team)`;
    - final items: the anchor's `megaStone` is fixed for the anchor slot, like owned-build items;
    - fill `anchorReasons`;
    - `BestTeam.score` stays the plain TeamScorer score.
  - `anchorProfile` builds from Member facts, BrainThreats duels (losses are threats where the anchor's duel is LOSES) and the usage rank when known. Max 4 strengths, max 4 limits.
- [ ] **Step 4: Run** `--tests "*Anchor*" --tests "*BestSix*"`. Expect PASS.
- [ ] **Step 5: Commit** `git commit -m "Brain: anchor mode for Best 6 (support objective, Mega anchor, profile, anchor reasons)"`.

### Task 2: Team checks + teammates reason (worktree B, branch `pro-checks`, parallel to Task 1)

**Files:**
- Modify: `feature/teams/page/TeamJobs.kt` (new jobs, Protect exception), `feature/teams/page/PickerSorts.kt` (teammates), the job wiring the Summary uses (follow `JobKind` usages), and `core/domain/brain/SlotUsage.kt` or the picker sources for teammates data (pick the narrowest path; `UsageMon.teammates` exists in `core/data/meta/MetaFiles.kt`)
- Test: `app/src/test/java/app/pokihelp/feature/teams/page/TeamJobsTest.kt` (extend or create), `PickerSortsTest.kt` (extend)

**Interfaces (Produces):**
- New JobKinds, labels verbatim: "Every Pokémon attacks", "Answer to Trick Room".
- Missing line for "Every Pokémon attacks": "<Name> has no attacking move" or "<A> and <B> have no attacking move".
- "Answer to Trick Room":
  - DONE: Taunt, Imprison or Trick Room on any member, or ≥2 members with base Spe ≤ 60;
  - PARTLY: exactly one slow member, or only Roar / Whirlwind / Encore;
  - else MISSING.
  - Hidden in Singles.
- Protect counts Choice Band/Specs/Scarf and Assault Vest holders as covered. Note line: "Choice and Assault Vest holders don't need it".
- `internal fun teammatePairs(candidate: String, team: List<String>, teammates: Map<String, List<String>>): List<String>`. Bonus `min(1.0, 0.5 * pairs.size)`. Reason "Often teamed with X" / "Often teamed with X and Y", GOOD, lowest priority. Nothing when the map is empty.

- [ ] **Step 1: Write failing tests.**
  - `attacksJobMissingNamesTheStatusOnlyMember`
  - `trickRoomAnswer`: `zeroSlowIsMissing`, `oneSlowIsPartly`, `twoSlowIsDone`, `tauntIsDone`
  - `trickRoomJobHiddenInSingles`
  - `choiceAndVestHoldersCountForProtect`
  - `teammatePairsBothDirections`
  - `noTeammatesDataMeansNoReasonAndNoBonus`
- [ ] **Step 2: Run** `--tests "*TeamJobs*" --tests "*PickerSorts*"`. Expect FAIL.
- [ ] **Step 3: Implement** in the files above. The Summary row style is unchanged.
- [ ] **Step 4: Run** the same tests plus `--tests "*Summary*"`. Expect PASS.
- [ ] **Step 5: Commit** `git commit -m "Team checks: every Pokémon attacks, answer to Trick Room, Protect exceptions; Fits my team teammates reason"`.

### Task 3: Build-around UI (worktree A after Task 1 is merged into redesign; branch `around-ui`)

**Files:**
- Modify: `feature/teams/brainui/BestSixScreen.kt`, `BestSixViewModel.kt`, `ui/PokiHelpAppUi.kt` (Routes.BEST_SIX optional `around` arg, Dex wiring), `feature/dex/` Stats tab file (find where the Stats tab content starts)
- Create: `feature/teams/brainui/BuildAroundParts.kt` (anchor row, profile sections, species picker sheet if no reusable one fits)
- Test: `BestSixLayoutTest.kt` (extend), `BestSixViewModelTest.kt` (extend), a Dex placement test

**Interfaces:**
- Consumes (Task 1): `BestSixOptions.anchor`, `TeamBrain.anchorProfile`, `MemberPick.anchorReasons`, `AnchorProfile`.
- Produces:
  - `BestSixViewModel.anchor: StateFlow<String?>`, `setAnchor(id: String?)`, `profile: StateFlow<AnchorProfile?>`;
  - `build()` passes `anchor`;
  - saved name `"Built around ${name}"` when an anchor is set, else `BEST_SIX_NAME`.
- Copy, verbatim:
  - title "Build around";
  - sections "WHAT IT BRINGS", "WATCH OUT FOR", "PARTNERS SHOULD BRING" (SectionLabel);
  - row "Build around a Pokémon";
  - Dex button "Build a team around it";
  - anchor card tag "Your pick";
  - "Change" text action;
  - help text from Global Constraints.

- [ ] **Step 1: Write failing tests.**
  - VM:
    - `buildPassesTheAnchor` (a fake brain records options.anchor);
    - `savedNameSaysBuiltAround`;
    - `clearingTheAnchorGoesBackToBestSix`.
  - Layout:
    - `buildAroundKeepsEveryPart` (the copy strings above are present in source);
    - `oneGoldActionPerPhaseWithAnchor` (bestSixBar unchanged).
  - Dex: `statsTabStartsWithBuildAround`.
- [ ] **Step 2: Run** `--tests "*BestSix*" --tests "*Dex*"`. Expect FAIL.
- [ ] **Step 3: Implement.**
  - Route `best_six?around={id}` with a nullable arg.
  - The Best 6 idle state gets the "Build around a Pokémon" row (chevron, teams icon, 48 dp) that opens the species picker. Reuse an existing species picker sheet if one takes a roster and an onPick; otherwise a small `SetPickerSheet` over `teamRoster(data)`.
  - Anchor idle layout: as spec, ReasonLine oneLine.
  - Partner cards show `anchorReasons` first; the anchor card shows "Your pick".
  - The Dex Stats tab gets the secondary button with the teams icon, navigating with the species id.
- [ ] **Step 4: Run** the same tests. Expect PASS. Then `assembleDebug`.
- [ ] **Step 5: Commit** `git commit -m "Build around: route, profile, picker, Pokémon page entry"`.

### Task 4: Release 0.27.0 (controller)

- [ ] Merge all branches into `redesign`, bump `appVersionName = "0.27.0"`, add a CHANGELOG `## 0.27.0` section, and run the full gate (testDebugUnitTest assembleDebug lintDebug assembleRelease; lint baseline 17 warnings / 4 hints / 0 errors).
- [ ] Release smoke test on the emulator, with screenshots: Build around idle (profile), result with "With …" reasons, the Pokémon page button, Summary's new checks, and a Fits my team "Often teamed with" line if the Smogon file shows one.
- [ ] Tag v0.27.0, push, watch release.yml, check versionCode 2700, then send pictures.
