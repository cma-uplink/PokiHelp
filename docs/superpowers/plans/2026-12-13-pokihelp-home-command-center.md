# Home "Command Center" Revamp Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace Home's sample and placeholder cards with a battle-prep command center built only from real data (regulation strip, continue-last-calc, quick tools, teams row, recent and favourite Pokémon, compact quiz), add a Type chart screen, and tighten layout across every screen with one shared `SectionHeader` and token-based spacing.

**Architecture:** Two new DataStore keys in `Preferences` (recent ids, last calc JSON). `CalcInputs`/`Side`/`Field` become `@Serializable`; `feature/calc/LastCalc.kt` encodes and validates the snapshot, `CalcViewModel` restores it on creation and saves edits (debounced). `DetailViewModel` writes the opened id to recents. `HomeViewModel` maps recents, favourites and the last calc (through the existing `buildState` damage path) into `HomeUiState`. The Type chart is a stateless pure-logic file plus a screen holding `rememberSaveable` selection. Layout rules land as `SectionHeader` and `screenPadding()` in the design system, applied per file.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3 + the in-house pixel design system), Navigation Compose, DataStore Preferences, kotlinx.serialization, kotlinx.coroutines + kotlinx-coroutines-test, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-13-pokihelp-home-command-center-design.md` (binding; read it before any task).

## Global Constraints

- Visual redesign rules of the 14-bit restyle: no rounded corners, no blurred elevation (PixelShapes only); pixel art scales by whole numbers with `FilterQuality.None`.
- No Hilt, no Room, no dynamic color. No new dependencies (kotlinx.serialization and DataStore are already in).
- Accessibility: AA contrast, 48dp touch targets, body text >= 14sp, icon + word for every status, `contentDescription` on icon-only buttons, reduced-motion version of every animation.
- Responsive + safe area: every screen respects gesture, 3-button and cutout insets via WindowInsets and adapts to every width class (`LocalWidthClass`: Compact < 600dp, Medium 600-839dp, Expanded >= 840dp).
- Professional, compact look: no oversized chrome, no mid-word breaks, no truncated status words, no pills, checked at 320dp width with font scale 1.3 and at 411dp with font scale 1.0. Silkscreen chrome is already clamped to 1.15x by `withChromeScale`; body text scales fully.
- Sample data keeps a visible "Sample" label (none remains on Home after this change).
- Spacing comes from `Spacing` tokens (`core/designsystem/Tokens.kt`: xs 4, sm 8, md 12, lg 16, xl 24) wherever a token exists; card-to-card vertical gap is `Spacing.md`; no block wider than `MaxContentWidth`.
- Build and test (Git Bash, repository root): `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`. Single test classes: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "<fully.qualified.Class>"`. All existing tests must keep passing.
- Commit messages are plain English and end with the line `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

All source paths below are under `app/src/main/java/app/pokihelp/`; test paths under `app/src/test/java/app/pokihelp/`.

## File Structure

| File | Change | Responsibility |
|---|---|---|
| `core/data/Preferences.kt` | Modify | `recent_species` + `last_calc` keys, `pushRecent` |
| `core/domain/damage/Damage.kt` | Modify | `Field` becomes `@Serializable` |
| `feature/calc/CalcLogic.kt` | Modify | `Side`, `CalcInputs` become `@Serializable` |
| `feature/calc/LastCalc.kt` | Create | `encodeLastCalc`, `decodeLastCalc` (validation, never throws) |
| `feature/calc/CalcViewModel.kt` | Modify | restore on creation, debounced save |
| `feature/calc/CalcScreen.kt` | Modify | wire prefs into the VM; layout tokens |
| `feature/dex/DetailViewModel.kt`, `DetailScreen.kt` | Modify | write recent on open; layout tokens |
| `core/designsystem/components/SectionHeader.kt` | Create | shared screen section header |
| `core/designsystem/WidthClass.kt` | Modify | `screenPadding()` |
| `core/designsystem/components/WeaknessGroup.kt` | Modify | optional `word` parameter |
| `feature/typechart/TypeChartLogic.kt` | Create | selection rules + grouping (pure) |
| `feature/typechart/TypeChartScreen.kt` | Create | Type chart UI |
| `feature/home/HomeViewModel.kt` | Modify | recents, favourites, last calc summary, all teams; meta removed |
| `feature/home/HomeCards.kt` | Modify | new cards; Meta/Learn/Tournament removed |
| `feature/home/HomeScreen.kt` | Modify | new layout + callbacks |
| `ui/PokiHelpAppUi.kt` | Modify | `Routes.TYPE_CHART`, Home callbacks |
| Settings, Regulation, Speed, Teams, Team editor, Dex, Detail tabs, Calc item strip, Meta placeholder | Modify | layout sweep (Task 4) |

Task order note: the shared `SectionHeader` and `screenPadding()` (Task 4) come before the Type chart and Home UI tasks because both are built with them.

---

### Task 1: Preferences: recent Pokémon and last calc keys

**Files:**
- Modify: `core/data/Preferences.kt`
- Test (create): `core/data/PreferencesHomeTest.kt`

**Global Constraints (restated):** PixelShapes only, no rounded corners or blurred elevation; 48dp touch targets; body >= 14sp; icon + word for every status; `contentDescription` on icon-only controls; reduced-motion path for every animation; WindowInsets/safe area; adapts to Compact/Medium/Expanded; compact look at 320dp/1.3 and 411dp/1.0; no new dependencies; no Hilt, Room or dynamic color. (This task has no UI.)

**Interfaces:**
- Consumes: nothing new.
- Produces (used by Tasks 2, 3, 6, 7):
  - `fun pushRecent(list: List<String>, id: String, cap: Int = 10): List<String>` (top level, package `app.pokihelp.core.data`)
  - `Preferences.recentSpecies: Flow<List<String>>`
  - `suspend fun Preferences.addRecent(id: String)`
  - `Preferences.lastCalc: Flow<String?>`
  - `suspend fun Preferences.setLastCalc(json: String)`

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/core/data/PreferencesHomeTest.kt`:

```kotlin
package app.pokihelp.core.data

import app.pokihelp.MemoryPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferencesHomeTest {
    @Test fun pushRecentPutsNewestFirstWithoutDuplicates() {
        assertEquals(listOf("x"), pushRecent(emptyList(), "x"))
        assertEquals(listOf("b", "a"), pushRecent(listOf("a"), "b"))
        assertEquals(listOf("a", "b"), pushRecent(listOf("b", "a"), "a"))
    }

    @Test fun pushRecentCapsTheList() {
        val ten = (1..10).map { "s$it" }
        assertEquals(listOf("new") + ten.take(9), pushRecent(ten, "new"))
        assertEquals(listOf("d", "a", "b"), pushRecent(listOf("a", "b", "c"), "d", cap = 3))
    }

    @Test fun recentsPersistNewestFirst() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertEquals(emptyList<String>(), p.recentSpecies.first())
        p.addRecent("garchomp")
        p.addRecent("incineroar")
        p.addRecent("garchomp")
        assertEquals(listOf("garchomp", "incineroar"), p.recentSpecies.first())
    }

    @Test fun lastCalcStartsEmptyAndPersists() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertNull(p.lastCalc.first())
        p.setLastCalc("{\"a\":1}")
        assertEquals("{\"a\":1}", p.lastCalc.first())
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.PreferencesHomeTest"`
Expected: compilation FAIL, "Unresolved reference: pushRecent" / "recentSpecies".

- [ ] **Step 3: Write minimal implementation**

In `core/data/Preferences.kt`, inside `class Preferences`, after `private val favoritesKey = ...` add:

```kotlin
    private val recentKey = stringPreferencesKey("recent_species")
    private val lastCalcKey = stringPreferencesKey("last_calc")
```

After `val favoriteSpecies ...` add:

```kotlin
    /** Recently opened Pokémon ids (form included), most recent first, at most 10. */
    val recentSpecies: Flow<List<String>> = store.data.map { splitIds(it[recentKey]) }

    /** The last damage calc as JSON (see feature/calc/LastCalc.kt); null when none was saved. */
    val lastCalc: Flow<String?> = store.data.map { it[lastCalcKey] }
```

After `suspend fun setFavorite(...)` add:

```kotlin
    suspend fun addRecent(id: String) {
        store.edit { p -> p[recentKey] = pushRecent(splitIds(p[recentKey]), id).joinToString(",") }
    }

    suspend fun setLastCalc(json: String) { store.edit { it[lastCalcKey] = json } }
```

At the bottom of the file (top level, outside the class) add:

```kotlin
/** [id] first, any older copy of it removed, at most [cap] ids. */
fun pushRecent(list: List<String>, id: String, cap: Int = 10): List<String> =
    (listOf(id) + list.filter { it != id }).take(cap)

// Showdown ids are lower-case letters and digits, so a comma can't occur inside one.
private fun splitIds(raw: String?): List<String> = raw?.split(',')?.filter { it.isNotEmpty() }.orEmpty()
```

- [ ] **Step 4: Run test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.core.data.PreferencesHomeTest"`
Expected: PASS (4 tests).

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/data/Preferences.kt app/src/test/java/app/pokihelp/core/data/PreferencesHomeTest.kt
git commit -m "Store recently opened Pokémon and the last calc in preferences" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: Calc saves and restores the last calc

**Files:**
- Modify: `core/domain/damage/Damage.kt` (annotate `Field`)
- Modify: `feature/calc/CalcLogic.kt` (annotate `Side`, `CalcInputs`)
- Create: `feature/calc/LastCalc.kt`
- Modify: `feature/calc/CalcViewModel.kt`
- Modify: `feature/calc/CalcScreen.kt:52` (VM factory)
- Test (create): `feature/calc/LastCalcTest.kt`
- Test (modify): `feature/calc/CalcViewModelTest.kt`

**Global Constraints (restated):** PixelShapes only, no rounded corners or blurred elevation; 48dp touch targets; body >= 14sp; icon + word for every status; `contentDescription` on icon-only controls; reduced-motion path for every animation; WindowInsets/safe area; adapts to Compact/Medium/Expanded; compact look at 320dp/1.3 and 411dp/1.0; no new dependencies; no Hilt, Room or dynamic color. Bad or stale saved JSON must never crash (spec §4).

