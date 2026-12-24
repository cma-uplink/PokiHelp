package app.pokihelp.feature.ranked

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiType

/** One link row of a tool list: a 32 dp icon column, the title, a chevron; the whole row is one button, 48 dp at least. [spoken] is what TalkBack reads. */
@Composable
internal fun ToolLinkRow(icon: IconMeaning, title: String, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) { AppIcon(icon, null, size = AppIconSize.header) }
        OneLineText(title, Modifier.weight(1f), MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold))
        PixelIcon(PixelIcons.chevronRight, null)
    }
}

/** A label on one line: it shrinks step by step to 80% of its size, then ends in an ellipsis. It never wraps or cuts a letter. */
@Composable
internal fun OneLineText(text: String, modifier: Modifier = Modifier, style: TextStyle, color: Color = Color.Unspecified, textAlign: TextAlign? = null) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    Text(
        text, modifier, color = color, textAlign = textAlign, style = style.copy(fontSize = style.fontSize * scale), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && scale > 0.8f) scale = (scale - 0.05f).coerceAtLeast(0.8f) },
    )
}

/** [OneLineText] for styled spans (the legend's coloured squares): same shrink-then-ellipsis rule. */
@Composable
internal fun OneLineText(text: AnnotatedString, modifier: Modifier = Modifier, style: TextStyle, color: Color = Color.Unspecified, textAlign: TextAlign? = null) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    Text(
        text, modifier, color = color, textAlign = textAlign, style = style.copy(fontSize = style.fontSize * scale), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && scale > 0.8f) scale = (scale - 0.05f).coerceAtLeast(0.8f) },
    )
}
