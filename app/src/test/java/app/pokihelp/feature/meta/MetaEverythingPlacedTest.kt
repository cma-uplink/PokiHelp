package app.pokihelp.feature.meta

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Frames 50–53 (M5): every word, note, state and source piece the Meta tab showed before the redesign is still placed. */
class MetaEverythingPlacedTest {
    private fun src(name: String) = File("src/main/java/app/pokihelp/feature/meta/$name").readText()
    private val screen = src("MetaScreen.kt")
    // MetaLogic.kt too: SP_NOTE is declared there and shown by the tournament sheet.
    private val all = listOf("MetaScreen.kt", "MetaSourceHeader.kt", "UsageRows.kt", "MoverRows.kt", "WatchlistUi.kt", "MetaUi.kt", "MetaLogic.kt", "TourLibrary.kt", "TourLibraryUi.kt", "MetaPieces.kt", "UsageTab.kt", "TierViews.kt", "TournamentScreen.kt", "WatchFixes.kt")
        .joinToString("\n") { src(it) }

    @Test fun everythingIsPlaced() {
        for (s in listOf(
            "Search Pokémon", "No Pokémon match", "No big changes since last month.", "No big changes on the ladder since then.",
            "None this month.", "None since then.", "Not enough days yet", "Top riser", "Rising", "Falling", "New", "Usage", "Change",
            "Show Doubles", "Open ", "About this data", "CHECK_DATA", "Updated",
            "Source", "Open the source", "BATTLE_DATA_CREDIT", "TrendLine(", "New on list", "Find counters", "DataStatusLink(", "TierShareSheet(", "AskForTopSets(", "usageSetLine(", "compareNote(", "compareMonth(", "liveCompareText(",
            "tournamentFacts(", "hiddenTeamsNote(", "copySpoken(", "teamSpoken(", "recordText(", "answerText(", "safeLink(", "SAMPLE_LABEL",
            "meta::shownUsage", "bestUsageFlow(",
            // Wisp idea 12: the event cards became one library of team rows; the tournament page keeps the event view.
            "COPY_TO_MY_TEAMS", "PLAN_AGAINST", "WITH_CHIP", "WITHOUT_CHIP", "NO_TEAMS_MATCH", "libraryMenuTitle(",
        )) assertTrue(s, s in all)
        for (name in listOf(
            "LADDER_NOTE", "RANK_ONLY_NOTE", "SP_NOTE", "WATCH_NOTE", "WATCH_RULE", "WATCH_EMPTY_TEAM", "NO_GAPS", "LOAD_TITLE", "LOAD_BODY", "NO_MONTHLY_TITLE",
            "NO_MONTHLY_BODY", "DOUBLES_ONLY", "SINGLES_TEAMS_BODY", "LIVE_NO_BIG_CHANGES",
        )) assertTrue("$name is declared and used", Regex("\\b$name\\b").findAll(all).count() >= 2)
    }

    @Test fun theTabsAreFixed() {
        assertFalse("scrollable = true" in screen)
        assertTrue("PixelTabRow(META_TABS" in screen)
    }
}
