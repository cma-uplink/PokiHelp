package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import app.pokihelp.core.domain.multiplier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 2 Task 7: the popular set from one species' usage, the slot's set against it, and why players run each move. */
class PopularSetTest {
    private val mult: (String, List<String>) -> Double = { t, d -> multiplier(data.typeChart, t, d) }

    @Test fun farigirafPopularSetShowsTrickRoom() {
        val team = six(mon("farigiraf", "psychic", "foulplay", "earthquake", "doubleedge", ability = "armortail"))
        val p = usageBrain().popularFor(team, 0)!!
        assertEquals("trickroom", p.moves.first().move.id); assertEquals(0.975, p.moves.first().share, 1e-3)
        assertTrue(p.moves.first().why.any { it.text == "Sets Trick Room" })
        assertEquals("Smogon · Reg M-C · Nov 2026", p.usage.source); assertFalse(p.usage.live)
        assertEquals(listOf("trickroom", "helpinghand", "protect"), p.missing.map { it.first.id }) // Psychic (61%) is already on it
        assertEquals(setOf("foulplay", "earthquake", "doubleedge"), p.rare.map { it.first.id }.toSet())
        assertEquals("armortail", p.ability!!.first.id); assertEquals("sitrusberry", p.item!!.first.id)
    }

    @Test fun megaLauncherIsTheFirstReason() {
        val c = data.speciesById.getValue("clawitzer")
        assertEquals("Mega Launcher ×1.5", whyPlayersUse(data.movesById.getValue("darkpulse"), c, "megalauncher", true, emptyList(), mult).first().text)
    }

    @Test fun spreadReasonOnlyForFoesOnlyMoves() { // Kingdra is not in the data: Clawitzer learns both moves
        val k = data.speciesById.getValue("clawitzer")
        assertTrue(whyPlayersUse(data.movesById.getValue("muddywater"), k, null, true, emptyList(), mult).any { it.text == "Hits both foes, never its partner" })
        assertTrue(whyPlayersUse(data.movesById.getValue("surf"), k, null, true, emptyList(), mult).none { it.text == "Hits both foes, never its partner" })
    }

    @Test fun atMostTwoReasons() = usageBrain().popularFor(six(mon("farigiraf")), 0)!!.moves.forEach { assertTrue(it.why.size <= 2) }

    @Test fun noUsageNoPopularSet() = assertNull(usageBrain().popularFor(six(mon("clawitzer", "waterpulse")), 0))

    @Test fun singlesNeverBorrowsDoublesUsage() = assertNull(usageBrain(doubles = false).popularFor(six(mon("farigiraf", "trickroom")), 0))
}
