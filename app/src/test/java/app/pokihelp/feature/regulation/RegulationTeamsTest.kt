package app.pokihelp.feature.regulation

import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.LegalIds
import app.pokihelp.core.data.meta.Regulation
import app.pokihelp.core.data.meta.RegulationFile
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegulationTeamsTest {
    private val old = Regulation("regmd", "Reg M-D", "2026-12-02", "2027-03-03", legal = LegalIds(listOf("incineroar", "rillaboom", "sneasler"), listOf("sitrusberry", "whiteherb")))
    private val new = Regulation(
        "regme", "Reg M-E", "2027-03-03", null, LegalIds(listOf("zacian", "miraidon")), LegalIds(listOf("incineroar"), listOf("whiteherb")),
        LegalIds(listOf("rillaboom", "sneasler", "zacian", "miraidon"), listOf("sitrusberry")),
    )
    private val file = RegulationFile(1, 1, "2027-03-03", "s", "", listOf(old, new))
    private fun team(name: String, vararg slots: Pair<String?, String?>) = Team(name, name, slots.map { TeamSlot(speciesId = it.first, item = it.second) })
    private val rain = team("Rain", "rillaboom" to "sitrusberry", null to "whiteherb")
    private val sun = team("Sun", "incineroar" to "sitrusberry", "sneasler" to "whiteherb")
    private fun name(id: String) = id.replaceFirstChar { it.uppercase() }

    @Test fun namesWhatTheNewRegulationTookOut() =
        assertEquals(listOf(TeamUnder("Rain", "Rain", emptyList()), TeamUnder("Sun", "Sun", listOf("Incineroar", "Whiteherb"))), teamsUnder(listOf(rain, sun, team("Empty", null to null)), new, file, ::name))

    /** Battle-only and cosmetic forms are in no list: not knowing one is no reason to call a team illegal. */
    @Test fun aFormNoListKnowsIsNotOut() = assertEquals(emptyList<String>(), teamsUnder(listOf(team("Forms", "palafinhero" to null)), new, file, ::name).single().out)

    @Test fun oneSentenceForAllTeams() {
        fun u(name: String, vararg out: String) = TeamUnder(name, name, out.toList())
        assertNull(teamsUnderText(emptyList()))
        assertEquals("Your team is legal.", teamsUnderText(listOf(u("A"))))
        assertEquals("All 3 of your teams are legal.", teamsUnderText(listOf(u("A"), u("B"), u("C"))))
        assertEquals("Sun needs a change: Incineroar, White Herb.", teamsUnderText(listOf(u("A"), u("Sun", "Incineroar", "White Herb"))))
        assertEquals("2 of your 3 teams need a change.", teamsUnderText(listOf(u("A", "x"), u("B", "y"), u("C"))))
    }

    @Test fun homeTellsOfANewRegulationForTwoWeeksUntilSeen() {
        fun news(day: String, seen: String?) = regulationNews(file, seen, listOf(rain, sun), LocalDate.parse(day), ::name)
        assertEquals(RegulationNews("regme", "Regulation M-E has started", "2 new Pokémon, 1 removed. Sun needs a change: Incineroar, Whiteherb."), news("2027-03-04", "regmd"))
        assertNull("seen", news("2027-03-04", "regme"))
        assertNull("not started", news("2027-03-01", "regmd"))
        assertEquals("regme", news("2027-03-16", "regmd")?.id)
        assertNull("two weeks later", news("2027-03-17", "regmd"))
    }
}
