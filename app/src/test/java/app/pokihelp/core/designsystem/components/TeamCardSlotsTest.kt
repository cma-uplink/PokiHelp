package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** A team in a list always shows six places. */
class TeamCardSlotsTest {
    @Test fun cardSlotsPadToSix() {
        val a = TeamMember("garchomp", "dragon", "Garchomp"); val e = TeamMember(null, "normal", EMPTY_SLOT_NAME)
        assertEquals(listOf(a, null, a, null, null, null), cardSlots(listOf(a, e, a)))
        assertEquals(6, cardSlots(List(7) { a }).size)
    }
}
