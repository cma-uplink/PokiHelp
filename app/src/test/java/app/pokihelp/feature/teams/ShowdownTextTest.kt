package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class ShowdownTextTest {
    private val data = RealData.data

    private val paste = """
        === [gen9championsvgc2026regmd] Rain Balance ===

        Chompy (Garchomp) (M) @ Life Orb
        Ability: Rough Skin
        Level: 50
        Tera Type: Steel
        EVs: 2 HP / 32 Atk / 32 Spe
        Jolly Nature
        IVs: 0 SpA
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
    """.trimIndent()

    @Test fun parsesNicknameGenderItemAbilitySpNatureAndMoves() {
        val r = parseShowdownTeam(paste, data)
        assertEquals("Rain Balance", r.name)
        assertEquals(2, r.slots.size)
        val chomp = r.slots[0]
        assertEquals("garchomp", chomp.speciesId)
        assertEquals("lifeorb", chomp.item)
        assertEquals("roughskin", chomp.ability)
        assertEquals(Stats(2, 32, 0, 0, 0, 32), chomp.sp)
        assertEquals(Nature.JOLLY, chomp.nature)
        assertEquals(listOf("earthquake", "dragonclaw", "protect", "rockslide"), chomp.moves)
        assertEquals(listOf("fakeout", "flareblitz", "partingshot", null), r.slots[1].moves)
        assertTrue("ignored lines leave no notes: ${r.notes}", r.notes.isEmpty())
    }

    @Test fun unknownThingsAreDroppedWithANote() {
        val r = parseShowdownTeam(
            """
            Missingno @ Life Orb
            - Earthquake

            Garchomp @ Mystery Rock
            Ability: Totally Fake Ability
            Bossy Nature
            - Earthquake
            - Totally Fake Move
            """.trimIndent(), data,
        )
        assertEquals(1, r.slots.size)
        val s = r.slots[0]
        assertNull(s.item)
        assertNull(s.ability) // unknown: the player picks, nothing is chosen for them
        assertEquals(Nature.SERIOUS, s.nature)
        assertEquals(listOf("earthquake", null, null, null), s.moves)
        assertEquals(5, r.notes.size) // Missingno, item, ability, nature, move
    }

    @Test fun classicEvSpreadIsConvertedToSp() {
        val r = parseShowdownTeam("Garchomp\nAbility: Rough Skin\nEVs: 252 Atk / 4 SpD / 252 Spe\n- Earthquake", data)
        val sp = r.slots[0].sp
        assertEquals(Stats(0, 32, 0, 0, 1, 32), sp) // (EV + 4) / 8
        assertEquals(1, r.notes.size)
    }

    @Test fun aChangedLevelAndEvsSaySoInShort() {
        val r = parseShowdownTeam("Garchomp @ Life Orb\nAbility: Rough Skin\nLevel: 100\nEVs: 252 Atk / 4 SpD / 252 Spe\nJolly Nature\n- Earthquake", data)
        assertEquals(setOf("Garchomp: level 100 changed to 50", "Garchomp: 508 EVs changed to 65 SP"), r.notes.toSet())
        assertTrue(parseShowdownTeam("Garchomp @ Life Orb\nAbility: Rough Skin\nLevel: 50\n- Earthquake", data).notes.isEmpty())
        assertTrue(parseShowdownTeam("Garchomp @ Life Orb\nAbility: Rough Skin\nLevel: lots\n- Earthquake", data).notes.isEmpty())
    }

    @Test fun megaImportsAsBaseFormHoldingItsStone() {
        val r = parseShowdownTeam("Garchomp-Mega\nAbility: Rough Skin\n- Earthquake", data)
        assertEquals("garchomp", r.slots[0].speciesId)
        assertEquals("garchompite", r.slots[0].item)
        assertEquals(1, r.notes.size)
    }

    @Test fun battleOnlyFormImportsAsItsTeamForm() {
        val r = parseShowdownTeam("Aegislash-Blade @ Leftovers\nAbility: Stance Change\n- King's Shield\n\nMimikyu-Busted\n- Play Rough", data)
        assertEquals(listOf("aegislash", "mimikyu"), r.slots.map { it.speciesId })
        assertEquals("leftovers", r.slots[0].item)
        assertTrue(r.notes.toString(), r.notes.any { "Aegislash-Blade was imported as Aegislash" in it })
        assertTrue(r.notes.toString(), r.notes.any { "Mimikyu-Busted was imported as Mimikyu" in it })
        assertEquals("palafin", parseShowdownSet("Palafin-Hero\n- Jet Punch", data).slot?.speciesId)
    }

    @Test fun keepsOnlySixPokemonAndOneTeam() {
        val seven = (1..7).joinToString("\n\n") { "Garchomp\n- Earthquake" }
        val r = parseShowdownTeam(seven, data)
        assertEquals(6, r.slots.size)
        assertTrue(r.notes.any { "first 6" in it })
        val two = parseShowdownTeam("=== A ===\nGarchomp\n\n=== B ===\nIncineroar", data)
        assertEquals("A", two.name)
        assertEquals(1, two.slots.size)
    }

    @Test fun noPokemonInTextGivesNoSlots() {
        assertTrue(parseShowdownTeam("hello world", data).slots.isEmpty())
        assertTrue(parseShowdownTeam("", data).slots.isEmpty())
    }

    @Test fun formatWritesShowdownLayoutAndRoundTrips() {
        val slots = parseShowdownTeam(paste, data).slots
        val team = Team("t", "Rain Balance", slots + List(4) { app.pokihelp.core.data.TeamSlot() })
        val text = formatShowdownTeam(team, data)
        assertEquals(
            """
            Garchomp @ Life Orb
            Ability: Rough Skin
            Level: 50
            EVs: 2 HP / 32 Atk / 32 Spe
            Jolly Nature
            - Earthquake
            - Dragon Claw
            - Protect
            - Rock Slide
            """.trimIndent(),
            text.substringBefore("\n\n").trimEnd(),
        )
        assertEquals(slots, parseShowdownTeam(text, data).slots)
    }

    @Test fun spSpreadOverOnlyTheTotalStaysSp() {
        val r = parseShowdownTeam("Garchomp\nAbility: Rough Skin\nEVs: 32 HP / 32 Atk / 32 Spe\n- Earthquake", data)
        assertEquals(Stats(32, 32, 0, 0, 0, 2), r.slots[0].sp)
        assertEquals(1, r.notes.size)
    }

    @Test fun megaWithAnotherItemSaysToGiveTheStone() {
        val r = parseShowdownTeam("Garchomp-Mega @ Life Orb\nAbility: Rough Skin\n- Earthquake", data)
        assertEquals("lifeorb", r.slots[0].item)
        assertTrue(r.notes.single(), "give it Garchompite" in r.notes.single())
    }

    @Test fun droppedSetsAddNoNotes() {
        val text = (1..6).joinToString("\n\n") { "Garchomp\nAbility: Rough Skin\n- Earthquake" } + "\n\nGarchomp @ Mystery Rock"
        assertEquals(listOf("Only the first 6 Pokémon were imported (1 more skipped)."), parseShowdownTeam(text, data).notes)
    }

    @Test fun crlfNicknameWithoutGenderAndBlankSeparators() {
        val r = parseShowdownTeam("Chompy (Garchomp)\r\nAbility: Rough Skin\r\n- Earthquake\r\n   \r\nIncineroar\r\nAbility: Intimidate\r\n- Fake Out", data)
        assertEquals(listOf("garchomp", "incineroar"), r.slots.map { it.speciesId })
        assertNull(r.slots[0].item)
        assertEquals("roughskin", r.slots[0].ability)
        assertTrue(r.notes.isEmpty())
    }

    // ---- Single-set helpers ----

    @Test fun parseSetReadsTheFirstSetOfATeamAndSaysSo() {
        val r = parseShowdownSet(paste, data)
        val slot = r.slot!!
        assertEquals("garchomp", slot.speciesId)
        assertEquals("lifeorb", slot.item)
        assertEquals(Nature.JOLLY, slot.nature)
        assertEquals(Stats(2, 32, 0, 0, 0, 32), slot.sp)
        assertEquals(listOf("Only the first Pokémon was used."), r.notes)
    }

    @Test fun parseSetOfOneSetHasNoNotesAndNotesComeFromThatSetOnly() {
        val one = "Incineroar @ Sitrus Berry\nAbility: Intimidate\n- Fake Out\n- Mystery Move"
        val r = parseShowdownSet(one, data)
        assertEquals("incineroar", r.slot!!.speciesId)
        assertEquals(listOf("Fake Out", null), r.slot!!.moves.take(2).map { id -> id?.let { data.movesById[it]?.name } })
        assertEquals(listOf("Incineroar: unknown move \"Mystery Move\" was dropped."), r.notes)
    }

    @Test fun parseSetWithNothingReadable() {
        assertNull(parseShowdownSet("", data).slot)
        assertEquals(listOf("No Pokémon found in the text."), parseShowdownSet("  \n\n", data).notes)
        val junk = parseShowdownSet("hello world", data)
        assertNull(junk.slot)
        assertEquals(1, junk.notes.size)
    }

    @Test fun formatSetRoundTripsAndEmptySlotIsBlank() {
        val slot = parseShowdownSet(paste, data).slot!!
        val text = formatShowdownSet(slot, data)
        assertTrue(text, text.startsWith("Garchomp @ Life Orb\nAbility: Rough Skin\n"))
        assertEquals(slot, parseShowdownSet(text, data).slot)
        assertEquals("", formatShowdownSet(app.pokihelp.core.data.TeamSlot(), data))
    }

    /** Review I6: copy, text share and QR all go through this text. No ability must arrive as no ability, with a word about it. */
    @Test fun aPokemonWithNoAbilitySurvivesTheRoundTrip() {
        val team = teamOf(TeamSlot("venusaur", moves = listOf("gigadrain", null, null, null)), TeamSlot("garchomp", "roughskin"))
        val back = parseShowdownTeam(formatShowdownTeam(team, data), data)
        assertEquals(team.slots.take(2), back.slots)
        assertEquals(listOf("Venusaur: no ability in the text, so pick one."), back.notes)
        val only = teamRoster(data).first { abilityIds(it).size == 1 }
        val one = parseShowdownTeam(only.name, data) // nothing to choose
        assertEquals(only.abilities.slot0, one.slots.single().ability)
        assertEquals(emptyList<String>(), one.notes)
    }

    @Test fun shinyRoundTripsThroughShowdownText() {
        val slot = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "protect", "rockslide"), shiny = true)
        val text = formatShowdownSet(slot, data)
        assertTrue("Level: 50\nShiny: Yes\nEVs: " in text)
        assertEquals(slot, parseShowdownSet(text, data).slot)
        assertFalse("Shiny" in formatShowdownSet(slot.copy(shiny = false), data))
        assertFalse(parseShowdownSet(text.replace("Shiny: Yes", "Shiny: No"), data).slot!!.shiny)
    }
}
