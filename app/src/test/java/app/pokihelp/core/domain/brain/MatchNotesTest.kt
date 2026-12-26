package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 2: the battle notes respect priority blockers, Psychic Terrain, Trick Room, the weather war, Intimidate and Fake Out immunity. */
class MatchNotesTest {
    private fun m(slot: TeamSlot) = memberFacts(data, slot)!!
    private fun notes(bring: List<TeamSlot>, theirs: List<TeamSlot>, max: Int = 10) = matchNotes(data, bring.map(::m), theirs.map(::m), max)
    private fun texts(bring: List<TeamSlot>, theirs: List<TeamSlot>) = notes(bring, theirs).map { it.text }

    private val incineroar = mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", ability = "intimidate")
    private val garchomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", ability = "roughskin")
    private val rillaboom = mon("rillaboom", "fakeout", "woodhammer", "grassyglide", "uturn", ability = "grassysurge")
    private val farigiraf = mon("farigiraf", "trickroom", "hypervoice", "psychic", "protect", ability = "armortail")
    private val kingambit = mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", ability = "defiant")
    private val whimsicott = mon("whimsicott", "moonblast", "tailwind", "encore", "protect", ability = "prankster")

    @Test fun armorTailBlocksYourPriority() {
        val t = texts(listOf(incineroar, kingambit), listOf(farigiraf))
        assertTrue(t.toString(), "Their Farigiraf's Armor Tail blocks your Fake Out and Sucker Punch" in t)
    }

    @Test fun anUnknownAbilityIsOnlyAPossibleBlocker() {
        val bare = mon("farigiraf", "hypervoice").copy(ability = null)
        val t = texts(listOf(incineroar), listOf(bare))
        assertTrue(t.toString(), "Their Farigiraf may have Armor Tail: it blocks your Fake Out" in t)
        // A Farigiraf known to run another ability blocks nothing.
        assertFalse(texts(listOf(incineroar), listOf(mon("farigiraf", "hypervoice", ability = "cudchew"))).any { "Armor Tail" in it })
    }

    @Test fun psychicTerrainBlocksPriorityOnGroundedTargets() {
        val indeedee = mon("indeedeef", "followme", "psychic", "helpinghand", "protect", ability = "psychicsurge")
        assertTrue("Their Indeedee-F's Psychic Terrain blocks your Fake Out on grounded targets" in texts(listOf(incineroar), listOf(indeedee)))
    }

    @Test fun pranksterFailsOnDarkTypes() {
        val t = texts(listOf(whimsicott), listOf(kingambit))
        assertTrue(t.toString(), t.any { it.startsWith("Your Whimsicott's Prankster moves fail on their Kingambit") })
    }

    @Test fun yourBlockerStopsTheirPriority() {
        val n = notes(listOf(farigiraf), listOf(incineroar, kingambit))
        val mine = n.first { it.key.startsWith("note:myblock") }
        assertEquals("Your Farigiraf's Armor Tail blocks their Fake Out and Sucker Punch", mine.text)
        assertEquals(Tone.GOOD, mine.tone)
    }

    @Test fun theirTrickRoomSaysHowToStopIt() {
        // No stopper: hit it. Fake Out is no answer to a setter with Armor Tail of its own.
        assertTrue("Their Farigiraf sets Trick Room: hit it hard on turn 1" in texts(listOf(incineroar, garchomp), listOf(farigiraf)))
        val noBlock = farigiraf.copy(ability = "cudchew")
        assertTrue("Their Farigiraf sets Trick Room: Fake Out it with Incineroar on turn 1" in texts(listOf(incineroar, garchomp), listOf(noBlock)))
        val taunter = mon("whimsicott", "moonblast", "taunt", "tailwind", "protect", ability = "prankster")
        assertTrue("Their Farigiraf sets Trick Room: Taunt it with Whimsicott on turn 1" in texts(listOf(taunter, garchomp), listOf(noBlock)))
        val mySetter = mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", ability = "magicbounce")
        assertTrue(texts(listOf(mySetter, garchomp), listOf(noBlock)).any { it.endsWith("setting yours while it is up ends it") })
    }