**Interfaces:**
- Consumes (Task 1): `Preferences.lastCalc: Flow<String?>`, `Preferences.setLastCalc(json: String)`.
- Produces (used by Task 6):
  - `fun encodeLastCalc(inputs: CalcInputs): String`
  - `fun decodeLastCalc(json: String?, data: GameData): CalcInputs?` (null = start from defaults; never throws)
  - `CalcViewModel(data: GameData, format: Flow<BattleFormat>, savedCalc: Flow<String?> = flowOf(null), saveCalc: suspend (String) -> Unit = {})`
  - Existing, unchanged: `buildState(inputs, data)`, `formatRange(min, max)`, `defaultInputs(data)`, `swapSides(inputs)`.

- [ ] **Step 1: Write the failing tests**

Create `app/src/test/java/app/pokihelp/feature/calc/LastCalcTest.kt`:

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LastCalcTest {
    private val data = RealData.data
    private val base = defaultInputs(data)
    private fun roundTrip(i: CalcInputs) = decodeLastCalc(encodeLastCalc(i), data)

    @Test fun roundTripKeepsEveryInput() {
        val i = base.copy(
            attacker = base.attacker.copy(boost = 2, burned = true),
            field = Field(doubles = false, weather = Weather.RAIN, reflect = true),
            tailwind = true,
        )
        assertEquals(i, roundTrip(i))
        assertEquals(base, roundTrip(base))
    }

    @Test fun missingOrBrokenJsonIsNull() {
        assertNull(decodeLastCalc(null, data))
        assertNull(decodeLastCalc("{not json", data))
        assertNull(decodeLastCalc("[]", data))
        assertNull(decodeLastCalc("{}", data))
    }

    @Test fun staleIdsAreNull() {
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(speciesId = "missingno"))))
        assertNull(roundTrip(base.copy(defender = base.defender.copy(speciesId = "missingno"))))
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(moveId = "notamove"))))
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(moveId = null))))
        assertNull(roundTrip(base.copy(defender = base.defender.copy(moveId = "notamove")))) // a swap would make it the attacker's move
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(item = "notanitem"))))
    }

    @Test fun spOutsideTheRulesIsNull() {
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(sp = Stats(99, 0, 0, 0, 0, 0)))))
    }
}
```

Append to `app/src/test/java/app/pokihelp/feature/calc/CalcViewModelTest.kt` (inside the class, before the final `}`), and add imports `kotlinx.coroutines.test.advanceTimeBy`, `kotlinx.coroutines.flow.flow`, `java.io.IOException`:

```kotlin
    @Test fun restoresTheSavedCalc() = runTest(dispatcher) {
        val saved = swapSides(defaultInputs(data))
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), flowOf(encodeLastCalc(saved)))
        runCurrent()
        assertEquals(saved, vm.state.value!!.inputs)
    }

    @Test fun restoreFollowsTheCurrentFormat() = runTest(dispatcher) {
        val saved = defaultInputs(data) // saved in Doubles
        val vm = CalcViewModel(data, flowOf(BattleFormat.SINGLES), flowOf(encodeLastCalc(saved)))
        runCurrent()
        assertFalse(vm.state.value!!.inputs.field.doubles)
        assertEquals(saved.attacker, vm.state.value!!.inputs.attacker)
    }

    @Test fun staleOrUnreadableSavedCalcStartsFromDefaults() = runTest(dispatcher) {
        val stale = defaultInputs(data).let { it.copy(attacker = it.attacker.copy(speciesId = "missingno")) }
        for (saved in listOf(flowOf(encodeLastCalc(stale)), flowOf("{oops"), flow<String?> { throw IOException("read failed") })) {
            val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), saved)
            runCurrent()
            assertEquals(defaultInputs(data), vm.state.value!!.inputs)
        }
    }

    @Test fun savesEditsAfterAPauseButNotTheOpeningState() = runTest(dispatcher) {
        val saved = mutableListOf<String>()
        val vm = CalcViewModel(data, flowOf(BattleFormat.DOUBLES), flowOf(null)) { saved += it }
        runCurrent()
        advanceTimeBy(1_000); runCurrent()
        assertTrue(saved.isEmpty()) // opening the calc is not an edit
        vm.onBoost(1); runCurrent()
        advanceTimeBy(400); runCurrent()
        vm.onBoost(1); runCurrent()
        advanceTimeBy(400); runCurrent()
        assertTrue(saved.isEmpty()) // still editing
        advanceTimeBy(200); runCurrent()
        assertEquals(1, saved.size)
        assertEquals(vm.state.value!!.inputs, decodeLastCalc(saved.single(), data))
    }
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*"`
Expected: compilation FAIL, "Unresolved reference: encodeLastCalc".

- [ ] **Step 3: Make the inputs serializable**

`core/domain/damage/Damage.kt`: add `import kotlinx.serialization.Serializable` and put `@Serializable` on the line above `data class Field(`.

`feature/calc/CalcLogic.kt`: add `import kotlinx.serialization.Serializable`; put `@Serializable` above `data class Side(` and above `data class CalcInputs(`. (`Stats` is already `@Serializable`; the enums `Nature`, `Weather`, `Terrain` serialize by name with no annotation, exactly as `TeamSlot.nature` does today.)

- [ ] **Step 4: Create `feature/calc/LastCalc.kt`**

```kotlin
package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import kotlinx.serialization.json.Json

// Own Json, as TeamsStore: defaults are written so a later change of a default never changes what a saved calc means.
private val lastCalcJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun encodeLastCalc(inputs: CalcInputs): String = lastCalcJson.encodeToString(CalcInputs.serializer(), inputs)

/**
 * The saved calc, or null when there is none, it can't be read, or it names a species, move or item the current data no
 * longer has (data updates over the air). Null means "start from the defaults"; this never throws.
 */
fun decodeLastCalc(json: String?, data: GameData): CalcInputs? {
    val inputs = json?.let { runCatching { lastCalcJson.decodeFromString(CalcInputs.serializer(), it) }.getOrNull() } ?: return null
    val idsKnown = inputs.attacker.moveId != null && listOf(inputs.attacker, inputs.defender).all { s ->
        s.speciesId in data.speciesById &&
            (s.moveId == null || s.moveId in data.movesById) &&
            (s.item == null || s.item in data.itemsById)
    }
    // buildState also rejects what an id check can't see, such as SP outside the current rules.
    return inputs.takeIf { idsKnown && runCatching { buildState(it, data) }.isSuccess }
}
```

- [ ] **Step 5: Restore and save in `CalcViewModel`**

Replace the class header and `init` block in `feature/calc/CalcViewModel.kt` (lines 35-52) with:

```kotlin
private const val SAVE_DEBOUNCE_MS = 500L

@OptIn(FlowPreview::class)
class CalcViewModel(
    private val data: GameData,
    format: Flow<BattleFormat>,
    savedCalc: Flow<String?> = flowOf(null),
    private val saveCalc: suspend (String) -> Unit = {},
) : ViewModel(), CalcActions {
    private val roster = calcRoster(data)
    private val attackers = attackerRoster(data, roster)
    private val _state = MutableStateFlow<CalcUiState?>(null)

    /** Null until the saved format is read, so a Singles user never sees a Doubles result first. */
    val state: StateFlow<CalcUiState?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            // Read once, before the first state, so a restored calc never flashes the defaults first.
            val restored = decodeLastCalc(savedCalc.catch { emit(null) }.firstOrNull(), data)
            // Doubles/Singles is app-wide (top bar); it decides spread damage and Reflect's strength. The first value seeds the state.
            format.collect { f ->
                val doubles = f == BattleFormat.DOUBLES
                _state.update { s ->
                    val i = s?.inputs ?: restored ?: defaultInputs(data)
                    build(i.copy(field = i.field.copy(doubles = doubles)))
                }
            }
        }
        // The opening state (restored or default) is not an edit, so it is skipped; Home then shows "Start a damage calc".
        _state.filterNotNull().map { it.inputs }.distinctUntilChanged().drop(1).debounce(SAVE_DEBOUNCE_MS)
            .onEach { i ->
                try { saveCalc(encodeLastCalc(i)) } catch (e: IOException) { /* only Home's shortcut is lost */ }
            }
            .launchIn(viewModelScope)
    }
```

Keep every method below `init` unchanged. Imports to add: `kotlinx.coroutines.FlowPreview`, `kotlinx.coroutines.flow.catch`, `kotlinx.coroutines.flow.debounce`, `kotlinx.coroutines.flow.distinctUntilChanged`, `kotlinx.coroutines.flow.drop`, `kotlinx.coroutines.flow.filterNotNull`, `kotlinx.coroutines.flow.firstOrNull`, `kotlinx.coroutines.flow.flowOf`, `kotlinx.coroutines.flow.map`, `kotlinx.coroutines.launch`, `java.io.IOException`.

- [ ] **Step 6: Wire preferences into the screen**

`feature/calc/CalcScreen.kt` line 52, replace:

```kotlin
        factory = viewModelFactory { initializer { CalcViewModel(data, container.preferences.format) } },
```

with:

```kotlin
        factory = viewModelFactory {
            initializer { CalcViewModel(data, container.preferences.format, container.preferences.lastCalc, container.preferences::setLastCalc) }
        },
```

- [ ] **Step 7: Run tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.calc.*"`
Expected: PASS, including every existing `CalcViewModelTest` case (default arguments keep `CalcViewModel(data, flowOf(...))` working).

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/domain/damage/Damage.kt app/src/main/java/app/pokihelp/feature/calc/ app/src/test/java/app/pokihelp/feature/calc/
git commit -m "Calc restores the last calc on open and saves edits after a short pause" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: Detail writes the opened Pokémon to recents

**Files:**
- Modify: `feature/dex/DetailViewModel.kt:33-48`
- Modify: `feature/dex/DetailScreen.kt:89` (VM factory)
- Test (modify): `feature/dex/DetailViewModelTest.kt`

**Global Constraints (restated):** PixelShapes only, no rounded corners or blurred elevation; 48dp touch targets; body >= 14sp; icon + word for every status; `contentDescription` on icon-only controls; reduced-motion path for every animation; WindowInsets/safe area; adapts to Compact/Medium/Expanded; compact look at 320dp/1.3 and 411dp/1.0; no new dependencies; no Hilt, Room or dynamic color. (No UI change.)

