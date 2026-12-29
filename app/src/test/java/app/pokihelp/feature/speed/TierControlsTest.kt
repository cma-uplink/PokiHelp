package app.pokihelp.feature.speed

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.domain.MetaSpeedShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Frame 26: which bottom-bar buttons show, and when the bar names its source. */
class TierControlsTest {
    private val data = RealData.data
    private val usage = usageFile(
        doubles = format(mon("garchomp", 1, 0.40, spreads = listOf(SpreadShare("Jolly:0/32/0/0/2/32", 0.5)))),
    )
    private val garchomp = SpeedInputs(pin = PinConfig("garchomp", 32, SpeedNature.PLUS))
    private val m: MetaSpeedShare = buildSpeedState(data, garchomp, usage = usage.asBestPair()).meta!!
    private val usageWithFormat = BestUsage(format(mon("garchomp", 1, 0.3)), "Smogon")

    @Test fun barActionsFollowModeAndPin() {
        assertEquals(listOf("Compare Pokémon"), tierBarActions(teamMode = false, pinned = false))
        assertEquals(listOf("Change", "Adjust", "Unpin"), tierBarActions(teamMode = false, pinned = true))
        // My team: the foe stands in the "Against" row, which changes it.
        assertEquals(emptyList<String>(), tierBarActions(teamMode = true, pinned = false))
        assertEquals(emptyList<String>(), tierBarActions(teamMode = true, pinned = true))
    }

    @Test fun creditShowsWheneverThePinShowsUsage() {
        assertFalse(tierCreditShown(null, null))
        assertFalse(tierCreditShown(m, BestUsage(null, null)))
        assertTrue(tierCreditShown(m, usageWithFormat))
    }

    @Test fun helpNamesTheBottomBar() = assertTrue(SPEED_HELP.lines.any { "Change, Adjust and Unpin" in it })

    @Test fun helpNamesWhatHoldingAndTappingDo() {
        for (piece in listOf("Hold it to compare", "Tap You", "Rank by", "Hold My team")) assertTrue(piece, SPEED_HELP.lines.any { piece in it })
    }
}
