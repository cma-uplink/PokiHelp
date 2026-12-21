package app.pokihelp.feature.calc

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The calc's "hits one target" switch: a Doubles spread move that hits only the defender does full damage (no ×0.75). */
class SpreadOneTargetTest {
    private val data = RealData.data
    private val d = defaultInputs(data) // Garchomp (Life Orb) Earthquake into Intimidate Incineroar, Doubles
    private fun species(id: String) = data.speciesById.getValue(id)

    @Test fun theSwitchShowsOnlyForASpreadMoveInDoubles() {
        assertEquals(false, buildState(d, data).oneTarget) // default: hits both
        assertNull(buildState(d.copy(field = d.field.copy(doubles = false)), data).oneTarget) // Singles: never a spread cut
        assertNull(buildState(d.copy(attacker = d.attacker.copy(moveId = "dragonclaw")), data).oneTarget) // one target anyway
        assertEquals(true, buildState(withOneTarget(d, true), data).oneTarget)
        assertEquals(d, withOneTarget(withOneTarget(d, true), false))
    }

    @Test fun oneTargetDropsTheSpreadCut() {
        val both = buildState(d, data)
        val one = buildState(withOneTarget(d, true), data)
        // The same hit as in Singles (nothing else here depends on the format): the full-damage range.
        val singles = buildState(d.copy(field = d.field.copy(doubles = false)), data)
        assertEquals(singles.result.hits.map { it.rolls }, one.result.hits.map { it.rolls })
        assertTrue(one.result.max > both.result.max)
        assertEquals(koOf(one.result, one.sitrus), one.ko)
        assertTrue(one.sentence, one.sentence.isNotEmpty())
        // Singles ignores the switch.
        assertEquals(singles.result.hits.map { it.rolls }, buildState(withOneTarget(d, true).copy(field = d.field.copy(doubles = false, spreadHitsMultiple = false)), data).result.hits.map { it.rolls })
    }

    @Test fun oneTargetHidesThePartnerRowsAndTheSpreadTag() {
        val foe2 = withSpecies(d.defender, species("rillaboom"), data)
        val ally = withSpecies(d.defender, species("sneasler"), data)
        val i = d.copy(foe2 = foe2, ally = ally)
        assertEquals(2, buildState(i, data).spread!!.size)
        // Only the defender is hit: no other foe, no ally. The partners stay saved for when the switch goes off.
        val one = buildState(withOneTarget(i, true), data)
        assertEquals(emptyList<SpreadLine>(), one.spread)
        assertEquals(foe2, one.inputs.foe2)
        assertTrue("(spread)" in calcShareText(buildState(d, data), data))
        assertFalse("(spread)" in calcShareText(one, data))
    }

    @Test fun clearAllKeepsTheSwitch() {
        // The switch sits on the spread card, not the field card, so the field's Clear all leaves it alone.
        assertEquals(true, buildState(clearField(withOneTarget(d, true)), data).oneTarget)
    }

    @Test fun oldSavedCalcsWithoutTheFieldStillHitBoth() {
        val entry = SavedCalc("a", 1L, d)
        val raw = encodeSavedCalcs(SavedCalcList(listOf(entry)))
        assertTrue(raw, "\"spreadHitsMultiple\":true" in raw)
        // Saves from before the switch may lack the key: they decode as "hits both", as they were.
        val old = raw.replace("\"spreadHitsMultiple\":true,", "").replace(",\"spreadHitsMultiple\":true", "")
        assertFalse(old, "spreadHitsMultiple" in old)
        assertEquals(listOf(entry), decodeSavedCalcs(old)!!.entries)
        assertEquals(d, decodeLastCalc(encodeLastCalc(d).replace("\"spreadHitsMultiple\":true,", "").replace(",\"spreadHitsMultiple\":true", ""), data))
        // The switch itself round-trips.
        val on = SavedCalc("b", 2L, withOneTarget(d, true))
        assertEquals(listOf(on), decodeSavedCalcs(encodeSavedCalcs(SavedCalcList(listOf(on))))!!.entries)
        assertEquals(withOneTarget(d, true), decodeLastCalc(encodeLastCalc(withOneTarget(d, true)), data))
    }
}
