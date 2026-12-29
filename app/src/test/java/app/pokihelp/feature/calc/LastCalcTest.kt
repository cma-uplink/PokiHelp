package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LastCalcTest {
    private val data = RealData.data
    private val base = defaultInputs(data)
    private fun roundTrip(i: CalcInputs) = decodeLastCalc(encodeLastCalc(i), data)

    @Test fun roundTripKeepsEveryInput() {
        val i = base.copy(
            attacker = base.attacker.copy(boost = 2, burned = true),
            field = Field(doubles = false, weather = Weather.RAIN, reflect = true),
            tailwind = true,
        )
        assertEquals(i, roundTrip(i))
        assertEquals(base, roundTrip(base))
    }

    @Test fun missingOrBrokenJsonIsNull() {
        assertNull(decodeLastCalc(null, data))
        assertNull(decodeLastCalc("{not json", data))
        assertNull(decodeLastCalc("[]", data))
        assertNull(decodeLastCalc("{}", data))
    }

    @Test fun staleIdsAreNull() {
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(speciesId = "missingno"))))
        assertNull(roundTrip(base.copy(defender = base.defender.copy(speciesId = "missingno"))))
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(moveId = "notamove"))))
        assertNull(roundTrip(base.copy(defender = base.defender.copy(moveId = "notamove")))) // a swap would make it the attacker's move
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(item = "notanitem"))))
    }

    /** A set whose attack is not chosen yet comes back as it was, and is no row of the Saved tab. */
    @Test fun aCalcWithoutAMoveIsKept() {
        val none = base.copy(attacker = base.attacker.copy(moveId = null, stages = mapOf(Stat.ATK to 1)))
        assertEquals(none, roundTrip(none))
        assertEquals(emptyList<SavedCalcRow>(), savedRows(SavedCalcList(listOf(SavedCalc("1", 0, none))), data))
    }

    @Test fun spOutsideTheRulesIsNull() {
        assertNull(roundTrip(base.copy(attacker = base.attacker.copy(sp = Stats(99, 0, 0, 0, 0, 0)))))
    }

    @Test fun trickRoomAndCompareRoundTrip() {
        val i = toggleCompare(base.copy(trickRoom = true)).copy(attacker = base.attacker.copy(moveId = "dragonclaw"), trickRoom = false)
        assertTrue(i.compareField!!.trickRoom)
        assertEquals(i, decodeLastCalc(encodeLastCalc(i), data))
    }

    @Test fun aCompareSideTheDataLostIsDroppedAlone() {
        assertEquals(base, decodeLastCalc(encodeLastCalc(base.copy(compare = base.attacker.copy(speciesId = "notamon"))), data))
        assertNull(withKnownIds(base.copy(defender = base.defender.copy(item = "notanitem")), data))
    }

    @Test fun aCompareSideThatNoLongerBuildsIsDroppedAlone() {
        // Known ids but SP outside today's rules: only Compare fails, so the calc itself still opens.
        assertEquals(base, roundTrip(base.copy(compare = base.attacker.copy(sp = Stats(99, 0, 0, 0, 0, 0)))))
    }
}
