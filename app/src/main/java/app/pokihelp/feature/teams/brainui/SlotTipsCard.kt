package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.designsystem.components.GuessTag
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.feature.meta.dateText
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.BuildAdvice
import app.pokihelp.core.domain.brain.MoveSuggestion
import app.pokihelp.core.domain.brain.PlaceOptions
import app.pokihelp.core.domain.brain.PopularSet
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.data.Species
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.ui.LocalAppContainer

/**
 * H7: what this member should run for its job on this team (spec 8.3). The slot editor puts it under its header once there is a
 * tip ([onTips] gets the count when it is worked out; B28), else after the Stat Points card. [footerCredit]: the page's own
 * footer already carries Battle Data's credit, so the card leaves its copy out (A8: the credit once per screen).
 */
@Composable
fun SlotTipsCard(data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, footerCredit: Boolean = false, onTips: (Int) -> Unit = {}) {
    val species = state.slots.getOrNull(index)?.species ?: return
    val vm = rememberEditorBrain(data, state)
    // "Rebuild from scratch" swaps the card to the full rebuild until "Back to tips".
    var rebuild by rememberSaveable(index) { mutableStateOf(false) }
    val load by remember(vm, index, rebuild) { if (rebuild) vm.rebuild(index) else vm.tips(index) }.collectAsStateWithLifecycle(Load.Loading)
    val popularLoad by remember(vm, index) { vm.popular(index) }.collectAsStateWithLifecycle(Load.Loading)
    val doubles by remember(vm) { vm.doubles() }.collectAsStateWithLifecycle(true)
    val tournamentFile by LocalAppContainer.current.meta.tournaments.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var open by rememberSaveable(index) { mutableStateOf(false) }
    val slot = state.team.slots[index]
    val tips = (load as? Load.Ready)?.value?.let { slotTips(it, slot) }
    val tournament = remember(slot.speciesId, tournamentFile, doubles, data) { slot.speciesId?.let { tournamentSets(it, tournamentFile, doubles, data) } }
    val count = tips?.count
    LaunchedEffect(count) { count?.let(onTips) }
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
            is Load.Ready -> TipsBody(l.value, tips!!, popularLoad, tournament, rebuild, { rebuild = it }, data, state, index, actions, vm, footerCredit)
        }
    }
}

