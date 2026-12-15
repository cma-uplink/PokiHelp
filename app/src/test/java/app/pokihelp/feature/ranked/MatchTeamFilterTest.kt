package app.pokihelp.feature.ranked

import org.junit.Assert.assertEquals
import org.junit.Test

/** The log's team filter: entry 0 is "All teams", and every other entry maps back to its own team. */
class MatchTeamFilterTest {
    private val chips = listOf("a" to "Rain", "" to "No team", "b" to "Sun")

    @Test fun indexAndTeamAgree() {
        assertEquals(0, matchTeamIndex(chips, null))
        assertEquals(null, matchTeamAt(chips, 0))
        chips.forEachIndexed { i, (key, _) ->
            assertEquals(i + 1, matchTeamIndex(chips, key))
            assertEquals(key, matchTeamAt(chips, i + 1))
        }
        assertEquals(0, matchTeamIndex(chips, "gone"))
    }
}
