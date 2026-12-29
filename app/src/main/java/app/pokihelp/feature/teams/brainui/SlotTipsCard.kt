package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.BeforeAfterLine
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.DataSourceLine
import app.pokihelp.core.designsystem.components.GuessTag
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.domain.brain.BuildAdvice
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.MoveSuggestion
import app.pokihelp.core.domain.brain.PlaceOptions
import app.pokihelp.core.domain.brain.PopularSet
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.WhyNot
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.page.usedSource
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Everything the slot's tips show: the brain's advice ([load]; the whole proposal while [rebuild]), what players run, and what each tip is worth. */
internal class SlotTipsState(
    val load: Load<BuildAdvice>, val popular: Load<PopularSet?>, val tournament: TournamentSets?, val threats: BrainThreats?,
    /** Points of 100 the team gains with each tip ([tipGains]). */
    val gains: Load<Map<String, Double>>,
    val brain: TeamBrain?,
    val rebuild: Boolean = false, val onRebuild: (Boolean) -> Unit = {},
)

/** [SlotTipsState] from the open team's brain; nothing is worked out until [open]. */
@Composable
internal fun rememberSlotTips(data: GameData, state: TeamEditorUiState, index: Int, open: Boolean): SlotTipsState? {
    if (!EDITOR_BRAIN_READY || !open) return null
    val vm = rememberEditorBrain(data, state)
    var rebuild by rememberSaveable(index) { mutableStateOf(false) }
    val load by remember(vm, index, rebuild) { if (rebuild) vm.rebuild(index) else vm.tips(index) }.collectAsStateWithLifecycle(Load.Loading)
    val popular by remember(vm, index) { vm.popular(index) }.collectAsStateWithLifecycle(Load.Loading)
    val doubles by remember(vm) { vm.doubles() }.collectAsStateWithLifecycle(true)
    val threats by remember(vm) { vm.threats() }.collectAsStateWithLifecycle(null)
    val brain by vm.brains.collectAsStateWithLifecycle(null)
    val tournamentFile by LocalAppContainer.current.meta.tournaments.collectAsStateWithLifecycle()
    val slots = state.team.slots
    val species = slots[index].speciesId
    val tournament = remember(species, tournamentFile, doubles, data) { species?.let { tournamentSets(it, tournamentFile, doubles, data) } }
    val advice = (load as? Load.Ready)?.value
    val gains by produceState<Load<Map<String, Double>>>(Load.Loading, brain, slots, index, advice) {
        value = Load.Loading
        val b = brain ?: return@produceState
        val tips = advice?.let { slotTips(it, slots[index], data) } ?: return@produceState
        value = try {
            Load.Ready(if (tips.count == 0) emptyMap() else withContext(Dispatchers.Default) { tipGains(b, slots, index, tips, data) { ensureActive() } })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Load.Failed
        }
    }
    return SlotTipsState(load, popular, tournament, threats, gains, brain, rebuild) { rebuild = it }
}

/**
 * "Tips for this slot" opened (T11): why players use it, the suggested changes as before and after with what each is worth to the team and
 * "Use", "Use all" (locked moves excepted), then the set beside the popular one. Every option for each place, the rebuild, the tournament
 * sets and the sources stand behind "All options and sources". [onReplace] asks which move goes when a move has no free place;
 * [mostUsed]: the one-tap chips of what players run, first under "All options and sources". [onUseBuild] puts "Why not this one?"'s answer in; [onMessage] says why a tip no longer fits.
 */
