# Tools Rework Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make Vs the meta, Replay review and Find by matchup usable: switchable Pokémon and moves, Champions-only replays with a Watch link, and a Pokémon-first matchup finder that is never empty.

**Architecture:** Three independent tasks on parallel worktrees branched from `nr-int` (tA, tB, tC). Each task touches only its own feature package, plus at most one shared picker call site. The controller merges them after 0.18.0 ships.

**Tech Stack:** Kotlin, Compose, JUnit4 JVM tests. No new libraries.

**Spec:** `docs/superpowers/specs/2026-12-23-tools-rework-design.md`

## Global Constraints

- Live Champions data drives usage. Smogon is a whole-list fallback only. Every surface names its source and date, with the exact credit "Battle data provided by Pokémon Champions Battle Data".
- Text rule: one line, shrink to a floor (`FitText` / `OneLineText`), then ellipsis. Never wrap mid-word. Full sentences may wrap at word breaks.
- One font face per chip row, segment or tab row; Inter wins. 48 dp targets. Fits at 360 dp × fontScale 1.3. One gold action per screen state.
- Never use `Row(IntrinsicSize.Min)` around PixelButton or SpriteSlot. Never use fillMaxHeight inside a heightIn(min)-only or scrolling parent.
- No new libraries. Downloaded data is untrusted. Keep CRLF in the working tree. Use `${AppIdentity.APP_NAME}`, never a literal app name.
- Builders run targeted tests only (registry suffix `gradle-<worktree>`). The controller runs the full gate.

## Review Focus

1. A Pokémon with no damaging moves in its set (Vs the meta). Expected: a clear line, no crash, and nothing selected.
2. A replay with a missing or empty format id. Expected: treated as not Champions, with the clear card shown.
3. Find by matchup with no live data and no teams. Expected: Smogon top 6 suggestions named as such, and no "From your teams" header.
4. Toggling off the last enabled move. Expected: refused, so at least one move stays on.
5. Font scale 1.3 at 360 dp. Expected: chip rows shrink or scroll; nothing wraps mid-word.

---

### Task 1 (worktree tA): Vs the meta, switchable Pokémon and moves
**Spec:** §1. **Files:** feature/prep/* (MassCalcScreen.kt, PrepUi.kt, PrepLogic.kt) and their tests.
- Show the header's Change button in Vs the meta. It opens the existing Pokémon picker, with "From your teams" first and then search.
- Starting sets:
  - A team member uses its set.
  - Any other Pokémon uses the most-used live set, with Smogon as the whole-set fallback, and shows the source and date.
  - From the Calc, start from the calc attacker with its full live set.
- Show a move toggle chip row of the damaging moves. Pure `bestEnabledMove(rows, enabled)`: per threat, the enabled move with the highest max %, ties broken by move order. Keep at least one move enabled.
- Add the explainer line. Remove the "Open from a team slot…" note.
- **Tests:** `bestEnabledMove` picks the highest max, ties and the single-move case; the last move can't be disabled; the start set from the calc carries the live set moves; no damaging moves gives an empty state.

### Task 2 (worktree tB): Replay review, Champions-only plus Watch replay
**Spec:** §2. **Files:** feature/replay/*, core/domain/replay/* and their tests.
- Pure `isChampionsFormat(formatId: String?)`: true only when it starts with `gen9champions`. A non-Champions replay shows the clear card with Watch replay, with no review and no save.
- Pure `replayWatchUrl(id)` builds `https://replay.pokemonshowdown.com/<id>` from the validated id. The button opens it with ACTION_VIEW. Catch ActivityNotFoundException and show a one-line message.
- Update the explainer and the help sheet text.
- **Tests:** the format gate (null, empty, gen9championsvgc…, gen6doublesou), the watch URL, and that a non-Champions replay produces no MatchRecord.

### Task 3 (worktree tC): Find by matchup, Pokémon-first
**Spec:** §3. **Files:** feature/teams/weakness/* (MatchFinderScreen.kt, MatchFinderLogic.kt) and their tests. Read team members from the existing teams repository.
- Add the question and the picker field. Add suggestion chips for the live top 6, falling back to the Smogon top 6 named as such.
- Pure `attackTypesFor(species, liveTopMoves)`: its STAB types ∪ the types of up to 4 most-used damaging moves, deduplicated and in a stable order. With no live data, STAB only, and the source line says so.
- Pure `ownedIds(teamMembers, collection)` = union, deduplicated. The section header is "From your teams".
- "Pick types instead" expands the existing sentence. The Dex "By matchup" entry keeps today's behaviour, with the advanced view open. Add the empty-state body.
- **Tests:** `attackTypesFor` (STAB only, moves added, duplicates, status moves ignored), `ownedIds` union, the Dex entry opening advanced, and the suggestions falling back to Smogon.

### Integration (controller)
- Merge tA, tB and tC into the next integration branch after 0.18.0 is released.
- Run the full gate.
- Do an emulator pass with pictures of all three tools to the owner.
- Release 0.19.0.
