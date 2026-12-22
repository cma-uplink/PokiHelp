package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.designsystem.components.GuessTag
import app.pokihelp.feature.meta.dateText
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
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
            Load.Loading -> "Checking ${displayName(species)}'s job…"
            Load.Failed -> UNAVAILABLE
            is Load.Ready -> tipsHeadline(tips!!.count, displayName(species))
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

@Composable
private fun TipsBody(advice: BuildAdvice, tips: SlotTips, data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, vm: EditorBrainViewModel) {
    val slot = state.team.slots[index]
    val species = state.slots[index].species ?: return
    val t = MaterialTheme.pokiType
    // Every tip is the app's reading of the team, never a fact from a source: one Guess line says so.
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        GuessTag()
        Text("Tips are the app's reading of this team.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (tips.count == 0) {
        ReasonLine(Reason("fits", "This build already fits its job.", tone = Tone.GOOD))
        TipsFooter(advice, vm)
        return
    }
    if (tips.moves.isNotEmpty()) {
        Section("Moves")
        tips.moves.forEach { m ->
            val move = data.movesById[m.moveId] ?: return@forEach
            val replaced = m.replaceIndex?.let { slot.moves.getOrNull(it) }?.let { data.movesById[it]?.name ?: it }
            ActionRow("Use", {
                val now = state.team.slots[index]
                val target = moveTarget(now, m.moveId, m.replaceIndex)
                if (target == null || m.moveId !in species.learnset) vm.say(STALE_FIX) else actions.onMove(index, target, m.moveId)
            }, spokenButton = "Use ${move.name}", below = {
                if (replaced != null) Text("Replaces $replaced", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ReasonList(m.reasons, max = 3)
            }) {
                TypeChipFlow(gap = Spacing.sm, lineGap = Spacing.xs) {
                    Text(move.name, style = t.cardTitle)
                    TypeChip(move.type, size = ChipSize.Full)
                }
            }
        }
        if (tips.moves.size >= 2) PixelButton("Use all", {
            val learnable = tips.moves.filter { it.moveId in species.learnset }
            actions.onApplySlot(index, state.team.slots[index].let { now -> now.copy(moves = useAll(now.moves, learnable, keep = now.keep)) })
        }, spokenText = "Use all ${tips.moves.size} suggested moves")
    }
    tips.ability?.let { id ->
        Section("Ability")
        val name = data.abilitiesById[id]?.name ?: id
        ActionRow("Use", { if (id in abilityIds(species)) actions.onAbility(index, id) else vm.say(STALE_FIX) }, spokenButton = "Use $name", below = {
            ReasonList(advice.abilityReasons, max = 3)
        }) { Text(name, style = t.cardTitle) }
    }
    tips.nature?.let { n ->
        Section("Nature")
        ActionRow("Use", { actions.onNature(index, n) }, spokenButton = "Use ${n.displayName}", below = {
            ReasonList(advice.natureReasons, max = 3)
        }) { Text(n.label, style = t.cardTitle) }
    }
    tips.sp?.let { sp ->
        Section("Stat Points")
        ActionRow("Use", { actions.onApplySlot(index, state.team.slots[index].copy(sp = legalSp(data, sp))) }, spokenButton = "Use this spread", below = {
            ReasonList(advice.spReasons, max = 3)
        }) { Text(spreadText(sp), style = t.numberDense) }
    }
    TipsFooter(advice, vm)
}

/** Where the numbers behind the tips come from; Battle Data's verbatim credit and link when its ranks were used. */
@Composable
private fun TipsFooter(advice: BuildAdvice, vm: EditorBrainViewModel) {
    val t = MaterialTheme.pokiType
    val threats by remember(vm) { vm.threats() }.collectAsStateWithLifecycle(null)
    val live = threats?.liveUpdated
    if (advice.sources.isEmpty() && live == null) return
    PixelDivider()
    if (live != null) {
        Text("Threats: ${threats?.short}", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        DataSourceLine(sourceLabel(live = true, updated = dateText(live)), null, null, url = BATTLE_DATA_SITE)
    } else advice.sources.forEach { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun Section(title: String) {
    PixelDivider()
    PixelText(title, Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