**Interfaces:**
- Consumes (Task 1): `suspend fun Preferences.addRecent(id: String)`.
- Produces: `DetailViewModel(data, speciesId, samples, favorites, setFavorite, addRecent: suspend (String) -> Unit = {})`.

- [ ] **Step 1: Write the failing test**

Append inside `DetailViewModelTest` (imports `runCurrent`/`runTest` already exist):

```kotlin
    @Test fun openingWritesTheOpenedIdToRecents() = runTest(dispatcher) {
        val opened = mutableListOf<String>()
        DetailViewModel(data, "garchompmega", samples, favorites, { _, _ -> }, addRecent = { opened += it })
        runCurrent()
        assertEquals(listOf("garchompmega"), opened) // the id as opened, form included
    }
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.dex.DetailViewModelTest"`
Expected: compilation FAIL, "No parameter with name 'addRecent' found".

- [ ] **Step 3: Implement**

In `DetailViewModel.kt` add the parameter after `setFavorite`:

```kotlin
    private val setFavorite: suspend (String, Boolean) -> Unit,
    addRecent: suspend (String) -> Unit = {},
) : ViewModel(), DetailActions {
```

and extend `init`:

```kotlin
    init {
        favorites.onEach { ids -> favoriteIds = ids; edit { it } }.launchIn(viewModelScope)
        // Home's Recent row. Once per opened id (the view model is keyed by it); a failed write only loses the shortcut.
        viewModelScope.launch { try { addRecent(speciesId) } catch (e: IOException) { } }
    }
```

Add `import java.io.IOException`.

In `DetailScreen.kt` line 89 replace:

```kotlin
                DetailViewModel(data, speciesId, samples, container.preferences.favoriteSpecies, container.preferences::setFavorite)
```

with:

```kotlin
                DetailViewModel(
                    data, speciesId, samples, container.preferences.favoriteSpecies, container.preferences::setFavorite,
                    container.preferences::addRecent,
                )
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.dex.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/app/pokihelp/feature/dex/DetailViewModel.kt app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt app/src/test/java/app/pokihelp/feature/dex/DetailViewModelTest.kt
git commit -m "Opening a Pokémon adds it to the recent list" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: Shared SectionHeader, screen padding, and the layout sweep

**Files:**
- Create: `core/designsystem/components/SectionHeader.kt`
- Modify: `core/designsystem/WidthClass.kt` (add `screenPadding()`)
- Modify: `feature/settings/SettingsScreen.kt`, `feature/regulation/RegulationScreen.kt`, `feature/calc/CalcScreen.kt`, `feature/calc/CalcResultCard.kt` (ItemStrip), `feature/speed/SpeedScreen.kt` (SpeedContent), `feature/teams/TeamsScreen.kt`, `feature/teams/TeamEditorScreen.kt`, `feature/dex/DexScreen.kt`, `feature/dex/DetailTabs.kt`, `feature/dex/DetailMoves.kt` (AbilitiesTab), `feature/dex/DetailScreen.kt` (Hero), `feature/placeholder/ComingSoonScreen.kt` (Meta tab)
- Home and Type chart are built with these in Tasks 5 and 7.

**Global Constraints (restated):** PixelShapes only, no rounded corners or blurred elevation; 48dp touch targets; body >= 14sp; icon + word for every status; `contentDescription` on icon-only controls; reduced-motion path for every animation; WindowInsets/safe area; adapts to Compact/Medium/Expanded; compact look at 320dp/1.3 and 411dp/1.0; no new dependencies; no Hilt, Room or dynamic color.

**Scope rulings for the sweep:** `SectionHeader` replaces headers that sit *between blocks on a screen*. Titles *inside* a card (SectionCard titles, Calc's ATTACKER/DEFENDER `CardLabel`, the Field panel toggle, Team editor card titles) and bottom-sheet titles stay as they are. Detail's move list rows keep 16dp because `MoveHeader`'s 68dp column offset is aligned to them. Bottom sheets are not screens and are not swept. A grep found no text that repeats a top-bar title outside Home (Home's is removed in Task 7).

**Interfaces:**
- Produces (used by Tasks 5 and 7):
  - `@Composable fun SectionHeader(text: String, modifier: Modifier = Modifier)` in `app.pokihelp.core.designsystem.components`
  - `@Composable fun screenPadding(): Dp` in `app.pokihelp.core.designsystem` (16dp, 12dp under 360dp)

- [ ] **Step 1: Add `screenPadding()`**

Append to `core/designsystem/WidthClass.kt`:

```kotlin
/** Screen side padding: [Spacing.screen], one step less ([Spacing.md]) in a narrow window. */
@Composable
fun screenPadding(): Dp = narrowPad(Spacing.screen, Spacing.md)
```

- [ ] **Step 2: Create `core/designsystem/components/SectionHeader.kt`**

```kotlin
package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing

