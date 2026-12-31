# Recon: Smogon labels cleanup + "Meta now" Glance widget

Repo: C:/Claude Projects/rd-int, branch redesign, HEAD 4501531f. Read only, no edits. Paths below are under `app/src/main/java/app/pokihelp/` unless full.

---------------------------------------------------------------------
## Part A. Smogon labels
---------------------------------------------------------------------

### A0. Findings in one paragraph
At this HEAD the code is already mostly clean. `res/values/strings.xml` has no "Smogon" at all. No user-visible string hard-codes a date like "Nov 2026" in a shipping path. The only "Nov 2026" literals are in two @Preview fixtures (ProUi.kt:161, NaturePicker.kt:72) and in KDoc examples. Smogon text is built from the usage file's own `label` and `month`, and almost every surface branches on `BestUsage.live` first. **One real stale site (b)** plus a few wording cases (c) remain.

### A1. The helper that live surfaces already use (all in `core/data/meta/SourceAttribution.kt` and `feature/meta/MetaLogic.kt`)
- `BATTLE_DATA_CREDIT = "Battle data provided by Pokémon Champions Battle Data"`, `BATTLE_DATA_SITE = "https://championsbattledata.com/"`, `BATTLE_DATA_NAME`, `BATTLE_DATA_LINK_LABEL = "Open their site"` (SourceAttribution.kt:4-9).
- `sourceLabel(live, updated)` -> "<credit> · updated 22 Dec 2026" or "Smogon · updated …" (SourceAttribution.kt:11-12).
- `liveSourceLines(source, format)` / `liveHeaderLines(updated, doubles)` -> credit line + "Doubles · updated 22 Dec 2026" (SourceAttribution.kt:19-26, MetaLogic.kt:116-117). Q16: never a regulation next to the live credit.
- `liveHeaderText(updated)` -> full credit + date (MetaLogic.kt:114).
- `dateText("2026-12-22" | ISO time)` -> "22 Dec 2026" (MetaLogic.kt:120+).
- `bestSourceText(b: BestUsage)` (live -> credit, else Smogon line) and `bestShortSource(b)` ("Pokémon Champions Battle Data, updated 22 Dec 2026" / "Smogon, Nov 2026" / "Sample") in `feature/meta/BestUsageUi.kt:30-45`.
- `@Composable BestSourceLine(b)` renders the linked source line (BestUsageUi.kt:48+). `SourceLine`/`LiveMetaHeader` do the link to BATTLE_DATA_SITE.
- `usageSourceLabel(live, updated, label, format)` for per-species tips (teams/SlotUsageSource.kt:64).
- `metaSourceText(b: BestUsage)` for Calc (calc/CalcSets.kt:93).
- Data source of truth: `MetaRepository.shownUsage(doubles)` (ranks, live else file), `MetaRepository.bestUsage / rememberBestUsage(...)` (sets; live only once top-N sets are held), `LiveRankings.updated`.

### A2. Every user-visible "Smogon" (code, not comments), classified
(a) correct = only when the Smogon fallback is in use. (b) stale = shown regardless of source / hard-coded date. (c) wrong wording.

