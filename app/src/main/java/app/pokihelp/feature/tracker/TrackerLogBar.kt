package app.pokihelp.feature.tracker

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.art.PixelIconsHd
import app.pokihelp.core.designsystem.art.TrackerIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scaledBy

/** Which log sheet is open. */
enum class LogSheet { MOVE, ITEM, ABILITY, SWITCH, FAINTED, MORE }

/** A log tile's art; null = "More". */
internal fun iconOf(a: LogAction?): ImageVector = when (a) {
    LogAction.MOVE -> TrackerIcons.move
    LogAction.SWITCH -> PixelIconsHd.swap
    LogAction.ITEM -> TrackerIcons.item
    LogAction.ABILITY -> TrackerIcons.ability
    LogAction.FAINTED -> TrackerIcons.fainted
    LogAction.NEXT -> TrackerIcons.nextTurn
    LogAction.UNDO -> TrackerIcons.undo
    null -> PixelIconsHd.plus
}

/** The log bar (spec 8.4), above the gesture inset: one row of equal flat tiles with whole words beside a gold Next button; what doesn't fit is behind "More" ([logBarFit]). */
@Composable
internal fun LogBar(data: GameData, st: TrackerState, vm: TrackerViewModel) {
    var sheet by rememberSaveable(st.session.id) { mutableStateOf<LogSheet?>(null) }
    var more by rememberSaveable(st.session.id) { mutableStateOf(emptyList<LogAction>()) }
    fun act(a: LogAction?) {
        if (a == LogAction.NEXT) { vm.onNextTurn(); return }
        if (a == LogAction.UNDO) { vm.onUndo(); return }
        vm.commitTyped()
        sheet = when (a) {
            LogAction.MOVE -> LogSheet.MOVE
            LogAction.SWITCH -> LogSheet.SWITCH
            LogAction.ITEM -> LogSheet.ITEM
            LogAction.ABILITY -> LogSheet.ABILITY
            LogAction.FAINTED -> LogSheet.FAINTED
            else -> LogSheet.MORE
        }
    }
    val label = MaterialTheme.pokiType.label
    val styles = remember(label) { LOG_LABEL_SP.map { label.scaledBy(it / LabelSp) } }
    val measurer = rememberTextMeasurer()
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow), horizontalAlignment = Alignment.CenterHorizontally) {
        PixelDivider()
        BoxWithConstraints(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().navigationBarsPadding().padding(start = narrowPad(LOG_PAD, LOG_PAD_NARROW), end = narrowPad(LOG_PAD, LOG_PAD_NARROW), top = LOG_PAD_V, bottom = LOG_PAD_BOTTOM)) {
            val density = LocalDensity.current
            fun widthOf(text: String, i: Int) = with(density) { measurer.measure(text, styles[i], softWrap = false, maxLines = 1).size.width.toDp().value }
            val nextDp = remember(styles, measurer, density) { nextButtonDp(widthOf("Next", 0)) }
            val fit = remember(maxWidth, styles, measurer, density) {
                with(density) {
                    logBarFit(maxWidth.toPx(), LOG_GAP.toPx(), 48.dp.toPx(), LOG_TILE_INSET.toPx(), styles.size, nextDp.dp.toPx()) { text, i -> measurer.measure(text, styles[i], softWrap = false, maxLines = 1).size.width.toFloat() }
                }
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LOG_GAP)) {
                fit.order.forEach { a ->
                    LogTile(
                        iconOf(a), a?.let(fit::label) ?: MORE,
                        if (a == LogAction.UNDO && !st.session.canUndo) "Undo, nothing to undo" else a?.label ?: "$MORE: ${fit.more.joinToString(", ") { it.label }}",
                        styles[fit.style], a != LogAction.UNDO || st.session.canUndo, Modifier.weight(1f).fillMaxHeight(),
                    ) { more = fit.more; act(a) }
                }
                PixelButton("Next", vm::onNextTurn, Modifier.widthIn(min = nextDp.dp).heightIn(min = LOG_TILE_HEIGHT).fillMaxHeight(), icon = iconOf(LogAction.NEXT), spokenText = "Next turn")
            }
        }
    }
    val close = { sheet = null }
    when (sheet) {
        LogSheet.MOVE -> MoveSheet(data, st, vm::log, close)
        LogSheet.ITEM -> ItemSheet(data, st, vm::log, close)
        LogSheet.ABILITY -> AbilitySheet(data, st, vm::log, close)
        LogSheet.SWITCH -> SwitchSheet(data, st, vm::log, close)
        LogSheet.FAINTED -> FaintSheet(data, st, vm::log, close)
        LogSheet.MORE -> MoreSheet(more, ::act, close)
        null -> Unit
    }
}

@Composable
private fun LogTile(icon: ImageVector, label: String, spoken: String, style: TextStyle, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    // Flat on purpose: the gold Next is the one raised thing on the bar.
    Box(
        modifier.heightIn(min = LOG_TILE_HEIGHT).pixelClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PixelIcon(icon, null, size = 24.dp, tint = if (enabled) Color.Unspecified else c.onSurfaceVariant.copy(alpha = 0.6f)) // whole-number scale nearest to 24dp
            PixelText(label, style = style, color = if (enabled) c.onSurface else c.onSurfaceVariant.copy(alpha = 0.6f), spokenText = spoken)
        }
    }
}
