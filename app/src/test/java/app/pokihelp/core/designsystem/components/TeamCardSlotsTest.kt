package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** Frame 30 (M13, Q100): the list card's six tiles are 44dp until the card is narrow, and always six. */
class TeamCardSlotsTest {
    @Test fun slotsAre44UntilTheCardIsNarrow() {
        assertEquals(44, teamSlotDp(355f)); assertEquals(44, teamSlotDp(304f))
        assertEquals(43, teamSlotDp(302f)); assertEquals(36, teamSlotDp(256f))
    }

    @Test fun cardSlotsPadToSix() {
        val a = TeamMember("garchomp", "dragon", "Garchomp"); val e = TeamMember(null, "normal", EMPTY_SLOT_NAME)
        assertEquals(listOf(a, null, a, null, null, null), cardSlots(listOf(a, e, a)))
        assertEquals(6, cardSlots(List(7) { a }).size)
    }
}
