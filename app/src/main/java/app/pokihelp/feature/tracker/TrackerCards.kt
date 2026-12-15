package app.pokihelp.feature.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelIconsHd
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.StatusIcon
import app.pokihelp.core.designsystem.art.TrackerIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.RiskTag
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.ReasonList
import kotlinx.coroutines.delay

/** What the advisor can't do (spec 8.4, PT2 report): always on screen, collapsed or not. */
const val ADVISOR_NOTE = "Ideas, not a simulator: a one-turn guess with a fixed foe model. Each foe stays in, uses its strongest likely move " +
    "on the target it hurts most, and Protects 1 time in 4 when it can. In this model foes never switch or use status moves, " +
    "and most abilities are not counted."

/** Mega forms [speciesId] can take in this data (not upcoming ones). */
internal fun megaForms(data: GameData, speciesId: String): List<Species> = data.species.filter { it.isMega && it.baseSpecies == speciesId && !it.isUpcoming }

@Composable
private fun MonHeader(sp: Species, side: String, hp: String, fainted: Boolean, trailing: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(sp.spriteId, sp.types.first(), LocalDenseTokens.current.listSprite, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(breakAfterHyphen(sp.name), Modifier.realName(sp.name), style = MaterialTheme.pokiType.cardTitle)
            Text(if (fainted) "$side · Fainted" else "$side · $hp", style = MaterialTheme.pokiType.table14, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing?.invoke()
    }
}

/** Their Pokémon in battle: HP chips, what it showed, the belief's guesses, status and Speed stage (spec 8.4). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TheirCard(data: GameData, st: TrackerState, j: Int, vm: TrackerViewModel, modifier: Modifier) {
    val s = st.session
    val m = st.read.theirs[j]
    val ref = Ref(false, j)
    val speciesId = s.oppPreview[j] ?: return
    val sp = m.megaForm?.let(data.speciesById::get) ?: data.speciesById[speciesId] ?: return
    val opp = st.opp?.get(j)
    var choosingMega by rememberSaveable { mutableStateOf(false) }
    val forms = remember(data, speciesId) { megaForms(data, speciesId) }
    val canMega = m.megaForm == null && forms.isNotEmpty() && st.read.theirs.none { it.megaForm != null }
    PixelCard(modifier) {
        MonHeader(sp, "Theirs", hpText(m, false), m.fainted, if (canMega && !m.fainted) {
            { PixelButton("Mega", { if (forms.size == 1) vm.log(LoggedEvent.Mega(ref, forms[0].id)) else choosingMega = true }, style = PixelButtonStyle.Secondary, spokenText = "${sp.name} Mega Evolved") }
        } else null)
        if (!m.fainted) HpEntry(m.hp, 100, percent = true, sp.name, { vm.setHp(ref, it) }, { vm.stepHp(ref, it) }, { vm.typeHp(ref, it) }, vm::commitTyped)
        if (opp == null) SkeletonBlock(Modifier.fillMaxWidth().height(48.dp)) else GuessLines(data, opp, st.read.facts[j], opp.speedNow)
        if (!m.fainted) StatusAndStages(sp.name, m, ref, showAttack = false, vm)
    }
    if (choosingMega) app.pokihelp.feature.teams.ActionSheet(
        "Which Mega?", forms.map { f -> app.pokihelp.feature.teams.SheetAction(f.name, PixelIcons.sparkle) { vm.log(LoggedEvent.Mega(ref, f.id)) } },
    ) { choosingMega = false }
}

/** My Pokémon in battle: exact HP with steppers and a number field, status, Speed and Attack stages, item used, Mega. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MyCard(data: GameData, st: TrackerState, i: Int, vm: TrackerViewModel, modifier: Modifier) {
    val m = st.read.mine[i]
    val slot = st.session.slots[i]
    val ref = Ref(true, i)
    val base = slot.speciesId?.let(data.speciesById::get) ?: return
    val mega = battleSpecies(data, slot)?.takeIf { it.isMega }
    val sp = if (m.megaForm != null && mega != null) mega else base
    val canMega = mega != null && m.megaForm == null && st.read.mine.none { it.megaForm != null }
    PixelCard(modifier) {
        MonHeader(sp, "Yours", hpText(m, true), m.fainted, if (canMega && !m.fainted) {
            { PixelButton("Mega", { vm.log(LoggedEvent.Mega(ref, mega!!.id)) }, style = PixelButtonStyle.Secondary, spokenText = "Mega Evolve ${base.name}") }
        } else null)
        if (!m.fainted) {
            HpEntry(m.hp, m.maxHp, percent = false, base.name, { vm.setHp(ref, it) }, { vm.stepHp(ref, it) }, { vm.typeHp(ref, it) }, vm::commitTyped)
            StatusAndStages(base.name, m, ref, showAttack = true, vm)
            if (slot.item != null && !m.itemGone && mega == null) {
                PixelButton("Item used up", { vm.log(LoggedEvent.Item(ref, seen = false, gone = true)) }, style = PixelButtonStyle.Secondary, spokenText = "${base.name}'s item was used up or lost")
            } else if (m.itemGone) Text("Item used up", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val HP_CHIPS = listOf(100, 75, 50, 25, 10, 0)

/**
 * An HP entry: quick chips for a percent ([percent]), then - / number field / + for the exact value. The steppers report a change,
 * so the caller applies each tap to its latest value; the field reports every valid number as it is typed, so nothing is lost
 * when another button is tapped while it has focus ([onType], null when emptied; [onLeave] when it loses focus).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HpEntry(
    value: Int, max: Int, percent: Boolean, who: String, onSet: (Int) -> Unit, onStep: (Int) -> Unit,
    onType: (Int?) -> Unit = { it?.let(onSet) }, onLeave: () -> Unit = {},
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(0.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (percent) HP_CHIPS.forEach { v -> PixelFilterChip("$v%", value == v, { onSet(v) }) }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            PixelIconButton(PixelIcons.minus, "$who HP down 1", { onStep(-1) })
            HpField(value, max, if (percent) "%" else "/ $max", who, onType, onLeave)
            PixelIconButton(PixelIcons.plus, "$who HP up 1", { onStep(1) })
        }
    }
}

@Composable
private fun HpField(value: Int, max: Int, unit: String, who: String, onType: (Int?) -> Unit, onLeave: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        BasicTextField(
            text,
            { t ->
                val typed = t.filter(Char::isDigit).take(3)
                val hp = typed.toIntOrNull()?.coerceAtMost(max)
                text = if (hp == max) "$max" else typed // never shows more than the max
                onType(hp)
            },
            Modifier.width(64.dp).heightIn(min = 48.dp).semantics { contentDescription = "$who HP, out of $max" }
                .onFocusChanged {
                    if (focused && !it.isFocused) {
                        text = value.toString() // an emptied field shows the HP again
                        onLeave()
                    }
                    focused = it.isFocused
                }
                .pixelSurface(shape = PixelShapes.c4, fill = c.surfaceContainerLowest, shadowOffset = 2.dp).padding(horizontal = 10.dp, vertical = 12.dp),
            textStyle = MaterialTheme.pokiType.table14.copy(color = c.onSurface), singleLine = true, cursorBrush = SolidColor(c.onSurface),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        Text(unit, style = MaterialTheme.pokiType.table14, color = c.onSurfaceVariant)
    }
}

private val STATUSES = listOf(Status.PARALYSIS, Status.BURN)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusAndStages(who: String, m: MonNow, ref: Ref, showAttack: Boolean, vm: TrackerViewModel) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(0.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        STATUSES.forEach { st ->
            PixelFilterChip(st.label, m.status == st, { vm.log(LoggedEvent.SetStatus(ref, if (m.status == st) Status.NONE else st)) }, leading = { StatusIcon(st, size = 16.dp) })
        }
        if (m.status != Status.NONE && m.status !in STATUSES) Text(m.status.label, style = MaterialTheme.pokiType.body)
        StageStepper("Speed", m.spe, who) { vm.stepStage(ref, SPE, it) }
        if (showAttack) StageStepper("Attack", m.atk, who) { vm.stepStage(ref, ATK, it) }
    }
}

private fun signed(v: Int) = if (v > 0) "+$v" else "$v"

@Composable
private fun StageStepper(label: String, value: Int, who: String, onStep: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label ${signed(value)}", style = MaterialTheme.pokiType.table14)
        PixelIconButton(PixelIcons.minus, "$who $label stage down", { onStep(-1) }, enabled = value > -6)
        PixelIconButton(PixelIcons.plus, "$who $label stage up", { onStep(1) }, enabled = value < 6)
    }
}

private fun mineName(data: GameData, s: TrackerSession, i: Int?) = i?.let { name(data, s.slots[it].speciesId) } ?: "?"
private fun theirName(data: GameData, s: TrackerSession, j: Int?) = j?.let { name(data, s.oppPreview[it]) } ?: "?"

/** Where a card's percentages come from (spec 8.0): the usage source, the Sample tag, or that there is none. */
@Composable
internal fun UsageSourceLine(usage: UsageFile?, doubles: Boolean) {
    // The file loads just after the app starts: only say there is none once it had time to.
    val waited by produceState(false) { delay(USAGE_WAIT_MS); value = true }
    usageSource(usage, doubles)?.let { (label, text) ->
        if (label == SAMPLE_LABEL) StatusTag(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL) else SourceLine(label, text, usage?.sourceUrl)
    }
    noUsageNote(usage, doubles, waited)?.let { HonestyNote(it) }
}

private const val USAGE_WAIT_MS = 3_000L

/** Live calcs (spec 6.2, 8.4): each pair both ways and who moves first. Open by default. */
@Composable
internal fun LiveCard(data: GameData, st: TrackerState, live: LiveState?, usage: UsageFile?) {
    var open by rememberSaveable { mutableStateOf(true) }
    SectionCard("Live calcs", icon = VoxelIcons.calc, trailing = {
        PixelIconButton(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, if (open) "Hide live calcs" else "Show live calcs", { open = !open })
    }) {
        if (!open) return@SectionCard
        UsageSourceLine(usage, st.session.doubles)
        burnNote(st.read)?.let { HonestyNote(it) }
        val ms = live?.matchups
        // Worked out for an earlier log: dimmed until the new numbers arrive. Names always come from the same moment as the numbers.
        val stale = live != null && live.session != st.session
        if (stale) Text(UPDATING, style = MaterialTheme.pokiType.body)
        when {
            st.error || live?.error == true -> HonestyNote(ENGINE_ERROR)
            live == null || ms == null -> PixelProgressBar(null, Modifier.padding(vertical = Spacing.sm))
            ms.isEmpty() -> Text("Nothing to compare: one side has no Pokémon out.", style = MaterialTheme.pokiType.body)
            else -> Column(Modifier.alpha(if (stale) 0.45f else 1f), verticalArrangement = Arrangement.spacedBy(LocalDenseTokens.current.cardGap)) { ms.forEachIndexed { k, mu ->
                if (k > 0) DashedDivider()
                val me = mineName(data, live.session, live.mineAt.getOrNull(mu.mine))
                val them = theirName(data, live.session, live.theirsAt.getOrNull(mu.theirs))
                val body = MaterialTheme.pokiType.body
                Text("$me → $them: " + (mu.myBest?.let { hitLine(data, it) } ?: "no damaging move"), style = body)
                Text("$them → $me: " + (mu.theirBest?.let { hitLine(data, it) } ?: "no known damaging move"), style = body)
                Text(firstLine(mu.theyFirstChance), style = MaterialTheme.pokiType.table14, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } }
        }
    }
}

/** Turn ideas (spec 6.4, 8.4): collapsed by default; the advisor's limits are always shown. */
@Composable
internal fun IdeasCard(data: GameData, st: TrackerState, open: Boolean, ideas: IdeasState, usage: UsageFile?, onOpen: (Boolean) -> Unit) {
    SectionCard("Turn ideas", icon = VoxelIcons.tiers) {
        HonestyNote(ADVISOR_NOTE)
        PixelButton(
            if (open) "Hide turn ideas" else "Show turn ideas", { onOpen(!open) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary,
            icon = if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, shorter = listOf(if (open) "Hide" else "Show"),
        )
        if (!open) return@SectionCard
        UsageSourceLine(usage, st.session.doubles)
        burnNote(st.read)?.let { HonestyNote(it) }
        // Ideas for an earlier log are hidden, never shown as advice for this turn.
        if (ideas is IdeasState.Ready && ideas.live.session != st.session || ideas == IdeasState.Closed || ideas == IdeasState.Working) {
            Text(UPDATING, style = MaterialTheme.pokiType.body)
            PixelProgressBar(null, Modifier.padding(vertical = Spacing.sm))
            return@SectionCard
        }
        when (ideas) {
            IdeasState.Closed, IdeasState.Working -> Unit
            IdeasState.Failed -> HonestyNote("Turn ideas are unavailable right now.")
            is IdeasState.Ready -> if (ideas.ideas.isEmpty()) Text("No ideas: none of yours is out.", style = MaterialTheme.pokiType.body)
            else ideas.ideas.forEachIndexed { k, idea ->
                if (k > 0) DashedDivider()
                val at = ideas.live
                val mine = at.mineAt.map { mineName(data, at.session, it) }
                val theirs = at.theirsAt.map { theirName(data, at.session, it) }
                val bench = at.bench.map { mineName(data, at.session, it) }
                Text("${k + 1}. " + actionsLine(data, idea.actions, mine, theirs, bench), style = MaterialTheme.pokiType.cardTitle)
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    RiskTag(idea.risk)
                    Text("One of yours faints first: ${guess(idea.lossChance)}", Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ReasonList(idea.reasons, max = 3)
            }
        }
    }
}

private const val UPDATING = "Updating for your latest log…"

/** Which log sheet is open. */
enum class LogSheet { MOVE, ITEM, ABILITY, SWITCH, FAINTED }

private class Tile(val label: String, val icon: ImageVector, val enabled: Boolean = true, val onClick: () -> Unit)

/** The log bar (spec 8.4), above the gesture inset: seven big tiles, one row when each gets 52dp, else 4 + 3. */
@Composable
internal fun LogBar(data: GameData, st: TrackerState, vm: TrackerViewModel) {
    var sheet by rememberSaveable { mutableStateOf<LogSheet?>(null) }
    val tiles = listOf(
        Tile("Move", TrackerIcons.move) { vm.commitTyped(); sheet = LogSheet.MOVE },
        Tile("Switch", PixelIconsHd.swap) { vm.commitTyped(); sheet = LogSheet.SWITCH },
        Tile("Item", TrackerIcons.item) { vm.commitTyped(); sheet = LogSheet.ITEM },
        Tile("Ability", TrackerIcons.ability) { vm.commitTyped(); sheet = LogSheet.ABILITY },
        Tile("Fainted", TrackerIcons.fainted) { vm.commitTyped(); sheet = LogSheet.FAINTED },
        Tile("Next turn", TrackerIcons.nextTurn) { vm.onNextTurn() },
        Tile("Undo", TrackerIcons.undo, st.session.canUndo) { vm.onUndo() },
    )
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        DashedDivider()
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
            val gap = 4.dp
            val perRow = if ((maxWidth - gap * 6) / 7 >= 52.dp) 7 else 4
            val w = (maxWidth - gap * (perRow - 1)) / perRow
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                tiles.chunked(perRow).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { LogTile(it, Modifier.width(w)) } }
                }
            }
        }
    }
    when (sheet) {
        LogSheet.MOVE -> MoveSheet(data, st, vm::log) { sheet = null }
        LogSheet.ITEM -> ItemSheet(data, st, vm::log) { sheet = null }
        LogSheet.ABILITY -> AbilitySheet(data, st, vm::log) { sheet = null }
        LogSheet.SWITCH -> SwitchSheet(data, st, vm::log) { sheet = null }
        LogSheet.FAINTED -> FaintSheet(data, st, vm::log) { sheet = null }
        null -> Unit
    }
}

@Composable
private fun LogTile(t: Tile, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val narrow = LocalNarrowWindow.current // two rows there: shorter tiles leave more room for the cards
    PixelSurface(
        modifier.heightIn(min = if (narrow) 48.dp else 56.dp), shape = PixelShapes.c4, color = c.surfaceContainerLowest,
        contentColor = c.onSurface, shadow = 2.dp, onClick = t.onClick, enabled = t.enabled,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = if (narrow) 2.dp else 4.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            PixelImage(t.icon, if (narrow) 16.dp else 24.dp, null)
            PixelText(t.label, maxLines = 2, color = if (t.enabled) c.onSurface else c.onSurfaceVariant)
        }
    }
}
