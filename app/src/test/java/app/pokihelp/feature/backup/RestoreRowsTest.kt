package app.pokihelp.feature.backup

import app.pokihelp.feature.teams.ExtrasRestored
import app.pokihelp.feature.teams.MergeResult
import app.pokihelp.feature.collection.OwnedAdded
import app.pokihelp.feature.teams.PartAdded
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** What the "Restored" sheet says: every part that came back and every part that didn't. */
class RestoreRowsTest {
    private val none = MergeResult(emptyList(), 0, 0, 0)

    @Test fun theTitleHasTheDayTheFileWasMade() {
        assertEquals("Backup from 14 Dec 2026", restoreTitle(RestoreReport(none, savedAt = LocalDate.of(2026, 12, 14))))
        assertEquals("a file from an older version", "Backup restored", restoreTitle(RestoreReport(none)))
    }

    @Test fun teamsSayCopiesAndWhatWasHere() {
        assertEquals(
            listOf(RestoreRow("Teams", 2, "1 added as a copy · 3 were here already"), RestoreRow("Could not be read", 1, problem = true)),
            restoreRows(RestoreReport(MergeResult(emptyList(), 1, 1, 3), skipped = 1)),
        )
        assertEquals(listOf(RestoreRow("Teams", 0, "1 was here already")), restoreRows(RestoreReport(none.copy(alreadyHere = 1))))
        assertEquals(listOf(RestoreRow("Teams", 1)), restoreRows(RestoreReport(none.copy(added = 1))))
    }

    @Test fun partsAreCountedOrJustDone() {
        val r = RestoreReport(none.copy(added = 12), owned = OwnedAdded(emptyList(), 8, 2), extras = ExtrasRestored(listOf(PartAdded("settings"), PartAdded("matches", 118), PartAdded("seasons", 1))))
        assertEquals(
            listOf(
                RestoreRow("Teams", 12), RestoreRow("Matches", 118), RestoreRow("Pokémon in My Pokémon", 8), RestoreRow("Builds in My Pokémon", 2),
                RestoreRow("Seasons", 1), RestoreRow("Settings", done = true),
            ),
            restoreRows(r),
        )
    }

    @Test fun nothingNewIsSaid() = assertEquals(listOf(RestoreRow("Nothing new in this backup")), restoreRows(RestoreReport(none)))

    @Test fun whatDidNotComeBackIsNamed() {
        val r = RestoreReport(null, ownedFailed = true, extras = ExtrasRestored(failed = listOf("seasons"), noRoom = 4, noTeam = 1))
        assertEquals(
            listOf(
                RestoreRow("Nothing new in this backup"), RestoreRow("No room for", 4, problem = true), RestoreRow("Team versions left out", 1, "The team is not here", problem = true),
                RestoreRow("Could not restore teams, My Pokémon and seasons", problem = true),
            ),
            restoreRows(r),
        )
    }
}
