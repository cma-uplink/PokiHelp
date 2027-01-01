package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.usualSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Picks are judged by the team they leave (owner 2027-01-01): Azumarill is no first pick for a team nobody of which takes Electric. */
class WholeTeamTest {
    private val brain = BrainFixtures.usageBrain()
    private val data = brain.data
    private fun team(vararg ids: String): List<TeamSlot> = ids.foldIndexed(List(6) { TeamSlot() }) { i, s, id -> s.toMutableList().also { it[i] = usualSlot(brain, id, s, i)!! } }
    private val owner = team("golisopod", "tyranitar", "farigiraf", "staraptor")
    private val others = owner.mapNotNull { memberFacts(data, it) }
    private fun member(id: String, slots: List<TeamSlot> = owner, i: Int = 4) = memberFacts(data, usualSlot(brain, id, slots, i)!!)!!

    @Test fun theOpenTypesAreTheOnesNobodyTakes() {
        assertEquals(setOf("Water", "Electric", "Fighting", "Rock"), bareTypes(others).map { ALL_TYPES[it] }.toSet())
        assertEquals(listOf(0.0, 1.0, 4.0, 7.0), (0..3).map(::bareCost))
        assertEquals("Electric: 2 weak, nobody takes it", bareWarning(member("azumarill"), others)!!.text)
        assertNull(bareWarning(member("dragalge"), others))
        assertEquals(0.0, bareGain(member("azumarill"), emptyList()), 0.0)
        assertTrue(bareGain(member("dragalge"), others) > bareGain(member("azumarill"), others))
    }

    @Test fun theBestPicksFillWhatIsOpen() {
        val t0 = System.nanoTime()
        val fits = fitNumbers(brain, owner, 4) {}
        println("${(System.nanoTime() - t0) / 1_000_000} ms")
        val rows = fits.entries.filter { it.value.foldedInto == null }
        rows.take(20).forEachIndexed { i, (id, n) -> println("${i + 1} $id ${n.value} | ${n.notes.map { it.text }} | ${n.partner?.line}") }
        val order = rows.map { it.key }
        println("azumarill ${order.indexOf("azumarill") + 1}, dragalge ${order.indexOf("dragalge") + 1}")
        assertTrue(order.indexOf("dragalge") < order.indexOf("azumarill"))
        assertTrue(fits.getValue("azumarill").notes.any { it.text == "Electric: 2 weak, nobody takes it" })
        // The best ones leave less open than the team has now, and say what they take.
        val now = bareCost(others)
        rows.take(5).forEach { (id, _) -> assertTrue(id, bareCost(others + member(id)) < now) }
        // Each of the first rows names a partner, which adds something beside it.
        rows.take(7).forEach { (id, n) -> assertNotNull(id, n.partner); assertTrue(n.partner!!.adds.startsWith("takes") || n.partner.adds.startsWith("hits")) }
    }

    @Test fun thePartnerIsAlsoAGoodNextPick() {
        val first = fitNumbers(brain, owner, 4) {}.entries.first()
        val five = owner.toMutableList().also { it[4] = usualSlot(brain, first.key, owner, 4)!! }
        val next = fitNumbers(brain, five, 5) {}.entries.filter { it.value.foldedInto == null }
        val at = next.indexOfFirst { it.key == first.value.partner!!.id }
        println("${first.key} then ${first.value.partner!!.name}: place ${at + 1}; first is ${next[0].key} ${next[0].value.value} ${next[0].value.notes.map { it.text }}")
        assertTrue("place ${at + 1}", at in 0 until 15)
        assertTrue(next.all { it.value.partner == null }) // the last place has no partner
    }

    @Test fun defenseNamesThem() {
        val part = defensePart(AnalysisInput(data, emptySet(), owner, true, null, Foes.Top(emptyList())))
        assertEquals(setOf("Water", "Electric", "Fighting", "Rock"), part.bare.map { it.type }.toSet())
        println("best ${bestTaker(part.bare.map { it.type }, emptyList(), data.typeChart)}")
        assertTrue(bestTaker(part.bare.map { it.type }, emptyList(), data.typeChart)!!.second.size >= 2)
        assertTrue(defensePart(AnalysisInput(data, emptySet(), team("golisopod", "tyranitar"), true, null, Foes.Top(emptyList()))).bare.isEmpty())
    }
}
