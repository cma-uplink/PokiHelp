package app.pokihelp.feature.teams.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.PixelText
import kotlin.math.round

/** Two rows of three on phones, one row on wide screens. */
internal fun tabRows(wide: Boolean): List<List<TeamTab>> = TeamTab.entries.chunked(if (wide) 6 else 3)

/** PixelTabRow's look (a gold block under the open tab), in rows. */
@Composable
internal fun TeamTabs(open: TeamTab, onOpen: (TeamTab) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().selectableGroup()) {
        tabRows(LocalWidthClass.current != WidthClass.Compact).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { tab ->
                    val on = tab == open
                    Box(
                        Modifier.weight(1f).heightIn(min = 48.dp).selectable(on, role = Role.Tab) { onOpen(tab) }.drawBehind {
                            val h = round(4.dp.toPx())
                            if (on) drawRect(c.primaryContainer, Offset(0f, size.height - h), Size(size.width, h))
                        },
                        contentAlignment = Alignment.Center,
                    ) { PixelText(tab.label, style = MaterialTheme.pokiType.label.forLabel(tab.label), color = if (on) c.onSurface else c.onSurfaceVariant) }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
        }
    }
}