@Composable
private fun TipsBody(
    advice: BuildAdvice, tips: SlotTips, popularLoad: Load<PopularSet?>, tournament: TournamentSets?, rebuild: Boolean, onRebuild: (Boolean) -> Unit,
    data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, vm: EditorBrainViewModel, footerCredit: Boolean,
) {
    val slot = state.team.slots[index]
    val species = state.slots[index].species ?: return
    val t = MaterialTheme.pokiType
    val popular = (popularLoad as? Load.Ready)?.value
    // 1-2. Usage facts first, with no Guess tag: they are numbers from the source the footer names.
    if (popularLoad is Load.Ready) {
        if (popular != null) PopularBlock(popular) else NoteRow(NO_USAGE_TEXT)
    }
    // 3. Top-8 sets are their own list, never mixed with usage numbers.
    tournament?.let { TournamentBlock(it, data) }
    // 4. Every tip below is the app's reading of the team, never a fact from a source: one Guess line says so for all of them.
    PixelDivider()
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        GuessTag()
        Text("Tips are the app's reading of this team.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    popular?.moves?.filter { it.why.isNotEmpty() }?.takeIf { it.isNotEmpty() }?.let { why ->
        Text("Why players use it", style = t.body.copy(fontWeight = FontWeight.SemiBold))
        why.forEach { m ->
            Text(m.move.name, style = t.cardTitle)
            ReasonList(m.why, max = 2)
        }
    }
    // 5. Moves: the swaps and fills, the options per place, "Use all", and the rebuild switch.
    // A heading with nothing under it (a rebuild that only changes the nature, say) is left out.
    val optionPlaces = advice.options.count { it.place !in slot.keep && it.options.isNotEmpty() }
    if (showMovesSection(tips, optionPlaces)) Section("Moves")
    if (tips.count == 0) ReasonLine(Reason("fits", "This build already fits its job.", tone = Tone.GOOD))
    tips.moves.forEach { m ->
        val move = data.movesById[m.moveId] ?: return@forEach
        val replaced = m.replaceIndex?.let { slot.moves.getOrNull(it) }?.let { data.movesById[it]?.name ?: it }
        ActionRow("Use", { useMove(m.moveId, m.replaceIndex, species, state, index, actions, vm) }, spokenButton = "Use ${move.name}", feedback = Feedback.Success, below = {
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
    // A kept place takes no option: its lock holds.
    advice.options.filter { it.place !in slot.keep && it.options.isNotEmpty() }.forEach { p -> PlaceOptionsRow(p, data, species, state, index, actions, vm) }
    if (rebuild) PixelButton("Back to tips", { onRebuild(false) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
    else PixelButton("Rebuild from scratch", { onRebuild(true) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
    // 6. Ability, nature and SP for the set the user ends up with.
    tips.ability?.let { id ->
        Section("Ability")
        val name = data.abilitiesById[id]?.name ?: id
        ActionRow("Use", { if (id in abilityIds(species)) actions.onAbility(index, id) else vm.say(STALE_FIX) }, spokenButton = "Use $name", feedback = Feedback.Success, below = {
            ReasonList(advice.abilityReasons, max = 3)
        }) { Text(name, style = t.cardTitle) }
    }
    tips.nature?.let { n ->
        Section("Nature")
        ActionRow("Use", { actions.onNature(index, n) }, spokenButton = "Use ${n.displayName}", feedback = Feedback.Success, below = {
            ReasonList(advice.natureReasons, max = 3)
        }) { Text(n.label, style = t.cardTitle) }
    }
    tips.sp?.let { sp ->
        Section("Stat Points")
        ActionRow("Use", { actions.onApplySlot(index, state.team.slots[index].copy(sp = legalSp(data, sp))) }, spokenButton = "Use this spread", feedback = Feedback.Success, below = {
            ReasonList(advice.spReasons, max = 3)
        }) { Text(spreadText(sp), style = t.numberDense) }
    }
    // 7. Every source and date behind the card.
    TipsFooter(advice, popular, tournament, vm, footerCredit)
}

/** Puts [moveId] in [replaceIndex] (or the first free place) of the slot as it is now; [STALE_FIX] when that no longer fits. */
private fun useMove(moveId: String, replaceIndex: Int?, species: Species, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, vm: EditorBrainViewModel) {
    val target = moveTarget(state.team.slots[index], moveId, replaceIndex)
    if (target == null || moveId !in species.learnset) vm.say(STALE_FIX) else actions.onMove(index, target, moveId)
}

/** "Popular set": the top moves with their share, then ability, item, nature and spread; only a paired live spread is a guess. */
@Composable
private fun PopularBlock(p: PopularSet) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelText("Popular set", Modifier.semantics { heading() }, color = muted)
    TypeChipFlow(gap = Spacing.md, lineGap = Spacing.xs) {
        p.moves.forEach { Text("${it.move.name} ${shareText(it.share)}", style = t.cardTitle) }
    }
    popularFacts(p).forEach { Text(it, style = t.body) }
    popularSpread(p)?.let { line ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(line, Modifier.weight(1f, fill = false), style = t.body)
            if (p.usage.pairingGuessed) GuessTag()
        }
    }
    val rare = rareLine(p)
    val missing = missingLine(p)
    if (rare != null || missing != null) {
        Text("Your set vs popular", style = t.body.copy(fontWeight = FontWeight.SemiBold))
        rare?.let { Text(it, style = t.body, color = muted) }
        missing?.let { Text(it, style = t.body, color = muted) }
    }
}

/** "Tournaments": the top-8 headline and move line; the Sample tag when the file is the bundled sample. */
@Composable
private fun TournamentBlock(tour: TournamentSets, data: GameData) {
    val t = MaterialTheme.pokiType
    PixelDivider()
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelText("Tournaments", Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (tour.label == SAMPLE_LABEL) SampleTag(label = SAMPLE_LABEL)
    }
    Text(tournamentHeadline(tour), style = t.body)
    Text(tournamentMoveLine(tour, data), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One move place: a "Show 3 options" toggle (48dp) and, open, each option with its gain, score parts and own "Use". */
@Composable
private fun PlaceOptionsRow(p: PlaceOptions, data: GameData, species: Species, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, vm: EditorBrainViewModel) {
    val t = MaterialTheme.pokiType
    var open by rememberSaveable(index, p.place) { mutableStateOf(false) }
    val current = p.current?.let { data.movesById[it]?.name ?: it } ?: "Empty place"
    val label = if (open) "Hide options" else if (p.options.size == 1) "Show 1 option" else "Show ${p.options.size} options"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
            .pixelClickable(role = Role.Button, onClickLabel = label) { open = !open },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Move ${p.place + 1}: $current", style = t.body.copy(fontWeight = FontWeight.SemiBold))
            Text(label, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
    }
    if (open) p.options.forEach { o -> OptionRow(o, p.place, data, species, state, index, actions, vm) }
}

@Composable
private fun OptionRow(o: MoveSuggestion, place: Int, data: GameData, species: Species, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, vm: EditorBrainViewModel) {
    val t = MaterialTheme.pokiType
    val move = data.movesById[o.moveId] ?: return
    ActionRow("Use", { useMove(o.moveId, place, species, state, index, actions, vm) }, spokenButton = "Use ${move.name}", feedback = Feedback.Success, below = {
        o.gain?.let { Text(gainText(it), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        partsLine(o.parts).takeIf { it.isNotEmpty() }?.let { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }) {
        TypeChipFlow(gap = Spacing.sm, lineGap = Spacing.xs) {
            Text(move.name, style = t.cardTitle)
            TypeChip(move.type, size = ChipSize.Full)
        }
    }
}

/**
 * Where the numbers behind the card come from ([tipsSourceRows]): each line as a caption, a Sample tag beside a sample line.
 * Battle Data's verbatim credit and link show once when the threats or the usage are live.
 */
@Composable
private fun TipsFooter(advice: BuildAdvice, popular: PopularSet?, tournament: TournamentSets?, vm: EditorBrainViewModel, footerCredit: Boolean) {
    val t = MaterialTheme.pokiType
    val threats by remember(vm) { vm.threats() }.collectAsStateWithLifecycle(null)
    // The advice's own usage until the popular set loads (or if it fails): usage numbers in the tips never show without their source.
    val usage = popular?.usage ?: advice.usage
    val rows = tipsSourceRows(advice.sources, usage, tournament, threats?.isSample == true)
    val credit = (threats?.liveUpdated?.let { sourceLabel(live = true, updated = dateText(it)) } ?: usage?.takeIf { it.live }?.source).takeIf { !footerCredit }
    if (rows.isEmpty() && credit == null) return
    PixelDivider()
    rows.forEach { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(r.text, Modifier.weight(1f, fill = false), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (r.sample) SampleTag(label = SAMPLE_LABEL)
        }
    }
    if (credit != null) DataSourceLine(credit, null, null, url = BATTLE_DATA_SITE)
}

@Composable
private fun Section(title: String) {
    PixelDivider()
    PixelText(title, Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
