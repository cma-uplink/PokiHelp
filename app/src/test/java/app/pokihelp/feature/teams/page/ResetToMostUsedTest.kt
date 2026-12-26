package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ResetToMostUsedTest {
    private val data = RealData.data
    private val mon = UsageMon(
        "incineroar", 1, 0.5,
        abilities = listOf(Share("blaze", 0.02), Share("intimidate", 0.98)),
        items = listOf(Share("sitrusberry", 0.4), Share("leftovers", 0.2)),
        moves = listOf(Share("partingshot", 0.8), Share("fakeout", 0.99), Share("flareblitz", 0.9), Share("protect", 0.3), Share("knockoff", 0.6)),
        spreads = listOf(SpreadShare("Careful:32/0/2/0/32/0", 0.2), SpreadShare("Adamant:2/32/0/0/0/32", 0.25)),
        teammates = emptyList(),
    )
    private val used = mostUsed(mon, data, data.speciesById.getValue("incineroar"))
    private val full = TeamSlot("incineroar", "blaze", "leftovers", Nature.BOLD, Stats(32, 0, 32, 0, 2, 0), listOf("protect", "knockoff", "flareblitz", "uturn"))

    @Test fun aFullSetOffersResetInsteadOfAutofill() {
        assertNull(autofillFor(full, used, emptySet())) // nothing empty: Autofill hides
        assertNotNull(resetToMostUsed(full, used, emptySet())) // and Reset takes its place
    }

    @Test fun resetGivesTheMostUsedSetFilledLikeAnEmptySlot() {
        val reset = resetToMostUsed(full, used, emptySet())!!
        val empty = filledFromMostUsed(TeamSlot("incineroar"), used, emptySet())
        assertEquals("intimidate", reset.ability)
        assertEquals("sitrusberry", reset.item)
        assertEquals(listOf("fakeout", "flareblitz", "partingshot", "protect"), reset.moves) // most used first; Knock Off is not in its Champions learnset
        assertEquals(Nature.ADAMANT, reset.nature) // the most used spread's nature, as Autofill gives an empty slot
        assertEquals(listOf(empty.ability, empty.item, empty.nature), listOf(reset.ability, reset.item, reset.nature))
        assertEquals(empty.moves, reset.moves)
        assertEquals(full.sp, reset.sp) // Stat Points are not part of the reset
        assertEquals(full.speciesId, reset.speciesId)
    }

    @Test fun resetKeepsTheItemClause() {
        val reset = resetToMostUsed(full, used, otherItems = setOf("sitrusberry"))!!
        assertEquals("leftovers", reset.item) // another member holds the Sitrus Berry
        // With every most used item held elsewhere, the slot keeps its own item rather than none.
        val keep = resetToMostUsed(full.copy(item = "choiceband"), used, otherItems = setOf("sitrusberry", "leftovers"))!!
        assertEquals("choiceband", keep.item)
    }

    @Test fun keptMovePlacesNeverChange() {
        val reset = resetToMostUsed(full.copy(keep = setOf(3)), used, emptySet())!!
        assertEquals(listOf("fakeout", "flareblitz", "partingshot", "uturn"), reset.moves) // U-turn is kept in its place
    }

    @Test fun hiddenWhenTheSetIsTheMostUsedOne() {
        val reset = resetToMostUsed(full, used, emptySet())!!
        assertNull(resetToMostUsed(reset, used, emptySet()))
        // The same four moves in another order are the same set.
        assertNull(resetToMostUsed(reset.copy(moves = reset.moves.reversed()), used, emptySet()))
        // Its Stat Points don't matter either.
        assertNull(resetToMostUsed(reset.copy(sp = Stats.ZERO), used, emptySet()))
        // One part off and it shows again.
        assertNotNull(resetToMostUsed(reset.copy(item = "leftovers"), used, emptySet()))
    }
}
