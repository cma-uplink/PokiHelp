package app.pokihelp.feature.ranked

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import org.junit.Assert.assertEquals
import org.junit.Test

/** A match log row says whose is whose: the team line is yours, the six sprites under it are theirs. */
class MatchRowTextTest {
    private fun m(teamId: String?, teamName: String) = MatchRecord("a", 0L, BattleFormat.DOUBLES, MatchResult.WIN, teamId = teamId, teamName = teamName)

    @Test fun theTeamLineSaysItIsYours() {
        assertEquals("Your team: Rain Balance", matchTeamLine(m("t", "Rain Balance")))
        assertEquals("Your team: none", matchTeamLine(m(null, "")))
        assertEquals("Your team: Untitled team", matchTeamLine(m("t", ""))) // a saved team with no name
    }
}