| # | file:line | text / how built | class | note |
|---|---|---|---|---|
| 1 | core/data/meta/SourceAttribution.kt:12 | `"Smogon · updated $updated"` | a | else-branch of `sourceLabel(live=false)` |
| 2 | core/data/meta/MetaTeamsSource.kt:74 | `"${best.label ?: "Smogon"} top 6"`, `"… · Reg M-C · Nov 2026"` (built from file label + month) | a | Singles only, after the `best.live` early return at :67-70 |
| 3 | feature/meta/MetaScreen.kt:198 | `NO_MONTHLY_BODY` "Movers and the Watchlist use Smogon's monthly numbers, which this format doesn't have yet. The Usage tab shows the live ranks." | a | only for `MetaBody.NO_MONTHLY` (live ranks, no monthly file). Wording fine. |
| 4 | feature/pro/ProUi.kt:89, :94 | `smogonNote()`: "Smogon is a competitive Pokémon community…" | a | only when source string starts with "Smogon" |
| 5 | feature/teams/page/SheetHeader.kt:67 | `noUsageWhy`: "Neither the live ladder nor Smogon lists it in $format yet…" | a | |
| 6 | feature/settings/Notices.kt:18 | disclaimer "not affiliated with … Smogon, Limitless, Pokémon Champions Battle Data …" | a | legal, always; keep |
| 7 | assets/licenses/notices.json, assets/meta/usage.json | licence text; `label: "Smogon"` data | a | data, not a label bug |
| 8 | feature/meta/BestUsageUi.kt:43 `"$it, ${monthText(…)}"`; calc/CalcSets.kt:91, :95; teams/page/FoesControl.kt:49,:56 | "Smogon, Nov 2026" built from file label + month | a | each is the non-live branch (live handled first via `b.live` / `foes.updated`) |
| 9 | feature/meta/MetaLogic.kt:109,112 `shortSourceText/usageSourceShorts`; feature/pro/ProUi.kt:79 `usageSourceText`; callers MetaScreen.kt:174, MetaSourceHeader.kt:53, DetailLogic.kt:272, HomeLogic.kt:229, PagePieces.kt:33, SlotUsageSource.kt:67 | "Smogon · M-C · Nov 2026" | a | file-only headers; each caller is on a non-live path (live tabs use `LiveRanksHeader`) |
| **10** | **feature/teams/page/PokemonPicker.kt:392** (`UsedInfo`) | `"Share of Doubles ladder teams. ${file.label}, ${monthText(format.month)}."` where `file = sources.usage` (the Smogon file) | **b** | Stale: `PickerSources(usage: UsageFile?)` (PokemonPicker.kt:115, built at TeamEditorScreen.kt:130) is the Smogon file only. The "Used" order and its source note ignore live ranks, so with live data driving everything else this picker still says "Smogon, Nov 2026". Also contradicts data-source-policy (live drives usage features). |
| 11 | core/data/meta/MetaTeamsSource.kt:70-71 | live brain short labels `"Battle Data top 6"` and `"Battle Data · Doubles · updated 22 Dec 2026"` | c | live source named "Battle Data" (short), not the agreed credit/name "Pokémon Champions Battle Data". Fine as a chip, but where these strings reach a source line (BrainThreats.line) the credit must be exact. Check callers of `BrainThreats.line` and route through `liveSourceLines`. |
| 12 | feature/speed/SpeedLogic.kt:220-224 `usageTag` | "Ladder" (live) / file label | c (minor) | one-word tag by design; credit + link sit one tap away. Leave. |
| 13 | feature/pro/ProUi.kt:161, feature/teams/page/NaturePicker.kt:72 | `"Smogon · Reg M-C · Nov 2026 …"` hard-coded | b, but @Preview only | not user-visible. Optional: build from `dateText`-free fixture so a grep for "Nov 2026" in main is empty. |
| 14 | feature/tracker/TrackerText.kt:205-210, 199 `usageSource(file, doubles)` | file label + `usageSourceText` | a | `@VisibleForTesting`, only drives `noUsageNote(file…)`; the live path uses the `BestUsage` overload at :203 |

Comment-only mentions (not user-visible, listed so nobody re-greps): MetaFiles.kt:65-66, MetaRepository.kt:45-46, BrainApi.kt:135, CalcLogic.kt:125,165, DetailLogic.kt:76, DetailViewModel.kt:100, CheatSheet.kt:37, HomeLogic.kt:83, SlotUsage.kt:12, TeamAnalysis.kt:39, TrackerScreen.kt:165, TeamEditorViewModel.kt:242, CounterScreen.kt:200, MostUsed.kt:22, DataSourceLine.kt:40-49, SlotUsageSource.kt:61-72, FoesControl.kt:45, SummaryPart.kt:28, LiveUsage.kt:11.

