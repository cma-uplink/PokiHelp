package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName

/** The second segmented control's words for [goal]. */
fun reverseChoices(goal: ReverseGoal): List<String> =
    if (goal == ReverseGoal.SURVIVE) listOf("Survive 1 hit", "Survive 2 hits") else listOf("OHKO", "2HKO")

/**
 * Spec 5, on the live calc. The search runs off the main thread (CalcActions.reverse); a skeleton shows meanwhile.
 * produceState cancels the running search whenever a key changes, so searches never overlap.
 */
@Composable
internal fun ReverseTab(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier) {
    var goal by rememberSaveable { mutableStateOf(ReverseGoal.SURVIVE) }
    var hits by rememberSaveable { mutableIntStateOf(1) }
    val result by produceState<ReverseResult?>(null, state.inputs, goal, hits) {
        value = null
        value = actions.reverse(state.inputs, goal, hits)
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionCard("Reverse calc", icon = VoxelIcons.tiers) {
            val h = headline(state.attacker.species.name, state.move.name, state.defender.species.name)
            Text(breakAfterHyphen(h), Modifier.realName(h), style = MaterialTheme.typography.labelLarge)
            SegmentedControl(listOf("Defender bulk", "Attacker power"), goal.ordinal, { goal = ReverseGoal.entries[it] }, Modifier.fillMaxWidth())
            SegmentedControl(reverseChoices(goal), hits - 1, { hits = it + 1 }, Modifier.fillMaxWidth())
        }
        val r = result
        if (r == null) SkeletonBlock(Modifier.fillMaxWidth().height(140.dp)) else ReverseAnswer(r, state, actions)
    }
}

@Composable
private fun ReverseAnswer(r: ReverseResult, state: CalcUiState, actions: CalcActions) {
    val side = if (r.goal == ReverseGoal.SURVIVE) CalcSide.DEFENDER else CalcSide.ATTACKER
    val species = if (side == CalcSide.DEFENDER) state.defender.species else state.attacker.species
    SectionCard(title = null) {
        // Icon + words: met, impossible (or SP can't change it), or the answer.
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(if (r.alreadyMet) PixelIcons.check else if (r.plans.isEmpty()) PixelIcons.warn else PixelIcons.info, null)
            Text(reverseStatus(r, state.move.name, state.maxSpPerStat, state.maxSpTotal), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
        val stat = r.stat ?: return@SectionCard
        r.plans.forEach { plan ->
            Text(planLine(plan, stat, r.goal, species.baseStats, state.maxSpPerStat), style = MaterialTheme.typography.bodyLarge)
            PixelButton("Use this build", { actions.onApplyBuild(side, plan) }, style = PixelButtonStyle.Secondary)
        }
    }
}
