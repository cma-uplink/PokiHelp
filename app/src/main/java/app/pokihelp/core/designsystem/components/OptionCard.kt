package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection

/**
 * One of a few choices shown by example (H5): a 44dp head with [label] that turns to the selection's ink, with its notch, when
 * [selected], and [content] under it on the card. The whole card is one radio button; TalkBack reads [label], then [spoken].
 */
@Composable
fun OptionCard(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, spoken: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val pick = MaterialTheme.selection
    val c = MaterialTheme.colorScheme
    PixelSurface(
        modifier.semantics { role = Role.RadioButton; this.selected = selected; contentDescription = listOfNotNull(label, spoken).joinToString(". ") },
        shape = PixelShapes.c6, color = MaterialTheme.pokiColors.cardFill, contentColor = c.onSurface, border = if (selected) pick.fill else c.outline, onClick = onClick, role = null,
    ) {
        Column(Modifier.clip(PixelShapes.c6).clearAndSetSemantics {}) {
            Box(Modifier.fillMaxWidth().then(if (selected) Modifier.background(pick.fill) else Modifier).padding(top = 1.dp).heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) {
                Text(label, Modifier.padding(horizontal = 13.dp, vertical = 8.dp), style = MaterialTheme.pokiType.cardTitle, color = if (selected) pick.content else c.onSurface)
                if (selected) SelectedNotch(pick.notch)
            }
            Column(Modifier.fillMaxWidth().padding(start = 13.dp, top = 8.dp, end = 13.dp, bottom = 13.dp), content = content)
        }
    }
}
