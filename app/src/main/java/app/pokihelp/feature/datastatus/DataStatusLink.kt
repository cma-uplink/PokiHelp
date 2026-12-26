package app.pokihelp.feature.datastatus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType

/**
 * Opens the data status page; the app root provides it. Null (previews, tests, a screen outside the app) hides every link to
 * the page, so nothing offers a way that goes nowhere.
 */
val LocalOpenDataStatus = staticCompositionLocalOf<(() -> Unit)?> { null }

/** The page's title, and the words every link to it uses. */
const val DATA_STATUS_TITLE = "Data status"

/**
 * "Data status ›": a 48 dp text link under a "data is old / offline / couldn't load" note, so the player can see what is live,
 * what is saved and how old it is. Shows nothing when the page can't be opened from here.
 */
@Composable
fun DataStatusLink(modifier: Modifier = Modifier) {
    val open = LocalOpenDataStatus.current ?: return
    val c = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Open data status", onClick = open),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(DATA_STATUS_TITLE, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold), color = c.onSurface, maxLines = 1)
        PixelIcon(PixelIcons.chevronRight, null, Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f }, size = 16.dp, tint = c.onSurfaceVariant)
    }
}
