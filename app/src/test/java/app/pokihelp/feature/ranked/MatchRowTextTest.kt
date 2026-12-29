package app.pokihelp.feature.ranked

import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import org.junit.Assert.assertEquals
import org.junit.Test

/** A match log row names the team it was played with, and says the rest in one sentence for TalkBack. */
class MatchRowTextTest {
    private fun m(teamId: String?, teamName: String) = MatchRecord("a", 0L, BattleFormat.DOUBLES, MatchResult.WIN, teamId = teamId, teamName = teamName)

    @Test fun theRowNamesItsTeam() {
        assertEquals("Rain Balance", matchTeamName(m("t", "Rain Balance")))
        assertEquals("No team", matchTeamName(m(null, "")))
        assertEquals("Untitled team", matchTeamName(m("t", ""))) // a saved team with no name
        assertEquals("Old rain", matchTeamName(m(null, "Old rain"))) // the name it had stays
    }

    @Test fun onlyTheirLeadsSayWhoseTheyAre() {
        assertEquals("They led", leadsLabel(m("t", "Rain").copy(oppLeads = listOf("garchomp"))))
        assertEquals("Leads", leadsLabel(m("t", "Rain").copy(myLeads = listOf("pelipper"), oppLeads = listOf("garchomp"))))
        assertEquals("Leads", leadsLabel(m("t", "Rain").copy(myLeads = listOf("pelipper"))))
    }

    @Test fun theRowIsOneSentence() {
        val full = m("t", "Rain").copy(rating = 1612, oppPreview = listOf("garchomp", "kingambit"), myLeads = listOf("pelipper"), oppLeads = listOf("garchomp"))
        assertEquals("Win. Rain. rating 1612, +14. against Garchomp, Kingambit. you led Pelipper. they led Garchomp", matchSpoken(RealData.data, full, 14))
        assertEquals("Win. Rain. rating 1612, \u221215. against Garchomp, Kingambit. you led Pelipper. they led Garchomp", matchSpoken(RealData.data, full, -15))
        assertEquals("Win. No team", matchSpoken(RealData.data, m(null, ""), null))
    }
}
