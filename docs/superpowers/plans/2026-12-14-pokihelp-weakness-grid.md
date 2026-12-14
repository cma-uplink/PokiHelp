# Team weaknesses type grid — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: superpowers:subagent-driven-development.

**Goal:** Replace the long vertical "Team weaknesses" list with a clean, modern adaptive grid of type tiles plus a one-line summary.
**Architecture:** Pure sort/summary helpers next to `TypeCoverage` (feature/teams/TeamCoverage.kt) with unit tests; UI in feature/teams/TeamEditorScreen.kt `Overview` replaces the `DefenseRow` list with a grid composable.
**Tech Stack:** Kotlin, Compose.
**Spec:** docs/superpowers/specs/2026-12-14-pokihelp-pickers-weakness-design.md (§4)

## Global Constraints
- No rounded corners, no blurred elevation, house components (PixelCard/PixelSurface, TypeChip, StatusTag, PixelIcon), no new dependency.
- AA contrast; body ≥ 14sp; icon + word for every status; no truncation or mid-word breaks at 320dp/font 1.3; light and dark.
- Tests updated, never deleted. Build: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`.

### Task 1: Type grid
**Files:** Modify `feature/teams/TeamCoverage.kt` (helpers), `feature/teams/TeamEditorScreen.kt` (UI); tests in the existing TeamCoverage test file (or new `TeamCoverageGridTest.kt`).
- Helpers: `isWeakSpot(cov)` = weak ≥ 2 && weak > resist + immune (keep the existing weak-spot rule if one exists and differs — reuse it, do not fork it); `sortedForGrid(list)` = weak spots first, then by weak − (resist + immune) descending, then the original type order; `defenseSummary(list): String` = "Biggest risk: Ice, 2 weak and 1 resist." for the top weak-ish type (weak > 0), "No weak spots." when no type has weak > resist + immune, "Add Pokémon to see the summary." when the team is empty.
- Grid: adaptive columns, minimum tile width about 104dp (use a FlowRow with fixed tile widths computed from BoxWithConstraints, or a non-lazy grid; the Overview is already inside a scrolling column so no lazy grid). Equal tile heights per row.
- Tile: PixelSurface, TypeChip at top, then count words ("2 weak", "1 resist", "1 immune"; neutral → "Neutral", dimmed). Weak spot: warn icon + "Weak spot" (StatusTag or same visual language) and error-toned border; net resist (resist + immune > weak): success tone. Tiles are not clickable; whole tile merges semantics into one sentence, e.g. "Ice: 2 weak, 1 resist, weak spot".
- Above the grid: the summary line (body, bold type name ok), then the explanation shortened to: "Types only: abilities like Levitate are not counted."
- Remove `DefenseRow` if unused.
