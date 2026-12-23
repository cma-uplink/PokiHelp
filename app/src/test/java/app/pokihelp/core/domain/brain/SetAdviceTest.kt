package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.feature.teams.brainui.useAll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 1 Task 3: tips keep role moves and locked places, swap only for a clear gain, and build the final set. */
class SetAdviceTest {
    private val pulses = mon("clawitzer", "dragonpulse", "darkpulse", "waterpulse", "aurasphere", ability = "megalauncher")
    private fun allText(a: BuildAdvice) = (a.natureReasons + a.spReasons + a.abilityReasons + a.moves.flatMap { it.reasons } + a.items.suggested.flatMap { it.reasons }).map { it.text }

    @Test fun clawitzerWithMegaLauncherKeepsItsPulseMoves() {
        for (doubles in listOf(true, false)) for (withMeta in listOf(true, false)) for (team in listOf(six(pulses), six(pulses, mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", ability = "intimidate")))) {
            val a = brain(doubles, withMeta = withMeta).buildFor(team, 0)
            assertEquals("doubles=$doubles meta=$withMeta", emptyList<MoveSuggestion>(), a.changes)
            assertTrue(a.abilityReasons.any { it.text.startsWith("Mega Launcher boosts") }) } }
    @Test fun farigirafKeepsTrickRoomAndImprison() {
        val giraf = mon("farigiraf", "trickroom", "imprison", "protect", "expandingforce", ability = "armortail")
        for (doubles in listOf(true, false)) { val a = brain(doubles).buildFor(six(giraf), 0)
            assertTrue(a.changes.none { it.replaceIndex == 0 || it.replaceIndex == 1 })
            val final = useAll(giraf.moves, a.changes); assertTrue("trickroom" in final && "imprison" in final)
            assertEquals("doubles=$doubles", Stat.SPE, a.nature.minus)   // Relaxed, Sassy, Brave or Quiet: bulky or slow, never +Speed
            assertNotEquals(Stat.SPE, a.nature.plus)
            assertEquals(0, a.sp.spe)
            assertTrue(allText(a).none { "outspeed" in it.lowercase() }) }
        assertTrue(brain(true).buildFor(six(giraf), 0).changes.none { it.replaceIndex == 2 }) } // Protect is a role move in Doubles
    @Test fun noTrickRoomSpeedAdviceWithoutASetter() {
        val a = brain().buildFor(six(pulses, mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", ability = "intimidate"),
            mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", ability = "defiant")), 0)
        assertTrue((a.natureReasons + a.spReasons).none { "Trick Room" in it.text })
        assertNotEquals(Stat.SPE, a.nature.minus) }
    @Test fun keptPlacesAreNeverChanged() { val b = brain(); val slot = mon("garchomp", "dragontail")
        assertTrue("control: Dragon Tail goes without a lock", b.buildFor(six(slot), 0).changes.any { it.replaceIndex == 0 })
        val locked = b.buildFor(six(slot), 0, keep = setOf(0)); assertTrue(locked.changes.all { it.replaceIndex in 1..3 })
        assertEquals(emptyList<MoveSuggestion>(), b.buildFor(six(pulses), 0, keep = setOf(0, 1, 2, 3)).changes) }
    @Test fun tailwindGoesOnlyWithItsReason() {
        val a = brain().buildFor(six(mon("talonflame", "bravebird", "tailwind", "protect", "willowisp"), mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect")), 0)
        val c = a.changes.single { it.replaceIndex == 1 }
        assertEquals("Replaces Tailwind: clashes with your Trick Room", c.reasons.first().text) }
    @Test fun leftoverSpIsCalledLeftover() {
        val a = brain().buildFor(six(mon("farigiraf", "trickroom", "imprison", "protect", "expandingforce", ability = "armortail")), 0)
        assertTrue(a.spReasons.any { it.text == "2 left over (Sp. Def)" }); assertTrue(a.spReasons.none { "Sp. Def 2 SP" in it.text }) }
    @Test fun teachFixesSkipASlotWithNoFreePlace() {
        val giraf = mon("farigiraf", "trickroom", "imprison", "helpinghand", "protect", ability = "armortail")
        brain().checklist(six(giraf, mon("garchomp", "earthquake"))).flatMap { it.fixes }.filterIsInstance<Fix.AddMove>()
            .forEach { assertNotEquals("no Teach fix for a slot whose every place is a role move", 0, it.slot) } }
}
