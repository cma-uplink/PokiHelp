package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How it wins and Easy / Medium / Hard (Wisp ideas 6 and 8, 2026-12-25): read from the team's own members only. */
class WinPlansTest {
    private val data = RealData.data
    private fun mon(id: String, vararg moves: String, ability: String? = null, item: String? = null, nature: Nature? = null, sp: Stats? = null) =
        TeamSlot(id, ability, item, nature ?: Nature.HARDY, sp ?: Stats(0, 0, 0, 0, 0, 0), moves = moves.toList() + List(4 - moves.size) { null })
    private fun plans(vararg slots: TeamSlot, doubles: Boolean = true) = winPlans(data, slots.toList(), doubles).map { it.text }
    private fun pilot(vararg slots: TeamSlot, doubles: Boolean = true) = pilotLevel(data, slots.toList(), doubles)

    private val hatterene = mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", ability = "magicbounce")
    private val torkoal = mon("torkoal", "eruption", "earthpower", "bodypress", "protect", ability = "drought")
    private val pelipper = mon("pelipper", "hurricane", "knockoff", "protect", "tailwind", ability = "drizzle")

    @Test fun trickRoomNamesTheSetterAndTheSlowPokemon() {
        val p = plans(hatterene, torkoal)
        assertTrue(p.toString(), "Trick Room: Hatterene and Torkoal" in p)
        assertTrue(p.toString(), "Weather: Sun from Torkoal" in p)
        // One slow Pokémon is no Trick Room plan.
        assertFalse(plans(hatterene, mon("garchomp", "earthquake", "protect")).any { it.startsWith("Trick Room") })
    }

    @Test fun weatherAndTailwindLines() {
        val p = plans(pelipper)
        assertEquals(listOf("Tailwind: Pelipper", "Weather: Rain from Pelipper"), p)
        // A weather move with nobody to gain from it is no plan; an ability setter always is.
        assertTrue(plans(mon("garchomp", "raindance", "earthquake")).none { it.startsWith("Weather") })
        assertTrue("Weather: Rain from Garchomp" in plans(mon("garchomp", "raindance", "earthquake"), mon("pelipper", "hurricane", ability = "keeneye")))
    }

    @Test fun setupSpreadAndWalls() {
        assertTrue("Setup: Garchomp (Swords Dance)" in plans(mon("garchomp", "swordsdance", "earthquake", "protect")))
        val spread = plans(mon("garchomp", "earthquake", "rockslide"), mon("incineroar", "heatwave", "fakeout"))
        assertTrue(spread.toString(), "Spread pressure: Garchomp and Incineroar" in spread)
        assertTrue(plans(mon("garchomp", "earthquake", "rockslide"), mon("incineroar", "heatwave", "fakeout"), doubles = false).none { it.startsWith("Spread") })
        assertTrue(plans(mon("garchomp", "earthquake", "rockslide")).none { it.startsWith("Spread") }) // one is not pressure
        val wall = plans(mon("hippowdon", "earthquake", "slackoff", ability = "sandforce", nature = Nature.IMPISH, sp = Stats(32, 0, 32, 0, 2, 0)))
        assertTrue(wall.toString(), "Physical wall: Hippowdon" in wall)
        val special = plans(mon("snorlax", "bodypress", "protect", ability = "thickfat", nature = Nature.CAREFUL, sp = Stats(32, 0, 2, 0, 32, 0)))
        assertTrue(special.toString(), "Special wall: Snorlax" in special)
    }

    @Test fun footerSaysOneOrSeveralPlans() {
        assertEquals("One plan: a team that stops it stops you.", winPlansFooter(winPlans(data, listOf(mon("pelipper", "hurricane", "knockoff", "protect", ability = "drizzle")), true)))
        assertEquals("Foes need different answers for each.", winPlansFooter(winPlans(data, listOf(pelipper), true)))
        assertNull(winPlansFooter(emptyList()))
    }

    @Test fun emptyTeamHasNoSection() {
        assertTrue(winPlans(data, List(6) { TeamSlot() }, true).isEmpty())
        assertNull(pilotLevel(data, List(6) { TeamSlot() }, true))
    }

    @Test fun pilotLevelExplainsItself() {
        val easy = pilot(mon("garchomp", "earthquake", "dragonclaw"), mon("arcanine", "flareblitz", "closecombat"))!!
        assertEquals(PilotTier.EASY, easy.level)
        assertEquals(listOf("Nothing here needs careful timing"), easy.reasons)

        val hard = pilot(hatterene, torkoal, mon("incineroar", "fakeout", "flareblitz", "partingshot", ability = "intimidate"), mon("politoed", "perishsong", "protect", ability = "drizzle"))!!
        assertEquals(PilotTier.HARD, hard.level)
        assertTrue(hard.reasons.toString(), "Trick Room needs two slow Pokémon at once" in hard.reasons)
        assertTrue(hard.reasons.toString(), "Relies on Fake Out timing" in hard.reasons)
        assertTrue(hard.reasons.toString(), "Perish Song needs careful switching" in hard.reasons)
        assertTrue(hard.reasons.toString(), "Two weathers undo each other" in hard.reasons)

        val medium = pilot(*handTeam.toTypedArray())!!
        assertEquals(PilotTier.MEDIUM, medium.level)
        assertTrue(medium.reasons.toString(), "Focus Sash works only once" in medium.reasons)
        // Fake Out only matters with something to protect; singles has no Fake Out reason at all.
        assertFalse("Relies on Fake Out timing" in medium.reasons)
        assertFalse("Relies on Fake Out timing" in pilot(hatterene, torkoal, mon("incineroar", "fakeout", "flareblitz"), doubles = false)!!.reasons)
    }

    @Test fun neverPredictsAResult() {
        val words = (plans(hatterene, torkoal, pelipper) + pilot(hatterene, torkoal, pelipper)!!.reasons + PILOT_HELP.lines + PILOT_HELP.title + PILOT_GUIDE).joinToString(" ").lowercase()
        listOf("win %", "win rate", "chance", "will win", "%").forEach { assertFalse(it, it in words) }
    }
}
