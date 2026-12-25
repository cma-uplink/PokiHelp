package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.art.AppIcons
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pokiType

/**
 * One row of an [ActionSheet]: icon, label and an optional one-line explanation; [selected] when the rows are choices.
 * [opensList] adds a chevron; [destructive] rows are drawn in the error colour and go last (see [menuOrder]).
 * [below]: a control drawn under the row (see [withBelow]).
 */
class SheetAction private constructor(
    val label: String, val icon: ImageVector, val detail: String?, val selected: Boolean?, val opensList: Boolean, val destructive: Boolean,
    val onClick: () -> Unit, val meaning: IconMeaning?, val below: (@Composable () -> Unit)? = null,
) {
    /** This row with [content] under it, lined up with the label. Tapping [content] does not close the sheet; it closes it itself if it should. */
    fun withBelow(content: @Composable () -> Unit) = SheetAction(label, icon, detail, selected, opensList, destructive, onClick, meaning, content)

    constructor(label: String, icon: ImageVector, detail: String?, selected: Boolean?, opensList: Boolean = false, destructive: Boolean = false, onClick: () -> Unit) :
        this(label, icon, detail, selected, opensList, destructive, onClick, null)
    constructor(label: String, icon: ImageVector, detail: String? = null, onClick: () -> Unit) : this(label, icon, detail, null, false, false, onClick, null)
    /** A registry icon: [icon] holds its light colouring for tests; the sheet draws the current theme's from [meaning]. */
    constructor(label: String, meaning: IconMeaning, detail: String? = null, onClick: () -> Unit) :
        this(label, AppIcons.get(meaning, false), detail, null, false, false, onClick, meaning)
    /** The same, for a row that opens a second list (a chevron). */
    constructor(label: String, meaning: IconMeaning, detail: String?, opensList: Boolean, onClick: () -> Unit) :
        this(label, AppIcons.get(meaning, false), detail, null, opensList, false, onClick, meaning)
}

/** A row of a pick-one sheet: a check and the selected state on the current choice, else [icon]. */
internal fun choiceAction(label: String, selected: Boolean, icon: ImageVector = PixelIcons.teams, detail: String? = null, onClick: () -> Unit) =
    SheetAction(label, if (selected) PixelIcons.check else icon, detail, selected, onClick = onClick)

/** Destructive rows go last; every other row keeps the order it was given. */
internal fun menuOrder(actions: List<SheetAction>): List<SheetAction> = actions.filterNot { it.destructive } + actions.filter { it.destructive }

/** A titled list of full-width actions; choosing one closes the sheet first, so the action may open a sheet of its own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = title) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        menuOrder(actions).forEachIndexed { i, a ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
            val ink = if (a.destructive) c.error else c.onSurface
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { a.selected?.let { selected = it } }.pixelClickable(role = Role.Button) { onDismiss(); a.onClick() }.padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(AppIconSize.menu), contentAlignment = Alignment.Center) {
                    if (a.meaning != null) AppIcon(a.meaning, null, size = AppIconSize.menu) else PixelIcon(a.icon, null, tint = ink)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(a.label, style = MaterialTheme.pokiType.cardTitle, color = ink)
                    a.detail?.let { Text(it, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant) }
                }
                if (a.opensList) PixelIcon(PixelIcons.chevronRight, null, tint = c.onSurfaceVariant)
            }
            // Lined up with the label: the row's 8dp padding, the icon and the 12dp gap.
            a.below?.let { below -> Box(Modifier.fillMaxWidth().padding(start = 8.dp + AppIconSize.menu + 12.dp, end = 8.dp, bottom = 8.dp)) { below() } }
        }
    }
}
