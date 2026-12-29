package app.pokihelp.core.notify

import org.junit.Assert.assertEquals
import org.junit.Test

class ThreatAlertTest {
    private fun mem(top: List<String>, un: Set<String>, live: Boolean = true) = TeamThreatMemory(top, un, live)

    @Test fun baselineIsSilent() = assertEquals(emptyList<String>(), threatAlerts(null, mem(listOf("a"), setOf("a"))))

    @Test fun sourceFlipIsSilent() =
        assertEquals(emptyList<String>(), threatAlerts(mem(listOf("a"), emptySet(), live = false), mem(listOf("a", "k"), setOf("k"), live = true)))

    @Test fun newUnansweredTopThreatAlerts() =
        assertEquals(listOf("k"), threatAlerts(mem(listOf("a"), emptySet()), mem(listOf("a", "k"), setOf("k"))))

    @Test fun unansweredButAlreadyInPreviousTopIsSilent() =
        assertEquals(emptyList<String>(), threatAlerts(mem(listOf("a", "k"), emptySet()), mem(listOf("a", "k"), setOf("k"))))

    @Test fun answeredNewThreatIsSilent() =
        assertEquals(emptyList<String>(), threatAlerts(mem(listOf("a"), emptySet()), mem(listOf("a", "k"), emptySet())))

    @Test fun several() =
        assertEquals(listOf("k", "m"), threatAlerts(mem(listOf("a"), emptySet()), mem(listOf("a", "k", "m"), linkedSetOf("k", "m"))))

    @Test fun textPlurals() {
        assertEquals("No answer to Kingambit", threatText(listOf("Kingambit")))
        assertEquals("No answer to Kingambit and 1 other", threatText(listOf("Kingambit", "Garchomp")))
        assertEquals("No answer to Kingambit and 2 others", threatText(listOf("Kingambit", "A", "B")))
    }
}
