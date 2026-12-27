package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.calcItems
import app.pokihelp.feature.calc.calcMegaStones
import app.pokihelp.feature.calc.megaStones
import app.pokihelp.feature.calc.withItem
import app.pokihelp.feature.teams.itemsForSlot
import app.pokihelp.feature.teams.ownStones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner, 0.43: each Pokémon's own Mega Stones in its item picker, and the picker's category chips. */
class ItemPickerFiltersTest {
    private val data = RealData.data
    private val stones = megaStones(data)
    private fun sp(id: String) = data.speciesById.getValue(id)
    private fun i(id: String) = data.itemsById.getValue(id)

    @Test fun cameruptGetsCameruptite() = assertEquals(listOf("cameruptite"), calcMegaStones(data, sp("camerupt")).map { it.id })

    @Test fun charizardGetsBothStones() {
        assertEquals(listOf("charizarditex", "charizarditey"), calcMegaStones(data, sp("charizard")).map { it.id })
        assertEquals(listOf("charizarditex", "charizarditey"), calcMegaStones(data, sp("charizardmegay")).map { it.id }) // a Mega: its base form's
    }

    @Test fun aPokemonWithNoMegaGetsNoStone() {
        assertTrue(calcMegaStones(data, sp("incineroar")).isEmpty())
        assertTrue(ownStones(data, sp("incineroar")).isEmpty())
    }

    @Test fun anUpcomingMegaOffersNoStoneInTheCalc() = assertTrue(calcMegaStones(data, sp("darkraimega")).isEmpty())

    // The missing stone (0.43): calcItems drops every Mega Stone, so the calc's picker must add the species' own.
    @Test fun theCalcListHasNoStoneOfItsOwn() = assertTrue(calcItems(data).none { it.id in stones })

    @Test fun ownStonesHeadTheListAndOthersStayHidden() {
        val items = itemsForSlot(data.items, stones, ownStones(data, sp("camerupt")), held = null)
        assertTrue(items.any { it.id == "cameruptite" })
        assertFalse(items.any { it.id == "charizarditex" })
        val s = itemSectionsFor(items, emptyList(), stones, data.notInChampionsItems)
        assertEquals(ItemCategory.MEGA_STONE.label to listOf(i("cameruptite")), s.first())
        // With usage, the stone stays in its own section at the top, not under the usage one.
        val used = itemSectionsFor(items, listOf(i("cameruptite") to 0.8, i("charcoal") to 0.1), stones, data.notInChampionsItems)
        assertEquals(listOf(ItemCategory.MEGA_STONE.label, FOR_THIS_SLOT), used.take(2).map { it.first })
        assertEquals(listOf(i("charcoal")), used[1].second)
    }

    @Test fun charizardsSectionHasBothStones() {
        val items = itemsForSlot(data.items, stones, ownStones(data, sp("charizard")), held = null)
        assertEquals(listOf("charizarditex", "charizarditey"), itemSectionsFor(items, emptyList(), stones, emptySet()).first().second.map { it.id }.sorted())
    }

    @Test fun categoriesFollowTheItemData() {
        val expected = mapOf(
            "cameruptite" to ItemCategory.MEGA_STONE, "choicescarf" to ItemCategory.CHOICE, "choicespecs" to ItemCategory.CHOICE,
            "sitrusberry" to ItemCategory.BERRIES, "occaberry" to ItemCategory.BERRIES, "lifeorb" to ItemCategory.BOOSTING,
            "expertbelt" to ItemCategory.BOOSTING, "mysticwater" to ItemCategory.BOOSTING, "assaultvest" to ItemCategory.DEFENSIVE,
            "focussash" to ItemCategory.DEFENSIVE, "rockyhelmet" to ItemCategory.DEFENSIVE, "ironball" to ItemCategory.SPEED,
            "quickclaw" to ItemCategory.SPEED, "damprock" to ItemCategory.FIELD, "psychicseed" to ItemCategory.FIELD,
            "terrainextender" to ItemCategory.FIELD, "mentalherb" to ItemCategory.OTHER, "whiteherb" to ItemCategory.OTHER,
        )
        expected.forEach { (id, c) -> assertEquals(id, c, itemCategory(i(id).id, stones)) }
    }

    @Test fun someItemsAnswerToTwoChips() {
        assertEquals(setOf(ItemCategory.CHOICE, ItemCategory.SPEED), itemCategories("choicescarf", stones))
        assertEquals(setOf(ItemCategory.CHOICE, ItemCategory.BOOSTING), itemCategories("choiceband", stones))
        assertEquals(setOf(ItemCategory.BERRIES, ItemCategory.DEFENSIVE), itemCategories("sitrusberry", stones))
        assertEquals(setOf(ItemCategory.BERRIES, ItemCategory.DEFENSIVE), itemCategories("occaberry", stones))
        assertEquals(setOf(ItemCategory.FIELD, ItemCategory.DEFENSIVE), itemCategories("grassyseed", stones))
        assertEquals(setOf(ItemCategory.BERRIES), itemCategories("lumberry", stones))
    }

