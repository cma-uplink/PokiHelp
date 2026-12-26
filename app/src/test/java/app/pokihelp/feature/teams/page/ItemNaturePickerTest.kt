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

    @Test fun itemsFallInTheirGroup() = assertEquals(
        listOf(ItemGroup.CHOICE, ItemGroup.BERRIES, ItemGroup.STONES, ItemGroup.BOOSTS, ItemGroup.BOOSTS, ItemGroup.DEFENSIVE, ItemGroup.DEFENSIVE, ItemGroup.UTILITY, ItemGroup.UTILITY),
        listOf("choicescarf", "sitrusberry", "golurkite", "lifeorb", "charcoal", "assaultvest", "focussash", "damprock", "mentalherb").map { itemGroup(i(it), stones) },
    )

    @Test fun topForThisPokemonComesFirstAndOnce() {
        val s = itemSectionsFor(data.items, usage(listOf("sitrusberry" to 0.63, "chopleberry" to 0.11)).items, stones, emptySet())
        assertEquals(FOR_THIS_SLOT to listOf(i("sitrusberry"), i("chopleberry")), s.first())
        assertTrue(s.drop(1).none { (_, l) -> i("sitrusberry") in l })
        assertEquals(listOf(FOR_THIS_SLOT, "Choice", "Berries", "Boosts", "Stones", "Defensive", "Utility"), s.map { it.first })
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
        val from = statsAt50(base, sp, Nature.CAREFUL, 32); val to = statsAt50(base, sp, Nature.ADAMANT, 32)
        assertEquals(listOf(StatDelta(Stat.ATK, from.atk, to.atk), StatDelta(Stat.SPD, from.spd, to.spd)), natureDeltas(base, sp, Nature.CAREFUL, Nature.ADAMANT, 32))
        // The new nature's own stats lead, so a cut-short line still shows them: Adamant to Hasty is Speed up, then Defense down.
        assertEquals(listOf(Stat.SPE, Stat.DEF), natureDeltas(base, sp, Nature.ADAMANT, Nature.HASTY, 32).map { it.stat }.take(2))
        assertEquals("Atk ${from.atk} → ${to.atk}", deltaText(StatDelta(Stat.ATK, from.atk, to.atk)))
    }

    // Gate finding: at 360 dp x 1.3 the line wrapped and left "→" at a line end; it shrinks to the caption size, then ends in "…".
    // Every row shares one size (commonLineSize), so a long row such as Careful no longer looks smaller than the rest.
    @Test fun theStatChangeLineStaysOnOneLine() {
        val src = java.io.File("src/main/java/app/pokihelp/feature/teams/page/NaturePicker.kt").readText().replace("\r\n", "\n")
        assertTrue("style = t.numberDense.copy(fontSize = lineSize), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis" in src)
        assertTrue("commonLineSize(lines, t0.numberDense.fontSize.value, t0.caption.fontSize.value)" in src)
        assertFalse("FitText(" in src) // no row shrinks on its own any more
    }

    @Test fun aSlowPokemonOnATrickRoomTeamIsAMember() {
        val tr = listOf(TeamSlot("farigiraf", moves = listOf("trickroom", null, null, null)))
        assertTrue(trickRoomMember(tr, data.speciesById.getValue("farigiraf"), data)); assertFalse(trickRoomMember(handTeam, data.speciesById.getValue("farigiraf"), data))
        assertFalse(trickRoomMember(tr, data.speciesById.getValue("garchomp"), data))
    }
}
