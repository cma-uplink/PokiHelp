package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.calcDamage
import app.pokihelp.feature.teams.abilityTypeModifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefensePartTest {
    private val data = RealData.data
    private fun tile(slots: List<TeamSlot>, type: String) = defensePart(pageInput(slots)).types.single { it.type == type }
    private fun tile(type: String) = tile(handTeam, type)
    private fun DefenseTile.row() = listOf(counts.weak, neutral, resists)
    private fun one(slot: TeamSlot, type: String) = tile(listOf(slot), type).hits.single().let { it.multiplier to it.note }

    /** weak, neutral, resists (immune included), by hand. */
    @Test fun countsOfTheHandWorkedTeam() {
        assertEquals(listOf(3, 0, 3), tile("Ice").row()) // Garchomp x4, Whimsicott, Rillaboom; Incineroar, Kingambit, Rotom-Wash resist
        assertEquals(listOf(2, 1, 3), tile("Ground").row()) // Rotom-Wash floats
        assertEquals(listOf(2, 3, 1), tile("Fighting").row()) // Kingambit x4, Incineroar; only Whimsicott resists
        assertEquals(listOf(3, 0, 3), tile("Fire").row())
        assertEquals(listOf(2, 2, 2), tile("Poison").row()) // Whimsicott x4, Rillaboom; Garchomp resists, Kingambit immune
        assertEquals(listOf(2, 2, 2), tile("Flying").row())
        assertEquals(listOf(1, 5, 0), tile("Bug").row())
        assertEquals(listOf(1, 2, 3), tile("Steel").row())
        assertEquals(listOf(1, 5, 0), tile("Fairy").row())
    }

    @Test fun openTypesComeFirstAndTheRestKeepsTypeOrder() {
        val part = defensePart(pageInput())
        assertEquals(listOf("Fighting"), part.open.map { it.type })
        assertEquals(listOf("Fighting") + (ALL_TYPES - "Fighting"), part.types.map { it.type })
        assertEquals(6, part.filled)
    }

    @Test fun theOpenedTileNamesTheMultiplierTheReasonAndWhoCovers() {
        val fighting = tile("Fighting")
        assertEquals(listOf("Kingambit" to 4.0, "Incineroar" to 2.0), fighting.hits.take(2).map { it.form.name to it.multiplier })
        assertEquals("Chople Berry halves the first hit", fighting.hits[0].note)
        assertEquals("2 weak, 3 neutral, 1 resists", defenseCounts(fighting))
        assertEquals("Covered by Whimsicott.", coveredBy(fighting))
        assertEquals("Covered by Rotom-Wash (immune), Whimsicott and Rillaboom.", coveredBy(tile("Ground")))
        assertEquals("Levitate", tile("Ground").hits.last().note)
        assertEquals("Nobody on your team resists it.", coveredBy(tile("Bug")))
    }

    @Test fun anAbilityNobodyChoseIsOpenNotAssumed() {
        val politoed = TeamSlot("politoed") // Water Absorb, Damp or Drizzle
        assertEquals(0.5 to "×0 with Water Absorb, not chosen yet", one(politoed, "Water"))
        assertEquals(2.0 to null, one(politoed, "Grass")) // no ability of its own changes this
        assertEquals(0.0 to "Water Absorb", one(politoed.copy(ability = "waterabsorb"), "Water"))
        assertEquals(listOf("Politoed"), defensePart(pageInput(listOf(politoed, TeamSlot("rotomwash")))).noAbility) // Rotom has only Levitate
    }

    @Test fun itemsCountAsInTheCalc() {
        val king = TeamSlot("kingambit", "defiant")
        assertEquals(0.0 to "Air Balloon, until it is hit", one(king.copy(item = "airballoon"), "Ground"))
        assertEquals(2.0 to null, one(king, "Ground"))
        val rotom = TeamSlot("rotomwash", "levitate", item = "ironball")
        assertEquals(2.0 to null, one(rotom, "Ground")) // grounded: Electric takes double
        assertEquals(1.0 to null, one(TeamSlot("pelipper", "drizzle", "ironball"), "Ground"))
        assertEquals(4.0 to "Solid Rock: a quarter less damage", one(TeamSlot("rhyperior", "solidrock"), "Water"))
    }

    @Test fun aMegaStoneCountsAsTheMega() {
        val x = tile(listOf(TeamSlot("charizard", "blaze", "charizarditex")), "Dragon").hits.single()
        assertEquals("Charizard-Mega-X" to 2.0, x.form.name to x.multiplier) // Fire/Dragon
    }

    /** Every ability of every type against the calc itself: the tab has no rule of its own. */
    @Test fun abilityRulesMatchTheCalc() {
        val stats = Stats(150, 100, 100, 100, 100, 100)
        fun max(type: String, defending: List<String>, ability: String?) = calcDamage(
            Battler(listOf("Normal"), stats), Battler(defending, stats, ability = ability, grounded = "Flying" !in defending),
            Move("probe", "Probe", type, "Special", 80, 100, 10, 0, "normal", ""), Field(doubles = false), data.typeChart,
        ).max
        val notAboutType = setOf("multiscale", "shadowshield", "icescales", "filter", "solidrock", "prismarmor", "fairyaura", "darkaura", "beadsofruin", "vesselofruin")
        for (a in data.abilities.map { it.id } - notAboutType) for (t in ALL_TYPES) for (d in listOf(listOf("Water"), listOf("Grass", "Steel"), listOf("Ghost"))) {
            val plain = max(t, d, null)
            if (plain == 0) continue
            val typeOnly = d.fold(1.0) { m, x -> m * (data.typeChart[t]?.get(x) ?: 1.0) }
            assertEquals("$a, $t into $d", abilityTypeModifier(a, t, typeOnly) ?: 1.0, max(t, d, a).toDouble() / plain, 0.06)
        }
    }

    @Test fun anEmptyTeamHasNothingOpen() {
        val part = defensePart(pageInput(emptyList()))
        assertTrue(part.open.isEmpty())
        assertEquals(0, part.filled)
        assertNull(part.types.first().hits.firstOrNull())
    }

    @Test fun listsReadAsSentences() {
        assertEquals("A", nameList(listOf("A")))
        assertEquals("A, B and C", nameList(listOf("A", "B", "C"), 3))
        assertEquals("A, B, C and 2 more", nameList(listOf("A", "B", "C", "D", "E"), 3))
    }
}
