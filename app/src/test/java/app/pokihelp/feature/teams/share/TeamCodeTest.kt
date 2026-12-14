package app.pokihelp.feature.teams.share

import app.pokihelp.RealData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.qr.QrCode
import app.pokihelp.feature.teams.parseShowdownTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater

class TeamCodeTest {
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

        Sinistcha @ Leftovers
        Ability: Hospitality
        EVs: 32 HP / 2 Def / 32 SpD
        Bold Nature
        - Matcha Gotcha
        - Rage Powder
        - Trick Room
        - Strength Sap

        Kingambit @ Black Glasses
        Ability: Defiant
        EVs: 32 HP / 32 Atk / 2 Spe
        Adamant Nature
        - Kowtow Cleave
        - Sucker Punch
        - Iron Head
        - Protect

        Whimsicott @ Focus Sash
        Ability: Prankster
        EVs: 2 HP / 32 SpA / 32 Spe
        Timid Nature
        - Tailwind
        - Moonblast
        - Encore
        - Light Screen

        Archaludon @ Assault Vest
        Ability: Stamina
        EVs: 32 HP / 32 SpA / 2 SpD
        Modest Nature
        - Electro Shot
        - Draco Meteor
        - Flash Cannon
        - Body Press
    """.trimIndent()

    private fun team(name: String = "Rain [VGC] Balance"): Team {
        val r = parseShowdownTeam(paste, data)
        assertEquals("the fixture must be six known Pokémon: ${r.notes}", TEAM_SIZE, r.slots.size)
        return Team("t", name, r.slots)
    }

    @Test fun roundTripKeepsNameAndEverySet() {
        val t = team()
        val code = encodeTeamCode(t, data)
        assertTrue(code.startsWith(TEAM_CODE_PREFIX))
        assertTrue("url-safe, no padding: $code", code.removePrefix(TEAM_CODE_PREFIX).all { it.isLetterOrDigit() || it == '-' || it == '_' })
        val back = scanTeam(code, data)!!
        assertEquals("Rain [VGC] Balance", back.name)
        assertEquals(t.slots, back.slots)
        assertTrue(back.notes.toString(), back.notes.isEmpty())
    }

    @Test fun aFullTeamFitsAComfortableQrVersion() {
        val code = encodeTeamCode(team(), data)
        assertTrue("shorter than the plain text: ${code.length}", code.length < teamCodeText(team(), data).length)
        // Six full sets with long move names: about 660 characters, version 20 (97 modules), still easy for a phone camera.
        val v = QrCode.encode(code).version
        assertTrue("version $v", v <= 20)
    }

    @Test fun blankNameStaysBlank() {
        assertNull(scanTeam(encodeTeamCode(team(name = "  "), data), data)!!.name)
    }

    @Test fun plainShowdownTextIsAcceptedToo() {
        val r = scanTeam(paste, data)!!
        assertEquals(6, r.slots.size)
    }

    @Test fun nonTeamCodesAreRejected() {
        assertNull(scanTeam("https://example.com", data))
        assertNull(scanTeam("PKH1:not*base64!", data))
        assertNull(scanTeam("PKH1:AAAA", data))
        assertNull(scanTeam("", data))
    }

    @Test fun aCodeThatInflatesTooFarIsRejected() {
        val big = ByteArray(200_000) { 'a'.code.toByte() }
        val d = Deflater(Deflater.BEST_COMPRESSION, true).apply { setInput(big); finish() }
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        assertNull(decodeTeamCode(TEAM_CODE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())))
    }
}