/** Screen section header: Silkscreen 16 (the chrome style, clamped at 1.15x), a TalkBack heading, Spacing.sm below. Wraps at words, never truncates. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) =
    PixelText(text, modifier.semantics { heading() }.padding(bottom = Spacing.sm), maxLines = Int.MAX_VALUE)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun SectionHeaderNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { SectionHeader("Recent & favourites") } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SectionHeaderDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SectionHeader("My teams") } }
```

- [ ] **Step 3: Settings (`feature/settings/SettingsScreen.kt`)**

Add imports `app.pokihelp.core.designsystem.Spacing`, `app.pokihelp.core.designsystem.narrowPad`, `app.pokihelp.core.designsystem.screenPadding`, `app.pokihelp.core.designsystem.components.SectionHeader`. Then, in this file only:
- Replace the `section` helper with:
  ```kotlin
  private fun LazyListScope.section(title: String) = item {
      SectionHeader(title, Modifier.padding(start = screenPadding(), end = screenPadding(), top = Spacing.md))
  }
  ```
- Replace every `horizontal = 16.dp` with `horizontal = screenPadding()` (7 sites: theme, format, data, credits, SwitchRow, DisabledRow, AppUpdateRow).
- Replace every `vertical = 8.dp` with `vertical = Spacing.sm` and every `Arrangement.spacedBy(8.dp)` with `Arrangement.spacedBy(Spacing.sm)`.
- `HorizontalDivider(Modifier.padding(vertical = 16.dp))` (3 sites) becomes `HorizontalDivider(Modifier.padding(vertical = Spacing.lg))`.
- `contentPadding = PaddingValues(bottom = 24.dp)` becomes `contentPadding = PaddingValues(bottom = Spacing.xl)`.
- Fan-made Surface: `Modifier.fillMaxWidth().padding(16.dp), shape = PixelShapes.c8,` becomes `Modifier.fillMaxWidth().padding(screenPadding()), shape = PixelShapes.c8,`; its inner `Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp))` becomes `Column(Modifier.padding(narrowPad(Spacing.lg, Spacing.md)), verticalArrangement = Arrangement.spacedBy(Spacing.xs))`.

- [ ] **Step 4: Regulation (`feature/regulation/RegulationScreen.kt`)**

Replace the body of `RegulationScreen` with:

```kotlin
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionHeader(regulation)
        SectionCard("Schedule") {
            EmptyState(R.drawable.ic_info, "End date not announced yet", "We will show it here once it is published.")
        }
        SectionCard("Rules") {
            Text("Level ${rules.level}", style = MaterialTheme.typography.bodyLarge)
            Text("${rules.maxSpPerStat} SP per stat", style = MaterialTheme.typography.bodyLarge)
            Text("${rules.maxSpTotal} SP total", style = MaterialTheme.typography.bodyLarge)
        }
    }
```

Imports: `app.pokihelp.core.designsystem.Spacing`, `app.pokihelp.core.designsystem.screenPadding`, `app.pokihelp.core.designsystem.components.SectionHeader`; drop the now unused `androidx.compose.ui.unit.dp`.

- [ ] **Step 5: Calc (`feature/calc/CalcScreen.kt`, `feature/calc/CalcResultCard.kt`)**

`CalcScreen.kt` (imports `Spacing`, `screenPadding`):
- `PaddingValues(horizontal = 16.dp)` in `ToolsRow` becomes `PaddingValues(horizontal = screenPadding())`.
- `val card = Modifier.padding(horizontal = 16.dp)` becomes `val card = Modifier.padding(horizontal = screenPadding())`.
- `.padding(bottom = 24.dp)` becomes `.padding(bottom = Spacing.xl)`; `Arrangement.spacedBy(16.dp)` becomes `Arrangement.spacedBy(Spacing.md)`; every `Arrangement.spacedBy(8.dp)` becomes `Arrangement.spacedBy(Spacing.sm)`.

`CalcResultCard.kt` `ItemStrip` (imports `Spacing`, `screenPadding`, `SectionHeader`). Replace:

```kotlin
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "SAME HIT, DIFFERENT ITEM", Modifier.padding(horizontal = 16.dp).semantics { heading() },
            style = MaterialTheme.typography.labelMedium,
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
```

with:

```kotlin
    Column {
        SectionHeader("Same hit, different item", Modifier.padding(horizontal = screenPadding()))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = screenPadding()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
```

- [ ] **Step 6: Speed (`feature/speed/SpeedScreen.kt`, `SpeedContent` only)**

Imports `Spacing`, `screenPadding`. Replace:
- `contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)` with `contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)`.
- `FlowRow(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp))` with `FlowRow(Modifier.padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm))`.

- [ ] **Step 7: Teams (`feature/teams/TeamsScreen.kt`, `TeamsContent`)**

Imports `Spacing`, `screenPadding`. Replace:
- `Column(modifier.fillMaxSize().padding(16.dp))` with `Column(modifier.fillMaxSize().padding(screenPadding()))`.
- `contentPadding = PaddingValues(16.dp),` with `contentPadding = PaddingValues(screenPadding()),`.
- `verticalArrangement = Arrangement.spacedBy(20.dp), horizontalArrangement = Arrangement.spacedBy(20.dp),` with `verticalArrangement = Arrangement.spacedBy(Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.md),`.
- In the item `Column(verticalArrangement = Arrangement.spacedBy(12.dp))` use `Spacing.md`.

- [ ] **Step 8: Team editor (`feature/teams/TeamEditorScreen.kt`)**

Imports `Spacing`, `screenPadding`. Replace:
- `SkeletonBlock(modifier.fillMaxWidth().padding(16.dp).aspectRatio(1f))` with `SkeletonBlock(modifier.fillMaxWidth().padding(screenPadding()).aspectRatio(1f))`.
- `.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {` with `.padding(bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {`.
- `Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {` with `Column(Modifier.padding(start = screenPadding(), end = screenPadding(), top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {`.
- `val pad = Modifier.padding(horizontal = 16.dp)` with `val pad = Modifier.padding(horizontal = screenPadding())`.
- Both `Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {` (SlotEditor, Overview) with `Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {`.

- [ ] **Step 9: Dex (`feature/dex/DexScreen.kt`)**

Imports `Spacing`, `screenPadding`. Then:
- Delete `private val ROW_PAD = Modifier.padding(horizontal = 16.dp)`.
- In `DexContent`, directly after `val (species, moves, abilities, items) = rows`, add:
  ```kotlin
      val pad = screenPadding()
      val rowPad = Modifier.padding(horizontal = pad)
  ```
- `PixelSearchBar(f.query, onQuery, "Search ${f.tab.label.lowercase()}", Modifier.padding(16.dp))` becomes `... Modifier.padding(pad))`.
- `ROW_PAD,` (sort control) becomes `rowPad,`; `ROW_PAD.padding(top = 8.dp)` becomes `rowPad.padding(top = Spacing.sm)`.
- `contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),` becomes `contentPadding = PaddingValues(horizontal = pad, vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.lg),`.
- `Column(Modifier.bleed(16.dp)) { header() }` becomes `Column(Modifier.bleed(pad)) { header() }`.
- `ChipRow`: `LazyRow(Modifier.padding(top = 12.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp))` becomes `LazyRow(Modifier.padding(top = Spacing.md), contentPadding = PaddingValues(horizontal = screenPadding()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm))`.

- [ ] **Step 10: Detail (`DetailTabs.kt`, `DetailMoves.kt`, `DetailScreen.kt`)**

Imports where used: `Spacing`, `narrowPad`, `screenPadding`, `SectionHeader`.
- `DetailTabs.kt` and `DetailMoves.kt`: every `Column(Modifier.fillMaxWidth().padding(16.dp),` (StatsTab, UsageTab, MatchupsTab, AbilitiesTab) becomes `Column(Modifier.fillMaxWidth().padding(screenPadding()),`.
- UsageTab: `verticalArrangement = Arrangement.spacedBy(16.dp)` becomes `Spacing.md`; the headline Surface's `Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp))` becomes `Column(Modifier.padding(narrowPad(Spacing.lg, Spacing.md)), verticalArrangement = Arrangement.spacedBy(Spacing.xs))`.
- UsageTab regulation label, replace:
  ```kotlin
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(usage.regulation.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              SegmentedControl(listOf("Ladder", "Tournament"), source, { source = it }, Modifier.fillMaxWidth(), showCheck = false)
          }
  ```
  with:
  ```kotlin
          Column {
              SectionHeader(usage.regulation)
              SegmentedControl(listOf("Ladder", "Tournament"), source, { source = it }, Modifier.fillMaxWidth(), showCheck = false)
          }
  ```
  and delete the now unused `import java.util.Locale`.
- `DetailScreen.kt` Hero: every `padding(horizontal = 16.dp)` (4 sites) becomes `padding(horizontal = screenPadding())`.

- [ ] **Step 11: Meta placeholder (`feature/placeholder/ComingSoonScreen.kt`)**

`verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),` becomes `verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),` (import `Spacing`). The 32dp side padding has no token and stays.

- [ ] **Step 12: Check nothing was missed**

Run (Git Bash, repository root):

```bash
grep -n "horizontal = 16\.dp\|spacedBy(16\.dp\|spacedBy(20\.dp\|padding(16\.dp)" \
  app/src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt app/src/main/java/app/pokihelp/feature/regulation/RegulationScreen.kt \
  app/src/main/java/app/pokihelp/feature/calc/CalcScreen.kt app/src/main/java/app/pokihelp/feature/teams/TeamsScreen.kt \
  app/src/main/java/app/pokihelp/feature/teams/TeamEditorScreen.kt app/src/main/java/app/pokihelp/feature/dex/DexScreen.kt \
  app/src/main/java/app/pokihelp/feature/dex/DetailTabs.kt app/src/main/java/app/pokihelp/feature/dex/DetailScreen.kt
```

Expected: only lines inside bottom sheets or card interiors named in the scope rulings (for example `DetailMoves.kt` move rows are not in this list on purpose). No screen-level padding or block gap remains as a raw literal.

- [ ] **Step 13: Build and run all tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL; all tests pass (no test depends on the swept literals).

- [ ] **Step 14: Before/after screenshots**

On emulator `cma_16` (spec §8), install the debug APK and capture one shot per swept screen (Settings, Regulation, Calc, Stat tiers, Teams, Team editor, Dex, Detail Stats and Usage tabs, Meta) at 411dp/1.0 and 320dp/1.3. Width via density: read `adb shell wm size` (for example 1080x2400), then `adb shell wm density $((1080*160/320))` for 320dp or `$((1080*160/411))` for 411dp; `adb shell settings put system font_scale 1.3`. Compare with the same screens built from the previous commit. Check: no header or label truncated, no word broken mid-word, gaps visibly 12dp between cards. Restore with `adb shell wm density reset` and `adb shell settings put system font_scale 1.0`.

- [ ] **Step 15: Commit**

```bash
git add app/src/main/java/app/pokihelp/core/designsystem/ app/src/main/java/app/pokihelp/feature/
git commit -m "Add a shared section header and screen padding, and tighten spacing on every screen" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: Type chart screen and route

**Files:**
- Create: `feature/typechart/TypeChartLogic.kt`
- Create: `feature/typechart/TypeChartScreen.kt`
- Modify: `core/designsystem/components/WeaknessGroup.kt:52-55` (optional `word`)
- Modify: `ui/PokiHelpAppUi.kt` (route, SubTopBar title, composable)
- Test (create): `feature/typechart/TypeChartLogicTest.kt`

**Global Constraints (restated):** PixelShapes only, no rounded corners or blurred elevation; 48dp touch targets; body >= 14sp; icon + word for every status; `contentDescription` on icon-only controls; reduced-motion path for every animation (this screen has none); WindowInsets/safe area (the shell pads this sub-route); adapts to Compact/Medium/Expanded (picker and results side by side on Medium/Expanded; the shell caps width at `MaxContentWidth`); compact look at 320dp/1.3 and 411dp/1.0; no new dependencies; no Hilt, Room or dynamic color. No 18x18 grid (spec §5).

**Interfaces:**
- Consumes: `TypeChart`, `ALL_TYPES`, `multiplier`, `dualTypeDefense` (`core/domain`); `SectionHeader`, `screenPadding()` (Task 4); `PixelFilterChip`, `SegmentedControl`, `WeaknessGroup`, `weaknessLabel`.
- Produces:
  - `fun toggleDefending(selected: List<String>, type: String): List<String>`
  - `fun toggleAttacking(selected: String?, type: String): String?`
  - `fun defendingGroups(chart: TypeChart, types: List<String>): List<Pair<Double, List<String>>>`
  - `fun attackingGroups(chart: TypeChart, type: String): List<Pair<Double, List<String>>>`
  - `fun attackWord(multiplier: Double): String`
  - `@Composable fun TypeChartScreen(chart: TypeChart, modifier: Modifier = Modifier)`
  - `Routes.TYPE_CHART = "typechart"` (used by Task 7)
  - `WeaknessGroup(multiplier, types, modifier, word: String = weaknessLabel(multiplier).second)`

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/feature/typechart/TypeChartLogicTest.kt`:

```kotlin
package app.pokihelp.feature.typechart

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TypeChartLogicTest {
    private val chart = RealData.data.typeChart

    @Test fun defendingPicksUpToTwoAndAThirdReplacesTheOldest() {
        var s = toggleDefending(emptyList(), "Fire")
        assertEquals(listOf("Fire"), s)
        s = toggleDefending(s, "Water")
        assertEquals(listOf("Fire", "Water"), s)
        s = toggleDefending(s, "Grass")
        assertEquals(listOf("Water", "Grass"), s)
        s = toggleDefending(s, "Water")
        assertEquals(listOf("Grass"), s)
    }

    @Test fun attackingPicksOneAndTappingItAgainClears() {
        assertEquals("Fire", toggleAttacking(null, "Fire"))
        assertEquals("Ice", toggleAttacking("Fire", "Ice"))
        assertNull(toggleAttacking("Fire", "Fire"))
    }

    @Test fun defendingGroupsHideEmptyGroups() {
        assertEquals(emptyList<Pair<Double, List<String>>>(), defendingGroups(chart, emptyList()))
        val g = defendingGroups(chart, listOf("Dragon", "Ground"))
        assertEquals(4.0 to listOf("Ice"), g.first())
        assertEquals(0.0 to listOf("Electric"), g.last())
        assertEquals(listOf(4.0, 2.0, 0.5, 0.0), g.map { it.first }) // no ×¼ for Garchomp's types
    }

    @Test fun attackingGroupsListDefendingTypes() {
        assertEquals(
            listOf(2.0 to listOf("Grass", "Ice", "Bug", "Steel"), 0.5 to listOf("Fire", "Water", "Rock", "Dragon")),
            attackingGroups(chart, "Fire"),
        )
        assertEquals(listOf(0.5 to listOf("Rock", "Steel"), 0.0 to listOf("Ghost")), attackingGroups(chart, "Normal"))
        assertEquals("Super effective", attackWord(2.0))
        assertEquals("Not very effective", attackWord(0.5))
        assertEquals("No effect", attackWord(0.0))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.typechart.TypeChartLogicTest"`
Expected: compilation FAIL, "Unresolved reference: toggleDefending".

- [ ] **Step 3: Create `feature/typechart/TypeChartLogic.kt`**

```kotlin
package app.pokihelp.feature.typechart

import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.dualTypeDefense
import app.pokihelp.core.domain.multiplier

/** Defending pick: a tap toggles; with two picked, a third replaces the oldest. */
fun toggleDefending(selected: List<String>, type: String): List<String> = when {
    type in selected -> selected - type
    selected.size < 2 -> selected + type
    else -> listOf(selected[1], type)
}

