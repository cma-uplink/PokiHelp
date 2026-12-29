package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelVerticalDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.disabledLook
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.slabRampFor
import app.pokihelp.core.domain.brain.BestKind
import app.pokihelp.core.domain.brain.BestTeam
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FoeMatchup
import app.pokihelp.core.domain.brain.MemberPick
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.worstMatchups
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.ExpandRow
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.page.stripSprite
import app.pokihelp.feature.teams.page.StripPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** What the result shows besides the team: how it is saved, who was swapped by hand and why a save failed. */
internal data class BestSixResultState(
    val team: BestTeam, val anchored: Boolean = false, val swapped: Set<Int> = emptySet(), val savedAs: String? = null, val saveFailed: Boolean = false,
)

internal class BestSixResultActions(
    val alternatives: (Int) -> StateFlow<Load<List<OtherPick>>>, val onSwap: (Int, OtherPick) -> Unit = { _, _ -> }, val onKind: (BestKind) -> Unit = {},
    val onPick: (PickMode) -> Unit = {}, val onSave: () -> Unit = {}, val onShare: () -> Unit = {}, val onOpen: () -> Unit = {}, val onAgain: () -> Unit = {},
)

/** The pane with the answer on a wide page; the members get the rest. */
private val ANSWER_PANE = 488.dp
/** Narrower than this the two panes would crowd each other. */
private val TWO_PANES_FROM = 800.dp

/** The finished team (B8): the three teams to choose from, the grade, how to play it and the members; Save and Share stay in reach. On a wide page the members stand beside it. */
@Composable
internal fun BestSixResult(s: BestSixResultState, data: GameData, engine: TeamBrain?, act: BestSixResultActions, whyNot: @Composable () -> Unit = {}) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val scroll = rememberScrollState()
    val tops = remember(s.team.kind) { mutableStateMapOf<Int, Int>() } // where each member's row starts, for a tap on the strip
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()
    val show: (Int) -> Unit = { i -> tops[i]?.let { y -> scope.launch { if (reduced) scroll.scrollTo(y) else scroll.animateScrollTo(y) } } }
    if (LocalWidthClass.current == WidthClass.Expanded && maxWidth >= TWO_PANES_FROM) Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(ANSWER_PANE).fillMaxHeight()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl).padding(top = 4.dp, bottom = 8.dp)) {
                Answer(s, data, act, show)
                AfterMembers(s, engine, act, whyNot)
            }
            ResultBar(s, act, inPane = true)
        }
        PixelVerticalDivider()
        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll).padding(horizontal = Spacing.xl).padding(top = Spacing.sm, bottom = Spacing.lg)) {
            SectionLabel("Members")
            Members(s, data, act, tops)
        }
    } else Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = screenPadding()).padding(top = 4.dp, bottom = 8.dp)) {
            Answer(s, data, act, show)
            Members(s, data, act, tops)
            AfterMembers(s, engine, act, whyNot)
        }
        ResultBar(s, act)
    }
}

/** The chooser, the six and the grade, then how to play it. */
@Composable
private fun ColumnScope.Answer(s: BestSixResultState, data: GameData, act: BestSixResultActions, onMember: (Int) -> Unit) {
    KindRow(s.team, act.onKind)
    SixStrip(s.team.slots, data, Modifier.padding(top = 12.dp, bottom = 4.dp), onMember) { "Show ${it}'s row" }
    GradeWords(s)
    // The honest line when the anchor limits every team, or its partners carry it (pivot spec 3).
    s.team.note?.let { MarkedLine(it, StatusTone.WARN, Modifier.padding(bottom = 6.dp)) }
    PixelDivider()
    s.team.plan?.let { plan ->
        Column(Modifier.padding(vertical = 6.dp)) {
            PlanLine("Style", plan.style)
            plan.leads.firstOrNull()?.let { PlanLine("Lead", it.names) }
            plan.back?.let { PlanLine("Back", it.names) }
        }
        PixelDivider()
    }
}

/** The grade tile with "Grade A · 84 of 100" and the worst matchup; a saved team says so there instead. */
@Composable
private fun GradeWords(s: BestSixResultState) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val view = gradeView(s.team.score)
    val t = MaterialTheme.pokiType
    GradeTile(view.square, view.tone, GradeSize.Large)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (s.savedAs != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelGlyph(Glyphs.check, tint = MaterialTheme.pokiColors.success)
                Text("Saved as ${s.savedAs}", style = t.cardTitle)
            }
            Text("In My teams", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(view.headline, style = t.cardTitle)
            s.team.worst?.let { LimitLine(worstLine(it, s.team.slots.size)) }
        }
        if (s.saveFailed) MarkedLine("Couldn't save the team. Try again.", StatusTone.BAD)
    }
}

