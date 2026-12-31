# Own assets and licensing cleanup (after foundations)

**Date:** 2026-12-21
**Status:** proposed

## Intent

Ship an app whose fonts and art are either ours, or come with the phone, and whose remaining third-party use is credited correctly. The app should look clearly unofficial, and its name should not carry a known trademark conflict. This is groundwork for a public, eventually monetized, worldwide Play release.

## Decisions (made by the owner, 2026-12-21)

1. **Sprites:** keep the Pokémon sprites, which are downloaded at runtime from Pokémon Showdown. Add a disclaimer and do the basics (option 1A).
2. **Library notices:** our own notices list on the existing Credits screen, guarded by a test (option 2A).
3. **Name:** rename the app and the mascot now, before any store listing exists (option 3A).
4. **Fonts:** Inter and JetBrains Mono are replaced by fonts that come with the phone. Departure Mono is replaced by our own pixel font, "Bitto Pixel" (working name; it follows the rename).

## Goals

- No bundled third-party font files. `licenses/OFL-*.txt` and the three font files go away.
- Every third-party library the APK ships with is listed, with its license, on the Credits screen.
- A "Not affiliated" notice in Settings → Credits and in the store listing text. The sprite source is credited.
- One new app name, and one new mascot name, each with a first-pass trademark triage, chosen by the owner.

## Non-goals

- Replacing the sprites with original art. Pokémon names, types and moves stay; they are what the app is about.
- A legal opinion. The triage is a first pass, and a trademark attorney decides before launch money is spent.
- Changing the internal package name (`app.pokihelp`).

## Anti-goals

- Layout regressions from the font swap. Every label that fits today must still fit; the fit tests must still pass.
- A Credits screen that falls behind: adding a library without a notice must fail the build's tests.
- Any Poké Ball, official logo or "Pokémon" in the app name, the launcher icon or the store graphics.

## Approaches considered

- **Sprites:** keep plus disclaimer (chosen); off by default behind a setting; no art at all. Keeping them preserves the at-a-glance team building. The disclaimer and basics are the cheap, standard fan-tool posture.
- **Notices:** own list plus test (chosen); AboutLibraries; Google oss-licenses. Our own list needs no new library and matches the pixel style. The test stops it from drifting.
- **Name:** rename now (chosen); rename the app but keep the mascot; keep the name. Before a listing exists, renaming costs only strings and art.
- **Fonts:** phone fonts plus our own pixel font (chosen). Redrawing Inter or JetBrains Mono isn't worth it: they are professional text fonts with thousands of glyphs.

## Design

### Fonts
- **Body and UI text (now Inter):** `FontFamily.Default`, which is Roboto on Android. Tabular digits come from the `tnum` font feature, wherever the Inter `tnum` table edit used to supply them (see `InterTnumTest`). That test is replaced by one that pins `fontFeatureSettings = "tnum"` on the number styles.
- **Numbers (now JetBrains Mono, used by `numberDense` and `numberHero`):** `FontFamily.Monospace`, the phone's monospace font, at the same weights where available. *Builder's call: if it measures noticeably wider, which would break fit tests, use Roboto with `tnum` instead, and say which in the report.*
- **Pixel text (now Departure Mono):** "Bitto Pixel", an original font drawn on a pixel grid with the same advance width and vertical metrics as Departure Mono, so it drops in. It is being built now in the scratchpad (`font/`), with its own report and a coverage check against every non-ASCII character the app renders.
- Delete `app/src/main/res/font/{inter.ttf,jetbrains_mono.ttf,departure_mono.otf}` and `licenses/OFL-*.txt`. Remove the three font lines from Credits and the README.

### Notices list
- **File:** `app/src/main/assets/licenses/notices.json`, holding entries of the form `{ "name", "artifacts": [group:artifact], "license": "Apache-2.0" | "MIT" | …, "url" }`, plus the full license texts once each (`apache-2.0.txt`, `mit.txt`).
- **Coverage:** every runtime library in `gradle/libs.versions.toml` that ships in the APK (AndroidX Compose, Activity, Lifecycle, Navigation, DataStore, kotlinx serialization and coroutines, OkHttp, Coil, Play Services code scanner), plus the Pokémon Showdown data (MIT).
- **Credits screen:** groups the list by license; each license text opens in a sheet. It uses the existing pixel components.
- **Test:** `NoticesCoverageTest` parses `libs.versions.toml` and fails when a library referenced by `app/build.gradle.kts` as `implementation(...)` has no entry.

### Disclaimer and basics
- **Settings → Credits, top line:** "Bitto is an unofficial fan app. Not affiliated with, endorsed or sponsored by Nintendo, Game Freak, Creatures or The Pokémon Company. Pokémon and its names are trademarks of their respective owners." The name follows the rename.
- **Sprite credit line:** "Pokémon sprites are loaded from Pokémon Showdown."
- **Assets:** check that the launcher icon, the splash and the README have no Poké Ball or official logo. Put the same disclaimer in the README and in the store-listing draft.

### Rename
1. Generate 6 to 8 coined candidates. Each must be short, easy to say in English and Japanese, and not a near-miss of any Pokémon or Pokémon term.
2. Run the first-pass trademark triage on each, using the same method as the Bitto memo.
3. Show the owner the clean ones, and the owner picks one app name and one mascot name.
4. Change every user-visible string: `app_name`, the onboarding and empty-state copy that names the mascot, the Credits, the README and CHANGELOG headings, the font's family name, and the mascot's art labels. Code identifiers can stay; this is a strings and art change.

## Left to the builder

- The order of work within the plan.
- The exact Credits layout, inside the existing components.
- How the monospace fallback is measured.

## Order

Do this after the foundations branch finishes: its final review, then the finishing step. The font is already being drawn in parallel, and the name candidates are researched in parallel. The swap, the notices, the disclaimer and the rename sweep run as one plan.
