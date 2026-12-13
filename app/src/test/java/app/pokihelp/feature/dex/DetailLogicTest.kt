package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DetailLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)
    private val samples = SampleRepository { File("src/main/assets/sample/$it").readText() }.pokemon()

    @Test fun formGroups() {
        val chomp = listOf("garchomp", "garchompmega", "garchompmegaz")
        assertEquals(chomp, formGroup(data, sp("garchomp")).map { it.id })
        assertEquals(chomp, formGroup(data, sp("garchompmega")).map { it.id })
        assertEquals(listOf("charizard", "charizardmegax", "charizardmegay"), formGroup(data, sp("charizard")).map { it.id })
        assertEquals(listOf("darkraimega"), formGroup(data, sp("darkraimega")).map { it.id }) // base Darkrai isn't in the data
        assertEquals(listOf("rotomwash"), formGroup(data, sp("rotomwash")).map { it.id })
        assertEquals(listOf("meowsticf"), formGroup(data, sp("meowsticf")).map { it.id }) // Megas hang off the default forme only
        assertEquals(listOf("aegislashblade"), formGroup(data, sp("aegislashblade")).map { it.id })
    }

    @Test fun namesAndLabels() {
        assertEquals("Garchomp", displayName(sp("garchomp")))
        assertEquals("Mega Garchomp", displayName(sp("garchompmega")))
        assertEquals("Mega Charizard X", displayName(sp("charizardmegax")))
        assertEquals("Base", formLabel(sp("garchomp")))
        assertEquals("Mega", formLabel(sp("garchompmega")))
        assertEquals("Mega Z", formLabel(sp("garchompmegaz")))
        assertEquals("#0445", dexNumber(445))
    }

    @Test fun statRowsMatchTheHandoffAndMocks() {
        val zero = statRows(sp("garchomp"), Stats.ZERO, null, null, 32)
        assertEquals(listOf(183, 150, 115, 100, 105, 122), zero.map { it.value })
        assertEquals(zero.map { it.value }, zero.map { it.zeroSp })
        assertEquals(listOf(108, 130, 95, 80, 85, 102), zero.map { it.base })
        val atk = statRows(sp("garchomp"), Stats(0, 32, 0, 0, 0, 0), Stat.ATK, null, 32).first { it.stat == Stat.ATK }
        assertEquals(StatRow(Stat.ATK, 200, 150, 130), atk) // detail-stats mock: "Atk 150 → 200"
        val mega = statRows(sp("garchompmega"), Stats(0, 32, 0, 0, 0, 0), Stat.ATK, null, 32).first { it.stat == Stat.ATK }
        assertEquals(StatRow(Stat.ATK, 244, 190, 170), mega) // detail-mega-shiny mock: "Atk 190 → 244"
    }

    @Test fun natureEdits() {
        assertEquals(Stat.ATK to null, withNatureMod(null, null, Stat.ATK, 1))
        assertEquals(Stat.ATK to Stat.SPA, withNatureMod(Stat.ATK, null, Stat.SPA, -1))
        assertEquals(null to Stat.SPA, withNatureMod(Stat.ATK, Stat.SPA, Stat.ATK, 0))
        assertEquals(Stat.SPA to null, withNatureMod(Stat.ATK, Stat.SPA, Stat.SPA, 1)) // +10% moves onto the −10% stat, which clears it
        assertEquals(Stat.ATK to null, withNatureMod(Stat.ATK, null, Stat.HP, -1)) // natures never touch HP
        assertEquals(1, natureMod(Stat.ATK, Stat.SPA, Stat.ATK))
        assertEquals(-1, natureMod(Stat.ATK, Stat.SPA, Stat.SPA))
        assertEquals(0, natureMod(Stat.ATK, Stat.SPA, Stat.DEF))
        assertEquals(Nature.ADAMANT, natureOf(Stat.ATK, Stat.SPA))
        assertNull(natureOf(Stat.ATK, null))
    }

    @Test fun matchupsKeepAllFiveGroups() {
        val g = matchupGroups(data.typeChart, sp("garchomp").types)
        assertEquals(listOf(4.0, 2.0, 0.5, 0.25, 0.0), g.map { it.first })
        assertEquals(listOf("Ice"), g[0].second)
        assertEquals(listOf("Dragon", "Fairy"), g[1].second)
        assertEquals(listOf("Fire", "Poison", "Rock"), g[2].second)
        assertTrue(g[3].second.isEmpty())
        assertEquals(listOf("Electric"), g[4].second)
    }

    @Test fun movesSortAndFilter() {
        val moves = learnsetMoves(data, sp("garchomp"))
        assertEquals(sp("garchomp").learnset.size, moves.size)
        val damaging = moves.count { it.category != "Status" }
        assertTrue(moves.take(damaging).none { it.category == "Status" }) // status moves come last
        assertEquals("Draco Meteor", moves.first().name) // strongest STAB move first
        assertEquals(
            setOf("outrage", "dragonrush", "dragonclaw", "breakingswipe", "dragontail", "scaleshot"),
            filterMoves(moves, "Dragon", setOf("Physical")).map { it.id }.toSet(),
        )
        assertEquals(moves, filterMoves(moves, null, emptySet()))
        assertTrue(learnsetMoves(data, sp("zygardemega")).isEmpty())
    }

    @Test fun abilitiesAndMegaNotes() {
        assertEquals(
            listOf("Sand Veil" to AbilitySlot.FIRST, "Rough Skin" to AbilitySlot.HIDDEN),
            abilityRows(data, sp("garchomp")).map { it.name to it.slot },
        )
        val group = formGroup(data, sp("garchomp"))
        assertEquals(
            listOf(
                "Mega Garchomp has Sand Force. Switch to Mega above to see it.",
                "Mega Garchomp Z has Levitate. Switch to Mega Z above to see it.",
            ),
            megaNotes(data, group, sp("garchomp")),
        )
        assertTrue(megaNotes(data, group, sp("garchompmega")).isEmpty())
        assertEquals(AbilitySlot.HIDDEN, abilitySlot(sp("garchomp"), "roughskin"))
        assertNull(abilitySlot(sp("garchomp"), "levitate"))
        assertEquals(
            listOf("sharpedo" to AbilitySlot.FIRST, "garchomp" to AbilitySlot.HIDDEN),
            abilityHolders(data, "roughskin").map { it.first.id to it.second },
        )
    }

    @Test fun learnersSkipMegasAndBattleFormes() {
        val ids = moveLearners(data, "earthquake").map { it.id }
        assertTrue("garchomp" in ids)
        assertFalse("garchompmega" in ids)
        assertFalse("charizardmegax" in ids)
        assertFalse("aegislashblade" in ids) // battle-only forme
        assertTrue("charizard" in ids)
    }

    @Test fun usageSampleMapsToNames() {
        val u = usageView(samples.firstOrNull { it.speciesId == "garchomp" }, data)!!
        assertEquals(18.7, u.ladderUsage, 0.0)
        assertEquals("Life Orb", u.item)
        assertEquals("Rough Skin", u.ability)
        assertEquals(listOf("Dragon Claw", "Rock Slide", "Stomping Tantrum", "Protect"), u.moves.map { it.name })
        assertNull(usageView(null, data))
    }

    @Test fun buildDetailWiresItTogether() {
        val s = buildDetail(DetailInputs("garchompmega"), data, samples, setOf("garchomp"), setOf("garchompmega"))
        assertEquals("Mega Garchomp", s.name)
        assertEquals("garchomp", s.rootId)
        assertTrue(s.favorite) // favourites are stored by the base form
        assertTrue(s.canOpenInCalc)
        assertNull(s.usage) // the handoff gives usage for base Garchomp only
        assertEquals(700, s.bst)
        assertEquals(66, s.spLeft)
        assertEquals("garchompmega", s.inputs.openedId)
        assertEquals(s.moves.size, s.shownMoves.size)
        assertTrue("Dragon" in s.moveTypes && "Ice" !in s.moveTypes)
    }
}
