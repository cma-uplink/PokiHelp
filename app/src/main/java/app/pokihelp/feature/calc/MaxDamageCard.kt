package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TEAM_FOE_COUNTS
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.OptionsDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.core.domain.displayName
import kotlinx.coroutines.CancellationException

/**
 * Max damage (C9), one row that opens: the spread that does best against the top foes (Attack, Balanced or Bulk, from one search), what it
 * gains, each foe behind an arrow, and a plain Use. Under it the best build into this defender. Nothing is worked out while it is closed.
 */
@Composable
internal fun MaxDamageSection(
    state: CalcUiState, actions: CalcActions, count: Int, onCount: (Int) -> Unit, modifier: Modifier = Modifier, initiallyOpen: Boolean = false,
) {
    var open by rememberSection("max", initiallyOpen)
    Column(modifier.fillMaxWidth()) {
        ExpandRow("Max damage", open, { open = !open }, "max damage")
        if (!open) return@Column
        var keepMoves by rememberSection("max moves", true)
        var mode by rememberSectionChoice("max mode", 1)
        var tries by remember { mutableIntStateOf(0) }
        var progress by remember { mutableFloatStateOf(0f) }
        // A key on every input: a change starts the check afresh, and leaving stops it.
        val view by key(state.inputs, count, keepMoves, tries) {
            produceState<Result<VsMetaView?>?>(null) {
                progress = 0f
                value = runCatching { actions.vsMeta(state.inputs, count, { p -> progress = p }, keepMoves) }.onFailure { if (it is CancellationException) throw it }
            }
        }
        VsMetaBody(view, { progress }, count, onCount, mode, { mode = it }, keepMoves, { keepMoves = it }, { tries++ }, foes = foesToCheck(state.usage?.format, count)) { p ->
            actions.onApplyDamageBuild(DamageBuild(state.inputs.attacker.speciesId, p.nature, p.sp, p.item, 0.0, 0.0, null, state.maxSpTotal - p.sp.total, p.moves))
        }
        IntoDefender(state, actions)
    }
}

/** How many foes a check against the top [count] has: fewer when the usage lists fewer. */
internal fun foesToCheck(usage: UsageFormat?, count: Int): Int = usage?.pokemon?.size?.takeIf { it in 1 until count } ?: count

/** How many foes are done, from the search's 0..1. */
internal fun checkedFoes(progress: Float, count: Int): Int = (progress * count).toInt().coerceIn(0, count)

/** The part against the top foes, without the calc, for screenshots. [view] null: still working (with [progress]); a failure asks to try again. */
@Composable
internal fun VsMetaBody(
    view: Result<VsMetaView?>?, progress: () -> Float, count: Int, onCount: (Int) -> Unit, mode: Int, onMode: (Int) -> Unit,
    keepMoves: Boolean = true, onKeepMoves: (Boolean) -> Unit = {}, onRetry: () -> Unit = {}, foesOpen: Boolean = false, foes: Int = count, onUse: (VsMetaPlanView) -> Unit,
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SegmentedControl(CALC_META_LABELS, mode, onMode, Modifier.weight(1f), allowStack = false)
            TopCountButton(count, onCount)
        }
        KeepMovesRow(keepMoves, onKeepMoves)
        PixelDivider()
        val v = view?.getOrNull()
        when {
            view == null -> {
                Row(Modifier.heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    LoadingDots()
                    Text("Checking ${checkedFoes(progress(), foes)} of $foes", style = t.body)
                }
                PixelProgressBar(progress(), Modifier.padding(bottom = 16.dp))
            }
            view.isFailure -> TryAgainRow("Could not finish", onRetry)
            v == null -> Text("No usage data yet, or no damaging move to check.", Modifier.padding(vertical = 15.dp), style = t.body, color = muted)
            else -> v.plans[CALC_META_ROLES[mode]]?.let { PlanBody(v, it, foesOpen, onUse) }
        }
    }
}

