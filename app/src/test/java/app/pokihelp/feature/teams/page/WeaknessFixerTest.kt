package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.usualSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** How a shared weakness is fixed (owner 2027-01-01): the types that stop it, and the swaps and set changes offered on a full team. */
class WeaknessFixerTest {
    private val data = RealData.data
    private val chart = data.typeChart
    private val brain = BrainFixtures.usageBrain()

    private fun team(vararg ids: String): List<TeamSlot> = ids.foldIndexed(List(6) { TeamSlot() }) { i, slots, id -> slots.toMutableList().also { it[i] = usualSlot(brain, id, slots, i)!! } }

    /** The owner's team: weak to Electric, Water, Fighting and Ground. Ground is immune to Electric, yet Grass helps with three of the four. */
    @Test fun theBestTypeIsTheOneThatHelpsTheWholeTeam() {
        val help = typeHelp("Electric", listOf("Electric", "Water", "Fighting", "Ground"), chart)
        assertEquals("Grass", help.first().type)
        assertEquals("Also covers Water and Ground", helpNote(help.first()))
        val ground = help.single { it.type == "Ground" }
        assertEquals(0.0, ground.times, 0.0)
        assertEquals("But weak to Water", helpNote(ground))
        // Alone, an immunity comes first.
        assertEquals("Steel", typeHelp("Poison", listOf("Poison"), chart).first().type)
        assertEquals("Ground", typeHelp("Electric", listOf("Electric"), chart).first().type)
    }

    @Test fun abilitiesThatStopATypeAreNamed() {
        val names = stoppingAbilities(data, data.species, "Electric")
        assertTrue("$names", "Lightning Rod" in names && "Volt Absorb" in names)
        assertFalse("Wonder Guard" in stoppingAbilities(data, data.species, "Water"))
        val raichu = data.speciesById.getValue("raichu")
        assertTrue(stops(data, raichu, "Electric"))
        assertFalse(stops(data, data.speciesById.getValue("staraptor"), "Electric"))
    }

    @Test fun reasonsReadAsWholeLines() {
        assertEquals("New answer to Rotom-Wash", mendWords("Answers Rotom-Wash"))
        assertEquals("Few good answers to Torkoal", mendWords("Now: few good answers to Torkoal"))
        assertEquals("Adds Fake Out", mendWords("Adds Fake Out"))
        assertEquals("Does better against the 3rd-place team of Friday Fight Night 87", mendWords("Better into 3rd · Friday Fight Night 87"))
        assertEquals("Does better against Rain", mendWords("Better into Rain"))
    }

    /** Rillaboom sets Grassy Terrain; whoever takes its place must not hold the seed that needs it. */
    @Test fun aPickIsNotBuiltOnWhoeverLeaves() {
        val slots = team("staraptor", "garchomp", "rillaboom", "sneasler", "basculegion", "whimsicott")
        for (id in listOf("gholdengo", "tinkaton", "heatran")) assertFalse(id, readyAgainst(brain, id, slots, 2, "Ice")!!.item == "grassyseed")
    }

    /** A type tapped before the swaps are found: the main Pokémon and the only Trick Room user never make room by themselves. */
    @Test fun theMainPokemonNeverMakesRoom() {
        val slots = team("golisopod", "tyranitar", "farigiraf", "staraptor", "heatran", "primarina")
        val part = defensePart(AnalysisInput(data, emptySet(), slots, true, null, Foes.Top(emptyList())))
        val stay = mustStay(data, slots, "golisopod")
        assertTrue(0 in stay)
        val host = WeaknessHost(null, data.species, data, null, { _, _, _ -> }, stay) {}
        part.types.forEach { assertFalse(it.type, roomFor(it, host, null) in stay) }
    }

    /** Picked to stop an attack, a Pokémon comes with the ability that does. */
    @Test fun aPickComesWithTheAbilityThatStopsIt() {
        val mon = data.species.first { s -> !s.isMega && stops(data, s, "Water") && app.pokihelp.core.domain.multiplier(chart, "Water", s.types) >= 1.0 }
        val ready = stoppingSet(brain, TeamSlot(mon.id, ability = null), "Water")
        assertTrue("${mon.id} ${ready.ability}", data.abilitiesById[ready.ability]?.name in stoppingAbilities(data, listOf(mon), "Water"))
    }

    @Test fun everySwapHelpsAndKeepsWhoMustStay() {
        val slots = team("golisopod", "tyranitar", "farigiraf", "staraptor", "heatran", "primarina")
        val part = defensePart(AnalysisInput(data, emptySet(), slots, true, null, Foes.Top(emptyList())))
        assertTrue(part.open.isNotEmpty())
        var swaps = 0
        for (tile in part.open) {
            val began = System.nanoTime()
            val m = mends(brain, slots, "golisopod", tile.type) {}
            println("${tile.type}: ${(System.nanoTime() - began) / 1_000_000} ms, out ${m.out?.let { slots[it].speciesId }}, rejected ${m.rejected?.fix?.line} ${m.rejected?.fix?.gain}")
            (m.sets + m.swaps).forEach { println("  ${it.fix.line} ${it.fix.grade} ${it.fix.gain} " + mendLines(tile.type, it).joinToString(" | ") { l -> l.second }) }
            val before = tile.hits.count { it.multiplier > 1.0 } - tile.hits.count { it.multiplier < 1.0 }
            m.swaps.forEach { s ->
                swaps++
                val after = applyChanges(slots, listOf(s.fix.change))
                val now = defensePart(AnalysisInput(data, emptySet(), after, true, null, Foes.Top(emptyList()))).types.single { it.type == tile.type }
                assertTrue(s.fix.line, now.hits.count { it.multiplier > 1.0 } - now.hits.count { it.multiplier < 1.0 } < before)
                assertEquals(s.fix.line, !now.open, s.closes)
                assertEquals("golisopod", after[0].speciesId)
                assertTrue("the only Trick Room setter stays", after.any { "trickroom" in it.moves } || slots.none { "trickroom" in it.moves })
                assertTrue(s.fix.gain >= 0.0)
            }
            if (m.swaps.isEmpty()) assertTrue(noSwapWords(tile, m).startsWith("No swap is worth it"))
        }
        assertTrue("no weakness of this team has a swap", swaps > 0)
    }
}