@Composable
private fun PlanLine(label: String, value: String) = Row(
    Modifier.fillMaxWidth().padding(vertical = 3.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    Text(label, Modifier.width(56.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, Modifier.weight(1f), style = MaterialTheme.pokiType.body, fontWeight = FontWeight.Medium)
}

/** The six sprites with their items in one row, empty places as raised tiles; [onTap] gets the place, [spoken] says what a tap does with that name. */
@Composable
internal fun SixStrip(slots: List<TeamSlot>, data: GameData, modifier: Modifier = Modifier, onTap: ((Int) -> Unit)? = null, spoken: (String) -> String = { it }) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val side = stripSprite(maxWidth.value, StripPlace.ROW).dp
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    Row(horizontalArrangement = Arrangement.spacedBy(StripPlace.ROW.gap)) {
        repeat(TEAM_SIZE) { i ->
            val slot = slots.getOrNull(i) ?: TeamSlot()
            val s = battleSpecies(data, slot)
            Box(
                Modifier.size(side, 48.dp).then(
                    if (s == null) Modifier.clearAndSetSemantics { contentDescription = "Place ${i + 1}, empty" }
                    else if (onTap == null) Modifier.clearAndSetSemantics { contentDescription = displayName(s) }
                    else Modifier.pixelClickable(role = Role.Button) { onTap(i) }
                        .clearAndSetSemantics { contentDescription = displayName(s); role = Role.Button; onClick(spoken(displayName(s))) { onTap(i); true } },
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (s == null) EmptySlot(side, plus = false)
                else SpriteSlot(s.spriteId, s.types.first(), side, shiny = slot.shiny, contentDescription = null, itemId = slot.item, itemMegaTypes = slot.item?.let(megaTypes::get))
            }
        }
    }
}

/**
 * Strongest, Safest and Different in one row of three equal cells, each with its grade and score; the one on screen wears the selection
 * look. A kind with no team of its own is quiet and says [SAME_AS_STRONGEST].
 */
@Composable
private fun KindRow(team: BestTeam, onKind: (BestKind) -> Unit) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val quiet = disabledLook(c)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        BestKind.entries.forEach { kind ->
            val x = if (kind == team.kind) team else team.alternatives.firstOrNull { it.kind == kind }
            val on = x === team
            val raised = x != null && !on
            val fill = if (x == null) quiet.fill else if (on) pick.fill else MaterialTheme.pokiColors.raisedFill
            val ink = if (x == null) quiet.content else if (on) pick.content else c.onSurface
            Box(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp).selectable(on, enabled = x != null, role = Role.RadioButton) { if (!on) onKind(kind) }
                    .pixelSurface(
                        PixelShapes.c4, fill, if (x == null) quiet.border else if (on) pick.fill else c.outline,
                        depth = if (raised) SlabDepth.Raised else SlabDepth.None, ramp = if (raised) slabRampFor(fill) else null,
                    )
                    .semantics(mergeDescendants = true) { contentDescription = "${kind.label}, ${x?.let { gradeView(it.score).spoken } ?: SAME_AS_STRONGEST}" },
                contentAlignment = Alignment.Center,
            ) {
                if (on) Box(Modifier.matchParentSize()) { SelectedNotch(pick.notch) }
                Column(Modifier.padding(start = 6.dp, end = 6.dp, bottom = if (raised) 0.dp else 3.dp), verticalArrangement = Arrangement.spacedBy(1.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    OneLineText(kind.label, style = t.caption, color = ink)
                    if (x != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(x.score.grade?.label ?: "–", style = t.pixelLetter, color = ink)
                        Text("${x.score.total.roundToInt()}", style = t.numberMid, color = ink)
                    } else Text(SAME_AS_STRONGEST, style = t.caption, color = ink, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }
    }
}

/** Under a kind the build has no team of its own for: Strongest is that team too. */
internal const val SAME_AS_STRONGEST = "Same as Strongest"

/** "Worst matchup: Heatran, 1 of 6 beats it". */
internal fun worstLine(worst: FoeMatchup, size: Int): String = "Worst matchup: ${worst.foe.name}, " + beatenWords(worst, size)

private fun beatenWords(m: FoeMatchup, size: Int): String = when (val n = m.beatenBy.size) {
    0 -> "none of $size beats it"
    1 -> "1 of $size beats it"
    else -> "$n of $size beat it"
}

@Composable
private fun Members(s: BestSixResultState, data: GameData, act: BestSixResultActions, tops: MutableMap<Int, Int>) {
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    val members = remember(s.team) { s.team.members.sortedBy { it.slotIndex } }
    val reasons = remember(s.team, data) { ownReasonFirst(members.map { memberReasons(it, memberFitNote(data, s.team.slots, it.slotIndex)) }) }
    members.forEachIndexed { i, pick ->
        MemberRow(s, pick, reasons[i], data, megaTypes, act, Modifier.onGloballyPositioned { tops[pick.slotIndex] = it.positionInParent().y.roundToInt() })
    }
}

/**
 * One member: its sprite with the item, name, item and why it is in; a tap opens its whole set and every reason. "Other picks" at the end
 * opens the Pokémon that could take its place. The Pokémon the team is built around has none.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberRow(s: BestSixResultState, pick: MemberPick, reasons: List<Reason>, data: GameData, megaTypes: Map<String, List<String>>, act: BestSixResultActions, modifier: Modifier) {
    val slot = s.team.slots.getOrNull(pick.slotIndex) ?: pick.candidate.slot
    val species = battleSpecies(data, slot) ?: return
    val name = displayName(species)
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val anchor = s.anchored && pick.slotIndex == 0 // the engine keeps it in slot 0
    // Keyed by the member: a swap brings a new one, and its row starts closed.
    var set by rememberSaveable(name) { mutableStateOf(false) }
    var others by rememberSaveable(name) { mutableStateOf(false) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 63.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = 60.dp).semantics(mergeDescendants = true) { stateDescription = if (set) "Expanded" else "Collapsed" }
                    .pixelClickable(role = Role.Button, onClickLabel = if (set) "Hide its set" else "Show its set") { set = !set }.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                SpriteSlot(species.spriteId, species.types.first(), Sprites.row, shiny = slot.shiny, contentDescription = null, itemId = slot.item, itemMegaTypes = slot.item?.let(megaTypes::get))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.realName(name), style = t.cardTitle)
                        if (anchor) MiniTag(YOUR_PICK, dense = true)
                        if (pick.slotIndex in s.swapped) MiniTag(YOUR_SWAP, dense = true)
                        if (!pick.candidate.owned && notOwnedTagShown(s.team.notOwnedCount)) MiniTag("Not owned", dense = true)
                    }
                    Text(slot.item?.let { data.itemsById[it]?.name } ?: "No item", style = t.caption, color = soft)
                    reasons.firstOrNull()?.let { Text(it.text, style = t.caption) }
                }
            }
            if (!anchor) AccentToggle(OTHER_PICKS, others, "$OTHER_PICKS for $name", twoLines = isLargeText()) { others = !others }
        }
        if (set) Column(Modifier.padding(start = 52.dp, bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            pick.candidate.buildLabel?.let { Text(it, style = t.caption, color = soft) }
            Text(buildSummary(slot, data), style = t.body)
            reasons.drop(1).forEach { ReasonLine(it, oneLine = false) }
        }
        if (others) OtherPicks(data, remember(s.team) { act.alternatives(pick.slotIndex) }) { act.onSwap(pick.slotIndex, it) }
        PixelDivider()
    }
}

/** Accent words with an arrow at a row's end that open and close what is under the row: 48dp high, at least 48 wide. [twoLines]: a word a line, so the text beside it keeps its room. */
@Composable
internal fun AccentToggle(label: String, open: Boolean, spoken: String, twoLines: Boolean = false, onToggle: () -> Unit) = Row(
    Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onToggle)
        .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; stateDescription = if (open) "Expanded" else "Collapsed"; onClick(if (open) "Close" else "Open") { onToggle(); true } },
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val accent = MaterialTheme.colorScheme.primary
    Text(if (twoLines) label.replace(' ', '\n') else label, style = MaterialTheme.pokiType.label, color = accent, maxLines = if (twoLines) 2 else 1, softWrap = false)
    PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = accent)
}

