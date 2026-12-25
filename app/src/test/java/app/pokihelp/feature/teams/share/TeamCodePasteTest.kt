package app.pokihelp.feature.teams.share

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.parseShowdownTeam
import app.pokihelp.feature.teams.readPastedTeam
import app.pokihelp.feature.teams.shareActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wisp idea 17: "Copy team code" on the team menu, and Teams' "Paste team" takes a pasted code as well as Showdown text. */
class TeamCodePasteTest {
    private val data = RealData.data

    private val paste = """
        Garchomp @ Life Orb
        Ability: Rough Skin
        EVs: 2 HP / 32 Atk / 32 Spe
        Jolly Nature
        - Earthquake
        - Dragon Claw
        - Protect
        - Rock Slide

        Incineroar @ Sitrus Berry
        Ability: Intimidate
        EVs: 32 HP / 32 Def / 2 SpD
        Careful Nature
        - Fake Out
        - Flare Blitz
        - Parting Shot
        - Knock Off
    """.trimIndent()

    private val team = Team("t1", "Sun Squad", parseShowdownTeam(paste, data).slots + List(4) { TeamSlot() })

    @Test fun aPastedCodeReadsAsTheTeamWithItsName() {
        val code = teamCodeToCopy(team, data)!!
        assertTrue(code.startsWith(TEAM_CODE_PREFIX))
        val r = readPastedTeam("  $code\n", data)!! // clipboards add spaces and new lines
        assertEquals("Sun Squad", r.name)
        assertEquals(listOf("garchomp", "incineroar"), r.slots.map { it.speciesId })
        assertEquals(team.slots.take(2), r.slots)
    }

    @Test fun showdownTextStillPastes() = assertEquals(listOf("garchomp", "incineroar"), readPastedTeam(paste, data)!!.slots.map { it.speciesId })

    @Test fun aBrokenCodeOrPlainWordsAreNotATeam() {
        assertNull(readPastedTeam("PKH1:AAAA", data))
        assertNull(readPastedTeam("PKH1:not*base64!", data))
        assertNull(readPastedTeam("hello", data))
        assertNull(readPastedTeam("", data))
    }

    @Test fun anEmptyTeamHasNoCodeToCopy() = assertNull(teamCodeToCopy(Team("e", "Empty", List(6) { TeamSlot() }), data))

    @Test fun theTeamMenuOffersCopyTeamCodeNextToTheOtherCopy() = assertEquals(
        listOf("Copy Showdown text", "Copy team code", "Share as text", "Share as image", "Show QR code"),
        shareActions({}, {}, {}, {}, {}).map { it.label },
    )
}
