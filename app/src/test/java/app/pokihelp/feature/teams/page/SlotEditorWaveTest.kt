package app.pokihelp.feature.teams.page

import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.dex.StatRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The UI wave's slot editor and pickers (B24-B29, A1, A8, A10): the pure parts. */
class SlotEditorWaveTest {
    private val data = RealData.data
    private fun i(id: String) = data.itemsById.getValue(id)
    private fun mv(id: String) = data.movesById.getValue(id)
    private val stones = app.pokihelp.feature.calc.megaStones(data)

    // A10: every set share says whose share it is and where it comes from.
    @Test fun shareLabelNamesItsSource() {
        assertEquals("Share of its sets · live", shareLabel(true, "Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026"))
        assertEquals("Share of its sets · Smogon", shareLabel(false, "Smogon · Reg M-C · Nov 2026"))
        assertEquals("Share of its sets, at least · Smogon", shareLabel(false, "Smogon · Reg M-C · Nov 2026", atLeast = true))
        assertEquals("Share of its sets · Sample", shareLabel(false, "Sample"))
    }

    // B25: one line per move; PP goes first, then accuracy, before a name is cut.
    @Test fun moveRowsKeepOneLineByDroppingColumns() {
        // 411 dp phone: 303 dp of row beside the 52 dp lock.
        assertEquals(3, moveColumns(303.dp, 1f, listOf("Gigaton Hammer", "Fake Out", "Foul Play", "Protect"), 14f, 11f))
        // 360 dp at 1.3x: 268 dp of row.
        assertEquals(3, moveColumns(268.dp, 1.3f, listOf("Fake Out", "Protect"), 14f, 11f))
        assertEquals(1, moveColumns(268.dp, 1.3f, listOf("Gigaton Hammer", "Protect"), 14f, 11f))
        assertEquals(2, moveColumns(303.dp, 1f, listOf("Collision Course"), 14f, 11f))
    }

    @Test fun lockSaysWhatItDoes() = assertEquals("Lock Fake Out: Fit team won't change it", lockSpoken("Fake Out"))

    // Wave 4: the held item is pinned over the list (with its ×), so the top group is the three most used others, and the rest lead their own group.
    @Test fun itemPickerTopGroupIsTheMostUsedItems() {
        val used = listOf("sitrusberry" to 0.5, "chopleberry" to 0.2, "lifeorb" to 0.1, "assaultvest" to 0.08, "leftovers" to 0.05).map { i(it.first) to it.second }
        val s = itemSectionsFor(data.items.filter { it.id !in stones }, used, stones, emptySet(), current = "choicescarf")
        assertEquals(FOR_THIS_SLOT to listOf(i("sitrusberry"), i("chopleberry"), i("lifeorb")), s[0])
        assertEquals(listOf(i("assaultvest"), i("leftovers")), s.first { it.first == "Defensive" }.second.take(2))
        // Every item once, and the held one in no group.
        val all = s.flatMap { it.second.map { x -> x.id } }
        assertEquals(all.size, all.toSet().size)
        assertFalse("choicescarf" in all)
    }

    @Test fun theHeldItemIsNotListedTwice() {
        val used = listOf("sitrusberry" to 0.5, "chopleberry" to 0.2).map { i(it.first) to it.second }
        val s = itemSectionsFor(data.items.filter { it.id !in stones }, used, stones, emptySet(), current = "sitrusberry")
        assertEquals(listOf(i("chopleberry")), s.first().second)
    }

    @Test fun natureSearchReadsStatWords() {
        val all = Nature.entries.toList()
        assertEquals(setOf(Nature.TIMID, Nature.HASTY, Nature.JOLLY, Nature.NAIVE), searchNatures(all, "+spe").toSet())
        assertEquals(setOf(Nature.TIMID, Nature.BOLD, Nature.MODEST, Nature.CALM), searchNatures(all, "-atk").toSet())
        assertEquals(listOf(Nature.TIMID), searchNatures(all, "+spe -atk"))
        assertEquals(listOf(Nature.TIMID), searchNatures(all, "▲Spe ▼Atk"))
        assertEquals(setOf(Nature.MODEST, Nature.MILD, Nature.QUIET, Nature.RASH), searchNatures(all, "+sp. atk").toSet())
        // A bare stat: the raisers first, then the natures that lower it.
        val speed = searchNatures(all, "speed")
        assertEquals(8, speed.size)
        assertTrue(speed.take(4).all { it.plus == Stat.SPE })
        // Not stat words: names.
        assertEquals(Nature.MODEST, searchNatures(all, "mod").first())
        assertNull(statWords("sp"))
        assertEquals(listOf(StatWord(Stat.SPD, true)), statWords("spd+"))
    }

    @Test fun theUnusedAttackStatIsFound() {
        assertEquals(Stat.SPA, unusedAttackStat(listOf(mv("earthquake"), mv("protect"))))
        assertEquals(Stat.ATK, unusedAttackStat(listOf(mv("flamethrower"))))
        assertNull(unusedAttackStat(listOf(mv("earthquake"), mv("flamethrower"))))
        assertNull(unusedAttackStat(listOf(mv("protect"))))
    }

    @Test fun movePickerPinsThisPlacesMoveAsChosen() {
        val inc = data.speciesById.getValue("incineroar")
        val usage = SlotUsage(listOf("fakeout" to 0.9, "protect" to 0.5).map { mv(it.first) to it.second }, emptyList(), emptyList(), emptyList(), emptyList(), true, "x", false)
        val ctx = MovePickContext(inc, "intimidate", 100, 80, listOf(mv("fakeout"), mv("protect"), null, null), 1, emptyList(), usage, data.typeChart)
        // Place 2 holds Protect: it is the CHOSEN move; Fake Out is in place 1, so its row says so and can't be picked.
        assertEquals("protect", chosenMove(ctx)?.id)
        assertNull(chosenMove(ctx.copy(place = 2)))
        assertEquals(0, moveMarks(mv("fakeout"), ctx).inPlace)
        assertEquals("90$SHARE_OF_SETS", markWords(moveMarks(mv("fakeout"), ctx.copy(place = 0))).first { it.endsWith(SHARE_OF_SETS) })
    }

    @Test fun pokemonPickerPinsTheBestThreeOnlyInAPlainFitsList() {
        assertEquals(3, pinnedPickCount(fitsOrder = true, scored = true, filters = 0, rows = 40))
        assertEquals(0, pinnedPickCount(fitsOrder = true, scored = false, filters = 0, rows = 40))
        assertEquals(0, pinnedPickCount(fitsOrder = false, scored = true, filters = 0, rows = 40))
        assertEquals(0, pinnedPickCount(fitsOrder = true, scored = true, filters = 1, rows = 40))
        assertEquals(0, pinnedPickCount(fitsOrder = true, scored = true, filters = 0, rows = 3))
    }

    // B26: a stat row is a target that says how to edit it, until it is the one being edited.
    @Test fun aStatRowSaysHowToEditIt() {
        val row = StatRow(Stat.SPE, 160, 146, 94, 146)
        assertEquals("Speed 160, base 94, raised from 146, nature raises it", statRowSpoken(row, active = false))
        assertEquals("Speed 160, base 94, raised from 146, nature raises it", statRowSpoken(row, active = true))
    }
}