    @Test fun yourTrickRoomNamesItsStoppersUnlessYourBlockerCoversThem() {
        val torkoal = mon("torkoal", "eruption", "heatwave", "earthpower", "protect", ability = "drought")
        val mine = listOf(farigiraf.copy(ability = "cudchew"), torkoal, kingambit)
        assertEquals(SpeedPlan.TRICK_ROOM, speedPlan(mine.map(::m)))
        assertTrue("Their Incineroar can stop your Trick Room" in texts(mine, listOf(incineroar)))
        // Armor Tail on your setter stops their Fake Out, so the stopper note gives way; their Tailwind only slows them.
        val t = texts(listOf(farigiraf, torkoal, kingambit), listOf(incineroar, whimsicott))
        assertFalse(t.toString(), t.any { it.endsWith("can stop your Trick Room") })
        assertTrue(t.toString(), "Under your Trick Room, their Whimsicott's Tailwind makes them slower" in t)
    }

    @Test fun theSlowerWeatherSetterWins() {
        val torkoal = mon("torkoal", "eruption", "heatwave", "earthpower", "protect", ability = "drought")
        val pelipper = mon("pelipper", "hurricane", "weatherball", "tailwind", "protect", ability = "drizzle")
        val mine = notes(listOf(torkoal), listOf(pelipper)).first { it.key.startsWith("note:weather") }
        assertEquals("Weather war: your Torkoal is slower, so your sun stays if both lead", mine.text)
        assertEquals(Tone.GOOD, mine.tone)
        val theirs = notes(listOf(pelipper), listOf(torkoal)).first { it.key.startsWith("note:weather") }
        assertEquals("Weather war: their Torkoal is slower, so their sun stays if both lead", theirs.text)
        assertEquals(Tone.WARN, theirs.tone)
        // The same weather is no war.
        assertTrue(notes(listOf(torkoal), listOf(torkoal)).none { it.key.startsWith("note:weather") })
    }

    @Test fun intimidateCutsPhysicalAttackersOrPowersUpDefiant() {
        assertTrue("Their Incineroar's Intimidate weakens your Garchomp and Rillaboom" in texts(listOf(garchomp, rillaboom), listOf(incineroar)))
        assertTrue("Their Incineroar's Intimidate powers up your Kingambit (Defiant)" in texts(listOf(garchomp, kingambit), listOf(incineroar)))
        assertTrue("Your Incineroar's Intimidate powers up their Kingambit (Defiant)" in texts(listOf(incineroar), listOf(kingambit)))
    }

    @Test fun fakeOutCannotTouchGhostsOrFlinchInnerFocus() {
        val gholdengo = mon("gholdengo", "makeitrain", "shadowball", "nastyplot", "protect")
        val dragonite = mon("dragonite", "extremespeed", "dragonclaw", "earthquake", "protect", ability = "innerfocus")
        val note = notes(listOf(incineroar), listOf(gholdengo, dragonite)).first { it.key.startsWith("note:fakeout") }
        assertEquals("Fake Out does nothing to their Gholdengo and can't flinch their Dragonite (Inner Focus)", note.text)
        // Scrappy's Fake Out hits Ghost types.
        val kanga = mon("kangaskhan", "fakeout", "doubleedge", "suckerpunch", "protect", ability = "scrappy")
        assertTrue(notes(listOf(kanga), listOf(gholdengo)).none { it.key.startsWith("note:fakeout") })
    }

    @Test fun notesAreCappedAndEmptySidesSayNothing() {
        val many = matchNotes(data, listOf(incineroar, kingambit, whimsicott, garchomp).map(::m), listOf(farigiraf, incineroar, kingambit).map(::m))
        assertTrue(many.toString(), many.size in 1..MATCH_NOTES_MAX)
        assertTrue(matchNotes(data, emptyList(), listOf(m(farigiraf))).isEmpty())
        assertTrue(matchNotes(data, listOf(m(incineroar)), emptyList()).isEmpty())
        assertTrue(notes(listOf(incineroar, kingambit, whimsicott, garchomp), listOf(farigiraf, incineroar, kingambit), max = 2).size <= 2)
    }
}
