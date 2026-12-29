package app.pokihelp.core.designsystem.components

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.art.Glyph

/** The line a section label sits in: 24dp, 28dp with large text. */
@Composable
internal fun sectionLineHeight(): Dp = if (isLargeText()) 28.dp else 24.dp

/**
 * A section's label: the eyebrow style in caps and soft ink, in a 24dp line, 4dp above its content; one TalkBack heading. The space
 * above it ([Rhythm.section]) is the caller's. [icon] is the settings' section icon. [trailing] sits at the end of the line: a count such as
 * "12 of 66 SP", a [TextLink], or the section's "?" ([HelpButton] with `boxed = false`); its 48dp target never makes the line taller.
 * [caption] follows the label in the caption style: what the numbers below are ("share of its sets").
 * [line]: the line's height where the design packs its sections tighter (the slot editor's 20dp).
 * With [onToggle] the whole line opens and closes the section and ends in a chevron, down while it is closed.
 */
@Composable
fun SectionLabel(
    text: String, modifier: Modifier = Modifier, icon: IconMeaning? = null, open: Boolean = false, onToggle: (() -> Unit)? = null,
    caption: String? = null, line: Dp = sectionLineHeight(), trailing: (@Composable () -> Unit)? = null,
) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        // On top of the content below it, so a row there never covers the lower edge of a trailing 48dp target.
        modifier.zIndex(1f).fillMaxWidth()
            .then(if (onToggle != null) Modifier.pixelClickable(role = Role.Button, onClick = onToggle).semantics { stateDescription = if (open) "Open" else "Closed" } else Modifier)
            .padding(bottom = Rhythm.header).heightIn(min = line),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) AppIcon(icon, null, size = AppIconSize.section)
        val caps = text.uppercase()
        PixelText(caps, (if (caption == null) Modifier.weight(1f) else Modifier).semantics { heading() }, style = MaterialTheme.pokiType.eyebrowNow(caps), color = soft, maxLines = 2, spokenText = text)
        if (caption != null) Text(caption, Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.let { Row(Modifier.drawnHeight(line), Arrangement.spacedBy(Spacing.sm), Alignment.CenterVertically) { it() } }
        if (onToggle != null) PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
    }
}

/** Takes only [height] in the layout while the content keeps its own height (a 48dp target) and reaches past it above and below. */
fun Modifier.drawnHeight(height: Dp): Modifier = layout { m, k ->
    val p = m.measure(k.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val h = minOf(p.height, height.roundToPx())
    layout(p.width, h) { p.placeRelative(0, (h - p.height) / 2) }
}

/** [drawnHeight] in both directions: takes [width] by [height] while the content keeps its own size around the same middle. */
fun Modifier.drawnSize(width: Dp, height: Dp): Modifier = layout { m, _ ->
    val p = m.measure(Constraints())
    val w = width.roundToPx(); val h = height.roundToPx()
    layout(w, h) { p.placeRelative((w - p.width) / 2, (h - p.height) / 2) }
}

/**
 * A small text button: the label alone in the accent colour with a 48dp target. The end of its line is the end of its text
 * ([atEnd]), so a link lines up with the page edge. [pad]: room beside the words inside the target, for links that stand side by side.
 */
@Composable
fun TextLink(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, spoken: String = label, atEnd: Boolean = true, pad: Dp = 0.dp, icon: Glyph? = null) {
    val c = MaterialTheme.colorScheme
    Box(
        modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).pixelClickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; if (enabled) onClick { onClick(); true } else disabled() }.padding(horizontal = pad),
        contentAlignment = if (atEnd) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        val ink = if (enabled) c.primary else c.onSurfaceVariant
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) PixelGlyph(icon, tint = ink)
            PixelText(label, style = MaterialTheme.pokiType.label, color = ink)
        }
    }
}
