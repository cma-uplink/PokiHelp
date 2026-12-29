package app.pokihelp.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.CHANGELOG_ASSET
import app.pokihelp.core.data.Release
import app.pokihelp.core.data.notesFor
import app.pokihelp.core.data.parseChangelog
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.NewsDot
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.regulation.regulationDay
import app.pokihelp.feature.settings.FeedbackSheet
import app.pokihelp.feature.settings.SEND_FEEDBACK
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.pokihelp.feature.settings.rememberLastCrash

/** The bell's spoken label (Home's top bar). */
const val WHATS_NEW = "What’s new"

/** The sheet's title for [version]. */
internal fun whatsNewTitle(version: String) = "What’s new in $version"

/**
 * Home's bell: "What's new", with a dot while this version's notes are unseen. See [NewsDot].
 */
@Composable
fun WhatsNewBell(dot: Boolean, onClick: () -> Unit) = Box {
    PixelIconButton(PixelIcons.bell, WHATS_NEW, onClick, Modifier.semantics { if (dot) stateDescription = "New notes" }, boxed = false)
    if (dot) NewsDot()
}

/**
 * The what's-new sheet, and the feedback sheet it can open in its place. [openIssue] must outlive both sheets (the feedback
 * sheet closes before the link opens): see [app.pokihelp.feature.settings.rememberIssueOpener]. [newer]: the notes of a version
 * that is not installed yet, shown in place of this version's.
 */
@Composable
fun WhatsNewHost(version: String, openIssue: (String) -> Unit, newer: Release? = null, onDismiss: () -> Unit) {
    var feedback by rememberSaveable { mutableStateOf(false) }
    if (feedback) { FeedbackSheet(version, openIssue, rememberLastCrash().value?.text, onDismiss); return }
    val context = LocalContext.current
    val releases by produceState<List<Release>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(CHANGELOG_ASSET).bufferedReader().use { parseChangelog(it.readText()) } }.getOrDefault(emptyList())
        }
    }
    WhatsNewSheet(newer?.version ?: version, releases?.let { if (newer != null) newer to notesFor(it, newer.version).second else notesFor(it, version) }, { feedback = true }, onDismiss)
}

/** [notes]: the version's own notes (null: it has none) and the older versions; null while they are read. */
@Composable
internal fun WhatsNewSheet(version: String, notes: Pair<Release?, List<Release>>?, onFeedback: () -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = whatsNewTitle(version)) {
    val (current, older) = notes ?: return@PixelBottomSheet // read in a moment; the title already shows
    var open by rememberSaveable { mutableStateOf<String?>(null) } // one older version at a time
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        if (current == null) item(key = "none") {
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { Text("No notes for this version", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else notes(current)
        if (older.isNotEmpty()) {
            item(key = "older") { SectionLabel("Older versions", Modifier.padding(top = if (current == null) 0.dp else 24.dp)) }
            older.forEachIndexed { i, r ->
                item(key = "v-${r.version}") {
                    if (i > 0) PixelDivider()
                    VersionRow(r, r.version == open) { open = r.version.takeIf { it != open } }
                }
                if (r.version == open) {
                    notes(r)
                    item(key = "end-${r.version}") { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
        item(key = "feedback") { TextLink(SEND_FEEDBACK, onFeedback, atEnd = false) }
    }
}

/** One release's notes: each group's label, 12dp apart, over its notes. */
private fun LazyListScope.notes(release: Release) = release.groups.forEachIndexed { g, group ->
    if (group.title != null || g > 0) item(key = "${release.version}-$g") {
        val top = Modifier.padding(top = if (g > 0) 12.dp else 0.dp)
        if (group.title == null) Spacer(top) else NoteHeading(group.title, top)
    }
    items(group.lines.size, key = { "${release.version}-$g-$it" }) { NoteLine(group.lines[it]) }
}

/** The name of a group of notes, in a 20dp line. */
@Composable
internal fun NoteHeading(title: String, modifier: Modifier = Modifier) {
    val caps = title.uppercase()
    PixelText(caps, modifier.heightIn(min = 20.dp).semantics { heading() }, style = MaterialTheme.pokiType.eyebrowNow(caps), color = MaterialTheme.colorScheme.onSurfaceVariant, spokenText = title)
}

/** A 4dp square beside the first line of [text], then the text; one line is 24dp high. */
@Composable
internal fun NoteLine(text: String) {
    val body = MaterialTheme.pokiType.body
    val line = with(LocalDensity.current) { body.lineHeight.toDp() }
    Row(Modifier.fillMaxWidth().heightIn(min = 24.dp).padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.height(line), contentAlignment = Alignment.Center) { Box(Modifier.size(4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant)) }
        Text(text, Modifier.weight(1f), style = body)
    }
}

/** An older version, 48dp high: a tap opens its notes under it and closes the one that was open. */
@Composable
private fun VersionRow(release: Release, open: Boolean, onToggle: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onToggle)
        .semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" },
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text(release.version, Modifier.widthIn(min = 56.dp), style = MaterialTheme.pokiType.cardTitle, maxLines = 1)
    Text(release.date?.let(::regulationDay).orEmpty(), Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = soft)
    PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
}
