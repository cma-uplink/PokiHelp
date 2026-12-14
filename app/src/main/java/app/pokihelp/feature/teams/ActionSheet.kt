package app.pokihelp.feature.teams

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pokiType

/** One row of an [ActionSheet]: icon, label and an optional one-line explanation. */
class SheetAction(val label: String, val icon: ImageVector, val detail: String? = null, val onClick: () -> Unit)

/** A titled list of full-width actions; choosing one closes the sheet first, so the action may open a sheet of its own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        Text(title, Modifier.semantics { heading() }.padding(bottom = 8.dp), style = MaterialTheme.pokiType.title)
        actions.forEachIndexed { i, a ->
            if (i > 0) DashedDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { onDismiss(); a.onClick() }.padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelIcon(a.icon, null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(a.label, style = MaterialTheme.pokiType.cardTitle)
                    a.detail?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
    }
}
