package app.pokihelp.feature.calc

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TEAM_FOE_COUNTS
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.pro.prep.SpreadRole

internal const val VS_META_TITLE = "Optimize vs meta"
internal const val USE_SPREAD = "Use spread"

/**
 * The Max damage card (owner 2026-12-27), on the Damage tab under Item swaps: the attacker's best nature, Stat Points and item into this
 * defender with this move, the fewest points that keep the sure KO, and a base form's own Mega when it does more. Worked out off the main
 * thread on every change; the card keeps its place meanwhile. [onVsMeta] opens Optimize vs meta (null hides the button).
 */
@Composable
internal fun MaxDamageSection(state: CalcUiState, actions: CalcActions, modifier: Modifier = Modifier, onVsMeta: (() -> Unit)? = null) {
    val view by produceState<MaxDamageView?>(null, state.inputs) { value = actions.maxDamage(state.inputs) }
    val v = view
    if (v == null) SkeletonCard(lines = 3, modifier = modifier) else MaxDamageCard(v, { actions.onApplyDamageBuild(it) }, modifier, onVsMeta)
}

/** The card's content without the calc, for screenshots. One gold Use: the first row that changes something. */
@Composable
internal fun MaxDamageCard(view: MaxDamageView, onUse: (DamageBuild) -> Unit, modifier: Modifier = Modifier, onVsMeta: (() -> Unit)? = null) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    PixelCard(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FitText(view.title, t.cardTitle, Modifier.fillMaxWidth().semantics { heading() })
            view.status?.let { Text(it, style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            view.note?.let { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            val gold = view.rows.indexOfFirst { it.apply != null }
            view.rows.forEachIndexed { i, row ->
                PixelDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        FitText(row.label, t.caption, color = muted)
                        FitText(row.build, t.body)
                        FitText(row.result, t.numberDense)
                    }
                    row.apply?.let { b ->
                        PixelButton(
                            "Use", { onUse(b) }, Modifier.widthIn(min = 72.dp), style = if (i == gold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
                            size = PixelButtonSize.Compact, spokenText = "Use: ${row.label}, ${row.build}",
                        )
                    }
                }
            }
            onVsMeta?.let {
                PixelDivider()
                PixelButton(
                    VS_META_TITLE, it, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact,
                    icon = appIconVector(IconMeaning.VsMeta), maxLines = 1, spokenText = "Optimize this Pokémon's spread against the top foes",
                )
            }
        }
    }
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

/**
 * Optimize vs meta (owner 2026-12-27) as a centred pop-up: the Top N row, Attack · Balanced · Bulk, a progress bar while it works, then
 * the chosen build, its counts, the foes behind ▾, the source and the one gold "Use spread". All three modes come from one search, so
 * switching is instant.
 */
@Composable
internal fun VsMetaDialog(state: CalcUiState, actions: CalcActions, count: Int, onCount: (Int) -> Unit, onDismiss: () -> Unit) {
    var progress by remember { mutableFloatStateOf(0f) }
    var keepMoves by rememberSaveable { mutableStateOf(false) }
    val view by produceState<Result<VsMetaView?>?>(null, state.inputs, count, keepMoves) {
        value = null
        progress = 0f
        value = runCatching { actions.vsMeta(state.inputs, count, { p -> progress = p }, keepMoves) }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
    }
    var mode by rememberSaveable { mutableIntStateOf(1) }
    var open by rememberSaveable { mutableStateOf(false) }
    PickerDialog(VS_META_TITLE, onDismiss) {
        VsMetaBody(view, progress, count, onCount, mode, { mode = it }, open, { open = it }, keepMoves, { keepMoves = it }) { p ->
            actions.onApplyDamageBuild(DamageBuild(state.inputs.attacker.speciesId, p.nature, p.sp, p.item, 0.0, 0.0, null, state.maxSpTotal - p.sp.total, p.moves))
            onDismiss()
        }
    }
}

/** The pop-up's content without the calc, for screenshots. [view] null: still working (with [progress]); a failure or null result says why. */
@Composable
internal fun VsMetaBody(
    view: Result<VsMetaView?>?, progress: Float, count: Int, onCount: (Int) -> Unit, mode: Int, onMode: (Int) -> Unit,
    open: Boolean, onOpen: (Boolean) -> Unit, keepMoves: Boolean = false, onKeepMoves: (Boolean) -> Unit = {}, onUse: (VsMetaPlanView) -> Unit,
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        TopCountRow(count, onCount)
        SegmentedControl(CALC_META_LABELS, mode, onMode, Modifier.fillMaxWidth(), allowStack = false)
        KeepMovesRow(keepMoves, onKeepMoves)
        val v = view?.getOrNull()
        when {
            view == null -> {
                Text("Checking the top $count…", style = t.body, color = muted)
                PixelProgressBar(progress)
            }
            view.isFailure -> Text("Something went wrong. Try again.", style = t.body, color = muted)
            v == null -> Text("No usage data yet, or no damaging move to check.", style = t.body, color = muted)
            else -> {
                val p = v.plans[CALC_META_ROLES[mode]] ?: return@Column
                FitText(p.build, t.title)
                if (p.moveNames.isNotEmpty()) FitText("Moves: " + p.moveNames.joinToString(" · "), t.body)
                p.moveLines.forEach { Text(it, style = t.caption, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                p.moveCost?.let { Text(it, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Text(p.summary, style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                p.extra?.let { FitText(it, t.caption, color = muted) }
                FitText(v.now, t.caption, color = muted)
                Text(v.speed + v.notes.joinToString("") { " · $it" }, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(open, role = Role.Button, onValueChange = onOpen),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FitText("Each foe (${p.rows.size})", t.label, Modifier.weight(1f))
                    app.pokihelp.core.designsystem.components.PixelIcon(if (open) app.pokihelp.core.designsystem.art.PixelIcons.chevronUp else app.pokihelp.core.designsystem.art.PixelIcons.chevronDown, null)
                }
                if (open) p.rows.forEach { Text(it, style = t.caption, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                PixelButton(
                    USE_SPREAD, { onUse(p) }, Modifier.fillMaxWidth().padding(top = 4.dp), enabled = !p.same, maxLines = 1,
                    disabledReason = "It already has this set",
                )
                Text(v.source, style = t.caption, color = muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * S4's "Keep my moves" switch, one compact line: off (default) lets the search pick the moveset with the spread, on keeps the moves the
 * set has.
 */
@Composable
internal fun KeepMovesRow(keep: Boolean, onKeep: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(keep, role = Role.Checkbox, onValueChange = onKeep),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelCheckbox(keep, null)
        FitText(KEEP_MY_MOVES, MaterialTheme.pokiType.body, Modifier.weight(1f))
    }
}

/** The switch's words (S4). */
internal const val KEEP_MY_MOVES = "Keep my moves"

/** Mode index for a role, for tests. */
internal fun calcMetaMode(role: SpreadRole): Int = CALC_META_ROLES.indexOf(role)
