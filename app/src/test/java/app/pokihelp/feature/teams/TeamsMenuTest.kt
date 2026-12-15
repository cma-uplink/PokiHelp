package app.pokihelp.feature.teams

import org.junit.Assert.assertEquals
import org.junit.Test

/** Everything that left the Teams tab's action row stays one tap behind More. */
class TeamsMenuTest {
    @Test fun holdsEveryMovedAction() = assertEquals(
        listOf("Paste team", "Scan QR", "My Pokémon", "Back up", "Restore"), teamsMenu({}, {}, {}, {}, {}).map { it.label },
    )

    @Test fun leavesOutWhatIsOff() = assertEquals(listOf("Paste team", "Scan QR"), teamsMenu({}, {}, null, null, null).map { it.label })
}