**Stale count: 1 real runtime site (#10 PokemonPicker.kt:392), plus 2 hard-coded preview fixtures (#13) and 1 wording site (#11) = 4 sites to touch.** If the owner saw "Smogon, Nov 2026" on a live screen, #10 (Teams -> add Pokémon -> sort "Used") is the only code path at this HEAD that produces it. Ask for the screen if another one is reported: it would be a build older than HEAD.

### A3. Proposed fix per site
1. **#10 PokemonPicker `UsedInfo`.** Replace `PickerSources.usage: UsageFile?` with a `BestUsage`-based source:
   - `PickerSources(doubles, usage: UsageFile?, best: BestUsage?, teams)`; at TeamEditorScreen.kt:130 pass `rememberBestUsage(data, doubles)` (cached only, no fetch; picker is passive).
   - `PickerSources.usageFormat` returns `best?.format ?: file format`. When `best.live`, `usageFormat.rankOnly == true`: `usageShares` has no shares, so the "Used" order sorts by `rank` (use `usageWeight`/rank) and shows no % column; copy: "Ranked by the live ladder."
   - `UsedInfo`: `if (best.live) { BestSourceLine(best) } else existing Smogon text via bestShortSource(best)`. `BestSourceLine` already renders credit + date + link (`liveHeaderLines`).
   - Pure helper for tests: `pickerUsedNote(b: BestUsage?, doubles: Boolean): UsedNote` returning `Live(lines)`, `File(text)`, `Sample`, `None`. Test: live -> credit exact + "updated 22 Dec 2026", non-live -> "Smogon, Nov 2026", sample -> "Sample".
2. **#11 brain labels.** Keep `short` ("Battle Data top 6") as a chip. Make `line` = `liveHeaderText(best.updated!!)` + format via `liveHeaderLines(updated, doubles)` so the exact credit shows wherever `BrainThreats.line` reaches a source row. Update the one test that pins the old string.
3. **#13 previews.** Build the fixture from a constant `PREVIEW_SMOGON_SOURCE` in a preview-only file, or leave. Zero user impact.
4. Nothing to change for (a) rows. Add one **guard test** (`SourceLabelsTest`): for each `bestSourceText/bestShortSource/foesLabel/foesSource/usageSourceLabel/metaSourceText(BestUsage)` with `live=true` assert result contains `BATTLE_DATA_CREDIT` (or `BATTLE_DATA_NAME` for the short forms) and does not contain "Smogon"; with `live=false` assert it contains the file label. Also a source-scan test over `src/main/res` and string literals is not needed; the guard above covers behaviour.
5. Credit rule preserved: exact "Battle data provided by Pokémon Champions Battle Data" + link https://championsbattledata.com/ stays via `liveHeaderText`/`LiveMetaHeader`/`SourceLine`. The widget (Part B) must follow the same rule.

---------------------------------------------------------------------
## Part B. "Meta now" widget with Jetpack Glance
---------------------------------------------------------------------

### B1. Build facts
- `gradle/libs.versions.toml`: AGP 9.5.3, Kotlin 2.5.0, composeBom 2026.12.00, activityCompose 1.13.0, lifecycle 2.11.1, coroutines 1.11.0, datastore 1.3.0.
- `app/build.gradle.kts`: compileSdk release(37, minor 1), minSdk 26, targetSdk 37, release `isMinifyEnabled = true` (build.gradle.kts:50), appVersionName "0.17.0".
- Maven metadata (curl, dl.google.com, lastUpdated 20260826): releases 1.0.0, 1.1.0, 1.1.1, **1.2.0**; latest overall 1.3.0-alpha02 (alpha, do not use).
- **Pick `androidx.glance:glance-appwidget:1.2.0`** (latest stable). POM/module of 1.2.0 requires: compose runtime 1.7.8, ui-graphics/ui-unit 1.6.0, ui-util 1.6.5, kotlin-stdlib 2.0.21, work-runtime-ktx 2.7.1, datastore 1.0.0, core-remoteviews 1.1.0, annotation 1.8.1. All are lower bounds, so Gradle resolves up to BOM 2026.12.00 / Kotlin 2.5.0 / datastore 1.3.0 with no conflict. It pulls WorkManager 2.7.1 transitively (Glance uses it internally for sessions); the app has no WorkManager of its own, so no clash. minSdk 26 is above Glance's 23.
- I did not run a Gradle build (read-only). Risk: Glance 1.2.0 was compiled against Kotlin 2.0/Compose 1.7; Kotlin 2.5 reads older metadata fine, and the Compose compiler plugin matches Kotlin 2.5.0 via `kotlin-compose`. Verify with `./gradlew :app:assembleDebug :app:minifyReleaseWithR8` first thing.

**Exactly what to add**
```toml
# gradle/libs.versions.toml
[versions]
glance = "1.2.0"
[libraries]
glance-appwidget = { group = "androidx.glance", name = "glance-appwidget", version.ref = "glance" }
```
```kotlin
// app/build.gradle.kts dependencies { }
implementation(libs.glance.appwidget)
```
No `glance-material3` (not needed; we use our own palette, saves size). No new permission (ManifestPermissionsTest stays green; it only lists `uses-permission`). Update notices: add "AndroidX Glance, Apache 2.0" to `assets/licenses/notices.json` / the notices list (owner approved ~1 MB). R8: Glance ships consumer rules; check the release build once.

### B2. Widget content ("Meta now")
- Header row: "Wardeko · Meta now" (small), format chip "Doubles"/"Singles" (from `container.preferences.format`, default DOUBLES), and the regulation e.g. "Reg M-D". Regulation comes from `GameData.regulation` (GameData.kt:30, `data.regulation`), NOT from the live feed: live data has no regulation (Q16), so keep it as its own header chip, never inside the credit line.
- Body: top 5 by live rank: `#1 [sprite] Name` (rank-only data, no % shown, same as Home's `LIVE_TOP_TITLE` "Top of the ladder" card).
- Footer, two lines, small: "updated 22 Dec 2026" (via `dateText`) and the credit "Battle data provided by Pokémon Champions Battle Data". The footer credit is tappable: `actionStartActivity(Intent(ACTION_VIEW, BATTLE_DATA_SITE))` (the link requirement). That is why the minimum size is 3 cells wide, not 2x2: the exact credit does not fit a 2-cell widget legibly.
- Taps: row -> opens `Routes.pokemon(id)`; header/background -> Meta tab (`Routes.META`); credit -> championsbattledata.com.
- Empty/stale states (no network yet, live data older than 7 days = `usableAt` false, game data not loaded): "Open Wardeko to load the ladder" with background tap -> Meta. No Smogon fallback in the widget (owner: Smogon is a whole-list fallback only; the widget is live-only so there is nothing to mislabel). If you want Smogon fallback later, use `liveHeaderText`-style `sourceLabel(false, …)`.

### B3. Where the data comes from, and threading
- Ladder: `MetaRepository.liveNow(doubles): LiveRankings?` (MetaRepository.kt:187) returns `LiveRankings(format: UsageFormat, updated "2026-12-22", builtAt)` held in memory (`liveRankings` StateFlow, :140). `UsageFormat.pokemon` sorted by `rank`. Home's top list is `usageRows(liveFormat, data).take(MAX_HOME_MOVERS)` (HomeLogic.kt:217, MetaLogic.kt:54).
- Disk cache (survives process death): `BattleDataSource` (`noBackupFilesDir/battle-data/rankings-<format>.json` + `.time`). `refreshLive(doubles)` (MetaRepository.kt:163) uses `source.liveRankings(doubles)`: answers from cache if under a day old, else fetches, honours the 1h->1d back-off, refuses data older than 7 days. Never throws except cancellation. It runs `withContext(Dispatchers.IO)` so it is off-main safe.
- Container: `(context.applicationContext as PokiHelpApp).container` (PokiHelpApp.kt:17-26; `AppContainer` has `meta`, `preferences`, `repository.data`, `spriteStore`, `appScope`). A widget receiver runs in the app process, so `Application.onCreate` has built the container. Waking it from a receiver is cheap: sprite download waits on `appOpen` (AppContainer.kt:89-90 "a receiver waking the process fetches nothing"), `meta.load()` runs on IO.
- So `provideGlance` (already off the main thread, suspend) does:
  1. `val c = container; val doubles = c.preferences.format.first() == BattleFormat.DOUBLES`
  2. `val data = withTimeoutOrNull(10.seconds) { c.repository.data.filterNotNull().first() }`
  3. `c.meta.liveNow(doubles) ?: run { c.meta.refreshLive(doubles); c.meta.liveNow(doubles) }` (cache answers without a request when <1 day old, so a widget refresh never causes extra traffic beyond the app's own once-a-day limit).
  4. Build `WidgetState` with the pure function below; decode sprites on `Dispatchers.IO`.
- **Important finding: there is no background daily refresh.** `refreshOnForeground` (AppContainer.kt:121-125, MetaRepository.kt:304) only runs when the app is on screen or the format toggles. There is no WorkManager job. So "after the daily refresh completes, updateAll" must hook `refreshLive`'s success, and the widget must be able to refresh itself.

### B4. Refresh plan
1. **After a successful `refreshLive`** in AppContainer init (line 124): `refreshOnForeground(appOpen, doubles) { if (meta.refreshLive(it)) MetaWidget().updateAll(context) }` (guard with `runCatching`, and skip when no widget is placed: `GlanceAppWidgetManager(context).getGlanceIds(MetaWidget::class.java).isNotEmpty()` so users without the widget pay nothing).
2. **On format toggle** it already re-enters that same collect (the lambda runs for the new format), so the widget updates for free.
3. **`updatePeriodMillis="86400000"`** in the appwidget-info (once a day, system floor is 30 min, and the platform may defer it). `onUpdate` -> Glance `provideGlance` -> step 3 above refreshes from the one-day cache, so the widget fetches itself at most once a day even when the app is never opened. This is the only background path; Doze/standby may delay it, which the stale label covers.
4. **On boot / package replaced:** AppWidgetProvider already gets `onUpdate` after boot; no extra receiver.
5. No WorkManager periodic job in v1 (avoids a new background-work policy and battery debate). Revisit if the daily `updatePeriodMillis` proves too lazy.

### B5. Sprites
- Files: `SpriteStore.file(SpriteSet.Gen5, species.spriteId)` (core/data/sprites/SpriteStore.kt:52), PNG under `noBackupFilesDir/sprites/gen5/<id>.png`. `Gen5` is the pixel set and exists for every form; may be missing before the first download completes (Download is automatic from first app open).
- Glance: `Image(provider = ImageProvider(bitmap), contentDescription = name)`. Decode off-main with `BitmapFactory.decodeFile`, crop the transparent border, scale **by an integer factor with `Bitmap.createScaledBitmap(src, w*k, h*k, filter = false)`** so pixels stay square, target about 40 dp (the Home rows use 40). RemoteViews ships bitmaps through binder: 5 bitmaps of about 100x100 px is about 200 KB, far under the 1 MB / widget-memory limit; do not use the ani GIFs or HOME renders.
- Missing file -> drawable placeholder (a small ink square) `R.drawable.widget_sprite_missing`; never block the widget on a sprite.
- Glance cannot do Coil; Coil's `SpriteFileMapper` is irrelevant here, read the file directly.

### B6. Design limits and style
- Glance renders to RemoteViews: **no custom fonts** (the app's pixel font and Inter are unavailable; use the system default `FontFamily` sans, `FontWeight.Bold` for names, 12-14 sp), no custom shapes/clip, no blur, no animation. Allowed: rounded `cornerRadius` (API 31+, else squares), solid colours, image backgrounds, 9-patch-like XML drawables.
- Pixel feel without fonts: square corners with a 2 dp ink border via an XML shape drawable `widget_bg.xml` (`<shape>` rectangle, `<stroke>`, parchment `<solid>`) applied with `GlanceModifier.background(ImageProvider(R.drawable.widget_bg))`; `drawable-night/widget_bg.xml` for dark. Pixel sprites supply the character.
- Colours from the app palette (core/designsystem/Color.kt), light and dark through `ColorProvider(day = …, night = …)`:
  - bg: light `0xFFFBF6EA` / dark `0xFF0C0D26`
  - raised row: light `0xFFE8DCC2` (surfaceContainerHigh) / dark `0xFF282D58`
  - text: light `0xFF2A1F35` / dark `0xFFF6EEDA`; muted: light `0xFF5A4C62` / dark `0xFFCACDEB`
  - accent (rank number, format chip): light `0xFF8F4400` / dark `0xFFFFC83D`
  Keep them as `Color` constants in `widget/WidgetColors.kt` that reference the same hex values (copying is acceptable; do not import `MaterialTheme` into Glance).
- Contrast: all pairs above are already the app's AA pairs. Respect font scale: Glance text is in sp; keep names `maxLines = 1`, truncation ok.
- Sizes: `SizeMode.Responsive(setOf(DpSize(180.dp, 110.dp), DpSize(250.dp, 180.dp)))`.
  - 3x2 (180x110): header + top 3 rows (sprite 28 dp) + 2-line footer (credit 9-10 sp).
  - 4x3 (250x180): top 5 rows (sprite 32 dp) + footer.
  - Do **not** offer 2x2: the required exact credit would be cropped. `minWidth="180dp" minHeight="110dp" targetCellWidth="3" targetCellHeight="2"` (API 31 attributes, fall back to dp on 26-30), `resizeMode="horizontal|vertical"`, `maxResizeWidth/Height` unset.
- Tap targets >= 48 dp rows in the 4x3 size; in 3x2 rows are 36 dp, accept (launcher widgets are not subject to the same min; still keep a full-row clickable).
- TalkBack: each row `contentDescription = "Rank 1, Sneasler. Opens its page"` (reuse `UsageRow.spoken` text minus percent).
- Dark mode follows the system (`night` colours), not the in-app theme, as widgets cannot read app DataStore synchronously. State this in release notes.

### B7. Concrete files (new unless stated)
```
gradle/libs.versions.toml                              (edit: glance version + library)
app/build.gradle.kts                                   (edit: implementation(libs.glance.appwidget))
app/src/main/AndroidManifest.xml                       (edit: receiver below)
app/src/main/java/app/pokihelp/widget/MetaWidget.kt            GlanceAppWidget, provideGlance, Content
app/src/main/java/app/pokihelp/widget/MetaWidgetReceiver.kt    GlanceAppWidgetReceiver (glanceAppWidget = MetaWidget())
app/src/main/java/app/pokihelp/widget/WidgetLogic.kt           pure, unit-tested (below)
app/src/main/java/app/pokihelp/widget/WidgetSprites.kt         decode + integer upscale + LruCache by id (IO)
app/src/main/java/app/pokihelp/widget/WidgetColors.kt          ColorProvider day/night constants
app/src/main/java/app/pokihelp/widget/WidgetLinks.kt           intent builders + parse (pure parse unit-tested)
app/src/main/java/app/pokihelp/AppContainer.kt                 (edit: updateAll after refreshLive success)
app/src/main/java/app/pokihelp/MainActivity.kt                 (edit: route app.pokihelp.action.POKEMON + extra "species"; META action)
app/src/main/java/app/pokihelp/ui/Shortcuts.kt                 (edit or sibling WidgetLink: Shortcut enum has no id payload)
app/src/main/res/xml/meta_widget_info.xml
app/src/main/res/layout/widget_meta_preview.xml                (previewLayout, API 31+; also loading layout)
app/src/main/res/drawable/widget_bg.xml, drawable-night/widget_bg.xml, widget_row_bg.xml(+night), widget_sprite_missing.xml, widget_preview.xml (previewImage, API < 31)
app/src/main/res/values/strings.xml                            (edit: widget_label, widget_description, widget_empty, widget_updated, widget_cd_row)
app/src/test/java/app/pokihelp/widget/WidgetLogicTest.kt
app/src/test/java/app/pokihelp/widget/WidgetLinksTest.kt
assets/licenses/notices.json                                   (edit: add AndroidX Glance, Apache 2.0)
```
**Manifest**
```xml
<receiver android:name=".widget.MetaWidgetReceiver" android:exported="true" android:label="@string/widget_label">
    <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
    <meta-data android:name="android.appwidget.provider" android:resource="@xml/meta_widget_info" />
</receiver>
```
**xml/meta_widget_info.xml**
```xml
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:minWidth="180dp" android:minHeight="110dp"
    android:targetCellWidth="3" android:targetCellHeight="2"
    android:minResizeWidth="180dp" android:minResizeHeight="110dp"
    android:resizeMode="horizontal|vertical"
    android:updatePeriodMillis="86400000"
    android:initialLayout="@layout/widget_meta_preview"
    android:previewLayout="@layout/widget_meta_preview"
    android:previewImage="@drawable/widget_preview"
    android:description="@string/widget_description"
    android:widgetCategory="home_screen" />
```
`targetCell*` and `previewLayout` need API 31; they are ignored below, which is fine since `minWidth/minHeight` stay. `initialLayout` is the loading layout that Glance replaces.

**Click wiring.** Row: `GlanceModifier.clickable(actionStartActivity(WidgetLinks.pokemon(context, id)))`; background: `actionStartActivity(WidgetLinks.meta(context))`; credit: `actionStartActivity(Intent(ACTION_VIEW, Uri.parse(BATTLE_DATA_SITE)))`. Intents are explicit (`setClass(MainActivity)`), actions `app.pokihelp.action.POKEMON` (extra `species` validated with the same `[a-z0-9-]` regex as `SHOWDOWN_ID`/`isSafeSpriteId`) and `app.pokihelp.action.META`. Handle in `onNewIntent` and first `onCreate`, like the shortcuts (MainActivity.kt:18-33) and navigate with `Routes.pokemon(id)` / `goTop(Routes.META)`. `Shortcut.fromLaunch` ignores `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY` replays; do the same so Recents does not re-open the Pokémon. Reject unknown ids (not in `data.speciesById`) by opening Meta.

### B8. Pure, unit-testable logic (WidgetLogic.kt)
```kotlin
data class WidgetRow(val rank: Int, val id: String, val name: String, val spriteId: String)

/** Top [max] of [ladder] by rank (ties by id), only species the game data knows; at most [max] rows, no duplicates. */
fun widgetRows(ladder: UsageFormat, species: (String) -> Species?, max: Int): List<WidgetRow>
// = usageRows(ladder, data).take(max) mapped; accept a lookup lambda so tests need no GameData.

sealed interface WidgetBody { data class Ranked(rows: List<WidgetRow>): WidgetBody; object Empty: WidgetBody }

data class WidgetState(val format: String /* "Doubles"|"Singles" */, val regulation: String?, val body: WidgetBody,
                       val updatedLabel: String?, val stale: Boolean)

/** "updated 22 Dec 2026" always; plus " · 3 days old" from 2 days; null for no date. Uses dateText. [today] injected. */
fun widgetUpdatedLabel(updated: String?, today: LocalDate): String?
/** True from 2 whole days old (the app refreshes once a day), so the widget can dim the date. */
fun widgetIsStale(updated: String?, today: LocalDate): Boolean

fun widgetState(live: LiveRankings?, doubles: Boolean, regulation: String?, species: (String) -> Species?, today: LocalDate, max: Int): WidgetState
/** Rows shown by size: 3 for the 180x110 size, 5 for 250x180: fun rowsFor(height: Dp): Int. */
fun widgetRowCount(heightDp: Float): Int
```
Tests (JUnit4, no Robolectric): order by rank then id; unknown species skipped; `max` larger than list; duplicates; empty ladder -> `Empty`; `live == null` -> `Empty`; label "updated 22 Dec 2026" for fresh, "· 3 days old" and `stale = true` at +3 days, ISO timestamp input ("2026-12-22T09:45:36Z"), malformed date -> returned as is via `dateText`; format string; `widgetRowCount` thresholds; the credit constant is exactly `BATTLE_DATA_CREDIT` (guards the exact wording against edits); `WidgetLinks.parseSpecies` accepts "garchomp", "urshifu-rapid-strike", rejects "../x", "", upper-case junk.
Compose rendering is not unit-tested (no Glance testing lib; `glance-appwidget-testing` is optional and needs instrumentation); verify by placing the widget on an emulator and screenshots in light/dark/3x2/4x3.

### B9. Risks (ordered)
1. **No background refresh exists and Doze can delay `updatePeriodMillis`.** A user who never opens the app may see the ladder up to 7 days old, and then the widget goes empty (`usableAt`). Mitigation: the stale label and empty state; optional later WorkManager periodic job.
2. **Cold process from a widget tap or update:** `AppContainer` init starts `meta.load()` and `checkForUpdate()` on IO. It has to be fast and must not fetch sprites (already true). `provideGlance` must time out (10 s) and render the empty state rather than hang. Memory spikes from RemoteViews bitmaps: cap 5 bitmaps, integer scale only.
3. **Regulation shown without being in the live feed:** `GameData.regulation` is the current regulation of the bundled/updated game data; it can lag a season change, and Q16 says never attach a regulation to the live credit. Keep it as a separate header chip and say "Reg M-D" only from `data.regulation`.
4. **Glance 1.2.0 with Kotlin 2.5 / AGP 9.5.3 / R8 unverified here** (no Gradle run). First task: add the dependency and run `assembleDebug` + a release R8 build before writing UI.
5. **Credit and link in a tiny widget:** exact wording at 3x2 is 2 lines of about 10 sp. Do not abbreviate; if it does not fit at large font scale, give the footer 3 lines and drop to 3 rows.
6. **Click routing:** a new intent action in a singleTask activity; make sure Recents replay does not re-navigate and that an unknown species id opens Meta instead of crashing.
7. Play Protect/permissions: no new permission, no install flow; ManifestPermissionsTest untouched.

### B10. Order of work (small PRs)
1. Part A fixes #10, #11 + `SourceLabelsTest` (independent of widget).
2. Dependency + empty `MetaWidget` + receiver + manifest + info xml; build debug/release.
3. `WidgetLogic` + tests (TDD), `WidgetLinks` + MainActivity routing + tests.
4. UI (3x2, 4x3), sprites, colours, previews, strings; emulator screenshots light/dark.
5. Hook `updateAll` after `refreshLive`; notices entry; release note.