    // Other is what is left, kept small: a new item lands here until the tables name it.
    @Test fun otherHoldsOnlyTheOddOnes() = assertEquals(
        setOf("bigroot", "bindingband", "ejectbutton", "flameorb", "mentalherb", "mirrorherb", "redcard", "shedshell", "toxicorb", "whiteherb"),
        data.items.filter { itemCategory(it.id, stones) == ItemCategory.OTHER }.mapTo(HashSet()) { it.id },
    )

    @Test fun theChipNarrowsTheSections() {
        val items = itemsForSlot(data.items, stones, ownStones(data, sp("camerupt")), held = null)
        val berries = itemSectionsFor(items, emptyList(), stones, data.notInChampionsItems, filter = ItemCategory.BERRIES)
        assertEquals(listOf("Berries"), berries.map { it.first })
        val defensive = itemSectionsFor(items, emptyList(), stones, data.notInChampionsItems, filter = ItemCategory.DEFENSIVE).flatMap { it.second }.map { it.id }
        assertTrue("assaultvest" in defensive && "sitrusberry" in defensive && "occaberry" in defensive)
        assertFalse("lifeorb" in defensive || "lumberry" in defensive)
        val mega = itemSectionsFor(items, emptyList(), stones, data.notInChampionsItems, filter = ItemCategory.MEGA_STONE)
        assertEquals(listOf(ItemCategory.MEGA_STONE.label to listOf(i("cameruptite"))), mega)
    }

    @Test fun popularIsTheTopItemsByRank() {
        val items = itemsForSlot(data.items, stones, ownStones(data, sp("camerupt")), held = null)
        val top = listOf(i("cameruptite") to 0.0, i("charcoal") to -1.0, i("sitrusberry") to -2.0)
        val s = itemSectionsFor(items, top, stones, emptySet(), filter = ItemCategory.POPULAR, topHeader = POPULAR_SECTION)
        assertEquals(listOf(ItemCategory.MEGA_STONE.label to listOf(i("cameruptite")), POPULAR_SECTION to listOf(i("charcoal"), i("sitrusberry"))), s)
    }

    @Test fun searchAndChipCombine() {
        val hits = itemSearch(data.items, "berry", null).filter { inItemCategory(it, ItemCategory.DEFENSIVE, stones, emptySet()) }.map { it.id }
        assertTrue("sitrusberry" in hits && "occaberry" in hits)
        assertFalse("lumberry" in hits)
    }

    @Test fun chipsAreOnlyTheOnesWithItems() {
        val items = itemsForSlot(data.items, stones, ownStones(data, sp("camerupt")), held = null)
        assertEquals(ItemCategory.entries - ItemCategory.POPULAR, itemFilterChips(items, stones, emptySet()))
        assertEquals(ItemCategory.entries.toList(), itemFilterChips(items, stones, setOf("charcoal")))
        val incineroar = itemsForSlot(data.items, stones, ownStones(data, sp("incineroar")), held = null)
        assertFalse(ItemCategory.MEGA_STONE in itemFilterChips(incineroar, stones, emptySet()))
    }

    @Test fun theStoneMakesTheMegaAndBack() {
        val base = Side("camerupt", Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), "charcoal", "eruption")
        val mega = withItem(data, base, "cameruptite")!!
        assertEquals("cameruptmega" to "cameruptite", mega.speciesId to mega.item)
        assertEquals(base.nature to base.sp, mega.nature to mega.sp)
        assertEquals(base.moveId, mega.moveId)
        assertEquals("camerupt" to "lifeorb", withItem(data, mega, "lifeorb")!!.let { it.speciesId to it.item })
        assertEquals("camerupt" to null, withItem(data, mega, null)!!.let { it.speciesId to it.item })
        assertNull(withItem(data, base, "charizarditex")) // another Pokémon's stone
        assertNull(withItem(data, base, "nosuchitem"))
        assertEquals(base.copy(item = "leftovers"), withItem(data, base, "leftovers"))
    }

    @Test fun charizardSwitchesBetweenItsMegas() {
        val x = Side("charizardmegax", Nature.ADAMANT, Stats.ZERO, "charizarditex", "flareblitz")
        assertEquals("charizardmegay", withItem(data, x, "charizarditey")!!.speciesId)
    }
}