/** Attacking pick: one type; tapping it again clears it. */
fun toggleAttacking(selected: String?, type: String): String? = if (selected == type) null else type

/** ×4, ×2, ×½, ×¼, ×0 for the picked types, empty groups dropped; nothing picked gives nothing. */
fun defendingGroups(chart: TypeChart, types: List<String>): List<Pair<Double, List<String>>> =
    if (types.isEmpty()) emptyList() else dualTypeDefense(chart, types[0], types.getOrNull(1))

private val ATTACK_GROUPS = listOf(2.0 to "Super effective", 0.5 to "Not very effective", 0.0 to "No effect")

/** Defending types hit ×2, ×½ and ×0 by [type], empty groups dropped. */
fun attackingGroups(chart: TypeChart, type: String): List<Pair<Double, List<String>>> =
    ATTACK_GROUPS.mapNotNull { (m, _) ->
        ALL_TYPES.filter { multiplier(chart, type, listOf(it)) == m }.takeIf { it.isNotEmpty() }?.let { m to it }
    }

fun attackWord(multiplier: Double): String = ATTACK_GROUPS.first { it.first == multiplier }.second
```

- [ ] **Step 4: Run test to verify it passes**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.typechart.TypeChartLogicTest"`
Expected: PASS (4 tests).

- [ ] **Step 5: Give `WeaknessGroup` an optional word**

In `core/designsystem/components/WeaknessGroup.kt` change the signature and drop the local `word` line:

```kotlin
fun WeaknessGroup(multiplier: Double, types: List<String>, modifier: Modifier = Modifier, word: String = weaknessLabel(multiplier).second) {
    val c = MaterialTheme.colorScheme
    val ext = MaterialTheme.pokiColors
```

(Delete `val word = weaknessLabel(multiplier).second`. The word Text has no `maxLines`, so "NOT VERY EFFECTIVE" wraps at spaces.)

- [ ] **Step 6: Create `feature/typechart/TypeChartScreen.kt`**

```kotlin
package app.pokihelp.feature.typechart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.WeaknessGroup
import app.pokihelp.core.designsystem.components.weaknessLabel
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.TypeChart

/** Type chart sub-screen. The selection survives rotation; the lists are Serializable, so they save to the Bundle. */
@Composable
fun TypeChartScreen(chart: TypeChart, modifier: Modifier = Modifier) {
    var attackingMode by rememberSaveable { mutableStateOf(false) }
    var defending by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var attacking by rememberSaveable { mutableStateOf<String?>(null) }
    TypeChartContent(
        chart, attackingMode, defending, attacking,
        onMode = { attackingMode = it },
        onPick = { t -> if (attackingMode) attacking = toggleAttacking(attacking, t) else defending = toggleDefending(defending, t) },
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TypeChartContent(
    chart: TypeChart, attackingMode: Boolean, defending: List<String>, attacking: String?,
    onMode: (Boolean) -> Unit, onPick: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val picker: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            SectionHeader(if (attackingMode) "Attacking type" else "Defending types")
            // PixelFilterChip: 48dp target, check icon + gold when picked, so the state is never color alone.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ALL_TYPES.forEach { t -> PixelFilterChip(t, if (attackingMode) t == attacking else t in defending, { onPick(t) }) }
            }
        }
    }
    val results: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionHeader(if (attackingMode) "Damage dealt" else "Damage taken")
            val none = if (attackingMode) attacking == null else defending.isEmpty()
            if (none) {
                Text(
                    if (attackingMode) "Pick a type" else "Pick up to 2 types",
                    style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val groups = if (attackingMode) attackingGroups(chart, attacking!!) else defendingGroups(chart, defending)
                groups.forEach { (m2, types) ->
                    WeaknessGroup(m2, types, word = if (attackingMode) attackWord(m2) else weaknessLabel(m2).second)
                }
            }
        }
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        SegmentedControl(listOf("Defending", "Attacking"), if (attackingMode) 1 else 0, { onMode(it == 1) }, Modifier.fillMaxWidth())
        if (LocalWidthClass.current == WidthClass.Compact) {
            picker(Modifier)
            results(Modifier)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                picker(Modifier.weight(1f))
                results(Modifier.weight(1f))
            }
        }
    }
}

// Preview-only chart: two rows are enough to show the groups.
private val previewChart: TypeChart = mapOf("Ice" to mapOf("Dragon" to 2.0, "Ground" to 2.0), "Electric" to mapOf("Ground" to 0.0))

@Preview(showBackground = true, heightDp = 1100) @Composable private fun TypeChartDefendingLight() = PokiHelpTheme(darkTheme = false) {
    Surface { TypeChartContent(previewChart, false, listOf("Dragon", "Ground"), null, {}, {}) }
}
@Preview(showBackground = true, heightDp = 1100, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun TypeChartEmptyDarkNarrow() =
    PokiHelpTheme(darkTheme = true) { Surface { TypeChartContent(previewChart, true, emptyList(), null, {}, {}) } }
```

- [ ] **Step 7: Route, title and composable in `ui/PokiHelpAppUi.kt`**

- In `object Routes` add `const val TYPE_CHART = "typechart"` after `SPEED`.
- In the `SubTopBar(when (route) { ... })` expression add `Routes.TYPE_CHART -> "Type chart";` before `else`.
- After `composable(Routes.SPEED) { ... }` add:
  ```kotlin
                              composable(Routes.TYPE_CHART) { data?.let { TypeChartScreen(it.typeChart) } ?: LoadingSkeleton() }
  ```
- Import `app.pokihelp.feature.typechart.TypeChartScreen`.

- [ ] **Step 8: Build and run all tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL; all tests pass (`WeaknessGroupTest` is unaffected: the default word is the old one).

- [ ] **Step 9: Commit**

```bash
git add app/src/main/java/app/pokihelp/feature/typechart/ app/src/main/java/app/pokihelp/core/designsystem/components/WeaknessGroup.kt app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/feature/typechart/
git commit -m "Add a Type chart screen with defending and attacking modes" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: Home view model: recents, favourites, last calc, all teams; meta removed

**Files:**
- Modify: `feature/home/HomeViewModel.kt` (whole file below)
- Modify: `feature/home/HomeCards.kt` (delete `MetaCard`, `LearnTile`, `learnTiles`, `LearnGrid`, `LearnTileCard`, `TournamentCard`)
- Modify: `feature/home/HomeScreen.kt` (VM factory, `HomeContent` params and items, previews)
- Test (modify): `feature/home/HomeViewModelTest.kt`

**Global Constraints (restated):** PixelShapes only, no rounded corners or blurred elevation; 48dp touch targets; body >= 14sp; icon + word for every status; `contentDescription` on icon-only controls; reduced-motion path for every animation; WindowInsets/safe area; adapts to Compact/Medium/Expanded; compact look at 320dp/1.3 and 411dp/1.0; no new dependencies; no Hilt, Room or dynamic color. No sample data remains on Home.

**Interfaces:**
- Consumes: `Preferences.recentSpecies`, `Preferences.favoriteSpecies`, `Preferences.lastCalc` (Task 1); `decodeLastCalc`, `buildState`, `formatRange` (Task 2 / existing); `badgeText`, `VerdictKind` (`core/domain/damage`).
- Produces (used by Task 7):
  - `data class LastCalcSummary(val attacker: Species, val move: String, val defender: Species, val range: String, val badge: String, val kind: VerdictKind)`
  - `fun lastCalcSummary(inputs: CalcInputs, data: GameData): LastCalcSummary`
  - `HomeUiState` fields `recent: List<Species>`, `favorites: List<Species>`, `lastCalc: LastCalcSummary?`, `teams: HomeTeams` (all teams); `meta`, `metaSource`, `speciesById` removed; `MetaSource`, `HOME_TEAMS_SHOWN`, `onMetaSource` removed.
  - `HomeViewModel(data: GameData, updates: UpdateController, teams: Flow<TeamsState>, recent: Flow<List<String>> = emptyFlow(), favorites: Flow<Set<String>> = emptyFlow(), lastCalc: Flow<String?> = emptyFlow(), epochDay: Long = LocalDate.now().toEpochDay())`
  - `HomeContent(state, onQuery, onQuizAnswer, onUpdate, onConfirmInstall, onDismissUpdate, onOpenRegulation, onMessage, focus, modifier, onOpenPokemon, onOpenTeam, onOpenTeams)`

- [ ] **Step 1: Update the tests (they fail first)**

In `HomeViewModelTest.kt` remove the `SampleRepository` and `java.io.File` imports, add imports `app.pokihelp.core.domain.damage.VerdictKind`, `app.pokihelp.feature.calc.defaultInputs`, `app.pokihelp.feature.calc.encodeLastCalc`, `app.pokihelp.feature.calc.formatRange`, and replace the `vm` helper:

```kotlin
    private fun vm(
        teams: Flow<TeamsState> = emptyFlow(),
        recent: Flow<List<String>> = emptyFlow(),
        favorites: Flow<Set<String>> = emptyFlow(),
        lastCalc: Flow<String?> = emptyFlow(),
    ): HomeViewModel {
        val updates = UpdateController(false, { error("unused") }, { _, _ -> error("unused") }, {}, TestScope(dispatcher), dispatcher)
        return HomeViewModel(RealData.data, updates, teams, recent, favorites, lastCalc, epochDay = 20000)
    }
```

Replace `teamsLoadedShowsTheFirstThreeWithNames` with:

```kotlin
    @Test fun teamsLoadedShowsEveryTeamWithNames() = runTest(dispatcher) {
        val teams = (1..5).map { Team("t$it", "Team $it", List(6) { i -> TeamSlot(if (i == 0) "garchomp" else null) }) }
        val vm = vm(flowOf(TeamsState(teams)))
        assertEquals(HomeTeams.Loading, vm.state.value.teams)
        dispatcher.scheduler.runCurrent()
        val loaded = vm.state.value.teams as HomeTeams.Loaded
        assertEquals((1..5).map { "Team $it" }, loaded.teams.map { it.name })
        assertEquals("Garchomp", loaded.teams[0].members[0].name)
    }
