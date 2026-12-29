package app.pokihelp.boards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.WHY_ON_TEAM
import app.pokihelp.core.domain.brain.WHY_SECOND_MEGA
import app.pokihelp.core.domain.brain.WhyNot
import app.pokihelp.core.domain.brain.whyNot
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.SpeciesChoice
import app.pokihelp.feature.teams.brainui.WHY_NOT
import app.pokihelp.feature.teams.brainui.WhyNotContent
import org.junit.Test

/** "Why not this one?" (B11): the real sheet with what the engine says about the fixture team. */
class WhyNotBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures

    private fun sheet(id: String, slot: Int?, load: Load<WhyNot>, slots: List<TeamSlot> = f.rain) = board {
        PixelBottomSheet({}, title = WHY_NOT) {
            Column(Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) { WhyNotContent(load, slots, f.data, id, slot, {}, {}, {}) }
        }
    }
    private fun ask(id: String, slot: Int?, slots: List<TeamSlot> = f.rain) = sheet(id, slot, Load.Ready(whyNot(f.brain, slots, id, slot, emptySet())), slots)

    @Test @Board("B11-why-not") fun worse() = ask("heatran".takeIf { it in f.data.speciesById } ?: "volcarona", 0)
    @Test @Board("B11a-why-not-choose") fun choose() = board { PickerDialog(WHY_NOT, {}) { SpeciesChoice(f.data, BestUsage(f.usage.doubles, f.usage.label), {}) } }
    @Test @Board("B11b-why-not-working") fun working() = sheet("kingambit", 0, Load.Loading)
    @Test @Board("B11c-why-not-taken") fun taken() = ask("garchomp", 0)
    /** The first of the most used Pokémon that makes the team better. */
    @Test @Board("B11d-why-not-better") fun better() {
        val id = f.usage.doubles!!.pokemon.take(40).map { it.base ?: it.id }.distinct().firstOrNull { id -> whyNot(f.brain, f.rain, id, 2, emptySet()).let { w -> w.after != null && w.after!! > w.before } }
        ask(checkNotNull(id) { "nothing betters the fixture team" }, 2)
    }
    @Test @Board("B11e-why-not-rules") fun rules() = board { Rules() }

    @Composable private fun Rules() = Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.lg), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(WHY_SECOND_MEGA, "Too fast for your Trick Room", "Second Fake Out user", WHY_ON_TEAM).forEach { MarkedLine(it, StatusTone.WARN) }
    }
}
