package app.pokihelp.feature

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source guards for the 0.20 "fewer taps" items that live in Compose code (23, 24, 25, 28, 29, 33, 35, 37, 38). */
class FewerTapsScanTest {
    private val main = File("src/main/java/app/pokihelp")
    private fun src(path: String) = File(main, path).readText()
    private fun ktFiles() = main.walkTopDown().filter { it.extension == "kt" }

    /** Item 35: one word per action. Retry is "Try again"; the old labels must not come back on a button. */
    @Test fun retryButtonsSayTryAgain() {
        val old = Regex("""PixelButton\(\s*"(Retry|Check now)"|else "(Retry|Check now)"""")
        val left = ktFiles().filter { old.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertTrue("say \"Try again\" (or \"Check data\" to ask for new data): $left", left.isEmpty())
    }

    @Test fun undoHintsEndWithAFullStop() {
        val bare = Regex(""""You can undo it right after"""")
        val left = ktFiles().filter { bare.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertTrue(left.toString(), left.isEmpty())
    }

    @Test fun oneListClearsSayClear() {
        assertFalse("\"Clear recent\"" in src("feature/calc/SavedTab.kt"))
        assertFalse("PixelButton(\"Clear all\", onClearAll" in src("feature/dex/SearchUi.kt"))
    }

    /** Item 23: every search bar has the clear X unless a caller opts out; item 25: Search closes the keyboard. */
    @Test fun searchBarsClearAndCloseTheKeyboard() {
        val bar = src("core/designsystem/components/PixelSearchBar.kt")
        assertTrue("onClear: (() -> Unit)? = { onQueryChange(\"\") }" in bar)
        assertTrue("keyboard?.hide(); onSearch()" in bar)
        val optOut = ktFiles().filter { Regex("""PixelSearchBar\([^\n]*onClear = null""").containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertTrue("no bar drops its clear X: $optOut", optOut.isEmpty())
    }

    @Test fun draggingResultsClosesTheKeyboard() {
        for (f in listOf("feature/dex/DexScreen.kt", "feature/calc/CalcPickers.kt", "feature/teams/page/PokemonPicker.kt", "feature/teams/page/PickerSheet.kt", "feature/meta/MetaScreen.kt")) {
            assertTrue(f, ".hideKeyboardOnDrag()" in src(f))
        }
    }

    /** Item 24: the bar and the rail both send a re-tap to the open tab's screen, and all five screens listen. */
    @Test fun reTappingATabScrollsItsScreen() {
        val shell = src("ui/PokiHelpAppUi.kt")
        assertEquals(2, Regex("""\{ i -> barTap\(tabs\[i]\.route\) }""").findAll(shell).count())
        for (r in listOf("HOME", "DEX", "CALC", "TEAMS", "META")) assertTrue(r, "reselects.of(Routes.$r)" in shell)
        for (f in listOf("feature/home/HomeScreen.kt", "feature/dex/DexScreen.kt", "feature/calc/CalcScreen.kt", "feature/teams/TeamsScreen.kt", "feature/meta/MetaScreen.kt")) {
            assertTrue(f, "ScrollToTopOn(scrollToTop" in src(f))
        }
        assertTrue("onAtTop = { focusSearch() }" in src("feature/dex/DexScreen.kt"))
    }

    /** Item 28: one grid state per Dex tab. */
    @Test fun eachDexTabKeepsItsPlace() {
        val dex = src("feature/dex/DexScreen.kt")
        assertTrue("DexTab.entries.map { rememberLazyGridState() }" in dex)
        assertTrue("grids[f.tab.ordinal]" in dex)
    }

    /**
     * Item 29 had the long pickers open focused; since 0.35.0 every picker opens on its list with no keyboard over it, and the
     * centred picker card (2026-12-26) keeps that rule: the search focuses only when tapped.
     */
    @Test fun longPickersOpenWithoutTheKeyboard() {
        for (f in listOf("feature/calc/CalcPickers.kt")) assertTrue(f, "requestFocus()" !in src(f))
    }

    /** The owner, 2026-12-25: the team's Choose Pokémon opens on the list, with no keyboard over it. */
    @Test fun theTeamPickerOpensWithoutTheKeyboard() {
        assertTrue("requestFocus()" !in src("feature/teams/page/PokemonPicker.kt"))
    }

    /** Opening it must not land halfway down: the order may change only before a finger scrolls, and then it goes to the top. */
    @Test fun theTeamPickerOpensAtTheTop() {
        val s = src("feature/teams/page/PokemonPicker.kt")
        assertTrue("DragInteraction.Start" in s && "LaunchedEffect(rows.firstOrNull()?.id) { if (!touched) list.scrollToItem(0) }" in s)
    }

    @Test fun calcPickersOfferYourTeams() {
        val s = src("feature/calc/CalcScreen.kt")
        assertTrue("fromTeams = picks.map { it.first }" in s)
        assertTrue("actions.onTeamSet(side, it.second)" in s)
    }

    /** Item 33: the Usage search lives next to the tab, so another tab's visit keeps it. */
    @Test fun metaUsageSearchIsKeptAtScreenLevel() {
        val s = src("feature/meta/MetaScreen.kt")
        assertTrue("var usageQuery by rememberSaveable" in s)
        assertFalse("var query by rememberSaveable" in s)
    }

    /** Item 32: no "can't be undone" sheet before deleting a match. */
    @Test fun deletingAMatchOffersUndo() {
        assertFalse("This can't be undone." in src("feature/ranked/MatchLogScreen.kt"))
        assertTrue("restoredMatches(l, rec, at)" in src("ui/PokiHelpAppUi.kt"))
    }

    /** Item 37: each team page tab keeps its own scroll (saved across rotation and process death). */
    @Test fun teamPageRemembersEachTabsScroll() {
        val s = src("feature/teams/page/TeamPage.kt")
        assertTrue("rememberSaveable { IntArray(TeamTab.entries.size) }" in s)
        assertFalse("LaunchedEffect(tab) { scroll.scrollTo(0) }" in s)
    }

    /** Item 38: a long press on a team card opens its options, with a TalkBack action and feedback. */
    @Test fun teamCardsLongPressForOptions() {
        assertTrue("onLongClick = { teamOptions = t.id }, onLongClickLabel = \"Options\"" in src("feature/teams/TeamsScreen.kt"))
        val card = src("core/designsystem/components/TeamCard.kt")
        assertTrue("onLongClickLabel = onLongClickLabel" in card && "fire(Feedback.Select); onLongClick()" in card)
    }
}