```

Add:

```kotlin
    @Test fun recentsKeepOrderAndDropUnknownIds() = runTest(dispatcher) {
        val vm = vm(recent = flowOf(listOf("incineroar", "missingno", "garchomp")))
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("Incineroar", "Garchomp"), vm.state.value.recent.map { it.name })
    }

    @Test fun favouritesAreSortedByDexNumber() = runTest(dispatcher) {
        val vm = vm(favorites = flowOf(setOf("incineroar", "garchomp")))
        dispatcher.scheduler.runCurrent()
        assertEquals(listOf("Garchomp", "Incineroar"), vm.state.value.favorites.map { it.name })
    }

    @Test fun lastCalcShowsRangeAndVerdict() = runTest(dispatcher) {
        val vm = vm(lastCalc = flowOf(encodeLastCalc(defaultInputs(RealData.data))))
        dispatcher.scheduler.runCurrent()
        val c = vm.state.value.lastCalc!!
        assertEquals("Garchomp", c.attacker.name)
        assertEquals("Earthquake", c.move)
        assertEquals("Incineroar", c.defender.name)
        assertEquals(formatRange(94 * 100.0 / 202, 112 * 100.0 / 202), c.range) // the handoff example: 94-112 of 202 HP
        assertEquals("7.8% 2HKO", c.badge)
        assertEquals(VerdictKind.CHANCE, c.kind)
    }

    @Test fun unreadableLastCalcShowsTheStartCard() = runTest(dispatcher) {
        val vm = vm(lastCalc = flowOf("{oops"))
        dispatcher.scheduler.runCurrent()
        assertNull(vm.state.value.lastCalc)
    }
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.home.HomeViewModelTest"`
Expected: compilation FAIL (constructor mismatch, "Unresolved reference: recent").

- [ ] **Step 3: Rewrite `feature/home/HomeViewModel.kt`**

```kotlin
package app.pokihelp.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamsState
import app.pokihelp.core.data.update.UpdateController
import app.pokihelp.core.data.update.UpdateState
import app.pokihelp.core.domain.QuizQuestion
import app.pokihelp.core.domain.SearchResults
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.badgeText
import app.pokihelp.core.domain.dailyQuiz
import app.pokihelp.core.domain.search
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.buildState
import app.pokihelp.feature.calc.decodeLastCalc
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.teamListItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** The "My teams" row: [Loading] until the store answers; [Error] when it can't be read (never sample data). */
sealed interface HomeTeams {
    data object Loading : HomeTeams
    data class Loaded(val teams: List<TeamListItem>) : HomeTeams
    data object Error : HomeTeams
}

/** The "Continue last calc" card. [range] reads like the Calc screen ("46.5–55.4%"); [badge] and [kind] feed KoVerdictBadge. */
data class LastCalcSummary(
    val attacker: Species,
    val move: String,
    val defender: Species,
    val range: String,
    val badge: String,
    val kind: VerdictKind,
)

/** Same damage path as the Calc screen, so the card and the restored calc always agree. */
fun lastCalcSummary(inputs: CalcInputs, data: GameData): LastCalcSummary {
    val s = buildState(inputs, data)
    return LastCalcSummary(
        s.attacker.species, s.move.name, s.defender.species,
        formatRange(s.result.minPercent, s.result.maxPercent), badgeText(s.ko), s.verdict.kind,
    )
}

data class HomeUiState(
    val loading: Boolean = true,
    val query: String = "",
    val results: SearchResults? = null,
    val regulation: String = "",
    val rules: Rules = Rules(50, 32, 66),
    val quiz: QuizQuestion? = null,
    val quizAnswer: Double? = null,
    val teams: HomeTeams = HomeTeams.Loading,
    val update: UpdateState = UpdateState.Idle,
    val recent: List<Species> = emptyList(),
    val favorites: List<Species> = emptyList(),
    val lastCalc: LastCalcSummary? = null,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val data: GameData,
    private val updates: UpdateController,
    teams: Flow<TeamsState>,
    recent: Flow<List<String>> = emptyFlow(),
    favorites: Flow<Set<String>> = emptyFlow(),
    lastCalc: Flow<String?> = emptyFlow(),
    epochDay: Long = LocalDate.now().toEpochDay(),
) : ViewModel() {
    private val _state = MutableStateFlow(
        HomeUiState(
            loading = false, regulation = data.regulation, rules = data.rules,
            quiz = dailyQuiz(data, epochDay),
            update = updates.state.value,
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private val queries = MutableStateFlow("")

    init {
        teams.onEach { t ->
            val next = if (t.error) HomeTeams.Error else HomeTeams.Loaded(teamListItems(t.teams, data))
            _state.update { it.copy(teams = next) }
        }.catch { _state.update { it.copy(teams = HomeTeams.Error) } }.launchIn(viewModelScope)
        // A failed read leaves that row or card in its empty state; none of these is worth an error screen.
        recent.onEach { ids -> _state.update { it.copy(recent = ids.mapNotNull(data.speciesById::get)) } }
            .catch { }.launchIn(viewModelScope)
        favorites.onEach { ids ->
            // A DataStore string set has no order; dex order keeps the row stable.
            val list = ids.mapNotNull(data.speciesById::get).sortedWith(compareBy({ s -> s.num }, { s -> s.name }))
            _state.update { it.copy(favorites = list) }
        }.catch { }.launchIn(viewModelScope)
        lastCalc.onEach { json ->
            _state.update { it.copy(lastCalc = decodeLastCalc(json, data)?.let { i -> lastCalcSummary(i, data) }) }
        }.catch { }.launchIn(viewModelScope)
        updates.state.onEach { s -> _state.update { it.copy(update = s) } }.launchIn(viewModelScope)
        queries.debounce(150)
            .mapLatest { q -> if (q.isBlank()) null else withContext(Dispatchers.Default) { search(q, data) } }
            .onEach { r -> _state.update { it.copy(results = r) } }
            .launchIn(viewModelScope)
    }

    fun onQuery(q: String) {
        queries.value = q
        _state.update { it.copy(query = q, results = if (q.isBlank()) null else it.results) }
    }

    fun onQuizAnswer(a: Double) = _state.update { if (it.quizAnswer == null) it.copy(quizAnswer = a) else it }
    fun onUpdate() = updates.startUpdate()
    fun onConfirmInstall() = updates.confirmInstall()
    fun onDismissUpdate() = updates.dismiss()
}
```

- [ ] **Step 4: Remove the dead cards from `HomeCards.kt`**

Delete `MetaCard`, `class LearnTile`, `learnTiles`, `LearnGrid`, `LearnTileCard` and `TournamentCard`. Delete imports that are now unused (`MetaSnapshot`, `Species`, `UsageBar`, `SegmentedControl`, `SpriteDisc`, `LocalPokiTypeColors`, `width`, `LazyRow`, `heading`, `semantics` if unused). Keep `UpdateCard`, `RegulationCard`, `QuizCard`, `TeamsCard` for now (Task 7 replaces them).

- [ ] **Step 5: Update `HomeScreen.kt`**

- VM factory: replace the `initializer { ... }` body with
  ```kotlin
              initializer {
                  HomeViewModel(
                      data, container.updates, container.teams.teams,
                      container.preferences.recentSpecies, container.preferences.favoriteSpecies, container.preferences.lastCalc,
                  )
              }
  ```
  and delete `val context = androidx.compose.ui.platform.LocalContext.current`.
- Call site: `HomeContent(state, vm::onQuery, vm::onQuizAnswer, vm::onUpdate, vm::onConfirmInstall, vm::onDismissUpdate, onOpenRegulation, onMessage, focus, modifier, onOpenPokemon = onOpenPokemon, onOpenTeam = onOpenTeam, onOpenTeams = onOpenTeams)`.
- `HomeContent`: delete the `onMetaSource: (MetaSource) -> Unit,` parameter.
- In the `LazyColumn`, delete the `state.meta?.let { ... MetaCard ... }` item and the four items for "Learn" (header + `LearnGrid`) and "Latest tournament" (header + `TournamentCard`).
- Previews: `previewState` drops `meta = ...` and `speciesById = previewSpecies`; `PreviewHome` calls `HomeContent(state, {}, {}, {}, {}, {}, {}, {}, remember { FocusRequester() })` (seven lambdas). Delete imports `MetaSnapshot`, `SampleRepository`, `UsageEntry`.

- [ ] **Step 6: Run tests to verify they pass, then build**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL; `HomeViewModelTest` 10 tests pass; `SampleRepositoryTest` still passes (the class stays, Detail uses it).

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/app/pokihelp/feature/home/ app/src/test/java/app/pokihelp/feature/home/HomeViewModelTest.kt
git commit -m "Home reads recents, favourites, the last calc and every team; drop the sample meta, learn and tournament cards" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: Home UI and navigation

**Files:**
- Modify: `feature/home/HomeCards.kt` (replace `RegulationCard`, `TeamsCard`; compact `QuizCard`; add `ContinueCalcCard`, `QuickTool`, `quickToolColumns`, `QuickTools`, `TeamsRow`, `PokemonShelf`)
- Modify: `feature/home/HomeScreen.kt` (new layout, callbacks, delete private `SectionHeader`, previews)
- Modify: `ui/PokiHelpAppUi.kt` (Home callbacks)
- Test (create): `feature/home/QuickToolColumnsTest.kt`

**Global Constraints (restated):** PixelShapes only, no rounded corners or blurred elevation; 48dp touch targets (quiz answers rise from 44dp to 48dp); body >= 14sp; icon + word for every status (KO badge, tiles); `contentDescription` on icon-only controls; reduced-motion path for every animation (none added); WindowInsets/safe area (the shell pads Home); adapts to Compact/Medium/Expanded (tiles 2x2 vs 1x4); compact look at 320dp/1.3 and 411dp/1.0 (no oversized chrome, mid-word breaks, truncated status words or pills); no new dependencies; no Hilt, Room or dynamic color. Names use `breakAfterHyphen` + `realName`.

