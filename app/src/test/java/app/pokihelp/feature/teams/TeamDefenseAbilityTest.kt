package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamDefenseAbilityTest {
    private val data = RealData.data
    private val chart = data.typeChart
    private fun ability(id: String) = Ability(id, data.abilitiesById[id]!!.name, "")
    private fun one(types: List<String>, abilityId: String?, attacking: String) =
        teamDefense(chart, listOf(Defender(types, abilityId?.let(::ability)))).first { it.type == attacking }

    @Test fun abilityTableCoversTheRules() {
        assertEquals(0.0, abilityTypeModifier("levitate", "Ground"))
        assertEquals(0.0, abilityTypeModifier("dryskin", "Water"))
        assertEquals(1.25, abilityTypeModifier("dryskin", "Fire"))
        assertEquals(0.5, abilityTypeModifier("thickfat", "Ice"))
        assertEquals(2.0, abilityTypeModifier("fluffy", "Fire"))
        assertNull(abilityTypeModifier("levitate", "Fire"))
        assertNull(abilityTypeModifier("filter", "Fire")) // super-effective stays weak
        assertNull(abilityTypeModifier(null, "Fire"))
    }

    @Test fun levitateGarchompIsImmuneToGround() {
        val ground = one(listOf("Dragon", "Ground"), "levitate", "Ground")
        assertEquals(TypeCoverage("Ground", 0, 0, 1, immuneBy = listOf("Levitate")), ground)
    }

    @Test fun voltAbsorbMakesElectricImmune() = assertEquals(1, one(listOf("Water"), "voltabsorb", "Electric").immune)

    @Test fun flashFireSapSipperAndStormDrainGiveImmunities() {
        assertEquals(TypeCoverage("Fire", 0, 0, 1, immuneBy = listOf("Flash Fire")), one(listOf("Steel"), "flashfire", "Fire"))
        assertEquals(TypeCoverage("Grass", 0, 0, 1, immuneBy = listOf("Sap Sipper")), one(listOf("Water"), "sapsipper", "Grass"))
        assertEquals(TypeCoverage("Water", 0, 0, 1, immuneBy = listOf("Storm Drain")), one(listOf("Fire"), "stormdrain", "Water"))
    }

    @Test fun anAbilityMissingFromTheDataIsNamedFromItsId() =
        assertEquals("Madeup", teamDefenders(data, listOf(TeamSlot("flygon", ability = "madeup"))).single().ability?.name)

    @Test fun thickFatLeavesAFourTimesIceWeaknessWeak() {
        val ice = one(listOf("Dragon", "Flying"), "thickfat", "Ice")
        assertEquals(1, ice.weak)
        assertEquals(0, ice.resist)
    }

    @Test fun thickFatTurnsNeutralFireIntoAResist() = assertEquals(1, one(listOf("Normal"), "thickfat", "Fire").resist)

    @Test fun fluffyMakesNeutralFireWeak() = assertEquals(1, one(listOf("Normal"), "fluffy", "Fire").weak)

    @Test fun noChosenAbilityFallsBackToTheSpeciesFirst() {
        val flygon = teamDefenders(data, listOf(TeamSlot("flygon"), TeamSlot()))
        assertEquals(listOf("levitate"), flygon.map { it.ability?.id })
        assertEquals(1, teamDefense(chart, flygon).first { it.type == "Ground" }.immune)
    }

    @Test fun aMegaStoneHolderUsesTheMegaAbility() {
        val stone = data.species.first { it.id == "venusaurmega" }.megaItem
        val mega = teamDefenders(data, listOf(TeamSlot("venusaur", ability = "overgrow", item = stone))).single()
        assertEquals("thickfat", mega.ability?.id)
        assertEquals(0, teamDefense(chart, listOf(mega)).first { it.type == "Fire" }.weak) // Grass/Poison x2, halved
    }

    @Test fun megaEelektrossKeepsItsGroundImmunity() {
        val stone = data.species.first { it.id == "eelektrossmega" }.megaItem
        val mega = teamDefenders(data, listOf(TeamSlot("eelektross", ability = "levitate", item = stone))).single()
        assertEquals("eelevate", mega.ability?.id)
        assertEquals(TypeCoverage("Ground", 0, 0, 1, immuneBy = listOf(mega.ability!!.name)), teamDefense(chart, listOf(mega)).first { it.type == "Ground" })
    }

    /** Every ability whose text grants a type immunity must be in the table, so the next new Champions ability is not missed. */
    @Test fun everyTypeImmunityAbilityInTheDataIsCovered() {
        val types = ALL_TYPES.joinToString("|")
        val grant = Regex("immune to ($types)|($types) immunity|absorbs ($types)|not affected by ($types)", RegexOption.IGNORE_CASE)
        // Not type immunities: Prankster ("Dark types are immune" to its status moves), Sand Force ("immunity to" sandstorm).
        val found = data.abilities.flatMap { a -> grant.findAll(a.desc).map { m -> a.id to m.groupValues.drop(1).first { it.isNotEmpty() } } }
        assertTrue("the pattern stopped matching the data: $found", found.size >= 9)
        val missing = found.filter { (id, type) -> abilityTypeModifier(id, type.replaceFirstChar { it.uppercase() }) != 0.0 }
        assertEquals(emptyList<Pair<String, String>>(), missing)
    }

    @Test fun immunityNoteNamesTheAbilities() {
        val cov = teamDefense(chart, listOf(Defender(listOf("Dragon", "Ground"), ability("levitate")), Defender(listOf("Water"), ability("voltabsorb"))))
        assertEquals("Immune by ability: Electric (Volt Absorb), Ground (Levitate)", abilityImmunityNote(cov))
        assertEquals("Ground: 1 immune (Levitate)", coverageSentence(cov.first { it.type == "Ground" }))
        assertNull(abilityImmunityNote(teamDefense(chart, listOf(Defender(listOf("Water"), null)))))
    }
}