/** The Pokémon that could take a member's place (B8d), best first: the change is the whole team's score, and "Swap in" puts one there. */
@Composable
internal fun OtherPicks(data: GameData, picks: StateFlow<Load<List<OtherPick>>>, onSwap: (OtherPick) -> Unit) = Column(Modifier.padding(bottom = Spacing.sm)) {
    val load by picks.collectAsStateWithLifecycle()
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    when (val l = load) {
        is Load.Loading -> SkeletonRows(count = 2)
        is Load.Failed -> Text(UNAVAILABLE, style = MaterialTheme.pokiType.body, color = soft)
        is Load.Ready -> if (l.value.isEmpty()) Text(NO_OTHER_PICK, style = MaterialTheme.pokiType.body, color = soft) else l.value.forEach { OtherPickRow(data, it) { onSwap(it) } }
    }
}

@Composable
private fun OtherPickRow(data: GameData, pick: OtherPick, onSwap: () -> Unit) {
    val species = data.speciesById[pick.speciesId] ?: return
    val name = displayName(species)
    val t = MaterialTheme.pokiType
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier.padding(start = 19.dp).fillMaxWidth().heightIn(min = 48.dp).drawBehind { drawRect(line, Offset.Zero, Size(2.dp.toPx(), size.height)) }.padding(start = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, contentDescription = null)
        Column(Modifier.weight(1f).padding(vertical = 4.dp).semantics(mergeDescendants = true) {}) {
            Text(name, Modifier.realName(name), style = t.cardTitle)
            // A pick that works against the speed plan or the weather says so; else why it is worth a try.
            (pick.note ?: pick.reason)?.let { Text(it.text, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        EngineGain(pick.change)
        PixelButton("Swap in", onSwap, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Swap in $name", maxLines = 1, pad = 10.dp)
    }
}

/** Under the members: what the team brings, what it has to watch, "Why not this one?", and the two ways to build again. */
@Composable
private fun AfterMembers(s: BestSixResultState, engine: TeamBrain?, act: BestSixResultActions, whyNot: @Composable () -> Unit) {
    val team = s.team
    val size = team.slots.size
    val watch by produceState<List<String>?>(null, engine, team.slots, s.savedAs != null) {
        value = null // never the last team's lines under this one
        value = withContext(Dispatchers.Default) { runCatching { watchLines(engine, team, saved = s.savedAs != null) }.getOrDefault(emptyList()) }
    }
    var brings by rememberSaveable { mutableStateOf(false) }
    ExpandRow(BRINGS, brings, { brings = !brings }, what = "what it brings")
    if (brings) Column(Modifier.padding(bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        partHighlights(team.score).firstOrNull()?.let { MarkedLine(it.text, StatusTone.GOOD) }
        team.plan?.winCondition?.takeIf { it.isNotBlank() }?.let { MarkedLine(it, StatusTone.GOOD) }
        Text(
            bestSixInfoLine(team.evaluated, team.notOwnedCount, if (team.timedOut) seconds(BEST_SIX_BUDGET_MS) else null, size),
            style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    PixelDivider()
    val lines = watch
    if (lines == null || lines.isNotEmpty()) {
        var open by rememberSaveable { mutableStateOf(false) }
        ExpandRow(WATCH_OUT, open, { open = !open }, what = "what to watch out for", trailing = lines?.let { "${it.size}" })
        if (open) Column(Modifier.padding(bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) { lines?.forEach { MarkedLine(it, StatusTone.WARN) } }
        PixelDivider()
    }
    whyNot()
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Without…", { act.onPick(PickMode.WITHOUT) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Try again without some of them", maxLines = 1)
        PixelButton("Keep…", { act.onPick(PickMode.KEEP) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Keep some and rebuild", maxLines = 1)
    }
}

internal const val BRINGS = "What it brings"
internal const val WATCH_OUT = "Watch out for"
/** Matchups named under [WATCH_OUT], besides the one that stands beside the grade. */
private const val WATCH_FOES = 3

/** The weakest part of the score and the next foes at most one member beats; a [saved] team names its worst one here too. */
internal fun watchLines(engine: TeamBrain?, team: BestTeam, saved: Boolean): List<String> {
    val foes = (engine as? DefaultTeamBrain)?.let { worstMatchups(it, team.slots) }.orEmpty().filter { it.beatenBy.size <= 1 || it.foe.slot == team.worst?.foe?.slot }
        .filter { saved || it.foe.slot != team.worst?.foe?.slot }.take(WATCH_FOES)
    return foes.map { "${it.foe.name}: ${beatenWords(it, team.slots.size)}" } + partHighlights(team.score).drop(1).map { it.text }
}

/** The bar that stays: Save and Share, or once saved the way to the team and a new build. [inPane]: on the margins of the wide page's pane, with no line. */
@Composable
private fun ResultBar(s: BestSixResultState, act: BestSixResultActions, inPane: Boolean = false) = BottomActionBar(pad = if (inPane) Spacing.xl else 16.dp, line = !inPane) {
    if (s.savedAs == null) {
        PixelButton("Save team", act.onSave, Modifier.weight(1.6f), spokenText = "Save as new team", maxLines = 1)
        PixelButton("Share", act.onShare, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "Share as a picture", maxLines = 1)
    } else {
        PixelButton("Open team", act.onOpen, Modifier.weight(1f), spokenText = "Open the saved team", maxLines = 1)
        PixelButton("Build again", act.onAgain, Modifier.weight(1f), style = PixelButtonStyle.Secondary, maxLines = 1)
    }
}
