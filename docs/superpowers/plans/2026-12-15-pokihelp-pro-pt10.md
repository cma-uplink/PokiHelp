# PT10 plan: pro mode (dense layout, switch bar, dense calc and tiers)

Spec: `docs/superpowers/specs/2026-12-15-pokihelp-pro-tools-design.md` 4.3 (P11), 4.5, 5.10, 8.10, 10, 11.1.

0. Owner request: Healthy status chip gets an HD voxel heart (`StatusIcons.healthy`, `of(NONE)`), one check only when
   selected (the chip's own). Status icon test and preview sheet include it.
1. `feature/promode/ProSwitchBar.kt`: pure `proSwitchTools(trackerReady)` / `proSwitchIndex(current, tools)`; the bar
   (icon + word segments, 48dp, shown only when `LocalProMode`), Tracker segment when `TRACKER_READY`. Tests.
2. `feature/promode/ProCalc.kt`: `ProResultCard` (range, badge, speed in one wrapping row; rolls always shown),
   `ProStatsTable` (both sides' level-50 stats; one line or two-line rows by measured fit), `ProItemTable`. Pure fit helpers
   with tests (320dp at font 1.3 and 411dp at 1.0).
3. `CalcScreen.kt`: swap those in when `LocalProMode`; pro previews.
4. `EmptyState.kt`: no Bitto art in pro mode. Settings line to the spec wording.
5. Stat tiers: no edit (switch bar call already present); rows pick up `LocalDenseTokens` with the j3b table work.
6. Merge origin/main, build, all tests; flip `PRO_MODE_READY`, CHANGELOG line, last commit.
