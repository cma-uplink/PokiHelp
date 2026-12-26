package app.pokihelp.feature.settings

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.core.designsystem.components.SectionLabel

/**
 * A settings group: a header (icon and title) over one flat card. Callers put a PixelDivider between rows. Review §19: the title
 * is the shared caps section header ([SectionLabel]), as on every other screen.
 */
@Composable
internal fun SettingsGroup(title: String, icon: IconMeaning, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.heightIn(min = 36.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(icon, null, size = AppIconSize.tile)
            SectionLabel(title, Modifier.weight(1f))
        }
        SettingsCard(content = content)
    }
}

/** The design's flat box: card fill, 1dp quiet edge, no slab. */
@Composable
internal fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    PixelSurface(
        modifier.fillMaxWidth(), shape = PixelShapes.c8, color = MaterialTheme.pokiColors.cardFill,
        contentColor = MaterialTheme.colorScheme.onSurface, border = MaterialTheme.colorScheme.outlineVariant,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Dense.cardPad, vertical = 4.dp), content = content)
    }
}

@Composable
internal fun ChoiceSettingRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium))
        if (subtitle != null) OneLineText(subtitle, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SegmentedControl(options, selected, onSelect, Modifier.fillMaxWidth())
    }
}

@Composable
internal fun SwitchSettingRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) }
            .padding(vertical = 4.dp).heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium))
            // Wave 3 item 8: one line, shrinking to the floor, then "…" (the Settings help has the long forms).
            OneLineText(subtitle, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelSwitch(checked, null)
    }
}

internal data class SettingButton(
    val text: String, val onClick: () -> Unit, val enabled: Boolean = true, val shorter: List<String> = emptyList(),
    val spokenText: String? = null, val primary: Boolean = false,
)

/** A row's button as drawn: secondary unless [SettingButton.primary]. */
@Composable
internal fun SettingButtonView(button: SettingButton, modifier: Modifier = Modifier) = PixelButton(
    button.text, button.onClick, modifier, style = if (button.primary) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
    enabled = button.enabled, shorter = button.shorter, spokenText = button.spokenText ?: button.text,
)

/** Button beside the text when the text still keeps 160sp: label + 14dp padding each side + 1dp edges, 10dp gap. */
internal fun actionBeside(rowDp: Float, labelDp: Float, fontScale: Float): Boolean =
    rowDp - (labelDp + 2 * 14f + 2f) - 10f >= 160f * fontScale

@Composable
internal fun ActionSettingRow(
    title: String, subtitle: String?, button: SettingButton?, modifier: Modifier = Modifier,
    status: (@Composable () -> Unit)? = null, below: (@Composable ColumnScope.() -> Unit)? = null,
    wrapSubtitle: Boolean = false, // wave 3 item 8: one line by default; true for a sentence that must never be cut
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.pokiType.label
    val labelDp = remember(button?.text, labelStyle, density, measurer) {
        button?.let { with(density) { measurer.measure(it.text, labelStyle.forLabel(it.text), softWrap = false, maxLines = 1).size.width.toDp().value } } ?: 0f
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val beside = button != null && actionBeside(maxWidth.value, labelDp, density.fontScale)
        @Composable
        fun TheButton(m: Modifier) {
            if (button != null) SettingButtonView(button, m)
        }
        @Composable
        fun TextColumn(m: Modifier) = Column(m) {
            Text(title, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium))
            if (subtitle != null) {
                if (wrapSubtitle) Text(subtitle, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else OneLineText(subtitle, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            status?.invoke()
        }
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            if (beside) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                TextColumn(Modifier.weight(1f))
                TheButton(Modifier)
            } else Column(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextColumn(Modifier.fillMaxWidth())
                TheButton(Modifier)
            }
            if (below != null) Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = below)
        }
    }
}

@Composable
internal fun LinkSettingRow(
    title: String, subtitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier, minHeight: Dp = 56.dp, onClickLabel: String? = null,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier.fillMaxWidth().heightIn(min = minHeight).pixelClickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium))
            if (subtitle != null) OneLineText(subtitle, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelIcon(
            PixelIcons.chevronRight, null, Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f }, size = 16.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** What is still to come: alerts are live now, so only backup is left. */
internal val COMING_LATER_LINES = listOf("Backup & sync: keep your teams across devices")

@Composable
internal fun ComingLaterNote(lines: List<String> = COMING_LATER_LINES) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(PixelIcons.clock, null, size = 12.dp)
            Text("Coming later", style = MaterialTheme.pokiType.body)
        }
        lines.forEach { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Q102: the release-build note joins the version line. */
internal fun aboutLine(versionName: String, updaterEnabled: Boolean): String =
    if (updaterEnabled) "Version $versionName" else "Version $versionName. Updates are only available in release builds"
