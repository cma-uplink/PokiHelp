package app.pokihelp.feature.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One-line calc fields and side tiles : widths a field needs, when two share a row, which item swaps show. */
class CalcFieldsTest {
    @Test fun aFieldNeedsItsFixedPartsPlusTheValue() {
        // padding 12 + label + 8 + value + 8 + chevron 10 + padding 12
        assertEquals(160f, fieldNeedDp(60f, 50f), 0.01f)
    }

    // Panel widths (on the page, no card): 411 dp → 379, 360 dp → 328; at 1.3x text "Life Orb" at the floor needs about 200 dp.
    @Test fun itemAndAbilityStackWhenEitherCannotKeepOneLine() {
        assertFalse(fieldsPairFit(328f, 200f, 150f))
        assertFalse(fieldsPairFit(379f, 188f, 150f))
        assertTrue(fieldsPairFit(700f, 200f, 150f))
        assertTrue(fieldsPairFit(379f, 185f, 185f))
        assertFalse(fieldsPairFit(379f, 186f, 100f))
    }

    @Test fun theBestThreeOtherItemsAreTheSwaps() {
        fun o(id: String?, max: Double) = ItemOption(id, id ?: "No item", max - 10, max, "")
        val all = listOf(o("lifeorb", 55.4), o(null, 42.6), o("expertbelt", 51.0), o("choiceband", 63.4), o("leftovers", 42.6))
        assertEquals(listOf("choiceband", "expertbelt", null), bestSwaps(all, "lifeorb").map { it.id })
    }
}
