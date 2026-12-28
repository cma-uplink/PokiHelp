package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Invite
import app.pokihelp.core.domain.brain.Invites
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.feature.teams.page.InviteRows
import org.junit.Test

/** The Game plan's Invites row (0.51.0): closed, then open with a foe the team draws in and does not beat. */
class InvitesScreenshotTest(look: Look) : ScreenshotTest(look) {
    private fun foe(id: String) = memberFacts(BrainFixtures.data, MetaBrainFixture.usualSets.getValue(id))!!

    @Test fun invites() = snap("game_plan_invites") {
        val v = Invites(
            listOf(Invite(foe("sneasler"), 9, 10, 0.62, beaten = false, top = true), Invite(foe("kingambit"), 7, 8, 0.7, beaten = true, top = true)),
            listOf(Invite(foe("incineroar"), 3, 11, 0.55, beaten = true, top = true)), 20,
        )
        Column(Modifier.padding(16.dp)) {
            InviteRows(v) {}
            InviteRows(v, startOpen = true) {}
        }
    }
}
