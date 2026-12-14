package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.BuildAdvice
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.legalSp

/** H7, the slot editor after the Stat Points card: what this member should run for its job on this team (spec 8.3). */
@Composable
fun SlotTipsCard(data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions) {
    val species = state.slots.getOrNull(index)?.species ?: return
    val vm = rememberEditorBrain(data, state)
    val load by remember(vm, index) { vm.tips(index) }.collectAsStateWithLifecycle(Load.Loading)
    val message by vm.message.collectAsStateWithLifecycle()
    var open by rememberSaveable(index) { mutableStateOf(false) }
    val slot = state.team.slots[index]
    val tips = (load as? Load.Ready)?.value?.let { slotTips(it, slot) }
    PixelCard {
        val summary = when (load) {
            Load.Loading -> "Checking ${species.name}'s job…"
            Load.Failed -> UNAVAILABLE
            is Load.Ready -> tipsHeadline(tips!!.count, species.name)
        }
        ExpandHeader("Tips for this slot", summary, open) { open = !open }
        BrainMessage(vm, message)
        val l = load
        if (open) when (l) {
            Load.Loading -> BrainLoading()
            Load.Failed -> {}
            is Load.Ready -> TipsBody(l.value, tips!!, data, state, index, actions, vm)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TipsBody(advice: BuildAdvice, tips: SlotTips, data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, vm: EditorBrainViewModel) {
    val slot = state.team.slots[index]
    val species = state.slots[index].species ?: return
    val t = MaterialTheme.pokiType
    if (tips.count == 0) {
        ReasonLine(Reason("fits", "This build already fits its job.", tone = Tone.GOOD))
        return
    }
    if (tips.moves.isNotEmpty()) {
        Section("Moves")
        tips.moves.forEach { m ->
            val move = data.movesById[m.moveId] ?: return@forEach
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(move.name, style = t.cardTitle)
                    TypeChip(move.type, size = ChipSize.Sm)
                }
                val replaced = m.replaceIndex?.let { slot.moves.getOrNull(it) }?.let { data.movesById[it]?.name ?: it }
                if (replaced != null) Text("Replaces $replaced", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ReasonList(m.reasons, max = 3)
                PixelButton("Use", {
                    val now = state.team.slots[index]
                    val target = moveTarget(now, m.moveId, m.replaceIndex)
                    if (target == null || m.moveId !in species.learnset) vm.say(STALE_FIX) else actions.onMove(index, target, m.moveId)
                }, style = PixelButtonStyle.Secondary, spokenText = "Use ${move.name}")
            }
        }
        if (tips.moves.size >= 2) PixelButton("Use all ${advice.moves.size} moves", {
            val best = advice.moves.map { it.moveId }.filter { it in species.learnset }
            actions.onApplySlot(index, state.team.slots[index].let { it.copy(moves = movesWith(it.moves, best)) })
        }, shorter = listOf("Use all"), spokenText = "Use all ${advice.moves.size} suggested moves")
    }
    tips.ability?.let { id ->
        Section("Ability")
        Text(data.abilitiesById[id]?.name ?: id, style = t.cardTitle)
        ReasonList(advice.abilityReasons, max = 3)
        PixelButton("Use", {
            if (id in abilityIds(species)) actions.onAbility(index, id) else vm.say(STALE_FIX)
        }, style = PixelButtonStyle.Secondary, spokenText = "Use ${data.abilitiesById[id]?.name ?: id}")
    }
    tips.nature?.let { n ->
        Section("Nature")
        Text(n.label, style = t.cardTitle)
        ReasonList(advice.natureReasons, max = 3)
        PixelButton("Use", { actions.onNature(index, n) }, style = PixelButtonStyle.Secondary, spokenText = "Use ${n.displayName}")
    }
    tips.sp?.let { sp ->
        Section("Stat Points")
        Text(spreadText(sp), style = t.table14)
        ReasonList(advice.spReasons, max = 3)
        PixelButton("Use this spread", {
            actions.onApplySlot(index, state.team.slots[index].copy(sp = legalSp(data, sp)))
        }, style = PixelButtonStyle.Secondary, shorter = listOf("Use"))
    }
}

@Composable
private fun Section(title: String) {
    DashedDivider()
    PixelText(title, Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
