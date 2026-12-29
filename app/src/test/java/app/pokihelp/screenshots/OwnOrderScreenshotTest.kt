package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.OrderFix
import app.pokihelp.core.domain.brain.OwnOrder
import app.pokihelp.feature.teams.page.OwnOrders
import org.junit.Test

/** Speed ties inside the team that matter (0.51.0): a free fix, one that costs a benchmark, and two kept sets. */
class OwnOrderScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun ownOrder() = snap("speed_own_order") {
        Column(Modifier.padding(16.dp)) {
            OwnOrders(
                listOf(
                    OwnOrder(0, 1, "Farigiraf and Terrakion tie at 73", "Beat Up has to come before Terrakion attacks",
                        OrderFix(0, TeamSlot("farigiraf"), "1 Speed point less on Farigiraf makes it move first under Trick Room", null)),
                    OwnOrder(2, 3, "Whimsicott and Mega Salamence tie at 172", "Tailwind has to come before Mega Salamence attacks",
                        OrderFix(3, TeamSlot("salamence"), "1 Speed point less on Mega Salamence makes Whimsicott move first", "It gives up: Outspeeds Sneasler (Speed 171)")),
                    OwnOrder(4, 5, "Milotic and Garchomp tie at 122", "Icy Wind has to come before Garchomp attacks", null),
                ),
                enabled = true, startOpen = true,
            ) {}
        }
    }
}
