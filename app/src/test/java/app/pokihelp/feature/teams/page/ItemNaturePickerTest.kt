package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.SlotRole
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.megaStones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemNaturePickerTest {
    private val data = RealData.data
    private fun i(id: String) = data.itemsById.getValue(id)
    private val stones = megaStones(data)
    private fun usage(items: List<Pair<String, Double>> = emptyList(), natures: List<Pair<Nature, Double>> = emptyList()) =
        SlotUsage(emptyList(), emptyList(), items.map { i(it.first) to it.second }, natures, emptyList(), false, "Smogon · Reg M-C · Nov 2026", false)

    private val plain = data.items.filter { it.id !in stones } // a slot's list: no other Pokémon's Mega Stone

    @Test fun itemsFallInTheirSection() = assertEquals(
        listOf(
            ItemCategory.CHOICE, ItemCategory.BERRIES, ItemCategory.MEGA_STONE, ItemCategory.BOOSTING, ItemCategory.BOOSTING, ItemCategory.DEFENSIVE,
            ItemCategory.DEFENSIVE, ItemCategory.FIELD, ItemCategory.OTHER, ItemCategory.SPEED,
        ),
        listOf("choicescarf", "sitrusberry", "golurkite", "lifeorb", "charcoal", "assaultvest", "focussash", "damprock", "mentalherb", "ironball")
            .map { itemCategory(i(it).id, stones) },
    )

    @Test fun topForThisPokemonComesFirstAndOnce() {
        val s = itemSectionsFor(plain, usage(listOf("sitrusberry" to 0.63, "chopleberry" to 0.11)).items, stones, emptySet())
        assertEquals(FOR_THIS_SLOT to listOf(i("sitrusberry"), i("chopleberry")), s.first())
        assertTrue(s.drop(1).none { (_, l) -> i("sitrusberry") in l })
        assertEquals(listOf(FOR_THIS_SLOT, "Choice", "Berries", "Boosting", "Defensive", "Speed", "Weather/Terrain", "Other"), s.map { it.first })
    }

    @Test fun noUsageHasNoTopSection() = assertFalse(itemSectionsFor(data.items, emptyList(), stones, emptySet()).any { it.first == FOR_THIS_SLOT })

    @Test fun notInChampionsComeLast() {
        val s = itemSectionsFor(data.items, emptyList(), stones, setOf("lifeorb"))
        assertEquals(NOT_IN_CHAMPIONS to listOf(i("lifeorb")), s.last())
    }

    @Test fun teammateItemsAreMarked() {
        assertEquals("Incineroar", heldBy("sitrusberry", handTeam, 0, data)); assertNull(heldBy("sitrusberry", handTeam, 1, data))
    }

    @Test fun itemSearchReadsDescriptions() = assertTrue("airballoon" in searchItems(data.items, "immune to Ground").map { it.id })

    @Test fun recommendedNaturesFollowUsageThenRole() {
        assertEquals(
            listOf(Nature.CAREFUL, Nature.IMPISH, Nature.ADAMANT, Nature.JOLLY),
            natureOrder(usage(natures = listOf(Nature.CAREFUL to 0.4, Nature.IMPISH to 0.2)), setOf(SlotRole.PHYSICAL, SlotRole.FAKE_OUT), trMember = false),
        )
        assertEquals(listOf(Nature.QUIET, Nature.RELAXED, Nature.SASSY), natureOrder(null, setOf(SlotRole.TRICK_ROOM_SETTER, SlotRole.SUPPORT, SlotRole.SPECIAL), trMember = true))
        assertEquals(listOf(Nature.MODEST, Nature.BOLD, Nature.CALM), natureOrder(null, setOf(SlotRole.TRICK_ROOM_SETTER, SlotRole.SPECIAL), trMember = false)) // never +Speed on a setter
    }

    @Test fun theRealStatChangeIsShown() {
        val base = data.speciesById.getValue("incineroar").baseStats; val sp = Stats(32, 2, 0, 0, 32, 0)
        val neutral = statsAt50(base, sp, null, null, 32); val to = statsAt50(base, sp, Nature.ADAMANT, 32)
        assertEquals(listOf(StatDelta(Stat.ATK, neutral.atk, to.atk), StatDelta(Stat.SPA, neutral.spa, to.spa)), natureEffect(base, sp, Nature.ADAMANT, 32))
        assertEquals("Atk ${neutral.atk} → ${to.atk}", deltaText(StatDelta(Stat.ATK, neutral.atk, to.atk)))
    }

    @Test fun aSlowPokemonOnATrickRoomTeamIsAMember() {
        val tr = listOf(TeamSlot("farigiraf", moves = listOf("trickroom", null, null, null)))
        assertTrue(trickRoomMember(tr, data.speciesById.getValue("farigiraf"), data)); assertFalse(trickRoomMember(handTeam, data.speciesById.getValue("farigiraf"), data))
        assertFalse(trickRoomMember(tr, data.speciesById.getValue("garchomp"), data))
    }
}