@Composable
internal fun SlotTipsBody(
    tips: SlotTipsState, data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions,
    onReplace: (moveId: String) -> Unit, onMessage: (String) -> Unit, onWhyNot: (WhyNot) -> Unit, startMore: Boolean = false,
    mostUsed: (@Composable () -> Unit)? = null,
) {
    val slot = state.team.slots[index]
    val species = state.slots[index].species ?: return
    val t = MaterialTheme.pokiType
    val popular = (tips.popular as? Load.Ready)?.value
    val advice = (tips.load as? Load.Ready)?.value
    Column(Modifier.fillMaxWidth()) {
        val why = popular?.moves?.filter { it.why.isNotEmpty() }.orEmpty().take(WHY_LINES)
        if (why.isNotEmpty()) {
            SectionLabel("Why players use it", Modifier.padding(top = 4.dp))
            why.forEach { m -> Text("${m.move.name}: ${m.why.first().text}", style = t.body) }
        } else if (tips.popular is Load.Ready && popular == null) Text(NO_USAGE_TEXT, Modifier.padding(top = 4.dp), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SectionLabel("Suggested", Modifier.padding(top = 10.dp))
        val gains = (tips.gains as? Load.Ready)?.value
        when {
            tips.load is Load.Failed || tips.gains is Load.Failed -> Text(UNAVAILABLE, style = t.body)
            advice == null || gains == null -> BrainLoading() // a change is offered once it is known to help the team
            else -> Suggested(gainingTips(slotTips(advice, slot, data), gains), gains, data, state, index, actions, onReplace, onMessage)
        }
        PixelDivider()
        if (popular != null) {
            SetVsPopular(setVsPopular(slot, popular, data), usedSource(popular.usage.live, popular.usage.source).label)
            PixelDivider()
        }
        WhyNotRow(tips.brain, data, state.team.slots, index, emptySet(), strong = true, onUse = onWhyNot)
        if (tips.brain is DefaultTeamBrain) PixelDivider()
        var more by rememberSaveable(index) { mutableStateOf(startMore) }
        LeadRow(MORE_TIPS, { more = !more }, open = more)
        if (more) Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            mostUsed?.invoke()
            if (popular != null) PopularBlock(popular)
            tips.tournament?.let { TournamentBlock(it, data) }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                GuessTag()
                Text("Tips are the app's reading of this team.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (advice != null && gains != null) TipReasons(advice, gainingTips(slotTips(advice, slot, data), gains), data)
            if (advice != null) {
                // A kept place takes no option: its lock holds.
                advice.options.map { p -> p.copy(options = p.options.filter { itemAllows(slot.item, it.moveId, data) }) }.filter { it.place !in slot.keep && it.options.isNotEmpty() }.forEach { p -> PlaceOptionsRow(p, data, species, state, index, actions, onMessage) }
                PixelButton(if (tips.rebuild) "Back to tips" else "Rebuild from scratch", { tips.onRebuild(!tips.rebuild) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
            }
            if (advice != null) TipsFooter(advice, popular, tips.tournament, tips.threats)
        }
    }
}

/** Why each suggested change is there, in the brain's words. */
@Composable
private fun TipReasons(advice: BuildAdvice, tips: SlotTips, data: GameData) {
    val all = tips.moves.map { (data.movesById[it.moveId]?.name ?: it.moveId) to it.reasons } + listOfNotNull(
        tips.ability?.let { "Ability" to advice.abilityReasons }, tips.nature?.let { "Nature" to advice.natureReasons }, tips.sp?.let { "Spread" to advice.spReasons },
    )
    val shown = all.filter { it.second.isNotEmpty() }
    if (shown.isEmpty()) return
    Text("Why these changes", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
    shown.forEach { (what, reasons) ->
        Text(what, style = MaterialTheme.pokiType.label)
        ReasonList(reasons, max = 3)
    }
}

/** The popular set whole: its moves with their shares, ability, item, nature, spread, and the set's own rare moves; a live spread's nature is a guess. */
@Composable
private fun PopularBlock(p: PopularSet) {
    val t = MaterialTheme.pokiType
    Text("Popular set", Modifier.semantics { heading() }, style = t.cardTitle)
    Text(p.moves.joinToString(" · ") { "${it.move.name} ${shareText(it.share)}" }, style = t.body)
    popularFacts(p).forEach { Text(it, style = t.body) }
    popularSpread(p)?.let { line ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(line, Modifier.weight(1f, fill = false), style = t.body)
            if (p.usage.pairingGuessed) GuessTag()
        }
    }
    rareLine(p)?.let { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

internal const val MORE_TIPS = "All options and sources"
/** How many moves say why players use them. */
private const val WHY_LINES = 2

/** The suggested changes, 56 each, then "Use all" when there are two or more. */
@Composable
private fun Suggested(
    tips: SlotTips, gains: Map<String, Double>, data: GameData, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, onReplace: (String) -> Unit, onMessage: (String) -> Unit,
) {
    val slot = state.team.slots[index]
    val species = state.slots[index].species ?: return
    if (tips.count == 0) {
        Row(Modifier.heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelGlyph(Glyphs.check, 10.dp, tint = MaterialTheme.pokiColors.success)
            Text("This set already fits its job.", style = MaterialTheme.pokiType.body)
        }
        return
    }
    val fire = rememberFeedback()
    Column {
        tipRows(tips, slot, data).forEachIndexed { i, r ->
            if (i > 0) PixelDivider()
            TipRow(r, gains[r.key]) {
                when {
                    r.move == null -> actions.onApplySlot(index, withTip(slot, tips, r.key, data))
                    r.move.moveId !in species.learnset || r.move.moveId in slot.moves -> onMessage(STALE_FIX)
                    else -> moveTarget(slot, r.move.moveId, r.move.replaceIndex)?.let { actions.onMove(index, it, r.move.moveId) } ?: onReplace(r.move.moveId)
                }
                fire(Feedback.Success)
            }
        }
        if (ALL_TIPS in gains) PixelButton(
            "Use all", { actions.onApplySlot(index, withAllTips(slot, tips, species, data)) }, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
            style = PixelButtonStyle.Secondary, spokenText = "Use all ${tips.count} suggestions", feedback = Feedback.Success,
        )
    }
}

/** One suggested change: the part over "before → after", what the team gains, and "Use". */
@Composable
private fun TipRow(r: TipLine, gain: Double?, onUse: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(r.part, style = t.caption, color = soft)
            val after = @Composable { Text(r.after, style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            if (r.before == null) after() else BeforeAfterLine(gap = 6.dp) {
                Text(r.before, style = t.body, color = soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                PixelGlyph(Glyphs.arrowRight)
                after()
            }
        }
        if (gain != null) ChangeNumber(gainText(gain), true, style = t.label)
        PixelButton("Use", onUse, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, spokenText = "Use ${r.after}", feedback = null)
    }
}

/** "Your set vs popular": the item always, then only the parts that differ, the popular one with its share. */
@Composable
private fun SetVsPopular(lines: List<PopularLine>, source: String) = Column(Modifier.padding(bottom = 8.dp)) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    SectionLabel("Your set vs popular", Modifier.padding(top = 10.dp))
    val label = if (isLargeText()) 64.dp else 52.dp
    Row(Modifier.fillMaxWidth().heightIn(min = 20.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(label))
        Text("Your set", Modifier.weight(1f), style = t.caption, color = soft)
        Text("Popular · $source", Modifier.weight(1f), style = t.caption, color = soft)
    }
    lines.forEach { l ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 28.dp).clearAndSetSemantics { contentDescription = "${l.part}: yours ${l.mine}, popular ${l.popular}" },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(l.part, Modifier.width(label), style = t.body, color = soft, maxLines = 1)
            Text(l.mine, Modifier.weight(1f), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(l.popular, Modifier.weight(1f), style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Puts [moveId] in [replaceIndex] (or the first free place) of the slot as it is now; [STALE_FIX] when that no longer fits. */
private fun useMove(moveId: String, replaceIndex: Int?, species: Species, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, onMessage: (String) -> Unit) {
    val target = moveTarget(state.team.slots[index], moveId, replaceIndex)
    if (target == null || moveId !in species.learnset) onMessage(STALE_FIX) else actions.onMove(index, target, moveId)
}

/** "Tournaments": the top-8 headline and move line; the Sample tag when the file is the bundled sample. */
@Composable
private fun TournamentBlock(tour: TournamentSets, data: GameData) {
    val t = MaterialTheme.pokiType
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelText("Tournaments", Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (tour.label == SAMPLE_LABEL) SampleTag(label = SAMPLE_LABEL)
    }
    Text(tournamentHeadline(tour), style = t.body)
    Text(tournamentMoveLine(tour, data), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One move place: a "Show 3 options" toggle (48dp) and, open, each option with its gain, score parts and own "Use". */
@Composable
private fun PlaceOptionsRow(p: PlaceOptions, data: GameData, species: Species, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, onMessage: (String) -> Unit) {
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
    if (open) p.options.forEach { o -> OptionRow(o, p.place, data, species, state, index, actions, onMessage) }
}

@Composable
private fun OptionRow(o: MoveSuggestion, place: Int, data: GameData, species: Species, state: TeamEditorUiState, index: Int, actions: TeamEditorActions, onMessage: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    val move = data.movesById[o.moveId] ?: return
    ActionRow("Use", { useMove(o.moveId, place, species, state, index, actions, onMessage) }, spokenButton = "Use ${move.name}", feedback = Feedback.Success, below = {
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
 * Where the numbers behind the tips come from ([tipsSourceRows]): each line as a caption, a Sample tag beside a sample line.
 * Battle Data's verbatim credit and link show once when the threats or the usage are live.
 */
@Composable
private fun TipsFooter(advice: BuildAdvice, popular: PopularSet?, tournament: TournamentSets?, threats: BrainThreats?) {
    val t = MaterialTheme.pokiType
    // The advice's own usage until the popular set loads (or if it fails): usage numbers in the tips never show without their source.
    val usage = popular?.usage ?: advice.usage
    tipsSourceRows(advice.sources, usage, tournament, threats?.isSample == true).forEach { r ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(r.text, Modifier.weight(1f, fill = false), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (r.sample) SampleTag(label = SAMPLE_LABEL)
        }
    }
    val credit = threats?.liveUpdated?.let { sourceLabel(live = true, updated = dateText(it)) } ?: usage?.takeIf { it.live }?.source
    if (credit != null) DataSourceLine(credit, null, null, url = BATTLE_DATA_SITE)
}
