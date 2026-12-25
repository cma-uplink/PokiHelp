package app.pokihelp.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.CHANGELOG_ASSET
import app.pokihelp.core.data.Release
import app.pokihelp.core.data.notesFor
import app.pokihelp.core.data.parseChangelog
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.settings.FeedbackSheet
import app.pokihelp.feature.settings.SEND_FEEDBACK
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The bell's spoken label (Home's top bar). */
const val WHATS_NEW = "What's new"

/** The sheet's title for [version]. */
internal fun whatsNewTitle(version: String) = "What's new in $version"

/**
 * Home's bell: "What's new", with a dot while this version's notes are unseen. The dot is a small red square at the glyph's
 * top end, inside the 48dp target.
 */
@Composable
fun WhatsNewBell(dot: Boolean, onClick: () -> Unit) = Box {
    PixelIconButton(PixelIcons.bell, WHATS_NEW, onClick, Modifier.semantics { if (dot) stateDescription = "New notes" }, boxed = false)
    if (dot) Box(
        Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 9.dp).size(9.dp)
            .background(MaterialTheme.colorScheme.surface).padding(1.dp).background(MaterialTheme.colorScheme.error),
    )
}

/**
 * The what's-new sheet, and the feedback sheet it can open in its place. [openIssue] must outlive both sheets (the feedback
 * sheet closes before the link opens): see [app.pokihelp.feature.settings.rememberIssueOpener].
 */
@Composable
fun WhatsNewHost(version: String, openIssue: (String) -> Unit, onDismiss: () -> Unit) {
    var feedback by rememberSaveable { mutableStateOf(false) }
    if (feedback) FeedbackSheet(version, openIssue, onDismiss) else WhatsNewSheet(version, onFeedback = { feedback = true }, onDismiss)
}

/**
 * This version's notes from the bundled CHANGELOG.md, a "Send feedback" button, then "Older versions" folded. The notes are
 * body text, so they wrap like any paragraph; every label and heading stays on one line.
 */
@Composable
private fun WhatsNewSheet(version: String, onFeedback: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val releases by produceState<List<Release>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(CHANGELOG_ASSET).bufferedReader().use { parseChangelog(it.readText()) } }.getOrDefault(emptyList())
        }
    }
    var olderOpen by rememberSaveable { mutableStateOf(false) }
    PixelBottomSheet(onDismiss, title = whatsNewTitle(version)) {
        val list = releases ?: return@PixelBottomSheet // read in a moment; the title already shows
        val (current, older) = notesFor(list, version)
        LazyColumn(
            Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            if (current == null) item { Text("No notes in this build.", style = MaterialTheme.pokiType.body) }
            else notes(current, "current")
            item {
                // Secondary: the sheet is for reading, so it has no gold action.
                PixelButton(
                    SEND_FEEDBACK, onFeedback, Modifier.padding(top = Rhythm.block), style = PixelButtonStyle.Secondary,
                    icon = PixelIcons.sparkle, maxLines = 1,
                )
            }
            if (older.isNotEmpty()) {
                item { PixelDivider(Modifier.padding(top = Rhythm.block)) }
                item { OlderVersionsRow(olderOpen) { olderOpen = !olderOpen } }
                if (olderOpen) for (r in older) {
                    item(key = "v-${r.version}") {
                        Text(
                            r.version, Modifier.padding(top = Rhythm.block).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    notes(r, r.version)
                }
            }
        }
    }
}

/** One release's notes, each a bullet and its text in the same body style. */
private fun LazyListScope.notes(release: Release, key: String) =
    items(release.lines.withIndex().toList(), key = { "$key-${it.index}" }) { (_, line) ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text("•", style = MaterialTheme.pokiType.body)
            Text(line, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        }
    }

/** "Older versions": a 48dp fold row with a chevron that turns with it. */
@Composable
private fun OlderVersionsRow(open: Boolean, onToggle: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .semantics { stateDescription = if (open) "Shown" else "Folded" }
        .pixelClickable(role = Role.Button, onClick = onToggle),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    Text("Older versions", Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
    PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
}
