package app.pokihelp.feature.builder

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.pokiType
import kotlinx.coroutines.delay

/** What is worth knowing in a doubles battle, one at a time while the builder works. Each one is a rule of the game or plain practice. */
internal val BATTLE_TIPS = listOf(
    "Bring the four that work together, not your four strongest.",
    "Fake Out only works on the first turn after its user comes in.",
    "Two attacks on one foe are often the fastest way to a knockout.",
    "Trick Room lasts five turns, and the turn you use it counts.",
    "Tailwind doubles your side's Speed for four turns, and the turn you use it counts.",
    "A move that hits both foes does three quarters of its damage to each.",
    "Intimidate works again each time its user comes back in.",
    "Protect gives your partner a free turn to remove the threat.",
    "Mega Evolution comes before the moves, so its new Speed counts that turn.",
    "Switch in a Pokémon that resists the hit, and your attacker lives for later.",
    "Before you lead, ask which of their two you can remove first.",
)

/** Long enough to read twice. */
private const val TIP_MS = 7000L

/** One battle tip, the next after a while. [team] picks the first one, so another team starts with another tip. In a preview it stands still. */
@Composable
internal fun BattleTip(team: List<String?>, modifier: Modifier = Modifier) {
    val still = LocalInspectionMode.current
    var at by rememberSaveable { mutableIntStateOf(team.hashCode().mod(BATTLE_TIPS.size)) }
    LaunchedEffect(still) { while (!still) { delay(TIP_MS); at++ } }
    Column(modifier.fillMaxWidth().padding(top = Spacing.md)) {
        SectionLabel("Battle tip")
        Text(BATTLE_TIPS[at % BATTLE_TIPS.size], style = MaterialTheme.pokiType.body, minLines = 2)
    }
}
