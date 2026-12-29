package app.pokihelp.feature.builder

import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The points beside a pick: only on a full team, where they compare one pick with another. */
class GainCountsTest {
    private val six = listOf("pinsir", "swampert", "whimsicott", "incineroar", "garchomp", "gholdengo").map { TeamSlot(it) }

    @Test fun `a full team shows the points`() = assertTrue(gainCounts(six))
    @Test fun `an empty place hides them`() = assertFalse(gainCounts(six.dropLast(1) + TeamSlot()))
    @Test fun `a short list hides them`() = assertFalse(gainCounts(six.take(3)))
}
