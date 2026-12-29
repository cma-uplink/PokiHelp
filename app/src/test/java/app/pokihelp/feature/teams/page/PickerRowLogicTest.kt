package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.parseQuery
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows, orders and "Why" bars of "Choose Pokémon" (T12), apart from the scores themselves. */
class PickerRowLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText()).doubles!!

    @Test fun pointsSayUpDownOrNothing() {
        assertEquals(true, pointsUp("+4.2")); assertEquals(true, pointsUp("+0.1"))
        assertEquals(false, pointsUp("−0.6")); assertEquals(false, pointsUp("-0.6"))
        assertNull(pointsUp("+0.0")); assertNull(pointsUp("0"))
    }

    @Test fun aRankStandsBesideItsShareOnlyWhenTheSourceHasOne() {
        val first = usage.pokemon.first().id
        assertTrue(usageCaption(usage, first)!!, Regex("""Rank 1 · \d+(\.\d)?% · Smogon""").matches(usageCaption(usage, first)!!))
        assertNull(usageCaption(null, first)); assertNull(usageCaption(usage, "nosuchmon"))
        assertEquals("Rank 1", rankNumbers(usage).getValue(first).value)
    }

    @Test fun theNameOrderIsTheAlphabet() {
        val some = listOf("sneasler", "farigiraf", "incineroar", "garchomp").map(::sp)
        val rows = pickRows(some, nameNumbers(some), parseQuery("", data), emptySet(), null)
        assertEquals(listOf("farigiraf", "garchomp", "incineroar", "sneasler"), rows.map { it.id })
    }

    @Test fun mineAndNotMineSplitTheList() {
        val some = listOf("sneasler", "farigiraf", "incineroar").map(::sp)
        val owned = setOf("incineroar")
        fun ids(only: Set<String>?, not: Set<String>?) = pickRows(some, emptyMap(), parseQuery("", data), emptySet(), only, not).map { it.id }.toSet()
        assertEquals(setOf("incineroar"), ids(owned, null))
        assertEquals(setOf("sneasler", "farigiraf"), ids(null, owned))
        assertEquals(3, ids(null, null).size)
    }

    @Test fun someoneOnTheTeamSaysWhy() {
        assertEquals("Garchomp is already on your team (Species Clause).", takenLine("Garchomp", true))
        assertEquals("Your team already has a form of Mega Garchomp (Species Clause).", takenLine("Mega Garchomp", false))
    }

    @Test fun theWhyBarsScaleToTheBiggestPart() {
        val parts = Part.entries.take(3).zip(listOf(2.0, -1.0, 0.01)).map { (k, d) -> PartDelta(k, d) }
        assertEquals(2, whyParts(parts).size) // what would read "+0.0" is left out
        assertEquals(0.88f, whyBar(2.0, parts), 1e-4f)
        assertEquals(0.44f, whyBar(-1.0, parts), 1e-4f)
        assertEquals(0f, whyBar(1.0, emptyList()), 0f)
    }

    /** The menu of a slot (T10d), in the board's order; what the page has no room for stands before "Don't suggest". */
    @Test fun theSlotMenuKeepsItsOrder() {
        val builds = listOf(SheetAction("Save as my build", Glyphs.folder.icon) {}, SheetAction("Use my build", Glyphs.folder.icon) {})
        assertEquals(listOf("Save as my build", "Use my build", "Optimize SP", "Vs the meta", "Don’t suggest", "Remove"), slotMenu("t", 0, {}, {}, builds, {}).map { it.label.replace('\'', '’') })
        assertEquals(listOf("Optimize SP", "Vs the meta", "Fit team", "Reset to most used", "Remove"), slotMenu("t", 0, {}, {}, fitTeam = {}, reset = {}).map { it.label })
    }
}
