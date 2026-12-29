package app.pokihelp.feature.tracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** Guard: what the tracker could do before design 0.51 and no board shows is still there. */
class TrackerStillPlacedTest {
    /** Every tracker source without imports, comments and function declaration lines, so a piece must be used, not just declared. */
    private val sources = File("src/main/java/app/pokihelp/feature/tracker").listFiles { f -> f.extension == "kt" }!!.map { f ->
        f.readLines().filterNot { l -> l.trimStart().let { it.startsWith("import ") || it.startsWith("//") || it.startsWith("*") || it.startsWith("/*") || Regex("^(private |internal )?fun ").containsMatchIn(it) } }.joinToString("\n")
    }
    private fun missing(vararg pieces: String) = pieces.filter { piece -> sources.none { piece in it } }

    @Test fun setUpAndPreview() = assertEquals(emptyList<String>(), missing(
        "\"Doubles\"", "\"Singles\"", "Best of 3", "onClearOpponents", "PasteSheet(", "SETUP_HELP", "PREVIEW_HELP", "BATTLE_HELP", "BROKEN_LOG",
        "A saved battle couldn't be read.", "Couldn't read the saved battle.", "ResumeDialog(", "GuessTable(", "EarlierGames(", "ReasonList(", "SampleTag(", ".shiny",
    ))

    @Test fun battle() = assertEquals(emptyList<String>(), missing(
        "ENGINE_ERROR", "NoUsageNote(", "statusWarnings(", "SourceRow(", "MISFIT_TEXT", "HARD_TO_READ_TEXT", "ADVISOR_NOTE", "One of yours faints first", "charges first",
        "fieldSummary(", "speedRangeText(", "observedSpeed(", "statusChoices(", "statusNote(", "ProSwitchBar(", "SeenRows(", "megaChoices(", "openCalc(", "trackerMatches(",
    ))

    @Test fun ending() = assertEquals(emptyList<String>(), missing("End without saving", "Replace the oldest match", "onNextGame", "onEndSet", "SavedSheet("))

    @Test fun tilesDropTheSidePrefix() = assertFalse(sources.any { "\"Yours · \"" in it || "\"Theirs · \"" in it })
}
