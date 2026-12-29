package app.pokihelp.feature.calc

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.listRowHeight
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberItemMotion

/**
 * Saved (C11): the player's own calcs, each with both builds and its result, then the recent ones, which keep themselves. A tap opens a
 * calc on the Damage tab. Deleting is at once with Undo; a long press gives a saved calc its own name.
 */
@Composable
internal fun SavedTab(
    saved: List<SavedCalcRow>, history: List<SavedCalcRow>, onOpen: (SavedCalcRow) -> Unit, onDelete: (SavedCalcRow) -> Unit,
    onClearHistory: () -> Unit, modifier: Modifier = Modifier, onRename: (SavedCalcRow, String) -> Unit = { _, _ -> }, onOpenDamage: () -> Unit = {},
) {
    var naming by rememberSaveable { mutableStateOf<String?>(null) }
    // Item 13: not a lazy list, so a deleted (or restored) row is keyed and the list steps to its new height.
    val motion = rememberItemMotion()
    val grows = if (motion.size == null) Modifier else Modifier.animateContentSize(motion.size)
    Column(modifier) {
        if (saved.isEmpty()) EmptyState(BittoPose.Idle, "Nothing saved yet", "Save keeps both builds") {
            PixelButton("Open Damage", onOpenDamage, style = PixelButtonStyle.Secondary)
        } else {
            SectionLabel("Saved", Modifier.padding(top = 4.dp))
            Column(grows) {
                saved.forEachIndexed { i, row -> key(row.id) {
                    if (i > 0) PixelDivider()
                    SavedRow(row, onOpen, onRename = { naming = row.id }) {
                        Box(
                            Modifier.offset(x = 12.dp).size(48.dp).pixelClickable(role = Role.Button) { onDelete(row) }.semantics { contentDescription = "Delete saved calc ${row.title}" },
                            contentAlignment = Alignment.Center,
                        ) { PixelGlyph(Glyphs.trash, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                } }
            }
        }
        if (history.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Recent", trailing = { TextLink("Clear", onClearHistory, spoken = "Clear recent calcs") })
            }
            Column(grows) {
                history.forEachIndexed { i, row -> key(row.id) {
                    if (i > 0) PixelDivider()
                    SavedRow(row, onOpen) { PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                } }
            }
        }
    }
    naming?.let { id ->
        val row = saved.firstOrNull { it.id == id }
        if (row != null) CalcNameDialog(row, { onRename(row, it); naming = null }, { naming = null })
    }
}

@Composable
private fun SavedRow(row: SavedCalcRow, onOpen: (SavedCalcRow) -> Unit, onRename: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f).heightIn(min = listRowHeight())
                .combinedClickable(role = Role.Button, onClickLabel = "Open on the Damage tab", onLongClickLabel = onRename?.let { "Name this calc" }, onLongClick = onRename) { onOpen(row) }
                .padding(top = 7.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(row.title, style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.subtitle, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(row.range, style = t.numberDense)
                KoWord(row.ko, row.band)
            }
        }
        trailing()
    }
}

/** A saved calc's own name; cleared, the made one ("Garchomp into Incineroar") comes back. */
@Composable
private fun CalcNameDialog(row: SavedCalcRow, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable(row.id) { mutableStateOf(if (row.named) row.title else "") }
    PixelDialog(onDismiss, Modifier.semantics { paneTitle = "Name this calc" }) {
        Text("Name this calc", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
        PixelTextField(name, { name = it.take(MAX_CALC_NAME) }, "Name", placeholder = row.title, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("Cancel", onDismiss, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
            PixelButton("Save", { onSave(name) }, Modifier.weight(1f))
        }
    }
}
