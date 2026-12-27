package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.megaStones
import app.pokihelp.feature.teams.natureHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 4 pickers: the nature effect numbers, the item groups, and the spoken rows. */
class PickersWave4Test {
    private val data = RealData.data
    private fun i(id: String) = data.itemsById.getValue(id)
    private val garchomp = data.speciesById.getValue("garchomp").baseStats
    private val sp = Stats(2, 32, 0, 0, 0, 32)

    // The bug: every row said "Atk 100 → 110". Each nature now shows its own change for this Pokémon at its Stat Points.
    @Test fun eachNatureShowsItsOwnEffect() {
        // Garchomp, 32 Spe SP: 102 + 32 + 20 = 154 neutral; Jolly makes it 169. Sp. Atk 80 + 20 = 100, Jolly makes it 90.
        assertEquals(listOf(StatDelta(Stat.SPE, 154, 169), StatDelta(Stat.SPA, 100, 90)), natureEffect(garchomp, sp, Nature.JOLLY, 32))
        assertEquals("Spe 154 → 169 · SpA 100 → 90", natureEffectLine(Nature.JOLLY, natureEffect(garchomp, sp, Nature.JOLLY, 32)))
        assertEquals("Atk 182 → 200 · SpA 100 → 90", natureEffectLine(Nature.ADAMANT, natureEffect(garchomp, sp, Nature.ADAMANT, 32)))
        val lines = CHAMPIONS_NATURES.filter { it.plus != null }.map { natureEffectLine(it, natureEffect(garchomp, sp, it, 32)) }
        assertEquals(20, lines.size)
        assertEquals(lines.size, lines.distinct().size)
    }

    @Test fun neutralAndGreyedNaturesSaySo() {
        assertTrue(natureEffect(garchomp, sp, Nature.SERIOUS, 32).isEmpty())
        assertEquals(NEUTRAL_NATURE, natureEffectLine(Nature.SERIOUS, emptyList()))
        assertEquals(NOT_IN_CHAMPIONS, natureEffectLine(Nature.HARDY, emptyList()))
        // No Pokémon stats (the calc's sheet): what the nature is for instead.
        assertEquals(natureHint(Nature.TIMID), natureEffectLine(Nature.TIMID, null))
    }

    @Test fun aTileReadsAsOneSentence() {
        val jolly = natureEffect(garchomp, sp, Nature.JOLLY, 32)
        assertEquals("Jolly, raises Speed to 169, lowers Sp. Atk to 90, 52% of its sets", natureTileSpoken(Nature.JOLLY, jolly, 0.52))
        assertEquals("Jolly, raises Speed, lowers Sp. Atk", natureTileSpoken(Nature.JOLLY, null, null))
        assertEquals("Serious, neutral", natureTileSpoken(Nature.SERIOUS, emptyList(), null))
        assertEquals("Hardy, not in Champions yet", natureTileSpoken(Nature.HARDY, emptyList(), 0.1))
        assertEquals("Jolly, raises Speed, lowers Sp. Atk, suggested for this slot", natureTileSpoken(Nature.JOLLY, null, null, suggested = true))
    }

    @Test fun theGridKeepsEveryGroupWhole() {
        val s = natureGridSections(listOf(Nature.JOLLY, Nature.ADAMANT, Nature.CAREFUL, Nature.IMPISH, Nature.BOLD))
        assertEquals(FOR_THIS_SLOT to listOf(Nature.JOLLY, Nature.ADAMANT, Nature.CAREFUL, Nature.IMPISH), s.first())
        assertEquals(listOf(FOR_THIS_SLOT, "Attack", "Sp. Atk", "Speed", "Defense", "Sp. Def", "No change"), s.map { it.first })
        assertTrue(s.drop(1).dropLast(1).all { it.second.size == 4 }) // each raised stat: four natures, two rows of two
        assertEquals(listOf(Nature.SERIOUS), s.last().second) // the four Champions lacks: one line under the grid
        assertEquals("Not in Champions: Hardy, Docile, Bashful, Quirky", GREYED_NATURES_LINE)
        assertFalse(natureGridSections(emptyList()).any { it.first == FOR_THIS_SLOT })
    }

    @Test fun itemsGroupWithoutTheChosenOne() {
        val stones = megaStones(data)
        // Shares out of order: the top group sorts them; the held item is pinned over the list, so it is in no group.
        val plain = data.items.filter { it.id !in stones } // a slot's list: no other Pokémon's Mega Stone
        val s = itemSectionsFor(plain, listOf(i("chopleberry") to 0.11, i("sitrusberry") to 0.63, i("lifeorb") to 0.2), stones, setOf("kingsrock"), "lifeorb")
        assertEquals(FOR_THIS_SLOT to listOf(i("sitrusberry"), i("chopleberry")), s.first())
        assertTrue(s.none { (_, l) -> l.any { it.id == "lifeorb" } })
        assertEquals(listOf(FOR_THIS_SLOT, "Choice", "Berries", "Boosting", "Defensive", "Speed", "Weather/Terrain", "Other", NOT_IN_CHAMPIONS), s.map { it.first })
        assertEquals(listOf(i("kingsrock")), s.last().second)
        assertEquals(s.sumOf { it.second.size }, s.flatMap { it.second }.distinctBy { it.id }.size) // every item once
        assertFalse(itemSearch(data.items, "orb", "lifeorb").any { it.id == "lifeorb" })
        assertTrue(itemSearch(data.items, "orb", null).any { it.id == "lifeorb" })
    }

    @Test fun anItemRowReadsAsOneSentence() {
        val orb = Item("lifeorb", "Life Orb", "Boosts attacks.")
        assertEquals("Life Orb, 63% of its sets: Boosts attacks.", itemRowSpoken(orb, 0.63, true, null))
        assertEquals(
            "Life Orb, held by Incineroar, choosing it moves it to this Pokémon (Item Clause): Boosts attacks.",
            itemRowSpoken(orb, null, true, "Incineroar"),
        )
        assertEquals("Life Orb, not in Champions yet: Boosts attacks.", itemRowSpoken(orb, null, false, null))
    }

    @Test fun theAbilityLineSaysWhatItDoesAndItsShare() {
        val rough = Ability("roughskin", "Rough Skin", "Contact attackers lose 1/8 of their max HP.")
        assertEquals("Rough Skin: Contact attackers lose 1/8 of their max HP. 92% of its sets.", abilityLineSpoken(rough, 0.92))
        assertEquals("Rough Skin: Contact attackers lose 1/8 of their max HP.", abilityLineSpoken(rough, null))
        assertEquals("Shiny, not in Champions yet", abilityLineSpoken(Ability("x", "Shiny", "", champions = false), null))
        assertTrue(abilityChipsAllowed(3))
        assertFalse(abilityChipsAllowed(4)) // four or more always open a sheet
        assertFalse(abilityChipsAllowed(0))
    }
}
