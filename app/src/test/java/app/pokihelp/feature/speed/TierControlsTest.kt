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

/** Frame 26: which filters and bottom-bar buttons show, when the bar names its source, and when the stat tabs share the width. */
class TierControlsTest {
    private val data = RealData.data
    private val usage = usageFile(
        doubles = format(mon("garchomp", 1, 0.40, spreads = listOf(SpreadShare("Jolly:0/32/0/0/2/32", 0.5)))),
    )
    private val garchomp = SpeedInputs(pin = PinConfig("garchomp", 32, SpeedNature.PLUS))
    private val m: MetaSpeedShare = buildSpeedState(data, garchomp, usage = usage.asBestPair()).meta!!
    private val usageWithFormat = BestUsage(format(mon("garchomp", 1, 0.3)), "Smogon")

    @Test fun filtersFollowStatAndMode() {
        assertEquals(listOf(TierFilter.TYPES, TierFilter.MODIFIERS, TierFilter.MY_TEAM), tierFilters(StatKind.SPE, teamMode = false))
        assertEquals(listOf(TierFilter.TYPES, TierFilter.MY_TEAM), tierFilters(StatKind.ATK, teamMode = false))
        assertEquals(listOf(TierFilter.MODIFIERS, TierFilter.MY_TEAM), tierFilters(StatKind.SPE, teamMode = true))
    }

    @Test fun barActionsFollowModeAndPin() {
        assertEquals(listOf("Compare Pokémon"), tierBarActions(teamMode = false, pinned = false, hasTeam = false))
        assertEquals(listOf("Change", "Adjust", "Unpin"), tierBarActions(teamMode = false, pinned = true, hasTeam = false))
        assertEquals(listOf("Pick opponent"), tierBarActions(teamMode = true, pinned = false, hasTeam = true))
        assertEquals(listOf("Change", "Adjust", "Unpin"), tierBarActions(teamMode = true, pinned = true, hasTeam = true))
        assertEquals(emptyList<String>(), tierBarActions(teamMode = true, pinned = false, hasTeam = false))
    }

    @Test fun creditShowsWheneverThePinShowsUsage() {
        assertFalse(tierCreditShown(null, null))
        assertFalse(tierCreditShown(m, BestUsage(null, null)))
        assertTrue(tierCreditShown(m, usageWithFormat))
    }

    @Test fun sevenStatsShareTheWidthAt411AndScrollAt320() {
        assertTrue(statCellsFit(387f, 7))
        assertFalse(statCellsFit(296f, 7))
    }

    @Test fun holdHintIsAllPokemonOnly() {
        assertTrue(tierHintShown(teamMode = false))
        assertFalse(tierHintShown(teamMode = true))
    }

    @Test fun helpNamesTheBottomBar() = assertTrue(SPEED_HELP.lines.any { "Change, Adjust and Unpin" in it })
}
