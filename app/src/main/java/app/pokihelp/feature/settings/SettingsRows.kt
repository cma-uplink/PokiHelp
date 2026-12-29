package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SettingsLine
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.core.designsystem.components.drawnHeight

/** The small sign before a row's caption: checked and good, look at this, something newer, not there. */
internal enum class RowMark { Good, Look, New, Missing, Plain }

@Composable
internal fun RowMarkGlyph(mark: RowMark) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    @Composable fun draw(g: Glyph, h: Dp, tint: androidx.compose.ui.graphics.Color) = PixelGlyph(g, height = h, tint = tint)
    when (mark) {
        RowMark.Good -> draw(Glyphs.check, 7.5.dp, x.success)
        RowMark.Look -> draw(Glyphs.watch, 9.dp, x.warning)
        RowMark.New -> draw(Glyphs.moveUp, 4.dp, x.success)
        RowMark.Missing -> draw(Glyphs.problem, 10.dp, c.error)
        RowMark.Plain -> draw(Glyphs.minus, 4f.dp / 3 * 1.0f, c.onSurfaceVariant)
    }
}

/** The label over its control once the text is large, or when both don't fit on one line. */
internal fun choiceBeside(rowDp: Float, labelDp: Float, controlDp: Float, fontScale: Float): Boolean = fontScale <= 1.15f && labelDp + 12f + controlDp <= rowDp

/** One of a few choices as a control in the row; [width] is the control's at normal text size. */
@Composable
internal fun ChoiceSettingRow(label: String, options: List<String>, selected: Int, width: Dp, onSelect: (Int) -> Unit) {
    val style = MaterialTheme.pokiType.cardTitle
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelDp = remember(label, style, density, measurer) { with(density) { measurer.measure(label, style, maxLines = 1).size.width.toDp().value } }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (choiceBeside(maxWidth.value, labelDp, width.value, density.fontScale)) SettingsLine(label) { SegmentedControl(options, selected, onSelect, Modifier.padding(top = 3.dp, bottom = 4.dp).width(width)) }
        else SettingsLine(label, under = { SegmentedControl(options, selected, onSelect, Modifier.fillMaxWidth().padding(bottom = 8.dp)) })
    }
}

@Composable
internal fun SwitchSettingRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val fire = rememberFeedback()
    SettingsLine(title, Modifier.toggleable(checked, role = Role.Switch) { fire(toggleFeedback(it)); onChange(it) }, caption = subtitle) { PixelSwitch(checked, null) }
}

/** A row's button: its 48dp target takes the row's whole height. [busy] shows only the dots. */
internal data class SettingButton(val text: String, val onClick: () -> Unit, val spokenText: String = text, val primary: Boolean = false, val busy: Boolean = false, val enabled: Boolean = true)

@Composable
internal fun SettingButtonView(b: SettingButton) = PixelButton(
    if (b.busy) "" else b.text, b.onClick, Modifier.drawnHeight(47.dp), style = if (b.primary) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, loading = b.busy, enabled = b.enabled,
    spokenText = b.spokenText,
)

@Composable
internal fun ActionSettingRow(title: String, subtitle: String?, button: SettingButton?, mark: RowMark? = null, under: (@Composable () -> Unit)? = null) =
    SettingsLine(title, caption = subtitle, captionMark = mark?.let { m -> { RowMarkGlyph(m) } }, under = under, trailing = button?.let { b -> { SettingButtonView(b) } })

@Composable
internal fun LinkSettingRow(title: String, subtitle: String?, onClick: () -> Unit) =
    SettingsLine(title, Modifier.pixelClickable(role = Role.Button, onClick = onClick), caption = subtitle) { PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant) }

/** The version row's caption; a build without the updater says why there is no button. */
internal fun aboutLine(versionName: String, updaterEnabled: Boolean): String =
    if (updaterEnabled) versionName else "$versionName. Updates are only available in release builds"
