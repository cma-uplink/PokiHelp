package app.pokihelp.core.data

import app.pokihelp.RealData
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameDataTest {
    private val d = RealData.data

    @Test fun parsesHeader() {
        assertEquals(2, d.schemaVersion)
        assertEquals(50, d.rules.level)
        assertEquals(32, d.rules.maxSpPerStat)
        assertTrue(d.dataVersion > 0)
    }

    /** Showdown's text writes "Pokemon"; the app always says "Pokémon". */
    @Test fun textSaysPokemonWithItsAccent() {
        assertEquals("While this Pokémon is active, the effects of weather conditions are disabled.", d.abilitiesById.getValue("airlock").desc)
        assertEquals("Removes adjacent Pokémon's held items.", d.movesById.getValue("corrosivegas").desc)
        val texts = d.moves.map { it.desc } + d.abilities.map { it.desc } + d.items.map { it.desc }
        assertTrue(texts.none { "Pokemon" in it })
        assertEquals("Garchomp", d.speciesById.getValue("garchomp").name) // names and ids are left alone
    }

    @Test fun battleOnlyFormsAreFlagged() {
        assertTrue(d.speciesById.getValue("aegislashblade").isBattleOnly)
        assertTrue(d.speciesById.getValue("mimikyubusted").isBattleOnly)
        assertTrue(d.speciesById.getValue("palafinhero").isBattleOnly)
        assertTrue(d.speciesById.getValue("castformsunny").isBattleOnly)
        assertFalse(d.speciesById.getValue("garchomp").isBattleOnly)
        assertFalse(d.speciesById.getValue("aegislash").isBattleOnly)
        assertFalse(d.speciesById.getValue("garchompmega").isBattleOnly)
        assertEquals(7, d.species.count { it.isBattleOnly })
    }

    @Test fun parsesCalcFields() {
        assertEquals(95.0, d.speciesById.getValue("garchomp").weightkg, 0.0)
        assertTrue(d.species.all { it.weightkg > 0 })
        val m = d.movesById
        assertEquals(listOf("contact", "punch", "heal"), m.getValue("drainpunch").flags)
        assertTrue(m.getValue("tailwind").has("wind") && m.getValue("spore").has("powder") && m.getValue("dragondance").has("dance"))
        assertTrue(m.getValue("flareblitz").recoil && m.getValue("flareblitz").secondary)
        assertTrue(m.getValue("frostbreath").willCrit)
        assertFalse(m.getValue("earthquake").has("contact"))
        assertEquals(130, d.itemsById.getValue("ironball").fling)
    }

    @Test fun parsesGarchomp() {
        val g = d.speciesById.getValue("garchomp")
        assertEquals(listOf("Dragon", "Ground"), g.types)
        assertEquals(600, g.baseStats.total)
        assertEquals(102, g.baseStats[Stat.SPE])
        assertEquals("sandveil", g.abilities.slot0)
        assertEquals("roughskin", g.abilities.hidden)
        assertTrue(g.learnset.contains("earthquake"))
        assertTrue(!g.isMega && !g.isUpcoming)
    }

    @Test fun learnsetsDoNotInheritFromPreEvolutions() {
        assertTrue("dynamicpunch" !in d.speciesById.getValue("charizard").learnset)
        assertEquals(d.speciesById.getValue("garchompmega").learnset, d.speciesById.getValue("garchomp").learnset)
    }

    @Test fun megasAndUpcomingAreFlagged() {
        assertTrue(d.species.any { it.isMega })
        assertTrue(d.speciesById.getValue("darkraimega").isUpcoming)
        assertTrue(d.speciesById.getValue("meowsticfmega").isMega)
        assertTrue(d.speciesById.getValue("tatsugiricurlymega").isMega)
        assertEquals(d.species.count { it.megaItem != null }, d.species.count { it.isMega })
    }

    @Test fun cannotMissMovesHaveNullAccuracy() {
        assertNull(d.movesById.getValue("aerialace").accuracy)
        assertEquals(100, d.movesById.getValue("earthquake").accuracy)
    }

    @Test fun typeChartCoversAllTypes() {
        assertEquals(ALL_TYPES.toSet(), d.typeChart.keys)
    }
}
