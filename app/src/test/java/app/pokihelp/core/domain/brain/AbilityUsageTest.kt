package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 0.18.0 B1: the ability players run carries weight ([USAGE_ABILITY_WEIGHT] × share), not only on a tie of the value table. */
class AbilityUsageTest {
    private val k = data.speciesById.getValue("kingambit")
    private val ab = data.abilitiesById
    private val slot = mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "swordsdance", ability = "defiant")

    private fun row(so: Double, df: Double) = SlotUsage(emptyList(), listOf(ab.getValue("supremeoverlord") to so, ab.getValue("defiant") to df),
        emptyList(), emptyList(), emptyList(), live = true, source = "Test", pairingGuessed = false)

    private fun pick(doubles: Boolean, usage: SlotUsage?): Pair<String?, List<Reason>> {
        val adv = BuildAdvisor(data, doubles, brain(doubles).threats, usageFor = { usage })
        return adv.chooseAbility(k, k, slot.moves.filterNotNull().toSet(), adv.needs(emptyList()), slot)
    }

    @Test fun aDominantUsageAbilityBeatsTheTable() {
        assertEquals("supremeoverlord", pick(doubles = false, row(0.765, 0.232)).first) // Battle Data Singles, 23 Dec 2026
        assertEquals("defiant", pick(doubles = true, row(0.052, 0.947)).first)          // Battle Data Doubles, 23 Dec 2026
        assertEquals("supremeoverlord", usageBrain(doubles = false).buildFor(six(slot), 0).ability) // bundled Smogon BSS 81%
        assertEquals("defiant", usageBrain(doubles = true).buildFor(six(slot), 0).ability)          // bundled Smogon VGC 99.7%
    }

    @Test fun usageThatDecidesNamesItsShare() {
        val (id, reasons) = pick(doubles = false, row(0.765, 0.232))
        assertEquals("supremeoverlord", id)
        assertEquals("Supreme Overlord: on 77% of sets", reasons.single().text)
    }

    @Test fun withoutUsageTheTableStillDecides() {
        assertEquals("defiant", pick(doubles = false, null).first)
        assertTrue(pick(doubles = false, null).second.single().text.contains("punishes Intimidate"))
    }
}
