# Baseline profile generator

Build-time only. This module drives the release-like app on a device and records which classes and methods the
common paths use, so the release APK ships them precompiled (`assets/dexopt/baseline.prof`, installed by
profileinstaller even when the APK is sideloaded).

What it walks: start (first-run answers if shown), Home, Dex (scroll), a Pokémon page (each tab), Calc, Teams.

## Regenerate

1. Start an emulator or connect a phone, API 28 or newer (API 33+ needs no root).
2. From the repo root:

   ```
   ./gradlew :app:generateReleaseBaselineProfile
   ```

3. The profile lands in `app/src/release/generated/baselineProfiles/baseline-prof.txt` (`saveInSrc`). Commit it.

A normal `assembleRelease` never runs this and needs no device: it packages the committed profile plus the
hand-written rules in `app/src/main/baseline-prof.txt`.
