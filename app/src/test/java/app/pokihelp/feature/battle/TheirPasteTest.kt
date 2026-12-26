package app.pokihelp.feature.battle

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.feature.teams.formatShowdownTeam
import app.pokihelp.feature.teams.share.encodeTeamCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 2, item 3: their six from copied text. */
class TheirPasteTest {
    private val data = RealData.data
    private fun ids(text: String) = theirTeamFromText(text, data).map { it.speciesId }

    @Test fun aListOfNamesInAnySeparator() {
        assertEquals(listOf("incineroar", "rillaboom", "farigiraf", "kingambit"), ids("Incineroar / Rillaboom, Farigiraf\nnot a mon | Kingambit"))
        // Display names work too, and the Species Clause keeps the first of a Pokédex number.
        assertEquals(listOf("indeedeef", "garchomp"), ids("Indeedee-F; Indeedee-M; Garchomp; garchomp"))
        // Items and genders are dropped; "Nickname (Species)" keeps the species.
        assertEquals(listOf("incineroar", "whimsicott"), ids("Kitty (Incineroar) (M) @ Sitrus Berry\nWhimsicott (F)"))
    }

    @Test fun atMostSixAndAMegaComesInAsItsBaseWithTheStone() {
        assertEquals(6, ids("Incineroar, Rillaboom, Farigiraf, Kingambit, Garchomp, Whimsicott, Pelipper").size)
        val mega = theirTeamFromText("Charizard-Mega-Y", data).single()
        assertEquals("charizard", mega.speciesId)
        assertEquals("charizarditey", mega.item)
    }

    @Test fun showdownTextAndTeamCodesKeepTheirSets() {
        val team = Team("x", "Review", BrainFixtures.reviewTeam1)
        val fromText = theirTeamFromText(formatShowdownTeam(team, data), data)
        assertEquals(BrainFixtures.reviewTeam1.map { it.speciesId }, fromText.map { it.speciesId })
        assertTrue("fakeout" in fromText[0].moves)
        assertEquals("intimidate", fromText[0].ability)
        val fromCode = theirTeamFromText(encodeTeamCode(team, data), data)
        assertEquals(fromText, fromCode)
    }

    @Test fun nothingReadableIsEmpty() {
        assertTrue(ids("").isEmpty())
        assertTrue(ids("hello world, good luck").isEmpty())
        assertEquals("Copy their team first: Showdown text, a team code, or their names", PASTE_NOTHING)
    }
}