/** "Could not finish" with its plain Try again (C9c, C14d); the rest of the page works on. */
@Composable
internal fun TryAgainRow(text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().heightIn(min = 64.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    PixelGlyph(Glyphs.problem, 16.dp, tint = MaterialTheme.colorScheme.error)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    PixelButton("Try again", onRetry, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1)
}

@Composable
private fun PlanBody(v: VsMetaView, p: VsMetaPlanView, foesOpen: Boolean, onUse: (VsMetaPlanView) -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var open by rememberSection("max foes", foesOpen)
    if (p.same) Row(Modifier.heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelGlyph(Glyphs.check, tint = MaterialTheme.pokiColors.success)
        Text("Already the best spread", style = t.cardTitle)
    }
    Column(Modifier.padding(top = if (p.same) 0.dp else 10.dp, bottom = if (p.same) 12.dp else 4.dp)) {
        SpreadWords("Now", v.nowSpread, FontWeight.Normal)
        if (!p.same) SpreadWords("New", spreadWords(p.nature, p.sp), FontWeight.SemiBold)
    }
    if (p.same) return
    // Changed moves stand under the spread, each with why.
    p.moveLines.forEach { Text(it, Modifier.padding(bottom = 2.dp), style = t.caption, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    p.moveCost?.let { Text(it, Modifier.padding(bottom = 2.dp), style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    GainRow("OHKOs ", p.ohko, " of ${p.foes.size}")
    GainRow("Not OHKO\u2019d by ", p.safe, "")
    ExpandRow("Each foe (${p.foes.size})", open, { open = !open }, "each foe")
    if (open) {
        p.foes.forEachIndexed { i, f -> if (i > 0) PixelDivider(); FoeLine(f) }
        Text("${v.source}. ${v.speed}" + v.notes.joinToString("") { " · $it" }, Modifier.padding(vertical = 8.dp), style = t.caption, color = muted)
    }
    PixelButton("Use", { onUse(p) }, Modifier.fillMaxWidth().padding(bottom = 12.dp), style = PixelButtonStyle.Secondary, maxLines = 1, spokenText = "Use the new spread")
}

@Composable
private fun SpreadWords(word: String, spread: String, weight: FontWeight) = Row(
    Modifier.heightIn(min = 24.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(word, Modifier.widthIn(min = 32.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(spread, Modifier.weight(1f), style = MaterialTheme.pokiType.body, fontWeight = weight)
}

/** "OHKOs 11 → 14 of 20" and by how much at the end of the line; the change is a mark and a number, never colour alone. */
@Composable
private fun GainRow(before: String, g: Gain, after: String) = Row(
    Modifier.fillMaxWidth().heightIn(min = 28.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        buildAnnotatedString {
            append(before)
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(if (g.by == 0) "${g.now}" else "${g.now} \u2192 ${g.new}") }
            append(after)
        },
        Modifier.weight(1f), style = MaterialTheme.pokiType.body,
    )
    if (g.by != 0) ChangeNumber(if (g.by > 0) "+${g.by}" else "\u2212${-g.by}", g.by > 0, style = MaterialTheme.pokiType.label)
}

/** One foe: the hit now and with the new spread. */
@Composable
private fun FoeLine(f: MetaFoeLine) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = f.text }, horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    SpriteSlot(f.spriteId, f.type, 32.dp, contentDescription = null)
    Text(f.name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(
        listOfNotNull(f.before.takeIf { it != f.after }, f.after ?: "No hit").joinToString(" \u2192 "), style = MaterialTheme.pokiType.numberDense, maxLines = 1, softWrap = false,
    )
}

/** "Into Incineroar": the most damage into this defender, the fewest points for a sure KO and the Mega, each with its Use. */
@Composable
private fun IntoDefender(state: CalcUiState, actions: CalcActions) {
    var open by rememberSection("max into", false)
    PixelDivider()
    ExpandRow("Into ${displayName(state.defender.species)}", open, { open = !open }, "the best build into this defender")
    if (!open) return
    var tries by remember { mutableIntStateOf(0) }
    val view by produceState<Result<MaxDamageView?>?>(null, state.inputs, tries) {
        if (value?.getOrNull() == null) value = null // a failed answer goes at once; the last build stays until the new one is there
        value = runCatching { actions.maxDamage(state.inputs) }.onFailure { if (it is CancellationException) throw it }
    }
    val v = view?.getOrNull()
    when {
        view == null -> Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
        v == null -> TryAgainRow("Could not finish", { tries++ })
        else -> IntoDefenderBody(v) { actions.onApplyDamageBuild(it) }
    }
}

@Composable
internal fun IntoDefenderBody(view: MaxDamageView, onUse: (DamageBuild) -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        view.status?.let { Text(it, style = t.body) }
        view.note?.let { Text(it, style = t.caption, color = muted) }
        view.rows.forEachIndexed { i, row ->
            if (i > 0) PixelDivider()
            UseRow(row.label, "Use: ${row.label}, ${row.build}", row.apply?.let { b -> { onUse(b) } }) {
                Column {
                    Text(row.build, style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(row.result, style = t.numberDense, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** "Top 20 ▾" beside the three goals: 10 to 50 foes, the choice the team page uses too. */
@Composable
internal fun TopCountButton(count: Int, onCount: (Int) -> Unit, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    PixelSurface(
        modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = "Top $count foes, opens list" }, shape = PixelShapes.c4,
        color = MaterialTheme.pokiColors.raisedFill, shadow = 2.dp, tileHeight = Dense.buttonCompact, onClick = { open = true }, role = Role.Button,
    ) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = 12.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Top $count", style = MaterialTheme.pokiType.label, maxLines = 1, softWrap = false)
            PixelGlyph(Glyphs.chevronDown)
        }
    }
    if (open) OptionsDialog("Foes to check", TEAM_FOE_COUNTS.map { n -> FilterOption("Top $n", n == count, { onCount(n); open = false }) }, single = true, onDismiss = { open = false })
}

/** "Top" and the 10 · 20 · 30 · 40 · 50 choice the team page uses, sharing its saved value. */
@Composable
internal fun TopCountRow(count: Int, onCount: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text("Top", Modifier.clearAndSetSemantics {}, style = MaterialTheme.pokiType.label, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        val i = TEAM_FOE_COUNTS.indexOf(count).takeIf { it >= 0 } ?: TEAM_FOE_COUNTS.indexOf(TEAM_FOE_COUNT_DEFAULT)
        SegmentedControl(TEAM_FOE_COUNTS.map { "$it" }, i, { onCount(TEAM_FOE_COUNTS[it]) }, Modifier.weight(1f), allowStack = false, contentDescriptions = TEAM_FOE_COUNTS.map { "Top $it" })
    }
}

/** "Keep my moves": off lets the search change moves with the spread. */
@Composable
internal fun KeepMovesRow(keep: Boolean, onKeep: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(keep, role = Role.Switch) { fire(toggleFeedback(it)); onKeep(it) },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(KEEP_MY_MOVES, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        PixelSwitch(keep, null)
    }
}
internal const val KEEP_MY_MOVES = "Keep my moves"