**Interfaces:**
- Consumes: `HomeUiState`, `LastCalcSummary`, `HomeTeams` (Task 6); `SectionHeader`, `screenPadding()` (Task 4); `Routes.TYPE_CHART` (Task 5); `Routes.CALC`, `Routes.SPEED`, `Routes.TEAMS`, `Routes.REGULATION`, `goTop` (existing).
- Produces:
  - `fun quickToolColumns(width: WidthClass): Int`
  - `HomeScreen(data, searchRequests, onOpenRegulation, onMessage, onOpenPokemon, onOpenTeam, onOpenTeams, onOpenCalc: () -> Unit, onOpenSpeed: () -> Unit, onOpenTypeChart: () -> Unit, modifier)`
  - `HomeContent(..., onOpenCalc: () -> Unit = {}, onOpenSpeed: () -> Unit = {}, onOpenTypeChart: () -> Unit = {})`

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/pokihelp/feature/home/QuickToolColumnsTest.kt`:

```kotlin
package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.WidthClass
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickToolColumnsTest {
    @Test fun compactIsTwoByTwoAndWiderIsOneRow() {
        assertEquals(2, quickToolColumns(WidthClass.Compact))
        assertEquals(4, quickToolColumns(WidthClass.Medium))
        assertEquals(4, quickToolColumns(WidthClass.Expanded))
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.home.QuickToolColumnsTest"`
Expected: compilation FAIL, "Unresolved reference: quickToolColumns".

- [ ] **Step 3: New Home cards in `HomeCards.kt`**

Delete `RegulationCard` and `TeamsCard`. Add the code below. Imports to add: `androidx.compose.foundation.clickable`, `androidx.compose.foundation.layout.IntrinsicSize`, `androidx.compose.foundation.layout.PaddingValues`, `androidx.compose.foundation.layout.fillMaxHeight`, `androidx.compose.foundation.layout.height`, `androidx.compose.foundation.layout.width`, `androidx.compose.foundation.lazy.LazyRow`, `androidx.compose.foundation.lazy.items`, `androidx.compose.runtime.mutableIntStateOf`, `androidx.compose.runtime.saveable.rememberSaveable`, `androidx.compose.ui.graphics.vector.ImageVector`, `androidx.compose.ui.semantics.Role`, `androidx.compose.ui.semantics.contentDescription`, `androidx.compose.ui.text.style.TextAlign`, `androidx.compose.ui.unit.Dp`, `app.pokihelp.core.designsystem.LocalWidthClass`, `app.pokihelp.core.designsystem.Spacing`, `app.pokihelp.core.designsystem.WidthClass`, `app.pokihelp.core.designsystem.narrowPad`, `app.pokihelp.core.designsystem.pokiType`, `app.pokihelp.core.designsystem.components.KoVerdictBadge`, `app.pokihelp.core.designsystem.components.PixelCard`, `app.pokihelp.core.designsystem.components.PixelIcon`, `app.pokihelp.core.designsystem.components.PixelSurface`, `app.pokihelp.core.designsystem.components.PixelText`, `app.pokihelp.core.designsystem.components.SegmentedControl`, `app.pokihelp.core.designsystem.components.SpriteSlot`, `app.pokihelp.core.designsystem.components.breakAfterHyphen`, `app.pokihelp.core.designsystem.components.realName`, `app.pokihelp.core.data.Species`.

```kotlin
/** One slim row: code chip, one-line summary (wraps on narrow or large-font screens, never truncates), chevron. */
@Composable
fun RegulationStrip(regulation: String, rules: Rules, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val short = regulation.removePrefix("Reg ")
    PixelSurface(
        modifier.fillMaxWidth().heightIn(min = 48.dp), shape = PixelShapes.c4,
        color = c.tertiaryContainer, contentColor = c.onTertiaryContainer, shadow = 2.dp, onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Box(Modifier.background(c.tertiary, PixelShapes.c2).padding(horizontal = Spacing.sm, vertical = Spacing.xs)) {
                PixelText(short, color = c.onTertiary, spokenText = "Regulation $short")
            }
            Text("Champions · Level ${rules.level} · ${rules.maxSpTotal} SP", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
            PixelIcon(PixelIcons.chevronRight, null)
        }
    }
}

/** Saved calc: attacker, move, defender, range and KO badge (icon + word). None saved: a start card. Both open the Calc tab. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContinueCalcCard(calc: LastCalcSummary?, onOpenCalc: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    PixelCard(modifier, onClick = onOpenCalc) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (calc == null) {
                PixelIcon(PixelIcons.calc, null, size = 32.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    PixelText("Start a damage calc", maxLines = Int.MAX_VALUE)
                    Text("Pick an attacker and a target to see the damage.", style = t.body, color = c.onSurfaceVariant)
                }
            } else {
                SpriteSlot(calc.attacker.spriteId, calc.attacker.types.first(), 56.dp, contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    PixelText("Continue last calc", color = c.onSurfaceVariant, maxLines = Int.MAX_VALUE)
                    val line = "${calc.attacker.name} · ${calc.move}"
                    Text(breakAfterHyphen(line), Modifier.realName(line), style = t.cardTitle)
                    val vs = "vs ${calc.defender.name}"
                    Text(breakAfterHyphen(vs), Modifier.realName(vs), style = t.body)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(calc.range, style = t.table14)
                        KoVerdictBadge(calc.badge, calc.kind)
                    }
                }
            }
            PixelIcon(PixelIcons.chevronRight, null)
        }
    }
}

class QuickTool(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** Tiles per row: a 2x2 grid on Compact, one row of four on Medium and Expanded. */
fun quickToolColumns(width: WidthClass): Int = if (width == WidthClass.Compact) 2 else 4

/** Equal tiles, icon + word; tiles in a row share the tallest height; labels wrap at whole words only. */
@Composable
fun QuickTools(tools: List<QuickTool>, modifier: Modifier = Modifier) {
    val columns = quickToolColumns(LocalWidthClass.current)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        tools.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                row.forEach { tool -> QuickToolTile(tool, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

@Composable
private fun QuickToolTile(tool: QuickTool, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.heightIn(min = 72.dp), shape = PixelShapes.c4, color = c.surfaceContainerLowest, contentColor = c.onSurface,
        shadow = 2.dp, onClick = tool.onClick,
    ) {
        Column(
            Modifier.align(Alignment.Center).padding(Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            PixelIcon(tool.icon, null, size = 32.dp)
            // Upper-case on screen, the plain words for TalkBack; no maxLines, so a label wraps instead of truncating.
            Text(
                tool.label.uppercase(), Modifier.semantics { contentDescription = tool.label },
                style = MaterialTheme.pokiType.pixel16, textAlign = TextAlign.Center,
            )
        }
    }
}

/** Card width is fixed so the next card peeks at the edge. */
private val HOME_TEAM_CARD_WIDTH = 260.dp

/** All teams in a row, ending with New team. Loading, error and empty keep the old card's states. */
@Composable
fun TeamsRow(teams: HomeTeams, onOpenTeam: (String) -> Unit, onOpenTeams: () -> Unit, pad: Dp) {
    val h = Modifier.padding(horizontal = pad)
    when (teams) {
        HomeTeams.Loading -> SkeletonBlock(h.fillMaxWidth().height(96.dp))
        HomeTeams.Error -> EmptyState(R.drawable.ic_warning, "Couldn't load teams", "Your saved teams are kept. Open Teams or restart PokiHelp to try again.", h)
        is HomeTeams.Loaded -> if (teams.teams.isEmpty()) {
            EmptyState(R.drawable.ic_groups, "No teams yet", "Build a team to see it here.", h) {
                PixelButton("Create a team", onOpenTeams, icon = PixelIcons.plus)
            }
        } else LazyRow(
            contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(teams.teams, key = { it.id }) { t ->
                TeamCard(t.name, null, t.members, Modifier.width(HOME_TEAM_CARD_WIDTH), onClick = { onOpenTeam(t.id) })
            }
            item(key = "new-team") { PixelButton("New team", onOpenTeams, icon = PixelIcons.plus) }
        }
    }
}

private val SHELF_ITEM_WIDTH = 88.dp

/** Recent / Favourites switch, then a row of sprites with names (two lines, start-aligned, wrapping after hyphens). */
@Composable
fun PokemonShelf(recent: List<Species>, favorites: List<Species>, onOpenPokemon: (String) -> Unit, pad: Dp) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val list = if (tab == 0) recent else favorites
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SegmentedControl(listOf("Recent", "Favourites"), tab, { tab = it }, Modifier.padding(horizontal = pad).fillMaxWidth())
        if (list.isEmpty()) {
            Text(
                if (tab == 0) "Pokémon you open show up here" else "Star a Pokémon to pin it here",
                Modifier.padding(horizontal = pad), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else LazyRow(contentPadding = PaddingValues(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            items(list, key = { it.id }) { s ->
                Column(
                    Modifier.width(SHELF_ITEM_WIDTH).heightIn(min = 48.dp).clickable(role = Role.Button) { onOpenPokemon(s.id) }
                        .padding(vertical = Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    SpriteSlot(s.spriteId, s.types.first(), 56.dp, contentDescription = null)
                    Text(
                        breakAfterHyphen(s.name), Modifier.realName(s.name), style = MaterialTheme.pokiType.body,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start,
                    )
                }
            }
        }
    }
}
```

Compact `QuizCard`: replace its body so the header row and the "Today" badge go (the heading becomes a `SectionHeader` in `HomeScreen`), padding uses card tokens and answers reach 48dp:

```kotlin
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizCard(quiz: QuizQuestion, answer: Double?, onAnswer: (Double) -> Unit, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)) {
        Column(Modifier.padding(narrowPad(Spacing.lg, Spacing.md)), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(
                buildAnnotatedString {
                    append("How effective is ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(quiz.attackType) }
                    append(" against ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(quiz.defender.name) }
                    append(" (${quiz.defender.types.joinToString("/")})?")
                },
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                quiz.options.forEach { o ->
                    val correct = answer != null && o == quiz.answer
                    val wrong = answer == o && o != quiz.answer
                    val container = when {
                        correct -> MaterialTheme.colorScheme.primaryContainer
                        wrong -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    Surface(
                        onClick = { onAnswer(o) }, enabled = answer == null,
                        modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 60.dp).semantics {
                            if (correct) stateDescription = "Correct answer" else if (wrong) stateDescription = "Your answer, not quite"
                        },
                        shape = MaterialTheme.shapes.small, color = container,
                        contentColor = if (correct) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(if (correct) 2.dp else 1.dp, if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(Modifier.padding(horizontal = Spacing.xs), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            if (correct) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(16.dp))
                            if (wrong) Icon(painterResource(R.drawable.ic_cancel), null, Modifier.size(16.dp))
                            Text(optionLabel(o), Modifier.padding(start = if (correct || wrong) 2.dp else 0.dp), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            if (answer != null) {
                val ok = answer == quiz.answer
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(painterResource(if (ok) R.drawable.ic_check else R.drawable.ic_cancel), null, Modifier.size(20.dp))
                    Text(if (ok) "Correct" else "Not quite", style = MaterialTheme.typography.titleMedium)
                }
                Text(quiz.explanation, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
```

- [ ] **Step 4: New layout in `HomeScreen.kt`** (the module compiles again only after this step, because `HomeScreen.kt` still calls the deleted `RegulationCard`/`TeamsCard`)

- `HomeScreen`: add parameters `onOpenCalc: () -> Unit, onOpenSpeed: () -> Unit, onOpenTypeChart: () -> Unit,` after `onOpenTeams`, and pass them on: `..., onOpenTeams = onOpenTeams, onOpenCalc = onOpenCalc, onOpenSpeed = onOpenSpeed, onOpenTypeChart = onOpenTypeChart,`.
- `HomeContent`: add `onOpenCalc: () -> Unit = {}, onOpenSpeed: () -> Unit = {}, onOpenTypeChart: () -> Unit = {},` after `onOpenTeams`, and replace everything from `if (state.loading) {` to the end of the function with:

```kotlin
    val pad = screenPadding()
    if (state.loading) {
        Column(modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SkeletonBlock(Modifier.fillMaxWidth().height(56.dp), PixelShapes.c4)
            SkeletonBlock(Modifier.fillMaxWidth().height(96.dp))
            SkeletonBlock(Modifier.fillMaxWidth().height(240.dp))
        }
        return
    }
    val searching = state.query.isNotBlank()
    val h = Modifier.padding(horizontal = pad)
    Column(modifier.fillMaxSize().imePadding()) {
        Box(h.padding(top = Spacing.xs, bottom = Spacing.sm)) { SearchBar(state.query, onQuery, focus) }
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            if (state.update.shownRelease() != null) item { UpdateCard(state.update, onUpdate, onConfirmInstall, onDismissUpdate, h) }
            if (searching) {
                val r = state.results
                if (r != null && r.isEmpty) item {
                    EmptyState(R.drawable.ic_search, "No results for “${state.query.trim()}”", "Check the spelling or try a shorter name.", h)
                } else if (r != null) searchGroups(r, h, onOpenPokemon) { onMessage("Details arrive with the Dex") }
                return@LazyColumn
            }
            item { RegulationStrip(state.regulation, state.rules, onOpenRegulation, h) }
            item { ContinueCalcCard(state.lastCalc, onOpenCalc, h) }
            item {
                QuickTools(
                    listOf(
                        QuickTool("Damage calc", PixelIcons.calc, onOpenCalc),
                        QuickTool("Stat tiers", PixelIcons.bars, onOpenSpeed),
                        QuickTool("Team builder", PixelIcons.teams, onOpenTeams),
                        QuickTool("Type chart", PixelIcons.shield, onOpenTypeChart),
                    ),
                    h,
                )
            }
            item {
                Column {
                    SectionHeader("My teams", h)
                    TeamsRow(state.teams, onOpenTeam, onOpenTeams, pad)
                }
            }
            item {
                Column {
                    SectionHeader("Recent & favourites", h)
                    PokemonShelf(state.recent, state.favorites, onOpenPokemon, pad)
                }
            }
            state.quiz?.let { q ->
                item {
                    Column(h) {
                        SectionHeader("Daily quiz")
                        QuizCard(q, state.quizAnswer, onQuizAnswer)
                    }
                }
            }
        }
    }
}
```

- Delete the private `SectionHeader(text, modifier)` function in this file (the design-system one replaces it). In `ResultRow` and `NamedDescRow` replace `spacedBy(12.dp)` with `spacedBy(Spacing.md)`.
- Imports: `androidx.compose.foundation.layout.PaddingValues`, `app.pokihelp.core.designsystem.Spacing`, `app.pokihelp.core.designsystem.screenPadding`, `app.pokihelp.core.designsystem.art.PixelIcons`, `app.pokihelp.core.designsystem.components.SectionHeader`, `app.pokihelp.core.domain.damage.VerdictKind`; delete unused `heading`/`semantics` imports if nothing else uses them.
- Previews: `previewState` gains `recent = previewSpecies.values.take(4), favorites = listOf(previewSpecies.getValue("incineroar"))` and, for the saved-calc preview, `lastCalc = LastCalcSummary(previewSpecies.getValue("garchomp"), "Earthquake", previewSpecies.getValue("incineroar"), "46.5–55.4%", "7.8% 2HKO", VerdictKind.CHANCE)` (make it a `previewState` parameter `lastCalc: LastCalcSummary? = null`). Keep `HomeLight`/`HomeDark`, pass the summary to `HomeDark`, and add:
  ```kotlin
  @Preview(showBackground = true, heightDp = 1500, widthDp = 320, fontScale = 1.3f) @Composable private fun HomeNarrowLargeText() =
      PreviewHome(false, previewState())
  ```

- [ ] **Step 5: Wire callbacks in `ui/PokiHelpAppUi.kt`**

In `composable(Routes.HOME)`, after `onOpenTeams = { goTop(Routes.TEAMS) },` add:

```kotlin
                                            onOpenCalc = { goTop(Routes.CALC) }, // the Calc VM restores the saved calc itself
                                            onOpenSpeed = { if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.SPEED) { launchSingleTop = true } },
                                            onOpenTypeChart = { if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(Routes.TYPE_CHART) { launchSingleTop = true } },
```

- [ ] **Step 6: Run the tile test, then build and run all tests**

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest --tests "app.pokihelp.feature.home.QuickToolColumnsTest"`
Expected: PASS.

Run: `JAVA_HOME=C:/Java/jdk-17 ./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL; all tests pass.

- [ ] **Step 7: Device check (spec §8)**

On emulator `cma_16`, install the debug APK and capture:
1. Home at 411dp/1.0 and at 320dp/1.3 (set width with `adb shell wm density $((<width_px>*160/<dp>))` after reading `adb shell wm size`; `adb shell settings put system font_scale 1.3`).
2. Home in landscape (rail shown; tiles in one row of four).
3. Home in dark mode (`adb shell cmd uimode night yes`).
4. Home with no saved calc (fresh install: "Start a damage calc") and with one (change a value in Calc, wait a second, go back to Home: attacker sprite, "Attacker · Move", "vs Defender", range, KO badge; tap it: Calc opens with that calc).
5. Recent after opening two Pokémon; Favourites after starring one; both empty states on a fresh install.
6. Type chart from the Type chart tile, Defending with two types and Attacking with one; rotate and check the selection stays.
7. Stat tiers and Team builder tiles open their screens; the teams row scrolls with the next card peeking and ends with New team.

Check for each: no truncated words or mid-word breaks, every tap target at least 48dp, tiles in a row equal height. Restore: `adb shell wm density reset`, `adb shell settings put system font_scale 1.0`, `adb shell cmd uimode night no`.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/app/pokihelp/feature/home/ app/src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt app/src/test/java/app/pokihelp/feature/home/QuickToolColumnsTest.kt
git commit -m "Rebuild Home as a command center: regulation strip, last calc, quick tools, teams row, recent and favourites, compact quiz" -m "Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

## Spec rulings made while planning

1. **"Square" quick tiles** are equal-size tiles (min 72dp, a row shares the tallest height), not 1:1. On a 411dp phone a 1:1 tile in a 2x2 grid is about 190dp tall, which breaks the spec §2 compact rule.
2. **Regulation strip summary "(format, level)"**: `Rules` has no battle format, and Doubles/Singles is already in the top bar, so the summary is "Champions · Level 50 · 66 SP" (the old card's line).
3. **Damage range**: uses the Calc screen's `formatRange` ("46.5–55.4%", one decimal, en dash) instead of the spec's example "85-100%", so Home and Calc read the same.
4. **Snapshot type**: `CalcInputs`, `Side` and `Field` themselves become `@Serializable`; no separate snapshot class.
5. **Type chart pickers** use `PixelFilterChip` (48dp target, check icon when picked). `TypeChip` cannot be tapped, is 24dp tall and shows no selected state. Results still show `TypeChip`s inside `WeaknessGroup`, which gets an optional `word` for the attacking labels.
6. **SectionHeader scope**: only headers between blocks on a screen. Card titles, Calc's ATTACKER/DEFENDER labels, the Field toggle, Team editor card titles and bottom-sheet titles stay. Detail's move list keeps 16dp to stay aligned with its column header.
7. **Narrow-aware screen padding** did not exist as a helper, so `screenPadding()` is added (16dp, 12dp under 360dp).
8. **Task order**: `SectionHeader` and the layout sweep come before the Type chart and Home UI, because both use them.
9. **"+ New team" tile** is the existing `PixelButton` with a plus icon at the end of the teams row.
10. **Recent and Favourites empty states** are one line of body text, not `EmptyState`: that component's 72dp art and 24dp padding would be oversized inside a row.
11. **Favourites order**: by dex number, then name. The stored set has no order.
12. **Opening state is not saved**: the calc's first state (restored or default) is skipped, so Home shows "Start a damage calc" until the user changes something in Calc. A format toggle counts as a change.
13. **Recent is written once per opened id**, when the detail view model is created. Switching forms inside Detail does not add more entries.
14. **Home's last-calc card uses the saved field as stored**. Calc re-applies the current format when it restores, as the spec requires; Home does not, because the spec's Home flow list has no format.
15. **Quiz compacting**: the "Today" badge and header row are removed, and the heading becomes `SectionHeader("Daily quiz")`. Answer chips go from 44dp to 48dp to meet the touch-target rule.
16. **SampleRepository** stays because `DetailScreen` uses it. The Meta tab is still the coming-soon screen. `HomeViewModel` no longer takes it.
17. **Bottom sheets** are out of the layout sweep. The spec lists screens only.
